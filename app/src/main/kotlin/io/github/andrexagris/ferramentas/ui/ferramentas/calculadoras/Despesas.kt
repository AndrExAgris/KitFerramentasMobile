package io.github.andrexagris.ferramentas.ui.ferramentas.calculadoras

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.andrexagris.ferramentas.base.compartilharTexto
import io.github.andrexagris.ferramentas.base.copiarTexto
import io.github.andrexagris.ferramentas.dados.rememberTextoSalvo
import io.github.andrexagris.ferramentas.logica.Despesas
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLinhaMarcar
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.ferramentas.ui.ferramentas.numero
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdBotaoIcone
import io.github.andrexagris.opendesign.OdDialogo
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdFolhaInferior
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaOpcao
import io.github.andrexagris.opendesign.OdLinhaValor
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao

/** Formulário de gasto aberto: null = fechado; id vazio = gasto novo. */
private data class Edicao(val id: String)

/**
 * Dividir despesas: lista de pessoas salva, gastos com quem pagou e quem participou, e o resumo de quem deve
 * quanto a quem, com as dívidas simplificadas.
 */
@Composable
internal fun DividirDespesas() {
    val ctx = LocalContext.current
    val toasts = LocalToasts.current
    var pessoasTexto by rememberTextoSalvo("calc.dividir.pessoas", Despesas.salvarPessoas(listOf(Despesas.Pessoa("eu", "Você"))))
    var gastosTexto by rememberTextoSalvo("calc.dividir.gastos")
    val pessoas = Despesas.lerPessoas(pessoasTexto)
    val gastos = Despesas.lerGastos(gastosTexto)
    fun nome(id: String) = pessoas.firstOrNull { it.id == id }?.nome ?: "?"
    // "Você" no meio da frase fica em minúscula ("Ana deve R$ 15,00 a você").
    fun nomeMeio(id: String) = nome(id).let { if (it == "Você") "você" else it }
    var novaPessoa by rememberSaveable { mutableStateOf("") }
    var edicao by remember { mutableStateOf<Edicao?>(null) }
    var resumo by remember { mutableStateOf(false) }
    var zerar by remember { mutableStateOf(false) }

    FtColuna {
        OdGrupoConfig("Pessoas") {
            pessoas.forEach { p ->
                OdLinhaConfig(p.nome) {
                    OdBotaoIcone(OdIcones.Lixeira, "Remover ${p.nome}", {
                        if (gastos.any { g -> g.pagou == p.id || p.id in g.participantes }) toasts.mostrar("${p.nome} está em algum gasto. Apague ou mude os gastos antes.")
                        else pessoasTexto = Despesas.salvarPessoas(pessoas - p)
                    })
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
            FtCampo(novaPessoa, { novaPessoa = it }, "Nome", Modifier.weight(1f))
            OdBotao("Adicionar", {
                val n = novaPessoa.trim()
                if (n.isNotEmpty()) {
                    pessoasTexto = Despesas.salvarPessoas(pessoas + Despesas.Pessoa(System.currentTimeMillis().toString(36), n))
                    novaPessoa = ""
                }
            }, habilitado = novaPessoa.isNotBlank())
        }
        OdBotao("Adicionar gasto", { edicao = Edicao("") }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = FtIcones.Plus, habilitado = pessoas.size >= 2)
        if (pessoas.size < 2) FtNota("Adicione pelo menos duas pessoas (você incluso) para lançar gastos.")
        if (gastos.isNotEmpty()) {
            OdGrupoConfig("Gastos (${Despesas.reais(gastos.sumOf { it.centavos })} no total)") {
                gastos.forEach { g ->
                    OdLinhaValor(
                        g.descricao.ifBlank { "Gasto" }, Despesas.reais(g.centavos), { edicao = Edicao(g.id) },
                        descricao = "Pago por ${nomeMeio(g.pagou)} · " + if (g.participantes.size == pessoas.size) "dividido entre todos" else "dividido entre " + g.participantes.joinToString(", ") { nome(it) },
                    )
                }
            }
            OdBotao("Ver quem deve a quem", { resumo = true }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
            OdBotao("Apagar todos os gastos", { zerar = true }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Terciario)
        }
        FtNota("Cada gasto é dividido em partes iguais entre quem participou. Toque num gasto para mudar ou apagar. Pessoas e gastos ficam salvos no aparelho.")
    }

    edicao?.let { e ->
        val existente = gastos.firstOrNull { it.id == e.id }
        FormularioGasto(existente, pessoas, aoFechar = { edicao = null }, aoSalvar = { g ->
            gastosTexto = Despesas.salvarGastos(if (existente == null) gastos + g else gastos.map { if (it.id == g.id) g else it })
            edicao = null
            toasts.mostrar("Gasto salvo.")
        }, aoApagar = {
            gastosTexto = Despesas.salvarGastos(gastos.filter { it.id != e.id })
            edicao = null
            toasts.mostrar("Gasto apagado.")
        })
    }

    if (resumo) OdFolhaInferior({ resumo = false }, titulo = "Quem deve a quem") {
        val saldos = Despesas.saldos(gastos)
        val transf = Despesas.simplificar(saldos)
        val texto = buildString {
            appendLine("Dividir despesas")
            if (transf.isEmpty()) appendLine("Ninguém deve nada.")
            transf.forEach { appendLine("${nome(it.de)} deve ${Despesas.reais(it.centavos)} a ${nomeMeio(it.para)}") }
        }.trim()
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = OdEspacos.e6), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
            FtPainel(titulo = if (transf.isEmpty()) "Tudo certo" else "Para acertar") {
                if (transf.isEmpty()) Text("Ninguém deve nada.", style = OdTema.tipografia.ui, color = OdTema.cores.texto)
                transf.forEach { t ->
                    Text("${nome(t.de)} deve ${Despesas.reais(t.centavos)} a ${nomeMeio(t.para)}", style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto)
                }
            }
            OdGrupoConfig("Saldo de cada um") {
                pessoas.forEach { p ->
                    val v = saldos[p.id] ?: 0L
                    OdLinhaConfig(p.nome, descricao = when { v > 0 -> "Tem a receber"; v < 0 -> "Deve"; else -> "Quite" }) {
                        Text(Despesas.reais(kotlin.math.abs(v)), style = OdTema.tipografia.uiMedio, color = OdTema.cores.texto)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                OdBotao("Copiar", { copiarTexto(ctx, texto); toasts.mostrar("Copiado.") }, Modifier.weight(1f))
                OdBotao("Compartilhar", { compartilharTexto(ctx, texto) }, Modifier.weight(1f), tipo = OdTipoBotao.Primario)
            }
            FtNota("As dívidas são simplificadas: em vez de cada um pagar cada gasto, saem poucas transferências que deixam todo mundo quite.")
        }
    }

    if (zerar) OdDialogo("Apagar todos os gastos?", "As pessoas continuam na lista. Os gastos não podem ser recuperados.", "Apagar", {
        gastosTexto = ""; zerar = false; toasts.mostrar("Gastos apagados.")
    }, { zerar = false }, destrutivo = true)
}

@Composable
private fun FormularioGasto(
    existente: Despesas.Gasto?, pessoas: List<Despesas.Pessoa>,
    aoFechar: () -> Unit, aoSalvar: (Despesas.Gasto) -> Unit, aoApagar: () -> Unit,
) {
    var descricao by rememberSaveable { mutableStateOf(existente?.descricao ?: "") }
    var valor by rememberSaveable { mutableStateOf(existente?.let { numBr(it.centavos / 100.0, 2) } ?: "") }
    var pagou by rememberSaveable { mutableStateOf(existente?.pagou ?: pessoas.first().id) }
    var participantes by rememberSaveable { mutableStateOf(existente?.participantes ?: pessoas.map { it.id }) }
    val v = valor.numero()?.takeIf { it > 0 }
    OdFolhaInferior(aoFechar, titulo = if (existente == null) "Novo gasto" else "Mudar gasto") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = OdEspacos.e6), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
            FtCampo(descricao, { descricao = it }, "Descrição (ex.: Uber, mercado)")
            FtCampo(valor, { valor = it }, "Valor", numerico = true, sufixo = "R$")
            OdGrupoConfig("Quem pagou") {
                pessoas.forEach { p -> OdLinhaOpcao(p.nome, p.id == pagou, { pagou = p.id }) }
            }
            OdGrupoConfig("Quem participou") {
                pessoas.forEach { p ->
                    FtLinhaMarcar(p.nome, p.id in participantes, { marcado -> participantes = if (marcado) pessoas.map { it.id }.filter { it in participantes || it == p.id } else participantes - p.id })
                }
            }
            if (v != null && participantes.isNotEmpty()) Text("${Despesas.reais(Despesas.centavos(v) / participantes.size)} para cada um (${participantes.size} ${if (participantes.size == 1) "pessoa" else "pessoas"}).", style = OdTema.tipografia.ui, color = OdTema.cores.texto2)
            OdBotao("Salvar gasto", {
                aoSalvar(Despesas.Gasto(existente?.id ?: System.currentTimeMillis().toString(36), descricao.trim(), Despesas.centavos(v!!), pagou, participantes))
            }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, habilitado = v != null && participantes.isNotEmpty())
            if (existente != null) OdBotao("Apagar gasto", aoApagar, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Destrutivo)
        }
    }
}
