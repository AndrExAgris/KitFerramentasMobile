package io.github.andrexagris.ferramentas.ui.ferramentas.calculadoras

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.base.localeBr
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.dados.rememberAjusteBool
import io.github.andrexagris.ferramentas.dados.rememberAjusteTexto
import io.github.andrexagris.ferramentas.dados.rememberTextoSalvo
import io.github.andrexagris.ferramentas.logica.Calculadora
import io.github.andrexagris.ferramentas.logica.Contas
import io.github.andrexagris.ferramentas.logica.Textos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.FtResultado
import io.github.andrexagris.ferramentas.ui.ferramentas.FtTituloSecao
import io.github.andrexagris.ferramentas.ui.ferramentas.TelaDeFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.com
import io.github.andrexagris.ferramentas.ui.ferramentas.numero
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdFolhaInferior
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdLinhaInterruptor
import io.github.andrexagris.opendesign.OdLinhaOpcao
import io.github.andrexagris.opendesign.OdLinhaValor
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import java.math.BigInteger

fun telasCalculadoras(): Map<String, TelaDeFerramenta> = mapOf(
    "calc.calculadora" com { TelaCalculadora() },
    "calc.porcentagem" com { Porcentagem() },
    "calc.estatistica" com { EstatisticaLista() },
    "calc.formas" com { Formas() },
    "calc.diferenca-datas" com { DiferencaDatas() },
    "calc.contagem-regressiva" com { ContagemRegressiva() },
    "calc.somar-dias" com { SomarDias() },
    "calc.juros" com { Juros() },
    "calc.dividir" com { DividirDespesas() },
    "calc.dia-a-dia" com { DiaADia() },
    "calc.bases" com { Bases() },
    "calc.cozinha" com { Cozinha() },
    "calc.churrasco" com { TelaChurrasco() },
)

/** Número no formato brasileiro, com até [casas] casas e sem zeros sobrando ("1.234,5"). */
fun numBr(v: Double, casas: Int = 2): String {
    if (v.isNaN() || v.isInfinite()) return "—"
    val f = java.text.DecimalFormat("#,##0." + "#".repeat(casas.coerceAtLeast(1)), java.text.DecimalFormatSymbols(localeBr))
    return f.format(v).removeSuffix(",")
}

fun reais(v: Double): String = java.text.NumberFormat.getCurrencyInstance(localeBr).format(v).replace(' ', ' ')

// ------------------------------------------------------------------ Calculadora (a do Assistente de Tabuleiro)

private val TECLAS = listOf(
    listOf("C", "(", ")", "⌫"),
    listOf("√", "^", "%", "÷"),
    listOf("7", "8", "9", "×"),
    listOf("4", "5", "6", "−"),
    listOf("1", "2", "3", "+"),
    listOf("Ans", "0", ",", "⌊÷⌋"),
)

/**
 * Calculadora: a expressão aparece inteira enquanto se digita e o resultado embaixo. ⌊÷⌋ divide arredondando para
 * baixo. Histórico guardado (toque reaproveita o resultado) e "Ans" usa o último resultado.
 */
