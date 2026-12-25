package io.github.andrexagris.ferramentas.base.arquivos

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.media.ExifInterface
import androidx.core.graphics.scale
import io.github.andrexagris.ferramentas.logica.DadosImagem
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream

enum class FormatoImagem(val rotulo: String, val extensao: String, val mime: String) {
    Jpg("JPG", "jpg", "image/jpeg"), Png("PNG", "png", "image/png"), Webp("WebP", "webp", "image/webp");

    companion object { fun de(mime: String) = entries.firstOrNull { it.mime == mime } }
}

/** Abrir, mudar de tamanho e gravar imagens, sem passar do que cabe na memória. */
object Imagens {
    data class Tamanho(val largura: Int, val altura: Int)

    /** Quantos pontos dá para abrir de uma vez: 4 bytes cada, no máximo um terço da memória livre do aparelho. */
    fun limiteDePontos(c: Context): Long {
        val m = ActivityManager.MemoryInfo().also { c.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
        return (m.availMem / 3 / 4).coerceIn(12_000_000L, 64_000_000L)
    }

    private fun decodificar(f: File, cabecalho: (ImageDecoder, ImageDecoder.ImageInfo) -> Unit): Bitmap = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(f)) { d, i, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            d.setTargetColorSpace(ColorSpace.get(ColorSpace.Named.SRGB))
            cabecalho(d, i)
        }
    } catch (x: IOException) { throw FalhaArquivo("Esta imagem está danificada ou num formato que o Android não abre.", x) }

    /** Largura e altura já na posição certa (a rotação guardada na foto conta), sem abrir a imagem. */
    fun tamanho(f: File): Tamanho {
        var t: Tamanho? = null
        class Chega : RuntimeException()
        try { decodificar(f) { _, i -> t = Tamanho(i.size.width, i.size.height); throw Chega() } } catch (x: Throwable) { if (t == null) throw x }
        return t!!
    }

    /** Abre em pé, em sRGB. Se [maxLado] for dado, ou se não couber na memória, abre menor. */
    fun abrir(c: Context, f: File, maxLado: Int? = null): Bitmap {
        val limite = limiteDePontos(c)
        return decodificar(f) { d, i ->
            val w = i.size.width; val h = i.size.height
            var s = if (maxLado != null) minOf(1.0, maxLado.toDouble() / maxOf(w, h)) else 1.0
            if (w.toDouble() * h * s * s > limite) s = kotlin.math.sqrt(limite.toDouble() / w / h)
            if (s < 1) d.setTargetSize((w * s).toInt().coerceAtLeast(1), (h * s).toInt().coerceAtLeast(1))
        }
    }

    /** Diminui pela metade até chegar perto e só então ajusta: reduzir muito de uma vez deixa a imagem serrilhada. */
    fun redimensionar(b: Bitmap, largura: Int, altura: Int): Bitmap {
        var x = b
        while (x.width / 2 >= largura && x.height / 2 >= altura) { val y = x.scale(x.width / 2, x.height / 2); if (x !== b) x.recycle(); x = y }
        if (x.width == largura && x.height == altura) return x
        return x.scale(largura, altura).also { if (x !== b && it !== x) x.recycle() }
    }

    fun reduzirPara(b: Bitmap, maxLado: Int): Bitmap {
        val s = maxLado.toDouble() / maxOf(b.width, b.height)
        return if (s >= 1) b else redimensionar(b, (b.width * s).toInt().coerceAtLeast(1), (b.height * s).toInt().coerceAtLeast(1))
    }

    /** JPG não tem transparência: o que era transparente vira branco, não preto. */
    private fun comFundo(b: Bitmap): Bitmap {
        if (!b.hasAlpha()) return b
        return Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888).also { Canvas(it).apply { drawColor(Color.WHITE); drawBitmap(b, 0f, 0f, null) } }
    }

    fun paraJpeg(b: Bitmap, qualidade: Int): ByteArray {
        val x = comFundo(b)
        return ByteArrayOutputStream().also { x.compress(Bitmap.CompressFormat.JPEG, qualidade, it); if (x !== b) x.recycle() }.toByteArray()
    }

    /** qualidade null: a melhor do formato (WebP sem perda; JPG a 95). PNG é sempre sem perda. */
    fun gravar(b: Bitmap, formato: FormatoImagem, qualidade: Int?, saida: OutputStream) {
        val ok = when (formato) {
            FormatoImagem.Png -> b.compress(Bitmap.CompressFormat.PNG, 100, saida)
            FormatoImagem.Webp -> b.compress(if (qualidade == null) Bitmap.CompressFormat.WEBP_LOSSLESS else Bitmap.CompressFormat.WEBP_LOSSY, qualidade ?: 100, saida)
            FormatoImagem.Jpg -> { val x = comFundo(b); x.compress(Bitmap.CompressFormat.JPEG, qualidade ?: 95, saida).also { if (x !== b) x.recycle() } }
        }
        if (!ok) throw FalhaArquivo("Não deu para gravar a imagem em ${formato.rotulo}.")
    }

    // ---------------------------------------------------------------- Dados escondidos

    /** O que a foto conta além da imagem, em pares para a tela. Vazio: nada encontrado. */
    fun dadosEscondidos(f: File): List<Pair<String, String>> {
        val e = runCatching { ExifInterface(f) }.getOrNull() ?: return emptyList()
        fun t(tag: String) = e.getAttribute(tag)?.trim()?.trim('\u0000')?.takeIf { it.isNotEmpty() }
        val saida = ArrayList<Pair<String, String>>()
        val ll = FloatArray(2)
        @Suppress("DEPRECATION")
        if (e.getLatLong(ll) && (ll[0] != 0f || ll[1] != 0f)) saida += "Local" to "${ll[0]}, ${ll[1]}"
        val aparelho = listOfNotNull(t(ExifInterface.TAG_MAKE), t(ExifInterface.TAG_MODEL)).distinct().joinToString(" ")
        if (aparelho.isNotEmpty()) saida += "Aparelho" to aparelho
        (t(ExifInterface.TAG_DATETIME_ORIGINAL) ?: t(ExifInterface.TAG_DATETIME))?.let { d ->
            val m = Regex("(\\d{4}):(\\d{2}):(\\d{2}) (\\d{2}:\\d{2}).*").matchEntire(d)
            saida += "Data" to (m?.destructured?.let { (a, me, di, h) -> "$di/$me/$a $h" } ?: d)
        }
        t(ExifInterface.TAG_SOFTWARE)?.let { saida += "Programa" to it }
        listOfNotNull(t(ExifInterface.TAG_ARTIST), t(ExifInterface.TAG_COPYRIGHT)).distinct().takeIf { it.isNotEmpty() }?.let { saida += "Autor" to it.joinToString(", ") }
        listOfNotNull(t(ExifInterface.TAG_IMAGE_DESCRIPTION), t(ExifInterface.TAG_USER_COMMENT)).distinct().takeIf { it.isNotEmpty() }?.let { saida += "Descrição" to it.joinToString(", ") }
        return saida
    }

    /**
     * Grava em [saida] a foto sem os dados escondidos. JPG, PNG e WebP saem com os pixels idênticos. Os outros (HEIC, por
     * exemplo) são convertidos para JPG de qualidade alta. Devolve o tipo do arquivo gravado.
     */
    fun limpar(c: Context, f: File, saida: File): FormatoImagem {
        val b = f.readBytes()
        val formato = DadosImagem.formato(b)
        if (formato != null) {
            try { saida.outputStream().buffered().use { DadosImagem.limpar(b, it) } } catch (x: DadosImagem.ImagemInvalida) { throw FalhaArquivo("Esta imagem está danificada.", x) }
            return when (formato) { DadosImagem.Formato.Jpeg -> FormatoImagem.Jpg; DadosImagem.Formato.Png -> FormatoImagem.Png; DadosImagem.Formato.Webp -> FormatoImagem.Webp }
        }
        val bmp = abrir(c, f)
        try { saida.outputStream().buffered().use { gravar(bmp, FormatoImagem.Jpg, 95, it) } } finally { bmp.recycle() }
        return FormatoImagem.Jpg
    }

    /** Diminui sem mexer nos pixels: só tira o que não é imagem e, no PNG, aperta de novo. null se o formato não permite. */
    fun comprimirSemPerda(f: File, saida: File): FormatoImagem? {
        val b = f.readBytes()
        try {
            saida.outputStream().buffered().use { s ->
                return when (DadosImagem.formato(b)) {
                    DadosImagem.Formato.Jpeg -> { DadosImagem.limpar(b, s); FormatoImagem.Jpg }
                    DadosImagem.Formato.Webp -> { DadosImagem.limpar(b, s); FormatoImagem.Webp }
                    DadosImagem.Formato.Png -> { DadosImagem.limparPng(b, s, recomprimir = true); FormatoImagem.Png }
                    null -> null
                }
            }
        } catch (x: DadosImagem.ImagemInvalida) { throw FalhaArquivo("Esta imagem está danificada.", x) }
    }
}
