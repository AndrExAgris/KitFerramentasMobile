package io.github.andrexagris.ferramentas.ui.ferramentas.calculadoras

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalContext
import io.github.andrexagris.ferramentas.dados.Ajustes
import io.github.andrexagris.ferramentas.dados.rememberAjusteTexto
import io.github.andrexagris.ferramentas.dados.rememberTextoSalvo
import io.github.andrexagris.ferramentas.logica.Financas
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtGraficoBarras
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.FtResultado
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.ferramentas.ui.ferramentas.numero
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

// ------------------------------------------------------------------ Juros

@Composable
internal fun Juros() {
    var compostos by rememberSaveable { mutableStateOf(true) }
    var capital by rememberTextoSalvo("calc.juros.capital", "1000")
    var taxa by rememberTextoSalvo("calc.juros.taxa", "1")
    var taxaAnual by rememberSaveable { mutableStateOf(false) }
    var investimentos by remember { mutableStateOf(false) }
    var origemTaxa by rememberSaveable { mutableStateOf<String?>(null) }
    val toasts = LocalToasts.current
    var prazo by rememberTextoSalvo("calc.juros.prazo", "12")
    var prazoAnos by rememberSaveable { mutableStateOf(false) }
    var aporte by rememberTextoSalvo("calc.juros.aporte", "0")
    val c = capital.numero() ?: 0.0
    val t = taxa.numero()?.div(100)
    val p = prazo.numero()?.let { if (prazoAnos) it * 12 else it }?.toInt()
    val a = aporte.numero() ?: 0.0
    FtColuna {
        OdSegmentado(listOf(false to "Juros simples", true to "Juros compostos"), compostos, { compostos = it })
        OdBotao("Investimentos populares", { investimentos = true }, Modifier.fillMaxWidth(), icone = FtIcones.ChartLine)
        FtCampo(capital, { capital = it }, "Valor inicial", numerico = true, sufixo = "R$")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
            FtCampo(taxa, { taxa = it; origemTaxa = null }, "Taxa de juros", Modifier.weight(1f), numerico = true, sufixo = "%")
            OdSegmentado(listOf(false to "ao mês", true to "ao ano"), taxaAnual, { taxaAnual = it; origemTaxa = null }, Modifier.weight(1f))
        }
        origemTaxa?.let { Text("Taxa de: $it", style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
            FtCampo(prazo, { prazo = it }, "Prazo", Modifier.weight(1f), numerico = true)
            OdSegmentado(listOf(false to "meses", true to "anos"), prazoAnos, { prazoAnos = it }, Modifier.weight(1f))
        }
        FtCampo(aporte, { aporte = it }, "Depósito todo mês (opcional)", numerico = true, sufixo = "R$")
        if (t == null || p == null || p <= 0 || p > 1200) { FtNota("Preencha a taxa e um prazo de até 100 anos."); return@FtColuna }
        val mensal = if (taxaAnual) (if (compostos) Financas.mensalDeAnual(t) else t / 12) else t
        val r = if (compostos) Financas.compostos(c, mensal, p, a).last() else Financas.simples(c, mensal, p, a)
        FtResultado("Valor final", reais(r.montante))
        FtInfos(null, listOf(
            "Total investido" to reais(r.investido),
            "Total em juros" to reais(r.juros),
            "Taxa ao mês" to numBr(mensal * 100, 4) + "%",
            "Taxa ao ano" to numBr((if (compostos) Financas.anualDeMensal(mensal) else mensal * 12) * 100, 4) + "%",
        ))
        if (compostos && p >= 2) {
            val evolucao = Financas.compostos(c, mensal, p, a)
            val passo = if (p <= 24) 1 else if (p <= 120) 12 else 60
            val pontos = (passo..p step passo).map { m -> (if (passo == 1) "$m" else "${m / 12}a") to evolucao[m].montante }
            FtGraficoBarras(pontos, if (passo == 1) "Mês" else "Ano", "Saldo (R$)", formatar = { numBr(it, 0) })
        }
        FtNota(
            if (compostos) "Juros compostos: os juros de cada mês entram na conta do mês seguinte (juros sobre juros). Os depósitos são feitos no fim de cada mês."
            else "Juros simples: os juros são sempre sobre o valor inicial. Taxa anual vira mensal dividindo por 12.",
        )
    }
    if (investimentos) io.github.andrexagris.opendesign.OdFolhaInferior({ investimentos = false }, titulo = "Investimentos populares") {
        PainelInvestimentos(p ?: 12) { pct, anual, nome ->
            taxa = numBr(pct, 4).replace(".", ""); taxaAnual = anual; compostos = true; origemTaxa = nome
            investimentos = false
            toasts.mostrar("Taxa enviada para a conta.")
        }
    }
}

