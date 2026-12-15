package io.github.andrexagris.ferramentas

import io.github.andrexagris.ferramentas.logica.Afinacao
import io.github.andrexagris.ferramentas.logica.Churrasco
import io.github.andrexagris.ferramentas.logica.Contas
import io.github.andrexagris.ferramentas.logica.Datas
import io.github.andrexagris.ferramentas.logica.Financas
import io.github.andrexagris.ferramentas.logica.Morse
import io.github.andrexagris.ferramentas.logica.Textos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger
import java.time.LocalDate
import java.time.Period

class FinancasTest {
    @Test fun jurosCompostosSemAporte() {
        val r = Financas.compostos(1000.0, 0.01, 12).last()
        assertEquals(1126.825, r.montante, 0.001)
        assertEquals(1000.0, r.investido, 1e-9)
    }

    @Test fun jurosCompostosComAporte() {
        // 100 por mês a 1%: valor futuro de série = 100 × ((1,01^12 − 1) / 0,01).
        val r = Financas.compostos(0.0, 0.01, 12, 100.0).last()
        assertEquals(1268.25, r.montante, 0.01)
    }

    @Test fun jurosSimples() {
        assertEquals(1120.0, Financas.simples(1000.0, 0.01, 12).montante, 1e-9)
    }

    @Test fun taxasEquivalentes() {
        assertEquals(0.12, Financas.anualDeMensal(Financas.mensalDeAnual(0.12)), 1e-12)
    }

    @Test fun impostoRegressivo() {
        assertEquals(0.225, Financas.aliquotaIr(180), 0.0)
        assertEquals(0.20, Financas.aliquotaIr(181), 0.0)
        assertEquals(0.15, Financas.aliquotaIr(721), 0.0)
    }

    @Test fun cdbUmAno() {
        // 100% do CDI a 10% a.a. por 365 dias ≈ 10% bruto; passou de 360 dias, o IR é 17,5%.
        val r = Financas.cdb(1000.0, 0.10, 1.0, 365)
        assertEquals(100.0, r.bruto, 0.5)
        assertEquals(r.bruto * 0.175, r.imposto, 1e-9)
    }

    @Test fun resgateComIofEImposto() {
        assertEquals(0.96, Financas.aliquotaIof(1), 0.0)
        assertEquals(0.0, Financas.aliquotaIof(30), 0.0)
        val r = Financas.resgate(0.10, 365, true)
        assertEquals(0.10, r.bruto, 1e-9)
        assertEquals(0.0, r.iof, 0.0)
        assertEquals(0.10 * 0.825, r.liquido, 1e-9)
        assertEquals(0.0825, Financas.anualLiquida(0.10, 365, true), 1e-9)
        // Resgate em 10 dias: IOF de 66% do rendimento, depois 22,5% de IR sobre o resto.
        val c = Financas.resgate(0.10, 10, true)
        assertEquals(c.bruto * 0.34 * 0.775, c.liquido, 1e-12)
        assertEquals(0.10, Financas.anualLiquida(0.10, 200, false), 1e-9)
    }

    @Test fun regraDaPoupanca() {
        assertEquals(0.005, Financas.taxaPoupanca(0.1475), 1e-12)
        assertEquals(Financas.mensalDeAnual(0.7 * 0.07), Financas.taxaPoupanca(0.07), 1e-12)
    }

    @Test fun jurosEmbutidos() {
        // 10 × 110 por um produto de 1000 à vista: cerca de 1,77% ao mês.
        assertEquals(0.0177, Financas.jurosEmbutidos(1000.0, 110.0, 10)!!, 0.0005)
        assertNull(Financas.jurosEmbutidos(1000.0, 100.0, 10))
        assertTrue(Financas.alcoolCompensa(3.5, 5.0))
        assertFalse(Financas.alcoolCompensa(3.6, 5.0))
    }
}

class DatasTest {
    @Test fun lerDatas() {
        assertEquals(LocalDate.of(2026, 12, 25), Datas.ler("25/12/2026"))
        assertEquals(LocalDate.of(2026, 12, 7), Datas.ler("07122026"))
        assertNull(Datas.ler("31/02/2026"))
    }

    @Test fun diferencaEmAnosMesesEDias() {
        val d = Datas.diferenca(LocalDate.of(1990, 5, 20), LocalDate.of(2026, 12, 7))
        assertEquals(Period.of(36, 6, 17), d.periodo)
        assertEquals("36 anos, 6 meses e 17 dias", Datas.texto(d.periodo))
    }

