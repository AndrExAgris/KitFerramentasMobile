package io.github.andrexagris.ferramentas.ui.ferramentas.arquivos

import android.app.Application
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andrexagris.ferramentas.base.arquivos.Arquivo
import io.github.andrexagris.ferramentas.base.arquivos.FalhaArquivo
import io.github.andrexagris.ferramentas.base.arquivos.FormatoImagem
import io.github.andrexagris.ferramentas.base.arquivos.Imagens
import io.github.andrexagris.ferramentas.base.arquivos.MIME_PDF
import io.github.andrexagris.ferramentas.base.arquivos.Pdf
import io.github.andrexagris.ferramentas.base.arquivos.PrecisaDeSenha
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdTipoBotao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal class SessaoProteger(app: Application) : SessaoArquivos(app) {
    override val aceitaProtegido get() = true
    val estados = mutableStateMapOf<Arquivo, Pdf.EstadoSenha>()
    val dados = mutableStateMapOf<Arquivo, List<Pair<String, String>>>()

    override suspend fun aoEntrar(a: Arquivo) = withContext(Dispatchers.IO) {
        if (a.pdf) estados[a] = pdf.estadoDaSenha(a.file) else dados[a] = Imagens.dadosEscondidos(a.file)
    }

    fun porSenha(a: Arquivo, senha: String) = gerar("Protegendo") { pasta, _ ->
        Resultado(listOf(novoArquivo(pasta, "${a.base}-protegido.pdf", MIME_PDF) { pdf.porSenha(a.file, senha, it) }), "PDF protegido", "Só abre com a senha. Guarde-a: sem ela ninguém recupera o arquivo, nem este app.")
    }

    fun tirarSenha(a: Arquivo, senha: String) = gerar("Tirando a senha") { pasta, _ ->
        val r = try { novoArquivo(pasta, "${a.base}-sem-senha.pdf", MIME_PDF) { pdf.tirarSenha(a.file, senha, it) } } catch (_: PrecisaDeSenha) { throw FalhaArquivo("Senha errada. Confira maiúsculas e minúsculas.") }
        Resultado(listOf(r), "PDF sem senha", "Esta cópia abre sem pedir nada. O arquivo protegido continua igual.")
    }

    fun limparFotos() {
        val fotos = entradas.filter { it.imagem }
        gerar("Apagando os dados") { pasta, passo ->
            var convertidas = 0
            val saida = fotos.mapIndexed { i, a ->
                passo(i, fotos.size)
                val tmp = File(this.pasta, "foto.tmp")
                try {
                    val f = Imagens.limpar(contexto, a.file, tmp)
                    if (FormatoImagem.de(a.mime) == null) convertidas++
                    novoArquivo(pasta, "${a.base}-limpa.${f.extensao}", f.mime) { tmp.copyTo(it, overwrite = true) }
                } finally { tmp.delete() }
            }
            Resultado(saida, if (saida.size == 1) "Foto limpa" else "Fotos limpas",
                "Sem local, aparelho, data nem outros dados escondidos. " + if (convertidas > 0) "Convertida para JPG, porque o formato original não permite apagar sem refazer a imagem." else "A imagem é idêntica à original.")
        }
    }
}

@Composable
internal fun ProtegerArquivos() {
    val s: SessaoProteger = viewModel()
    FtTelaArquivos(s, PDF_E_IMAGEM, varios = true, FtIcones.FileLock, "Proteger",
        "Põe ou tira a senha de um PDF e apaga os dados escondidos de uma foto, como o local onde foi tirada.", "Escolher PDF ou foto") {
        FtColuna {
            FtErroArquivo(s)
            FtEntradas(s)
            s.entradas.filter { it.pdf }.forEach { a -> key(a.file) { SenhaDoPdf(s, a, mostrarNome = s.entradas.size > 1) } }
            val fotos = s.entradas.filter { it.imagem }
            if (fotos.isNotEmpty()) DadosDasFotos(s, fotos)
            OdBotao("Começar de novo", { s.limpar() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Terciario)
        }
    }
}

@Composable
private fun SenhaDoPdf(s: SessaoProteger, a: Arquivo, mostrarNome: Boolean) {
    // Sem rememberSaveable de propósito: a senha não vai para o estado que o Android grava em disco.
    var senha by remember { mutableStateOf("") }
    var de_novo by remember { mutableStateOf("") }
    val estado = s.estados[a] ?: return
    FtPainel(titulo = if (mostrarNome) a.nome else null) {
        when (estado) {
            Pdf.EstadoSenha.SemSenha -> {
                CampoSenha(senha, { senha = it }, "Senha nova", ajuda = "Quanto mais longa, mais difícil de adivinhar")
                CampoSenha(de_novo, { de_novo = it }, "Repita a senha", erro = if (de_novo.isNotEmpty() && !senha.startsWith(de_novo)) "As senhas não são iguais." else null)
                FtNota("Quem esquecer a senha perde o acesso ao arquivo protegido. O original continua sem senha.")
                OdBotao("Pôr senha", { s.porSenha(a, senha) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, habilitado = senha.isNotEmpty() && senha == de_novo)
            }
            else -> {
                FtNota(if (estado == Pdf.EstadoSenha.PedeSenha) "Este PDF tem senha. Digite a senha atual para gerar uma cópia sem ela." else "Este PDF abre sem senha, mas o autor limitou edição ou cópia. Para tirar o limite, digite a senha de edição dele.")
                CampoSenha(senha, { senha = it }, "Senha atual")
                OdBotao("Tirar a senha", { s.tirarSenha(a, senha) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, habilitado = senha.isNotEmpty())
            }
        }
    }
}

@Composable
private fun DadosDasFotos(s: SessaoProteger, fotos: List<Arquivo>) {
    fotos.take(20).forEach { a ->
        val d = s.dados[a].orEmpty()
        if (d.isNotEmpty()) FtInfos(if (fotos.size == 1) "Dados escondidos na foto" else a.nome, d)
    }
    if (fotos.all { s.dados[it].isNullOrEmpty() }) FtNota("Nenhum dado conhecido encontrado. Dá para gerar uma cópia limpa mesmo assim, por garantia.")
    FtNota("O Android às vezes esconde o local da foto ao entregá-la ao app. Mesmo que ele não apareça aqui, a cópia limpa sai sem ele.")
    OdBotao(if (fotos.size == 1) "Gerar foto sem os dados" else "Gerar ${fotos.size} fotos sem os dados", { s.limparFotos() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
}
