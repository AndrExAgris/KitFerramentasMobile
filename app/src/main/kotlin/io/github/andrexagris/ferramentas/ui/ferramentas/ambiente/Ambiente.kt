package io.github.andrexagris.ferramentas.ui.ferramentas.ambiente

import android.hardware.Sensor
import android.hardware.SensorManager
import android.util.Range
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import io.github.andrexagris.ferramentas.base.temPermissao
import io.github.andrexagris.ferramentas.ui.FtIcones
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.andrexagris.ferramentas.base.MinMax
import io.github.andrexagris.ferramentas.base.Serie
import io.github.andrexagris.ferramentas.base.VistaCamera
import io.github.andrexagris.ferramentas.base.Sons
import io.github.andrexagris.ferramentas.ui.ferramentas.FtAvisoVolume
import androidx.compose.runtime.rememberUpdatedState
import io.github.andrexagris.ferramentas.base.espectro
import io.github.andrexagris.ferramentas.base.exportarCsv
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.base.rememberSensor
import io.github.andrexagris.ferramentas.dados.Amostra
import io.github.andrexagris.ferramentas.dados.BancoDados
import io.github.andrexagris.ferramentas.dados.Series
import io.github.andrexagris.ferramentas.dados.rememberAjusteBool
import io.github.andrexagris.ferramentas.dados.rememberAjusteFloat
import io.github.andrexagris.ferramentas.servicos.ChavesPeriodicas
import io.github.andrexagris.ferramentas.servicos.TrabalhoPeriodico
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtDeslizante
import io.github.andrexagris.ferramentas.ui.ferramentas.FtGraficoHistorico
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.TelaDeFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.com
import io.github.andrexagris.ferramentas.ui.ferramentas.movimento.TelaTresEixos
import io.github.andrexagris.ferramentas.ui.ferramentas.numero
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdEscalaArco
import io.github.andrexagris.opendesign.OdEstadoRecurso
import io.github.andrexagris.opendesign.OdFaixa
import io.github.andrexagris.ferramentas.ui.ferramentas.FtGraficoAoVivo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLinha
import io.github.andrexagris.ferramentas.ui.ferramentas.linha
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdInstrumento
import io.github.andrexagris.opendesign.OdLeitura
import io.github.andrexagris.opendesign.OdLinhaAcao
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaInterruptor
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTamanhoLeitura
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoEstado
import io.github.andrexagris.opendesign.OdTipoFaixa
import io.github.andrexagris.opendesign.odFormatar
import io.github.andrexagris.opendesign.odSerieResultante
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.sqrt

fun telasAmbiente(): Map<String, TelaDeFerramenta> = mapOf(
    "ambiente.metais" com { DetectorMetais() },
    "ambiente.magnetometro" com { TelaTresEixos(Sensor.TYPE_MAGNETIC_FIELD, "Campo magnético", "µT", 100f, 1) },
    "ambiente.luximetro" com { Luximetro() },
    "ambiente.fotometro" com { Fotometro() },
    "ambiente.barometro" com { Barometro() },
    "ambiente.tendencia" com { TendenciaTempo() },
    "ambiente.termometro" com { SensorSimples(Sensor.TYPE_AMBIENT_TEMPERATURE, "Temperatura", "°C", -10f, 50f, 1) },
    "ambiente.higrometro" com { Higrometro() },
)

