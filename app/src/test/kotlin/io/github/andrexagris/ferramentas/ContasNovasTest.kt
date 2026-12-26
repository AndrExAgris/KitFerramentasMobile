package io.github.andrexagris.ferramentas

import io.github.andrexagris.ferramentas.logica.Equacoes
import io.github.andrexagris.ferramentas.logica.Fracao
import io.github.andrexagris.ferramentas.logica.Numeros
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger

class NumerosTest {
    @Test fun pequenosContraForcaBruta() {
        val fib = generateSequence(0L to 1L) { it.second to it.first + it.second }.map { it.first }.takeWhile { it <= 3000 }.toSet()
        for (n in 0L..3000L) {
            val a = Numeros.analisar(n)
            val d = (1..n).filter { n % it == 0L }
            assertEquals("primo $n", d.size == 2, a.primo)
            if (n > 0) { assertEquals(d.take(Numeros.MAX_DIVISORES), a.divisores); assertEquals(d.size.toLong(), a.quantosDivisores); assertEquals(BigInteger.valueOf(d.sum()), a.somaDivisores) }
            assertEquals("perfeito $n", n > 0 && d.sum() == 2 * n, a.perfeito)
            assertEquals("fibonacci $n", n in fib, a.fibonacci != null)
            assertEquals("quadrado $n", (0..60L).any { it * it == n }, a.raiz != null)
            assertEquals("triangular $n", (0..100L).any { it * (it + 1) / 2 == n }, a.triangular != null)
            if (n > 1) assertEquals(n, a.fatores.fold(1L) { t, (p, e) -> t * BigInteger.valueOf(p).pow(e).toLong() })
        }
    }

    @Test fun grandesSemTravar() {
        val t0 = System.nanoTime()
        assertTrue(Numeros.primo(999_999_999_999_999_989L))
        // Produto de dois primos de 9 dígitos: o pior caso para fatorar.
        assertEquals(listOf(999_999_929L to 1, 999_999_937L to 1), Numeros.analisar(999_999_929L * 999_999_937L).fatores)
        assertEquals(listOf(999_999_937L to 2), Numeros.analisar(999_999_937L * 999_999_937L).fatores)
        // 18 dígitos com o maior número de divisores: 103.680.
        val a = Numeros.analisar(897_612_484_786_617_600L)
        assertEquals(103_680L, a.quantosDivisores); assertEquals(Numeros.MAX_DIVISORES, a.divisores.size)
        Numeros.analisar(Numeros.MAXIMO)
        assertTrue(Numeros.analisar(137_438_691_328L).perfeito)
        assertTrue("demorou", System.nanoTime() - t0 < 5_000_000_000)
    }

    @Test fun romanosEPosicoes() {
        assertEquals("MMXXVI", Numeros.romano(2026)); assertEquals("MMMCMXCIX", Numeros.romano(3999)); assertEquals("CDXLIV", Numeros.romano(444))
        assertNull(Numeros.romano(0)); assertNull(Numeros.romano(4000))
        assertEquals(10, Numeros.analisar(55).fibonacci); assertEquals(10L, Numeros.analisar(55).triangular)
        assertFalse(Numeros.analisar(1).primo); assertFalse(Numeros.analisar(1).perfeito)
    }
}

class EquacoesTest {
    private fun f(s: String) = Fracao.ler(s)!!

    @Test fun lerFracoes() {
        assertEquals("1,5", f("1,5").toString()); assertEquals("−0,75", f("-3/4").toString()); assertEquals("2/3", f(" 4/6 ").toString())
        assertEquals("−2/3 ≈ −0,666667", f("-2/3").comDecimal())
        for (ruim in listOf("", "-", "abc", "1/0", "1e9", "1,2,3", ".", "1234567890123")) assertNull(ruim, Fracao.ler(ruim))
    }

