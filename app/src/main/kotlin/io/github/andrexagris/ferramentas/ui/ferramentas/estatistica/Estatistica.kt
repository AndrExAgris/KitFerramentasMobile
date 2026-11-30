package io.github.andrexagris.ferramentas.ui.ferramentas.estatistica

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.andrexagris.ferramentas.base.Binomial
import io.github.andrexagris.ferramentas.base.Distribuicao
import io.github.andrexagris.ferramentas.base.ErroExpressao
import io.github.andrexagris.ferramentas.base.ExpressaoDados
import io.github.andrexagris.ferramentas.base.Hipergeometrica
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.base.porcentagem
import io.github.andrexagris.ferramentas.dados.rememberAjusteTexto
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtGraficoBarras
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.TelaDeFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.com
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.opendesign.OdFolhaInferior
import io.github.andrexagris.ferramentas.ui.FtIcones
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdLeitura
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTamanhoLeitura
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun telasEstatistica(): Map<String, TelaDeFerramenta> = mapOf(
    "estatistica.dados" com { Dados() },
    "estatistica.moedas" com { Moedas() },
    "estatistica.cartas" com { CompraCartas() },
    "estatistica.proxima-carta" com { ProximaCarta() },
)

/** Como a distribuição é mostrada, como no AnyDice: exatamente, pelo menos ou no máximo cada valor. */
private enum class Modo(val rotulo: String) { Exato("Exatamente"), PeloMenos("Pelo menos"), NoMaximo("No máximo") }

private fun Distribuicao.segundo(modo: Modo, v: Int): Double = when (modo) {
    Modo.Exato -> p(v)
    Modo.PeloMenos -> peloMenos(v)
    Modo.NoMaximo -> noMaximo(v)
}

@Composable
private fun TextoValor(texto: String) {
    Text(texto, style = OdTema.tipografia.ui.copy(fontFeatureSettings = "tnum"), color = OdTema.cores.texto)
}

/** Tabela "valor → probabilidade" (exatamente, pelo menos e no máximo), para ler os números do gráfico. */
@Composable
private fun TabelaDistribuicao(titulo: String, d: Distribuicao, rotulo: (Int) -> String, limite: Int = 200) {
    OdGrupoConfig(titulo) {
        d.valores.filter { it.second > 0.0 }.take(limite).forEach { (v, p) ->
            OdLinhaConfig(rotulo(v), descricao = "Pelo menos: ${porcentagem(d.peloMenos(v))} · No máximo: ${porcentagem(d.noMaximo(v))}") { TextoValor(porcentagem(p)) }
        }
    }
}

@Composable
private fun Dados() {
    var expressao by rememberAjusteTexto("estatistica.dados.expressao", "2d6")
    var modoTexto by rememberAjusteTexto("estatistica.dados.modo", Modo.Exato.name)
    val modo = Modo.entries.firstOrNull { it.name == modoTexto } ?: Modo.Exato
    var alvo by rememberAjusteTexto("estatistica.dados.alvo", "")
    var ajuda by rememberSaveable { mutableStateOf(false) }
    val resultado by produceState<Result<Distribuicao>?>(null, expressao) {
        value = withContext(Dispatchers.Default) { runCatching { ExpressaoDados.calcular(expressao) } }
    }
    val d = resultado?.getOrNull()
    val erro = (resultado?.exceptionOrNull() as? ErroExpressao)?.message ?: resultado?.exceptionOrNull()?.let { "Não deu para calcular esta expressão." }
    FtColuna {
        FtCampo(expressao, { expressao = it }, "Expressão de dados", erro = erro, acaoFinal = {
            OdBotaoIcone(FtIcones.Help, "Como escrever as expressões", { ajuda = true })
        })
        if (d != null) {
            OdSegmentado(Modo.entries.map { it to it.rotulo }, modo, { modoTexto = it.name })
            FtPainel {
                FtGraficoBarras(
                    d.valores.map { (v, _) -> v.toString() to d.segundo(modo, v) * 100 },
                    eixoX = "Resultado da soma", eixoY = "Probabilidade: ${modo.rotulo.lowercase()} (%)",
                    formatar = { "${num(it, 2)}%" },
                    destaque = { i -> alvo.toIntOrNull()?.let { a -> val v = d.minimo + i; when (modo) { Modo.Exato -> v == a; Modo.PeloMenos -> v >= a; Modo.NoMaximo -> v <= a } } ?: false },
                )
            }
            FtInfos(null, listOf(
                "Média" to num(d.media, 2),
                "Desvio padrão" to num(d.desvio, 2),
                "Menor e maior resultado" to "${d.minimo} a ${d.maximo}",
                "Mais provável" to "${d.moda} (${porcentagem(d.p(d.moda))})",
            ))
            FtCampo(alvo, { alvo = it.filter { c -> c.isDigit() || c == '-' } }, "Chance de tirar um valor (opcional)", numerico = true)
            alvo.toIntOrNull()?.let { a ->
                FtInfos("Tirar $a", listOf("Exatamente $a" to porcentagem(d.p(a)), "$a ou mais" to porcentagem(d.peloMenos(a)), "$a ou menos" to porcentagem(d.noMaximo(a))))
            }
            TabelaDistribuicao("Cada resultado", d, { it.toString() })
        }
    }
    if (ajuda) OdFolhaInferior(aoFechar = { ajuda = false }, titulo = "Como escrever as expressões") {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(OdEspacos.e4)) {
            FtInfos("Dados", listOf(
                "2d6" to "Dois dados de 6 lados, somados",
                "d20" to "Um dado de 20 lados (o 1 é opcional)",
                "d%" to "Um dado de 100 lados",
            ))
            FtInfos("Somar e subtrair", listOf(
                "1d20+3" to "Um d20 mais 3",
                "3d6+1d4" to "Três d6 mais um d4",
                "2d8-1" to "Dois d8 menos 1",
            ))
            FtInfos("Manter os maiores ou menores", listOf(
                "4d6kh3" to "Rola 4d6 e soma os 3 maiores",
                "2d20kh1" to "Vantagem: o maior de dois d20",
                "2d20kl1" to "Desvantagem: o menor de dois d20",
            ))
            FtNota("kh = manter os maiores (k sozinho também vale); kl = manter os menores. Espaços e maiúsculas não importam. Limites: até 100 dados no total; com kh ou kl, até 20 dados de até 100 lados.")
        }
    }
}

