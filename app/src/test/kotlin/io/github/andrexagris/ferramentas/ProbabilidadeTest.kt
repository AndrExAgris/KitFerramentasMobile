package io.github.andrexagris.ferramentas

import io.github.andrexagris.ferramentas.base.Binomial
import io.github.andrexagris.ferramentas.base.ErroExpressao
import io.github.andrexagris.ferramentas.base.ExpressaoDados
import io.github.andrexagris.ferramentas.base.Hipergeometrica
import io.github.andrexagris.ferramentas.base.porcentagem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ProbabilidadeTest {
    private val eps = 1e-9

    @Test
    fun doisDados() {
        val d = ExpressaoDados.calcular("2d6")
        assertEquals(2, d.minimo); assertEquals(12, d.maximo)
        assertEquals(6.0 / 36, d.p(7), eps)
        assertEquals(1.0 / 36, d.p(12), eps)
        assertEquals(7.0, d.media, eps)
        assertEquals(1.0, d.probs.sum(), eps)
    }

    @Test
    fun constantesEMisturas() {
        val d = ExpressaoDados.calcular("1d20 + 3")
        assertEquals(4, d.minimo); assertEquals(23, d.maximo); assertEquals(0.05, d.p(10), eps)
        val m = ExpressaoDados.calcular("3d6+1d4")
        assertEquals(4, m.minimo); assertEquals(22, m.maximo); assertEquals(13.0, m.media, eps)
        val s = ExpressaoDados.calcular("d6-1")
        assertEquals(0, s.minimo); assertEquals(5, s.maximo)
        assertEquals(50.5, ExpressaoDados.calcular("d%").media, eps)
    }

    @Test
    fun manterMaiores() {
        // Vantagem: P(maior de 2d20 = 20) = 1 − (19/20)² = 0,0975.
        val v = ExpressaoDados.calcular("2d20kh1")
        assertEquals(0.0975, v.p(20), eps)
        assertEquals(1.0 / 400, v.p(1), eps)
        // Desvantagem: P(menor = 1) = 0,0975.
        assertEquals(0.0975, ExpressaoDados.calcular("2d20kl1").p(1), eps)
        // 4d6 mantendo os 3 maiores: média conhecida ≈ 12,2446.
        val a = ExpressaoDados.calcular("4d6kh3")
        assertEquals(3, a.minimo); assertEquals(18, a.maximo)
        assertEquals(12.244598765, a.media, 1e-6)
        assertEquals(1.0, a.probs.sum(), eps)
        assertEquals(21.0 / 1296, a.p(18), eps)
    }

    @Test
    fun errosComMensagem() {
        listOf("", "2d", "2d6+", "abc", "0d6", "2d6kh3", "200d6").forEach { e ->
            assertThrows(e, ErroExpressao::class.java) { ExpressaoDados.calcular(e) }
        }
    }

    @Test
    fun moedas() {
        val d = Binomial.distribuicao(10, 0.5)
        assertEquals(252.0 / 1024, d.p(5), eps)
        assertEquals(1.0, d.probs.sum(), 1e-9)
        assertEquals(1 - 1.0 / 1024, d.peloMenos(1), eps)
        assertEquals(1.0, Binomial.distribuicao(5, 1.0).p(5), eps)
    }

    @Test
    fun cartas() {
        // 20 cartas de interesse em 100, comprando 5: P(nenhuma) = C(80,5)/C(100,5).
        val d = Hipergeometrica.distribuicao(100, 20, 5)
        val nenhuma = (80.0 * 79 * 78 * 77 * 76) / (100.0 * 99 * 98 * 97 * 96)
        assertEquals(nenhuma, d.p(0), 1e-12)
        assertEquals(1 - nenhuma, d.peloMenos(1), 1e-12)
        assertEquals(1.0, d.probs.sum(), 1e-9)
        // Comprar mais que as que não interessam obriga a vir alguma.
        assertEquals(0.0, Hipergeometrica.distribuicao(10, 8, 5).p(2), eps)
        assertEquals(1.0, Hipergeometrica.distribuicao(10, 8, 5).peloMenos(3), eps)
    }

    @Test
    fun textoDePorcentagem() {
        assertEquals("50,00%", porcentagem(0.5))
        assertEquals("< 0,01%", porcentagem(0.00001))
        assertEquals("100%", porcentagem(1.0))
    }
}
