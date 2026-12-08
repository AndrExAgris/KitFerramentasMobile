package io.github.andrexagris.ferramentas.logica

import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

/** Afinações dos instrumentos e contas de nota (notação americana: C D E F G A B, como nos afinadores). Código puro, testado. */
object Afinacao {
    /** As 12 notas a partir do Lá, como na fileira do afinador cromático. */
    val notasDoLa = listOf("A", "A#", "B", "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#")
    private val notasDoDo = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    /** Número MIDI da nota ("E2" = 40, "A4" = 69). Aceita sustenido (#). */
    fun midi(nota: String): Int {
        val m = Regex("""^([A-G]#?)(-?\d)$""").matchEntire(nota) ?: error("Nota inválida: $nota")
        return notasDoDo.indexOf(m.groupValues[1]) + (m.groupValues[2].toInt() + 1) * 12
    }

    fun nome(midi: Int): String = notasDoDo[((midi % 12) + 12) % 12] + (Math.floorDiv(midi, 12) - 1)

    fun frequencia(midi: Int, la4: Double = 440.0): Double = la4 * 2.0.pow((midi - 69) / 12.0)

    /** Desvio em cents de uma frequência até uma nota. */
    fun cents(freq: Double, midi: Int, la4: Double = 440.0): Double = 1200 * log2(freq / frequencia(midi, la4))

    /** Nota mais próxima (MIDI) e o desvio em cents. */
    fun maisProxima(freq: Double, la4: Double = 440.0): Pair<Int, Double> {
        val m = (69 + 12 * log2(freq / la4)).roundToInt()
        return m to cents(freq, m, la4)
    }

    /** Índice na fileira de 12 notas que começa no Lá. */
    fun indiceNaFileira(midi: Int): Int = ((midi - 69) % 12 + 12) % 12

    /** Instrumento com as cordas da mais grave (esquerda) para a mais aguda, na afinação mais comum no Brasil. */
    data class Instrumento(val id: String, val nome: String, val cordas: List<String>, val observacao: String? = null) {
        val midis: List<Int> get() = cordas.map(::midi)
    }

    val instrumentos = listOf(
        Instrumento("violao", "Violão e guitarra", listOf("E2", "A2", "D3", "G3", "B3", "E4")),
        Instrumento("violao7", "Violão de 7 cordas", listOf("C2", "E2", "A2", "D3", "G3", "B3", "E4"), "Sétima corda em Dó, como no choro"),
        Instrumento("baixo", "Baixo (4 cordas)", listOf("E1", "A1", "D2", "G2")),
        Instrumento("baixo5", "Baixo (5 cordas)", listOf("B0", "E1", "A1", "D2", "G2")),
        Instrumento("ukulele", "Ukulele", listOf("G4", "C4", "E4", "A4"), "Afinação padrão (Sol agudo)"),
        Instrumento("cavaquinho", "Cavaquinho", listOf("D4", "G4", "B4", "D5"), "Afinação natural (Ré Sol Si Ré)"),
        Instrumento("viola", "Viola caipira", listOf("B2", "E3", "G#3", "B3", "E4"), "Cebolão em Mi; cada par toca a mesma nota (os graves, oitava acima)"),
        Instrumento("violino", "Violino", listOf("G3", "D4", "A4", "E5")),
        Instrumento("bandolim", "Bandolim", listOf("G3", "D4", "A4", "E5"), "Mesmas notas do violino, em pares"),
        Instrumento("banjo", "Banjo (5 cordas)", listOf("G4", "D3", "G3", "B3", "D4"), "Sol aberto; a quinta corda é a curta e aguda"),
        Instrumento("violoncelo", "Violoncelo", listOf("C2", "G2", "D3", "A3")),
    )

    fun instrumento(id: String?): Instrumento = instrumentos.firstOrNull { it.id == id } ?: instrumentos.first()

    /** A corda mais perto de uma frequência (para o modo automático do corda a corda). */
    fun cordaMaisProxima(freq: Double, i: Instrumento, la4: Double = 440.0): Int =
        i.midis.indices.minBy { kotlin.math.abs(cents(freq, i.midis[it], la4)) }
}
