package io.github.andrexagris.ferramentas.ui.telas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaValor
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdTelaApp
import io.github.andrexagris.opendesign.OdTema

/** Um componente de terceiros e o arquivo de licença dele em assets/licencas/. */
data class Licenca(val nome: String, val detalhe: String, val arquivo: String)

val licencaDoApp = Licenca("Ferramentas", "GNU GPL 3.0. Você pode usar, estudar, modificar e redistribuir.", "GPL-3.0.txt")

val licencasDeTerceiros = listOf(
    Licenca("Open Design 2.0", "Design system do app (github.com/AndrExAgris/OpenDesign). GNU GPL 3.0", "GPL-3.0.txt"),
    Licenca("Inter", "Fonte da interface. SIL Open Font License 1.1", "Inter-OFL.txt"),
    Licenca("Source Serif 4", "Fonte editorial. SIL Open Font License 1.1", "SourceSerif4-OFL.txt"),
    Licenca("JetBrains Mono", "Fonte de código e leituras. SIL Open Font License 1.1", "JetBrainsMono-OFL.txt"),
    Licenca("Tabler Icons 3.50.0", "Ícones. Licença MIT", "TablerIcons-MIT.txt"),
    Licenca("Android Jetpack e Kotlin", "Compose, Navigation, DataStore, Room, WorkManager, CameraX, Glance e Kotlin. Apache 2.0", "Apache-2.0.txt"),
    Licenca("ZXing", "Leitura e geração de códigos. Apache 2.0", "Apache-2.0.txt"),
    Licenca("Tesseract e Tesseract4Android", "Reconhecimento de texto (OCR). Apache 2.0", "Apache-2.0.txt"),
    Licenca("Modelo tessdata_fast (português)", "Dados de treino do Tesseract. Apache 2.0", "Tessdata-Apache-2.0.txt"),
    Licenca("PdfBox-Android", "Ferramentas de PDF e leitor rápido. Apache 2.0", "Apache-2.0.txt"),
    Licenca("Bouncy Castle", "Senha em PDF. Licença MIT", "BouncyCastle-MIT.txt"),
    Licenca("dnsjava", "Consultas DNS. Licença BSD de 2 cláusulas", "dnsjava-BSD.txt"),
    Licenca("MapLibre Native 13.8", "Mapa offline. Licença BSD de 2 cláusulas", "MapLibre-BSD.txt"),
    Licenca("OkHttp", "Conexões do mapa. Apache 2.0", "Apache-2.0.txt"),
    Licenca("Natural Earth, OpenStreetMap, OpenFreeMap", "Dados do mapa: domínio público e ODbL", "Mapas-dados.txt"),
    Licenca("εxodus Privacy, ETIP", "Lista de rastreadores do Auditor de privacidade. Licença AGPL-3.0", "Exodus-ETIP-AGPL-3.0.txt"),
)

/** Créditos e licenças: quem faz o app, a licença dele e as de terceiros (fontes OFL, ícones MIT, bibliotecas Apache). */
@Composable
fun TelaLicencas(aoAbrir: (Licenca) -> Unit, aoVoltar: () -> Unit, barraInferior: @Composable () -> Unit) {
    OdTelaApp("Créditos e licenças", aoVoltar = aoVoltar, barraInferior = barraInferior) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)
                .padding(horizontal = OdMedidas.gradeMargemCompacta, vertical = OdEspacos.e4),
            verticalArrangement = Arrangement.spacedBy(OdEspacos.e5),
        ) {
            OdGrupoConfig("Créditos") {
                OdLinhaConfig("Idealização e design: André", descricao = "Decide o que entra, dá as ideias, define como cada coisa funciona e testa nos aparelhos.")
                OdLinhaConfig("Programação: Claude (Claude Code)", descricao = "Assistente de programação da Anthropic, que escreve o código a partir das definições do André.")
            }
            OdGrupoConfig("Este app") {
                OdLinhaValor(licencaDoApp.nome, null, { aoAbrir(licencaDoApp) }, licencaDoApp.detalhe, FtIcones.License)
            }
            OdGrupoConfig("Terceiros") {
                licencasDeTerceiros.forEach { l -> OdLinhaValor(l.nome, null, { aoAbrir(l) }, l.detalhe) }
            }
            Text(
                "O visual vem do Open Design, o design system do autor, copiado para o módulo opendesign do código-fonte.",
                style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2, modifier = Modifier.padding(horizontal = OdEspacos.e1),
            )
        }
    }
}

/** Texto completo de uma licença, em fonte de código. */
@Composable
fun TelaTextoLicenca(licenca: Licenca, aoVoltar: () -> Unit) {
    val contexto = LocalContext.current
    val texto = remember(licenca.arquivo) {
        runCatching { contexto.assets.open("licencas/${licenca.arquivo}").bufferedReader().use { it.readText() } }
            .getOrElse { "Não foi possível abrir o texto da licença. Ele também está no código-fonte, em app/src/main/assets/licencas/${licenca.arquivo}." }
    }
    OdTelaApp(licenca.nome, aoVoltar = aoVoltar) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)
                .background(OdTema.cores.superficieCodigo),
        ) {
            Text(
                texto, style = OdTema.tipografia.codigo, color = OdTema.cores.texto,
                modifier = Modifier.fillMaxWidth().padding(OdEspacos.e4),
            )
        }
    }
}
