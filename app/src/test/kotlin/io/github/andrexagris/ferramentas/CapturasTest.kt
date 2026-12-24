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

/**
 * Capturas de tela das ferramentas sem emulador (Robolectric + Roborazzi), com bateria, sensores e permissões simulados.
 * Só roda quando pedida; no build comum é pulada:
 *
 *     ./gradlew testDebugUnitTest --tests '*CapturasTest' -Pcapturas=bateria.painel,inicio
 *
 * capturas: ids do catálogo, "grupo:<id>", "inicio", "favoritos", "buscar", "mais" ou "todas".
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
            runCatching { capturarTela(alvo, File(pasta, alvo.replace(':', '-') + ".png")) }
                .onFailure { e -> falhas += "$alvo: $e\n    ${e.stackTrace.take(6).joinToString("\n    ")}" }
        }
        File(pasta, "falhas.txt").writeText(falhas.joinToString("\n"))
        println("Capturas: ${alvos.size - falhas.size} de ${alvos.size}. Falhas:\n${falhas.joinToString("\n")}")
    }

    private fun capturarTela(alvo: String, arquivo: File) {
        val controle = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        try {
            controle.get().setContent {
                val prefs = OdPreferencias()
                OpenDesignTema(prefs) { App(prefs, ferramentaPedida = alvo) {} }
            }
            // O relógio do Robolectric só anda quando mandamos; as leituras em outras threads precisam de tempo de verdade.
            repeat(12) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(250)); Thread.sleep(40) }
            controle.get().window.decorView.captureRoboImage(arquivo)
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
