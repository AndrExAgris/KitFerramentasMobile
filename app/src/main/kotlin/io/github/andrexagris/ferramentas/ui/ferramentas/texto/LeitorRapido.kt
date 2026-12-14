package io.github.andrexagris.ferramentas.ui.ferramentas.texto

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
 * O texto vem colado, de um .txt ou de um PDF (só PDFs com texto; digitalizados precisam do OCR antes).
 * Embaixo, a caixa com o trecho em volta mostra o progresso (o lido fica apagado, a palavra atual marcada);
 * tocar numa palavra da caixa começa dali.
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
    var carregando by remember { mutableStateOf(false) }
    val palavras = remember(texto) { LeitorRapido.palavras(texto) }
    var i by remember { mutableIntStateOf(0) }
    // A posição guardada chega do DataStore depois da primeira composição: aplica uma vez só, antes de qualquer toque.
    var restaurado by remember { mutableStateOf(false) }
    LaunchedEffect(posicao, palavras) {
        if (!restaurado && posicao > 0f && palavras.isNotEmpty()) { i = posicao.toInt(); restaurado = true }
        i = i.coerceIn(0, (palavras.size - 1).coerceAtLeast(0))
    }
    fun irPara(k: Int) { restaurado = true; i = k; posicao = k.toFloat() }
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

    FtColuna {
        if (palavras.isEmpty()) {
            FtCampo(texto, { texto = it }, "Texto", linhas = 6)
            Row(horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                OdBotao("Colar", { area.getText()?.text?.let { texto = it; irPara(0) } }, Modifier.weight(1f), icone = FtIcones.Clipboard)
                OdBotao("Abrir arquivo", { abrir.launch(arrayOf("text/plain", "application/pdf")) }, Modifier.weight(1f), icone = FtIcones.FileText, carregando = carregando)
            }
            return@FtColuna
        }
        val p = palavras[i.coerceIn(0, palavras.lastIndex)]
        // A palavra, com a letra de foco na cor de destaque, sempre no mesmo ponto da tela.
        FtPainel {
            Box(Modifier.fillMaxWidth().heightIn(min = (tamanho * 2.6f).dp), contentAlignment = Alignment.Center) {
                PalavraFocada(p.texto, tamanho)
            }
            LinearProgressIndicator(progress = { (i + 1f) / palavras.size }, modifier = Modifier.fillMaxWidth(), color = OdTema.cores.primaria.cor, trackColor = OdTema.cores.superficieDesabilitada)
            Text(
                "Palavra ${i + 1} de ${palavras.size} · faltam ${formatarDuracao(LeitorRapido.restanteMs(palavras, i, ppm.toInt()))}",
                style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            OdBotaoIcone(FtIcones.PlayerTrackPrev, "Voltar ao início", { irPara(0) })
            OdBotaoIcone(FtIcones.PlayerSkipBack, "Voltar uma frase", { irPara(LeitorRapido.inicioDaFrase(palavras, i)) })
            OdBotao(if (lendo) "Pausar" else if (i > 0 && i < palavras.lastIndex) "Continuar" else "Ler", {
                if (!lendo && i >= palavras.lastIndex) irPara(0)
                restaurado = true
                lendo = !lendo
            }, tipo = OdTipoBotao.Primario, icone = if (lendo) OdIcones.Pausar else OdIcones.Iniciar)
            OdBotaoIcone(FtIcones.Minus, "Mais devagar", { ppm = (ppm - 25f).coerceAtLeast(100f) })
            OdBotaoIcone(FtIcones.Plus, "Mais rápido", { ppm = (ppm + 25f).coerceAtMost(1000f) })
        }
        FtDeslizante("Velocidade", ppm, { ppm = (it / 25f).toInt() * 25f }, 100f..1000f, "${ppm.toInt()} palavras por minuto")
        FtDeslizante("Tamanho da letra", tamanho, { tamanho = it.toInt().toFloat() }, 24f..72f, "${tamanho.toInt()}")
        CaixaProgresso(palavras, i) { k -> irPara(k) }
        FtNota("Toque numa palavra da caixa para começar dali. A posição fica guardada para a próxima vez.")
        if (!lendo) {
            FtCampo(texto, { texto = it }, "Texto", linhas = 4)
            Row(horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                OdBotao("Colar", { area.getText()?.text?.let { texto = it; irPara(0) } }, Modifier.weight(1f), icone = FtIcones.Clipboard)
                OdBotao("Abrir arquivo", { abrir.launch(arrayOf("text/plain", "application/pdf")) }, Modifier.weight(1f), icone = FtIcones.FileText, carregando = carregando)
            }
        }
    }
}

/** A palavra com a letra de foco alinhada ao centro da tela (o resto se distribui dos dois lados). */
@Composable
private fun PalavraFocada(palavra: String, tamanho: Float) {
    val k = LeitorRapido.foco(palavra)
    val estilo = OdTema.tipografia.ui.copy(fontSize = tamanho.sp, lineHeight = (tamanho * 1.2f).sp, fontWeight = FontWeight.SemiBold)
    val cor = OdTema.cores.texto
    val destaque = OdTema.cores.primaria.texto
    Row(Modifier.fillMaxWidth().semantics { contentDescription = palavra; liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
        Text(palavra.take(k), Modifier.weight(1f), style = estilo.copy(textAlign = androidx.compose.ui.text.style.TextAlign.End), color = cor, maxLines = 1, softWrap = false)
        Text(palavra.substring(k, (k + 1).coerceAtMost(palavra.length)), style = estilo, color = destaque, maxLines = 1)
        Text(palavra.drop(k + 1), Modifier.weight(1f), style = estilo, color = cor, maxLines = 1, softWrap = false)
    }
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
        }
            // Junta palavras partidas no fim da linha ("pala-\nvra").
            .replace(Regex("(\\p{L})-\\r?\\n(\\p{Ll})"), "$1$2")
    } else {
        c.contentResolver.openInputStream(uri).use { it!!.readBytes() }.toString(Charsets.UTF_8)
    }
}

