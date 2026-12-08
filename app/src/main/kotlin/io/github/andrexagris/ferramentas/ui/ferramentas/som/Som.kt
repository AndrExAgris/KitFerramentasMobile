package io.github.andrexagris.ferramentas.ui.ferramentas.som

import androidx.compose.material3.Text
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import io.github.andrexagris.ferramentas.ui.ferramentas.GraficoBase
import io.github.andrexagris.ferramentas.ui.ferramentas.Marca
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.base.SaidaAudio
import io.github.andrexagris.ferramentas.base.Serie
import io.github.andrexagris.ferramentas.base.TAXA_AUDIO
import io.github.andrexagris.ferramentas.base.dbfs
import io.github.andrexagris.ferramentas.base.dbfsPonderadoA
import io.github.andrexagris.ferramentas.base.espectro
import io.github.andrexagris.ferramentas.base.fluxoMicrofone
import io.github.andrexagris.ferramentas.base.formatarCronometro
import io.github.andrexagris.ferramentas.base.notaDe
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.base.picoEspectro
import io.github.andrexagris.ferramentas.base.rms
import io.github.andrexagris.ferramentas.base.yin
import io.github.andrexagris.ferramentas.dados.rememberAjusteFloat
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotaoMedir
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtDeslizante
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.TelaDeFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.com
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdEscalaArco
import io.github.andrexagris.opendesign.OdEscalaLinear
import io.github.andrexagris.opendesign.OdFaixa
import io.github.andrexagris.ferramentas.ui.ferramentas.FtGraficoAoVivo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLinha
import io.github.andrexagris.ferramentas.ui.ferramentas.linha
import io.github.andrexagris.opendesign.OdInstrumento
import io.github.andrexagris.opendesign.OdLeitura
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.ferramentas.dados.rememberAjusteBool
import io.github.andrexagris.ferramentas.base.exportarCsv
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdLinhaAcao
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaInterruptor
import androidx.compose.runtime.rememberUpdatedState
import kotlin.math.abs
import kotlin.math.log2
import io.github.andrexagris.opendesign.OdSinal
import io.github.andrexagris.opendesign.OdTamanhoLeitura
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import io.github.andrexagris.opendesign.OdTipoFaixa
import io.github.andrexagris.opendesign.odFormatar
import io.github.andrexagris.opendesign.odSerieResultante
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.take
import kotlin.math.PI
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

fun telasSom(): Map<String, TelaDeFerramenta> = mapOf(
    "som.decibelimetro" com { Decibelimetro() },
    "som.espectro" com { Espectro() },
    "som.cronometro-acustico" com { CronometroAcustico() },
    "som.afinador" com { Afinador() },
    "som.metronomo" com { Metronomo() },
    "som.bpm" com { DetectorBpm() },
    "som.tom" com { GeradorTom() },
    "som.ruido" com { GeradorRuido() },
    "som.alto-falantes" com { TesteAltoFalantes() },
    "som.sonar" com { Sonar() },
)

/** Offset que leva dBFS a dB SPL aproximado. Celulares típicos: cerca de 94 dB SPL = −30 dBFS. Ajustável. */
private const val OFFSET_PADRAO = 120f

