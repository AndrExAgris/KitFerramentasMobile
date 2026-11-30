package io.github.andrexagris.ferramentas.base

import android.annotation.SuppressLint
import android.content.Context
import android.location.GnssStatus
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import android.telephony.TelephonyManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.andrexagris.ferramentas.catalogo.Permissao
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdEstadoRecurso
import io.github.andrexagris.opendesign.OdTipoEstado
import kotlinx.coroutines.delay

/** Há um chip (SIM) em algum slot? Sem chip não há A-GPS pela rede móvel nem célula registrada. */
fun Context.temChip(): Boolean = runCatching {
    val tm = getSystemService(TelephonyManager::class.java) ?: return false
    (0 until tm.activeModemCount.coerceAtLeast(1)).map { tm.getSimState(it) }
        .any { it != TelephonyManager.SIM_STATE_ABSENT && it != TelephonyManager.SIM_STATE_UNKNOWN && it != TelephonyManager.SIM_STATE_NOT_READY }
}.getOrDefault(false)

/** Satélite visto pelo GNSS. */
data class Satelite(val constelacao: Int, val id: Int, val cn0: Float, val elevacao: Float, val azimute: Float, val usado: Boolean, val freqMhz: Float?)

/**
 * Tudo o que as ferramentas de GPS precisam para não parecerem quebradas enquanto procuram sinal:
 * se a localização está ligada, quantos satélites estão à vista e quantos entram na posição, há quanto tempo
 * procura e, enquanto o GPS não acha, uma posição aproximada pela rede (Wi-Fi), quando houver.
 */
@Stable
class EstadoGps(
    val localizacaoLigada: Boolean,
    val gpsLigado: Boolean,
    val satelites: List<Satelite>,
    val posicao: Location?,
    val aproximada: Location?,
    val procurandoMs: Long,
    val primeiroFixMs: Int?,
    val temChip: Boolean,
) {
    val vistos: Int get() = satelites.count { it.cn0 > 0 }
    val usados: Int get() = satelites.count { it.usado }
    val sinalMedio: Double? get() = satelites.filter { it.cn0 > 0 }.takeIf { it.isNotEmpty() }?.map { it.cn0 }?.average()
}

private class OuvintesGps {
    var satelites by mutableStateOf(emptyList<Satelite>())
    var posicao by mutableStateOf<Location?>(null)
    var aproximada by mutableStateOf<Location?>(null)
    var primeiroFix by mutableStateOf<Int?>(null)
}

/**
 * Liga o GPS enquanto a tela estiver aberta. usarRede: pede também a posição da rede, só para mostrar uma
 * posição aproximada enquanto o GPS não acha os satélites. Exige a permissão de localização (a ferramenta
 * passa pela PortaPermissoes antes).
 */
