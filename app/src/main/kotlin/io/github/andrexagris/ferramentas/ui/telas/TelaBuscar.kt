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
    return indice
        .filter { item -> palavras.all { it in item.tudo } }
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

private class ItemIndice(val ferramenta: Ferramenta, val nome: String, val visivel: String, val tudo: String)

private val indice: List<ItemIndice> by lazy {
    Catalogo.ferramentas.map { f ->
        // A API e a observação entram no índice: "gps" acha o Status do GNSS, "qr" acha o gerador de códigos.
        ItemIndice(f, normalizarBusca(f.nome), normalizarBusca(listOfNotNull(f.nome, f.descricao).joinToString(" ")),
            normalizarBusca(listOfNotNull(f.nome, f.descricao, f.grupo.nome, f.secao, f.api, f.observacao, sinonimos[f.id]).joinToString(" ")))
    }
}

@Composable
fun TelaBuscar(estado: EstadoApp, aoAbrirFerramenta: (Ferramenta) -> Unit, barraInferior: @Composable () -> Unit) {
    var consulta by rememberSaveable { mutableStateOf("") }
    val foco = LocalFocusManager.current
    val pedirFoco = remember { androidx.compose.ui.focus.FocusRequester() }
    // Ao abrir a aba sem busca, o teclado já aparece: dá para digitar direto.
    androidx.compose.runtime.LaunchedEffect(Unit) { if (consulta.isBlank()) runCatching { pedirFoco.requestFocus() } }
    OdTelaApp("Buscar", barraInferior = barraInferior) { padding ->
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
                placeholder = { Text("Nome da ferramenta, sensor ou uso (ex.: gps, qr, ruído)") },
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
