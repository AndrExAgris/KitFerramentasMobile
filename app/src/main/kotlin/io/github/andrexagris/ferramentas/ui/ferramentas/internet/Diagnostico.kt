package io.github.andrexagris.ferramentas.ui.ferramentas.internet

import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.cancel
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.CoroutineScope
import kotlin.coroutines.resume
import java.util.concurrent.atomic.AtomicInteger
import java.net.URI
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.runtime.LaunchedEffect
import android.os.SystemClock
import android.net.NetworkCapabilities
import android.net.ConnectivityManager
import android.content.Context
import io.github.andrexagris.opendesign.odClicavel
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.ferramentas.ui.ferramentas.FtVerTambem
import io.github.andrexagris.ferramentas.ui.ferramentas.FtTituloSecao
import io.github.andrexagris.ferramentas.ui.ferramentas.FtResultado
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBarra
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampoEndereco
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLeitura
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.logica.resumoWhois
import io.github.andrexagris.ferramentas.logica.formatarMac
import io.github.andrexagris.ferramentas.logica.lerMac
import io.github.andrexagris.ferramentas.logica.limparEndereco
import io.github.andrexagris.ferramentas.base.tcpResponde
import io.github.andrexagris.ferramentas.base.rememberAoRetomar
import io.github.andrexagris.ferramentas.base.abrirConfigWifi
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.andrexagris.ferramentas.base.PORTAS_COMUNS
import io.github.andrexagris.ferramentas.base.Serie
import io.github.andrexagris.ferramentas.base.copiarTexto
import io.github.andrexagris.ferramentas.base.formatarDataHora
import io.github.andrexagris.ferramentas.base.formatarVelocidade
import io.github.andrexagris.ferramentas.base.infoRede
import io.github.andrexagris.ferramentas.base.ipv4ParaInt
import io.github.andrexagris.ferramentas.base.mascaraDe
import io.github.andrexagris.ferramentas.base.nomeReverso
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.base.paraInt
import io.github.andrexagris.ferramentas.base.paraIpv4
import io.github.andrexagris.ferramentas.base.pingUmaVez
import io.github.andrexagris.ferramentas.base.rememberComPermissao
import io.github.andrexagris.ferramentas.base.resolver
import io.github.andrexagris.ferramentas.base.tcpAberta
import io.github.andrexagris.ferramentas.catalogo.Permissao
import io.github.andrexagris.ferramentas.dados.BancoDados
import io.github.andrexagris.ferramentas.dados.ItemSalvo
import io.github.andrexagris.ferramentas.dados.Tipos
import io.github.andrexagris.ferramentas.dados.rememberAjusteBool
import io.github.andrexagris.ferramentas.servicos.ChavesPeriodicas
import io.github.andrexagris.ferramentas.servicos.TrabalhoPeriodico
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotaoMedir
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLado
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.ferramentas.ui.ferramentas.TelaDeFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.com
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdEstadoRecurso
import io.github.andrexagris.ferramentas.ui.ferramentas.FtGraficoAoVivo
import io.github.andrexagris.ferramentas.ui.ferramentas.linha
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdLinhaAcao
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaInterruptor
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTamanhoLeitura
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import io.github.andrexagris.opendesign.OdTipoEstado
import io.github.andrexagris.opendesign.OdTipoToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.xbill.DNS.Lookup
import org.xbill.DNS.SimpleResolver
import org.xbill.DNS.Type
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.Socket
import java.net.URL
import java.time.Duration
import kotlin.math.abs
import kotlin.random.Random

fun telasDiagnostico(): Map<String, TelaDeFerramenta> = mapOf(
    "internet.lan" com { ScannerLan() },
    "internet.ping" com { PingTela() },
    "internet.traceroute" com { Traceroute() },
    "internet.portas" com { ScannerPortas() },
    "internet.dns" com { ConsultaDns() },
    "internet.whois" com { Whois() },
    "internet.ip-externo" com { IpExterno() },
    "internet.velocidade" com { TesteVelocidade() },
    "internet.wake-on-lan" com { WakeOnLan() },
    "internet.servicos" com { DescobertaServicos() },
    "internet.monitor-hosts".com(emptyList()) { MonitorHosts() },
)

private data class Dispositivo(val ip: String, val nome: String?, val ms: Long?, val portas: List<Int>, val gateway: Boolean, val proprio: Boolean)