    @Test fun pascoaEFeriados() {
        assertEquals(LocalDate.of(2026, 4, 5), Datas.pascoa(2026))
        assertEquals(LocalDate.of(2027, 3, 28), Datas.pascoa(2027))
        assertTrue(Datas.feriados(2026).containsKey(LocalDate.of(2026, 4, 3)))
    }

    @Test fun diasUteis() {
        // Sexta 18/12/2026 + 5 dias úteis, pulando o Natal (sexta, 25/12) = segunda 28/12.
        assertEquals(LocalDate.of(2026, 12, 28), Datas.somarUteis(LocalDate.of(2026, 12, 18), 5, true))
        assertEquals(LocalDate.of(2026, 12, 25), Datas.somarUteis(LocalDate.of(2026, 12, 18), 5, false))
    }

    @Test fun aniversarioBissexto() {
        assertEquals(LocalDate.of(2027, 2, 28), Datas.proximoAniversario(LocalDate.of(2000, 2, 29), LocalDate.of(2026, 12, 7)))
    }
}

class ContasTest {
    @Test fun listaComVirgulaDecimal() {
        assertEquals(listOf(7.0, 8.5, 9.0, 10.0), Contas.lerNumeros("7 8,5; 9\n10"))
        assertEquals(listOf(1.0, 2.0, 3.0), Contas.lerNumeros("1, 2, 3"))
    }

    @Test fun mediaMedianaModa() {
        val r = Contas.resumo(listOf(1.0, 2.0, 2.0, 3.0, 7.0))!!
        assertEquals(3.0, r.media, 1e-9)
        assertEquals(2.0, r.mediana, 1e-9)
        assertEquals(listOf(2.0), r.modas)
        assertEquals(emptyList<Double>(), Contas.resumo(listOf(1.0, 2.0))!!.modas)
        assertEquals(1.5, Contas.resumo(listOf(1.0, 2.0))!!.mediana, 1e-9)
    }

    @Test fun formas() {
        val circulo = Contas.formas.first { it.nome == "Círculo" }.calcular(mapOf("r" to 1.0))!!
        assertEquals(Math.PI, circulo.first, 1e-9)
        val tri = Contas.formas.first { it.nome == "Triângulo (3 lados)" }
        assertEquals(6.0, tri.calcular(mapOf("a" to 3.0, "b" to 4.0, "c" to 5.0))!!.first, 1e-9)
        assertNull(tri.calcular(mapOf("a" to 1.0, "b" to 1.0, "c" to 5.0)))
    }

    @Test fun imc() {
        assertEquals(22.86, Contas.imc(70.0, 1.75), 0.01)
        assertEquals("Peso normal", Contas.faixaImc(22.86).nome)
        assertEquals("Sobrepeso", Contas.faixaImc(25.0).nome)
    }

    @Test fun energiaDaBarra() {
        val barra = Contas.exercicios.first { it.id == "barra" }
        val e = Contas.energia(barra, 70.0, 0.6, 10)
        assertEquals(70 * Contas.G * 0.54 * 10 * (4.0 / 3), e.trabalhoJ, 1e-6)
        assertEquals(e.trabalhoJ / 0.22 / 4184, e.gastoKcal, 1e-9)
    }
}

class ChurrascoTest {
    @Test fun carnePorPessoa() {
        val c = Churrasco.Convidados(4, 4, 2)
        assertEquals(4 * 0.45 + 4 * 0.35 + 2 * 0.2, Churrasco.totalCarne(c, false), 1e-9)
        assertEquals(Churrasco.totalCarne(c, false) * 1.25, Churrasco.totalCarne(c, true), 1e-9)
    }

    @Test fun divisaoIgual() {
        val porco = Churrasco.carnes.first { it.id == "linguica-porco" }
        val frango = Churrasco.carnes.first { it.id == "linguica-frango" }
        val d = Churrasco.divisaoCarne(listOf(porco, frango), 3.2).toMap()
        assertEquals(1.6, d.getValue(porco), 1e-9)
        assertEquals(1.6, d.getValue(frango), 1e-9)
    }

    @Test fun cervejaSoParaAdultos() {
        val cerveja = Churrasco.bebidas.first { it.id == "cerveja" }
        assertNull(Churrasco.linha(cerveja, Churrasco.Convidados(0, 0, 5), false))
        val l = Churrasco.linha(cerveja, Churrasco.Convidados(2, 0, 0), false)!!
        assertEquals(3.2, l.quantidade, 1e-9)
        assertEquals("10 × lata de 350 mL", l.compra)
    }
}

