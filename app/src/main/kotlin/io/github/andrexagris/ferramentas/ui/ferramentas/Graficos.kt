package io.github.andrexagris.ferramentas.ui.ferramentas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.base.Serie
import io.github.andrexagris.ferramentas.base.localeBr
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdTema
import java.text.SimpleDateFormat
import java.util.Date
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/*
 * Gráficos do app. Todos têm eixo vertical com valores e unidade, eixo horizontal com a escala de tempo
 * (ou a grandeza da distribuição) e legenda quando há mais de uma linha. Visual do OdGraficoTempoReal
 * (cores de gráfico do tema), com eixos completos.
 */

/** Uma linha de gráfico: pontos (x, valor). No gráfico ao vivo x é o relógio desde o boot; no histórico, a data em ms. */
data class FtLinha(val rotulo: String, val cor: Color, val pontos: List<Pair<Long, Float>>, val grossa: Boolean = false)

/** A série ao vivo como linha de gráfico. */
@Composable
fun Serie.linha(rotulo: String, cor: Color = OdTema.cores.graficoResultante, grossa: Boolean = true) = FtLinha(rotulo, cor, instantaneo(), grossa)

/** Marcas "redondas" (1, 2, 2,5 ou 5 vezes uma potência de 10) para um eixo. */
object EscalaGrafico {
    fun passo(faixa: Double, alvo: Int = 5): Double {
        if (faixa <= 0 || faixa.isNaN()) return 1.0
        val bruto = faixa / alvo
        val p = 10.0.pow(floor(log10(bruto)))
        val f = bruto / p
        return p * when { f <= 1 -> 1.0; f <= 2 -> 2.0; f <= 2.5 -> 2.5; f <= 5 -> 5.0; else -> 10.0 }
    }

    /** Faixa ampliada até marcas redondas e as marcas dentro dela. */
    fun marcas(min: Double, max: Double, alvo: Int = 4, fixarMin: Boolean = false, fixarMax: Boolean = false): Triple<Double, Double, List<Double>> {
        var a = min; var b = max
        if (b - a < 1e-9) { a -= 1; b += 1 }
        val p = passo(b - a, alvo)
        val ini = if (fixarMin) a else floor(a / p) * p
        val fim = if (fixarMax) b else ceil(b / p) * p
        val lista = mutableListOf<Double>()
        var v = ceil(ini / p - 1e-9) * p
        while (v <= fim + p * 1e-6) { lista += if (abs(v) < p * 1e-6) 0.0 else v; v += p }
        return Triple(ini, fim, lista)
    }

    /** Casas decimais que as marcas de um passo precisam. */
    fun casas(passo: Double): Int = if (passo >= 1) 0 else ceil(-log10(passo) - 1e-9).toInt().coerceIn(0, 4)

    private val passosRelativos = longArrayOf(100, 200, 500, 1_000, 2_000, 5_000, 10_000, 15_000, 30_000, 60_000, 120_000, 300_000, 600_000, 900_000, 1_800_000, 3_600_000)

    /** Marcas de tempo relativo ("−30 s", "agora"): posição em ms antes do fim e o rótulo. */
    fun marcasRelativas(duracaoMs: Long): List<Pair<Long, String>> {
        val passo = passosRelativos.firstOrNull { duracaoMs / it <= 5 } ?: 3_600_000
        return (0..(duracaoMs / passo)).map { i ->
            val ms = i * passo
            ms to when {
                ms == 0L -> "agora"
                passo < 1_000 -> "−${num(ms / 1000.0, 1)} s"
                passo < 60_000 -> "−${ms / 1000} s"
                passo < 3_600_000 -> "−${num(ms / 60_000.0, if (ms % 60_000 == 0L) 0 else 1)} min"
                else -> "−${ms / 3_600_000} h"
            }
        }
    }

    private const val MIN = 60_000L
    private const val HORA = 3_600_000L
    private const val DIA = 24 * HORA
    private val passosAbsolutos = longArrayOf(MIN, 5 * MIN, 10 * MIN, 15 * MIN, 30 * MIN, HORA, 2 * HORA, 3 * HORA, 6 * HORA, 12 * HORA, DIA, 2 * DIA, 7 * DIA, 14 * DIA, 30 * DIA)