@Composable
private fun Moedas() {
    var lancamentos by rememberAjusteTexto("estatistica.moedas.n", "10")
    var caras by rememberAjusteTexto("estatistica.moedas.k", "5")
    var chance by rememberAjusteTexto("estatistica.moedas.p", "50")
    val n = lancamentos.toIntOrNull()
    val p = chance.replace(',', '.').toDoubleOrNull()?.div(100)
    val erroN = when { n == null -> "Digite um número inteiro."; n < 1 -> "Lance pelo menos 1 vez."; n > Binomial.MAX_LANCAMENTOS -> "Use até ${Binomial.MAX_LANCAMENTOS} lançamentos."; else -> null }
    val erroP = if (p == null || p < 0 || p > 1) "Use um valor de 0 a 100." else null
    val d by produceState<Distribuicao?>(null, n, p) {
        value = if (erroN == null && erroP == null) withContext(Dispatchers.Default) { Binomial.distribuicao(n!!, p!!) } else null
    }
    val k = caras.toIntOrNull()
    FtColuna {
        FtBotoes {
            FtCampo(lancamentos, { lancamentos = it.filter(Char::isDigit) }, "Lançamentos", Modifier.weight(1f), numerico = true, erro = erroN)
            FtCampo(caras, { caras = it.filter(Char::isDigit) }, "Caras", Modifier.weight(1f), numerico = true)
        }
        val dist = d
        if (dist != null && n != null) {
            if (k != null && k in 0..n) FtPainel(titulo = "$k caras em $n lançamentos") {
                OdLeitura(porcentagem(dist.p(k)), unidade = "exatamente", tamanho = OdTamanhoLeitura.Destaque)
                OdLeitura(porcentagem(dist.peloMenos(k)), unidade = "$k ou mais")
                OdLeitura(porcentagem(dist.noMaximo(k)), unidade = "$k ou menos")
            }
            else if (k != null) FtNota("Em $n lançamentos dá para tirar de 0 a $n caras.")
            FtPainel {
                // Com muitos lançamentos, só a faixa onde a chance não é desprezível.
                val faixa = dist.valores.filter { it.second > 1e-6 }.ifEmpty { dist.valores }
                FtGraficoBarras(
                    faixa.map { (v, pr) -> v.toString() to pr * 100 }, eixoX = "Quantidade de caras", eixoY = "Probabilidade de cada quantidade (%)",
                    formatar = { "${num(it, 2)}%" }, destaque = { i -> faixa[i].first == k },
                )
            }
            FtInfos(null, listOf("Média de caras" to num(dist.media, 2), "Desvio padrão" to num(dist.desvio, 2), "Todas caras" to porcentagem(dist.p(n)), "Nenhuma cara" to porcentagem(dist.p(0))))
            if (n <= 60) TabelaDistribuicao("Cada quantidade de caras", dist, { if (it == 1) "1 cara" else "$it caras" })
        }
        FtCampo(chance, { chance = it }, "Chance de cara em cada lançamento", numerico = true, sufixo = "%", erro = erroP)
        FtNota("Uma moeda honesta tem 50% de chance de cara. Mude o valor para moedas viciadas ou para qualquer evento de sim ou não repetido (ex.: acertar um teste com 30% de chance, 5 vezes).")
    }
}

