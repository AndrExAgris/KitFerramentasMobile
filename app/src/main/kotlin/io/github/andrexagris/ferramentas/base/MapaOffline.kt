package io.github.andrexagris.ferramentas.base

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.OkHttpClient
import org.json.JSONObject
import org.maplibre.android.MapLibre
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.module.http.HttpRequestUtil
import org.maplibre.android.offline.OfflineManager
import org.maplibre.android.offline.OfflineRegion
import org.maplibre.android.offline.OfflineRegionError
import org.maplibre.android.offline.OfflineRegionStatus
import org.maplibre.android.offline.OfflineTilePyramidRegionDefinition
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Liga o MapLibre uma vez, com o User-Agent do app em todas as requisições do mapa. */
object MotorMapa {
    @Volatile private var pronto = false

    fun iniciar(c: Context) {
        if (pronto) return
        synchronized(this) {
            if (pronto) return
            MapLibre.getInstance(c.applicationContext)
            HttpRequestUtil.setOkHttpClient(
                OkHttpClient.Builder().addInterceptor { ch -> ch.proceed(ch.request().newBuilder().header("User-Agent", USER_AGENT_MAPA).build()) }.build(),
            )
            pronto = true
        }
    }
}

/** Uma região baixada: nome, centro, raio e zoom máximo (guardados nos metadados da região do MapLibre). */
data class RegiaoMapa(val id: Long, val nome: String, val centro: Ponto, val raioKm: Double, val zoomMax: Int, val criada: Long)

/** Andamento de um download (ou do estado salvo de uma região). */
data class Andamento(val feitos: Long, val total: Long, val bytes: Long, val completo: Boolean, val erro: String? = null) {
    val fracao: Float get() = if (total <= 0) 0f else (feitos.toFloat() / total).coerceIn(0f, 1f)
}

/**
 * Regiões de mapa para usar sem internet (banco offline do MapLibre). O download roda enquanto o app estiver
 * aberto; se fechar no meio, continua de onde parou ao tocar em Retomar.
 */
object RegioesMapa {
    /** Andamento por id de região, para a tela mostrar a barra. */
    val andamento = MutableStateFlow<Map<Long, Andamento>>(emptyMap())
    private val ativas = HashMap<Long, OfflineRegion>()

    private fun gerente(c: Context): OfflineManager { MotorMapa.iniciar(c); return OfflineManager.getInstance(c.applicationContext) }

    private fun ler(r: OfflineRegion): RegiaoMapa? = runCatching {
        val m = JSONObject(String(r.metadata))
        RegiaoMapa(r.id, m.getString("nome"), Ponto(m.getDouble("lat"), m.getDouble("lon")), m.getDouble("raio"), m.optInt("zoom", 14), m.optLong("criada"))
    }.getOrNull()

    private suspend fun regioesBrutas(c: Context): List<OfflineRegion> = suspendCancellableCoroutine { cont ->
        gerente(c).listOfflineRegions(object : OfflineManager.ListOfflineRegionsCallback {
            override fun onList(offlineRegions: Array<OfflineRegion>?) { cont.resume(offlineRegions?.toList().orEmpty()) }
            override fun onError(error: String) { cont.resumeWithException(IllegalStateException(error)) }
        })
    }

    suspend fun listar(c: Context): List<RegiaoMapa> {
        val brutas = regioesBrutas(c)
        brutas.forEach { r -> if (r.id !in andamento.value) atualizarStatus(r) }
        return brutas.mapNotNull { ler(it) }.sortedByDescending { it.criada }
    }

    private fun atualizarStatus(r: OfflineRegion) {
        r.getStatus(object : OfflineRegion.OfflineRegionStatusCallback {
            override fun onStatus(status: OfflineRegionStatus?) { status?.let { publicar(r.id, it) } }
            override fun onError(error: String?) {}
        })
    }

    private fun publicar(id: Long, s: OfflineRegionStatus, erro: String? = null) {
        andamento.value = andamento.value + (id to Andamento(s.completedResourceCount, s.requiredResourceCount, s.completedResourceSize, s.isComplete, erro))
    }

    /** Cria a região e começa a baixar. */
    suspend fun baixar(c: Context, nome: String, centro: Ponto, raioKm: Double, zoomMax: Int): Long {
        val l = limitesDoRaio(centro, raioKm)
        val def = OfflineTilePyramidRegionDefinition(ESTILO_DETALHADO, LatLngBounds.from(l.norte, l.leste, l.sul, l.oeste), 0.0, zoomMax.toDouble(),
            c.resources.displayMetrics.density.coerceAtMost(2f))
        val meta = JSONObject().put("nome", nome).put("lat", centro.lat).put("lon", centro.lon).put("raio", raioKm).put("zoom", zoomMax)
            .put("criada", System.currentTimeMillis()).toString().toByteArray()
        val r = suspendCancellableCoroutine { cont ->
            gerente(c).createOfflineRegion(def, meta, object : OfflineManager.CreateOfflineRegionCallback {
                override fun onCreate(offlineRegion: OfflineRegion) { cont.resume(offlineRegion) }
                override fun onError(error: String) { cont.resumeWithException(IllegalStateException(error)) }
            })
        }
        iniciarDownload(r)
        return r.id
    }

    private fun iniciarDownload(r: OfflineRegion) {
        ativas[r.id] = r
        r.setObserver(object : OfflineRegion.OfflineRegionObserver {
            override fun onStatusChanged(status: OfflineRegionStatus) {
                publicar(r.id, status)
                if (status.isComplete) { r.setDownloadState(OfflineRegion.STATE_INACTIVE); ativas.remove(r.id) }
            }
            override fun onError(error: OfflineRegionError) {
                val atual = andamento.value[r.id] ?: Andamento(0, 0, 0, false)
                andamento.value = andamento.value + (r.id to atual.copy(erro = "Falha no download: ${error.message}. Confira a internet e toque em Retomar."))
            }
            override fun mapboxTileCountLimitExceeded(limit: Long) {}
        })
        r.setDownloadState(OfflineRegion.STATE_ACTIVE)
    }

    /** Retoma uma região incompleta (o MapLibre só baixa o que falta). */
    suspend fun retomar(c: Context, id: Long) {
        regioesBrutas(c).firstOrNull { it.id == id }?.let { iniciarDownload(it) }
    }

    fun baixando(id: Long): Boolean = id in ativas

    suspend fun apagar(c: Context, id: Long) {
        val r = regioesBrutas(c).firstOrNull { it.id == id } ?: return
        r.setDownloadState(OfflineRegion.STATE_INACTIVE)
        ativas.remove(id)
        suspendCancellableCoroutine { cont ->
            r.delete(object : OfflineRegion.OfflineRegionDeleteCallback {
                override fun onDelete() { cont.resume(Unit) }
                override fun onError(error: String) { cont.resume(Unit) }
            })
        }
        andamento.value = andamento.value - id
    }
}
