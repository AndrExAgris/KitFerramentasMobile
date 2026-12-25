package io.github.andrexagris.ferramentas.base.arquivos

import android.content.Context
import com.tom_roush.harmony.awt.geom.AffineTransform
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSArray
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream.AppendMode
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotation
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.util.Matrix
import io.github.andrexagris.ferramentas.logica.Matriz
import io.github.andrexagris.ferramentas.logica.PaginaMostrada
import io.github.andrexagris.ferramentas.logica.Paginas
import java.io.File
import java.io.IOException

/** O PDF pede uma senha, ou a informada está errada. */
class PrecisaDeSenha : Exception()

/** Uma página do PDF novo: de qual arquivo vem, qual página (a partir de 0) e quanto girar além do giro que ela já tem. */
data class PaginaEscolhida(val arquivo: Int, val indice: Int, val giro: Int = 0)

enum class PosicaoNumero(val rotulo: String) { Centro("Embaixo, no centro"), Direita("Embaixo, à direita"), Topo("Em cima, à direita") }

data class Numeracao(val posicao: PosicaoNumero = PosicaoNumero.Centro, val comecarEm: Int = 1, val comTotal: Boolean = false)

enum class Papel(val rotulo: String, val largura: Float, val altura: Float) {
    A4("A4 (21 × 29,7 cm)", 595.28f, 841.89f), A5("A5 (14,8 × 21 cm)", 419.53f, 595.28f), A3("A3 (29,7 × 42 cm)", 841.89f, 1190.55f),
    Carta("Carta (21,6 × 27,9 cm)", 612f, 792f), Oficio("Ofício (21,6 × 33 cm)", 612f, 935.43f),
}

/** Assinatura posta numa página. x e y: canto de cima à esquerda em frações da página como aparece; largura: fração da largura dela. */
data class AssinaturaNaPagina(val pagina: Int, val imagem: File, val x: Float, val y: Float, val largura: Float)

/** Chamado entre as etapas (feito, total). Pode lançar CancellationException para parar. */
typealias Andamento = (Int, Int) -> Unit

/**
 * Edição de PDF com o PdfBox-Android. Tudo lê [File] do cache e grava outro [File]. O PdfBox guarda os fluxos em arquivo
 * temporário depois de alguns MB, então um PDF de centenas de MB não precisa caber na memória.
 */
class Pdf(private val c: Context) {
    init { if (!PDFBoxResourceLoader.isReady()) PDFBoxResourceLoader.init(c.applicationContext) }

    private fun memoria() = MemoryUsageSetting.setupMixed(24L * 1024 * 1024).setTempDir(File(c.cacheDir, "pdfbox").apply { mkdirs() })

    fun abrir(f: File, senha: String = ""): PDDocument = try {
        PDDocument.load(f, senha, memoria()).also { if (it.numberOfPages == 0) { it.close(); throw FalhaArquivo("Este PDF não tem páginas.") } }
    } catch (x: InvalidPasswordException) { throw PrecisaDeSenha() } catch (x: IOException) {
        throw FalhaArquivo("Este PDF está danificado ou usa uma proteção que o app não abre.", x)
    }

    private fun novo() = PDDocument(memoria())

    /** O que a tela precisa saber sobre um PDF que já abre sem senha. */
    data class Info(val paginas: Int, val protegido: Boolean, val assinadoDigitalmente: Boolean, val formulario: Boolean)

    fun info(f: File): Info = abrir(f).use { d ->
        val campos = d.documentCatalog.acroForm?.fields
        Info(d.numberOfPages, d.isEncrypted, runCatching { d.signatureDictionaries.isNotEmpty() }.getOrDefault(false), !campos.isNullOrEmpty())
    }

    // ---------------------------------------------------------------- Montar páginas

    /** Formulário vira desenho fixo: campos soltos, copiados de um PDF para outro, sumiriam ou arrastariam o arquivo todo junto. */
    private fun achatarFormulario(d: PDDocument) { runCatching { d.documentCatalog.acroForm?.takeIf { it.fields.isNotEmpty() }?.flatten() } }

