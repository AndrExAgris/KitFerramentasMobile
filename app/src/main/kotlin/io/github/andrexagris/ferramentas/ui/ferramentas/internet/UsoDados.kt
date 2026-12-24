package io.github.andrexagris.ferramentas.ui.ferramentas.internet

import io.github.andrexagris.opendesign.odClicavel
import androidx.core.net.toUri
import android.provider.Settings
import android.content.Intent
import io.github.andrexagris.ferramentas.logica.textoComparacao
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.base.rememberAoRetomar
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.base.RedeUso
import io.github.andrexagris.ferramentas.base.Trafego
import io.github.andrexagris.ferramentas.base.UsoAppDetalhado
import io.github.andrexagris.ferramentas.base.formatarBytes
import io.github.andrexagris.ferramentas.base.iconeDoApp
import io.github.andrexagris.ferramentas.base.localeBr
import io.github.andrexagris.ferramentas.base.trafegoAparelho
import io.github.andrexagris.ferramentas.base.usoPorAppDetalhado
import io.github.andrexagris.ferramentas.dados.rememberAjusteTexto
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.GraficoBase
import io.github.andrexagris.ferramentas.ui.ferramentas.Marca
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdEstadoRecurso
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoEstado
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

internal enum class EscalaUso(val rotulo: String) { Dia("Dia"), Semana("Semana"), Mes("Mês") }

/** Uma barra do gráfico: intervalo, rótulo curto (eixo) e rótulo longo (ao tocar). */
internal class Coluna(val inicio: Long, val fim: Long, val curto: String, val longo: String)

/** O período mostrado: título da navegação ("Dezembro"), intervalo total e as barras. */
internal class JanelaUso(val titulo: String, val inicio: Long, val fim: Long, val colunas: List<Coluna>, val marcas: List<Int>)

private val zona: ZoneId get() = ZoneId.systemDefault()
private fun LocalDate.ms(): Long = atStartOfDay(zona).toInstant().toEpochMilli()
private fun mes(d: LocalDate) = d.month.getDisplayName(TextStyle.FULL_STANDALONE, localeBr).replaceFirstChar { it.uppercase() }
private fun diaCurto(d: LocalDate) = "${d.dayOfMonth} de ${d.month.getDisplayName(TextStyle.SHORT, localeBr).trimEnd('.')}"

/** Janela da escala, voltando [atras] períodos a partir do atual (0 = hoje, esta semana, este mês). */
internal fun janela(escala: EscalaUso, atras: Int, hoje: LocalDate = LocalDate.now()): JanelaUso {
    return when (escala) {
        EscalaUso.Dia -> {
            val d = hoje.minusDays(atras.toLong())
            // O Android guarda o histórico em blocos de cerca de 2 horas: barras de 2 h não inventam detalhe.
            val cols = (0 until 12).map { i ->
                val ini = d.ms() + i * 2 * 3_600_000L
                Coluna(ini, ini + 2 * 3_600_000L, "${i * 2}h", "${diaCurto(d)}, das ${i * 2}h às ${i * 2 + 2}h")
            }
            val titulo = when (atras) { 0 -> "Hoje"; 1 -> "Ontem"; else -> d.dayOfWeek.getDisplayName(TextStyle.SHORT, localeBr).trimEnd('.').replaceFirstChar { it.uppercase() } + ", " + diaCurto(d) }
            JanelaUso(titulo, d.ms(), d.plusDays(1).ms(), cols, listOf(0, 3, 6, 9))
        }
        EscalaUso.Semana -> {
            val seg = hoje.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(atras.toLong())
            val cols = (0 until 7).map { i ->
                val d = seg.plusDays(i.toLong())
                Coluna(d.ms(), d.plusDays(1).ms(), d.dayOfWeek.getDisplayName(TextStyle.SHORT, localeBr).trimEnd('.').take(3), d.dayOfWeek.getDisplayName(TextStyle.FULL, localeBr) + ", " + diaCurto(d))
            }
            val dom = seg.plusDays(6)
            val titulo = if (atras == 0) "Esta semana" else if (seg.month == dom.month) "${seg.dayOfMonth} a ${diaCurto(dom)}" else "${diaCurto(seg)} a ${diaCurto(dom)}"
            JanelaUso(titulo, seg.ms(), seg.plusDays(7).ms(), cols, (0 until 7).toList())
        }
        EscalaUso.Mes -> {
            val primeiro = hoje.withDayOfMonth(1).minusMonths(atras.toLong())
            val n = primeiro.lengthOfMonth()
            val cols = (0 until n).map { i ->
                val d = primeiro.plusDays(i.toLong())
                Coluna(d.ms(), d.plusDays(1).ms(), "${d.dayOfMonth}", diaCurto(d))
            }
            val titulo = mes(primeiro) + if (primeiro.year != hoje.year) " de ${primeiro.year}" else ""
            JanelaUso(titulo, primeiro.ms(), primeiro.plusMonths(1).ms(), cols, listOf(0, 7, 15, 23))
        }
    }
}

