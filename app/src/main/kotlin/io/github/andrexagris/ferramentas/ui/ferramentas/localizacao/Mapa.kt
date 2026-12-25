package io.github.andrexagris.ferramentas.ui.ferramentas.localizacao

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.andrexagris.ferramentas.base.Andamento
import io.github.andrexagris.ferramentas.base.ESTILO_DETALHADO
import io.github.andrexagris.ferramentas.base.Lugar
import io.github.andrexagris.ferramentas.base.MotorMapa
import io.github.andrexagris.ferramentas.base.Paises
import io.github.andrexagris.ferramentas.base.Ponto
import io.github.andrexagris.ferramentas.base.RegiaoMapa
import io.github.andrexagris.ferramentas.base.RegioesMapa
import io.github.andrexagris.ferramentas.base.buscarLugar
import io.github.andrexagris.ferramentas.base.circulo
import io.github.andrexagris.ferramentas.base.copiarTexto
import io.github.andrexagris.ferramentas.base.detalheDoZoom
import io.github.andrexagris.ferramentas.base.formatarBytes
import io.github.andrexagris.ferramentas.base.formatarDataHora
import io.github.andrexagris.ferramentas.base.lerCoordenadas
import io.github.andrexagris.ferramentas.base.limitesDoRaio
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.base.rememberComPermissao
import io.github.andrexagris.ferramentas.base.rememberGps
import io.github.andrexagris.ferramentas.base.zoomQueCabe
import io.github.andrexagris.ferramentas.catalogo.Permissao
import io.github.andrexagris.ferramentas.dados.rememberAjusteTexto
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdDialogo
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdFolhaInferior
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaOpcao
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.FillLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

/** Pedido para mover o mapa: para um ponto (com zoom) ou para enquadrar uma área. */
private sealed interface PedidoCamera {
    data class Ponto(val p: io.github.andrexagris.ferramentas.base.Ponto, val zoom: Double?) : PedidoCamera
    data class Area(val centro: io.github.andrexagris.ferramentas.base.Ponto, val raioKm: Double) : PedidoCamera
    data class Caminho(val pontos: List<io.github.andrexagris.ferramentas.base.Ponto>) : PedidoCamera
}

/** Cores do tema em texto, para o MapLibre. */
private fun Color.hex(): String = String.format("#%06X", toArgb() and 0xFFFFFF)

private data class CoresMapa(val mar: String, val terra: String, val borda: String, val eu: String, val alvo: String, val area: String, val contorno: String)

private fun online(c: Context): Boolean {
    val cm = c.getSystemService(ConnectivityManager::class.java) ?: return false
    return cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
}

private enum class Folha { Coordenadas, Baixar, Baixadas }

/** Chave do ponto marcado (outras ferramentas, como Coordenadas, gravam aqui e abrem o mapa). */
const val CHAVE_ALVO_MAPA = "localizacao.mapa.alvo"

/** Hora de início do trajeto gravado que o mapa mostra; vazio para nenhum. A tela do trajeto grava aqui e abre o mapa. */
const val CHAVE_TRAJETO_MAPA = "localizacao.mapa.trajeto"

