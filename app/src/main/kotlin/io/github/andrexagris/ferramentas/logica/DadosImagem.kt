package io.github.andrexagris.ferramentas.logica

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream
import java.util.zip.InflaterInputStream

/**
 * Tira de uma imagem o que não é imagem (EXIF, XMP, IPTC, comentários, miniaturas e o que o celular pendura no fim do
 * arquivo), sem recomprimir: os pixels continuam idênticos. Só a orientação fica, senão a foto apareceria deitada.
 * Código puro, testado.
 */
object DadosImagem {
    enum class Formato(val extensao: String, val mime: String) { Jpeg("jpg", "image/jpeg"), Png("png", "image/png"), Webp("webp", "image/webp") }

    class ImagemInvalida(m: String) : Exception(m)

    private val ASSINATURA_PNG = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

    fun formato(b: ByteArray): Formato? = when {
        b.size > 3 && b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte() && b[2] == 0xFF.toByte() -> Formato.Jpeg
        b.size > 8 && b.copyOf(8).contentEquals(ASSINATURA_PNG) -> Formato.Png
        b.size > 12 && texto(b, 0) == "RIFF" && texto(b, 8) == "WEBP" -> Formato.Webp
        else -> null
    }

    /** Grava em [saida] a imagem sem os dados escondidos. Devolve false se o formato não é JPG, PNG nem WebP. */
    fun limpar(b: ByteArray, saida: OutputStream): Boolean {
        when (formato(b)) {
            Formato.Jpeg -> limparJpeg(b, saida)
            Formato.Png -> limparPng(b, saida, recomprimir = false)
            Formato.Webp -> limparWebp(b, saida)
            null -> return false
        }
        return true
    }

    private fun u8(b: ByteArray, i: Int) = b[i].toInt() and 0xFF
    private fun u16(b: ByteArray, i: Int) = (u8(b, i) shl 8) or u8(b, i + 1)
    private fun u32(b: ByteArray, i: Int) = (u16(b, i) shl 16) or u16(b, i + 2)
    private fun u32le(b: ByteArray, i: Int) = u8(b, i) or (u8(b, i + 1) shl 8) or (u8(b, i + 2) shl 16) or (u8(b, i + 3) shl 24)
    private fun texto(b: ByteArray, i: Int, n: Int = 4) = if (i + n <= b.size) String(b, i, n, Charsets.ISO_8859_1) else ""

    // ---------------------------------------------------------------- Orientação (EXIF)

    /** Orientação (1 a 8) num bloco TIFF do EXIF que começa em [i]; 1 se não achar. */
    private fun orientacaoTiff(b: ByteArray, i: Int, fim: Int): Int {
        if (i + 8 > fim) return 1
        val le = texto(b, i, 2) == "II"
        fun s(p: Int) = if (le) u8(b, p) or (u8(b, p + 1) shl 8) else u16(b, p)
        fun l(p: Int) = if (le) u32le(b, p) else u32(b, p)
        val ifd = i + l(i + 4)
        if (ifd < i || ifd + 2 > fim) return 1
        for (k in 0 until s(ifd)) {
            val e = ifd + 2 + k * 12
            if (e + 12 > fim) break
            if (s(e) == 0x0112) return s(e + 8).takeIf { it in 1..8 } ?: 1
        }
        return 1
    }

    /** O menor EXIF possível: só a orientação. */
    private fun exifSoOrientacao(o: Int) = byteArrayOf(
        'M'.code.toByte(), 'M'.code.toByte(), 0, 42, 0, 0, 0, 8, 0, 1, 0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, o.toByte(), 0, 0, 0, 0, 0, 0,
    )

    // ---------------------------------------------------------------- JPEG

