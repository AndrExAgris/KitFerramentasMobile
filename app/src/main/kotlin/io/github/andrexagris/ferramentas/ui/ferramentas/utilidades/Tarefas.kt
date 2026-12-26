package io.github.andrexagris.ferramentas.ui.ferramentas.utilidades

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.base.localeBr
import io.github.andrexagris.ferramentas.base.rememberComPermissao
import io.github.andrexagris.ferramentas.base.temPermissao
import io.github.andrexagris.ferramentas.catalogo.Permissao
import io.github.andrexagris.ferramentas.dados.BancoDados
import io.github.andrexagris.ferramentas.dados.ResumoLista
import io.github.andrexagris.ferramentas.dados.Tarefa
import io.github.andrexagris.ferramentas.logica.Datas
import io.github.andrexagris.ferramentas.servicos.Lembretes
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.componentes.FtAviso
import io.github.andrexagris.ferramentas.ui.componentes.FtGradeArrastavel
import io.github.andrexagris.ferramentas.ui.componentes.linhaInteira
import io.github.andrexagris.ferramentas.ui.componentes.mover
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtTituloSecao
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.ferramentas.ui.ferramentas.calculadoras.FtCampoData
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.opendesign.OdDialogo
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdFolhaInferior
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdLinhaInterruptor
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import io.github.andrexagris.opendesign.odClicavel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private fun dao(c: Context) = BancoDados.de(c).tarefas()

/** Cópia local da lista, para o arraste responder na hora; acompanha o banco quando ele muda. */
@Composable
private fun <T> rememberOrdenavel(lista: List<T>): SnapshotStateList<T> {
    val l = remember { mutableStateListOf<T>().apply { addAll(lista) } }
    LaunchedEffect(lista) { if (l.toList() != lista) { l.clear(); l.addAll(lista) } }
    return l
}

/** "hoje 18:30", "amanhã 08:00" ou "12/03 08:00" (com o ano, se for outro). */
internal fun quandoTexto(ms: Long, hoje: LocalDate = LocalDate.now()): String {
    val d = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDateTime()
    val dia = when (d.toLocalDate()) {
        hoje -> "hoje"
        hoje.plusDays(1) -> "amanhã"
        else -> d.format(DateTimeFormatter.ofPattern(if (d.year == hoje.year) "dd/MM" else "dd/MM/yyyy", localeBr))
    }
    return "$dia ${d.format(DateTimeFormatter.ofPattern("HH:mm", localeBr))}"
}

/** Listas de tarefas e de compras, com ordem por arraste e lembrete opcional. */
@Composable
internal fun ListaDeTarefas() {
    val c = LocalContext.current
    val listas by remember { dao(c).observarListas() }.collectAsState(null)
    var aberta by rememberSaveable { mutableStateOf<Long?>(null) }
    val todas = listas ?: return
    val lista = todas.firstOrNull { it.id == aberta }
    // Daqui, e não de dentro da lista: o Desfazer do aviso continua valendo depois de voltar às listas.
    val escopo = rememberCoroutineScope()
    if (lista != null) { BackHandler { aberta = null }; UmaLista(lista, escopo) { aberta = null } } else Listas(todas) { aberta = it }
}

