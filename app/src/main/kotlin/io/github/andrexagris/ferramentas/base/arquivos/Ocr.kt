package io.github.andrexagris.ferramentas.base.arquivos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.core.graphics.createBitmap
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.Closeable
import java.io.File

/** OCR em português com o Tesseract, tudo no aparelho. Abra uma vez, reconheça várias imagens e feche. */
class Ocr(c: Context) : Closeable {
    private val api = TessBaseAPI()

    init {
        if (!api.init(modelo(c).absolutePath, "por")) { api.recycle(); throw FalhaArquivo("Não deu para iniciar o reconhecimento de texto.") }
    }

    fun reconhecer(b: Bitmap): String {
        val x = realcar(b, 2200)
        try { api.setImage(x); return api.utF8Text.orEmpty().trim() } finally { api.clear(); if (x !== b) x.recycle() }
    }

    override fun close() = api.recycle()

    private companion object {
        /** Copia o modelo dos assets na primeira vez, por um temporário: uma cópia interrompida não fica valendo. */
        fun modelo(c: Context): File = synchronized(this) {
            val pasta = File(c.filesDir, "tesseract/tessdata").apply { mkdirs() }
            val arq = File(pasta, "por.traineddata")
            if (!arq.exists()) {
                val tmp = File(pasta, "por.tmp")
                c.assets.open("tessdata/por.traineddata").use { i -> tmp.outputStream().use { i.copyTo(it) } }
                tmp.renameTo(arq)
            }
            pasta.parentFile!!
        }
    }
}

/** Realce para documentos: tons de cinza com mais contraste, com o lado maior até [maxLado]. */
fun realcar(b: Bitmap, maxLado: Int = 1600): Bitmap {
    val menor = Imagens.reduzirPara(b, maxLado)
    val saida = createBitmap(menor.width, menor.height)
    val cm = ColorMatrix().apply { setSaturation(0f) }
    val contraste = 1.6f; val brilho = -0.3f * 255
    cm.postConcat(ColorMatrix(floatArrayOf(contraste, 0f, 0f, 0f, brilho, 0f, contraste, 0f, 0f, brilho, 0f, 0f, contraste, 0f, brilho, 0f, 0f, 0f, 1f, 0f)))
    Canvas(saida).drawBitmap(menor, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(cm) })
    if (menor !== b) menor.recycle()
    return saida
}
