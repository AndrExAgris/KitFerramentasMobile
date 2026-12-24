package io.github.andrexagris.ferramentas.ui.ferramentas.internet

import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.layout.Column
import io.github.andrexagris.opendesign.OdTipoEstado
import io.github.andrexagris.opendesign.OdEstadoRecurso
import io.github.andrexagris.ferramentas.ui.ferramentas.FtVerTambem
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLeitura
import io.github.andrexagris.ferramentas.logica.textoOcupacao
import io.github.andrexagris.ferramentas.logica.canais5
import io.github.andrexagris.ferramentas.logica.canais24
import io.github.andrexagris.ferramentas.logica.RedeNoAr
import io.github.andrexagris.ferramentas.logica.qualidadeWifi
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.servicos.MotorWifi
import io.github.andrexagris.ferramentas.base.Sons
import io.github.andrexagris.ferramentas.base.AvisoLocalizacaoDesligada
import io.github.andrexagris.ferramentas.base.portaWifi
import io.github.andrexagris.ferramentas.base.localizacaoLigada
import io.github.andrexagris.ferramentas.base.rememberEstadoWifi
import androidx.compose.runtime.rememberUpdatedState
import io.github.andrexagris.ferramentas.base.compartilharImagem
import io.github.andrexagris.ferramentas.base.gerarCodigo
import io.github.andrexagris.ferramentas.base.infoRede
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.base.textoQrWifi
import io.github.andrexagris.ferramentas.catalogo.Permissao
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.GraficoBase
import io.github.andrexagris.ferramentas.ui.ferramentas.Marca
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.TelaDeFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.com
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdEscalaArco
import io.github.andrexagris.opendesign.OdFaixa
import io.github.andrexagris.ferramentas.ui.ferramentas.FtGraficoAoVivo
import io.github.andrexagris.ferramentas.ui.ferramentas.linha
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdInstrumento
import io.github.andrexagris.opendesign.OdLeitura
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaInterruptor
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTamanhoLeitura
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import io.github.andrexagris.opendesign.OdTipoFaixa
import io.github.andrexagris.opendesign.odFormatar
import kotlinx.coroutines.delay

fun telasWifi(): Map<String, TelaDeFerramenta> = mapOf(
    "internet.wifi-info" com { InfoWifi() },
    "internet.redes-proximas" com { RedesProximas() },
    "internet.melhor-canal" com { MelhorCanal() },
    "internet.ponto-cego".com(listOf(Permissao.Localizacao)) { PontoCego() },
    "internet.wifi-qr" com { WifiQr() },
)

fun canalDe(freqMhz: Int): Int = when {
    freqMhz == 2484 -> 14
    freqMhz in 2412..2472 -> (freqMhz - 2407) / 5
    freqMhz in 5000..5900 -> (freqMhz - 5000) / 5
    freqMhz in 5925..7125 -> (freqMhz - 5950) / 5
    else -> 0
}

fun bandaDe(freqMhz: Int): String = when { freqMhz < 3000 -> "2,4 GHz"; freqMhz < 5925 -> "5 GHz"; else -> "6 GHz" }

private fun padraoWifi(p: Int): String? = when (p) {
    ScanResult.WIFI_STANDARD_LEGACY -> "Wi-Fi 1–3 (a/b/g)"
    ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4 (n)"
    ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5 (ac)"
    ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6 (ax)"
    ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 7 (be)"
    else -> null
}

private fun seguranca(caps: String): String = when {
    "WPA3" in caps || "SAE" in caps -> "WPA3"
    "WPA2" in caps || "RSN" in caps -> "WPA2"
    "WPA" in caps -> "WPA"
    "WEP" in caps -> "WEP"
    else -> "Aberta"
}

