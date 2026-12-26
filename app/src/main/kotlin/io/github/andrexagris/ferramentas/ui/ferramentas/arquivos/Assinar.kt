package io.github.andrexagris.ferramentas.ui.ferramentas.arquivos

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andrexagris.ferramentas.base.Assinaturas
import io.github.andrexagris.ferramentas.base.arquivos.Arquivo
import io.github.andrexagris.ferramentas.base.arquivos.AssinaturaNaPagina
import io.github.andrexagris.ferramentas.base.arquivos.MIME_PDF
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtTituloSecao
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.opendesign.OdDialogo
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Uma assinatura posta numa página. x, y, largura: frações da página; proporcao: altura ÷ largura do desenho. */
internal data class Colocada(val id: Int, val pagina: Int, val imagem: File, val bitmap: Bitmap, val x: Float, val y: Float, val largura: Float) {
    val proporcao: Float get() = bitmap.height.toFloat() / bitmap.width
}

internal class SessaoAssinar(app: Application) : SessaoArquivos(app) {
    var miniaturas: Miniaturas? = null
    var paginas by mutableIntStateOf(0)
    var pagina by mutableIntStateOf(0)
    var aviso by mutableStateOf<String?>(null)
    val salvas = mutableStateListOf<File>().apply { addAll(Assinaturas.listar(app)) }
    val colocadas = mutableStateListOf<Colocada>()
    var escolhida by mutableStateOf<Int?>(null)
    var desenhando by mutableStateOf(false)
    private var proximo = 0

    // Traços do desenho atual, medidos na área em que o primeiro foi feito; ficam aqui para girar a tela não apagar a assinatura.
    val tracos = mutableStateListOf<List<Float>>()
    var area by mutableStateOf(IntSize.Zero)

    override suspend fun aoEntrar(a: Arquivo) {
        val info = withContext(Dispatchers.IO) { pdf.info(a.file) }
        miniaturas = Miniaturas(a.file); paginas = info.paginas; pagina = 0
        aviso = if (info.assinadoDigitalmente) "Este PDF tem assinatura digital. Na cópia assinada aqui ela perde a validade; guarde o original." else null
    }

    fun abrirSalva(f: File): Bitmap? = BitmapFactory.decodeFile(f.path)

    /** Põe a assinatura na página atual, com um tamanho que cabe nela. */
    fun colocar(f: File, proporcaoPagina: Float) {
        val b = abrirSalva(f) ?: run { erro = "Esta assinatura não abre. Desenhe outra."; return }
        val prop = b.height.toFloat() / b.width / proporcaoPagina
        val l = minOf(0.4f, 0.3f / prop)
        colocadas += Colocada(proximo, pagina, f, b, (1 - l) / 2, (0.72f).coerceAtMost(1 - l * prop), l)
        escolhida = proximo++
    }

    fun mudar(id: Int, f: (Colocada) -> Colocada) { val i = colocadas.indexOfFirst { it.id == id }; if (i >= 0) colocadas[i] = f(colocadas[i]) }

    fun confirmarDesenho() {
        val b = Assinaturas.desenhar(tracos.toList(), area.width.toFloat()) ?: return
        val f = Assinaturas.salvar(contexto, b)
        salvas.add(0, f); tracos.clear(); desenhando = false
        nova = f
    }

    /** Acabou de ser desenhada: a tela a coloca na página assim que souber a proporção dela. */
    var nova by mutableStateOf<File?>(null)

    fun apagarSalva(f: File) { f.delete(); salvas.remove(f); colocadas.removeAll { it.imagem == f } }

    fun assinar() {
        val a = entradas.firstOrNull() ?: return
        val l = colocadas.map { AssinaturaNaPagina(it.pagina, it.imagem, it.x, it.y, it.largura) }
        gerar("Assinando") { pasta, _ -> Resultado(listOf(novoArquivo(pasta, "${a.base}-assinado.pdf", MIME_PDF) { pdf.assinar(a.file, l, it) }), "PDF assinado", NOTA_CERTIFICADO) }
    }

    override fun limpar() { super.limpar(); fechar(); miniaturas = null; colocadas.clear(); escolhida = null; aviso = null }
    override fun fechar() { miniaturas?.fechar() }
}

