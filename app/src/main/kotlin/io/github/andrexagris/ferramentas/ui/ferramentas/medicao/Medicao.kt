package io.github.andrexagris.ferramentas.ui.ferramentas.medicao

import io.github.andrexagris.ferramentas.ui.ferramentas.FtLeitura
import androidx.compose.material3.Text
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import android.annotation.SuppressLint
import android.graphics.ImageFormat
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.andrexagris.ferramentas.base.VistaCamera
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.base.rememberSensor
import io.github.andrexagris.ferramentas.dados.rememberAjusteFloat
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtDeslizante
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.TelaDeFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.com
import io.github.andrexagris.ferramentas.ui.ferramentas.numero
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdEstadoRecurso
import io.github.andrexagris.opendesign.OdNivelBolha
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTamanhoLeitura
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import io.github.andrexagris.opendesign.OdTipoEstado
import io.github.andrexagris.opendesign.odFormatar
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sqrt
import kotlin.math.tan

fun telasMedicao(): Map<String, TelaDeFerramenta> = mapOf(
    "medicao.regua" com { Regua() },
    "medicao.paquimetro" com { Paquimetro() },
    "medicao.transferidor" com { Transferidor() },
    "medicao.nivel" com { Nivel() },
    "medicao.inclinometro" com { InclinometroCamera() },
    "medicao.altura" com { AlturaTrigonometria() },
    "medicao.trena-profundidade" com { TrenaProfundidade() },
)

private const val CHAVE_CALIBRACAO = "medicao.regua.fator"

/** Arrasto que já vale no primeiro toque (o detectDragGestures espera o dedo andar). primeiro = true no toque inicial. */
private fun Modifier.arrastar(aoMover: (Offset, primeiro: Boolean) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val d = awaitFirstDown()
        d.consume(); aoMover(d.position, true)
        drag(d.id) { aoMover(it.position, false); it.consume() }
    }
}

/** Pixels por milímetro reais, com a calibração feita na régua (cartão de 85,6 mm). */
@Composable
fun rememberPxPorMm(): Float {
    val fator by rememberAjusteFloat(CHAVE_CALIBRACAO, 1f)
    val dm = LocalContext.current.resources.displayMetrics
    return dm.ydpi / 25.4f * fator
}

@Composable
private fun Regua() {
    var calibrando by rememberSaveable { mutableStateOf(false) }
    var fator by rememberAjusteFloat(CHAVE_CALIBRACAO, 1f)
    var polegadas by rememberSaveable { mutableStateOf(false) }
    val pxMm = rememberPxPorMm()
    val c = OdTema.cores
    val medidor = rememberTextMeasurer()
    val estilo = OdTema.tipografia.uiPequeno.copy(fontSize = 11.sp, color = c.escalaMarca)
    var cursor by remember { mutableFloatStateOf(300f) }
    if (calibrando) {
        val densidade = LocalDensity.current
        FtColuna {
            FtNota("Encoste um cartão de banco ou documento (85,6 mm) no retângulo e ajuste até a largura bater.")
            Box(Modifier.width(with(densidade) { (85.6f * pxMm).toDp() }).height(with(densidade) { (53.98f * pxMm).toDp() })
                .background(c.primaria.fundo, RoundedCornerShape(OdRaios.painel)))
            FtDeslizante("Ajuste", fator, { fator = it }, 0.85f..1.15f, "${num((fator - 1) * 100, 1)}%")
            OdBotao("Concluir calibração", { calibrando = false }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
        }
        return
    }
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize().arrastar { p, _ -> cursor = p.y.coerceAtLeast(0f) }
            .semantics { contentDescription = "Régua. Cursor em ${num(cursor / pxMm, 1)} milímetros" }) {
            val passo = if (polegadas) pxMm * 25.4f / 16 else pxMm
            var i = 0
            while (i * passo < size.height) {
                val y = i * passo
                val (comp, rotulo) = if (polegadas) when { i % 16 == 0 -> 34.dp.toPx() to (i / 16).toString(); i % 8 == 0 -> 24.dp.toPx() to null; i % 4 == 0 -> 16.dp.toPx() to null; else -> 9.dp.toPx() to null }
                else when { i % 10 == 0 -> 34.dp.toPx() to (i / 10).toString(); i % 5 == 0 -> 22.dp.toPx() to null; else -> 12.dp.toPx() to null }
                drawLine(if (rotulo != null) c.escalaMarca else c.escalaMarcaMenor, Offset(0f, y), Offset(comp, y), (if (rotulo != null) 1.5f else 1f).dp.toPx())
                if (rotulo != null && i > 0) { val t = medidor.measure(rotulo, estilo); drawText(t, topLeft = Offset(comp + 4.dp.toPx(), y - t.size.height / 2)) }
                i++
            }
            drawLine(c.escalaReferencia, Offset(0f, cursor), Offset(size.width, cursor), 2.dp.toPx())
        }
        Column(Modifier.align(Alignment.CenterEnd).padding(OdEspacos.e4), horizontalAlignment = Alignment.End) {
            FtLeitura(if (polegadas) num(cursor / pxMm / 25.4, 2) else num(cursor / pxMm / 10, 1), unidade = if (polegadas) "pol" else "cm", tamanho = OdTamanhoLeitura.Destaque)
            OdSegmentado(listOf(false to "cm", true to "pol"), polegadas, { polegadas = it }, Modifier.width(140.dp))
            OdBotao("Calibrar", { calibrando = true }, Modifier.padding(top = OdEspacos.e2))
        }
    }
}

