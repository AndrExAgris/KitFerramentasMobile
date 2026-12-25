package io.github.andrexagris.ferramentas.ui.ferramentas.calculadoras

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import io.github.andrexagris.ferramentas.base.copiarTexto
import io.github.andrexagris.ferramentas.base.localeBr
import io.github.andrexagris.ferramentas.dados.rememberTextoSalvo
import io.github.andrexagris.ferramentas.logica.Equacoes
import io.github.andrexagris.ferramentas.logica.Fracao
import io.github.andrexagris.ferramentas.logica.Numeros
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.FtResultado
import io.github.andrexagris.ferramentas.ui.ferramentas.FtTituloSecao
import io.github.andrexagris.ferramentas.ui.ferramentas.FtVerTambem
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTema
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun inteiroBr(v: Number): String = java.text.NumberFormat.getIntegerInstance(localeBr).format(v)
private fun expoente(e: Int) = if (e == 1) "" else e.toString().map { "⁰¹²³⁴⁵⁶⁷⁸⁹"[it - '0'] }.joinToString("")

/** Propriedades de um número inteiro: primo, fatores, divisores e sequências conhecidas. */
@Composable
internal fun AnalisarNumero() {
    var texto by rememberTextoSalvo("calc.numero.valor", "28")
    val limpo = texto.filter { it != '.' && it != ' ' }
    val n = limpo.toLongOrNull()?.takeIf { it in 0..Numeros.MAXIMO }
    // Fora da thread da tela: fatorar 18 dígitos pode levar uma fração de segundo.
    val a by produceState<Numeros.Analise?>(null, n) { value = null; if (n != null) value = withContext(Dispatchers.Default) { Numeros.analisar(n) } }
    val ctx = LocalContext.current
    val toasts = LocalToasts.current
    FtColuna {
        FtCampo(texto, { texto = it.take(24) }, "Número inteiro", teclado = KeyboardType.Number,
            erro = if (texto.isNotBlank() && n == null) "Use um inteiro de 0 a 999 quatrilhões (18 dígitos), sem vírgula nem sinal." else null)
        val r = a?.takeIf { it.n == n } ?: return@FtColuna
        FtPainel {
            Text(if (r.primo) "É primo" else "Não é primo", style = OdTema.tipografia.uiTitulo, color = OdTema.cores.texto, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Text(
                when {
                    r.primo -> "Só é divisível por 1 e por ele mesmo."
                    r.n == 0L -> "O zero é divisível por todos os inteiros, menos por ele mesmo."
                    r.n == 1L -> "O 1 tem um divisor só, por isso não é primo nem composto."
                    else -> inteiroBr(r.n) + " = " + r.fatores.joinToString(" × ") { (p, e) -> inteiroBr(p) + expoente(e) }
                }, style = OdTema.tipografia.ui, color = OdTema.cores.texto2,
            )
        }
        FtInfos("Tipos de número", listOf(
            "Par ou ímpar" to if (r.n % 2 == 0L) "Par" else "Ímpar",
            "Fibonacci" to (r.fibonacci?.let { if (r.n == 1L) "Sim, 1º e 2º termos" else if (it == 0) "Sim, o termo zero" else "Sim, ${it}º termo" } ?: "Não"),
            "Perfeito" to if (r.perfeito) "Sim, é a soma dos divisores menores" else "Não",
            "Triangular" to (r.triangular?.let { if (it == 0L) "Sim" else if (it <= 3) "Sim, ${(1..it).joinToString(" + ")}" else "Sim, 1 + 2 + … + ${inteiroBr(it)}" } ?: "Não"),
            "Quadrado perfeito" to (r.raiz?.let { "Sim, ${inteiroBr(it)}²" } ?: "Não"),
            "Em romano" to (r.romano ?: "Só de 1 a 3.999"),
        ))
        val q = r.quantosDivisores
        if (q != null) {
            FtInfos("Divisores", listOf("Quantos" to inteiroBr(q), "Soma" to r.somaDivisores?.let(::inteiroBr)))
            FtPainel {
                Text(r.divisores.joinToString(", ") { inteiroBr(it) }, style = OdTema.tipografia.ui, color = OdTema.cores.texto)
                if (r.divisores.size < q) FtNota("Lista com os ${r.divisores.size} menores.")
                OdBotao("Copiar divisores", { copiarTexto(ctx, r.divisores.joinToString(", ")); toasts.mostrar("Copiado.") }, icone = OdIcones.Copiar)
            }
        }
        FtVerTambem("calc.bases", "calc.equacoes", "calc.calculadora")
    }
}

private val TIPOS_EQUACAO = listOf("1º grau", "2º grau", "2 incógnitas", "3 incógnitas")

/** Equações do 1º e 2º grau e sistemas, com o passo a passo. Aceita decimal e fração. */
@Composable
internal fun ResolverEquacoes() {
    var tipo by rememberSaveable { mutableIntStateOf(0) }
    FtColuna {
        OdSegmentado(listOf(0 to "1º grau", 1 to "2º grau", 2 to "Sistema"), tipo.coerceAtMost(2), { tipo = it })
        if (tipo >= 2) OdSegmentado(listOf(2 to TIPOS_EQUACAO[2], 3 to TIPOS_EQUACAO[3]), tipo, { tipo = it })
        // Cada tipo guarda os próprios números.
        androidx.compose.runtime.key(tipo) { when (tipo) { 0 -> PrimeiroGrau(); 1 -> SegundoGrau(); else -> Sistema(tipo) } }
        FtNota("Aceita decimal (2,5), negativo (−3) e fração (3/4). Campo vazio vale zero.")
        FtVerTambem("calc.numero", "calc.calculadora")
    }
}

/** Vazio vale zero; null quando não dá para ler. */
private fun coeficiente(t: String): Fracao? = if (t.isBlank()) Fracao.ZERO else Fracao.ler(t)

@Composable
private fun CampoCoef(valor: String, aoMudar: (String) -> Unit, rotulo: String, modifier: Modifier) =
    // Teclado comum: o numérico de alguns aparelhos não tem o sinal de menos nem a barra da fração.
    FtCampo(valor, { aoMudar(it.take(16)) }, rotulo, modifier, erro = if (coeficiente(valor) == null) "Inválido" else null, teclado = KeyboardType.Ascii)

@Composable
private fun PrimeiroGrau() {
    val v = listOf("a" to "2", "b" to "3", "c" to "", "d" to "11").map { (n, p) -> rememberTextoSalvo("calc.equacoes.1.$n", p) }
    Text("ax + b = cx + d", style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto)
    FtBotoes { listOf("a", "b").forEachIndexed { i, r -> CampoCoef(v[i].value, { v[i].value = it }, r, Modifier.weight(1f)) } }
    FtBotoes { listOf("c", "d").forEachIndexed { i, r -> CampoCoef(v[i + 2].value, { v[i + 2].value = it }, r, Modifier.weight(1f)) } }
    val f = v.map { coeficiente(it.value) }
    if (f.all { it != null }) Resposta(Equacoes.primeiroGrau(f[0]!!, f[1]!!, f[2]!!, f[3]!!))
}

@Composable
private fun SegundoGrau() {
    val v = listOf("a" to "1", "b" to "-5", "c" to "6").map { (n, p) -> rememberTextoSalvo("calc.equacoes.2.$n", p) }
    Text("ax² + bx + c = 0", style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto)
    FtBotoes { listOf("a", "b", "c").forEachIndexed { i, r -> CampoCoef(v[i].value, { v[i].value = it }, r, Modifier.weight(1f)) } }
    val f = v.map { coeficiente(it.value) }
    if (f.all { it != null }) Resposta(Equacoes.segundoGrau(f[0]!!, f[1]!!, f[2]!!))
}

private val PADRAO_2 = listOf("1", "1", "5", "1", "-1", "1")
private val PADRAO_3 = listOf("1", "1", "1", "6", "1", "-1", "2", "5", "2", "1", "-1", "1")

@Composable
private fun Sistema(n: Int) {
    val padrao = if (n == 2) PADRAO_2 else PADRAO_3
    val v = padrao.mapIndexed { i, p -> rememberTextoSalvo("calc.equacoes.s$n.$i", p) }
    val nomes = listOf("x", "y", "z").take(n)
    Text(nomes.mapIndexed { i, x -> "${"abc"[i]}$x" }.joinToString(" + ") + " = ${"abcd"[n]}", style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto)
    for (l in 0 until n) {
        Text("Equação ${l + 1}", style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
        FtBotoes { for (k in 0..n) { val i = l * (n + 1) + k; CampoCoef(v[i].value, { v[i].value = it }, if (k == n) "=" else "de ${nomes[k]}".takeIf { n == 2 } ?: nomes[k], Modifier.weight(1f)) } }
    }
    val f = v.map { coeficiente(it.value) }
    if (f.all { it != null }) Resposta(Equacoes.sistema(f.map { it!! }.chunked(n + 1)))
}

@Composable
private fun Resposta(s: Equacoes.Solucao) {
    FtResultado("Resposta", s.resposta, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    FtTituloSecao("Passo a passo")
    s.passos.forEachIndexed { i, p ->
        FtPainel(Modifier.fillMaxWidth()) {
            Text("${i + 1}. ${p.titulo}", style = OdTema.tipografia.ui, color = OdTema.cores.texto2)
            Text(p.conta, style = OdTema.tipografia.uiSubtitulo.copy(fontFeatureSettings = "tnum"), color = OdTema.cores.texto)
        }
    }
}
