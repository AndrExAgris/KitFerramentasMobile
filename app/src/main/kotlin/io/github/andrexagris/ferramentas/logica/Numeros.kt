package io.github.andrexagris.ferramentas.logica

import java.math.BigInteger

/** Propriedades de um número inteiro. Código puro, testado. */
object Numeros {
    /** Até 18 dígitos: cabe num Long com folga e fatora em bem menos de um segundo. */
    const val MAXIMO = 999_999_999_999_999_999L
    const val MAX_ROMANO = 3999L

    /** Quantos divisores a tela lista; o total continua exato. */
    const val MAX_DIVISORES = 500

    data class Analise(
        val n: Long,
        val primo: Boolean,
        /** Fatores primos em ordem, com o expoente. Vazio para 0 e 1. */
        val fatores: List<Pair<Long, Int>>,
        /** Quantidade de divisores positivos; null para o zero, que é divisível por todos. */
        val quantosDivisores: Long?,
        /** Os divisores em ordem, no máximo [MAX_DIVISORES]. */
        val divisores: List<Long>,
        val somaDivisores: BigInteger?,
        /** Posição na sequência de Fibonacci (F1 = 1, F2 = 1, F3 = 2; o zero é F0), ou null. */
        val fibonacci: Int?,
        val perfeito: Boolean,
        /** k quando n = 1 + 2 + … + k, ou null. */
        val triangular: Long?,
        /** Raiz quando n é quadrado perfeito, ou null. */
        val raiz: Long?,
        val romano: String?,
    )

    fun analisar(n: Long): Analise {
        require(n in 0..MAXIMO)
        val fatores = if (n < 2) emptyList() else fatorar(n)
        val soma = if (n == 0L) null else fatores.fold(BigInteger.ONE) { s, (p, e) ->
            // 1 + p + p² + … + p^e
            s * (0..e).fold(BigInteger.ZERO) { t, i -> t + BigInteger.valueOf(p).pow(i) }
        }
        val raiz = raizInteira(n)
        // n = k(k+1)/2  ⇔  8n + 1 é quadrado.
        val r8 = raizInteira(8 * n + 1)
        return Analise(
            n, fatores.size == 1 && fatores[0].second == 1, fatores,
            if (n == 0L) null else fatores.fold(1L) { t, (_, e) -> t * (e + 1) },
            if (n == 0L) emptyList() else divisores(fatores), soma, posicaoFibonacci(n),
            n > 1 && soma == BigInteger.valueOf(n) * BigInteger.TWO,
            if (r8 * r8 == 8 * n + 1) (r8 - 1) / 2 else null, raiz.takeIf { it * it == n }, romano(n),
        )
    }

    fun raizInteira(n: Long): Long {
        var r = kotlin.math.sqrt(n.toDouble()).toLong()
        while (r > 0 && r > n / r) r--
        while ((r + 1) <= n / (r + 1)) r++
        return r
    }

    private fun posicaoFibonacci(n: Long): Int? {
        var a = 0L; var b = 1L; var i = 0
        while (a < n) { val s = a + b; a = b; b = s; i++ }
        return if (a == n) i else null
    }

    private fun divisores(fatores: List<Pair<Long, Int>>): List<Long> {
        var d = listOf(1L)
        for ((p, e) in fatores) {
            var pot = 1L
            val novos = ArrayList<Long>(d.size * (e + 1))
            repeat(e + 1) { i -> d.forEach { novos += it * pot }; if (i < e) pot *= p }
            d = novos
        }
        return d.sorted().take(MAX_DIVISORES)
    }

    fun romano(n: Long): String? {
        if (n !in 1..MAX_ROMANO) return null
        val v = intArrayOf(1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1)
        val s = arrayOf("M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I")
        var r = n.toInt()
        return buildString { v.indices.forEach { i -> while (r >= v[i]) { append(s[i]); r -= v[i] } } }
    }

    // ---------------------------------------------------------------- Primos e fatores

    private fun mulMod(a: Long, b: Long, m: Long): Long =
        if (a < 3_037_000_499L && b < 3_037_000_499L) a * b % m
        else BigInteger.valueOf(a).multiply(BigInteger.valueOf(b)).mod(BigInteger.valueOf(m)).toLong()

    private fun potMod(base: Long, exp: Long, m: Long): Long {
        var r = 1L; var b = base % m; var e = exp
        while (e > 0) { if (e and 1L == 1L) r = mulMod(r, b, m); b = mulMod(b, b, m); e = e shr 1 }
        return r
    }

    private val BASES = longArrayOf(2, 3, 5, 7, 11, 13, 17, 19, 23, 29, 31, 37)

    /** Miller-Rabin com estas 12 bases é exato (não probabilístico) para qualquer número de 64 bits. */
    fun primo(n: Long): Boolean {
        if (n < 2) return false
        for (p in BASES) if (n % p == 0L) return n == p
        var d = n - 1; var s = 0
        while (d and 1L == 0L) { d = d shr 1; s++ }
        bases@ for (a in BASES) {
            var x = potMod(a, d, n)
            if (x == 1L || x == n - 1) continue
            repeat(s - 1) { x = mulMod(x, x, n); if (x == n - 1) continue@bases }
            return false
        }
        return true
    }

    private fun mdc(a: Long, b: Long): Long { var x = a; var y = b; while (y != 0L) { val t = x % y; x = y; y = t }; return x }

    /** Rho de Pollard: acha um fator de um composto ímpar em cerca de n^(1/4) passos. */
    private fun umFator(n: Long): Long {
        raizInteira(n).let { if (it * it == n) return it }
        var c = 1L
        while (true) {
            var x = 2L; var y = 2L; var d = 1L
            while (d == 1L) {
                x = (mulMod(x, x, n) + c) % n
                y = (mulMod(y, y, n) + c) % n; y = (mulMod(y, y, n) + c) % n
                d = mdc(kotlin.math.abs(x - y), n)
            }
            if (d != n) return d
            c++
        }
    }

    fun fatorar(n: Long): List<Pair<Long, Int>> {
        val primos = ArrayList<Long>()
        var r = n
        var p = 2L
        while (p < 1000 && p * p <= r) { while (r % p == 0L) { primos += p; r /= p }; p++ }
        fun separar(m: Long) { if (m == 1L) return; if (primo(m)) primos += m else { val f = umFator(m); separar(f); separar(m / f) } }
        separar(r)
        return primos.groupingBy { it }.eachCount().toSortedMap().map { it.key to it.value }
    }
}
