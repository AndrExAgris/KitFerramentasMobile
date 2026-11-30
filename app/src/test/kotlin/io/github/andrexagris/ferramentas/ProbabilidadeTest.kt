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

    @Test
    fun proximaCarta() {
        // Uno: 108 cartas, 7 na minha mão sem verdes. Próxima verde = 25 / 101.
        assertEquals(25.0 / 101, io.github.andrexagris.ferramentas.ui.ferramentas.estatistica.chanceProxima(25, 0, 101), eps)
        // 21: viram 10 cartas, nenhum ás. Próximo ás = 4 / 42.
        assertEquals(4.0 / 42, io.github.andrexagris.ferramentas.ui.ferramentas.estatistica.chanceProxima(4, 0, 42), eps)
        assertEquals(0.0, io.github.andrexagris.ferramentas.ui.ferramentas.estatistica.chanceProxima(4, 4, 40), eps)
        // Pelo menos um ás nas próximas 2 de 42 não vistas.
        val dois = 1 - (38.0 / 42) * (37.0 / 41)
        assertEquals(dois, io.github.andrexagris.ferramentas.ui.ferramentas.estatistica.chanceProxima(4, 0, 42, 2), 1e-12)
        io.github.andrexagris.ferramentas.ui.ferramentas.estatistica.BARALHOS.forEach { b ->
            b.agrupamentos.forEach { a -> assertEquals("${b.nome}/${a.nome}", b.agrupamentos.first().total, a.total) }
        }
    }

    @Test
    fun categoriasPersonalizadas() {
        val c = io.github.andrexagris.ferramentas.ui.ferramentas.estatistica.lerCategorias("Terreno: 24\nCriatura 20\n\nMágica x 16")
        assertEquals(listOf("Terreno" to 24, "Criatura" to 20, "Mágica" to 16), c)
    }

    @Test
    fun estimativaDeSaude() {
        // 1200 mAh para subir 30 pontos e 800 mAh para cair 20 → 4000 mAh nas duas fases; fábrica 4500 → 88,9%.
        val r = io.github.andrexagris.ferramentas.servicos.EstimativaSaude.calcular(1200f, 30f, 800f, 20f, 4500)!!
        assertEquals(4000f, r.capacidadeMah, 0.01f)
        assertEquals(88.89f, r.saudePct!!, 0.01f)
        assertEquals(4000f, r.capCarga!!, 0.01f)
        // Fase com variação pequena demais não entra.
        val so = io.github.andrexagris.ferramentas.servicos.EstimativaSaude.calcular(1200f, 30f, 100f, 3f, 4500)!!
        assertEquals(null, so.capUso)
        assertEquals(null, io.github.andrexagris.ferramentas.servicos.EstimativaSaude.calcular(100f, 2f, 50f, 1f, 4500))
    }
}
