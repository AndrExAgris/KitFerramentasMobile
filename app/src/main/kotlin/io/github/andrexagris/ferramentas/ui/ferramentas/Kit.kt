package io.github.andrexagris.ferramentas.ui.ferramentas

import io.github.andrexagris.ferramentas.base.semFolga
import androidx.compose.ui.unit.sp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.catalogo.Disponibilidade
import io.github.andrexagris.ferramentas.catalogo.disponivel
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import io.github.andrexagris.opendesign.OdToasts

/** Toasts da tela atual, para as ferramentas mostrarem "Medição salva." sem passar parâmetro. */
val LocalToasts = compositionLocalOf<OdToasts> { error("Sem toasts") }

/** Coluna padrão de uma ferramenta: rola, tem as margens da grade e espaço entre os blocos. */
@Composable
fun FtColuna(modifier: Modifier = Modifier, rolar: Boolean = true, conteudo: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxSize().then(if (rolar) Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .padding(horizontal = OdMedidas.gradeMargemCompacta, vertical = OdEspacos.e4),
        verticalArrangement = Arrangement.spacedBy(OdEspacos.e4),
        content = conteudo,
    )
}

/** Painel (superfície container, sem contorno, como o painel do Open Design 2.0) para agrupar uma leitura grande, um gráfico ou um instrumento. */
@Composable
fun FtPainel(modifier: Modifier = Modifier, titulo: String? = null, conteudo: @Composable ColumnScope.() -> Unit) {
    val c = OdTema.cores
    val forma = RoundedCornerShape(OdRaios.painel)
    Column(
        modifier.fillMaxWidth().background(c.superficie, forma).padding(OdEspacos.e4),
        verticalArrangement = Arrangement.spacedBy(OdEspacos.e3),
    ) {
        if (titulo != null) Text(titulo, style = OdTema.tipografia.labelLg, color = c.texto2)
        conteudo()
    }
}

/**
 * Leitura alinhada à esquerda, com a largura natural do número. OdLeitura reserva um dígito inteiro para a vírgula e
 * alinha à direita, então "31,2" começava deslocado da margem. Use OdLeitura quando o número precisa ficar centralizado e parado.
 */
@Composable
fun FtLeitura(valor: String, modifier: Modifier = Modifier, unidade: String? = null, tamanho: io.github.andrexagris.opendesign.OdTamanhoLeitura = io.github.andrexagris.opendesign.OdTamanhoLeitura.Padrao) {
    val t = OdTema.tipografia
    // Sem leitura ainda: traço discreto. No tamanho de destaque ele virava uma barra branca que parecia defeito.
    val vazio = valor == "—"
    val estilo = if (vazio) t.leituraPequena else when (tamanho) {
        io.github.andrexagris.opendesign.OdTamanhoLeitura.Destaque -> t.leituraDestaque
        io.github.andrexagris.opendesign.OdTamanhoLeitura.Padrao -> t.leitura
        io.github.andrexagris.opendesign.OdTamanhoLeitura.Pequena -> t.leituraPequena
    }
    val falado = if (vazio) "Sem leitura" else listOfNotNull(valor.replace('−', '-'), unidade).joinToString(" ")
    Row(modifier.clearAndSetSemantics { contentDescription = falado }, horizontalArrangement = Arrangement.spacedBy(OdEspacos.e1)) {
        Text(valor.semFolga(), style = estilo, color = if (vazio) OdTema.cores.texto2 else OdTema.cores.texto, maxLines = 1, softWrap = false, modifier = Modifier.alignByBaseline())
        if (unidade != null) Text(unidade, style = estilo.copy(fontSize = maxOf(estilo.fontSize.value / 2, t.uiPequeno.fontSize.value).sp, fontWeight = FontWeight.Medium, fontFeatureSettings = null),
            color = OdTema.cores.texto2, modifier = Modifier.alignByBaseline().weight(1f, fill = false))
    }
}

