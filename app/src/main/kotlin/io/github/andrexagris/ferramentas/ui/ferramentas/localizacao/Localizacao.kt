package io.github.andrexagris.ferramentas.ui.ferramentas.localizacao

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableLongStateOf
import io.github.andrexagris.opendesign.odClicavel
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.ferramentas.base.TrajetoSalvo
import io.github.andrexagris.ferramentas.base.Trajetos
import io.github.andrexagris.ferramentas.base.gpx
import io.github.andrexagris.ferramentas.logica.grausMinutos
import io.github.andrexagris.ferramentas.logica.pontoCardeal
import io.github.andrexagris.ferramentas.logica.rumoInteiro
import io.github.andrexagris.ferramentas.logica.VELOCIDADE_PARADO
import io.github.andrexagris.ferramentas.logica.deslocou
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLeitura
import android.annotation.SuppressLint
import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorManager
import android.location.GnssStatus
import android.location.Location
import android.location.LocationManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.andrexagris.ferramentas.base.FtEstadoGps
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.servicos.ChavesColeta
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColetaFechado
import io.github.andrexagris.ferramentas.base.rememberGps
import io.github.andrexagris.ferramentas.base.compartilharArquivo
import io.github.andrexagris.ferramentas.base.copiarTexto
import io.github.andrexagris.ferramentas.base.formatarDuracao
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.base.orientacao
import io.github.andrexagris.ferramentas.base.rememberComPermissao
import io.github.andrexagris.ferramentas.base.rememberSensor
import io.github.andrexagris.ferramentas.base.temPermissao
import io.github.andrexagris.ferramentas.catalogo.Permissao
import io.github.andrexagris.ferramentas.dados.BancoDados
import io.github.andrexagris.ferramentas.dados.ItemSalvo
import io.github.andrexagris.ferramentas.dados.Tipos
import io.github.andrexagris.ferramentas.dados.rememberAjusteFloat
import io.github.andrexagris.ferramentas.servicos.ServicoMedicao
import io.github.andrexagris.ferramentas.servicos.TarefaMedicao
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotaoMedir
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.ferramentas.ui.ferramentas.TelaDeFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.com
import io.github.andrexagris.ferramentas.ui.ferramentas.numero
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdBussola
import io.github.andrexagris.opendesign.OdEscalaArco
import io.github.andrexagris.opendesign.OdEstadoRecurso
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdTamanhoLeitura
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import io.github.andrexagris.opendesign.OdTipoEstado
import io.github.andrexagris.opendesign.odFormatar
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos

fun telasLocalizacao(): Map<String, TelaDeFerramenta> = mapOf(
    "localizacao.mapa".com(emptyList()) { MapaOffline() },
    "localizacao.gnss" com { StatusGnss() },
    "localizacao.coordenadas" com { Coordenadas() },
    "localizacao.altimetro" com { AltimetroBarometrico() },
    "localizacao.dupla-frequencia" com { DuplaFrequencia() },
    "localizacao.bussola" com { Bussola() },
    "localizacao.voltar-ponto" com { VoltarAoPonto() },
    "localizacao.velocimetro" com { Velocimetro() },
    "localizacao.area" com { MedidorArea() },
    "localizacao.trajeto" com { Trajeto() },
)

private fun nomeConstelacao(t: Int) = when (t) {
    GnssStatus.CONSTELLATION_GPS -> "GPS"; GnssStatus.CONSTELLATION_GLONASS -> "GLONASS"; GnssStatus.CONSTELLATION_GALILEO -> "Galileo"
    GnssStatus.CONSTELLATION_BEIDOU -> "BeiDou"; GnssStatus.CONSTELLATION_QZSS -> "QZSS"; GnssStatus.CONSTELLATION_SBAS -> "SBAS"; GnssStatus.CONSTELLATION_IRNSS -> "NavIC"
    else -> "Outro"
}

