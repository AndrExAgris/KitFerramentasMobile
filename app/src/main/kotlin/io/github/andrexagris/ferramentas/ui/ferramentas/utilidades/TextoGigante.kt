package io.github.andrexagris.ferramentas.ui.ferramentas.utilidades

import androidx.activity.compose.LocalActivity
import android.content.pm.ActivityInfo
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import io.github.andrexagris.ferramentas.dados.rememberAjusteBool
import io.github.andrexagris.ferramentas.dados.rememberAjusteFloat
import io.github.andrexagris.ferramentas.dados.rememberAjusteTexto
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtDeslizante
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdLinhaEmpilhada
import io.github.andrexagris.opendesign.OdLinhaInterruptor
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import kotlinx.coroutines.delay

/*
 * Cores e fontes do letreiro: são o conteúdo que a pessoa escolhe mostrar (como as cores puras do teste de
 * tela), não a interface do app. Por isso não vêm do tema: um letreiro precisa de preto, branco, amarelo e
 * vermelho de verdade, que não mudam com a cor de destaque nem com o modo OLED.
 */
private val CORES_LETREIRO = listOf(
    "Preto" to Color(0xFF000000), "Branco" to Color(0xFFFFFFFF), "Amarelo" to Color(0xFFFFD600), "Vermelho" to Color(0xFFE53935),
    "Verde" to Color(0xFF43A047), "Azul" to Color(0xFF1E88E5), "Laranja" to Color(0xFFFB8C00), "Rosa" to Color(0xFFEC407A),
)

private val FONTES_LETREIRO = listOf(
    "padrao" to ("Padrão" to FontFamily.SansSerif),
    "serifa" to ("Serifada" to FontFamily.Serif),
    "mono" to ("Máquina de escrever" to FontFamily.Monospace),
    "manuscrita" to ("Manuscrita" to FontFamily.Cursive),
)

private fun corDe(nome: String, padrao: Color) = CORES_LETREIRO.firstOrNull { it.first == nome }?.second ?: padrao
private fun fonteDe(id: String) = FONTES_LETREIRO.firstOrNull { it.first == id }?.second?.second ?: FontFamily.SansSerif

