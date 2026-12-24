package io.github.andrexagris.ferramentas.servicos

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import io.github.andrexagris.ferramentas.R
import io.github.andrexagris.ferramentas.base.Canais
import io.github.andrexagris.ferramentas.base.IdsNotificacao
import io.github.andrexagris.ferramentas.base.intentAbrirApp
import io.github.andrexagris.ferramentas.base.podeNotificar
import io.github.andrexagris.ferramentas.dados.Ajustes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Timer pelo alarme do sistema: toca na hora mesmo com o app fechado ou a tela apagada.
 * O fim (relógio de parede, em ms) fica no DataStore em [CHAVE_FIM]; vazio = sem timer.
 */
object TimerSistema {
    const val CHAVE_FIM = "utilidades.cronometro.timer-fim"
    private const val ACAO_PARAR = "io.github.andrexagris.ferramentas.TIMER_PARAR"

    private fun pendente(c: Context, criar: Boolean): PendingIntent? = PendingIntent.getBroadcast(
        c, 0, Intent(c, ReceptorTimer::class.java),
        PendingIntent.FLAG_IMMUTABLE or if (criar) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE,
    )

    // USE_EXACT_ALARM é concedida na instalação; a checagem cobre o caso de o sistema negar mesmo assim.
    @android.annotation.SuppressLint("MissingPermission")
    fun agendar(c: Context, fimMs: Long) {
        val am = c.getSystemService(AlarmManager::class.java)
        val pi = pendente(c, true) ?: return
        if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fimMs, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, fimMs, pi)
    }

    /** O alarme ainda está marcado no sistema (some ao reiniciar o aparelho). */
    fun agendado(c: Context): Boolean = pendente(c, false) != null

    fun cancelar(c: Context) {
        pendente(c, false)?.let { c.getSystemService(AlarmManager::class.java).cancel(it); it.cancel() }
        silenciar(c)
    }

    fun silenciar(c: Context) = c.getSystemService(NotificationManager::class.java).cancel(IdsNotificacao.TIMER)

    internal fun notificacao(c: Context): Notification {
        val parar = PendingIntent.getBroadcast(c, 1, Intent(c, ReceptorTimer::class.java).setAction(ACAO_PARAR), PendingIntent.FLAG_IMMUTABLE)
        return NotificationCompat.Builder(c, Canais.TIMER)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setContentTitle("Tempo esgotado")
            .setContentText("O timer terminou.")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setContentIntent(c.intentAbrirApp("utilidades.cronometro"))
            .setDeleteIntent(parar)
            .addAction(0, "Parar", parar)
            .setAutoCancel(true)
            .build()
            // Insistente: o som se repete até a pessoa tocar em Parar ou abrir a notificação.
            .apply { flags = flags or Notification.FLAG_INSISTENT }
    }

    internal fun ehParar(i: Intent) = i.action == ACAO_PARAR
}

class ReceptorTimer : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (TimerSistema.ehParar(i)) { TimerSistema.silenciar(c); return }
        TimerSistema.cancelar(c)
        if (c.podeNotificar()) c.getSystemService(NotificationManager::class.java).notify(IdsNotificacao.TIMER, TimerSistema.notificacao(c))
        val fim = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { Ajustes.definirTexto(c, TimerSistema.CHAVE_FIM, "") } finally { fim.finish() }
        }
    }
}
