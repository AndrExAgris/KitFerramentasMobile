package io.github.andrexagris.ferramentas.ui.ferramentas.texto

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.andrexagris.ferramentas.base.ManterTelaLigada
import io.github.andrexagris.ferramentas.base.formatarDuracao
import io.github.andrexagris.ferramentas.dados.rememberAjusteFloat
import io.github.andrexagris.ferramentas.dados.rememberTextoSalvo
import io.github.andrexagris.ferramentas.logica.LeitorRapido
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtDeslizante
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import io.github.andrexagris.opendesign.OdTipoToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * Leitor rápido (RSVP): uma palavra por vez, no centro, na velocidade escolhida (100 a 1.000 palavras por minuto).
 * Esta tela é a de configuração: texto (colado, .txt ou PDF com texto), velocidade e tamanho da letra, com a palavra
 * atual como prévia, e a caixa de progresso (tocar numa palavra começa dali). O play abre a tela de leitura própria,
 * de fundo escuro, com a palavra grande no centro e os controles embaixo.
 */

/** Palavras mostradas na caixa de progresso de cada lado da atual (o texto inteiro seria pesado a cada palavra). */
private const val JANELA = 120

@Composable
internal fun LeitorRapidoTela() {
    val c = LocalContext.current
    val toasts = LocalToasts.current
    val escopo = rememberCoroutineScope()
    val area = LocalClipboardManager.current
    var texto by rememberTextoSalvo("texto.leitor-rapido.texto", "Cole aqui um texto, ou abra um arquivo .txt ou PDF. As palavras aparecem uma por vez no centro da tela, e os olhos não precisam correr pela linha.")
    var ppm by rememberAjusteFloat("texto.leitor-rapido.ppm", 300f)
    var tamanho by rememberAjusteFloat("texto.leitor-rapido.tamanho", 40f)
    var posicao by rememberAjusteFloat("texto.leitor-rapido.posicao", 0f) // índice da palavra, guardado entre aberturas
    var lendo by remember { mutableStateOf(false) }
    var naLeitura by remember { mutableStateOf(false) }
    var carregando by remember { mutableStateOf(false) }
    val palavras = remember(texto) { LeitorRapido.palavras(texto) }
    var i by remember { mutableIntStateOf(0) }
    // A posição guardada chega do DataStore depois da primeira composição: aplica uma vez só, antes de qualquer toque.
    var restaurado by remember { mutableStateOf(false) }
    LaunchedEffect(posicao, palavras) {
        if (!restaurado && posicao > 0f && palavras.isNotEmpty()) { i = posicao.toInt(); restaurado = true }
        i = i.coerceIn(0, (palavras.size - 1).coerceAtLeast(0))
    }
    fun irPara(k: Int) { restaurado = true; i = k.coerceIn(0, (palavras.size - 1).coerceAtLeast(0)); posicao = i.toFloat() }
    val ppmAtual by rememberUpdatedState(ppm.toInt())

    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        carregando = true
        escopo.launch {
            val r = withContext(Dispatchers.IO) { runCatching { lerArquivo(c, uri) } }
            carregando = false
            r.onSuccess { t ->
                if (t.isBlank()) toasts.mostrar("O arquivo não tem texto. PDF digitalizado? Use o OCR da Câmera antes.", OdTipoToast.Erro)
                else { texto = t; irPara(0); toasts.mostrar("Texto carregado.") }
            }.onFailure { toasts.mostrar("Não deu para ler o arquivo. Tente um .txt ou um PDF com texto.", OdTipoToast.Erro) }
        }
    }

    // Avança palavra por palavra enquanto lê; guarda a posição para continuar depois.
    LaunchedEffect(lendo, palavras) {
        while (lendo && i < palavras.size) {
            delay(LeitorRapido.duracaoMs(palavras[i].texto, ppmAtual))
            if (i + 1 >= palavras.size) { lendo = false; break }
            i++
        }
        if (restaurado) posicao = i.toFloat()
    }
    if (lendo) ManterTelaLigada()

    fun comecar() {
        if (i >= palavras.lastIndex) irPara(0)
        restaurado = true
        naLeitura = true
        lendo = true
    }

    if (naLeitura && palavras.isNotEmpty()) {
        TelaLeitura(
            palavras = palavras, i = i.coerceIn(0, palavras.lastIndex), tamanho = tamanho, ppm = ppm.toInt(), lendo = lendo,
            aoAlternar = { if (!lendo && i >= palavras.lastIndex) irPara(0); restaurado = true; lendo = !lendo },
            aoVoltar = { irPara(LeitorRapido.inicioDaFrase(palavras, i)) },
            aoAvancar = { irPara(LeitorRapido.proximaFrase(palavras, i)) },
            aoMudarPpm = { ppm = it.coerceIn(100f, 1000f) },
            aoFechar = { lendo = false; naLeitura = false },
        )
    }

    FtColuna {
        if (palavras.isEmpty()) {
            FtCampo(texto, { texto = it }, "Texto", linhas = 6)
            BotoesTexto(carregando, { area.getText()?.text?.let { texto = it; irPara(0) } }, { abrir.launch(arrayOf("text/plain", "application/pdf")) })
            return@FtColuna
        }
        val p = palavras[i.coerceIn(0, palavras.lastIndex)]
        // Prévia: a palavra em que a leitura começa, no tamanho escolhido.
        FtPainel(titulo = "Prévia") {
            Box(Modifier.fillMaxWidth().heightIn(min = (tamanho * 2.6f).dp), contentAlignment = Alignment.Center) {
                PalavraCentral(p.texto, tamanho, OdTema.cores.texto)
            }
            LinearProgressIndicator(progress = { (i + 1f) / palavras.size }, modifier = Modifier.fillMaxWidth(), color = OdTema.cores.primaria.cor, trackColor = OdTema.cores.superficieDesabilitada)
            Text(
                "Palavra ${i + 1} de ${palavras.size} · faltam ${formatarDuracao(LeitorRapido.restanteMs(palavras, i, ppm.toInt()))}",
                style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2), verticalAlignment = Alignment.CenterVertically) {
            OdBotaoIcone(FtIcones.PlayerTrackPrev, "Voltar ao início", { irPara(0) })
            OdBotao(
                if (i > 0 && i < palavras.lastIndex) "Continuar a leitura" else "Ler", { comecar() }, Modifier.weight(1f),
                tipo = OdTipoBotao.Primario, icone = OdIcones.Iniciar, navega = true,
            )
        }
        FtDeslizante("Velocidade", ppm, { ppm = (it / 25f).toInt() * 25f }, 100f..1000f, "${ppm.toInt()} palavras por minuto")
        FtDeslizante("Tamanho da letra", tamanho, { tamanho = it.toInt().toFloat() }, 24f..72f, "${tamanho.toInt()}")
        CaixaProgresso(palavras, i) { k -> irPara(k) }
        FtNota("Toque numa palavra da caixa para começar dali. A posição fica guardada para a próxima vez.")
        FtCampo(texto, { texto = it }, "Texto", linhas = 4)
        BotoesTexto(carregando, { area.getText()?.text?.let { texto = it; irPara(0) } }, { abrir.launch(arrayOf("text/plain", "application/pdf")) })
    }
}

