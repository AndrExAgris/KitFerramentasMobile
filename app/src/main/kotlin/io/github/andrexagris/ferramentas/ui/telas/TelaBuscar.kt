package io.github.andrexagris.ferramentas.ui.telas

import io.github.andrexagris.ferramentas.catalogo.sinonimos
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.catalogo.Catalogo
import io.github.andrexagris.ferramentas.catalogo.Ferramenta
import io.github.andrexagris.ferramentas.ui.EstadoApp
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.componentes.FtAviso
import io.github.andrexagris.ferramentas.ui.componentes.FtLinhaFerramenta
import io.github.andrexagris.ferramentas.ui.componentes.quantidadeFerramentas
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdTelaApp
import io.github.andrexagris.opendesign.OdTema
import java.text.Normalizer

/** Tira acentos, caixa e hífens: "Bússola" e "bussola", "Wi-Fi" e "wifi" dão no mesmo. */
fun normalizarBusca(texto: String): String =
    Normalizer.normalize(texto, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").replace("-", "").lowercase().trim()

/**
 * Busca no catálogo inteiro. Cada palavra digitada precisa aparecer no nome, na descrição, no grupo ou na
 * seção (ou nos sinônimos); as que começam pelo que foi digitado vêm primeiro, depois as que batem no nome.
 */
fun buscar(consulta: String): List<Ferramenta> {
    val palavras = normalizarBusca(consulta).split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (palavras.isEmpty()) return emptyList()
    val exatas = indice.filter { item -> palavras.all { it in item.tudo } }
    // Nada bateu: aceita um erro de digitação por palavra ("decibelimtro", "bateira").
    return exatas.ifEmpty { indice.filter { item -> palavras.all { p -> p in item.tudo || (p.length >= 5 && item.palavras.any { quaseIgual(p, it) }) } } }
        .sortedBy { item ->
            when {
                item.nome.startsWith(palavras.first()) && palavras.all { it in item.nome } -> 0
                palavras.all { it in item.nome } -> 1
                palavras.all { it in item.visivel } -> 2
                else -> 3
            }
        }
        .map { it.ferramenta }
}

private class ItemIndice(val ferramenta: Ferramenta, val nome: String, val visivel: String, val tudo: String) {
    val palavras: List<String> by lazy { tudo.split(Regex("[^a-z0-9]+")).filter { it.length >= 4 }.distinct() }
}

/** a vira o começo de b com no máximo uma letra trocada, a mais, a menos ou duas vizinhas invertidas. */
internal fun quaseIgual(a: String, b: String): Boolean {
    val i = a.zip(b).indexOfFirst { (x, y) -> x != y }
    if (i < 0) return a.length <= b.length + 1
    return b.startsWith(a.substring(i + 1), i + 1) || b.startsWith(a.substring(i + 1), i) || b.startsWith(a.substring(i), i + 1) ||
        (i + 1 < a.length && i + 1 < b.length && a[i] == b[i + 1] && a[i + 1] == b[i] && b.startsWith(a.substring(i + 2), i + 2))
}

private val indice: List<ItemIndice> by lazy {
    Catalogo.ferramentas.map { f ->
        // A API e a observação entram no índice: "gps" acha o Status do GNSS, "qr" acha o gerador de códigos.
        ItemIndice(f, normalizarBusca(f.nome), normalizarBusca(listOfNotNull(f.nome, f.descricao).joinToString(" ")),
            normalizarBusca(listOfNotNull(f.nome, f.descricao, f.grupo.nome, f.secao, f.api, f.observacao, sinonimos[f.id]).joinToString(" ")))
    }
}

@Composable
fun TelaBuscar(estado: EstadoApp, aoAbrirFerramenta: (Ferramenta) -> Unit, aoVoltar: () -> Unit, barraInferior: @Composable () -> Unit) {
    var consulta by rememberSaveable { mutableStateOf("") }
    val foco = LocalFocusManager.current
    val pedirFoco = remember { androidx.compose.ui.focus.FocusRequester() }
    // Ao abrir a aba sem busca, o teclado já aparece: dá para digitar direto.
    androidx.compose.runtime.LaunchedEffect(Unit) { if (consulta.isBlank()) runCatching { pedirFoco.requestFocus() } }
    OdTelaApp("Buscar", aoVoltar = aoVoltar, barraInferior = barraInferior) { padding ->
        val encontradas = remember(consulta) { buscar(consulta) }
        val visiveis = estado.visiveis(encontradas)
        val escondidas = encontradas.size - visiveis.size
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding)
                .padding(horizontal = OdMedidas.gradeMargemCompacta, vertical = OdEspacos.e4),
            verticalArrangement = Arrangement.spacedBy(OdEspacos.e4),
        ) {
            OutlinedTextField(
                value = consulta,
                onValueChange = { consulta = it },
                modifier = Modifier.fillMaxWidth().focusRequester(pedirFoco),
                placeholder = { Text("Nome ou uso (ex.: barulho)") },
                leadingIcon = { Icon(FtIcones.Search, null, Modifier.size(20.dp)) },
                trailingIcon = if (consulta.isNotEmpty()) ({ OdBotaoIcone(OdIcones.Fechar, "Limpar busca", { consulta = "" }) }) else null,
                singleLine = true,
                shape = RoundedCornerShape(OdRaios.controle),
                textStyle = OdTema.tipografia.ui.copy(fontSize = OdTema.tipografia.uiSubtitulo.fontSize),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { foco.clearFocus() }),
            )
            when {
                consulta.isBlank() -> {
                    // Antes de digitar, o que a pessoa mais provavelmente quer: o que usou por último.
                    val recentes = estado.visiveis(estado.recentes.mapNotNull { Catalogo.porId(it) })
                    if (recentes.isEmpty()) FtAviso(
                        FtIcones.Search, "Buscar ferramentas",
                        "Digite parte do nome ou para que serve: \"internet lenta\", \"barulho\", \"onde estacionei\".",
                    )
                    else OdGrupoConfig("Usadas por último") {
                        recentes.forEach { f ->
                            FtLinhaFerramenta(
                                f, estado.disponibilidade(f), estado.favorita(f),
                                aoAbrir = { aoAbrirFerramenta(f) }, aoAlternarFavorito = { estado.alternarFavorito(f.id) }, comContexto = true,
                            )
                        }
                    }
                }
                encontradas.isEmpty() -> FtAviso(
                    FtIcones.SearchOff, "Nada encontrado para \"${consulta.trim()}\"",
                    "Confira a grafia ou tente só uma palavra, como \"wifi\" ou \"bateria\".",
                )
                visiveis.isEmpty() -> FtAviso(
                    FtIcones.Filter, "Resultados escondidos pelo filtro",
                    "${quantidadeFerramentas(escondidas)} não funcionam neste aparelho e o filtro \"Só o que funciona aqui\" está ligado.",
                    acao = "Mostrar todas", aoAgir = { estado.definirSoDisponiveis(false) },
                )
                else -> {
                    val resumo = quantidadeFerramentas(visiveis.size) + if (escondidas > 0) " ($escondidas escondidas pelo filtro)" else ""
                    OdGrupoConfig(resumo) {
                        visiveis.forEach { f ->
                            FtLinhaFerramenta(
                                f, estado.disponibilidade(f), estado.favorita(f),
                                aoAbrir = { aoAbrirFerramenta(f) }, aoAlternarFavorito = { estado.alternarFavorito(f.id) }, comContexto = true,
                            )
                        }
                    }
                }
            }
        }
    }
}
