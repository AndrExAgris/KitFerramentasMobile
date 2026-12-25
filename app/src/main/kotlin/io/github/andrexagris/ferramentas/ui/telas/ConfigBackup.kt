package io.github.andrexagris.ferramentas.ui.telas

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andrexagris.ferramentas.base.arquivos.FalhaArquivo
import io.github.andrexagris.ferramentas.base.arquivos.SalvarComo
import io.github.andrexagris.ferramentas.base.arquivos.gravarEm
import io.github.andrexagris.ferramentas.base.formatarDataHora
import io.github.andrexagris.ferramentas.dados.Ajustes
import io.github.andrexagris.ferramentas.dados.Backup
import io.github.andrexagris.ferramentas.servicos.ChavesPeriodicas
import io.github.andrexagris.ferramentas.servicos.Lembretes
import io.github.andrexagris.ferramentas.servicos.ServicoColeta
import io.github.andrexagris.ferramentas.servicos.TrabalhoPeriodico
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.opendesign.OdDialogo
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaValor
import io.github.andrexagris.opendesign.OdTipoToast
import io.github.andrexagris.opendesign.OdToasts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Depois de trocar os dados, alarmes e serviços voltam a valer conforme os ajustes que entraram. */
private suspend fun religar(c: Context) {
    runCatching { Lembretes.reagendarTodos(c) }
    if (listOf(ChavesPeriodicas.HISTORICO_PRESSAO, ChavesPeriodicas.APP_NOVO, ChavesPeriodicas.HOSTS).any { Ajustes.bool(c, it, false) }) TrabalhoPeriodico.agendar(c)
    ServicoColeta.atualizar(c)
}

/** O backup em andamento e o arquivo lido: girar a tela não interrompe nem perde a pergunta. */
internal class SessaoBackup(private val app: Application) : AndroidViewModel(app) {
    var ocupado by mutableStateOf<String?>(null)
        private set
    var lido by mutableStateOf<Backup.Lido?>(null)
    var aviso by mutableStateOf<Pair<String, OdTipoToast>?>(null)
    /** Muda quando os dados foram trocados: a tela recria a Activity para tema e telas lerem de novo. */
    var trocou by mutableStateOf(false)

    private fun fazer(titulo: String, acao: suspend () -> Unit) {
        if (ocupado != null) return
        ocupado = titulo
        viewModelScope.launch {
            try { withContext(NonCancellable + Dispatchers.IO) { acao() } } catch (x: FalhaArquivo) { aviso = x.message!! to OdTipoToast.Erro } catch (x: Backup.BackupInvalido) { aviso = x.message!! to OdTipoToast.Erro } catch (x: Exception) {
                android.util.Log.w("Ferramentas", titulo, x)
                aviso = "Não deu certo. Os dados atuais continuam aqui." to OdTipoToast.Erro
            } finally { ocupado = null }
        }
    }

    fun salvar(u: Uri) = fazer("Salvando…") { gravarEm(app, u) { Backup.gravar(app, it) }; aviso = "Backup salvo." to OdTipoToast.Sucesso }
    fun ler(u: Uri) = fazer("Lendo…") { lido = Backup.ler(app, app.contentResolver.openInputStream(u) ?: throw Backup.BackupInvalido("Não deu para abrir o arquivo.")) }
    fun restaurar(l: Backup.Lido) = fazer("Restaurando…") { Backup.restaurar(app, l); religar(app); trocou = true; aviso = "Backup restaurado." to OdTipoToast.Sucesso }
    fun desfazer() = fazer("Restaurando…") { Backup.desfazer(app); religar(app); trocou = true; aviso = "Os dados de antes voltaram." to OdTipoToast.Sucesso }
}

/** Mais > Backup: salvar e restaurar tudo num arquivo só. */
@Composable
fun ConfigBackup(toasts: OdToasts) {
    val c = LocalContext.current
    val atividade = LocalActivity.current
    val s: SessaoBackup = viewModel()
    val ocupado = s.ocupado
    var desfazer by rememberSaveable { mutableStateOf(false) }
    val temAnterior = remember(ocupado) { Backup.temAnterior(c) }
    var recriando by remember { mutableStateOf(false) }
    LaunchedEffect(s.trocou, s.aviso) {
        if (s.trocou) { recriando = true; s.trocou = false; atividade?.recreate() }
        else if (!recriando) s.aviso?.let { (t, tipo) -> toasts.mostrar(t, tipo); s.aviso = null }
    }
    val salvar = rememberLauncherForActivityResult(SalvarComo()) { u -> if (u != null) s.salvar(u) }
    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u -> if (u != null) s.ler(u) }
    OdGrupoConfig("Backup") {
        OdLinhaValor("Fazer backup", null, { salvar.launch("application/zip" to "ferramentas-backup-${java.time.LocalDate.now()}.zip") },
            descricao = "Um arquivo com ajustes, favoritos, calibrações, medições, notas, tarefas, trajetos e assinaturas. Os mapas baixados não entram.", icone = FtIcones.DeviceFloppy)
        OdLinhaValor("Restaurar backup", null, { abrir.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed")) },
            descricao = "Mostra o que há no arquivo antes de trocar.", icone = FtIcones.FileImport)
        if (temAnterior) OdLinhaValor("Desfazer a última restauração", null, { desfazer = true }, descricao = "Volta os dados que estavam aqui antes.", icone = FtIcones.ArrowBackUp)
        OdLinhaConfig(ocupado ?: "O arquivo não tem senha", descricao = if (ocupado == null) "Ele guarda suas notas e assinaturas: salve num lugar só seu." else "Não feche o app.")
    }
    s.lido?.let { l ->
        val r = l.resumo
        fun parte(n: Int, um: String, varios: String) = if (n > 0) "$n ${if (n == 1) um else varios}" else null
        val conteudo = listOfNotNull(parte(r.ajustes, "ajuste", "ajustes"), parte(r.itens, "item salvo", "itens salvos"), parte(r.tarefas, "tarefa", "tarefas"), parte(r.trajetos, "trajeto", "trajetos"), parte(r.assinaturas, "assinatura", "assinaturas"))
        OdDialogo("Restaurar este backup?", "Feito em ${formatarDataHora(r.criado)}${if (r.aparelho.isNotBlank()) " no ${r.aparelho}" else ""}. Tem ${conteudo.joinToString(", ").ifEmpty { "só dados vazios" }}.\n\nEle substitui os dados atuais do app. Dá para desfazer depois, aqui mesmo.",
            "Restaurar", { s.lido = null; s.restaurar(l) }, { s.lido = null })
    }
    if (desfazer) OdDialogo("Desfazer a restauração?", "Os dados voltam a ser os de antes. O que mudou desde a restauração se perde.", "Desfazer", { desfazer = false; s.desfazer() }, { desfazer = false }, destrutivo = true)
}