    private fun mostrada(p: PDPage) = p.cropBox.let { PaginaMostrada(it.lowerLeftX.toDouble(), it.lowerLeftY.toDouble(), it.width.toDouble(), it.height.toDouble(), p.rotation) }

    private fun Matriz.pdf() = Matrix(a.toFloat(), b.toFloat(), c.toFloat(), d.toFloat(), e.toFloat(), f.toFloat())

    /**
     * Copia uma página para outro documento. Tudo que aponta para as outras páginas do original (links internos, campos,
     * respostas de comentários) sai: além de não funcionar, levaria as páginas removidas escondidas dentro do arquivo novo.
     */
    private fun copiarPagina(destino: PDDocument, p: PDPage): PDPage {
        val n = destino.importPage(p)
        n.resources = p.resources
        val d = n.cosObject
        listOf("B", "StructParents", "AA", "PieceInfo", "Tabs", "Metadata", "Thumb").forEach { d.removeItem(COSName.getPDFName(it)) }
        val limpas = COSArray()
        (p.cosObject.getDictionaryObject(COSName.ANNOTS) as? COSArray)?.let { a ->
            for (i in 0 until a.size()) {
                val o = a.getObject(i) as? COSDictionary ?: continue
                val tipo = o.getNameAsString(COSName.SUBTYPE)
                val copia = COSDictionary(o)
                if (tipo == "Popup" || tipo == "Widget") continue
                if (tipo == "Link") {
                    val acao = o.getDictionaryObject(COSName.A) as? COSDictionary
                    // Fica só o link para a internet.
                    if (acao?.getNameAsString(COSName.S) != "URI") continue
                    copia.removeItem(COSName.DEST)
                    copia.setItem(COSName.A, COSDictionary(acao).apply { removeItem(COSName.getPDFName("Next")) })
                }
                listOf("P", "Popup", "IRT", "Parent", "AA", "StructParent").forEach { copia.removeItem(COSName.getPDFName(it)) }
                if (tipo != "Link") copia.removeItem(COSName.A)
                limpas.add(copia)
            }
        }
        if (limpas.size() > 0) d.setItem(COSName.ANNOTS, limpas) else d.removeItem(COSName.ANNOTS)
        return n
    }

    /** Desenha na própria página as anotações (carimbo, marca-texto, assinatura) para elas não sumirem ao virar um desenho dentro de outra folha. */
    private fun achatarAnotacoes(d: PDDocument, p: PDPage) {
        val visiveis = runCatching { p.annotations }.getOrDefault(emptyList()).filter { a -> !a.isHidden && !a.isNoView && a.subtype != "Popup" && a.subtype != "Link" && a.normalAppearanceStream != null }
        if (visiveis.isEmpty()) return
        PDPageContentStream(d, p, AppendMode.APPEND, true, true).use { cs -> visiveis.forEach { a -> runCatching { desenharAnotacao(cs, a) } } }
    }

    private fun desenharAnotacao(cs: PDPageContentStream, a: PDAnnotation) {
        val ap = a.normalAppearanceStream ?: return
        val r = a.rectangle ?: return
        val caixa = ap.bBox ?: return
        val pts = floatArrayOf(caixa.lowerLeftX, caixa.lowerLeftY, caixa.upperRightX, caixa.lowerLeftY, caixa.upperRightX, caixa.upperRightY, caixa.lowerLeftX, caixa.upperRightY)
        val m = ap.matrix
        val q = (0 until 4).map { m.transformPoint(pts[it * 2], pts[it * 2 + 1]) }
        val x0 = q.minOf { it.x }; val x1 = q.maxOf { it.x }; val y0 = q.minOf { it.y }; val y1 = q.maxOf { it.y }
        if (x1 <= x0 || y1 <= y0) return
        val sx = r.width / (x1 - x0); val sy = r.height / (y1 - y0)
        cs.saveGraphicsState()
        cs.transform(Matrix(AffineTransform(sx.toDouble(), 0.0, 0.0, sy.toDouble(), (r.lowerLeftX - x0 * sx).toDouble(), (r.lowerLeftY - y0 * sy).toDouble())))
        cs.drawForm(PDFormXObject(ap.cosObject))
        cs.restoreGraphicsState()
    }

