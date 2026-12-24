package io.github.andrexagris.ferramentas.logica

import kotlin.math.abs
import kotlin.math.roundToLong

/*
 * Contas de posição, sem Android.
 */

/** Abaixo disto o GPS parado já "anda" sozinho. */
const val VELOCIDADE_PARADO = 0.5f // m/s

/**
 * A posição mudou de verdade desde o último ponto contado, ou é só o GPS tremendo parado?
 * Quem chama só troca o "último ponto" quando isto for true: assim um passo curto não se perde, soma no próximo.
 */
fun deslocou(metros: Double, precisaoM: Float, velocidade: Float?): Boolean = when {
    precisaoM > 30 || metros < 2 -> false
    velocidade == null -> metros > precisaoM
    velocidade >= VELOCIDADE_PARADO -> true
    else -> metros > precisaoM * 2
}

/** Rumo de 0 a 359 para mostrar: 359,7 é 0, não 360. */
fun rumoInteiro(graus: Float): Int = Math.floorMod(Math.round(graus), 360)

fun pontoCardeal(graus: Float): String = listOf("N", "NE", "L", "SE", "S", "SO", "O", "NO")[Math.floorMod(Math.round(graus / 45f), 8)]

/** "23°32'51,2\" S" a partir de graus decimais. A conta em décimos de segundo evita sair 60,0". */
fun grausMinutos(v: Double, lat: Boolean): String {
    val d = (abs(v) * 36_000).roundToLong()
    val lado = if (lat) (if (v >= 0) "N" else "S") else (if (v >= 0) "L" else "O")
    return "%d°%02d'%02d,%d\" %s".format(d / 36_000, d / 600 % 60, d / 10 % 60, d % 10, lado)
}
