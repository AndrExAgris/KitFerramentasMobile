package io.github.andrexagris.ferramentas.servicos

import io.github.andrexagris.ferramentas.base.Trajetos
import io.github.andrexagris.ferramentas.logica.deslocou
import io.github.andrexagris.ferramentas.base.notificar
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CompletableDeferred
import android.annotation.SuppressLint
import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.IBinder
import android.os.PowerManager
import android.os.Looper
import android.os.SystemClock
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import io.github.andrexagris.ferramentas.R
import io.github.andrexagris.ferramentas.base.Canais
import io.github.andrexagris.ferramentas.base.IdsNotificacao
import io.github.andrexagris.ferramentas.base.cargaMah
import io.github.andrexagris.ferramentas.base.correnteMa
import io.github.andrexagris.ferramentas.base.estadoBateriaAgora
import io.github.andrexagris.ferramentas.base.formatarDuracao
import io.github.andrexagris.ferramentas.base.intentAbrirApp
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.dados.BancoDados
import io.github.andrexagris.ferramentas.dados.ItemSalvo
import io.github.andrexagris.ferramentas.dados.Tipos
import io.github.andrexagris.ferramentas.ui.ferramentas.sinais.CelulaLida
import io.github.andrexagris.ferramentas.ui.ferramentas.sinais.lerCelulas
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Ponto de um trajeto ou do log de sinal. */
data class PontoTrajeto(val tempo: Long, val lat: Double, val lon: Double, val alt: Double?, val precisao: Float, val velocidade: Float?)

data class RegistroCelular(val tempo: Long, val lat: Double?, val lon: Double?, val celula: CelulaLida?)

/** Resultado do teste de consumo em standby. */
data class ResultadoStandby(val duracaoMs: Long, val nivelInicio: Float, val nivelFim: Float, val mahGastos: Float?, val correnteMediaMa: Float?, val capacidadeMah: Float? = null) {
    /** De onde saiu o %/hora, do mais fino para o mais grosso. O nível só anda de 1 em 1 ponto: em 10 min daria 0 ou 6 %/h. */
    enum class Fonte { Contador, Corrente, Nivel }

    private val horas get() = duracaoMs / 3_600_000f
    val fonte: Fonte get() = when {
        capacidadeMah == null || capacidadeMah <= 0 -> Fonte.Nivel
        mahGastos != null && mahGastos > 0 -> Fonte.Contador
        correnteMediaMa != null && correnteMediaMa < 0 -> Fonte.Corrente
        else -> Fonte.Nivel
    }
    val porcentoHora: Float get() = if (horas <= 0) 0f else when (fonte) {
        Fonte.Contador -> mahGastos!! / horas / capacidadeMah!! * 100
        Fonte.Corrente -> -correnteMediaMa!! / capacidadeMah!! * 100
        Fonte.Nivel -> (nivelInicio - nivelFim) / horas
    }
    val autonomiaH: Float? get() = porcentoHora.takeIf { it > 0.01f }?.let { 100f / it }
}

/** O que o serviço está fazendo agora, observado pelas telas. */
sealed interface TarefaMedicao {
    data object Nenhuma : TarefaMedicao
    /** leituras: (instante em ms, corrente em mA, negativa saindo da bateria), uma a cada intervaloMs. */
    data class Standby(
        val inicio: Long,
        val duracaoMs: Long,
        val intervaloMs: Long,
        val leituras: List<Pair<Long, Float>> = emptyList(),
        val resultado: ResultadoStandby? = null,
    ) : TarefaMedicao {
        val amostras: Int get() = leituras.size
    }
    /** Teste guiado de saúde da bateria (veja TesteSaude.kt). */
    data class SaudeBateria(
        val inicio: Long,
        val fase: FaseSaude,
        val inicioFase: Long,
        val nivelInicioFase: Float,
        val nivelAgora: Float = nivelInicioFase,
        val mahFase: Float = 0f,
        val deltaFase: Float = 0f,
        val mahCarga: Float = 0f,
        val deltaCarga: Float = 0f,
        val pausado: Boolean = false,
        val resistenciaMohm: Float? = null,
        val leituras: List<Pair<Long, Float>> = emptyList(),
        val fabricaMah: Int? = null,
        val resultado: ResultadoSaude? = null,
        val erro: String? = null,
    ) : TarefaMedicao {
        val terminou: Boolean get() = resultado != null || erro != null
    }
    data class Trajeto(val inicio: Long, val pontos: List<PontoTrajeto>, val distanciaM: Double) : TarefaMedicao
    data class LogCelular(val inicio: Long, val registros: List<RegistroCelular>) : TarefaMedicao
}

