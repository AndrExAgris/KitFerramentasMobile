package io.github.andrexagris.ferramentas.ui.ferramentas.camera

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas as TelaAndroid
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andrexagris.ferramentas.base.ControleCamera
import io.github.andrexagris.ferramentas.base.VistaCamera
import io.github.andrexagris.ferramentas.base.arquivos.Imagens
import io.github.andrexagris.ferramentas.base.arquivos.MIME_PDF
import io.github.andrexagris.ferramentas.base.arquivos.Ocr
import io.github.andrexagris.ferramentas.base.arquivos.Papel
import io.github.andrexagris.ferramentas.base.arquivos.Recebidos
import io.github.andrexagris.ferramentas.base.arquivos.copiarParaOApp
import io.github.andrexagris.ferramentas.base.arquivos.realcar
import io.github.andrexagris.ferramentas.base.copiarTexto
import io.github.andrexagris.ferramentas.logica.Documento
import io.github.andrexagris.ferramentas.logica.Ponto
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.FtTituloSecao
import io.github.andrexagris.ferramentas.ui.ferramentas.FtVerTambem
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalAbrirFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.ferramentas.ui.ferramentas.arquivos.FtErroArquivo
import io.github.andrexagris.ferramentas.ui.ferramentas.arquivos.FtResultadoArquivos
import io.github.andrexagris.ferramentas.ui.ferramentas.arquivos.FtTrabalhando
import io.github.andrexagris.ferramentas.ui.ferramentas.arquivos.Previa
import io.github.andrexagris.ferramentas.ui.ferramentas.arquivos.Resultado
import io.github.andrexagris.ferramentas.ui.ferramentas.arquivos.SO_IMAGEM
import io.github.andrexagris.ferramentas.ui.ferramentas.arquivos.SessaoArquivos
import io.github.andrexagris.ferramentas.ui.ferramentas.arquivos.novoArquivo
import io.github.andrexagris.ferramentas.ui.ferramentas.arquivos.rememberEscolher
import io.github.andrexagris.ferramentas.ui.ferramentas.com
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.opendesign.OdDialogo
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import kotlin.math.hypot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Páginas já recortadas ficam em arquivo e a foto em ajuste fica aqui: girar a tela não perde o documento. */
internal class SessaoScanner(app: Application) : SessaoArquivos(app) {
    /** Foto à espera do ajuste dos cantos (em pixels da foto) antes de virar página. */
    var foto by mutableStateOf<Bitmap?>(null)
    val cantos = mutableStateListOf<Ponto>()
    var achou by mutableStateOf(false)

    private suspend fun ajustar(b: Bitmap) {
        val achados = withContext(Dispatchers.Default) { acharFolha(b) }
        achou = achados != null
        cantos.clear()
        cantos += achados ?: run {
            val mx = b.width * 0.1; val my = b.height * 0.1
            listOf(Ponto(mx, my), Ponto(b.width - mx, my), Ponto(b.width - mx, b.height - my), Ponto(mx, b.height - my))
        }
        foto = b
    }

    fun fotografada(b: Bitmap?) { if (b == null) erro = "Não deu para fotografar. Tente de novo." else executar("Procurando a folha") { _ -> ajustar(b) } }

    fun escolhida(u: Uri) = executar("Abrindo a foto") { _ ->
        val a = copiarParaOApp(contexto, u, pasta, SO_IMAGEM)
        try { ajustar(withContext(Dispatchers.IO) { Imagens.abrir(contexto, a.file, maxLado = 4000) }) } finally { a.file.delete() }
    }

    fun adicionar() {
        val b = foto ?: return
        val pontos = cantos.toList()
        executar("Endireitando a página") { _ ->
            entradas += withContext(Dispatchers.Default) {
                val reta = endireitar(b, pontos)
                val pagina = realcar(reta); reta.recycle()
                novoArquivo(pasta, "pagina.jpg", "image/jpeg") { it.writeBytes(Imagens.paraJpeg(pagina, 90)) }.also { pagina.recycle() }
            }
            foto = null
        }
    }

    fun gerarPdf() {
        val folhas = entradas.map { it.file }
        val nome = "documento-" + java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm"))
        gerar("Montando o PDF") { pasta, passo -> Resultado(listOf(novoArquivo(pasta, "$nome.pdf", MIME_PDF) { pdf.deImagens(folhas, Papel.A4, it, passo) }), "PDF pronto", "${folhas.size} ${if (folhas.size == 1) "página" else "páginas"} em A4.") }
    }

    override fun limpar() { super.limpar(); foto = null }
}

