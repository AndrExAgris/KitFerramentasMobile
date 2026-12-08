package io.github.andrexagris.ferramentas.ui.ferramentas.calculadoras

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.andrexagris.ferramentas.base.compartilharTexto
import io.github.andrexagris.ferramentas.base.copiarTexto
import io.github.andrexagris.ferramentas.dados.rememberAjusteBool
import io.github.andrexagris.ferramentas.dados.rememberAjusteTexto
import io.github.andrexagris.ferramentas.dados.rememberTextoSalvo
import io.github.andrexagris.ferramentas.logica.Churrasco
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtComoCalcula
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLinhaMarcar
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtTituloSecao
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.ferramentas.ui.ferramentas.numero
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaInterruptor
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao

private fun quantidadeTexto(l: Churrasco.Linha): String = when (l.unidade) {
    Churrasco.Unidade.Kg -> if (l.quantidade < 1) "${numBr(l.quantidade * 1000, 0)} g" else "${numBr(l.quantidade, 1)} kg"
    Churrasco.Unidade.Litro -> "${numBr(l.quantidade, 1)} L"
    Churrasco.Unidade.Unidade, Churrasco.Unidade.Pacote -> numBr(l.quantidade, 0)
}

/**
 * Churrasco: carnes por animal, acompanhamentos, bebidas e utensílios marcados, quantos homens, mulheres e crianças,
 * e a lista de compras. As escolhas ficam salvas (um conjunto de ids por chave).
 */
