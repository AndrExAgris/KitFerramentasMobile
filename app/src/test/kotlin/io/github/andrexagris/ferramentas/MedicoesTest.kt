package io.github.andrexagris.ferramentas

import android.os.BatteryManager
import io.github.andrexagris.ferramentas.base.EstadoBateria
import io.github.andrexagris.ferramentas.base.correnteEmMa
import io.github.andrexagris.ferramentas.base.formatarBytes
import io.github.andrexagris.ferramentas.base.formatarCronometro
import io.github.andrexagris.ferramentas.base.formatarDuracao
import io.github.andrexagris.ferramentas.base.formatarVelocidade
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.catalogo.Catalogo
import io.github.andrexagris.ferramentas.catalogo.Disponibilidade
import io.github.andrexagris.ferramentas.catalogo.Permissao
import io.github.andrexagris.ferramentas.catalogo.Req
import io.github.andrexagris.ferramentas.catalogo.Requisito
import io.github.andrexagris.ferramentas.catalogo.VerificadorDisponibilidade
import io.github.andrexagris.ferramentas.ui.ferramentas.internet.EscalaUso
import io.github.andrexagris.ferramentas.ui.ferramentas.internet.janela
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class BateriaTest {
    private val carregando = BatteryManager.BATTERY_STATUS_CHARGING
    private val descarregando = BatteryManager.BATTERY_STATUS_DISCHARGING

    @Test
    fun correnteEmMicroOuMiliampere() {
        // Valor grande só pode ser µA; pequeno, num aparelho que manda mA, fica como está.
        assertEquals(1500f, correnteEmMa(1_500_000, false, carregando)!!, 0.01f)
        assertEquals(1500f, correnteEmMa(1500, false, carregando)!!, 0.01f)
        // Aparelho que já mostrou µA: 8000 é 8 mA (consumo em standby), não 8 A.
        assertEquals(8f, correnteEmMa(-8000, true, descarregando)!!.let { -it }, 0.01f)
    }

    @Test
    fun sinalSegueOEstadoDeCarga() {
        // Fabricantes que invertem o sinal: carregando é sempre positivo, descarregando negativo.
        assertEquals(500f, correnteEmMa(-500_000, true, carregando)!!, 0.01f)
        assertEquals(-500f, correnteEmMa(500_000, true, descarregando)!!, 0.01f)
    }

    @Test
    fun correnteAusente() {
        assertNull(correnteEmMa(0, false, carregando))
        assertNull(correnteEmMa(Int.MIN_VALUE, true, carregando))
    }

    @Test
    fun leituraDosExtrasDaBateria() {
        val e = EstadoBateria.deValores(nivel = 160, escala = 200, status = carregando, fonte = BatteryManager.BATTERY_PLUGGED_USB,
            temperaturaDecimos = 314, voltagem = 4123, saude = BatteryManager.BATTERY_HEALTH_GOOD, tecnologia = "Li-ion", ciclos = -1)
        assertEquals(80f, e.nivel, 0.001f)
        assertEquals(31.4f, e.temperatura, 0.001f)
        assertEquals(4.123f, e.voltagem, 0.0001f)
        assertNull(e.ciclos)
        assertTrue(e.carregando && e.conectado)
        // Voltagem já em V e escala zero não quebram.
        val v = EstadoBateria.deValores(50, 0, descarregando, 0, 250, 4, BatteryManager.BATTERY_HEALTH_GOOD, null, 312)
        assertEquals(4f, v.voltagem, 0.001f)
        assertEquals(312, v.ciclos)
        assertTrue(!v.carregando && !v.conectado)
    }
}

class FormatosTest {
    @Test
    fun bytes() {
        assertEquals("999 B", formatarBytes(999))
        assertEquals("1,00 kB", formatarBytes(1000))
        assertEquals("1,50 MB", formatarBytes(1_500_000))
        assertEquals("123 GB", formatarBytes(123_000_000_000))
        // Na borda, sobe de unidade em vez de mostrar "1000 kB".
        assertEquals("1,00 MB", formatarBytes(999_999))
    }

    @Test
    fun velocidade() {
        assertEquals("800 b/s", formatarVelocidade(100.0))
        assertEquals("8 kb/s", formatarVelocidade(1000.0))
        assertEquals("12,5 Mb/s", formatarVelocidade(1_562_500.0))
        assertEquals("1,00 Gb/s", formatarVelocidade(125_000_000.0))
    }