/** Cartão de leitura com FtLeitura: rótulo, valor e uma frase que explica o valor. */
@Composable
fun FtCartaoLeitura(rotulo: String, valor: String, unidade: String? = null, detalhe: String? = null, icone: ImageVector? = null, chip: (@Composable () -> Unit)? = null) {
    val c = OdTema.cores
    Column(Modifier.fillMaxWidth().background(c.superficie, RoundedCornerShape(OdRaios.painel)).padding(OdEspacos.e4), verticalArrangement = Arrangement.spacedBy(OdEspacos.e1)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
            if (icone != null) Icon(icone, null, Modifier.size(16.dp), tint = c.texto2)
            Text(rotulo, style = OdTema.tipografia.uiPequeno.copy(fontWeight = FontWeight.Medium), color = c.texto2, maxLines = 1, modifier = Modifier.weight(1f))
            chip?.invoke()
        }
        FtLeitura(valor, unidade = unidade)
        if (detalhe != null) Text(detalhe, style = OdTema.tipografia.uiPequeno, color = c.texto2)
    }
}

/** Lista de pares rótulo/valor (informações técnicas), no estilo das linhas de configuração. */
@Composable
fun FtInfos(titulo: String?, itens: List<Pair<String, String?>>, icone: ImageVector? = null) {
    val visiveis = itens.filter { it.second != null }
    if (visiveis.isEmpty()) return
    OdGrupoConfig(titulo) {
        visiveis.forEach { (r, v) ->
            OdLinhaConfig(r, icone = icone) {
                Text(v!!, style = OdTema.tipografia.ui.copy(fontFeatureSettings = "tnum"), color = OdTema.cores.texto, textAlign = TextAlign.End, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** Texto de ajuda discreto (como usar, limitações). */
@Composable
fun FtNota(texto: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = OdEspacos.e1), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
        Icon(OdIcones.Info, null, Modifier.size(16.dp).padding(top = 2.dp), tint = OdTema.cores.texto2)
        Text(texto, style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
    }
}

/** Campo de texto do Open Design (Material 3 com as cores e fontes do tema). */
@Composable
fun FtCampo(
    valor: String,
    aoMudar: (String) -> Unit,
    rotulo: String,
    modifier: Modifier = Modifier,
    numerico: Boolean = false,
    sufixo: String? = null,
    linhas: Int = 1,
    erro: String? = null,
    acaoFinal: (@Composable () -> Unit)? = null,
    /** Tecla do teclado para o caso (endereço, e-mail…). Sem isto: decimal se numerico, texto comum se não. */
    teclado: KeyboardType? = null,
    /** O que a tecla "Ir" do teclado faz (procurar, testar). Ela também fecha o teclado. */
    aoEnviar: (() -> Unit)? = null,
    ajuda: String? = null,
) {
    val foco = androidx.compose.ui.platform.LocalFocusManager.current
    val texto = erro ?: ajuda
    OutlinedTextField(
        valor, aoMudar, modifier.fillMaxWidth(),
        label = { Text(rotulo) },
        singleLine = linhas == 1, minLines = linhas,
        suffix = sufixo?.let { { Text(it) } },
        isError = erro != null,
        supportingText = texto?.let { { Text(it) } },
        trailingIcon = acaoFinal,
        shape = RoundedCornerShape(OdRaios.controle),
        textStyle = OdTema.tipografia.ui.copy(fontSize = OdTema.tipografia.uiSubtitulo.fontSize),
        keyboardOptions = KeyboardOptions(
            keyboardType = teclado ?: if (numerico) KeyboardType.Decimal else KeyboardType.Unspecified,
            imeAction = if (aoEnviar != null) androidx.compose.ui.text.input.ImeAction.Go else androidx.compose.ui.text.input.ImeAction.Unspecified,
            // Endereço não tem maiúscula automática nem correção: "Google.com " atrapalhava mais do que ajudava.
            autoCorrectEnabled = if (teclado == KeyboardType.Uri || teclado == KeyboardType.Ascii) false else null,
        ),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onGo = { foco.clearFocus(); aoEnviar?.invoke() }),
    )
}

/** Converte texto digitado ("1,5" ou "1.5") em número. */
fun String.numero(): Double? = trim().replace(',', '.').toDoubleOrNull()

/** Botão Iniciar/Parar para medições. */
@Composable
fun FtBotaoMedir(medindo: Boolean, aoMudar: (Boolean) -> Unit, modifier: Modifier = Modifier, iniciar: String = "Iniciar medição", parar: String = "Parar") {
    OdBotao(
        if (medindo) parar else iniciar, { aoMudar(!medindo) }, modifier.fillMaxWidth(),
        tipo = if (medindo) OdTipoBotao.Secundario else OdTipoBotao.Primario,
        icone = if (medindo) OdIcones.Parar else OdIcones.Iniciar,
    )
}

/** Campo de endereço (site ou IP): teclado de link, sem correção, e a tecla "Ir" começa. Aceita um link colado inteiro. */
@Composable
fun FtCampoEndereco(valor: String, aoMudar: (String) -> Unit, modifier: Modifier = Modifier, rotulo: String = "Site ou IP", erro: String? = null, aoEnviar: () -> Unit) {
    val invalido = valor.isNotBlank() && io.github.andrexagris.ferramentas.logica.limparEndereco(valor) == null
    FtCampo(valor, aoMudar, rotulo, modifier, teclado = KeyboardType.Uri, aoEnviar = aoEnviar, erro = erro ?: if (invalido) "Endereço inválido. Exemplos: google.com, 192.168.0.1." else null)
}

/** "Ver também": ferramentas parentes a um toque, só as que funcionam neste aparelho. */
@Composable
fun FtVerTambem(vararg ids: String) {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as? io.github.andrexagris.ferramentas.FerramentasApp
    val abrir = LocalAbrirFerramenta.current
    val disponiveis = app?.disponibilidade?.collectAsState()?.value.orEmpty()
    val lista = ids.mapNotNull { io.github.andrexagris.ferramentas.catalogo.Catalogo.porId(it) }.filter { (disponiveis[it.id] ?: Disponibilidade.Disponivel).disponivel }
    if (lista.isEmpty()) return
    OdGrupoConfig("Ver também") {
        lista.forEach { f -> io.github.andrexagris.opendesign.OdLinhaValor(f.nome, null, { abrir(f.id) }, icone = f.icone) }
    }
}

/** Campos lado a lado que dividem a largura. */
@Composable
fun FtLado(conteudo: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2), content = conteudo)
}

/** O weight de [FtBotoes]: só marca quem divide a largura; a conta é da própria fileira. */
private object EscopoBotoes : RowScope {
    override fun Modifier.weight(weight: Float, fill: Boolean) = layoutId(weight)
    override fun Modifier.align(alignment: Alignment.Vertical) = this
    override fun Modifier.alignBy(alignmentLine: androidx.compose.ui.layout.HorizontalAlignmentLine) = this
    override fun Modifier.alignBy(alignmentLineBlock: (androidx.compose.ui.layout.Measured) -> Int) = this
    override fun Modifier.alignByBaseline() = this
}

/**
 * Fileira de botões que dividem a largura. Se algum texto não couber (letra grande, tela estreita), passa para duas
 * colunas ou uma, em vez de cortar o texto.
 */
@Composable
fun FtBotoes(conteudo: @Composable RowScope.() -> Unit) {
    Layout({ EscopoBotoes.conteudo() }, Modifier.fillMaxWidth()) { ms, limite ->
        if (ms.isEmpty()) return@Layout layout(limite.minWidth, 0) {}
        val esp = OdEspacos.e2.roundToPx()
        val w = limite.maxWidth
        val pesos = ms.map { it.layoutId as? Float ?: 0f }
        val quer = ms.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        fun larguras(l: List<Int>): List<Int> {
            val soma = l.sumOf { pesos[it].toDouble() }
            val livre = w - esp * (l.size - 1) - l.filter { pesos[it] == 0f }.sumOf { quer[it] }
            return l.map { if (pesos[it] == 0f) quer[it] else (livre * pesos[it] / soma).toInt().coerceAtLeast(0) }
        }
        fun cabe(l: List<Int>) = larguras(l).let { ls -> l.indices.all { ls[it] >= quer[l[it]] } && ls.sum() + esp * (l.size - 1) <= w }
        val todos = ms.indices.toList()
        val fileiras = when {
            cabe(todos) -> listOf(todos)
            ms.size > 2 && todos.chunked(2).all(::cabe) -> todos.chunked(2)
            else -> todos.map { listOf(it) }
        }
        val postos = fileiras.map { l -> larguras(l).mapIndexed { k, x -> val r = x.coerceIn(0, w); ms[l[k]].measure(if (pesos[l[k]] > 0f) Constraints(minWidth = r, maxWidth = r) else Constraints(maxWidth = r)) } }
        val altos = postos.map { l -> l.maxOf { it.height } }
        layout(w, altos.sum() + esp * (postos.size - 1)) {
            var y = 0
            postos.forEachIndexed { i, l -> var x = 0; l.forEach { p -> p.placeRelative(x, y); x += p.width + esp }; y += altos[i] + esp }
        }
    }
}

/** Deslizante com rótulo e valor à direita. */
@Composable
fun FtDeslizante(rotulo: String, valor: Float, aoMudar: (Float) -> Unit, faixa: ClosedFloatingPointRange<Float>, texto: String, passos: Int = 0) {
    val c = OdTema.cores
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(rotulo, style = OdTema.tipografia.uiMedio, color = c.texto, modifier = Modifier.weight(1f))
            Text(texto, style = OdTema.tipografia.ui.copy(fontFeatureSettings = "tnum"), color = c.texto2)
        }
        Slider(
            valor, aoMudar, valueRange = faixa, steps = passos,
            colors = SliderDefaults.colors(thumbColor = c.primaria.cor, activeTrackColor = c.primaria.cor, inactiveTrackColor = c.superficieSutil),
            modifier = Modifier.semantics { contentDescription = "$rotulo: $texto" },
        )
    }
}

