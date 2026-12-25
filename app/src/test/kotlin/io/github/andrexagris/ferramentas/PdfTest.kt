package io.github.andrexagris.ferramentas

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionGoTo
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitDestination
import com.tom_roush.pdfbox.rendering.PDFRenderer
import com.tom_roush.pdfbox.text.PDFTextStripper
import io.github.andrexagris.ferramentas.base.arquivos.AssinaturaNaPagina
import io.github.andrexagris.ferramentas.base.arquivos.FalhaArquivo
import io.github.andrexagris.ferramentas.base.arquivos.FormatoImagem
import io.github.andrexagris.ferramentas.base.arquivos.Imagens
import io.github.andrexagris.ferramentas.base.arquivos.LeitorPaginas
import io.github.andrexagris.ferramentas.base.arquivos.NivelPdf
import io.github.andrexagris.ferramentas.base.arquivos.Numeracao
import io.github.andrexagris.ferramentas.base.arquivos.PaginaEscolhida
import io.github.andrexagris.ferramentas.base.arquivos.Papel
import io.github.andrexagris.ferramentas.base.arquivos.Pdf
import io.github.andrexagris.ferramentas.base.arquivos.PdfCompacto
import io.github.andrexagris.ferramentas.base.arquivos.PrecisaDeSenha
import io.github.andrexagris.ferramentas.logica.Paginas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File
import java.util.Random

/** O PdfRenderer do Android não existe no Robolectric; nos testes e capturas quem desenha é o PdfBox. */
internal class LeitorPeloPdfBox(f: File) : LeitorPaginas {
    private val d = PDDocument.load(f)
    override val total get() = d.numberOfPages
    override fun tamanho(i: Int) = d.getPage(i).let { p -> p.cropBox.let { if (p.rotation % 180 == 0) it.width.toInt() to it.height.toInt() else it.height.toInt() to it.width.toInt() } }
    @Synchronized override fun desenhar(i: Int, largura: Int): Bitmap = PDFRenderer(d).renderImage(i, largura.toFloat() / tamanho(i).first)
    override fun close() = d.close()
}

/** Uma página com um texto e uma faixa colorida no alto. */
internal fun pdfDeTeste(f: File, textos: List<String>, tamanho: PDRectangle = PDRectangle.A4, giro: Int = 0, ajuste: (PDDocument) -> Unit = {}) {
    PDDocument().use { d ->
        textos.forEach { t ->
            val p = PDPage(tamanho).also { it.rotation = giro; d.addPage(it) }
            PDPageContentStream(d, p).use { cs ->
                cs.setNonStrokingColor(0.2f, 0.4f, 0.8f); cs.addRect(40f, tamanho.height - 60, tamanho.width - 80, 20f); cs.fill()
                cs.setNonStrokingColor(0f, 0f, 0f); cs.beginText(); cs.setFont(PDType1Font.HELVETICA, 24f); cs.newLineAtOffset(60f, tamanho.height / 2); cs.showText(t); cs.endText()
            }
        }
        ajuste(d); d.save(f)
    }
}