@Composable
private fun Decibelimetro() {
    var offset by rememberAjusteFloat("som.decibelimetro.offset", OFFSET_PADRAO)
    var ponderacao by rememberSaveable { mutableStateOf("A") }
    var nivel by remember { mutableStateOf(0.0) }
    var max by remember { mutableStateOf(0.0) }
    var energia by remember { mutableStateOf(0.0) }
    var n by remember { mutableIntStateOf(0) }
    val serie = remember { Serie(150) }
    io.github.andrexagris.ferramentas.base.ManterTelaLigada()
    LaunchedEffect(ponderacao) {
        fluxoMicrofone(4096).collect { b ->
            val db = (if (ponderacao == "A") dbfsPonderadoA(espectro(b)) else dbfs(rms(b))) + offset
            nivel = nivel * 0.6 + db * 0.4
            if (nivel > max) max = nivel
            energia += 10.0.pow(db / 10); n++
            serie.add(nivel.toFloat())
        }
    }
    val leq = if (n > 0) 10 * log10(energia / n) else 0.0
    val estado = when { nivel < 40 -> "Silencioso"; nivel < 60 -> "Conversa"; nivel < 80 -> "Barulhento"; nivel < 90 -> "Muito barulhento"; else -> "Prejudicial com o tempo" }
    FtColuna {
        OdInstrumento(estado, nivel < 80, leitura = { OdLeitura(odFormatar(nivel, 0), unidade = "dB($ponderacao)", largura = 4, tamanho = OdTamanhoLeitura.Destaque) }) {
            OdEscalaArco(nivel.toFloat().coerceIn(20f, 120f), 20f, 120f, faixas = listOf(OdFaixa(20f, 80f, OdTipoFaixa.Ok), OdFaixa(80f, 90f, OdTipoFaixa.Atencao), OdFaixa(90f, 120f, OdTipoFaixa.Perigo)))
        }
        FtGraficoAoVivo(listOf(serie.linha("Nível")), "Nível sonoro, dB($ponderacao)", minimo = 20f, maximo = 120f)
        FtInfos(null, listOf("Máximo" to "${num(max, 0)} dB", "Média (Leq)" to "${num(leq, 0)} dB"))
        OdSegmentado(listOf("A" to "dB(A): como o ouvido", "Z" to "dB(Z): sem filtro"), ponderacao, { ponderacao = it })
        FtDeslizante("Calibração", offset, { offset = it }, 90f..150f, odFormatar((offset - OFFSET_PADRAO).toDouble(), 1, OdSinal.Sempre).trim() + " dB")
        OdBotao("Zerar máximo e média", { max = 0.0; energia = 0.0; n = 0 }, Modifier.fillMaxWidth())
        FtNota("Não é um instrumento certificado. Calibre comparando com um decibelímetro de verdade. Acima de 85 dB por horas seguidas, a audição corre risco.")
    }
}

/** Os maiores picos locais do espectro entre fMin e fMax, separados por pelo menos 1/6 de oitava. */
private fun picosPrincipais(esp: DoubleArray, tamanho: Int, fMin: Double, fMax: Double, quantos: Int = 5): List<Pair<Double, Double>> {
    val k0 = (fMin * tamanho / TAXA_AUDIO).toInt().coerceAtLeast(2)
    val k1 = (fMax * tamanho / TAXA_AUDIO).toInt().coerceAtMost(esp.size - 2)
    val candidatos = (k0..k1).filter { esp[it] > esp[it - 1] && esp[it] >= esp[it + 1] }.sortedByDescending { esp[it] }
    val escolhidos = mutableListOf<Pair<Double, Double>>()
    for (k in candidatos) {
        // Interpolação parabólica para a frequência ficar entre as raias da FFT.
        val a = esp[k - 1]; val b = esp[k]; val cc = esp[k + 1]
        val d = (a - cc) / (2 * (a - 2 * b + cc)).let { if (it == 0.0) 1.0 else it }
        val f = (k + d.coerceIn(-0.5, 0.5)) * TAXA_AUDIO / tamanho
        if (escolhidos.none { abs(log2(it.first / f)) < 1.0 / 6 }) escolhidos += f to 20 * log10(b.coerceAtLeast(1e-9))
        if (escolhidos.size == quantos) break
    }
    return escolhidos
}

