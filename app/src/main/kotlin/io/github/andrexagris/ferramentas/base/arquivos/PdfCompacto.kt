package io.github.andrexagris.ferramentas.base.arquivos

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSBase
import com.tom_roush.pdfbox.cos.COSBoolean
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSFloat
import com.tom_roush.pdfbox.cos.COSInteger
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.cos.COSNumber
import com.tom_roush.pdfbox.cos.COSObject
import com.tom_roush.pdfbox.cos.COSStream
import com.tom_roush.pdfbox.cos.COSString
import com.tom_roush.pdfbox.pdmodel.PDDocument
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.IdentityHashMap
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream

/** Nível de "reduzir qualidade": quantos pontos por polegada as imagens guardam numa página do tamanho dela, e a qualidade do JPG. */
enum class NivelPdf(val rotulo: String, val pontos: Int, val qualidade: Int, val explica: String) {
    Leve("Leve", 200, 80, "Boa para imprimir"), Media("Média", 144, 65, "Boa para ler na tela"), Forte("Forte", 96, 45, "Para caber num limite de envio; letras de escaneado podem perder nitidez"),
}

/**
 * Compressão de PDF.
 * - Sem perda: grava o arquivo no formato mais enxuto do PDF 1.5 (objetos agrupados e comprimidos), aperta o que estava sem
 *   compressão, junta fluxos repetidos (a mesma fonte ou logotipo várias vezes) e deixa de fora o que nenhuma página usa.
 * - Reduzir qualidade: além disso, diminui e recomprime em JPG as imagens que ficam menores assim.
 */
object PdfCompacto {
    private val DEVICE_RGB = COSName.DEVICERGB
    private val DEVICE_GRAY = COSName.DEVICEGRAY

    // ---------------------------------------------------------------- Imagens

    /** Recomprime as imagens do documento, cada uma uma vez só. Devolve quantas mudaram. */
    fun reduzirImagens(d: PDDocument, nivel: NivelPdf, andamento: Andamento = { _, _ -> }): Int {
        val vistos = IdentityHashMap<COSBase, Boolean>()
        var mudou = 0
        val total = d.numberOfPages
        fun recursos(r: COSDictionary?, maxLado: Int, fundo: Int) {
            val xs = r?.getDictionaryObject(COSName.XOBJECT) as? COSDictionary ?: return
            for (k in xs.keySet().toList()) {
                val s = xs.getDictionaryObject(k) as? COSStream ?: continue
                if (vistos.put(s, true) != null) continue
                when (s.getNameAsString(COSName.SUBTYPE)) {
                    "Image" -> if (runCatching { reduzirImagem(s, maxLado, nivel.qualidade) }.getOrDefault(false)) mudou++
                    "Form" -> if (fundo < 5) recursos(s.getDictionaryObject(COSName.RESOURCES) as? COSDictionary, maxLado, fundo + 1)
                }
            }
        }
        for (i in 0 until total) {
            andamento(i, total)
            val p = d.getPage(i)
            val maxLado = (maxOf(p.cropBox.width, p.cropBox.height) / 72 * nivel.pontos).toInt().coerceIn(300, 6000)
            recursos(p.resources?.cosObject, maxLado, 0)
        }
        return mudou
    }

    private fun filtros(s: COSStream): List<String> = when (val f = s.filters) {
        is COSName -> listOf(f.name)
        is COSArray -> (0 until f.size()).map { (f.getObject(it) as? COSName)?.name ?: "?" }
        else -> emptyList()
    }

    /** Quantos componentes de cor, se for um espaço que vira RGB ou cinza sem mudar a cor: 3, 1 ou null. */
    private fun componentes(s: COSStream): Int? = when (val cs = s.getDictionaryObject(COSName.COLORSPACE, COSName.CS)) {
        DEVICE_RGB -> 3
        DEVICE_GRAY -> 1
        is COSArray -> when ((cs.getObject(0) as? COSName)?.name) {
            "ICCBased" -> (cs.getObject(1) as? COSStream)?.getInt(COSName.N)?.takeIf { it == 3 || it == 1 }
            "CalRGB" -> 3
            "CalGray" -> 1
            else -> null
        }
        else -> null
    }