    /** Percorre os segmentos; [ver] recebe marcador, começo do conteúdo e fim. Devolve onde a imagem termina (depois do EOI, ou o fim do arquivo). */
    private fun segmentos(b: ByteArray, ver: (marcador: Int, inicio: Int, fim: Int) -> Unit): Int {
        var i = 2
        while (i + 1 < b.size) {
            if (u8(b, i) != 0xFF) throw ImagemInvalida("JPG corrompido")
            while (i + 1 < b.size && u8(b, i + 1) == 0xFF) i++ // preenchimento
            if (i + 1 >= b.size) return b.size
            val m = u8(b, i + 1)
            i += 2
            if (m == 0xD9) return i
            if (m == 0x01 || m in 0xD0..0xD7) { ver(m, i, i); continue }
            if (i + 2 > b.size) return b.size
            val fim = i + u16(b, i)
            if (u16(b, i) < 2 || fim > b.size) throw ImagemInvalida("JPG cortado ou corrompido")
            if (m == 0xDA) {
                // Depois do SOS vêm os dados da imagem, até um marcador que não seja RST nem FF 00.
                var j = fim
                while (j + 1 < b.size && !(u8(b, j) == 0xFF && u8(b, j + 1) != 0 && u8(b, j + 1) != 0xFF && u8(b, j + 1) !in 0xD0..0xD7)) j++
                if (j + 1 >= b.size) j = b.size
                ver(m, i, j)
                i = j
            } else {
                ver(m, i + 2, fim)
                i = fim
            }
        }
        return b.size
    }

    private fun limparJpeg(b: ByteArray, saida: OutputStream) {
        var orientacao = 1
        var temImagem = false
        val corpo = ByteArrayOutputStream(b.size)
        segmentos(b) { m, ini, fim ->
            fun copiar(conteudo: Int = ini, ate: Int = fim) {
                val t = ate - conteudo + 2
                corpo.write(0xFF); corpo.write(m); corpo.write(t shr 8); corpo.write(t and 0xFF); corpo.write(b, conteudo, ate - conteudo)
            }
            when {
                m == 0xDA -> { temImagem = true; corpo.write(0xFF); corpo.write(m); corpo.write(b, ini, fim - ini) }
                m == 0x01 || m in 0xD0..0xD7 -> {}
                m == 0xE1 -> if (texto(b, ini, 6) == "Exif\u0000\u0000" && orientacao == 1) orientacao = orientacaoTiff(b, ini + 6, fim)
                // JFIF sem a miniatura.
                m == 0xE0 -> if (texto(b, ini, 5) == "JFIF\u0000" && fim - ini >= 14) {
                    corpo.write(byteArrayOf(0xFF.toByte(), 0xE0.toByte(), 0, 16)); corpo.write(b, ini, 12); corpo.write(0); corpo.write(0)
                }
                // Perfil de cor e a marca da Adobe mudam as cores: ficam.
                m == 0xE2 -> if (texto(b, ini, 11) == "ICC_PROFILE") copiar()
                m == 0xEE -> if (texto(b, ini, 5) == "Adobe") copiar()
                m in 0xE0..0xEF || m == 0xFE -> {}
                else -> copiar()
            }
        }
        if (!temImagem) throw ImagemInvalida("JPG sem imagem")
        saida.write(byteArrayOf(0xFF.toByte(), 0xD8.toByte()))
        if (orientacao != 1) {
            val tiff = exifSoOrientacao(orientacao)
            saida.write(byteArrayOf(0xFF.toByte(), 0xE1.toByte(), 0, (2 + 6 + tiff.size).toByte()))
            saida.write("Exif\u0000\u0000".toByteArray(Charsets.ISO_8859_1)); saida.write(tiff)
        }
        corpo.writeTo(saida)
        saida.write(byteArrayOf(0xFF.toByte(), 0xD9.toByte()))
    }

    // ---------------------------------------------------------------- PNG

    /** Blocos que mudam como a imagem aparece. O resto (tEXt, iTXt, zTXt, eXIf, tIME e os de fabricante) sai. */
    private val PNG_FICAM = setOf("IHDR", "PLTE", "IDAT", "IEND", "tRNS", "gAMA", "cHRM", "sRGB", "iCCP", "cICP", "sBIT", "bKGD", "pHYs", "acTL", "fcTL", "fdAT")

    private fun blocoPng(saida: OutputStream, tipo: String, dados: ByteArray, ini: Int = 0, n: Int = dados.size) {
        fun u32(v: Int) = byteArrayOf((v ushr 24).toByte(), (v ushr 16).toByte(), (v ushr 8).toByte(), v.toByte())
        val t = tipo.toByteArray(Charsets.ISO_8859_1)
        val crc = CRC32().apply { update(t); update(dados, ini, n) }.value.toInt()
        saida.write(u32(n)); saida.write(t); saida.write(dados, ini, n); saida.write(u32(crc))
    }

