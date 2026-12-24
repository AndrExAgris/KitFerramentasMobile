package io.github.andrexagris.ferramentas

import io.github.andrexagris.ferramentas.logica.RedeNoAr
import io.github.andrexagris.ferramentas.logica.canais24
import io.github.andrexagris.ferramentas.logica.canais5
import io.github.andrexagris.ferramentas.logica.completarLink
import io.github.andrexagris.ferramentas.logica.formatarMac
import io.github.andrexagris.ferramentas.logica.lerMac
import io.github.andrexagris.ferramentas.logica.limparEndereco
import io.github.andrexagris.ferramentas.logica.resumoWhois
import io.github.andrexagris.ferramentas.logica.textoComparacao
import io.github.andrexagris.ferramentas.servicos.ResultadoStandby
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RedesTest {
    @Test
    fun enderecoColadoViraHost() {
        assertEquals("www.site.com.br", limparEndereco(" https://www.site.com.br/pagina?x=1#a "))
        assertEquals("site.com", limparEndereco("Site.com."))
        assertEquals("site.com", limparEndereco("http://eu:senha@site.com:8080/"))
        assertEquals("192.168.0.1", limparEndereco("192.168.0.1:80"))
        assertEquals("2001:db8::1", limparEndereco("[2001:db8::1]:443"))
        assertEquals("fe80::1", limparEndereco("fe80::1"))
        assertEquals("roteador", limparEndereco("roteador"))
        assertEquals("xn--caf-dma.com", limparEndereco("café.com"))
    }

    @Test
    fun enderecoInvalido() {
        // "-f" viraria opção do comando ping.
        listOf("", "  ", "a b.com", "-f", "300.1.1.1", "1.2.3", "a..b", "site.com;ls").forEach { assertNull(it, limparEndereco(it)) }
    }

    @Test
    fun macEmVariasEscritas() {
        listOf("aa:bb:cc:dd:ee:0f", "AA-BB-CC-DD-EE-0F", "aabb.ccdd.ee0f", "AABBCCDDEE0F").forEach { assertEquals("AA:BB:CC:DD:EE:0F", formatarMac(lerMac(it)!!)) }
        listOf("", "AA:BB", "AA:BB:CC:DD:EE:GG", "AA:BB:CC:DD:EE:FF:00").forEach { assertNull(it, lerMac(it)) }
    }

    @Test
    fun canal24FogeDaRedeForte() {
        // Rede forte no 1 e fraca no 6: sobra o 11.
        val r = canais24(listOf(RedeNoAr(2412, 20, -40), RedeNoAr(2437, 20, -80)))
        assertEquals(listOf(11, 6, 1), r.map { it.canal })
        assertNull(r.first().interferenciaDbm)
        // Rede no canal 3 atrapalha o 1 e o 6.
        val t = canais24(listOf(RedeNoAr(2422, 20, -50)))
        assertEquals(11, t.first().canal)
        assertTrue(t.drop(1).all { it.interferenciaDbm != null })
    }

    @Test
    fun canal5UsaOBlocoInteiroEPrefereSemDfs() {
        // Rede de 80 MHz com centro em 5210 ocupa do 36 ao 48.
        val r = canais5(listOf(RedeNoAr(5210, 80, -50)))
        assertEquals(149, r.first().canal)
        assertEquals(36, r.last().canal)
        assertEquals(36, canais5(emptyList()).first().canal)
    }

    @Test
    fun resumoDoWhois() {
        val geral = resumoWhois("Domain Name: X.ORG\nRegistrar: MarkMonitor Inc.\nCreation Date: 2001-01-13T00:12:14Z\nRegistry Expiry Date: 2027-01-13T00:12:14Z\nRegistrant Organization: Fundação X\n").toMap()
        assertEquals("Fundação X", geral["Dono"]); assertEquals("13/01/2001", geral["Criado em"]); assertEquals("13/01/2027", geral["Vence em"])
        val br = resumoWhois("domain:      registro.br\nowner:       NIC.br\ncreated:     19990221 #142485\n").toMap()
        assertEquals("NIC.br", br["Dono"]); assertEquals("21/02/1999", br["Criado em"])
        assertTrue(resumoWhois("No match for domain").isEmpty())
    }

    @Test
    fun linkCompleto() {
        assertEquals("https://site.com/a", completarLink("site.com/a"))
        assertEquals("http://site.com:8080", completarLink("http://site.com:8080"))
        assertEquals("https://site.com:8080", completarLink("site.com:8080"))
        assertEquals("tel:+5547999", completarLink("tel:+5547999"))
        listOf("", "https://", "site", "tel:", "dois sites.com").forEach { assertNull(it, completarLink(it)) }
    }

    @Test
    fun comparacaoComOPeriodoAnterior() {
        assertEquals("50% a mais", textoComparacao(150, 100))
        assertEquals("25% a menos", textoComparacao(75, 100))
        assertEquals("Igual", textoComparacao(1000, 1001))
        assertNull(textoComparacao(10, 0))
    }
}

class StandbyTest {
    private val meiaHora = 30 * 60_000L

    @Test
    fun usaOContadorQuandoEleMudou() {
        val r = ResultadoStandby(meiaHora, 80f, 80f, 25f, -60f, 5000f)
        assertEquals(ResultadoStandby.Fonte.Contador, r.fonte)
        assertEquals(1f, r.porcentoHora, 0.001f) // 25 mAh em meia hora = 50 mAh/h de 5000
    }

    @Test
    fun semContadorUsaACorrenteEDepoisONivel() {
        assertEquals(1f, ResultadoStandby(meiaHora, 80f, 80f, 0f, -50f, 5000f).porcentoHora, 0.001f)
        assertEquals(2f, ResultadoStandby(meiaHora, 80f, 79f, null, null, 5000f).porcentoHora, 0.001f)
        assertEquals(2f, ResultadoStandby(meiaHora, 80f, 79f, 25f, -50f, null).porcentoHora, 0.001f)
    }
}