    /** Marcas de data e hora alinhadas ao relógio local (de hora em hora, à meia-noite...). */
    fun marcasAbsolutas(inicio: Long, fim: Long, fuso: TimeZone = TimeZone.getDefault()): Pair<List<Pair<Long, String>>, Boolean> {
        val passo = passosAbsolutos.firstOrNull { (fim - inicio) / it <= 5 } ?: (30 * DIA)
        val emDias = passo >= DIA
        val hora = SimpleDateFormat("HH:mm", localeBr).apply { timeZone = fuso }
        val dia = SimpleDateFormat("dd/MM", localeBr).apply { timeZone = fuso }
        val desloc = fuso.getOffset(inicio).toLong()
        var t = floor((inicio + desloc).toDouble() / passo).toLong() * passo - desloc
        if (t < inicio) t += passo
        val lista = mutableListOf<Pair<Long, String>>()
        while (t <= fim) {
            val meiaNoite = (t + fuso.getOffset(t)) % DIA == 0L
            lista += t to if (emDias || meiaNoite) dia.format(Date(t)) else hora.format(Date(t))
            t += passo
        }
        return lista to emDias
    }
}

/** Marca do eixo horizontal: posição de 0 a 1 e rótulo. */
internal class Marca(val fracao: Float, val texto: String)

/**
 * Núcleo comum: área de desenho com grade, valores do eixo vertical à esquerda, marcas do eixo horizontal
 * embaixo e o título de cada eixo (o vertical em cima, à esquerda; o horizontal embaixo, no centro).
 */
@Composable
internal fun GraficoBase(
    eixoY: String,
    eixoX: String,
    yMin: Double,
    yMax: Double,
    marcasY: List<Double>,
    casasY: Int,
    marcasX: List<Marca>,
    descricao: String,
    modifier: Modifier,
    altura: Dp,
    legenda: List<FtLinha> = emptyList(),
    aoTocar: ((fracaoX: Float) -> Unit)? = null,
    desenhar: DrawScope.(area: Rect, y: (Double) -> Float) -> Unit,
) {
    val c = OdTema.cores
    val t = OdTema.tipografia
    val medidor = rememberTextMeasurer()
    val estilo = t.uiPequeno.copy(fontFeatureSettings = "tnum", color = c.graficoRotulo)
    // Onde começa e termina a área das barras, para o toque não contar a faixa dos números do eixo.
    val faixaX = remember { FloatArray(2) }
    val tocarAtual by rememberUpdatedState(aoTocar)
    Column(modifier.fillMaxWidth().semantics { contentDescription = descricao }, verticalArrangement = Arrangement.spacedBy(OdEspacos.e1)) {
        Text(eixoY, style = t.uiPequeno.copy(fontWeight = FontWeight.SemiBold), color = c.texto2)
        Canvas(
            Modifier.fillMaxWidth().height(altura).then(
                if (aoTocar != null) Modifier.pointerInput(Unit) { detectTapGestures { p -> if (faixaX[1] > faixaX[0]) tocarAtual?.invoke(((p.x - faixaX[0]) / (faixaX[1] - faixaX[0])).coerceIn(0f, 1f)) } } else Modifier,
            ),
        ) {
            val rotulosY = marcasY.map { medidor.measure(num(it, casasY), estilo) }
            val esq = (rotulosY.maxOfOrNull { it.size.width } ?: 0) + 6.dp.toPx()
            val altTexto = medidor.measure("0", estilo).size.height.toFloat()
            val area = Rect(esq, altTexto / 2, size.width - 4.dp.toPx(), size.height - altTexto - 4.dp.toPx())
            faixaX[0] = area.left; faixaX[1] = area.right
            fun y(v: Double): Float = (area.bottom - (v - yMin) / (yMax - yMin) * area.height).toFloat()
            marcasY.forEachIndexed { i, v ->
                val yy = y(v)
                drawLine(if (v == 0.0) c.graficoEixo else c.graficoGrade, Offset(area.left, yy), Offset(area.right, yy), 1.dp.toPx())
                val m = rotulosY[i]
                drawText(m, topLeft = Offset(esq - 6.dp.toPx() - m.size.width, yy - m.size.height / 2f))
            }
            drawLine(c.graficoEixo, Offset(area.left, area.top), Offset(area.left, area.bottom), 1.dp.toPx())
            drawLine(c.graficoEixo, Offset(area.left, area.bottom), Offset(area.right, area.bottom), 1.dp.toPx())
            var ultimaDireita = Float.NEGATIVE_INFINITY
            marcasX.forEach { mk ->
                val x = area.left + mk.fracao * area.width
                drawLine(c.graficoEixo, Offset(x, area.bottom), Offset(x, area.bottom + 3.dp.toPx()), 1.dp.toPx())
                val m = medidor.measure(mk.texto, estilo)
                val x0 = (x - m.size.width / 2f).coerceIn(0f, size.width - m.size.width)
                if (x0 > ultimaDireita + 4.dp.toPx()) {
                    drawText(m, topLeft = Offset(x0, size.height - m.size.height))
                    ultimaDireita = x0 + m.size.width
                }
            }
            desenhar(area, ::y)
        }
        Text(eixoX, style = t.uiPequeno, color = c.texto2, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (legenda.size > 1) FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e4), verticalArrangement = Arrangement.spacedBy(OdEspacos.e1)) {
            legenda.forEach { l ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(14.dp, 3.dp).background(l.cor))
                    Text(l.rotulo, style = t.uiPequeno.copy(fontWeight = FontWeight.Medium), color = c.texto2)
                    l.pontos.lastOrNull()?.let { Text(num(it.second, casasY), style = t.uiPequeno.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"), color = c.texto) }
                }
            }
        }
    }
}

