package io.github.andrexagris.ferramentas.ui.ferramentas.arquivos

import android.app.Application
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andrexagris.ferramentas.base.arquivos.Arquivo
import io.github.andrexagris.ferramentas.base.arquivos.MIME_PDF
import io.github.andrexagris.ferramentas.base.arquivos.Numeracao
import io.github.andrexagris.ferramentas.base.arquivos.PaginaEscolhida
import io.github.andrexagris.ferramentas.base.arquivos.PosicaoNumero
import io.github.andrexagris.ferramentas.logica.Paginas
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.componentes.FtGradeArrastavel
import io.github.andrexagris.ferramentas.ui.componentes.linhaInteira
import io.github.andrexagris.ferramentas.ui.componentes.mover
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdFolhaInferior
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdItemFolha
import io.github.andrexagris.opendesign.OdLinhaInterruptor
import io.github.andrexagris.opendesign.OdLinhaOpcao
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Uma página na grade. arquivo: posição dele em [SessaoOrganizar.fontes]. */
data class PaginaNaGrade(val id: Int, val arquivo: Int, val indice: Int, val giro: Int = 0)

internal class SessaoOrganizar(app: Application) : SessaoArquivos(app) {
    val paginas = mutableStateListOf<PaginaNaGrade>()
    val marcadas = mutableStateListOf<Int>()
    /** Todos os arquivos já abertos, na ordem em que entraram. Um arquivo sem páginas na grade continua aqui, para o desfazer. */
    val fontes = ArrayList<Arquivo>()
    val miniaturas = HashMap<Int, Miniaturas>()
    val avisos = mutableStateListOf<String>()
    private var proximo = 0

    override suspend fun aoEntrar(a: Arquivo) {
        val m = Miniaturas(a.file)
        val info = withContext(Dispatchers.IO) { pdf.info(a.file) }
        val n = fontes.size
        fontes += a; miniaturas[n] = m
        paginas += (0 until info.paginas).map { PaginaNaGrade(proximo++, n, it) }
        if (info.assinadoDigitalmente) avisos += "\"${a.nome}\" tem assinatura digital. No arquivo novo ela perde a validade; guarde o original."
        else if (info.formulario) avisos += "\"${a.nome}\" tem campos para preencher. No arquivo novo eles viram texto fixo."
    }

    override fun limpar() {
        super.limpar()
        fechar(); fontes.forEach { it.file.delete() }
        fontes.clear(); miniaturas.clear(); paginas.clear(); marcadas.clear(); avisos.clear()
    }

    override fun fechar() { miniaturas.values.forEach { it.fechar() } }

    private fun arquivos() = fontes.map { it.file }
    private fun escolhidas(l: List<PaginaNaGrade>) = l.map { PaginaEscolhida(it.arquivo, it.indice, it.giro) }
    private val nome: String get() = fontes.firstOrNull()?.base ?: "documento"

    fun gerarPdf(numeracao: Numeracao?, livreto: Boolean, so: List<PaginaNaGrade> = paginas.toList()) {
        val junto = so.map { it.arquivo }.distinct().size > 1
        gerar("Montando o PDF") { pasta, passo ->
            val sufixo = when { livreto -> "livreto"; so.size < paginas.size -> "páginas"; junto -> "junto"; numeracao != null -> "numerado"; else -> "organizado" }
            Resultado(listOf(novoArquivo(pasta, "$nome-$sufixo.pdf", MIME_PDF) { f ->
                if (!livreto) pdf.montar(arquivos(), escolhidas(so), f, numeracao, passo)
                else {
                    val tmp = temporario()
                    try { pdf.montar(arquivos(), escolhidas(so), tmp, numeracao, passo); pdf.livreto(tmp, f, passo) } finally { tmp.delete() }
                }
            }), if (livreto) "Livreto pronto" else "PDF pronto",
                if (livreto) "Imprima frente e verso, em A4 deitado, virando pela borda menor, sem redimensionar. Depois dobre o maço ao meio." else "${so.size} ${if (so.size == 1) "página" else "páginas"}.")
        }
    }

