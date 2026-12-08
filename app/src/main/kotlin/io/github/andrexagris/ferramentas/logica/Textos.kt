package io.github.andrexagris.ferramentas.logica

import java.math.BigInteger
import java.text.Normalizer
import java.util.Base64

/** Letras estilizadas em Unicode, texto invertido, cifras, Morse e bases numéricas. Código puro, testado. */
object Textos {
    // ------------------------------------------------------------------ Letras estilizadas

    /** Um estilo: nome e a função que troca cada letra. */
    class Estilo(val nome: String, val converter: (String) -> String)

    private fun cp(c: Int) = String(Character.toChars(c))

    /** Alfabeto matemático do Unicode a partir das maiúsculas A, minúsculas a e dígitos 0 (null = mantém). */
    private fun alfabeto(maiuscula: Int, minuscula: Int, digito: Int? = null, excecoes: Map<Char, Int> = emptyMap()): (String) -> String = { s ->
        val sb = StringBuilder()
        for (ch in Normalizer.normalize(s, Normalizer.Form.NFD)) {
            when {
                excecoes.containsKey(ch) -> sb.append(cp(excecoes.getValue(ch)))
                ch in 'A'..'Z' -> sb.append(cp(maiuscula + (ch - 'A')))
                ch in 'a'..'z' -> sb.append(cp(minuscula + (ch - 'a')))
                ch in '0'..'9' && digito != null -> sb.append(cp(digito + (ch - '0')))
                else -> sb.append(ch)
            }
        }
        // Acentos continuam como sinais combinantes sobre a letra estilizada.
        sb.toString()
    }

    private fun combinante(marca: Char): (String) -> String = { s -> s.flatMap { if (it.isWhitespace()) listOf(it) else listOf(it, marca) }.joinToString("") }