    private fun reduzirImagem(s: COSStream, maxLado: Int, qualidade: Int): Boolean {
        val w = s.getInt(COSName.WIDTH, COSName.W); val h = s.getInt(COSName.HEIGHT, COSName.H)
        val antes = s.length
        if (w <= 0 || h <= 0 || antes < 8_000) return false
        // Máscaras, cor transparente, imagem de 1 bit e cores de impressão (CMYK) ficam como estão: o JPG estragaria.
        if (s.getBoolean(COSName.IMAGE_MASK, false) || s.getDictionaryObject(COSName.MASK) is COSArray || s.containsKey(COSName.DECODE)) return false
        if ((s.getDictionaryObject(COSName.SMASK) as? COSDictionary)?.containsKey(COSName.getPDFName("Matte")) == true) return false
        val comp = componentes(s) ?: return false
        if (s.getInt(COSName.BITS_PER_COMPONENT, COSName.BPC, 8) != 8) return false
        val filtros = filtros(s)
        var passo = 1
        while (maxOf(w, h) / (passo * 2) >= maxLado) passo *= 2
        val b: Bitmap = when {
            filtros == listOf("DCTDecode") -> {
                val o = BitmapFactory.Options().apply { inSampleSize = passo }
                val bmp = s.createRawInputStream().use { BitmapFactory.decodeStream(it, null, o) } ?: return false
                bmp
            }
            filtros.all { it in setOf("FlateDecode", "LZWDecode", "RunLengthDecode", "ASCII85Decode", "ASCIIHexDecode") } ->
                s.createInputStream().use { lerPontos(it, w, h, comp, passo) } ?: return false
            else -> return false
        }
        val menor = Imagens.reduzirPara(b, maxLado)
        val novo = Imagens.paraJpeg(menor, qualidade)
        if (menor !== b) menor.recycle()
        val nw = menor.width; val nh = menor.height
        b.recycle()
        if (novo.size >= antes * 0.95) return false
        // O JPG do Android sai sempre com 3 componentes, também para imagem cinza.
        s.createRawOutputStream().use { it.write(novo) }
        s.setItem(COSName.FILTER, COSName.DCT_DECODE)
        s.removeItem(COSName.DECODE_PARMS); s.removeItem(COSName.getPDFName("DP"))
        s.setInt(COSName.WIDTH, nw); s.setInt(COSName.HEIGHT, nh); s.removeItem(COSName.W); s.removeItem(COSName.H)
        s.setInt(COSName.BITS_PER_COMPONENT, 8)
        if (comp == 1) s.setItem(COSName.COLORSPACE, DEVICE_RGB)
        s.removeItem(COSName.METADATA)
        return true
    }

    /** Lê os pontos linha a linha, já juntando de [passo] em [passo]: uma página escaneada a 600 pontos não precisa caber inteira na memória. */
    private fun lerPontos(e: InputStream, w: Int, h: Int, comp: Int, passo: Int): Bitmap? {
        val nw = w / passo; val nh = h / passo
        if (nw < 1 || nh < 1 || nw.toLong() * nh > 40_000_000) return null
        val b = Bitmap.createBitmap(nw, nh, Bitmap.Config.ARGB_8888)
        val linha = ByteArray(w * comp)
        val soma = IntArray(nw * 3); val px = IntArray(nw)
        for (y in 0 until nh) {
            soma.fill(0)
            repeat(passo) {
                if (e.readNBytes(linha, 0, linha.size) < linha.size) { b.recycle(); return null }
                for (x in 0 until nw * passo) {
                    val i = x * comp; val o = x / passo * 3
                    val r = linha[i].toInt() and 0xFF
                    soma[o] += r
                    soma[o + 1] += if (comp == 3) linha[i + 1].toInt() and 0xFF else r
                    soma[o + 2] += if (comp == 3) linha[i + 2].toInt() and 0xFF else r
                }
            }
            val n = passo * passo
            for (x in 0 until nw) px[x] = (0xFF shl 24) or (soma[x * 3] / n shl 16) or (soma[x * 3 + 1] / n shl 8) or (soma[x * 3 + 2] / n)
            b.setPixels(px, 0, nw, 0, y, nw, 1)
        }
        return b
    }