@Composable
private fun BotoesTexto(carregando: Boolean, aoColar: () -> Unit, aoAbrir: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
        OdBotao("Colar", aoColar, Modifier.weight(1f), icone = FtIcones.Clipboard)
        OdBotao("Abrir arquivo", aoAbrir, Modifier.weight(1f), icone = FtIcones.FileText, carregando = carregando, navega = true)
    }
}

/**
 * Tela de leitura: tela cheia, fundo escuro, a palavra grande exatamente no centro. Embaixo, o progresso, voltar uma
 * frase, ler/pausar, avançar uma frase e a velocidade. Tocar na palavra também pausa e continua. Voltar fecha.
 */
@Composable
private fun TelaLeitura(
    palavras: List<LeitorRapido.Palavra>,
    i: Int,
    tamanho: Float,
    ppm: Int,
    lendo: Boolean,
    aoAlternar: () -> Unit,
    aoVoltar: () -> Unit,
    aoAvancar: () -> Unit,
    aoMudarPpm: (Float) -> Unit,
    aoFechar: () -> Unit,
) {
    Dialog(onDismissRequest = aoFechar, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val cores = OdTema.cores
        Column(
            Modifier.fillMaxSize().background(cores.fundo).windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = OdEspacos.e4, vertical = OdEspacos.e2),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Palavra ${i + 1} de ${palavras.size} · faltam ${formatarDuracao(LeitorRapido.restanteMs(palavras, i, ppm))}",
                    Modifier.weight(1f), style = OdTema.tipografia.uiPequeno, color = cores.texto2,
                )
                OdBotaoIcone(OdIcones.Fechar, "Fechar a leitura", aoFechar, navega = true)
            }
            Box(
                Modifier.weight(1f).fillMaxWidth()
                    .clickable(interactionSource = null, indication = null, onClickLabel = if (lendo) "Pausar" else "Ler", onClick = aoAlternar),
                contentAlignment = Alignment.Center,
            ) {
                PalavraCentral(palavras[i].texto, tamanho, cores.texto)
            }
            LinearProgressIndicator(progress = { (i + 1f) / palavras.size }, modifier = Modifier.fillMaxWidth(), color = cores.primaria.cor, trackColor = cores.superficieDesabilitada)
            Row(
                Modifier.fillMaxWidth().padding(top = OdEspacos.e3),
                horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
            ) {
                OdBotaoIcone(FtIcones.PlayerSkipBack, "Voltar uma frase", aoVoltar)
                OdBotao(if (lendo) "Pausar" else "Ler", aoAlternar, tipo = OdTipoBotao.Primario, icone = if (lendo) OdIcones.Pausar else OdIcones.Iniciar)
                OdBotaoIcone(FtIcones.PlayerSkipForward, "Avançar uma frase", aoAvancar)
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = OdEspacos.e2),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                OdBotaoIcone(FtIcones.Minus, "Mais devagar", { aoMudarPpm(ppm - 25f) })
                Text("$ppm palavras por minuto", Modifier.padding(horizontal = OdEspacos.e3), style = OdTema.tipografia.ui, color = cores.texto)
                OdBotaoIcone(FtIcones.Plus, "Mais rápido", { aoMudarPpm(ppm + 25f) })
            }
        }
    }
}

