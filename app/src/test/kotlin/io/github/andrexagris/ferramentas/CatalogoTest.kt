package io.github.andrexagris.ferramentas

import io.github.andrexagris.ferramentas.catalogo.Catalogo
import io.github.andrexagris.ferramentas.catalogo.Grupo
import io.github.andrexagris.ferramentas.catalogo.Requisito
import io.github.andrexagris.ferramentas.catalogo.SeusAparelhos
import io.github.andrexagris.ferramentas.ui.telas.buscar
import io.github.andrexagris.ferramentas.ui.telas.normalizarBusca
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogoTest {
    @Test
    fun temAs138Ferramentas() {
        // 128 do README, menos alarmes de bateria, cintilação e distância pela câmera (v0.2.0),
        // mais dados, moedas, compra de cartas, texto gigante e sorteador (v0.2.0),
        // mais teste de saúde da bateria e próxima carta (v0.3.0).
        // + mapa offline (v0.4.0) = 133; v0.5.0: − pêndulo, contador de repetições e as duas de frequência cardíaca,
        // + 13 calculadoras, IMC, calorias de exercício, 9 de texto, bloco de notas, quadro branco e teleprompter.
        // v0.8.0: − 16 a pedido do André (tempo restante e histórico da bateria, franquia, distância ao roteador, Wi-Fi RTT,
        // sub-rede, certificado, sonar, contas do dia a dia, câmera térmica, termômetro e higrômetro, os 4 testes do Aparelho)
        // + leitor rápido. v0.10.0: + auditor de privacidade. v0.11.0: − trena AR, scanner 3D, UWB e infravermelho.
        // v0.13.0: − dividir despesas, velocidade por acelerômetro, inverter texto e letras estilizadas
        // + 6 de PDF e arquivos, analisar número, equações e lista de tarefas.
        assertEquals(143, Catalogo.ferramentas.size)
    }

    @Test
    fun quantidadePorGrupoIgualAoReadme() {
        val esperado = mapOf(
            Grupo.Bateria to 10, Grupo.Internet to 20, Grupo.Sinais to 5, Grupo.Nfc to 13, Grupo.Localizacao to 10,
            Grupo.Medicao to 7, Grupo.Movimento to 4, Grupo.Ambiente to 6, Grupo.Som to 9, Grupo.Camera to 6,
            Grupo.Saude to 3, Grupo.Aparelho to 8, Grupo.Calculadoras to 10, Grupo.Texto to 9, Grupo.Estatistica to 6, Grupo.Utilidades to 11,
            // As 6 novas e o Scanner de documentos, que também é de Câmera.
            Grupo.Arquivos to 7,
        )
        Grupo.entries.forEach { assertEquals(it.nome, esperado[it], Catalogo.doGrupo(it).size) }
    }

    @Test
    fun todaSecaoTemFerramenta() {
        Grupo.entries.forEach { g ->
            g.secoes.forEach { s -> assertTrue("${g.nome} > $s vazia", Catalogo.doGrupo(g).any { f -> Catalogo.secaoEm(g, f) == s }) }
        }
    }

    @Test
    fun aparelhoFuturoSempreTemRequisitoQueFalta() {
        // Sem requisito, a ferramenta apareceria como disponível nos aparelhos-alvo.
        Catalogo.ferramentas.filter { it.aparelhos == SeusAparelhos.AparelhoFuturo }
            .forEach { assertTrue(it.id, it.requisitos.isNotEmpty()) }
    }

    @Test
    fun removidasNaoVoltam() {
        listOf(
            "bateria.alarmes", "ambiente.flicker", "medicao.distancia-camera",
            "saude.frequencia-camera", "saude.frequencia-sensor", "movimento.pendulo", "saude.repeticoes", "calc.rendimento",
            "bateria.tempo-restante", "bateria.historico", "internet.franquia", "internet.distancia-roteador", "internet.wifi-rtt",
            "internet.sub-rede", "internet.site", "som.sonar", "calc.dia-a-dia", "camera.termica", "ambiente.termometro",
            "ambiente.higrometro", "aparelho.tela", "aparelho.toque", "aparelho.vibracao", "aparelho.botoes",
            "medicao.trena-ar", "medicao.scanner-3d", "sinais.uwb", "sinais.infravermelho",
            "calc.dividir", "movimento.velocidade", "texto.inverter", "texto.estilos",
        ).forEach { assertTrue(it, Catalogo.porId(it) == null) }
    }

    @Test
    fun soA24PedeAndroid14() {
        Catalogo.ferramentas.filter { it.aparelhos == SeusAparelhos.SoA24 }
            .forEach { f -> assertTrue(f.id, f.requisitos.any { it is Requisito.AndroidMinimo && it.api >= 34 }) }
    }

    @Test
    fun buscaIgnoraAcentosECaixa() {
        assertEquals("bussola", normalizarBusca("  Bússola "))
        assertTrue(buscar("bussola").any { it.id == "localizacao.bussola" })
        assertTrue(buscar("WI-FI qr").any { it.id == "internet.wifi-qr" })
        assertTrue(buscar("").isEmpty())
        // Com um erro de digitação.
        listOf("decibelimtro", "decibellimetro", "decibelimetor", "decibelinetro").forEach { p -> assertTrue(p, buscar(p).any { it.id == "som.decibelimetro" }) }
        assertTrue(buscar("bateira").any { it.grupo == Grupo.Bateria })
        assertTrue(buscar("xyzabc").isEmpty())
        // Pelo uso, não só pelo nome.
        assertTrue(buscar("onde estacionei").any { it.id == "localizacao.voltar-ponto" })
        assertTrue(buscar("internet lenta").any { it.id == "internet.velocidade" })
        assertEquals("bateria.painel", buscar("painel").first().id)
        assertTrue(io.github.andrexagris.ferramentas.catalogo.sinonimos.keys.all { Catalogo.porId(it) != null })
        assertTrue("ferramenta sem descrição", Catalogo.ferramentas.all { !it.descricao.isNullOrBlank() })
    }

    @Test
    fun buscaPeloGrupoEPoeQuemBateNoNomePrimeiro() {
        assertTrue(buscar("bateria").map { it.grupo }.containsAll(listOf(Grupo.Bateria)))
        assertEquals(10, buscar("bateria").count { it.grupo == Grupo.Bateria })
        val r = buscar("wifi")
        assertTrue(r.first().nome.contains("Wi-Fi") || normalizarBusca(r.first().nome).contains("wifi"))
    }
}