@Composable
private fun DetectorMetais() {
    val l by rememberSensor(Sensor.TYPE_MAGNETIC_FIELD, SensorManager.SENSOR_DELAY_GAME)
    var base by rememberAjusteFloat("ambiente.metais.base", 0f)
    var som by rememberSaveable { mutableStateOf(true) }
    val serie = remember { Serie(200) }
    val total = l?.let { sqrt(it[0] * it[0] + it[1] * it[1] + it[2] * it[2]) } ?: 0f
    LaunchedEffect(total) { if (base == 0f && total > 0) base = total; serie.add(total - base) }
    val dif = abs(total - base)
    // rememberUpdatedState: o laço do som lê a diferença atual. Antes ele guardava a da abertura da tela
    // (quase sempre 0), e por isso o bipe quase nunca tocava.
    val difAtual by rememberUpdatedState(dif)
    LaunchedEffect(som) {
        while (som) {
            val d = difAtual
            if (d > 8) { Sons.bipe(500.0 + d.coerceAtMost(100f) * 8, 60); delay((600 - d * 6).toLong().coerceIn(90, 600)) } else delay(100)
        }
    }
    FtColuna {
        OdInstrumento(if (dif > 25) "Metal muito perto" else if (dif > 8) "Metal detectado" else "Nada por perto", dif > 8, leitura = {
            OdLeitura(odFormatar(dif.toDouble(), 0), unidade = "µT de diferença", largura = 5, tamanho = OdTamanhoLeitura.Destaque)
        }) { OdEscalaArco(dif.coerceAtMost(100f), 0f, 100f, faixas = listOf(OdFaixa(8f, 100f, OdTipoFaixa.Ok))) }
        FtGraficoAoVivo(listOf(serie.linha("Diferença")), "Diferença do campo para a referência (µT)", minimo = -60f, maximo = 60f)
        FtInfos(null, listOf("Campo total" to "${num(total, 1)} µT", "Referência" to "${num(base, 1)} µT"))
        FtBotoes {
            OdBotao("Zerar aqui", { base = total }, Modifier.weight(1f))
            OdBotao(if (som) "Sem som" else "Com som", { som = !som }, Modifier.weight(1f))
        }
        FtAvisoVolume(som)
        FtNota("Zere longe de metais e passe o topo do celular (onde fica o magnetômetro) perto da parede. Só acha metais ferromagnéticos: ferro e aço, como pregos e canos.")
    }
}

// ---------------------------------------------------------------- Luz: sensor ou câmera

private enum class FonteLuz(val rotulo: String, val emUso: String) {
    Sensor("Sensor", "Sensor de luz (perto da câmera frontal)"),
    Traseira("Traseira", "Câmera traseira em uso"),
    Frontal("Frontal", "Câmera frontal em uso"),
}

/** Escolha entre o sensor de luz e as câmeras; a câmera só é escolhida depois da permissão. */
@Composable
private fun EscolhaFonteLuz(fonte: FonteLuz, aoMudar: (FonteLuz) -> Unit) {
    val c = LocalContext.current
    val toasts = io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts.current
    val comCamera = io.github.andrexagris.ferramentas.base.rememberComPermissao(io.github.andrexagris.ferramentas.catalogo.Permissao.Camera)
    OdSegmentado(FonteLuz.entries.map { it to it.rotulo }, fonte, { f ->
        if (f == FonteLuz.Sensor) aoMudar(f)
        else comCamera {
            if (c.temPermissao(io.github.andrexagris.ferramentas.catalogo.Permissao.Camera)) aoMudar(f)
            else toasts.mostrar("Sem acesso à câmera. Permita nas configurações do app.")
        }
    })
}

/** Últimos valores de exposição que a câmera escolheu sozinha (vêm de outra thread). */
private class Exposicao { @Volatile var tempoS = 0.0; @Volatile var iso = 0; @Volatile var abertura = 0.0 }

/**
 * Prévia da câmera com a câmera em uso escrita por cima. Mede como o fotômetro de uma câmera (luz refletida):
 * EV100 = log2(N²/t) − log2(ISO/100) + log2(brilho linear do centro / 18%).
 */
