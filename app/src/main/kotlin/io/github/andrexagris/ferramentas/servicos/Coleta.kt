package io.github.andrexagris.ferramentas.servicos

import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import io.github.andrexagris.ferramentas.R
import io.github.andrexagris.ferramentas.base.Canais
import io.github.andrexagris.ferramentas.base.IdsNotificacao
import io.github.andrexagris.ferramentas.base.Satelite
import io.github.andrexagris.ferramentas.base.Serie
import io.github.andrexagris.ferramentas.base.TIPO_USO_ESPECIAL
import io.github.andrexagris.ferramentas.base.correnteMa
import io.github.andrexagris.ferramentas.base.intentAbrirApp
import io.github.andrexagris.ferramentas.base.localizacaoLigada
import io.github.andrexagris.ferramentas.base.temPermissao
import io.github.andrexagris.ferramentas.catalogo.Permissao
import io.github.andrexagris.ferramentas.dados.Ajustes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/*
 * Coleta em segundo plano. Cada fonte (GPS, bateria, Wi-Fi) é um "motor" compartilhado e contado por dono:
 * liga quando alguém precisa e desliga quando o último solta. Os donos são:
 * - a tela da ferramenta aberta;
 * - o app aberto, se "Ferramentas em segundo plano" estiver ligado (MainActivity);
 * - o ServicoColeta, com o app fechado, só para as fontes que a pessoa ligou dentro da ferramenta.
 * Assim, ao abrir o Status do GNSS, o GPS já está procurando há algum tempo.
 */

/** Motor contado por dono: liga no primeiro e desliga quando o último solta. */
abstract class Motor {
    private val donos = mutableSetOf<String>()
    protected var ligado = false
        private set

    @Synchronized
    fun adquirir(c: Context, dono: String) {
        donos += dono
        if (!ligado) ligado = ligar(c.applicationContext)
    }

    @Synchronized
    fun liberar(dono: String) {
        donos -= dono
        if (donos.isEmpty() && ligado) { desligar(); ligado = false }
    }

    /** Liga a coleta. Devolve false se não deu (ex.: sem permissão), para tentar de novo no próximo adquirir. */
    protected abstract fun ligar(c: Context): Boolean
    protected abstract fun desligar()
}

/** GPS: satélites, posição do GPS e posição aproximada pela rede. */
object MotorGps : Motor() {
    val satelites = MutableStateFlow(emptyList<Satelite>())
    val posicao = MutableStateFlow<Location?>(null)
    val aproximada = MutableStateFlow<Location?>(null)
    val primeiroFix = MutableStateFlow<Int?>(null)
    /** Quando começou a procurar (relógio desde o boot), para mostrar "procurando há…". */
    val inicio = MutableStateFlow(SystemClock.elapsedRealtime())

    private var lm: LocationManager? = null
    private val gps = LocationListener { posicao.value = it }
    private val rede = LocationListener { aproximada.value = it }
    private val status = object : GnssStatus.Callback() {
        override fun onFirstFix(ttffMillis: Int) { primeiroFix.value = ttffMillis }
        override fun onSatelliteStatusChanged(s: GnssStatus) {
            satelites.value = (0 until s.satelliteCount).map { i ->
                Satelite(s.getConstellationType(i), s.getSvid(i), s.getCn0DbHz(i), s.getElevationDegrees(i), s.getAzimuthDegrees(i), s.usedInFix(i),
                    if (s.hasCarrierFrequencyHz(i)) s.getCarrierFrequencyHz(i) / 1e6f else null)
            }
        }
    }

    @SuppressLint("MissingPermission")
    override fun ligar(c: Context): Boolean {
        if (!c.temPermissao(Permissao.Localizacao) || !c.localizacaoLigada()) return false
        val m = c.getSystemService(LocationManager::class.java) ?: return false
        lm = m
        inicio.value = SystemClock.elapsedRealtime()
        primeiroFix.value = null
        // Um fix recente (até 2 min) já serve de partida; mais velho que isso, não.
        posicao.value = runCatching { m.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
            ?.takeIf { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos < 120_000_000_000L }
        // Sem chip não há A-GPS pela rede móvel: pede ao GPS que baixe os dados de órbita (PSDS/XTRA) pela internet.
        runCatching { m.sendExtraCommand(LocationManager.GPS_PROVIDER, "force_time_injection", null) }
        runCatching { m.sendExtraCommand(LocationManager.GPS_PROVIDER, "force_psds_injection", null) }
        runCatching { m.sendExtraCommand(LocationManager.GPS_PROVIDER, "force_xtra_injection", null) }
        runCatching { m.registerGnssStatusCallback(c.mainExecutor, status) }
        val ok = runCatching { m.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, gps, Looper.getMainLooper()) }.isSuccess
        if (!ok) { runCatching { m.unregisterGnssStatusCallback(status) }; return false }
        if (runCatching { m.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
            aproximada.value = runCatching { m.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
            runCatching { m.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000L, 0f, rede, Looper.getMainLooper()) }
        }
        return ok
    }

    override fun desligar() {
        lm?.let { m ->
            runCatching { m.removeUpdates(gps) }
            runCatching { m.removeUpdates(rede) }
            runCatching { m.unregisterGnssStatusCallback(status) }
        }
        satelites.value = emptyList()
    }

    /** Se está ouvindo o GPS agora (com permissão e localização ligada). */
    val ativo: Boolean get() = ligado
}

/** Corrente da bateria, uma leitura por segundo (últimos 10 minutos). */
object MotorBateria : Motor() {
    val corrente = Serie(600)
    private var trabalho: Job? = null
    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun ligar(c: Context): Boolean {
        trabalho = escopo.launch {
            while (isActive) {
                c.correnteMa()?.let { corrente.add(it) }
                delay(1000)
            }
        }
        return true
    }