@Composable
private fun StatusGnss() {
    val gps = rememberGps()
    val sats = gps.satelites
    val local = gps.posicao
    val c = OdTema.cores
    val cores = mapOf(GnssStatus.CONSTELLATION_GPS to c.graficoX, GnssStatus.CONSTELLATION_GLONASS to c.graficoY, GnssStatus.CONSTELLATION_GALILEO to c.graficoZ,
        GnssStatus.CONSTELLATION_BEIDOU to c.secundaria.cor, GnssStatus.CONSTELLATION_QZSS to c.primaria.cor)
    val medidor = rememberTextMeasurer()
    val estilo = OdTema.tipografia.uiPequeno.copy(fontSize = 10.sp, color = c.graficoRotulo)
    FtColuna {
        if (local == null) FtEstadoGps(gps, detalhes = true)
        FtInfos(null, listOf(
            "Satélites usados" to "${sats.count { it.usado }} de ${sats.size}",
            "Primeira posição em" to gps.primeiroFixMs?.let { "${num(it / 1000.0, 1)} s" },
            "Precisão" to local?.let { "± ${num(it.accuracy, 0)} m" },
            "Sinal médio (usados)" to sats.filter { it.usado }.takeIf { it.isNotEmpty() }?.map { it.cn0 }?.average()?.let { "${num(it, 0)} dB-Hz" },
        ))
        FtPainel(titulo = "Mapa do céu") {
            Canvas(Modifier.fillMaxWidth().aspectRatio(1f).semantics { contentDescription = "Mapa do céu com ${sats.size} satélites" }) {
                val raio = size.minDimension / 2 * 0.9f
                val centro = Offset(size.width / 2, size.height / 2)
                for (el in listOf(0, 30, 60)) {
                    drawCircle(c.graficoGrade, raio * (90 - el) / 90f, centro, style = Stroke(1.dp.toPx()))
                    val t = medidor.measure("$el°", estilo)
                    drawText(t, topLeft = Offset(centro.x + 3.dp.toPx(), centro.y - raio * (90 - el) / 90f + 1.dp.toPx()))
                }
                drawLine(c.graficoGrade, Offset(centro.x, centro.y - raio), Offset(centro.x, centro.y + raio), 1f)
                drawLine(c.graficoGrade, Offset(centro.x - raio, centro.y), Offset(centro.x + raio, centro.y), 1f)
                listOf("N" to 0f, "L" to 90f, "S" to 180f, "O" to 270f).forEach { (r, az) ->
                    val t = medidor.measure(r, estilo)
                    val a = Math.toRadians(az.toDouble() - 90)
                    drawText(t, topLeft = Offset(centro.x + (raio + 8.dp.toPx()) * cos(a).toFloat() - t.size.width / 2, centro.y + (raio + 8.dp.toPx()) * kotlin.math.sin(a).toFloat() - t.size.height / 2))
                }
                sats.forEach { s ->
                    val r = raio * (90 - s.elevacao) / 90f
                    val a = Math.toRadians(s.azimute.toDouble() - 90)
                    val p = Offset(centro.x + r * cos(a).toFloat(), centro.y + r * kotlin.math.sin(a).toFloat())
                    val cor = cores[s.constelacao] ?: c.texto2
                    if (s.usado) drawCircle(cor, 6.dp.toPx(), p) else drawCircle(cor, 6.dp.toPx(), p, style = Stroke(1.5.dp.toPx()))
                }
            }
            FtNota("Centro = satélite bem acima de você (90°); anéis = elevação de 60°, 30° e o horizonte (0°). Cheio: usado no cálculo da posição. Cores: GPS, GLONASS, Galileo, BeiDou e QZSS.")
        }
        OdGrupoConfig("Satélites") {
            sats.sortedByDescending { it.cn0 }.forEach { s ->
                OdLinhaConfig("${nomeConstelacao(s.constelacao)} ${s.id}", descricao = "elev. ${num(s.elevacao, 0)}° · az. ${num(s.azimute, 0)}°${if (s.usado) " · usado" else ""}${s.freqMhz?.let { " · ${num(it, 2)} MHz" } ?: ""}") {
                    Text("${num(s.cn0, 0)} dB-Hz", style = OdTema.tipografia.ui.copy(fontFeatureSettings = "tnum"))
                }
            }
        }
        FtColetaFechado(ChavesColeta.FECHADO_GPS, "Mantém o GPS procurando em segundo plano, com uma notificação, para a posição estar pronta ao abrir. Gasta mais bateria.")
    }
}

