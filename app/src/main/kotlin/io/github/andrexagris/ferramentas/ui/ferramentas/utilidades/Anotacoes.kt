package io.github.andrexagris.ferramentas.ui.ferramentas.utilidades

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.andrexagris.ferramentas.base.ManterTelaLigada
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.dados.Ajustes
import io.github.andrexagris.ferramentas.dados.dataStore
import io.github.andrexagris.ferramentas.dados.rememberAjusteBool
import io.github.andrexagris.ferramentas.dados.rememberAjusteFloat
import io.github.andrexagris.ferramentas.dados.rememberTextoSalvo
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotaoMedir
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtDeslizante
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLinhaMarcar
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.opendesign.OdDialogo
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import io.github.andrexagris.opendesign.odCores
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// ---------------------------------------------------------------- Bloco de notas (o do Assistente de Tabuleiro)

/** Um único texto, salvo a cada letra. */
@Composable
internal fun BlocoNotas() {
    var texto by rememberTextoSalvo("utilidades.notas.texto")
    var limpar by remember { mutableStateOf(false) }
    val c = OdTema.cores
    Column(Modifier.fillMaxSize().padding(OdEspacos.e4), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
        BasicTextField(
            value = texto, onValueChange = { texto = it },
            textStyle = OdTema.tipografia.ui.copy(color = c.texto, fontSize = OdTema.tipografia.uiSubtitulo.fontSize),
            cursorBrush = SolidColor(c.primaria.cor),
            modifier = Modifier.fillMaxWidth().weight(1f).background(c.superficie, RoundedCornerShape(OdRaios.painel))
                .border(OdMedidas.bordaFina, c.borda, RoundedCornerShape(OdRaios.painel)).padding(OdEspacos.e4)
                .semantics { contentDescription = "Notas" },
            decorationBox = { campo ->
                if (texto.isEmpty()) Text("Escreva aqui. O texto fica salvo mesmo se o app fechar.", style = OdTema.tipografia.ui, color = c.textoDesabilitado)
                campo()
            },
        )
        OdBotao("Limpar", { limpar = true }, tipo = OdTipoBotao.Destrutivo, icone = OdIcones.Lixeira, habilitado = texto.isNotEmpty())
    }
    if (limpar) OdDialogo("Apagar as notas?", "O texto inteiro é apagado e não dá para desfazer.", "Apagar", { texto = ""; limpar = false }, { limpar = false }, destrutivo = true)
}

// ---------------------------------------------------------------- Quadro branco (o do Assistente de Tabuleiro)

/** Um traço: cor (índice da paleta, -1 = borracha), espessura e pontos em frações da área (x, y, x, y…). */
private data class Traco(val cor: Int, val grosso: Boolean, val pontos: List<Float>)

private const val CHAVE_QUADRO = "utilidades.quadro.tracos"

/** Formato salvo: um traço por linha, "cor grosso x y x y…" com 4 casas. */
private fun salvarTracos(t: List<Traco>): String = t.joinToString("\n") { tr ->
    "${tr.cor} ${if (tr.grosso) 1 else 0} " + tr.pontos.joinToString(" ") { "%.4f".format(java.util.Locale.ROOT, it) }
}

private fun lerTracos(s: String): List<Traco> = s.lines().mapNotNull { l ->
    val p = l.trim().split(' ')
    if (p.size < 4) return@mapNotNull null
    val pts = p.drop(2).mapNotNull { it.toFloatOrNull() }
    if (pts.size % 2 != 0) null else Traco(p[0].toIntOrNull() ?: 0, p[1] == "1", pts)
}

/**
 * Quadro de fundo escuro, branco e mais 4 cores vivas (as cores de estado do Open Design no modo escuro).
 * Os pontos ficam em frações da área, então o desenho se ajusta ao girar entre retrato e paisagem.
 */
