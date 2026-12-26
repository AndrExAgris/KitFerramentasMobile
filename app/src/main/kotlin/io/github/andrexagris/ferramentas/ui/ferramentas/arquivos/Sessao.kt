package io.github.andrexagris.ferramentas.ui.ferramentas.arquivos

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.andrexagris.ferramentas.base.arquivos.Arquivo
import io.github.andrexagris.ferramentas.base.arquivos.FalhaArquivo
import io.github.andrexagris.ferramentas.base.arquivos.LeitorPaginas
import io.github.andrexagris.ferramentas.base.arquivos.Pdf
import io.github.andrexagris.ferramentas.base.arquivos.PrecisaDeSenha
import io.github.andrexagris.ferramentas.base.arquivos.Recebidos
import io.github.andrexagris.ferramentas.base.arquivos.copiarParaOApp
import io.github.andrexagris.ferramentas.base.arquivos.novaPastaDeSaida
import io.github.andrexagris.ferramentas.base.arquivos.novaPastaDeTrabalho
import io.github.andrexagris.ferramentas.base.formatarBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** O que uma ferramenta gerou. nota: o que a pessoa precisa saber sobre o resultado. */
data class Resultado(val arquivos: List<Arquivo>, val titulo: String, val nota: String? = null, val bytesAntes: Long? = null)

/**
 * O trabalho de uma ferramenta de arquivos: os arquivos escolhidos (cópias no cache), o que está em andamento e o
 * resultado. Fica no ViewModel para girar a tela não perder nada nem interromper a conta; sair da ferramenta cancela
 * e apaga as cópias.
 */
open class SessaoArquivos(app: Application) : AndroidViewModel(app) {
    val contexto: Application get() = getApplication()
    val pdf by lazy { Pdf(contexto) }
    val pasta: File by lazy { novaPastaDeTrabalho(contexto) }

    val entradas = mutableStateListOf<Arquivo>()
    var trabalho by mutableStateOf<String?>(null)
        private set
    /** Feito e total da etapa atual, ou null quando não dá para medir. */
    var andamento by mutableStateOf<Pair<Int, Int>?>(null)
        private set
    var resultado by mutableStateOf<Resultado?>(null)
    var erro by mutableStateOf<String?>(null)

    /** PDF escolhido que só abre com senha: a tela pergunta e chama [informarSenha]. */
    var pedeSenha by mutableStateOf<Arquivo?>(null)
        private set
    var senhaErrada by mutableStateOf(false)
        private set
    private val fila = ArrayDeque<Arquivo>()
    private var tarefa: Job? = null

    /** Abrir PDFs protegidos sem perguntar a senha (a ferramenta de senha cuida dela). */
    open val aceitaProtegido: Boolean get() = false

    /** Chamado quando um arquivo entra na lista, já sem senha. */
    protected open suspend fun aoEntrar(a: Arquivo) {}

    // ---------------------------------------------------------------- Entrada

    fun importar(uris: List<Uri>, aceita: List<String>) {
        if (uris.isEmpty()) return
        executar("Abrindo") { passo ->
            val falhas = ArrayList<String>()
            val novos = ArrayList<Arquivo>()
            uris.forEachIndexed { i, u ->
                passo(i, uris.size)
                try { novos += copiarParaOApp(contexto, u, pasta, aceita) } catch (x: FalhaArquivo) { falhas += x.message!! }
            }
            if (falhas.isNotEmpty()) erro = falhas.distinct().take(3).joinToString("\n")
            entrar(novos)
        }
    }

    /** Pega o que veio do Compartilhar ou de outra ferramenta. As cópias são da outra tela, então copia de novo. */
    fun receber(aceita: List<String>, comTexto: Boolean = false): String? {
        val p = Recebidos.pegar(aceita, comTexto) ?: return null
        if (p.arquivos.isNotEmpty()) executar("Abrindo") { _ ->
            entrar(p.arquivos.map { a -> a.copy(file = a.file.copyTo(File(pasta, UUID.randomUUID().toString()))) })
        }
        return p.texto
    }