/**
 * Serviço em primeiro plano para medições longas, que precisam continuar com a tela apagada
 * (o Doze espaçaria as leituras de um app comum). Uma tarefa por vez.
 */
class ServicoMedicao : Service() {
    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var trabalho: Job? = null
    private var ouvinteLocal: LocationListener? = null
    private var travaCpu: PowerManager.WakeLock? = null
    /** Completado para o teste de standby terminar antes da hora aproveitando o que já mediu. */
    private var fimAntecipado: CompletableDeferred<Unit>? = null

    private var acaoAtual: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        intent?.action?.takeIf { it != ACAO_PARAR }?.let { acaoAtual = it }
        when (intent?.action) {
            ACAO_STANDBY -> iniciarStandby(intent.getLongExtra(EXTRA_DURACAO, 10 * 60_000L), intent.getLongExtra(EXTRA_INTERVALO, 60_000L))
            ACAO_TRAJETO -> iniciarTrajeto()
            ACAO_LOG_CELULAR -> iniciarLogCelular()
            ACAO_SAUDE -> iniciarTesteSaude(intent.getIntExtra(EXTRA_FABRICA, 0).takeIf { it > 0 })
            ACAO_PARAR -> parar()
        }
        return START_NOT_STICKY
    }

    /** Uma tarefa por vez: iniciar outra encerra a anterior. */
    private fun encerrarTarefaAtual() {
        (estado.value as? TarefaMedicao.Trajeto)?.takeIf { emAndamento.value }?.let { t -> runCatching { Trajetos.salvar(this, t.inicio, t.pontos, t.distanciaM) } }
        emAndamento.value = false
        trabalho?.cancel(); trabalho = null
        ouvinteLocal?.let { getSystemService(LocationManager::class.java).removeUpdates(it) }
        ouvinteLocal = null
        travaCpu?.let { if (it.isHeld) it.release() }
        travaCpu = null
    }

    private fun notificacao(texto: String): Notification = NotificationCompat.Builder(this, Canais.MEDICOES)
        .setSmallIcon(R.drawable.ic_notificacao).setContentTitle("Medição em andamento").setContentText(texto)
        .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(intentAbrirApp(ferramentaDaTarefa()))
        .addAction(0, "Parar", android.app.PendingIntent.getService(this, 1, Intent(this, ServicoMedicao::class.java).setAction(ACAO_PARAR), android.app.PendingIntent.FLAG_IMMUTABLE))
        .build()

    private fun ferramentaDaTarefa(): String? = when (acaoAtual) {
        ACAO_STANDBY -> "bateria.standby"; ACAO_SAUDE -> "bateria.teste-saude"; ACAO_TRAJETO -> "localizacao.trajeto"; ACAO_LOG_CELULAR -> "sinais.log-celular"
        else -> null
    }

    private fun primeiroPlano(texto: String, tipo: Int) {
        ServiceCompat.startForeground(this, IdsNotificacao.SERVICO_MEDICAO, notificacao(texto), tipo)
        emAndamento.value = true
    }

    private fun atualizarNotificacao(texto: String) {
        getSystemService(android.app.NotificationManager::class.java).notify(IdsNotificacao.SERVICO_MEDICAO, notificacao(texto))
    }

    /**
     * Com a tela apagada o processador dorme, e um delay() só volta quando algo acorda o aparelho (na prática,
     * uma vez por minuto ou menos). Para ler no intervalo escolhido, o teste segura uma trava parcial (só o
     * processador, sem tela) até acabar. O resultado principal (%/hora e mAh gastos) vem do nível e do contador
     * de carga no início e no fim, então não depende do intervalo.
     */
    private fun iniciarStandby(duracaoMs: Long, intervaloMs: Long) {
        encerrarTarefaAtual()
        primeiroPlano("Teste de standby: apague a tela.", io.github.andrexagris.ferramentas.base.TIPO_USO_ESPECIAL)
        travaCpu = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Ferramentas:standby").apply {
            setReferenceCounted(false)
            acquire(duracaoMs + 60_000L)
        }
        val inicio = System.currentTimeMillis()
        val inicioRelogio = SystemClock.elapsedRealtime()
        val nivel0 = estadoBateriaAgora()?.nivel ?: 0f
        val carga0 = cargaMah()
        estado.value = TarefaMedicao.Standby(inicio, duracaoMs, intervaloMs)
        trabalho = escopo.launch {
            val leituras = mutableListOf<Pair<Long, Float>>()
            var proxima = inicioRelogio + intervaloMs
            val fimPedido = CompletableDeferred<Unit>().also { fimAntecipado = it }
            while (isActive && SystemClock.elapsedRealtime() - inicioRelogio < duracaoMs) {
                if (withTimeoutOrNull((proxima - SystemClock.elapsedRealtime()).coerceAtLeast(1)) { fimPedido.await() } != null) break
                // Carregador ligado no meio: o que vem depois não é consumo. Fecha com o que já mediu.
                if (estadoBateriaAgora()?.conectado == true) {
                    if (SystemClock.elapsedRealtime() - inicioRelogio - intervaloMs >= MIN_STANDBY_MS) break
                    estado.value = TarefaMedicao.Nenhuma
                    notificar(IdsNotificacao.FIM_STANDBY, "Teste de standby cancelado", "O carregador foi ligado antes de 5 minutos de teste.", ferramenta = "bateria.standby")
                    pararServico()
                    return@launch
                }
                proxima += intervaloMs
                correnteMa()?.let { leituras += System.currentTimeMillis() to it }
                estado.value = TarefaMedicao.Standby(inicio, duracaoMs, intervaloMs, leituras.toList())
                atualizarNotificacao("Teste de standby: faltam ${formatarDuracao((duracaoMs - (SystemClock.elapsedRealtime() - inicioRelogio)).coerceAtLeast(0))}.")
            }
            val correntes = leituras.map { it.second }
            val dur = SystemClock.elapsedRealtime() - inicioRelogio
            val carga1 = cargaMah()
            val r = ResultadoStandby(
                dur, nivel0, estadoBateriaAgora()?.nivel ?: nivel0,
                if (carga0 != null && carga1 != null) carga0 - carga1 else null,
                correntes.takeIf { it.isNotEmpty() }?.average()?.toFloat(),
                io.github.andrexagris.ferramentas.base.modeloBateria()?.mah?.toFloat(),
            )
            BancoDados.de(this@ServicoMedicao).itens().salvar(
                ItemSalvo.de(Tipos.STANDBY, "Standby de ${formatarDuracao(dur)}", mapOf(
                    "duracao" to dur, "nivelInicio" to nivel0, "nivelFim" to r.nivelFim, "mah" to r.mahGastos, "corrente" to r.correnteMediaMa, "pctHora" to r.porcentoHora,
                )),
            )
            estado.value = TarefaMedicao.Standby(inicio, duracaoMs, intervaloMs, leituras.toList(), r)
            notificar(IdsNotificacao.FIM_STANDBY, "Teste de standby concluído", "Gastou ${num(r.porcentoHora, 2)}% por hora.", ferramenta = "bateria.standby")
            pararServico()
        }
    }

    private fun iniciarTesteSaude(fabricaMah: Int?) {
        encerrarTarefaAtual()
        primeiroPlano("Teste de saúde da bateria: fase de carga.", io.github.andrexagris.ferramentas.base.TIPO_USO_ESPECIAL)
        // Leituras a cada 5 s também com a tela apagada (na fase de carga o aparelho está na tomada).
        travaCpu = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Ferramentas:saude").apply {
            setReferenceCounted(false); acquire(4 * 3_600_000L)
        }
        trabalho = escopo.rodarTesteSaude(this, fabricaMah,
            atualizar = { e ->
                val anterior = estado.value as? TarefaMedicao.SaudeBateria
                estado.value = e
                if (anterior?.fase != e.fase || e.leituras.size % 12 == 0) atualizarNotificacao(when (e.fase) {
                    FaseSaude.Carga -> "Teste de saúde: carregando, nível subiu ${(e.nivelAgora - e.nivelInicioFase).toInt()} pontos."
                    FaseSaude.Desconectar -> "Teste de saúde: desconecte o carregador e use normalmente."
                    FaseSaude.Uso -> if (e.pausado) "Teste de saúde: pausado enquanto carrega." else "Teste de saúde: em uso, nível caiu ${e.deltaFase.toInt()} pontos."
                })
            },
            aviso = { titulo, texto ->
                getSystemService(android.app.NotificationManager::class.java).notify(IdsNotificacao.AVISO_SAUDE,
                    NotificationCompat.Builder(this, Canais.ALERTAS).setSmallIcon(R.drawable.ic_notificacao).setContentTitle(titulo).setContentText(texto)
                        .setContentIntent(intentAbrirApp("bateria.teste-saude")).setAutoCancel(true).build())
            },
            fim = { r, erro ->
                val atual = estado.value as? TarefaMedicao.SaudeBateria
                if (atual != null) estado.value = atual.copy(resultado = r, erro = erro)
                if (r != null) escopo.launch {
                    val c = this@ServicoMedicao
                    BancoDados.de(c).itens().salvar(ItemSalvo.de(Tipos.SAUDE_BATERIA, "Teste de saúde", mapOf(
                        "capacidade" to r.capacidadeMah, "saude" to r.saudePct, "margem" to r.margemPct, "resistencia" to r.resistenciaMohm,
                        "capCarga" to r.capCarga, "capUso" to r.capUso,
                    )))
                    io.github.andrexagris.ferramentas.dados.Ajustes.definirFloat(c, io.github.andrexagris.ferramentas.base.ChavesCapacidade.MEDIDA_MAH, r.capacidadeMah)
                    io.github.andrexagris.ferramentas.dados.Ajustes.definirTexto(c, io.github.andrexagris.ferramentas.base.ChavesCapacidade.MEDIDA_QUANDO, System.currentTimeMillis().toString())
                }
                getSystemService(android.app.NotificationManager::class.java).notify(IdsNotificacao.AVISO_SAUDE,
                    NotificationCompat.Builder(this, Canais.ALERTAS).setSmallIcon(R.drawable.ic_notificacao)
                        .setContentTitle(if (r != null) "Teste de saúde concluído" else "Teste de saúde interrompido")
                        .setContentText(r?.saudePct?.let { "Saúde estimada: ${num(it, 0)}%" } ?: r?.let { "Capacidade: ${num(it.capacidadeMah, 0)} mAh" } ?: erro)
                        .setContentIntent(intentAbrirApp("bateria.teste-saude")).setAutoCancel(true).build())
                pararServico()
            },
        )
    }

    @SuppressLint("MissingPermission")
    private fun iniciarTrajeto() {
        encerrarTarefaAtual()
        primeiroPlano("Gravando trajeto.", ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        val inicio = System.currentTimeMillis()
        estado.value = TarefaMedicao.Trajeto(inicio, emptyList(), 0.0)
        val lm = getSystemService(LocationManager::class.java)
        val o = LocationListener { l: Location ->
            val atual = estado.value as? TarefaMedicao.Trajeto ?: return@LocationListener
            if (l.accuracy > 30) return@LocationListener
            val p = PontoTrajeto(l.time, l.latitude, l.longitude, if (l.hasAltitude()) l.altitude else null, l.accuracy, if (l.hasSpeed()) l.speed else null)
            val anterior = atual.pontos.lastOrNull()
            val d = anterior?.let { a -> FloatArray(1).also { Location.distanceBetween(a.lat, a.lon, p.lat, p.lon, it) }[0].toDouble() } ?: 0.0
            if (anterior != null && !deslocou(d, p.precisao, p.velocidade)) return@LocationListener
            val novo = atual.copy(pontos = atual.pontos + p, distanciaM = atual.distanciaM + d)
            estado.value = novo
            atualizarNotificacao("Trajeto: ${num(novo.distanciaM / 1000, 2)} km")
            // Guarda de tempos em tempos: se o Android matar o app no meio, perde no máximo uns minutos.
            if (novo.pontos.size % PONTOS_POR_COPIA == 0) escopo.launch(Dispatchers.IO) { runCatching { Trajetos.salvar(this@ServicoMedicao, novo.inicio, novo.pontos, novo.distanciaM) } }
        }
        ouvinteLocal = o
        runCatching { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, o, Looper.getMainLooper()) }.onFailure { pararServico() }
    }

    @SuppressLint("MissingPermission")
    private fun iniciarLogCelular() {
        encerrarTarefaAtual()
        primeiroPlano("Registrando sinal celular.", ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        val inicio = System.currentTimeMillis()
        estado.value = TarefaMedicao.LogCelular(inicio, emptyList())
        val lm = getSystemService(LocationManager::class.java)
        var ultima: Location? = null
        val o = LocationListener { ultima = it }
        ouvinteLocal = o
        runCatching { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 0f, o, Looper.getMainLooper()) }
        val tm = getSystemService(TelephonyManager::class.java)
        trabalho = escopo.launch {
            while (isActive) {
                val cel = runCatching { lerCelulas(tm).firstOrNull { it.registrada } }.getOrNull()
                val atual = estado.value as? TarefaMedicao.LogCelular ?: break
                estado.value = atual.copy(registros = atual.registros + RegistroCelular(System.currentTimeMillis(), ultima?.latitude, ultima?.longitude, cel))
                atualizarNotificacao("Sinal celular: ${atual.registros.size + 1} registros")
                delay(5000)
            }
        }
    }

    private fun parar() {
        val e = estado.value
        if (e is TarefaMedicao.Standby && e.resultado == null) {
            // Com 5 minutos ou mais já dá um resultado: o próprio teste fecha a conta, salva e para o serviço.
            if (System.currentTimeMillis() - e.inicio >= MIN_STANDBY_MS && trabalho?.isActive == true) { fimAntecipado?.complete(Unit); return }
            estado.value = TarefaMedicao.Nenhuma
        }
        if (e is TarefaMedicao.SaudeBateria && !e.terminou) estado.value = TarefaMedicao.Nenhuma
        pararServico()
    }

    private fun pararServico() {
        encerrarTarefaAtual()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        encerrarTarefaAtual()
        travaCpu?.let { if (it.isHeld) it.release() }
        escopo.cancel()
        super.onDestroy()
    }

    companion object {
        /** Tempo mínimo de standby para aproveitar um teste parado antes da hora. */
        const val MIN_STANDBY_MS = 5 * 60_000L
        const val ACAO_STANDBY = "standby"
        private const val PONTOS_POR_COPIA = 120
        const val ACAO_TRAJETO = "trajeto"
        const val ACAO_LOG_CELULAR = "log-celular"
        const val ACAO_PARAR = "parar"
        const val ACAO_SAUDE = "saude-bateria"
        const val EXTRA_FABRICA = "fabrica"
        const val EXTRA_DURACAO = "duracao"
        const val EXTRA_INTERVALO = "intervalo"

        val estado = MutableStateFlow<TarefaMedicao>(TarefaMedicao.Nenhuma)
        val estadoAtual: StateFlow<TarefaMedicao> get() = estado

        /** Se a tarefa de [estado] ainda está rodando (o estado fica com o resultado depois de parar). */
        private val emAndamento = MutableStateFlow(false)
        val rodando: StateFlow<Boolean> get() = emAndamento

        fun iniciar(c: Context, acao: String, duracaoMs: Long? = null, intervaloMs: Long? = null, fabricaMah: Int? = null) {
            c.startForegroundService(Intent(c, ServicoMedicao::class.java).setAction(acao).apply {
                duracaoMs?.let { putExtra(EXTRA_DURACAO, it) }
                fabricaMah?.let { putExtra(EXTRA_FABRICA, it) }
                intervaloMs?.let { putExtra(EXTRA_INTERVALO, it) }
            })
        }

        fun parar(c: Context) { c.startService(Intent(c, ServicoMedicao::class.java).setAction(ACAO_PARAR)) }

        /** Limpa o resultado mostrado (depois de a pessoa ver). */
        fun limpar() { estado.value = TarefaMedicao.Nenhuma }
    }
}