@Composable
fun MapaOffline() {
    val c = LocalContext.current
    MotorMapa.iniciar(c) // idempotente: só inicia na primeira vez
    val toasts = LocalToasts.current
    val escopo = rememberCoroutineScope()
    val gps = rememberGps()
    val comLocalizacao = rememberComPermissao(Permissao.Localizacao)
    var alvoTexto by rememberAjusteTexto(CHAVE_ALVO_MAPA, "")
    val alvo = lerCoordenadas(alvoTexto)
    var folha by rememberSaveable { mutableStateOf<Folha?>(null) }
    var area by remember { mutableStateOf<Pair<Ponto, Double>?>(null) }
    var centroMapa by remember { mutableStateOf(Ponto(0.0, 0.0)) }
    val pedidos = remember { MutableSharedFlow<PedidoCamera>(extraBufferCapacity = 4) }
    val eu = gps.posicao?.let { Ponto(it.latitude, it.longitude) }
    val paisEu by produceState<String?>(null, eu?.lat?.let { num(it, 2) }, eu?.lon?.let { num(it, 2) }) { value = eu?.let { withContext(Dispatchers.Default) { Paises.em(c, it) } } }
    val paisAlvo by produceState<String?>(null, alvo) { value = alvo?.let { withContext(Dispatchers.Default) { Paises.em(c, it) } } }
    var detalhado by remember { mutableStateOf(false) }
    var trajetoTexto by rememberAjusteTexto(CHAVE_TRAJETO_MAPA, "")
    val inicioTrajeto = trajetoTexto.toLongOrNull()
    val gravando by io.github.andrexagris.ferramentas.servicos.ServicoMedicao.estadoAtual.collectAsState()
    val aoVivo = (gravando as? io.github.andrexagris.ferramentas.servicos.TarefaMedicao.Trajeto)?.takeIf { it.inicio == inicioTrajeto }
    val trajeto by produceState<io.github.andrexagris.ferramentas.base.TrajetoSalvo?>(null, inicioTrajeto) {
        value = inicioTrajeto?.let { i -> withContext(Dispatchers.IO) { io.github.andrexagris.ferramentas.base.Trajetos.listar(c).firstOrNull { it.inicio == i } } }
    }
    val gravado by produceState(emptyList<Ponto>(), trajeto) { value = trajeto?.let { t -> withContext(Dispatchers.IO) { io.github.andrexagris.ferramentas.base.Trajetos.pontos(t.arquivo) } } ?: emptyList() }
    val caminho = if (aoVivo != null && aoVivo.pontos.size >= gravado.size) remember(aoVivo.pontos) { aoVivo.pontos.map { Ponto(it.lat, it.lon) } } else gravado
    // Enquadra uma vez, quando os pontos chegam; gravando, a câmera não fica pulando a cada ponto novo.
    val temCaminho = caminho.size > 1
    LaunchedEffect(inicioTrajeto, temCaminho) { if (temCaminho) pedidos.tryEmit(PedidoCamera.Caminho(caminho)) }
    // Abriu com um ponto marcado (vindo de outra ferramenta): vai até ele.
    LaunchedEffect(Unit) { if (trajetoTexto.isEmpty()) alvo?.let { pedidos.tryEmit(PedidoCamera.Ponto(it, 6.0)) } }
    val cor = OdTema.cores
    // Mar azulado (família "info" do tema) e terra na superfície elevada: contraste nos temas claro e escuro.
    val cores = CoresMapa(cor.info.fundo.hex(), cor.superficieElevada.hex(), cor.texto2.hex(), cor.primaria.cor.hex(), cor.secundaria.cor.hex(), cor.primaria.cor.hex(), cor.texto.hex())

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            VistaMapa(
                Modifier.fillMaxSize(), cores, eu, alvo, area, caminho, pedidos,
                aoSegurar = { p -> alvoTexto = "${p.lat}, ${p.lon}"; toasts.mostrar("Ponto marcado.") },
                aoMover = { centroMapa = it },
                aoMudarEstilo = { detalhado = it },
            )
            CartaoEstado(
                Modifier.align(Alignment.TopCenter).padding(OdEspacos.e3),
                eu = eu, precisao = gps.posicao?.accuracy, paisEu = paisEu, satelites = gps.vistos, temGps = gps.localizacaoLigada,
                alvo = alvo, paisAlvo = paisAlvo, detalhado = detalhado,
                aoCopiar = { alvo?.let { copiarTexto(c, "${it.lat}, ${it.lon}"); toasts.mostrar("Coordenadas copiadas.") } },
                aoLimpar = { alvoTexto = "" },
                trajeto = if (caminho.isEmpty()) null else if (aoVivo != null) "Trajeto em gravação: ${num(aoVivo.distanciaM / 1000, 2)} km" else trajeto?.let { "Trajeto de ${formatarDataHora(it.inicio)}: ${num(it.metros / 1000.0, 2)} km" },
                aoVerTrajeto = { pedidos.tryEmit(PedidoCamera.Caminho(caminho)) }, aoTirarTrajeto = { trajetoTexto = "" },
            )
        }
        BarraAcoes(listOf(
            Triple(FtIcones.CurrentLocation, "Minha posição") {
                comLocalizacao {
                    if (eu != null) pedidos.tryEmit(PedidoCamera.Ponto(eu, if (detalhado) 14.0 else 5.0))
                    else toasts.mostrar("O GPS ainda está procurando. Veja os satélites em Status do GNSS.")
                }
            },
            Triple(FtIcones.MapPin, "Coordenadas") { folha = Folha.Coordenadas },
            Triple(FtIcones.Download, "Baixar região") { folha = Folha.Baixar },
            Triple(FtIcones.Stack2, "Baixadas") { folha = Folha.Baixadas },
        ))
    }

    when (folha) {
        Folha.Coordenadas -> OdFolhaInferior(aoFechar = { folha = null }, titulo = "Mostrar coordenadas no mapa") {
            FolhaCoordenadas(alvoTexto) { p -> alvoTexto = "${p.lat}, ${p.lon}"; folha = null; pedidos.tryEmit(PedidoCamera.Ponto(p, 8.0)) }
        }
        Folha.Baixar -> OdFolhaInferior(aoFechar = { folha = null }, titulo = "Baixar região para usar sem internet") {
            FolhaBaixar(eu, alvo, centroMapa,
                aoMostrarArea = { centro, raio -> area = centro to raio },
                aoBaixar = { nome, centro, raio, zoom ->
                    escopo.launch {
                        runCatching { RegioesMapa.baixar(c, nome, centro, raio, zoom) }
                            .onSuccess { toasts.mostrar("Download começou."); folha = Folha.Baixadas; area = centro to raio; pedidos.tryEmit(PedidoCamera.Area(centro, raio)) }
                            .onFailure { toasts.mostrar("Não deu para começar o download: ${it.message}") }
                    }
                })
        }
        Folha.Baixadas -> OdFolhaInferior(aoFechar = { folha = null }, titulo = "Regiões baixadas") {
            FolhaBaixadas(aoVer = { r -> folha = null; area = r.centro to r.raioKm; pedidos.tryEmit(PedidoCamera.Area(r.centro, r.raioKm)) })
        }
        null -> {}
    }
}

