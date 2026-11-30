package io.github.andrexagris.ferramentas.ui.ferramentas.utilidades

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import io.github.andrexagris.ferramentas.base.copiarTexto
import io.github.andrexagris.ferramentas.base.formatarHora
import io.github.andrexagris.ferramentas.base.localeBr
import io.github.andrexagris.ferramentas.dados.rememberAjusteBool
import io.github.andrexagris.ferramentas.dados.rememberAjusteTexto
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaInterruptor
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Gerador aleatório criptográfico: nenhum resultado é previsível nem se repete por semente. */
private val aleatorio = SecureRandom()

private enum class TipoSorteio(val rotulo: String) {
    Numero("Número"), Lista("Lista"), Letra("Letra"), Pais("País"),
    Data("Data"), Moeda("Moeda"), Dado("Dado"), SimNao("Sim ou não"),
}

/** Um resultado do histórico. */
private data class Sorteio(val tipo: String, val resultado: String, val quando: Long)

/** Sorteia [quantos] itens de [itens]; sem repetição, cada um sai no máximo uma vez. */
private fun <T> sortear(itens: List<T>, quantos: Int, repetir: Boolean): List<T> =
    if (repetir) List(quantos) { itens[aleatorio.nextInt(itens.size)] }
    else itens.shuffled(aleatorio).take(quantos)

/** Nomes dos países em português, a partir da lista ISO do próprio Java (sem lista escrita à mão). */
private val paises: List<String> by lazy {
    val br = Locale.forLanguageTag("pt-BR")
    Locale.getISOCountries().map { Locale.Builder().setRegion(it).build().getDisplayCountry(br) }.filter { it.isNotBlank() }.distinct().sorted()
}

