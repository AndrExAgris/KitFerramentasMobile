package io.github.andrexagris.ferramentas.ui.ferramentas.estatistica

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.base.Hipergeometrica
import io.github.andrexagris.ferramentas.base.porcentagem
import io.github.andrexagris.ferramentas.dados.rememberAjusteTexto
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdFolhaInferior
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdItemFolha
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaValor
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTema

/** Um jeito de dividir o baralho (naipe, valor, cor...). As categorias somam o baralho inteiro. */
data class Agrupamento(val nome: String, val categorias: List<Pair<String, Int>>) {
    val total: Int get() = categorias.sumOf { it.second }
}

data class TipoBaralho(val id: String, val nome: String, val descricao: String, val agrupamentos: List<Agrupamento>)

private fun repetir(nomes: List<String>, cada: Int) = nomes.map { it to cada }

private val NAIPES = listOf("Copas", "Ouros", "Paus", "Espadas")
private val VALORES = listOf("Ás", "2", "3", "4", "5", "6", "7", "8", "9", "10", "Valete", "Dama", "Rei")

/** Baralhos prontos. Para outros jogos, há o personalizado. */
val BARALHOS: List<TipoBaralho> = listOf(
    TipoBaralho("comum", "Baralho comum", "52 cartas, sem curingas (21, pôquer, paciência)", listOf(
        Agrupamento("Naipe", repetir(NAIPES, 13)),
        Agrupamento("Valor", repetir(VALORES, 4)),
        Agrupamento("Cor", listOf("Vermelha" to 26, "Preta" to 26)),
        Agrupamento("Figura", listOf("Ás" to 4, "Figura (J, Q, K)" to 12, "Número (2 a 10)" to 36)),
    )),
    TipoBaralho("comum-curingas", "Baralho com curingas", "54 cartas (52 + 2 curingas)", listOf(
        Agrupamento("Naipe", repetir(NAIPES, 13) + ("Curinga" to 2)),
        Agrupamento("Valor", repetir(VALORES, 4) + ("Curinga" to 2)),
        Agrupamento("Cor", listOf("Vermelha" to 26, "Preta" to 26, "Curinga" to 2)),
    )),
    TipoBaralho("dois", "Dois baralhos", "104 cartas, sem curingas (pife)", listOf(
        Agrupamento("Naipe", repetir(NAIPES, 26)),
        Agrupamento("Valor", repetir(VALORES, 8)),
        Agrupamento("Cor", listOf("Vermelha" to 52, "Preta" to 52)),
    )),
    TipoBaralho("dois-curingas", "Dois baralhos com curingas", "108 cartas (buraco, canastra)", listOf(
        Agrupamento("Naipe", repetir(NAIPES, 26) + ("Curinga" to 4)),
        Agrupamento("Valor", repetir(VALORES, 8) + ("Curinga" to 4)),
    )),
    TipoBaralho("espanhol", "Baralho de truco", "40 cartas, sem 8, 9 e 10", listOf(
        Agrupamento("Naipe", repetir(NAIPES, 10)),
        Agrupamento("Valor", repetir(listOf("Ás", "2", "3", "4", "5", "6", "7", "Dama", "Valete", "Rei"), 4)),
    )),
    TipoBaralho("uno", "Uno", "108 cartas", listOf(
        Agrupamento("Cor", listOf("Vermelha" to 25, "Amarela" to 25, "Verde" to 25, "Azul" to 25, "Curinga (preta)" to 8)),
        Agrupamento("Tipo", listOf("Número" to 76, "+2" to 8, "Inverter" to 8, "Pular" to 8, "Curinga" to 4, "Curinga +4" to 4)),
    )),
)

/** Lê "Nome: quantidade" (ou "Nome 3"), uma categoria por linha. */
fun lerCategorias(texto: String): List<Pair<String, Int>> = texto.lines().mapNotNull { l ->
    val m = Regex("""^\s*(.+?)\s*[:=x×]?\s*(\d+)\s*$""").matchEntire(l) ?: return@mapNotNull null
    val n = m.groupValues[2].toInt()
    if (n <= 0) null else m.groupValues[1].trimEnd(':', ' ') to n
}

/**
 * Chance de a próxima carta (ou de pelo menos uma nas próximas [proximas]) ser da categoria, sabendo quantas
 * de cada categoria já foram vistas. Cartas não vistas (no monte ou na mão dos outros) são todas igualmente
 * prováveis para quem não as viu, então só as vistas saem da conta.
 */
fun chanceProxima(totalCategoria: Int, vistasCategoria: Int, naoVistas: Int, proximas: Int = 1): Double {
    val restam = (totalCategoria - vistasCategoria).coerceAtLeast(0)
    if (naoVistas <= 0 || restam == 0) return 0.0
    if (proximas <= 1) return restam.toDouble() / naoVistas
    return Hipergeometrica.distribuicao(naoVistas, restam, proximas.coerceAtMost(naoVistas)).peloMenos(1)
}