class TextosTest {
    @Test fun cesarEVigenere() {
        assertEquals("Khoor", Textos.aplicar(Textos.Cifra.Cesar, "Hello", "3", false))
        assertEquals("Hello", Textos.aplicar(Textos.Cifra.Cesar, "Khoor", "3", true))
        assertEquals("LXFOPVEFRNHR", Textos.aplicar(Textos.Cifra.Vigenere, "ATTACKATDAWN", "LEMON", false))
        assertEquals("ATTACKATDAWN", Textos.aplicar(Textos.Cifra.Vigenere, "LXFOPVEFRNHR", "LEMON", true))
    }

    @Test fun codificacoes() {
        assertEquals("T2zDoQ==", Textos.aplicar(Textos.Cifra.Base64, "Olá", "", false))
        assertEquals("Olá", Textos.aplicar(Textos.Cifra.Base64, "T2zDoQ==", "", true))
        assertEquals("4F 69", Textos.aplicar(Textos.Cifra.Hexadecimal, "Oi", "", false))
        assertEquals("Oi", Textos.aplicar(Textos.Cifra.Binario, "01001111 01101001", "", true))
        assertEquals("Oi", Textos.aplicar(Textos.Cifra.Xor, Textos.aplicar(Textos.Cifra.Xor, "Oi", "k", false), "k", true))
    }

    @Test fun morse() {
        assertEquals("... --- ...", Morse.codificar("sos"))
        assertEquals("OLA MUNDO", Morse.decodificar(Morse.codificar("Olá mundo")))
        // S = três pontos: ligado 1, desligado 1, ligado 1, desligado 1, ligado 1.
        assertEquals(listOf(true to 1, false to 1, true to 1, false to 1, true to 1), Morse.sinais("S"))
    }

    @Test fun inverterEstilos() {
        assertEquals("👍 ão", Textos.inverter("oã 👍").let { it })
        assertEquals("𝐎𝐢", Textos.estilos.first { it.nome == "Negrito" }.converter("Oi"))
        assertEquals("ⓞⓘ", Textos.estilos.first { it.nome == "Em círculos" }.converter("oi"))
        assertEquals("¡ᴉO", Textos.deCabecaParaBaixo("Oi!"))
    }

    @Test fun contarETitulo() {
        assertEquals(3, Textos.palavras("Olá, mundo da-luz!"))
        assertEquals("O Senhor dos Anéis", Textos.titulo("o senhor dos anéis"))
        assertEquals("Acao", Textos.semAcentos("Ação"))
    }

    @Test fun bases() {
        assertEquals(BigInteger.valueOf(255), Textos.lerBase("ff", 16))
        assertEquals("1111 1111", Textos.escreverBase(BigInteger.valueOf(255), 2))
        assertEquals("1.000.000", Textos.escreverBase(BigInteger.valueOf(1_000_000), 10))
        assertNull(Textos.lerBase("102", 2))
    }
}

class AfinacaoTest {
    @Test fun notasMidi() {
        assertEquals(69, Afinacao.midi("A4"))
        assertEquals(40, Afinacao.midi("E2"))
        assertEquals("G#3", Afinacao.nome(56))
        assertEquals(82.4069, Afinacao.frequencia(40), 0.001)
    }

    @Test fun maisProximaEFileira() {
        val (m, cents) = Afinacao.maisProxima(442.0)
        assertEquals(69, m)
        assertEquals(7.85, cents, 0.05)
        assertEquals(0, Afinacao.indiceNaFileira(69))
        assertEquals(7, Afinacao.indiceNaFileira(Afinacao.midi("E2")))
    }

    @Test fun violao() {
        val v = Afinacao.instrumento("violao")
        assertEquals(listOf(40, 45, 50, 55, 59, 64), v.midis)
        assertEquals(1, Afinacao.cordaMaisProxima(111.0, v))
        assertTrue(Afinacao.instrumentos.size >= 8)
    }
}

class CodigosTest {
    @Test fun digitoVerificador() {
        // 789100031550-7 (EAN-13 brasileiro de exemplo) e 9638507-4 (EAN-8 da norma).
        assertEquals("7891000315507", io.github.andrexagris.ferramentas.base.conteudoCodigo("789100031550", io.github.andrexagris.ferramentas.base.FormatoGerado.Ean13))
        assertEquals("96385074", io.github.andrexagris.ferramentas.base.conteudoCodigo("9638507", io.github.andrexagris.ferramentas.base.FormatoGerado.Ean8))
        assertNull(io.github.andrexagris.ferramentas.base.conteudoCodigo("7891000315508", io.github.andrexagris.ferramentas.base.FormatoGerado.Ean13))
        assertNull(io.github.andrexagris.ferramentas.base.conteudoCodigo("123", io.github.andrexagris.ferramentas.base.FormatoGerado.Itf))
        assertEquals("ABC-1", io.github.andrexagris.ferramentas.base.conteudoCodigo("abc-1", io.github.andrexagris.ferramentas.base.FormatoGerado.Code39))
        assertNull(io.github.andrexagris.ferramentas.base.conteudoCodigo("ação", io.github.andrexagris.ferramentas.base.FormatoGerado.Code128))
    }
}

