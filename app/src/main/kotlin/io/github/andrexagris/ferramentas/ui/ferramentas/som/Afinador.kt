package io.github.andrexagris.ferramentas.ui.ferramentas.som

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.base.dbfs
import io.github.andrexagris.ferramentas.base.fluxoMicrofone
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.base.rms
import io.github.andrexagris.ferramentas.base.yin
import io.github.andrexagris.ferramentas.dados.rememberAjusteBool
import io.github.andrexagris.ferramentas.dados.rememberAjusteFloat
import io.github.andrexagris.ferramentas.dados.rememberAjusteTexto
import io.github.andrexagris.ferramentas.logica.Afinacao
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtDeslizante
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLinhaMarcar
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.opendesign.OdEscalaLinear
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdFaixa
import io.github.andrexagris.opendesign.OdFolhaInferior
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdLinhaOpcao
import io.github.andrexagris.opendesign.OdLinhaValor
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoFaixa
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin

/** Nomes em português para leitores de tela e para a nota de rodapé ("E" = Mi). */
private val SOLFEJO = mapOf('C' to "Dó", 'D' to "Ré", 'E' to "Mi", 'F' to "Fá", 'G' to "Sol", 'A' to "Lá", 'B' to "Si")

private fun falada(nota: String): String {
    val base = SOLFEJO[nota[0]] ?: nota
    return base + (if ('#' in nota) " sustenido" else "") + nota.filter { it.isDigit() }.let { if (it.isEmpty()) "" else " $it" }
}

/** Afinado dentro de ±5 cents. */
private const val TOLERANCIA = 5.0

private enum class ModoAfinador(val rotulo: String) { Cromatico("Cromático"), Corda("Corda a corda") }

/**
 * Afinador com duas abas embaixo: Cromático (qualquer nota, mostrador em semicírculo e fileira das 12 notas) e
 * Corda a corda (escolhe o instrumento e a corda; régua de afinação fina). A detecção é a mesma (YIN).
 */
@Composable
internal fun Afinador() {
    var modoNome by rememberAjusteTexto("som.afinador.modo", ModoAfinador.Cromatico.name)
    val modo = ModoAfinador.entries.firstOrNull { it.name == modoNome } ?: ModoAfinador.Cromatico
    var la4 by rememberAjusteFloat("som.afinador.la4", 440f)
    var freq by remember { mutableStateOf<Double?>(null) }
    var nivel by remember { mutableStateOf(-90.0) }
    LaunchedEffect(Unit) {
        fluxoMicrofone(4096).collect { b ->
            val r = rms(b)
            nivel = dbfs(r)
            val f = if (r > 0.005) yin(b)?.takeIf { it in 25.0..2000.0 } else null
            // Suaviza só quando a nova leitura está perto da anterior (menos de meio semitom); senão troca na hora.
            freq = if (f == null) null else freq?.let { s -> if (abs(1200 * ln(f / s) / ln(2.0)) < 50) s * 0.6 + f * 0.4 else f } ?: f
        }
    }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                io.github.andrexagris.ferramentas.ui.ferramentas.FtAvisoMicrofone()
                NivelMicrofone(nivel, Modifier.padding(horizontal = OdEspacos.e4).padding(top = OdEspacos.e3))
                when (modo) {
                    ModoAfinador.Cromatico -> Cromatico(freq, la4.toDouble())
                    ModoAfinador.Corda -> CordaACorda(freq, la4.toDouble())
                }
                Column(Modifier.padding(OdEspacos.e4), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
                    FtDeslizante("Lá de referência", la4, { la4 = it.toInt().toFloat() }, 430f..450f, "${la4.toInt()} Hz", passos = 19)
                    NotaRodapeAfinador()
                }
            }
        }
        AbasInferiores(modo) { modoNome = it.name }
    }
}