@Composable
private fun ScannerLan() {
    val c = LocalContext.current
    val achados = remember { mutableStateMapOf<String, Dispositivo>() }
    var progresso by remember { mutableStateOf(0f) }
    var rodando by remember { mutableStateOf(false) }
    var terminou by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    val escopo = rememberCoroutineScope()
    val retomadas = rememberAoRetomar()
    val rede = remember(retomadas) { c.infoRede() }
    if (rede?.ipv4 == null || !rede.wifi) {
        OdEstadoRecurso(OdTipoEstado.Indisponivel, "Sem rede local", "Conecte a uma rede Wi-Fi para procurar aparelhos.", acao = "Abrir Wi-Fi", aoAgir = { abrirConfigWifi(c) })
        return
    }
    val prefixo = rede.prefixo.coerceIn(24, 30)
    val base = rede.ipv4.paraInt() and mascaraDe(prefixo)
    val total = (1 shl (32 - prefixo)) - 2
    fun iniciar() {
        achados.clear(); rodando = true; terminou = false; progresso = 0f
        job = escopo.launch(Dispatchers.IO) {
            val sem = Semaphore(48)
            val feitos = AtomicInteger(0)
            val portasTeste = listOf(80, 443, 22, 445, 139, 62078, 8080, 554, 9100, 8008, 1883)
            coroutineScope {
                (1..total).map { i ->
                    async {
                        sem.withPermit {
                            val ip = (base + i).paraIpv4()
                            val ms = tempoDeResposta(ip, portasTeste.take(4))
                            if (ms != null) {
                                achados[ip] = Dispositivo(ip, null, ms, emptyList(), ip == rede.gateway?.hostAddress, ip == rede.ipv4.hostAddress)
                                val nome = nomeReverso(ip)
                                val portas = portasTeste.filter { tcpAberta(ip, it, 300) != null }
                                achados[ip]?.let { achados[ip] = it.copy(nome = nome, portas = portas) }
                            }
                            progresso = feitos.incrementAndGet().toFloat() / total
                        }
                    }
                }.awaitAll()
            }
            rodando = false; terminou = true
        }
    }
    FtColuna {
        FtInfos("Rede", listOf("Faixa" to "${base.paraIpv4()}/$prefixo", "Este aparelho" to rede.ipv4.hostAddress, "Roteador" to rede.gateway?.hostAddress))
        FtBotaoMedir(rodando, { if (it) iniciar() else { job?.cancel(); rodando = false } }, iniciar = if (terminou) "Procurar de novo" else "Procurar aparelhos")
        if (rodando) FtProgresso(progresso, "Procurando na rede")
        if (terminou && achados.isEmpty()) OdEstadoRecurso(OdTipoEstado.Indisponivel, "Nenhum aparelho respondeu", "Algumas redes, como as de convidados, não deixam um aparelho ver o outro.")
        if (achados.isNotEmpty()) OdGrupoConfig(plural(achados.size, "aparelho", "aparelhos")) {
            achados.values.sortedBy { ipv4ParaInt(it.ip)?.toLong()?.and(0xFFFFFFFFL) }.forEach { d ->
                val papel = when { d.proprio -> "este aparelho"; d.gateway -> "roteador"; else -> null }
                OdLinhaConfig(d.nome ?: d.ip, descricao = listOfNotNull(if (d.nome != null) d.ip else null, papel,
                    d.portas.takeIf { it.isNotEmpty() }?.joinToString { "$it ${PORTAS_COMUNS[it] ?: ""}".trim() }).joinToString(" · ").ifBlank { null },
                    icone = when { d.proprio -> FtIcones.DeviceMobile; d.gateway -> FtIcones.Router; else -> FtIcones.DevicesSearch }) {
                    Text(d.ms?.let { "$it ms" } ?: "", style = OdTema.tipografia.ui.copy(fontFeatureSettings = "tnum"))
                }
            }
        }
        if (rede.prefixo < 24) FtNota("A sua rede é maior que isso (/${rede.prefixo}): a busca cobre os 254 endereços vizinhos deste aparelho.")
        FtNota("Aparelhos com o firewall fechado podem não responder e ficam de fora. O Android não deixa apps lerem o MAC nem o fabricante.")
    }
}

/** Tempo até o aparelho dar sinal de vida, por ping ou por uma porta (aberta ou recusada: recusar também é responder). null se nada. */
private suspend fun tempoDeResposta(ip: String, portas: List<Int>): Long? {
    val t0 = System.nanoTime()
    if (runCatching { InetAddress.getByName(ip).isReachable(400) }.getOrDefault(false)) return (System.nanoTime() - t0) / 1_000_000
    for (p in portas) tcpResponde(ip, p, 250)?.let { return it }
    return null
}

private fun plural(n: Int, um: String, varios: String) = if (n == 1) "1 $um" else "$n $varios"

/** Barra de progresso com o texto e a porcentagem. */
@Composable
private fun FtProgresso(fracao: Float, texto: String) = FtPainel { FtBarra(texto, fracao, 1f, "${(fracao * 100).toInt()}%") }