    @Test fun primeiroGrau() {
        assertEquals("x = 2,5", Equacoes.primeiroGrau(f("2"), f("-5")).resposta)
        assertEquals("x = 5", Equacoes.primeiroGrau(f("3"), f("5"), f("2"), f("10")).resposta)
        assertEquals("Sem solução", Equacoes.primeiroGrau(f("2"), f("1"), f("2"), f("3")).resposta)
        assertEquals("Infinitas soluções", Equacoes.primeiroGrau(f("2"), f("1"), f("2"), f("1")).resposta)
        assertEquals("x = 0", Equacoes.primeiroGrau(f("7"), f("0")).resposta)
    }

    @Test fun segundoGrau() {
        assertEquals("x₁ = 3\nx₂ = 2", Equacoes.segundoGrau(f("1"), f("-5"), f("6")).resposta)
        assertEquals("x = −1", Equacoes.segundoGrau(f("1"), f("2"), f("1")).resposta)
        assertEquals("Sem raízes reais", Equacoes.segundoGrau(f("1"), f("0"), f("1")).resposta)
        assertEquals("x₁ ≈ 1,414214\nx₂ ≈ −1,414214", Equacoes.segundoGrau(f("1"), f("0"), f("-2")).resposta)
        assertTrue(Equacoes.segundoGrau(f("1"), f("0"), f("-4/9")).passos.any { "√(16/9)" in it.conta })
        assertEquals("x = 3", Equacoes.segundoGrau(f("0"), f("2"), f("-6")).resposta)
        // Confere trocando na equação, com raízes inexatas.
        for (x in Equacoes.segundoGrau(f("2,5"), f("-7/3"), f("-4")).valores) assertEquals(0.0, 2.5 * x.toDouble() * x.toDouble() - 7.0 / 3 * x.toDouble() - 4, 1e-9)
    }

    @Test fun sistemas() {
        fun s(vararg l: String) = Equacoes.sistema(l.map { it.split(" ").map(::f) })
        assertEquals("x = 3\ny = 2", s("1 1 5", "1 -1 1").resposta)
        assertEquals("x = 2\ny = 3\nz = −1", s("2 1 -1 8", "-3 -1 2 -11", "-2 1 2 -3").resposta)
        assertEquals("x = 5\ny = 7", s("0 1 7", "1 0 5").resposta) // precisa trocar as linhas
        assertEquals("Sistema impossível", s("1 1 1", "2 2 3").resposta)
        assertEquals("Infinitas soluções", s("1 1 1", "2 2 2").resposta)
        assertEquals("Infinitas soluções", s("1 1 1 1", "2 2 2 2", "1 0 0 1").resposta)
        assertEquals("Sistema impossível", s("0 0 1", "0 0 0").resposta)
        assertEquals("Sistema impossível", s("1 1 1 1", "1 1 1 2", "0 0 0 0").resposta)
    }

    @Test fun sistemasAleatoriosConferem() {
        val r = java.util.Random(7)
        repeat(500) {
            val n = 2 + r.nextInt(2)
            val m = List(n) { List(n + 1) { Fracao.de((r.nextInt(19) - 9).toLong(), (1 + r.nextInt(3)).toLong()) } }
            val s = Equacoes.sistema(m)
            if (s.valores.isNotEmpty()) m.forEach { l ->
                assertEquals(l.last().decimal().toDouble(), (0 until n).sumOf { l[it].decimal().toDouble() * s.valores[it].toDouble() }, 1e-6)
            }
        }
    }

    @Test fun passosLegiveis() {
        val p = Equacoes.segundoGrau(f("1"), f("-5"), f("6")).passos
        assertEquals("x² − 5x + 6 = 0\na = 1, b = −5, c = 6", p[0].conta)
        assertEquals("Δ = (−5)² − 4 · 1 · 6\nΔ = 25 − 24\nΔ = 1", p[1].conta)
        assertEquals("0", Equacoes.expressao(listOf(Fracao.ZERO to "x")))
    }
}
