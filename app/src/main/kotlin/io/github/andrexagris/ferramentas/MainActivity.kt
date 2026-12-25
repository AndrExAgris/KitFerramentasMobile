package io.github.andrexagris.ferramentas

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.lifecycleScope
import io.github.andrexagris.ferramentas.base.Teclas
import io.github.andrexagris.ferramentas.ui.App
import io.github.andrexagris.ferramentas.widgets.WidgetBateria
import io.github.andrexagris.opendesign.OpenDesignTema
import io.github.andrexagris.opendesign.rememberOdPreferencias
import kotlinx.coroutines.launch
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import io.github.andrexagris.ferramentas.base.arquivos.Recebidos
import io.github.andrexagris.ferramentas.dados.dataStore
import io.github.andrexagris.ferramentas.servicos.ChavesColeta
import io.github.andrexagris.ferramentas.servicos.ColetaAppAberto
import io.github.andrexagris.ferramentas.servicos.ServicoColeta
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Aparência padrão do Open Design (a pessoa troca em Mais > Aparência). */
val PREFERENCIAS_PADRAO = io.github.andrexagris.opendesign.OdPreferencias()

/** Única Activity do app. O fundo vai atrás das barras do sistema; o OdTelaApp cuida das áreas seguras. */
class MainActivity : ComponentActivity() {
    /** Ferramenta a abrir direto: vem do toque numa notificação (intentAbrirApp) ou, nos testes, de adb shell am start ... --es ferramenta <id>. */
    private var ferramentaPedida by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Só na abertura de verdade: ao girar a tela, o mesmo pedido abriria a ferramenta de novo.
        if (savedInstanceState == null) lerPedido(intent)
        // "Ferramentas em segundo plano": com o app na frente, GPS, bateria e Wi-Fi já vão medindo.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                try {
                    dataStore.data.map { it[booleanPreferencesKey(ChavesColeta.ABERTO)] ?: ChavesColeta.ABERTO_PADRAO }.distinctUntilChanged().collect { ligado ->
                        if (ligado) ColetaAppAberto.ligar(this@MainActivity) else ColetaAppAberto.desligar()
                    }
                } finally {
                    ColetaAppAberto.desligar()
                }
            }
        }
        // Coleta com o app fechado: o serviço só pode começar com o app na frente.
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { ServicoColeta.atualizar(this@MainActivity) } }
        setContent {
            var prefs by rememberOdPreferencias(padrao = PREFERENCIAS_PADRAO)
            OpenDesignTema(prefs) { App(prefs, ferramentaPedida, { ferramentaPedida = null }) { prefs = it } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        lerPedido(intent)
    }

    private fun lerPedido(i: Intent?) {
        i?.getStringExtra(EXTRA_FERRAMENTA)?.let { ferramentaPedida = it }
        // PDF ou imagem mandados pelo Compartilhar de outro app.
        // Reaberto pelos apps recentes, o Android repete o pedido antigo, já sem a permissão de leitura.
        if (i != null && i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val uris = when (i?.action) {
            Intent.ACTION_SEND -> listOfNotNull(i.getParcelableExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java))
            Intent.ACTION_SEND_MULTIPLE -> i.getParcelableArrayListExtra(Intent.EXTRA_STREAM, android.net.Uri::class.java).orEmpty().filterNotNull()
            else -> return
        }
        if (uris.isNotEmpty()) { Recebidos.copiar(applicationContext, uris); ferramentaPedida = EXTRA_RECEBIDOS }
    }

    companion object {
        const val EXTRA_FERRAMENTA = "ferramenta"
        const val EXTRA_RECEBIDOS = "recebidos"
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch { runCatching { WidgetBateria().updateAll(this@MainActivity) } }
        (application as FerramentasApp).atualizarDisponibilidade()
    }

    /** Teclas físicas passam primeiro pela ferramenta aberta (contador, teste de botões). */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = Teclas.despachar(event) || super.onKeyDown(keyCode, event)
    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean = Teclas.despachar(event) || super.onKeyUp(keyCode, event)
}
