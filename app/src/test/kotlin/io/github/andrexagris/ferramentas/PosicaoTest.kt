package io.github.andrexagris.ferramentas

import io.github.andrexagris.ferramentas.base.gpx
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.logica.deslocou
import io.github.andrexagris.ferramentas.logica.grausMinutos
import io.github.andrexagris.ferramentas.logica.pontoCardeal
import io.github.andrexagris.ferramentas.logica.rumoInteiro
import io.github.andrexagris.ferramentas.servicos.PontoTrajeto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PosicaoTest {
    @Test
    fun paradoNaoSomaDistancia() {
        assertFalse(deslocou(4.0, 8f, 0.1f))   // tremida do GPS
        assertFalse(deslocou(1.4, 5f, 1.4f))   // passo curto: espera juntar 2 m
        assertTrue(deslocou(2.8, 5f, 1.4f))    // caminhando
        assertTrue(deslocou(20.0, 8f, 0.2f))   // longe demais para ser tremida
        assertFalse(deslocou(50.0, 40f, 10f))  // posição ruim demais
        assertFalse(deslocou(5.0, 8f, null)); assertTrue(deslocou(9.0, 8f, null))
    }

    @Test
    fun rumoDaAVolta() {
        assertEquals(0, rumoInteiro(359.7f)); assertEquals("N", pontoCardeal(359.7f)); assertEquals("L", pontoCardeal(90f)); assertEquals("NO", pontoCardeal(315f))
    }

    @Test
    fun grausMinutosSegundos() {
        assertEquals("23°32'51,2\" S", grausMinutos(-(23 + 32 / 60.0 + 51.2 / 3600), true))
        assertEquals("49°00'00,0\" O", grausMinutos(-48.9999999, false))
    }

    @Test
    fun zeroNegativo() {
        assertEquals("0,0", num(-0.04)); assertEquals("-0,1", num(-0.06))
    }

    @Test
    fun gpxTemOsPontos() {
        val t = gpx(listOf(PontoTrajeto(0, -26.3, -48.8, 5.0, 4f, null), PontoTrajeto(1000, -26.31, -48.81, null, 4f, null)))
        assertTrue("<trkpt lat=\"-26.3\" lon=\"-48.8\"><ele>5.0</ele><time>1970-01-01T00:00:00Z</time></trkpt>" in t)
        assertEquals(2, Regex("<trkpt ").findAll(t).count())
    }
}