@Composable
private fun InfoWifi() {
    val c = LocalContext.current
    val wifi = rememberEstadoWifi()
    DisposableEffect(Unit) { MotorWifi.adquirir(c, "wifi.info"); onDispose { MotorWifi.liberar("wifi.info") } }
    val serie = MotorWifi.rssi
    if (!portaWifi(wifi, precisaSinal = false)) return
    val info = wifi.info
    val rede = remember(wifi.bssid, wifi.conectado, io.github.andrexagris.ferramentas.base.rememberAoRetomar()) { c.infoRede() }
    FtColuna {
        if (wifi.dadosEscondidos) {
            if (!wifi.localizacaoLigada) AvisoLocalizacaoDesligada("O Android esconde o nome da rede e o BSSID quando a localização está desligada.")
            else FtNota("O Android escondeu o nome da rede e o BSSID. Isso acontece quando o app tem só a localização aproximada: permita a localização precisa nas configurações do app.")
        }
        FtPainel(titulo = wifi.ssid ?: "Rede Wi-Fi") {
            FtLeitura(wifi.rssi?.let { io.github.andrexagris.ferramentas.base.leitura(it.toFloat()) } ?: "—", unidade = "dBm", tamanho = OdTamanhoLeitura.Destaque)
            wifi.rssi?.let { androidx.compose.material3.Text("Sinal ${qualidadeWifi(it).lowercase()}. Quanto mais perto de zero, mais forte.", style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2) }
            FtGraficoAoVivo(listOf(serie.linha("Sinal")), "Sinal do Wi-Fi, RSSI (dBm)", minimo = -100f, maximo = -20f)
        }
        if (info != null) FtInfos("Conexão", listOf(
            "BSSID" to (wifi.bssid ?: "Escondido pelo Android"),
            "Frequência" to wifi.frequencia?.let { "$it MHz (${bandaDe(it)})" },
            "Canal" to wifi.frequencia?.let { canalDe(it).toString() },
            "Padrão" to padraoWifi(info.wifiStandard),
            "Velocidade do link" to info.rxLinkSpeedMbps.takeIf { it > 0 }?.let { "↓ $it / ↑ ${info.txLinkSpeedMbps} Mb/s" },
            "Segurança" to segurancaAtual(info.currentSecurityType),
        ))
        FtInfos("Rede", listOf(
            "IP" to rede?.ipv4?.hostAddress?.let { "$it/${rede.prefixo}" },
            "Gateway" to rede?.gateway?.hostAddress,
            "DNS" to rede?.dns?.joinToString { it.hostAddress ?: "" }?.ifBlank { null },
            "IPv6" to rede?.ipv6?.firstOrNull()?.hostAddress,
            "MTU" to rede?.mtu?.takeIf { it > 0 }?.toString(),
        ))
        FtVerTambem("internet.melhor-canal", "internet.ponto-cego", "internet.velocidade")
    }
}

private fun segurancaAtual(t: Int): String = when (t) {
    WifiInfo.SECURITY_TYPE_OPEN -> "Aberta"; WifiInfo.SECURITY_TYPE_WEP -> "WEP"; WifiInfo.SECURITY_TYPE_PSK -> "WPA2"
    WifiInfo.SECURITY_TYPE_SAE -> "WPA3"; WifiInfo.SECURITY_TYPE_EAP -> "Empresarial (EAP)"; WifiInfo.SECURITY_TYPE_OWE -> "Aberta melhorada (OWE)"
    else -> "Outra"
}

/** Busca de redes Wi-Fi em andamento: o que foi lido e quando. */
class VarreduraWifi(val redes: List<ScanResult>, val buscando: Boolean, val ultima: Long?, val procurar: () -> Boolean)

private const val INTERVALO_BUSCA_MS = 35_000L // o Android só aceita 4 buscas a cada 2 minutos

/**
 * Varredura de redes Wi-Fi: procura ao abrir e de novo a cada 35 s com a tela na frente, dentro do limite do Android.
 * Só busca com a localização ligada ([ligada]).
 */