@Composable
private fun TelaCalculadora() {
    var expressao by rememberTextoSalvo("calc.calculadora.expressao")
    var ultimo by rememberTextoSalvo("calc.calculadora.ultimo")
    var historicoTexto by rememberTextoSalvo("calc.calculadora.historico")
    val historico = historicoTexto.split('\n').filter { it.isNotBlank() }
    val c = OdTema.cores
    val previa = remember(expressao) { if (expressao.isBlank()) null else runCatching { Calculadora.formatar(Calculadora.calcular(expressao)) }.getOrNull() }
    var erro by remember { mutableStateOf<String?>(null) }
    fun tecla(t: String) {
        erro = null
        expressao = when (t) {
            "C" -> ""
            "⌫" -> if (expressao.endsWith("⌊÷⌋")) expressao.dropLast(3) else expressao.dropLast(1)
            "Ans" -> expressao + ultimo
            else -> expressao + t
        }
    }
    fun igual() {
        try {
            val r = Calculadora.formatar(Calculadora.calcular(expressao))
            historicoTexto = (listOf("$expressao = $r") + historico).take(30).joinToString("\n")
            expressao = r; ultimo = r
        } catch (x: Calculadora.ErroConta) {
            erro = x.message
        }
    }
    Column(Modifier.fillMaxSize().padding(OdEspacos.e3), verticalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState(), reverseScrolling = true), verticalArrangement = Arrangement.Bottom) {
            if (historico.isEmpty()) Text("As contas feitas aparecem aqui. Toque numa para usar o resultado.", style = OdTema.tipografia.uiPequeno, color = c.texto2)
            historico.reversed().forEach { h ->
                Text(
                    h, style = OdTema.tipografia.ui, color = c.texto2, textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "Usar o resultado") {
                        expressao += h.substringAfterLast("= ")
                    }.padding(vertical = 4.dp),
                )
            }
        }
        Text(
            expressao.ifEmpty { "0" }, style = OdTema.tipografia.leituraDestaque, color = c.texto, textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Conta: ${expressao.ifEmpty { "vazia" }}" },
        )
        Text(
            erro ?: previa?.let { "= $it" } ?: " ", style = OdTema.tipografia.leitura, color = if (erro != null) c.erro.texto else c.texto2,
            textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth(),
        )
        TECLAS.forEach { linha ->
            Row(horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                linha.forEach { t -> Tecla(t, Modifier.weight(1f)) { tecla(t) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2), verticalAlignment = Alignment.CenterVertically) {
            OdBotao("Limpar histórico", { historicoTexto = "" }, tipo = OdTipoBotao.Terciario)
            Box(
                Modifier.weight(1f).height(56.dp).background(c.primaria.cor, RoundedCornerShape(OdRaios.controle))
                    .clickable(role = Role.Button, onClickLabel = "Calcular", onClick = { igual() }).semantics { contentDescription = "Igual" },
                contentAlignment = Alignment.Center,
            ) { Text("=", style = OdTema.tipografia.leituraDestaque, color = c.primaria.sobre) }
        }
    }
}

@Composable
private fun Tecla(t: String, modifier: Modifier, aoClicar: () -> Unit) {
    val c = OdTema.cores
    val operador = t in setOf("÷", "×", "−", "+", "^", "√", "%", "⌊÷⌋", "(", ")")
    val forma = RoundedCornerShape(OdRaios.controle)
    val descricao = when (t) { "⌫" -> "Apagar"; "⌊÷⌋" -> "Dividir arredondando para baixo"; "√" -> "Raiz"; "^" -> "Potência"; "Ans" -> "Último resultado"; "C" -> "Limpar"; else -> t }
    Box(
        modifier.height(52.dp).background(if (operador) c.superficieElevada else c.superficieSutil, forma).border(OdMedidas.bordaFina, c.borda, forma)
            .clickable(role = Role.Button, onClickLabel = descricao, onClick = aoClicar).semantics { contentDescription = descricao },
        contentAlignment = Alignment.Center,
    ) {
        Text(t, style = OdTema.tipografia.leitura.copy(fontWeight = FontWeight.SemiBold), color = if (operador) c.primaria.texto else c.texto)
    }
}

// ------------------------------------------------------------------ Porcentagem e regra de 3

@Composable
private fun DoisCampos(a: String, aoA: (String) -> Unit, rotuloA: String, b: String, aoB: (String) -> Unit, rotuloB: String, sufixoA: String? = null, sufixoB: String? = null) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
        FtCampo(a, aoA, rotuloA, Modifier.weight(1f), numerico = true, sufixo = sufixoA)
        FtCampo(b, aoB, rotuloB, Modifier.weight(1f), numerico = true, sufixo = sufixoB)
    }
}

@Composable
private fun Porcentagem() {
    var escolhido by rememberSaveable { mutableStateOf<String?>(null) }
    val calculo = CALCULOS_PORCENTAGEM.firstOrNull { it.id == escolhido }
    FtColuna {
        if (calculo == null) {
            Text("Que conta você quer fazer?", style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto)
            OdGrupoConfig(null) {
                CALCULOS_PORCENTAGEM.forEach { k -> io.github.andrexagris.opendesign.OdLinhaValor(k.titulo, null, { escolhido = k.id }, descricao = k.exemplo) }
            }
            return@FtColuna
        }
        // Escolhido: só os campos dessa conta, no alto da tela (o teclado abre embaixo deles).
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(calculo.titulo, style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto, modifier = Modifier.weight(1f))
            OdBotao("Trocar a conta", { escolhido = null }, tipo = io.github.andrexagris.opendesign.OdTipoBotao.Terciario)
        }
        ContaPorcentagem(calculo.id)
        FtNota("Exemplo: ${calculo.exemplo}")
    }
}

