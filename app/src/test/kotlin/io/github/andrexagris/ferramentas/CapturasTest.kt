package io.github.andrexagris.ferramentas

import android.Manifest
import android.app.AppOpsManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.os.BatteryManager
import android.os.Looper
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.andrexagris.ferramentas.catalogo.Catalogo
import io.github.andrexagris.ferramentas.catalogo.Permissao
import io.github.andrexagris.ferramentas.ui.App
import io.github.andrexagris.opendesign.OdPreferencias
import io.github.andrexagris.opendesign.OpenDesignTema
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSensor
import java.io.File
import java.time.Duration

import kotlinx.coroutines.flow.first

/**
 * Capturas de tela das ferramentas sem emulador (Robolectric + Roborazzi), com bateria, sensores e permissões simulados.
 * Só roda quando pedida; no build comum é pulada:
 *
 *     ./gradlew testDebugUnitTest --tests '*CapturasTest' -Pcapturas=bateria.painel,inicio
 *
 * capturas: ids do catálogo, "grupo:<id>", "inicio", "favoritos", "buscar", "mais", "recebidos" ou "todas".
 * Depois do id: "@pdf", "@foto", "@protegido" ou "@fotos" entregam arquivos de exemplo à ferramenta (como o Compartilhar), e
 * ">Texto" toca no que tem esse texto ou descrição, quantas vezes for preciso: arquivos.organizar@pdf>Mais opções>Numerar páginas.
 * capturasPasta: subpasta de app/build/capturas (padrão "atual"). capturasTela: qualificadores do Robolectric
 * (padrão: Galaxy A24; use h2000dp para ver a rolagem inteira). capturasFonte: escala da fonte.
 * capturasPermissoes=nao: tudo negado.
 */
@RunWith(RobolectricTestRunner::class)
class CapturasTest {
    private val pedido = System.getProperty("capturas")
    private val app: Application get() = RuntimeEnvironment.getApplication()

    @Before
    fun preparar() {
        assumeTrue("Passe -Pcapturas=<ids> para gerar capturas.", pedido != null)
        aparelhoSimulado(app, permitir = System.getProperty("capturasPermissoes") != "nao")
    }

    @Test
    fun capturar() {
        RuntimeEnvironment.setQualifiers(System.getProperty("capturasTela") ?: "pt-rBR-w384dp-h832dp-notround-port-xhdpi")
        RuntimeEnvironment.setFontScale(System.getProperty("capturasFonte")?.toFloat() ?: 1f)
        val pasta = File("build/capturas/${System.getProperty("capturasPasta") ?: "atual"}").apply { mkdirs() }
        val alvos = if (pedido == "todas") listOf("inicio", "favoritos", "buscar", "mais") + Catalogo.ferramentas.map { it.id } else pedido!!.split(',')
        val falhas = mutableListOf<String>()
        // Pausado, o quadro só sai quando o relógio anda; senão uma animação contínua (ponto "Ao vivo") nunca deixa o relógio parar.
        org.robolectric.shadows.ShadowChoreographer.setPaused(true)
        org.robolectric.shadows.ShadowChoreographer.setFrameDelay(Duration.ofMillis(50))
        alvos.forEach { alvo ->
            File(pasta, "andamento.txt").writeText(alvo) // se uma tela travar, é a última escrita aqui
            runCatching { capturarTela(alvo, File(pasta, alvo.replace(Regex("[^\\p{L}\\d.-]+"), "-") + ".png")) }
                .onFailure { e -> falhas += "$alvo: $e\n    ${e.stackTrace.take(6).joinToString("\n    ")}" }
        }
        File(pasta, "falhas.txt").writeText(falhas.joinToString("\n"))
        println("Capturas: ${alvos.size - falhas.size} de ${alvos.size}. Falhas:\n${falhas.joinToString("\n")}")
    }