    override fun desligar() { trabalho?.cancel(); trabalho = null }

    /** Média das leituras dos últimos [ms] milissegundos (null com menos de 3). */
    fun media(ms: Long): Float? {
        val desde = SystemClock.elapsedRealtime() - ms
        return corrente.instantaneo().filter { it.first >= desde }.map { it.second }.takeIf { it.size >= 3 }?.average()?.toFloat()
    }
}

/** Sinal (RSSI) do Wi-Fi conectado, uma leitura por segundo (últimos 4 minutos). */
object MotorWifi : Motor() {
    val rssi = Serie(240)
    private var trabalho: Job? = null
    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    @Suppress("DEPRECATION")
    override fun ligar(c: Context): Boolean {
        val wm = c.getSystemService(WifiManager::class.java) ?: return false
        trabalho = escopo.launch {
            while (isActive) {
                runCatching { wm.connectionInfo?.rssi }.getOrNull()?.takeIf { it in -126..-1 }?.let { rssi.add(it.toFloat()) }
                delay(1000)
            }
        }
        return true
    }

    override fun desligar() { trabalho?.cancel(); trabalho = null }
}

/** Chaves das fontes que a pessoa ligou para continuar com o app fechado (dentro de cada ferramenta). */
object ChavesColeta {
    const val ABERTO = "coleta.app-aberto"         // "Medir com o app aberto"
    const val ABERTO_PADRAO = false                // desligado desde a v0.13.0: gasta bateria. Quem já tinha escolhido mantém a escolha.
    const val FECHADO_GPS = "coleta.fechado.gps"
    const val FECHADO_BATERIA = "coleta.fechado.bateria"
}

/** O app aberto adquire as três fontes (se a configuração geral estiver ligada). */
object ColetaAppAberto {
    private const val DONO = "app-aberto"
    fun ligar(c: Context) { MotorGps.adquirir(c, DONO); MotorBateria.adquirir(c, DONO); MotorWifi.adquirir(c, DONO) }
    fun desligar() { MotorGps.liberar(DONO); MotorBateria.liberar(DONO); MotorWifi.liberar(DONO) }
}

/**
 * Coleta com o app fechado, só do que a pessoa ligou dentro da ferramenta (GPS, corrente da bateria).
 * Serviço em primeiro plano, com notificação e botão Parar. Iniciado sempre com o app na frente
 * (o Android não deixa iniciar serviço de localização a partir do segundo plano).
 */
class ServicoColeta : Service() {
    private val donoServico = "servico-coleta"

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACAO_PARAR) {
            runBlocking { Ajustes.definirBool(this@ServicoColeta, ChavesColeta.FECHADO_GPS, false); Ajustes.definirBool(this@ServicoColeta, ChavesColeta.FECHADO_BATERIA, false) }
            encerrar(); return START_NOT_STICKY
        }
        val (gps, bateria) = runBlocking { Ajustes.bool(this@ServicoColeta, ChavesColeta.FECHADO_GPS, false) to Ajustes.bool(this@ServicoColeta, ChavesColeta.FECHADO_BATERIA, false) }
        val gpsPermitido = gps && temPermissao(Permissao.Localizacao)
        val fontes = listOfNotNull(if (gps) "GPS" else null, if (bateria) "corrente da bateria" else null).joinToString(" e ").ifEmpty { "nada" }
        // startForeground sempre primeiro: quem chama startForegroundService exige isso, mesmo que logo pare.
        val comLocal = runCatching {
            ServiceCompat.startForeground(this, IdsNotificacao.SERVICO_COLETA, notificacao(fontes),
                if (gpsPermitido) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION or TIPO_USO_ESPECIAL else TIPO_USO_ESPECIAL)
        }.isSuccess
        if (!comLocal) runCatching { ServiceCompat.startForeground(this, IdsNotificacao.SERVICO_COLETA, notificacao(fontes), TIPO_USO_ESPECIAL) }
            .onFailure { stopSelf(); return START_NOT_STICKY }
        if (!gps && !bateria) { encerrar(); return START_NOT_STICKY }
        if (gpsPermitido && comLocal) MotorGps.adquirir(this, donoServico) else MotorGps.liberar(donoServico)
        if (bateria) MotorBateria.adquirir(this, donoServico) else MotorBateria.liberar(donoServico)
        return START_NOT_STICKY
    }

    private fun notificacao(fontes: String): Notification = NotificationCompat.Builder(this, Canais.MEDICOES)
        .setSmallIcon(R.drawable.ic_notificacao).setContentTitle("Coletando em segundo plano").setContentText("$fontes, para os dados estarem prontos ao abrir.")
        .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(intentAbrirApp())
        .addAction(0, "Parar", PendingIntent.getService(this, 2, Intent(this, ServicoColeta::class.java).setAction(ACAO_PARAR), PendingIntent.FLAG_IMMUTABLE))
        .build()

    private fun encerrar() {
        MotorGps.liberar(donoServico); MotorBateria.liberar(donoServico)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        MotorGps.liberar(donoServico); MotorBateria.liberar(donoServico)
        super.onDestroy()
    }

    companion object {
        private const val ACAO_PARAR = "parar"

        /** Inicia, atualiza ou para conforme as chaves. Chame com o app na frente. */
        suspend fun atualizar(c: Context) {
            if (algumaLigada(c)) runCatching { c.startForegroundService(Intent(c, ServicoColeta::class.java)) }
            else runCatching { c.stopService(Intent(c, ServicoColeta::class.java)) }
        }

        suspend fun algumaLigada(c: Context): Boolean =
            Ajustes.bool(c, ChavesColeta.FECHADO_GPS, false) || Ajustes.bool(c, ChavesColeta.FECHADO_BATERIA, false)
    }
}
