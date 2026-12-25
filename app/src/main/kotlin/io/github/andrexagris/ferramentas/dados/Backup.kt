package io.github.andrexagris.ferramentas.dados

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.room.withTransaction
import io.github.andrexagris.ferramentas.BuildConfig
import io.github.andrexagris.ferramentas.servicos.ChavesPeriodicas
import io.github.andrexagris.ferramentas.servicos.TimerSistema
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Cópia de segurança num arquivo só (.zip): dados.json com configurações, calibrações, favoritos e listas salvas, mais os
 * trajetos (GPX) e as assinaturas (PNG). Ficam de fora os mapas baixados (dá para baixar de novo) e o que só vale para
 * este momento ou este aparelho: o timer e o cronômetro correndo, a contagem de passos do dia e os apps já conhecidos.
 *
 * O campo "formato" só sobe se o arquivo novo não puder mais ser lido como o antigo; campo que falta vale como vazio, então
 * backups antigos continuam abrindo.
 */
object Backup {
    const val FORMATO = 1
    private const val DADOS = "dados.json"
    private const val MAX_DADOS = 64 * 1024 * 1024
    private const val MAX_ARQUIVO = 32 * 1024 * 1024
    private val PASTAS = mapOf("trajetos" to Regex("\\d+-\\d+-\\d+\\.gpx"), "assinaturas" to Regex("[0-9A-Za-z_-]{1,40}\\.png"))

    /** Mensagem pronta para a tela. */
    class BackupInvalido(m: String) : Exception(m)

    private fun passageira(chave: String) = chave == TimerSistema.CHAVE_FIM || chave == "utilidades.cronometro.estado" || chave == ChavesPeriodicas.APPS_CONHECIDOS ||
        chave in setOf("saude.pedometro.estado", "saude.pedometro.dia", "saude.pedometro.base")

    private fun prefsAntigas(): List<String> = listOf("open-design", "bateria-${Build.MODEL}")

    data class Resumo(val criado: Long, val versao: String, val aparelho: String, val ajustes: Int, val itens: Int, val tarefas: Int, val trajetos: Int, val assinaturas: Int)

    // ---------------------------------------------------------------- Gravar

    private fun valor(v: Any?): JSONObject? = when (v) {
        is String -> JSONObject().put("t", "texto").put("v", v)
        is Boolean -> JSONObject().put("t", "logico").put("v", v)
        is Float -> if (v.isFinite()) JSONObject().put("t", "float").put("v", v.toDouble()) else null
        is Double -> if (v.isFinite()) JSONObject().put("t", "double").put("v", v) else null
        is Int -> JSONObject().put("t", "int").put("v", v)
        is Long -> JSONObject().put("t", "long").put("v", v)
        is Set<*> -> JSONObject().put("t", "conjunto").put("v", JSONArray(v.map { it.toString() }))
        else -> null
    }

    private fun <T> lista(l: List<T>, f: (T) -> JSONObject) = JSONArray().also { a -> l.forEach { a.put(f(it)) } }

    /** Fecha [saida]. */
    suspend fun gravar(c: Context, saida: OutputStream) {
        val banco = BancoDados.de(c)
        val json = JSONObject()
            .put("formato", FORMATO).put("app", "ferramentas").put("versao", BuildConfig.VERSION_NAME)
            .put("criado", System.currentTimeMillis()).put("aparelho", Build.MODEL)
        json.put("ajustes", JSONObject().also { o ->
            c.dataStore.data.first().asMap().forEach { (k, v) -> if (!passageira(k.name)) valor(v)?.let { o.put(k.name, it) } }
        })
        json.put("preferencias", JSONObject().also { o ->
            prefsAntigas().forEach { nome ->
                val tudo = c.getSharedPreferences(nome, Context.MODE_PRIVATE).all
                if (tudo.isNotEmpty()) o.put(nome, JSONObject().also { p -> tudo.forEach { (k, v) -> valor(v)?.let { p.put(k, it) } } })
            }
        })
        json.put("itens", lista(banco.itens().todos()) { JSONObject().put("tipo", it.tipo).put("nome", it.nome).put("dados", it.dados).put("criado", it.criado) })
        json.put("amostras", lista(banco.amostras().todas()) { a ->
            JSONObject().put("serie", a.serie).put("tempo", a.tempo).put("v1", a.v1?.takeIf { it.isFinite() }).put("v2", a.v2?.takeIf { it.isFinite() })
                .put("v3", a.v3?.takeIf { it.isFinite() }).put("v4", a.v4?.takeIf { it.isFinite() }).put("texto", a.texto)
        })
        json.put("listas", lista(banco.tarefas().listas()) { JSONObject().put("id", it.id).put("nome", it.nome).put("ordem", it.ordem).put("criada", it.criada) })
        json.put("tarefas", lista(banco.tarefas().todas()) {
            JSONObject().put("lista", it.lista).put("texto", it.texto).put("feita", it.feita).put("ordem", it.ordem).put("lembrete", it.lembrete).put("avisada", it.avisada).put("criada", it.criada)
        })
        ZipOutputStream(saida.buffered()).use { z ->
            z.putNextEntry(ZipEntry(DADOS)); z.write(json.toString().toByteArray()); z.closeEntry()
            PASTAS.forEach { (pasta, nome) ->
                File(c.filesDir, pasta).listFiles { f -> nome.matches(f.name) }.orEmpty().sortedBy { it.name }.forEach { f ->
                    z.putNextEntry(ZipEntry("$pasta/${f.name}")); f.inputStream().use { it.copyTo(z) }; z.closeEntry()
                }
            }
        }
    }