@SuppressLint("MissingPermission")
@Composable
fun rememberVarreduraWifi(ligada: Boolean): VarreduraWifi {
    val c = LocalContext.current
    val wm = remember { c.applicationContext.getSystemService(WifiManager::class.java) }
    fun ler(): List<ScanResult> = runCatching { wm.scanResults }.getOrNull().orEmpty()
    var resultados by remember { mutableStateOf(ler()) }
    var buscando by remember { mutableStateOf(false) }
    var ultima by remember { mutableStateOf<Long?>(null) }
    DisposableEffect(Unit) {
        val r = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, i: Intent) {
                resultados = ler(); buscando = false
                if (i.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false)) ultima = System.currentTimeMillis()
            }
        }
        c.registerReceiver(r, IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION))
        onDispose { c.unregisterReceiver(r) }
    }
    @Suppress("DEPRECATION")
    val procurar = { runCatching { wm.startScan() }.getOrDefault(false).also { if (it) buscando = true } }
    val dono = androidx.lifecycle.compose.LocalLifecycleOwner.current
    LaunchedEffect(ligada) {
        if (ligada) dono.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            while (true) { if (!procurar()) resultados = ler(); delay(8000); buscando = false; delay(INTERVALO_BUSCA_MS - 8000) }
        }
    }
    return VarreduraWifi(resultados, buscando, ultima, procurar)
}

private fun nomeDaRede(r: ScanResult): String? = r.wifiSsid?.toString()?.trim('"')?.ifBlank { null }

@Composable
private fun RedesProximas() {
    val c = LocalContext.current
    val localLigada = io.github.andrexagris.ferramentas.base.rememberEstadoDoSistema(android.location.LocationManager.MODE_CHANGED_ACTION) { c.localizacaoLigada() }
    val v = rememberVarreduraWifi(localLigada)
    val wifi = rememberEstadoWifi(5000)
    var banda by rememberSaveable { mutableStateOf("2,4 GHz") }
    val toasts = io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts.current
    val porBanda = remember(v.redes) { v.redes.groupBy { bandaDe(it.frequency) }.mapValues { (_, l) -> l.sortedByDescending { it.level } } }
    val daBanda = porBanda[banda].orEmpty()
    if (!localLigada) { AvisoLocalizacaoDesligada("Sem a localização do aparelho, o Android não entrega a lista de redes Wi-Fi para apps."); return }
    FtColuna {
        OdSegmentado(listOf("2,4 GHz", "5 GHz", "6 GHz").map { it to (porBanda[it]?.let { l -> "$it (${l.size})" } ?: it) }, banda, { banda = it })
        if (daBanda.isEmpty()) {
            if (v.buscando) OdEstadoRecurso(OdTipoEstado.Medindo, "Procurando redes", "Leva alguns segundos.")
            else OdEstadoRecurso(OdTipoEstado.Indisponivel, "Nenhuma rede em $banda", if (v.redes.isEmpty()) "Confira se o Wi-Fi está ligado." else "As redes por perto estão nas outras faixas, ou o celular não alcança esta.")
        } else FtPainel(titulo = "Canais") { GraficoCanais(daBanda, banda) }
        OdBotao("Procurar de novo", { if (!v.procurar()) toasts.mostrar("O Android limita a 4 buscas a cada 2 minutos. Tente daqui a pouco.", io.github.andrexagris.opendesign.OdTipoToast.Aviso) }, Modifier.fillMaxWidth(), carregando = v.buscando)
        if (daBanda.isNotEmpty()) OdGrupoConfig(if (daBanda.size == 1) "1 rede" else "${daBanda.size} redes") {
            daBanda.forEach { r ->
                val minha = wifi.bssid != null && r.BSSID == wifi.bssid
                OdLinhaConfig(nomeDaRede(r) ?: "Rede oculta",
                    descricao = listOfNotNull(if (minha) "conectada" else null, "canal ${canalDe(r.frequency)}", "${larguraCanal(r)} MHz", seguranca(r.capabilities), padraoWifi(r.wifiStandard)).joinToString(" · "),
                    icone = if (minha) io.github.andrexagris.opendesign.OdIcones.Marca else io.github.andrexagris.ferramentas.ui.FtIcones.Wifi) {
                    Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                        androidx.compose.material3.Text(qualidadeWifi(r.level), style = OdTema.tipografia.ui, color = OdTema.cores.texto)
                        androidx.compose.material3.Text("${r.level} dBm", style = OdTema.tipografia.uiPequeno.copy(fontFeatureSettings = "tnum"), color = OdTema.cores.texto2)
                    }
                }
            }
        }
        FtNota("A lista se atualiza sozinha a cada 35 segundos${v.ultima?.let { ", a última às ${io.github.andrexagris.ferramentas.base.formatarHora(it)}" } ?: ""}. O Android não permite buscar mais rápido.")
    }
}

