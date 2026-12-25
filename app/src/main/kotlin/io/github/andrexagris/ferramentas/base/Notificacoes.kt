package io.github.andrexagris.ferramentas.base

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.Manifest
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import io.github.andrexagris.ferramentas.MainActivity
import io.github.andrexagris.ferramentas.R

object Canais {
    const val ALERTAS = "alertas"
    const val MEDICOES = "medicoes"
    const val VELOCIDADE = "velocidade"
    const val TIMER = "timer"
    const val LEMBRETES = "lembretes"

    fun criar(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannels(
            listOf(
                NotificationChannel(ALERTAS, "Alertas", NotificationManager.IMPORTANCE_HIGH).apply { description = "Hosts fora do ar, apps novos na rede e fim de testes" },
                NotificationChannel(MEDICOES, "Medições em andamento", NotificationManager.IMPORTANCE_LOW).apply { description = "Testes e registros longos" },
                NotificationChannel(TIMER, "Timer", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Alarme do fim do timer"
                    setSound(android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM),
                        android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).build())
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 500, 300, 500, 300, 500)
                },
                NotificationChannel(LEMBRETES, "Lembretes de tarefas", NotificationManager.IMPORTANCE_HIGH).apply { description = "Avisos na hora marcada na Lista de tarefas" },
                NotificationChannel(VELOCIDADE, "Velocidade na barra", NotificationManager.IMPORTANCE_LOW).apply { description = "Velocidade da internet ao vivo"; setShowBadge(false) },
            ),
        )
    }
}

fun Context.podeNotificar(): Boolean = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

/** Abre o app; com [ferramenta] (id do catálogo), direto nela. Cada ferramenta tem o seu código para um aviso não trocar o destino do outro. */
fun Context.intentAbrirApp(ferramenta: String? = null): PendingIntent =
    PendingIntent.getActivity(
        this, ferramenta?.hashCode() ?: 0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP).apply { ferramenta?.let { putExtra(MainActivity.EXTRA_FERRAMENTA, it) } },
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

/** Mostra um alerta. Sem permissão de notificação, não faz nada. */
fun Context.notificar(id: Int, titulo: String, texto: String, canal: String = Canais.ALERTAS, ferramenta: String? = null) {
    if (!podeNotificar()) return
    val n = NotificationCompat.Builder(this, canal)
        .setSmallIcon(R.drawable.ic_notificacao)
        .setContentTitle(titulo)
        .setContentText(texto)
        .setStyle(NotificationCompat.BigTextStyle().bigText(texto))
        .setContentIntent(intentAbrirApp(ferramenta))
        .setAutoCancel(true)
        .build()
    getSystemService(NotificationManager::class.java).notify(id, n)
}

/** Avisos de app novo, de host e de tarefa usam faixas próprias (base + até 999), longe das notificações dos serviços. */
object IdsNotificacao {
    const val APP_NOVO = 1000
    const val HOST = 2000
    const val LEMBRETE = 3000
    const val SERVICO_MEDICAO = 200
    const val SERVICO_VELOCIDADE = 201
    const val SERVICO_VPN = 202
    const val SERVICO_COLETA = 203
    const val FIM_STANDBY = 210
    const val AVISO_SAUDE = 211
    const val TIMER = 212
}

fun idLembrete(tarefa: Long): Int = IdsNotificacao.LEMBRETE + (tarefa % 1000).toInt()

/** Tipo "uso especial" do serviço em primeiro plano: existe a partir do Android 14; no 13 o serviço fica sem tipo. */
val TIPO_USO_ESPECIAL: Int get() = if (android.os.Build.VERSION.SDK_INT >= 34) android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