@Composable
private fun Coordenadas() {
    val ctx = LocalContext.current
    val gps = rememberGps()
    val toasts = LocalToasts.current
    val escopo = rememberCoroutineScope()
    val abrir = io.github.andrexagris.ferramentas.ui.ferramentas.LocalAbrirFerramenta.current
    val l = gps.posicao
    FtColuna {
        if (l == null) { FtEstadoGps(gps); FtColetaFechado(ChavesColeta.FECHADO_GPS, "Mantém o GPS procurando em segundo plano, com uma notificação, para a posição estar pronta ao abrir. Gasta mais bateria."); return@FtColuna }
        FtPainel(titulo = "Coordenadas") {
            FtLeitura(num(l.latitude, 6), unidade = "lat")
            FtLeitura(num(l.longitude, 6), unidade = "lon")
        }
        FtInfos(null, listOf(
            "Graus e minutos" to "${grausMinutos(l.latitude, true)}  ${grausMinutos(l.longitude, false)}",
            "Altitude (GPS)" to if (l.hasAltitude()) "${num(l.altitude, 0)} m" else null,
            "Altitude acima do mar" to if (android.os.Build.VERSION.SDK_INT >= 34 && l.hasMslAltitude()) "${num(l.mslAltitudeMeters, 0)} m" else null,
            "Precisão" to "± ${num(l.accuracy, 0)} m",
            "Atualizada há" to formatarDuracao((System.currentTimeMillis() - l.time).coerceAtLeast(0)),
        ))
        OdBotao("Ver no mapa offline", {
            escopo.launch {
                io.github.andrexagris.ferramentas.dados.Ajustes.definirTexto(ctx, CHAVE_ALVO_MAPA, "${l.latitude}, ${l.longitude}")
                abrir("localizacao.mapa")
            }
        }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = FtIcones.Map, navega = true)
        FtBotoes {
            OdBotao("Copiar", { copiarTexto(ctx, "${l.latitude}, ${l.longitude}"); toasts.mostrar("Coordenadas copiadas.") }, Modifier.weight(1f))
            OdBotao("Compartilhar", { io.github.andrexagris.ferramentas.base.compartilharTexto(ctx, "https://www.openstreetmap.org/?mlat=${l.latitude}&mlon=${l.longitude}#map=17/${l.latitude}/${l.longitude}") }, Modifier.weight(1f))
        }
        FtColetaFechado(ChavesColeta.FECHADO_GPS, "Mantém o GPS procurando em segundo plano, com uma notificação, para a posição estar pronta ao abrir. Gasta mais bateria.")
        FtNota("A altitude do GPS costuma errar 10 m ou mais. Para altitude precisa, só com barômetro.")
    }
}