    // ---------------------------------------------------------------- Gravação enxuta

    /** Grava [d] em [saida] com os objetos agrupados e comprimidos. */
    fun gravar(d: PDDocument, saida: File, andamento: Andamento = { _, _ -> }) {
        saida.outputStream().buffered(256 * 1024).use { Escritor(it, saida.parentFile!!).gravar(d, andamento) }
    }

    private class Contada(private val s: OutputStream) : OutputStream() {
        var n = 0L
        override fun write(b: Int) { s.write(b); n++ }
        override fun write(b: ByteArray, i: Int, q: Int) { s.write(b, i, q); n += q }
    }

    private class Escritor(s: OutputStream, private val pasta: File) {
        private val s = Contada(s)
        private val numero = IdentityHashMap<COSBase, Int>() // objeto (ou o repetido que o representa) → número
        private val ordem = ArrayList<COSBase>()             // índice = número − 1
        private val porConteudo = HashMap<String, Int>()     // impressão digital de um fluxo → número
        private val digitais = IdentityHashMap<COSStream, String>()

        private fun real(b: COSBase?): COSBase? = if (b is COSObject) b.`object` else b

        /** Só fluxos, dicionários e listas apontados por referência viram objetos próprios; o resto é escrito no lugar. */
        private fun visitar(raiz: COSBase) {
            val pilha = ArrayDeque<COSBase>()
            val vistos = IdentityHashMap<COSBase, Boolean>()
            fun olhar(b: COSBase?, porReferencia: Boolean) {
                val r = real(b) ?: return
                // Números e nomes ficam no lugar mesmo quando vêm por referência: o PdfBox reaproveita os mesmos objetos no documento todo.
                if (r !is COSDictionary && r !is COSArray) return
                val novo = vistos.put(r, true) == null
                if (r is COSStream || porReferencia || r === raiz) numerar(r)
                if (novo && (r is COSDictionary || r is COSArray)) pilha.addLast(r)
            }
            olhar(raiz, true)
            while (pilha.isNotEmpty()) {
                when (val x = pilha.removeLast()) {
                    is COSDictionary -> x.keySet().toList().forEach { k -> if (!pular(x, k)) x.getItem(k).let { olhar(it, it is COSObject || it is COSDictionary && precisaNumero(it)) } }
                    is COSArray -> for (i in 0 until x.size()) x.get(i).let { olhar(it, it is COSObject || it is COSDictionary && precisaNumero(it)) }
                }
            }
        }

        /** Páginas e nós da árvore precisam ser objetos próprios (há ciclos entre eles), também quando o PdfBox os guarda sem referência. */
        private fun precisaNumero(d: COSDictionary) = d is COSStream || d.containsKey(COSName.PARENT) || d.containsKey(COSName.KIDS) || d.containsKey(COSName.TYPE) || d.containsKey(COSName.P)

        /** Chaves que não fazem falta: miniaturas das páginas e, nos fluxos, o tamanho (que é escrito de novo). */
        private fun pular(d: COSDictionary, k: COSName) = (k.name == "Thumb" && d.getItem(COSName.TYPE) == COSName.PAGE) || (d is COSStream && k == COSName.LENGTH)

        private fun numerar(b: COSBase): Int = numero.getOrPut(b) {
            if (b is COSStream) {
                val chave = digital(b)
                porConteudo[chave]?.let { return@getOrPut it }
                ordem += b; porConteudo[chave] = ordem.size
            } else ordem += b
            ordem.size
        }

        /** Dois fluxos com os mesmos bytes e o mesmo dicionário (apontando para os mesmos objetos) são o mesmo. */
        private fun digital(st: COSStream): String = digitais[st] ?: run {
            digitais[st] = "@${System.identityHashCode(st)}" // se um fluxo apontar para si mesmo, fica como único
            calcular(st).also { digitais[st] = it }
        }

