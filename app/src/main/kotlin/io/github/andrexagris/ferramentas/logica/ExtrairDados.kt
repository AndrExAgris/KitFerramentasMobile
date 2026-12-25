package io.github.andrexagris.ferramentas.logica

import java.time.LocalDate

/** Acha telefones, e-mails, datas, links, valores, CPF e CNPJ num texto. Código puro, testado. */
object ExtrairDados {
    enum class Tipo(val nome: String) {
        Telefone("Telefones"), Email("E-mails"), Data("Datas"), Link("Links"), Valor("Valores"), Cpf("CPF"), Cnpj("CNPJ"),
    }

    /** valido = false só para CPF e CNPJ escritos com pontuação cujos dígitos verificadores não conferem. */
    data class Achado(val tipo: Tipo, val texto: String, val valido: Boolean = true)

    // ---------------------------------------------------------------- Dígitos verificadores

    fun cpfValido(s: String): Boolean {
        val d = s.filter { it.isDigit() }.map { it - '0' }
        if (d.size != 11 || d.distinct().size == 1) return false
        fun dv(n: Int): Int { val r = (0 until n).sumOf { d[it] * (n + 1 - it) } % 11; return if (r < 2) 0 else 11 - r }
        return dv(9) == d[9] && dv(10) == d[10]
    }

    /** Aceita o CNPJ só de números e o alfanumérico (Receita Federal, desde julho de 2026): cada caractere vale o código ASCII menos 48. */
    fun cnpjValido(s: String): Boolean {
        val t = s.uppercase().filter { it in '0'..'9' || it in 'A'..'Z' }
        if (t.length != 14 || !t.takeLast(2).all { it.isDigit() } || t.toSet().size == 1) return false
        fun dv(n: Int): Int {
            var peso = 2; var soma = 0
            for (i in n - 1 downTo 0) { soma += (t[i].code - 48) * peso; peso = if (peso == 9) 2 else peso + 1 }
            val r = soma % 11
            return if (r < 2) 0 else 11 - r
        }
        return dv(12) == t[12] - '0' && dv(13) == t[13] - '0'
    }

    // ---------------------------------------------------------------- Padrões

    private val EMAIL = Regex("[A-Za-z0-9][A-Za-z0-9._%+-]{0,63}@[A-Za-z0-9-]{1,63}(?:\\.[A-Za-z0-9-]{1,63}){0,4}\\.[A-Za-z]{2,24}")
    private val LINK = Regex("(?i)(?:https?://|www\\.)[^\\s<>\"“”]+|(?<![\\w@.-])(?:[a-z0-9-]{1,63}\\.){1,4}(?:com|org|net|gov|edu|br)(?:\\.br)?(?![\\w.-]*@)\\b(?:/[^\\s<>\"“”]*)?")
    private val CNPJ_FORMATADO = Regex("(?<![\\w.])[0-9A-Z]{2}\\.\\s?[0-9A-Z]{3}\\.\\s?[0-9A-Z]{3}\\s?/\\s?[0-9A-Z]{4}\\s?-\\s?\\d{2}(?!\\w)")
    private val CNPJ_SOLTO = Regex("(?<![\\w.,/-])[0-9A-Z]{12}\\d{2}(?![\\w/-])")
    private val CPF_FORMATADO = Regex("(?<![\\d.])(?:\\d{3}\\.\\s?\\d{3}\\.\\s?\\d{3}\\s?-\\s?\\d{2}|\\d{9}-\\d{2})(?!\\d)")
    private val CPF_SOLTO = Regex("(?<![\\w.,/+-])\\d{11}(?![\\w/-])")
    private const val UNIDADES = "%|°|kg|mg|g|km|cm|mm|m²|m2|m³|m3|m|ml|l|kwh|h|min|s|x"
    private val VALOR = Regex("(?:R\\$|US\\$|U\\$|€|£|\\$)\\s?[-−]?\\s?\\d(?:[\\d.,]{0,20}\\d)?|(?<![\\d.,])\\d{1,3}(?:\\.\\d{3}){0,5},\\d{2}(?![\\d,]|\\s?(?i:$UNIDADES)(?![a-zA-Z]))")
    private val DATA_NUMERO = Regex("(?<![\\d/.-])(\\d{1,2})([/.-])(\\d{1,2})\\2(\\d{4}|\\d{2})(?![\\d/]|[.-]\\d)")
    private val DATA_ISO = Regex("(?<![\\d/.-])(\\d{4})-(\\d{2})-(\\d{2})(?![\\d/]|-\\d)")
    private val MESES = listOf("janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro")
    private val DATA_EXTENSO = Regex("(?i)(?<!\\d)(\\d{1,2})(?:º|o)?\\s+de\\s+(${MESES.joinToString("|")}|marco)(?:\\s+de\\s+(\\d{4}))?(?!\\d)")