private const val NOTA_CERTIFICADO = "É o desenho da sua assinatura, não um certificado digital (como ICP-Brasil ou gov.br). Quem recebe não consegue conferir por ele quem assinou."

@Composable
internal fun AssinarPdf() {
    val s: SessaoAssinar = viewModel()
    FtTelaArquivos(s, SO_PDF, varios = false, FtIcones.Signature, "Assinar PDF",
        "Desenhe a assinatura com o dedo uma vez, guarde e ponha em qualquer PDF. $NOTA_CERTIFICADO", "Escolher PDF") { Posicionar(s) }
    if (s.desenhando) DesenharAssinatura(s)
}

@Composable
private fun Posicionar(s: SessaoAssinar) {
    val m = s.miniaturas ?: return
    val img by produceState<Bitmap?>(null, m, s.pagina) { value = m.pagina(s.pagina, 1080) }
    val prop by produceState(1.414f, m, s.pagina) { value = m.proporcao(s.pagina) }
    var apagar by remember { mutableStateOf<File?>(null) }
    val c = OdTema.cores
    androidx.compose.runtime.LaunchedEffect(s.nova) { s.nova?.let { f -> s.nova = null; s.colocar(f, m.proporcao(s.pagina)) } }
    FtColuna {
        FtErroArquivo(s)
        s.aviso?.let { FtNota(it) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OdBotaoIcone(FtIcones.ChevronLeft, "Página anterior", { s.pagina--; s.escolhida = null }, habilitado = s.pagina > 0)
            val nesta = s.colocadas.count { it.pagina == s.pagina }
            Text("Página ${s.pagina + 1} de ${s.paginas}" + if (nesta > 0) " (assinada)" else "", Modifier.weight(1f), style = OdTema.tipografia.uiMedio, color = c.texto, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            OdBotaoIcone(FtIcones.ChevronRight, "Próxima página", { s.pagina++; s.escolhida = null }, habilitado = s.pagina < s.paginas - 1)
        }
        if (s.salvas.isEmpty()) OdBotao("Desenhar assinatura", { s.desenhando = true }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = FtIcones.Signature, navega = true)
        // A página inteira cabe na altura da tela, também com o celular deitado.
        val alto = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp - 170
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            BoxWithConstraints(Modifier.widthIn(max = (alto / prop).dp.coerceIn(200.dp, 480.dp)).fillMaxWidth().aspectRatio(1 / prop.coerceIn(0.2f, 5f)).background(Color.White).pointerInput(Unit) { detectTapGestures { s.escolhida = null } }) {
                img?.let { Image(it.asImageBitmap(), "Página ${s.pagina + 1}", Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.FillBounds) }
                val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
                s.colocadas.filter { it.pagina == s.pagina }.forEach { a -> androidx.compose.runtime.key(a.id) { AssinaturaArrastavel(s, a, w, h) } }
            }
        }
        val e = s.colocadas.firstOrNull { it.id == s.escolhida }
        if (e != null) {
            FtNota("Arraste a assinatura para o lugar e puxe o círculo do canto para mudar o tamanho.")
            FtBotoes {
                OdBotao("Menor", { s.mudar(e.id) { it.copy(largura = (it.largura / 1.15f).coerceAtLeast(MENOR)) } }, Modifier.weight(1f), icone = OdIcones.Subtrair)
                OdBotao("Maior", { s.mudar(e.id) { aumentar(it, it.largura * 1.15f, prop) } }, Modifier.weight(1f), icone = OdIcones.Somar)
                OdBotao("Tirar", { s.colocadas.remove(e); s.escolhida = null }, Modifier.weight(1f), icone = OdIcones.Lixeira)
            }
        }
        if (s.salvas.isNotEmpty()) FtTituloSecao("Suas assinaturas")
        if (s.salvas.isNotEmpty()) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
            s.salvas.toList().forEachIndexed { i, f ->
                val b = remember(f) { s.abrirSalva(f) }
                Box(Modifier.size(width = 148.dp, height = 84.dp).clip(RoundedCornerShape(OdRaios.controle)).background(Color.White)
                    .clickable(role = Role.Button, onClickLabel = "Pôr na página") { s.colocar(f, prop) }.semantics { contentDescription = "Assinatura salva ${i + 1}" }) {
                    b?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize().padding(OdEspacos.e3).padding(end = OdEspacos.e6)) }
                    // Sobre o papel branco, o ícone precisa ser escuro.
                    Box(Modifier.align(Alignment.TopEnd).size(OdMedidas.alvoToque).clickable(role = Role.Button) { apagar = f }.semantics { contentDescription = "Apagar a assinatura ${i + 1}" }, contentAlignment = Alignment.Center) {
                        Icon(OdIcones.Lixeira, null, Modifier.size(20.dp), tint = c.fundo)
                    }
                }
            }
        }
        if (s.salvas.isNotEmpty()) OdBotao("Desenhar outra", { s.desenhando = true }, Modifier.fillMaxWidth(), icone = FtIcones.Signature, navega = true)
        if (s.salvas.isNotEmpty()) OdBotao("Gerar PDF assinado", { s.assinar() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, habilitado = s.colocadas.isNotEmpty())
        if (s.salvas.isNotEmpty() && s.colocadas.isEmpty()) FtNota("Toque numa assinatura para pôr nesta página.")
        FtNota(NOTA_CERTIFICADO)
        OdBotao("Escolher outro PDF", { s.limpar() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Terciario)
    }
    apagar?.let { f ->
        OdDialogo("Apagar esta assinatura?", "Ela sai da lista e das páginas deste PDF que ainda não foi gerado. Os PDFs já assinados não mudam.", "Apagar", { s.apagarSalva(f); apagar = null }, { apagar = null }, destrutivo = true)
    }
}