class DespesasTest {
    private fun g(v: Long, pagou: String, vararg quem: String) = io.github.andrexagris.ferramentas.logica.Despesas.Gasto("x", "", v, pagou, quem.toList())

    @Test fun uberRachado() {
        val d = io.github.andrexagris.ferramentas.logica.Despesas
        // Eu paguei R$ 30 de Uber dividido comigo e com A: A me deve R$ 15.
        val s = d.saldos(listOf(g(3000, "eu", "eu", "a")))
        assertEquals(1500L, s["eu"]); assertEquals(-1500L, s["a"])
        assertEquals(listOf(io.github.andrexagris.ferramentas.logica.Despesas.Transferencia("a", "eu", 1500)), d.simplificar(s))
    }

    @Test fun centavosFecham() {
        val d = io.github.andrexagris.ferramentas.logica.Despesas
        val p = d.partes(g(1000, "a", "a", "b", "c"))
        assertEquals(1000L, p.values.sum())
        assertEquals(334L, p["a"])
    }

    @Test fun simplificaCadeia() {
        val d = io.github.andrexagris.ferramentas.logica.Despesas
        // A pagou 90 para A, B e C; B pagou 30 para B e C. Saldos: A +60, B 0, C −60... B: +30 −30 −15 = −15; C: −30 −15 = −45.
        val s = d.saldos(listOf(g(9000, "a", "a", "b", "c"), g(3000, "b", "b", "c")))
        assertEquals(0L, s.values.sum())
        val t = d.simplificar(s)
        assertEquals(2, t.size)
        assertTrue(t.all { it.para == "a" })
        assertEquals(6000L, t.sumOf { it.centavos })
    }

    @Test fun guardarELer() {
        val d = io.github.andrexagris.ferramentas.logica.Despesas
        val gs = listOf(io.github.andrexagris.ferramentas.logica.Despesas.Gasto("1", "Uber, ida", 2550, "eu", listOf("eu", "a")))
        assertEquals(gs, d.lerGastos(d.salvarGastos(gs)))
        assertEquals("R$ 1.234,56", d.reais(123456))
    }
}

class LeitorRapidoTest {
    private val L = io.github.andrexagris.ferramentas.logica.LeitorRapido

    @Test fun divideGuardandoAPosicao() {
        val p = L.palavras("Olá, mundo!\nTudo bem?")
        assertEquals(listOf("Olá,", "mundo!", "Tudo", "bem?"), p.map { it.texto })
        assertEquals(12, p[2].inicio)
        assertEquals(2, L.indiceNaPosicao(p, 12))
        assertEquals(2, L.indiceNaPosicao(p, 11)) // a quebra de linha conta para a palavra seguinte
    }

    @Test fun pausasSoNaPontuacaoEProporcionais() {
        assertEquals(200, L.duracaoMs("casa", 300))
        assertEquals(300, L.duracaoMs("casa,", 300))
        assertEquals(300, L.duracaoMs("casa:", 300))
        assertEquals(300, L.duracaoMs("casa;", 300))
        assertEquals(400, L.duracaoMs("casa.", 300))
        assertEquals(400, L.duracaoMs("casa?\"", 300))
        assertEquals(400, L.duracaoMs("casa…", 300))
        assertEquals(200, L.duracaoMs("inconstitucionalmente", 300)) // palavra comprida não pausa
        assertEquals(200, L.duracaoMs("casa.", 600)) // a 600 ppm a pausa maior também cai pela metade
    }

    @Test fun quebraDeLinhaEParagrafoNaoPausam() {
        val t = "Uma frase. Outra\nfrase, ainda.\n\nNovo parágrafo. Mais uma. Fim."
        val p = L.palavras(t)
        assertEquals(listOf("Uma", "frase.", "Outra", "frase,", "ainda.", "Novo", "parágrafo.", "Mais", "uma.", "Fim."), p.map { it.texto })
        assertEquals(5, p.count { L.fimDeFrase(it.texto) }) // uma pausa por ponto, nenhuma a mais pelo parágrafo
        assertEquals(L.duracaoMs("Outra", 300), 200L) // "Outra" antes da quebra de linha não pausa
    }