@Composable
private fun Espectro() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val tamanho = 4096
    var esp by remember { mutableStateOf(DoubleArray(tamanho / 2)) }
    var maximos by remember { mutableStateOf<DoubleArray?>(null) }
    var pausado by remember { mutableStateOf(false) }
    var segurarMax by rememberAjusteBool("som.espectro.maximos", false)
    var suavizar by rememberAjusteBool("som.espectro.suavizar", true)
    var faixa by rememberSaveable { mutableIntStateOf(16000) }
    val fMin = if (faixa <= 1000) 20.0 else 30.0
    val fMax = faixa.toDouble()
    val largura = 256
    val altura = 160
    val bitmap = remember { Bitmap.createBitmap(largura, altura, Bitmap.Config.ARGB_8888) }
    var versao by remember { mutableIntStateOf(0) }
    val c = OdTema.cores
    val corFundo = c.superficie.toArgb()
    val corForte = c.secundaria.cor
    val corMax = c.graficoResultante
    val pausadoAgora by rememberUpdatedState(pausado)
    val estado by rememberUpdatedState(Triple(fMin, fMax, suavizar))
    val segurar by rememberUpdatedState(segurarMax)
    LaunchedEffect(faixa) { bitmap.eraseColor(corFundo); maximos = null; versao++ }
    LaunchedEffect(Unit) {
        bitmap.eraseColor(corFundo)
        fluxoMicrofone(tamanho).collect { b ->
            if (pausadoAgora) return@collect
            val (f0, f1, suave) = estado
            val novo = espectro(b)
            val anterior = esp
            val e = if (suave && anterior.size == novo.size) DoubleArray(novo.size) { anterior[it] * 0.6 + novo[it] * 0.4 } else novo
            esp = e
            if (segurar) maximos = maximos?.let { m -> DoubleArray(e.size) { maxOf(m[it], e[it]) } } ?: e.copyOf()
            // Espectrograma: rola para cima e desenha a linha nova embaixo (escala log de frequência).
            val px = IntArray(largura * altura)
            bitmap.getPixels(px, 0, largura, 0, 0, largura, altura)
            System.arraycopy(px, largura, px, 0, largura * (altura - 1))
            for (x in 0 until largura) {
                val f = f0 * (f1 / f0).pow(x / largura.toDouble())
                val k = (f * tamanho / TAXA_AUDIO).toInt().coerceIn(1, novo.size - 1)
                val v = ((20 * log10(novo[k].coerceAtLeast(1e-9)) + 100) / 80).coerceIn(0.0, 1.0).toFloat()
                px[(altura - 1) * largura + x] = androidx.compose.ui.graphics.lerp(androidx.compose.ui.graphics.Color(corFundo), corForte, v).toArgb()
            }
            bitmap.setPixels(px, 0, largura, 0, 0, largura, altura)
            versao++
        }
    }
    val picos = remember(esp, fMin, fMax) { picosPrincipais(esp, tamanho, fMin, fMax) }
    val pico = picos.firstOrNull()
    FtColuna {
        FtPainel(titulo = if (pausado) "Frequência mais forte (pausado)" else "Frequência mais forte") {
            OdLeitura(pico?.let { num(it.first, 0) } ?: "—", unidade = "Hz", tamanho = OdTamanhoLeitura.Destaque)
            OdLeitura(pico?.let { notaDe(it.first).let { n -> "${n.nome}${n.oitava}" } } ?: "—", unidade = "nota mais próxima")
        }
        OdSegmentado(listOf(16000 to "Até 16 kHz", 5000 to "Até 5 kHz", 1000 to "Até 1 kHz"), faixa, { faixa = it })
        val fracaoFreq = { f: Double -> (log10(f / fMin) / log10(fMax / fMin)).toFloat() }
        val marcasFreq = listOf(20.0 to "20", 50.0 to "50", 100.0 to "100", 200.0 to "200", 500.0 to "500", 1000.0 to "1k", 2000.0 to "2k", 5000.0 to "5k", 10000.0 to "10k")
            .filter { it.first in fMin..fMax }
        FtPainel {
            GraficoBase(
                eixoY = "Nível (dB em relação ao máximo do microfone)", eixoX = "Frequência (Hz, escala logarítmica; k = mil)",
                yMin = -100.0, yMax = -20.0, marcasY = listOf(-100.0, -80.0, -60.0, -40.0, -20.0), casasY = 0,
                marcasX = marcasFreq.map { (f, t) -> Marca(fracaoFreq(f), t) },
                descricao = "Espectro de ${num(fMin, 0)} Hz a ${num(fMax, 0)} Hz" + (pico?.let { " com pico em ${it.first.toInt()} Hz" } ?: ""), modifier = Modifier, altura = 180.dp,
            ) { area, y ->
                fun curva(dados: DoubleArray): Path {
                    val p = Path()
                    var x = 0f
                    while (x <= area.width) {
                        val f = fMin * (fMax / fMin).pow(x / area.width.toDouble())
                        val k = (f * tamanho / TAXA_AUDIO).toInt().coerceIn(1, dados.size - 1)
                        val yy = y((20 * log10(dados[k].coerceAtLeast(1e-9))).coerceIn(-100.0, -20.0))
                        if (x == 0f) p.moveTo(area.left + x, yy) else p.lineTo(area.left + x, yy)
                        x += 2f
                    }
                    return p
                }
                marcasFreq.forEach { (f, _) -> val xx = area.left + fracaoFreq(f) * area.width; drawLine(c.graficoGrade, Offset(xx, area.top), Offset(xx, area.bottom), 1f) }
                maximos?.let { drawPath(curva(it), corMax, style = Stroke(1.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(6f, 4f)))) }
                drawPath(curva(esp), corForte, style = Stroke(1.5.dp.toPx()))
                pico?.let { (f, _) -> val xx = area.left + fracaoFreq(f) * area.width; drawCircle(corForte, 4.dp.toPx(), Offset(xx, y((20 * log10(esp[(f * tamanho / TAXA_AUDIO).toInt().coerceIn(1, esp.size - 1)].coerceAtLeast(1e-9))).coerceIn(-100.0, -20.0)))) }
            }
            if (maximos != null) Text("Linha tracejada: o máximo de cada frequência desde que ligou.", style = OdTema.tipografia.uiPequeno, color = c.texto2)
        }
        FtBotoes {
            OdBotao(if (pausado) "Continuar" else "Pausar", { pausado = !pausado }, Modifier.weight(1f), tipo = OdTipoBotao.Primario)
            OdBotao("Exportar CSV", {
                exportarCsv(ctx, "espectro", listOf("frequencia_hz", "nivel_db") + (if (maximos != null) listOf("maximo_db") else emptyList()),
                    (1 until esp.size).map { k -> listOf(k * TAXA_AUDIO.toDouble() / tamanho, 20 * log10(esp[k].coerceAtLeast(1e-9))) + (maximos?.let { listOf(20 * log10(it[k].coerceAtLeast(1e-9))) } ?: emptyList()) })
            }, Modifier.weight(1f))
        }
        OdGrupoConfig(null) {
            OdLinhaInterruptor("Guardar os máximos", segurarMax, { segurarMax = it; if (!it) maximos = null }, "Desenha o pico de cada frequência ao longo do tempo")
            if (segurarMax) OdLinhaAcao("Zerar os máximos", { maximos = null })
            OdLinhaInterruptor("Suavizar", suavizar, { suavizar = it }, "Média entre leituras seguidas: a curva treme menos")
        }
        if (picos.isNotEmpty()) OdGrupoConfig("Picos mais fortes") {
            picos.forEachIndexed { i, (f, db) ->
                val n = notaDe(f)
                OdLinhaConfig("${i + 1}. ${num(f, 0)} Hz", descricao = "${n.nome}${n.oitava} (${if (n.cents >= 0) "+" else "−"}${num(abs(n.cents), 0)} cents) · ${num(db, 0)} dB")
            }
        }
        FtPainel(titulo = "Espectrograma") {
            Text("Cor mais forte = som mais alto. De cima (≈ 15 s atrás) para baixo (agora).", style = OdTema.tipografia.uiPequeno, color = c.texto2)
            versao.let { Image(bitmap.asImageBitmap(), "Espectrograma dos últimos 15 segundos", Modifier.fillMaxWidth().height(200.dp), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.None) }
            val medidor = rememberTextMeasurer()
            val estilo = OdTema.tipografia.uiPequeno.copy(color = c.graficoRotulo)
            Canvas(Modifier.fillMaxWidth().height(18.dp)) {
                marcasFreq.forEach { (f, t) ->
                    val m = medidor.measure(t, estilo)
                    drawText(m, topLeft = Offset((fracaoFreq(f) * size.width - m.size.width / 2).coerceIn(0f, size.width - m.size.width), 0f))
                }
            }
            Text("Frequência (Hz, escala logarítmica; k = mil)", style = OdTema.tipografia.uiPequeno, color = c.texto2, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
        FtNota("O microfone do celular corta abaixo de uns 50 Hz e acima de uns 15 kHz, e cada aparelho realça faixas diferentes: compare formas e picos, não os valores absolutos.")
    }
}