@Composable
private fun AltimetroBarometrico() {
    val p by rememberSensor(Sensor.TYPE_PRESSURE)
    var nivelMar by rememberAjusteFloat("localizacao.altimetro.nivel-mar", SensorManager.PRESSURE_STANDARD_ATMOSPHERE)
    var texto by rememberSaveable { mutableStateOf("") }
    val hpa = p?.get(0)
    FtColuna {
        FtPainel(titulo = "Altitude") {
            FtLeitura(hpa?.let { odFormatar(SensorManager.getAltitude(nivelMar, it).toDouble(), 1) } ?: "—", unidade = "m", tamanho = OdTamanhoLeitura.Destaque)
            FtLeitura(hpa?.let { odFormatar(it.toDouble(), 1) } ?: "—", unidade = "hPa")
        }
        FtCampo(texto, { texto = it }, "Altitude conhecida aqui (para calibrar)", numerico = true, sufixo = "m")
        OdBotao("Calibrar", {
            val alt = texto.numero() ?: return@OdBotao
            if (hpa != null) nivelMar = (hpa / Math.pow(1 - alt / 44330.0, 5.255)).toFloat()
        }, Modifier.fillMaxWidth())
        FtNota("Sem calibrar, usa a pressão padrão ao nível do mar (1013,25 hPa). A pressão muda com o tempo, então recalibre em lugares de altitude conhecida.")
    }
}

@Composable
private fun DuplaFrequencia() {
    val gps = rememberGps()
    val sats = gps.satelites
    val l5 = sats.filter { it.freqMhz != null && it.freqMhz < 1200 }
    FtColuna {
        FtPainel(titulo = "Segunda frequência (L5/E5a)") {
            FtLeitura(if (sats.isEmpty()) "Procurando…" else if (l5.isNotEmpty()) "Sim" else "Não detectada", tamanho = OdTamanhoLeitura.Destaque)
        }
        if (sats.isEmpty()) FtEstadoGps(gps)
        FtInfos(null, listOf("Satélites com frequência informada" to sats.count { it.freqMhz != null }.toString(), "Em L5/E5a (≈1176 MHz)" to l5.size.toString(), "Usados na posição" to l5.count { it.usado }.toString()))
        OdGrupoConfig("Frequências vistas") {
            sats.mapNotNull { s -> s.freqMhz?.let { "${nomeConstelacao(s.constelacao)} · ${num(it, 2)} MHz" } }.groupingBy { it }.eachCount().forEach { (f, n) -> OdLinhaConfig(f, descricao = "$n satélites") }
        }
        FtNota("Com duas frequências (L1 + L5) o GPS corrige o erro da ionosfera e fica bem mais preciso em cidades. Depende do chip do aparelho.")
    }
}

/** Declinação magnética no lugar (para o norte verdadeiro), se houver posição. */
@SuppressLint("MissingPermission")
private fun declinacao(c: Context): Float? {
    if (!c.temPermissao(Permissao.Localizacao)) return null
    val lm = c.getSystemService(LocationManager::class.java)
    val l = runCatching { lm.getLastKnownLocation(LocationManager.GPS_PROVIDER) ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER) }.getOrNull() ?: return null
    return GeomagneticField(l.latitude.toFloat(), l.longitude.toFloat(), l.altitude.toFloat(), System.currentTimeMillis()).declination
}

@Composable
fun rememberAzimute(): Pair<Float?, Int> {
    val rv by rememberSensor(Sensor.TYPE_ROTATION_VECTOR, SensorManager.SENSOR_DELAY_GAME)
    var suave by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(rv) {
        val r = rv ?: return@LaunchedEffect
        val az = orientacao(r.valores)[0]
        suave = suave?.let { s -> val d = ((az - s + 540) % 360) - 180; (s + d * 0.2f + 360) % 360 } ?: az
    }
    return suave to (rv?.precisao ?: 0)
}