@Composable
internal fun ScannerDocumentos() {
    val c = LocalContext.current
    val s: SessaoScanner = viewModel()
    val controle = remember { ControleCamera() }
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) s.escolhida(u) }
    var descartar by remember { mutableStateOf(false) }
    val atual = s.foto
    val resultado = s.resultado
    BackHandler(s.trabalho != null || resultado != null || atual != null || s.entradas.isNotEmpty()) {
        when { s.trabalho != null -> s.cancelar(); resultado != null -> s.resultado = null; atual != null -> s.foto = null; else -> descartar = true }
    }
    when {
        s.trabalho != null -> FtTrabalhando(s)
        resultado != null -> FtResultadoArquivos(s, resultado)
        atual != null -> FtColuna {
            AjusteCantos(atual, s.cantos)
            FtNota(if (s.achou) "A folha foi encontrada. Arraste os cantos se precisar acertar." else "Não deu para achar a folha sozinho. Arraste os cantos até os da folha.")
            FtBotoes {
                OdBotao("Tirar de novo", { s.foto = null }, Modifier.weight(1f))
                OdBotao("Adicionar página", { s.adicionar() }, Modifier.weight(1f), tipo = OdTipoBotao.Primario)
            }
        }
        else -> FtColuna {
            FtErroArquivo(s)
            Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f)) { VistaCamera(Modifier.fillMaxSize(), controle = controle, comCaptura = true) }
            FtBotoes {
                OdBotao("Fotografar página", { capturar(c, controle) { s.fotografada(it) } }, Modifier.weight(1f), tipo = OdTipoBotao.Primario, icone = FtIcones.Camera)
                OdBotao("Usar uma foto", { galeria.launch(arrayOf("image/*")) }, Modifier.weight(1f), icone = FtIcones.Photo, navega = true)
            }
            if (s.entradas.isNotEmpty()) {
                FtTituloSecao(if (s.entradas.size == 1) "1 página" else "${s.entradas.size} páginas")
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                    s.entradas.toList().forEachIndexed { i, a ->
                        Column(Modifier.width(104.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Previa(a, Modifier.height(136.dp))
                            OdBotaoIcone(OdIcones.Lixeira, "Tirar a página ${i + 1}", { s.tirar(a) })
                        }
                    }
                }
                OdBotao("Gerar PDF", { s.gerarPdf() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = FtIcones.FileTypePdf)
            }
            FtNota("Fotografe o documento de cima, sobre um fundo escuro e com boa luz. Depois de cada foto, confira os cantos da folha: a página sai recortada, endireitada e em A4.")
            FtVerTambem("arquivos.organizar", "arquivos.extrair", "camera.ocr")
        }
    }
    if (descartar) OdDialogo("Descartar as páginas?", "O documento digitalizado ainda não foi salvo.", "Descartar", { descartar = false; s.limpar() }, { descartar = false }, destrutivo = true)
}

internal class SessaoOcr(app: Application) : SessaoArquivos(app) {
    var texto by mutableStateOf<String?>(null)

    fun ler(b: Bitmap?) { if (b == null) erro = "Não deu para fotografar. Tente de novo." else executar("Lendo o texto") { _ -> reconhecer(b) } }

    fun dosArquivos() = executar("Lendo o texto") { _ ->
        val l = entradas.toList(); entradas.clear()
        val partes = l.map { a -> withContext(Dispatchers.IO) { Imagens.abrir(contexto, a.file, maxLado = 3000) }.let { b -> lerUma(b) }.also { a.file.delete() } }
        concluir(partes.filter { it.isNotBlank() }.joinToString("\n\n"))
    }

    private suspend fun lerUma(b: Bitmap) = withContext(Dispatchers.Default) { try { Ocr(contexto).use { it.reconhecer(b) } } finally { b.recycle() } }
    private suspend fun reconhecer(b: Bitmap) = concluir(lerUma(b))
    private fun concluir(t: String) { if (t.isBlank()) erro = "Nenhum texto reconhecido. Aproxime, use mais luz ou uma imagem mais nítida." else texto = t }
}

@Composable
internal fun TelaOcr() {
    val c = LocalContext.current
    val s: SessaoOcr = viewModel()
    val controle = remember { ControleCamera() }
    val toasts = LocalToasts.current
    val abrir = LocalAbrirFerramenta.current
    val galeria = rememberEscolher(s, SO_IMAGEM, varios = true)
    LaunchedEffect(Unit) { if (s.texto == null) s.receber(SO_IMAGEM) }
    LaunchedEffect(s.entradas.size, s.trabalho) { if (s.entradas.isNotEmpty() && s.trabalho == null) s.dosArquivos() }
    val t = s.texto
    BackHandler(s.trabalho != null || t != null) { if (s.trabalho != null) s.cancelar() else s.texto = null }
    when {
        s.trabalho != null -> FtTrabalhando(s)
        t != null -> FtColuna {
            FtPainel { SelectionContainer { Text(t, style = OdTema.tipografia.ui, color = OdTema.cores.texto) } }
            FtBotoes {
                OdBotao("Copiar", { copiarTexto(c, t); toasts.mostrar("Texto copiado.") }, Modifier.weight(1f), tipo = OdTipoBotao.Primario)
                OdBotao("Nova foto", { s.texto = null }, Modifier.weight(1f))
            }
            OdBotao("Extrair telefones, datas, CPF…", { Recebidos.pacote.value = Recebidos.Pacote(texto = t); abrir("arquivos.extrair") }, Modifier.fillMaxWidth(), icone = FtIcones.FileSearch, navega = true)
            FtNota("O reconhecimento pode trocar letras parecidas. Confira números antes de usar.")
        }
        else -> FtColuna {
            FtErroArquivo(s)
            Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f)) { VistaCamera(Modifier.fillMaxSize(), controle = controle, comCaptura = true) }
            FtBotoes {
                OdBotao("Fotografar", { capturar(c, controle) { s.ler(it) } }, Modifier.weight(1f), tipo = OdTipoBotao.Primario, icone = FtIcones.Camera)
                OdBotao("Usar uma foto", galeria, Modifier.weight(1f), icone = FtIcones.Photo, navega = true)
            }
            FtNota("Reconhece texto impresso em português, tudo no aparelho (Tesseract). Fotografe reto, com o texto ocupando a tela e boa luz.")
        }
    }
}

