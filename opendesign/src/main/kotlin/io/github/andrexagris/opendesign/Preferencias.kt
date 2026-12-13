package io.github.andrexagris.opendesign

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Guarda as preferências de aparência em SharedPreferences (sem dependências extras).
 * Mesmas chaves e valores da Web (componentes/open-design.js): familia, superficie, toque, movimento, densidade.
 *
 *     var prefs by rememberOdPreferencias()
 *     OpenDesignTema(prefs) { OdTelaConfiguracoes(prefs, aoMudar = { prefs = it }) }
 *
 * padrao: valores usados enquanto a pessoa não escolheu nada (por exemplo, outra família como padrão do app).
 */
@Composable
fun rememberOdPreferencias(chave: String = "open-design", padrao: OdPreferencias = OdPreferencias()): MutableState<OdPreferencias> {
    val contexto = LocalContext.current.applicationContext
    return remember(chave, padrao) { EstadoPreferencias(contexto, chave, padrao) }
}

private class EstadoPreferencias(contexto: Context, chave: String, private val padrao: OdPreferencias) : MutableState<OdPreferencias> {
    private val sp = contexto.getSharedPreferences(chave, Context.MODE_PRIVATE)
    private val estado = mutableStateOf(ler())

    private fun ler() = OdPreferencias(
        familia = OdCor.deId(sp.getString("familia", null)) ?: padrao.familia,
        oled = sp.getString("superficie", null)?.let { it == "oled" } ?: padrao.oled,
        profundidadeAoToque = sp.getString("toque", null)?.let { it != "fixo" } ?: padrao.profundidadeAoToque,
        movimento = OdNivelMovimento.deId(sp.getString("movimento", null)) ?: padrao.movimento,
        densidade = OdDensidade.deId(sp.getString("densidade", null)) ?: padrao.densidade,
    )

    override var value: OdPreferencias
        get() = estado.value
        set(v) {
            estado.value = v
            sp.edit()
                .putString("familia", v.familia.id)
                .putString("superficie", if (v.oled) "oled" else "padrao")
                .putString("toque", if (v.profundidadeAoToque) "afunda" else "fixo")
                .apply { if (v.movimento == null) remove("movimento") else putString("movimento", v.movimento.id) }
                .putString("densidade", v.densidade.id)
                .apply()
        }

    override fun component1() = value
    override fun component2(): (OdPreferencias) -> Unit = { value = it }
}
