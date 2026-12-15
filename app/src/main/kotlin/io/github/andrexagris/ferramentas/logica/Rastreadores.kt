package io.github.andrexagris.ferramentas.logica

/*
 * Auditor de privacidade (v0.10.0): detecção de rastreadores dentro dos APKs, sem Android (testada em LogicaTest).
 *
 * A lista vem do εxodus Privacy (ETIP). Cada rastreador tem assinaturas de código (prefixos de nomes de classe,
 * como "com.appsflyer.") e de rede (domínios, como "appsflyer\.com"). O εxodus procura as de código nos nomes
 * de classe do APK; aqui também, e além disso procura os domínios nos textos do código (as strings do DEX).
 */

data class Rastreador(
    val id: Int,
    val nome: String,
    val categorias: List<String>,
    val site: String,
    val codigo: List<String>,
    val rede: List<String>,
)

/** O que foi achado de um rastreador num app: por classe, por domínio ou pelos dois. */
data class Achado(val rastreador: Rastreador, val porCodigo: Boolean, val porRede: Boolean)

/** Categorias do εxodus em português. */
val CATEGORIAS_RASTREADOR = mapOf(
    "Advertisement" to "Publicidade",
    "Analytics" to "Análise de uso",
    "Crash reporting" to "Relatório de falhas",
    "Identification" to "Identificação",
    "Location" to "Localização",
    "Profiling" to "Perfil do usuário",
)

class DetectorRastreadores(val lista: List<Rastreador>) {
    /** Árvore de prefixos sobre o nome da classe com pontos ("com.appsflyer.AppsFlyerLib"). */
    private class No { val filhos = HashMap<Char, No>(4); var donos: MutableList<Int>? = null }

    private val raiz = No()
    /** Assinaturas que começam com ponto (".LigatusManager"): valem em qualquer lugar do nome. */
    private val trechos = ArrayList<Pair<String, Int>>()
    /** Domínios simples ("appsflyer.com"), conferidos pelo sufixo do host. */
    private val dominios = HashMap<String, MutableList<Int>>()
    /** Palavras sem ponto ("fidzup") e expressões (".*\.estimote\.com"): poucas, conferidas por expressão. */
    private val expressoes = ArrayList<Pair<Regex, Int>>()

    init {
        lista.forEachIndexed { i, r ->
            r.codigo.forEach { s ->
                if (s.startsWith(".")) trechos += s to i
                else {
                    var n = raiz
                    s.forEach { ch -> n = n.filhos.getOrPut(ch) { No() } }
                    (n.donos ?: ArrayList<Int>().also { n.donos = it }) += i
                }
            }
            r.rede.forEach { s ->
                val simples = s.replace("\\.", ".")
                when {
                    Regex("[a-z0-9-]+(\\.[a-z0-9-]+)+").matches(simples) -> dominios.getOrPut(simples) { ArrayList() } += i
                    else -> runCatching { Regex(s, RegexOption.IGNORE_CASE) }.getOrNull()?.let { expressoes += it to i }
                }
            }
        }
    }

    /** Índices dos rastreadores cujas assinaturas de código casam com o nome de classe (com pontos). */
    fun porClasse(nome: String, saida: MutableSet<Int>) {
        var n = raiz
        for (ch in nome) {
            n = n.filhos[ch] ?: break
            n.donos?.let { saida += it }
        }
        for ((t, i) in trechos) if (nome.contains(t)) saida += i
    }

    /** Índices dos rastreadores cujos domínios aparecem no texto (uma URL ou um host solto). */
    fun porTexto(texto: String, saida: MutableSet<Int>) {
        for (m in HOST.findAll(texto)) {
            val host = m.value.lowercase()
            // Confere o host inteiro e cada sufixo a partir de um ponto: "sdk.appsflyer.com", "appsflyer.com".
            var p = 0
            while (true) {
                dominios[host.substring(p)]?.let { saida += it }
                val q = host.indexOf('.', p)
                if (q < 0 || host.indexOf('.', q + 1) < 0) break
                p = q + 1
            }
            for ((re, i) in expressoes) if (re.containsMatchIn(host)) saida += i
        }
    }

    /**
     * Junta os achados de um app a partir das strings dos DEX. Nomes de classe chegam como descritores
     * ("Lcom/appsflyer/AppsFlyerLib;"); o resto é texto do código, onde estão as URLs.
     */
    fun analisar(strings: Sequence<String>): List<Achado> {
        val codigo = HashSet<Int>()
        val rede = HashSet<Int>()
        for (s in strings) {
            if (s.length > 2 && s[0] == 'L' && s[s.length - 1] == ';' && s.indexOf('/') > 0) {
                porClasse(s.substring(1, s.length - 1).replace('/', '.'), codigo)
            } else if (s.length in 4..300 && s.indexOf('.') > 0 && s.indexOf(' ') < 0) {
                porTexto(s, rede)
            }
        }
        return (codigo + rede).sorted().map { Achado(lista[it], it in codigo, it in rede) }
    }

    companion object {
        /** Um host com ponto e domínio de topo com letras, dentro de uma URL ou solto. */
        private val HOST = Regex("(?<![A-Za-z0-9.-])[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,24}(?![A-Za-z0-9-])")
    }
}

/**
 * Lê a tabela de strings de um arquivo DEX (classes.dex): é ali que ficam os nomes de todas as classes e os
 * textos fixos do código. Formato: string_ids_size em 0x38, string_ids_off em 0x3C; cada entrada aponta para
 * um ULEB128 (tamanho em UTF-16) seguido do texto em MUTF-8 terminado em zero.
 */
fun stringsDex(dex: ByteArray): Sequence<String> = sequence {
    if (dex.size < 0x70 || dex[0] != 'd'.code.toByte() || dex[1] != 'e'.code.toByte() || dex[2] != 'x'.code.toByte()) return@sequence
    val qtd = int32(dex, 0x38)
    val off = int32(dex, 0x3C)
    if (qtd <= 0 || off <= 0 || off.toLong() + qtd * 4L > dex.size) return@sequence
    for (i in 0 until qtd) {
        var p = int32(dex, off + 4 * i)
        if (p <= 0 || p >= dex.size) continue
        // Pula o ULEB128 do tamanho.
        while (p < dex.size && dex[p].toInt() and 0x80 != 0) p++
        p++
        var fim = p
        while (fim < dex.size && dex[fim] != 0.toByte()) fim++
        if (fim > p) yield(String(dex, p, fim - p, Charsets.UTF_8))
    }
}

private fun int32(b: ByteArray, p: Int): Int =
    (b[p].toInt() and 0xFF) or ((b[p + 1].toInt() and 0xFF) shl 8) or ((b[p + 2].toInt() and 0xFF) shl 16) or ((b[p + 3].toInt() and 0xFF) shl 24)