    private fun andar(vezes: Int = 12) = repeat(vezes) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)); Thread.sleep(40) }

    /** Todas as janelas abertas (a tela, folhas e diálogos), a de cima por último. */
    private fun janelas(): List<android.view.View> {
        val g = Class.forName("android.view.WindowManagerGlobal")
        val campo = g.getDeclaredField("mViews").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        return (campo.get(g.getMethod("getInstance").invoke(null)) as List<android.view.View>).toList()
    }

    /** Desenhar força a medida: numa lista que acabou de entrar, os itens só existem depois dela. */
    private fun desenhar(v: android.view.View) { v.draw(android.graphics.Canvas(android.graphics.Bitmap.createBitmap(v.width, v.height, android.graphics.Bitmap.Config.ARGB_8888))); andar(2) }

    private fun tocar(texto: String, tentativas: Int = 6) {
        fun raizes(v: android.view.View): List<androidx.compose.ui.node.RootForTest> =
            if (v is androidx.compose.ui.node.RootForTest) listOf(v) else if (v is android.view.ViewGroup) (0 until v.childCount).flatMap { raizes(v.getChildAt(it)) } else emptyList()
        fun nos(n: androidx.compose.ui.semantics.SemanticsNode): List<androidx.compose.ui.semantics.SemanticsNode> = n.children.flatMap(::nos) + n
        fun ditos(n: androidx.compose.ui.semantics.SemanticsNode) = n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Text) { null }.orEmpty().map { it.text } +
            n.config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { null }.orEmpty()
        val todos = janelas().reversed().flatMap { raizes(it) }.flatMap { nos(it.semanticsOwner.rootSemanticsNode) }
        val no = todos.firstOrNull { n ->
            texto in ditos(n) && n.config.contains(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        } ?: if (tentativas > 0) { andar(); return tocar(texto, tentativas - 1) } else error("Nada para tocar com \"$texto\". Há: ${todos.flatMap { ditos(it) }}")
        no.config[androidx.compose.ui.semantics.SemanticsActions.OnClick].action?.invoke()
        andar()
    }

    /** Favoritos, listas e assinatura, para as telas não saírem vazias. */
    private suspend fun dadosDeExemplo(alvo: String) {
        val prefs = io.github.andrexagris.ferramentas.dados.PreferenciasApp(app)
        if (alvo in setOf("favoritos", "inicio") && prefs.favoritos.first().isEmpty()) listOf("calc.numero", "arquivos.organizar", "bateria.painel", "utilidades.tarefas", "localizacao.bussola").forEach { prefs.alternarFavorito(it) }
        val dao = io.github.andrexagris.ferramentas.dados.BancoDados.de(app).tarefas()
        if (alvo == "utilidades.tarefas" && dao.listas().isEmpty()) {
            val l = dao.criarLista("Compras da semana"); dao.criarLista("Casa")
            listOf("Arroz", "Café", "Detergente para a louça e sabão em pó, da marca que estiver mais barata", "Pão").forEach { dao.adicionar(l, it) }
            dao.adicionar(l, "Buscar encomenda", System.currentTimeMillis() + 5_400_000)
            dao.marcar(dao.todas()[1].id, true)
        }
        if (alvo == "arquivos.assinar" && io.github.andrexagris.ferramentas.base.Assinaturas.listar(app).isEmpty()) {
            val traco = (0..60).flatMap { i -> listOf(40f + i * 8f, 150f + 60f * Math.sin(i / 4.0).toFloat() + i * 0.6f) }
            io.github.andrexagris.ferramentas.base.Assinaturas.salvar(app, io.github.andrexagris.ferramentas.base.Assinaturas.desenhar(listOf(traco, listOf(60f, 260f, 520f, 250f)), 600f)!!)
        }
    }

    private fun exemplos(tipo: String): List<io.github.andrexagris.ferramentas.base.arquivos.Arquivo> {
        val p = File(app.cacheDir, "exemplos").apply { mkdirs() }
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(app)
        fun pdf(nome: String) = File(p, nome).also { pdfDeTeste(it, (1..7).map { n -> "Contrato, folha $n. CPF 529.982.247-25" }) }
        fun foto(nome: String, k: Int) = File(p, nome).also { f ->
            val b = android.graphics.Bitmap.createBitmap(1200, 900, android.graphics.Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(b).apply { drawColor(android.graphics.Color.rgb(60 * k, 120, 200 - 40 * k)); drawCircle(600f, 450f, 260f, android.graphics.Paint().apply { color = android.graphics.Color.rgb(240, 200, 90) }) }
            f.outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, it) }
        }
        fun de(f: File, mime: String) = io.github.andrexagris.ferramentas.base.arquivos.Arquivo(f, f.name, mime)
        return when (tipo) {
            "pdf" -> listOf(de(pdf("contrato-de-aluguel.pdf"), "application/pdf"))
            "protegido" -> listOf(de(File(p, "extrato.pdf").also { io.github.andrexagris.ferramentas.base.arquivos.Pdf(app).porSenha(pdf("x.pdf"), "1", it) }, "application/pdf"))
            "foto" -> listOf(de(foto("praia.jpg", 1).also { android.media.ExifInterface(it).apply { setAttribute("Model", "SM-G780F"); setAttribute("DateTimeOriginal", "2026:12:01 10:20:30"); saveAttributes() } }, "image/jpeg"))
            else -> (1..3).map { de(foto("foto-$it.jpg", it), "image/jpeg") }
        }
    }

    private fun capturarTela(pedido: String, arquivo: File) {
        val passos = pedido.split('>')
        val (alvo, tipo) = passos[0].split('@').let { it[0] to it.getOrNull(1) }
        io.github.andrexagris.ferramentas.base.arquivos.LeitorPaginas.abrir = { LeitorPeloPdfBox(it) }
        val pacote = tipo?.let { io.github.andrexagris.ferramentas.base.arquivos.Recebidos.Pacote(exemplos(it)) }
        io.github.andrexagris.ferramentas.base.arquivos.Recebidos.pacote.value = pacote
        io.github.andrexagris.ferramentas.base.arquivos.Recebidos.compartilhado.value = pacote
        kotlinx.coroutines.runBlocking { dadosDeExemplo(alvo) }
        val controle = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            controle.get().setContent {
                val prefs = OdPreferencias()
                OpenDesignTema(prefs) { App(prefs, ferramentaPedida = alvo) {} }
            }
            // O relógio do Robolectric só anda quando mandamos; as leituras em outras threads precisam de tempo de verdade.
            andar(if (tipo == null) 12 else 30)
            try { passos.drop(1).forEach { p -> desenhar(controle.get().window.decorView); tocar(p) } } catch (x: IllegalStateException) { controle.get().window.decorView.captureRoboImage(File(arquivo.parentFile, "falha-${arquivo.name}")); throw x }
            if (janelas().size > 1) com.github.takahirom.roborazzi.captureScreenRoboImage(arquivo) else controle.get().window.decorView.captureRoboImage(arquivo)
        } finally {
            controle.pause().stop().destroy()
        }
    }
}

