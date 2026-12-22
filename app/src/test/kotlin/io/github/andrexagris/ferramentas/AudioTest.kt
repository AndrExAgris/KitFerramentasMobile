package io.github.andrexagris.ferramentas

import io.github.andrexagris.ferramentas.base.TAXA_AUDIO
import io.github.andrexagris.ferramentas.base.dbfs
import io.github.andrexagris.ferramentas.base.espectro
import io.github.andrexagris.ferramentas.base.mascaraDe
import io.github.andrexagris.ferramentas.base.notaDe
import io.github.andrexagris.ferramentas.base.picoEspectro
import io.github.andrexagris.ferramentas.base.ponderacaoA
import io.github.andrexagris.ferramentas.base.rms
import io.github.andrexagris.ferramentas.base.yin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

class AudioTest {
    private fun seno(freq: Double, n: Int = 4096, amp: Double = 1.0) =
        FloatArray(n) { (amp * sin(2 * PI * freq * it / TAXA_AUDIO)).toFloat() }

    @Test
    fun nivelDoSinal() {
        assertEquals(1 / sqrt(2.0), rms(seno(1000.0)), 0.01)
        assertEquals(0.0, dbfs(1.0), 1e-9)
        assertEquals(-20.0, dbfs(0.1), 1e-9)
        // Silêncio não vira -infinito.
        assertEquals(-180.0, dbfs(0.0), 1e-9)
    }

    @Test
    fun ponderacaoAConfereComATabelaDaNorma() {
        // IEC 61672: 0 dB em 1 kHz, −19,1 dB em 100 Hz, −1,1 dB em 8 kHz.
        assertEquals(0.0, ponderacaoA(1000.0), 0.1)
        assertEquals(-19.1, ponderacaoA(100.0), 0.2)
        assertEquals(-1.1, ponderacaoA(8000.0), 0.2)
        assertEquals(-200.0, ponderacaoA(0.0), 0.0)
    }

    @Test
    fun afinadorAchaAFrequenciaEANota() {
        val f = yin(seno(440.0))
        assertNotNull(f)
        assertEquals(440.0, f!!, 1.0)
        assertNull(yin(FloatArray(4096)))
        val la = notaDe(440.0)
        assertEquals("Lá", la.nome); assertEquals(4, la.oitava); assertEquals(0.0, la.cents, 1e-6)
        val doCentral = notaDe(261.63)
        assertEquals("Dó", doCentral.nome); assertEquals(4, doCentral.oitava)
        // Meio semitom acima de lá4 menos um pouco: ainda lá, com uns +49 cents.
        assertEquals(49.0, notaDe(440.0 * Math.pow(2.0, 49.0 / 1200)).cents, 0.01)
    }

    @Test
    fun picoDoEspectro() {
        val (freq, _) = picoEspectro(espectro(seno(1000.0)), TAXA_AUDIO, 50.0, 5000.0)
        assertEquals(1000.0, freq, TAXA_AUDIO / 4096.0)
    }

    @Test
    fun mascaraDeRede() {
        assertEquals(0xFFFFFF00.toInt(), mascaraDe(24))
        assertEquals(0, mascaraDe(0))
        assertEquals(-1, mascaraDe(32))
    }
}