@Composable
private fun CronometroAcustico() {
    var limiar by rememberSaveable { mutableFloatStateOf(-20f) }
    var armado by remember { mutableStateOf(false) }
    var inicio by remember { mutableStateOf<Long?>(null) }
    var resultado by remember { mutableStateOf<Long?>(null) }
    var nivel by remember { mutableStateOf(-90.0) }
    LaunchedEffect(armado) {
        if (!armado) return@LaunchedEffect
        var amostras = 0L
        var ultimoPico = -1L
        fluxoMicrofone(512).collect { b ->
            val db = dbfs(rms(b)); nivel = db
            val t = amostras * 1000 / TAXA_AUDIO
            if (db > limiar && t - ultimoPico > 150) {
                ultimoPico = t
                val inicioAtual = inicio
                if (inicioAtual == null) inicio = t else { resultado = t - inicioAtual; armado = false }
            }
            amostras += b.size
        }
    }
    FtColuna {
        FtPainel(titulo = when { armado && inicio == null -> "Esperando o primeiro som"; armado -> "Esperando o segundo som"; else -> "Tempo entre os sons" }) {
            OdLeitura(resultado?.let { formatarCronometro(it).replace(",", ",") + "" } ?: "—", tamanho = OdTamanhoLeitura.Destaque)
            if (resultado != null) OdLeitura(num(resultado!!.toDouble(), 0), unidade = "ms")
        }
        OdEscalaLinear(nivel.toFloat().coerceIn(-60f, 0f), -60f, 0f, referencia = limiar)
        FtDeslizante("Sensibilidade (limiar)", limiar, { limiar = it }, -50f..-5f, "${limiar.toInt()} dBFS")
        FtBotaoMedir(armado, { armado = it; if (it) { inicio = null; resultado = null } }, iniciar = "Armar cronômetro", parar = "Cancelar")
        FtNota("O cronômetro começa no primeiro som forte (palma, apito) e para no segundo. Precisão de cerca de 12 ms.")
    }
}

