package io.github.andrexagris.ferramentas.ui.ferramentas.arquivos

import android.app.Application
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andrexagris.ferramentas.base.arquivos.Arquivo
import io.github.andrexagris.ferramentas.base.arquivos.FalhaArquivo
import io.github.andrexagris.ferramentas.base.arquivos.FormatoImagem
import io.github.andrexagris.ferramentas.base.arquivos.Imagens
import io.github.andrexagris.ferramentas.base.arquivos.MIME_PDF
import io.github.andrexagris.ferramentas.base.arquivos.NivelPdf
import io.github.andrexagris.ferramentas.base.arquivos.Papel
import io.github.andrexagris.ferramentas.base.arquivos.PdfCompacto
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLado
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtDeslizante
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdLinhaOpcao
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTipoBotao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

internal class SessaoReduzir(app: Application) : SessaoArquivos(app) {
    val tamanhos = mutableStateMapOf<Arquivo, Imagens.Tamanho>()

    override suspend fun aoEntrar(a: Arquivo) {
        if (a.imagem) withContext(Dispatchers.IO) { runCatching { Imagens.tamanho(a.file) }.getOrNull() }?.let { tamanhos[a] = it }
    }

    /** Só guarda o que ficou menor. Se nada diminuiu, avisa e não gera arquivo. */
    private fun comprimir(titulo: String, quais: List<Arquivo>, dica: String, uma: (Arquivo, File, (Int, Int) -> Unit) -> Arquivo?) = gerar(titulo) { pasta, passo ->
        diminuidas = 0
        val bons = ArrayList<Arquivo>(); var antes = 0L; val iguais = ArrayList<String>()
        quais.forEachIndexed { i, a ->
            if (quais.size > 1) passo(i, quais.size)
            val r = uma(a, pasta) { f, t -> if (quais.size > 1) passo(i, quais.size) else passo(f, t) }
            // Menos de 1% não vale um arquivo novo.
            if (r != null && r.tamanho < a.tamanho * 0.99) { bons += r; antes += a.tamanho } else { r?.file?.delete(); iguais += a.nome }
        }
        if (bons.isEmpty()) throw FalhaArquivo((if (quais.size == 1) "Este arquivo já está bem comprimido: não deu para diminuir deste jeito, e nenhum arquivo foi gerado. " else "Estes arquivos já estão bem comprimidos: nenhum diminuiu, e nada foi gerado. ") + dica)
        Resultado(bons, if (bons.size == 1) "Arquivo menor pronto" else "Arquivos menores prontos", listOfNotNull(
            if (diminuidas > 0) "Imagem grande demais para a memória deste aparelho: saiu também com menos pontos." else null,
            if (iguais.isEmpty()) null else "Não diminuíram e ficaram de fora: ${iguais.joinToString(", ")}.",
        ).joinToString(" ").ifEmpty { null }, antes)
    }

    fun comprimirPdf(nivel: NivelPdf?) = comprimir("Comprimindo", entradas.filter { it.pdf }, if (nivel == null) "Tente \"Reduzir qualidade\"." else if (nivel != NivelPdf.Forte) "Tente um nível mais forte." else "O PDF tem mais texto que imagens.") { a, pasta, passo ->
        novoArquivo(pasta, "${a.base}-menor.pdf", MIME_PDF) { f ->
            pdf.abrir(a.file).use { d ->
                val paginas = d.numberOfPages
                if (nivel != null) PdfCompacto.reduzirImagens(d, nivel, passo)
                PdfCompacto.gravar(d, f, passo)
                // Confere reabrindo: um arquivo menor que não abre não serve.
                if (pdf.abrir(f).use { it.numberOfPages } != paginas) throw FalhaArquivo("Não deu para comprimir este PDF com segurança.")
            }
        }
    }

    /** Imagens abertas menores do que são, por não caberem na memória: o resultado avisa. */
    private var diminuidas = 0

    fun comprimirImagens(qualidade: Int?) = comprimir("Comprimindo", entradas.filter { it.imagem }, if (qualidade == null) "Tente \"Reduzir qualidade\"." else "Tente uma qualidade menor ou redimensione.") { a, pasta, _ ->
        val tmp = temporario()
        try {
            val formato = if (qualidade == null) Imagens.comprimirSemPerda(a.file, tmp) else {
                val b = Imagens.abrir(contexto, a.file)
                if (b.width < (tamanhos[a]?.largura ?: 0)) diminuidas++
                // JPG serve em todo lugar; quem tem transparência vai de WebP para não perdê-la.
                val f = if (b.hasAlpha() && temTransparencia(b)) FormatoImagem.Webp else FormatoImagem.Jpg
                try { tmp.outputStream().buffered().use { Imagens.gravar(b, f, qualidade, it) } } finally { b.recycle() }
                f
            }
            formato?.let { novoArquivo(pasta, "${a.base}-menor.${it.extensao}", it.mime) { f -> tmp.copyTo(f, overwrite = true) } }
        } finally { tmp.delete() }
    }

