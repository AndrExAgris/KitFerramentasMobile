package io.github.andrexagris.ferramentas.base.arquivos

import android.app.Activity
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.activity.result.contract.ActivityResultContract
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import kotlin.coroutines.coroutineContext

/*
 * Arquivos das ferramentas de PDF e imagem. O original nunca é aberto para escrita: o que a pessoa escolhe é copiado para
 * o cache do app, as ferramentas trabalham na cópia, e o resultado é um arquivo novo, que ela salva onde quiser.
 */

const val MIME_PDF = "application/pdf"

/** Um arquivo no cache do app. nome: o que a pessoa vê. */
data class Arquivo(val file: File, val nome: String, val mime: String, val tamanho: Long = file.length()) {
    val pdf: Boolean get() = mime == MIME_PDF
    val imagem: Boolean get() = mime.startsWith("image/")
    val base: String get() = nome.substringBeforeLast('.', nome)
}

/** Mensagem pronta para a tela. */
class FalhaArquivo(mensagem: String, causa: Throwable? = null) : Exception(mensagem, causa)

/** Nome seguro para arquivo: sem barras nem caracteres que o Android recusa, com tamanho razoável. */
fun nomeSeguro(nome: String): String = nome.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trimStart('.').takeLast(120).ifBlank { "arquivo" }

private fun pastaEntrada(c: Context) = File(c.cacheDir, "arquivos")
private fun pastaSaida(c: Context) = File(c.cacheDir, "exportar")

/** Pasta de trabalho de uma tela; apagada quando a tela sai. */
fun novaPastaDeTrabalho(c: Context): File = File(pastaEntrada(c), UUID.randomUUID().toString()).apply { mkdirs() }

/** Pasta de um resultado. Fica fora da pasta de trabalho porque outro app pode ainda estar lendo o que foi compartilhado. */
fun novaPastaDeSaida(c: Context): File = File(pastaSaida(c), UUID.randomUUID().toString()).apply { mkdirs() }

/** Apaga o que sobrou de outras aberturas (o app pode ter sido encerrado no meio). Os resultados ficam um dia. */
fun limparTemporarios(c: Context) {
    val agora = System.currentTimeMillis()
    val limite = 24 * 3_600_000L
    // Só o que tem mais de uma hora: na abertura pelo Compartilhar, a cópia da vez pode já ter começado.
    pastaEntrada(c).listFiles().orEmpty().filter { agora - it.lastModified() > 3_600_000L }.forEach { it.deleteRecursively() }
    File(c.cacheDir, "pdfbox").listFiles().orEmpty().filter { agora - it.lastModified() > 3_600_000L }.forEach { it.delete() }
    pastaSaida(c).listFiles().orEmpty().filter { agora - it.lastModified() > limite }.forEach { it.deleteRecursively() }
}

/** Descobre o tipo pelo começo do arquivo; o que o outro app declara muitas vezes é genérico ou errado. */
fun tipoPeloConteudo(f: File): String? {
    val b = ByteArray(1024)
    val n = f.inputStream().use { it.readNBytes(b, 0, b.size) }
    val t = String(b, 0, n, Charsets.ISO_8859_1)
    return when {
        "%PDF-" in t -> MIME_PDF
        t.startsWith("\u00FF\u00D8\u00FF") -> "image/jpeg"
        t.startsWith("\u0089PNG") -> "image/png"
        t.startsWith("RIFF") && t.drop(8).startsWith("WEBP") -> "image/webp"
        t.startsWith("GIF8") -> "image/gif"
        t.startsWith("BM") -> "image/bmp"
        t.drop(4).startsWith("ftyp") && Regex("heic|heix|hevc|mif1|msf1|avif").containsMatchIn(t.take(40)) -> if ("avif" in t.take(40)) "image/avif" else "image/heic"
        else -> null
    }
}

/** Copia para [pasta] o que a pessoa escolheu ou compartilhou. [aceita]: prefixos de tipo aceitos ("image/", "application/pdf"). */
suspend fun copiarParaOApp(c: Context, uri: Uri, pasta: File, aceita: List<String>): Arquivo = withContext(Dispatchers.IO) {
    // Só conteúdo de outros apps: um link file:// ou do próprio app poderia apontar para os dados internos do Ferramentas.
    if (uri.scheme != ContentResolver.SCHEME_CONTENT || uri.authority == "${c.packageName}.arquivos") throw FalhaArquivo("Não dá para abrir este arquivo.")
    val r = c.contentResolver
    var nome: String? = null
    runCatching {
        r.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { q -> if (q.moveToFirst() && !q.isNull(0)) nome = q.getString(0) }
    }
    val destino = File(pasta, UUID.randomUUID().toString())
    try {
        val entrada = r.openInputStream(uri) ?: throw FalhaArquivo("Não deu para abrir o arquivo.")
        entrada.use { e ->
            destino.outputStream().use { s ->
                val b = ByteArray(256 * 1024)
                while (true) { coroutineContext.ensureActive(); val n = e.read(b); if (n < 0) break; s.write(b, 0, n) }
            }
        }
    } catch (x: FalhaArquivo) { throw x } catch (x: IOException) {
        destino.delete()
        if (pasta.usableSpace < 20_000_000) throw FalhaArquivo("Falta espaço no aparelho para abrir o arquivo.", x)
        throw FalhaArquivo("Não deu para ler o arquivo. Se ele está na nuvem, confira a internet.", x)
    } catch (x: SecurityException) { throw FalhaArquivo("O outro app não liberou o arquivo. Tente de novo.", x) }
    if (destino.length() == 0L) { destino.delete(); throw FalhaArquivo("O arquivo está vazio.") }
    val mime = tipoPeloConteudo(destino) ?: r.getType(uri) ?: ""
    val n = nomeSeguro(nome ?: "arquivo")
    if (aceita.none { mime.startsWith(it) }) {
        destino.delete()
        throw FalhaArquivo("\"$n\" não é ${if (aceita.size > 1) "PDF nem imagem" else if (aceita[0] == MIME_PDF) "um PDF" else "uma imagem"}.")
    }
    val extensao = MimeTypeMap.getSingleton().getExtensionFromMimeType(mime) ?: if (mime == MIME_PDF) "pdf" else "img"
    Arquivo(destino, if ('.' in n) n else "$n.$extensao", mime)
}