private class CalculoPorcentagem(val id: String, val titulo: String, val exemplo: String)

private val CALCULOS_PORCENTAGEM = listOf(
    CalculoPorcentagem("de", "Quanto é X% de um valor", "15% de R$ 200 são R$ 30."),
    CalculoPorcentagem("desconto", "Preço com desconto", "R$ 80 com 25% de desconto ficam R$ 60 (economia de R$ 20)."),
    CalculoPorcentagem("acrescimo", "Preço com acréscimo", "Conta de R$ 120 com 10% de serviço fica R$ 132."),
    CalculoPorcentagem("parte", "Que porcentagem uma parte é do total", "Acertei 18 de 25 questões: 72%."),
    CalculoPorcentagem("variacao", "Quanto um valor subiu ou desceu", "O preço foi de R$ 50 para R$ 60: subiu 20%."),
    CalculoPorcentagem("regra3", "Regra de 3 (direta)", "3 kg custam R$ 12; 5 kg custam R$ 20."),
    CalculoPorcentagem("regra3inversa", "Regra de 3 inversa", "4 pedreiros levam 6 dias; 8 pedreiros levam 3 dias."),
)

@Composable
private fun ContaPorcentagem(id: String) {
    var a by rememberSaveable(id) { mutableStateOf("") }
    var b by rememberSaveable(id) { mutableStateOf("") }
    var c by rememberSaveable(id) { mutableStateOf("") }
    val x = a.numero(); val y = b.numero(); val z = c.numero()
    when (id) {
        "de" -> {
            DoisCampos(a, { a = it }, "Porcentagem", b, { b = it }, "Valor", sufixoA = "%")
            if (x != null && y != null) FtResultado("${numBr(x)}% de ${numBr(y)}", numBr(x / 100 * y, 4))
        }
        "desconto" -> {
            DoisCampos(a, { a = it }, "Preço", b, { b = it }, "Desconto", sufixoB = "%")
            if (x != null && y != null) FtResultado("Preço com ${numBr(y)}% de desconto", numBr(x * (1 - y / 100), 2), detalhe = "Economia de ${numBr(x * y / 100, 2)}")
        }
        "acrescimo" -> {
            DoisCampos(a, { a = it }, "Valor", b, { b = it }, "Acréscimo", sufixoB = "%")
            if (x != null && y != null) FtResultado("Valor com ${numBr(y)}% a mais", numBr(x * (1 + y / 100), 2), detalhe = "Acréscimo de ${numBr(x * y / 100, 2)}")
        }
        "parte" -> {
            DoisCampos(a, { a = it }, "Parte", b, { b = it }, "Total")
            if (x != null && y != null && y != 0.0) FtResultado("${numBr(x)} de ${numBr(y)} é", numBr(x / y * 100, 2) + "%")
        }
        "variacao" -> {
            DoisCampos(a, { a = it }, "Valor antes", b, { b = it }, "Valor depois")
            if (x != null && y != null && x != 0.0) {
                val v = (y - x) / kotlin.math.abs(x) * 100
                FtResultado(if (v >= 0) "Subiu" else "Desceu", numBr(kotlin.math.abs(v), 2) + "%", detalhe = "Diferença: ${numBr(y - x, 4)}")
            }
        }
        else -> {
            val inversa = id == "regra3inversa"
            DoisCampos(a, { a = it }, if (inversa) "Quantidade 1 (ex.: 4 pedreiros)" else "Quantidade 1 (ex.: 3 kg)", b, { b = it }, if (inversa) "Resultado 1 (ex.: 6 dias)" else "Resultado 1 (ex.: R$ 12)")
            FtCampo(c, { c = it }, if (inversa) "Quantidade 2 (ex.: 8 pedreiros)" else "Quantidade 2 (ex.: 5 kg)", numerico = true)
            val r = when {
                x == null || y == null || z == null -> null
                inversa -> if (z == 0.0) null else x * y / z
                else -> if (x == 0.0) null else y * z / x
            }
            if (r != null) FtResultado("Resultado 2", numBr(r, 4), detalhe = if (inversa) "Quando um sobe, o outro desce: ${numBr(x!!)} × ${numBr(y!!)} ÷ ${numBr(z!!)}" else "Os dois sobem juntos: ${numBr(y!!)} × ${numBr(z!!)} ÷ ${numBr(x!!)}")
        }
    }
}

