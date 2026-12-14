package io.github.andrexagris.ferramentas.logica

/**
 * Leitor rápido (RSVP): uma palavra por vez, no mesmo lugar da tela. Código puro, testado em LogicaTest.
 * Cada palavra fica 60/ppm segundos, com pausa a mais depois de vírgula (×1,5) e de fim de frase (×2,2)
 * e um pouco mais para palavra comprida, como nos leitores do tipo Spritz.
 */
object LeitorRapido {
    /** Uma palavra do texto, com a posição dela no texto original (para marcar o progresso na caixa). */
    data class Palavra(val texto: String, val inicio: Int, val fim: Int)

    /** Divide o texto em palavras (sequências sem espaço), guardando a pontuação grudada. */
    fun palavras(texto: String): List<Palavra> =
        Regex("\\S+").findAll(texto).map { Palavra(it.value, it.range.first, it.range.last + 1) }.toList()

    /** Duração de uma palavra em milissegundos, em `ppm` palavras por minuto. */
    fun duracaoMs(palavra: String, ppm: Int): Long {
        val base = 60_000.0 / ppm.coerceIn(50, 2000)
        val fim = fimDeFrase(palavra)
        val virgula = palavra.endsWith(",") || palavra.endsWith("—")
        val letras = palavra.count { it.isLetterOrDigit() }
        var f = when { fim -> 2.2; virgula -> 1.5; else -> 1.0 }
        if (letras > 8) f += (letras - 8) * 0.06
        return (base * f).toLong()
    }

    /** A palavra fecha uma frase (ponto, exclamação, interrogação, reticências, ponto e vírgula ou dois-pontos)? */
    fun fimDeFrase(palavra: String): Boolean = palavra.trimEnd('"', '\'', '”', '’', ')', '»').lastOrNull()?.let { it in ".!?…;:" } == true

    /** Letra de foco (onde o olho para): um pouco antes do meio, como no Spritz. */
    fun foco(palavra: String): Int {
        val ini = palavra.indexOfFirst { it.isLetterOrDigit() }.coerceAtLeast(0)
        val letras = palavra.count { it.isLetterOrDigit() }
        val k = when { letras <= 1 -> 0; letras <= 5 -> 1; letras <= 9 -> 2; letras <= 13 -> 3; else -> 4 }
        return (ini + k).coerceAtMost(palavra.length - 1).coerceAtLeast(0)
    }

    /** Índice da palavra que contém (ou vem logo depois de) a posição `pos` do texto. */
    fun indiceNaPosicao(lista: List<Palavra>, pos: Int): Int {
        if (lista.isEmpty()) return 0
        val i = lista.indexOfFirst { it.fim > pos }
        return if (i < 0) lista.lastIndex else i
    }

    /** Começo da frase em que está a palavra `i` (para o botão de voltar uma frase). */
    fun inicioDaFrase(lista: List<Palavra>, i: Int): Int {
        var k = (i - 1).coerceAtLeast(0)
        while (k > 0 && !fimDeFrase(lista[k - 1].texto)) k--
        return k
    }

    /** Tempo que falta, em milissegundos, da palavra `i` até o fim. */
    fun restanteMs(lista: List<Palavra>, i: Int, ppm: Int): Long = lista.drop(i).sumOf { duracaoMs(it.texto, ppm) }
}
