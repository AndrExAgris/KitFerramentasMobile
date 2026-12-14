package io.github.andrexagris.ferramentas.ui.telas

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import io.github.andrexagris.opendesign.odClicavel
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.base.modeloBateria
import io.github.andrexagris.ferramentas.catalogo.Catalogo
import io.github.andrexagris.ferramentas.catalogo.Ferramenta
import io.github.andrexagris.ferramentas.catalogo.Grupo
import io.github.andrexagris.ferramentas.catalogo.disponivel
import io.github.andrexagris.ferramentas.ui.EstadoApp
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.componentes.FtAviso
import io.github.andrexagris.ferramentas.ui.componentes.FtAtalho
import io.github.andrexagris.ferramentas.ui.componentes.FtCartaoGrade
import io.github.andrexagris.ferramentas.ui.componentes.FtGrade2
import io.github.andrexagris.ferramentas.ui.componentes.corGrupo
import io.github.andrexagris.ferramentas.ui.componentes.quantidadeFerramentas
import io.github.andrexagris.ferramentas.ui.icone
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdTelaApp
import io.github.andrexagris.opendesign.OdTema

/**
 * Início: busca no topo, as ferramentas usadas por último e as favoritas a um toque, e a grade dos grupos.
 * O caminho mais comum (abrir de novo uma ferramenta que já usou) fica sem passar pelo grupo.
 */
@Composable
fun TelaInicio(
    estado: EstadoApp,
    aoAbrirGrupo: (Grupo) -> Unit,
    aoAbrirFerramenta: (Ferramenta) -> Unit,
    aoBuscar: () -> Unit,
    barraInferior: @Composable () -> Unit,
) {
    OdTelaApp("Ferramentas", barraInferior = barraInferior) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(vertical = OdEspacos.e4),
            verticalArrangement = Arrangement.spacedBy(OdEspacos.e5),
        ) {
            Column(Modifier.padding(horizontal = OdMedidas.gradeMargemCompacta), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
                val funcionam = Catalogo.ferramentas.count { estado.disponibilidade(it).disponivel }
                val aparelho = modeloBateria()?.nome ?: Build.MODEL
                Text("$funcionam ferramentas funcionam neste $aparelho", style = OdTema.tipografia.ui, color = OdTema.cores.texto2)
                CampoBuscaFalso(aoBuscar)
            }
            val recentes = estado.visiveis(estado.recentes.mapNotNull { Catalogo.porId(it) }).take(4)
            if (recentes.isNotEmpty()) Column(Modifier.padding(horizontal = OdMedidas.gradeMargemCompacta), verticalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                Titulo("Usadas por último", margem = false)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e1)) {
                    recentes.forEach { f -> FtAtalho(f.icone, corGrupo(f.grupo), f.nome, { aoAbrirFerramenta(f) }, Modifier.weight(1f)) }
                    repeat(4 - recentes.size) { Box(Modifier.weight(1f)) }
                }
            }
            val favoritas = estado.visiveis(Catalogo.ferramentas.filter { estado.favorita(it) })
            if (favoritas.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
                Titulo("Favoritas")
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = OdMedidas.gradeMargemCompacta),
                    horizontalArrangement = Arrangement.spacedBy(OdEspacos.e1),
                ) {
                    favoritas.forEach { f -> FtAtalho(f.icone, corGrupo(f.grupo), f.nome, { aoAbrirFerramenta(f) }, Modifier.width(84.dp)) }
                }
            }
            Column(Modifier.padding(horizontal = OdMedidas.gradeMargemCompacta), verticalArrangement = Arrangement.spacedBy(OdEspacos.e3)) {
                Titulo("Grupos", margem = false)
                val grupos = Grupo.entries.filter { estado.visiveis(Catalogo.doGrupo(it)).isNotEmpty() }
                FtGrade2(grupos) { g, m ->
                    val todas = Catalogo.doGrupo(g)
                    val total = estado.visiveis(todas).size
                    val indisponiveis = if (estado.soDisponiveis) 0 else estado.indisponiveis(todas)
                    val detalhe = quantidadeFerramentas(total) + if (indisponiveis > 0) ", $indisponiveis indisponíve${if (indisponiveis == 1) "l" else "is"}" else ""
                    FtCartaoGrade(g.icone, corGrupo(g), g.nome, "${g.descricao}\n$detalhe", { aoAbrirGrupo(g) }, m)
                }
            }
            val escondidas = estado.escondidas(Catalogo.ferramentas)
            if (escondidas > 0) FtAviso(
                FtIcones.Filter, if (escondidas == 1) "1 ferramenta escondida" else "$escondidas ferramentas escondidas",
                "Elas precisam de algo que este aparelho não tem (sensor, rádio, versão do Android ou dado que o fabricante não informa).",
                acao = "Mostrar todas", aoAgir = { estado.definirSoDisponiveis(false) },
            )
            else if (!estado.soDisponiveis) FtAviso(
                FtIcones.Filter, "Mostrando todas as ferramentas",
                "As que não funcionam neste aparelho aparecem em cinza, com o motivo.",
                acao = "Mostrar só as que funcionam", aoAgir = { estado.definirSoDisponiveis(true) },
            )
        }
    }
}

@Composable
private fun Titulo(texto: String, margem: Boolean = true) {
    Text(
        texto, style = OdTema.tipografia.uiMedio, color = OdTema.cores.texto2,
        modifier = Modifier.padding(horizontal = if (margem) OdMedidas.gradeMargemCompacta else 0.dp).semantics { heading() },
    )
}

/** Parece um campo de busca; tocar leva para a aba Buscar, já com o teclado aberto. */
@Composable
private fun CampoBuscaFalso(aoBuscar: () -> Unit) {
    val c = OdTema.cores
    val forma = RoundedCornerShape(OdRaios.controle)
    Row(
        Modifier.fillMaxWidth().heightIn(min = OdMedidas.alvoToque + 8.dp).clip(forma).background(c.superficie).border(OdMedidas.bordaFina, c.bordaControle, forma)
            .odClicavel(aoBuscar, navega = true, rotulo = "Buscar ferramenta", linha = false).padding(horizontal = OdEspacos.e4),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OdEspacos.e3),
    ) {
        Icon(FtIcones.Search, null, Modifier.size(20.dp), tint = c.texto2)
        Text("Buscar ferramenta", style = OdTema.tipografia.ui.copy(fontSize = OdTema.tipografia.uiSubtitulo.fontSize), color = c.texto2)
    }
}