@Composable
fun Sorteador() {
    val c = LocalContext.current
    val toasts = LocalToasts.current
    var tipoTexto by rememberAjusteTexto("utilidades.sorteador.tipo", TipoSorteio.Numero.name)
    val tipo = TipoSorteio.entries.firstOrNull { it.name == tipoTexto } ?: TipoSorteio.Numero
    var de by rememberAjusteTexto("utilidades.sorteador.de", "1")
    var ate by rememberAjusteTexto("utilidades.sorteador.ate", "100")
    var quantos by rememberAjusteTexto("utilidades.sorteador.quantos", "1")
    var repetir by rememberAjusteBool("utilidades.sorteador.repetir", false)
    var lista by rememberAjusteTexto("utilidades.sorteador.lista", "")
    var dataDe by rememberAjusteTexto("utilidades.sorteador.data-de", "01/01/2026")
    var dataAte by rememberAjusteTexto("utilidades.sorteador.data-ate", "31/12/2026")
    var lados by rememberAjusteTexto("utilidades.sorteador.lados", "6")
    var resultado by rememberSaveable { mutableStateOf<String?>(null) }
    var erro by remember { mutableStateOf<String?>(null) }
    val historico = remember { mutableStateListOf<Sorteio>() }

    val usaQuantidade = tipo in setOf(TipoSorteio.Numero, TipoSorteio.Lista, TipoSorteio.Letra, TipoSorteio.Pais, TipoSorteio.Dado, TipoSorteio.Moeda, TipoSorteio.Data)
    val usaRepeticao = tipo in setOf(TipoSorteio.Numero, TipoSorteio.Lista, TipoSorteio.Letra, TipoSorteio.Pais, TipoSorteio.Data)

    fun executar() {
        erro = null
        val n = quantos.toIntOrNull()?.takeIf { it >= 1 } ?: 1
        val r: Result<List<String>> = runCatching {
            when (tipo) {
                TipoSorteio.Numero -> {
                    val a = de.trim().toLongOrNull() ?: error("Digite o menor número.")
                    val b = ate.trim().toLongOrNull() ?: error("Digite o maior número.")
                    val (min, max) = if (a <= b) a to b else b to a
                    val faixa = max - min + 1
                    if (n > 1000) error("Sorteie até 1000 números de uma vez.")
                    if (!repetir && n > faixa) error("Sem repetição, a faixa de $min a $max só tem $faixa números.")
                    if (repetir || faixa > 100_000) {
                        val vistos = LinkedHashSet<Long>()
                        val saida = mutableListOf<Long>()
                        while (saida.size < n) {
                            val v = min + (aleatorio.nextDouble() * faixa).toLong().coerceAtMost(faixa - 1)
                            if (repetir || vistos.add(v)) saida += v
                        }
                        saida.map { it.toString() }
                    } else sortear((min..max).toList(), n, false).map { it.toString() }
                }
                TipoSorteio.Lista -> {
                    val itens = lista.lines().map { it.trim() }.filter { it.isNotEmpty() }
                    if (itens.isEmpty()) error("Escreva os itens da lista, um por linha.")
                    if (!repetir && n > itens.size) error("Sem repetição, a lista só tem ${itens.size} itens.")
                    sortear(itens, n, repetir)
                }
                TipoSorteio.Letra -> {
                    if (!repetir && n > 26) error("Sem repetição, o alfabeto só tem 26 letras.")
                    sortear(('A'..'Z').map { it.toString() }, n, repetir)
                }
                TipoSorteio.Pais -> {
                    if (!repetir && n > paises.size) error("Sem repetição, a lista tem ${paises.size} países.")
                    sortear(paises, n, repetir)
                }
                TipoSorteio.Data -> {
                    val f = SimpleDateFormat("dd/MM/yyyy", localeBr).apply { isLenient = false }
                    val a = runCatching { f.parse(dataDe.trim())!!.time }.getOrNull() ?: error("Escreva a data inicial como dd/mm/aaaa.")
                    val b = runCatching { f.parse(dataAte.trim())!!.time }.getOrNull() ?: error("Escreva a data final como dd/mm/aaaa.")
                    val (ini, fim) = if (a <= b) a to b else b to a
                    val dias = ((fim - ini) / 86_400_000L).toInt() + 1
                    if (!repetir && n > dias) error("Sem repetição, o período só tem $dias dias.")
                    val semana = SimpleDateFormat("EEEE", localeBr)
                    sortear((0 until dias).toList(), n, repetir).sorted().map { d ->
                        val cal = Calendar.getInstance().apply { timeInMillis = ini; add(Calendar.DAY_OF_MONTH, d) }
                        "${f.format(cal.time)} (${semana.format(cal.time)})"
                    }
                }
                TipoSorteio.Moeda -> List(n.coerceAtMost(1000)) { if (aleatorio.nextBoolean()) "Cara" else "Coroa" }
                TipoSorteio.Dado -> {
                    val l = lados.toIntOrNull()?.takeIf { it in 2..1000 } ?: error("O dado precisa ter de 2 a 1000 lados.")
                    List(n.coerceAtMost(1000)) { (aleatorio.nextInt(l) + 1).toString() }
                }
                TipoSorteio.SimNao -> listOf(if (aleatorio.nextBoolean()) "Sim" else "Não")
            }
        }
        r.onSuccess { itens ->
            val texto = when {
                tipo == TipoSorteio.Moeda && itens.size > 1 -> itens.joinToString(", ") + "\n" + "${itens.count { it == "Cara" }} caras, ${itens.count { it == "Coroa" }} coroas"
                tipo == TipoSorteio.Dado && itens.size > 1 -> itens.joinToString(", ") + "\nSoma: ${itens.sumOf { it.toInt() }}"
                tipo == TipoSorteio.Data -> itens.joinToString("\n")
                else -> itens.joinToString(", ")
            }
            resultado = texto
            historico.add(0, Sorteio(tipo.rotulo, texto, System.currentTimeMillis()))
            if (historico.size > 30) historico.removeAt(historico.lastIndex)
        }.onFailure { erro = it.message ?: "Não deu para sortear." }
    }

    FtColuna {
        Column(verticalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
            OdSegmentado(TipoSorteio.entries.take(4).map { it to it.rotulo }, tipo, { tipoTexto = it.name; resultado = null; erro = null })
            OdSegmentado(TipoSorteio.entries.drop(4).map { it to it.rotulo }, tipo, { tipoTexto = it.name; resultado = null; erro = null })
        }
        when (tipo) {
            TipoSorteio.Numero -> FtBotoes {
                FtCampo(de, { de = it }, "De", Modifier.weight(1f), numerico = true)
                FtCampo(ate, { ate = it }, "Até", Modifier.weight(1f), numerico = true)
            }
            TipoSorteio.Lista -> FtCampo(lista, { lista = it }, "Itens, um por linha", linhas = 5)
            TipoSorteio.Data -> FtBotoes {
                FtCampo(dataDe, { dataDe = it }, "De (dd/mm/aaaa)", Modifier.weight(1f))
                FtCampo(dataAte, { dataAte = it }, "Até (dd/mm/aaaa)", Modifier.weight(1f))
            }
            TipoSorteio.Dado -> FtCampo(lados, { lados = it.filter(Char::isDigit) }, "Lados do dado", numerico = true)
            else -> {}
        }
        if (usaQuantidade) FtCampo(quantos, { quantos = it.filter(Char::isDigit) }, "Quantos sortear", numerico = true)
        if (usaRepeticao) OdGrupoConfig(null) {
            OdLinhaInterruptor("Pode repetir", repetir, { repetir = it }, if (repetir) "O mesmo resultado pode sair mais de uma vez" else "Cada resultado sai no máximo uma vez")
        }
        OdBotao("Sortear", { executar() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = io.github.andrexagris.ferramentas.ui.FtIcones.ArrowsShuffle)
        erro?.let { FtNota(it) }
        resultado?.let { r ->
            FtPainel(titulo = "Resultado") {
                Text(
                    r, style = if (r.length <= 24) OdTema.tipografia.leituraDestaque else OdTema.tipografia.uiSubtitulo,
                    color = OdTema.cores.texto, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                )
                OdBotao("Copiar resultado", { copiarTexto(c, r); toasts.mostrar("Resultado copiado.") }, Modifier.fillMaxWidth(), icone = io.github.andrexagris.ferramentas.ui.FtIcones.Copy)
            }
        }
        if (historico.size > 1) OdGrupoConfig("Sorteios anteriores") {
            historico.drop(1).take(15).forEach { s -> OdLinhaConfig(s.resultado.lines().first(), descricao = "${s.tipo} · ${formatarHora(s.quando)}") }
        }
        if (tipo == TipoSorteio.Lista) FtNota("Serve para sortear nomes, tarefas ou a ordem de apresentação: com \"Quantos sortear\" igual ao tamanho da lista e sem repetição, sai a lista inteira embaralhada.")
    }
}