@Composable
private fun AbasInferiores(modo: ModoAfinador, aoMudar: (ModoAfinador) -> Unit) {
    val c = OdTema.cores
    Row(Modifier.fillMaxWidth().background(c.superficie).padding(horizontal = OdEspacos.e2, vertical = OdEspacos.e1)) {
        ModoAfinador.entries.forEach { m ->
            val sel = m == modo
            Column(
                Modifier.weight(1f).heightIn(min = OdMedidas.alvoToque).selectable(sel, role = Role.Tab, onClick = { aoMudar(m) })
                    .background(if (sel) c.primaria.fundo else c.superficie, RoundedCornerShape(OdRaios.controle)).padding(vertical = OdEspacos.e2),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(if (m == ModoAfinador.Cromatico) FtIcones.Music else FtIcones.GuitarPick, null, tint = if (sel) c.primaria.cor else c.texto2)
                Text(m.rotulo, style = OdTema.tipografia.uiPequeno, color = if (sel) c.primaria.texto else c.texto2)
            }
        }
    }
}

/** Barra fina com o nível do microfone (de −60 a 0 dBFS). */
@Composable
private fun NivelMicrofone(db: Double, modifier: Modifier = Modifier) {
    val c = OdTema.cores
    val frac = ((db + 60) / 60).coerceIn(0.0, 1.0).toFloat()
    Row(modifier.fillMaxWidth().semantics { contentDescription = "Nível do microfone: ${num(db, 0)} dBFS" }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
        Icon(FtIcones.Microphone, null, tint = c.texto2, modifier = Modifier.size(18.dp))
        Box(Modifier.weight(1f).height(6.dp).background(c.borda, RoundedCornerShape(OdRaios.total))) {
            Box(Modifier.fillMaxWidth(frac).height(6.dp).background(if (frac > 0.3f) c.primaria.cor else c.texto2, RoundedCornerShape(OdRaios.total)))
        }
    }
}

/** Texto de estado que nunca depende só da cor. */
private fun estado(cents: Double?): String = when {
    cents == null -> "Toque uma corda"
    abs(cents) <= TOLERANCIA -> "Afinado"
    cents < 0 -> "Abaixo: aperte a corda"
    else -> "Acima: afrouxe a corda"
}

// ------------------------------------------------------------------ Cromático

@Composable
private fun Cromatico(freq: Double?, la4: Double) {
    val c = OdTema.cores
    val (midi, cents) = freq?.let { Afinacao.maisProxima(it, la4) } ?: (null to null)
    val nome = midi?.let { Afinacao.nome(it) }
    val dentro = cents != null && abs(cents) <= TOLERANCIA
    Column(Modifier.fillMaxWidth().padding(horizontal = OdEspacos.e4, vertical = OdEspacos.e3), horizontalAlignment = Alignment.CenterHorizontally) {
        // Nota grande: letra, sustenido e oitava menores.
        Row(
            Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite; contentDescription = nome?.let { "Nota ${falada(it)}. ${estado(cents)}" } ?: "Toque uma corda" },
            verticalAlignment = Alignment.Bottom,
        ) {
            val letra = nome?.take(1) ?: "—"
            Text(letra, style = OdTema.tipografia.leituraDestaque.copy(fontSize = OdTema.tipografia.leituraDestaque.fontSize * 1.6f), color = if (dentro) c.escalaDentro else c.texto)
            if (nome != null) Column(Modifier.padding(bottom = OdEspacos.e3)) {
                Text(if ('#' in nome) "♯" else " ", style = OdTema.tipografia.uiTitulo, color = c.texto)
                Text(nome.filter { it.isDigit() }, style = OdTema.tipografia.uiSubtitulo, color = c.texto2)
            }
        }
        Text(estado(cents), style = OdTema.tipografia.uiSubtitulo, color = if (dentro) c.escalaDentro else c.texto2)
        Text(
            if (freq == null) " " else "${num(freq, 1)} Hz · ${if (cents!! >= 0) "+" else "−"}${num(abs(cents), 0)} cents",
            style = OdTema.tipografia.uiPequeno, color = c.texto2,
        )
        MostradorSemicirculo(cents, Modifier.fillMaxWidth().padding(top = OdEspacos.e3))
        FileiraNotas(midi?.let { Afinacao.indiceNaFileira(it) }, Modifier.padding(top = OdEspacos.e4))
    }
}