        private fun calcular(st: COSStream): String {
            val md = MessageDigest.getInstance("SHA-256")
            st.keySet().sortedBy { it.name }.forEach { k -> if (k != COSName.LENGTH) { md.update(k.name.toByteArray()); md.update(identidade(st.getItem(k), 0).toByteArray()) } }
            if (st.length > 0) st.createRawInputStream().use { e -> val b = ByteArray(65_536); while (true) { val n = e.read(b); if (n < 0) break; md.update(b, 0, n) } }
            return md.digest().joinToString("") { "%02x".format(it) }
        }

        private fun identidade(b: COSBase?, fundo: Int): String = when (val r = real(b)) {
            null -> "nulo"
            is COSName -> "/${r.name}"
            is COSNumber -> r.toString()
            is COSBoolean -> "${r.value}"
            is COSString -> r.toHexString()
            is COSArray -> if (fundo > 4) "@${System.identityHashCode(r)}" else (0 until r.size()).joinToString(",", "[", "]") { identidade(r.get(it), fundo + 1) }
            is COSStream -> digital(r)
            is COSDictionary -> if (fundo > 4) "@${System.identityHashCode(r)}" else r.keySet().sortedBy { it.name }.joinToString(",", "<", ">") { "${it.name}=${identidade(r.getItem(it), fundo + 1)}" }
            else -> "@${System.identityHashCode(r)}"
        }

        // ---------------------------------------------------------------- Escrever valores

        private fun nome(o: OutputStream, n: String) {
            o.write('/'.code)
            n.toByteArray(Charsets.UTF_8).forEach { b ->
                val v = b.toInt() and 0xFF
                if (v in 33..126 && v.toChar() !in "()<>[]{}/%#") o.write(v) else o.write("#%02X".format(v).toByteArray())
            }
        }

        private fun texto(o: OutputStream, t: String) = o.write(t.toByteArray(Charsets.ISO_8859_1))

        private fun valor(o: OutputStream, b: COSBase?, raiz: Boolean = false) {
            val r = real(b)
            if (!raiz && r != null) numero[r]?.let { texto(o, "$it 0 R"); return }
            when (r) {
                null -> texto(o, "null")
                is COSName -> nome(o, r.name)
                is COSInteger -> texto(o, r.longValue().toString())
                is COSFloat -> r.writePDF(o)
                is COSBoolean -> texto(o, if (r.value) "true" else "false")
                is COSString -> { texto(o, "<"); texto(o, r.toHexString()); texto(o, ">") }
                is COSArray -> { texto(o, "["); for (i in 0 until r.size()) { if (i > 0) texto(o, " "); valor(o, r.get(i)) }; texto(o, "]") }
                is COSDictionary -> dicionario(o, r)
                else -> texto(o, "null")
            }
        }

        private fun dicionario(o: OutputStream, d: COSDictionary, extra: String = "") {
            texto(o, "<<")
            d.keySet().forEach { k -> if (!pular(d, k)) { nome(o, k.name); texto(o, " "); valor(o, d.getItem(k)) } }
            texto(o, "$extra>>")
        }

        // ---------------------------------------------------------------- Arquivo