    private const val ANTES = "(?<![\\d.,/-])"
    private const val DEPOIS = "(?!\\d|[.,/-]\\d)"
    private val TEL_BR = Regex("$ANTES(\\+?55[\\s.-]?)?(\\(\\s?0?\\d{2}\\s?\\)|0?\\d{2})[\\s.-]{0,2}(9[\\s.]?\\d{4}|[2-5]\\d{3})[\\s.-]?(\\d{4})$DEPOIS")
    private val TEL_0800 = Regex("${ANTES}0[389]00[\\s.-]?\\d{3}[\\s.-]?\\d{3,4}$DEPOIS|${ANTES}(?:400\\d|300\\d)[\\s.-]\\d{4}$DEPOIS")
    private val TEL_MUNDO = Regex("(?<![\\w+])\\+\\d{1,3}(?:[\\s.-]?\\(?\\d{1,4}\\)?){2,6}$DEPOIS")
    private val TEL_LOCAL = Regex("$ANTES(9\\d{4}|[2-5]\\d{3})-(\\d{4})$DEPOIS")
    private val DDDS = setOf(
        11, 12, 13, 14, 15, 16, 17, 18, 19, 21, 22, 24, 27, 28, 31, 32, 33, 34, 35, 37, 38, 41, 42, 43, 44, 45, 46, 47, 48, 49, 51, 53, 54, 55,
        61, 62, 63, 64, 65, 66, 67, 68, 69, 71, 73, 74, 75, 77, 79, 81, 82, 83, 84, 85, 86, 87, 88, 89, 91, 92, 93, 94, 95, 96, 97, 98, 99,
    )
    private val PALAVRA_TELEFONE = Regex("(?i)(?:tel|fone|cel|whats|zap|contato|ligue)[^\\d\\n]{0,20}$")
    private val PALAVRA_CPF = Regex("(?i)cpf[^\\d\\n]{0,15}$")
    private val PALAVRA_CNPJ = Regex("(?i)cnpj[^\\d\\n]{0,15}$")