/** Um aparelho parecido com os dois do André: todos os recursos, bateria descarregando a 62% e sensores que existem neles. */
internal fun aparelhoSimulado(app: Application, permitir: Boolean = true, carregando: Boolean = false) {
    val pm = shadowOf(app.packageManager)
    listOf(
        PackageManager.FEATURE_WIFI, PackageManager.FEATURE_TELEPHONY, PackageManager.FEATURE_BLUETOOTH, PackageManager.FEATURE_BLUETOOTH_LE,
        PackageManager.FEATURE_NFC, PackageManager.FEATURE_LOCATION_GPS, PackageManager.FEATURE_CAMERA_ANY, PackageManager.FEATURE_CAMERA_FLASH, PackageManager.FEATURE_MICROPHONE,
    ).forEach { pm.setSystemFeature(it, true) }
    val sm = shadowOf(app.getSystemService(android.hardware.SensorManager::class.java))
    listOf(
        Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE, Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_LIGHT, Sensor.TYPE_PRESSURE, Sensor.TYPE_STEP_COUNTER,
        Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_GRAVITY, Sensor.TYPE_LINEAR_ACCELERATION, Sensor.TYPE_PROXIMITY,
    ).forEach { sm.addSensor(ShadowSensor.newInstance(it)) }
    if (permitir) {
        shadowOf(app).grantPermissions(*Permissao.entries.flatMap { it.manifesto }.toTypedArray(), Manifest.permission.ACCESS_WIFI_STATE)
        shadowOf(app.getSystemService(AppOpsManager::class.java)).setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED)
    }
    org.robolectric.shadows.ShadowAudioRecord.setSourceProvider { MicrofoneSimulado() }
    bateriaSimulada(app, nivel = 62, carregando = carregando)
}

/** Lá de 440 Hz no ritmo de um microfone de verdade (sem esperar, a leitura do áudio viraria um laço sem fim). */
private class MicrofoneSimulado : org.robolectric.shadows.ShadowAudioRecord.AudioRecordSource {
    private var n = 0L
    override fun readInFloatArray(audioData: FloatArray, offsetInFloats: Int, sizeInFloats: Int, isBlocking: Boolean): Int {
        Thread.sleep(sizeInFloats * 1000L / 44100 + 1)
        for (i in 0 until sizeInFloats) audioData[offsetInFloats + i] = (0.05 * Math.sin(2 * Math.PI * 440 * n++ / 44100)).toFloat()
        return sizeInFloats
    }
}

@Suppress("DEPRECATION")
internal fun bateriaSimulada(app: Context, nivel: Int, carregando: Boolean, status: Int? = null, correnteUa: Int = if (carregando) 1_850_000 else -312_000) {
    app.sendStickyBroadcast(
        Intent(Intent.ACTION_BATTERY_CHANGED)
            .putExtra(BatteryManager.EXTRA_LEVEL, nivel).putExtra(BatteryManager.EXTRA_SCALE, 100)
            .putExtra(BatteryManager.EXTRA_STATUS, status ?: if (carregando) BatteryManager.BATTERY_STATUS_CHARGING else BatteryManager.BATTERY_STATUS_DISCHARGING)
            .putExtra(BatteryManager.EXTRA_PLUGGED, if (carregando) BatteryManager.BATTERY_PLUGGED_AC else 0)
            .putExtra(BatteryManager.EXTRA_TEMPERATURE, 312).putExtra(BatteryManager.EXTRA_VOLTAGE, 3912)
            .putExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_GOOD).putExtra(BatteryManager.EXTRA_TECHNOLOGY, "Li-ion"),
    )
    shadowOf(app.getSystemService(BatteryManager::class.java)).apply {
        setIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW, correnteUa)
        setIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER, 3_050_000)
    }
}
