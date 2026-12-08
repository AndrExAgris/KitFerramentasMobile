package io.github.andrexagris.ferramentas.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.catalogo.Grupo
import io.github.andrexagris.opendesign.OdChipEstado
import io.github.andrexagris.opendesign.OdCor
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoChip
import io.github.andrexagris.opendesign.odCores

/*
 * Visual das listas igual ao do Minijogos e do Assistente de Tabuleiro: cartões em grade de 2 colunas com um
 * quadro de ícone grafite tingido com a cor do grupo, e as usadas por último numa fileira no Início.
 */

/** Cor de cada grupo, das famílias do tema (o quadro do ícone usa essa cor). */
@Composable
fun corGrupo(g: Grupo): Color {
    val f = OdTema.cores.familias
    val cor = when (g) {
        Grupo.Bateria -> OdCor.Lima
        Grupo.Internet -> OdCor.Indigo
        Grupo.Sinais -> OdCor.Roxo
        Grupo.Nfc -> OdCor.Teal
        Grupo.Localizacao -> OdCor.Laranja
        Grupo.Medicao -> OdCor.Bronze
        Grupo.Movimento -> OdCor.Fucsia
        Grupo.Ambiente -> OdCor.Oliva
        Grupo.Som -> OdCor.Malva
        Grupo.Camera -> OdCor.Indigo
        Grupo.Saude -> OdCor.Malva
        Grupo.Aparelho -> OdCor.Grafite
        Grupo.Estatistica -> OdCor.Roxo
        Grupo.Calculadoras -> OdCor.Laranja
        Grupo.Texto -> OdCor.Teal
        Grupo.Utilidades -> OdCor.Bronze
    }
    return f[cor.ordinal].cor
}

/**
 * Quadro do ícone de grupos e ferramentas (o mesmo do Minijogos): grafite com 12% da cor, ícone na cor clareada,
 * um fio de luz em cima e sombra leve. O grafite vem do tema escuro nos dois modos, como nos outros apps.
 */
@Composable
fun FtQuadroIcone(icone: ImageVector, cor: Color, tamanho: Dp, modifier: Modifier = Modifier) {
    val escuro = remember { odCores(claro = false) }
    val base = remember(escuro) { lerp(escuro.fundo, escuro.superficie, 0.55f) }
    val luz = escuro.vidroBorda
    val forma = RoundedCornerShape(tamanho * 0.26f)
    Box(
        modifier.size(tamanho).shadow(3.dp, forma).clip(forma)
            .background(lerp(base, cor, 0.12f))
            .drawWithContent {
                drawContent()
                drawLine(luz, Offset(0f, 0.5f), Offset(size.width, 0.5f), strokeWidth = 1.dp.toPx())
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icone, null, Modifier.size(tamanho * 0.48f), tint = lerp(cor, escuro.texto, 0.22f))
    }
}

/**
 * Cartão de grade (2 colunas): quadro do ícone em cima, nome e um texto curto embaixo.
 * indisponivel: fica apagado com a etiqueta "Indisponível" (estado nunca só por cor) e continua tocável.
 * canto: um botão no canto de cima à direita (a estrela de favorito).
 */
@Composable
fun FtCartaoGrade(
    icone: ImageVector,
    cor: Color,
    nome: String,
    texto: String?,
    aoClicar: () -> Unit,
    modifier: Modifier = Modifier,
    indisponivel: Boolean = false,
    canto: (@Composable () -> Unit)? = null,
) {
    val c = OdTema.cores
    val forma = RoundedCornerShape(OdRaios.painel)
    // Fio de luz no alto do cartão só no tema escuro (no claro a sombra já separa).
    val luz = if (c.claro) Color.Transparent else c.vidroBorda.copy(alpha = c.vidroBorda.alpha * 0.6f)
    Box(
        modifier.fillMaxHeight().shadow(2.dp, forma).clip(forma).background(c.superficie)
            .drawWithContent {
                drawContent()
                drawLine(luz, Offset(0f, 0.5f), Offset(size.width, 0.5f), strokeWidth = 1.dp.toPx())
            }
            .clickable(role = Role.Button, onClick = aoClicar)
            .semantics(mergeDescendants = true) {
                contentDescription = listOfNotNull(nome, texto).joinToString(". ")
                if (indisponivel) stateDescription = "Indisponível"
            },
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = OdEspacos.e2, vertical = OdEspacos.e3).alpha(if (indisponivel) 0.55f else 1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FtQuadroIcone(icone, cor, 64.dp, Modifier.padding(bottom = 6.dp))
            Text(nome, style = OdTema.tipografia.uiSubtitulo, color = c.texto, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!texto.isNullOrBlank()) {
                Text(texto, style = OdTema.tipografia.uiPequeno, color = c.texto2, textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        if (indisponivel) Box(Modifier.align(Alignment.TopStart).padding(OdEspacos.e2)) { OdChipEstado(OdTipoChip.Indisponivel) }
        if (canto != null) Box(Modifier.align(Alignment.TopEnd)) { canto() }
    }
}

/** Grade de 2 colunas com cartões da mesma altura em cada linha. */
@Composable
fun <T> FtGrade2(itens: List<T>, modifier: Modifier = Modifier, cartao: @Composable (T, Modifier) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
        itens.chunked(2).forEach { linha ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
                linha.forEach { cartao(it, Modifier.weight(1f)) }
                if (linha.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

/** Atalho pequeno (usadas por último, favoritas): quadro do ícone e o nome embaixo. */
@Composable
fun FtAtalho(icone: ImageVector, cor: Color, nome: String, aoClicar: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(OdRaios.painel)).clickable(role = Role.Button, onClick = aoClicar)
            .semantics(mergeDescendants = true) { contentDescription = "Abrir $nome" }
            .padding(vertical = OdEspacos.e2, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        FtQuadroIcone(icone, cor, 52.dp)
        Text(nome, style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto, textAlign = TextAlign.Center, minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}