    private inline fun comAbertos(arquivos: List<File>, bloco: (List<PDDocument>) -> Unit) {
        val abertos = ArrayList<PDDocument>()
        try { arquivos.forEach { abertos += abrir(it).also(::achatarFormulario) }; bloco(abertos) } finally { abertos.forEach { runCatching { it.close() } } }
    }

    private fun salvar(d: PDDocument, saida: File) {
        d.isAllSecurityToBeRemoved = true
        d.save(saida)
    }

    /** Junta, separa, remove, gira e reordena: grava em [saida] exatamente as [paginas] pedidas, na ordem. */
    fun montar(arquivos: List<File>, paginas: List<PaginaEscolhida>, saida: File, numeracao: Numeracao? = null, andamento: Andamento = { _, _ -> }) =
        montarVarios(arquivos, listOf(paginas to saida), numeracao, andamento)

    /** Vários PDFs de uma vez, abrindo os originais uma vez só. */
    fun montarVarios(arquivos: List<File>, partes: List<Pair<List<PaginaEscolhida>, File>>, numeracao: Numeracao? = null, andamento: Andamento = { _, _ -> }) {
        require(partes.isNotEmpty() && partes.all { it.first.isNotEmpty() })
        val total = partes.sumOf { it.first.size }
        var feitas = 0
        comAbertos(arquivos) { docs ->
            for ((paginas, saida) in partes) novo().use { d ->
                paginas.forEachIndexed { i, e ->
                    andamento(feitas++, total)
                    val n = copiarPagina(d, docs[e.arquivo].getPage(e.indice))
                    n.rotation = ((n.rotation + e.giro) % 360 + 360) % 360
                    if (numeracao != null) escreverNumero(d, n, numeracao, i, paginas.size)
                }
                salvar(d, saida)
            }
        }
        andamento(total, total)
    }

    private fun escreverNumero(d: PDDocument, p: PDPage, n: Numeracao, i: Int, total: Int) {
        val m = mostrada(p)
        val texto = "${n.comecarEm + i}" + if (n.comTotal) " / ${n.comecarEm + total - 1}" else ""
        // Proporcional à página: some numa folha A3 e não cobre um cupom estreito.
        val tam = (minOf(m.largura, m.altura) * 0.018).coerceIn(5.0, 18.0)
        val larg = PDType1Font.HELVETICA.getStringWidth(texto) / 1000 * tam
        val margem = tam * 2
        val x = if (n.posicao == PosicaoNumero.Centro) (m.largura - larg) / 2 else m.largura - larg - margem
        val y = if (n.posicao == PosicaoNumero.Topo) m.altura - margem - tam * 0.7 else margem
        PDPageContentStream(d, p, AppendMode.APPEND, true, true).use { cs ->
            cs.transform(m.paraPagina.pdf())
            // Fundo branco fino para o número não se misturar com o que já houver ali.
            cs.setNonStrokingColor(1f, 1f, 1f)
            cs.addRect((x - tam * 0.3).toFloat(), (y - tam * 0.35).toFloat(), (larg + tam * 0.6).toFloat(), (tam * 1.3).toFloat()); cs.fill()
            cs.setNonStrokingColor(0f, 0f, 0f)
            cs.beginText(); cs.setFont(PDType1Font.HELVETICA, tam.toFloat()); cs.newLineAtOffset(x.toFloat(), y.toFloat()); cs.showText(texto); cs.endText()
        }
    }