/** Tudo de um período, já separado por rede: trocar entre móvel, Wi-Fi e ambos não consulta o Android de novo. */
private class DadosUso(val janela: JanelaUso, val movel: List<Trafego>, val wifi: List<Trafego>, val anterior: Map<RedeUso, Trafego>, val apps: List<UsoAppDetalhado>) {
    fun barras(r: RedeUso): List<Trafego> = when (r) { RedeUso.Movel -> movel; RedeUso.Wifi -> wifi; RedeUso.Ambas -> movel.zip(wifi) { a, b -> a + b } }
    fun total(r: RedeUso): Trafego = barras(r).fold(Trafego()) { a, b -> a + b }
    fun antes(r: RedeUso): Long = r.partes.sumOf { anterior.getValue(it).total }
}

private val RedeUso.partes: List<RedeUso> get() = if (this == RedeUso.Ambas) listOf(RedeUso.Movel, RedeUso.Wifi) else listOf(this)

/**
 * Uso de dados no estilo dos monitores de rede: período (dia, semana, mês) e rede (móvel, Wi-Fi, ambos) em cima,
 * navegação entre períodos, barras empilhadas (baixado embaixo, enviado em cima), resumo com anel e a lista de apps.
 */
@Composable
internal fun UsoPorApp() {
    val ctx = LocalContext.current
    var escalaNome by rememberAjusteTexto("internet.uso.escala", EscalaUso.Mes.name)
    var redeNome by rememberAjusteTexto("internet.uso.rede", RedeUso.Ambas.name)
    val escala = EscalaUso.entries.firstOrNull { it.name == escalaNome } ?: EscalaUso.Mes
    val rede = RedeUso.entries.firstOrNull { it.name == redeNome } ?: RedeUso.Ambas
    var atras by rememberSaveable(escala) { mutableStateOf(0) }
    var tocada by remember(escala, atras) { mutableStateOf<Int?>(null) }
    val retomadas = rememberAoRetomar()
    val pedida = remember(escala, atras, retomadas) { janela(escala, atras) }
    val lidos by produceState<DadosUso?>(null, pedida) {
        value = withContext(Dispatchers.IO) {
            val agora = System.currentTimeMillis()
            fun barras(r: RedeUso) = pedida.colunas.map { col -> if (col.inicio > agora) Trafego() else ctx.trafegoAparelho(r.tipos.first(), col.inicio, minOf(col.fim, agora)) }
            val fim = minOf(pedida.fim, agora)
            // Período anterior até o mesmo ponto: no dia 10, compara com os 10 primeiros dias do mês passado.
            val antes = janela(escala, atras + 1)
            val fimAntes = minOf(antes.fim, antes.inicio + (fim - pedida.inicio))
            val anterior = RedeUso.Ambas.partes.associateWith { r -> ctx.trafegoAparelho(r.tipos.first(), antes.inicio, fimAntes) }
            DadosUso(pedida, barras(RedeUso.Movel), barras(RedeUso.Wifi), anterior, ctx.usoPorAppDetalhado(pedida.inicio, fim))
        }
    }
    val c = OdTema.cores
    val corBaixado = c.info.cor
    val corEnviado = c.sucesso.cor
    FtColuna {
        OdSegmentado(EscalaUso.entries.map { it to it.rotulo }, escala, { escalaNome = it.name })
        OdSegmentado(listOf(RedeUso.Movel to "Móvel", RedeUso.Wifi to "Wi-Fi", RedeUso.Ambas to "Ambos"), rede, { redeNome = it.name })
        Row(verticalAlignment = Alignment.CenterVertically) {
            OdBotaoIcone(FtIcones.ChevronLeft, "Período anterior", { atras++ })
            Text(pedida.titulo, style = OdTema.tipografia.uiTitulo, color = c.texto, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            OdBotaoIcone(FtIcones.ChevronRight, "Próximo período", { atras-- }, habilitado = atras > 0)
        }
        // Enquanto o novo período carrega, o anterior continua na tela: sem piscar nem pular.
        val d = lidos
        if (d == null) { FtNota("Calculando…"); return@FtColuna }
        val j = d.janela
        val barras = d.barras(rede)
        val total = d.total(rede)
        if (total.total == 0L) {
            OdEstadoRecurso(OdTipoEstado.Indisponivel, "Sem uso registrado", "Nada passou ${if (rede == RedeUso.Ambas) "pela internet" else if (rede == RedeUso.Movel) "pelos dados móveis" else "pelo Wi-Fi"} neste período. O Android guarda uns 3 meses de histórico.")
            return@FtColuna
        }
        FtPainel {
            val sel = tocada?.takeIf { it < barras.size }
            Text(
                if (sel == null) if (escala == EscalaUso.Dia) "Toque numa barra para ver o horário." else "Toque numa barra para ver o dia."
                else "${j.colunas[sel].longo}: ↓ ${formatarBytes(barras[sel].baixado)}, ↑ ${formatarBytes(barras[sel].enviado)}",
                style = OdTema.tipografia.uiPequeno, color = c.texto2,
            )
            GraficoBarrasUso(j, barras, corBaixado, corEnviado, sel) { tocada = it }
            Row(horizontalArrangement = Arrangement.spacedBy(OdEspacos.e4)) {
                Legenda(corBaixado, FtIcones.ArrowDown, "Baixados")
                Legenda(corEnviado, FtIcones.ArrowUp, "Enviados")
            }
        }
        // Faixa de resumo: baixado, anel com o total e enviado; depois móvel e Wi-Fi.
        FtPainel {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Resumo(FtIcones.ArrowDown, corBaixado, "Baixados", total.baixado, Modifier.weight(1f))
                Anel(total, corBaixado, corEnviado)
                Resumo(FtIcones.ArrowUp, corEnviado, "Enviados", total.enviado, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth().padding(top = OdEspacos.e3)) {
                listOf(RedeUso.Movel to FtIcones.Antenna, RedeUso.Wifi to FtIcones.Wifi).forEach { (r, icone) ->
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(icone, null, tint = c.texto2, modifier = Modifier.size(18.dp))
                        Text(" ${r.rotulo}: ${formatarBytes(d.total(r).total)}", style = OdTema.tipografia.ui, color = if (rede == r || rede == RedeUso.Ambas) c.texto else c.texto2)
                    }
                }
            }
        }
        val dias = ((minOf(j.fim, System.currentTimeMillis()) - j.inicio) / 86_400_000.0).coerceAtLeast(1.0)
        FtInfos(null, listOf(
            "Média por dia" to if (escala == EscalaUso.Dia) null else formatarBytes((total.total / dias).toLong()),
            (when (escala) { EscalaUso.Dia -> "Comparado ao dia anterior"; EscalaUso.Semana -> "Comparado à semana anterior"; EscalaUso.Mes -> "Comparado ao mês anterior" } +
                if (atras == 0) ", até este ponto" else "") to textoComparacao(total.total, d.antes(rede)),
        ))
        val apps = d.apps.map { it to it.de(rede) }.filter { it.second.total > 0 }.sortedByDescending { it.second.total }
        if (apps.isEmpty()) OdEstadoRecurso(OdTipoEstado.Indisponivel, "Sem uso registrado", "Nenhum app usou ${if (rede == RedeUso.Ambas) "a internet" else "esta rede"} neste período.")
        else FtPainel(titulo = "Apps") {
            val max = apps.first().second.total.toFloat()
            Text("Toque num app para abrir os ajustes dele no Android.", style = OdTema.tipografia.uiPequeno, color = c.texto2)
            apps.take(50).forEach { (u, t) -> LinhaApp(u, t, max, corBaixado, corEnviado) }
        }
        FtNota("Os números são os que o Android guarda, em blocos de cerca de 2 horas; os mesmos de Configurações > Uso de dados. O histórico costuma ir até uns 3 meses.")
    }
}

