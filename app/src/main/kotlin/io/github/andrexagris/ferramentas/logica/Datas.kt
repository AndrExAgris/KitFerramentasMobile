package io.github.andrexagris.ferramentas.logica

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.MonthDay
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Contas com datas: diferença em anos, meses e dias, dias úteis e feriados nacionais. Código puro, testado. */
object Datas {
    private val br = Locale.forLanguageTag("pt-BR")
    val formato: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    /** Lê "07/12/2026", "7/12/26" ou "07122026". null se não for uma data válida. */
    fun ler(texto: String): LocalDate? {
        val t = texto.trim()
        val partes = when {
            t.matches(Regex("""\d{8}""")) -> listOf(t.substring(0, 2), t.substring(2, 4), t.substring(4))
            else -> t.split('/', '-', '.').map { it.trim() }
        }
        if (partes.size != 3) return null
        val d = partes[0].toIntOrNull() ?: return null
        val m = partes[1].toIntOrNull() ?: return null
        var a = partes[2].toIntOrNull() ?: return null
        if (partes[2].length <= 2) a += if (a > (LocalDate.now().year % 100) + 10) 1900 else 2000
        return runCatching { LocalDate.of(a, m, d) }.getOrNull()
    }

    fun escrever(d: LocalDate): String = d.format(formato)

    fun diaDaSemana(d: LocalDate): String = d.dayOfWeek.getDisplayName(TextStyle.FULL, br)

    data class Diferenca(val periodo: Period, val dias: Long) {
        val semanas: Long get() = dias / 7
        val meses: Long get() = periodo.toTotalMonths()
    }

    /** Diferença de a até b (a ordem não importa). */
    fun diferenca(a: LocalDate, b: LocalDate): Diferenca {
        val (ini, fim) = if (a <= b) a to b else b to a
        return Diferenca(Period.between(ini, fim), ChronoUnit.DAYS.between(ini, fim))
    }

    /** "2 anos, 3 meses e 5 dias" (só as partes diferentes de zero; "0 dias" quando é o mesmo dia). */
    fun texto(p: Period): String {
        val partes = listOfNotNull(
            p.years.takeIf { it != 0 }?.let { plural(it, "ano", "anos") },
            p.months.takeIf { it != 0 }?.let { plural(it, "mês", "meses") },
            p.days.takeIf { it != 0 }?.let { plural(it, "dia", "dias") },
        )
        return when (partes.size) {
            0 -> "0 dias"
            1 -> partes[0]
            else -> partes.dropLast(1).joinToString(", ") + " e " + partes.last()
        }
    }

    fun plural(n: Long, um: String, varios: String): String = "%,d".format(br, n) + " " + if (n == 1L || n == -1L) um else varios
    fun plural(n: Int, um: String, varios: String): String = plural(n.toLong(), um, varios)

    /** Próximo aniversário a partir de hoje (29/02 cai em 28/02 nos anos não bissextos). */
    fun proximoAniversario(nascimento: LocalDate, hoje: LocalDate): LocalDate {
        val md = MonthDay.from(nascimento)
        var ano = hoje.year
        while (true) {
            val d = if (md.isValidYear(ano)) md.atYear(ano) else LocalDate.of(ano, 2, 28)
            if (!d.isBefore(hoje)) return d
            ano++
        }
    }

    /** Domingo de Páscoa (algoritmo de Meeus/Jones/Butcher). */
    fun pascoa(ano: Int): LocalDate {
        val a = ano % 19; val b = ano / 100; val c = ano % 100
        val d = b / 4; val e = b % 4; val f = (b + 8) / 25; val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30; val i = c / 4; val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7; val m = (a + 11 * h + 22 * l) / 451
        val mes = (h + l - 7 * m + 114) / 31; val dia = (h + l - 7 * m + 114) % 31 + 1
        return LocalDate.of(ano, mes, dia)
    }

    /** Feriados nacionais (lei federal), mais a Sexta-feira Santa. Carnaval e Corpus Christi são ponto facultativo e ficam de fora. */
    fun feriados(ano: Int): Map<LocalDate, String> = linkedMapOf(
        LocalDate.of(ano, 1, 1) to "Confraternização Universal",
        pascoa(ano).minusDays(2) to "Sexta-feira Santa",
        LocalDate.of(ano, 4, 21) to "Tiradentes",
        LocalDate.of(ano, 5, 1) to "Dia do Trabalho",
        LocalDate.of(ano, 9, 7) to "Independência",
        LocalDate.of(ano, 10, 12) to "Nossa Senhora Aparecida",
        LocalDate.of(ano, 11, 2) to "Finados",
        LocalDate.of(ano, 11, 15) to "Proclamação da República",
        LocalDate.of(ano, 11, 20) to "Consciência Negra",
        LocalDate.of(ano, 12, 25) to "Natal",
    )

    fun util(d: LocalDate, contarFeriados: Boolean): Boolean =
        d.dayOfWeek != DayOfWeek.SATURDAY && d.dayOfWeek != DayOfWeek.SUNDAY && !(contarFeriados && feriados(d.year).containsKey(d))

    /** Soma n dias úteis (n negativo volta). A data de partida não conta. */
    fun somarUteis(d: LocalDate, n: Int, contarFeriados: Boolean): LocalDate {
        var atual = d
        var falta = kotlin.math.abs(n)
        val passo = if (n >= 0) 1L else -1L
        while (falta > 0) {
            atual = atual.plusDays(passo)
            if (util(atual, contarFeriados)) falta--
        }
        return atual
    }

    /** Dias úteis entre a (exclusive) e b (inclusive). */
    fun diasUteisEntre(a: LocalDate, b: LocalDate, contarFeriados: Boolean): Int {
        val (ini, fim) = if (a <= b) a to b else b to a
        var n = 0
        var d = ini.plusDays(1)
        while (!d.isAfter(fim)) { if (util(d, contarFeriados)) n++; d = d.plusDays(1) }
        return n
    }
}