    @Test fun juntaPalavraPartidaNoFimDaLinha() {
        val t = "a leitu-\nra rápida e o guarda-chuva\nDepois inter-  \r\n  nacional"
        val p = L.palavras(t)
        assertEquals(listOf("a", "leitura", "rápida", "e", "o", "guarda-chuva", "Depois", "internacional"), p.map { it.texto })
        assertEquals(2, p[1].inicio)
        assertEquals(t.indexOf("ra rápida") + 2, p[1].fim)
        assertEquals(listOf("hífen-", "Maiúscula"), L.palavras("hífen-\nMaiúscula").map { it.texto }) // sem minúscula, não junta
    }

    @Test fun avancaParaAProximaFrase() {
        val p = L.palavras("Uma frase. Outra frase aqui. Fim.")
        assertEquals(2, L.proximaFrase(p, 0))
        assertEquals(5, L.proximaFrase(p, 2))
        assertEquals(5, L.proximaFrase(p, 5))
    }

    @Test fun focoUmPoucoAntesDoMeio() {
        assertEquals(0, L.foco("a"))
        assertEquals(1, L.foco("casa"))
        assertEquals(2, L.foco("(casa")) // pula o parêntese
        assertEquals(2, L.foco("palavras"))
    }

    @Test fun voltaAoComecoDaFrase() {
        val p = L.palavras("Uma frase. Outra frase aqui mesmo.")
        assertEquals(2, L.inicioDaFrase(p, 5))
    }

    // Auditor de privacidade (v0.10.0)

    private val listaTeste = listOf(
        io.github.andrexagris.ferramentas.logica.Rastreador(1, "AppsFlyer", listOf("Analytics"), "", listOf("com.appsflyer."), listOf("appsflyer\\.com")),
        io.github.andrexagris.ferramentas.logica.Rastreador(2, "Ligatus", listOf("Advertisement"), "", listOf(".LigatusManager"), emptyList()),
        io.github.andrexagris.ferramentas.logica.Rastreador(3, "Estimote", listOf("Location"), "", emptyList(), listOf(".*\\.estimote\\.com")),
    )

    /** Monta um DEX mínimo só com o cabeçalho e a tabela de strings. */
    private fun dexCom(strings: List<String>): ByteArray {
        val dados = java.io.ByteArrayOutputStream()
        val offsets = ArrayList<Int>()
        val inicioDados = 0x70 + 4 * strings.size
        strings.forEach { s ->
            offsets += inicioDados + dados.size()
            val b = s.toByteArray(Charsets.UTF_8)
            dados.write(s.length); dados.write(b); dados.write(0)
        }
        val buf = java.nio.ByteBuffer.allocate(inicioDados + dados.size()).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        buf.put("dex\n035\u0000".toByteArray(Charsets.ISO_8859_1))
        buf.putInt(0x38, strings.size); buf.putInt(0x3C, 0x70)
        offsets.forEachIndexed { i, o -> buf.putInt(0x70 + 4 * i, o) }
        buf.position(inicioDados); buf.put(dados.toByteArray())
        return buf.array()
    }

    @Test
    fun leAsStringsDoDex() {
        val s = listOf("Lcom/appsflyer/AppsFlyerLib;", "https://sdk.appsflyer.com/v1", "olá")
        assertEquals(s, io.github.andrexagris.ferramentas.logica.stringsDex(dexCom(s)).toList())
        assertEquals(0, io.github.andrexagris.ferramentas.logica.stringsDex(ByteArray(10)).count())
    }

    @Test
    fun detectaRastreadoresPorClasseEPorDominio() {
        val d = io.github.andrexagris.ferramentas.logica.DetectorRastreadores(listaTeste)
        val r = d.analisar(sequenceOf("Lcom/appsflyer/AppsFlyerLib;", "Lde/x/LigatusManagerImpl;", "https://api.cloud.estimote.com/v2", "Lcom/exemplo/Main;"))
        assertEquals(listOf("AppsFlyer", "Ligatus", "Estimote"), r.map { it.rastreador.nome })
        assertTrue(r[0].porCodigo && !r[0].porRede)
        assertTrue(r[2].porRede && !r[2].porCodigo)
        // Domínio pelo sufixo, mas não por pedaço de outro nome.
        assertEquals(listOf("AppsFlyer"), d.analisar(sequenceOf("events.appsflyer.com")).map { it.rastreador.nome })
        assertTrue(d.analisar(sequenceOf("notappsflyer.com", "com.appsflyerx", "Lcom/appsflye/A;")).isEmpty())
    }
}