/** Gráfico de barras simples (rótulo, valor), horizontal, para listas como uso por app. */
@Composable
fun FtBarra(rotulo: String, valor: Float, maximo: Float, texto: String, icone: (@Composable () -> Unit)? = null) {
    val c = OdTema.cores
    Column(Modifier.fillMaxWidth().padding(vertical = OdEspacos.e1), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
            icone?.invoke()
            Text(rotulo, style = OdTema.tipografia.uiMedio, color = c.texto, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(texto, style = OdTema.tipografia.ui.copy(fontFeatureSettings = "tnum"), color = c.texto2)
        }
        Box(Modifier.fillMaxWidth().height(6.dp).background(c.superficieSutil, RoundedCornerShape(3.dp))) {
            Box(Modifier.fillMaxWidth((valor / maximo).coerceIn(0f, 1f)).height(6.dp).background(c.secundaria.cor, RoundedCornerShape(3.dp)))
        }
    }
}

/** Aviso quando o volume de mídia está no zero: os sons das ferramentas saem por ele. */
@Composable
fun FtAvisoVolume(ativo: Boolean = true) {
    val c = androidx.compose.ui.platform.LocalContext.current
    val zerado by androidx.compose.runtime.produceState(false, ativo) {
        while (ativo) { value = io.github.andrexagris.ferramentas.base.Sons.volumeZerado(c); kotlinx.coroutines.delay(1000) }
        value = false
    }
    if (zerado) FtNota("O volume de mídia está no zero. Aumente pelos botões de volume para ouvir o som.")
}