    /** Tira os dados escondidos e, com [recomprimir], aperta de novo os mesmos pixels no nível máximo (sem perda). */
    fun limparPng(b: ByteArray, saida: OutputStream, recomprimir: Boolean) {
        if (formato(b) != Formato.Png) throw ImagemInvalida("Não é PNG")
        class Bloco(val tipo: String, val ini: Int, val n: Int)
        val blocos = ArrayList<Bloco>()
        var orientacao = 1
        var i = 8
        while (i + 12 <= b.size) {
            val n = u32(b, i); val tipo = texto(b, i + 4)
            if (n < 0 || i + 12L + n > b.size) throw ImagemInvalida("PNG cortado ou corrompido")
            if (tipo == "eXIf") orientacao = orientacaoTiff(b, i + 8, i + 8 + n)
            if (tipo in PNG_FICAM) blocos += Bloco(tipo, i + 8, n)
            i += 12 + n
            if (tipo == "IEND") break
        }
        if (blocos.none { it.tipo == "IDAT" } || blocos.lastOrNull()?.tipo != "IEND") throw ImagemInvalida("PNG cortado ou corrompido")
        val novo: ByteArray? = if (!recomprimir) null else {
            val partes = blocos.filter { it.tipo == "IDAT" }
            val fluxo = java.io.SequenceInputStream(java.util.Collections.enumeration(partes.map { java.io.ByteArrayInputStream(b, it.ini, it.n) }))
            val fora = ByteArrayOutputStream(partes.sumOf { it.n })
            val d = Deflater(Deflater.BEST_COMPRESSION)
            try { DeflaterOutputStream(fora, d, 32_768).use { o -> InflaterInputStream(fluxo).use { it.copyTo(o, 32_768) } } } finally { d.end() }
            fora.toByteArray().takeIf { it.size < partes.sumOf { p -> p.n } }
        }
        saida.write(ASSINATURA_PNG)
        var gravou = false
        for (p in blocos) {
            if (p.tipo == "IDAT" && novo != null) { if (!gravou) blocoPng(saida, "IDAT", novo); gravou = true } else blocoPng(saida, p.tipo, b, p.ini, p.n)
            if (p.tipo == "IHDR" && orientacao != 1) blocoPng(saida, "eXIf", exifSoOrientacao(orientacao))
        }
    }

    // ---------------------------------------------------------------- WebP

    private fun limparWebp(b: ByteArray, saida: OutputStream) {
        var orientacao = 1
        val corpo = ByteArrayOutputStream(b.size)
        val fim = minOf(b.size.toLong(), 8L + (u32le(b, 4).toLong() and 0xFFFFFFFFL)).toInt()
        var vp8x = -1
        fun bloco(tipo: String, dados: ByteArray, ini: Int, n: Int) {
            corpo.write(tipo.toByteArray(Charsets.ISO_8859_1)); repeat(4) { corpo.write(n ushr (8 * it)) }
            corpo.write(dados, ini, n); if (n % 2 == 1) corpo.write(0)
        }
        var i = 12
        while (i + 8 <= fim) {
            val tipo = texto(b, i); val n = u32le(b, i + 4)
            if (n < 0 || i + 8L + n > b.size) throw ImagemInvalida("WebP cortado ou corrompido")
            val ini = i + 8
            when (tipo) {
                "EXIF" -> orientacao = orientacaoTiff(b, if (texto(b, ini, 4) == "Exif") ini + 6 else ini, ini + n)
                "XMP " -> {}
                "VP8X" -> { vp8x = corpo.size() + 8; bloco(tipo, b, ini, n) }
                "VP8 ", "VP8L", "ALPH", "ANIM", "ANMF", "ICCP" -> bloco(tipo, b, ini, n)
                else -> {}
            }
            i = ini + n + n % 2
        }
        if (corpo.size() == 0) throw ImagemInvalida("WebP sem imagem")
        val comOrientacao = orientacao != 1 && vp8x >= 0
        if (comOrientacao) exifSoOrientacao(orientacao).let { bloco("EXIF", it, 0, it.size) }
        val c = corpo.toByteArray()
        if (vp8x >= 0) c[vp8x] = ((c[vp8x].toInt() and (0x08 or 0x04).inv()) or (if (comOrientacao) 0x08 else 0)).toByte()
        saida.write("RIFF".toByteArray()); repeat(4) { saida.write((c.size + 4) ushr (8 * it)) }
        saida.write("WEBP".toByteArray()); saida.write(c)
    }
}