@Composable
private fun Metronomo() {
    var bpm by rememberAjusteFloat("som.metronomo.bpm", 100f)
    var compasso by rememberSaveable { mutableIntStateOf(4) }
    var tocando by remember { mutableStateOf(false) }
    var batida by remember { mutableIntStateOf(0) }
    val estado = remember { object { @Volatile var bpm = 100f; @Volatile var compasso = 4; var amostra = 0L } }
    estado.bpm = bpm; estado.compasso = compasso
    val saida = remember {
        SaidaAudio { buf ->
            for (i in 0 until buf.size / 2) {
                val porBatida = (TAXA_AUDIO * 60 / estado.bpm).toLong()
                val pos = estado.amostra % porBatida
                val n = estado.amostra / porBatida
                val forte = n % estado.compasso == 0L
                val v = if (pos < 1500) (sin(2 * PI * (if (forte) 1600.0 else 1000.0) * pos / TAXA_AUDIO) * (1 - pos / 1500.0) * 0.8).toFloat() else 0f
                buf[i * 2] = v; buf[i * 2 + 1] = v
                estado.amostra++
            }
        }
    }
    LaunchedEffect(tocando) {
        if (tocando) { estado.amostra = 0; saida.iniciar(); while (true) { batida = ((estado.amostra / (TAXA_AUDIO * 60 / estado.bpm).toLong()) % estado.compasso).toInt(); delay(30) } } else saida.parar()
    }
    DisposableEffect(Unit) { onDispose { saida.parar() } }
    FtColuna {
        FtPainel { OdLeitura(bpm.toInt().toString(), unidade = "BPM", tamanho = OdTamanhoLeitura.Destaque); if (tocando) OdLeitura("${batida + 1} de $compasso", unidade = "tempo") }
        FtDeslizante("Andamento", bpm, { bpm = it.toInt().toFloat() }, 30f..240f, "${bpm.toInt()} BPM")
        FtBotoes {
            OdBotao("−1", { bpm = (bpm - 1).coerceAtLeast(30f) }, Modifier.weight(1f))
            OdBotao("+1", { bpm = (bpm + 1).coerceAtMost(240f) }, Modifier.weight(1f))
        }
        OdSegmentado(listOf(2 to "2/4", 3 to "3/4", 4 to "4/4", 6 to "6/8"), compasso, { compasso = it })
        FtBotaoMedir(tocando, { tocando = it }, iniciar = "Tocar", parar = "Parar")
    }
}