/** Aviso enquanto o microfone está em uso por outro app ou numa ligação; a medição volta sozinha. */
@Composable
fun FtAvisoMicrofone() {
    val ocupado by io.github.andrexagris.ferramentas.base.microfoneOcupado.collectAsState()
    if (ocupado) io.github.andrexagris.opendesign.OdEstadoRecurso(io.github.andrexagris.opendesign.OdTipoEstado.Indisponivel, "Microfone ocupado",
        "Outro app ou uma ligação está usando o microfone. A medição volta sozinha quando ele for liberado.")
}

/**
 * Interruptor "Continuar com o app fechado" de uma fonte de coleta (ChavesColeta). Ao mudar, grava e
 * liga ou para o ServicoColeta. Com o app fechado nada coleta sem isto.
 */
@Composable
fun FtColetaFechado(chave: String, descricao: String) {
    val c = androidx.compose.ui.platform.LocalContext.current
    val ligado by io.github.andrexagris.ferramentas.dados.rememberAjusteBool(chave, false)
    val escopo = androidx.compose.runtime.rememberCoroutineScope()
    val comNotificacao = io.github.andrexagris.ferramentas.base.rememberComPermissao(io.github.andrexagris.ferramentas.catalogo.Permissao.Notificacoes)
    OdGrupoConfig(null) {
        io.github.andrexagris.opendesign.OdLinhaInterruptor("Continuar com o app fechado", ligado, { v ->
            val gravar = {
                escopo.launch {
                    io.github.andrexagris.ferramentas.dados.Ajustes.definirBool(c, chave, v)
                    io.github.andrexagris.ferramentas.servicos.ServicoColeta.atualizar(c)
                }
            }
            if (v) comNotificacao { gravar() } else gravar()
        }, descricao)
    }
}