    fun girarMarcadas() {
        val quais = marcadas.toSet()
        paginas.indices.forEach { i -> paginas[i].let { p -> if (p.id in quais) paginas[i] = p.copy(giro = (p.giro + 90) % 360) } }
    }

    /** Um PDF para cada parte; as partes contam pela ordem da grade, a partir de 1. */
    fun separar(partes: List<IntRange>) {
        val todas = paginas.toList()
        gerar("Separando") { pasta, passo ->
            val casas = todas.size.toString().length
            fun n(i: Int) = i.toString().padStart(casas, '0')
            // Cria os nomes antes (o mesmo intervalo pode vir duas vezes) e depois grava todos com os originais abertos uma vez só.
            val vazios = partes.map { r -> r to novoArquivo(pasta, "$nome-${if (r.first == r.last) n(r.first) else "${n(r.first)}-${n(r.last)}"}.pdf", MIME_PDF) { it.createNewFile() } }
            pdf.montarVarios(arquivos(), vazios.map { (r, a) -> escolhidas(todas.subList(r.first - 1, r.last)) to a.file }, null, passo)
            val saida = vazios.map { (_, a) -> a.copy(tamanho = a.file.length()) }
            Resultado(saida, if (saida.size == 1) "PDF pronto" else "PDFs prontos")
        }
    }
}

@Composable
internal fun OrganizarPdf() {
    val s: SessaoOrganizar = viewModel()
    FtTelaArquivos(s, SO_PDF, varios = true, FtIcones.Files, "Organizar PDF",
        "Escolha um PDF para separar, girar, remover, reordenar ou numerar as páginas. Escolha vários para juntar num só.", "Escolher PDF") { GradeDePaginas(s) }
}

