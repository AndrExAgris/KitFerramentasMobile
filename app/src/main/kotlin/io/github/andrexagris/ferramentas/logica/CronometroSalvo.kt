package io.github.andrexagris.ferramentas.logica

/**
 * Cronômetro que continua contando com a ferramenta (ou o app) fechada: guarda o instante em que começou, no relógio
 * de parede, e o que já tinha acumulado antes de pausar.
 */
data class CronometroSalvo(val inicio: Long = 0, val acumulado: Long = 0, val voltas: List<Long> = emptyList()) {
    val rodando: Boolean get() = inicio > 0

    // max: se alguém atrasar o relógio do celular, o tempo para de andar em vez de ficar negativo.
    fun tempo(agora: Long): Long = acumulado + if (rodando) (agora - inicio).coerceAtLeast(0) else 0

    fun alternar(agora: Long) = if (rodando) copy(inicio = 0, acumulado = tempo(agora)) else copy(inicio = agora)
    fun volta(agora: Long) = copy(voltas = listOf(tempo(agora)) + voltas)

    fun texto(): String = "$inicio|$acumulado|${voltas.joinToString(",")}"

    companion object {
        fun de(texto: String): CronometroSalvo {
            val p = texto.split('|')
            if (p.size != 3) return CronometroSalvo()
            return CronometroSalvo(p[0].toLongOrNull() ?: 0, p[1].toLongOrNull() ?: 0, p[2].split(',').mapNotNull { it.toLongOrNull() })
        }
    }
}

/** Passos do dia a partir do contador do Android, que soma desde que o aparelho ligou e volta a zero ao reiniciar. */
data class PassosDoDia(val dia: String = "", val base: Float = -1f, val antes: Float = 0f, val ultimo: Float = -1f) {
    /** Passos do dia com a última leitura recebida. */
    val passos: Float get() = if (base < 0 || ultimo < 0) 0f else antes + (ultimo - base).coerceAtLeast(0f)

    fun com(total: Float, hoje: String): PassosDoDia = when {
        dia != hoje || base < 0 -> PassosDoDia(hoje, total, 0f, total)
        // Reiniciou: guarda o que já tinha andado hoje e recomeça do zero do contador.
        ultimo >= 0 && total < ultimo -> PassosDoDia(hoje, 0f, passos, total)
        // Dados da versão antiga, sem a última leitura.
        total < base -> PassosDoDia(hoje, 0f, 0f, total)
        else -> copy(ultimo = total)
    }

    fun texto() = "$dia|$base|$antes|$ultimo"

    companion object {
        fun de(texto: String): PassosDoDia? {
            val p = texto.split('|')
            return if (p.size == 4) PassosDoDia(p[0], p[1].toFloatOrNull() ?: -1f, p[2].toFloatOrNull() ?: 0f, p[3].toFloatOrNull() ?: -1f) else null
        }
    }
}