// ------------------------------------------------------------------ Investimentos populares

/** Índices do Banco Central guardados: CDI, Selic e IPCA em 12 meses (% ao ano), poupança (% ao mês) e datas. */
private data class Indices(val cdi: Double?, val selic: Double?, val poupanca: Double?, val data: String?, val baixadoEm: String?, val ipca: Double? = null) {
    fun salvar() = listOf(cdi ?: "", selic ?: "", poupanca ?: "", data ?: "", baixadoEm ?: "", ipca ?: "").joinToString(";")

    companion object {
        fun ler(s: String): Indices {
            val p = s.split(';')
            return Indices(p.getOrNull(0)?.toDoubleOrNull(), p.getOrNull(1)?.toDoubleOrNull(), p.getOrNull(2)?.toDoubleOrNull(), p.getOrNull(3)?.ifBlank { null }, p.getOrNull(4)?.ifBlank { null }, p.getOrNull(5)?.toDoubleOrNull())
        }
    }
}

/** Última leitura de uma série do SGS do Banco Central (valor, data). */
private fun ultimoSgs(serie: Int): Pair<Double, String> {
    val con = URL("https://api.bcb.gov.br/dados/serie/bcdata.sgs.$serie/dados/ultimos/1?formato=json").openConnection() as HttpURLConnection
    con.connectTimeout = 10_000; con.readTimeout = 10_000
    con.setRequestProperty("Accept", "application/json")
    con.setRequestProperty("User-Agent", "Ferramentas (app Android de codigo aberto)")
    try {
        if (con.responseCode != 200) error("HTTP ${con.responseCode}")
        val o = JSONArray(con.inputStream.bufferedReader().readText()).getJSONObject(0)
        return o.getString("valor").replace(',', '.').toDouble() to o.getString("data")
    } finally {
        con.disconnect()
    }
}

/**
 * Investimentos comuns com taxas fáceis de obter (Banco Central). Mostra bruto e líquido num prazo de resgate
 * e manda a taxa escolhida para a calculadora de juros. Só usa a internet ao tocar em Atualizar.
 */