@Composable
private fun PingTela() {
    var host by rememberSaveable { mutableStateOf("8.8.8.8") }
    var alvo by remember { mutableStateOf("") }
    var erro by remember { mutableStateOf<String?>(null) }
    var rodando by remember { mutableStateOf(false) }
    val tempos = remember { mutableStateListOf<Double?>() }
    val serie = remember { Serie(60) }
    val escopo = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    val ok = tempos.filterNotNull()
    val jitter = if (ok.size > 1) ok.zipWithNext { a, b -> abs(b - a) }.average() else null
    fun parar() { job?.cancel(); rodando = false }
    fun iniciar() {
        job?.cancel()
        val h = limparEndereco(host) ?: return
        rodando = true; erro = null; alvo = h; tempos.clear(); serie.limpar()
        job = escopo.launch {
            if (resolver(h) == null) { erro = NAO_ENCONTRADO; rodando = false; return@launch }
            while (isActive) { val p = pingUmaVez(h); tempos += p.ms; serie.add(p.ms?.toFloat() ?: Float.NaN); delay(1000) }
        }
    }
    FtColuna {
        FtCampoEndereco(host, { host = it; erro = null }, erro = erro, aoEnviar = { iniciar() })
        FtBotaoMedir(rodando, { if (it) iniciar() else parar() }, iniciar = "Iniciar ping")
        if (tempos.isNotEmpty()) {
            FtPainel(titulo = "Resposta de $alvo") {
                FtLeitura(tempos.last()?.let { num(it, 1) } ?: "Sem resposta", unidade = if (tempos.last() != null) "ms" else null, tamanho = OdTamanhoLeitura.Destaque)
                ok.takeIf { it.isNotEmpty() }?.average()?.let { m ->
                    Text(when { m < 30 -> "Ótima para jogos e chamadas."; m < 80 -> "Boa para chamadas de vídeo e para a maioria dos jogos."; m < 150 -> "Serve para navegar; jogos rápidos sofrem atraso."; else -> "Alta: chamadas e jogos ficam com atraso." },
                        style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
                }
                FtGraficoAoVivo(listOf(serie.linha("Latência")), "Latência (ms); falhas não aparecem na linha", minimo = 0f)
            }
            FtInfos("Estatísticas", listOf(
                "Enviados" to tempos.size.toString(),
                "Perda" to "${num((tempos.size - ok.size) * 100.0 / tempos.size, 0)}%",
                "Mínimo" to ok.minOrNull()?.let { "${num(it, 1)} ms" },
                "Média" to ok.takeIf { it.isNotEmpty() }?.average()?.let { "${num(it, 1)} ms" },
                "Máximo" to ok.maxOrNull()?.let { "${num(it, 1)} ms" },
                "Variação (jitter)" to jitter?.let { "${num(it, 1)} ms" },
            ))
            if (ok.isEmpty() && tempos.size >= 5) FtNota("Muitos sites e roteadores ignoram o ping de propósito: sem resposta não quer dizer que estão fora do ar.")
        }
    }
}

private const val NAO_ENCONTRADO = "Endereço não encontrado. Confira a escrita e a internet."

@Composable
private fun Traceroute() {
    var host by rememberSaveable { mutableStateOf("google.com") }
    val saltos = remember { mutableStateListOf<Triple<Int, String?, Double?>>() }
    var erro by remember { mutableStateOf<String?>(null) }
    var fim by remember { mutableStateOf<String?>(null) }
    var rodando by remember { mutableStateOf(false) }
    val escopo = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    fun iniciar() {
        job?.cancel()
        val h = limparEndereco(host) ?: return
        saltos.clear(); erro = null; fim = null; rodando = true
        job = escopo.launch {
            // Fixa o IP: um nome com vários endereços trocaria de destino no meio do caminho.
            val destino = resolver(h)?.hostAddress
            if (destino == null) { erro = NAO_ENCONTRADO; rodando = false; return@launch }
            var mudos = 0
            for (ttl in 1..30) {
                val p = pingUmaVez(destino, 2, ttl)
                val rtt = if (p.ok) p.ms else p.de?.let { pingUmaVez(it, 1).ms }
                saltos += Triple(ttl, p.de, rtt)
                mudos = if (p.de == null) mudos + 1 else 0
                if (p.de == destino || p.ok) { fim = "Chegou ao destino em ${plural(ttl, "salto", "saltos")}."; break }
                if (mudos == 8) { fim = "Parou aqui: 8 saltos seguidos sem resposta. O destino ou um roteador no caminho não responde a ping."; break }
            }
            if (fim == null) fim = "Não chegou ao destino em 30 saltos."
            rodando = false
        }
    }
    FtColuna {
        FtCampoEndereco(host, { host = it; erro = null }, erro = erro, aoEnviar = { iniciar() })
        FtBotaoMedir(rodando, { if (it) iniciar() else { job?.cancel(); rodando = false } }, iniciar = "Traçar o caminho")
        if (rodando) FtNota("Testando o salto ${saltos.size + 1}…")
        fim?.let { FtNota(it) }
        if (saltos.isNotEmpty()) OdGrupoConfig("Saltos") {
            saltos.forEach { (n, ip, ms) ->
                OdLinhaConfig("$n. ${ip ?: "Sem resposta"}") { Text(ms?.let { "${num(it, 1)} ms" } ?: "—", style = OdTema.tipografia.ui.copy(fontFeatureSettings = "tnum")) }
            }
        }
        FtNota("Cada salto é um roteador no caminho até o destino. \"Sem resposta\" é comum: muitos roteadores não respondem a ping.")
    }
}

@Composable
private fun ScannerPortas() {
    val c = LocalContext.current
    var host by rememberSaveable { mutableStateOf(c.infoRede()?.gateway?.hostAddress ?: "192.168.0.1") }
    var faixa by rememberSaveable { mutableStateOf("comuns") }
    var inicio by rememberSaveable { mutableStateOf("1") }
    var fim by rememberSaveable { mutableStateOf("1024") }
    val abertas = remember { mutableStateListOf<Pair<Int, Long>>() }
    var progresso by remember { mutableStateOf(0f) }
    var rodando by remember { mutableStateOf(false) }
    var terminou by remember { mutableStateOf<String?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    val escopo = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    val de = inicio.toIntOrNull(); val ate = fim.toIntOrNull()
    val faixaValida = faixa != "faixa" || (de != null && ate != null && de in 1..65535 && ate in de..65535)
    fun iniciar() {
        job?.cancel()
        val h = limparEndereco(host)
        if (h == null || !faixaValida) return
        rodando = true; terminou = null; erro = null; abertas.clear(); progresso = 0f
        val portas = when (faixa) { "comuns" -> PORTAS_COMUNS.keys.toList(); "1024" -> (1..1024).toList(); else -> (de!!..ate!!).toList() }
        job = escopo.launch(Dispatchers.IO) {
            val ip = resolver(h)?.hostAddress
            if (ip == null) { erro = NAO_ENCONTRADO; rodando = false; return@launch }
            val sem = Semaphore(100); val feitos = AtomicInteger(0)
            coroutineScope {
                portas.map { p -> async { sem.withPermit { tcpAberta(ip, p, 600)?.let { abertas += p to it }; progresso = feitos.incrementAndGet().toFloat() / portas.size } } }.awaitAll()
            }
            rodando = false; terminou = h
        }
    }
    FtColuna {
        FtCampoEndereco(host, { host = it; erro = null }, erro = erro, aoEnviar = { iniciar() })
        OdSegmentado(listOf("comuns" to "Comuns", "1024" to "1 a 1024", "faixa" to "Faixa"), faixa, { faixa = it })
        if (faixa == "faixa") {
            FtLado {
                FtCampo(inicio, { inicio = it.filter(Char::isDigit) }, "De", Modifier.weight(1f), numerico = true)
                FtCampo(fim, { fim = it.filter(Char::isDigit) }, "Até", Modifier.weight(1f), numerico = true)
            }
            if (!faixaValida) FtNota("Use portas de 1 a 65535, com a primeira menor ou igual à última.")
        }
        FtBotaoMedir(rodando, { if (it) iniciar() else { job?.cancel(); rodando = false } }, iniciar = "Procurar portas abertas")
        if (rodando) FtProgresso(progresso, "Verificando portas")
        if (abertas.isEmpty() && terminou != null) OdEstadoRecurso(OdTipoEstado.Indisponivel, "Nenhuma porta aberta", "$terminou não respondeu em nenhuma das portas testadas. Ele pode estar desligado ou com o firewall fechado.")
        if (abertas.isNotEmpty()) OdGrupoConfig(plural(abertas.size, "porta aberta", "portas abertas")) {
            abertas.sortedBy { it.first }.forEach { (p, ms) -> OdLinhaConfig("$p", descricao = PORTAS_COMUNS[p]) { Text("$ms ms", style = OdTema.tipografia.ui) } }
        }
        FtNota("Use só em redes e aparelhos seus ou com autorização.")
    }
}

@Composable
private fun ConsultaDns() {
    val c = LocalContext.current
    var nome by rememberSaveable { mutableStateOf("google.com") }
    var tipo by rememberSaveable { mutableStateOf("A") }
    var servidor by rememberSaveable { mutableStateOf("sistema") }
    var resposta by remember { mutableStateOf<Result<List<String>>?>(null) }
    var tempo by remember { mutableStateOf<Long?>(null) }
    var carregando by remember { mutableStateOf(false) }
    val escopo = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    val toasts = LocalToasts.current
    fun consultar() {
        val h = limparEndereco(nome) ?: return
        job?.cancel()
        job = escopo.launch {
            carregando = true
            val t0 = SystemClock.elapsedRealtime()
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val ip = if (servidor == "sistema") c.infoRede()?.dns?.firstOrNull()?.hostAddress ?: "1.1.1.1" else servidor
                    val l = Lookup(h, Type.value(tipo))
                    l.setResolver(SimpleResolver(ip).apply { timeout = Duration.ofSeconds(5) })
                    l.setCache(null)
                    val achados = l.run()
                    when (l.result) {
                        Lookup.SUCCESSFUL -> achados.map { "${it.rdataToString()}  (TTL ${it.ttl} s)" }
                        Lookup.HOST_NOT_FOUND -> error("O domínio $h não existe.")
                        Lookup.TYPE_NOT_FOUND -> error("O domínio existe, mas não tem registro do tipo $tipo.")
                        else -> error("O servidor DNS não respondeu. Confira a internet ou escolha outro servidor.")
                    }
                }.recoverCatching { e -> if (e is IllegalStateException) throw e else error("Não foi possível consultar. Confira a internet ou escolha outro servidor.") }
            }
            tempo = SystemClock.elapsedRealtime() - t0
            resposta = r; carregando = false
        }
    }
    FtColuna {
        FtCampoEndereco(nome, { nome = it }, rotulo = "Domínio", aoEnviar = { consultar() })
        OdSegmentado(listOf("A" to "A", "AAAA" to "AAAA", "MX" to "MX", "TXT" to "TXT", "NS" to "NS"), tipo, { tipo = it; resposta = null })
        Text(when (tipo) { "A" -> "A: endereço IPv4 do site."; "AAAA" -> "AAAA: endereço IPv6 do site."; "MX" -> "MX: servidores que recebem o e-mail do domínio."; "TXT" -> "TXT: textos do domínio, como as regras de e-mail."; else -> "NS: servidores que respondem pelo domínio." },
            style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
        OdSegmentado(listOf("sistema" to "Sistema", "1.1.1.1" to "Cloudflare", "8.8.8.8" to "Google", "9.9.9.9" to "Quad9"), servidor, { servidor = it; resposta = null })
        OdBotao("Consultar", { consultar() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, carregando = carregando)
        resposta?.onSuccess { r ->
            OdGrupoConfig("Registros $tipo${tempo?.let { " · $it ms" } ?: ""}") {
                r.forEach { linha -> OdLinhaAcao(linha.substringBefore("  (TTL"), { copiarTexto(c, linha.substringBefore("  (TTL")); toasts.mostrar("Copiado.") }, descricao = linha.substringAfter("  (", "").removeSuffix(")").ifBlank { null }) }
            }
            FtNota("Toque num registro para copiar. TTL é por quanto tempo a resposta pode ficar guardada.")
        }?.onFailure { OdEstadoRecurso(OdTipoEstado.Indisponivel, "Sem registros $tipo", it.message ?: "") }
    }
}

private suspend fun consultaWhois(servidor: String, pergunta: String): String = withContext(Dispatchers.IO) {
    Socket().use { s ->
        s.connect(InetSocketAddress(servidor, 43), 8000)
        s.soTimeout = 10000
        s.getOutputStream().write("$pergunta\r\n".toByteArray())
        s.getInputStream().bufferedReader(Charsets.UTF_8).readText()
    }
}

@Composable
private fun Whois() {
    val c = LocalContext.current
    var alvo by rememberSaveable { mutableStateOf("wikipedia.org") }
    var texto by remember { mutableStateOf<String?>(null) }
    var falhou by remember { mutableStateOf(false) }
    var carregando by remember { mutableStateOf(false) }
    val escopo = rememberCoroutineScope()
    val toasts = LocalToasts.current
    fun consultar() {
        // O whois é do domínio registrado: "www." não existe lá.
        val h = limparEndereco(alvo)?.removePrefix("www.") ?: return
        if (carregando) return
        escopo.launch {
            carregando = true; falhou = false; texto = null
            runCatching {
                val iana = consultaWhois("whois.iana.org", h)
                val ref = Regex("(?m)^(?:refer|whois):\\s*(\\S+)").find(iana)?.groupValues?.get(1)
                if (ref != null) consultaWhois(ref, h) else iana
            }.onSuccess { texto = it.trim() }.onFailure { falhou = true }
            carregando = false
        }
    }
    FtColuna {
        FtCampoEndereco(alvo, { alvo = it }, rotulo = "Domínio ou IP", aoEnviar = { consultar() })
        OdBotao("Consultar", { consultar() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, carregando = carregando)
        if (falhou) OdEstadoRecurso(OdTipoEstado.Indisponivel, "Não foi possível consultar", "Confira a internet. Algumas redes bloqueiam a porta 43, usada pelo whois: tente pelos dados móveis.")
        texto?.let { t ->
            val resumo = resumoWhois(t)
            if (resumo.isNotEmpty()) FtInfos("Resumo", resumo)
            FtPainel(titulo = "Resposta completa") { Text(t, style = OdTema.tipografia.codigo, color = OdTema.cores.texto) }
            OdBotao("Copiar resposta", { copiarTexto(c, t); toasts.mostrar("Copiado.") }, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun IpExterno() {
    var dados by remember { mutableStateOf<JSONObject?>(null) }
    var v6 by remember { mutableStateOf<String?>(null) }
    var erro by remember { mutableStateOf(false) }
    var carregando by remember { mutableStateOf(true) }
    var tentativa by remember { mutableStateOf(0) }
    LaunchedEffect(tentativa) {
        carregando = true; erro = false
        withContext(Dispatchers.IO) {
            fun ler(u: String) = (URL(u).openConnection() as HttpURLConnection).run { connectTimeout = 6000; readTimeout = 6000; try { inputStream.bufferedReader().readText() } finally { disconnect() } }
            runCatching { JSONObject(ler("https://ipinfo.io/json")) }.onSuccess { dados = it }.onFailure { erro = true }
            v6 = runCatching { ler("https://api64.ipify.org").trim().takeIf { ':' in it } }.getOrNull()
        }
        carregando = false
    }
    FtColuna {
        val d = dados
        if (erro) OdEstadoRecurso(OdTipoEstado.Indisponivel, "Não foi possível consultar", "Sem resposta do serviço. Confira a internet.", acao = "Tentar de novo", aoAgir = { tentativa++ })
        if (d == null) { if (!erro) FtNota("Consultando…"); return@FtColuna }
        FtResultado("IP externo", d.optString("ip"), detalhe = "Toque para copiar")
        v6?.takeIf { it != d.optString("ip") }?.let { FtResultado("IPv6", it, detalhe = "Toque para copiar") }
        FtInfos(null, listOf(
            "Provedor" to d.optString("org").replace(Regex("^AS\\d+ "), "").ifBlank { null },
            "Sistema autônomo" to Regex("^AS\\d+").find(d.optString("org"))?.value,
            "Nome reverso" to d.optString("hostname").ifBlank { null },
            "Cidade" to listOf(d.optString("city"), d.optString("region"), d.optString("country")).filter { it.isNotBlank() }.joinToString(", ").ifBlank { null },
            "Fuso" to d.optString("timezone").ifBlank { null },
        ))
        OdBotao("Atualizar", { tentativa++ }, Modifier.fillMaxWidth(), carregando = carregando)
        FtNota("Consulta os serviços ipinfo.io e ipify.org, que veem o seu IP como qualquer site vê. A cidade é aproximada: é a do provedor.")
    }
}

@Composable
private fun TesteVelocidade() {
    val c = LocalContext.current
    val banco = remember { BancoDados.de(c).itens() }
    val historico by produceState(emptyList<ItemSalvo>()) { banco.observar(Tipos.VELOCIDADE).collect { value = it } }
    val toasts = LocalToasts.current
    var fase by remember { mutableStateOf<FaseVelocidade?>(null) }
    var latencia by remember { mutableStateOf<Double?>(null) }
    var descida by remember { mutableStateOf<Double?>(null) }
    var subida by remember { mutableStateOf<Double?>(null) }
    var falhou by remember { mutableStateOf(false) }
    val rodando = fase != null
    val escopo = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    val retomadas = rememberAoRetomar()
    val movel = remember(retomadas, rodando) { c.redeMovelAtiva() }
    fun iniciar() {
        latencia = null; descida = null; subida = null; falhou = false; fase = FaseVelocidade.Latencia
        job = escopo.launch {
            try {
                val tempos = withContext(Dispatchers.IO) { (1..8).mapNotNull { medirLatencia() } }
                // A primeira inclui abrir a conexão segura; a mediana das outras é o tempo de ida e volta.
                if (tempos.size < 3) { falhou = true; return@launch }
                latencia = tempos.drop(1).sorted().let { it[it.size / 2] }
                fase = FaseVelocidade.Descida
                val d = medirTransferencia({ descida = it }, ::baixar)
                descida = d
                fase = FaseVelocidade.Subida
                val s = medirTransferencia({ subida = it }, ::enviar)
                subida = s
                if (d <= 0 || s <= 0) { falhou = true; return@launch }
                banco.salvar(ItemSalvo.de(Tipos.VELOCIDADE, if (movel) "Dados móveis" else "Wi-Fi", mapOf("descida" to d, "subida" to s, "latencia" to latencia)))
            } finally { fase = null }
        }
    }
    FtColuna {
        if (movel && !rodando) FtNota("Você está nos dados móveis. O teste pode gastar de 100 a 300 MB da franquia, ou mais em 5G.")
        FtBotaoMedir(rodando, { if (it) iniciar() else job?.cancel() }, iniciar = if (movel) "Testar nos dados móveis" else "Iniciar teste", parar = "Parar teste")
        if (falhou) OdEstadoRecurso(OdTipoEstado.Indisponivel, "O teste não terminou", "O servidor de teste não respondeu. Confira a internet e tente de novo.")
        FtPainel(titulo = if (fase == FaseVelocidade.Descida) "Descida, medindo…" else "Descida") { FtLeitura(descida?.let { formatarVelocidade(it) } ?: "—", tamanho = OdTamanhoLeitura.Destaque) }
        FtPainel(titulo = if (fase == FaseVelocidade.Subida) "Subida, medindo…" else "Subida") { FtLeitura(subida?.let { formatarVelocidade(it) } ?: "—", tamanho = OdTamanhoLeitura.Destaque) }
        FtInfos(null, listOf(
            "Latência" to if (fase == FaseVelocidade.Latencia) "Medindo…" else latencia?.let { "${num(it, 0)} ms" },
            "Dá para" to descida?.takeIf { !rodando }?.let { usoDaVelocidade(it * 8 / 1e6) },
        ))
        if (historico.isNotEmpty()) OdGrupoConfig("Testes anteriores") {
            historico.take(10).forEach { i ->
                val f = i.campos()
                OdLinhaConfig("↓ ${formatarVelocidade(f["descida"]?.toDoubleOrNull() ?: 0.0)}  ↑ ${formatarVelocidade(f["subida"]?.toDoubleOrNull() ?: 0.0)}",
                    descricao = listOfNotNull(formatarDataHora(i.criado), i.nome, f["latencia"]?.toDoubleOrNull()?.let { "${num(it, 0)} ms" }).joinToString(" · ")) {
                    OdBotaoIcone(OdIcones.Lixeira, "Apagar teste de ${formatarDataHora(i.criado)}", {
                        escopo.launch { banco.apagar(i.id); toasts.mostrar("Teste apagado.", acao = "Desfazer", aoAgir = { escopo.launch { banco.salvar(i) } }) }
                    })
                }
            }
        }
        FtNota("Usa os servidores de teste da Cloudflare, o mais próximo de você. Mb/s é megabit: 80 Mb/s baixam cerca de 10 MB por segundo.")
    }
}

private enum class FaseVelocidade { Latencia, Descida, Subida }

private fun usoDaVelocidade(mbps: Double) = when {
    mbps >= 100 -> "Vários vídeos em 4K ao mesmo tempo"
    mbps >= 25 -> "Vídeo em 4K"
    mbps >= 8 -> "Vídeo em Full HD"
    mbps >= 3 -> "Vídeo em HD"
    else -> "Mensagens e páginas leves"
}

private fun Context.redeMovelAtiva(): Boolean {
    val cm = getSystemService(ConnectivityManager::class.java)
    return cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
}

private const val SERVIDOR_VELOCIDADE = "https://speed.cloudflare.com"

private fun conectar(caminho: String) = (URL(SERVIDOR_VELOCIDADE + caminho).openConnection() as HttpURLConnection).apply { connectTimeout = 5000; readTimeout = 5000 }

private fun medirLatencia(): Double? {
    val t0 = System.nanoTime()
    return runCatching { conectar("/__down?bytes=0").inputStream.use { it.readBytes() } }.getOrNull()?.let { (System.nanoTime() - t0) / 1e6 }
}

private fun baixar(con: (String) -> HttpURLConnection, contar: (Int) -> Boolean) {
    con("/__down?bytes=50000000").inputStream.use { i ->
        val b = ByteArray(64 * 1024)
        while (true) { val n = i.read(b); if (n < 0 || !contar(n)) break }
    }
}

private fun enviar(con: (String) -> HttpURLConnection, contar: (Int) -> Boolean) {
    val tamanho = 20_000_000
    val k = con("/__up")
    k.requestMethod = "POST"; k.doOutput = true; k.setFixedLengthStreamingMode(tamanho)
    val bloco = Random.nextBytes(64 * 1024)
    k.outputStream.use { o ->
        var falta = tamanho
        while (falta > 0) { val n = minOf(falta, bloco.size); o.write(bloco, 0, n); falta -= n; if (!contar(n)) return }
    }
    k.responseCode
}

/**
 * Roda 4 transferências paralelas por 10 s e devolve bytes por segundo, sem contar a aceleração inicial.
 * No fim (ou se a pessoa parar), derruba as conexões: sem isso as leituras seguiam baixando e gastando dados.
 */
private suspend fun medirTransferencia(aoVivo: (Double) -> Unit, transferir: (con: (String) -> HttpURLConnection, contar: (Int) -> Boolean) -> Unit): Double = coroutineScope {
    val bytes = java.util.concurrent.atomic.AtomicLong(0)
    val ativo = java.util.concurrent.atomic.AtomicBoolean(true)
    val abertas = java.util.concurrent.ConcurrentHashMap.newKeySet<HttpURLConnection>()
    val jobs = List(4) {
        launch(Dispatchers.IO) {
            while (ativo.get()) {
                var minha: HttpURLConnection? = null
                val ok = runCatching { transferir({ u -> conectar(u).also { minha = it; abertas += it } }) { n -> bytes.addAndGet(n.toLong()); ativo.get() } }.isSuccess
                minha?.let { abertas -= it }
                if (!ok && ativo.get()) delay(300) // servidor recusou: não insiste em laço
            }
        }
    }
    try {
        delay(AQUECIMENTO_MS)
        val b0 = bytes.get(); val t0 = SystemClock.elapsedRealtime()
        var media = 0.0
        while (SystemClock.elapsedRealtime() - t0 < MEDICAO_MS) {
            delay(250)
            media = (bytes.get() - b0) * 1000.0 / (SystemClock.elapsedRealtime() - t0).coerceAtLeast(1)
            aoVivo(media)
        }
        media
    } finally {
        ativo.set(false)
        jobs.forEach { it.cancel() }
        withContext(NonCancellable + Dispatchers.IO) { abertas.forEach { runCatching { it.disconnect() } } }
    }
}

private const val AQUECIMENTO_MS = 1500L
private const val MEDICAO_MS = 8500L

@Composable
private fun WakeOnLan() {
    val c = LocalContext.current
    val banco = remember { BancoDados.de(c).itens() }
    val salvos by produceState(emptyList<ItemSalvo>()) { banco.observar(Tipos.WOL).collect { value = it } }
    var nome by rememberSaveable { mutableStateOf("") }
    var mac by rememberSaveable { mutableStateOf("") }
    val escopo = rememberCoroutineScope()
    val toasts = LocalToasts.current
    val bytesMac = lerMac(mac)
    fun acordar(m: String, quem: String) = escopo.launch(Dispatchers.IO) {
        val bytes = lerMac(m) ?: return@launch toasts.mostrar("O MAC salvo é inválido. Apague e salve de novo.", OdTipoToast.Erro)
        runCatching {
            val pacote = ByteArray(6) { 0xFF.toByte() } + (1..16).flatMap { bytes.toList() }
            val rede = c.infoRede()
            val bcast = rede?.ipv4?.let { (it.paraInt() or mascaraDe(rede.prefixo).inv()).paraIpv4() } ?: "255.255.255.255"
            DatagramSocket().use { s ->
                s.broadcast = true
                listOf(bcast, "255.255.255.255").distinct().forEach { ip -> listOf(9, 7).forEach { p -> s.send(DatagramPacket(pacote, pacote.size, InetAddress.getByName(ip), p)) } }
            }
        }.onSuccess { toasts.mostrar("Sinal enviado para $quem.") }
            .onFailure { toasts.mostrar("Não foi possível enviar. Conecte ao Wi-Fi da mesma rede do computador.", OdTipoToast.Erro) }
    }
    FtColuna {
        if (salvos.isNotEmpty()) OdGrupoConfig("Salvos (toque para acordar)") {
            salvos.forEach { s ->
                OdLinhaConfig(s.nome, Modifier.odClicavel({ acordar(s.campos()["mac"] ?: "", s.nome) }), descricao = s.campos()["mac"], icone = FtIcones.Power) {
                    OdBotaoIcone(OdIcones.Lixeira, "Apagar ${s.nome}", {
                        escopo.launch { banco.apagar(s.id); toasts.mostrar("${s.nome} apagado.", acao = "Desfazer", aoAgir = { escopo.launch { banco.salvar(s) } }) }
                    })
                }
            }
        }
        FtCampo(nome, { nome = it }, "Nome (opcional)")
        FtCampo(mac, { mac = it }, "Endereço MAC", teclado = KeyboardType.Ascii, ajuda = "Está nas configurações de rede do computador. Exemplo: AA:BB:CC:DD:EE:FF.",
            erro = if (mac.count { it.isLetterOrDigit() } >= 12 && bytesMac == null) "MAC inválido: são 12 dígitos de 0 a 9 e de A a F." else null)
        FtBotoes {
            OdBotao("Acordar", { bytesMac?.let { acordar(mac, nome.ifBlank { formatarMac(it) }) } }, Modifier.weight(1f), tipo = OdTipoBotao.Primario, habilitado = bytesMac != null)
            OdBotao("Salvar", {
                bytesMac?.let { b ->
                    escopo.launch { banco.salvar(ItemSalvo.de(Tipos.WOL, nome.ifBlank { formatarMac(b) }.trim(), mapOf("mac" to formatarMac(b)))); nome = ""; mac = ""; toasts.mostrar("Aparelho salvo.") }
                }
            }, Modifier.weight(1f), habilitado = bytesMac != null)
        }
        FtNota("O computador precisa estar na mesma rede, ligado na tomada e com o Wake-on-LAN ativado na BIOS e na placa de rede. Ele não confirma que recebeu o sinal: espere uns segundos para ver se ligou.")
    }
}

private data class Servico(val nome: String, val tipo: String, val endereco: String?, val detalhe: String?)

private val TIPOS_NSD = linkedMapOf(
    "_ipp._tcp" to "Impressora (IPP)", "_printer._tcp" to "Impressora", "_pdl-datastream._tcp" to "Impressora", "_googlecast._tcp" to "Chromecast / Google TV",
    "_airplay._tcp" to "AirPlay", "_raop._tcp" to "Alto-falante AirPlay", "_spotify-connect._tcp" to "Spotify Connect", "_smb._tcp" to "Pasta compartilhada (SMB)",
    "_http._tcp" to "Página web", "_ssh._tcp" to "SSH", "_hap._tcp" to "HomeKit", "_matter._tcp" to "Matter", "_amzn-wplay._tcp" to "Fire TV", "_androidtvremote2._tcp" to "Android TV",
)

@Suppress("DEPRECATION")
@Composable
private fun DescobertaServicos() {
    val c = LocalContext.current
    val servicos = remember { mutableStateMapOf<String, Servico>() }
    var busca by rememberSaveable { mutableStateOf(0) }
    var procurando by remember { mutableStateOf(true) }
    LaunchedEffect(busca) { procurando = true; delay(8000); procurando = false }
    DisposableEffect(busca) {
        servicos.clear()
        val nsd = c.getSystemService(NsdManager::class.java)
        val wifi = c.applicationContext.getSystemService(WifiManager::class.java)
        val trava = wifi.createMulticastLock("ferramentas-descoberta").apply { setReferenceCounted(false); acquire() }
        val escopo = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        // Até o Android 13 só dá para resolver um serviço por vez: os outros falhavam e ficavam sem endereço.
        val fila = Channel<Pair<String, NsdServiceInfo>>(Channel.UNLIMITED)
        escopo.launch { for ((tipo, s) in fila) resolverServico(nsd, s)?.let { end -> servicos["${s.serviceName}|$tipo"]?.let { v -> servicos["${s.serviceName}|$tipo"] = v.copy(endereco = end) } } }
        val ouvintes = TIPOS_NSD.keys.map { tipo ->
            object : NsdManager.DiscoveryListener {
                override fun onServiceFound(s: NsdServiceInfo) {
                    servicos["${s.serviceName}|$tipo"] = Servico(s.serviceName, TIPOS_NSD[tipo] ?: tipo, null, null)
                    fila.trySend(tipo to s)
                }
                override fun onServiceLost(s: NsdServiceInfo) { servicos.remove("${s.serviceName}|$tipo") }
                override fun onDiscoveryStarted(t: String) {}
                override fun onDiscoveryStopped(t: String) {}
                override fun onStartDiscoveryFailed(t: String, e: Int) {}
                override fun onStopDiscoveryFailed(t: String, e: Int) {}
            }.also { runCatching { nsd.discoverServices(tipo, NsdManager.PROTOCOL_DNS_SD, it) } }
        }
        escopo.launch { runCatching { procurarUpnp { ip, nome, detalhe -> servicos["ssdp|$ip"] = Servico(nome ?: "Aparelho UPnP", "UPnP / DLNA", ip, detalhe) } } }
        onDispose {
            ouvintes.forEach { runCatching { nsd.stopServiceDiscovery(it) } }
            escopo.cancel()
            trava.release()
        }
    }
    FtColuna {
        if (servicos.isNotEmpty()) OdGrupoConfig(plural(servicos.size, "encontrado", "encontrados")) {
            servicos.values.sortedWith(compareBy({ it.tipo }, { it.nome })).forEach { s -> OdLinhaConfig(s.nome, descricao = listOfNotNull(s.tipo, s.endereco, s.detalhe?.ifBlank { null }).joinToString(" · ")) }
        }
        when {
            procurando -> OdEstadoRecurso(OdTipoEstado.Medindo, "Procurando aparelhos", "Impressoras, TVs, alto-falantes e outros que se anunciam na rede.")
            servicos.isEmpty() -> OdEstadoRecurso(OdTipoEstado.Indisponivel, "Nada encontrado", "Confira se o celular está no Wi-Fi e se os aparelhos estão ligados na mesma rede. Redes de convidados costumam bloquear essa busca.", acao = "Procurar de novo", aoAgir = { busca++ })
            else -> OdBotao("Procurar de novo", { busca++ }, Modifier.fillMaxWidth())
        }
        FtNota("Encontra quem se anuncia por mDNS e UPnP. Para ver todos os aparelhos da rede, use o scanner da LAN.")
        FtVerTambem("internet.lan")
    }
}

@Suppress("DEPRECATION")
private suspend fun resolverServico(nsd: NsdManager, s: NsdServiceInfo): String? = withTimeoutOrNull(5000) {
    suspendCancellableCoroutine { cont ->
        runCatching {
            nsd.resolveService(s, object : NsdManager.ResolveListener {
                override fun onResolveFailed(si: NsdServiceInfo, e: Int) { if (cont.isActive) cont.resume(null) }
                override fun onServiceResolved(si: NsdServiceInfo) { if (cont.isActive) cont.resume(si.host?.hostAddress?.let { "$it:${si.port}" }) }
            })
        }.onFailure { if (cont.isActive) cont.resume(null) }
    }
}

/** Pergunta por UPnP e, para cada aparelho que responde, lê o nome que o dono vê ("TV da sala") na descrição dele. */
private suspend fun procurarUpnp(aoAchar: (ip: String, nome: String?, detalhe: String?) -> Unit) = coroutineScope {
    val vistos = HashSet<String>()
    MulticastSocket().use { s ->
        s.soTimeout = 1000
        val msg = "M-SEARCH * HTTP/1.1\r\nHOST: 239.255.255.250:1900\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: ssdp:all\r\n\r\n".toByteArray()
        repeat(2) { s.send(DatagramPacket(msg, msg.size, InetAddress.getByName("239.255.255.250"), 1900)) }
        val buf = ByteArray(2048)
        val fim = SystemClock.elapsedRealtime() + 6000
        while (isActive && SystemClock.elapsedRealtime() < fim) {
            val p = DatagramPacket(buf, buf.size)
            if (runCatching { s.receive(p) }.isFailure) continue
            val ip = p.address.hostAddress ?: continue
            if (!vistos.add(ip)) continue
            aoAchar(ip, null, null)
            val local = Regex("(?im)^location:\\s*(\\S+)").find(String(p.data, 0, p.length))?.groupValues?.get(1) ?: continue
            launch(Dispatchers.IO) {
                val xml = runCatching { lerDescricaoUpnp(local, ip) }.getOrNull() ?: return@launch
                fun campo(t: String) = Regex("<$t>\\s*([^<]{1,80}?)\\s*</$t>").find(xml)?.groupValues?.get(1)?.replace("&amp;", "&")
                aoAchar(ip, campo("friendlyName"), listOfNotNull(campo("manufacturer"), campo("modelName")).distinct().joinToString(" ").ifBlank { null })
            }
        }
    }
}

/** Baixa até 64 kB da descrição, só do próprio aparelho que respondeu (o endereço vem da rede: não seguir para fora). */
private fun lerDescricaoUpnp(url: String, ip: String): String? {
    val u = URI(url)
    if (u.scheme != "http" || u.host != ip) return null
    return Socket().use { s ->
        s.connect(InetSocketAddress(ip, u.port.takeIf { it > 0 } ?: 80), 1500)
        s.soTimeout = 2000
        s.getOutputStream().write("GET ${u.rawPath.ifEmpty { "/" }} HTTP/1.0\r\nHost: $ip\r\n\r\n".toByteArray())
        val b = ByteArray(64 * 1024); var n = 0
        while (n < b.size) { val r = runCatching { s.getInputStream().read(b, n, b.size - n) }.getOrDefault(-1); if (r < 0) break; n += r }
        String(b, 0, n, Charsets.UTF_8)
    }
}

@Composable
private fun MonitorHosts() {
    val c = LocalContext.current
    val banco = remember { BancoDados.de(c).itens() }
    val hosts by produceState(emptyList<ItemSalvo>()) { banco.observar(Tipos.HOST).collect { value = it } }
    var ativo by rememberAjusteBool(ChavesPeriodicas.HOSTS, false)
    var host by rememberSaveable { mutableStateOf("") }
    var porta by rememberSaveable { mutableStateOf("443") }
    var verificando by remember { mutableStateOf(false) }
    val escopo = rememberCoroutineScope()
    val comNotificacao = rememberComPermissao(Permissao.Notificacoes)
    val toasts = LocalToasts.current
    val portaValida = porta.toIntOrNull()?.takeIf { it in 1..65535 }
    suspend fun verificar(h: ItemSalvo) {
        val f = h.campos()
        val ms = tcpAberta(h.nome, f["porta"]?.toIntOrNull() ?: 443, 3000)
        banco.salvar(ItemSalvo.de(Tipos.HOST, h.nome, f + ("ok" to (ms != null).toString()) + ("ms" to (ms ?: "")) + ("verificado" to System.currentTimeMillis()), h.id).copy(criado = h.criado))
    }
    fun adicionar() {
        val h = limparEndereco(host); val p = portaValida
        if (h == null || p == null) return
        if (hosts.any { it.nome == h && it.campos()["porta"] == "$p" }) { toasts.mostrar("$h já está na lista.", OdTipoToast.Aviso); return }
        escopo.launch {
            val novo = ItemSalvo.de(Tipos.HOST, h, mapOf("porta" to p))
            val id = banco.salvar(novo)
            host = ""; toasts.mostrar("$h adicionado.")
            verificar(novo.copy(id = id))
        }
    }
    FtColuna {
        OdGrupoConfig(null) {
            OdLinhaInterruptor("Monitorar a cada 15 minutos", ativo, { v -> if (v) comNotificacao { ativo = true; TrabalhoPeriodico.agendar(c) } else ativo = false }, "Avisa quando um site ou aparelho cair ou voltar")
        }
        if (hosts.isNotEmpty()) {
            OdGrupoConfig("Monitorados") {
                hosts.forEach { h ->
                    val f = h.campos()
                    val estado = when (f["ok"]) { "true" -> "No ar"; "false" -> "Fora do ar"; else -> "Ainda não verificado" }
                    OdLinhaConfig(if (f["porta"] == "443") h.nome else "${h.nome}:${f["porta"]}", descricao = "$estado${f["ms"]?.takeIf { it.isNotBlank() }?.let { " · $it ms" } ?: ""}${f["verificado"]?.toLongOrNull()?.let { " · ${formatarDataHora(it)}" } ?: ""}",
                        icone = if (f["ok"] == "false") OdIcones.Erro else if (f["ok"] == "true") OdIcones.Sucesso else OdIcones.Info) {
                        OdBotaoIcone(OdIcones.Lixeira, "Remover ${h.nome}", {
                            escopo.launch { banco.apagar(h.id); toasts.mostrar("${h.nome} removido.", acao = "Desfazer", aoAgir = { escopo.launch { banco.salvar(h) } }) }
                        })
                    }
                }
            }
            OdBotao("Verificar todos agora", {
                escopo.launch {
                    verificando = true
                    coroutineScope { hosts.forEach { launch { verificar(it) } } }
                    verificando = false
                    toasts.mostrar("Verificação concluída.")
                }
            }, Modifier.fillMaxWidth(), carregando = verificando)
        }
        FtTituloSecao("Adicionar")
        FtCampoEndereco(host, { host = it }, aoEnviar = { adicionar() })
        FtCampo(porta, { porta = it.filter(Char::isDigit) }, "Porta", numerico = true, ajuda = "443 para sites. Um roteador costuma responder na 80.", erro = if (portaValida == null) "Use uma porta de 1 a 65535." else null)
        OdBotao("Adicionar", { adicionar() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, habilitado = limparEndereco(host) != null && portaValida != null)
        FtNota("O teste abre uma conexão na porta escolhida. O Android pode atrasar a verificação para poupar bateria.")
    }
}