@Composable
private fun Bussola() {
    val c = LocalContext.current
    val (az, precisao) = rememberAzimute()
    val decl = remember { declinacao(c) }
    var verdadeiro by rememberSaveable { mutableStateOf(true) }
    val rumo = az?.let { if (verdadeiro && decl != null) (it + decl + 360) % 360 else it }
    FtColuna {
        if (rumo == null) { OdEstadoRecurso(OdTipoEstado.Medindo, "Lendo sensores", "Segure o celular deitado."); return@FtColuna }
        OdBussola(rumo, Modifier.fillMaxWidth())
        FtPainel { FtLeitura("${rumoInteiro(rumo)}° ${pontoCardeal(rumo)}", tamanho = OdTamanhoLeitura.Destaque) }
        if (decl != null) io.github.andrexagris.opendesign.OdSegmentado(listOf(true to "Norte verdadeiro", false to "Norte magnético"), verdadeiro, { verdadeiro = it })
        FtInfos(null, listOf(
            "Declinação magnética aqui" to decl?.let { "${num(it, 1)}°" },
            "Calibração" to when (precisao) { SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "Boa"; SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "Média"; else -> "Ruim: mova o celular em forma de 8" },
        ))
        if (decl == null) FtNota("Sem a localização, a bússola mostra o norte magnético. Abra uma ferramenta de GPS uma vez para ter o norte verdadeiro.")
        FtNota("Segure deitado e longe de ímãs, alto-falantes e metal.")
    }
}

/** Seta que aponta um ângulo (0 = para cima), para "voltar ao ponto". */
@Composable
private fun Seta(angulo: Float) {
    val c = OdTema.cores
    Canvas(Modifier.size(180.dp).semantics { contentDescription = "Seta apontando ${angulo.toInt()} graus" }) {
        rotate(angulo) {
            val w = size.width; val h = size.height
            val p = Path().apply { moveTo(w / 2, h * 0.08f); lineTo(w * 0.78f, h * 0.62f); lineTo(w / 2, h * 0.5f); lineTo(w * 0.22f, h * 0.62f); close() }
            drawPath(p, c.escalaReferencia)
            drawCircle(c.escalaTrilho, w * 0.46f, style = Stroke(2.dp.toPx()))
        }
    }
}

@Composable
private fun VoltarAoPonto() {
    val c = LocalContext.current
    val banco = remember { BancoDados.de(c).itens() }
    val pontos by produceState(emptyList<ItemSalvo>()) { banco.observar(Tipos.PONTO).collect { value = it } }
    val gps = rememberGps()
    val local = gps.posicao
    val (az, _) = rememberAzimute()
    var alvo by rememberSaveable { mutableStateOf<Long?>(null) }
    var nome by rememberSaveable { mutableStateOf("") }
    val escopo = rememberCoroutineScope()
    val toasts = LocalToasts.current
    val p = pontos.firstOrNull { it.id == alvo }
    BackHandler(alvo != null) { alvo = null }
    FtColuna {
        val l = local
        if (p != null && l != null) {
            val f = p.campos()
            val destino = Location("").apply { latitude = f["lat"]!!.toDouble(); longitude = f["lon"]!!.toDouble() }
            val dist = l.distanceTo(destino)
            val rumo = (l.bearingTo(destino) + 360) % 360
            // O rumo entre dois pontos é pelo norte verdadeiro e a bússola dá o magnético: sem a declinação, a seta errava uns 20° no Sul do Brasil.
            val norte = remember(l.latitude.toInt(), l.longitude.toInt()) { GeomagneticField(l.latitude.toFloat(), l.longitude.toFloat(), l.altitude.toFloat(), System.currentTimeMillis()).declination }
            val chegou = dist <= maxOf(l.accuracy, 5f)
            if (!chegou) Column(Modifier.fillMaxWidth(), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) { Seta(((rumo - (az ?: 0f) - norte) + 720) % 360) }
            FtPainel(titulo = if (chegou) "Você chegou: ${p.nome}" else p.nome) { FtLeitura(if (dist >= 1000) num(dist / 1000.0, 2) else num(dist, 0), unidade = if (dist >= 1000) "km" else "m", tamanho = OdTamanhoLeitura.Destaque) }
            FtInfos(null, listOf("Direção" to "${rumoInteiro(rumo)}° ${pontoCardeal(rumo)}", "Precisão do GPS" to "± ${num(l.accuracy, 0)} m"))
            OdBotao("Escolher outro ponto", { alvo = null }, Modifier.fillMaxWidth())
        } else {
            if (l == null) FtEstadoGps(gps)
            FtCampo(nome, { nome = it }, "Nome do ponto (ex.: carro)")
            OdBotao("Marcar aqui", {
                l ?: return@OdBotao
                escopo.launch { banco.salvar(ItemSalvo.de(Tipos.PONTO, nome.ifBlank { "Ponto" }, mapOf("lat" to l.latitude, "lon" to l.longitude))); nome = ""; toasts.mostrar("Ponto marcado.") }
            }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, habilitado = l != null)
            if (pontos.isNotEmpty()) OdGrupoConfig("Voltar para") {
                pontos.forEach { pt ->
                    val f = pt.campos()
                    val dist = l?.let { FloatArray(1).also { r -> Location.distanceBetween(it.latitude, it.longitude, f["lat"]!!.toDouble(), f["lon"]!!.toDouble(), r) }[0] }
                    OdLinhaConfig(pt.nome, Modifier.odClicavel({ alvo = pt.id }), descricao = listOfNotNull(dist?.let { if (it >= 1000) "a ${num(it / 1000.0, 1)} km" else "a ${num(it, 0)} m" }, io.github.andrexagris.ferramentas.base.formatarDataHora(pt.criado)).joinToString(" · ")) {
                        OdBotaoIcone(io.github.andrexagris.opendesign.OdIcones.Lixeira, "Apagar ${pt.nome}", {
                            escopo.launch { banco.apagar(pt.id); toasts.mostrar("${pt.nome} apagado.", acao = "Desfazer", aoAgir = { escopo.launch { banco.salvar(pt) } }) }
                        })
                    }
                }
            }
        }
        FtNota("A seta usa a bússola: segure o celular deitado e gire o corpo até a seta apontar para cima.")
    }
}