@Composable
private fun PainelInvestimentos(prazoMeses: Int, aoUsar: (taxaPct: Double, anual: Boolean, nome: String) -> Unit) {
    val ctx = LocalContext.current
    val toasts = LocalToasts.current
    val escopo = rememberCoroutineScope()
    val salvo by rememberAjusteTexto("calc.rendimento.indices", "")
    val ind = Indices.ler(salvo)
    var baixando by remember { mutableStateOf(false) }
    var diasTexto by rememberSaveable { mutableStateOf(((prazoMeses * 30.4375).toInt()).toString()) }
    var pctCdb by rememberTextoSalvo("calc.rendimento.percentual", "100")
    var pctLci by rememberTextoSalvo("calc.rendimento.lci", "90")
    var realIpca by rememberTextoSalvo("calc.rendimento.ipca-real")
    fun atualizar() {
        baixando = true
        escopo.launch {
            val r = withContext(Dispatchers.IO) {
                runCatching {
                    val cdi = ultimoSgs(4389)
                    val selic = ultimoSgs(432)
                    val poup = ultimoSgs(195)
                    val ipca = runCatching { ultimoSgs(13522).first }.getOrNull()
                    Indices(cdi.first, selic.first, poup.first, cdi.second, io.github.andrexagris.ferramentas.logica.Datas.escrever(java.time.LocalDate.now()), ipca)
                }
            }
            baixando = false
            r.onSuccess { Ajustes.definirTexto(ctx, "calc.rendimento.indices", it.salvar()); toasts.mostrar("Índices atualizados.") }
                .onFailure { toasts.mostrar("Não deu para baixar os índices. Confira a internet e tente de novo.") }
        }
    }
    val dias = diasTexto.numero()?.toInt()?.takeIf { it in 1..36500 }
    androidx.compose.foundation.layout.Column(
        Modifier.androidxRolagem().padding(bottom = OdEspacos.e6),
        verticalArrangement = Arrangement.spacedBy(OdEspacos.e3),
    ) {
        Text(
            if (ind.cdi == null) "Índices ainda não baixados. Toque em Atualizar (usa a internet só agora)."
            else "CDI ${numBr(ind.cdi, 2)}% a.a. · Selic ${ind.selic?.let { numBr(it, 2) } ?: "—"}% a.a. · Poupança ${ind.poupanca?.let { numBr(it, 4) } ?: "—"}% a.m. · IPCA 12 meses ${ind.ipca?.let { numBr(it, 2) } ?: "—"}%\nReferência de ${ind.data ?: "—"}, baixados em ${ind.baixadoEm ?: "—"}.",
            style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2,
        )
        OdBotao(if (baixando) "Atualizando…" else "Atualizar", { atualizar() }, Modifier.fillMaxWidth(), icone = FtIcones.Refresh, carregando = baixando, habilitado = !baixando)
        FtCampo(diasTexto, { diasTexto = it }, "Resgate depois de", numerico = true, sufixo = "dias")
        if (dias == null) { FtNota("Digite em quantos dias você resgataria."); return@Column }
        val poupAnual = ind.poupanca?.let { Financas.anualDeMensal(it / 100) }
        val cdi = ind.cdi?.div(100)
        CartaoInvestimento("Poupança", "Sem imposto; rende só por mês completo.", poupAnual?.let { if (dias < 30) 0.0 else it }, false, dias, aoUsar = { _, nome -> aoUsar(ind.poupanca!!, false, nome) })
        CartaoInvestimento("CDB a ${pctCdb.ifBlank { "100" }}% do CDI", "Imposto de renda regressivo; IOF se resgatar antes de 30 dias. Inclui RDB e conta remunerada.", cdi?.let { it * ((pctCdb.numero() ?: 100.0) / 100) }, true, dias, aoUsar = { anual, nome -> aoUsar(anual * 100, true, nome) }) {
            FtCampo(pctCdb, { pctCdb = it }, "Porcentagem do CDI", numerico = true, sufixo = "%")
        }
        CartaoInvestimento("LCI e LCA a ${pctLci.ifBlank { "90" }}% do CDI", "Isentas de imposto de renda para pessoa física (carência mínima costuma ser de 90 dias).", cdi?.let { it * ((pctLci.numero() ?: 90.0) / 100) }, false, dias, aoUsar = { anual, nome -> aoUsar(anual * 100, true, nome) }) {
            FtCampo(pctLci, { pctLci = it }, "Porcentagem do CDI", numerico = true, sufixo = "%")
        }
        CartaoInvestimento("Tesouro Selic", "Acompanha a Selic. Imposto regressivo; custódia da B3 de 0,20% ao ano acima de R$ 10 mil (não entra na conta).", ind.selic?.div(100), true, dias, aoUsar = { anual, nome -> aoUsar(anual * 100, true, nome) })
        val real = realIpca.numero()?.div(100)
        CartaoInvestimento(
            "Tesouro IPCA+", "Inflação (IPCA dos últimos 12 meses como estimativa) mais uma taxa fixa. Veja a taxa do dia no site do Tesouro Direto.",
            if (ind.ipca != null && real != null) (1 + ind.ipca / 100) * (1 + real) - 1 else null, true, dias, aoUsar = { anual, nome -> aoUsar(anual * 100, true, nome) },
        ) { FtCampo(realIpca, { realIpca = it }, "Taxa fixa acima da inflação", numerico = true, sufixo = "% a.a.") }
        FtNota("Líquido = o que sobra depois do IOF (resgates antes de 30 dias) e do imposto de renda (22,5% até 180 dias, 20% até 360, 17,5% até 720 e 15% acima). As taxas futuras mudam; a conta usa as de hoje como se ficassem iguais.")
    }
}

