package io.github.andrexagris.ferramentas.base

import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt

/**
 * Distribuição de um resultado inteiro: probabilidade de cada valor de [minimo] a [minimo] + tamanho − 1.
 * Cálculo puro (sem Android), para as calculadoras do grupo Estatística.
 */
class Distribuicao(val minimo: Int, val probs: DoubleArray) {
    val maximo: Int get() = minimo + probs.size - 1
    fun p(v: Int): Double = probs.getOrElse(v - minimo) { 0.0 }
    fun peloMenos(v: Int): Double = (maxOf(v, minimo)..maximo).sumOf { p(it) }.coerceIn(0.0, 1.0)
    fun noMaximo(v: Int): Double = (minimo..minOf(v, maximo)).sumOf { p(it) }.coerceIn(0.0, 1.0)
    val media: Double get() = probs.indices.sumOf { (minimo + it) * probs[it] }
    val desvio: Double get() { val m = media; return sqrt(probs.indices.sumOf { val d = minimo + it - m; d * d * probs[it] }) }
    val moda: Int get() = minimo + probs.indices.maxBy { probs[it] }
    val valores: List<Pair<Int, Double>> get() = probs.indices.map { (minimo + it) to probs[it] }

    /** Soma de duas variáveis independentes (convolução). */
    operator fun plus(o: Distribuicao): Distribuicao {
        val r = DoubleArray(probs.size + o.probs.size - 1)
        for (i in probs.indices) { val a = probs[i]; if (a == 0.0) continue; for (j in o.probs.indices) r[i + j] += a * o.probs[j] }
        return Distribuicao(minimo + o.minimo, r)
    }

    operator fun unaryMinus(): Distribuicao = Distribuicao(-maximo, probs.reversedArray())

    /** Tira as pontas com probabilidade desprezível (menos de 1e-15), que só alargam o gráfico. */
    fun aparada(): Distribuicao {
        val ini = probs.indexOfFirst { it > 1e-15 }.coerceAtLeast(0)
        val fim = probs.indexOfLast { it > 1e-15 }.coerceAtLeast(ini)
        return Distribuicao(minimo + ini, probs.copyOfRange(ini, fim + 1))
    }

    companion object {
        fun constante(v: Int) = Distribuicao(v, doubleArrayOf(1.0))
        fun uniforme(lados: Int) = Distribuicao(1, DoubleArray(lados) { 1.0 / lados })
    }
}

/** Erro de leitura da expressão de dados, com mensagem pronta para a tela. */
class ErroExpressao(mensagem: String) : Exception(mensagem)

/**
 * Expressões de dados no estilo do AnyDice / RPG: termos somados ou subtraídos.
 * - NdL: N dados de L lados (2d6, d20, 1d100). d% = d100.
 * - NdLkhK / NdLklK: soma só os K maiores (kh, ou só k) ou os K menores (kl). Ex.: 4d6kh3, 2d20kh1 (vantagem).
 * - Números: 1d20+3, 3d6-2.
 */
object ExpressaoDados {
    const val MAX_DADOS = 100
    const val MAX_LADOS = 1000

    private val termo = Regex("""^(\d*)d(\d+|%)(?:(kh|kl|k)(\d+))?$""")

    fun calcular(texto: String): Distribuicao {
        val limpo = texto.lowercase().replace(" ", "").replace("−", "-").replace('×', 'x')
        if (limpo.isEmpty()) throw ErroExpressao("Digite uma expressão, como 2d6 ou 1d20+3.")
        if (!limpo.all { it.isDigit() || it in "d%+-khl" }) throw ErroExpressao("Use só números, d, +, − e kh/kl (ex.: 3d6+1d4, 4d6kh3).")
        val partes = Regex("""[+-]?[^+-]+""").findAll(limpo).map { it.value }.toList()
        if (partes.isEmpty() || partes.joinToString("") != limpo) throw ErroExpressao("Expressão incompleta. Confira se não sobrou um + ou − no fim.")
        var total = Distribuicao.constante(0)
        var dados = 0
        for (p in partes) {
            val negativo = p.startsWith("-")
            val corpo = p.trimStart('+', '-')
            if (corpo.isEmpty()) throw ErroExpressao("Expressão incompleta. Confira se não sobrou um + ou − sozinho.")
            val d = if (corpo.all { it.isDigit() }) {
                Distribuicao.constante(corpo.toIntOrNull()?.takeIf { it <= 1_000_000 } ?: throw ErroExpressao("Número grande demais: $corpo."))
            } else {
                val m = termo.matchEntire(corpo) ?: throw ErroExpressao("Não entendi \"$corpo\". Escreva os dados como 2d6, d20 ou 4d6kh3.")
                val n = m.groupValues[1].ifEmpty { "1" }.toInt()
                val lados = if (m.groupValues[2] == "%") 100 else m.groupValues[2].toInt()
                if (n < 1) throw ErroExpressao("A quantidade de dados precisa ser pelo menos 1.")
                if (lados < 1) throw ErroExpressao("Um dado precisa ter pelo menos 1 lado.")
                if (lados > MAX_LADOS) throw ErroExpressao("Use dados de até $MAX_LADOS lados.")
                dados += n
                if (dados > MAX_DADOS) throw ErroExpressao("Use até $MAX_DADOS dados no total.")
                val manter = m.groupValues[4].takeIf { it.isNotEmpty() }?.toInt()
                if (n.toLong() * lados > 20_000) throw ErroExpressao("\"$corpo\" tem valores demais para calcular. Use menos dados ou dados menores.")
                if (manter != null && manter < n && (n > 20 || lados > 100)) throw ErroExpressao("Com kh ou kl, use até 20 dados de até 100 lados.")
                when {
                    manter == null -> soma(n, lados)
                    manter < 1 || manter > n -> throw ErroExpressao("Em \"$corpo\", mantenha de 1 a $n dados.")
                    manter == n -> soma(n, lados)
                    m.groupValues[3] == "kl" -> mantendo(n, lados, manter, maiores = false)
                    else -> mantendo(n, lados, manter, maiores = true)
                }
            }
            total = (total + if (negativo) -d else d).aparada()
            if (total.probs.size > 40_000) throw ErroExpressao("Resultado com valores demais. Use menos dados ou dados menores.")
        }
        return total
    }