@Composable
internal fun TelaChurrasco() {
    val ctx = LocalContext.current
    val toasts = LocalToasts.current
    var homens by rememberTextoSalvo("calc.churrasco.homens", "4")
    var mulheres by rememberTextoSalvo("calc.churrasco.mulheres", "4")
    var criancas by rememberTextoSalvo("calc.churrasco.criancas", "2")
    var longo by rememberAjusteBool("calc.churrasco.longo", false)
    var marcadosTexto by rememberAjusteTexto("calc.churrasco.itens", "picanha,linguica-porco,coxinha-asa,pao-frances,pao-alho,arroz,farofa,vinagrete,cerveja,refrigerante,agua,guardanapo,copo,prato")
    val marcados = marcadosTexto.split(',').filter { it.isNotBlank() }.toSet()
    fun alternar(id: String, v: Boolean) { marcadosTexto = (if (v) marcados + id else marcados - id).joinToString(",") }

    val conv = Churrasco.Convidados(homens.numero()?.toInt()?.coerceAtLeast(0) ?: 0, mulheres.numero()?.toInt()?.coerceAtLeast(0) ?: 0, criancas.numero()?.toInt()?.coerceAtLeast(0) ?: 0)
    val carnes = Churrasco.carnes.filter { it.id in marcados }
    val totalCarne = Churrasco.totalCarne(conv, longo)
    val divisao = Churrasco.divisaoCarne(carnes, totalCarne).map { (c, kg) -> Churrasco.Linha(c.nome, kotlin.math.ceil(kg * 10 - 1e-9) / 10, Churrasco.Unidade.Kg) }
    val acomp = Churrasco.acompanhamentos.filter { it.id in marcados }.mapNotNull { Churrasco.linha(it, conv, longo) }
    val bebidas = Churrasco.bebidas.filter { it.id in marcados }.mapNotNull { Churrasco.linha(it, conv, longo) }
    val utens = Churrasco.utensilios.filter { it.id in marcados }.mapNotNull { Churrasco.linha(it, conv, false) }
    val grelha = Churrasco.churrasqueira(totalCarne, conv, bebidas.isNotEmpty())

    val lista = buildString {
        append("Churrasco para ${conv.total} pessoas (${conv.homens} homens, ${conv.mulheres} mulheres, ${conv.criancas} crianças)\n")
        listOf("Carnes" to divisao, "Acompanhamentos" to acomp, "Bebidas" to bebidas, "Churrasqueira" to grelha, "Utensílios" to utens).forEach { (t, ls) ->
            if (ls.isNotEmpty()) {
                append("\n$t\n")
                ls.forEach { l -> append("- ${l.nome}: ${quantidadeTexto(l)}${l.compra?.let { " ($it)" } ?: ""}\n") }
            }
        }
    }

    FtColuna {
        FtTituloSecao("Convidados")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
            FtCampo(homens, { homens = it }, "Homens", Modifier.weight(1f), numerico = true)
            FtCampo(mulheres, { mulheres = it }, "Mulheres", Modifier.weight(1f), numerico = true)
            FtCampo(criancas, { criancas = it }, "Crianças", Modifier.weight(1f), numerico = true)
        }
        OdGrupoConfig(null) { OdLinhaInterruptor("Churrasco longo (mais de 4 horas)", longo, { longo = it }, "Põe 25% a mais de comida e bebida.") }

        FtTituloSecao("Carnes")
        Churrasco.Animal.entries.forEach { animal ->
            OdGrupoConfig(animal.nome) {
                Churrasco.carnes.filter { it.animal == animal }.forEach { c -> FtLinhaMarcar(c.nome, c.id in marcados, { alternar(c.id, it) }) }
            }
        }
        FtTituloSecao("Acompanhamentos")
        OdGrupoConfig(null) { Churrasco.acompanhamentos.forEach { i -> FtLinhaMarcar(i.nome, i.id in marcados, { alternar(i.id, it) }) } }
        FtTituloSecao("Bebidas")
        OdGrupoConfig(null) {
            Churrasco.bebidas.forEach { i -> FtLinhaMarcar(i.nome, i.id in marcados, { alternar(i.id, it) }, if (i.porCrianca == 0.0) "Só para adultos" else null) }
        }
        FtTituloSecao("Utensílios")
        OdGrupoConfig(null) { Churrasco.utensilios.forEach { i -> FtLinhaMarcar(i.nome, i.id in marcados, { alternar(i.id, it) }) } }

        FtTituloSecao("Lista de compras")
        if (conv.total == 0) { FtNota("Digite quantas pessoas vão."); return@FtColuna }
        if (carnes.isEmpty()) FtNota("Marque pelo menos uma carne.")
        else Text("Carne no total: ${numBr(totalCarne, 1)} kg", style = OdTema.tipografia.uiMedio, color = OdTema.cores.texto)
        listOf("Carnes" to divisao, "Acompanhamentos" to acomp, "Bebidas" to bebidas, "Churrasqueira" to grelha, "Utensílios" to utens).forEach { (titulo, ls) ->
            if (ls.isNotEmpty()) OdGrupoConfig(titulo) {
                ls.forEach { l ->
                    OdLinhaConfig(l.nome, descricao = l.compra) {
                        Text(quantidadeTexto(l), style = OdTema.tipografia.uiSubtitulo.copy(fontFeatureSettings = "tnum"), color = OdTema.cores.texto)
                    }
                }
            }
        }
        FtBotoes {
            OdBotao("Copiar lista", { copiarTexto(ctx, lista); toasts.mostrar("Lista copiada.") }, Modifier.weight(1f))
            OdBotao("Compartilhar", { compartilharTexto(ctx, lista) }, Modifier.weight(1f), tipo = OdTipoBotao.Primario)
        }
        FtComoCalcula("Como é a conta", """
            Carne: ${numBr(Churrasco.CARNE_HOMEM * 1000, 0)} g por homem, ${numBr(Churrasco.CARNE_MULHER * 1000, 0)} g por mulher e ${numBr(Churrasco.CARNE_CRIANCA * 1000, 0)} g por criança, que é a média das calculadoras de churrasco da internet para um churrasco de até 4 horas com acompanhamentos. Churrasco longo: 25% a mais.

            O total é dividido entre as carnes marcadas pelo peso de cada uma: cortes de boi contam 1, costela 1,3 (tem osso), linguiça 0,8, cortes de frango 0,6 e coração 0,4. Assim, quem marca picanha, linguiça e asinha leva mais picanha do que asinha.

            Por pessoa (homem, mulher, criança): pão de alho 2, 2 e 1; pão francês 1, 1 e meio; cerveja 1,6 L e 1 L só para adultos; refrigerante 0,6 L para adultos e 0,8 L para crianças; água 0,5 L.

            Churrasqueira: 1 kg de carvão por quilo de carne, 50 g de sal grosso por quilo e 1 kg de gelo por pessoa quando há bebida.

            Tudo é arredondado para cima (unidades inteiras, quilos de 100 em 100 g e embalagens inteiras).
        """.trimIndent())
    }
}