    // ---------------------------------------------------------------- Ler

    /** Um backup lido e conferido, ainda sem mexer em nada do app. */
    class Lido internal constructor(internal val json: JSONObject, internal val arquivos: Map<String, File>) {
        val resumo: Resumo = Resumo(
            json.optLong("criado"), json.optString("versao"), json.optString("aparelho"), json.optJSONObject("ajustes")?.length() ?: 0,
            json.optJSONArray("itens")?.length() ?: 0, json.optJSONArray("tarefas")?.length() ?: 0,
            arquivos.keys.count { it.startsWith("trajetos/") }, arquivos.keys.count { it.startsWith("assinaturas/") },
        )
    }

    /** Lê e confere o arquivo inteiro antes de qualquer mudança. Lança [BackupInvalido]. Fecha [entrada]. */
    fun ler(c: Context, entrada: InputStream): Lido {
        val pasta = File(c.cacheDir, "restaurar").apply { deleteRecursively(); mkdirs() }
        var json: JSONObject? = null
        val arquivos = LinkedHashMap<String, File>()
        try {
            ZipInputStream(entrada.buffered()).use { z ->
                while (true) {
                    val e = z.nextEntry ?: break
                    val partes = e.name.split('/')
                    when {
                        e.name == DADOS -> json = JSONObject(String(lerLimitado(z, MAX_DADOS)))
                        // Só nomes conhecidos: um arquivo alterado não escreve fora das pastas do app.
                        partes.size == 2 && PASTAS[partes[0]]?.matches(partes[1]) == true && arquivos.size < 10_000 ->
                            arquivos[e.name] = File(pasta, "${arquivos.size}").apply { writeBytes(lerLimitado(z, MAX_ARQUIVO)) }
                    }
                }
            }
        } catch (x: BackupInvalido) { throw x } catch (x: Exception) { throw BackupInvalido("O arquivo está danificado ou não é um backup do Ferramentas.") }
        val j = json?.takeIf { it.optString("app") == "ferramentas" } ?: throw BackupInvalido("Este arquivo não é um backup do Ferramentas.")
        if (j.optInt("formato", 0) > FORMATO) throw BackupInvalido("Este backup foi feito por uma versão mais nova do app. Atualize o Ferramentas e tente de novo.")
        return Lido(j, arquivos)
    }

    private fun lerLimitado(z: InputStream, limite: Int): ByteArray {
        val fora = java.io.ByteArrayOutputStream()
        val b = ByteArray(32_768)
        while (true) {
            val n = z.read(b); if (n < 0) break
            if (fora.size() + n > limite) throw BackupInvalido("O arquivo é grande demais para ser um backup do Ferramentas.")
            fora.write(b, 0, n)
        }
        return fora.toByteArray()
    }