@Composable
private fun Listas(todas: List<ResumoLista>, aoAbrir: (Long) -> Unit) {
    val c = LocalContext.current
    val escopo = rememberCoroutineScope()
    var nova by rememberSaveable { mutableStateOf(false) }
    val itens = rememberOrdenavel(todas)
    if (todas.isEmpty()) FtColuna {
        FtAviso(FtIcones.Checklist, "Nenhuma lista ainda", "Crie uma lista de tarefas, de compras ou do que precisar.")
        OdBotao("Criar lista", { nova = true }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = OdIcones.Somar, navega = true)
    } else FtGradeArrastavel(
        itens, { it.id }, GridCells.Fixed(1), { de, para -> itens.mover(de, para) }, { val ids = itens.map { it.id }; escopo.launch { dao(c).ordenarListas(ids) } },
        Modifier.fillMaxSize(), PaddingValues(horizontal = OdMedidas.gradeMargemCompacta, vertical = OdEspacos.e4), OdEspacos.e2,
        depois = {
            linhaInteira("nova") {
                Column(Modifier.padding(top = OdEspacos.e2), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
                    OdBotao("Nova lista", { nova = true }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = OdIcones.Somar, navega = true)
                    if (todas.size > 1) FtNota("Toque e segure numa lista para mudar a ordem.")
                }
            }
        },
    ) { l, _, seNaoArrastou ->
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(OdRaios.painel)).background(OdTema.cores.superficie).odClicavel({ seNaoArrastou { aoAbrir(l.id) } }, navega = true)
                .heightIn(min = 64.dp).padding(OdEspacos.e4),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OdEspacos.e3),
        ) {
            Column(Modifier.weight(1f)) {
                Text(l.nome, style = OdTema.tipografia.uiMedio, color = OdTema.cores.texto)
                val faltam = l.total - l.feitas
                Text(if (l.total == 0) "Vazia" else if (faltam == 0) "Tudo feito" else "$faltam de ${l.total} por fazer", style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
            }
            Icon(FtIcones.ChevronRight, null, Modifier.size(20.dp), tint = OdTema.cores.texto2)
        }
    }
    if (nova) DialogoNome("Nova lista", "", "Criar", { nova = false }) { n -> nova = false; escopo.launch { aoAbrir(dao(c).criarLista(n)) } }
}

@Composable
private fun DialogoNome(titulo: String, inicial: String, confirmar: String, aoFechar: () -> Unit, aoConfirmar: (String) -> Unit) {
    var nome by rememberSaveable { mutableStateOf(inicial) }
    OdDialogo(titulo, null, confirmar, { nome.trim().takeIf { it.isNotEmpty() }?.let(aoConfirmar) }, aoFechar) {
        FtCampo(nome, { nome = it.take(60) }, "Nome da lista", ajuda = "Por exemplo, Compras da semana")
    }
}

