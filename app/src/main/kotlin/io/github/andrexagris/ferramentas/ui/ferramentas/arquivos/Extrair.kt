package io.github.andrexagris.ferramentas.ui.ferramentas.arquivos

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.andrexagris.ferramentas.base.arquivos.Imagens
import io.github.andrexagris.ferramentas.base.arquivos.LeitorPaginas
import io.github.andrexagris.ferramentas.base.arquivos.Ocr
import io.github.andrexagris.ferramentas.base.copiarTexto
import io.github.andrexagris.ferramentas.logica.ExtrairDados
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.componentes.FtAviso
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdTipoBotao
import io.github.andrexagris.opendesign.odClicavel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class SessaoExtrair(app: Application) : SessaoArquivos(app) {
    var texto by mutableStateOf("")
    var achados by mutableStateOf<Map<ExtrairDados.Tipo, List<ExtrairDados.Achado>>?>(null)
    var nota by mutableStateOf<String?>(null)
    /** O arquivo escolhido já foi analisado (ou a análise foi cancelada): não começa de novo sozinha. */
    var tentou = false

    fun doTexto() = executar("Procurando") { _ ->
        achados = withContext(Dispatchers.Default) { ExtrairDados.extrair(texto.take(MAX_TEXTO)) }
        nota = if (texto.length > MAX_TEXTO) "Texto muito longo: só o começo foi analisado." else null
    }

    fun dosArquivos() = executar("Lendo") { passo ->
        tentou = true
        var escaneadas = 0
        val tudo = withContext(Dispatchers.IO) {
            var ocr: Ocr? = null
            fun ler(b: android.graphics.Bitmap): String { val o = ocr ?: Ocr(contexto).also { ocr = it }; return try { o.reconhecer(b) } finally { b.recycle() } }
            try {
                buildString {
                    entradas.toList().forEach { a ->
                        if (a.imagem) { passo(0, 1); escaneadas++; appendLine(ler(Imagens.abrir(contexto, a.file, maxLado = 3000))) }
                        else {
                            var leitor: LeitorPaginas? = null
                            try {
                                appendLine(pdf.texto(a.file, passo) { i ->
                                    val l = leitor ?: LeitorPaginas.abrir(a.file).also { leitor = it }
                                    escaneadas++; ler(l.desenhar(i, 1800))
                                })
                            } finally { leitor?.close() }
                        }
                    }
                }
            } finally { ocr?.close() }
        }
        passo(1, 1)
        achados = withContext(Dispatchers.Default) { ExtrairDados.extrair(tudo) }
        nota = if (escaneadas > 0) "Parte do texto foi lida de imagem e pode ter letras trocadas. Confira antes de usar." else null
    }

    override fun limpar() { super.limpar(); achados = null; nota = null; tentou = false }

    private companion object { const val MAX_TEXTO = 500_000 }
}

@Composable
internal fun ExtrairDadosTela() {
    val s: SessaoExtrair = viewModel()
    val achados = s.achados
    if (achados != null && s.trabalho == null) { BackHandler { s.limpar() }; Achados(s, achados); return }
    FtTelaArquivos(
        s, PDF_E_IMAGEM, varios = false, FtIcones.FileSearch, "Extrair dados",
        "Encontra telefones, e-mails, datas, links, valores, CPF e CNPJ num PDF, numa imagem ou num texto. Se for escaneado, lê a imagem primeiro.", "Escolher PDF ou imagem",
        nota = "Tudo é lido no aparelho, sem internet. O arquivo original não muda.",
        aoReceberTexto = { s.texto = it; s.doTexto() },
        antes = {
            FtCampo(s.texto, { s.texto = it }, "Cole um texto", linhas = 3)
            if (s.texto.isNotBlank()) OdBotao("Extrair do texto", { s.doTexto() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
        },
    ) {
        LaunchedEffect(s.entradas.size) { if (!s.tentou) s.dosArquivos() }
        FtColuna {
            FtErroArquivo(s)
            FtEntradas(s)
            OdBotao("Extrair dados", { s.dosArquivos() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
            OdBotao("Escolher outro arquivo", { s.limpar() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Terciario)
        }
    }
}

@Composable
private fun Achados(s: SessaoExtrair, achados: Map<ExtrairDados.Tipo, List<ExtrairDados.Achado>>) {
    val c = LocalContext.current
    val toasts = LocalToasts.current
    fun copiar(t: String, aviso: String = "Copiado.") { copiarTexto(c, t); toasts.mostrar(aviso) }
    val validos = achados.mapValues { (_, l) -> l.filter { it.valido } }.filterValues { it.isNotEmpty() }
    FtColuna {
        if (achados.values.all { it.isEmpty() }) FtAviso(FtIcones.FileSearch, "Nada encontrado", "Não há telefone, e-mail, data, link, valor, CPF nem CNPJ que dê para reconhecer.")
        else {
            if (validos.isNotEmpty()) OdBotao("Copiar tudo", { copiar(validos.entries.joinToString("\n\n") { (t, l) -> "${t.nome}:\n" + l.joinToString("\n") { it.texto } }) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = OdIcones.Copiar)
            FtNota("Toque num item para copiar.")
        }
        s.nota?.let { FtNota(it) }
        achados.filterValues { it.isNotEmpty() }.forEach { (tipo, l) ->
            OdGrupoConfig("${tipo.nome} (${l.size})") {
                l.take(MAX_LINHAS).forEach { a ->
                    OdLinhaConfig(a.texto, Modifier.odClicavel({ copiar(a.texto) }), descricao = if (a.valido) null else "Os dígitos de verificação não conferem")
                }
                if (l.size > MAX_LINHAS) OdLinhaConfig("e mais ${l.size - MAX_LINHAS}", descricao = "Use Copiar para levar todos")
                val v = validos[tipo].orEmpty()
                if (v.size > 1) OdLinhaConfig("Copiar os ${v.size}", Modifier.odClicavel({ copiar(v.joinToString("\n") { it.texto }, "${v.size} copiados.") }), icone = OdIcones.Copiar)
            }
        }
        OdBotao("Extrair de outro lugar", { s.limpar() }, Modifier.fillMaxWidth())
    }
}

private const val MAX_LINHAS = 200
