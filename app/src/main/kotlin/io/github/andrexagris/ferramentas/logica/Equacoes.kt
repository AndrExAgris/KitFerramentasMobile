package io.github.andrexagris.ferramentas.logica

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode

/** Número racional exato: as contas do passo a passo não acumulam erro de arredondamento. */
class Fracao private constructor(val num: BigInteger, val den: BigInteger) : Comparable<Fracao> {
    operator fun plus(o: Fracao) = de(num * o.den + o.num * den, den * o.den)
    operator fun minus(o: Fracao) = de(num * o.den - o.num * den, den * o.den)
    operator fun times(o: Fracao) = de(num * o.num, den * o.den)
    operator fun div(o: Fracao) = de(num * o.den, den * o.num)
    operator fun unaryMinus() = Fracao(num.negate(), den)
    override fun compareTo(other: Fracao) = (num * other.den).compareTo(other.num * den)
    override fun equals(other: Any?) = other is Fracao && num == other.num && den == other.den
    override fun hashCode() = 31 * num.hashCode() + den.hashCode()
    val zero: Boolean get() = num.signum() == 0
    val sinal: Int get() = num.signum()
    val inteiro: Boolean get() = den == BigInteger.ONE
    fun decimal(): BigDecimal = BigDecimal(num).divide(BigDecimal(den), MathContext(20))

    /** Raiz exata, quando numerador e denominador são quadrados perfeitos. */
    fun raizExata(): Fracao? {
        if (sinal < 0) return null
        val (a, ra) = num.sqrtAndRemainder(); val (b, rb) = den.sqrtAndRemainder()
        return if (ra.signum() == 0 && rb.signum() == 0) Fracao(a, b) else null
    }

    /** "3", "−1,5" (decimal que termina e é curto) ou "2/3". */
    override fun toString(): String {
        val abs = num.abs()
        val s = if (inteiro) abs.toString() else decimalExato()?.toPlainString()?.replace('.', ',') ?: "$abs/$den"
        return if (sinal < 0) "−$s" else s
    }

    private fun decimalExato(): BigDecimal? = runCatching { BigDecimal(num.abs()).divide(BigDecimal(den)) }.getOrNull()?.stripTrailingZeros()?.takeIf { it.scale() <= 4 }

    /** Para o resultado: "2/3 ≈ 0,666667" quando não termina, senão o próprio valor. */
    fun comDecimal(): String = if (inteiro || '/' !in toString()) toString() else "$this ≈ ${Equacoes.aprox(decimal())}"

    companion object {
        val ZERO = Fracao(BigInteger.ZERO, BigInteger.ONE)
        val UM = Fracao(BigInteger.ONE, BigInteger.ONE)

        fun de(n: BigInteger, d: BigInteger): Fracao {
            if (d.signum() == 0) throw ArithmeticException("divisão por zero")
            val g = n.gcd(d).max(BigInteger.ONE).let { if (d.signum() < 0) it.negate() else it }
            return Fracao(n / g, d / g)
        }

        fun de(n: Long, d: Long = 1) = de(BigInteger.valueOf(n), BigInteger.valueOf(d))

        /** Lê "3", "-1,5", "2.75" ou "3/4" (até 12 dígitos de cada lado). null se não for um número. */
        fun ler(texto: String): Fracao? {
            val t = texto.trim().replace('−', '-').replace(',', '.').replace(" ", "")
            val m = Regex("([+-]?)(\\d{0,12})(?:\\.(\\d{0,12}))?(?:/(\\d{1,12}))?").matchEntire(t) ?: return null
            val (s, a, b, d) = m.destructured
            if (a.isEmpty() && b.isEmpty()) return null
            val den = if (d.isEmpty()) BigInteger.ONE else BigInteger(d)
            if (den.signum() == 0) return null
            val v = de(BigInteger((a + b).ifEmpty { "0" }), BigInteger.TEN.pow(b.length) * den)
            return if (s == "-") -v else v
        }
    }
}

/** Equações do 1º e 2º grau e sistemas de 2 e 3 incógnitas, com o passo a passo. Código puro, testado. */
object Equacoes {
    data class Passo(val titulo: String, val conta: String)

    /** resposta: o que vai em destaque; valores: as raízes ou incógnitas, para conferir. */
    data class Solucao(val resposta: String, val passos: List<Passo>, val valores: List<BigDecimal> = emptyList())