@Composable
private fun Paquimetro() {
    val pxMm = rememberPxPorMm()
    var a by remember { mutableFloatStateOf(200f) }
    var b by remember { mutableFloatStateOf(500f) }
    var movendoA by remember { mutableStateOf(true) }
    val c = OdTema.cores
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize().arrastar { p, primeiro ->
            // A linha é escolhida no toque: sem isso, ao cruzar a outra, o dedo trocava de linha.
            if (primeiro) movendoA = abs(p.y - a) < abs(p.y - b)
            if (movendoA) a = p.y else b = p.y
        }.semantics { contentDescription = "Paquímetro: ${num(abs(b - a) / pxMm, 1)} milímetros" }) {
            drawRect(c.primaria.fundo, Offset(0f, minOf(a, b)), Size(size.width, abs(b - a)))
            listOf(a, b).forEach { y -> drawLine(c.escalaReferencia, Offset(0f, y), Offset(size.width, y), 2.dp.toPx()) }
        }
        Column(Modifier.align(Alignment.Center).background(c.superficie, RoundedCornerShape(OdRaios.painel)).padding(OdEspacos.e4), horizontalAlignment = Alignment.CenterHorizontally) {
            FtLeitura(num(abs(b - a) / pxMm, 1), unidade = "mm", tamanho = OdTamanhoLeitura.Destaque)
            FtLeitura(num(abs(b - a) / pxMm / 25.4, 3), unidade = "pol")
        }
        FtNota("Coloque o objeto sobre a tela e arraste as duas linhas até as bordas dele. Calibre na Régua para mais precisão.", Modifier.align(Alignment.BottomCenter).padding(OdEspacos.e4))
    }
}