private const val MENOR = 0.06f

/** Aumenta sem sair da página. */
private fun aumentar(a: Colocada, largura: Float, propPagina: Float): Colocada {
    val l = largura.coerceIn(MENOR, minOf(1f, propPagina / a.proporcao))
    val alt = l * a.proporcao / propPagina
    return a.copy(largura = l, x = a.x.coerceIn(0f, 1 - l), y = a.y.coerceIn(0f, (1 - alt).coerceAtLeast(0f)))
}

@Composable
private fun AssinaturaArrastavel(s: SessaoAssinar, a: Colocada, w: Float, h: Float) {
    val d = LocalDensity.current
    val sel = s.escolhida == a.id
    val cor = OdTema.cores.primaria.cor
    val atual by rememberUpdatedState(a)
    fun andar(dx: Float, dy: Float) = s.mudar(a.id) {
        val alt = it.largura * it.proporcao * w / h
        it.copy(x = (it.x + dx).coerceIn(0f, 1 - it.largura), y = (it.y + dy).coerceIn(0f, (1 - alt).coerceAtLeast(0f)))
    }
    val lw = with(d) { (a.largura * w).toDp() }; val lh = with(d) { (a.largura * w * a.proporcao).toDp() }
    // Área de toque de pelo menos 48 dp, mesmo com a assinatura pequena.
    Box(
        Modifier.offset(with(d) { (a.x * w).toDp() }, with(d) { (a.y * h).toDp() }).size(maxOf(lw, 48.dp), maxOf(lh, 48.dp))
            .pointerInput(a.id, w, h) { detectDragGestures(onDragStart = { s.escolhida = a.id }) { m, p -> m.consume(); andar(p.x / w, p.y / h) } }
            .pointerInput(a.id) { detectTapGestures { s.escolhida = a.id } }
            .semantics {
                contentDescription = "Assinatura na página"; selected = sel
                customActions = listOf(
                    CustomAccessibilityAction("Mover para cima") { andar(0f, -0.05f); true }, CustomAccessibilityAction("Mover para baixo") { andar(0f, 0.05f); true },
                    CustomAccessibilityAction("Mover para a esquerda") { andar(-0.05f, 0f); true }, CustomAccessibilityAction("Mover para a direita") { andar(0.05f, 0f); true },
                )
            },
    ) { Image(a.bitmap.asImageBitmap(), null, Modifier.size(lw, lh).then(if (sel) Modifier.border(1.5.dp, cor) else Modifier)) }
    if (sel) Box(
        Modifier.offset(with(d) { (a.x * w).toDp() } + lw - 24.dp, with(d) { (a.y * h).toDp() } + lh - 24.dp).size(48.dp)
            .pointerInput(a.id, w, h) { detectDragGestures { m, p -> m.consume(); val x = atual; s.mudar(a.id) { aumentar(x.copy(x = it.x, y = it.y), it.largura + p.x / w, h / w) } } },
        contentAlignment = Alignment.Center,
    ) { Box(Modifier.size(22.dp).background(cor, CircleShape).border(2.dp, Color.White, CircleShape)) }
}