/** Barra de ações embaixo do mapa: ícone e texto curto, alvo de toque grande. */
@Composable
private fun BarraAcoes(acoes: List<Triple<ImageVector, String, () -> Unit>>) {
    val c = OdTema.cores
    Row(Modifier.fillMaxWidth().background(c.superficie).border(OdMedidas.bordaFina, c.borda).padding(vertical = OdEspacos.e1)) {
        acoes.forEach { (icone, texto, acao) ->
            Column(
                Modifier.weight(1f).heightIn(min = 56.dp).clickable(role = Role.Button, onClick = acao).padding(vertical = OdEspacos.e2),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Icon(icone, null, Modifier.size(22.dp), tint = c.texto)
                Text(texto, style = OdTema.tipografia.uiPequeno.copy(fontWeight = FontWeight.Medium), color = c.texto, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}

@Composable
private fun CartaoEstado(
    modifier: Modifier, eu: Ponto?, precisao: Float?, paisEu: String?, satelites: Int, temGps: Boolean,
    alvo: Ponto?, paisAlvo: String?, detalhado: Boolean, aoCopiar: () -> Unit, aoLimpar: () -> Unit,
    trajeto: String?, aoVerTrajeto: () -> Unit, aoTirarTrajeto: () -> Unit,
) {
    val c = OdTema.cores
    val forma = RoundedCornerShape(OdRaios.painel)
    Column(
        modifier.fillMaxWidth().background(c.superficieElevada.copy(alpha = 0.94f), forma).border(OdMedidas.bordaFina, c.borda, forma).padding(OdEspacos.e3),
        verticalArrangement = Arrangement.spacedBy(OdEspacos.e1),
    ) {
        val linhaEu = when {
            eu != null -> "Você: ${num(eu.lat, 5)}, ${num(eu.lon, 5)}" + (precisao?.let { " (± ${num(it, 0)} m)" } ?: "") + (paisEu?.let { " · $it" } ?: "")
            !temGps -> "Você: localização desligada ou sem permissão"
            else -> "Você: GPS procurando ($satelites satélites à vista)"
        }
        Text(linhaEu, style = OdTema.tipografia.uiMedio, color = c.texto)
        if (alvo != null) Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Marcado: ${num(alvo.lat, 5)}, ${num(alvo.lon, 5)}" + (paisAlvo?.let { " · $it" } ?: ""), style = OdTema.tipografia.uiPequeno, color = c.texto, modifier = Modifier.weight(1f))
            io.github.andrexagris.opendesign.OdBotaoIcone(FtIcones.Copy, "Copiar coordenadas do ponto marcado", aoCopiar)
            io.github.andrexagris.opendesign.OdBotaoIcone(FtIcones.X, "Tirar o ponto marcado", aoLimpar)
        }
        if (trajeto != null) Row(verticalAlignment = Alignment.CenterVertically) {
            Text(trajeto, style = OdTema.tipografia.uiPequeno, color = c.texto, modifier = Modifier.weight(1f))
            io.github.andrexagris.opendesign.OdBotaoIcone(FtIcones.Route, "Enquadrar o trajeto", aoVerTrajeto)
            io.github.andrexagris.opendesign.OdBotaoIcone(FtIcones.X, "Tirar o trajeto do mapa", aoTirarTrajeto)
        }
        Text(if (detalhado) "Mapa detalhado (OpenStreetMap). Toque e segure para marcar um ponto." else "Mapa-múndi embutido, sem internet. Toque e segure para marcar um ponto.",
            style = OdTema.tipografia.uiPequeno, color = c.texto2)
    }
}

@Composable
private fun FolhaCoordenadas(atual: String, aoMostrar: (Ponto) -> Unit) {
    var texto by rememberSaveable { mutableStateOf(atual) }
    val p = lerCoordenadas(texto)
    Column(verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
        FtCampo(texto, { texto = it }, "Latitude, longitude", erro = if (texto.isNotBlank() && p == null) "Escreva como -23.55, -46.63 ou 23°33'S 46°38'O." else null)
        OdBotao("Mostrar no mapa", { p?.let(aoMostrar) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, habilitado = p != null)
        FtNota("Aceita graus decimais (-23.55, -46.63) ou graus, minutos e segundos (23°33'S 46°38'O). Latitude negativa é Sul; longitude negativa é Oeste.")
    }
}

private enum class ModoRegiao(val rotulo: String) { Ponto("Ponto"), Cidade("Cidade"), Lugar("Lugar") }

@Composable
private fun FolhaBaixar(eu: Ponto?, alvo: Ponto?, centroMapa: Ponto, aoMostrarArea: (Ponto, Double) -> Unit, aoBaixar: (String, Ponto, Double, Int) -> Unit) {
    val c = LocalContext.current
    val escopo = rememberCoroutineScope()
    var modo by rememberSaveable { mutableStateOf(ModoRegiao.Ponto) }
    var fonte by rememberSaveable { mutableStateOf(if (alvo != null) "alvo" else if (eu != null) "eu" else "centro") }
    var busca by rememberSaveable { mutableStateOf("") }
    var buscando by remember { mutableStateOf(false) }
    var resultados by remember { mutableStateOf<List<Lugar>>(emptyList()) }
    var erroBusca by remember { mutableStateOf<String?>(null) }
    var escolhido by remember { mutableStateOf<Lugar?>(null) }
    var raioTexto by rememberSaveable { mutableStateOf("10") }
    var nome by rememberSaveable { mutableStateOf("") }
    val centro: Ponto? = when (modo) {
        ModoRegiao.Ponto -> when (fonte) { "alvo" -> alvo; "eu" -> eu; else -> centroMapa }
        else -> escolhido?.ponto
    }
    val raio = raioTexto.replace(',', '.').toDoubleOrNull()?.takeIf { it in 0.5..300.0 }
    val (zoom, blocos) = if (centro != null && raio != null) zoomQueCabe(limitesDoRaio(centro, raio)) else (0 to 0L)
    LaunchedEffect(centro, raio) { if (centro != null && raio != null) aoMostrarArea(centro, raio) }
    fun buscar() {
        if (busca.isBlank()) return
        buscando = true; erroBusca = null; resultados = emptyList(); escolhido = null
        escopo.launch {
            runCatching { buscarLugar(busca, modo == ModoRegiao.Cidade) }
                .onSuccess { resultados = it; if (it.isEmpty()) erroBusca = "Nada encontrado. Tente outro nome ou acrescente a cidade." }
                .onFailure { erroBusca = if (!online(c)) "Sem internet: a busca por nome precisa de conexão. Use um ponto no mapa ou coordenadas." else "Não deu para buscar: ${it.message}" }
            buscando = false
        }
    }
    Column(Modifier.imePadding().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
        OdSegmentado(ModoRegiao.entries.map { it to it.rotulo }, modo, {
            modo = it; escolhido = null; resultados = emptyList(); erroBusca = null
            raioTexto = when (it) { ModoRegiao.Ponto -> "10"; ModoRegiao.Cidade -> "15"; ModoRegiao.Lugar -> "3" }
        })
        when (modo) {
            ModoRegiao.Ponto -> OdGrupoConfig("Centro da região") {
                if (alvo != null) OdLinhaOpcao("Ponto marcado", fonte == "alvo", { fonte = "alvo" }, "${num(alvo.lat, 4)}, ${num(alvo.lon, 4)}")
                if (eu != null) OdLinhaOpcao("Minha posição", fonte == "eu", { fonte = "eu" }, "${num(eu.lat, 4)}, ${num(eu.lon, 4)}")
                OdLinhaOpcao("Centro do mapa", fonte == "centro", { fonte = "centro" }, "${num(centroMapa.lat, 4)}, ${num(centroMapa.lon, 4)}")
            }
            else -> {
                FtCampo(busca, { busca = it }, if (modo == ModoRegiao.Cidade) "Nome da cidade" else "Nome do lugar (hotel, ponto turístico, endereço)",
                    acaoFinal = { io.github.andrexagris.opendesign.OdBotaoIcone(FtIcones.Search, "Buscar", { buscar() }) })
                OdBotao(if (buscando) "Buscando…" else "Buscar", { buscar() }, Modifier.fillMaxWidth(), habilitado = !buscando && busca.isNotBlank(), icone = FtIcones.Search)
                erroBusca?.let { FtNota(it) }
                if (resultados.isNotEmpty()) OdGrupoConfig("Escolha um resultado") {
                    resultados.forEach { l ->
                        OdLinhaOpcao(l.nome, escolhido == l, { escolhido = l; if (nome.isBlank() || resultados.any { it.nome == nome }) nome = l.nome }, l.detalhe)
                    }
                }
            }
        }
        FtCampo(raioTexto, { raioTexto = it }, "Raio", numerico = true, sufixo = "km", erro = if (raio == null) "Use de 0,5 a 300 km." else null)
        if (centro != null && raio != null) {
            FtInfos(null, listOf(
                "Detalhe" to "até o zoom $zoom: ${detalheDoZoom(zoom)}",
                "Tamanho estimado" to "≈ ${formatarBytes(blocos * 30_000)} ($blocos blocos)" + " + até 13 MB de fontes e ícones na primeira região",
            ))
            if (zoom < 14) FtNota("Para caber no limite do servidor de mapas, uma área deste tamanho fica com menos detalhe. Para ver todas as ruas, use um raio menor (até uns 25 km).")
            FtCampo(nome, { nome = it }, "Nome da região")
        }
        OdBotao("Baixar região", {
            if (centro != null && raio != null) aoBaixar(nome.ifBlank { "Região de ${num(raio, 0)} km" }, centro, raio, zoom)
        }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = FtIcones.Download, habilitado = centro != null && raio != null)
        FtNota("Precisa de internet só para baixar; depois o mapa da região abre sem conexão, com ruas e nomes. Mapas do OpenStreetMap pelo OpenFreeMap; busca pelo Nominatim.")
    }
}

@Composable
private fun FolhaBaixadas(aoVer: (RegiaoMapa) -> Unit) {
    val c = LocalContext.current
    val escopo = rememberCoroutineScope()
    val toasts = LocalToasts.current
    var versao by remember { mutableStateOf(0) }
    val regioes by produceState<List<RegiaoMapa>?>(null, versao) { value = runCatching { RegioesMapa.listar(c) }.getOrDefault(emptyList()) }
    val andamento by RegioesMapa.andamento.collectAsState()
    var apagando by remember { mutableStateOf<RegiaoMapa?>(null) }
    Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
        val lista = regioes
        when {
            lista == null -> FtNota("Carregando…")
            lista.isEmpty() -> FtNota("Nenhuma região baixada. Use \"Baixar região\" antes de viajar ou de ficar sem internet.")
            else -> OdGrupoConfig(null) {
                lista.forEach { r ->
                    val a: Andamento? = andamento[r.id]
                    val estado = when {
                        a == null -> "${formatarDataHora(r.criada)}"
                        a.erro != null -> a.erro
                        a.completo -> "Pronta · ${formatarBytes(a.bytes)} · ${formatarDataHora(r.criada)}"
                        RegioesMapa.baixando(r.id) -> "Baixando ${(a.fracao * 100).toInt()}% · ${formatarBytes(a.bytes)}"
                        else -> "Incompleta (${(a.fracao * 100).toInt()}%): toque em Retomar"
                    }
                    Column(Modifier.background(OdTema.cores.superficie).padding(bottom = OdEspacos.e2)) {
                        OdLinhaConfig(r.nome, descricao = "Raio de ${num(r.raioKm, 0)} km · $estado")
                        if (a != null && !a.completo && RegioesMapa.baixando(r.id)) LinearProgressIndicator(
                            progress = { a.fracao }, modifier = Modifier.fillMaxWidth().padding(horizontal = OdEspacos.e4).height(4.dp)
                                .semantics { contentDescription = "Baixando ${(a.fracao * 100).toInt()}%" },
                            color = OdTema.cores.primaria.cor, trackColor = OdTema.cores.superficieSutil,
                        )
                        Row(Modifier.padding(horizontal = OdEspacos.e4, vertical = OdEspacos.e1), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                            OdBotao("Ver no mapa", { aoVer(r) }, Modifier.weight(1f))
                            if (a != null && !a.completo && !RegioesMapa.baixando(r.id)) OdBotao("Retomar", { escopo.launch { RegioesMapa.retomar(c, r.id); versao++ } }, Modifier.weight(1f))
                            OdBotao("Apagar", { apagando = r }, Modifier.weight(1f), tipo = OdTipoBotao.Secundario, icone = OdIcones.Lixeira)
                        }
                    }
                }
            }
        }
        FtNota("O download continua enquanto o app estiver aberto. Se fechar no meio, abra aqui e toque em Retomar: só o que falta é baixado.")
    }
    apagando?.let { r ->
        OdDialogo("Apagar a região \"${r.nome}\"?", "O mapa detalhado desta área deixa de funcionar sem internet.", "Apagar", {
            escopo.launch { RegioesMapa.apagar(c, r.id); apagando = null; versao++; toasts.mostrar("Região apagada.") }
        }, { apagando = null }, destrutivo = true, icone = OdIcones.Lixeira)
    }
}

/**
 * O mapa (MapLibre) dentro do Compose. Começa pelo mapa detalhado quando há internet ou regiões baixadas;
 * sem isso, ou se o detalhado falhar, usa o mapa-múndi embutido. Em qualquer estilo, os contornos dos
 * países ficam por baixo: fora das regiões baixadas, ainda se vê em que país se está.
 */
@Composable
private fun VistaMapa(
    modifier: Modifier,
    cores: CoresMapa,
    eu: Ponto?,
    alvo: Ponto?,
    area: Pair<Ponto, Double>?,
    caminho: List<Ponto>,
    pedidos: SharedFlow<PedidoCamera>,
    aoSegurar: (Ponto) -> Unit,
    aoMover: (Ponto) -> Unit,
    aoMudarEstilo: (Boolean) -> Unit,
) {
    val c = LocalContext.current
    val ciclo = LocalLifecycleOwner.current.lifecycle
    val vista = remember { MapView(c).apply { onCreate(null) } }
    var mapa by remember { mutableStateOf<MapLibreMap?>(null) }
    var estilo by remember { mutableStateOf<Style?>(null) }
    val paisesJson = remember { lazy { Paises.geojson(c) } }

    DisposableEffect(ciclo) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> vista.onStart()
                Lifecycle.Event.ON_RESUME -> vista.onResume()
                Lifecycle.Event.ON_PAUSE -> vista.onPause()
                Lifecycle.Event.ON_STOP -> vista.onStop()
                else -> {}
            }
        }
        ciclo.addObserver(obs)
        onDispose {
            ciclo.removeObserver(obs)
            vista.onPause(); vista.onStop(); vista.onDestroy()
        }
    }

    fun camadasComuns(s: Style, local: Boolean) {
        s.addSource(GeoJsonSource("ft-paises", paisesJson.value))
        val terra = FillLayer("ft-paises-terra", "ft-paises").withProperties(PropertyFactory.fillColor(cores.terra))
        val borda = LineLayer("ft-paises-borda", "ft-paises").withProperties(PropertyFactory.lineColor(cores.borda), PropertyFactory.lineWidth(0.7f))
        // No mapa detalhado, os países do app só aparecem afastado (onde pode faltar bloco baixado); de perto, vale o mapa.
        if (!local) { terra.maxZoom = 7f; borda.maxZoom = 7f }
        if (!local && s.getLayer("background") != null) { s.addLayerAbove(terra, "background"); s.addLayerAbove(borda, "ft-paises-terra") }
        else { s.addLayer(terra); s.addLayer(borda) }
        s.addSource(GeoJsonSource("ft-trajeto")); s.addSource(GeoJsonSource("ft-pontas")); s.addSource(GeoJsonSource("ft-area")); s.addSource(GeoJsonSource("ft-alvo")); s.addSource(GeoJsonSource("ft-eu"))
        s.addLayer(FillLayer("ft-area-preench", "ft-area").withProperties(PropertyFactory.fillColor(cores.area), PropertyFactory.fillOpacity(0.12f)))
        s.addLayer(LineLayer("ft-area-linha", "ft-area").withProperties(PropertyFactory.lineColor(cores.area), PropertyFactory.lineWidth(2f)))
        // Contorno claro por baixo: a linha aparece sobre rua, mata ou água.
        s.addLayer(LineLayer("ft-trajeto-fundo", "ft-trajeto").withProperties(PropertyFactory.lineColor(cores.terra), PropertyFactory.lineWidth(8f), PropertyFactory.lineJoin("round"), PropertyFactory.lineCap("round")))
        s.addLayer(LineLayer("ft-trajeto-linha", "ft-trajeto").withProperties(PropertyFactory.lineColor(cores.alvo), PropertyFactory.lineWidth(4.5f), PropertyFactory.lineJoin("round"), PropertyFactory.lineCap("round")))
        // Começo vazado, fim cheio.
        s.addLayer(CircleLayer("ft-pontas-c", "ft-pontas").withProperties(PropertyFactory.circleRadius(6f), PropertyFactory.circleColor(Expression.match(Expression.get("ponta"), Expression.literal("fim"), Expression.literal(cores.alvo), Expression.literal(cores.terra))),
            PropertyFactory.circleStrokeColor(cores.alvo), PropertyFactory.circleStrokeWidth(3f)))
        s.addLayer(CircleLayer("ft-alvo-c", "ft-alvo").withProperties(PropertyFactory.circleRadius(8f), PropertyFactory.circleColor(cores.alvo),
            PropertyFactory.circleStrokeColor(cores.terra), PropertyFactory.circleStrokeWidth(3f)))
        s.addLayer(CircleLayer("ft-eu-c", "ft-eu").withProperties(PropertyFactory.circleRadius(8f), PropertyFactory.circleColor(cores.eu),
            PropertyFactory.circleStrokeColor(cores.terra), PropertyFactory.circleStrokeWidth(3f)))
        // Nomes em português quando o OpenStreetMap tiver; senão, o nome local.
        if (!local) s.layers.filterIsInstance<SymbolLayer>().forEach { camada ->
            runCatching { camada.setProperties(PropertyFactory.textField(Expression.coalesce(Expression.get("name:pt"), Expression.get("name")))) }
        }
        estilo = s
        aoMudarEstilo(!local)
    }

    fun estiloLocal(m: MapLibreMap) {
        val json = """{"version":8,"name":"Mundo","sources":{},"layers":[{"id":"mar","type":"background","paint":{"background-color":"${cores.mar}"}}]}"""
        m.setStyle(Style.Builder().fromJson(json)) { camadasComuns(it, local = true) }
    }

    LaunchedEffect(vista) {
        vista.getMapAsync { m ->
            mapa = m
            m.uiSettings.isRotateGesturesEnabled = false
            m.uiSettings.isTiltGesturesEnabled = false
            m.uiSettings.isLogoEnabled = false
            m.addOnMapLongClickListener { p -> aoSegurar(Ponto(p.latitude, p.longitude)); true }
            m.addOnCameraIdleListener { m.cameraPosition.target?.let { aoMover(Ponto(it.latitude, it.longitude)) } }
            vista.addOnDidFailLoadingMapListener { if (estilo == null || estilo?.uri == ESTILO_DETALHADO) estiloLocal(m) }
            m.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(eu?.lat ?: alvo?.lat ?: -14.0, eu?.lon ?: alvo?.lon ?: -52.0), if (eu != null || alvo != null) 4.0 else 1.5))
        }
    }
    // Escolhe o estilo quando o mapa fica pronto.
    LaunchedEffect(mapa) {
        val m = mapa ?: return@LaunchedEffect
        val temRegioes = runCatching { RegioesMapa.listar(c).isNotEmpty() }.getOrDefault(false)
        if (online(c) || temRegioes) m.setStyle(Style.Builder().fromUri(ESTILO_DETALHADO)) { camadasComuns(it, local = false) } else estiloLocal(m)
    }
    LaunchedEffect(estilo, eu) {
        estilo?.getSourceAs<GeoJsonSource>("ft-eu")?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(eu?.let { Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat)) })))
    }
    LaunchedEffect(estilo, alvo) {
        estilo?.getSourceAs<GeoJsonSource>("ft-alvo")?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(alvo?.let { Feature.fromGeometry(Point.fromLngLat(it.lon, it.lat)) })))
    }
    LaunchedEffect(estilo, caminho) {
        val s = estilo ?: return@LaunchedEffect
        val pts = caminho.map { Point.fromLngLat(it.lon, it.lat) }
        s.getSourceAs<GeoJsonSource>("ft-trajeto")?.setGeoJson(FeatureCollection.fromFeatures(if (pts.size > 1) listOf(Feature.fromGeometry(org.maplibre.geojson.LineString.fromLngLats(pts))) else emptyList()))
        s.getSourceAs<GeoJsonSource>("ft-pontas")?.setGeoJson(FeatureCollection.fromFeatures(if (pts.size > 1) listOf("inicio" to pts.first(), "fim" to pts.last()).map { (n, p) -> Feature.fromGeometry(p).apply { addStringProperty("ponta", n) } } else emptyList()))
    }
    LaunchedEffect(estilo, area) {
        estilo?.getSourceAs<GeoJsonSource>("ft-area")?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(area?.let { (centro, raio) ->
            Feature.fromGeometry(Polygon.fromLngLats(listOf(circulo(centro, raio).map { Point.fromLngLat(it.lon, it.lat) })))
        })))
    }
    LaunchedEffect(mapa) {
        val m = mapa ?: return@LaunchedEffect
        pedidos.collect { p ->
            when (p) {
                is PedidoCamera.Ponto -> m.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(p.p.lat, p.p.lon), p.zoom ?: m.cameraPosition.zoom), 800)
                is PedidoCamera.Caminho -> {
                    val la = p.pontos.map { it.lat }; val lo = p.pontos.map { it.lon }
                    // Folga mínima de uns 200 m: um trajeto curto não abre no zoom máximo.
                    val f = 0.001
                    m.animateCamera(CameraUpdateFactory.newLatLngBounds(LatLngBounds.from(la.max() + f, lo.max() + f, la.min() - f, lo.min() - f), 72, 260, 72, 72), 800)
                }
                is PedidoCamera.Area -> {
                    val l = limitesDoRaio(p.centro, p.raioKm)
                    m.animateCamera(CameraUpdateFactory.newLatLngBounds(LatLngBounds.from(l.norte, l.leste, l.sul, l.oeste), 48), 800)
                }
            }
        }
    }
    AndroidView({ vista }, modifier.semantics { contentDescription = "Mapa. Toque e segure para marcar um ponto." })
}