    fun redimensionar(conta: (Imagens.Tamanho) -> Imagens.Tamanho) {
        val quais = entradas.filter { it.imagem }
        gerar("Redimensionando") { pasta, passo ->
            val fora = ArrayList<String>()
            val saida = quais.mapIndexedNotNull { i, a ->
                passo(i, quais.size)
                val original = Imagens.tamanho(a.file)
                val t = conta(original)
                if (t.largura.toLong() * t.altura > Imagens.limiteDePontos(contexto)) throw FalhaArquivo("${t.largura} × ${t.altura} não cabe na memória deste aparelho. Use uma medida menor.")
                val formato = FormatoImagem.de(a.mime) ?: FormatoImagem.Jpg
                val b = Imagens.abrir(contexto, a.file, maxLado = maxOf(t.largura, t.altura) * 2)
                val r = Imagens.redimensionar(b, t.largura, t.altura)
                // Com menos pontos, o arquivo não pode sair com mais MB: baixa a qualidade até caber no tamanho da original.
                val menos = t.largura.toLong() * t.altura < original.largura.toLong() * original.altura
                val pronto = try {
                    (if (formato == FormatoImagem.Png) listOf(null) else listOf(92, 80, 65, 50)).firstNotNullOfOrNull { q ->
                        val f = temporario()
                        f.outputStream().buffered().use { Imagens.gravar(r, formato, q, it) }
                        f.takeIf { !menos || it.length() <= a.tamanho } ?: run { f.delete(); null }
                    }
                } finally { r.recycle(); b.recycle() }
                if (pronto == null) { fora += a.nome; return@mapIndexedNotNull null }
                novoArquivo(pasta, "${a.base}-${t.largura}x${t.altura}.${formato.extensao}", formato.mime) { f -> pronto.copyTo(f, overwrite = true); pronto.delete() } to a.tamanho
            }
            if (saida.isEmpty()) throw FalhaArquivo("Com essa medida o arquivo ficaria com mais MB que o original, e nada foi gerado. Para uma imagem PNG, converta antes para JPG em Converter arquivos.")
            Resultado(saida.map { it.first }, if (saida.size == 1) "Imagem pronta" else "Imagens prontas",
                if (fora.isEmpty()) null else "Ficariam com mais MB que o original e não foram gerados: ${fora.joinToString(", ")}.", saida.sumOf { it.second })
        }
    }

    fun mudarPapel(papel: Papel) {
        val quais = entradas.filter { it.pdf }
        gerar("Mudando o tamanho") { pasta, passo ->
            Resultado(quais.map { a -> novoArquivo(pasta, "${a.base}-${papel.name.lowercase()}.pdf", MIME_PDF) { pdf.mudarPapel(a.file, papel, it, passo) } },
                if (quais.size == 1) "PDF pronto" else "PDFs prontos", "Todas as páginas em ${papel.rotulo}, sem cortar nem esticar. Links e campos viram parte do desenho.", quais.sumOf { it.tamanho })
        }
    }

    private fun temTransparencia(b: android.graphics.Bitmap): Boolean {
        val linha = IntArray(b.width)
        for (y in 0 until b.height) { b.getPixels(linha, 0, b.width, 0, y, b.width, 1); if (linha.any { it ushr 24 != 255 }) return true }
        return false
    }
}