@Composable
private fun Transferidor() {
    var angulo by rememberSaveable { mutableFloatStateOf(45f) }
    var meio by remember { mutableFloatStateOf(0f) }
    val c = OdTema.cores
    val medidor = rememberTextMeasurer()
    val estilo = OdTema.tipografia.uiPequeno.copy(fontSize = 10.sp, color = c.escalaMarca)
    Column(Modifier.fillMaxSize()) {
    Box(Modifier.weight(1f).fillMaxWidth()) {
        Canvas(Modifier.fillMaxSize().onSizeChanged { meio = it.height / 2f }.arrastar { p, _ ->
            angulo = Math.toDegrees(atan2(-(p.y - meio).toDouble(), p.x.toDouble())).toFloat().coerceIn(-90f, 90f) + 90f
        }.semantics { contentDescription = "Transferidor: ${angulo.toInt()} graus" }) {
            val centro = Offset(0f, size.height / 2)
            val raio = minOf(size.width * 0.95f, size.height / 2 * 0.95f)
            drawArc(c.escalaTrilho, -90f, 180f, false, Offset(-raio, centro.y - raio), Size(raio * 2, raio * 2), style = Stroke(1.dp.toPx()))
            for (g in 0..180) {
                val a = Math.toRadians(g - 90.0)
                val comp = when { g % 10 == 0 -> 22.dp.toPx(); g % 5 == 0 -> 14.dp.toPx(); else -> 7.dp.toPx() }
                val p1 = Offset(centro.x + raio * kotlin.math.cos(a).toFloat(), centro.y - raio * kotlin.math.sin(a).toFloat())
                val p2 = Offset(centro.x + (raio - comp) * kotlin.math.cos(a).toFloat(), centro.y - (raio - comp) * kotlin.math.sin(a).toFloat())
                drawLine(if (g % 10 == 0) c.escalaMarca else c.escalaMarcaMenor, p1, p2, 1.dp.toPx())
                if (g % 30 == 0) {
                    val t = medidor.measure(g.toString(), estilo)
                    val p3 = Offset(centro.x + (raio - 36.dp.toPx()) * kotlin.math.cos(a).toFloat(), centro.y - (raio - 36.dp.toPx()) * kotlin.math.sin(a).toFloat())
                    drawText(t, topLeft = Offset((p3.x - t.size.width / 2).coerceAtLeast(6.dp.toPx()), p3.y - t.size.height / 2))
                }
            }
            val a = Math.toRadians(angulo - 90.0)
            drawLine(c.escalaReferencia, centro, Offset(centro.x + raio * kotlin.math.cos(a).toFloat(), centro.y - raio * kotlin.math.sin(a).toFloat()), 2.dp.toPx())
            drawLine(c.escalaPonteiro, Offset(0f, centro.y - raio), Offset(0f, centro.y + raio), 2.dp.toPx())
        }
        // No alto, fora do arco: no meio da borda direita a leitura cobria a marca de 90°.
        Column(Modifier.align(Alignment.TopEnd).padding(OdEspacos.e4), horizontalAlignment = Alignment.End) {
            FtLeitura(num(angulo, 0), unidade = "°", tamanho = OdTamanhoLeitura.Destaque)
            Text("Suplementar: ${num(180 - Math.round(angulo).toFloat(), 0)}°", style = OdTema.tipografia.uiPequeno, color = c.texto2)
        }
    }
    FtNota("Encoste o vértice do ângulo no meio da borda esquerda e arraste a linha até o outro lado.", Modifier.padding(horizontal = OdEspacos.e4, vertical = OdEspacos.e3))
    }
}