/** Faixa vertical: fixa quando informada, senão automática com folga até marcas redondas. */
private fun faixaY(linhas: List<FtLinha>, minimo: Float?, maximo: Float?, incluirZero: Boolean): Triple<Double, Double, List<Double>> {
    val valores = linhas.flatMap { l -> l.pontos.map { it.second } }.filter { !it.isNaN() && !it.isInfinite() }
    var a = minimo?.toDouble() ?: valores.minOrNull()?.toDouble() ?: 0.0
    var b = maximo?.toDouble() ?: valores.maxOrNull()?.toDouble() ?: 1.0
    if (incluirZero) { a = minOf(a, 0.0); b = maxOf(b, 0.0) }
    return EscalaGrafico.marcas(a, b, fixarMin = minimo != null, fixarMax = maximo != null)
}

private fun DrawScope.desenharLinhas(linhas: List<FtLinha>, area: Rect, y: (Double) -> Float, x0: Long, x1: Long, quebrarLacunas: Boolean) {
    val largura = (x1 - x0).coerceAtLeast(1).toFloat()
    linhas.forEach { l ->
        val pts = l.pontos.filter { !it.second.isNaN() && it.first in x0..x1 }
        if (pts.isEmpty()) return@forEach
        // Lacuna: um intervalo muito maior que o normal (aparelho desligado, registro pausado) não vira reta.
        val intervalos = pts.zipWithNext { a, b -> b.first - a.first }.sorted()
        val limiteLacuna = if (quebrarLacunas && intervalos.isNotEmpty()) intervalos[intervalos.size / 2] * 4 else Long.MAX_VALUE
        val caminho = Path()
        var anterior: Long? = null
        pts.forEach { (t, v) ->
            val xx = area.left + (t - x0) / largura * area.width
            val yy = y(v.toDouble()).coerceIn(area.top, area.bottom)
            if (anterior == null || t - anterior!! > limiteLacuna) caminho.moveTo(xx, yy) else caminho.lineTo(xx, yy)
            anterior = t
        }
        drawPath(caminho, l.cor, style = Stroke((if (l.grossa) 2.5f else 2f).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (pts.size <= 40) pts.forEach { (t, v) ->
            drawCircle(l.cor, 2.5.dp.toPx(), Offset(area.left + (t - x0) / largura * area.width, y(v.toDouble()).coerceIn(area.top, area.bottom)))
        }
    }
}

private fun resumo(linhas: List<FtLinha>, casas: Int): String = linhas.joinToString("; ") { l ->
    val v = l.pontos.map { it.second }.filter { !it.isNaN() }
    if (v.isEmpty()) "${l.rotulo}: sem dados" else "${l.rotulo}: agora ${num(v.last(), casas)}, mínimo ${num(v.min(), casas)}, máximo ${num(v.max(), casas)}"
}

/**
 * Gráfico ao vivo: a leitura mais nova fica à direita ("agora") e o eixo de tempo mostra quantos segundos
 * ou minutos atrás foi cada ponto, a partir do instante real de cada leitura (FtLinha de Serie.linha()).
 * eixoY: grandeza e unidade, ex.: "Corrente (mA)". minimo/maximo: null = escala automática.
 */
@Composable
fun FtGraficoAoVivo(
    linhas: List<FtLinha>,
    eixoY: String,
    modifier: Modifier = Modifier,
    minimo: Float? = null,
    maximo: Float? = null,
    incluirZero: Boolean = false,
    altura: Dp = 170.dp,
) {
    val fim = linhas.mapNotNull { it.pontos.lastOrNull()?.first }.maxOrNull() ?: 0L
    val ini = linhas.mapNotNull { it.pontos.firstOrNull()?.first }.minOrNull() ?: fim
    val duracao = (fim - ini).coerceAtLeast(1_000)
    val (yMin, yMax, marcasY) = faixaY(linhas, minimo, maximo, incluirZero)
    val casas = EscalaGrafico.casas(marcasY.zipWithNext { a, b -> b - a }.firstOrNull() ?: 1.0)
    val marcasX = EscalaGrafico.marcasRelativas(duracao).map { (ms, txt) -> Marca(1f - ms.toFloat() / duracao, txt) }
    val segundos = duracao / 1000
    val janela = if (segundos >= 120) "${num(segundos / 60.0, 0)} min" else "$segundos s"
    GraficoBase(
        eixoY, "Tempo (últimos $janela)", yMin, yMax, marcasY, casas, marcasX,
        "Gráfico de $eixoY nos últimos $janela. ${resumo(linhas, casas)}", modifier, altura, linhas,
    ) { area, y ->
        if (linhas.all { it.pontos.size < 2 }) return@GraficoBase
        desenharLinhas(linhas, area, y, fim - duracao, fim, quebrarLacunas = false)
    }
}

/**
 * Gráfico de histórico: x é a data em ms. O eixo horizontal marca horas (14:00, 15:00) ou dias (29/11),
 * conforme o período, e o título diz de quando a quando. Lacunas no registro não viram reta.
 * inicio/fim: período mostrado (padrão: o dos dados).
 */
@Composable
fun FtGraficoHistorico(
    linhas: List<FtLinha>,
    eixoY: String,
    modifier: Modifier = Modifier,
    minimo: Float? = null,
    maximo: Float? = null,
    inicio: Long? = null,
    fim: Long? = null,
    altura: Dp = 170.dp,
) {
    val c = OdTema.cores
    val todos = linhas.flatMap { it.pontos }
    if (todos.size < 2) {
        Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(OdEspacos.e1)) {
            Text(eixoY, style = OdTema.tipografia.uiPequeno.copy(fontWeight = FontWeight.SemiBold), color = c.texto2)
            Box(Modifier.fillMaxWidth().height(altura / 2), contentAlignment = Alignment.Center) {
                Text("Ainda sem dados suficientes para o gráfico.", style = OdTema.tipografia.uiPequeno, color = c.texto2)
            }
        }
        return
    }
    val x0 = inicio ?: todos.minOf { it.first }
    val x1 = (fim ?: todos.maxOf { it.first }).coerceAtLeast(x0 + 60_000)
    val (yMin, yMax, marcasY) = faixaY(linhas, minimo, maximo, false)
    val casas = EscalaGrafico.casas(marcasY.zipWithNext { a, b -> b - a }.firstOrNull() ?: 1.0)
    val (marcas, emDias) = EscalaGrafico.marcasAbsolutas(x0, x1)
    val marcasX = marcas.map { (t, txt) -> Marca((t - x0).toFloat() / (x1 - x0), txt) }
    val f = SimpleDateFormat("dd/MM HH:mm", localeBr)
    val periodo = "${f.format(Date(x0))} a ${f.format(Date(x1))}"
    GraficoBase(
        eixoY, (if (emDias) "Data" else "Hora") + " ($periodo)", yMin, yMax, marcasY, casas, marcasX,
        "Gráfico de $eixoY de $periodo. ${resumo(linhas, casas)}", modifier, altura, linhas,
    ) { area, y -> desenharLinhas(linhas, area, y, x0, x1, quebrarLacunas = true) }
}

/**
 * Gráfico de barras para distribuições (probabilidade de cada resultado). Tocar numa barra mostra o valor.
 * valores: (rótulo do eixo horizontal, valor). destaque: barras realçadas (ex.: as que entram no "pelo menos").
 */
@Composable
fun FtGraficoBarras(
    valores: List<Pair<String, Double>>,
    eixoX: String,
    eixoY: String,
    modifier: Modifier = Modifier,
    formatar: (Double) -> String = { num(it, 2) },
    destaque: (Int) -> Boolean = { false },
    altura: Dp = 200.dp,
) {
    val c = OdTema.cores
    val medidor = rememberTextMeasurer()
    var selecionada by remember(valores) { mutableStateOf<Int?>(null) }
    val maxV = valores.maxOfOrNull { it.second } ?: 1.0
    val (yMin, yMax, marcasY) = EscalaGrafico.marcas(0.0, maxV.coerceAtLeast(1e-9), fixarMin = true)
    val casas = EscalaGrafico.casas(marcasY.zipWithNext { a, b -> b - a }.firstOrNull() ?: 1.0)
    val n = valores.size.coerceAtLeast(1)
    val cada = ceil(n / 8.0).toInt().coerceAtLeast(1)
    val marcasX = valores.indices.filter { it % cada == 0 || it == n - 1 }.map { Marca((it + 0.5f) / n, valores[it].first) }
    val estiloValor = OdTema.tipografia.uiPequeno.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum", color = c.texto)
    val mais = valores.withIndex().maxByOrNull { it.value.second }
    GraficoBase(
        eixoY, eixoX + if (selecionada == null) " · toque numa barra para ver o valor" else "", yMin, yMax, marcasY, casas, marcasX,
        "Gráfico de barras de $eixoY por $eixoX com ${valores.size} valores." + (mais?.let { " O mais provável é ${it.value.first}, com ${formatar(it.value.second)}." } ?: ""),
        modifier, altura,
        aoTocar = { fr -> selecionada = (fr * n).toInt().coerceIn(0, n - 1) },
    ) { area, y ->
        val larg = area.width / n
        val folga = if (larg > 6.dp.toPx()) larg * 0.15f else 0f
        valores.forEachIndexed { i, (_, v) ->
            val topo = y(v)
            val cor = when { i == selecionada -> c.primaria.cor; destaque(i) -> c.secundaria.cor; else -> c.graficoResultante.copy(alpha = 0.55f) }
            drawRect(cor, Offset(area.left + i * larg + folga / 2, topo), Size(larg - folga, area.bottom - topo))
        }
        selecionada?.let { i -> desenharDica(medidor, estiloValor, c.superficieElevada, c.borda, "${valores[i].first}: ${formatar(valores[i].second)}", area, area.left + (i + 0.5f) * larg, y(valores[i].second)) }
    }
}

private fun DrawScope.desenharDica(medidor: TextMeasurer, estilo: TextStyle, fundo: Color, borda: Color, texto: String, area: Rect, x: Float, yTopo: Float) {
    val m = medidor.measure(texto, estilo)
    val pad = 4.dp.toPx()
    val w = m.size.width + pad * 2; val h = m.size.height + pad * 2
    val x0 = (x - w / 2).coerceIn(area.left, max(area.left, area.right - w))
    val y0 = (yTopo - h - pad).coerceAtLeast(area.top)
    drawRoundRect(fundo, Offset(x0, y0), Size(w, h), androidx.compose.ui.geometry.CornerRadius(pad))
    drawRoundRect(borda, Offset(x0, y0), Size(w, h), androidx.compose.ui.geometry.CornerRadius(pad), style = Stroke(1.dp.toPx()))
    drawText(m, topLeft = Offset(x0 + pad, y0 + pad))
}
