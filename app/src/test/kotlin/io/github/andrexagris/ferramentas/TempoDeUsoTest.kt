package io.github.andrexagris.ferramentas

import io.github.andrexagris.ferramentas.base.EventoUso
import io.github.andrexagris.ferramentas.base.EventoUso.Tipo
import io.github.andrexagris.ferramentas.base.tempoPorApp
import org.junit.Assert.assertEquals
import org.junit.Test

class TempoDeUsoTest {
    private fun abriu(app: String, t: Long, tela: String = "a") = EventoUso(app, tela, t, Tipo.Abriu)
    private fun saiu(app: String, t: Long, tela: String = "a") = EventoUso(app, tela, t, Tipo.Saiu)

    @Test
    fun somaAsVezesQueOAppFicouAberto() {
        val r = tempoPorApp(listOf(abriu("x", 100), saiu("x", 300), abriu("y", 300), saiu("y", 350), abriu("x", 400), saiu("x", 500)), 0, 1000)
        assertEquals(mapOf("x" to 300L, "y" to 50L), r)
    }

    @Test
    fun trocaDeTelaNoMesmoAppNaoContaEmDobro() {
        // A tela b abre antes de a tela a sair: o app ficou aberto de 100 a 500.
        val r = tempoPorApp(listOf(abriu("x", 100, "a"), abriu("x", 200, "b"), saiu("x", 210, "a"), saiu("x", 500, "b")), 0, 1000)
        assertEquals(400L, r["x"])
    }

    @Test
    fun jaAbertoNoInicioContaDesdeOInicio() = assertEquals(150L, tempoPorApp(listOf(saiu("x", 250)), 100, 1000)["x"])

    @Test
    fun aindaAbertoContaAteOFim() = assertEquals(300L, tempoPorApp(listOf(abriu("x", 700)), 0, 1000)["x"])

    @Test
    fun telaApagadaFechaTudo() {
        val r = tempoPorApp(listOf(abriu("x", 100), EventoUso("android", "", 200, Tipo.TelaApagada)), 0, 100_000)
        assertEquals(100L, r["x"])
    }

    @Test
    fun saidaRepetidaNaoSomaDeNovo() {
        // Depois do "pausou" vem o "parou" da mesma tela.
        assertEquals(100L, tempoPorApp(listOf(abriu("x", 100), saiu("x", 200), saiu("x", 220)), 0, 1000)["x"])
    }
}
