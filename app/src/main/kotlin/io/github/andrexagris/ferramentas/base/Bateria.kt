package io.github.andrexagris.ferramentas.base

import androidx.core.content.edit
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.abs

/** Estado da bateria vindo do ACTION_BATTERY_CHANGED. */
data class EstadoBateria(
    val nivel: Float,              // %
    val status: Int,               // BatteryManager.BATTERY_STATUS_*
    val fonte: Int,                // BatteryManager.BATTERY_PLUGGED_* (0 = bateria)
    val temperatura: Float,        // °C
    val voltagem: Float,           // V
    val saude: Int,                // BatteryManager.BATTERY_HEALTH_*
    val tecnologia: String?,
    val ciclos: Int?,              // Android 14+, se o fabricante preencher
) {
    val carregando: Boolean get() = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    val conectado: Boolean get() = fonte != 0

    companion object {
        fun de(i: Intent): EstadoBateria = deValores(
            nivel = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1),
            escala = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100),
            status = i.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN),
            fonte = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0),
            temperaturaDecimos = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0),
            voltagem = i.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0),
            saude = i.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN),
            tecnologia = i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY),
            ciclos = if (Build.VERSION.SDK_INT >= 34) i.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1) else -1,
        )

        /**
         * Converte os extras brutos do ACTION_BATTERY_CHANGED: nível pela escala, temperatura em décimos de °C,
         * voltagem em mV (alguns aparelhos mandam em V) e ciclos negativos como "não informa".
         */
        fun deValores(
            nivel: Int, escala: Int, status: Int, fonte: Int, temperaturaDecimos: Int, voltagem: Int,
            saude: Int, tecnologia: String?, ciclos: Int,
        ) = EstadoBateria(
            nivel * 100f / escala.coerceAtLeast(1), status, fonte, temperaturaDecimos / 10f,
            if (voltagem > 100) voltagem / 1000f else voltagem.toFloat(), saude, tecnologia, ciclos.takeIf { it >= 0 },
        )
    }
}

fun Context.estadoBateriaAgora(): EstadoBateria? = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let { EstadoBateria.de(it) }

fun Context.fluxoBateria(): Flow<EstadoBateria> = callbackFlow {
    val r = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { trySend(EstadoBateria.de(i)) }
    }
    registerReceiver(r, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.let { trySend(EstadoBateria.de(it)) }
    awaitClose { unregisterReceiver(r) }
}

@Composable
fun rememberBateria(): State<EstadoBateria?> {
    val c = LocalContext.current
    return produceState<EstadoBateria?>(null) { c.fluxoBateria().collect { value = it } }
}

/** Acima disto (em módulo) o valor bruto só pode estar em µA: nenhum celular passa de 20 A. */
private const val LIMITE_MICRO = 20_000

/**
 * Converte o CURRENT_NOW bruto em mA, positivo entrando (carregando) e negativo saindo.
 * O Android define µA com positivo entrando, mas muitos fabricantes (Samsung incluída) devolvem mA e/ou o sinal
 * invertido. microAmperes: o aparelho já mostrou um valor que só pode ser µA; sem isso, valores baixos (consumo em
 * standby, menos de 20 mA) seriam lidos como mA e sairiam mil vezes maiores. O sinal é corrigido pelo estado de carga.
 */
fun correnteEmMa(bruto: Int, microAmperes: Boolean, status: Int?): Float? {
    if (bruto == Int.MIN_VALUE || bruto == 0) return null
    var ma = if (microAmperes || abs(bruto) > LIMITE_MICRO) bruto / 1000f else bruto.toFloat()
    val carregando = status == BatteryManager.BATTERY_STATUS_CHARGING
    val descarregando = status == BatteryManager.BATTERY_STATUS_DISCHARGING || status == BatteryManager.BATTERY_STATUS_NOT_CHARGING
    if ((carregando && ma < 0) || (descarregando && ma > 0)) ma = -ma
    return ma
}

@Volatile private var correnteEmMicro: Boolean? = null

/**
 * Corrente da bateria em mA (veja [correnteEmMa]). A unidade do aparelho fica guardada (SharedPreferences, lida
 * de forma síncrona a cada leitura) assim que aparece um valor que só pode ser µA.
 */
fun Context.correnteMa(estado: EstadoBateria? = estadoBateriaAgora()): Float? {
    val bm = getSystemService(BatteryManager::class.java)
    val bruto = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
    val prefs = prefsBateria()
    val micro = correnteEmMicro ?: prefs.getBoolean(CHAVE_MICRO, false).also { correnteEmMicro = it }
    if (!micro && bruto != Int.MIN_VALUE && abs(bruto) > LIMITE_MICRO) {
        correnteEmMicro = true
        prefs.edit { putBoolean(CHAVE_MICRO, true) }
    }
    val ma = correnteEmMa(bruto, correnteEmMicro == true, estado?.status)
    if (ma != null && !informaCorrente) { informaCorrente = true; prefs.edit { putBoolean(CHAVE_INFORMA, true) } }
    // 0 num aparelho que informa a corrente é medida de verdade (carga completa na tomada), não falta de dado.
    return ma ?: if (bruto == 0 && (informaCorrente || prefs.getBoolean(CHAVE_INFORMA, false))) 0f else null
}

