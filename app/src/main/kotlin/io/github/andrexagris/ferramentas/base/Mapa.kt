package io.github.andrexagris.ferramentas.base

import android.content.Context
import io.github.andrexagris.ferramentas.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.tan

/*
 * Base do mapa offline.
 * - Mapa-múndi embutido: contornos dos países do Natural Earth (domínio público), em assets/mapa/paises.geojson,
 *   gerado por ferramentas/simplificar_mapa.py. Funciona sem internet.
 * - Mapas detalhados: estilo "liberty" do OpenFreeMap (dados do OpenStreetMap), baixados por região pelo
 *   MapLibre. O OpenFreeMap aceita downloads offline de até 3.000 blocos ou 50 MB por região.
 * - Busca por nome: Nominatim (OpenStreetMap), só quando a pessoa toca em Buscar, no máximo 1 por segundo.
 */

/** User-Agent do app nas requisições do mapa (o Nominatim e o OpenFreeMap pedem um próprio, sem dados pessoais). */
val USER_AGENT_MAPA: String get() = "FerramentasApp/${BuildConfig.VERSION_NAME} (Android; mapa offline)"

const val ESTILO_DETALHADO = "https://tiles.openfreemap.org/styles/liberty"

/** Limite de blocos por região (abaixo dos 3.000 do OpenFreeMap, com folga para estilo, fontes e ícones). */
const val MAX_BLOCOS_REGIAO = 2000
const val ZOOM_MAXIMO_REGIAO = 14 // os blocos vetoriais vão até o 14; acima disso o mapa amplia os do 14

data class Ponto(val lat: Double, val lon: Double)

data class Limites(val norte: Double, val sul: Double, val leste: Double, val oeste: Double)

/** Caixa que contém um círculo de [raioKm] em volta do centro. */
fun limitesDoRaio(centro: Ponto, raioKm: Double): Limites {
    val dLat = Math.toDegrees(raioKm / 6371.0)
    val dLon = Math.toDegrees(raioKm / (6371.0 * cos(Math.toRadians(centro.lat)).coerceAtLeast(0.01)))
    return Limites((centro.lat + dLat).coerceAtMost(85.0), (centro.lat - dLat).coerceAtLeast(-85.0),
        (centro.lon + dLon).coerceAtMost(180.0), (centro.lon - dLon).coerceAtLeast(-180.0))
}

/** Pontos de um círculo (para desenhar a área da região no mapa). */
fun circulo(centro: Ponto, raioKm: Double, n: Int = 64): List<Ponto> = (0..n).map { i ->
    val b = 2 * PI * i / n
    val d = raioKm / 6371.0
    val la1 = Math.toRadians(centro.lat); val lo1 = Math.toRadians(centro.lon)
    val la2 = asin(sin(la1) * cos(d) + cos(la1) * sin(d) * cos(b))
    val lo2 = lo1 + atan2(sin(b) * sin(d) * cos(la1), cos(d) - sin(la1) * sin(la2))
    Ponto(Math.toDegrees(la2), Math.toDegrees(lo2))
}

private fun blocoX(lon: Double, z: Int): Int = floor((lon + 180) / 360 * (1 shl z)).toInt().coerceIn(0, (1 shl z) - 1)
private fun blocoY(lat: Double, z: Int): Int {
    val r = Math.toRadians(lat.coerceIn(-85.0511, 85.0511))
    return floor((1 - ln(tan(r) + 1 / cos(r)) / PI) / 2 * (1 shl z)).toInt().coerceIn(0, (1 shl z) - 1)
}

/** Quantos blocos uma região tem do zoom 0 até [zoomMax]. */
fun blocosDaRegiao(l: Limites, zoomMax: Int): Long = (0..zoomMax).sumOf { z ->
    val nx = blocoX(l.leste, z) - blocoX(l.oeste, z) + 1
    val ny = blocoY(l.sul, z) - blocoY(l.norte, z) + 1
    nx.toLong() * ny
}

/** Maior zoom (até 14) que cabe no limite de blocos. Devolve o zoom e quantos blocos dá. */
fun zoomQueCabe(l: Limites, limite: Int = MAX_BLOCOS_REGIAO): Pair<Int, Long> {
    for (z in ZOOM_MAXIMO_REGIAO downTo 8) {
        val n = blocosDaRegiao(l, z)
        if (n <= limite) return z to n
    }
    return 8 to blocosDaRegiao(l, 8)
}

/** O que cada zoom máximo permite ver, para explicar na tela. */
fun detalheDoZoom(z: Int): String = when {
    z >= 14 -> "ruas, números e lugares"
    z >= 13 -> "ruas e bairros"
    z >= 12 -> "ruas principais"
    z >= 10 -> "estradas e cidades"
    else -> "só estradas grandes e cidades"
}

/** Resultado de busca por nome. */
data class Lugar(val nome: String, val detalhe: String, val ponto: Ponto, val tipo: String)

private var ultimaBusca = 0L

/**
 * Busca cidades ou lugares pelo nome no Nominatim. Só cidades: [cidades] = true.
 * Respeita 1 busca por segundo e manda um User-Agent do app. Precisa de internet.
 */
