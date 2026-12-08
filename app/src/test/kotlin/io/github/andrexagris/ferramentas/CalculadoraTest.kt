package io.github.andrexagris.ferramentas

import io.github.andrexagris.ferramentas.logica.Calculadora
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CalculadoraTest {
    private fun c(e: String) = Calculadora.calcular(e)

    @Test fun operacoesBasicas() {
        assertEquals(5.0, c("2+3"), 1e-9)
        assertEquals(-1.0, c("2−3"), 1e-9)
        assertEquals(6.0, c("2×3"), 1e-9)
        assertEquals(2.5, c("5÷2"), 1e-9)
        assertEquals(14.0, c("2+3×4"), 1e-9)
        assertEquals(20.0, c("(2+3)×4"), 1e-9)
        assertEquals(1.5, c("1,5"), 1e-9)
    }

    @Test fun divisaoParaBaixo() {
        assertEquals(3.0, c("10⌊÷⌋3"), 1e-9) // moedas ÷ 3
        assertEquals(2.0, c("8⌊÷⌋3"), 1e-9)
        assertEquals(-4.0, c("−10⌊÷⌋3"), 1e-9) // para baixo mesmo nos negativos
        assertEquals(3.0, c("10//3"), 1e-9)
    }

    @Test fun potenciaERaiz() {
        assertEquals(8.0, c("2^3"), 1e-9)
        assertEquals(512.0, c("2^3^2"), 1e-9) // potência associa à direita
        assertEquals(-4.0, c("−2^2"), 1e-9)
        assertEquals(3.0, c("√9"), 1e-9)
        assertEquals(5.0, c("√(9+16)"), 1e-9)
        assertEquals(7.0, c("1+√36"), 1e-9)
        assertEquals(18.0, c("2×3^2"), 1e-9)
    }

    @Test fun porcentagem() {
        assertEquals(0.1, c("10%"), 1e-9)
        assertEquals(220.0, c("200+10%"), 1e-9)
        assertEquals(180.0, c("200−10%"), 1e-9)
        assertEquals(20.0, c("200×10%"), 1e-9)
        assertEquals(70.0, c("50+200×10%"), 1e-9)
    }

    @Test fun parenteseAbertoNoFimContaComoFechado() {
        assertEquals(20.0, c("4×(2+3"), 1e-9)
    }

    @Test fun erros() {
        assertThrows(Calculadora.ErroConta::class.java) { c("1÷0") }
        assertThrows(Calculadora.ErroConta::class.java) { c("1⌊÷⌋0") }
        assertThrows(Calculadora.ErroConta::class.java) { c("2+") }
        assertThrows(Calculadora.ErroConta::class.java) { c("√(−4)") }
        assertThrows(Calculadora.ErroConta::class.java) { c("") }
        assertThrows(Calculadora.ErroConta::class.java) { c("2)") }
    }

    @Test fun formatacao() {
        assertEquals("3", Calculadora.formatar(3.0))
        assertEquals("2,5", Calculadora.formatar(2.5))
        assertEquals("0,3333333333", Calculadora.formatar(1.0 / 3))
        assertEquals("0,3", Calculadora.formatar(0.1 + 0.2))
        assertEquals("−4", Calculadora.formatar(-4.0))
    }
}
