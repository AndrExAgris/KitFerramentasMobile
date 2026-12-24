package io.github.andrexagris.ferramentas.base

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context

/** O que interessa de um evento de uso do Android, sem depender do Android (para testar). */
data class EventoUso(val pacote: String, val tela: String, val tempo: Long, val tipo: Tipo) {
    enum class Tipo { Abriu, Saiu, TelaApagada, Desligou }
}

/**
 * Tempo de cada app na tela entre [inicio] e [fim], pelos eventos de abrir e sair de cada tela do app.
 * O total pronto do Android (queryAndAggregateUsageStats) soma blocos inteiros: "Hoje" podia trazer horas de ontem.
 * - App que já estava aberto antes do início conta a partir do início; o que ainda está aberto conta até o fim.
 * - Duas telas do mesmo app abertas juntas contam uma vez só.
 * - Tela apagada ou aparelho desligado fecha tudo (nem sempre o Android manda o "saiu").
 */
fun tempoPorApp(eventos: List<EventoUso>, inicio: Long, fim: Long): Map<String, Long> {
    val total = HashMap<String, Long>()
    val abertas = HashMap<String, MutableSet<String>>()
    val desde = HashMap<String, Long>()
    val vistos = HashSet<String>()
    fun fechar(pacote: String, quando: Long) {
        abertas.remove(pacote)
        val t0 = desde.remove(pacote) ?: return
        total[pacote] = (total[pacote] ?: 0L) + (quando.coerceAtMost(fim) - t0.coerceAtLeast(inicio)).coerceAtLeast(0)
    }
    eventos.sortedBy { it.tempo }.forEach { e ->
        when (e.tipo) {
            EventoUso.Tipo.Abriu -> {
                abertas.getOrPut(e.pacote) { mutableSetOf() } += e.tela
                desde.getOrPut(e.pacote) { e.tempo }
            }
            EventoUso.Tipo.Saiu -> {
                val telas = abertas[e.pacote]
                if (telas == null) {
                    // Primeiro sinal do app no período já é a saída: ele estava aberto desde antes do início.
                    if (e.pacote !in vistos && vistos.isEmpty()) { desde[e.pacote] = inicio; fechar(e.pacote, e.tempo) }
                } else { telas -= e.tela; if (telas.isEmpty()) fechar(e.pacote, e.tempo) }
            }
            EventoUso.Tipo.TelaApagada, EventoUso.Tipo.Desligou -> desde.keys.toList().forEach { fechar(it, e.tempo) }
        }
        vistos += e.pacote
    }
    desde.keys.toList().forEach { fechar(it, fim) }
    return total.filterValues { it > 0 }
}

/** Uso de um período: tempo por pacote e quantas vezes o aparelho foi desbloqueado. */
data class UsoDoPeriodo(val porApp: Map<String, Long>, val desbloqueios: Int)

/**
 * Lê o uso pelos eventos. O Android só guarda os eventos por alguns dias: se faltar o começo do período,
 * usa os totais por dia do próprio sistema, menos exatos. Exige "Acesso ao uso"; chame fora da thread da tela.
 */
fun Context.usoDosApps(inicio: Long, fim: Long): UsoDoPeriodo {
    val usm = getSystemService(UsageStatsManager::class.java)
    val lidos = ArrayList<EventoUso>()
    var desbloqueios = 0
    var primeiro = Long.MAX_VALUE
    val consulta = usm.queryEvents(inicio, fim)
    val e = UsageEvents.Event()
    while (consulta != null && consulta.hasNextEvent()) {
        consulta.getNextEvent(e)
        primeiro = minOf(primeiro, e.timeStamp)
        val tipo = when (e.eventType) {
            UsageEvents.Event.ACTIVITY_RESUMED -> EventoUso.Tipo.Abriu
            UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> EventoUso.Tipo.Saiu
            UsageEvents.Event.SCREEN_NON_INTERACTIVE -> EventoUso.Tipo.TelaApagada
            UsageEvents.Event.DEVICE_SHUTDOWN -> EventoUso.Tipo.Desligou
            UsageEvents.Event.KEYGUARD_HIDDEN -> { desbloqueios++; null }
            else -> null
        } ?: continue
        lidos += EventoUso(e.packageName ?: "", e.className ?: "", e.timeStamp, tipo)
    }
    val umDia = 24L * 3_600_000
    val faltaComeco = fim - inicio > umDia && primeiro > inicio + umDia
    val porApp = if (faltaComeco) usm.queryAndAggregateUsageStats(inicio, fim).mapValues { it.value.totalTimeInForeground }.filterValues { it > 0 }
    else tempoPorApp(lidos, inicio, fim)
    return UsoDoPeriodo(porApp, desbloqueios)
}