@Composable
private fun UmaLista(lista: ResumoLista, escopo: CoroutineScope, aoSair: () -> Unit) {
    val c = LocalContext.current
    val toasts = LocalToasts.current
    val tarefas by remember(lista.id) { dao(c).observar(lista.id) }.collectAsState(null)
    var texto by rememberSaveable(lista.id) { mutableStateOf("") }
    var editando by rememberSaveable { mutableStateOf<Long?>(null) }
    var dialogo by rememberSaveable { mutableStateOf<String?>(null) }
    val todas = tarefas ?: return
    val fazer = rememberOrdenavel(todas.filter { !it.feita })
    val feitas = todas.filter { it.feita }
    fun adicionar() {
        // Colar várias linhas cria uma tarefa para cada uma.
        val novas = texto.lines().map { it.trim() }.filter { it.isNotEmpty() }
        texto = ""
        if (novas.isNotEmpty()) escopo.launch { novas.forEach { dao(c).adicionar(lista.id, it.take(500)) } }
    }
    fun marcar(t: Tarefa, feita: Boolean) = escopo.launch {
        dao(c).marcar(t.id, feita)
        dao(c).uma(t.id)?.let { Lembretes.agendar(c, it) }
    }
    FtGradeArrastavel(
        fazer, { it.id }, GridCells.Fixed(1), { de, para -> fazer.mover(de, para) }, { val ids = (fazer + feitas).map { it.id }; escopo.launch { dao(c).ordenarTarefas(ids) } },
        Modifier.fillMaxSize(), PaddingValues(horizontal = OdMedidas.gradeMargemCompacta, vertical = OdEspacos.e4), OdEspacos.e2,
        antes = {
            linhaInteira("topo") {
                Column(verticalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OdBotaoIcone(FtIcones.ArrowLeft, "Voltar às listas", aoSair)
                        Text(lista.nome, Modifier.weight(1f), style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto)
                        OdBotaoIcone(FtIcones.Pencil, "Mudar o nome da lista", { dialogo = "nome" }, navega = true)
                        OdBotaoIcone(OdIcones.Lixeira, "Apagar a lista", { dialogo = "apagar" }, navega = true)
                    }
                    FtCampo(texto, { texto = it.take(5000) }, "Adicionar", aoEnviar = ::adicionar,
                        acaoFinal = { OdBotaoIcone(OdIcones.Somar, "Adicionar à lista", ::adicionar, habilitado = texto.isNotBlank()) })
                    if (todas.isEmpty()) FtNota("Escreva um item e toque em +. Cada item pode ter um lembrete.")
                    else if (fazer.size > 1) FtNota("Toque e segure para mudar a ordem.")
                }
            }
        },
        depois = {
            if (feitas.isNotEmpty()) linhaInteira("feitas") {
                Column(verticalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                    FtTituloSecao("Feitas (${feitas.size})")
                    feitas.forEach { t -> LinhaTarefa(t, { marcar(t, false) }, { editando = t.id }) }
                    FtBotoes {
                        OdBotao("Desmarcar todas", { escopo.launch { dao(c).desmarcarTodas(lista.id); dao(c).comLembreteDaLista(lista.id).forEach { Lembretes.agendar(c, it) } } }, Modifier.weight(1f))
                        OdBotao("Apagar feitas", {
                            escopo.launch {
                                val saem = dao(c).feitasDaLista(lista.id)
                                saem.forEach { Lembretes.cancelar(c, it.id) }
                                dao(c).apagarFeitas(lista.id)
                                toasts.mostrar(if (saem.size == 1) "1 item apagado." else "${saem.size} itens apagados.", acao = "Desfazer", aoAgir = { escopo.launch { dao(c).inserirTodas(saem) } }, duracaoMs = 8000)
                            }
                        }, Modifier.weight(1f))
                    }
                }
            }
        },
    ) { t, _, seNaoArrastou -> LinhaTarefa(t, { seNaoArrastou { marcar(t, true) } }, { editando = t.id }) }

    todas.firstOrNull { it.id == editando }?.let { t ->
        EditarTarefa(t, { editando = null }, aoApagar = {
            editando = null
            escopo.launch {
                Lembretes.cancelar(c, t.id); dao(c).apagar(t.id)
                toasts.mostrar("Item apagado.", acao = "Desfazer", aoAgir = { escopo.launch { dao(c).inserirTodas(listOf(t)); Lembretes.agendar(c, t) } }, duracaoMs = 8000)
            }
        }) { nova -> editando = null; escopo.launch { dao(c).atualizar(nova); Lembretes.agendar(c, nova) } }
    }
    when (dialogo) {
        "nome" -> DialogoNome("Nome da lista", lista.nome, "Salvar", { dialogo = null }) { n -> dialogo = null; escopo.launch { dao(c).renomearLista(lista.id, n) } }
        "apagar" -> OdDialogo("Apagar \"${lista.nome}\"?", if (lista.total == 0) "A lista está vazia." else "${if (lista.total == 1) "O item" else "Os ${lista.total} itens"} e os lembretes dela também saem. Não dá para desfazer.", "Apagar", {
            dialogo = null
            escopo.launch { dao(c).comLembreteDaLista(lista.id).forEach { Lembretes.cancelar(c, it.id) }; dao(c).apagarLista(lista.id); aoSair() }
        }, { dialogo = null }, destrutivo = true)
    }
}