/** Luminância reduzida (lado maior até 256 px) para achar a folha rápido. Devolve os cantos em pixels da foto. */
private fun acharFolha(foto: Bitmap): List<Ponto>? {
    val e = minOf(1f, 256f / maxOf(foto.width, foto.height))
    val w = (foto.width * e).toInt().coerceAtLeast(8); val h = (foto.height * e).toInt().coerceAtLeast(8)
    val px = IntArray(w * h).also { foto.scale(w, h).getPixels(it, 0, w, 0, 0, w, h) }
    val lum = IntArray(w * h) { val c = px[it]; ((c shr 16 and 0xFF) * 299 + (c shr 8 and 0xFF) * 587 + (c and 0xFF) * 114) / 1000 }
    return Documento.detectar(lum, w, h)?.map { Ponto(it.x / e, it.y / e) }
}

/** Recorta a folha pelos 4 cantos e endireita a perspectiva (lado maior até 2000 px). */
private fun endireitar(foto: Bitmap, cantos: List<Ponto>): Bitmap {
    val (l, a) = Documento.tamanho(cantos)
    val e = minOf(1f, 2000f / maxOf(l, a))
    val lw = (l * e).toInt().coerceAtLeast(1); val ah = (a * e).toInt().coerceAtLeast(1)
    val src = Documento.ordenar(cantos).flatMap { listOf(it.x.toFloat(), it.y.toFloat()) }.toFloatArray()
    val dst = floatArrayOf(0f, 0f, lw.toFloat(), 0f, lw.toFloat(), ah.toFloat(), 0f, ah.toFloat())
    val m = Matrix().apply { setPolyToPoly(src, 0, dst, 0, 4) }
    return createBitmap(lw, ah).also { TelaAndroid(it).drawBitmap(foto, m, Paint(Paint.FILTER_BITMAP_FLAG)) }
}

/** Foto com os 4 cantos arrastáveis (toque perto de um canto e arraste). cantos em pixels da foto. */
@Composable
private fun AjusteCantos(foto: Bitmap, cantos: androidx.compose.runtime.snapshots.SnapshotStateList<Ponto>) {
    val cor = OdTema.cores.primaria.cor
    val alcance = with(androidx.compose.ui.platform.LocalDensity.current) { 48.dp.toPx() }
    Box(Modifier.fillMaxWidth().aspectRatio(foto.width.toFloat() / foto.height)) {
        Image(foto.asImageBitmap(), "Foto da página", Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize().pointerInput(foto) {
            var arrastando = -1
            detectDragGestures(
                onDragStart = { o ->
                    val e = size.width.toFloat() / foto.width
                    arrastando = cantos.indices.minByOrNull { val p = cantos[it]; hypot(p.x * e - o.x, p.y * e - o.y) }
                        ?.takeIf { val p = cantos[it]; hypot(p.x * e - o.x, p.y * e - o.y) <= alcance } ?: -1
                },
                onDragEnd = { arrastando = -1 },
            ) { mudanca, d ->
                if (arrastando < 0) return@detectDragGestures
                mudanca.consume()
                val e = size.width.toFloat() / foto.width
                val p = cantos[arrastando]
                cantos[arrastando] = Ponto((p.x + d.x / e).coerceIn(0.0, foto.width.toDouble()), (p.y + d.y / e).coerceIn(0.0, foto.height.toDouble()))
            }
        }) {
            val e = size.width / foto.width
            val pts = cantos.map { Offset((it.x * e).toFloat(), (it.y * e).toFloat()) }
            if (pts.size == 4) {
                for (i in 0 until 4) drawLine(cor, pts[i], pts[(i + 1) % 4], strokeWidth = 3.dp.toPx())
                pts.forEach { drawCircle(cor, 12.dp.toPx(), it, style = Stroke(3.dp.toPx())) }
            }
        }
    }
}