/** Semicírculo de −50 (♭, esquerda) a +50 cents (♯, direita), marca dupla no centro e ponteiro longo. */
@Composable
private fun MostradorSemicirculo(cents: Double?, modifier: Modifier = Modifier) {
    val c = OdTema.cores
    val medidor = rememberTextMeasurer()
    val estiloSimbolo = OdTema.tipografia.uiTitulo.copy(color = c.texto2)
    val estiloNumero = OdTema.tipografia.uiPequeno.copy(color = c.texto2)
    val corPonteiro = if (cents != null && abs(cents) <= TOLERANCIA) c.escalaDentro else if (cents == null) c.borda else c.primaria.cor
    Canvas(modifier.height(200.dp).semantics { contentDescription = cents?.let { "Desvio de ${num(it, 0)} cents" } ?: "Sem nota" }) {
        val raio = minOf(size.width / 2f, size.height) * 0.86f
        val centro = Offset(size.width / 2f, size.height - 14.dp.toPx())
        val abertura = 75.0 // graus para cada lado
        fun ponto(graus: Double, r: Float) = Offset(centro.x + r * sin(Math.toRadians(graus)).toFloat(), centro.y - r * cos(Math.toRadians(graus)).toFloat())
        for (k in -50..50 step 5) {
            val g = k / 50.0 * abertura
            val maior = k % 25 == 0
            val dentro = raio - (if (maior) 18.dp else 10.dp).toPx()
            drawLine(if (abs(k) <= TOLERANCIA) c.escalaDentro else c.texto2, ponto(g, dentro), ponto(g, raio), (if (maior) 2.5.dp else 1.5.dp).toPx(), StrokeCap.Round)
            if (maior && k != 0) {
                val t = medidor.measure(if (k > 0) "+$k" else "−${-k}", estiloNumero)
                val p = ponto(g, raio - 32.dp.toPx())
                drawText(t, topLeft = Offset(p.x - t.size.width / 2f, p.y - t.size.height / 2f))
            }
        }
        // Marca dupla no centro.
        val sep = 3.dp.toPx()
        listOf(-sep, sep).forEach { dx -> drawLine(c.escalaDentro, Offset(centro.x + dx, centro.y - raio - 6.dp.toPx()), Offset(centro.x + dx, centro.y - raio + 22.dp.toPx()), 2.dp.toPx()) }
        val bemol = medidor.measure("♭", estiloSimbolo)
        val sustenido = medidor.measure("♯", estiloSimbolo)
        val pb = ponto(-abertura - 10, raio * 0.92f); val ps = ponto(abertura + 10, raio * 0.92f)
        drawText(bemol, topLeft = Offset(pb.x - bemol.size.width / 2f, pb.y - bemol.size.height / 2f))
        drawText(sustenido, topLeft = Offset(ps.x - sustenido.size.width / 2f, ps.y - sustenido.size.height / 2f))
        // Ponteiro a partir do círculo da base.
        val g = (cents ?: 0.0).coerceIn(-50.0, 50.0) / 50.0 * abertura
        drawLine(corPonteiro, centro, ponto(g, raio - 4.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
        drawCircle(corPonteiro, 10.dp.toPx(), centro)
        drawCircle(c.fundo, 4.dp.toPx(), centro)
    }
}

/** As 12 notas a partir do Lá, com um traço embaixo da nota atual. */
@Composable
private fun FileiraNotas(indice: Int?, modifier: Modifier = Modifier) {
    val c = OdTema.cores
    Row(modifier.fillMaxWidth()) {
        Afinacao.notasDoLa.forEachIndexed { i, n ->
            val atual = i == indice
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    n.replace("#", "♯"), textAlign = TextAlign.Center,
                    style = OdTema.tipografia.uiPequeno.copy(fontWeight = if (atual) FontWeight.Bold else FontWeight.Normal),
                    color = if (atual) c.primaria.cor else c.texto2,
                )
                Box(Modifier.padding(top = OdEspacos.e1).size(width = 14.dp, height = 3.dp).background(if (atual) c.primaria.cor else c.fundo, RoundedCornerShape(OdRaios.total)))
            }
        }
    }
}

