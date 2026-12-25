package io.github.andrexagris.ferramentas.ui.telas

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.github.andrexagris.ferramentas.catalogo.Disponibilidade
import io.github.andrexagris.ferramentas.catalogo.Ferramenta
import io.github.andrexagris.ferramentas.ui.EstadoApp
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.componentes.FtAviso
import io.github.andrexagris.ferramentas.ui.componentes.FtBotaoFavorito
import io.github.andrexagris.ferramentas.ui.componentes.FtCartaoGrade
import io.github.andrexagris.ferramentas.ui.componentes.FtGradeArrastavel
import io.github.andrexagris.ferramentas.ui.componentes.corGrupo
import io.github.andrexagris.ferramentas.ui.componentes.linhaInteira
import io.github.andrexagris.ferramentas.ui.componentes.mover
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdTelaApp

/** Favoritos: as ferramentas fixadas, na ordem que a pessoa arrastar. */
@Composable
fun TelaFavoritos(estado: EstadoApp, aoAbrirFerramenta: (Ferramenta) -> Unit, barraInferior: @Composable () -> Unit) {
    OdTelaApp("Favoritos", barraInferior = barraInferior) { padding ->
        val todas = estado.favoritas
        val visiveis = estado.visiveis(todas)
        if (visiveis.isEmpty()) Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(horizontal = OdMedidas.gradeMargemCompacta, vertical = OdEspacos.e4),
        ) {
            if (todas.isEmpty()) FtAviso(
                FtIcones.Star, "Nenhum favorito ainda",
                "Toque na estrela ao lado de uma ferramenta para fixá-la aqui.",
            ) else FtAviso(
                FtIcones.Filter, "Favoritos escondidos pelo filtro",
                "Seus favoritos não funcionam neste aparelho e o filtro \"Só o que funciona aqui\" está ligado.",
                acao = "Mostrar todas", aoAgir = { estado.definirSoDisponiveis(false) },
            )
        } else {
            val itens = remember { mutableStateListOf<Ferramenta>().apply { addAll(visiveis) } }
            LaunchedEffect(visiveis) { if (itens.toList() != visiveis) { itens.clear(); itens.addAll(visiveis) } }
            FtGradeArrastavel(
                itens, { it.id }, GridCells.Fixed(2), { de, para -> itens.mover(de, para) },
                aoSoltar = { estado.ordenarFavoritos(encaixarOrdem(todas.map { it.id }, itens.map { it.id })) },
                modifier = Modifier.fillMaxSize().padding(padding), margem = PaddingValues(horizontal = OdMedidas.gradeMargemCompacta, vertical = OdEspacos.e4),
                depois = { if (visiveis.size > 1) linhaInteira("dica") { FtNota("Toque e segure num favorito para mudar a ordem. Ela vale também na tela inicial.") } },
            ) { f, _, seNaoArrastou ->
                val indisponivel = estado.disponibilidade(f) as? Disponibilidade.Indisponivel
                FtCartaoGrade(
                    f.icone, corGrupo(f.grupo), f.nome, indisponivel?.motivo ?: "${f.grupo.nome} · ${f.secao}", { seNaoArrastou { aoAbrirFerramenta(f) } }, Modifier.fillMaxWidth(),
                    indisponivel = indisponivel != null,
                    canto = { FtBotaoFavorito(true, { estado.alternarFavorito(f.id) }, f.nome) },
                )
            }
        }
    }
}

/** Põe a [nova] ordem dos visíveis nos lugares que eles ocupavam em [todos]; os escondidos pelo filtro não saem do lugar. */
internal fun encaixarOrdem(todos: List<String>, nova: List<String>): List<String> {
    val quais = nova.toSet(); val fila = ArrayDeque(nova)
    return todos.map { if (it in quais) fila.removeFirst() else it }
}
