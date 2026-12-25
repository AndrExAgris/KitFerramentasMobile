package io.github.andrexagris.ferramentas.base.arquivos

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import java.io.Closeable
import java.io.File
import java.io.IOException

/** Desenha páginas de um PDF que abre sem senha. Pode ser chamado de qualquer thread; uma página por vez. */
interface LeitorPaginas : Closeable {
    val total: Int

    /** Largura e altura da página como aparece, em pontos (72 por polegada). */
    fun tamanho(i: Int): Pair<Int, Int>

    /** A página com [largura] pixels (menos, se passar do limite de memória), sobre fundo branco. */
    fun desenhar(i: Int, largura: Int): Bitmap

    companion object {
        /** Trocado nos testes sem aparelho, onde o PdfRenderer do Android não existe. */
        var abrir: (File) -> LeitorPaginas = { PeloAndroid(it) }
        const val MAX_PONTOS = 36_000_000L
    }
}

private class PeloAndroid(f: File) : LeitorPaginas {
    private val fd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
    private val r = try { PdfRenderer(fd) } catch (x: Exception) {
        fd.close()
        throw if (x is SecurityException) PrecisaDeSenha() else FalhaArquivo("O Android não conseguiu abrir este PDF.", x as? IOException ?: x)
    }
    private var fechado = false
    override val total: Int = r.pageCount

    private inline fun <T> pagina(i: Int, f: (PdfRenderer.Page) -> T): T = synchronized(r) {
        if (fechado) throw FalhaArquivo("O PDF foi fechado.")
        r.openPage(i).use(f)
    }

    override fun tamanho(i: Int) = pagina(i) { it.width to it.height }

    override fun desenhar(i: Int, largura: Int): Bitmap = pagina(i) { p ->
        var w = largura.coerceAtLeast(1).toDouble()
        val prop = p.height.toDouble() / p.width.coerceAtLeast(1)
        if (w * w * prop > LeitorPaginas.MAX_PONTOS) w = kotlin.math.sqrt(LeitorPaginas.MAX_PONTOS / prop)
        val b = Bitmap.createBitmap(w.toInt().coerceAtLeast(1), (w * prop).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        b.eraseColor(Color.WHITE)
        p.render(b, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        b
    }

    override fun close() = synchronized(r) { if (!fechado) { fechado = true; r.close(); fd.close() } }
}