    private fun JSONArray?.objetos(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
    private fun JSONObject.duplo(k: String): Double? = if (isNull(k)) null else optDouble(k).takeIf { it.isFinite() }
    private fun JSONObject.longo(k: String): Long? = if (isNull(k)) null else optLong(k)

    // ---------------------------------------------------------------- Restaurar

    private fun anterior(c: Context) = File(c.filesDir, "backup-anterior.zip")

    /** Há um estado de antes da última restauração para voltar. */
    fun temAnterior(c: Context): Boolean = anterior(c).isFile

    /**
     * Troca os dados do app pelos do backup. O estado atual é guardado antes, para [desfazer]. Trajetos e assinaturas que
     * já estão no aparelho continuam; os do backup entram junto.
     */
    suspend fun restaurar(c: Context, b: Lido) {
        val tmp = File(c.filesDir, "backup-anterior.tmp")
        gravar(c, tmp.outputStream())
        if (!tmp.renameTo(anterior(c))) throw BackupInvalido("Não deu para guardar os dados atuais antes de restaurar. Confira o espaço livre.")
        aplicar(c, b)
    }

    suspend fun desfazer(c: Context) {
        aplicar(c, ler(c, anterior(c).inputStream()))
        anterior(c).delete()
    }

    private suspend fun aplicar(c: Context, b: Lido) {
        val j = b.json
        // Monta tudo antes: se algum campo vier errado, a falha acontece sem ter apagado nada.
        val itens = j.optJSONArray("itens").objetos().map { ItemSalvo(tipo = it.getString("tipo"), nome = it.getString("nome"), dados = it.getString("dados"), criado = it.optLong("criado")) }
        val amostras = j.optJSONArray("amostras").objetos().map {
            Amostra(serie = it.getString("serie"), tempo = it.getLong("tempo"), v1 = it.duplo("v1"), v2 = it.duplo("v2"), v3 = it.duplo("v3"), v4 = it.duplo("v4"), texto = if (it.isNull("texto")) null else it.getString("texto"))
        }
        val listas = j.optJSONArray("listas").objetos().map { ListaTarefas(it.getLong("id"), it.getString("nome"), it.optInt("ordem"), it.optLong("criada")) }.distinctBy { it.id }
        val idsListas = listas.map { it.id }.toSet()
        val tarefas = j.optJSONArray("tarefas").objetos().map {
            Tarefa(lista = it.getLong("lista"), texto = it.getString("texto"), feita = it.optBoolean("feita"), ordem = it.optInt("ordem"), lembrete = it.longo("lembrete"), avisada = it.optBoolean("avisada"), criada = it.optLong("criada"))
        }.filter { it.lista in idsListas }

        val ajustes = androidx.datastore.preferences.core.mutablePreferencesOf()
        j.optJSONObject("ajustes")?.let { o -> o.keys().forEach { k -> if (!passageira(k)) o.optJSONObject(k)?.let { por(ajustes, k, it) } } }

        // Só acrescenta: se faltar espaço, para aqui, com os dados atuais inteiros.
        b.arquivos.forEach { (nome, f) ->
            val destino = File(c.filesDir, nome).apply { parentFile?.mkdirs() }
            if (!destino.exists()) f.copyTo(destino)
        }

        val banco = BancoDados.de(c)
        banco.tarefas().comLembrete().forEach { io.github.andrexagris.ferramentas.servicos.Lembretes.cancelar(c, it.id) }
        banco.withTransaction {
            banco.itens().apagarTudo(); banco.itens().inserirTodos(itens)
            banco.amostras().apagarTudo(); banco.amostras().inserirTodas(amostras)
            banco.tarefas().apagarTudo(); banco.tarefas().inserirListas(listas); banco.tarefas().inserirTodas(tarefas)
        }
        c.dataStore.edit { p ->
            p.asMap().keys.filterNot { passageira(it.name) }.forEach { p.remove(it) }
            p.plusAssign(ajustes)
        }
        j.optJSONObject("preferencias")?.let { o ->
            prefsAntigas().forEach { nome -> o.optJSONObject(nome)?.let { v -> c.getSharedPreferences(nome, Context.MODE_PRIVATE).edit().clear().also { e -> v.keys().forEach { k -> v.optJSONObject(k)?.let { por(e, k, it) } } }.commit() } }
        }
        File(c.cacheDir, "restaurar").deleteRecursively()
    }

    private fun conjunto(v: JSONObject): Set<String> = v.getJSONArray("v").let { a -> (0 until a.length()).map { a.getString(it) }.toSet() }

    private fun por(p: MutablePreferences, k: String, v: JSONObject) {
        fun <T> def(chave: Preferences.Key<T>, x: T) { p[chave] = x }
        when (v.optString("t")) {
            "texto" -> def(stringPreferencesKey(k), v.getString("v"))
            "logico" -> def(booleanPreferencesKey(k), v.getBoolean("v"))
            "float" -> def(floatPreferencesKey(k), v.getDouble("v").toFloat())
            "double" -> def(doublePreferencesKey(k), v.getDouble("v"))
            "int" -> def(intPreferencesKey(k), v.getInt("v"))
            "long" -> def(longPreferencesKey(k), v.getLong("v"))
            "conjunto" -> def(stringSetPreferencesKey(k), conjunto(v))
        }
    }

    private fun por(e: SharedPreferences.Editor, k: String, v: JSONObject) {
        when (v.optString("t")) {
            "texto" -> e.putString(k, v.getString("v"))
            "logico" -> e.putBoolean(k, v.getBoolean("v"))
            "float" -> e.putFloat(k, v.getDouble("v").toFloat())
            "int" -> e.putInt(k, v.getInt("v"))
            "long" -> e.putLong(k, v.getLong("v"))
            "conjunto" -> e.putStringSet(k, conjunto(v))
        }
    }
}
