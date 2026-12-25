package io.github.andrexagris.ferramentas

import io.github.andrexagris.ferramentas.logica.DadosImagem
import io.github.andrexagris.ferramentas.logica.ExtrairDados
import io.github.andrexagris.ferramentas.logica.ExtrairDados.Tipo
import io.github.andrexagris.ferramentas.logica.PaginaMostrada
import io.github.andrexagris.ferramentas.logica.Paginas
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class PaginasTest {
    @Test fun lerIntervalos() {
        assertEquals(listOf(1..3, 5..5, 8..10), Paginas.intervalos("1-3, 5; 8-", 10))
        assertEquals(listOf(2..4), Paginas.intervalos("2 a 4", 10))
        assertEquals(listOf(2..4, 1..1), Paginas.intervalos("2 até 4, 1", 10))
        assertEquals(listOf(1..4), Paginas.intervalos("-4", 10))
        for (ruim in listOf("", " , ", "abc", "0", "11", "5-3", "1-2-3", "-", "99999999999")) assertThrows(ruim, Paginas.ErroIntervalo::class.java) { Paginas.intervalos(ruim, 10) }
    }

    @Test fun partesFechamOTotal() {
        assertEquals(listOf(1..2, 3..4, 5..5), Paginas.partes(5, 2))
        assertEquals(listOf(1..3), Paginas.partes(3, 10))
    }

    @Test fun livretoDobradoLeEmSequencia() {
        assertEquals(listOf(Paginas.LadoLivreto(3, 0), Paginas.LadoLivreto(1, 2)), Paginas.livreto(4))
        assertEquals(listOf(Paginas.LadoLivreto(7, 0), Paginas.LadoLivreto(1, 6), Paginas.LadoLivreto(5, 2), Paginas.LadoLivreto(3, 4)), Paginas.livreto(8))
        assertEquals(Paginas.LadoLivreto(null, 0), Paginas.livreto(5)[0])
        // Simula a leitura: a metade direita da frente e a esquerda do verso são a mesma folha de papel, na ordem das páginas.
        for (n in 1..33) {
            val l = Paginas.livreto(n)
            val ida = l.chunked(2).flatMap { (f, v) -> listOf(f.direita, v.esquerda) }
            val volta = l.chunked(2).asReversed().flatMap { (f, v) -> listOf(v.direita, f.esquerda) }
            assertEquals((0 until n).toList(), (ida + volta).filterNotNull())
        }
    }

    @Test fun posicaoNaPaginaGirada() {
        for (giro in listOf(0, 90, 180, 270, -90)) {
            val p = PaginaMostrada(10.0, 20.0, 200.0, 300.0, giro)
            // Ida e volta dá no mesmo ponto.
            val (x, y) = p.paraMostrada.depois(p.paraPagina).aplicar(33.0, 44.0)
            assertEquals(33.0, x, 1e-9); assertEquals(44.0, y, 1e-9)
            // Os 4 cantos da página caem nos 4 cantos do que se vê.
            val cantos = listOf(10.0 to 20.0, 210.0 to 20.0, 210.0 to 320.0, 10.0 to 320.0).map { p.paraMostrada.aplicar(it.first, it.second) }
            assertTrue(cantos.all { (a, b) -> (a == 0.0 || a == p.largura) && (b == 0.0 || b == p.altura) })
        }
        // Sem giro: imagem no canto de cima à esquerda, com metade da largura e quadrada.
        val m = PaginaMostrada(0.0, 0.0, 200.0, 300.0, 0).imagem(0.0, 0.0, 0.5, 1.0)
        assertEquals(0.0 to 200.0, m.aplicar(0.0, 0.0)); assertEquals(100.0 to 300.0, m.aplicar(1.0, 1.0))
        // Girada 90° no sentido horário: o canto de cima à esquerda que se vê é o de baixo à esquerda da página.
        val g = PaginaMostrada(0.0, 0.0, 200.0, 300.0, 90)
        assertEquals(0.0 to 0.0, g.paraPagina.aplicar(0.0, g.altura))
    }

    @Test fun encaixarNaoDistorceECentraliza() {
        val m = PaginaMostrada(0.0, 0.0, 100.0, 100.0, 90).encaixar(0.0, 0.0, 400.0, 200.0)
        val xs = listOf(0.0 to 0.0, 100.0 to 100.0).map { m.aplicar(it.first, it.second) }
        assertEquals(setOf(100.0, 300.0), xs.map { it.first }.toSet()); assertEquals(setOf(0.0, 200.0), xs.map { it.second }.toSet())
    }
}

class ExtrairDadosTest {
    private fun achar(t: String, tipo: Tipo) = ExtrairDados.extrair(t)[tipo].orEmpty().map { it.texto }