    /** Tudo o que foi achado, por tipo, na ordem em que aparece e sem repetir. Tipos sem nada não entram no mapa. */
    fun extrair(texto: String): Map<Tipo, List<Achado>> {
        val achados = ArrayList<Pair<Int, Achado>>()
        val ocupado = java.util.BitSet(texto.length)
        fun livre(r: IntRange) = ocupado.nextSetBit(r.first).let { it < 0 || it > r.last }
        fun por(tipo: Tipo, r: IntRange, t: String = texto.substring(r), valido: Boolean = true, reservar: Boolean = true) {
            achados += r.first to Achado(tipo, t.replace(Regex("\\s+"), " ").trim(), valido)
            if (reservar) ocupado.set(r.first, r.last + 1)
        }
        fun antes(r: IntRange) = texto.substring((r.first - 30).coerceAtLeast(0), r.first)

        EMAIL.findAll(texto).forEach { por(Tipo.Email, it.range) }
        LINK.findAll(texto).filter { livre(it.range) }.forEach { m ->
            val t = limparLink(m.value)
            if (t.length > 4) por(Tipo.Link, m.range.first until m.range.first + t.length)
        }
        CNPJ_FORMATADO.findAll(texto).filter { livre(it.range) }.forEach { m ->
            por(Tipo.Cnpj, m.range, m.value.replace(" ", ""), cnpjValido(m.value))
        }
        CNPJ_SOLTO.findAll(texto).filter { livre(it.range) && cnpjValido(it.value) }.forEach { m ->
            // Com letras, uma palavra em maiúsculas poderia passar por acaso: só vale se "CNPJ" vier antes.
            if (m.value.all { it.isDigit() } || PALAVRA_CNPJ.containsMatchIn(antes(m.range))) por(Tipo.Cnpj, m.range)
        }
        CPF_FORMATADO.findAll(texto).filter { livre(it.range) }.forEach { m ->
            por(Tipo.Cpf, m.range, m.value.replace(" ", ""), cpfValido(m.value))
        }
        CPF_SOLTO.findAll(texto).filter { livre(it.range) && cpfValido(it.value) }.forEach { m ->
            // 11 dígitos também podem ser um celular com DDD. Sem a palavra "CPF" por perto, aparece nos dois.
            val celular = m.value.take(2).toInt() in DDDS && m.value[2] == '9'
            por(Tipo.Cpf, m.range, reservar = !celular || PALAVRA_CPF.containsMatchIn(antes(m.range)))
        }
        VALOR.findAll(texto).filter { livre(it.range) }.forEach { por(Tipo.Valor, it.range) }
        DATA_ISO.findAll(texto).filter { livre(it.range) }.forEach { m ->
            val (a, me, d) = m.destructured
            if (data(d, me, a)) por(Tipo.Data, m.range)
        }
        DATA_NUMERO.findAll(texto).filter { livre(it.range) }.forEach { m ->
            val (d, sep, me, a) = m.destructured
            // "1.2.10" é número de seção, não data: com ponto, só com o ano inteiro.
            if ((sep == "/" || a.length == 4) && data(d, me, if (a.length == 2) "20$a" else a)) por(Tipo.Data, m.range)
        }
        DATA_EXTENSO.findAll(texto).filter { livre(it.range) }.forEach { m ->
            val (d, mes, a) = m.destructured
            val n = MESES.indexOf(mes.lowercase().replace("marco", "março")) + 1
            if (data(d, n.toString(), a.ifEmpty { "2024" })) por(Tipo.Data, m.range)
        }
        TEL_0800.findAll(texto).filter { livre(it.range) }.forEach { por(Tipo.Telefone, it.range) }
        TEL_BR.findAll(texto).filter { livre(it.range) }.forEach { m ->
            val ddd = m.groupValues[2].filter { it.isDigit() }.toInt()
            val escrito = m.value.any { !it.isDigit() }
            val celular = m.groupValues[3].startsWith("9")
            // Dez números colados podem ser qualquer código: precisa de pontuação ou de "tel", "fone" antes.
            if (ddd in DDDS && (escrito || celular || PALAVRA_TELEFONE.containsMatchIn(antes(m.range)))) por(Tipo.Telefone, m.range)
        }
        TEL_MUNDO.findAll(texto).filter { livre(it.range) && it.value.count(Char::isDigit) in 8..15 }.forEach { por(Tipo.Telefone, it.range) }
        TEL_LOCAL.findAll(texto).filter { livre(it.range) }.forEach { m ->
            val (a, b) = m.destructured
            // "2020-2024" é um período, não um telefone.
            val anos = a.length == 4 && a.toInt() in 1900..2100 && b.toInt() in 1900..2100
            if (!anos) por(Tipo.Telefone, m.range)
        }
        return achados.sortedBy { it.first }.map { it.second }
            .distinctBy { it.tipo to chave(it) }
            .groupBy { it.tipo }.toSortedMap()
    }

    /** Para não repetir o mesmo dado escrito de dois jeitos ("529.982.247-25" e "52998224725"). */
    private fun chave(a: Achado): String = when (a.tipo) {
        Tipo.Cpf, Tipo.Cnpj -> a.texto.uppercase().filter { it.isLetterOrDigit() }
        Tipo.Telefone -> a.texto.filter { it.isDigit() }.let { if (it.length >= 12) it.removePrefix("55") else it }.removePrefix("0")
        Tipo.Email -> a.texto.lowercase()
        Tipo.Link -> a.texto.lowercase().removeSuffix("/")
        else -> a.texto.filterNot { it.isWhitespace() }
    }

    private fun data(d: String, m: String, a: String): Boolean = a.toInt() in 1800..2200 && runCatching { LocalDate.of(a.toInt(), m.toInt(), d.toInt()) }.isSuccess

    /** Tira a pontuação da frase que ficou grudada no fim do link. */
    private fun limparLink(s: String): String {
        var t = s
        while (t.isNotEmpty()) {
            val u = t.last()
            val sobra = u in ".,;:!?'\"*" || (u == ')' && t.count { it == ')' } > t.count { it == '(' }) || (u == ']' && '[' !in t)
            if (!sobra) break
            t = t.dropLast(1)
        }
        return t
    }
}
