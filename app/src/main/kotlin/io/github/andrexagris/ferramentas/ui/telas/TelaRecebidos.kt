package io.github.andrexagris.ferramentas.ui.telas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import io.github.andrexagris.ferramentas.base.arquivos.Recebidos
import io.github.andrexagris.ferramentas.base.formatarBytes
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.componentes.FtAviso
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.arquivos.FerramentasPara
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdTelaApp
import io.github.andrexagris.opendesign.OdTema

/** Chegou PDF ou imagem pelo Compartilhar de outro app: escolher o que fazer com ele. */
@Composable
fun TelaRecebidos(aoVoltar: () -> Unit) {
    val p by Recebidos.compartilhado.collectAsState()
    OdTelaApp("O que fazer?", aoVoltar = aoVoltar) { padding ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(horizontal = OdMedidas.gradeMargemCompacta, vertical = OdEspacos.e4),
            verticalArrangement = Arrangement.spacedBy(OdEspacos.e4),
        ) {
            val r = p
            if (r == null) FtAviso(FtIcones.Files, "Nada recebido", "Compartilhe o arquivo de novo a partir do outro app.")
            else if (r.copiando) CircularProgressIndicator(color = OdTema.cores.primaria.cor)
            else {
                r.falhas.forEach { FtNota(it) }
                if (r.arquivos.isEmpty()) FtAviso(FtIcones.Files, "Não deu para abrir", "O Ferramentas recebe PDF e imagem. Compartilhe de novo a partir do outro app.")
                else {
                    OdGrupoConfig(if (r.arquivos.size == 1) "Recebido" else "${r.arquivos.size} recebidos") {
                        r.arquivos.take(5).forEach { OdLinhaConfig(it.nome, descricao = formatarBytes(it.tamanho), icone = if (it.pdf) FtIcones.FileTypePdf else FtIcones.Photo) }
                        if (r.arquivos.size > 5) OdLinhaConfig("e mais ${r.arquivos.size - 5}")
                    }
                    FerramentasPara(r.arquivos, rolar = false)
                }
            }
        }
    }
}