fun larguraCanal(r: ScanResult): Int = when (r.channelWidth) {
    ScanResult.CHANNEL_WIDTH_40MHZ -> 40; ScanResult.CHANNEL_WIDTH_80MHZ -> 80; ScanResult.CHANNEL_WIDTH_160MHZ, ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 160
    ScanResult.CHANNEL_WIDTH_320MHZ -> 320; else -> 20
}

/** Gráfico de canais: cada rede é uma curva centrada no canal, larga como a faixa ocupada, alta como o sinal. */
@Composable
private fun GraficoCanais(redes: List<ScanResult>, banda: String) {
    val c = OdTema.cores
    val (fMin, fMax) = when (banda) { "2,4 GHz" -> 2400 to 2490; "5 GHz" -> 5150 to 5850; else -> 5925 to 7125 }
    val cores = listOf(c.secundaria.cor, c.graficoX, c.graficoY, c.graficoZ, c.primaria.cor, c.info.cor)
    val canais = when (banda) {
        "2,4 GHz" -> (1..13).map { it to 2407 + it * 5 }
        "5 GHz" -> listOf(36, 52, 64, 100, 116, 132, 149, 165).map { it to 5000 + it * 5 }
        else -> listOf(1, 33, 65, 97, 129, 161, 193, 225).map { it to 5950 + it * 5 }
    }
    GraficoBase(
        eixoY = "Sinal (dBm)", eixoX = "Canal ($banda)",
        yMin = -100.0, yMax = -30.0, marcasY = listOf(-100.0, -90.0, -80.0, -70.0, -60.0, -50.0, -40.0, -30.0), casasY = 0,
        marcasX = canais.map { (ch, f) -> Marca((f - fMin).toFloat() / (fMax - fMin), ch.toString()) },
        descricao = "Gráfico de canais com ${redes.size} redes em $banda", modifier = Modifier, altura = 190.dp,
    ) { area, y ->
        redes.forEachIndexed { i, r ->
            val centro = if (r.centerFreq0 > 0 && larguraCanal(r) > 20) r.centerFreq0 else r.frequency
            val meia = larguraCanal(r) / 2f
            val x0 = area.left + (centro - meia - fMin) / (fMax - fMin) * area.width
            val x1 = area.left + (centro + meia - fMin) / (fMax - fMin) * area.width
            val topo = y(r.level.toDouble().coerceIn(-100.0, -30.0))
            val p = Path().apply { moveTo(x0, area.bottom); cubicTo(x0, topo, x1, topo, x1, area.bottom) }
            drawPath(p, cores[i % cores.size], style = Stroke(1.5.dp.toPx()))
        }
    }
}