// ------------------------------------------------------------------ Corda a corda

@Composable
private fun CordaACorda(freq: Double?, la4: Double) {
    val c = OdTema.cores
    var idInstrumento by rememberAjusteTexto("som.afinador.instrumento", "violao")
    val instrumento = Afinacao.instrumento(idInstrumento)
    var escolhendo by remember { mutableStateOf(false) }
    var corda by remember(instrumento.id) { mutableStateOf<Int?>(null) }
    var automatico by rememberAjusteBool("som.afinador.automatico", false)
    var tocarReferencia by rememberAjusteBool("som.afinador.referencia", true)
    // Enquanto a nota de referência toca, o microfone a ouviria: a leitura fica de lado nesse tempo.
    var toques by remember { mutableStateOf(0) }
    var tocando by remember { mutableStateOf(false) }
    LaunchedEffect(toques) { if (toques > 0) { tocando = true; kotlinx.coroutines.delay(2200); tocando = false } }
    val freq = if (tocando) null else freq
    // No automático, a corda segue a nota tocada (só troca quando está a menos de 3 semitons de alguma corda).
    LaunchedEffect(freq, automatico, instrumento.id) {
        if (automatico && freq != null) {
            val k = Afinacao.cordaMaisProxima(freq, instrumento, la4)
            if (abs(Afinacao.cents(freq, instrumento.midis[k], la4)) < 300) corda = k
        }
    }
    val alvo = corda?.let { instrumento.midis[it] }
    val cents = if (alvo != null && freq != null) Afinacao.cents(freq, alvo, la4) else null
    val dentro = cents != null && abs(cents) <= TOLERANCIA
    Column(Modifier.fillMaxWidth().padding(horizontal = OdEspacos.e4, vertical = OdEspacos.e3), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
        OdGrupoConfig(null) { OdLinhaValor("Instrumento", instrumento.nome, { escolhendo = true }, descricao = instrumento.cordas.joinToString(" ") + (instrumento.observacao?.let { " · $it" } ?: "")) }
        Text(
            when {
                corda == null -> "Escolha uma corda para afinar"
                tocando -> "Ouça a nota ${instrumento.cordas[corda!!]} de referência"
                freq == null -> "Toque a corda ${instrumento.cordas[corda!!]}"
                else -> estado(cents)
            },
            style = OdTema.tipografia.uiSubtitulo, color = if (dentro) c.escalaDentro else c.texto, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        )
        Cordas(instrumento, corda, dentro) { k ->
            corda = k
            if (tocarReferencia) {
                io.github.andrexagris.ferramentas.base.Sons.nota(Afinacao.frequencia(instrumento.midis[k], la4))
                toques++
            }
        }
        OdEscalaLinear(
            (cents ?: 0.0).coerceIn(-50.0, 50.0).toFloat(), -50f, 50f, referencia = 0f, passoMenor = 5f, passoMaior = 25f, vibrarAoEntrar = true,
            faixas = if (cents == null) emptyList() else listOf(OdFaixa(-15f, -5f, OdTipoFaixa.Atencao), OdFaixa(-5f, 5f, OdTipoFaixa.Ok), OdFaixa(5f, 15f, OdTipoFaixa.Atencao)),
            descricao = if (cents == null) "Afinação fina (cents)" else "Afinação fina: ${if (cents >= 0) "+" else "−"}${num(abs(cents), 0)} cents · ${num(freq!!, 1)} Hz (alvo ${num(Afinacao.frequencia(alvo!!, la4), 1)} Hz)",
        )
        OdGrupoConfig(null) {
            FtLinhaMarcar("Tocar a nota ao escolher a corda", tocarReferencia, { tocarReferencia = it }, "Som de referência da corda, pelo alto-falante")
            FtLinhaMarcar("Escolher a corda sozinho pela nota tocada", automatico, { automatico = it })
        }
        if (tocarReferencia) io.github.andrexagris.ferramentas.ui.ferramentas.FtAvisoVolume()
    }
    if (escolhendo) OdFolhaInferior({ escolhendo = false }, titulo = "Instrumento") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = OdEspacos.e4).padding(bottom = OdEspacos.e6)) {
            OdGrupoConfig(null) {
                Afinacao.instrumentos.forEach { i ->
                    OdLinhaOpcao(i.nome, i.id == instrumento.id, { idInstrumento = i.id; escolhendo = false }, descricao = i.cordas.joinToString(" ") + (i.observacao?.let { " · $it" } ?: ""))
                }
            }
        }
    }
}

