package io.github.andrexagris.ferramentas.ui.ferramentas.arquivos

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andrexagris.ferramentas.base.arquivos.Arquivo
import io.github.andrexagris.ferramentas.base.arquivos.FalhaArquivo
import io.github.andrexagris.ferramentas.base.arquivos.FormatoImagem
import io.github.andrexagris.ferramentas.base.arquivos.Imagens
import io.github.andrexagris.ferramentas.base.arquivos.LeitorPaginas
import io.github.andrexagris.ferramentas.base.arquivos.MIME_PDF
import io.github.andrexagris.ferramentas.base.arquivos.Papel
import io.github.andrexagris.ferramentas.logica.Paginas
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.componentes.FtGradeArrastavel
import io.github.andrexagris.ferramentas.ui.componentes.linhaInteira
import io.github.andrexagris.ferramentas.ui.componentes.mover
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdLinhaOpcao
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class SessaoConverter(app: Application) : SessaoArquivos(app) {
    fun imagensEmPdf(papel: Papel?) {
        val imagens = entradas.filter { it.imagem }
        gerar("Montando o PDF") { pasta, passo ->
            Resultado(listOf(novoArquivo(pasta, "${imagens[0].base}.pdf", MIME_PDF) { pdf.deImagens(imagens.map { i -> i.file }, papel, it, passo) }), "PDF pronto", "${imagens.size} ${if (imagens.size == 1) "página" else "páginas"}, na ordem da lista.")
        }
    }

    fun trocarFormato(formato: FormatoImagem) {
        val imagens = entradas.filter { it.imagem }
        gerar("Convertendo") { pasta, passo ->
            var reduzidas = 0
            val saida = imagens.mapIndexed { i, a ->
                passo(i, imagens.size)
                val t = Imagens.tamanho(a.file)
                val b = Imagens.abrir(contexto, a.file)
                if (b.width < t.largura) reduzidas++
                try { novoArquivo(pasta, "${a.base}.${formato.extensao}", formato.mime) { f -> f.outputStream().buffered().use { Imagens.gravar(b, formato, null, it) } } } finally { b.recycle() }
            }
            Resultado(saida, if (saida.size == 1) "Imagem pronta" else "Imagens prontas",
                listOfNotNull(
                    if (reduzidas > 0) "Imagem grande demais para a memória deste aparelho: saiu menor que a original." else null,
                    if (formato == FormatoImagem.Jpg) "JPG não guarda transparência: o que era transparente ficou branco." else null,
                ).joinToString(" ").ifEmpty { null }, imagens.sumOf { it.tamanho })
        }
    }

    /** paginas: texto como "1-3, 5"; vazio são todas. */
    fun pdfEmImagens(formato: FormatoImagem, pontos: Int, paginas: String) {
        val pdfs = entradas.filter { it.pdf }
        gerar("Convertendo as páginas") { pasta, passo ->
            var menor = false
            val saida = ArrayList<Arquivo>()
            pdfs.forEach { a ->
                LeitorPaginas.abrir(a.file).use { l ->
                    val quais = if (paginas.isBlank()) (0 until l.total).toList() else try { Paginas.intervalos(paginas, l.total).flatMap { r -> r.map { it - 1 } }.distinct() } catch (x: Paginas.ErroIntervalo) { throw FalhaArquivo(x.message!!) }
                    val casas = l.total.toString().length
                    quais.forEachIndexed { i, p ->
                        passo(i, quais.size)
                        val largura = (l.tamanho(p).first * pontos / 72f).toInt()
                        val b = l.desenhar(p, largura)
                        if (b.width < largura * 0.95) menor = true
                        try { saida += novoArquivo(pasta, "${a.base}-${(p + 1).toString().padStart(casas, '0')}.${formato.extensao}", formato.mime) { f -> f.outputStream().buffered().use { Imagens.gravar(b, formato, if (formato == FormatoImagem.Jpg) 90 else null, it) } } } finally { b.recycle() }
                    }
                }
            }
            Resultado(saida, if (saida.size == 1) "Imagem pronta" else "Imagens prontas", if (menor) "Página muito grande: saiu com menos resolução para caber na memória." else null)
        }
    }
}

@Composable
internal fun ConverterArquivos() {
    val s: SessaoConverter = viewModel()
    FtTelaArquivos(s, PDF_E_IMAGEM, varios = true, FtIcones.FileExport, "Converter",
        "Imagens viram PDF ou trocam de formato (JPG, PNG, WebP). Páginas de PDF viram imagens.", "Escolher imagens ou PDF") { OpcoesConverter(s) }
}