    @Test
    fun duracaoECronometro() {
        assertEquals("45 s", formatarDuracao(45_000))
        assertEquals("2 min 05 s", formatarDuracao(125_000))
        assertEquals("1 h 01 min", formatarDuracao(3_660_000))
        assertEquals("01:05,3", formatarCronometro(65_300))
        assertEquals("01:05", formatarCronometro(65_300, false))
        assertEquals("1:00:00", formatarCronometro(3_600_000))
        assertEquals("00:00,0", formatarCronometro(-5))
    }

    @Test
    fun numeroSemValor() {
        assertEquals("3,1", num(3.14159))
        assertEquals("—", num(Double.NaN))
        assertEquals("—", num(Double.POSITIVE_INFINITY))
    }
}

class JanelaUsoTest {
    private val zona = ZoneId.systemDefault()
    private fun ms(d: LocalDate) = d.atStartOfDay(zona).toInstant().toEpochMilli()

    @Test
    fun diaTemDozeBlocosDeDuasHoras() {
        val hoje = LocalDate.of(2026, 12, 22)
        val j = janela(EscalaUso.Dia, 1, hoje)
        assertEquals("Ontem", j.titulo)
        assertEquals(ms(hoje.minusDays(1)), j.inicio)
        assertEquals(ms(hoje), j.fim)
        assertEquals(12, j.colunas.size)
        assertTrue(j.colunas.zipWithNext().all { (a, b) -> a.fim == b.inicio })
    }

    @Test
    fun semanaComecaNaSegunda() {
        val j = janela(EscalaUso.Semana, 0, LocalDate.of(2026, 12, 24)) // quinta
        assertEquals(ms(LocalDate.of(2026, 12, 21)), j.inicio)
        assertEquals(ms(LocalDate.of(2026, 12, 28)), j.fim)
        assertEquals(7, j.colunas.size)
    }

    @Test
    fun mesTemUmaBarraPorDia() {
        val j = janela(EscalaUso.Mes, 10, LocalDate.of(2026, 12, 22)) // fevereiro de 2026
        assertEquals(28, j.colunas.size)
        assertEquals("Fevereiro", j.titulo)
        assertEquals("Fevereiro de 2025", janela(EscalaUso.Mes, 22, LocalDate.of(2026, 12, 22)).titulo)
    }
}

class DisponibilidadeTest {
    private fun decidir(id: String, falta: Set<Requisito> = emptySet(), adb: Boolean = true, saude: Int? = 95) =
        VerificadorDisponibilidade.decidir(Catalogo.porId(id)!!, { it !in falta }, { adb }, { saude })

    @Test
    fun sensorAusenteDeixaIndisponivelComOMotivo() {
        val d = decidir("localizacao.bussola", falta = setOf(Req.Magnetometro))
        assertEquals(Disponibilidade.Indisponivel(Req.Magnetometro.falta), d)
        assertEquals(Disponibilidade.Disponivel, decidir("localizacao.bussola"))
    }

    @Test
    fun todaFerramentaComRequisitoFicaIndisponivelSemEle() {
        Catalogo.ferramentas.filter { it.requisitos.isNotEmpty() }.forEach { f ->
            val d = VerificadorDisponibilidade.decidir(f, { false }, { true }, { 95 })
            assertTrue(f.id, d is Disponibilidade.Indisponivel && !d.abrivel && d.motivo.isNotBlank())
        }
    }

    @Test
    fun semRequisitoNemPermissaoDeAdbSempreAbre() {
        Catalogo.ferramentas.filter { it.requisitos.isEmpty() && Permissao.EstatisticasBateria !in it.permissoes }
            .forEach { assertEquals(it.id, Disponibilidade.Disponivel, VerificadorDisponibilidade.decidir(it, { false }, { false }, { null })) }
    }

    @Test
    fun permissaoDeAdbNegadaAbreParaExplicar() {
        val f = Catalogo.ferramentas.first { Permissao.EstatisticasBateria in it.permissoes }
        val negada = VerificadorDisponibilidade.decidir(f, { true }, { false }, { 95 })
        assertTrue(negada is Disponibilidade.Indisponivel && negada.abrivel)
        // Com a permissão, mas sem o valor do fabricante: indisponível de vez.
        val semValor = VerificadorDisponibilidade.decidir(f, { true }, { true }, { null })
        assertTrue(semValor is Disponibilidade.Indisponivel && !semValor.abrivel)
        assertEquals(Disponibilidade.Disponivel, VerificadorDisponibilidade.decidir(f, { true }, { true }, { 90 }))
    }
}