    private val circulos: (String) -> String = { s ->
        Normalizer.normalize(s, Normalizer.Form.NFD).filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }.map { ch ->
            when (ch) {
                in 'A'..'Z' -> cp(0x24B6 + (ch - 'A'))
                in 'a'..'z' -> cp(0x24D0 + (ch - 'a'))
                '0' -> cp(0x24EA)
                in '1'..'9' -> cp(0x2460 + (ch - '1'))
                else -> ch.toString()
            }
        }.joinToString("")
    }

    private val circulosCheios: (String) -> String = { s ->
        Normalizer.normalize(s, Normalizer.Form.NFD).filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }.map { ch ->
            when (ch.uppercaseChar()) {
                in 'A'..'Z' -> cp(0x1F150 + (ch.uppercaseChar() - 'A'))
                '0' -> cp(0x24FF)
                in '1'..'9' -> cp(0x2776 + (ch - '1'))
                else -> ch.toString()
            }
        }.joinToString("")
    }

    private val quadrados: (String) -> String = { s ->
        Normalizer.normalize(s, Normalizer.Form.NFD).filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }.map { ch ->
            if (ch.uppercaseChar() in 'A'..'Z') cp(0x1F130 + (ch.uppercaseChar() - 'A')) else ch.toString()
        }.joinToString("")
    }

    private val larga: (String) -> String = { s -> s.map { if (it in '!'..'~') (it.code + 0xFEE0).toChar() else if (it == ' ') '　' else it }.joinToString("") }

    private const val VERSALETES = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀꜱᴛᴜᴠᴡxʏᴢ"
    private val versaletes: (String) -> String = { s ->
        Normalizer.normalize(s, Normalizer.Form.NFD).filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
            .map { if (it.lowercaseChar() in 'a'..'z') VERSALETES[it.lowercaseChar() - 'a'] else it }.joinToString("")
    }

    val estilos: List<Estilo> = listOf(
        Estilo("Negrito", alfabeto(0x1D400, 0x1D41A, 0x1D7CE)),
        Estilo("Itálico", alfabeto(0x1D434, 0x1D44E, excecoes = mapOf('h' to 0x210E))),
        Estilo("Negrito e itálico", alfabeto(0x1D468, 0x1D482)),
        Estilo("Sem serifa negrito", alfabeto(0x1D5D4, 0x1D5EE, 0x1D7EC)),
        Estilo("Sem serifa itálico", alfabeto(0x1D608, 0x1D622)),
        Estilo("Cursiva", alfabeto(0x1D4D0, 0x1D4EA)), // a versão negrito, que existe completa em todas as fontes
        Estilo("Gótica", alfabeto(0x1D56C, 0x1D586)),
        Estilo("Contorno", alfabeto(0x1D538, 0x1D552, 0x1D7D8, mapOf('C' to 0x2102, 'H' to 0x210D, 'N' to 0x2115, 'P' to 0x2119, 'Q' to 0x211A, 'R' to 0x211D, 'Z' to 0x2124))),
        Estilo("Máquina de escrever", alfabeto(0x1D670, 0x1D68A, 0x1D7F6)),
        Estilo("Em círculos", circulos),
        Estilo("Em círculos cheios", circulosCheios),
        Estilo("Em quadrados", quadrados),
        Estilo("Versaletes", versaletes),
        Estilo("Largo", larga),
        Estilo("Sublinhado", combinante('̲')),
        Estilo("Riscado", combinante('̶')),
        Estilo("Barra", combinante('̸')),
        Estilo("De cabeça para baixo", ::deCabecaParaBaixo),
    )

    // ------------------------------------------------------------------ Inverter

    /** De trás para frente, sem quebrar emojis nem letras com acento (inverte por grafema). */
    fun inverter(s: String): String {
        val it = java.text.BreakIterator.getCharacterInstance()
        it.setText(s)
        val partes = ArrayList<String>()
        var ini = it.first()
        var fim = it.next()
        while (fim != java.text.BreakIterator.DONE) { partes += s.substring(ini, fim); ini = fim; fim = it.next() }
        return partes.asReversed().joinToString("")
    }

    private val virado: Map<Char, String> = run {
        val de = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789.,!?'\"()[]{}<>_&;"
        val para = listOf(
            "ɐ", "q", "ɔ", "p", "ǝ", "ɟ", "ƃ", "ɥ", "ᴉ", "ɾ", "ʞ", "l", "ɯ", "u", "o", "d", "b", "ɹ", "s", "ʇ", "n", "ʌ", "ʍ", "x", "ʎ", "z",
            "∀", "ᗺ", "Ɔ", "ᗡ", "Ǝ", "Ⅎ", "⅁", "H", "I", "ſ", "ꓘ", "˥", "W", "N", "O", "Ԁ", "Ό", "ᴚ", "S", "⊥", "∩", "Λ", "M", "X", "⅄", "Z",
            "0", "Ɩ", "ᄅ", "Ɛ", "ㄣ", "ϛ", "9", "ㄥ", "8", "6", ".", "'", "¡", "¿", ",", "„", ")", "(", "]", "[", "}", "{", ">", "<", "‾", "⅋", "؛",
        ).map { if (it == ".") "˙" else it }
        de.toList().zip(para).toMap()
    }

    /** De cabeça para baixo: troca cada letra pela parecida virada e inverte a ordem. Acentos saem. */
    fun deCabecaParaBaixo(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).filter { Character.getType(it) != Character.NON_SPACING_MARK.toInt() }
            .reversed().map { virado[it] ?: it.toString() }.joinToString("")

    // ------------------------------------------------------------------ Contar e transformar

    fun semAcentos(s: String): String = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    fun palavras(s: String): Int = Regex("[\\p{L}\\p{N}]+(?:['’-][\\p{L}\\p{N}]+)*").findAll(s).count()

    /** Caracteres visíveis (grafemas), contando emojis como 1. */
    fun caracteres(s: String): Int {
        val it = java.text.BreakIterator.getCharacterInstance()
        it.setText(s)
        var n = 0
        while (it.next() != java.text.BreakIterator.DONE) n++
        return n
    }

    private val minusculasTitulo = setOf("a", "o", "as", "os", "e", "de", "da", "do", "das", "dos", "em", "na", "no", "nas", "nos", "por", "para", "com", "um", "uma")

    /** "Primeira Letra Maiúscula", deixando artigos e preposições em minúscula (menos no começo). */
    fun titulo(s: String): String {
        var primeira = true
        return Regex("\\p{L}+").replace(s.lowercase()) { m ->
            val w = m.value
            val r = if (!primeira && w in minusculasTitulo) w else w.replaceFirstChar { it.titlecase() }
            primeira = false
            r
        }
    }

    /** "Primeira letra de cada frase maiúscula." */
    fun frase(s: String): String {
        var inicio = true
        return buildString {
            for (ch in s.lowercase()) {
                if (inicio && ch.isLetter()) { append(ch.titlecaseChar()); inicio = false } else append(ch)
                if (ch == '.' || ch == '!' || ch == '?' || ch == '\n') inicio = true
            }
        }
    }

    // ------------------------------------------------------------------ Cifras

    enum class Cifra(val nome: String, val chave: String?, val explicacao: String) {
        Cesar("Cifra de César", "Deslocamento (número)", "Cada letra anda N casas no alfabeto (com 3: A vira D)."),
        Vigenere("Vigenère", "Palavra-chave", "Como César, mas o deslocamento muda a cada letra, seguindo as letras da palavra-chave."),
        Atbash("Atbash", null, "O alfabeto ao contrário: A vira Z, B vira Y. Cifrar e decifrar é a mesma coisa."),
        Rot13("ROT13", null, "César com 13: cifrar e decifrar é a mesma coisa."),
        Base64("Base64", null, "Codificação de bytes em letras e números, comum em e-mail e na web. Não é segredo."),
        Hexadecimal("Hexadecimal", null, "Cada byte do texto (UTF-8) em dois dígitos de 0 a F."),
        Binario("Binário", null, "Cada byte do texto (UTF-8) em oito zeros e uns."),
        Url("Codificação de URL", null, "Troca espaços e acentos por %XX, como nos endereços da web."),
        Morse("Código Morse", null, "Pontos e traços; letras separadas por espaço e palavras por barra."),
        Inverso("Texto invertido", null, "De trás para frente."),
        Xor("XOR com chave", "Chave (texto)", "Cada byte do texto combinado com a chave por XOR; o resultado sai em hexadecimal."),
    }

    class ErroCifra(msg: String) : Exception(msg)

    private fun deslocar(ch: Char, n: Int): Char {
        val base = when (ch) { in 'a'..'z' -> 'a'; in 'A'..'Z' -> 'A'; else -> return ch }
        return base + (((ch - base) + n) % 26 + 26) % 26
    }

    private fun letrasSemAcento(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

    fun aplicar(c: Cifra, texto: String, chave: String, decifrar: Boolean): String = when (c) {
        Cifra.Cesar -> {
            val n = chave.trim().toIntOrNull() ?: throw ErroCifra("Digite um número para o deslocamento, como 3.")
            letrasSemAcento(texto).map { deslocar(it, if (decifrar) -n else n) }.joinToString("")
        }
        Cifra.Vigenere -> {
            val k = letrasSemAcento(chave).filter { it.isLetter() && it.lowercaseChar() in 'a'..'z' }.lowercase()
            if (k.isEmpty()) throw ErroCifra("Digite uma palavra-chave só com letras.")
            var i = 0
            letrasSemAcento(texto).map { ch ->
                if (ch.lowercaseChar() in 'a'..'z') { val n = k[i % k.length] - 'a'; i++; deslocar(ch, if (decifrar) -n else n) } else ch
            }.joinToString("")
        }
        Cifra.Atbash -> letrasSemAcento(texto).map { ch ->
            when (ch) { in 'a'..'z' -> 'z' - (ch - 'a'); in 'A'..'Z' -> 'Z' - (ch - 'A'); else -> ch }
        }.joinToString("")
        Cifra.Rot13 -> letrasSemAcento(texto).map { deslocar(it, 13) }.joinToString("")
        Cifra.Base64 -> if (decifrar) runCatching { String(Base64.getDecoder().decode(texto.trim().replace(Regex("\\s"), "")), Charsets.UTF_8) }
            .getOrElse { throw ErroCifra("Isso não é Base64 válido.") }
            else Base64.getEncoder().encodeToString(texto.toByteArray(Charsets.UTF_8))
        Cifra.Hexadecimal -> if (decifrar) String(hexParaBytes(texto), Charsets.UTF_8) else texto.toByteArray(Charsets.UTF_8).joinToString(" ") { "%02X".format(it) }
        Cifra.Binario -> if (decifrar) {
            val grupos = texto.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (grupos.any { g -> g.any { it != '0' && it != '1' } || g.length > 8 }) throw ErroCifra("Use grupos de até 8 zeros e uns separados por espaço.")
            String(grupos.map { it.toInt(2).toByte() }.toByteArray(), Charsets.UTF_8)
        } else texto.toByteArray(Charsets.UTF_8).joinToString(" ") { (it.toInt() and 0xFF).toString(2).padStart(8, '0') }
        Cifra.Url -> if (decifrar) runCatching { java.net.URLDecoder.decode(texto, "UTF-8") }.getOrElse { throw ErroCifra("Há um % sem dois dígitos hexadecimais depois.") }
            else java.net.URLEncoder.encode(texto, "UTF-8").replace("+", "%20")
        Cifra.Morse -> if (decifrar) Morse.decodificar(texto) else Morse.codificar(texto)
        Cifra.Inverso -> inverter(texto)
        Cifra.Xor -> {
            val k = chave.toByteArray(Charsets.UTF_8)
            if (k.isEmpty()) throw ErroCifra("Digite uma chave.")
            if (decifrar) {
                val b = hexParaBytes(texto)
                String(ByteArray(b.size) { (b[it].toInt() xor k[it % k.size].toInt()).toByte() }, Charsets.UTF_8)
            } else {
                val b = texto.toByteArray(Charsets.UTF_8)
                ByteArray(b.size) { (b[it].toInt() xor k[it % k.size].toInt()).toByte() }.joinToString(" ") { "%02X".format(it) }
            }
        }
    }

    fun hexParaBytes(s: String): ByteArray {
        val limpo = s.replace(Regex("[\\s:,-]|0x"), "")
        if (limpo.length % 2 != 0 || limpo.any { it.lowercaseChar() !in "0123456789abcdef" }) throw ErroCifra("Use pares de dígitos de 0 a 9 e A a F.")
        return ByteArray(limpo.length / 2) { limpo.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    }

    // ------------------------------------------------------------------ Bases numéricas

    /** Lê um inteiro (pode ser enorme e negativo) numa base de 2 a 36. Aceita espaços e _ como separadores. null se inválido. */
    fun lerBase(texto: String, base: Int): BigInteger? {
        val t = texto.trim().replace(" ", "").replace("_", "").let {
            when (base) { 16 -> it.removePrefix("0x").removePrefix("0X"); 2 -> it.removePrefix("0b"); 8 -> it.removePrefix("0o"); else -> it }
        }
        if (t.isEmpty() || t == "-") return null
        return runCatching { BigInteger(t, base) }.getOrNull()
    }

    /** Escreve em grupos (binário de 4 em 4, hex de 4 em 4, decimal de 3 em 3 com ponto). */
    fun escreverBase(n: BigInteger, base: Int, agrupar: Boolean = true): String {
        val neg = n.signum() < 0
        val s = n.abs().toString(base).uppercase()
        if (!agrupar) return (if (neg) "-" else "") + s
        val (tam, sep) = when (base) { 2 -> 4 to " "; 16 -> 4 to " "; 10 -> 3 to "."; 8 -> 3 to " "; else -> return (if (neg) "-" else "") + s }
        val g = s.reversed().chunked(tam).joinToString(sep).reversed()
        return (if (neg) "-" else "") + g
    }
}

/** Código Morse internacional (com os acentos convertidos para a letra sem acento). */
object Morse {
    val tabela: Map<Char, String> = mapOf(
        'A' to ".-", 'B' to "-...", 'C' to "-.-.", 'D' to "-..", 'E' to ".", 'F' to "..-.", 'G' to "--.", 'H' to "....", 'I' to "..", 'J' to ".---",
        'K' to "-.-", 'L' to ".-..", 'M' to "--", 'N' to "-.", 'O' to "---", 'P' to ".--.", 'Q' to "--.-", 'R' to ".-.", 'S' to "...", 'T' to "-",
        'U' to "..-", 'V' to "...-", 'W' to ".--", 'X' to "-..-", 'Y' to "-.--", 'Z' to "--..",
        '0' to "-----", '1' to ".----", '2' to "..---", '3' to "...--", '4' to "....-", '5' to ".....", '6' to "-....", '7' to "--...", '8' to "---..", '9' to "----.",
        '.' to ".-.-.-", ',' to "--..--", '?' to "..--..", '\'' to ".----.", '!' to "-.-.--", '/' to "-..-.", '(' to "-.--.", ')' to "-.--.-",
        '&' to ".-...", ':' to "---...", ';' to "-.-.-.", '=' to "-...-", '+' to ".-.-.", '-' to "-....-", '_' to "..--.-", '"' to ".-..-.", '@' to ".--.-.",
    )
    private val inversa = tabela.entries.associate { (k, v) -> v to k }

    /** "SOS" → "... --- ...", palavras separadas por " / ". Letras sem código são puladas. */
    fun codificar(texto: String): String =
        Textos.semAcentos(texto).uppercase().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
            .joinToString(" / ") { p -> p.mapNotNull { tabela[it] }.joinToString(" ") }

    /** Aceita pontos (. ou ·), traços (- _ − ou —), letras separadas por espaço e palavras por / ou dois espaços. */
    fun decodificar(codigo: String): String {
        val n = codigo.replace('·', '.').replace('•', '.').replace('_', '-').replace('−', '-').replace('—', '-').replace('–', '-')
        return n.trim().split(Regex("\\s*/\\s*|\\s{2,}|\\|")).filter { it.isNotBlank() }.joinToString(" ") { palavra ->
            palavra.trim().split(Regex("\\s+")).joinToString("") { inversa[it]?.toString() ?: "?" }
        }
    }

    /**
     * Sequência de ligado/desligado em unidades de tempo (padrão: ponto = 1, traço = 3, entre sinais 1, entre
     * letras 3, entre palavras 7). Cada par é (ligado, unidades).
     */
    fun sinais(texto: String): List<Pair<Boolean, Int>> {
        val r = ArrayList<Pair<Boolean, Int>>()
        val palavras = Textos.semAcentos(texto).uppercase().trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        palavras.forEachIndexed { ip, p ->
            val letras = p.mapNotNull { tabela[it] }
            letras.forEachIndexed { il, l ->
                l.forEachIndexed { isn, s ->
                    r += true to (if (s == '.') 1 else 3)
                    if (isn < l.length - 1) r += false to 1
                }
                if (il < letras.size - 1) r += false to 3
            }
            if (ip < palavras.size - 1) r += false to 7
        }
        return r
    }
}
