package io.github.andrexagris.ferramentas.ui.telas

import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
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

/** Mais > Backup: salvar e restaurar tudo num arquivo só. */
@Composable
fun ConfigBackup(toasts: OdToasts) {
    val c = LocalContext.current
    val atividade = LocalActivity.current
    val escopo = rememberCoroutineScope()
    var ocupado by remember { mutableStateOf<String?>(null) }
    var lido by remember { mutableStateOf<Backup.Lido?>(null) }
    var desfazer by remember { mutableStateOf(false) }
    val temAnterior = remember { Backup.temAnterior(c) }
    fun fazer(titulo: String, acao: suspend () -> Unit) {
        if (ocupado != null) return
        ocupado = titulo
        escopo.launch {
            try { acao() } catch (x: FalhaArquivo) { toasts.mostrar(x.message!!, OdTipoToast.Erro) } catch (x: Backup.BackupInvalido) { toasts.mostrar(x.message!!, OdTipoToast.Erro) } catch (x: kotlinx.coroutines.CancellationException) { throw x } catch (x: Exception) {
                android.util.Log.w("Ferramentas", titulo, x)
                toasts.mostrar("Não deu certo. Nada foi trocado.", OdTipoToast.Erro)
            } finally { ocupado = null }
        }
    }
    /** Sair da tela no meio não pode deixar os dados trocados pela metade. */
    fun trocar(acao: suspend () -> Unit) = fazer("Restaurando…") {
        withContext(NonCancellable + Dispatchers.IO) { acao(); religar(c.applicationContext) }
        // Tema e telas leem os ajustes ao abrir.
        atividade?.recreate()
    }
    val salvar = rememberLauncherForActivityResult(SalvarComo()) { u ->
        if (u != null) fazer("Salvando…") { gravarEm(c, u) { Backup.gravar(c, it) }; toasts.mostrar("Backup salvo.") }
    }
    val abrir = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) fazer("Lendo…") { lido = withContext(Dispatchers.IO) { Backup.ler(c, c.contentResolver.openInputStream(u) ?: throw Backup.BackupInvalido("Não deu para abrir o arquivo.")) } }
    }
    OdGrupoConfig("Backup") {
        OdLinhaValor("Fazer backup", null, { salvar.launch("application/zip" to "ferramentas-backup-${java.time.LocalDate.now()}.zip") },
            descricao = "Um arquivo com ajustes, favoritos, calibrações, medições, notas, tarefas, trajetos e assinaturas. Os mapas baixados não entram.", icone = FtIcones.DeviceFloppy)
        OdLinhaValor("Restaurar backup", null, { abrir.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed")) },
            descricao = "Mostra o que há no arquivo antes de trocar.", icone = FtIcones.FileImport)
        if (temAnterior) OdLinhaValor("Desfazer a última restauração", null, { desfazer = true }, descricao = "Volta os dados que estavam aqui antes.", icone = FtIcones.ArrowBackUp)
        OdLinhaConfig(ocupado ?: "O arquivo não tem senha", descricao = if (ocupado == null) "Ele guarda suas notas e assinaturas: salve num lugar só seu." else "Não feche o app.")
    }
    lido?.let { l ->
        val r = l.resumo
        fun parte(n: Int, um: String, varios: String) = if (n > 0) "$n ${if (n == 1) um else varios}" else null
        val conteudo = listOfNotNull(parte(r.ajustes, "ajuste", "ajustes"), parte(r.itens, "item salvo", "itens salvos"), parte(r.tarefas, "tarefa", "tarefas"), parte(r.trajetos, "trajeto", "trajetos"), parte(r.assinaturas, "assinatura", "assinaturas"))
        OdDialogo("Restaurar este backup?", "Feito em ${formatarDataHora(r.criado)}${if (r.aparelho.isNotBlank()) " no ${r.aparelho}" else ""}. Tem ${conteudo.joinToString(", ").ifEmpty { "só dados vazios" }}.\n\nEle substitui os dados atuais do app. Dá para desfazer depois, aqui mesmo.",
            "Restaurar", { lido = null; trocar { Backup.restaurar(c.applicationContext, l) } }, { lido = null })
    }
    if (desfazer) OdDialogo("Desfazer a restauração?", "Os dados voltam a ser os de antes. O que mudou desde a restauração se perde.", "Desfazer", { desfazer = false; trocar { Backup.desfazer(c.applicationContext) } }, { desfazer = false }, destrutivo = true)
}
