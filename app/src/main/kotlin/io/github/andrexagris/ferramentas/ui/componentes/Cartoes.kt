package io.github.andrexagris.ferramentas.ui.componentes

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.catalogo.Grupo
import io.github.andrexagris.opendesign.OdAtalho
import io.github.andrexagris.opendesign.OdCartaoAtalho
import io.github.andrexagris.opendesign.OdCor
import io.github.andrexagris.opendesign.OdEstiloAtalho
import io.github.andrexagris.opendesign.OdGradeAtalhos
import io.github.andrexagris.opendesign.OdQuadroIcone
import io.github.andrexagris.opendesign.odCorCategoria

/*
 * Cartões das listas (Início, grupos, favoritos). O visual vem do Open Design (OdCartaoAtalho no estilo Quadro,
 * OdQuadroIcone e OdAtalho, do repositório OpenDesign); aqui ficam só a cor de cada grupo e os nomes que o app usa.
 */

/** Cor de cada grupo: uma das famílias do Open Design (identidade do grupo, a mesma em todo o app). */
@Composable
fun corGrupo(g: Grupo): Color = odCorCategoria(
    when (g) {
        Grupo.Bateria -> OdCor.Esmeralda
        Grupo.Internet -> OdCor.AzulAbissal
        Grupo.Sinais -> OdCor.Violeta
        Grupo.Nfc -> OdCor.VerdePetroleo
        Grupo.Localizacao -> OdCor.Laranja
        Grupo.Medicao -> OdCor.Cobre
        Grupo.Movimento -> OdCor.Vinho
        Grupo.Ambiente -> OdCor.Samambaia
        Grupo.Som -> OdCor.Ameixa
        Grupo.Camera -> OdCor.Aco
        Grupo.Saude -> OdCor.Ameixa
        Grupo.Aparelho -> OdCor.Grafite
        Grupo.Estatistica -> OdCor.Violeta
        Grupo.Calculadoras -> OdCor.Dourado
        Grupo.Texto -> OdCor.VerdePetroleo
        Grupo.Utilidades -> OdCor.Cobre
    },
)

/** Quadro do ícone de grupos e ferramentas. */
@Composable
fun FtQuadroIcone(icone: ImageVector, cor: Color, tamanho: Dp, modifier: Modifier = Modifier) =
    OdQuadroIcone(icone, cor, tamanho, modifier)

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
) = OdCartaoAtalho(icone, cor, nome, aoClicar, modifier, texto, OdEstiloAtalho.Quadro, indisponivel, canto)

/** Grade de 2 colunas com cartões da mesma altura em cada linha. */
@Composable
fun <T> FtGrade2(itens: List<T>, modifier: Modifier = Modifier, cartao: @Composable (T, Modifier) -> Unit) =
    OdGradeAtalhos(itens, modifier, colunas = 2, cartao = cartao)

/** Atalho pequeno (usadas por último, favoritas): quadro do ícone e o nome embaixo. */
@Composable
fun FtAtalho(icone: ImageVector, cor: Color, nome: String, aoClicar: () -> Unit, modifier: Modifier = Modifier) =
    OdAtalho(icone, cor, nome, aoClicar, modifier, tamanho = 52.dp)