@Composable
private fun MelhorCanal() {
    val c = LocalContext.current
    val localLigada = io.github.andrexagris.ferramentas.base.rememberEstadoDoSistema(android.location.LocationManager.MODE_CHANGED_ACTION) { c.localizacaoLigada() }
    val v = rememberVarreduraWifi(localLigada)
    val wifi = rememberEstadoWifi(5000)
    if (!localLigada) { AvisoLocalizacaoDesligada("Sem a localização do aparelho, o Android não entrega a lista de redes Wi-Fi para apps."); return }
    // A própria rede não conta: ela muda de canal junto com o roteador.
    val vizinhas = v.redes.filter { r -> r.BSSID != wifi.bssid && (wifi.ssid == null || nomeDaRede(r) != wifi.ssid) }
    fun noAr(l: List<ScanResult>) = l.map { r -> RedeNoAr(if (r.centerFreq0 > 0 && larguraCanal(r) > 20) r.centerFreq0 else r.frequency, larguraCanal(r), r.level) }
    val meuCanal = wifi.frequencia?.let { canalDe(it) }
    val minhaBanda = wifi.frequencia?.let { bandaDe(it) }
    FtColuna {
        if (v.redes.isEmpty()) {
            if (v.buscando || v.ultima == null) OdEstadoRecurso(OdTipoEstado.Medindo, "Procurando redes", "Leva alguns segundos. O Wi-Fi precisa estar ligado.")
            else OdEstadoRecurso(OdTipoEstado.Indisponivel, "Nenhuma rede encontrada", "Sem redes por perto, qualquer canal serve. Se houver redes, confira se o Wi-Fi está ligado.")
            return@FtColuna
        }
        listOf("2,4 GHz" to canais24(noAr(vizinhas.filter { it.frequency < 3000 })), "5 GHz" to canais5(noAr(vizinhas.filter { it.frequency in 5000..5924 }))).forEach { (banda, opcoes) ->
            val melhor = opcoes.first()
            val atual = if (banda == minhaBanda && meuCanal != null) opcoes.firstOrNull { meuCanal in it.canal..it.ate } else null
            FtPainel(titulo = "Melhor canal em $banda") {
                FtLeitura(melhor.canal.toString(), unidade = if (melhor.ate == melhor.canal) "canal" else "canal (ocupa até o ${melhor.ate})", tamanho = OdTamanhoLeitura.Destaque)
                if (banda == minhaBanda && meuCanal != null) androidx.compose.material3.Text(when {
                    atual == null -> "Seu roteador está no canal $meuCanal, que divide espaço com os vizinhos."
                    atual.canal == melhor.canal -> "Seu roteador já está no melhor lugar (canal $meuCanal)."
                    (atual.interferenciaDbm ?: -100.0) - (melhor.interferenciaDbm ?: -100.0) < 6 -> "Seu roteador está no canal $meuCanal. A diferença é pequena: não compensa trocar."
                    else -> "Seu roteador está no canal $meuCanal. Trocar deve melhorar a conexão."
                }, style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
            }
            FtInfos("Ocupação em $banda", opcoes.sortedBy { it.canal }.map { o ->
                o.nome + (if (o.dfs) " (DFS)" else "") to textoOcupacao(o.interferenciaDbm) + (o.interferenciaDbm?.let { " (${num(it, 0)} dBm)" } ?: "")
            })
        }
        FtNota("A conta soma a força das redes vizinhas em cada canal, sem contar a sua. A troca é feita nas configurações do roteador. Os canais DFS dividem espaço com radares: o roteador demora a ligar neles e pode trocar sozinho.")
        FtVerTambem("internet.redes-proximas")
    }
}

@Composable
private fun PontoCego() {
    val wifi = rememberEstadoWifi(500)
    var som by rememberSaveable { mutableStateOf(false) }
    val c = LocalContext.current
    DisposableEffect(Unit) { MotorWifi.adquirir(c, "wifi.ponto-cego"); onDispose { MotorWifi.liberar("wifi.ponto-cego") } }
    val serie = MotorWifi.rssi
    // rememberUpdatedState: o laço do som lê sempre o sinal atual (sem isso, ficava com o da abertura).
    val rssiAtual by rememberUpdatedState(wifi.rssi)
    LaunchedEffect(som) { while (som) { rssiAtual?.let { Sons.bipe(400.0 + (it + 100) * 15.0, 60) }; delay(700) } }
    io.github.andrexagris.ferramentas.base.ManterTelaLigada()
    if (!portaWifi(wifi)) return
    val rssi = (wifi.rssi ?: return).toFloat()
    val estado = qualidadeWifi(rssi.toInt()).let { if (it == "Muito fraco") "Ponto cego" else it }
    FtColuna {
        OdInstrumento(estado, rssi > -67, leitura = { OdLeitura(odFormatar(rssi.toDouble(), 0), unidade = "dBm", tamanho = OdTamanhoLeitura.Destaque, largura = 4) }) {
            OdEscalaArco(rssi, -90f, -30f, passoMenor = 5f, passoMaior = 10f, faixas = listOf(OdFaixa(-67f, -30f, OdTipoFaixa.Ok), OdFaixa(-80f, -67f, OdTipoFaixa.Atencao)))
        }
        FtGraficoAoVivo(listOf(serie.linha("Sinal")), "Sinal do Wi-Fi, RSSI (dBm)", minimo = -100f, maximo = -20f)
        OdGrupoConfig(null) { OdLinhaInterruptor("Som do sinal", som, { som = it }, "Mais agudo com sinal mais forte") }
        io.github.andrexagris.ferramentas.ui.ferramentas.FtAvisoVolume(som)
        FtInfos(null, listOf("Mínimo" to serie.pontos.minOrNull()?.let { "${it.toInt()} dBm" }, "Máximo" to serie.pontos.maxOrNull()?.let { "${it.toInt()} dBm" }))
        FtNota("Ande devagar pela casa olhando o número. Abaixo de −75 dBm, chamadas de vídeo e jogos começam a falhar.")
    }
}

@Composable
private fun WifiQr() {
    val c = LocalContext.current
    val wifi = rememberEstadoWifi(5000)
    var ssid by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(wifi.ssid) { if (ssid.isEmpty()) wifi.ssid?.let { ssid = it } }
    var senha by rememberSaveable { mutableStateOf("") }
    var tipo by rememberSaveable { mutableStateOf("WPA") }
    var oculta by rememberSaveable { mutableStateOf(false) }
    // WPA exige de 8 a 63 caracteres: um código com senha menor abre no outro celular e falha sem explicar.
    val erroSenha = when { tipo == "WPA" && senha.length !in 8..63 -> "A senha do Wi-Fi tem de 8 a 63 caracteres."; tipo == "WEP" && senha.isEmpty() -> "Digite a senha."; else -> null }
    val pronto = ssid.isNotBlank() && erroSenha == null
    val texto = textoQrWifi(ssid, senha, tipo, oculta)
    val bmp = remember(texto, pronto) { if (pronto) runCatching { gerarCodigo(texto) }.getOrNull() else null }
    FtColuna {
        FtCampo(ssid, { ssid = it }, "Nome da rede (SSID)")
        OdSegmentado(listOf("WPA" to "WPA/WPA3", "WEP" to "WEP", "nopass" to "Aberta"), tipo, { tipo = it })
        if (tipo != "nopass") FtCampo(senha, { senha = it }, "Senha", teclado = androidx.compose.ui.text.input.KeyboardType.Ascii, erro = if (senha.isNotEmpty()) erroSenha else null, ajuda = "O código aparece quando a senha estiver completa. Ela não sai do celular.")
        OdGrupoConfig(null) { OdLinhaInterruptor("Rede oculta", oculta, { oculta = it }) }
        if (bmp != null) {
            FtPainel { Image(bmp.asImageBitmap(), "QR Code da rede $ssid", Modifier.fillMaxWidth().aspectRatio(1f)) }
            OdBotao("Compartilhar imagem", { compartilharImagem(c, "wifi-$ssid.png", bmp) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
        }
        FtNota("Aponte a câmera de outro celular para o código para conectar sem digitar. O Android não deixa apps lerem a senha salva, por isso ela é digitada aqui.")
    }
}