@Composable
internal fun ReduzirArquivos() {
    val s: SessaoReduzir = viewModel()
    FtTelaArquivos(s, PDF_E_IMAGEM, varios = true, FtIcones.FileZip, "Reduzir",
        "Deixa PDF e imagem com menos MB, redimensiona imagem e muda o tamanho das páginas do PDF.", "Escolher PDF ou imagens") {
        FtColuna {
            FtErroArquivo(s)
            FtEntradas(s)
            if (s.entradas.any { it.pdf }) OpcoesPdf(s)
            if (s.entradas.any { it.imagem }) OpcoesImagem(s)
            OdBotao("Começar de novo", { s.limpar() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Terciario)
        }
    }
}

@Composable
private fun OpcoesPdf(s: SessaoReduzir) {
    var papelModo by rememberSaveable { mutableStateOf(false) }
    var nivel by rememberSaveable { mutableStateOf<NivelPdf?>(null) }
    var papel by rememberSaveable { mutableStateOf(Papel.A4) }
    FtPainel(titulo = "PDF") {
        OdSegmentado(listOf(false to "Menos MB", true to "Papel"), papelModo, { papelModo = it })
        if (papelModo) {
            OdGrupoConfig("Tamanho da página") { Papel.entries.forEach { p -> OdLinhaOpcao(p.rotulo, papel == p, { papel = p }) } }
            OdBotao("Mudar para ${papel.name.let { if (it == "Oficio") "Ofício" else it }}", { s.mudarPapel(papel) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
        } else {
            OdGrupoConfig("Como reduzir") {
                OdLinhaOpcao("Sem perda", nivel == null, { nivel = null }, "Páginas idênticas; diminui pouco")
                NivelPdf.entries.forEach { n -> OdLinhaOpcao("Reduzir qualidade: ${n.rotulo.lowercase()}", nivel == n, { nivel = n }, n.explica) }
            }
            OdBotao("Reduzir PDF", { s.comprimirPdf(nivel) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
        }
    }
}

@Composable
private fun OpcoesImagem(s: SessaoReduzir) {
    var medidas by rememberSaveable { mutableStateOf(false) }
    var semPerda by rememberSaveable { mutableStateOf(false) }
    var qualidade by rememberSaveable { mutableFloatStateOf(75f) }
    val imagens = s.entradas.filter { it.imagem }
    FtPainel(titulo = if (imagens.size == 1) "Imagem" else "Imagens") {
        OdSegmentado(listOf(false to "Menos MB", true to "Medidas"), medidas, { medidas = it })
        if (medidas) Medidas(s, imagens)
        else {
            OdGrupoConfig("Como reduzir") {
                OdLinhaOpcao("Reduzir qualidade", !semPerda, { semPerda = false }, "Diminui bastante; em qualidade alta quase não se nota")
                OdLinhaOpcao("Sem perda", semPerda, { semPerda = true }, "Imagem idêntica; tira os dados escondidos e diminui pouco")
            }
            if (!semPerda) FtDeslizante("Qualidade", qualidade, { qualidade = it }, 20f..95f, "${qualidade.toInt()}%")
            OdBotao(if (imagens.size == 1) "Reduzir imagem" else "Reduzir imagens", { s.comprimirImagens(if (semPerda) null else qualidade.toInt()) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
        }
    }
}

private const val MAIOR_LADO = 12_000

@Composable
private fun Medidas(s: SessaoReduzir, imagens: List<Arquivo>) {
    val uma = imagens.singleOrNull()?.let { s.tamanhos[it] }
    var largura by rememberSaveable { mutableStateOf("") }
    var altura by rememberSaveable { mutableStateOf("") }
    // A proporção é sempre mantida: mexer num campo preenche o outro.
    val l = largura.toIntOrNull(); val a = altura.toIntOrNull()
    if (uma != null) {
        FtNota("Hoje: ${uma.largura} × ${uma.altura} pontos. A proporção é mantida.")
        FtLado {
            FtCampo(largura, { v -> largura = v.filter(Char::isDigit).take(5); altura = largura.toIntOrNull()?.let { (it.toLong() * uma.altura / uma.largura).coerceAtLeast(1).toString() } ?: "" }, "Largura", Modifier.weight(1f), teclado = KeyboardType.Number)
            FtCampo(altura, { v -> altura = v.filter(Char::isDigit).take(5); largura = altura.toIntOrNull()?.let { (it.toLong() * uma.largura / uma.altura).coerceAtLeast(1).toString() } ?: "" }, "Altura", Modifier.weight(1f), teclado = KeyboardType.Number)
        }
        FtBotoes {
            listOf(75, 50, 25).forEach { p -> OdBotao("$p%", { largura = (uma.largura * p / 100).coerceAtLeast(1).toString(); altura = (uma.altura * p / 100).coerceAtLeast(1).toString() }, Modifier.weight(1f)) }
        }
        val vale = l != null && a != null && l in 1..MAIOR_LADO && a in 1..MAIOR_LADO
        if (l != null && a != null && !vale) FtNota("Use até $MAIOR_LADO pontos em cada lado.")
        if (vale && l!! > uma.largura) FtNota("Maior que a original: a imagem não ganha detalhes.")
        OdBotao("Redimensionar", { if (vale) s.redimensionar { Imagens.Tamanho(l!!, a!!) } }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, habilitado = vale)
    } else {
        FtCampo(largura, { largura = it.filter(Char::isDigit).take(5) }, "Lado maior", teclado = KeyboardType.Number, sufixo = "pontos", ajuda = "Cada imagem mantém a proporção; as menores que isso ficam como estão.")
        OdBotao("Redimensionar ${imagens.size} imagens", {
            val m = l ?: return@OdBotao
            s.redimensionar { t -> val f = minOf(1.0, m.toDouble() / maxOf(t.largura, t.altura)); Imagens.Tamanho((t.largura * f).toInt().coerceAtLeast(1), (t.altura * f).toInt().coerceAtLeast(1)) }
        }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, habilitado = l != null && l in 1..MAIOR_LADO)
    }
}
