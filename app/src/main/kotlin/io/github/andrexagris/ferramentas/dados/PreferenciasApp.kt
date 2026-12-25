package io.github.andrexagris.ferramentas.dados

import io.github.andrexagris.ferramentas.base.atualizarAtalhos
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

val Context.dataStore by preferencesDataStore(name = "preferencias")

/**
 * Preferências do app (DataStore). As de aparência ficam com o Open Design (rememberOdPreferencias).
 * - favoritos: ids das ferramentas fixadas; favoritos_ordem: a ordem escolhida.
 * - soDisponiveis: mostra só as ferramentas que funcionam neste aparelho (padrão). Desligado ("Mostrar todas"),
 *   as que não funcionam aparecem em cinza com o motivo.
 * - ajustes de cada ferramenta: chaves "<id-da-ferramenta>.<nome>" (calibrações, limites, escolhas).
 */
class PreferenciasApp(private val contexto: Context) {
    private object Chaves {
        val favoritos = stringSetPreferencesKey("favoritos")
        val favoritosOrdem = stringPreferencesKey("favoritos_ordem") // ids separados por vírgula, desde a v0.13.0
        // "Mostrar todas": desligado por padrão, então o app mostra só o que funciona no aparelho.
        val mostrarTodas = booleanPreferencesKey("mostrar_todas")
        val recentes = stringPreferencesKey("recentes") // ids separados por vírgula, o mais novo primeiro
    }

    /** Na ordem escolhida pela pessoa. */
    val favoritos: Flow<List<String>> = contexto.dataStore.data.map { ordemDosFavoritos(it[Chaves.favoritos] ?: emptySet(), it[Chaves.favoritosOrdem]) }
    val soDisponiveis: Flow<Boolean> = contexto.dataStore.data.map { !(it[Chaves.mostrarTodas] ?: false) }

    val recentes: Flow<List<String>> = contexto.dataStore.data.map { p -> p[Chaves.recentes]?.split(',')?.filter { it.isNotBlank() } ?: emptyList() }

    /** Põe a ferramenta no topo das usadas recentemente (guarda as 12 últimas). */
    suspend fun registrarRecente(id: String) {
        contexto.dataStore.edit { p ->
            val atuais = p[Chaves.recentes]?.split(',')?.filter { it.isNotBlank() } ?: emptyList()
            val novos = (listOf(id) + (atuais - id)).take(12)
            p[Chaves.recentes] = novos.joinToString(",")
            contexto.atualizarAtalhos(novos)
        }
    }

    suspend fun alternarFavorito(id: String) {
        contexto.dataStore.edit { p ->
            val atuais = p[Chaves.favoritos] ?: emptySet()
            p[Chaves.favoritosOrdem] = (ordemDosFavoritos(atuais, p[Chaves.favoritosOrdem]) - id + if (id in atuais) emptyList() else listOf(id)).joinToString(",")
            p[Chaves.favoritos] = if (id in atuais) atuais - id else atuais + id
        }
    }

    /** Grava a ordem nova. Quem ficou de fora de [ids] (escondida pelo filtro, por exemplo) vai para o fim; ninguém deixa de ser favorito. */
    suspend fun ordenarFavoritos(ids: List<String>) {
        contexto.dataStore.edit { p ->
            val atuais = ordemDosFavoritos(p[Chaves.favoritos] ?: emptySet(), p[Chaves.favoritosOrdem])
            p[Chaves.favoritosOrdem] = (ids.filter { it in atuais } + (atuais - ids.toSet())).joinToString(",")
        }
    }

    suspend fun definirSoDisponiveis(valor: Boolean) {
        contexto.dataStore.edit { it[Chaves.mostrarTodas] = !valor }
    }
}

