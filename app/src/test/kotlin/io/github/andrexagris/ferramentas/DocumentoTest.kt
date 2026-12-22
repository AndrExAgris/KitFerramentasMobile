package io.github.andrexagris.ferramentas

import io.github.andrexagris.ferramentas.logica.Documento
import io.github.andrexagris.ferramentas.logica.Ponto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DocumentoTest {
    /** Imagem escura com um quadrilátero claro (teste de ponto dentro de polígono convexo). */
    private fun imagem(w: Int, h: Int, quad: List<Ponto>): IntArray {
        val p = Documento.ordenar(quad)
        return IntArray(w * h) { i ->
            val x = i % w + 0.5; val y = i / w + 0.5
            val dentro = (0 until 4).all { k ->
                val a = p[k]; val b = p[(k + 1) % 4]
                (b.x - a.x) * (y - a.y) - (b.y - a.y) * (x - a.x) >= 0
            }
            if (dentro) 220 else 40
        }
    }

    private fun perto(esperado: Ponto, achado: Ponto, tol: Double = 2.0) {
        assertEquals("x de $esperado", esperado.x, achado.x, tol); assertEquals("y de $esperado", esperado.y, achado.y, tol)
    }

    @Test
    fun ordenaOsCantosEmQualquerOrdem() {
        val certo = listOf(Ponto(10.0, 10.0), Ponto(90.0, 12.0), Ponto(88.0, 120.0), Ponto(8.0, 118.0))
        assertEquals(certo, Documento.ordenar(listOf(certo[2], certo[0], certo[3], certo[1])))
    }

    @Test
    fun achaFolhaInclinadaEmPerspectiva() {
        val quad = listOf(Ponto(30.0, 20.0), Ponto(170.0, 35.0), Ponto(185.0, 230.0), Ponto(15.0, 215.0))
        val achados = Documento.detectar(imagem(200, 260, quad), 200, 260)
        assertNotNull(achados)
        quad.zip(achados!!).forEach { (e, a) -> perto(e, a) }
    }

    @Test
    fun semContrasteNaoAcha() {
        assertNull(Documento.detectar(IntArray(100 * 100) { 128 }, 100, 100))
        // Imagem quase toda clara: não há fundo, então não há folha para recortar.
        assertNull(Documento.detectar(IntArray(100 * 100) { if (it < 50) 10 else 200 }, 100, 100))
        // Região clara pequena demais (menos de 10% da imagem).
        val pequeno = listOf(Ponto(10.0, 10.0), Ponto(20.0, 10.0), Ponto(20.0, 20.0), Ponto(10.0, 20.0))
        assertNull(Documento.detectar(imagem(100, 100, pequeno), 100, 100))
    }

    @Test
    fun tamanhoUsaOsMaioresLados() {
        val cantos = listOf(Ponto(0.0, 0.0), Ponto(100.0, 0.0), Ponto(110.0, 150.0), Ponto(-10.0, 150.0))
        val (l, a) = Documento.tamanho(cantos)
        assertEquals(120, l)
        assertEquals(150, a)
    }

    @Test
    fun otsuSeparaDoisTons() {
        val t = Documento.otsu(IntArray(1000) { if (it < 600) 40 else 220 })
        org.junit.Assert.assertTrue(t != null && t in 40 until 220)
        assertNull(Documento.otsu(IntArray(10) { 128 }))
    }
}