class RegistroTest {
    @Test
    fun todaFerramentaDoCatalogoTemTela() {
        val semTela = Catalogo.ferramentas.map { it.id } - io.github.andrexagris.ferramentas.ui.ferramentas.RegistroTelas.ids
        assertTrue("Sem tela: $semTela", semTela.isEmpty())
    }

    @Test
    fun registroNaoTemIdForaDoCatalogo() {
        val sobrando = io.github.andrexagris.ferramentas.ui.ferramentas.RegistroTelas.ids - Catalogo.ferramentas.map { it.id }.toSet()
        assertTrue("Fora do catálogo: $sobrando", sobrando.isEmpty())
    }
}

class EscalaGraficoTest {
    @Test
    fun marcasRedondas() {
        val (a, b, m) = io.github.andrexagris.ferramentas.ui.ferramentas.EscalaGrafico.marcas(3.2, 97.0)
        assertEquals(0.0, a, 1e-9); assertEquals(100.0, b, 1e-9)
        assertEquals(listOf(0.0, 25.0, 50.0, 75.0, 100.0), m)
    }

    @Test
    fun tempoRelativo() {
        val m = io.github.andrexagris.ferramentas.ui.ferramentas.EscalaGrafico.marcasRelativas(60_000)
        assertEquals("agora", m.first().second)
        assertTrue(m.any { it.second == "−30 s" })
    }

    @Test
    fun tempoAbsolutoEmDias() {
        val fuso = java.util.TimeZone.getTimeZone("America/Sao_Paulo")
        val ini = java.util.GregorianCalendar(fuso).apply { set(2026, 10, 1, 10, 0, 0) }.timeInMillis
        val (marcas, emDias) = io.github.andrexagris.ferramentas.ui.ferramentas.EscalaGrafico.marcasAbsolutas(ini, ini + 30L * 86_400_000, fuso)
        assertTrue(emDias)
        assertTrue(marcas.all { Regex("""\d\d/\d\d""").matches(it.second) })
    }
}