// ------------------------------------------------------------------ Média, mediana e moda

@Composable
private fun EstatisticaLista() {
    var texto by rememberTextoSalvo("calc.estatistica.lista")
    val numeros = Contas.lerNumeros(texto)
    val r = Contas.resumo(numeros)
    FtColuna {
        FtCampo(texto, { texto = it }, "Números (separados por espaço, ; ou linha)", linhas = 4)
        if (r == null) { FtNota("Exemplo: 7 8,5 9 10 6. A vírgula sem espaço é decimal; para separar, use espaço ou ponto e vírgula."); return@FtColuna }
        FtResultado("Média", numBr(r.media, 4))
        FtResultado("Mediana", numBr(r.mediana, 4))
        FtResultado("Moda", if (r.modas.isEmpty()) "Sem moda (nenhum número repete)" else r.modas.joinToString("; ") { numBr(it, 4) })
        FtInfos(null, listOf(
            "Quantidade" to r.n.toString(),
            "Soma" to numBr(r.soma, 4),
            "Menor e maior" to "${numBr(r.minimo, 4)} e ${numBr(r.maximo, 4)}",
            "Amplitude" to numBr(r.amplitude, 4),
            "Desvio-padrão (amostra)" to r.desvioAmostral?.let { numBr(it, 4) },
            "Desvio-padrão (população)" to numBr(r.desvioPopulacional, 4),
        ))
        FtNota("Em ordem: " + numeros.sorted().joinToString("; ") { numBr(it, 4) })
    }
}

// ------------------------------------------------------------------ Área e perímetro

@Composable
private fun Formas() {
    var nome by rememberAjusteTexto("calc.formas.forma", Contas.formas.first().nome)
    var escolhendo by remember { mutableStateOf(false) }
    val forma = Contas.formas.firstOrNull { it.nome == nome } ?: Contas.formas.first()
    val valores = remember(forma.nome) { mutableStateOf(mapOf<String, String>()) }
    FtColuna {
        OdGrupoConfig(null) { OdLinhaValor("Forma", forma.nome, { escolhendo = true }) }
        forma.campos.chunked(2).forEach { par ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                par.forEach { campo ->
                    FtCampo(valores.value[campo.id] ?: "", { valores.value = valores.value + (campo.id to it) }, campo.rotulo, Modifier.weight(1f), numerico = true)
                }
                if (par.size == 1) Box(Modifier.weight(1f))
            }
        }
        val numeros = forma.campos.associate { it.id to (valores.value[it.id]?.numero() ?: Double.NaN) }
        val completo = numeros.values.all { !it.isNaN() && it > 0 }
        val r = if (completo) forma.calcular(numeros) else null
        when {
            !completo -> FtNota("Preencha todas as medidas (na mesma unidade: cm, m...).")
            r == null -> FtNota("Essas medidas não formam a figura.")
            else -> {
                FtResultado("Área", numBr(r.first, 4) + " (unidade²)")
                FtResultado("Perímetro", numBr(r.second, 4))
            }
        }
        forma.nota?.let { FtNota(it) }
    }
    if (escolhendo) OdFolhaInferior({ escolhendo = false }, titulo = "Escolha a forma") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = OdEspacos.e4).padding(bottom = OdEspacos.e6)) {
            OdGrupoConfig(null) { Contas.formas.forEach { f -> OdLinhaOpcao(f.nome, f.nome == forma.nome, { nome = f.nome; escolhendo = false }) } }
        }
    }
}

// ------------------------------------------------------------------ Bases numéricas

