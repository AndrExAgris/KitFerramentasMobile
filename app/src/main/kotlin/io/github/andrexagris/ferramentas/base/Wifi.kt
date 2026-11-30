package io.github.andrexagris.ferramentas.base

import android.content.Context
import android.content.Intent
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.github.andrexagris.opendesign.OdEstadoRecurso
import io.github.andrexagris.opendesign.OdTipoEstado
import kotlinx.coroutines.delay

/**
 * Estado do Wi-Fi para as ferramentas.
 *
 * Por que não basta o WifiManager.connectionInfo: desde o Android 10, sem localização precisa concedida ou
 * com a localização do aparelho desligada, o Android esconde o nome da rede, o BSSID (vira 02:00:00:00:00:00)
 * e o networkId (vira −1). A versão anterior do app tratava isso como "sem conexão", e por isso as ferramentas
 * de Wi-Fi pareciam quebradas em alguns aparelhos (no A24, por exemplo). Aqui a conexão vem do
 * ConnectivityManager, que sabe que há Wi-Fi mesmo com os dados escondidos, e o sinal vem do que estiver válido.
 */
data class EstadoWifi(
    val ligado: Boolean,
    val conectado: Boolean,
    val info: WifiInfo?,
    val localizacaoLigada: Boolean,
) {
    val rssi: Int? get() = info?.rssi?.takeIf { it in -126..-1 }
    val frequencia: Int? get() = info?.frequency?.takeIf { it > 0 }
    val ssid: String? get() = info?.ssid?.trim('"')?.takeIf { it.isNotBlank() && !it.startsWith("<") && it != WifiManager.UNKNOWN_SSID }
    val bssid: String? get() = info?.bssid?.takeIf { it != BSSID_ESCONDIDO }

    /** Conectado, mas o Android escondeu nome e BSSID (falta localização precisa ou a localização está desligada). */
    val dadosEscondidos: Boolean get() = conectado && (ssid == null || bssid == null)
}

private const val BSSID_ESCONDIDO = "02:00:00:00:00:00"

fun Context.localizacaoLigada(): Boolean = getSystemService(LocationManager::class.java)?.isLocationEnabled == true

/** O WifiInfo vindo do ConnectivityManager (com nome e BSSID quando há permissão). */
private fun WifiInfo?.valido(): Boolean = this != null && rssi in -126..-1

@Suppress("DEPRECATION")
@Composable
fun rememberEstadoWifi(intervaloMs: Long = 1000): EstadoWifi {
    val c = LocalContext.current
    val wm = remember { c.applicationContext.getSystemService(WifiManager::class.java) }
    val cm = remember { c.getSystemService(ConnectivityManager::class.java) }
    var redes by remember { mutableStateOf(mapOf<Network, WifiInfo?>()) }
    DisposableEffect(Unit) {
        val cb = object : ConnectivityManager.NetworkCallback(ConnectivityManager.NetworkCallback.FLAG_INCLUDE_LOCATION_INFO) {
            override fun onCapabilitiesChanged(n: Network, cap: NetworkCapabilities) {
                redes = redes + (n to (cap.transportInfo as? WifiInfo))
            }

            override fun onLost(n: Network) { redes = redes - n }
        }
        val pedido = NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build()
        runCatching { cm.registerNetworkCallback(pedido, cb) }
        onDispose { runCatching { cm.unregisterNetworkCallback(cb) } }
    }
    val leitura by produceState(Triple<Boolean, WifiInfo?, Boolean>(wm.isWifiEnabled, null, c.localizacaoLigada()), intervaloMs) {
        while (true) {
            value = Triple(wm.isWifiEnabled, runCatching { wm.connectionInfo }.getOrNull(), c.localizacaoLigada())
            delay(intervaloMs)
        }
    }
    val (ligado, doGerenciador, local) = leitura
    val doSistema = redes.values.firstOrNull { it.valido() } ?: redes.values.firstOrNull()
    // O sinal mais fresco é o lido agora do WifiManager; nome e BSSID vêm de quem os tiver.
    val info = when {
        doGerenciador.valido() && (doGerenciador?.bssid != BSSID_ESCONDIDO || doSistema == null) -> doGerenciador
        doSistema.valido() -> doSistema
        doGerenciador.valido() -> doGerenciador
        else -> doSistema
    }
    val conectado = redes.isNotEmpty() || (doGerenciador != null && (doGerenciador.networkId != -1 || doGerenciador.valido()))
    return EstadoWifi(ligado, ligado && conectado, if (ligado && conectado) info else null, local)
}

/** Abre o painel de Wi-Fi (ou as configurações). */
fun abrirConfigWifi(c: Context) {
    runCatching { c.startActivity(Intent(Settings.Panel.ACTION_WIFI)) }.onFailure { c.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
}

fun abrirConfigLocalizacao(c: Context) {
    runCatching { c.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) }.onFailure { c.startActivity(Intent(Settings.ACTION_SETTINGS)) }
}

/**
 * Mostra o que impede a ferramenta de Wi-Fi de funcionar, com o que fazer. Devolve true quando dá para
 * mostrar a ferramenta. precisaSinal: a ferramenta usa o RSSI da conexão. precisaNome: usa o nome da rede.
 */
@Composable
fun portaWifi(e: EstadoWifi, precisaSinal: Boolean = true, precisaNome: Boolean = false): Boolean {
    val c = LocalContext.current
    when {
        !e.ligado -> OdEstadoRecurso(OdTipoEstado.Indisponivel, "Wi-Fi desligado", "Ligue o Wi-Fi e conecte a uma rede.", acao = "Abrir Wi-Fi", aoAgir = { abrirConfigWifi(c) })
        !e.conectado -> OdEstadoRecurso(OdTipoEstado.Indisponivel, "Sem conexão Wi-Fi", "O Wi-Fi está ligado, mas não conectado a nenhuma rede.", acao = "Abrir Wi-Fi", aoAgir = { abrirConfigWifi(c) })
        precisaSinal && e.rssi == null && !e.localizacaoLigada -> AvisoLocalizacaoDesligada("Sem a localização do aparelho, o Android não informa o sinal do Wi-Fi para apps.")
        precisaSinal && e.rssi == null -> OdEstadoRecurso(OdTipoEstado.Medindo, "Lendo o sinal", "Conectado ao Wi-Fi. Esperando o Android informar o sinal da rede.")
        precisaNome && e.ssid == null && !e.localizacaoLigada -> AvisoLocalizacaoDesligada("Sem a localização do aparelho, o Android esconde o nome da rede Wi-Fi.")
        else -> return true
    }
    return false
}

@Composable
fun AvisoLocalizacaoDesligada(texto: String) {
    val c = LocalContext.current
    OdEstadoRecurso(OdTipoEstado.Indisponivel, "Localização do aparelho desligada", "$texto Ligue a localização nas configurações rápidas ou toque abaixo.",
        acao = "Ligar localização", aoAgir = { abrirConfigLocalizacao(c) })
}