@Composable
private fun GradeDePaginas(s: SessaoOrganizar) {
    val toasts = LocalToasts.current
    val adicionar = rememberEscolher(s, SO_PDF, varios = true)
    var folha by rememberSaveable { mutableStateOf<String?>(null) }
    val marcadas = s.marcadas.toSet()
    fun remover() {
        // Lê da sessão, não da cópia da tela: a referência a uma função local pode ficar com a marcação antiga.
        val marcadas = s.marcadas.toSet()
        if (marcadas.size == s.paginas.size) { toasts.mostrar("O PDF precisa ficar com pelo menos uma página.", io.github.andrexagris.opendesign.OdTipoToast.Aviso); return }
        val antes = s.paginas.toList()
        s.paginas.removeAll { it.id in marcadas }; s.marcadas.clear()
        val n = marcadas.size
        toasts.mostrar(if (n == 1) "Página removida." else "$n páginas removidas.", acao = "Desfazer", aoAgir = { s.paginas.clear(); s.paginas.addAll(antes) }, duracaoMs = 8000)
    }
    Column(Modifier.fillMaxSize()) {
        FtGradeArrastavel(
            s.paginas, { it.id }, GridCells.Adaptive(104.dp), aoMover = { de, para -> s.paginas.mover(de, para) }, aoSoltar = {}, Modifier.weight(1f).fillMaxWidth(),
            margem = PaddingValues(horizontal = OdMedidas.gradeMargemCompacta, vertical = OdEspacos.e4),
            antes = {
                linhaInteira("topo") {
                    Column(verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
                        FtErroArquivo(s)
                        Text(
                            (if (s.fontes.size == 1) s.fontes[0].nome else "${s.fontes.size} arquivos") + ", ${s.paginas.size} ${if (s.paginas.size == 1) "página" else "páginas"}",
                            style = OdTema.tipografia.uiMedio, color = OdTema.cores.texto,
                        )
                        FtBotoes {
                            OdBotao("Juntar outro PDF", adicionar, Modifier.weight(1f), navega = true)
                            OdBotao(if (marcadas.size == s.paginas.size) "Desmarcar" else "Marcar todas", {
                                val todas = marcadas.size == s.paginas.size
                                s.marcadas.clear(); if (!todas) s.marcadas.addAll(s.paginas.map { it.id })
                            }, Modifier.weight(1f))
                        }
                        FtNota("Toque para marcar páginas e girar, remover ou separar. Toque e segure para arrastar.")
                        s.avisos.forEach { FtNota(it) }
                    }
                }
            },
        ) { p, i, seNaoArrastou ->
            CartaoPagina(s, p, i + 1, p.id in marcadas) { seNaoArrastou { if (p.id in marcadas) s.marcadas.remove(p.id) else s.marcadas.add(p.id) } }
        }
        Column(Modifier.fillMaxWidth().background(OdTema.cores.superficie).padding(horizontal = OdMedidas.gradeMargemCompacta, vertical = OdEspacos.e3), verticalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
            val dePaginas: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
                OdBotao("Girar", { s.girarMarcadas() }, Modifier.weight(1f))
                OdBotao("Remover", { remover() }, Modifier.weight(1f))
                OdBotao("Só estas", { s.gerarPdf(null, false, s.paginas.filter { it.id in s.marcadas }) }, Modifier.weight(1f))
            }
            // Com o celular deitado, uma fileira só: duas esconderiam as páginas.
            val baixa = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 480
            if (marcadas.isNotEmpty() && !baixa) FtBotoes(dePaginas)
            FtBotoes {
                if (marcadas.isNotEmpty() && baixa) dePaginas()
                OdBotao("Mais opções", { folha = "opcoes" }, Modifier.weight(1f), navega = true)
                OdBotao("Gerar PDF", { s.gerarPdf(null, false) }, Modifier.weight(1f), tipo = OdTipoBotao.Primario)
            }
        }
    }
    when (folha) {
        "opcoes" -> OdFolhaInferior({ folha = null }, titulo = "Mais opções") {
            OdItemFolha("Numerar páginas", FtIcones.ListNumbers, navega = true) { folha = "numerar" }
            OdItemFolha("Montar livreto para imprimir e dobrar", FtIcones.Book2, navega = true) { folha = "livreto" }
            OdItemFolha("Separar em vários PDFs", FtIcones.FileScissors, navega = true) { folha = "separar" }
            OdItemFolha("Começar com outro PDF", FtIcones.FolderOpen) { folha = null; s.limpar() }
        }
        "numerar" -> FolhaNumerar({ folha = null }) { n -> folha = null; s.gerarPdf(n, false) }
        "livreto" -> OdFolhaInferior({ folha = null }, titulo = "Montar livreto") {
            val n = s.paginas.size; val folhas = (n + 3) / 4
            Column(Modifier.padding(bottom = OdEspacos.e4), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
                FtNota("Põe duas páginas em cada lado da folha A4, já na ordem para dobrar: $n ${if (n == 1) "página vira" else "páginas viram"} $folhas ${if (folhas == 1) "folha" else "folhas"} frente e verso." +
                    if (n % 4 != 0) (if (n % 4 == 3) " Sobra 1 em branco no fim." else " Sobram ${4 - n % 4} em branco no fim.") else "")
                OdBotao("Gerar livreto", { folha = null; s.gerarPdf(null, true) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
            }
        }
        "separar" -> FolhaSeparar(s.paginas.size, { folha = null }) { folha = null; s.separar(it) }
    }
}

@Composable
private fun CartaoPagina(s: SessaoOrganizar, p: PaginaNaGrade, numero: Int, marcada: Boolean, aoTocar: () -> Unit) {
    val c = OdTema.cores
    val forma = RoundedCornerShape(OdRaios.controle)
    val m = s.miniaturas[p.arquivo]
    val b by produceState(m?.pronta(p.indice, LARGURA_MINIATURA), p.arquivo, p.indice) { if (value == null) value = m?.pagina(p.indice, LARGURA_MINIATURA) }
    Column(
        Modifier.fillMaxWidth().background(if (marcada) c.primaria.fundo else c.superficie, forma)
            .border(if (marcada) 2.dp else OdMedidas.bordaFina, if (marcada) c.primaria.cor else c.borda, forma)
            .toggleable(marcada, role = Role.Checkbox) { aoTocar() }
            .semantics(mergeDescendants = true) { contentDescription = "Página $numero" + (if (s.fontes.size > 1) ", de ${s.fontes[p.arquivo].nome}, página ${p.indice + 1}" else "") + if (p.giro != 0) ", girada ${p.giro} graus" else "" }
            .padding(OdEspacos.e2),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(OdEspacos.e1),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.8f), contentAlignment = Alignment.Center) {
            val img = b
            if (img != null) Image(img.asImageBitmap(), null, Modifier.fillMaxSize().rotate(p.giro.toFloat()).scale(if (p.giro % 180 == 0) 1f else 0.8f))
            else Box(Modifier.fillMaxSize(0.8f).background(Color.White.copy(alpha = 0.08f)))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OdEspacos.e1)) {
            Icon(if (marcada) FtIcones.SquareCheckFilled else FtIcones.Square, null, Modifier.size(18.dp), tint = if (marcada) c.primaria.texto else c.texto2)
            Text("$numero", style = OdTema.tipografia.uiPequeno, color = c.texto)
        }
    }
}

