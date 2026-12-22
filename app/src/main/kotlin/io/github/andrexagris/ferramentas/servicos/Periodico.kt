package io.github.andrexagris.ferramentas.servicos

import android.content.Context
import android.hardware.Sensor
import android.net.NetworkCapabilities
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.andrexagris.ferramentas.base.IdsNotificacao
import io.github.andrexagris.ferramentas.base.correnteMa
import io.github.andrexagris.ferramentas.base.estadoBateriaAgora
import io.github.andrexagris.ferramentas.base.fluxoSensor
import io.github.andrexagris.ferramentas.base.formatarBytes
import io.github.andrexagris.ferramentas.base.nomeDoUid
import io.github.andrexagris.ferramentas.base.notificar
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.base.bytesAparelho
import io.github.andrexagris.ferramentas.base.bytesPorUid
import io.github.andrexagris.ferramentas.base.tcpAberta
import io.github.andrexagris.ferramentas.base.temPermissao
import io.github.andrexagris.ferramentas.base.temSensor
import io.github.andrexagris.ferramentas.catalogo.Permissao
import io.github.andrexagris.ferramentas.dados.Ajustes
import io.github.andrexagris.ferramentas.dados.Amostra
import io.github.andrexagris.ferramentas.dados.BancoDados
import io.github.andrexagris.ferramentas.dados.ItemSalvo
import io.github.andrexagris.ferramentas.dados.Series
import io.github.andrexagris.ferramentas.dados.Tipos
import io.github.andrexagris.ferramentas.dados.dataStore
import io.github.andrexagris.ferramentas.widgets.WidgetBateria
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.datastore.preferences.core.edit
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Chaves dos ajustes das tarefas periódicas (as telas das ferramentas gravam, o worker lê). */
object ChavesPeriodicas {
    const val HISTORICO_PRESSAO = "ambiente.tendencia.ativo"
    const val APP_NOVO = "internet.app-novo.ativo"
    const val HOSTS = "internet.monitor-hosts.ativo"
    const val ESTADO_AVISOS = "periodico.avisos"               // conjunto de avisos já dados (para não repetir)
    const val APPS_CONHECIDOS = "internet.app-novo.conhecidos"
}

/**
 * Uma única tarefa periódica (a cada 15 minutos, o mínimo do WorkManager) faz tudo que precisa rodar com o
 * app fechado. Cada parte só roda se a pessoa ligou na ferramenta correspondente.
 */
class TrabalhoPeriodico(contexto: Context, params: WorkerParameters) : CoroutineWorker(contexto, params) {
    private val c = applicationContext
    private val banco = BancoDados.de(c)

    override suspend fun doWork(): Result {
        val avisos = c.dataStore.data.first()[stringSetPreferencesKey(ChavesPeriodicas.ESTADO_AVISOS)] ?: emptySet()
        val novos = avisos.toMutableSet()
        // Cada parte isolada: uma falha não impede as outras, mas vai para o log (antes sumia sem rastro).
        listOf<suspend () -> Unit>({ pressao() }, { appsNovos() }, { hosts() }).forEach { parte ->
            runCatching { parte() }.onFailure { android.util.Log.w("TrabalhoPeriodico", "Parte da tarefa periódica falhou", it) }
        }
        runCatching { WidgetBateria().updateAll(c) }
        if (novos != avisos) c.dataStore.edit { it[stringSetPreferencesKey(ChavesPeriodicas.ESTADO_AVISOS)] = novos }
        banco.amostras().apagarAntigas(System.currentTimeMillis() - 90L * 24 * 3600 * 1000)
        return Result.success()
    }

    private suspend fun pressao() {
        if (!Ajustes.bool(c, ChavesPeriodicas.HISTORICO_PRESSAO, false) || !c.temSensor(Sensor.TYPE_PRESSURE)) return
        val l = withTimeoutOrNull(5000) { c.fluxoSensor(Sensor.TYPE_PRESSURE).first() } ?: return
        banco.amostras().inserir(Amostra(serie = Series.PRESSAO, tempo = System.currentTimeMillis(), v1 = l[0].toDouble()))
    }

    private suspend fun appsNovos() {
        if (!Ajustes.bool(c, ChavesPeriodicas.APP_NOVO, false) || !c.temPermissao(Permissao.UsoDoApp)) return
        val chave = stringSetPreferencesKey(ChavesPeriodicas.APPS_CONHECIDOS)
        val conhecidos = c.dataStore.data.first()[chave]
        val inicio = System.currentTimeMillis() - 7L * 24 * 3600 * 1000
        val uids = (c.bytesPorUid(NetworkCapabilities.TRANSPORT_WIFI, inicio).keys + c.bytesPorUid(NetworkCapabilities.TRANSPORT_CELLULAR, inicio).keys).map { it.toString() }.toSet()
        if (conhecidos == null) { c.dataStore.edit { it[chave] = uids }; return } // primeira vez: só aprende
        val novos = uids - conhecidos
        novos.forEach { uid ->
            val (nome, _) = c.nomeDoUid(uid.toInt())
            c.notificar(IdsNotificacao.APP_NOVO + (uid.toInt() % 1000), "App novo usando a internet", "$nome começou a usar a rede.")
        }
        if (novos.isNotEmpty()) c.dataStore.edit { it[chave] = conhecidos + novos }
    }

    private suspend fun hosts() {
        if (!Ajustes.bool(c, ChavesPeriodicas.HOSTS, false)) return
        banco.itens().listar(Tipos.HOST).forEach { item ->
            val campos = item.campos()
            val porta = campos["porta"]?.toIntOrNull() ?: 443
            val ms = tcpAberta(item.nome, porta, 3000)
            val ok = ms != null
            banco.amostras().inserir(Amostra(serie = Series.HOST, tempo = System.currentTimeMillis(), v1 = if (ok) 1.0 else 0.0, v2 = ms?.toDouble(), texto = item.nome))
            val antes = campos["ok"]
            if (antes != null && antes != ok.toString()) {
                c.notificar(IdsNotificacao.HOST + (item.id % 1000).toInt(), if (ok) "${item.nome} voltou" else "${item.nome} fora do ar",
                    if (ok) "Respondeu na porta $porta em $ms ms." else "Não respondeu na porta $porta.")
            }
            val atualizado = ItemSalvo.de(Tipos.HOST, item.nome, campos + ("ok" to ok.toString()) + ("verificado" to System.currentTimeMillis().toString()), item.id)
            banco.itens().salvar(atualizado.copy(criado = item.criado))
        }
    }

    companion object {
        private const val NOME = "periodico"

        /** Agenda a tarefa (idempotente). Chamado ao abrir o app e quando um ajuste periódico muda. */
        fun agendar(c: Context) {
            val pedido = PeriodicWorkRequestBuilder<TrabalhoPeriodico>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(c).enqueueUniquePeriodicWork(NOME, ExistingPeriodicWorkPolicy.KEEP, pedido)
        }
    }
}