/**
 * Cordas em pé, da mais grave (esquerda, mais grossa) para a mais aguda, cada uma terminando numa tarraxa em gota
 * com o nome da nota. Toque numa corda para escolher.
 */
@Composable
private fun Cordas(instrumento: Afinacao.Instrumento, escolhida: Int?, afinada: Boolean, aoEscolher: (Int) -> Unit) {
    val c = OdTema.cores
    val medidor = rememberTextMeasurer()
    val n = instrumento.cordas.size
    Row(Modifier.fillMaxWidth().height(260.dp).background(c.superficie, RoundedCornerShape(OdRaios.painel)).padding(vertical = OdEspacos.e3)) {
        instrumento.cordas.forEachIndexed { i, nota ->
            val sel = i == escolhida
            val corCorda = if (sel) (if (afinada) c.escalaDentro else c.primaria.cor) else c.texto2
            // Espessura: a mais grave mais grossa (pela altura da nota, não pela posição: o ukulele e o banjo têm corda reentrante).
            val ordem = instrumento.midis.sortedDescending().indexOf(instrumento.midis[i])
            val grossura = (1.2f + ordem * 0.6f).coerceAtMost(4.5f)
            val estilo: TextStyle = OdTema.tipografia.uiMedio.copy(color = if (sel) (if (afinada) c.sucesso.sobre else c.primaria.sobre) else c.texto, textAlign = TextAlign.Center)
            Box(
                Modifier.weight(1f).fillMaxSize()
                    .selectable(sel, role = Role.RadioButton, onClick = { aoEscolher(i) })
                    .semantics { contentDescription = "Corda ${n - i}, ${falada(nota)}" },
            ) {
                Canvas(Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val r = minOf(size.width * 0.36f, 22.dp.toPx())
                    val topoGota = 4.dp.toPx()
                    val centroGota = Offset(cx, topoGota + r)
                    val pontaGota = Offset(cx, topoGota + r * 2.6f)
                    drawLine(corCorda, pontaGota, Offset(cx, size.height), grossura.dp.toPx())
                    // Gota: círculo com a ponta para baixo, onde a corda sai.
                    val gota = Path().apply {
                        moveTo(pontaGota.x, pontaGota.y)
                        val ang = Math.toRadians(35.0)
                        lineTo(cx - r * cos(ang).toFloat(), centroGota.y + r * sin(ang).toFloat())
                        arcTo(androidx.compose.ui.geometry.Rect(centroGota, r), (180 - 35).toFloat(), 180f + 2 * 35f, false)
                        close()
                    }
                    if (sel) drawPath(gota, if (afinada) c.escalaDentro else c.primaria.cor)
                    else { drawPath(gota, c.fundo); drawPath(gota, c.borda, style = Stroke(1.5.dp.toPx())) }
                    val t = medidor.measure(nota.replace("#", "♯"), estilo)
                    drawText(t, topLeft = Offset(cx - t.size.width / 2f, centroGota.y - t.size.height / 2f))
                }
            }
        }
    }
}

@Composable
internal fun NotaRodapeAfinador() {
    FtNota("Notas em letras, como nos afinadores: C = Dó, D = Ré, E = Mi, F = Fá, G = Sol, A = Lá, B = Si; o número é a oitava.")
}