@SuppressLint("MissingPermission")
@Composable
fun rememberGps(intervaloMs: Long = 1000, usarRede: Boolean = true): EstadoGps {
    val c = LocalContext.current
    val o = remember { OuvintesGps() }
    val inicio = remember { SystemClock.elapsedRealtime() }
    DisposableEffect(intervaloMs, usarRede) {
        val lm = c.getSystemService(LocationManager::class.java)
        val gps = LocationListener { o.posicao = it }
        val rede = LocationListener { o.aproximada = it }
        val status = object : GnssStatus.Callback() {
            override fun onFirstFix(ttffMillis: Int) { o.primeiroFix = ttffMillis }
            override fun onSatelliteStatusChanged(s: GnssStatus) {
                o.satelites = (0 until s.satelliteCount).map { i ->
                    Satelite(s.getConstellationType(i), s.getSvid(i), s.getCn0DbHz(i), s.getElevationDegrees(i), s.getAzimuthDegrees(i), s.usedInFix(i),
                        if (s.hasCarrierFrequencyHz(i)) s.getCarrierFrequencyHz(i) / 1e6f else null)
                }
            }
        }
        if (c.temPermissao(Permissao.Localizacao)) {
            // Um fix recente (até 2 min) já serve de partida; mais velho que isso, não.
            o.posicao = runCatching { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) }.getOrNull()
                ?.takeIf { SystemClock.elapsedRealtimeNanos() - it.elapsedRealtimeNanos < 120_000_000_000L }
            // Sem chip não há A-GPS pela rede móvel: pede ao GPS que baixe os dados de órbita (PSDS/XTRA) pela
            // internet, o que encurta a primeira busca quando há Wi-Fi. Ignorado onde não houver suporte.
            runCatching { lm.sendExtraCommand(LocationManager.GPS_PROVIDER, "force_time_injection", null) }
            runCatching { lm.sendExtraCommand(LocationManager.GPS_PROVIDER, "force_psds_injection", null) }
            runCatching { lm.sendExtraCommand(LocationManager.GPS_PROVIDER, "force_xtra_injection", null) }
            runCatching { lm.registerGnssStatusCallback(c.mainExecutor, status) }
            runCatching { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, intervaloMs, 0f, gps, Looper.getMainLooper()) }
            if (usarRede && runCatching { lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) }.getOrDefault(false)) {
                o.aproximada = runCatching { lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull()
                runCatching { lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 5000L, 0f, rede, Looper.getMainLooper()) }
            }
        }
        onDispose {
            runCatching { lm.removeUpdates(gps) }
            runCatching { lm.removeUpdates(rede) }
            runCatching { lm.unregisterGnssStatusCallback(status) }
        }
    }
    val relogio by produceState(Triple(SystemClock.elapsedRealtime(), c.localizacaoLigada(), true)) {
        val lm = c.getSystemService(LocationManager::class.java)
        while (true) {
            value = Triple(SystemClock.elapsedRealtime(), c.localizacaoLigada(), runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false))
            delay(1000)
        }
    }
    val temChip = remember { c.temChip() }
    return EstadoGps(relogio.second, relogio.third, o.satelites, o.posicao, o.aproximada, relogio.first - inicio, o.primeiroFix, temChip)
}

/**
 * O que mostrar enquanto não há posição do GPS: localização desligada (com botão para ligar) ou a busca em
 * andamento, com satélites, tempo e o motivo provável da demora (sem chip, dentro de casa).
 */
@Composable
fun FtEstadoGps(e: EstadoGps) {
    if (!e.localizacaoLigada || !e.gpsLigado) {
        AvisoLocalizacaoDesligada("O GPS só funciona com a localização do aparelho ligada.")
        return
    }
    val segundos = e.procurandoMs / 1000
    val texto = buildString {
        append(
            when {
                e.vistos == 0 && segundos >= 60 -> "Nenhum satélite à vista. Dentro de casa o sinal do GPS quase não chega: vá para perto de uma janela ou para fora."
                e.vistos == 0 -> "Ligando o GPS e procurando satélites."
                e.usados == 0 -> "${e.vistos} satélites à vista, mas ainda baixando os dados de órbita deles. É normal na primeira vez."
                else -> "${e.usados} satélites usados, calculando a posição."
            },
        )
        if (!e.temChip) append(" Sem chip, o aparelho não recebe pela rede móvel a ajuda de posição (A-GPS), então a primeira busca pode levar de 1 a 15 minutos. Fique a céu aberto e parado; com Wi-Fi ligado, o Android baixa parte dessa ajuda pela internet.")
        else append(" A céu aberto, a primeira posição costuma sair em até um minuto.")
    }
    Column(verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
        OdEstadoRecurso(OdTipoEstado.Medindo, "Procurando sinal do GPS", texto)
        FtInfos("Busca", listOf(
            "Procurando há" to formatarDuracao(e.procurandoMs.coerceAtLeast(1000)),
            "Satélites à vista" to e.vistos.toString(),
            "Usados na posição" to e.usados.toString(),
            "Sinal médio" to e.sinalMedio?.let { "${num(it, 0)} dB-Hz" },
            "Chip" to if (e.temChip) "Sim" else "Sem chip (sem A-GPS pela rede móvel)",
            "Posição aproximada pela rede" to e.aproximada?.let { "${num(it.latitude, 4)}, ${num(it.longitude, 4)} (± ${num(it.accuracy, 0)} m)" },
        ))
        if (e.vistos > 0 && (e.sinalMedio ?: 0.0) < 20) FtNota("Sinal fraco (abaixo de 20 dB-Hz): o GPS ouve os satélites, mas não o bastante para baixar os dados. Saia de baixo de telhados e longe de prédios.")
    }
}