@Composable
private fun CompraCartas() {
    var baralho by rememberAjusteTexto("estatistica.cartas.total", "100")
    var interesse by rememberAjusteTexto("estatistica.cartas.interesse", "20")
    var compra by rememberAjusteTexto("estatistica.cartas.compra", "7")
    var minimo by rememberAjusteTexto("estatistica.cartas.minimo", "1")
    val total = baralho.toIntOrNull()
    val k = interesse.toIntOrNull()
    val n = compra.toIntOrNull()
    val erroTotal = when { total == null -> "Digite um número inteiro."; total < 1 -> "O baralho precisa ter cartas."; total > Hipergeometrica.MAX_BARALHO -> "Use até ${Hipergeometrica.MAX_BARALHO} cartas."; else -> null }
    val erroK = when { k == null -> "Digite um número inteiro."; total != null && k > total -> "Não pode passar do tamanho do baralho."; else -> null }
    val erroN = when { n == null -> "Digite um número inteiro."; total != null && n > total -> "Não dá para comprar mais que o baralho."; else -> null }
    val ok = erroTotal == null && erroK == null && erroN == null
    val d by produceState<Distribuicao?>(null, total, k, n, ok) {
        value = if (ok) withContext(Dispatchers.Default) { Hipergeometrica.distribuicao(total!!, k!!, n!!) } else null
    }
    val m = minimo.toIntOrNull()?.coerceAtLeast(0) ?: 1
    FtColuna {
        FtCampo(baralho, { baralho = it.filter(Char::isDigit) }, "Cartas no baralho", numerico = true, erro = erroTotal)
        FtCampo(interesse, { interesse = it.filter(Char::isDigit) }, "Cartas do tipo que interessa", numerico = true, erro = erroK)
        FtBotoes {
            FtCampo(compra, { compra = it.filter(Char::isDigit) }, "Cartas compradas", Modifier.weight(1f), numerico = true, erro = erroN)
            FtCampo(minimo, { minimo = it.filter(Char::isDigit) }, "Quero pelo menos", Modifier.weight(1f), numerico = true)
        }
        val dist = d
        if (dist != null && total != null && k != null && n != null) {
            FtPainel(titulo = "Pelo menos $m ${if (m == 1) "carta" else "cartas"} do tipo, comprando $n") {
                OdLeitura(porcentagem(dist.peloMenos(m)), tamanho = OdTamanhoLeitura.Destaque)
                OdLeitura(porcentagem(dist.p(0)), unidade = "de não vir nenhuma")
            }
            FtPainel {
                FtGraficoBarras(
                    dist.valores.map { (v, pr) -> v.toString() to pr * 100 }, eixoX = "Cartas do tipo entre as $n compradas", eixoY = "Probabilidade de vir exatamente (%)",
                    formatar = { "${num(it, 2)}%" }, destaque = { i -> i >= m },
                )
            }
            TabelaDistribuicao("Exatamente cada quantidade", dist, { if (it == 1) "1 carta" else "$it cartas" })
            // Comparar quantas comprar (ex.: 5 ou 7): a chance de "pelo menos" para cada tamanho de compra.
            val ate = minOf(total, maxOf(n + 5, 10), 40)
            val porCompra = (1..ate).map { c -> c to Hipergeometrica.distribuicao(total, k, c).peloMenos(m) }
            FtPainel {
                FtGraficoBarras(
                    porCompra.map { (c, pr) -> c.toString() to pr * 100 }, eixoX = "Cartas compradas", eixoY = "Chance de vir pelo menos $m (%)",
                    formatar = { "${num(it, 1)}%" }, destaque = { i -> porCompra[i].first == n },
                )
            }
            OdGrupoConfig("Pelo menos $m, conforme quantas compra") {
                porCompra.forEach { (c, pr) -> OdLinhaConfig(if (c == 1) "Comprando 1" else "Comprando $c") { TextoValor(porcentagem(pr)) } }
            }
            FtInfos(null, listOf("Média de cartas do tipo na mão" to num(dist.media, 2)))
        }
        FtNota("Exemplos: terrenos no Magic (24 terrenos em 60 cartas, comprando 7) ou cartas ruins no Munchkin. A conta considera compra sem devolver as cartas ao baralho.")
    }
}
