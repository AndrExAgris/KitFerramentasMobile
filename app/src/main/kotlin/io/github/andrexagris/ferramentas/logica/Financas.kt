package io.github.andrexagris.ferramentas.logica

import kotlin.math.pow

/** Contas de dinheiro: juros, rendimento da poupança e de um CDB pelo CDI, e contas do dia a dia. Código puro, testado. */
object Financas {
    /** Taxa mensal equivalente a uma anual (compostas), em fração: 12% a.a. → 0,00949. */
    fun mensalDeAnual(anual: Double): Double = (1 + anual).pow(1.0 / 12) - 1

    fun anualDeMensal(mensal: Double): Double = (1 + mensal).pow(12) - 1

    data class Juros(val montante: Double, val investido: Double) {
        val juros: Double get() = montante - investido
    }

    /** Juros simples: o juro de cada mês é sobre o capital inicial; os aportes não rendem juros compostos. */
    fun simples(capital: Double, taxaMensal: Double, meses: Int, aporte: Double = 0.0): Juros {
        var montante = capital * (1 + taxaMensal * meses)
        // Cada aporte rende juros simples pelos meses que faltam (aporte no fim de cada mês).
        for (m in 1..meses) montante += aporte * (1 + taxaMensal * (meses - m))
        return Juros(montante, capital + aporte * meses)
    }

    /** Juros compostos com aporte no fim de cada mês. Devolve a evolução mês a mês (índice 0 = início). */
    fun compostos(capital: Double, taxaMensal: Double, meses: Int, aporte: Double = 0.0): List<Juros> {
        val r = ArrayList<Juros>(meses + 1)
        var saldo = capital
        r += Juros(saldo, capital)
        for (m in 1..meses) {
            saldo = saldo * (1 + taxaMensal) + aporte
            r += Juros(saldo, capital + aporte * m)
        }
        return r
    }

    /** Alíquota do imposto de renda sobre renda fixa (tabela regressiva), pelo prazo em dias corridos. */
    fun aliquotaIr(dias: Int): Double = when {
        dias <= 180 -> 0.225
        dias <= 360 -> 0.20
        dias <= 720 -> 0.175
        else -> 0.15
    }

    data class Rendimento(val bruto: Double, val imposto: Double) {
        val liquido: Double get() = bruto - imposto
    }

    /**
     * CDB (ou outro título pós-fixado) que paga uma porcentagem do CDI. cdiAnual em fração (0,1490), percentual
     * em fração (1,0 = 100% do CDI). Dias úteis ≈ dias corridos × 252/365. IOF ignorado (só vale nos primeiros 30 dias).
     */
    fun cdb(valor: Double, cdiAnual: Double, percentual: Double, dias: Int): Rendimento {
        val uteis = dias * 252.0 / 365
        val diaria = (1 + cdiAnual).pow(1.0 / 252) - 1
        val bruto = valor * ((1 + diaria * percentual).pow(uteis) - 1)
        return Rendimento(bruto, bruto * aliquotaIr(dias))
    }

    /** Poupança: rende a taxa mensal por mês completo (aniversário), sem imposto. */
    fun poupanca(valor: Double, taxaMensal: Double, meses: Int): Rendimento = Rendimento(valor * ((1 + taxaMensal).pow(meses) - 1), 0.0)

    /**
     * Regra da poupança (desde 2012): com a Selic meta acima de 8,5% a.a., 0,5% ao mês + TR; senão 70% da Selic
     * (convertida para o mês) + TR. selic e tr em fração (a TR é mensal).
     */
    fun taxaPoupanca(selicAnual: Double, trMensal: Double = 0.0): Double {
        val base = if (selicAnual > 0.085) 0.005 else mensalDeAnual(0.7 * selicAnual)
        return (1 + base) * (1 + trMensal) - 1
    }

    /** Álcool compensa quando custa até 70% da gasolina (rendimento médio do etanol). */
    fun alcoolCompensa(alcool: Double, gasolina: Double, limite: Double = 0.7): Boolean = alcool <= gasolina * limite

    /**
     * Valor presente das parcelas, descontadas por um rendimento mensal (o que o dinheiro renderia guardado).
     * Se for menor que o preço à vista, parcelar sem juros e deixar o dinheiro rendendo sai mais barato.
     */
    fun valorPresenteParcelas(parcela: Double, n: Int, rendimentoMensal: Double, primeiraHoje: Boolean = false): Double =
        (1..n).sumOf { k -> parcela / (1 + rendimentoMensal).pow(if (primeiraHoje) k - 1 else k) }

    /** Juro mensal embutido em n parcelas iguais (Tabela Price), achado por bisseção. null se não há juro positivo. */
    fun jurosEmbutidos(vista: Double, parcela: Double, n: Int, primeiraHoje: Boolean = false): Double? {
        if (parcela * n <= vista || vista <= 0) return null
        var lo = 0.0
        var hi = 1.0
        repeat(200) {
            val meio = (lo + hi) / 2
            if (valorPresenteParcelas(parcela, n, meio, primeiraHoje) > vista) lo = meio else hi = meio
        }
        return (lo + hi) / 2
    }

    /** IOF regressivo sobre o rendimento, pelo dia do resgate (96% no 1º dia até 0 a partir do 30º). */
    fun aliquotaIof(dias: Int): Double {
        if (dias >= 30) return 0.0
        val tabela = intArrayOf(96, 93, 90, 86, 83, 80, 76, 73, 70, 66, 63, 60, 56, 53, 50, 46, 43, 40, 36, 33, 30, 26, 23, 20, 16, 13, 10, 6, 3)
        return tabela[(dias.coerceAtLeast(1)) - 1] / 100.0
    }

    /** Rendimento de um resgate após [dias] corridos: bruto, IOF, imposto de renda e líquido (frações do valor aplicado). */
    data class Resgate(val bruto: Double, val iof: Double, val ir: Double) {
        val liquido: Double get() = bruto - iof - ir
    }

    fun resgate(taxaAnual: Double, dias: Int, comImposto: Boolean): Resgate {
        val bruto = (1 + taxaAnual).pow(dias / 365.0) - 1
        if (!comImposto) return Resgate(bruto, 0.0, 0.0)
        val iof = bruto * aliquotaIof(dias)
        val ir = (bruto - iof) * aliquotaIr(dias)
        return Resgate(bruto, iof, ir)
    }

    /** Taxa anual equivalente ao rendimento líquido de um resgate em [dias] (para comparar com a bruta). */
    fun anualLiquida(taxaAnual: Double, dias: Int, comImposto: Boolean): Double {
        if (dias <= 0) return 0.0
        return (1 + resgate(taxaAnual, dias, comImposto).liquido).pow(365.0 / dias) - 1
    }
}