@Composable
fun ProximaCarta() {
    val toasts = LocalToasts.current
    var baralhoId by rememberAjusteTexto("estatistica.proxima.baralho", "comum")
    var agrupNome by rememberAjusteTexto("estatistica.proxima.agrupamento", "Naipe")
    var personalizado by rememberAjusteTexto("estatistica.proxima.personalizado", "Terreno: 24\nCriatura: 20\nMágica: 16")
    var proximasTexto by rememberSaveable { mutableStateOf("1") }
    var escolhendo by rememberSaveable { mutableStateOf(false) }
    val baralho = BARALHOS.firstOrNull { it.id == baralhoId }
    val agrup = when {
        baralho != null -> baralho.agrupamentos.firstOrNull { it.nome == agrupNome } ?: baralho.agrupamentos.first()
        else -> Agrupamento("Categoria", lerCategorias(personalizado))
    }
    val chave = "$baralhoId/${agrup.nome}/${agrup.categorias.joinToString { "${it.first}${it.second}" }}"
    var vistas by rememberSaveable(chave) { mutableStateOf(List(agrup.categorias.size) { 0 }) }
    val totalVistas = vistas.sum()
    val naoVistas = agrup.total - totalVistas
    val proximas = proximasTexto.toIntOrNull()?.coerceIn(1, naoVistas.coerceAtLeast(1)) ?: 1

    FtColuna {
        OdGrupoConfig(null) {
            OdLinhaValor("Baralho", baralho?.nome ?: "Personalizado", { escolhendo = true }, descricao = baralho?.descricao ?: "${agrup.total} cartas")
        }
        if (baralho != null && baralho.agrupamentos.size > 1) {
            OdSegmentado(baralho.agrupamentos.map { it.nome to it.nome }, agrup.nome, { agrupNome = it })
        }
        if (baralho == null) FtCampo(personalizado, { personalizado = it }, "Categorias, uma por linha (Nome: quantidade)", linhas = 4,
            erro = if (agrup.categorias.isEmpty()) "Escreva pelo menos uma linha como \"Terreno: 24\"." else null)
        FtInfos(null, listOf(
            "Cartas que você não viu" to "$naoVistas de ${agrup.total}",
            "Já vistas" to totalVistas.toString(),
        ))
        FtCampo(proximasTexto, { proximasTexto = it.filter(Char::isDigit) }, "Olhar as próximas quantas cartas", numerico = true)
        if (agrup.categorias.isNotEmpty()) OdGrupoConfig(if (proximas == 1) "Chance de a próxima ser…" else "Chance de vir pelo menos uma nas próximas $proximas…") {
            agrup.categorias.forEachIndexed { i, (nome, total) ->
                val v = vistas.getOrElse(i) { 0 }
                val p = chanceProxima(total, v, naoVistas, proximas)
                OdLinhaConfig(nome, descricao = "Saíram $v · restam ${total - v} de $total") {
                    OdBotaoIcone(FtIcones.Minus, "Desfazer uma carta de $nome vista", { vistas = vistas.toMutableList().also { it[i] = (v - 1).coerceAtLeast(0) } }, habilitado = v > 0)
                    Text(porcentagem(p), style = OdTema.tipografia.uiSubtitulo.copy(fontFeatureSettings = "tnum"), color = OdTema.cores.texto,
                        textAlign = TextAlign.Center, modifier = Modifier.widthIn(min = 72.dp).semantics { contentDescription = "$nome: ${porcentagem(p)}" })
                    OdBotaoIcone(FtIcones.Plus, "Vi uma carta de $nome", { vistas = vistas.toMutableList().also { it[i] = (v + 1).coerceAtMost(total) } }, habilitado = v < total)
                }
            }
        }
        OdBotao("Zerar contagem", { vistas = List(agrup.categorias.size) { 0 }; toasts.mostrar("Contagem zerada.") }, Modifier.fillMaxWidth(), habilitado = totalVistas > 0, icone = OdIcones.Lixeira)
        FtNota("Toque em + a cada carta que você vir: as da sua mão, as da mesa e as do descarte. Cartas na mão dos outros jogadores, que você não viu, continuam contando como possíveis, porque para você elas são tão desconhecidas quanto as do monte. Por isso, no Uno, os 7 cartões de cada adversário não mudam a conta: só os que você viu.")
        FtNota("Exemplos. Uno: escolha \"Cor\" e marque as 7 cartas da sua mão; a linha \"Verde\" dá a chance da próxima compra ser verde. 21: escolha \"Valor\" (ou \"Figura\") e marque cada carta que sair; a linha \"Ás\" dá a chance do próximo ás.")
    }
    if (escolhendo) OdFolhaInferior(aoFechar = { escolhendo = false }, titulo = "Qual baralho?") {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(OdEspacos.e1)) {
            BARALHOS.forEach { b -> OdItemFolha("${b.nome}: ${b.descricao}", FtIcones.Cards) { baralhoId = b.id; agrupNome = b.agrupamentos.first().nome; escolhendo = false } }
            OdItemFolha("Personalizado: você define as categorias", FtIcones.Pencil) { baralhoId = "personalizado"; escolhendo = false }
        }
    }
}
