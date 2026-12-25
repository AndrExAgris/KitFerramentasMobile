package io.github.andrexagris.ferramentas.logica

/** Contas com páginas: ler "1-3, 5", dividir em partes e montar a ordem do livreto. Código puro, testado. */
object Paginas {
    class ErroIntervalo(mensagem: String) : Exception(mensagem)

    /**
     * Lê intervalos como "1-3, 5, 8-" (8 até o fim) ou "-4" (do começo até a 4). Páginas contam a partir de 1.
     * A ordem digitada é mantida. Lança [ErroIntervalo] com uma mensagem para a tela.
     */
    fun intervalos(texto: String, total: Int): List<IntRange> {
        val partes = texto.replace('–', '-').replace('−', '-').replace(Regex("(?i)\\s*(?:-|\\ba\\b|\\baté\\b)\\s*"), "-")
            .split(Regex("[,;\\s]+")).filter { it.isNotBlank() }
        if (partes.isEmpty()) throw ErroIntervalo("Digite as páginas, como 1-3, 5.")
        return partes.map { p ->
            val m = Regex("(\\d{0,6})(-?)(\\d{0,6})").matchEntire(p)
            if (m == null || p == "-") throw ErroIntervalo("Não entendi \"$p\". Escreva como 1-3, 5.")
            val (a, traco, b) = m.destructured
            val ini = a.toIntOrNull() ?: 1
            val fim = if (traco.isEmpty()) ini else b.toIntOrNull() ?: total
            if (ini < 1 || fim < 1 || ini > total || fim > total) throw ErroIntervalo("O arquivo vai da página 1 à $total.")
            if (ini > fim) throw ErroIntervalo("Em \"$p\", a primeira página vem depois da última.")
            ini..fim
        }
    }

    /** Partes seguidas de [cada] páginas; a última pode ficar menor. */
    fun partes(total: Int, cada: Int): List<IntRange> {
        require(cada >= 1)
        return (1..total step cada).map { it..minOf(it + cada - 1, total) }
    }

    /** Um lado de uma folha do livreto: índices (a partir de 0) das páginas da esquerda e da direita; null = em branco. */
    data class LadoLivreto(val esquerda: Int?, val direita: Int?)

    /**
     * Ordem para imprimir frente e verso, dobrar ao meio e ler em sequência. Cada folha tem 4 páginas, então sobram
     * lados em branco no fim quando o total não é múltiplo de 4.
     */
    fun livreto(total: Int): List<LadoLivreto> {
        if (total <= 0) return emptyList()
        val n = (total + 3) / 4 * 4
        fun p(i: Int) = i.takeIf { it < total }
        return (0 until n / 4).flatMap { f ->
            listOf(LadoLivreto(p(n - 1 - 2 * f), p(2 * f)), LadoLivreto(p(2 * f + 1), p(n - 2 - 2 * f)))
        }
    }
}

/** Matriz de transformação do PDF: x' = a·x + c·y + e; y' = b·x + d·y + f. */
data class Matriz(val a: Double, val b: Double, val c: Double, val d: Double, val e: Double, val f: Double) {
    fun aplicar(x: Double, y: Double) = Pair(a * x + c * y + e, b * x + d * y + f)

    /** Primeiro esta, depois [o]. */
    fun depois(o: Matriz) = Matriz(
        o.a * a + o.c * b, o.b * a + o.d * b, o.a * c + o.c * d, o.b * c + o.d * d,
        o.a * e + o.c * f + o.e, o.b * e + o.d * f + o.f,
    )
}

/**
 * A página do PDF como aparece na tela: a caixa visível (origem x0, y0, largura e altura no espaço da página) e o giro
 * em graus no sentido horário. "Mostrada" é o espaço já girado, com a origem embaixo à esquerda, como no PDF.
 */
data class PaginaMostrada(val x0: Double, val y0: Double, val w: Double, val h: Double, val giro: Int) {
    private val g = ((giro % 360) + 360) % 360
    val largura: Double get() = if (g % 180 == 0) w else h
    val altura: Double get() = if (g % 180 == 0) h else w

    /** Do espaço da página para o mostrado. */
    val paraMostrada: Matriz get() = when (g) {
        90 -> Matriz(0.0, -1.0, 1.0, 0.0, -y0, w + x0)
        180 -> Matriz(-1.0, 0.0, 0.0, -1.0, w + x0, h + y0)
        270 -> Matriz(0.0, 1.0, -1.0, 0.0, h + y0, -x0)
        else -> Matriz(1.0, 0.0, 0.0, 1.0, -x0, -y0)
    }

    /** Do espaço mostrado para o da página (para escrever por cima dela na posição que a pessoa vê). */
    val paraPagina: Matriz get() = when (g) {
        90 -> Matriz(0.0, 1.0, -1.0, 0.0, x0 + w, y0)
        180 -> Matriz(-1.0, 0.0, 0.0, -1.0, x0 + w, y0 + h)
        270 -> Matriz(0.0, -1.0, 1.0, 0.0, x0, y0 + h)
        else -> Matriz(1.0, 0.0, 0.0, 1.0, x0, y0)
    }

    /** Encaixa a página mostrada, centralizada e sem distorcer, no retângulo (x, y, larg, alt) de outra folha. */
    fun encaixar(x: Double, y: Double, larg: Double, alt: Double): Matriz {
        val s = minOf(larg / largura, alt / altura)
        return paraMostrada.depois(Matriz(s, 0.0, 0.0, s, x + (larg - largura * s) / 2, y + (alt - altura * s) / 2))
    }

    /**
     * Matriz de uma imagem (quadrado de 0 a 1) posta em cima da página. fx, fy: canto de cima à esquerda, em frações da
     * página mostrada com y para baixo (como na tela); fl: largura em fração da página; proporcao: altura ÷ largura da imagem.
     */
    fun imagem(fx: Double, fy: Double, fl: Double, proporcao: Double): Matriz {
        val l = fl * largura
        val a = l * proporcao
        return Matriz(l, 0.0, 0.0, a, fx * largura, altura - fy * altura - a).depois(paraPagina)
    }
}
