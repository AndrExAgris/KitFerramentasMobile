package io.github.andrexagris.ferramentas.logica

import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

data class Ponto(val x: Double, val y: Double)

/**
 * Scanner de documentos: acha a folha na foto e calcula o recorte com correção de perspectiva.
 * A folha é a maior região clara (a tela pede um fundo escuro); os cantos são os extremos dela.
 * A distorção em si é feita pela Matrix do Android (setPolyToPoly com os 4 cantos).
 */
object Documento {
    /** Fração mínima da imagem que a folha precisa ocupar para valer como detectada. */
    const val AREA_MINIMA = 0.10

    /** Ordena os 4 cantos: em cima à esquerda, em cima à direita, embaixo à direita, embaixo à esquerda (y para baixo). */
    fun ordenar(p: List<Ponto>): List<Ponto> {
        require(p.size == 4)
        val cx = p.sumOf { it.x } / 4; val cy = p.sumOf { it.y } / 4
        val porAngulo = p.sortedBy { atan2(it.y - cy, it.x - cx) }
        val i = porAngulo.indexOf(porAngulo.minBy { it.x + it.y })
        return List(4) { porAngulo[(i + it) % 4] }
    }

    /** Largura e altura da página corrigida: o maior de cada par de lados opostos. */
    fun tamanho(cantos: List<Ponto>): Pair<Int, Int> {
        val (a, b, c, d) = ordenar(cantos)
        fun dist(p: Ponto, q: Ponto) = hypot(p.x - q.x, p.y - q.y)
        return max(dist(a, b), dist(d, c)).roundToInt() to max(dist(a, d), dist(b, c)).roundToInt()
    }

    /** Área do quadrilátero (fórmula do laço), com os cantos em ordem. */
    fun area(cantos: List<Ponto>): Double {
        val p = ordenar(cantos)
        return kotlin.math.abs((0 until 4).sumOf { p[it].x * p[(it + 1) % 4].y - p[(it + 1) % 4].x * p[it].y }) / 2
    }

    /** Fração máxima: acima disto a "folha" é a imagem inteira (sem fundo à vista). */
    const val AREA_MAXIMA = 0.97

    /** Limiar de Otsu para luminâncias de 0 a 255; null quando a imagem tem um tom só. */
    fun otsu(lum: IntArray): Int? {
        val hist = IntArray(256); lum.forEach { hist[it.coerceIn(0, 255)]++ }
        val total = lum.size.toDouble()
        val somaTotal = (0..255).sumOf { it.toDouble() * hist[it] }
        var somaFundo = 0.0; var pesoFundo = 0.0; var melhor = 0.0; var limiar: Int? = null
        for (t in 0..255) {
            pesoFundo += hist[t]
            if (pesoFundo == 0.0) continue
            val pesoFrente = total - pesoFundo
            if (pesoFrente == 0.0) break
            somaFundo += t.toDouble() * hist[t]
            val mf = somaFundo / pesoFundo; val mt = (somaTotal - somaFundo) / pesoFrente
            val entre = pesoFundo * pesoFrente * (mf - mt) * (mf - mt)
            if (entre > melhor) { melhor = entre; limiar = t }
        }
        return limiar
    }

    /**
     * Acha a folha numa imagem em tons de cinza (lum[y * w + x], 0 a 255). Devolve os 4 cantos ordenados,
     * em pixels, ou null se não há uma região clara grande o bastante (sem contraste com o fundo).
     */
    fun detectar(lum: IntArray, w: Int, h: Int): List<Ponto>? {
        require(lum.size == w * h)
        val limiar = otsu(lum) ?: return null
        val rotulo = IntArray(w * h)
        val fila = IntArray(w * h)
        var maior = 0; var tamMaior = 0; var proximo = 1
        for (ini in 0 until w * h) {
            if (lum[ini] <= limiar || rotulo[ini] != 0) continue
            var cab = 0; var cauda = 0
            fila[cauda++] = ini; rotulo[ini] = proximo
            while (cab < cauda) {
                val i = fila[cab++]; val x = i % w; val y = i / w
                fun visitar(j: Int) { if (rotulo[j] == 0 && lum[j] > limiar) { rotulo[j] = proximo; fila[cauda++] = j } }
                if (x > 0) visitar(i - 1)
                if (x < w - 1) visitar(i + 1)
                if (y > 0) visitar(i - w)
                if (y < h - 1) visitar(i + w)
            }
            if (cauda > tamMaior) { tamMaior = cauda; maior = proximo }
            proximo++
        }
        if (tamMaior < AREA_MINIMA * w * h || tamMaior > AREA_MAXIMA * w * h) return null
        var se = 0; var id = 0; var sd = 0; var ie = 0
        var minSoma = Int.MAX_VALUE; var maxSoma = Int.MIN_VALUE; var maxDif = Int.MIN_VALUE; var minDif = Int.MAX_VALUE
        for (i in 0 until w * h) {
            if (rotulo[i] != maior) continue
            val x = i % w; val y = i / w
            if (x + y < minSoma) { minSoma = x + y; se = i }
            if (x + y > maxSoma) { maxSoma = x + y; id = i }
            if (x - y > maxDif) { maxDif = x - y; sd = i }
            if (x - y < minDif) { minDif = x - y; ie = i }
        }
        val cantos = listOf(se, sd, id, ie).map { Ponto((it % w).toDouble(), (it / w).toDouble()) }
        if (cantos.toSet().size < 4 || area(cantos) < AREA_MINIMA * w * h) return null
        return ordenar(cantos)
    }
}