        fun gravar(d: PDDocument, andamento: Andamento) {
            val catalogo = d.documentCatalog.cosObject
            // Título e autor ficam; "Versão" do catálogo pode pedir uma versão do PDF maior que a do cabeçalho e também fica.
            val info = d.document.trailer.getDictionaryObject(COSName.INFO) as? COSDictionary
            visitar(catalogo)
            val nInfo = info?.takeIf { it.size() > 0 }?.let { visitarInfo(it) }
            val versao = maxOf(1.5f, d.version)
            texto(s, "%PDF-${"%.1f".format(java.util.Locale.ROOT, versao)}\n"); s.write(byteArrayOf(0x25, 0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte(), 0x0A))

            val total = ordem.size
            // Para o índice final: tipo, campo 1 e campo 2 de cada objeto.
            val tipo = ByteArray(total + 1); val f1 = LongArray(total + 1); val f2 = IntArray(total + 1)
            val soltos = ArrayList<Int>()
            ordem.forEachIndexed { i, o ->
                val n = i + 1
                if (o is COSStream) {
                    if (n % 50 == 0) andamento(n, total)
                    tipo[n] = 1; f1[n] = s.n
                    fluxo(n, o)
                } else soltos += n
            }
            var proximo = total + 1
            val grupos = ArrayList<Triple<Int, Long, Int>>() // número, posição
            soltos.chunked(200).forEach { grupo ->
                andamento(grupo.first(), total)
                val cab = StringBuilder(); val corpo = ByteArrayOutputStream()
                grupo.forEachIndexed { k, n ->
                    cab.append(n).append(' ').append(corpo.size()).append(' ')
                    valor(corpo, ordem[n - 1], raiz = true); corpo.write('\n'.code)
                    tipo[n] = 2; f1[n] = proximo.toLong(); f2[n] = k
                }
                val h = cab.toString().toByteArray()
                val z = comprimir(h + corpo.toByteArray())
                grupos += Triple(proximo, s.n, 0)
                texto(s, "$proximo 0 obj\n<</Type/ObjStm/N ${grupo.size}/First ${h.size}/Filter/FlateDecode/Length ${z.size}>>stream\n"); s.write(z); texto(s, "\nendstream\nendobj\n")
                proximo++
            }
            // Índice em fluxo (PDF 1.5): 1 byte de tipo, 5 de posição, 2 de índice no grupo.
            val inicio = s.n
            val tab = ByteArrayOutputStream((proximo + 1) * 8)
            fun entrada(t: Int, a: Long, b: Int) { tab.write(t); for (k in 4 downTo 0) tab.write((a ushr (8 * k)).toInt()); tab.write(b ushr 8); tab.write(b) }
            entrada(0, 0, 0xFFFF)
            for (n in 1..total) entrada(tipo[n].toInt(), f1[n], f2[n])
            grupos.forEach { entrada(1, it.second, 0) }
            entrada(1, inicio, 0)
            val z = comprimir(tab.toByteArray())
            texto(s, "$proximo 0 obj\n<</Type/XRef/Size ${proximo + 1}/W[1 5 2]/Root ${numero[catalogo]} 0 R${if (nInfo != null) "/Info $nInfo 0 R" else ""}/Filter/FlateDecode/Length ${z.size}>>stream\n")
            s.write(z); texto(s, "\nendstream\nendobj\nstartxref\n$inicio\n%%EOF\n"); s.flush()
            andamento(total, total)
        }

        private fun visitarInfo(i: COSDictionary): Int { visitar(i); return numero.getValue(i) }

        private fun comprimir(b: ByteArray): ByteArray = ByteArrayOutputStream(b.size / 3 + 64).also { o -> comDeflater { d -> DeflaterOutputStream(o, d).use { it.write(b) } } }.toByteArray()
        private inline fun comDeflater(f: (Deflater) -> Unit) { val d = Deflater(Deflater.BEST_COMPRESSION); try { f(d) } finally { d.end() } }

        private fun fluxo(n: Int, st: COSStream) {
            val semFiltro = st.filters == null && st.length > 64
            val antes = st.length
            texto(s, "$n 0 obj\n")
            if (semFiltro) {
                val tmp = File(pasta, "fluxo.tmp")
                try {
                    comDeflater { d -> DeflaterOutputStream(tmp.outputStream().buffered(), d, 32_768).use { o -> st.createRawInputStream().use { it.copyTo(o) } } }
                    if (tmp.length() < antes) {
                        dicionario(s, st, "/Filter/FlateDecode/Length ${tmp.length()}")
                        texto(s, "stream\n"); tmp.inputStream().use { it.copyTo(s) }; texto(s, "\nendstream\nendobj\n")
                        return
                    }
                } finally { tmp.delete() }
            }
            dicionario(s, st, "/Length $antes")
            texto(s, "stream\n"); if (antes > 0) st.createRawInputStream().use { it.copyTo(s, 65_536) }; texto(s, "\nendstream\nendobj\n")
        }
    }
}
