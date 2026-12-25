package io.github.andrexagris.ferramentas.ui.ferramentas.arquivos

import io.github.andrexagris.ferramentas.ui.ferramentas.TelaDeFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.com

fun telasArquivos(): Map<String, TelaDeFerramenta> = mapOf(
    "arquivos.organizar" com { OrganizarPdf() },
    "arquivos.assinar" com { AssinarPdf() },
    "arquivos.converter" com { ConverterArquivos() },
    "arquivos.reduzir" com { ReduzirArquivos() },
    "arquivos.proteger" com { ProtegerArquivos() },
    "arquivos.extrair" com { ExtrairDadosTela() },
)
