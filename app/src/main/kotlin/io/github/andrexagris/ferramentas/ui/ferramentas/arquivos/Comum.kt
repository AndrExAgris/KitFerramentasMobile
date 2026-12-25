package io.github.andrexagris.ferramentas.ui.ferramentas.arquivos

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.base.ManterTelaLigada
import io.github.andrexagris.ferramentas.base.arquivos.Arquivo
import io.github.andrexagris.ferramentas.base.arquivos.FalhaArquivo
import io.github.andrexagris.ferramentas.base.arquivos.Imagens
import io.github.andrexagris.ferramentas.base.arquivos.MIME_PDF
import io.github.andrexagris.ferramentas.base.arquivos.Recebidos
import io.github.andrexagris.ferramentas.base.arquivos.SalvarComo
import io.github.andrexagris.ferramentas.base.arquivos.compartilharArquivos
import io.github.andrexagris.ferramentas.base.arquivos.gravarEm
import io.github.andrexagris.ferramentas.base.arquivos.salvarNaPasta
import io.github.andrexagris.ferramentas.base.formatarBytes
import io.github.andrexagris.ferramentas.catalogo.Catalogo
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.componentes.FtAviso
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalAbrirFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.opendesign.OdDialogo
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdFolhaInferior
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaValor
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import io.github.andrexagris.opendesign.OdTipoToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal val SO_PDF = listOf(MIME_PDF)
internal val SO_IMAGEM = listOf("image/")
internal val PDF_E_IMAGEM = listOf(MIME_PDF, "image/")

private fun tiposDoSeletor(aceita: List<String>) = aceita.map { if (it.endsWith("/")) "$it*" else it }.toTypedArray()

/** Abre o seletor de arquivos do Android e entrega a escolha para a sessão. */
@Composable
internal fun rememberEscolher(sessao: SessaoArquivos, aceita: List<String>, varios: Boolean): () -> Unit {
    val um = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) sessao.importar(listOf(u), aceita) }
    val muitos = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { sessao.importar(it, aceita) }
    return { if (varios) muitos.launch(tiposDoSeletor(aceita)) else um.launch(tiposDoSeletor(aceita)) }
}

/**
 * Moldura das ferramentas de arquivos. Mostra, nesta ordem: o trabalho em andamento, o resultado, o convite para escolher
 * um arquivo ou o [conteudo]. O Voltar desfaz um passo de cada vez (cancela, volta do resultado para as opções).
 */
@Composable
internal fun FtTelaArquivos(
    sessao: SessaoArquivos,
    aceita: List<String>,
    varios: Boolean,
    icone: ImageVector,
    titulo: String,
    texto: String,
    escolher: String,
    /** Controles acima do convite (o modo da ferramenta, por exemplo). */
    antes: (@Composable () -> Unit)? = null,
    /** Para a ferramenta que também trabalha com texto compartilhado. */
    aoReceberTexto: ((String) -> Unit)? = null,
    conteudo: @Composable () -> Unit,
) {
    val abrir = rememberEscolher(sessao, aceita, varios)
    LaunchedEffect(Unit) { if (sessao.entradas.isEmpty()) sessao.receber(aceita, comTexto = aoReceberTexto != null)?.let { aoReceberTexto?.invoke(it) } }
    val trabalho = sessao.trabalho
    val resultado = sessao.resultado
    BackHandler(trabalho != null || resultado != null) { if (trabalho != null) sessao.cancelar() else sessao.resultado = null }
    when {
        trabalho != null -> FtTrabalhando(sessao)
        resultado != null -> FtResultadoArquivos(sessao, resultado)
        sessao.entradas.isEmpty() -> FtColuna {
            antes?.invoke()
            FtErroArquivo(sessao)
            FtAviso(icone, titulo, texto)
            OdBotao(escolher, abrir, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = FtIcones.FolderOpen, navega = true)
            FtNota("O arquivo original não muda: o resultado é sempre um arquivo novo. Tudo é feito no aparelho, sem internet.")
        }
        else -> conteudo()
    }
    sessao.pedeSenha?.let { a -> DialogoSenha(a.nome, sessao.senhaErrada, sessao::informarSenha, sessao::desistirDaSenha) }
}