/** Ajustes do texto gigante, guardados entre usos. */
private class AjustesLetreiro(
    val texto: String, val letreiro: Boolean, val velocidade: Float, val piscar: Boolean,
    val fundo: Color, val cor: Color, val fonte: FontFamily,
) {
    val estilo: TextStyle get() = TextStyle(color = cor, fontFamily = fonte, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

@Composable
fun TextoGigante() {
    var texto by rememberAjusteTexto("utilidades.texto-gigante.texto", "Olá!")
    var modo by rememberAjusteTexto("utilidades.texto-gigante.modo", "grande")
    var velocidade by rememberAjusteFloat("utilidades.texto-gigante.velocidade", 4f)
    var piscar by rememberAjusteBool("utilidades.texto-gigante.piscar", false)
    var fundo by rememberAjusteTexto("utilidades.texto-gigante.fundo", "Preto")
    var cor by rememberAjusteTexto("utilidades.texto-gigante.cor", "Amarelo")
    var fonte by rememberAjusteTexto("utilidades.texto-gigante.fonte", "padrao")
    var mostrando by rememberSaveable { mutableStateOf(false) }
    val a = AjustesLetreiro(texto.ifBlank { " " }, modo == "letreiro", velocidade, piscar, corDe(fundo, Color.Black), corDe(cor, Color.White), fonteDe(fonte))
    FtColuna {
        FtCampo(texto, { texto = it }, "Texto", linhas = 2)
        OdSegmentado(listOf("grande" to "Texto grande", "letreiro" to "Letreiro"), modo, { modo = it })
        FtPainel(titulo = "Prévia") {
            Box(Modifier.fillMaxWidth().aspectRatio(if (a.letreiro) 2f else 1.4f).clip(RoundedCornerShape(OdRaios.controle))) {
                if (a.letreiro) Letreiro(a) else TextoQueCabe(a)
            }
        }
        OdBotao(if (a.letreiro) "Mostrar letreiro" else "Mostrar em tela cheia", { mostrando = true }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = OdIcones.Iniciar, habilitado = texto.isNotBlank())
        OdGrupoConfig("Aparência") {
            OdLinhaEmpilhada("Cor do fundo") { AmostrasLetreiro(fundo) { fundo = it } }
            OdLinhaEmpilhada("Cor do texto") { AmostrasLetreiro(cor) { cor = it } }
            OdLinhaEmpilhada("Fonte") {
                Column(verticalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                    OdSegmentado(FONTES_LETREIRO.take(2).map { it.first to it.second.first }, fonte, { fonte = it })
                    OdSegmentado(FONTES_LETREIRO.drop(2).map { it.first to it.second.first }, fonte, { fonte = it })
                }
            }
            OdLinhaInterruptor("Piscar", piscar, { piscar = it }, "O texto acende e apaga a cada meio segundo")
        }
        if (a.letreiro) FtDeslizante("Velocidade da rolagem", velocidade, { velocidade = it.toInt().toFloat() }, 1f..10f, "${velocidade.toInt()} de 10", passos = 8)
        FtNota(if (a.letreiro) "O letreiro abre com o celular deitado e o texto passando na altura toda da tela. Toque na tela ou use o Voltar para sair."
            else "Uma palavra ocupa a tela no maior tamanho que couber; frases quebram em linhas. Toque na tela ou use o Voltar para sair.")
    }
    if (mostrando) TelaCheia(a.letreiro, aoSair = { mostrando = false }) { if (a.letreiro) Letreiro(a) else TextoQueCabe(a) }
}

@Composable
private fun AmostrasLetreiro(selecionada: String, aoEscolher: (String) -> Unit) {
    val c = OdTema.cores
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        CORES_LETREIRO.chunked(4).forEach { linha ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                linha.forEach { (nome, cor) ->
                    val sel = nome == selecionada
                    val forma = RoundedCornerShape(OdRaios.controle)
                    Box(
                        Modifier.weight(1f).heightIn(min = 48.dp).clip(forma).background(cor)
                            .border(if (sel) 3.dp else 1.dp, if (sel) c.primaria.cor else c.borda, forma)
                            .selectable(selected = sel, role = Role.RadioButton) { aoEscolher(nome) }
                            .semantics { contentDescription = nome },
                        contentAlignment = Alignment.Center,
                    ) {
                        // Marca de seleção com contraste sobre a própria cor (estado nunca só por cor).
                        if (sel) Icon(OdIcones.Marca, null, Modifier.size(20.dp), tint = if (cor.luminancia() > 0.5f) Color.Black else Color.White)
                    }
                }
            }
        }
    }
}

