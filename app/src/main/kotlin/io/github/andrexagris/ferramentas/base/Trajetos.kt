package io.github.andrexagris.ferramentas.base

import android.content.Context
import io.github.andrexagris.ferramentas.servicos.PontoTrajeto
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Um trajeto guardado no aparelho. O resumo fica no nome do arquivo, para listar sem abrir cada um. */
data class TrajetoSalvo(val arquivo: File, val inicio: Long, val metros: Long, val duracaoMs: Long)

/** Trajetos gravados, um GPX por trajeto na pasta interna do app. Antes só existiam na memória e sumiam ao iniciar outra medição. */
object Trajetos {
    private fun pasta(c: Context) = File(c.filesDir, "trajetos").apply { mkdirs() }

    /** Grava (ou atualiza) o trajeto que começou em [inicio]. Escreve num temporário antes: uma queda no meio não estraga o anterior. */
    @Synchronized
    fun salvar(c: Context, inicio: Long, pontos: List<PontoTrajeto>, metros: Double) {
        if (pontos.size < 2) return
        val p = pasta(c)
        val tmp = File(p, "$inicio.tmp").apply { writeText(gpx(pontos)) }
        val novo = File(p, "$inicio-${metros.toLong()}-${pontos.last().tempo - pontos.first().tempo}.gpx")
        val antigos = p.listFiles { f -> f.name.startsWith("$inicio-") && f != novo }.orEmpty()
        if (tmp.renameTo(novo)) antigos.forEach { it.delete() }
    }

    fun listar(c: Context): List<TrajetoSalvo> = pasta(c).listFiles { f -> f.extension == "gpx" }.orEmpty().mapNotNull { f ->
        val n = f.nameWithoutExtension.split('-').mapNotNull { it.toLongOrNull() }
        if (n.size == 3) TrajetoSalvo(f, n[0], n[1], n[2]) else null
    }.sortedByDescending { it.inicio }

    fun pontos(f: File): List<Ponto> = runCatching { f.bufferedReader().use { pontosDoGpx(it.readText()) } }.getOrDefault(emptyList())
}

/** Latitude e longitude de cada ponto de um GPX. Pontos fora da Terra ou sem número são pulados. */
internal fun pontosDoGpx(texto: String): List<Ponto> = Regex("<trkpt\\s([^>]*)>").findAll(texto).mapNotNull { m ->
    fun n(nome: String) = Regex("\\b$nome\\s*=\\s*[\"']([^\"']+)[\"']").find(m.groupValues[1])?.groupValues?.get(1)?.toDoubleOrNull()
    val la = n("lat"); val lo = n("lon")
    if (la != null && lo != null && la in -90.0..90.0 && lo in -180.0..180.0) Ponto(la, lo) else null
}.toList()

fun gpx(pontos: List<PontoTrajeto>): String {
    val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    return buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("""<gpx version="1.1" creator="Ferramentas" xmlns="http://www.topografix.com/GPX/1/1"><trk><name>Trajeto</name><trkseg>""")
        pontos.forEach { p -> appendLine("""<trkpt lat="${p.lat}" lon="${p.lon}">${p.alt?.let { "<ele>$it</ele>" } ?: ""}<time>${f.format(Date(p.tempo))}</time></trkpt>""") }
        appendLine("</trkseg></trk></gpx>")
    }
}