suspend fun buscarLugar(texto: String, cidades: Boolean): List<Lugar> = withContext(Dispatchers.IO) {
    val espera = 1100 - (System.currentTimeMillis() - ultimaBusca)
    if (espera > 0) delay(espera)
    ultimaBusca = System.currentTimeMillis()
    val q = URLEncoder.encode(texto.trim(), "UTF-8")
    val url = URL("https://nominatim.openstreetmap.org/search?q=$q&format=jsonv2&limit=8&accept-language=pt-BR" + if (cidades) "&featureType=city" else "")
    val con = (url.openConnection() as HttpURLConnection).apply {
        setRequestProperty("User-Agent", USER_AGENT_MAPA)
        connectTimeout = 10_000; readTimeout = 15_000
    }
    try {
        if (con.responseCode != 200) error("O serviço de busca respondeu ${con.responseCode}. Tente de novo daqui a pouco.")
        val arr = JSONArray(con.inputStream.bufferedReader().readText())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val partes = o.getString("display_name").split(", ")
            Lugar(o.optString("name").ifBlank { partes.first() }, partes.drop(1).joinToString(", "),
                Ponto(o.getString("lat").toDouble(), o.getString("lon").toDouble()), o.optString("type"))
        }
    } finally { con.disconnect() }
}

/** Contornos dos países (embutidos) para responder "em que país fica este ponto", sem internet. */
object Paises {
    private class Pais(val nome: String, val aneis: List<DoubleArray>) // cada anel: lon0, lat0, lon1, lat1...

    @Volatile private var lista: List<Pais>? = null

    fun geojson(c: Context): String = c.assets.open("mapa/paises.geojson").bufferedReader().readText()

    private fun carregar(c: Context): List<Pais> = lista ?: synchronized(this) {
        lista ?: run {
            val br = Locale.forLanguageTag("pt-BR")
            val feats = JSONObject(geojson(c)).getJSONArray("features")
            (0 until feats.length()).map { i ->
                val f = feats.getJSONObject(i)
                val p = f.getJSONObject("properties")
                val iso = p.optString("iso").takeIf { it.length == 2 }
                val nome = iso?.let { Locale.Builder().setRegion(it).build().getDisplayCountry(br) }?.takeIf { it.isNotBlank() && it != iso } ?: p.optString("nome")
                val g = f.getJSONObject("geometry")
                val coords = g.getJSONArray("coordinates")
                val poligonos = if (g.getString("type") == "Polygon") listOf(coords) else (0 until coords.length()).map { coords.getJSONArray(it) }
                // Só o anel externo de cada polígono (buracos raros nesta escala).
                Pais(nome, poligonos.map { pol ->
                    val anel = pol.getJSONArray(0)
                    DoubleArray(anel.length() * 2) { k -> anel.getJSONArray(k / 2).getDouble(k % 2) }
                })
            }.also { lista = it }
        }
    }

    /** Nome do país (em português do Brasil) onde fica o ponto, ou null no mar. */
    fun em(c: Context, p: Ponto): String? = carregar(c).firstOrNull { pais -> pais.aneis.any { dentro(it, p.lon, p.lat) } }?.nome

    private fun dentro(anel: DoubleArray, x: Double, y: Double): Boolean {
        var dentro = false
        var j = anel.size - 2
        var i = 0
        while (i < anel.size) {
            val xi = anel[i]; val yi = anel[i + 1]; val xj = anel[j]; val yj = anel[j + 1]
            if ((yi > y) != (yj > y) && x < (xj - xi) * (y - yi) / (yj - yi) + xi) dentro = !dentro
            j = i; i += 2
        }
        return dentro
    }
}

/** Lê "-23.55, -46.63", "-23,55 -46,63" ou "23°33'S 46°38'O". null se não der. */
fun lerCoordenadas(texto: String): Ponto? {
    val t = texto.trim().uppercase()
    Regex("""^(-?\d+(?:[.,]\d+)?)\s*[,; ]\s*(-?\d+(?:[.,]\d+)?)$""").matchEntire(t)?.let { m ->
        val lat = m.groupValues[1].replace(',', '.').toDouble(); val lon = m.groupValues[2].replace(',', '.').toDouble()
        return if (lat in -90.0..90.0 && lon in -180.0..180.0) Ponto(lat, lon) else null
    }
    val gms = Regex("""(\d+)°\s*(\d+)?'?\s*(\d+(?:[.,]\d+)?)?"?\s*([NSLOEW])""").findAll(t).toList()
    if (gms.size == 2) {
        fun valor(m: MatchResult): Double {
            val v = m.groupValues[1].toDouble() + (m.groupValues[2].toDoubleOrNull() ?: 0.0) / 60 + (m.groupValues[3].replace(',', '.').toDoubleOrNull() ?: 0.0) / 3600
            return if (m.groupValues[4] in listOf("S", "O", "W")) -v else v
        }
        val a = gms[0]; val b = gms[1]
        val (mLat, mLon) = if (a.groupValues[4] in listOf("N", "S")) a to b else b to a
        val lat = valor(mLat); val lon = valor(mLon)
        if (lat in -90.0..90.0 && lon in -180.0..180.0) return Ponto(lat, lon)
    }
    return null
}