    private suspend fun entrar(novos: List<Arquivo>) {
        for (a in novos) {
            // Um arquivo ruim no meio não impede os outros de entrar.
            try {
                if (a.pdf && !aceitaProtegido) withContext(Dispatchers.IO) { pdf.abrir(a.file).close() }
                aceitar(a)
            } catch (x: CancellationException) { throw x } catch (_: PrecisaDeSenha) { fila.addLast(a) } catch (x: Throwable) {
                android.util.Log.w("Ferramentas", "Arquivo recusado", x)
                erro = listOfNotNull(erro, "\"${a.nome}\": ${(x as? FalhaArquivo)?.message ?: "não deu para abrir; ele pode estar danificado."}").joinToString("\n")
            }
        }
        proximaSenha()
    }

    private suspend fun aceitar(a: Arquivo) { aoEntrar(a); entradas += a }

    private fun proximaSenha() { senhaErrada = false; pedeSenha = fila.firstOrNull() }

    fun informarSenha(senha: String) {
        val a = pedeSenha ?: return
        executar("Abrindo") { _ ->
            val aberto = File(pasta, UUID.randomUUID().toString())
            val certa = withContext(Dispatchers.IO) { try { pdf.tirarSenha(a.file, senha, aberto); true } catch (_: PrecisaDeSenha) { false } }
            if (!certa) { senhaErrada = true; return@executar }
            a.file.delete()
            fila.removeFirst()
            aceitar(a.copy(file = aberto))
            proximaSenha()
        }
    }

    fun desistirDaSenha() { fila.removeFirstOrNull()?.file?.delete(); proximaSenha() }

    fun tirar(a: Arquivo) { entradas -= a; a.file.delete() }

    /** Volta ao começo, para escolher outros arquivos. */
    open fun limpar() { entradas.forEach { it.file.delete() }; entradas.clear(); resultado = null; erro = null }

    // ---------------------------------------------------------------- Trabalho

    /**
     * Roda uma conta por vez, fora da thread da tela. O passo recebido atualiza o progresso e também é onde o Cancelar faz
     * efeito. Erro vira uma mensagem na tela; o que já estava escolhido continua lá.
     */
    fun executar(titulo: String, conta: suspend ((Int, Int) -> Unit) -> Unit) {
        if (tarefa?.isActive == true) return
        trabalho = titulo; andamento = null; erro = null
        tarefa = viewModelScope.launch {
            val job = coroutineContext[Job]!!
            try {
                conta { feito, total ->
                    if (!job.isActive) throw CancellationException("cancelado")
                    andamento = feito to total
                }
            } catch (x: CancellationException) { throw x } catch (x: FalhaArquivo) { erro = x.message } catch (_: PrecisaDeSenha) {
                erro = "Este PDF pede uma senha."
            } catch (_: OutOfMemoryError) {
                erro = "Faltou memória para este arquivo. Feche outros apps ou use um arquivo menor."
            } catch (x: Throwable) {
                android.util.Log.w("Ferramentas", "Falha em $titulo", x)
                erro = if (pasta.usableSpace < 30_000_000) "Falta espaço no aparelho." else "Não deu para terminar. O arquivo pode estar danificado ou usar algo que o app não conhece."
            } finally {
                // Cancelar e começar outra em seguida: a antiga não apaga o progresso da nova.
                if (tarefa === job || tarefa?.isActive != true) { trabalho = null; andamento = null }
            }
        }
    }

    /** Como [executar], para as contas que geram arquivos. [gerar] recebe a pasta de saída; se falhar ou for cancelado, ela é apagada. */
    fun gerar(titulo: String, gerar: (File, (Int, Int) -> Unit) -> Resultado) = executar(titulo) { passo ->
        val saida = novaPastaDeSaida(contexto)
        var pronto = false
        try {
            val r = withContext(Dispatchers.IO) { gerar(saida, passo) }
            pronto = r.arquivos.isNotEmpty()
            resultado = r
        } finally { if (!pronto) withContext(kotlinx.coroutines.NonCancellable + Dispatchers.IO) { saida.deleteRecursively() } }
    }