@Composable
private fun Bases() {
    val bases = listOf(2 to "Binário", 8 to "Octal", 10 to "Decimal", 16 to "Hexadecimal")
    var origem by rememberSaveable { mutableStateOf(10) }
    var texto by rememberSaveable { mutableStateOf("") }
    val numero: BigInteger? = Textos.lerBase(texto, origem)
    FtColuna {
        bases.forEach { (b, nome) ->
            val valor = if (b == origem) texto else numero?.let { Textos.escreverBase(it, b, agrupar = false) } ?: ""
            FtCampo(valor, { texto = it; origem = b }, nome, erro = if (b == origem && texto.isNotBlank() && numero == null) "Não é um número em ${nome.lowercase()}." else null)
        }
        numero?.let { n ->
            FtInfos("Agrupado", bases.map { (b, nome) -> nome to Textos.escreverBase(n, b) } + listOf("Bits" to n.abs().bitLength().coerceAtLeast(1).toString()))
        }
        FtNota("Digite em qualquer campo: os outros são convertidos na hora. Aceita números grandes e negativos.")
    }
}

// ------------------------------------------------------------------ Medidas de cozinha

@Composable
private fun Cozinha() {
    var valor by rememberSaveable { mutableStateOf("1") }
    var de by rememberAjusteTexto("calc.cozinha.de", "xícara")
    var ingrediente by rememberAjusteTexto("calc.cozinha.ingrediente", Contas.densidades.first().first)
    var escolhendo by remember { mutableStateOf(false) }
    val origem = Contas.medidasCozinha.firstOrNull { it.nome == de } ?: Contas.medidasCozinha.first()
    val densidade = Contas.densidades.firstOrNull { it.first == ingrediente }?.second ?: 1.0
    val v = valor.numero()
    FtColuna {
        FtCampo(valor, { valor = it }, "Quantidade", numerico = true)
        OdGrupoConfig(null) {
            OdLinhaValor("Medida", origem.nome, { escolhendo = true })
        }
        if (v != null) {
            val ml = v * origem.ml
            OdGrupoConfig("Equivale a") {
                Contas.medidasCozinha.filter { it.nome != origem.nome && it.nome != "g (água)" }.forEach { m ->
                    io.github.andrexagris.opendesign.OdLinhaConfig(m.plural) {
                        Text(numBr(ml / m.ml, 2), style = OdTema.tipografia.uiSubtitulo.copy(fontFeatureSettings = "tnum"), color = OdTema.cores.texto)
                    }
                }
            }
            FtTituloSecao("Peso")
            OdGrupoConfig(null) { Contas.densidades.forEach { (nome, d) -> OdLinhaOpcao(nome, nome == ingrediente, { ingrediente = nome }, descricao = "${numBr(d)} g por mL") } }
            FtResultado("Peso de ${ingrediente.lowercase()}", "${numBr(ml * densidade, 1)} g")
        }
        FtNota("Medidas padrão: xícara 240 mL, copo americano 190 mL, colher de sopa 15 mL, de chá 5 mL, gota 0,05 mL. Com água, 1 mL pesa 1 g. Farinha, açúcar e outros pós variam com o quanto estão compactados: a conversão em gramas é aproximada.")
    }
    if (escolhendo) OdFolhaInferior({ escolhendo = false }, titulo = "Converter de") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = OdEspacos.e4).padding(bottom = OdEspacos.e6)) {
            OdGrupoConfig(null) { Contas.medidasCozinha.forEach { m -> OdLinhaOpcao(m.nome, m.nome == origem.nome, { de = m.nome; escolhendo = false }, descricao = "${numBr(m.ml)} mL") } }
        }
    }
}

/** Interruptor salvo (atalho para as telas desta pasta). Desenha a linha e devolve o valor, por isso o nome de componente. */
@Suppress("ComposableNaming")
@Composable
internal fun LinhaInterruptorSalvo(chave: String, padrao: Boolean, titulo: String, descricao: String? = null): Boolean {
    var v by rememberAjusteBool(chave, padrao)
    OdGrupoConfig(null) { OdLinhaInterruptor(titulo, v, { v = it }, descricao) }
    return v
}