@Composable
internal fun FtErroArquivo(sessao: SessaoArquivos) {
    val e = sessao.erro ?: return
    val c = OdTema.cores
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().border(OdMedidas.bordaFina, c.erro.cor, androidx.compose.foundation.shape.RoundedCornerShape(io.github.andrexagris.opendesign.OdRaios.painel))
            .padding(start = OdEspacos.e4).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        androidx.compose.material3.Icon(OdIcones.Erro, "Erro", tint = c.erro.texto)
        Text(e, Modifier.weight(1f).padding(OdEspacos.e3), style = OdTema.tipografia.ui, color = c.texto)
        OdBotaoIcone(OdIcones.Fechar, "Fechar o aviso", { sessao.erro = null })
    }
}

@Composable
internal fun FtTrabalhando(sessao: SessaoArquivos) {
    ManterTelaLigada()
    val c = OdTema.cores
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(OdEspacos.e6), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(OdEspacos.e4, Alignment.CenterVertically),
    ) {
        Text("${sessao.trabalho ?: ""}…", style = OdTema.tipografia.uiSubtitulo, color = c.texto, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        val a = sessao.andamento
        if (a != null && a.second > 1) {
            LinearProgressIndicator(progress = { a.first.toFloat() / a.second }, modifier = Modifier.fillMaxWidth(), color = c.primaria.cor, trackColor = c.superficieSutil)
            Text("${a.first} de ${a.second}", style = OdTema.tipografia.ui, color = c.texto2)
        } else CircularProgressIndicator(color = c.primaria.cor)
        OdBotao("Cancelar", { sessao.cancelar() }, tipo = OdTipoBotao.Contornado)
    }
}

/** Pede a senha de um PDF protegido que a pessoa escolheu. */
@Composable
private fun DialogoSenha(nome: String, errada: Boolean, aoInformar: (String) -> Unit, aoDesistir: () -> Unit) {
    var senha by remember(nome) { mutableStateOf("") }
    OdDialogo("Qual é a senha do PDF?", "\"$nome\" está protegido. A senha serve só para abrir agora e não fica guardada.", "Abrir", { if (senha.isNotEmpty()) aoInformar(senha) }, aoDesistir) {
        CampoSenha(senha, { senha = it }, "Senha do PDF", erro = if (errada) "Senha errada. Tente de novo." else null)
    }
}

@Composable
internal fun CampoSenha(valor: String, aoMudar: (String) -> Unit, rotulo: String, erro: String? = null, ajuda: String? = null) {
    var visivel by rememberSaveable { mutableStateOf(false) }
    androidx.compose.material3.OutlinedTextField(
        valor, aoMudar, Modifier.fillMaxWidth(), label = { Text(rotulo) }, singleLine = true, isError = erro != null,
        supportingText = (erro ?: ajuda)?.let { { Text(it) } },
        visualTransformation = if (visivel) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
        trailingIcon = { OdBotaoIcone(if (visivel) FtIcones.EyeOff else FtIcones.Eye, if (visivel) "Esconder a senha" else "Mostrar a senha", { visivel = !visivel }) },
        shape = androidx.compose.foundation.shape.RoundedCornerShape(io.github.andrexagris.opendesign.OdRaios.controle),
    )
}

// ---------------------------------------------------------------- Resultado

