package io.github.andrexagris.ferramentas

import android.app.Application
import io.github.andrexagris.ferramentas.base.Canais
import io.github.andrexagris.ferramentas.base.Lanterna
import io.github.andrexagris.ferramentas.catalogo.Disponibilidade
import io.github.andrexagris.ferramentas.catalogo.VerificadorDisponibilidade
import io.github.andrexagris.ferramentas.dados.Ajustes
import io.github.andrexagris.ferramentas.dados.PreferenciasApp
import io.github.andrexagris.ferramentas.servicos.ChavesPeriodicas
import io.github.andrexagris.ferramentas.base.arquivos.limparTemporarios
import io.github.andrexagris.ferramentas.servicos.Lembretes
import io.github.andrexagris.ferramentas.servicos.TrabalhoPeriodico
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** Guarda o que o app inteiro compartilha. Sem biblioteca de injeção: o app é pequeno o bastante. */
class FerramentasApp : Application() {
    val preferencias by lazy { PreferenciasApp(this) }

    private val verificador by lazy { VerificadorDisponibilidade(this) }

    /** Disponibilidade de cada ferramenta neste aparelho, por id. Atualizada quando o app volta para a frente. */
    val disponibilidade: MutableStateFlow<Map<String, Disponibilidade>> by lazy { MutableStateFlow(verificador.verificarTodas()) }

    /** Confere de novo (chip inserido, permissão dada por ADB...). */
    fun atualizarDisponibilidade() {
        disponibilidade.value = verificador.verificarTodas()
    }

    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        Canais.criar(this)
        Lanterna.observar(this)
        // A tarefa periódica só é agendada se alguma ferramenta que depende dela estiver ligada.
        escopo.launch {
            val algumaLigada = listOf(ChavesPeriodicas.HISTORICO_PRESSAO, ChavesPeriodicas.APP_NOVO, ChavesPeriodicas.HOSTS)
                .any { Ajustes.bool(this@FerramentasApp, it, false) }
            if (algumaLigada) TrabalhoPeriodico.agendar(this@FerramentasApp)
            // Os alarmes somem se o Android forçar a parada do app: marca de novo os que faltam.
            runCatching { Lembretes.reagendarTodos(this@FerramentasApp) }
            runCatching { limparTemporarios(this@FerramentasApp) }
        }
    }
}