    @Test fun digitosVerificadores() {
        assertTrue(ExtrairDados.cpfValido("529.982.247-25"))
        assertFalse(ExtrairDados.cpfValido("529.982.247-26"))
        assertFalse(ExtrairDados.cpfValido("111.111.111-11"))
        assertTrue(ExtrairDados.cnpjValido("11.222.333/0001-81"))
        assertFalse(ExtrairDados.cnpjValido("11.222.333/0001-82"))
        // Exemplo do CNPJ alfanumérico publicado pela Receita Federal.
        assertTrue(ExtrairDados.cnpjValido("12.ABC.345/01DE-35"))
        assertFalse(ExtrairDados.cnpjValido("12.ABC.345/01DE-36"))
    }

    @Test fun achaEValidaCpfECnpj() {
        val r = ExtrairDados.extrair("CPF: 529.982.247-25 e CPF 52998224725. Outro: 123.456.789-00. CNPJ 11222333000181, 12.ABC.345/01DE-35")
        assertEquals(listOf(ExtrairDados.Achado(Tipo.Cpf, "529.982.247-25"), ExtrairDados.Achado(Tipo.Cpf, "123.456.789-00", valido = false)), r[Tipo.Cpf])
        assertEquals(listOf("11222333000181", "12.ABC.345/01DE-35"), r[Tipo.Cnpj]!!.map { it.texto })
        assertEquals(null, r[Tipo.Telefone])
    }

    @Test fun telefones() {
        assertEquals(listOf("(47) 99123-4567", "+55 11 3456-7890", "0800 722 1234", "4004-1234", "47991234568", "+351 912 345 678"),
            achar("Ligue (47) 99123-4567, +55 11 3456-7890, 0800 722 1234 ou 4004-1234. Zap 47991234568. Portugal +351 912 345 678", Tipo.Telefone))
        // Período, CEP, data, valor e código solto não são telefone.
        assertEquals(emptyList<String>(), achar("2020-2024, CEP 89201-000, 12/05/2026, R$ 3.456,78, pedido 4734567890", Tipo.Telefone))
        assertEquals(1, achar("(47) 99123-4567 e 47 99123 4567 e +55 47 99123-4567", Tipo.Telefone).size)
    }

    @Test fun datas() {
        assertEquals(listOf("12/05/2026", "1/2/26", "2026-12-25", "07.09.2026", "3 de março de 2026", "1º de maio"),
            achar("Em 12/05/2026 e 1/2/26, 2026-12-25, 07.09.2026; 3 de março de 2026 e 1º de maio.", Tipo.Data))
        assertEquals(emptyList<String>(), achar("31/02/2026, 45/10/2026, item 1.2.10, versão 10.0.1.2", Tipo.Data))
    }

    @Test fun valores() {
        assertEquals(listOf("R$ 1.234,56", "US$ 1,500.00", "2.500,00", "R$ 10"), achar("Total R$ 1.234,56 ou US$ 1,500.00; taxa 2.500,00 e R$ 10. Juros 12,50% e 3,25 kg", Tipo.Valor))
    }

    @Test fun emailsELinks() {
        val t = "Escreva para Joao.Silva@exemplo.com.br, veja https://exemplo.com/a?b=1 (ou www.site.org/x). Também loja.com.br."
        assertEquals(listOf("Joao.Silva@exemplo.com.br"), achar(t, Tipo.Email))
        assertEquals(listOf("https://exemplo.com/a?b=1", "www.site.org/x", "loja.com.br"), achar(t, Tipo.Link))
    }

    @Test fun textoVazioEGrande() {
        assertTrue(ExtrairDados.extrair("").isEmpty())
        // Texto ruim para expressões regulares: não pode demorar.
        val t0 = System.nanoTime()
        ExtrairDados.extrair("1".repeat(100_000)); ExtrairDados.extrair("a.".repeat(100_000)); ExtrairDados.extrair("47 9".repeat(50_000)); ExtrairDados.extrair("1.234.".repeat(30_000))
        assertTrue("demorou ${(System.nanoTime() - t0) / 1_000_000} ms", System.nanoTime() - t0 < 5_000_000_000)
    }
}

class DadosImagemTest {
    private fun limpar(b: ByteArray) = ByteArrayOutputStream().also { assertTrue(DadosImagem.limpar(b, it)) }.toByteArray()
    private fun b(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }
    private fun seg(m: Int, dados: ByteArray) = b(0xFF, m, (dados.size + 2) shr 8, (dados.size + 2) and 0xFF) + dados
    private fun contem(a: ByteArray, s: String) = String(a, Charsets.ISO_8859_1).contains(s)