@Composable
private fun Modifier.androidxRolagem(): Modifier = this.then(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()))

/** Um investimento: taxa bruta, líquida no prazo e botões que mandam a taxa para a calculadora. */
@Composable
private fun CartaoInvestimento(
    nome: String, descricao: String, anualBruta: Double?, comImposto: Boolean, dias: Int,
    aoUsar: (anual: Double, nome: String) -> Unit,
    campos: @Composable () -> Unit = {},
) {
    FtPainel(titulo = nome) {
        Text(descricao, style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
        campos()
        if (anualBruta == null) { Text("Sem taxa: toque em Atualizar${if (nome.startsWith("Tesouro IPCA")) " e digite a taxa fixa" else ""}.", style = OdTema.tipografia.ui, color = OdTema.cores.texto2); return@FtPainel }
        val r = Financas.resgate(anualBruta, dias, comImposto)
        val liquidaAnual = Financas.anualLiquida(anualBruta, dias, comImposto)
        FtInfos(null, listOfNotNull(
            "Bruta" to "${numBr(anualBruta * 100, 2)}% ao ano (${numBr(Financas.mensalDeAnual(anualBruta) * 100, 3)}% ao mês)",
            if (comImposto) "Líquida em $dias dias" to "${numBr(liquidaAnual * 100, 2)}% ao ano" else null,
            "R$ 1.000 em $dias dias" to reais(1000 * (1 + r.liquido)) + if (comImposto) " (IR ${reais(1000 * r.ir)}" + (if (r.iof > 0) ", IOF ${reais(1000 * r.iof)}" else "") + ")" else "",
        ))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
            if (comImposto) {
                OdBotao("Usar a bruta", { aoUsar(anualBruta, "$nome, bruta") }, Modifier.weight(1f))
                OdBotao("Usar a líquida", { aoUsar(liquidaAnual, "$nome, líquida em $dias dias") }, Modifier.weight(1f), tipo = OdTipoBotao.Primario)
            } else OdBotao("Usar na conta", { aoUsar(anualBruta, nome) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
        }
    }
}

// ------------------------------------------------------------------ Contas do dia a dia

@Composable
internal fun DiaADia() {
    var aba by rememberSaveable { mutableStateOf(0) }
    FtColuna {
        OdSegmentado(listOf(0 to "Desconto", 2 to "Combustível"), aba, { aba = it })
        OdSegmentado(listOf(3 to "Por unidade", 4 to "Parcelado"), aba, { aba = it })
        when (aba) {
            0 -> {
                var preco by rememberSaveable { mutableStateOf("") }; var pct by rememberSaveable { mutableStateOf("") }; var pago by rememberSaveable { mutableStateOf("") }
                FtCampo(preco, { preco = it }, "Preço", numerico = true, sufixo = "R$")
                FtCampo(pct, { pct = it }, "Desconto", numerico = true, sufixo = "%")
                val p = preco.numero(); val d = pct.numero()
                if (p != null && d != null) FtResultado("Preço com desconto", reais(p * (1 - d / 100)), detalhe = "Economia de ${reais(p * d / 100)}")
                FtCampo(pago, { pago = it }, "Ou: quanto pagou de verdade", numerico = true, sufixo = "R$")
                val q = pago.numero()
                if (p != null && q != null && p > 0) FtResultado("Desconto que você teve", numBr((1 - q / p) * 100, 2) + "%")
            }
            2 -> {
                var alcool by rememberSaveable { mutableStateOf("") }; var gasolina by rememberSaveable { mutableStateOf("") }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                    FtCampo(alcool, { alcool = it }, "Etanol", Modifier.weight(1f), numerico = true, sufixo = "R$/L")
                    FtCampo(gasolina, { gasolina = it }, "Gasolina", Modifier.weight(1f), numerico = true, sufixo = "R$/L")
                }
                val a = alcool.numero(); val g = gasolina.numero()
                if (a != null && g != null && g > 0) {
                    val razao = a / g
                    FtResultado(if (Financas.alcoolCompensa(a, g)) "Abasteça com etanol" else "Abasteça com gasolina", "Etanol custa ${numBr(razao * 100, 1)}% da gasolina")
                }
                FtNota("Regra dos 70%: o etanol rende cerca de 70% da gasolina. Se custar até 70% do preço dela, compensa. O consumo real depende do carro.")
            }
            3 -> {
                var p1 by rememberSaveable { mutableStateOf("") }; var q1 by rememberSaveable { mutableStateOf("") }
                var p2 by rememberSaveable { mutableStateOf("") }; var q2 by rememberSaveable { mutableStateOf("") }
                Text("Produto A", style = OdTema.tipografia.uiMedio, color = OdTema.cores.texto)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                    FtCampo(p1, { p1 = it }, "Preço", Modifier.weight(1f), numerico = true, sufixo = "R$")
                    FtCampo(q1, { q1 = it }, "Quantidade (g, mL, un.)", Modifier.weight(1f), numerico = true)
                }
                Text("Produto B", style = OdTema.tipografia.uiMedio, color = OdTema.cores.texto)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                    FtCampo(p2, { p2 = it }, "Preço", Modifier.weight(1f), numerico = true, sufixo = "R$")
                    FtCampo(q2, { q2 = it }, "Quantidade (g, mL, un.)", Modifier.weight(1f), numerico = true)
                }
                val a = p1.numero()?.let { p -> q1.numero()?.takeIf { it > 0 }?.let { p / it } }
                val b = p2.numero()?.let { p -> q2.numero()?.takeIf { it > 0 }?.let { p / it } }
                if (a != null) FtInfos(null, listOf("A: preço por 1.000" to reais(a * 1000), "B: preço por 1.000" to b?.let { reais(it * 1000) }))
                if (a != null && b != null) {
                    val melhor = if (a < b) "A" else if (b < a) "B" else null
                    FtResultado(if (melhor == null) "Mesmo preço" else "Produto $melhor sai mais barato",
                        if (melhor == null) "—" else numBr((kotlin.math.abs(a - b) / maxOf(a, b)) * 100, 1) + "% mais barato por unidade")
                }
                FtNota("Use a mesma unidade nos dois (gramas com gramas, mL com mL). \"Por 1.000\" = por kg ou por litro.")
            }
            else -> {
                var vista by rememberSaveable { mutableStateOf("") }; var parcela by rememberSaveable { mutableStateOf("") }; var n by rememberSaveable { mutableStateOf("10") }
                var rende by rememberSaveable { mutableStateOf("0,8") }
                FtCampo(vista, { vista = it }, "Preço à vista", numerico = true, sufixo = "R$")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                    FtCampo(n, { n = it }, "Parcelas", Modifier.weight(1f), numerico = true)
                    FtCampo(parcela, { parcela = it }, "Valor da parcela", Modifier.weight(1f), numerico = true, sufixo = "R$")
                }
                FtCampo(rende, { rende = it }, "Quanto seu dinheiro rende guardado", numerico = true, sufixo = "% ao mês")
                val v = vista.numero(); val p = parcela.numero(); val k = n.numero()?.toInt(); val r = rende.numero()?.div(100)
                if (v != null && p != null && k != null && k > 0 && r != null) {
                    val total = p * k
                    val presente = Financas.valorPresenteParcelas(p, k, r)
                    val juros = Financas.jurosEmbutidos(v, p, k)
                    FtInfos(null, listOf(
                        "Total parcelado" to reais(total),
                        "Juros embutidos" to (juros?.let { numBr(it * 100, 2) + "% ao mês" } ?: "nenhum"),
                        "Parcelas valem hoje" to reais(presente),
                    ))
                    FtResultado(if (presente < v) "Parcelado compensa" else "À vista compensa",
                        if (presente < v) "Guardando o dinheiro e pagando as parcelas, sobra ${reais(v - presente)}" else "Pagar à vista economiza ${reais(presente - v)} em valor de hoje")
                }
                FtNota("Compara o preço à vista com as parcelas trazidas para o valor de hoje, descontando o que o dinheiro renderia guardado (a primeira parcela em um mês).")
            }
        }
    }
}