private const val LARGURA_MINIATURA = 240

@Composable
private fun FolhaNumerar(aoFechar: () -> Unit, aoGerar: (Numeracao) -> Unit) {
    var posicao by rememberSaveable { mutableStateOf(PosicaoNumero.Centro) }
    var inicio by rememberSaveable { mutableStateOf("1") }
    var total by rememberSaveable { mutableStateOf(false) }
    val n = inicio.toIntOrNull()?.takeIf { it in 0..99_999 }
    OdFolhaInferior(aoFechar, titulo = "Numerar páginas") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = OdEspacos.e4), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
            OdGrupoConfig("Onde fica o número") { PosicaoNumero.entries.forEach { OdLinhaOpcao(it.rotulo, posicao == it, { posicao = it }) } }
            FtCampo(inicio, { inicio = it.filter(Char::isDigit).take(5) }, "Começar em", teclado = androidx.compose.ui.text.input.KeyboardType.Number, erro = if (n == null) "Digite um número." else null)
            OdGrupoConfig(null) { OdLinhaInterruptor("Mostrar o total", total, { total = it }, "Por exemplo, 2 / 10.") }
            OdBotao("Gerar PDF numerado", { n?.let { aoGerar(Numeracao(posicao, it, total)) } }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, habilitado = n != null)
        }
    }
}

@Composable
private fun FolhaSeparar(total: Int, aoFechar: () -> Unit, aoSeparar: (List<IntRange>) -> Unit) {
    var porIntervalo by rememberSaveable { mutableStateOf(false) }
    var cada by rememberSaveable { mutableStateOf("1") }
    var intervalos by rememberSaveable { mutableStateOf("") }
    val leitura = remember(porIntervalo, cada, intervalos, total) {
        runCatching {
            if (porIntervalo) Paginas.intervalos(intervalos, total)
            else Paginas.partes(total, cada.toIntOrNull()?.takeIf { it >= 1 } ?: throw Paginas.ErroIntervalo("Digite quantas páginas."))
        }
    }
    val partes = leitura.getOrNull()
    val erro = leitura.exceptionOrNull()?.message
    OdFolhaInferior(aoFechar, titulo = "Separar em vários PDFs") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = OdEspacos.e4), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
            OdSegmentado(listOf(false to "Partes iguais", true to "Por páginas"), porIntervalo, { porIntervalo = it })
            if (porIntervalo) FtCampo(intervalos, { intervalos = it }, "Páginas de cada PDF", erro = if (intervalos.isNotBlank()) erro else null, ajuda = "1-3, 4-6, 9 gera três arquivos")
            else FtCampo(cada, { cada = it.filter(Char::isDigit).take(4) }, "Páginas por arquivo", teclado = androidx.compose.ui.text.input.KeyboardType.Number, erro = erro)
            OdBotao(if (partes == null) "Separar" else if (partes.size == 1) "Gerar 1 arquivo" else "Gerar ${partes.size} arquivos", { partes?.let(aoSeparar) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, habilitado = partes != null)
        }
    }
}
