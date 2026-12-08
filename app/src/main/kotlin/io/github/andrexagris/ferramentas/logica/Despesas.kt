package io.github.andrexagris.ferramentas.logica

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Dividir despesas entre pessoas: cada gasto tem quem pagou e quem participou (divisão igual entre os participantes).
 * Valores em centavos, para a soma sempre fechar. Código puro, testado.
 */
object Despesas {
    data class Pessoa(val id: String, val nome: String)

    data class Gasto(val id: String, val descricao: String, val centavos: Long, val pagou: String, val participantes: List<String>)

    /** Quem deve pagar quanto a quem. */
    data class Transferencia(val de: String, val para: String, val centavos: Long)

    fun centavos(reais: Double): Long = (reais * 100).roundToLong()

    /** Parte de cada participante; os centavos que sobram da divisão vão para os primeiros da lista. */
    fun partes(g: Gasto): Map<String, Long> {
        val n = g.participantes.size
        if (n == 0) return emptyMap()
        val base = g.centavos / n
        val resto = (g.centavos % n).toInt()
        return g.participantes.mapIndexed { i, p -> p to base + if (i < resto) 1 else 0 }.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
    }

    /** Saldo de cada pessoa: positivo = tem a receber, negativo = deve. */
    fun saldos(gastos: List<Gasto>): Map<String, Long> {
        val s = HashMap<String, Long>()
        for (g in gastos) {
            if (g.participantes.isEmpty()) continue
            s[g.pagou] = (s[g.pagou] ?: 0) + g.centavos
            partes(g).forEach { (p, v) -> s[p] = (s[p] ?: 0) - v }
        }
        return s
    }

    /**
     * Transferências que zeram os saldos com poucas transações: quem mais deve paga a quem mais tem a receber,
     * até acabar (no máximo pessoas − 1 transferências).
     */
    fun simplificar(saldos: Map<String, Long>): List<Transferencia> {
        val devedores = saldos.filter { it.value < 0 }.map { it.key to -it.value }.sortedByDescending { it.second }.toMutableList()
        val credores = saldos.filter { it.value > 0 }.map { it.key to it.value }.sortedByDescending { it.second }.toMutableList()
        val r = mutableListOf<Transferencia>()
        while (devedores.isNotEmpty() && credores.isNotEmpty()) {
            val (d, dv) = devedores[0]
            val (c, cv) = credores[0]
            val v = minOf(dv, cv)
            if (v > 0) r += Transferencia(d, c, v)
            if (dv - v == 0L) devedores.removeAt(0) else devedores[0] = d to dv - v
            if (cv - v == 0L) credores.removeAt(0) else credores[0] = c to cv - v
            devedores.sortByDescending { it.second }; credores.sortByDescending { it.second }
        }
        return r
    }

    // ---------------------------------------------------------------- Guardar como texto (DataStore)

    private const val CAMPO = '\u001F'

    fun salvarPessoas(p: List<Pessoa>): String = p.joinToString("\n") { "${it.id}$CAMPO${it.nome.replace('\n', ' ')}" }

    fun lerPessoas(s: String): List<Pessoa> = s.lines().mapNotNull { l ->
        val c = l.split(CAMPO)
        if (c.size < 2 || c[0].isBlank()) null else Pessoa(c[0], c[1])
    }

    fun salvarGastos(g: List<Gasto>): String = g.joinToString("\n") {
        listOf(it.id, it.descricao.replace('\n', ' '), it.centavos.toString(), it.pagou, it.participantes.joinToString(",")).joinToString(CAMPO.toString())
    }

    fun lerGastos(s: String): List<Gasto> = s.lines().mapNotNull { l ->
        val c = l.split(CAMPO)
        if (c.size < 5) return@mapNotNull null
        val v = c[2].toLongOrNull() ?: return@mapNotNull null
        Gasto(c[0], c[1], v, c[3], c[4].split(',').filter { it.isNotBlank() })
    }

    /** Valor em reais no formato brasileiro ("R$ 1.234,56"). */
    fun reais(centavos: Long): String {
        val sinal = if (centavos < 0) "−" else ""
        val a = abs(centavos)
        val inteiro = (a / 100).toString().reversed().chunked(3).joinToString(".").reversed()
        return "${sinal}R$ $inteiro,${(a % 100).toString().padStart(2, '0')}"
    }
}