    /** Soma de N dados de L lados. */
    fun soma(n: Int, lados: Int): Distribuicao {
        var r = Distribuicao.constante(0)
        val u = Distribuicao.uniforme(lados)
        repeat(n) { r = r + u }
        return r
    }

    /**
     * Soma dos K maiores (ou menores) de N dados de L lados. Percorre as faces da maior para a menor
     * (ou o contrário) decidindo quantos dados mostram cada face; os primeiros K dados contados entram na soma.
     * Estado: (dados já decididos, soma) → probabilidade, condicionada a os restantes estarem abaixo da face atual.
     */
    fun mantendo(n: Int, lados: Int, k: Int, maiores: Boolean): Distribuicao {
        val somaMax = k * lados
        // estado[usados][soma]
        var estado = Array(n + 1) { DoubleArray(somaMax + 1) }
        estado[0][0] = 1.0
        val faces = if (maiores) (lados downTo 1) else (1..lados)
        var restantesFaces = lados
        for (face in faces) {
            val novo = Array(n + 1) { DoubleArray(somaMax + 1) }
            // Dado ainda não decidido está nas faces que faltam (restantesFaces), todas iguais: P(= face) = 1/restantesFaces.
            val q = 1.0 / restantesFaces
            for (usados in 0..n) {
                val linha = estado[usados]
                val r = n - usados
                for (s in 0..somaMax) {
                    val p0 = linha[s]
                    if (p0 == 0.0) continue
                    if (restantesFaces == 1) { // última face: todos os restantes mostram esta face
                        val entram = minOf(r, (k - usados).coerceAtLeast(0))
                        novo[n][s + entram * face] += p0
                        continue
                    }
                    var comb = 1.0
                    for (j in 0..r) {
                        if (j > 0) comb = comb * (r - j + 1) / j
                        val pj = comb * Math.pow(q, j.toDouble()) * Math.pow(1 - q, (r - j).toDouble())
                        if (pj == 0.0) continue
                        val entram = minOf(j, (k - usados).coerceAtLeast(0))
                        novo[usados + j][s + entram * face] += p0 * pj
                    }
                }
            }
            estado = novo
            restantesFaces--
        }
        return Distribuicao(0, estado[n]).aparada()
    }
}

/** log(n!) para n até [max], pré-calculado. */
class Fatoriais(max: Int) {
    private val ln = DoubleArray(max + 1).also { a -> for (i in 2..max) a[i] = a[i - 1] + ln(i.toDouble()) }
    fun lnFat(n: Int): Double = ln[n]
    fun lnComb(n: Int, k: Int): Double = if (k < 0 || k > n) Double.NEGATIVE_INFINITY else ln[n] - ln[k] - ln[n - k]
}

object Binomial {
    const val MAX_LANCAMENTOS = 10_000

    /** Probabilidade de cada quantidade de sucessos (0..n) em n tentativas com chance p. */
    fun distribuicao(n: Int, p: Double): Distribuicao {
        require(n in 0..MAX_LANCAMENTOS)
        if (p <= 0.0) return Distribuicao(0, DoubleArray(n + 1).also { it[0] = 1.0 })
        if (p >= 1.0) return Distribuicao(0, DoubleArray(n + 1).also { it[n] = 1.0 })
        val f = Fatoriais(n)
        val lp = ln(p); val lq = ln(1 - p)
        return Distribuicao(0, DoubleArray(n + 1) { k -> exp(f.lnComb(n, k) + k * lp + (n - k) * lq) })
    }
}

object Hipergeometrica {
    const val MAX_BARALHO = 100_000

    /**
     * Compra de cartas sem reposição: baralho com [total] cartas, [interesse] delas do tipo que interessa,
     * comprando [compradas]. Probabilidade de vir exatamente k cartas de interesse, para k = 0..min(compradas, interesse).
     */
    fun distribuicao(total: Int, interesse: Int, compradas: Int): Distribuicao {
        require(total in 1..MAX_BARALHO && interesse in 0..total && compradas in 0..total)
        val f = Fatoriais(total)
        val kMin = maxOf(0, compradas - (total - interesse))
        val kMax = minOf(compradas, interesse)
        val base = f.lnComb(total, compradas)
        val probs = DoubleArray(kMax + 1) { k ->
            if (k < kMin) 0.0 else exp(f.lnComb(interesse, k) + f.lnComb(total - interesse, compradas - k) - base)
        }
        return Distribuicao(0, probs)
    }
}

/** "16,67%", "< 0,01%", "> 99,99%" para probabilidades. */
fun porcentagem(p: Double): String = when {
    p <= 0.0 -> "0%"
    p >= 1.0 -> "100%"
    p < 0.0001 -> "< 0,01%"
    p > 0.9999 -> "> 99,99%"
    else -> num(p * 100, 2) + "%"
}