private fun Color.luminancia(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/** Pisca o conteúdo (alfa 1 e 0,08 a cada meio segundo) quando ligado. */
@Composable
private fun alfaPiscando(piscar: Boolean): Float {
    var aceso by remember { mutableStateOf(true) }
    LaunchedEffect(piscar) { aceso = true; while (piscar) { delay(500); aceso = !aceso } }
    return if (aceso) 1f else 0.08f
}

/**
 * Maior tamanho de fonte em que o texto cabe na caixa: uma palavra não pode ser quebrada no meio,
 * frases quebram nos espaços. Busca binária no tamanho, medindo o texto de verdade.
 */
private fun tamanhoQueCabe(medidor: TextMeasurer, texto: String, estilo: TextStyle, largura: Int, altura: Int, maximoSp: Float): Float {
    val palavras = texto.split(Regex("\\s+")).filter { it.isNotEmpty() }.ifEmpty { listOf(texto) }
    var baixo = 4f; var alto = maximoSp
    repeat(22) {
        val meio = (baixo + alto) / 2
        val e = estilo.copy(fontSize = meio.sp, lineHeight = (meio * 1.05f).sp)
        val cabePalavra = palavras.all { medidor.measure(it, e, softWrap = false, maxLines = 1).size.width <= largura }
        val cabe = cabePalavra && medidor.measure(texto, e, constraints = Constraints(maxWidth = largura)).size.height <= altura
        if (cabe) baixo = meio else alto = meio
    }
    return baixo
}

@Composable
private fun TextoQueCabe(a: AjustesLetreiro) {
    val medidor = rememberTextMeasurer()
    val densidade = LocalDensity.current
    val alfa = alfaPiscando(a.piscar)
    BoxWithConstraints(Modifier.fillMaxSize().background(a.fundo).padding(8.dp), contentAlignment = Alignment.Center) {
        val largura = constraints.maxWidth; val altura = constraints.maxHeight
        val maximo = with(densidade) { (altura * 1.2f).toSp().value }
        val tamanho = remember(a.texto, a.fonte, largura, altura) { tamanhoQueCabe(medidor, a.texto, a.estilo, largura, altura, maximo) }
        Text(a.texto, style = a.estilo.copy(fontSize = tamanho.sp, lineHeight = (tamanho * 1.05f).sp), modifier = Modifier.alpha(alfa))
    }
}

@Composable
private fun Letreiro(a: AjustesLetreiro) {
    val medidor = rememberTextMeasurer()
    val alfa = alfaPiscando(a.piscar)
    val densidade = LocalDensity.current
    var deslocamento by remember { mutableFloatStateOf(0f) }
    BoxWithConstraints(Modifier.fillMaxSize().background(a.fundo)) {
        val largura = constraints.maxWidth.toFloat(); val altura = constraints.maxHeight.toFloat()
        val linha = a.texto.replace('\n', ' ')
        // Fonte do tamanho da altura toda: as letras maiúsculas ocupam quase a tela inteira de cima a baixo.
        val layout = remember(linha, a.fonte, altura) {
            val tamanho = with(densidade) { (altura * 0.82f).toSp() }
            medidor.measure(linha, a.estilo.copy(fontSize = tamanho, lineHeight = tamanho), softWrap = false, maxLines = 1)
        }
        val pxPorSegundo = largura * 0.06f * a.velocidade
        LaunchedEffect(layout, pxPorSegundo, largura) {
            var anterior = 0L
            if (deslocamento == 0f) deslocamento = largura
            while (true) {
                withFrameNanos { t ->
                    if (anterior != 0L) {
                        deslocamento -= pxPorSegundo * (t - anterior) / 1e9f
                        if (deslocamento < -layout.size.width) deslocamento = largura
                    }
                    anterior = t
                }
            }
        }
        Canvas(Modifier.fillMaxSize().alpha(alfa).semantics { contentDescription = "Letreiro: $linha" }) {
            drawText(layout, topLeft = Offset(deslocamento, (size.height - layout.size.height) / 2))
        }
    }
}

/**
 * Mostra o conteúdo em tela cheia, sem barras do sistema e com a tela sempre ligada. deitado: gira para
 * paisagem enquanto estiver aberto e volta ao normal ao sair. Toque ou Voltar fecham.
 */
@Composable
private fun TelaCheia(deitado: Boolean, aoSair: () -> Unit, conteudo: @Composable () -> Unit) {
    val activity = LocalActivity.current
    DisposableEffect(deitado) {
        val anterior = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        if (deitado) activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            // Girar recria a Activity; nesse meio tempo a orientação pedida tem que continuar, senão ela volta e gira de novo.
            if (deitado && activity?.isChangingConfigurations != true) {
                activity?.requestedOrientation = anterior.takeIf { it != ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE } ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }
    Dialog(aoSair, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        DisposableEffect(view) {
            val janela = (view.parent as? DialogWindowProvider)?.window
            if (janela != null) {
                WindowCompat.setDecorFitsSystemWindows(janela, false)
                janela.setLayout(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT)
                WindowInsetsControllerCompat(janela, view).apply {
                    hide(WindowInsetsCompat.Type.systemBars())
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                }
            }
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = false }
        }
        Box(Modifier.fillMaxSize().clickable(onClickLabel = "Sair da tela cheia", onClick = aoSair)) { conteudo() }
    }
}
