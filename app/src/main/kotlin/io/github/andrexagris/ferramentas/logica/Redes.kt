package io.github.andrexagris.ferramentas.logica

import java.net.IDN
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

/*
 * Contas e limpezas de rede, sem Android: endereço digitado, MAC, qualidade do sinal e escolha do canal Wi-Fi.
 */

/**
 * O endereço que a pessoa quis dizer: aceita o link inteiro colado do navegador ("https://www.site.com/pagina")
 * e devolve só o host ("www.site.com"). null quando não dá um endereço válido.
 */
fun limparEndereco(texto: String): String? {
    var s = texto.trim().replace(Regex("^[A-Za-z][A-Za-z0-9+.-]*://"), "")
    s = s.substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@')
    if (s.startsWith("[")) s = s.substring(1).substringBefore(']')
    else if (s.count { it == ':' } == 1) s = s.substringBefore(':')
    s = s.trimEnd('.')
    if (s.isEmpty() || s.any { it.isWhitespace() }) return null
    if (s.count { it == ':' } >= 2) return s.takeIf { Regex("[0-9A-Fa-f:.]+(%[A-Za-z0-9]+)?").matches(it) }
    if (Regex("[0-9.]+").matches(s)) {
        val p = s.split('.')
        return s.takeIf { p.size == 4 && p.all { n -> n.toIntOrNull() in 0..255 } }
    }
    val ascii = runCatching { IDN.toASCII(s) }.getOrNull()?.lowercase() ?: return null
    val parte = Regex("[a-z0-9_]([a-z0-9_-]{0,61}[a-z0-9_])?")
    return ascii.takeIf { it.length <= 253 && it.split('.').all(parte::matches) }
}

/** Os 6 bytes de um MAC em qualquer escrita comum (AA:BB…, AA-BB…, AABB.CCDD…, AABBCC…). null se inválido. */
fun lerMac(texto: String): ByteArray? {
    val hex = texto.filterNot { it in ":-. " }
    if (hex.length != 12 || hex.any { it !in "0123456789abcdefABCDEF" }) return null
    return hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
}

fun formatarMac(b: ByteArray): String = b.joinToString(":") { "%02X".format(it.toInt() and 255) }

/** Qualidade do sinal Wi-Fi em palavras, pelo RSSI em dBm. */
fun qualidadeWifi(dbm: Int): String = when {
    dbm >= -55 -> "Ótimo"
    dbm >= -67 -> "Bom"
    dbm >= -75 -> "Fraco"
    else -> "Muito fraco"
}

/** Rede vista na busca: faixa que ela ocupa (centro e largura em MHz) e com que força chega aqui. */
data class RedeNoAr(val centroMhz: Int, val larguraMhz: Int, val dbm: Int)

/** Opção de canal para pôr no roteador. interferenciaDbm: soma das outras redes que caem nela; null = nenhuma. */
data class OpcaoCanal(val canal: Int, val ate: Int, val dfs: Boolean, val interferenciaDbm: Double?) {
    val nome: String get() = if (ate == canal) "Canal $canal" else "Canais $canal a $ate"
}

/** Soma a potência (em mW, não em dBm) das redes que invadem a faixa. */
private fun interferencia(redes: List<RedeNoAr>, centro: Double, largura: Int): Double? =
    redes.filter { abs(it.centroMhz - centro) < (it.larguraMhz + largura) / 2.0 }
        .sumOf { 10.0.pow(it.dbm / 10.0) }.takeIf { it > 0 }?.let { 10 * log10(it) }

/** 2,4 GHz: só 1, 6 e 11 não se sobrepõem entre si. Da menos para a mais ocupada. */
fun canais24(redes: List<RedeNoAr>): List<OpcaoCanal> =
    listOf(1, 6, 11).map { OpcaoCanal(it, it, false, interferencia(redes, 2407.0 + it * 5, 20)) }.sortedBy { it.interferenciaDbm ?: -200.0 }

/**
 * 5 GHz em blocos de 80 MHz, a largura que os roteadores usam. No empate ganham os blocos sem DFS (36 e 149):
 * nos outros o roteador é obrigado a escutar radares antes de ligar e pode trocar de canal sozinho.
 */
fun canais5(redes: List<RedeNoAr>): List<OpcaoCanal> =
    listOf(36 to false, 149 to false, 52 to true, 100 to true, 116 to true, 132 to true)
        .map { (c, dfs) -> OpcaoCanal(c, c + 12, dfs, interferencia(redes, 5000.0 + (c + 6) * 5, 80)) }
        .sortedWith(compareBy({ it.interferenciaDbm ?: -200.0 }, { it.dfs }))

fun textoOcupacao(dbm: Double?): String = when {
    dbm == null -> "Livre"
    dbm < -80 -> "Pouco ocupado"
    dbm < -65 -> "Ocupado"
    else -> "Muito ocupado"
}

/** Diferença em relação ao período anterior, em texto. null quando não há com o que comparar. */
fun textoComparacao(agora: Long, antes: Long): String? {
    if (antes <= 0) return null
    val p = (agora - antes) * 100.0 / antes
    return when {
        abs(p) < 1 -> "Igual"
        p > 999 -> "Mais de 10 vezes maior"
        else -> "${"%.0f".format(abs(p))}% ${if (p > 0) "a mais" else "a menos"}"
    }
}

/** Os campos que interessam de uma resposta de whois, com os nomes que o Registro.br e os registros gerais usam. */
fun resumoWhois(texto: String): List<Pair<String, String>> {
    fun campo(vararg nomes: String): String? = nomes.firstNotNullOfOrNull { n -> Regex("(?im)^\\s*${Regex.escape(n)}:[ \\t]*(\\S.*)$").find(texto)?.groupValues?.get(1)?.trim() }
    fun data(v: String?): String? = v?.let { t ->
        Regex("^(\\d{4})-?(\\d{2})-?(\\d{2})").find(t)?.destructured?.let { (a, m, d) -> "$d/$m/$a" } ?: t
    }
    return listOf(
        "Dono" to campo("Registrant Organization", "owner", "OrgName", "org-name"),
        "Empresa de registro" to campo("Registrar"),
        "Criado em" to data(campo("Creation Date", "created", "RegDate")),
        "Vence em" to data(campo("Registry Expiry Date", "Registrar Registration Expiration Date", "expires")),
        "Faixa de IPs" to campo("NetRange", "inetnum"),
        "País" to campo("Registrant Country", "country"),
    ).mapNotNull { (r, v) -> v?.let { r to it } }
}

/** Link pronto para gravar ou abrir: põe https:// quando falta. null se não for um endereço completo. */
fun completarLink(texto: String): String? {
    val t = texto.trim()
    if (t.isEmpty() || t.any { it.isWhitespace() }) return null
    val esquema = Regex("^([A-Za-z][A-Za-z0-9+.-]*):(.*)$").find(t)
    if (esquema != null && !t.contains("://")) {
        val (e, resto) = esquema.destructured
        // "site.com:8080" também casa com esquema:resto; só estes têm esquema sem barras.
        if (e.lowercase() in listOf("tel", "mailto", "geo", "sms")) return t.takeIf { resto.isNotBlank() }
    }
    val url = if ("://" in t) t else "https://$t"
    if (!url.startsWith("http", true)) return url.takeIf { it.substringAfter("://").isNotBlank() }
    return url.takeIf { limparEndereco(it)?.let { h -> '.' in h || ':' in h } == true }
}