@Composable
internal fun FtResultadoArquivos(sessao: SessaoArquivos, r: Resultado) {
    val c = LocalContext.current
    val toasts = LocalToasts.current
    val escopo = rememberCoroutineScope()
    var continuar by remember { mutableStateOf(false) }
    var salvando by remember { mutableStateOf(false) }
    fun salvar(acao: suspend () -> String) {
        salvando = true
        escopo.launch {
            try { toasts.mostrar(acao()) } catch (x: FalhaArquivo) { toasts.mostrar(x.message!!, OdTipoToast.Erro) } finally { salvando = false }
        }
    }
    val salvarUm = rememberLauncherForActivityResult(SalvarComo()) { u ->
        if (u != null) salvar { gravarEm(c, u) { s -> r.arquivos[0].file.inputStream().use { it.copyTo(s) } }; "Arquivo salvo." }
    }
    val salvarVarios = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { u ->
        if (u != null) salvar { "${salvarNaPasta(c, u, r.arquivos)} arquivos salvos." }
    }
    FtColuna {
        FtPainel(titulo = r.titulo) {
            if (r.arquivos.size == 1) Previa(r.arquivos[0])
            val total = r.arquivos.sumOf { it.tamanho }
            Text(
                if (r.arquivos.size == 1) r.arquivos[0].nome else "${r.arquivos.size} arquivos",
                style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(if (r.bytesAntes != null) compararTamanhos(r.bytesAntes, total) else formatarBytes(total), style = OdTema.tipografia.ui, color = OdTema.cores.texto2)
        }
        if (r.nota != null) FtNota(r.nota)
        OdBotao(if (r.arquivos.size == 1) "Salvar" else "Salvar numa pasta", {
            if (r.arquivos.size == 1) salvarUm.launch(r.arquivos[0].mime to r.arquivos[0].nome) else salvarVarios.launch(null)
        }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = FtIcones.DeviceFloppy, carregando = salvando, navega = true)
        FtBotoes {
            OdBotao("Compartilhar", { compartilharArquivos(c, r.arquivos) }, Modifier.weight(1f), icone = FtIcones.Share, navega = true)
            OdBotao("Voltar às opções", { sessao.resultado = null }, Modifier.weight(1f))
        }
        OdBotao("Usar em outra ferramenta", { continuar = true }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Terciario, navega = true)
        if (r.arquivos.size > 1) OdGrupoConfig("Arquivos") {
            r.arquivos.take(100).forEach { OdLinhaConfig(it.nome, descricao = formatarBytes(it.tamanho)) }
            if (r.arquivos.size > 100) OdLinhaConfig("e mais ${r.arquivos.size - 100}")
        }
    }
    if (continuar) OdFolhaInferior({ continuar = false }, titulo = "Usar em outra ferramenta") {
        FerramentasPara(r.arquivos) { continuar = false }
    }
}

/** Ferramentas que aceitam os [arquivos]; tocar entrega os arquivos e abre a ferramenta. */
@Composable
internal fun FerramentasPara(arquivos: List<Arquivo>, rolar: Boolean = true, aoAbrir: () -> Unit = {}) {
    val abrir = LocalAbrirFerramenta.current
    val pdf = arquivos.any { it.pdf }; val imagem = arquivos.any { it.imagem }
    val ids = listOfNotNull(
        "arquivos.organizar".takeIf { pdf }, "arquivos.assinar".takeIf { pdf }, "arquivos.converter", "arquivos.reduzir", "arquivos.proteger", "arquivos.extrair",
        "camera.ocr".takeIf { imagem },
    )
    Column((if (rolar) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(bottom = OdEspacos.e4)) {
        OdGrupoConfig(null) {
            ids.mapNotNull { Catalogo.porId(it) }.forEach { f ->
                OdLinhaValor(f.nome, null, { Recebidos.pacote.value = Recebidos.Pacote(arquivos); aoAbrir(); abrir(f.id) }, descricao = f.descricao, icone = f.icone)
            }
        }
    }
}

/** A imagem, ou a primeira página do PDF, para conferir antes de salvar. */
@Composable
internal fun Previa(a: Arquivo, modifier: Modifier = Modifier) {
    val c = LocalContext.current
    val b by produceState<android.graphics.Bitmap?>(null, a.file) {
        value = withContext(Dispatchers.IO) {
            runCatching { if (a.pdf) io.github.andrexagris.ferramentas.base.arquivos.LeitorPaginas.abrir(a.file).use { it.desenhar(0, 720) } else Imagens.abrir(c, a.file, maxLado = 1080) }.getOrNull()
        }
    }
    b?.let {
        Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Image(it.asImageBitmap(), if (a.pdf) "Primeira página" else "Prévia da imagem", Modifier.heightIn(max = 260.dp).border(OdMedidas.bordaFina, OdTema.cores.borda), contentScale = ContentScale.Fit)
        }
    }
}

/** Os arquivos escolhidos, com o tamanho e um botão para tirar cada um. */
@Composable
internal fun FtEntradas(sessao: SessaoArquivos, titulo: String? = null) {
    OdGrupoConfig(titulo ?: if (sessao.entradas.size == 1) "Arquivo" else "${sessao.entradas.size} arquivos") {
        sessao.entradas.toList().forEach { a ->
            OdLinhaConfig(a.nome, descricao = formatarBytes(a.tamanho), icone = if (a.pdf) FtIcones.FileTypePdf else FtIcones.Photo) {
                OdBotaoIcone(OdIcones.Fechar, "Tirar ${a.nome}", { sessao.tirar(a) })
            }
        }
    }
}