@Composable
private fun Velocimetro() {
    val gps = rememberGps()
    val local = gps.posicao
    var maxima by rememberSaveable { mutableFloatStateOf(0f) }
    var distancia by rememberSaveable { mutableDoubleStateOf(0.0) }
    var anterior by rememberSaveable { mutableStateOf<Location?>(null) }
    var movendoMs by rememberSaveable { mutableLongStateOf(0L) }
    io.github.andrexagris.ferramentas.base.ManterTelaLigada()
    LaunchedEffect(local) {
        val l = local ?: return@LaunchedEffect
        val vel = if (l.hasSpeed()) l.speed else null
        if (vel != null && l.accuracy <= 30) maxima = maxOf(maxima, vel * 3.6f)
        val a = anterior
        // Só anda o ponto de referência quando o deslocamento conta: antes, a pé (menos de 2 m por segundo) a distância ficava em zero.
        if (a == null) { if (l.accuracy <= 30) anterior = l }
        else if (deslocou(a.distanceTo(l).toDouble(), l.accuracy, vel)) { distancia += a.distanceTo(l); movendoMs += (l.time - a.time).coerceIn(0, 60_000); anterior = l }
        else if (vel != null && vel < VELOCIDADE_PARADO) anterior = Location(a).apply { time = l.time } // parado: o tempo não entra na média
    }
    // O GPS para de mandar posição quando perde o sinal (túnel): sem isto, a última velocidade ficava congelada na tela.
    val semSinal = local != null && android.os.SystemClock.elapsedRealtimeNanos() - local.elapsedRealtimeNanos > 5_000_000_000L
    val kmh = local?.takeIf { it.hasSpeed() && !semSinal }?.speed?.takeIf { it >= VELOCIDADE_PARADO }?.times(3.6f) ?: 0f
    FtColuna {
        if (local == null) FtEstadoGps(gps)
        if (semSinal) FtNota("Sinal do GPS perdido. A velocidade volta quando ele voltar.")
        FtLeitura(if (local == null || semSinal) "—" else num(kmh, 0), unidade = "km/h", tamanho = OdTamanhoLeitura.Destaque)
        OdEscalaArco(kmh, 0f, if (maxima > 120) 240f else 120f)
        FtInfos(null, listOf("Máxima" to "${num(maxima, 0)} km/h", "Distância" to "${num(distancia / 1000, 2)} km",
            "Média em movimento" to if (movendoMs > 0) "${num(distancia / (movendoMs / 1000.0) * 3.6, 0)} km/h" else "—", "Precisão" to local?.let { "± ${num(it.accuracy, 0)} m" }))
        OdBotao("Zerar", { maxima = 0f; distancia = 0.0; movendoMs = 0L; anterior = null }, Modifier.fillMaxWidth())
        FtNota("Funciona melhor a céu aberto. Em túneis e entre prédios a velocidade some ou pula.")
    }
}