@Composable
private fun LinhaTarefa(t: Tarefa, aoMarcar: () -> Unit, aoEditar: () -> Unit) {
    val c = OdTema.cores
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(OdRaios.controle)).background(c.superficie).toggleable(t.feita, role = Role.Checkbox) { aoMarcar() }
            .heightIn(min = 56.dp).padding(start = OdEspacos.e4),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OdEspacos.e3),
    ) {
        Icon(if (t.feita) FtIcones.SquareCheckFilled else FtIcones.Square, null, Modifier.size(22.dp), tint = if (t.feita) c.primaria.texto else c.texto2)
        Column(Modifier.weight(1f).padding(vertical = OdEspacos.e2)) {
            Text(t.texto, style = OdTema.tipografia.ui, color = if (t.feita) c.texto2 else c.texto, textDecoration = if (t.feita) TextDecoration.LineThrough else null)
            if (t.lembrete != null && !t.feita) {
                val passou = t.avisada || t.lembrete < System.currentTimeMillis()
                Text((if (passou) "Avisou " else "Lembrar ") + quandoTexto(t.lembrete), style = OdTema.tipografia.uiPequeno, color = if (passou) c.aviso.texto else c.texto2)
            }
        }
        OdBotaoIcone(FtIcones.Pencil, "Editar ${t.texto.take(40)}", aoEditar, navega = true)
    }
}

@Composable
private fun EditarTarefa(t: Tarefa, aoFechar: () -> Unit, aoApagar: () -> Unit, aoSalvar: (Tarefa) -> Unit) {
    val c = LocalContext.current
    val comNotificacao = rememberComPermissao(Permissao.Notificacoes)
    // Sugestão para lembrete novo: a próxima hora cheia, pelo menos meia hora adiante.
    val antes = remember { t.lembrete?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault()) } }
    val sugestao = remember { LocalDateTime.now().plusMinutes(90).withMinute(0) }
    var texto by rememberSaveable { mutableStateOf(t.texto) }
    var lembrar by rememberSaveable { mutableStateOf(t.lembrete != null) }
    var data by rememberSaveable { mutableStateOf(Datas.escrever((antes ?: sugestao).toLocalDate())) }
    var hora by rememberSaveable { mutableIntStateOf((antes ?: sugestao).let { it.hour * 60 + it.minute }) }
    var relogio by rememberSaveable { mutableStateOf(false) }
    val quando = Datas.ler(data)?.atTime(LocalTime.of(hora / 60, hora % 60))?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli()
    val mudou = quando != t.lembrete
    val passado = lembrar && mudou && quando != null && quando <= System.currentTimeMillis()
    OdFolhaInferior(aoFechar, titulo = "Editar item") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = OdEspacos.e4), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
            FtCampo(texto, { texto = it.take(500) }, "Item")
            OdGrupoConfig(null) { OdLinhaInterruptor("Lembrete", lembrar, { v -> lembrar = v; if (v) comNotificacao { } }, "Uma notificação na hora marcada, mesmo com o app fechado.", FtIcones.Bell) }
            if (lembrar) {
                FtCampoData(data, { data = it }, "Dia")
                OdBotao("Hora: %02d:%02d".format(hora / 60, hora % 60), { relogio = true }, Modifier.fillMaxWidth(), icone = FtIcones.Clock, navega = true)
                if (passado) FtNota("Essa hora já passou. Escolha outra.")
                if (!c.temPermissao(Permissao.Notificacoes)) FtNota("As notificações deste app estão desligadas no Android: sem elas o lembrete não aparece.")
            }
            FtBotoes {
                OdBotao("Apagar", aoApagar, Modifier.weight(1f), icone = OdIcones.Lixeira)
                OdBotao("Salvar", {
                    val l = if (lembrar) quando else null
                    aoSalvar(t.copy(texto = texto.trim(), lembrete = l, avisada = if (l == t.lembrete) t.avisada else false))
                }, Modifier.weight(1f), tipo = OdTipoBotao.Primario, habilitado = texto.isNotBlank() && (!lembrar || quando != null && !passado))
            }
        }
    }
    if (relogio) {
        val estado = rememberTimePickerState(hora / 60, hora % 60, is24Hour = true)
        OdDialogo("Hora do lembrete", null, "Escolher", { hora = estado.hour * 60 + estado.minute; relogio = false }, { relogio = false }) {
            // Com o celular deitado o relógio redondo não cabe na altura: digita a hora.
            if (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 480) TimeInput(estado) else TimePicker(estado)
        }
    }
}