@Composable
private fun OpcoesConverter(s: SessaoConverter) {
    val mais = rememberEscolher(s, PDF_E_IMAGEM, varios = true)
    val nImagens = s.entradas.count { it.imagem }
    val temPdf = s.entradas.any { it.pdf }
    var emPdf by rememberSaveable { mutableStateOf(true) }
    var papel by rememberSaveable { mutableStateOf<Papel?>(Papel.A4) }
    var formato by rememberSaveable { mutableStateOf(FormatoImagem.Jpg) }
    var alta by rememberSaveable { mutableStateOf(false) }
    var formatoPdf by rememberSaveable { mutableStateOf(FormatoImagem.Jpg) }
    var paginas by rememberSaveable { mutableStateOf("") }
    FtGradeArrastavel(
        s.entradas, { it.file.name }, GridCells.Adaptive(104.dp), { de, para -> s.entradas.mover(de, para) }, {}, Modifier.fillMaxSize(),
        margem = PaddingValues(horizontal = OdMedidas.gradeMargemCompacta, vertical = OdEspacos.e4),
        antes = {
            if (s.erro != null || nImagens > 1) linhaInteira("topo") {
                Column(verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
                    FtErroArquivo(s)
                    if (nImagens > 1) FtNota("A ordem da lista é a ordem das páginas. Toque e segure para arrastar.")
                }
            }
        },
        depois = {
            linhaInteira("opcoes") {
                Column(verticalArrangement = Arrangement.spacedBy(OdEspacos.e4)) {
                    OdBotao("Adicionar arquivos", mais, Modifier.fillMaxWidth(), icone = FtIcones.FilePlus, navega = true)
                    if (nImagens > 0) FtPainel(titulo = if (nImagens == 1) "1 imagem" else "$nImagens imagens") {
                        OdSegmentado(listOf(true to "Para PDF", false to "Outro formato"), emPdf, { emPdf = it })
                        if (emPdf) {
                            OdGrupoConfig("Tamanho da página") {
                                listOf(Papel.A4, Papel.Carta).forEach { p -> OdLinhaOpcao(p.rotulo, papel == p, { papel = p }) }
                                OdLinhaOpcao("Do tamanho da imagem", papel == null, { papel = null })
                            }
                            OdBotao("Gerar PDF", { s.imagensEmPdf(papel) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
                        } else {
                            OdSegmentado(FormatoImagem.entries.map { it to it.rotulo }, formato, { formato = it })
                            FtNota(when (formato) { FormatoImagem.Jpg -> "Menor, bom para fotos. Não guarda transparência."; FormatoImagem.Png -> "Sem perda, bom para desenhos e capturas de tela."; FormatoImagem.Webp -> "Sem perda e menor que PNG, mas alguns programas antigos não abrem." })
                            OdBotao("Converter para ${formato.rotulo}", { s.trocarFormato(formato) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
                        }
                    }
                    if (temPdf) FtPainel(titulo = "Páginas do PDF em imagens") {
                        OdSegmentado(listOf(FormatoImagem.Jpg to "JPG", FormatoImagem.Png to "PNG"), formatoPdf, { formatoPdf = it })
                        OdSegmentado(listOf(false to "Para ver na tela", true to "Para imprimir"), alta, { alta = it })
                        FtCampo(paginas, { paginas = it }, "Páginas", ajuda = "Por exemplo, 1-3, 5. Vazio converte todas.")
                        OdBotao("Gerar imagens", { s.pdfEmImagens(formatoPdf, if (alta) 300 else 150, paginas) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
                    }
                    OdBotao("Começar de novo", { s.limpar() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Terciario)
                }
            }
        },
    ) { a, i, _ -> CartaoArquivo(a, i + 1) { s.tirar(a) } }
}

@Composable
private fun CartaoArquivo(a: Arquivo, numero: Int, aoTirar: () -> Unit) {
    val c = OdTema.cores
    val ctx = LocalContext.current
    val b by produceState<Bitmap?>(null, a.file) {
        if (a.imagem) value = withContext(Dispatchers.IO) { runCatching { Imagens.abrir(ctx, a.file, maxLado = 240) }.getOrNull() }
    }
    Column(Modifier.fillMaxWidth().background(c.superficie, RoundedCornerShape(OdRaios.controle)).padding(OdEspacos.e2).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(OdEspacos.e1)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            val img = b
            if (img != null) Image(img.asImageBitmap(), null, Modifier.fillMaxSize())
            else Icon(if (a.pdf) FtIcones.FileTypePdf else FtIcones.Photo, null, Modifier.align(Alignment.BottomCenter).padding(bottom = OdEspacos.e2).size(40.dp), tint = c.texto2)
            Box(Modifier.align(Alignment.TopEnd).background(c.superficie.copy(alpha = 0.8f), RoundedCornerShape(OdRaios.controle))) { OdBotaoIcone(OdIcones.Fechar, "Tirar ${a.nome}", aoTirar) }
        }
        Text("$numero. ${a.nome}", style = OdTema.tipografia.uiPequeno, color = c.texto, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