@Composable
internal fun QuadroBranco() {
    val ctx = LocalContext.current
    val escopo = rememberCoroutineScope()
    val tracos = remember { mutableStateListOf<Traco>() }
    var carregado by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val salvo = ctx.dataStore.data.first()[androidx.datastore.preferences.core.stringPreferencesKey(CHAVE_QUADRO)] ?: ""
        tracos.clear(); tracos.addAll(lerTracos(salvo)); carregado = true
    }
    fun gravar() { if (carregado) escopo.launch { Ajustes.definirTexto(ctx, CHAVE_QUADRO, salvarTracos(tracos.toList())) } }
    var cor by remember { mutableStateOf(0) }
    var grosso by rememberAjusteBool("utilidades.quadro.grosso", false)
    var borracha by remember { mutableStateOf(false) }
    val escuro = remember { odCores(claro = false) }
    val paleta = listOf(escuro.texto to "Branco", escuro.erro.cor to "Vermelho", escuro.aviso.cor to "Amarelo", escuro.sucesso.cor to "Verde", escuro.info.cor to "Azul")
    val atual = remember { mutableStateListOf<Float>() }
    var limpar by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(escuro.fundo)) {
        Canvas(
            Modifier.fillMaxSize().semantics { contentDescription = "Quadro para desenhar com o dedo" }.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull() ?: continue
                        val w = size.width.toFloat().coerceAtLeast(1f); val h = size.height.toFloat().coerceAtLeast(1f)
                        if (ch.pressed) {
                            atual.add(ch.position.x / w); atual.add(ch.position.y / h)
                            ch.consume()
                        } else if (atual.isNotEmpty()) {
                            val pts = if (atual.size == 2) atual + listOf(atual[0] + 0.0005f, atual[1]) else atual.toList()
                            tracos.add(Traco(if (borracha) -1 else cor, grosso, pts))
                            atual.clear()
                            gravar()
                        }
                    }
                }
            },
        ) {
            val w = size.width; val h = size.height
            fun desenhar(t: Traco) {
                val p = Path()
                for (k in t.pontos.indices step 2) {
                    val x = t.pontos[k] * w; val y = t.pontos[k + 1] * h
                    if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                val c = if (t.cor < 0) escuro.fundo else paleta.getOrNull(t.cor)?.first ?: escuro.texto
                val larg = (if (t.cor < 0) 28.dp else if (t.grosso) 10.dp else 4.dp).toPx()
                drawPath(p, c, style = Stroke(larg, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            tracos.forEach(::desenhar)
            if (atual.size >= 2) desenhar(Traco(if (borracha) -1 else cor, grosso, atual.toList()))
        }
        val fundoBarra = escuro.superficie.copy(alpha = 0.92f)
        Row(
            Modifier.align(Alignment.TopCenter).padding(OdEspacos.e2)
                .background(fundoBarra, RoundedCornerShape(OdRaios.total)).padding(horizontal = OdEspacos.e1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            paleta.forEachIndexed { i, (c, nome) ->
                val sel = !borracha && cor == i
                Box(
                    Modifier.size(OdMedidas.alvoToque).clickable(role = Role.RadioButton, onClickLabel = nome) { cor = i; borracha = false },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(if (sel) 30.dp else 22.dp).background(c, CircleShape).border(if (sel) 3.dp else 1.dp, if (sel) escuro.primaria.cor else escuro.borda, CircleShape))
                }
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).padding(OdEspacos.e2)
                .background(fundoBarra, RoundedCornerShape(OdRaios.total)).padding(horizontal = OdEspacos.e1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(OdMedidas.alvoToque).clickable(role = Role.Button, onClickLabel = if (grosso) "Traço grosso; tocar para fino" else "Traço fino; tocar para grosso") { grosso = !grosso },
                contentAlignment = Alignment.Center,
            ) { Box(Modifier.size(if (grosso) 14.dp else 6.dp).background(escuro.texto, CircleShape)) }
            Box(
                Modifier.size(OdMedidas.alvoToque).background(if (borracha) escuro.primaria.fundo else Color.Transparent, CircleShape),
                contentAlignment = Alignment.Center,
            ) { OdBotaoIcone(FtIcones.Eraser, if (borracha) "Borracha ligada" else "Borracha", { borracha = !borracha }) }
            OdBotaoIcone(FtIcones.ArrowBackUp, "Desfazer", { tracos.removeAt(tracos.lastIndex); gravar() }, habilitado = tracos.isNotEmpty())
            OdBotaoIcone(OdIcones.Lixeira, "Limpar", { limpar = true }, habilitado = tracos.isNotEmpty())
        }
    }
    if (limpar) OdDialogo("Limpar o quadro?", "O desenho inteiro é apagado.", "Limpar", { tracos.clear(); gravar(); limpar = false }, { limpar = false }, destrutivo = true)
}

// ---------------------------------------------------------------- Teleprompter

/**
 * Teleprompter: o texto rola sozinho na velocidade escolhida, em letras grandes, com a tela ligada. Toque no texto
 * pausa e continua; espelhar serve para usar com um vidro na frente da câmera.
 */
@Composable
internal fun Teleprompter() {
    var texto by rememberTextoSalvo("utilidades.teleprompter.texto", "Cole aqui o texto que você vai ler.\n\nEle rola sozinho na velocidade escolhida. Toque no texto para pausar ou continuar.")
    var velocidade by rememberAjusteFloat("utilidades.teleprompter.velocidade", 40f)
    var tamanho by rememberAjusteFloat("utilidades.teleprompter.tamanho", 40f)
    var espelhar by rememberAjusteBool("utilidades.teleprompter.espelhar", false)
    var lendo by remember { mutableStateOf(false) }
    if (!lendo) {
        FtColuna {
            FtCampo(texto, { texto = it }, "Texto", linhas = 8)
            FtDeslizante("Velocidade", velocidade, { velocidade = it.toInt().toFloat() }, 10f..600f, "${velocidade.toInt()} pontos por segundo")
            FtDeslizante("Tamanho da letra", tamanho, { tamanho = it.toInt().toFloat() }, 20f..80f, "${tamanho.toInt()}")
            OdGrupoConfig(null) { FtLinhaMarcar("Espelhar (para usar com vidro refletor)", espelhar, { espelhar = it }) }
            FtBotaoMedir(false, { lendo = true }, iniciar = "Começar a rolar")
            val palavras = io.github.andrexagris.ferramentas.logica.Textos.palavras(texto)
            FtNota("$palavras palavras: cerca de ${num(palavras / 130.0, 1)} minutos falando num ritmo calmo.")
        }
        return
    }
    ManterTelaLigada()
    val escuro = remember { odCores(claro = false) }
    val rolagem = rememberScrollState()
    val escopo = rememberCoroutineScope()
    var pausado by remember { mutableStateOf(false) }
    val pxPorPonto = androidx.compose.ui.platform.LocalDensity.current.density
    LaunchedEffect(pausado, velocidade) {
        // Quadro a quadro: desloca (pontos por segundo × densidade × tempo do quadro), sem animação por passo.
        var antes = 0L
        while (isActive && !pausado) {
            androidx.compose.runtime.withFrameNanos { agora ->
                if (antes != 0L) rolagem.dispatchRawDelta(velocidade * pxPorPonto * (agora - antes) / 1e9f)
                antes = agora
            }
            if (rolagem.value >= rolagem.maxValue && rolagem.maxValue > 0) pausado = true
        }
    }
    Box(Modifier.fillMaxSize().background(escuro.fundo)) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rolagem).clickable(role = Role.Button, onClickLabel = if (pausado) "Continuar" else "Pausar") { pausado = !pausado }
                .graphicsLayer { if (espelhar) scaleX = -1f }.padding(horizontal = OdEspacos.e5),
        ) {
            Box(Modifier.height(240.dp))
            Text(texto, style = OdTema.tipografia.ui.copy(fontSize = tamanho.sp, lineHeight = (tamanho * 1.35f).sp), color = escuro.texto, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Box(Modifier.height(480.dp))
        }
        // Linha de leitura no terço de cima.
        Box(Modifier.align(Alignment.TopCenter).padding(top = 260.dp).fillMaxWidth().height(2.dp).background(escuro.primaria.cor.copy(alpha = 0.5f)))
        Row(
            Modifier.align(Alignment.BottomCenter).padding(OdEspacos.e3).background(escuro.superficie.copy(alpha = 0.92f), RoundedCornerShape(OdRaios.total)).padding(horizontal = OdEspacos.e1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OdBotaoIcone(OdIcones.Parar, "Parar e editar", { lendo = false })
            OdBotaoIcone(FtIcones.PlayerTrackPrev, "Voltar ao início", { escopo.launch { rolagem.scrollTo(0) } })
            OdBotaoIcone(if (pausado) OdIcones.Iniciar else OdIcones.Pausar, if (pausado) "Continuar" else "Pausar", { pausado = !pausado })
            OdBotaoIcone(FtIcones.Minus, "Mais devagar", { velocidade = (velocidade - passoVelocidade(velocidade)).coerceAtLeast(10f) })
            Text("${velocidade.toInt()}", style = OdTema.tipografia.uiMedio, color = escuro.texto)
            OdBotaoIcone(FtIcones.Plus, "Mais rápido", { velocidade = (velocidade + passoVelocidade(velocidade)).coerceAtMost(600f) })
        }
    }
}

/** Passo dos botões − e + do teleprompter: fino nas velocidades baixas, maior nas altas. */
private fun passoVelocidade(v: Float): Float = when { v < 60f -> 5f; v < 200f -> 15f; else -> 40f }