    /** A página inteira como um desenho que cabe dentro de outra folha. */
    private fun comoDesenho(d: PDDocument, p: PDPage): PDFormXObject =
        PDFormXObject(p.contents?.let { PDStream(d, it, COSName.FLATE_DECODE) } ?: PDStream(d)).apply { resources = p.resources; bBox = p.cropBox }

    private fun desenhar(cs: PDPageContentStream, f: PDFormXObject, m: Matriz) {
        cs.saveGraphicsState(); cs.transform(m.pdf()); cs.drawForm(f); cs.restoreGraphicsState()
    }

    /** Livreto: duas páginas por lado de folha A4 deitada, na ordem para imprimir frente e verso e dobrar ao meio. */
    fun livreto(origem: File, saida: File, andamento: Andamento = { _, _ -> }) = comAbertos(listOf(origem)) { (o) ->
        novo().use { d ->
            val lados = Paginas.livreto(o.numberOfPages)
            val w = Papel.A4.altura; val h = Papel.A4.largura
            lados.forEachIndexed { i, l ->
                andamento(i, lados.size)
                val folha = PDPage(PDRectangle(w, h)).also { d.addPage(it) }
                PDPageContentStream(d, folha).use { cs ->
                    listOf(l.esquerda to 0.0, l.direita to w / 2.0).forEach { (n, x) ->
                        if (n != null) {
                            val p = o.getPage(n).also { achatarAnotacoes(o, it) }
                            desenhar(cs, comoDesenho(d, p), mostrada(p).encaixar(x + 14, 14.0, w / 2.0 - 28, h - 28.0))
                        }
                    }
                }
            }
            andamento(lados.size, lados.size)
            salvar(d, saida)
        }
    }

    /** Todas as páginas no papel escolhido, em pé ou deitado conforme cada página, sem cortar nem distorcer. */
    fun mudarPapel(origem: File, papel: Papel, saida: File, andamento: Andamento = { _, _ -> }) = comAbertos(listOf(origem)) { (o) ->
        novo().use { d ->
            val total = o.numberOfPages
            for (i in 0 until total) {
                andamento(i, total)
                val p = o.getPage(i).also { achatarAnotacoes(o, it) }
                val m = mostrada(p)
                val deitada = m.largura > m.altura
                val w = if (deitada) papel.altura else papel.largura
                val h = if (deitada) papel.largura else papel.altura
                val folha = PDPage(PDRectangle(w, h)).also { d.addPage(it) }
                PDPageContentStream(d, folha).use { desenhar(it, comoDesenho(d, p), m.encaixar(0.0, 0.0, w.toDouble(), h.toDouble())) }
            }
            andamento(total, total)
            salvar(d, saida)
        }
    }

    // ---------------------------------------------------------------- Imagens em PDF

    /** Uma imagem por página. [papel] null: a página fica do tamanho da imagem (a 150 pontos por polegada). */
    fun deImagens(imagens: List<File>, papel: Papel?, saida: File, andamento: Andamento = { _, _ -> }) = novo().use { d ->
        imagens.forEachIndexed { i, f ->
            andamento(i, imagens.size)
            // 3.508 pontos: o lado maior de um A4 a 300 por polegada.
            val b = Imagens.abrir(c, f, maxLado = 3508)
            try {
                val img = JPEGFactory.createFromStream(d, Imagens.paraJpeg(b, 90).inputStream())
                val deitada = b.width > b.height
                val w = papel?.let { if (deitada) it.altura else it.largura } ?: (b.width * 72f / 150)
                val h = papel?.let { if (deitada) it.largura else it.altura } ?: (b.height * 72f / 150)
                val s = minOf(w / b.width, h / b.height)
                val p = PDPage(PDRectangle(w, h)).also { d.addPage(it) }
                PDPageContentStream(d, p).use { it.drawImage(img, (w - b.width * s) / 2, (h - b.height * s) / 2, b.width * s, b.height * s) }
            } finally { b.recycle() }
        }
        andamento(imagens.size, imagens.size)
        salvar(d, saida)
    }

    // ---------------------------------------------------------------- Assinar