@Composable
private fun DetectorBpm() {
    var bpm by remember { mutableStateOf<Double?>(null) }
    var ouvindo by remember { mutableStateOf(false) }
    val energias = remember { mutableStateListOf<Float>() }
    LaunchedEffect(ouvindo) {
        if (!ouvindo) return@LaunchedEffect
        energias.clear()
        val bloco = 1024
        val porSeg = TAXA_AUDIO / bloco.toDouble()
        var anterior = 0.0
        fluxoMicrofone(bloco).collect { b ->
            val e = rms(b)
            energias += (e - anterior).coerceAtLeast(0.0).toFloat() // fluxo de energia (ataques)
            anterior = e
            if (energias.size > (porSeg * 10).toInt()) energias.removeAt(0)
            if (energias.size > porSeg * 5) {
                // Autocorrelação do envelope de ataques entre 60 e 200 BPM.
                val x = energias.toFloatArray(); val m = x.average().toFloat()
                var melhor = 0; var melhorV = 0.0
                for (lag in (porSeg * 60 / 200).toInt()..(porSeg * 60 / 60).toInt()) {
                    var s = 0.0
                    for (i in lag until x.size) s += (x[i] - m) * (x[i - lag] - m)
                    if (s > melhorV) { melhorV = s; melhor = lag }
                }
                if (melhor > 0) bpm = 60 * porSeg / melhor
            }
        }
    }
    FtColuna {
        FtPainel(titulo = "Andamento") { OdLeitura(bpm?.let { num(it, 0) } ?: "—", unidade = "BPM", tamanho = OdTamanhoLeitura.Destaque) }
        FtBotaoMedir(ouvindo, { ouvindo = it; if (it) bpm = null }, iniciar = "Ouvir música")
        FtNota("Deixe o celular perto do som por uns 10 segundos. Funciona melhor com batida marcada; às vezes acha a metade ou o dobro do andamento.")
    }
}

@Composable
private fun GeradorTom() {
    var freq by rememberSaveable { mutableFloatStateOf(440f) }
    var onda by rememberSaveable { mutableStateOf("seno") }
    var varrer by rememberSaveable { mutableStateOf(false) }
    var volume by rememberSaveable { mutableFloatStateOf(0.5f) }
    var tocando by remember { mutableStateOf(false) }
    val e = remember { object { @Volatile var f = 440.0; @Volatile var onda = "seno"; @Volatile var vol = 0.5f; @Volatile var varrer = false; var fase = 0.0; var t = 0L } }
    e.f = freq.toDouble(); e.onda = onda; e.vol = volume; e.varrer = varrer
    val saida = remember {
        SaidaAudio { buf ->
            for (i in 0 until buf.size / 2) {
                val f = if (e.varrer) 20.0 * (20000.0 / 20).pow((e.t % (TAXA_AUDIO * 10L)) / (TAXA_AUDIO * 10.0)) else e.f
                e.fase = (e.fase + f / TAXA_AUDIO) % 1.0
                val v = when (e.onda) { "quadrada" -> if (e.fase < 0.5) 1.0 else -1.0; "triangular" -> 4 * kotlin.math.abs(e.fase - 0.5) - 1; "dente" -> 2 * e.fase - 1; else -> sin(2 * PI * e.fase) }
                val s = (v * e.vol * 0.8).toFloat()
                buf[i * 2] = s; buf[i * 2 + 1] = s; e.t++
            }
        }
    }
    LaunchedEffect(tocando) { if (tocando) { e.t = 0; saida.iniciar() } else saida.parar() }
    DisposableEffect(Unit) { onDispose { saida.parar() } }
    FtColuna {
        FtPainel { OdLeitura(if (varrer) "20 Hz → 20 kHz" else num(freq.toDouble(), 0), unidade = if (varrer) "em 10 s" else "Hz", tamanho = OdTamanhoLeitura.Destaque) }
        // Escala logarítmica no deslizante: de 20 Hz a 20 kHz.
        val pos = (log10(freq / 20.0) / 3).toFloat()
        FtDeslizante("Frequência", pos, { freq = (20 * 10.0.pow(it * 3.0)).toFloat() }, 0f..1f, "${num(freq.toDouble(), 0)} Hz")
        OdSegmentado(listOf("seno" to "Seno", "quadrada" to "Quadrada", "triangular" to "Triang.", "dente" to "Serra"), onda, { onda = it })
        OdSegmentado(listOf(false to "Tom fixo", true to "Varredura"), varrer, { varrer = it })
        FtDeslizante("Volume", volume, { volume = it }, 0f..1f, "${(volume * 100).toInt()}%")
        FtBotaoMedir(tocando, { tocando = it }, iniciar = "Tocar", parar = "Parar")
        FtNota("Comece com volume baixo: tons agudos e ondas quadradas podem incomodar e forçar o alto-falante.")
    }
}