/**
 * A palavra exatamente centralizada (na horizontal e, com a altura de linha aparada, na vertical), com a letra de foco
 * na cor de destaque. Palavra que não cabe na largura quebra e continua na linha de baixo: nunca é cortada.
 */
@Composable
private fun PalavraCentral(palavra: String, tamanho: Float, cor: androidx.compose.ui.graphics.Color) {
    val k = LeitorRapido.foco(palavra)
    val destaque = OdTema.cores.primaria.texto
    val texto = remember(palavra, destaque) {
        buildAnnotatedString {
            append(palavra.take(k))
            withStyle(SpanStyle(color = destaque)) { append(palavra.substring(k, (k + 1).coerceAtMost(palavra.length))) }
            append(palavra.drop(k + 1))
        }
    }
    val estilo = OdTema.tipografia.ui.copy(
        fontSize = tamanho.sp, lineHeight = (tamanho * 1.2f).sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both),
        lineBreak = LineBreak.Simple, hyphens = Hyphens.None,
    )
    Text(
        texto, Modifier.semantics { contentDescription = palavra; liveRegion = LiveRegionMode.Polite },
        style = estilo, color = cor, softWrap = true,
    )
}

/** Trecho em volta da palavra atual: o que já foi lido fica apagado, a atual marcada. Toque numa palavra para ir até ela. */
@Composable
private fun CaixaProgresso(palavras: List<LeitorRapido.Palavra>, atual: Int, aoEscolher: (Int) -> Unit) {
    val ini = (atual - JANELA).coerceAtLeast(0)
    val fim = (atual + JANELA).coerceAtMost(palavras.lastIndex)
    val cores = OdTema.cores
    // Monta o trecho e guarda onde cada palavra começa nele.
    val (trecho, inicios) = remember(palavras, atual) {
        val inicios = IntArray(fim - ini + 1)
        val t = buildAnnotatedString {
            if (ini > 0) append("… ")
            for (k in ini..fim) {
                inicios[k - ini] = length
                when {
                    k < atual -> withStyle(SpanStyle(color = cores.textoDesabilitado)) { append(palavras[k].texto) }
                    k == atual -> withStyle(SpanStyle(color = cores.primaria.fundoTexto, background = cores.primaria.fundo, fontWeight = FontWeight.Bold)) { append(palavras[k].texto) }
                    else -> withStyle(SpanStyle(color = cores.texto)) { append(palavras[k].texto) }
                }
                append(' ')
            }
            if (fim < palavras.lastIndex) append("…")
        }
        t to inicios
    }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val rolagem = rememberScrollState()
    // Mantém a palavra atual visível, no terço de cima da caixa.
    LaunchedEffect(atual, layout) {
        val l = layout ?: return@LaunchedEffect
        val off = inicios[atual - ini]
        val y = l.getLineTop(l.getLineForOffset(off)).toInt()
        rolagem.scrollTo((y - 60).coerceAtLeast(0))
    }
    Column(
        Modifier.fillMaxWidth().height(200.dp).background(cores.superficie, RoundedCornerShape(OdRaios.controle))
            .padding(OdEspacos.e3).verticalScroll(rolagem),
    ) {
        Text(
            trecho, style = OdTema.tipografia.ui, onTextLayout = { layout = it },
            modifier = Modifier.pointerInput(trecho) {
                detectTapGestures { pos ->
                    val l = layout ?: return@detectTapGestures
                    val off = l.getOffsetForPosition(pos)
                    val k = inicios.indexOfLast { it <= off }.coerceAtLeast(0)
                    aoEscolher(ini + k)
                }
            },
        )
    }
}

/** Lê um .txt ou o texto de um PDF (PDFBox para Android). */
private fun lerArquivo(c: Context, uri: Uri): String {
    val tipo = c.contentResolver.getType(uri) ?: ""
    val ePdf = tipo == "application/pdf" || uri.toString().endsWith(".pdf", ignoreCase = true)
    return if (ePdf) {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(c.applicationContext)
        c.contentResolver.openInputStream(uri).use { ent ->
            com.tom_roush.pdfbox.pdmodel.PDDocument.load(ent).use { doc ->
                com.tom_roush.pdfbox.text.PDFTextStripper().getText(doc)
            }
        } // as palavras partidas no fim da linha são juntadas em LeitorRapido.palavras
    } else {
        c.contentResolver.openInputStream(uri).use { it!!.readBytes() }.toString(Charsets.UTF_8)
    }
}

