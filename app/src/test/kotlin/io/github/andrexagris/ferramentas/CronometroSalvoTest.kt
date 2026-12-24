package io.github.andrexagris.ferramentas

import io.github.andrexagris.ferramentas.logica.CronometroSalvo
import io.github.andrexagris.ferramentas.logica.PassosDoDia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CronometroSalvoTest {
    @Test
    fun pausaVoltaEGuarda() {
        var c = CronometroSalvo().alternar(1_000)
        assertTrue(c.rodando); assertEquals(500, c.tempo(1_500))
        c = c.volta(3_000).alternar(4_000)
        assertFalse(c.rodando); assertEquals(3_000, c.tempo(99_000)); assertEquals(listOf(2_000L), c.voltas)
        c = CronometroSalvo.de(c.texto()).alternar(10_000)
        assertEquals(3_100, c.tempo(10_100))
        assertEquals(3_000, c.tempo(9_000)) // relógio atrasado
        assertEquals(CronometroSalvo(), CronometroSalvo.de(""))
        assertEquals(CronometroSalvo(5, 6), CronometroSalvo.de("5|6|"))
    }

    @Test
    fun passosSobrevivemAoReinicio() {
        var p = PassosDoDia().com(5_000f, "a")
        assertEquals(0f, p.passos)
        p = p.com(5_300f, "a"); assertEquals(300f, p.passos)
        p = PassosDoDia.de(p.texto())!!.com(20f, "a"); assertEquals(320f, p.passos)
        p = p.com(50f, "a"); assertEquals(350f, p.passos)
        p = p.com(60f, "b"); assertEquals(0f, p.passos)
        assertNull(PassosDoDia.de(""))
    }
}
