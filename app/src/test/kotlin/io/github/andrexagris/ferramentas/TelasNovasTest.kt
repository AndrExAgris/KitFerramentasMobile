package io.github.andrexagris.ferramentas

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.base.arquivos.LeitorPaginas
import io.github.andrexagris.ferramentas.base.arquivos.Recebidos
import io.github.andrexagris.ferramentas.base.arquivos.novaPastaDeTrabalho
import io.github.andrexagris.ferramentas.base.arquivos.limparTemporarios
import io.github.andrexagris.ferramentas.base.arquivos.nomeSeguro
import io.github.andrexagris.ferramentas.ui.componentes.FtGradeArrastavel
import io.github.andrexagris.ferramentas.ui.componentes.mover
import io.github.andrexagris.ferramentas.ui.ferramentas.arquivos.PDF_E_IMAGEM
import io.github.andrexagris.ferramentas.ui.ferramentas.arquivos.SO_PDF
import io.github.andrexagris.ferramentas.ui.ferramentas.arquivos.SessaoOrganizar
import io.github.andrexagris.ferramentas.ui.ferramentas.arquivos.SessaoReduzir
import io.github.andrexagris.opendesign.OdPreferencias
import io.github.andrexagris.opendesign.OpenDesignTema
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowChoreographer
import java.io.File
import java.time.Duration

private fun andar(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

@RunWith(RobolectricTestRunner::class)
class ArrastarTest {
    /** Quadros de 16 ms que avançam o relógio simulado: o arraste acompanha cada quadro da tela enquanto o dedo segura o item. */
    @Before fun quadros() { ShadowChoreographer.setPaused(true); ShadowChoreographer.setFrameDelay(Duration.ofMillis(16)) }

    /** Conta as vibrações: a grade vibra quando o item é pego. */
    private var pegou = 0
    private val vibracao = object : androidx.compose.ui.hapticfeedback.HapticFeedback {
        override fun performHapticFeedback(hapticFeedbackType: androidx.compose.ui.hapticfeedback.HapticFeedbackType) { pegou++ }
    }

    /** O tempo de "segurar" do Compose conta no relógio de verdade (delay), não no simulado: espera até o item ser pego. */
    private fun segurar() {
        val antes = pegou; val fim = System.nanoTime() + 20_000_000_000
        while (pegou == antes) { andar(16); Thread.sleep(10); check(System.nanoTime() < fim) { "segurar não pegou o item" } }
        andar(100)
    }

    private fun montar(itens: MutableList<Int>, tocados: MutableList<Int>, soltou: () -> Unit): View {
        RuntimeEnvironment.setQualifiers("w400dp-h800dp-mdpi")
        val a = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        a.setContent {
            OpenDesignTema(OdPreferencias()) { androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalHapticFeedback provides vibracao) {
                FtGradeArrastavel(itens, { it }, GridCells.Fixed(1), { de, para -> itens.mover(de, para) }, soltou, Modifier.fillMaxSize(), espaco = 0.dp) { n, _, seNaoArrastou ->
                    Box(Modifier.fillMaxWidth().height(100.dp).clickable { seNaoArrastou { tocados += n } })
                }
            } }
        }
        andar(500)
        return a.window.decorView
    }

    private fun evento(v: View, acao: Int, y: Float, inicio: Long) = MotionEvent.obtain(inicio, SystemClock.uptimeMillis(), acao, 200f, y, 0).let { v.dispatchTouchEvent(it); it.recycle() }

    private fun arrastar(v: View, de: Float, para: Float, segurando: Boolean = true) {
        val t = SystemClock.uptimeMillis()
        evento(v, MotionEvent.ACTION_DOWN, de, t); if (segurando) segurar() else andar(20)
        for (i in 1..20) { evento(v, MotionEvent.ACTION_MOVE, de + (para - de) * i / 20, t); andar(16) }
        andar(100)
        evento(v, MotionEvent.ACTION_UP, para, t); andar(300)
    }

    @Test
    fun segurarEArrastarMudaAOrdemESoltaUmaVez() {
        val itens = mutableStateListOf(0, 1, 2, 3, 4); val tocados = ArrayList<Int>(); var soltou = 0
        val v = montar(itens, tocados) { soltou++ }
        arrastar(v, 50f, 260f)
        assertEquals(listOf(1, 2, 0, 3, 4), itens.toList())
        assertEquals(1, soltou); assertTrue("arrastar não conta como toque", tocados.isEmpty())
        // De baixo para cima, incluindo o primeiro lugar.
        arrastar(v, 450f, 40f)
        assertEquals(listOf(4, 1, 2, 0, 3), itens.toList())
    }

    @Test
    fun toqueERolagemContinuamNormais() {
        val itens = mutableStateListOf(*(0..30).toList().toTypedArray()); val tocados = ArrayList<Int>(); var soltou = 0
        val v = montar(itens, tocados) { soltou++ }
        val t = SystemClock.uptimeMillis()
        evento(v, MotionEvent.ACTION_DOWN, 250f, t); andar(50); evento(v, MotionEvent.ACTION_UP, 250f, t); andar(300)
        assertEquals(listOf(2), tocados.toList())
        arrastar(v, 600f, 100f, segurando = false)
        assertEquals((0..30).toList(), itens.toList()); assertEquals(0, soltou); assertEquals(1, tocados.size)
    }

    @Test
    fun segurarNaBordaRolaALista() {
        val itens = mutableStateListOf(*(0..30).toList().toTypedArray())
        val v = montar(itens, ArrayList()) {}
        val t = SystemClock.uptimeMillis()
        evento(v, MotionEvent.ACTION_DOWN, 50f, t); segurar()
        for (i in 1..20) { evento(v, MotionEvent.ACTION_MOVE, 50f + 740f * i / 20, t); andar(16) }
        repeat(190) { andar(16) } // quadro a quadro: um avanço grande de uma vez junta os quadros
        evento(v, MotionEvent.ACTION_UP, 790f, t); andar(300)
        assertTrue("passou da primeira tela: ${itens.indexOf(0)}", itens.indexOf(0) > 9)
        assertEquals(31, itens.toSet().size)
    }
}