/** Botão "Como é a conta" que abre uma folha com a explicação (contas e estimativas). */
@Composable
fun FtComoCalcula(titulo: String, texto: String, rotulo: String = "Como é a conta") {
    var aberta by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    OdBotao(rotulo, { aberta = true }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Terciario, icone = OdIcones.Info, navega = true)
    if (aberta) io.github.andrexagris.opendesign.OdFolhaInferior({ aberta = false }, titulo = titulo) {
        Text(
            texto, style = OdTema.tipografia.ui, color = OdTema.cores.texto,
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = OdEspacos.e4).padding(bottom = OdEspacos.e6),
        )
    }
}

/** Resultado com rótulo, valor grande e um toque para copiar o valor. */
@Composable
fun FtResultado(rotulo: String, valor: String, modifier: Modifier = Modifier, detalhe: String? = null, copiar: String? = valor) {
    val c = androidx.compose.ui.platform.LocalContext.current
    val toasts = LocalToasts.current
    val cores = OdTema.cores
    val forma = RoundedCornerShape(OdRaios.painel)
    Column(
        modifier.fillMaxWidth().background(cores.superficie, forma).border(OdMedidas.bordaFina, cores.borda, forma)
            .then(if (copiar != null) Modifier.clickable(onClickLabel = "Copiar $rotulo", role = androidx.compose.ui.semantics.Role.Button) { io.github.andrexagris.ferramentas.base.copiarTexto(c, copiar); toasts.mostrar("Copiado.") } else Modifier)
            .padding(OdEspacos.e4),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(rotulo, style = OdTema.tipografia.uiPequeno.copy(fontWeight = FontWeight.SemiBold), color = cores.texto2)
        Text(valor, style = OdTema.tipografia.leitura.copy(fontFeatureSettings = "tnum"), color = cores.texto)
        if (detalhe != null) Text(detalhe, style = OdTema.tipografia.uiPequeno, color = cores.texto2)
    }
}

/** Linha com caixa de marcar (escolha múltipla), com a marca em ícone e o estado falado pelo leitor de tela. */
@Composable
fun FtLinhaMarcar(titulo: String, marcada: Boolean, aoMudar: (Boolean) -> Unit, descricao: String? = null) {
    OdLinhaConfig(
        titulo,
        Modifier.toggleableCaixa(marcada, aoMudar),
        descricao = descricao,
    ) {
        Icon(
            if (marcada) io.github.andrexagris.ferramentas.ui.FtIcones.SquareCheckFilled else io.github.andrexagris.ferramentas.ui.FtIcones.Square, null,
            Modifier.size(22.dp), tint = if (marcada) OdTema.cores.primaria.texto else OdTema.cores.texto2,
        )
    }
}

private fun Modifier.toggleableCaixa(marcada: Boolean, aoMudar: (Boolean) -> Unit): Modifier =
    this.then(Modifier.toggleable(value = marcada, role = androidx.compose.ui.semantics.Role.Checkbox, onValueChange = aoMudar))

/** Título de seção dentro de uma ferramenta. */
@Composable
fun FtTituloSecao(texto: String) {
    Text(
        texto, style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto,
        modifier = Modifier.padding(top = OdEspacos.e2).semantics { heading() },
    )
}