/** Folha branca em tela cheia para desenhar com o dedo. */
@Composable
private fun DesenharAssinatura(s: SessaoAssinar) {
    val c = OdTema.cores
    val atual = remember { mutableStateListOf<Float>() }
    var tela by remember { mutableStateOf(IntSize.Zero) }
    Dialog({ s.desenhando = false }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false)) {
        Column(Modifier.fillMaxSize().background(c.fundo).windowInsetsPadding(WindowInsets.safeDrawing).padding(OdEspacos.e4), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Desenhe a sua assinatura", Modifier.weight(1f), style = OdTema.tipografia.uiSubtitulo, color = c.texto)
                OdBotaoIcone(OdIcones.Fechar, "Fechar sem salvar", { s.desenhando = false })
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.fillMaxSize().clip(RoundedCornerShape(OdRaios.painel)).background(Color.White).onSizeChanged { tela = it; if (s.tracos.isEmpty()) s.area = it }
                        .semantics { contentDescription = "Área para assinar com o dedo" }
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val ch = awaitPointerEvent().changes.firstOrNull() ?: continue
                                    val p = paraArea(ch.position, tela, s.area)
                                    if (ch.pressed) { atual.add(p.x); atual.add(p.y); ch.consume() }
                                    else if (atual.isNotEmpty()) { s.tracos.add(atual.toList()); atual.clear() }
                                }
                            }
                        },
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val e = escala(tela, s.area)
                        drawLine(Color.LightGray, Offset(size.width * 0.06f, size.height * 0.7f), Offset(size.width * 0.94f, size.height * 0.7f), 1.dp.toPx())
                        (s.tracos + listOf(atual.toList())).forEach { t ->
                            if (t.isNotEmpty()) drawPath(Assinaturas.caminho(t) { x, y -> x * e to y * e }.asComposePath(), Color.Black,
                                style = Stroke(s.area.width * Assinaturas.GROSSURA * e, cap = StrokeCap.Round, join = StrokeJoin.Round))
                        }
                    }
                    if (s.tracos.isEmpty() && atual.isEmpty()) Text("Assine aqui com o dedo", Modifier.align(Alignment.Center), style = OdTema.tipografia.ui, color = Color.DarkGray)
                }
            }
            FtNota("Deite o celular para ter mais espaço. Fica guardada só neste aparelho e no backup que você fizer.")
            Row(horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2), verticalAlignment = Alignment.CenterVertically) {
                OdBotaoIcone(FtIcones.ArrowBackUp, "Desfazer o último traço", { s.tracos.removeAt(s.tracos.lastIndex) }, habilitado = s.tracos.isNotEmpty())
                OdBotao("Limpar", { s.tracos.clear(); s.area = tela }, Modifier.weight(1f), habilitado = s.tracos.isNotEmpty())
                OdBotao("Salvar", { s.confirmarDesenho() }, Modifier.weight(1f), tipo = OdTipoBotao.Primario, habilitado = s.tracos.isNotEmpty())
            }
        }
    }
}

/** Depois de girar a tela, o que já foi desenhado aparece inteiro, sem esticar. */
private fun escala(tela: IntSize, area: IntSize): Float = if (area.width == 0 || area.height == 0 || tela.width == 0) 1f else minOf(tela.width.toFloat() / area.width, tela.height.toFloat() / area.height)
private fun paraArea(p: Offset, tela: IntSize, area: IntSize) = escala(tela, area).let { Offset(p.x / it, p.y / it) }