@androidx.annotation.OptIn(androidx.camera.camera2.interop.ExperimentalCamera2Interop::class)
@Composable
private fun VistaLuzCamera(fonte: FonteLuz, aoMedir: (Double) -> Unit) {
    val exp = remember { Exposicao() }
    val atual by rememberUpdatedState(aoMedir)
    val principal = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    val ajustes = remember {
        io.github.andrexagris.ferramentas.base.AjustesCamera2(aoResultado = { r ->
            r.get(android.hardware.camera2.CaptureResult.SENSOR_EXPOSURE_TIME)?.let { exp.tempoS = it / 1e9 }
            r.get(android.hardware.camera2.CaptureResult.SENSOR_SENSITIVITY)?.let { exp.iso = it }
            r.get(android.hardware.camera2.CaptureResult.LENS_APERTURE)?.let { exp.abertura = it.toDouble() }
        })
    }
    val cores = OdTema.cores
    Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(androidx.compose.foundation.shape.RoundedCornerShape(io.github.andrexagris.opendesign.OdRaios.painel))) {
        androidx.compose.runtime.key(fonte) {
            VistaCamera(Modifier.fillMaxSize(), traseira = fonte == FonteLuz.Traseira, ajustes = ajustes) { img ->
                val t = exp.tempoS; val iso = exp.iso
                if (t <= 0 || iso <= 0) return@VistaCamera
                val y = io.github.andrexagris.ferramentas.base.brilhoCentral(img, 0.5f).coerceIn(1.0, 254.0)
                val linear = (y / 255.0).pow(2.2)
                val n = if (exp.abertura > 0) exp.abertura else 2.0
                val ev = log2(n * n / t) - log2(iso / 100.0) + log2(linear / 0.18)
                principal.post { atual(ev) }
            }
        }
        androidx.compose.foundation.layout.Row(
            Modifier.align(Alignment.TopStart).padding(io.github.andrexagris.opendesign.OdEspacos.e2)
                .background(cores.superficie.copy(alpha = 0.9f), androidx.compose.foundation.shape.RoundedCornerShape(io.github.andrexagris.opendesign.OdRaios.total))
                .padding(horizontal = io.github.andrexagris.opendesign.OdEspacos.e3, vertical = io.github.andrexagris.opendesign.OdEspacos.e1),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(io.github.andrexagris.opendesign.OdEspacos.e2),
        ) {
            androidx.compose.material3.Icon(if (fonte == FonteLuz.Frontal) FtIcones.CameraSelfie else FtIcones.Camera, null, tint = cores.primaria.cor)
            androidx.compose.material3.Text(fonte.emUso, style = OdTema.tipografia.uiMedio, color = cores.texto)
        }
    }
}

/** Fonte de luz salva por ferramenta e a função para trocar. */
@Composable
private fun rememberFonteLuz(chave: String): Pair<FonteLuz, (FonteLuz) -> Unit> {
    var nome by io.github.andrexagris.ferramentas.dados.rememberAjusteTexto(chave, FonteLuz.Sensor.name)
    val fonte = FonteLuz.entries.firstOrNull { it.name == nome } ?: FonteLuz.Sensor
    return fonte to { f: FonteLuz -> nome = f.name }
}