@RunWith(RobolectricTestRunner::class)
class SessaoArquivosTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()

    @Before fun preparar() { com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(app); LeitorPaginas.abrir = { LeitorPeloPdfBox(it) } }

    /** Registra o arquivo como se outro app o oferecesse. */
    private fun oferecer(nome: String, conteudo: ByteArray): Uri = Uri.parse("content://outro.app/$nome").also { u ->
        shadowOf(app.contentResolver).registerInputStreamSupplier(u) { conteudo.inputStream() }
    }

    private fun esperar(condicao: () -> Boolean) { val fim = System.nanoTime() + 20_000_000_000; while (!condicao()) { andar(20); Thread.sleep(10); check(System.nanoTime() < fim) { "demorou demais" } }; andar(50) }

    private fun pdf(n: Int) = File(app.cacheDir, "t$n.pdf").also { pdfDeTeste(it, (1..n).map { k -> "P$k" }) }.readBytes()

    @Test
    fun arquivoRuimAvisaEOsBonsEntram() {
        val s = SessaoOrganizar(app)
        s.importar(listOf(oferecer("a", pdf(3)), oferecer("b", "isto não é PDF".toByteArray()), oferecer("c", "%PDF-1.7 quebrado".toByteArray()), oferecer("vazio", ByteArray(0))), SO_PDF)
        esperar { s.trabalho == null && s.paginas.isNotEmpty() }
        assertEquals(3, s.paginas.size); assertNotNull(s.erro)
        s.marcadas += listOf(s.paginas[0].id, s.paginas[2].id); s.girarMarcadas()
        assertEquals(listOf(90, 0, 90), s.paginas.map { it.giro })
        s.gerarPdf(null, false); esperar { s.trabalho == null && s.resultado != null }
        assertTrue(s.resultado!!.arquivos.single().file.length() > 0)
    }

    @Test
    fun enderecoDeArquivoInternoERecusado() {
        val s = SessaoOrganizar(app)
        s.importar(listOf(Uri.fromFile(app.getDatabasePath("ferramentas.db")), Uri.parse("content://${app.packageName}.arquivos/exportar/x")), SO_PDF)
        esperar { s.trabalho == null && s.erro != null }
        assertTrue(s.entradas.isEmpty())
    }

    @Test
    fun senhaErradaPerguntaDeNovoECertaAbre() {
        val f = File(app.cacheDir, "prot.pdf"); io.github.andrexagris.ferramentas.base.arquivos.Pdf(app).porSenha(File(app.cacheDir, "x.pdf").also { it.writeBytes(pdf(2)) }, "abc", f)
        val s = SessaoOrganizar(app)
        s.importar(listOf(oferecer("p", f.readBytes())), SO_PDF); esperar { s.trabalho == null && s.pedeSenha != null }
        s.informarSenha("nada"); esperar { s.trabalho == null && s.senhaErrada }
        s.informarSenha("abc"); esperar { s.trabalho == null && s.paginas.size == 2 }
        assertNull(s.pedeSenha)
    }

    @Test
    fun cancelarNaoDeixaResultadoNemTrava() {
        val s = SessaoOrganizar(app)
        s.importar(listOf(oferecer("a", pdf(200))), SO_PDF); esperar { s.trabalho == null && s.paginas.size == 200 }
        s.gerarPdf(null, false); s.cancelar()
        assertNull(s.trabalho); andar(200); Thread.sleep(300); andar(200)
        assertNull(s.resultado); assertNull(s.erro)
        s.gerarPdf(null, false); esperar { s.trabalho == null && s.resultado != null }
        assertEquals(200, s.pdf.info(s.resultado!!.arquivos.single().file).paginas)
    }

    @Test
    fun semComoReduzirAvisaENaoGera() {
        val s = SessaoReduzir(app)
        val jpg = java.io.ByteArrayOutputStream().also { android.graphics.Bitmap.createBitmap(40, 40, android.graphics.Bitmap.Config.ARGB_8888).compress(android.graphics.Bitmap.CompressFormat.JPEG, 20, it) }.toByteArray()
        s.importar(listOf(oferecer("i", jpg)), PDF_E_IMAGEM); esperar { s.trabalho == null && s.entradas.size == 1 }
        s.comprimirImagens(95); esperar { s.trabalho == null && s.erro != null }
        assertNull(s.resultado); assertTrue(s.erro!!, "nenhum arquivo foi gerado" in s.erro!!)
        assertTrue(File(app.cacheDir, "exportar").listFiles().orEmpty().all { it.listFiles().orEmpty().isEmpty() })
    }

    @Test
    fun redimensionarParaMenosPontosNuncaGeraArquivoMaior() {
        val s = SessaoReduzir(app)
        val sorte = java.util.Random(7)
        val b = android.graphics.Bitmap.createBitmap(300, 200, android.graphics.Bitmap.Config.ARGB_8888)
        b.setPixels(IntArray(60_000) { sorte.nextInt() or (0xFF shl 24) }, 0, 300, 0, 0, 300, 200)
        val jpg = java.io.ByteArrayOutputStream().also { b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 55, it) }.toByteArray()
        s.importar(listOf(oferecer("r", jpg)), PDF_E_IMAGEM); esperar { s.trabalho == null && s.entradas.size == 1 }
        s.redimensionar { io.github.andrexagris.ferramentas.base.arquivos.Imagens.Tamanho(294, 196) }; esperar { s.trabalho == null && (s.resultado != null || s.erro != null) }
        val r = s.resultado!!
        assertTrue("${r.arquivos[0].file.length()} de ${jpg.size}", r.arquivos[0].file.length() in 1..jpg.size)
        assertEquals(294, io.github.andrexagris.ferramentas.base.arquivos.Imagens.tamanho(r.arquivos[0].file).largura)
    }

    /** Estraga bytes ao acaso: o app pode recusar, mas não pode travar nem perder os arquivos bons. */
    @Test
    fun arquivosEstragadosNaoTravam() {
        val sorte = java.util.Random(42); val bom = pdf(4)
        val ruins = (0 until 60).map { n -> bom.copyOf(if (n % 5 == 0) sorte.nextInt(bom.size) + 1 else bom.size).also { b -> repeat(1 + n / 2) { b[sorte.nextInt(b.size)] = sorte.nextInt(256).toByte() }; "%PDF-".toByteArray().copyInto(b, 0, 0, minOf(5, b.size)) } }
        val s = SessaoOrganizar(app)
        s.importar(ruins.mapIndexed { i, b -> oferecer("x$i", b) } + oferecer("bom", bom), SO_PDF)
        esperar { while (s.pedeSenha != null && s.trabalho == null) s.desistirDaSenha(); s.trabalho == null && s.fontes.any { it.tamanho == bom.size.toLong() } }
        s.gerarPdf(null, false); esperar { s.trabalho == null && (s.resultado != null || s.erro != null) }
        s.resultado = null; s.erro = null
        val r = SessaoReduzir(app)
        r.importar(ruins.take(30).mapIndexed { i, b -> oferecer("y$i", b) }, SO_PDF)
        esperar { while (r.pedeSenha != null && r.trabalho == null) r.desistirDaSenha(); r.trabalho == null && r.entradas.isNotEmpty() }
        r.comprimirPdf(io.github.andrexagris.ferramentas.base.arquivos.NivelPdf.Forte); esperar { r.trabalho == null && (r.resultado != null || r.erro != null) }
    }

    @Test
    fun textoFeitoParaTravarTerminaRapido() {
        val n = 100_000
        listOf("1".repeat(n), "a.".repeat(n / 2), "1.".repeat(n / 2), "a-".repeat(n / 2) + "@", "+55 ".repeat(n / 4), "1 ".repeat(n / 2), "www.".repeat(n / 4), "(11) 9".repeat(n / 6), "A1".repeat(n / 2), "R$ 1.".repeat(n / 5), "a@".repeat(n / 2), "x".repeat(n), " ".repeat(n), "1-".repeat(n / 2)).forEach { t ->
            val i = System.nanoTime()
            io.github.andrexagris.ferramentas.logica.ExtrairDados.extrair(t)
            val s = (System.nanoTime() - i) / 1e9
            assertTrue("${t.take(6)}: $s s", s < 5)
        }
    }

    @Test
    fun backupEstragadoERecusadoSemMexerEmNada() {
        val dao = io.github.andrexagris.ferramentas.dados.BancoDados.de(app).tarefas()
        val B = io.github.andrexagris.ferramentas.dados.Backup
        kotlinx.coroutines.runBlocking {
            val l = dao.criarLista("Mercado"); dao.adicionar(l, "Arroz")
            val antes = dao.todas() // o banco fica aberto entre as classes de teste
            val certo = java.io.ByteArrayOutputStream().also { B.gravar(app, it) }.toByteArray()
            val sorte = java.util.Random(5)
            repeat(80) { k ->
                val b = certo.copyOf(if (k % 3 == 0) sorte.nextInt(certo.size) else certo.size)
                if (b.isNotEmpty()) repeat(1 + k / 10) { b[sorte.nextInt(b.size)] = sorte.nextInt(256).toByte() }
                try { B.ler(app, b.inputStream()) } catch (_: io.github.andrexagris.ferramentas.dados.Backup.BackupInvalido) {}
            }
            assertEquals(antes, dao.todas()); assertTrue(antes.any { it.texto == "Arroz" })
        }
    }

    @Test
    fun compartilharDeOutroAppAbreAEscolha() {
        val u = oferecer("contrato", pdf(1))
        val c = Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, u)).setup()
        esperar { Recebidos.compartilhado.value?.copiando == false }
        assertEquals("application/pdf", Recebidos.compartilhado.value!!.arquivos.single().mime)
        c.pause().stop().destroy()
        // Reaberto pelos recentes: não repete.
        Recebidos.compartilhado.value = null
        val d = Robolectric.buildActivity(MainActivity::class.java, Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)).setup()
        andar(100); assertNull(Recebidos.compartilhado.value); d.pause().stop().destroy()
    }

    @Test
    fun temporariosAntigosSaemEOsNovosFicam() {
        val velho = novaPastaDeTrabalho(app).apply { File(this, "x").writeText("x"); setLastModified(System.currentTimeMillis() - 7_200_000) }
        val novo = novaPastaDeTrabalho(app)
        limparTemporarios(app)
        assertFalse(velho.exists()); assertTrue(novo.exists())
        assertEquals("_etc_senha.pdf", nomeSeguro("../etc/senha.pdf").removePrefix(".")); assertEquals("arquivo", nomeSeguro("  "))
    }
}