    fun assinar(origem: File, assinaturas: List<AssinaturaNaPagina>, saida: File) = abrir(origem).use { d ->
        val imagens = assinaturas.map { it.imagem }.distinct().associateWith { f ->
            val b = android.graphics.BitmapFactory.decodeFile(f.path) ?: throw FalhaArquivo("A assinatura salva não abre. Desenhe outra.")
            LosslessFactory.createFromImage(d, b).also { b.recycle() }
        }
        assinaturas.forEach { a ->
            val img = imagens.getValue(a.imagem)
            val p = d.getPage(a.pagina)
            val m = mostrada(p).imagem(a.x.toDouble(), a.y.toDouble(), a.largura.toDouble(), img.height.toDouble() / img.width)
            PDPageContentStream(d, p, AppendMode.APPEND, true, true).use { it.drawImage(img, m.pdf()) }
        }
        salvar(d, saida)
    }

    // ---------------------------------------------------------------- Senha

    fun porSenha(origem: File, senha: String, saida: File) = abrir(origem).use { d ->
        d.isAllSecurityToBeRemoved = false
        // A mesma senha para abrir e para editar: com a de edição vazia, qualquer programa tiraria a proteção.
        d.protect(StandardProtectionPolicy(senha, senha, AccessPermission()).apply { encryptionKeyLength = 256; isPreferAES = true })
        d.save(saida)
    }

    enum class EstadoSenha { SemSenha, PedeSenha, SoRestricao }

    fun estadoDaSenha(f: File): EstadoSenha = try {
        abrir(f).use { d -> if (!d.isEncrypted) EstadoSenha.SemSenha else if (d.currentAccessPermission.isOwnerPermission) EstadoSenha.SemSenha else EstadoSenha.SoRestricao }
    } catch (_: PrecisaDeSenha) { EstadoSenha.PedeSenha }

    /** Grava uma cópia sem senha. Lança [PrecisaDeSenha] se a senha estiver errada. */
    fun tirarSenha(origem: File, senha: String, saida: File) = abrir(origem, senha).use { d ->
        // PDF que abre sem senha, mas com restrição do autor: só com a senha de edição.
        if (d.isEncrypted && senha.isNotEmpty() && !d.currentAccessPermission.isOwnerPermission && abreSemSenha(origem)) throw PrecisaDeSenha()
        salvar(d, saida)
    }

    private fun abreSemSenha(f: File) = try { abrir(f).close(); true } catch (_: PrecisaDeSenha) { false }

    // ---------------------------------------------------------------- Texto

    /** O texto de cada página; [semTexto] recebe o índice de cada página escaneada e devolve o texto dela pelo OCR. */
    fun texto(f: File, andamento: Andamento = { _, _ -> }, semTexto: (Int) -> String): String = abrir(f).use { d ->
        val t = PDFTextStripper().apply { sortByPosition = true }
        val total = d.numberOfPages
        buildString {
            for (i in 0 until total) {
                andamento(i, total)
                t.startPage = i + 1; t.endPage = i + 1
                val s = runCatching { t.getText(d) }.getOrDefault("")
                // Página escaneada às vezes traz só um carimbo ou número de texto.
                appendLine(if (s.count { it.isLetterOrDigit() } >= 25 || !temImagem(d.getPage(i))) s else s + "\n" + semTexto(i))
            }
            andamento(total, total)
        }
    }

    private fun temImagem(p: PDPage): Boolean = runCatching {
        fun olhar(r: com.tom_roush.pdfbox.pdmodel.PDResources?, nivel: Int): Boolean = r != null && r.xObjectNames.any { n ->
            r.isImageXObject(n) || (nivel < 3 && (r.getXObject(n) as? PDFormXObject)?.let { olhar(it.resources, nivel + 1) } == true)
        }
        olhar(p.resources, 0) || p.contents?.use { s -> String(s.readNBytes(200_000), Charsets.ISO_8859_1).contains(Regex("\\bBI\\s")) } == true
    }.getOrDefault(true)
}