/** Um arquivo por modelo: o backup do Android pode levar as preferências para outro aparelho, com outra unidade. */
private fun Context.prefsBateria() = getSharedPreferences("bateria-${Build.MODEL}", Context.MODE_PRIVATE)

@Volatile private var informaCorrente = false
private const val CHAVE_INFORMA = "informa_corrente"

private const val CHAVE_MICRO = "corrente_em_microamperes"

/** Carga restante em mAh (CHARGE_COUNTER, que o Android define em µAh; alguns devolvem mAh). */
fun Context.cargaMah(): Float? {
    val bm = getSystemService(BatteryManager::class.java)
    val v = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
    if (v == Int.MIN_VALUE || v <= 0) return null
    return if (v > 100_000) v / 1000f else v.toFloat()
}

/** Corrente ao vivo, lida a cada intervalo. */
@Composable
fun rememberCorrente(intervaloMs: Long = 1000): State<Float?> {
    val c = LocalContext.current
    return produceState<Float?>(null) {
        while (true) { value = c.correnteMa(); delay(intervaloMs) }
    }
}

fun textoStatus(s: Int) = when (s) {
    BatteryManager.BATTERY_STATUS_CHARGING -> "Carregando"
    BatteryManager.BATTERY_STATUS_DISCHARGING -> "Descarregando"
    BatteryManager.BATTERY_STATUS_FULL -> "Carga completa"
    BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Conectado, sem carregar"
    else -> "Desconhecido"
}

/** Frase curta sobre a temperatura da bateria. O lítio sofre acima de uns 40 °C e não deve carregar perto de 0 °C. */
fun textoTemperatura(t: Float) = when {
    t < 5 -> "Fria: carga lenta"
    t < 38 -> "Normal"
    t < 43 -> "Morna"
    else -> "Quente: deixe esfriar"
}

/** Conectado, mas a carga parou: bateria cheia ou o limite de proteção (80% ou 85% nos Galaxy). */
val EstadoBateria.cargaParada: Boolean get() = conectado && status != BatteryManager.BATTERY_STATUS_CHARGING

fun textoFonte(f: Int) = when (f) {
    BatteryManager.BATTERY_PLUGGED_AC -> "Tomada"
    BatteryManager.BATTERY_PLUGGED_USB -> "USB"
    BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Sem fio"
    BatteryManager.BATTERY_PLUGGED_DOCK -> "Base"
    0 -> "Bateria"
    else -> "Outra"
}

/**
 * O EXTRA_HEALTH do Android NÃO mede o desgaste da bateria: é um alerta do controlador de carga, que fica em
 * "GOOD" enquanto não houver falha (superaquecimento, sobretensão, frio). Uma bateria gasta continua "GOOD".
 * Por isso o app mostra esse campo como "alerta do sistema", nunca como "saúde".
 */
fun textoAlertaBateria(h: Int) = when (h) {
    BatteryManager.BATTERY_HEALTH_GOOD -> "Nenhum"
    BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Superaquecida"
    BatteryManager.BATTERY_HEALTH_DEAD -> "Falha: bateria esgotada"
    BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Sobretensão"
    BatteryManager.BATTERY_HEALTH_COLD -> "Fria demais"
    BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Falha não especificada"
    else -> "Não informado"
}

/** Constante BATTERY_PROPERTY_STATE_OF_HEALTH (Android 14+), escrita à mão porque o minSdk é 33. */
private const val PROPRIEDADE_SAUDE = 10

/**
 * Saúde oficial (% da capacidade de fábrica), calculada pelo controlador da bateria. Só existe no Android 14+,
 * exige BATTERY_STATS (dada por ADB) e o fabricante precisa preencher. null quando não há.
 */
fun Context.saudeOficial(): Int? {
    if (Build.VERSION.SDK_INT < 34) return null
    val bm = getSystemService(BatteryManager::class.java)
    return runCatching { bm.getIntProperty(PROPRIEDADE_SAUDE) }.getOrNull()?.takeIf { it in 1..100 }
}

/** O aparelho informa a corrente instantânea? (Alguns devolvem 0 ou o valor mínimo de Int.) */
fun Context.temCorrente(): Boolean = correnteMa() != null || prefsBateria().getBoolean(CHAVE_INFORMA, false)

/** Ajustes onde a medição de capacidade guarda o último resultado. */
object ChavesCapacidade {
    const val MEDIDA_MAH = "bateria.capacidade.medida_mah"
    const val MEDIDA_QUANDO = "bateria.capacidade.medida_quando"
}

/** Capacidade de fábrica dos aparelhos conhecidos (o Android não informa). */
data class ModeloBateria(val nome: String, val mah: Int, val tipo: String)

fun modeloBateria(): ModeloBateria? {
    val m = Build.MODEL.uppercase()
    return when {
        m.startsWith("SM-G780") || m.startsWith("SM-G781") -> ModeloBateria("Galaxy S20 FE", 4500, "Li-Po")
        m.startsWith("SM-A245") -> ModeloBateria("Galaxy A24", 5000, "Li-Po")
        m.startsWith("SM-A546") -> ModeloBateria("Galaxy A54", 5000, "Li-Po")
        m.startsWith("SM-S911") -> ModeloBateria("Galaxy S23", 3900, "Li-Po")
        m.startsWith("SM-S921") -> ModeloBateria("Galaxy S24", 4000, "Li-Po")
        else -> null
    }
}
