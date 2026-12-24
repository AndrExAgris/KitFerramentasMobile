package io.github.andrexagris.ferramentas.base

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import io.github.andrexagris.ferramentas.MainActivity
import io.github.andrexagris.ferramentas.R
import io.github.andrexagris.ferramentas.catalogo.Catalogo
import io.github.andrexagris.ferramentas.catalogo.titulo

/** Segurar o ícone do app mostra as últimas ferramentas usadas e abre direto nelas. */
fun Context.atualizarAtalhos(recentes: List<String>) {
    runCatching {
        ShortcutManagerCompat.setDynamicShortcuts(this, recentes.mapNotNull { Catalogo.porId(it) }.take(3).mapIndexed { i, f ->
            ShortcutInfoCompat.Builder(this, f.id).setShortLabel(f.titulo).setLongLabel(f.nome).setRank(i)
                .setIcon(IconCompat.createWithResource(this, R.mipmap.ic_launcher))
                .setIntent(Intent(this, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra(MainActivity.EXTRA_FERRAMENTA, f.id))
                .build()
        })
    }
}