    fun aprox(v: BigDecimal): String {
        if (v.signum() == 0) return "0"
        // Seis casas; número muito pequeno ganha casas para não virar zero.
        val casas = maxOf(6, v.scale() - v.precision() + 4)
        val s = v.abs().setScale(casas, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString().replace('.', ',')
        return if (v.signum() < 0) "−$s" else s
    }

    // ---------------------------------------------------------------- Escrever expressões

    private fun coef(f: Fracao, x: String): String = when {
        x.isEmpty() -> f.toString()
        f == Fracao.UM -> x
        f == -Fracao.UM -> "−$x"
        '/' in f.toString() -> "(${f})$x"
        else -> "$f$x"
    }

    /** "2x² − 3x + 1": pula os coeficientes zero e junta os sinais. */
    fun expressao(termos: List<Pair<Fracao, String>>): String {
        val sb = StringBuilder()
        for ((f, x) in termos) {
            if (f.zero) continue
            if (sb.isEmpty()) sb.append(coef(f, x)) else sb.append(if (f.sinal < 0) " − " else " + ").append(coef(if (f.sinal < 0) -f else f, x))
        }
        return sb.toString().ifEmpty { "0" }
    }

    private fun par(f: Fracao) = if (f.sinal < 0 || '/' in f.toString()) "($f)" else "$f"

    // ---------------------------------------------------------------- 1º grau

    /** ax + b = cx + d */
    fun primeiroGrau(a: Fracao, b: Fracao, c: Fracao = Fracao.ZERO, d: Fracao = Fracao.ZERO): Solucao {
        val passos = mutableListOf(Passo("A equação", "${expressao(listOf(a to "x", b to ""))} = ${expressao(listOf(c to "x", d to ""))}"))
        val m = a - c; val k = d - b
        if (!c.zero || !b.zero) passos += Passo(
            "Passe os termos com x para um lado e os números para o outro, trocando o sinal",
            "${expressao(listOf(a to "x", -c to "x"))} = ${expressao(listOf(d to "", -b to ""))}",
        )
        if (!c.zero || (!b.zero && !d.zero)) passos += Passo("Junte os termos parecidos", "${if (m.zero) "0x" else coef(m, "x")} = $k")
        if (m.zero) return if (k.zero) Solucao("Infinitas soluções", passos + Passo("Conclusão", "0 = 0 vale para qualquer x."))
        else Solucao("Sem solução", passos + Passo("Conclusão", "0 = $k é impossível: nenhum x serve."))
        val x = k / m
        if (m != Fracao.UM) passos += Passo("Divida os dois lados por ${par(m)}", "x = $k ÷ ${par(m)} = ${x.comDecimal()}")
        fun lado(p: Fracao, q: Fracao) = "${par(p)} · ${par(x)}" + (if (q.zero) "" else " + ${par(q)}") + " = ${p * x + q}"
        passos += Passo("Confira, trocando x na equação", if (c.zero) lado(a, b) else "${lado(a, b)}\n${lado(c, d)}")
        return Solucao("x = ${x.comDecimal()}", passos, listOf(x.decimal()))
    }

    // ---------------------------------------------------------------- 2º grau

    /** ax² + bx + c = 0 */
    fun segundoGrau(a: Fracao, b: Fracao, c: Fracao): Solucao {
        val eq = "${expressao(listOf(a to "x²", b to "x", c to ""))} = 0"
        if (a.zero) {
            val s = primeiroGrau(b, c)
            return s.copy(passos = listOf(Passo("Com a = 0, some o x²: é uma equação do 1º grau", eq)) + s.passos.drop(1))
        }
        val delta = b * b - Fracao.de(4) * a * c
        val passos = mutableListOf(
            Passo("A equação e os coeficientes", "$eq\na = $a, b = $b, c = $c"),
            Passo("Calcule o delta (Δ = b² − 4ac)", "Δ = ${par(b)}² − 4 · ${par(a)} · ${par(c)}\nΔ = ${b * b} ${(Fracao.de(4) * a * c).let { if (it.sinal < 0) "+ ${-it}" else "− $it" }}\nΔ = $delta"),
        )
        if (delta.sinal < 0) return Solucao("Sem raízes reais", passos + Passo("Conclusão", "Δ é negativo, e nenhum número real tem raiz quadrada negativa."))
        val dois = Fracao.de(2) * a
        val exata = delta.raizExata()
        if (delta.zero) {
            val x = -b / dois
            passos += Passo("Com Δ = 0, há uma raiz só: x = −b ÷ 2a", "x = ${-b} ÷ ${par(dois)} = ${x.comDecimal()}")
            return Solucao("x = ${x.comDecimal()}", passos, listOf(x.decimal()))
        }
        if (exata != null) {
            passos += Passo("Tire a raiz do delta", "√$delta = $exata")
            val x1 = (-b + exata) / dois; val x2 = (-b - exata) / dois
            passos += Passo("Use a fórmula: x = (−b ± √Δ) ÷ 2a",
                "x₁ = (${-b} + $exata) ÷ ${par(dois)} = ${x1.comDecimal()}\nx₂ = (${-b} − $exata) ÷ ${par(dois)} = ${x2.comDecimal()}")
            passos += Passo("Confira: a soma das raízes é −b ÷ a e o produto é c ÷ a", "x₁ + x₂ = ${x1 + x2} e x₁ · x₂ = ${x1 * x2}")
            return Solucao("x₁ = ${x1.comDecimal()}\nx₂ = ${x2.comDecimal()}", passos, listOf(x1.decimal(), x2.decimal()))
        }
        val mc = MathContext(30)
        val raiz = BigDecimal(delta.num).divide(BigDecimal(delta.den), mc).sqrt(mc)
        val menosB = BigDecimal((-b).num).divide(BigDecimal(b.den), mc)
        val d = BigDecimal(dois.num).divide(BigDecimal(dois.den), mc)
        val x1 = (menosB + raiz).divide(d, mc); val x2 = (menosB - raiz).divide(d, mc)
        passos += Passo("Tire a raiz do delta", "√${if ('/' in "$delta") "($delta)" else "$delta"} ≈ ${aprox(raiz)} (não é exata)")
        passos += Passo("Use a fórmula: x = (−b ± √Δ) ÷ 2a",
            "x₁ = (${-b} + ${aprox(raiz)}) ÷ ${par(dois)} ≈ ${aprox(x1)}\nx₂ = (${-b} − ${aprox(raiz)}) ÷ ${par(dois)} ≈ ${aprox(x2)}")
        return Solucao("x₁ ≈ ${aprox(x1)}\nx₂ ≈ ${aprox(x2)}", passos, listOf(x1, x2))
    }

    // ---------------------------------------------------------------- Sistemas

    private val NOMES = listOf("x", "y", "z")
    private val INDICES = listOf("①", "②", "③")

    private fun linha(l: List<Fracao>) = "${expressao(l.dropLast(1).mapIndexed { i, f -> f to NOMES[i] })} = ${l.last()}"
    private fun escrever(m: List<List<Fracao>>) = m.mapIndexed { i, l -> "${INDICES[i]} ${linha(l)}" }.joinToString("\n")

    /** Sistema de n equações com n incógnitas (n = 2 ou 3), por eliminação. Cada linha: coeficientes e o resultado. */
    fun sistema(linhas: List<List<Fracao>>): Solucao {
        val n = linhas.size
        require(n in 2..3 && linhas.all { it.size == n + 1 })
        val m = linhas.map { it.toMutableList() }.toMutableList()
        val passos = mutableListOf(Passo("O sistema", escrever(m)))
        val pivos = mutableListOf<Int>()
        var l = 0
        for (col in 0 until n) {
            val com = (l until n).firstOrNull { !m[it][col].zero } ?: continue
            if (com != l) {
                val t = m[l]; m[l] = m[com]; m[com] = t
                passos += Passo("Troque ${INDICES[l]} com ${INDICES[com]}, para ter ${NOMES[col]} em ${INDICES[l]}", escrever(m))
            }
            for (i in l + 1 until n) {
                if (m[i][col].zero) continue
                val k = m[i][col] / m[l][col]
                for (j in col..n) m[i][j] = m[i][j] - k * m[l][j]
                val conta = if (k.sinal > 0) "− ${if (k == Fracao.UM) "" else "$k · "}" else "+ ${if (k == -Fracao.UM) "" else "${-k} · "}"
                passos += Passo("Elimine ${NOMES[col]}: ${INDICES[i]} $conta${INDICES[l]}", escrever(m))
            }
            pivos += col
            if (++l == n) break
        }
        for (i in 0 until n) if (m[i].dropLast(1).all { it.zero } && !m[i].last().zero)
            return Solucao("Sistema impossível", passos + Passo("Conclusão", "A linha ${INDICES[i]} virou 0 = ${m[i].last()}, que nunca é verdade: não há solução."))
        if (pivos.size < n)
            return Solucao("Infinitas soluções", passos + Passo("Conclusão", "Sobraram menos equações do que incógnitas (uma linha virou 0 = 0): o sistema é indeterminado."))
        val v = Array(n) { Fracao.ZERO }
        for (i in n - 1 downTo 0) {
            val soma = (i + 1 until n).fold(Fracao.ZERO) { s, j -> s + m[i][j] * v[j] }
            v[i] = (m[i][n] - soma) / m[i][i]
            val usados = (i + 1 until n).filter { !m[i][it].zero }.map { NOMES[it] }
            val como = if (usados.isEmpty()) "Ache ${NOMES[i]} em ${INDICES[i]}" else "Troque ${usados.joinToString(" e ")} em ${INDICES[i]} e ache ${NOMES[i]}"
            val rhs = if (soma.zero) "${m[i][n]}" else "${m[i][n]} ${if (soma.sinal < 0) "+ ${-soma}" else "− $soma"} = ${m[i][n] - soma}"
            passos += Passo(como, "${coef(m[i][i], NOMES[i])} = $rhs" + if (m[i][i] == Fracao.UM) "" else "\n${NOMES[i]} = ${v[i].comDecimal()}")
        }
        passos += Passo("Confira na primeira equação do sistema", linhas[0].dropLast(1).mapIndexed { i, f -> "${par(f)} · ${par(v[i])}" }.joinToString(" + ") + " = ${linhas[0].last()}")
        return Solucao(v.mapIndexed { i, f -> "${NOMES[i]} = ${f.comDecimal()}" }.joinToString("\n"), passos, v.map { it.decimal() })
    }
}