    /** Arquivo de passagem com nome único: uma conta cancelada pode ainda estar escrevendo no dela. */
    protected fun temporario() = File(pasta, "${UUID.randomUUID()}.tmp")

    var salvando by mutableStateOf(false)
        private set
    /** Resultado de salvar, para a tela mostrar num toast: o texto e se deu erro. */
    var avisoSalvar by mutableStateOf<Pair<String, Boolean>?>(null)

    /** Aqui, e não na tela: girar o celular no meio não interrompe a gravação. */
    fun salvar(acao: suspend () -> String) {
        if (salvando) return
        salvando = true
        viewModelScope.launch { try { avisoSalvar = acao() to false } catch (x: FalhaArquivo) { avisoSalvar = x.message!! to true } finally { salvando = false } }
    }

    fun cancelar() { tarefa?.cancel(); trabalho = null; andamento = null }

    override fun onCleared() {
        val p = pasta
        fechar()
        // A conta cancelada ainda pode estar no meio de uma página: apaga quando ela soltar o arquivo.
        Thread { runCatching { Thread.sleep(500) }; p.deleteRecursively() }.start()
    }

    /** Para as telas que mantêm um leitor de páginas aberto. */
    protected open fun fechar() {}
}

/** Arquivo gerado dentro de [pasta], com nome que não se repete entre os irmãos. */
fun novoArquivo(pasta: File, nome: String, mime: String, escrever: (File) -> Unit): Arquivo {
    var f = File(pasta, nome); var n = 2
    while (f.exists()) f = File(pasta, "${nome.substringBeforeLast('.')} (${n++}).${nome.substringAfterLast('.')}")
    escrever(f)
    return Arquivo(f, f.name, mime)
}

/** "3,2 MB → 1,1 MB (66% menor)" */
fun compararTamanhos(antes: Long, depois: Long): String {
    val p = if (antes > 0) Math.round((1 - depois.toDouble() / antes) * 100) else 0
    return "${formatarBytes(antes)} → ${formatarBytes(depois)}" + if (p > 0) " ($p% menor)" else if (p < 0) " (${-p}% maior)" else ""
}

/** Páginas de um PDF para mostrar na tela, com um leitor só aberto e as miniaturas guardadas até um limite de memória. */
class Miniaturas(private val f: File) {
    private val leitor by lazy { LeitorPaginas.abrir(f) }
    @Volatile private var usado = false
    private val vez = Mutex()
    private val guardadas = object : android.util.LruCache<Pair<Int, Int>, android.graphics.Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: Pair<Int, Int>, value: android.graphics.Bitmap) = value.allocationByteCount
    }

    val total: Int get() { usado = true; return leitor.total }

    fun pronta(pagina: Int, largura: Int): android.graphics.Bitmap? = guardadas.get(pagina to largura)

    suspend fun pagina(pagina: Int, largura: Int): android.graphics.Bitmap? = pronta(pagina, largura) ?: withContext(Dispatchers.IO) {
        // Quem espera a vez pode desistir: rolando depressa, só as páginas que ainda estão na tela são desenhadas.
        vez.withLock {
            usado = true
            pronta(pagina, largura) ?: runCatching { leitor.desenhar(pagina, largura) }.getOrNull()?.also { guardadas.put(pagina to largura, it) }
        }
    }

    /** Proporção altura ÷ largura da página como aparece. */
    suspend fun proporcao(pagina: Int): Float = withContext(Dispatchers.IO) {
        usado = true
        runCatching { leitor.tamanho(pagina).let { (w, h) -> h.toFloat() / w.coerceAtLeast(1) } }.getOrDefault(1.414f)
    }

    fun fechar() {
        guardadas.evictAll()
        // Fechar espera a página que está sendo desenhada: fora da thread da tela, para não travar.
        if (usado) Thread { runCatching { leitor.close() } }.start()
    }
}