@Composable
private fun GeradorRuido() {
    var tipo by rememberSaveable { mutableStateOf("branco") }
    var volume by rememberSaveable { mutableFloatStateOf(0.4f) }
    var tocando by remember { mutableStateOf(false) }
    val e = remember { object { @Volatile var tipo = "branco"; @Volatile var vol = 0.4f; val b = DoubleArray(7); var marrom = 0.0 } }
    e.tipo = tipo; e.vol = volume
    val saida = remember {
        SaidaAudio { buf ->
            for (i in 0 until buf.size / 2) {
                val w = Random.nextDouble(-1.0, 1.0)
                val v = when (e.tipo) {
                    "rosa" -> { // filtro de Paul Kellet
                        e.b[0] = 0.99886 * e.b[0] + w * 0.0555179; e.b[1] = 0.99332 * e.b[1] + w * 0.0750759; e.b[2] = 0.96900 * e.b[2] + w * 0.1538520
                        e.b[3] = 0.86650 * e.b[3] + w * 0.3104856; e.b[4] = 0.55000 * e.b[4] + w * 0.5329522; e.b[5] = -0.7616 * e.b[5] - w * 0.0168980
                        val p = (e.b[0] + e.b[1] + e.b[2] + e.b[3] + e.b[4] + e.b[5] + e.b[6] + w * 0.5362) * 0.11; e.b[6] = w * 0.115926; p
                    }
                    "marrom" -> { e.marrom = (e.marrom + 0.02 * w) / 1.02; e.marrom * 3.5 }
                    else -> w
                }
                val s = (v * e.vol).toFloat().coerceIn(-1f, 1f)
                buf[i * 2] = s; buf[i * 2 + 1] = s
            }
        }
    }
    LaunchedEffect(tocando) { if (tocando) saida.iniciar() else saida.parar() }
    DisposableEffect(Unit) { onDispose { saida.parar() } }
    FtColuna {
        OdSegmentado(listOf("branco" to "Branco", "rosa" to "Rosa", "marrom" to "Marrom"), tipo, { tipo = it })
        FtDeslizante("Volume", volume, { volume = it }, 0f..1f, "${(volume * 100).toInt()}%")
        FtBotaoMedir(tocando, { tocando = it }, iniciar = "Tocar", parar = "Parar")
        FtNota("Branco: chiado igual em todas as frequências. Rosa: mais grave, bom para dormir e testar caixas de som. Marrom: grave e suave, como cachoeira.")
    }
}