@Composable
private fun Luximetro() {
    val c = LocalContext.current
    val l by rememberSensor(Sensor.TYPE_LIGHT)
    val (fonte, mudarFonte) = rememberFonteLuz("ambiente.luximetro.fonte")
    var evCamera by remember(fonte) { mutableStateOf<Double?>(null) }
    var fator by rememberAjusteFloat("ambiente.luximetro.fator", 1f)
    val mm = remember(fonte) { MinMax() }
    val serie = remember(fonte) { Serie(120) }
    val bruto = if (fonte == FonteLuz.Sensor) l?.get(0) else evCamera?.let { (2.5 * 2.0.pow(it)).toFloat() }
    val lux = (bruto ?: 0f) * fator
    LaunchedEffect(l, evCamera) { if (bruto != null) { mm.add(lux); serie.add(lux) } }
    val referencia = when { lux < 50 -> "Penumbra"; lux < 200 -> "Ambiente doméstico"; lux < 500 -> "Bom para ler"; lux < 1000 -> "Escritório bem iluminado"; lux < 10000 -> "Dia nublado ou sombra"; else -> "Sol direto" }
    FtColuna {
        EscolhaFonteLuz(fonte, mudarFonte)
        if (fonte != FonteLuz.Sensor) VistaLuzCamera(fonte) { ev -> evCamera = evCamera?.let { it * 0.8 + ev * 0.2 } ?: ev }
        FtPainel(titulo = if (fonte == FonteLuz.Sensor) referencia else "$referencia (estimativa)") {
            OdLeitura(if (bruto == null) "—" else odFormatar(lux.toDouble(), 0), unidade = "lux", tamanho = OdTamanhoLeitura.Destaque)
            androidx.compose.material3.Text(fonte.emUso, style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
        }
        FtGraficoAoVivo(listOf(serie.linha("Iluminância")), "Iluminância (lux)", minimo = 0f)
        FtInfos(null, listOf("Mínimo" to mm.min.value.takeIf { !it.isNaN() }?.let { "${num(it, 0)} lux" }, "Máximo" to mm.max.value.takeIf { !it.isNaN() }?.let { "${num(it, 0)} lux" }))
        FtDeslizante("Calibração", fator, { fator = it }, 0.5f..2f, "× ${num(fator, 2)}")
        FtBotoes {
            OdBotao("Zerar mín./máx.", { mm.zerar() }, Modifier.weight(1f))
            OdBotao("Exportar CSV", { exportarCsv(c, "lux", listOf("indice", "lux"), serie.pontos.mapIndexed { i, v -> listOf(i, v) }) }, Modifier.weight(1f))
        }
        FtNota(
            if (fonte == FonteLuz.Sensor) "O sensor fica perto da câmera frontal. Compare com um luxímetro de verdade e ajuste a calibração. Referências: 300 lux para trabalhar, 500 para ler."
            else "Pela câmera, o valor é uma estimativa a partir da luz que a cena reflete, supondo uma cena de tom médio: superfícies claras dão leituras altas, escuras dão baixas. O sensor de luz mede melhor a luz que chega ao lugar."
        )
    }
}

@Composable
private fun Fotometro() {
    val l by rememberSensor(Sensor.TYPE_LIGHT)
    val (fonte, mudarFonte) = rememberFonteLuz("ambiente.fotometro.fonte")
    var evCamera by remember(fonte) { mutableStateOf<Double?>(null) }
    var iso by rememberSaveable { mutableStateOf(100) }
    val lux = l?.get(0) ?: 0f
    val ev100: Double? = if (fonte == FonteLuz.Sensor) (if (lux > 0) log2(lux / 2.5) else 0.0) else evCamera
    val ev = ev100?.let { it + log2(iso / 100.0) }
    val velocidades = listOf(1.0 / 8000, 1.0 / 4000, 1.0 / 2000, 1.0 / 1000, 1.0 / 500, 1.0 / 250, 1.0 / 125, 1.0 / 60, 1.0 / 30, 1.0 / 15, 1.0 / 8, 1.0 / 4, 0.5, 1.0, 2.0, 4.0, 8.0, 15.0, 30.0)
    fun texto(t: Double) = if (t >= 1) "${t.toInt()} s" else "1/${(1 / t).toInt()}"
    FtColuna {
        EscolhaFonteLuz(fonte, mudarFonte)
        if (fonte != FonteLuz.Sensor) VistaLuzCamera(fonte) { e -> evCamera = evCamera?.let { it * 0.8 + e * 0.2 } ?: e }
        FtPainel(titulo = "Exposição") {
            OdLeitura(ev?.let { num(it, 1) } ?: "—", unidade = "EV (ISO $iso)", tamanho = OdTamanhoLeitura.Destaque)
            if (fonte == FonteLuz.Sensor) OdLeitura(odFormatar(lux.toDouble(), 0), unidade = "lux")
            androidx.compose.material3.Text(fonte.emUso, style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
        }
        OdSegmentado(listOf(100 to "100", 200 to "200", 400 to "400", 800 to "800", 1600 to "1600"), iso, { iso = it })
        if (ev != null) OdGrupoConfig("Abertura e velocidade") {
            listOf(1.4, 2.0, 2.8, 4.0, 5.6, 8.0, 11.0, 16.0).forEach { n ->
                val t = n * n / 2.0.pow(ev)
                val perto = velocidades.minBy { abs(ln(it) - ln(t)) }
                OdLinhaConfig("f/${num(n, 1)}") { androidx.compose.material3.Text(texto(perto), style = io.github.andrexagris.opendesign.OdTema.tipografia.ui.copy(fontFeatureSettings = "tnum")) }
            }
        }
        FtNota(
            if (fonte == FonteLuz.Sensor) "Mede a luz que chega ao celular (luz incidente): aponte o sensor, perto da câmera frontal, do assunto para a câmera."
            else "Mede a luz que o centro da cena reflete, como o fotômetro de uma câmera: aponte para o assunto. Cenas muito claras (neve, praia) pedem +1 a +2 EV; muito escuras, −1 a −2."
        )
    }
}

@Composable
private fun Barometro() {
    val p by rememberSensor(Sensor.TYPE_PRESSURE)
    val serie = remember { Serie(120) }
    var altitude by rememberSaveable { mutableStateOf("0") }
    LaunchedEffect(p) { p?.let { serie.add(it[0]) } }
    val hpa = p?.get(0)
    val nivelMar = hpa?.let { h -> altitude.numero()?.let { a -> h / (1 - a / 44330.0).pow(5.255) } }
    FtColuna {
        FtPainel(titulo = "Pressão") { OdLeitura(hpa?.let { odFormatar(it.toDouble(), 1) } ?: "—", unidade = "hPa", tamanho = OdTamanhoLeitura.Destaque) }
        FtGraficoAoVivo(listOf(serie.linha("Pressão")), "Pressão (hPa)")
        FtCampo(altitude, { altitude = it }, "Sua altitude", numerico = true, sufixo = "m")
        FtInfos(null, listOf("Ao nível do mar" to nivelMar?.let { "${num(it, 1)} hPa" }))
    }
}

@Composable
private fun TendenciaTempo() {
    val c = LocalContext.current
    var ativo by rememberAjusteBool(ChavesPeriodicas.HISTORICO_PRESSAO, false)
    val amostras by produceState(emptyList<Amostra>()) { BancoDados.de(c).amostras().observar(Series.PRESSAO, System.currentTimeMillis() - 48L * 3600 * 1000).collect { value = it } }
    val ultima = amostras.lastOrNull()
    val ha3h = amostras.lastOrNull { it.tempo <= System.currentTimeMillis() - 3 * 3600 * 1000 }
    val delta = if (ultima != null && ha3h != null) (ultima.v1 ?: Double.NaN) - (ha3h.v1 ?: Double.NaN) else null
    val previsao = when { delta == null -> "Precisa de 3 horas de histórico"; delta > 1.6 -> "Tempo melhorando"; delta < -1.6 -> "Tempo piorando: chance de chuva"; else -> "Tempo estável" }
    FtColuna {
        OdGrupoConfig(null) { OdLinhaInterruptor("Registrar a pressão", ativo, { ativo = it; TrabalhoPeriodico.agendar(c) }, "Uma leitura a cada 15 minutos") }
        FtPainel(titulo = previsao) { OdLeitura(delta?.let { odFormatar(it, 1, io.github.andrexagris.opendesign.OdSinal.Sempre) } ?: "—", unidade = "hPa em 3 h", tamanho = OdTamanhoLeitura.Destaque) }
        FtGraficoHistorico(listOf(FtLinha("Pressão", OdTema.cores.graficoResultante, amostras.mapNotNull { a -> a.v1?.let { a.tempo to it.toFloat() } }, true)), "Pressão (hPa)", inicio = System.currentTimeMillis() - 48L * 3600 * 1000, fim = System.currentTimeMillis())
        FtNota("Pressão caindo mais de 1,6 hPa em 3 horas costuma indicar frente fria ou chuva; subindo, tempo firme.")
    }
}

@Composable
private fun SensorSimples(tipo: Int, titulo: String, unidade: String, min: Float, max: Float, casas: Int) {
    val l by rememberSensor(tipo)
    val serie = remember { Serie(120) }
    LaunchedEffect(l) { l?.let { serie.add(it[0]) } }
    FtColuna {
        FtPainel(titulo = titulo) { OdLeitura(l?.let { odFormatar(it[0].toDouble(), casas) } ?: "—", unidade = unidade, tamanho = OdTamanhoLeitura.Destaque) }
        FtGraficoAoVivo(listOf(serie.linha(titulo)), "$titulo ($unidade)", minimo = min, maximo = max)
    }
}

@Composable
private fun Higrometro() {
    val u by rememberSensor(Sensor.TYPE_RELATIVE_HUMIDITY)
    val t by rememberSensor(Sensor.TYPE_AMBIENT_TEMPERATURE)
    var tempTexto by rememberSaveable { mutableStateOf("25") }
    val ur = u?.get(0)
    val temp = t?.get(0)?.toDouble() ?: tempTexto.numero()
    // Ponto de orvalho pela fórmula de Magnus.
    val orvalho = if (ur != null && temp != null && ur > 0) { val g = ln(ur / 100.0) + 17.62 * temp / (243.12 + temp); 243.12 * g / (17.62 - g) } else null
    FtColuna {
        FtPainel(titulo = "Umidade relativa") { OdLeitura(ur?.let { odFormatar(it.toDouble(), 0) } ?: "—", unidade = "%", tamanho = OdTamanhoLeitura.Destaque) }
        if (t == null) FtCampo(tempTexto, { tempTexto = it }, "Temperatura do ar", numerico = true, sufixo = "°C")
        FtInfos(null, listOf("Ponto de orvalho" to orvalho?.let { "${num(it, 1)} °C" }, "Conforto" to ur?.let { when { it < 30 -> "Seco"; it > 70 -> "Úmido"; else -> "Confortável" } }))
    }
}