@Composable
private fun MedidorArea() {
    val gps = rememberGps()
    val local = gps.posicao
    // Guardado como lista simples de números: girar a tela no meio da volta não perde os cantos já marcados.
    val pontos = rememberSaveable(saver = androidx.compose.runtime.saveable.listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<Pair<Double, Double>>, Double>(
        save = { l -> l.flatMap { listOf(it.first, it.second) } }, restore = { v -> mutableStateListOf<Pair<Double, Double>>().apply { v.chunked(2).forEach { add(it[0] to it[1]) } } },
    )) { mutableStateListOf() }
    // Área pela fórmula do laço (shoelace) numa projeção local em metros.
    val (area, perimetro) = if (pontos.size < 3) 0.0 to 0.0 else {
        val lat0 = Math.toRadians(pontos.map { it.first }.average())
        val xy = pontos.map { (la, lo) -> Math.toRadians(lo) * 6371000 * cos(lat0) to Math.toRadians(la) * 6371000 }
        val a = abs(xy.indices.sumOf { i -> val (x1, y1) = xy[i]; val (x2, y2) = xy[(i + 1) % xy.size]; x1 * y2 - x2 * y1 }) / 2
        val per = xy.indices.sumOf { i -> val (x1, y1) = xy[i]; val (x2, y2) = xy[(i + 1) % xy.size]; Math.hypot(x2 - x1, y2 - y1) }
        a to per
    }
    FtColuna {
        if (local == null) FtEstadoGps(gps)
        FtPainel(titulo = "Área") {
            FtLeitura(if (pontos.size < 3) "—" else if (area >= 10000) num(area / 10000, 3) else num(area, 0), unidade = if (area >= 10000) "hectares" else "m²", tamanho = OdTamanhoLeitura.Destaque)
            if (pontos.size >= 3) FtLeitura(num(perimetro, 0), unidade = "m de perímetro")
        }
        FtInfos(null, listOf("Pontos" to pontos.size.toString(), "Precisão do GPS agora" to local?.let { "± ${num(it.accuracy, 0)} m" }))
        FtBotoes {
            OdBotao("Marcar ponto", { local?.let { pontos += it.latitude to it.longitude } }, Modifier.weight(1f), tipo = OdTipoBotao.Primario, habilitado = local != null)
            OdBotao("Desfazer último", { pontos.removeAt(pontos.lastIndex) }, Modifier.weight(1f), habilitado = pontos.isNotEmpty())
        }
        if (pontos.isNotEmpty()) OdBotao("Recomeçar", { pontos.clear() }, Modifier.fillMaxWidth())
        if (pontos.size in 1..2) FtNota("Marque pelo menos 3 cantos para ver a área.")
        FtNota("Ande pelo contorno e marque cada canto. O erro do GPS (vários metros) pesa muito em áreas pequenas: use para terrenos, não para cômodos.")
    }
}