// ---------------------------------------------------------------- Entre ferramentas

/** O que chegou pelo "Compartilhar" de outro app ou de outra ferramenta, à espera da ferramenta que vai usar. */
object Recebidos {
    data class Pacote(val arquivos: List<Arquivo> = emptyList(), val texto: String? = null, val falhas: List<String> = emptyList(), val copiando: Boolean = false)

    val pacote = MutableStateFlow<Pacote?>(null)

    /** O último "Compartilhar" vindo de outro app; fica para a pessoa poder voltar e escolher outra ferramenta. */
    val compartilhado = MutableStateFlow<Pacote?>(null)

    /** Copia já: a permissão de leitura acaba quando a Activity que recebeu o pedido some. */
    fun copiar(c: Context, uris: List<Uri>) {
        copia?.cancel() // outro Compartilhar antes de terminar: vale o último
        compartilhado.value = Pacote(copiando = true)
        copia = CoroutineScope(Dispatchers.IO).launch {
            val pasta = novaPastaDeTrabalho(c)
            val arquivos = ArrayList<Arquivo>(); val falhas = ArrayList<String>()
            uris.take(MAX_ARQUIVOS).forEach { u -> try { arquivos += copiarParaOApp(c, u, pasta, listOf(MIME_PDF, "image/")) } catch (x: Exception) { coroutineContext.ensureActive(); falhas += (x as? FalhaArquivo)?.message ?: "Não deu para abrir um arquivo." } }
            if (uris.size > MAX_ARQUIVOS) falhas += "Só os primeiros $MAX_ARQUIVOS arquivos foram abertos."
            coroutineContext.ensureActive()
            compartilhado.value = Pacote(arquivos, falhas = falhas.distinct())
        }
    }

    private var copia: kotlinx.coroutines.Job? = null
    const val MAX_ARQUIVOS = 200

    /** Entrega e esvazia, se houver algo do tipo pedido. */
    fun pegar(aceita: List<String>, comTexto: Boolean = false): Pacote? {
        val p = pacote.value?.takeIf { !it.copiando } ?: return null
        val servem = p.arquivos.filter { a -> aceita.any { a.mime.startsWith(it) } }
        if (servem.isEmpty() && (!comTexto || p.texto == null)) return null
        pacote.value = null
        return p.copy(arquivos = servem)
    }
}

// ---------------------------------------------------------------- Salvar e compartilhar

/** "Salvar como" do Android para um tipo decidido na hora. Entrada: tipo e nome sugerido. */
class SalvarComo : ActivityResultContract<Pair<String, String>, Uri?>() {
    override fun createIntent(context: Context, input: Pair<String, String>): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(input.first).putExtra(Intent.EXTRA_TITLE, input.second)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = intent.takeIf { resultCode == Activity.RESULT_OK }?.data
}

/** Escreve no destino escolhido. Se falhar no meio, apaga o arquivo pela metade. */
suspend fun gravarEm(c: Context, destino: Uri, escrever: suspend (java.io.OutputStream) -> Unit) = withContext(Dispatchers.IO) {
    try {
        val s = c.contentResolver.openOutputStream(destino, "wt") ?: throw IOException("sem saída")
        s.use { escrever(it) }
    } catch (x: Exception) {
        runCatching { DocumentsContract.deleteDocument(c.contentResolver, destino) }
        if (x is kotlinx.coroutines.CancellationException) throw x
        throw FalhaArquivo("Não deu para salvar. Confira o espaço livre ou escolha outra pasta.", x)
    }
}

/** Salva vários arquivos novos na pasta escolhida; nome repetido ganha um número, nada é sobrescrito. Devolve quantos salvou. */
suspend fun salvarNaPasta(c: Context, pasta: Uri, arquivos: List<Arquivo>): Int {
    val raiz = DocumentsContract.buildDocumentUriUsingTree(pasta, DocumentsContract.getTreeDocumentId(pasta))
    var n = 0
    for (a in arquivos) {
        val doc = withContext(Dispatchers.IO) { runCatching { DocumentsContract.createDocument(c.contentResolver, raiz, a.mime, a.nome) }.getOrNull() }
            ?: throw FalhaArquivo("O Android não deixou criar arquivos nesta pasta. Escolha outra." + if (n > 0) " Foram salvos $n de ${arquivos.size}." else "")
        gravarEm(c, doc) { s -> a.file.inputStream().use { it.copyTo(s) } }
        n++
    }
    return n
}

fun compartilharArquivos(c: Context, arquivos: List<Arquivo>) {
    val uris = ArrayList(arquivos.map { FileProvider.getUriForFile(c, "${c.packageName}.arquivos", it.file, it.nome) })
    val i = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
        type = arquivos.map { it.mime }.distinct().singleOrNull() ?: "*/*"
        if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris[0]) else putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        // ClipData leva a permissão de leitura também na prévia do seletor.
        clipData = android.content.ClipData.newRawUri(null, uris[0]).also { cd -> uris.drop(1).forEach { cd.addItem(android.content.ClipData.Item(it)) } }
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    c.startActivity(Intent.createChooser(i, null))
}
