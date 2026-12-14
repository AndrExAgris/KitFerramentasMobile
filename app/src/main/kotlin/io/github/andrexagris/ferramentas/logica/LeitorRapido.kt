package io.github.andrexagris.ferramentas.logica

/**
 * Leitor rápido (RSVP): uma palavra por vez, no mesmo lugar da tela. Código puro, testado em LogicaTest.
 *
 * Ritmo: cada palavra fica 60/ppm segundos. Só a pontuação acrescenta tempo, sempre proporcional à velocidade:
 * vírgula, dois-pontos e ponto e vírgula +50% de uma palavra; ponto, exclamação, interrogação e reticências +100%.
 * Quebra de linha e parágrafo não pausam: valem como um espaço (texto de PDF quebra no meio das frases).
 */
object LeitorRapido {
    /** Acréscimo da pausa pequena (vírgula, dois-pontos, ponto e vírgula), em frações do tempo de uma palavra. */
    const val PAUSA_PEQUENA = 0.5

    /** Acréscimo da pausa maior (ponto, exclamação, interrogação, reticências). */
    const val PAUSA_MAIOR = 1.0

    /** Uma palavra do texto, com a posição dela no texto original (para marcar o progresso na caixa). */
    data class Palavra(val texto: String, val inicio: Int, val fim: Int)

    /**
     * Divide o texto em palavras (sequências sem espaço, com a pontuação grudada). Quebras de linha contam como espaço.
     * Palavra partida com hífen no fim da linha ("pala-" + quebra + "vra") vira uma só ("palavra"), com a posição das
     * duas partes; o hífen de palavra composta no meio da linha ("guarda-chuva") fica.
     */
    fun palavras(texto: String): List<Palavra> {
        val brutas = Regex("\\S+").findAll(texto).toList()
        val r = ArrayList<Palavra>(brutas.size)
        var k = 0
        while (k < brutas.size) {
            var t = brutas[k].value
            val ini = brutas[k].range.first
            var fim = brutas[k].range.last + 1
            while (k + 1 < brutas.size && partidaNaLinha(t, texto, fim, brutas[k + 1])) {
                k++
                t = t.dropLast(1) + brutas[k].value
                fim = brutas[k].range.last + 1
            }
            r += Palavra(t, ini, fim)
            k++
        }
        return r
    }

    /** `atual` termina em hífen depois de letra, o que vem até a próxima palavra tem uma quebra de linha e ela começa em minúscula. */
    private fun partidaNaLinha(atual: String, texto: String, fimAtual: Int, proxima: MatchResult): Boolean {
        if (atual.length < 2 || !(atual.last() == '-' || atual.last() == '­') || !atual[atual.length - 2].isLetter()) return false
        val entre = texto.substring(fimAtual, proxima.range.first)
        return entre.contains('\n') && proxima.value.first().isLowerCase()
    }

    /** Pontuação que fecha a palavra, sem aspas e parênteses de fechamento. */
    private fun ultimoSinal(palavra: String): Char? = palavra.trimEnd('"', '\'', '”', '’', ')', ']', '»').lastOrNull()

    /** Fim de frase: ponto, exclamação, interrogação ou reticências. */
    fun fimDeFrase(palavra: String): Boolean = ultimoSinal(palavra)?.let { it in ".!?…" } == true

    /** Pausa pequena: vírgula, dois-pontos ou ponto e vírgula. */
    fun pausaPequena(palavra: String): Boolean = ultimoSinal(palavra)?.let { it in ",;:" } == true

    /** Duração de uma palavra em milissegundos, em `ppm` palavras por minuto. */
    fun duracaoMs(palavra: String, ppm: Int): Long {
        val base = 60_000.0 / ppm.coerceIn(50, 2000)
        val f = 1.0 + when {
            fimDeFrase(palavra) -> PAUSA_MAIOR
            pausaPequena(palavra) -> PAUSA_PEQUENA
            else -> 0.0
        }
        return (base * f).toLong()
    }

    /** Letra de foco (onde o olho para): um pouco antes do meio, como no Spritz. Só muda a cor; a palavra fica centralizada. */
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

    /** Começo da próxima frase depois da palavra `i` (para o botão de avançar uma frase). */
    fun proximaFrase(lista: List<Palavra>, i: Int): Int {
        var k = i
        while (k < lista.lastIndex && !fimDeFrase(lista[k].texto)) k++
        return (k + 1).coerceAtMost((lista.size - 1).coerceAtLeast(0))
    }

    /** Tempo que falta, em milissegundos, da palavra `i` até o fim. */
    fun restanteMs(lista: List<Palavra>, i: Int, ppm: Int): Long = lista.drop(i).sumOf { duracaoMs(it.texto, ppm) }
}