@Composable
private fun Trajeto() {
    val c = LocalContext.current
    val tarefa by ServicoMedicao.estadoAtual.collectAsState()
    val t = tarefa as? TarefaMedicao.Trajeto
    val rodando by ServicoMedicao.rodando.collectAsState()
    val comNotificacao = rememberComPermissao(Permissao.Notificacoes)
    val gps = rememberGps()
    var versao by remember { mutableStateOf(0) }
    var apagar by remember { mutableStateOf<TrajetoSalvo?>(null) }
    val abrir = io.github.andrexagris.ferramentas.ui.ferramentas.LocalAbrirFerramenta.current
    val escopo = androidx.compose.runtime.rememberCoroutineScope()
    fun verNoMapa(inicio: Long) { escopo.launch { io.github.andrexagris.ferramentas.dados.Ajustes.definirTexto(c, CHAVE_TRAJETO_MAPA, inicio.toString()); abrir("localizacao.mapa") } }
    FtColuna {
        if (gps.posicao == null || (t != null && t.pontos.isEmpty())) FtEstadoGps(gps)
        FtBotaoMedir(rodando && t != null, { liga ->
            if (liga) comNotificacao { ServicoMedicao.iniciar(c, ServicoMedicao.ACAO_TRAJETO) } else ServicoMedicao.parar(c)
        }, iniciar = "Gravar trajeto")
        if (t != null) {
            FtPainel(titulo = "Distância") { FtLeitura(num(t.distanciaM / 1000, 2), unidade = "km", tamanho = OdTamanhoLeitura.Destaque) }
            val dur = (t.pontos.lastOrNull()?.tempo ?: t.inicio) - t.inicio
            FtInfos(null, listOf("Duração" to formatarDuracao(dur), "Pontos" to t.pontos.size.toString(),
                "Velocidade média" to if (dur > 0) "${num(t.distanciaM / (dur / 1000.0) * 3.6, 1)} km/h" else null))
            OdBotao("Exportar GPX", { compartilharArquivo(c, "trajeto-${t.inicio}.gpx", "application/gpx+xml") { it.writeText(gpx(t.pontos)) } }, Modifier.fillMaxWidth(), habilitado = t.pontos.size > 1)
            OdBotao("Ver no mapa", { verNoMapa(t.inicio) }, Modifier.fillMaxWidth(), icone = FtIcones.Map2, habilitado = t.pontos.size > 1, navega = true)
        }
        val salvos by produceState(emptyList<TrajetoSalvo>(), rodando, versao) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { Trajetos.listar(c) } }
        if (salvos.isNotEmpty()) OdGrupoConfig("Trajetos gravados") {
            salvos.forEach { s ->
                OdLinhaConfig("${num(s.metros / 1000.0, 2)} km", descricao = "${io.github.andrexagris.ferramentas.base.formatarDataHora(s.inicio)} · ${formatarDuracao(s.duracaoMs)}") {
                    OdBotaoIcone(FtIcones.Map2, "Ver no mapa o trajeto de ${io.github.andrexagris.ferramentas.base.formatarDataHora(s.inicio)}", { verNoMapa(s.inicio) }, navega = true)
                    OdBotaoIcone(FtIcones.Share, "Exportar o trajeto de ${io.github.andrexagris.ferramentas.base.formatarDataHora(s.inicio)}", { compartilharArquivo(c, "trajeto-${s.inicio}.gpx", "application/gpx+xml") { s.arquivo.copyTo(it, overwrite = true) } }, navega = true)
                    OdBotaoIcone(io.github.andrexagris.opendesign.OdIcones.Lixeira, "Apagar o trajeto de ${io.github.andrexagris.ferramentas.base.formatarDataHora(s.inicio)}", { apagar = s })
                }
            }
        }
        apagar?.let { s ->
            io.github.andrexagris.opendesign.OdDialogo("Apagar o trajeto de ${io.github.andrexagris.ferramentas.base.formatarDataHora(s.inicio)}?", "Os ${num(s.metros / 1000.0, 2)} km gravados serão perdidos.", "Apagar trajeto",
                { s.arquivo.delete(); apagar = null; versao++ }, { apagar = null }, destrutivo = true)
        }
        FtNota("Continua gravando com a tela apagada. O arquivo GPX abre no OsmAnd, Strava, Google Earth e outros.")
    }
}