@Composable
private fun Nivel() {
    val g by rememberSensor(Sensor.TYPE_GRAVITY, SensorManager.SENSOR_DELAY_GAME)
    val acc by rememberSensor(Sensor.TYPE_ACCELEROMETER, SensorManager.SENSOR_DELAY_GAME)
    val v = g ?: acc
    var zeroX by rememberAjusteFloat("medicao.nivel.zero-x", 0f)
    var zeroY by rememberAjusteFloat("medicao.nivel.zero-y", 0f)
    val x = v?.let { Math.toDegrees(atan2(it[0].toDouble(), it[2].toDouble())).toFloat() } ?: 0f
    val y = v?.let { Math.toDegrees(atan2(it[1].toDouble(), it[2].toDouble())).toFloat() } ?: 0f
    val deitado = v?.let { abs(it[2]) > 6f } ?: true
    // Em pé (na borda): ângulo em relação à vertical/horizontal.
    val borda = v?.let { Math.toDegrees(atan2(it[0].toDouble(), it[1].toDouble())).toFloat() } ?: 0f
    FtColuna {
        if (deitado) {
            OdNivelBolha(x - zeroX, -(y - zeroY), Modifier.fillMaxWidth(), vibrarAoEntrar = true)
            FtInfos(null, listOf("Inclinação lateral" to "${num(x - zeroX, 1)}°", "Inclinação frontal" to "${num(y - zeroY, 1)}°"))
        } else {
            // Desvio até o lado mais próximo: apoiado de lado o ângulo é ±90°, mas o que interessa é quanto falta para o nível.
            val desvio = borda - Math.round(borda / 90f) * 90f
            FtPainel(titulo = "Na borda") {
                FtLeitura(num(desvio, 1), unidade = "°", tamanho = OdTamanhoLeitura.Destaque)
                Text(if (abs(desvio) < 0.5f) "No nível." else "Incline ${num(abs(desvio), 1)}° para nivelar.", style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
            }
        }
        if (deitado) FtBotoes {
            OdBotao("Zerar aqui", { zeroX = x; zeroY = y }, Modifier.weight(1f))
            OdBotao("Zero de fábrica", { zeroX = 0f; zeroY = 0f }, Modifier.weight(1f))
        }
        FtNota("Deitado, mede as duas direções. Em pé sobre a borda, mede o ângulo da superfície. Para calibrar, apoie numa superfície plana, toque em \"Zerar aqui\", gire 180° e confira.")
    }
}

/** Elevação da direção da câmera traseira (graus, positivo acima do horizonte) a partir do acelerômetro. */
fun elevacaoCamera(a: FloatArray): Float {
    val n = sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]).coerceAtLeast(0.1f)
    return Math.toDegrees(asin((-a[2] / n).toDouble().coerceIn(-1.0, 1.0))).toFloat()
}

/** Gravidade já filtrada pelo Android (sem o tremor da mão); aparelho sem ela usa o acelerômetro. */
@Composable
private fun rememberGravidade(): io.github.andrexagris.ferramentas.base.LeituraSensor? {
    val g by rememberSensor(Sensor.TYPE_GRAVITY, SensorManager.SENSOR_DELAY_GAME)
    val acc by rememberSensor(Sensor.TYPE_ACCELEROMETER, SensorManager.SENSOR_DELAY_GAME)
    return g ?: acc
}

@Composable
private fun MiraCamera(texto: String, conteudo: @Composable () -> Unit = {}) {
    val c = OdTema.cores
    Box(Modifier.fillMaxSize()) {
        VistaCamera(Modifier.fillMaxSize())
        Canvas(Modifier.fillMaxSize()) {
            drawLine(c.escalaReferencia, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx())
            drawCircle(c.escalaReferencia, 14.dp.toPx(), Offset(size.width / 2, size.height / 2), style = Stroke(2.dp.toPx()))
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(c.superficie).padding(OdEspacos.e4), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(OdEspacos.e2)) {
            FtLeitura(texto, tamanho = OdTamanhoLeitura.Destaque)
            conteudo()
        }
    }
}

@Composable
private fun InclinometroCamera() {
    val a = rememberGravidade()
    val elev = a?.let { elevacaoCamera(it.valores) } ?: 0f
    val rolagem = a?.let { Math.toDegrees(atan2(it[0].toDouble(), it[1].toDouble())).toFloat() } ?: 0f
    MiraCamera("${odFormatar(elev.toDouble(), 1)}°") {
        FtInfos(null, listOf("Inclinação (para cima/baixo)" to "${num(elev, 1)}°", "Giro lateral" to "${num(rolagem, 1)}°"))
    }
}