@Composable
private fun Legenda(cor: Color, icone: androidx.compose.ui.graphics.vector.ImageVector, texto: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icone, null, tint = cor, modifier = Modifier.size(16.dp))
        Text(" $texto", style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
    }
}

@Composable
private fun Resumo(icone: androidx.compose.ui.graphics.vector.ImageVector, cor: Color, rotulo: String, bytes: Long, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icone, null, tint = cor)
        Text(formatarBytes(bytes), style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto)
        Text(rotulo, style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
    }
}

/** Anel com o total no meio: a parte azul é o baixado, a verde o enviado. */
@Composable
private fun Anel(t: Trafego, corBaixado: Color, corEnviado: Color) {
    val c = OdTema.cores
    Box(Modifier.size(116.dp).semantics { contentDescription = "Total ${formatarBytes(t.total)}: ${formatarBytes(t.baixado)} baixados e ${formatarBytes(t.enviado)} enviados" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(116.dp)) {
            val esp = 12.dp.toPx()
            val tl = Offset(esp / 2, esp / 2); val tam = Size(size.width - esp, size.height - esp)
            drawArc(c.borda, 0f, 360f, false, tl, tam, style = Stroke(esp))
            if (t.total > 0) {
                val ang = 360f * t.baixado / t.total
                drawArc(corBaixado, -90f, ang, false, tl, tam, style = Stroke(esp, cap = StrokeCap.Butt))
                drawArc(corEnviado, -90f + ang, 360f - ang, false, tl, tam, style = Stroke(esp, cap = StrokeCap.Butt))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(formatarBytes(t.total), style = OdTema.tipografia.uiMedio, color = c.texto)
            Text("total", style = OdTema.tipografia.uiPequeno, color = c.texto2)
        }
    }
}

/** Unidade do eixo para o maior valor: kB, MB ou GB, com o divisor. */
private fun unidadeEixo(max: Long): Pair<String, Double> = when {
    max >= 2e9 -> "GB" to 1e9
    max >= 2e6 -> "MB" to 1e6
    else -> "kB" to 1e3
}

/** Topo "redondo" do eixo: 1, 2 ou 5 vezes uma potência de 10. */
private fun topoRedondo(v: Double): Double {
    if (v <= 0) return 1.0
    val p = Math.pow(10.0, kotlin.math.floor(kotlin.math.log10(v)))
    return listOf(1.0, 2.0, 5.0, 10.0).map { it * p }.first { it >= v }
}

@Composable
private fun GraficoBarrasUso(j: JanelaUso, barras: List<Trafego>, corBaixado: Color, corEnviado: Color, selecionada: Int?, aoTocar: (Int) -> Unit) {
    val c = OdTema.cores
    val maxBytes = barras.maxOfOrNull { it.total } ?: 0L
    val (unidade, div) = unidadeEixo(maxBytes)
    val topo = topoRedondo(maxBytes / div)
    val n = barras.size
    GraficoBase(
        eixoY = "Dados ($unidade)", eixoX = when (n) { 12 -> "Hora do dia"; 7 -> "Dia da semana"; else -> "Dia do mês" },
        yMin = 0.0, yMax = topo, marcasY = listOf(0.0, topo / 2, topo), casasY = if (topo < 10) 1 else 0,
        marcasX = j.marcas.map { i -> Marca((i + 0.5f) / n, j.colunas[i].curto) },
        descricao = "Uso por ${if (n == 12) "faixa de 2 horas" else "dia"}; maior valor ${formatarBytes(maxBytes)}",
        modifier = Modifier, altura = 190.dp,
        aoTocar = { f -> aoTocar((f * n).toInt().coerceIn(0, n - 1)) },
    ) { area, y ->
        val passo = area.width / n
        val larg = (passo * 0.62f).coerceAtMost(28.dp.toPx())
        val minimo = 3.dp.toPx()
        barras.forEachIndexed { i, t ->
            val cx = area.left + passo * (i + 0.5f)
            val yBase = y(0.0)
            val yBaixado = y(t.baixado / div)
            val yTopo = y(t.total / div)
            if (i == selecionada) drawRect(c.graficoGrade, Offset(cx - passo / 2, area.top), Size(passo, area.height))
            if (t.total > 0 && yBase - yTopo < minimo) {
                // Pouco uso: uma gotinha na base, na cor do que predominou.
                drawCircle(if (t.baixado >= t.enviado) corBaixado else corEnviado, (larg / 4).coerceIn(2.dp.toPx(), 4.dp.toPx()), Offset(cx, yBase - 3.dp.toPx()))
            } else if (t.total > 0) {
                drawRect(corBaixado, Offset(cx - larg / 2, yBaixado), Size(larg, yBase - yBaixado))
                drawRect(corEnviado, Offset(cx - larg / 2, yTopo), Size(larg, yBaixado - yTopo))
            }
        }
    }
}

/** Ícone, nome, barra proporcional (azul baixado + verde enviado) e total à direita. */
@Composable
private fun LinhaApp(u: UsoAppDetalhado, t: Trafego, max: Float, corBaixado: Color, corEnviado: Color) {
    val ctx = LocalContext.current
    val c = OdTema.cores
    Row(
        Modifier.fillMaxWidth().then(
            // Toque: detalhes do app no Android, onde dá para limitar os dados em segundo plano.
            if (u.pacote == null) Modifier else Modifier.odClicavel({ runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:${u.pacote}".toUri())) } }, navega = true),
        ).padding(vertical = OdEspacos.e2).semantics(mergeDescendants = true) {
            contentDescription = "${u.nome}: ${formatarBytes(t.total)}, ${formatarBytes(t.baixado)} baixados e ${formatarBytes(t.enviado)} enviados"
        },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OdEspacos.e3),
    ) {
        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { IconeApp(u.pacote) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(OdEspacos.e1)) {
            Text(u.nome, style = OdTema.tipografia.ui, color = c.texto, maxLines = 1)
            val frac = (t.total / max).coerceIn(0.02f, 1f)
            Row(Modifier.fillMaxWidth(frac).height(6.dp)) {
                val fb = if (t.total == 0L) 0.5f else t.baixado.toFloat() / t.total
                if (fb > 0f) Box(Modifier.weight(fb.coerceAtLeast(0.001f)).height(6.dp).background(corBaixado, RoundedCornerShape(topStart = OdRaios.total, bottomStart = OdRaios.total)))
                if (fb < 1f) Box(Modifier.weight((1 - fb).coerceAtLeast(0.001f)).height(6.dp).background(corEnviado, RoundedCornerShape(topEnd = OdRaios.total, bottomEnd = OdRaios.total)))
            }
        }
        Text(formatarBytes(t.total), style = OdTema.tipografia.uiMedio, color = c.texto)
    }
}
