package io.github.andrexagris.ferramentas.base

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.createBitmap
import java.io.File

/** Assinaturas desenhadas, guardadas só na pasta interna do app (PNG transparente) e levadas no backup. */
object Assinaturas {
    private fun pasta(c: Context) = File(c.filesDir, "assinaturas").apply { mkdirs() }

    fun listar(c: Context): List<File> = pasta(c).listFiles { f -> f.extension == "png" }.orEmpty().sortedByDescending { it.name }

    fun salvar(c: Context, b: Bitmap): File {
        val p = pasta(c)
        val tmp = File(p, "nova.tmp")
        tmp.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return File(p, "${System.currentTimeMillis()}.png").also { tmp.renameTo(it) }
    }

    /**
     * Desenha os traços (x, y, x, y…, medidos numa área de [largura]) recortados no que foi escrito, em preto sobre transparente.
     * null se não houver nada desenhado.
     */
    fun desenhar(tracos: List<List<Float>>, largura: Float): Bitmap? {
        val xs = tracos.flatMap { t -> t.filterIndexed { i, _ -> i % 2 == 0 } }; val ys = tracos.flatMap { t -> t.filterIndexed { i, _ -> i % 2 == 1 } }
        if (xs.isEmpty() || largura <= 0) return null
        val linha = largura * GROSSURA
        val x0 = xs.min() - linha; val y0 = ys.min() - linha
        val w = xs.max() + linha - x0; val h = ys.max() + linha - y0
        val s = LADO_MAIOR / maxOf(w, h)
        val b = createBitmap((w * s).toInt().coerceAtLeast(1), (h * s).toInt().coerceAtLeast(1))
        val tinta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.BLACK; style = Paint.Style.STROKE; strokeWidth = linha * s; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }
        val tela = Canvas(b)
        tracos.forEach { t -> tela.drawPath(caminho(t) { x, y -> (x - x0) * s to (y - y0) * s }, tinta) }
        return b
    }

    /** Traço suave: curvas que passam pelos meios dos pontos, em vez de retas quebradas. */
    fun caminho(t: List<Float>, em: (Float, Float) -> Pair<Float, Float>): Path = Path().apply {
        val p = (0 until t.size / 2).map { em(t[it * 2], t[it * 2 + 1]) }
        if (p.isEmpty()) return@apply
        moveTo(p[0].first, p[0].second)
        if (p.size == 1) lineTo(p[0].first + 0.1f, p[0].second)
        for (i in 1 until p.size) {
            val (ax, ay) = p[i - 1]; val (bx, by) = p[i]
            quadTo(ax, ay, (ax + bx) / 2, (ay + by) / 2)
            if (i == p.lastIndex) lineTo(bx, by)
        }
    }

    const val GROSSURA = 0.009f
    private const val LADO_MAIOR = 1200f
}