@Composable
private fun AlturaTrigonometria() {
    val a = rememberGravidade()
    var distancia by rememberSaveable { mutableStateOf("10") }
    var base by rememberSaveable { mutableStateOf<Float?>(null) }
    var topo by rememberSaveable { mutableStateOf<Float?>(null) }
    val elev = a?.let { elevacaoCamera(it.valores) } ?: 0f
    val d = distancia.numero()
    val altura = if (d != null && base != null && topo != null) abs(d * (tan(Math.toRadians(topo!!.toDouble())) - tan(Math.toRadians(base!!.toDouble())))) else null
    MiraCamera(altura?.let { "${num(it, 2)} m" } ?: "${odFormatar(elev.toDouble(), 1)}°") {
        Text(
            when { base == null -> "1. Aponte o círculo para a base e toque em \"Mirar na base\"."; topo == null -> "2. Sem sair do lugar, aponte para o topo e toque em \"Mirar no topo\"."; altura == null -> "Digite a distância até o objeto."; else -> "Altura estimada. Toque de novo para corrigir uma das miras." },
            style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2,
        )
        FtCampo(distancia, { distancia = it }, "Distância até o objeto", numerico = true, sufixo = "m")
        FtBotoes {
            OdBotao(base?.let { "Base: ${num(it, 1)}°" } ?: "Mirar na base", { base = elev }, Modifier.weight(1f), tipo = if (base == null) OdTipoBotao.Primario else OdTipoBotao.Secundario)
            OdBotao(topo?.let { "Topo: ${num(it, 1)}°" } ?: "Mirar no topo", { topo = elev }, Modifier.weight(1f), tipo = if (base != null && topo == null) OdTipoBotao.Primario else OdTipoBotao.Secundario)
        }
    }
}

/** Lê a distância no centro de uma câmera de profundidade (DEPTH16) em mm. */
@SuppressLint("MissingPermission")
@Composable
private fun TrenaProfundidade() {
    val ctx = LocalContext.current
    var mm by remember { mutableStateOf<Int?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    DisposableEffect(Unit) {
        val cm = ctx.getSystemService(CameraManager::class.java)
        val thread = HandlerThread("profundidade").apply { start() }
        val h = Handler(thread.looper)
        var dispositivo: CameraDevice? = null
        var leitorAberto: ImageReader? = null
        runCatching {
            val id = cm.cameraIdList.first { cm.getCameraCharacteristics(it).get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT) == true }
            val tam = cm.getCameraCharacteristics(id).get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)!!.getOutputSizes(ImageFormat.DEPTH16).first()
            val leitor = ImageReader.newInstance(tam.width, tam.height, ImageFormat.DEPTH16, 2).also { leitorAberto = it }
            leitor.setOnImageAvailableListener({ r ->
                r.acquireLatestImage()?.use { img ->
                    val p = img.planes[0]; val buf = p.buffer.asShortBuffer()
                    val v = buf.get((img.height / 2) * (p.rowStride / 2) + img.width / 2).toInt()
                    mm = (v and 0x1FFF).takeIf { it > 0 }
                }
            }, h)
            cm.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(d: CameraDevice) {
                    dispositivo = d
                    @Suppress("DEPRECATION")
                    d.createCaptureSession(listOf(leitor.surface), object : CameraCaptureSession.StateCallback() {
                        override fun onConfigured(s: CameraCaptureSession) {
                            val req = d.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply { addTarget(leitor.surface) }.build()
                            s.setRepeatingRequest(req, null, h)
                        }
                        override fun onConfigureFailed(s: CameraCaptureSession) { erro = "A câmera de profundidade não iniciou." }
                    }, h)
                }
                override fun onDisconnected(d: CameraDevice) { d.close() }
                override fun onError(d: CameraDevice, e: Int) { erro = "Erro $e na câmera de profundidade."; d.close() }
            }, h)
        }.onFailure { erro = "Não foi possível abrir a câmera de profundidade." }
        onDispose { dispositivo?.close(); leitorAberto?.close(); thread.quitSafely() }
    }
    FtColuna {
        erro?.let { OdEstadoRecurso(OdTipoEstado.Indisponivel, "Falhou", it) }
        FtPainel(titulo = "Distância no centro") { FtLeitura(mm?.let { num(it / 1000.0, 2) } ?: "—", unidade = "m", tamanho = OdTamanhoLeitura.Destaque) }
        FtNota("Aponte a câmera para a superfície. O sensor de profundidade (ToF) mede até uns 4 a 5 metros.")
    }
}