/** Primeiro as que têm lugar em [ordem]; depois as que faltam (favoritos de antes da v0.13.0), na ordem do catálogo, que era a da tela. */
internal fun ordemDosFavoritos(favoritos: Set<String>, ordem: String?): List<String> {
    val guardada = ordem.orEmpty().split(',').filter { it in favoritos }.distinct()
    val catalogo = io.github.andrexagris.ferramentas.catalogo.Catalogo.ferramentas.map { it.id }
    return guardada + (favoritos - guardada.toSet()).sortedBy { id -> catalogo.indexOf(id).let { if (it < 0) Int.MAX_VALUE else it } }
}

/** Ajustes soltos guardados no DataStore, para ferramentas e serviços (fora de composables). */
object Ajustes {
    suspend fun float(c: Context, chave: String, padrao: Float): Float = c.dataStore.data.first()[floatPreferencesKey(chave)] ?: padrao
    suspend fun texto(c: Context, chave: String, padrao: String): String = c.dataStore.data.first()[stringPreferencesKey(chave)] ?: padrao
    suspend fun bool(c: Context, chave: String, padrao: Boolean): Boolean = c.dataStore.data.first()[booleanPreferencesKey(chave)] ?: padrao
    suspend fun <T> definir(c: Context, chave: Preferences.Key<T>, valor: T) { c.dataStore.edit { it[chave] = valor } }
    suspend fun definirFloat(c: Context, chave: String, v: Float) = definir(c, floatPreferencesKey(chave), v)
    suspend fun definirTexto(c: Context, chave: String, v: String) = definir(c, stringPreferencesKey(chave), v)
    suspend fun definirBool(c: Context, chave: String, v: Boolean) = definir(c, booleanPreferencesKey(chave), v)
}

/** Estado persistente simples para telas: lê do DataStore e grava ao mudar. */
private class EstadoPersistente<T>(private val atual: State<T>, private val gravar: (T) -> Unit) : MutableState<T> {
    override var value: T
        get() = atual.value
        set(v) = gravar(v)
    override fun component1() = value
    override fun component2(): (T) -> Unit = { value = it }
}

@Composable
private fun <T> rememberAjuste(chave: Preferences.Key<T>, padrao: T): MutableState<T> {
    val c = LocalContext.current.applicationContext
    val escopo = rememberCoroutineScope()
    val fluxo = remember(chave) { c.dataStore.data.map { it[chave] ?: padrao } }
    val estado = fluxo.collectAsState(padrao)
    return remember(chave, estado) { EstadoPersistente(estado) { v -> escopo.launch { c.dataStore.edit { it[chave] = v } } } }
}

@Composable fun rememberAjusteFloat(chave: String, padrao: Float) = rememberAjuste(floatPreferencesKey(chave), padrao)
@Composable fun rememberAjusteTexto(chave: String, padrao: String) = rememberAjuste(stringPreferencesKey(chave), padrao)
@Composable fun rememberAjusteBool(chave: String, padrao: Boolean) = rememberAjuste(booleanPreferencesKey(chave), padrao)

/**
 * Texto de campo salvo no DataStore. Diferente de rememberAjusteTexto, o valor da tela é local (o campo não perde
 * letras nem pula o cursor enquanto a gravação acontece); lê o salvo uma vez ao abrir e grava a cada mudança.
 */
@Composable
fun rememberTextoSalvo(chave: String, padrao: String = ""): MutableState<String> {
    val c = LocalContext.current.applicationContext
    val escopo = rememberCoroutineScope()
    val local = remember(chave) { androidx.compose.runtime.mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(chave) {
        val salvo = c.dataStore.data.first()[stringPreferencesKey(chave)]
        if (local.value == null) local.value = salvo ?: padrao
    }
    return remember(chave) {
        object : MutableState<String> {
            override var value: String
                get() = local.value ?: padrao
                set(v) {
                    local.value = v
                    escopo.launch { c.dataStore.edit { it[stringPreferencesKey(chave)] = v } }
                }
            override fun component1() = value
            override fun component2(): (String) -> Unit = { value = it }
        }
    }
}
