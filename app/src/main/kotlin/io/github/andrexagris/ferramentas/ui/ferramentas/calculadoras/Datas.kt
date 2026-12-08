package io.github.andrexagris.ferramentas.ui.ferramentas.calculadoras

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.andrexagris.ferramentas.dados.rememberAjusteBool
import io.github.andrexagris.ferramentas.dados.rememberTextoSalvo
import io.github.andrexagris.ferramentas.logica.Datas
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.FtResultado
import io.github.andrexagris.ferramentas.ui.ferramentas.numero
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdLeitura
import io.github.andrexagris.opendesign.OdLinhaInterruptor
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTamanhoLeitura
import io.github.andrexagris.opendesign.OdTema
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

/** Campo de data: digitar (dd/mm/aaaa) ou escolher no calendário. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FtCampoData(texto: String, aoMudar: (String) -> Unit, rotulo: String, modifier: Modifier = Modifier) {
    var calendario by remember { mutableStateOf(false) }
    val data = Datas.ler(texto)
    FtCampo(
        texto, aoMudar, rotulo, modifier,
        erro = if (texto.isNotBlank() && data == null) "Use dia/mês/ano, como 25/12/2026." else null,
        acaoFinal = { OdBotaoIcone(FtIcones.Calendar, "Escolher no calendário", { calendario = true }) },
    )
    if (calendario) {
        val estado = rememberDatePickerState(initialSelectedDateMillis = (data ?: LocalDate.now()).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { calendario = false },
            confirmButton = {
                TextButton({
                    estado.selectedDateMillis?.let { aoMudar(Datas.escrever(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())) }
                    calendario = false
                }) { Text("Escolher") }
            },
            dismissButton = { TextButton({ calendario = false }) { Text("Cancelar") } },
        ) { DatePicker(estado) }
    }
}

@Composable
internal fun DiferencaDatas() {
    var inicio by rememberTextoSalvo("calc.datas.inicio")
    var fim by rememberTextoSalvo("calc.datas.fim")
    var aniversario by rememberAjusteBool("calc.datas.aniversario", false)
    val hoje = LocalDate.now()
    val a = Datas.ler(inicio)
    val b = if (fim.isBlank()) hoje else Datas.ler(fim)
    FtColuna {
        OdGrupoConfig(null) {
            io.github.andrexagris.ferramentas.ui.ferramentas.FtLinhaMarcar("É um aniversário?", aniversario, { aniversario = it }, "Mostra a idade e o próximo aniversário a partir da data inicial.")
        }
        FtCampoData(inicio, { inicio = it }, if (aniversario) "Data de nascimento" else "Data inicial")
        FtCampoData(fim, { fim = it }, "Data final (vazio = hoje)")
        if (fim.isNotBlank()) OdBotao("Usar hoje como data final", { fim = "" }, tipo = io.github.andrexagris.opendesign.OdTipoBotao.Terciario)
        if (a == null || b == null) { FtNota("Digite a data inicial. Sem data final, a conta vai até hoje."); return@FtColuna }
        val d = Datas.diferenca(a, b)
        FtPainel(titulo = when { aniversario && a <= b -> "Idade"; a <= b -> "Tempo entre as datas"; else -> "Tempo entre as datas (a inicial é depois da final)" }) {
            OdLeitura(Datas.texto(d.periodo), tamanho = OdTamanhoLeitura.Padrao)
        }
        FtInfos(null, listOf(
            "Em meses" to Datas.plural(d.meses, "mês", "meses") + if (d.periodo.days > 0) " e " + Datas.plural(d.periodo.days, "dia", "dias") else "",
            "Em semanas" to Datas.plural(d.semanas, "semana", "semanas") + if (d.dias % 7 > 0) " e " + Datas.plural(d.dias % 7, "dia", "dias") else "",
            "Em dias" to Datas.plural(d.dias, "dia", "dias"),
            "Em horas (aprox.)" to Datas.plural(d.dias * 24, "hora", "horas"),
            "Dia da semana da inicial" to Datas.diaDaSemana(a),
            "Dia da semana da final" to Datas.diaDaSemana(b),
        ))
        if (aniversario && a <= b) {
            val prox = Datas.proximoAniversario(a, b)
            val falta = ChronoUnit.DAYS.between(b, prox)
            FtInfos("Próximo aniversário", listOf(
                "Data" to "${Datas.escrever(prox)} (${Datas.diaDaSemana(prox)})",
                "Faltam" to if (falta == 0L) "É no dia!" else Datas.plural(falta, "dia", "dias"),
                "Vai fazer" to Datas.plural(prox.year - a.year, "ano", "anos"),
            ))
        }
    }
}

@Composable
internal fun ContagemRegressiva() {
    var alvo by rememberTextoSalvo("calc.contagem.data")
    var hora by rememberTextoSalvo("calc.contagem.hora", "00:00")
    var nome by rememberTextoSalvo("calc.contagem.nome")
    val data = Datas.ler(alvo)
    val horario = runCatching { LocalTime.parse(hora.trim().padStart(5, '0')) }.getOrNull()
    val agora by produceState(LocalDateTime.now()) { while (true) { value = LocalDateTime.now(); delay(1000) } }
    FtColuna {
        FtCampo(nome, { nome = it }, "Evento (opcional)")
        FtCampoData(alvo, { alvo = it }, "Data")
        FtCampo(hora, { hora = it }, "Hora (hh:mm)", erro = if (horario == null) "Use horas e minutos, como 18:30." else null)
        if (data == null || horario == null) { FtNota("Escolha a data do evento."); return@FtColuna }
        val destino = LocalDateTime.of(data, horario)
        val passou = destino.isBefore(agora)
        val (ini, fimT) = if (passou) destino to agora else agora to destino
        val segundos = ChronoUnit.SECONDS.between(ini, fimT)
        val d = segundos / 86400; val h = segundos % 86400 / 3600; val m = segundos % 3600 / 60; val s = segundos % 60
        FtPainel(titulo = (nome.ifBlank { "Evento" }) + if (passou) ": já passou há" else ": faltam") {
            OdLeitura(Datas.plural(d, "dia", "dias"), tamanho = OdTamanhoLeitura.Destaque)
            OdLeitura("%02d:%02d:%02d".format(h, m, s), unidade = "horas, minutos e segundos")
        }
        FtInfos(null, listOf(
            "Dia" to "${Datas.escrever(data)} (${Datas.diaDaSemana(data)})",
            "Em anos, meses e dias" to Datas.texto(Datas.diferenca(agora.toLocalDate(), data).periodo),
            "Em semanas" to Datas.plural(d / 7, "semana", "semanas"),
            "Dias úteis até lá" to if (passou) null else Datas.diasUteisEntre(agora.toLocalDate(), data, true).toString(),
        ))
        FtNota("A contagem fica salva: ao abrir de novo, ela continua de onde está.")
    }
}

@Composable
internal fun SomarDias() {
    var inicio by rememberTextoSalvo("calc.somar.data")
    var quantidade by rememberSaveable { mutableStateOf("30") }
    var unidade by rememberSaveable { mutableStateOf("dias") }
    var subtrair by rememberSaveable { mutableStateOf(false) }
    var feriados by rememberAjusteBool("calc.somar.feriados", true)
    val base = if (inicio.isBlank()) LocalDate.now() else Datas.ler(inicio)
    val n = quantidade.numero()?.toInt()
    FtColuna {
        FtCampoData(inicio, { inicio = it }, "Data de partida (vazio = hoje)")
        OdSegmentado(listOf(false to "Somar", true to "Subtrair"), subtrair, { subtrair = it })
        FtCampo(quantidade, { quantidade = it }, "Quantidade", numerico = true)
        OdSegmentado(listOf("dias" to "Dias", "uteis" to "Úteis", "semanas" to "Semanas", "meses" to "Meses"), unidade, { unidade = it })
        if (unidade == "uteis") OdGrupoConfig(null) {
            OdLinhaInterruptor("Pular feriados nacionais", feriados, { feriados = it }, "Fins de semana sempre ficam de fora.")
        }
        if (base == null || n == null) { FtNota("Digite a quantidade."); return@FtColuna }
        val k = if (subtrair) -n else n
        val r = when (unidade) {
            "uteis" -> Datas.somarUteis(base, k, feriados)
            "semanas" -> base.plusWeeks(k.toLong())
            "meses" -> base.plusMonths(k.toLong())
            else -> base.plusDays(k.toLong())
        }
        FtResultado("Resultado", Datas.escrever(r), detalhe = Datas.diaDaSemana(r).replaceFirstChar { it.uppercase() } +
            (Datas.feriados(r.year)[r]?.let { " · feriado: $it" } ?: ""))
        FtInfos(null, listOf("Diferença em dias corridos" to Datas.plural(ChronoUnit.DAYS.between(base, r), "dia", "dias")))
        if (unidade == "uteis") FtNota("Dias úteis: de segunda a sexta${if (feriados) ", sem os feriados nacionais (feriados estaduais e municipais não entram)" else ""}. A data de partida não conta.")
    }
}