@Composable
private fun TesteAltoFalantes() {
    var lado by remember { mutableStateOf<String?>(null) }
    val e = remember { object { @Volatile var lado = ""; var fase = 0.0; var t = 0L } }
    e.lado = lado ?: ""
    val saida = remember {
        SaidaAudio { buf ->
            for (i in 0 until buf.size / 2) {
                val f = if (e.lado == "graves") 60.0 + 100 * ((e.t / TAXA_AUDIO.toDouble()) % 2) else 440.0
                e.fase = (e.fase + f / TAXA_AUDIO) % 1.0
                val pulso = if (e.lado == "graves") 1.0 else if ((e.t / (TAXA_AUDIO / 4)) % 2 == 0L) 1.0 else 0.0
                val v = (sin(2 * PI * e.fase) * 0.6 * pulso).toFloat()
                buf[i * 2] = if (e.lado == "esquerdo" || e.lado == "ambos" || e.lado == "graves") v else 0f
                buf[i * 2 + 1] = if (e.lado == "direito" || e.lado == "ambos" || e.lado == "graves") v else 0f
                e.t++
            }
        }
    }
    LaunchedEffect(lado) { if (lado != null) saida.iniciar() else saida.parar() }
    DisposableEffect(Unit) { onDispose { saida.parar() } }
    FtColuna {
        listOf("esquerdo" to "Tocar só no esquerdo", "direito" to "Tocar só no direito", "ambos" to "Tocar nos dois", "graves" to "Teste de graves (60 a 160 Hz)").forEach { (id, texto) ->
            OdBotao(if (lado == id) "Parar" else texto, { lado = if (lado == id) null else id }, Modifier.fillMaxWidth(), tipo = if (lado == id) OdTipoBotao.Primario else OdTipoBotao.Secundario)
        }
        FtNota("Com o celular deitado, o \"esquerdo\" é o lado de baixo (alto-falante principal) e o \"direito\" o de cima (auricular). O Galaxy A24 tem um alto-falante só (mono): os dois lados soam iguais. Também serve para testar fones.")
    }
}

@Composable
private fun Sonar() {
    var distancia by remember { mutableStateOf<Double?>(null) }
    var medindo by remember { mutableStateOf(false) }
    LaunchedEffect(medindo) {
        if (!medindo) return@LaunchedEffect
        // Pulso curto de 8 kHz a 12 kHz (chirp). Grava, correlaciona e procura o segundo pico (eco) depois do direto.
        val n = 256
        val chirp = FloatArray(n) { i -> val t = i / TAXA_AUDIO.toDouble(); (sin(2 * PI * (8000 * t + 0.5 * (4000 / (n / TAXA_AUDIO.toDouble())) * t * t)) * sin(PI * i / n)).toFloat() }
        while (medindo) {
            val gravacao = mutableListOf<Float>()
            val emissor = Thread {
                val tr = android.media.AudioTrack.Builder().setAudioFormat(android.media.AudioFormat.Builder().setSampleRate(TAXA_AUDIO).setEncoding(android.media.AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(n * 4 * 4).setTransferMode(android.media.AudioTrack.MODE_STATIC).build()
                tr.write(chirp + FloatArray(n * 3), 0, n * 4, android.media.AudioTrack.WRITE_BLOCKING); Thread.sleep(150); tr.play(); Thread.sleep(300); tr.release()
            }
            emissor.start()
            fluxoMicrofone(2048).take(12).collect { b -> gravacao.addAll(b.toList()) }
            val g = gravacao.toFloatArray()
            val corr = DoubleArray(g.size - n) { k -> var s = 0.0; for (i in 0 until n step 2) s += g[k + i] * chirp[i]; kotlin.math.abs(s) }
            val direto = corr.indices.maxBy { corr[it] }
            val minAtraso = (TAXA_AUDIO * 2 * 0.3 / 343).toInt() // ignora ecos a menos de 30 cm
            val janela = (direto + minAtraso).coerceAtMost(corr.size - 1) until (direto + TAXA_AUDIO * 2 * 5 / 343).coerceAtMost(corr.size)
            val eco = janela.maxByOrNull { corr[it] }
            distancia = if (eco != null && corr[eco] > corr[direto] * 0.15) (eco - direto) / TAXA_AUDIO.toDouble() * 343 / 2 else null
            delay(500)
        }
    }
    FtColuna {
        FtPainel(titulo = "Distância do eco") { OdLeitura(distancia?.let { num(it, 2) } ?: "—", unidade = "m", tamanho = OdTamanhoLeitura.Destaque) }
        FtBotaoMedir(medindo, { medindo = it }, iniciar = "Medir por eco")
        FtNota("Experimental. Aponte a parte de baixo do celular para uma parede lisa a 0,5 a 4 metros, em silêncio. Com volume alto funciona melhor.")
    }
}