@RunWith(RobolectricTestRunner::class)
class PdfTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private lateinit var pdf: Pdf
    private val pasta get() = File(app.cacheDir, "teste").apply { mkdirs() }
    private fun arq(n: String) = File(pasta, n)

    @Before fun preparar() { pdf = Pdf(app); LeitorPaginas.abrir = { LeitorPeloPdfBox(it) } }

    private fun textos(f: File, senha: String = ""): List<String> = PDDocument.load(f, senha).use { d -> (1..d.numberOfPages).map { i -> PDFTextStripper().apply { startPage = i; endPage = i }.getText(d).replace(Regex("\\s+(?=\\d$)"), "").trim() } }
    private fun fonte(n: String, vararg t: String) = arq(n).also { pdfDeTeste(it, t.toList()) }

    @Test
    fun juntaReordenaGiraERemove() {
        val a = fonte("a.pdf", "A1", "A2", "A3"); val b = fonte("b.pdf", "B1", "B2")
        val antes = a.readBytes()
        val s = arq("s.pdf")
        pdf.montar(listOf(a, b), listOf(PaginaEscolhida(1, 1), PaginaEscolhida(0, 2, 90), PaginaEscolhida(0, 0)), s)
        assertEquals(listOf("B2", "A3", "A1"), textos(s))
        PDDocument.load(s).use { assertEquals(90, it.getPage(1).rotation); assertEquals(0, it.getPage(0).rotation) }
        assertTrue("o original não muda", antes.contentEquals(a.readBytes()))
    }

    @Test
    fun paginaRemovidaNaoFicaEscondidaNoArquivo() {
        // Um link interno aponta para a página 2: se fosse copiado, levaria a página removida junto.
        val a = arq("links.pdf")
        pdfDeTeste(a, listOf("PUBLICA", "SEGREDO")) { d ->
            d.getPage(0).annotations = listOf(PDAnnotationLink().apply { rectangle = PDRectangle(10f, 10f, 50f, 50f); action = PDActionGoTo().apply { destination = PDPageFitDestination().apply { page = d.getPage(1) } } })
        }
        val s = arq("publica.pdf")
        pdf.montar(listOf(a), listOf(PaginaEscolhida(0, 0)), s)
        PDDocument.load(s).use { d ->
            assertEquals(1, d.document.getObjectsByType(COSName.PAGE).size)
            val fluxos = d.document.objects.mapNotNull { it.`object` as? com.tom_roush.pdfbox.cos.COSStream }
            fluxos.forEach { f -> assertFalse(String(f.createInputStream().use { it.readBytes() }, Charsets.ISO_8859_1).contains("SEGREDO")) }
        }
    }

    @Test
    fun separaEmVarios() {
        val a = fonte("a.pdf", "1", "2", "3", "4", "5")
        val s = Paginas.partes(5, 2).map { r -> r.map { PaginaEscolhida(0, it - 1) } to arq("p${r.first}.pdf") }
        pdf.montarVarios(listOf(a), s)
        assertEquals(listOf(listOf("1", "2"), listOf("3", "4"), listOf("5")), s.map { textos(it.second) })
    }

    @Test
    fun numeraAsPaginas() {
        val s = arq("n.pdf")
        pdf.montar(listOf(fonte("a.pdf", "A", "B")), listOf(PaginaEscolhida(0, 0), PaginaEscolhida(0, 1, 90)), s, Numeracao(comecarEm = 5, comTotal = true))
        val t = textos(s)
        assertTrue(t[0], "5/6" in t[0].filterNot { it.isWhitespace() }); assertTrue(t[1], "6/6" in t[1].filterNot { it.isWhitespace() })
    }

    /** Onde está a tinta escura, em frações da página como aparece: x0, y0, x1, y1. */
    private fun tinta(f: File, pagina: Int = 0, escuro: (Int) -> Boolean): List<Float> = LeitorPeloPdfBox(f).use { l ->
        val b = l.desenhar(pagina, 400)
        var x0 = b.width; var y0 = b.height; var x1 = -1; var y1 = -1
        for (y in 0 until b.height) for (x in 0 until b.width) if (escuro(b.getPixel(x, y))) { x0 = minOf(x0, x); x1 = maxOf(x1, x); y0 = minOf(y0, y); y1 = maxOf(y1, y) }
        listOf(x0.toFloat() / b.width, y0.toFloat() / b.height, x1.toFloat() / b.width, y1.toFloat() / b.height)
    }

    @Test
    fun assinaturaCaiNoLugarEmQualquerGiro() {
        val png = arq("ass.png")
        val b = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888).also { Canvas(it).drawRect(0f, 0f, 200f, 100f, Paint().apply { color = Color.GREEN }) }
        png.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        for (giro in listOf(0, 90, 180, 270)) {
            val a = arq("g$giro.pdf"); pdfDeTeste(a, listOf("X"), giro = giro)
            val s = arq("as$giro.pdf")
            pdf.assinar(a, listOf(AssinaturaNaPagina(0, png, 0.5f, 0.25f, 0.2f)), s)
            val (x0, y0, x1, y1) = tinta(s) { Color.green(it) > 200 && Color.red(it) < 60 && Color.blue(it) < 60 }
            assertEquals("x com giro $giro", 0.5f, x0, 0.01f); assertEquals("y com giro $giro", 0.25f, y0, 0.01f); assertEquals("largura com giro $giro", 0.7f, x1, 0.01f)
            val prop = LeitorPeloPdfBox(s).use { l -> l.tamanho(0).let { it.second.toFloat() / it.first } }
            assertEquals("altura com giro $giro", 0.25f + 0.1f / prop, y1, 0.012f)
        }
    }

    @Test
    fun livretoTemAsPaginasNoLugar() {
        val s = arq("l.pdf")
        pdf.livreto(fonte("a.pdf", "P1", "P2", "P3", "P4", "P5"), s)
        // 5 páginas: 8 lugares, 2 folhas, 4 lados.
        val t = textos(s)
        assertEquals(4, t.size)
        assertEquals("P1", t[0]); assertEquals("P2", t[1])
        PDDocument.load(s).use { assertTrue(it.getPage(0).mediaBox.width > it.getPage(0).mediaBox.height) }
    }

    @Test
    fun mudarPapelNaoDistorce() {
        val a = arq("q.pdf"); pdfDeTeste(a, listOf("X"), PDRectangle(300f, 300f), giro = 90)
        val s = arq("papel.pdf"); pdf.mudarPapel(a, Papel.A4, s)
        PDDocument.load(s).use { d -> assertEquals(Papel.A4.largura, d.getPage(0).mediaBox.width, 0.1f); assertEquals(0, d.getPage(0).rotation) }
        // A faixa azul, no alto do original girado 90 graus, fica na direita, com a proporção certa.
        val (x0, y0, x1, y1) = tinta(s) { Color.blue(it) > 180 && Color.red(it) < 90 }
        assertTrue("$x0", x0 > 0.75f)
        assertEquals((300f - 80) / 20, (y1 - y0) * Papel.A4.altura / ((x1 - x0) * Papel.A4.largura), 1.2f)
    }

    @Test
    fun senhaVaiEVolta() {
        val a = fonte("a.pdf", "SEGREDO"); val s = arq("prot.pdf")
        assertEquals(Pdf.EstadoSenha.SemSenha, pdf.estadoDaSenha(a))
        pdf.porSenha(a, "Ação 123", s)
        assertEquals(Pdf.EstadoSenha.PedeSenha, pdf.estadoDaSenha(s))
        try { pdf.abrir(s); fail() } catch (_: PrecisaDeSenha) {}
        val livre = arq("livre.pdf")
        try { pdf.tirarSenha(s, "errada", livre); fail() } catch (_: PrecisaDeSenha) {}
        pdf.tirarSenha(s, "Ação 123", livre)
        assertEquals(listOf("SEGREDO"), textos(livre)); assertEquals(Pdf.EstadoSenha.SemSenha, pdf.estadoDaSenha(livre))
    }

    @Test
    fun restricaoSoSaiComASenhaDeEdicao() {
        val a = arq("rest.pdf")
        pdfDeTeste(a, listOf("X")) { it.protect(StandardProtectionPolicy("dono", "", AccessPermission().apply { setCanModify(false) }).apply { encryptionKeyLength = 256 }) }
        assertEquals(Pdf.EstadoSenha.SoRestricao, pdf.estadoDaSenha(a))
        try { pdf.tirarSenha(a, "chute", arq("x.pdf")); fail() } catch (_: PrecisaDeSenha) {}
        pdf.tirarSenha(a, "dono", arq("x.pdf"))
        PDDocument.load(arq("x.pdf")).use { assertFalse(it.isEncrypted) }
    }

    @Test
    fun arquivoRuimDaMensagem() {
        listOf(ByteArray(0), "nada".toByteArray(), "%PDF-1.4 lixo".toByteArray()).forEach { b ->
            val f = arq("ruim.pdf").apply { writeBytes(b) }
            try { pdf.abrir(f); fail() } catch (_: FalhaArquivo) {}
        }
    }

    // ---------------------------------------------------------------- Compressão

    /** Parece foto: gradiente com ruído, que JPG e Flate comprimem como numa foto de verdade. */
    private fun foto(w: Int, h: Int): Bitmap {
        val r = Random(1); val px = IntArray(w * h) { i -> val x = i % w; val y = i / w; val n = r.nextInt(24); Color.rgb((x * 200 / w + n), (y * 200 / h + n), 120 + n) }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun compactar(a: File, s: File, nivel: NivelPdf?) = pdf.abrir(a).use { d -> val n = if (nivel != null) PdfCompacto.reduzirImagens(d, nivel) else 0; PdfCompacto.gravar(d, s); n }

    @Test
    fun semPerdaMantemTudoEDiminui() {
        val a = arq("texto.pdf")
        pdfDeTeste(a, (1..40).map { "Página $it" }) { d ->
            // O mesmo logotipo guardado em cada página, como fazem alguns geradores.
            repeat(40) { i -> PDPageContentStream(d, d.getPage(i), PDPageContentStream.AppendMode.APPEND, true, true).use { it.drawImage(LosslessFactory.createFromImage(d, foto(80, 80)), 10f, 10f) } }
            d.documentInformation.title = "Relatório"
        }
        val s = arq("menor.pdf"); compactar(a, s, null)
        assertTrue("${a.length()} para ${s.length()}", s.length() < a.length() / 4)
        assertEquals(textos(a), textos(s))
        PDDocument.load(s).use { assertEquals("Relatório", it.documentInformation.title) }
        LeitorPeloPdfBox(a).use { x -> LeitorPeloPdfBox(s).use { y -> assertTrue(x.desenhar(7, 300).sameAs(y.desenhar(7, 300))) } }
        // Gravar de novo não cresce nem quebra.
        val t = arq("menor2.pdf"); compactar(s, t, null); assertTrue(t.length() <= s.length() * 1.01); assertEquals(40, textos(t).size)
    }

    @Test
    fun reduzQualidadeDeFotoGrande() {
        val a = arq("fotos.pdf")
        PDDocument().use { d ->
            listOf(true, false).forEach { jpg ->
                val p = PDPage(PDRectangle.A4).also { d.addPage(it) }
                val b = foto(2400, 1600)
                val img = if (jpg) JPEGFactory.createFromStream(d, Imagens.paraJpeg(b, 95).inputStream()) else LosslessFactory.createFromImage(d, b)
                PDPageContentStream(d, p).use { it.drawImage(img, 50f, 300f, 480f, 320f) }
            }
            d.save(a)
        }
        var ultimo = a.length()
        NivelPdf.entries.forEach { n ->
            val s = arq("q-${n.name}.pdf")
            assertEquals(2, compactar(a, s, n))
            assertTrue("${n.name}: ${s.length()}", s.length() < ultimo); ultimo = s.length()
            LeitorPeloPdfBox(a).use { x -> LeitorPeloPdfBox(s).use { y ->
                // A página 2 é comparada com a 1 (a mesma foto): no Robolectric, o desenhista do PdfBox troca vermelho e azul das imagens sem JPG.
                for (pg in 0..1) { val c1 = x.desenhar(0, 200).getPixel(60, 120); val c2 = y.desenhar(pg, 200).getPixel(60, 120)
                    assertEquals(Color.red(c1).toDouble(), Color.red(c2).toDouble(), 14.0); assertEquals(Color.blue(c1).toDouble(), Color.blue(c2).toDouble(), 14.0) }
            } }
        }
    }

    @Test
    fun imagemSemJpgGuardaAsCoresCertas() {
        val a = arq("cor.pdf")
        PDDocument().use { d ->
            val b = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(250, 120, 10)) }
            PDPageContentStream(d, PDPage().also { d.addPage(it) }).use { it.drawImage(LosslessFactory.createFromImage(d, b), 0f, 0f) }
            d.save(a)
        }
        PDDocument.load(a).use { d ->
            val r = d.getPage(0).resources; val px = (r.getXObject(r.xObjectNames.first()) as com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject).createInputStream().readNBytes(3)
            assertEquals(listOf(250, 120, 10), px.map { it.toInt() and 0xFF })
        }
    }

    // ---------------------------------------------------------------- Texto e imagens

    @Test
    fun ocrSoNaPaginaEscaneada() {
        val a = arq("misto.pdf")
        pdfDeTeste(a, listOf("Texto bastante comprido desta pagina normal", "")) { d ->
            PDPageContentStream(d, d.getPage(1), PDPageContentStream.AppendMode.APPEND, true, true).use { it.drawImage(LosslessFactory.createFromImage(d, foto(200, 200)), 0f, 0f, 595f, 842f) }
        }
        val pedidas = ArrayList<Int>()
        val t = pdf.texto(a) { i -> pedidas += i; "lido 11 98765-4321" }
        assertEquals(listOf(1), pedidas); assertTrue("comprido" in t && "98765" in t)
    }

    @Test
    fun imagensViramPdfEVoltam() {
        val i1 = arq("f1.jpg").apply { writeBytes(Imagens.paraJpeg(foto(800, 400), 90)) }
        val i2 = arq("f2.png").apply { outputStream().use { foto(300, 600).compress(Bitmap.CompressFormat.PNG, 100, it) } }
        val s = arq("im.pdf"); pdf.deImagens(listOf(i1, i2), Papel.A4, s)
        LeitorPaginas.abrir(s).use { l ->
            assertEquals(2, l.total)
            assertTrue("deitada", l.tamanho(0).let { it.first > it.second }); assertTrue("em pé", l.tamanho(1).let { it.first < it.second })
            assertEquals(500, l.desenhar(0, 500).width)
        }
        pdf.deImagens(listOf(i1), null, s)
        LeitorPaginas.abrir(s).use { assertEquals(384, it.tamanho(0).first) }
    }

    @Test
    fun formatosETransparencia() {
        val b = Bitmap.createBitmap(50, 40, Bitmap.Config.ARGB_8888) // toda transparente
        val jpg = BitmapFactory.decodeByteArray(Imagens.paraJpeg(b, 95), 0, Imagens.paraJpeg(b, 95).size)
        assertEquals("transparente vira branco", Color.WHITE, jpg.getPixel(10, 10))
        for (f in FormatoImagem.entries) {
            val s = arq("x.${f.extensao}"); s.outputStream().use { Imagens.gravar(foto(120, 90), f, null, it) }
            assertEquals(Imagens.Tamanho(120, 90), Imagens.tamanho(s))
            assertEquals(f.mime, io.github.andrexagris.ferramentas.base.arquivos.tipoPeloConteudo(s))
        }
        val r = Imagens.redimensionar(foto(1000, 500), 90, 45); assertEquals(90, r.width); assertEquals(45, r.height)
        assertEquals(64, Imagens.abrir(app, arq("x.png"), maxLado = 64).width)
        try { Imagens.abrir(app, arq("lixo.png").apply { writeText("nada") }); fail() } catch (_: FalhaArquivo) {}
    }

    @Test
    fun documentoGrandeNaoEstouraAMemoria() {
        // 60 páginas de foto de 5 MP (uns 100 MB descomprimidos por dezena de páginas): junta e comprime sem segurar tudo.
        val jpg = Imagens.paraJpeg(foto(2600, 1950), 92)
        val a = arq("grande.pdf")
        PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { d ->
            repeat(60) { val p = PDPage(PDRectangle.A4).also { p -> d.addPage(p) }; val img = JPEGFactory.createFromStream(d, (jpg + byteArrayOf(it.toByte())).inputStream()); PDPageContentStream(d, p).use { c -> c.drawImage(img, 0f, 0f, 595f, 446f) } }
            d.save(a)
        }
        println("Grande: ${a.length() / 1_000_000} MB")
        System.gc(); val base = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }
        var pico = 0L
        val medir = { _: Int, _: Int -> pico = maxOf(pico, Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() } - base) }
        val s = arq("junto.pdf"); val t0 = System.nanoTime()
        pdf.montar(listOf(a, a), (0 until 120).map { PaginaEscolhida(it / 60, it % 60) }, s, null, medir)
        val t1 = System.nanoTime(); val m = arq("menor.pdf")
        pdf.abrir(a).use { d -> PdfCompacto.reduzirImagens(d, NivelPdf.Media, medir); PdfCompacto.gravar(d, m, medir) }
        println("Juntar 120 páginas: ${(t1 - t0) / 1_000_000} ms. Comprimir 60: ${(System.nanoTime() - t1) / 1_000_000} ms, ${m.length() / 1_000_000} MB. Pico: ${pico / 1_000_000} MB")
        assertEquals(120, pdf.info(s).paginas); assertEquals(60, pdf.info(m).paginas); assertTrue(m.length() < a.length() / 3)
    }
}