    private val tiff = "II".toByteArray() + b(42, 0, 8, 0, 0, 0, 1, 0, 0x12, 0x01, 3, 0, 1, 0, 0, 0, 6, 0, 0, 0, 0, 0, 0, 0) + "Samsung GPS".toByteArray()
    private val dados = b(0xFF, 0xDA, 0, 4, 1, 2, 0x55, 0xFF, 0x00, 0x66, 0xFF, 0xD0, 0x77)

    @Test fun jpegPerdeOsDadosEGuardaAOrientacao() {
        val jpg = b(0xFF, 0xD8) + seg(0xE1, "Exif\u0000\u0000".toByteArray() + tiff) + seg(0xE1, "http://ns.adobe.com/xap".toByteArray()) +
            seg(0xE2, "ICC_PROFILE\u0000cor".toByteArray()) + seg(0xFE, "segredo".toByteArray()) + seg(0xDB, b(1, 2, 3)) + dados + b(0xFF, 0xD9) + "SEFT Image_UTC_Data".toByteArray()
        val r = limpar(jpg)
        for (s in listOf("Samsung", "adobe", "segredo", "SEFT", "UTC")) assertFalse(s, contem(r, s))
        assertTrue(contem(r, "ICC_PROFILE")); assertTrue(contem(r, "Exif"))
        // Os dados da imagem saem idênticos, e limpar de novo não muda nada.
        assertTrue(contem(r, String(dados, Charsets.ISO_8859_1)))
        assertArrayEquals(r, limpar(r))
        assertEquals(6, r[2 + 4 + 6 + 19].toInt())
    }

    @Test fun jpegCortadoAvisa() {
        assertThrows(DadosImagem.ImagemInvalida::class.java) { limpar(b(0xFF, 0xD8, 0xFF, 0xE1, 0x7F, 0xFF, 1, 2)) }
        assertThrows(DadosImagem.ImagemInvalida::class.java) { limpar(b(0xFF, 0xD8, 0xFF, 0xD9)) }
        assertFalse(DadosImagem.limpar("texto qualquer".toByteArray(), ByteArrayOutputStream()))
    }

    private fun png(pixels: ByteArray, nivel: Int, extra: Boolean): ByteArray {
        fun u32(v: Int) = b(v ushr 24, v ushr 16 and 0xFF, v ushr 8 and 0xFF, v and 0xFF)
        fun bloco(t: String, d: ByteArray) = u32(d.size) + t.toByteArray() + d + u32(java.util.zip.CRC32().apply { update(t.toByteArray()); update(d) }.value.toInt())
        val z = ByteArrayOutputStream().also { o -> java.util.zip.DeflaterOutputStream(o, java.util.zip.Deflater(nivel)).use { it.write(pixels) } }.toByteArray()
        return b(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) + bloco("IHDR", u32(100) + u32(99) + b(8, 0, 0, 0, 0)) +
            (if (extra) bloco("tEXt", "Autor\u0000Fulano".toByteArray()) else ByteArray(0)) +
            bloco("IDAT", z.copyOf(z.size / 2)) + bloco("IDAT", z.copyOfRange(z.size / 2, z.size)) + bloco("IEND", ByteArray(0))
    }

    @Test fun pngRecomprimidoTemOsMesmosPixels() {
        val pixels = ByteArray(101 * 99) { if (it % 101 == 0) 0 else (it % 7).toByte() }
        val original = png(pixels, 0, extra = true)
        val r = ByteArrayOutputStream().also { DadosImagem.limparPng(original, it, recomprimir = true) }.toByteArray()
        assertTrue(r.size < original.size / 2); assertFalse(contem(r, "Fulano"))
        val i = String(r, Charsets.ISO_8859_1).indexOf("IDAT") + 4
        assertArrayEquals(pixels, java.util.zip.InflaterInputStream(r.inputStream(i, r.size - i)).readBytes())
    }

    @Test fun webpPerdeExifEXmp() {
        fun bloco(t: String, d: ByteArray) = t.toByteArray() + b(d.size and 0xFF, d.size shr 8, 0, 0) + d + if (d.size % 2 == 1) b(0) else ByteArray(0)
        val corpo = "WEBP".toByteArray() + bloco("VP8X", b(0x0C, 0, 0, 0, 9, 0, 0, 9, 0, 0)) + bloco("VP8 ", b(1, 2, 3)) + bloco("EXIF", tiff) + bloco("XMP ", "Fulano".toByteArray())
        val r = limpar("RIFF".toByteArray() + b(corpo.size and 0xFF, corpo.size shr 8, 0, 0) + corpo)
        assertFalse(contem(r, "Samsung")); assertFalse(contem(r, "Fulano"))
        assertEquals(0x08, r[20].toInt()) // só o EXIF da orientação
        assertEquals(r.size - 8, r[4].toInt() and 0xFF)
        assertArrayEquals(r, limpar(r))
    }
}
