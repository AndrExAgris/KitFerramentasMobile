package io.github.andrexagris.ferramentas.ui.componentes

import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toOffset
import androidx.compose.ui.zIndex
import io.github.andrexagris.opendesign.OdMovimento
import io.github.andrexagris.opendesign.OdTema

/** Troca de lugar: tira de [de] e põe em [para]. */
fun <T> MutableList<T>.mover(de: Int, para: Int) { if (de in indices && para in indices && de != para) add(para, removeAt(de)) }

/** O arraste em andamento numa grade. O gesto fica na grade, não no item, para continuar valendo quando a lista rola por baixo do dedo. */
@Stable
class EstadoArrasto internal constructor(internal val grade: LazyGridState) {
    internal var chave by mutableStateOf<Any?>(null)
    /** Canto do item arrastado, na área visível da grade. */
    internal var canto by mutableStateOf(Offset.Zero)
    val arrastando: Boolean get() = chave != null

    internal fun item(k: Any?): LazyGridItemInfo? = grade.layoutInfo.visibleItemsInfo.firstOrNull { it.key == k }
    internal fun em(p: Offset, vale: (Any) -> Boolean): LazyGridItemInfo? = grade.layoutInfo.visibleItemsInfo.firstOrNull { i ->
        vale(i.key) && p.x >= i.offset.x && p.x < i.offset.x + i.size.width && p.y >= i.offset.y && p.y < i.offset.y + i.size.height
    }
}

/**
 * Grade em que se toca e segura num item para arrastá-lo a outro lugar (colunas = 1 vira lista). O leitor de tela ganha as
 * ações "Mover para antes" e "Mover para depois" em cada item.
 *
 * aoMover: troca de lugar a cada passagem por cima de outro item (posições na lista [itens]); aoSoltar: fim, hora de gravar.
 * O [item] recebe a função que envolve o clique: durante o arraste, soltar o dedo não conta como toque.
 */
@Composable
fun <T : Any> FtGradeArrastavel(
    itens: List<T>,
    chave: (T) -> Any,
    colunas: GridCells,
    aoMover: (Int, Int) -> Unit,
    aoSoltar: () -> Unit,
    modifier: Modifier = Modifier,
    margem: PaddingValues = PaddingValues(0.dp),
    espaco: Dp = 12.dp,
    antes: LazyGridScope.() -> Unit = {},
    depois: LazyGridScope.() -> Unit = {},
    item: @Composable (T, Int, seNaoArrastou: (() -> Unit) -> Unit) -> Unit,
) {
    val grade = rememberLazyGridState()
    val e = remember(grade) { EstadoArrasto(grade) }
    val lista by rememberUpdatedState(itens)
    val mover by rememberUpdatedState(aoMover)
    val soltar by rememberUpdatedState(aoSoltar)
    val chaveDe by rememberUpdatedState(chave)
    val toque = LocalHapticFeedback.current
    val borda = with(LocalDensity.current) { 72.dp.toPx() }
    val direcao = androidx.compose.ui.platform.LocalLayoutDirection.current
    val esquerda by rememberUpdatedState(with(LocalDensity.current) { margem.calculateLeftPadding(direcao).toPx() })
    val duracao = OdTema.duracao(OdMovimento.duracao)

    fun trocar() {
        val eu = e.item(e.chave) ?: return
        val centro = e.canto + eu.size.center.toOffset()
        val alvo = e.em(centro) { k -> k != e.chave && lista.any { chaveDe(it) == k } } ?: return
        val de = lista.indexOfFirst { chaveDe(it) == e.chave }; val para = lista.indexOfFirst { chaveDe(it) == alvo.key }
        if (de < 0 || para < 0) return
        // A grade se prende ao primeiro item visível; se ele for um dos trocados, segura a rolagem no lugar.
        val primeiro = grade.firstVisibleItemIndex
        if (eu.index == primeiro || alvo.index == primeiro) grade.requestScrollToItem(primeiro, grade.firstVisibleItemScrollOffset)
        mover(de, para)
    }

    // Perto das bordas, a grade rola sozinha enquanto o dedo segura o item.
    LaunchedEffect(e.chave) {
        while (e.chave != null) {
            withFrameNanos { }
            val eu = e.item(e.chave) ?: continue
            val vista = grade.layoutInfo
            val topo = e.canto.y - vista.viewportStartOffset; val pe = vista.viewportEndOffset - (e.canto.y + eu.size.height)
            val passo = when { topo < 0 -> topo.coerceAtLeast(-borda) / 6; pe < 0 -> -(pe.coerceAtLeast(-borda)) / 6; else -> 0f }
            if (passo != 0f && grade.scrollBy(passo) != 0f) trocar()
        }
    }

    LazyVerticalGrid(
        colunas,
        modifier.pointerInput(Unit) {
            awaitEachGesture {
                val toque0 = awaitLongPressOrCancellation(awaitFirstDown(requireUnconsumed = false).id) ?: return@awaitEachGesture
                // A posição dos itens conta a partir do conteúdo, depois das margens.
                val i = e.em(toque0.position + Offset(-esquerda, grade.layoutInfo.viewportStartOffset.toFloat())) { k -> lista.any { chaveDe(it) == k } }
                if (i == null || lista.size < 2) return@awaitEachGesture
                e.canto = i.offset.toOffset(); e.chave = i.key; toque.performHapticFeedback(HapticFeedbackType.LongPress)
                try {
                    // Na passagem inicial a grade vê o movimento antes da rolagem e dos itens: com um item na mão, nada mais o usa.
                    do {
                        val m = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == toque0.id } ?: break
                        val d = m.positionChange()
                        if (d != Offset.Zero) { e.canto += d; trocar() }
                        m.consume()
                    } while (m.pressed)
                } finally { e.chave = null; soltar() }
            }
        },
        grade, margem, verticalArrangement = Arrangement.spacedBy(espaco), horizontalArrangement = Arrangement.spacedBy(espaco),
    ) {
        antes()
        items(itens, key = { chave(it) }) { t ->
            val k = chave(t)
            val sendo = e.chave == k
            val i = itens.indexOf(t)
            Box(
                (if (sendo) Modifier.zIndex(1f).graphicsLayer {
                    val o = e.item(k)?.offset?.toOffset() ?: e.canto
                    translationX = e.canto.x - o.x; translationY = e.canto.y - o.y
                    scaleX = 1.03f; scaleY = 1.03f; alpha = 0.92f
                } else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = if (duracao == 0) null else tween(duracao)))
                    .semantics {
                        if (itens.size > 1) customActions = listOfNotNull(
                            if (i > 0) CustomAccessibilityAction("Mover para antes") { aoMover(i, i - 1); aoSoltar(); true } else null,
                            if (i < itens.lastIndex) CustomAccessibilityAction("Mover para depois") { aoMover(i, i + 1); aoSoltar(); true } else null,
                        )
                    },
            ) { item(t, i) { acao -> if (!e.arrastando) acao() } }
        }
        depois()
    }
}

/** Um bloco que ocupa a linha inteira da grade (cabeçalho, botões, notas). */
fun LazyGridScope.linhaInteira(chave: Any, conteudo: @Composable () -> Unit) = item(key = chave, span = { GridItemSpan(maxLineSpan) }) { conteudo() }
