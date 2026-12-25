package io.github.andrexagris.ferramentas.servicos

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import io.github.andrexagris.ferramentas.base.Canais
import io.github.andrexagris.ferramentas.base.idLembrete
import io.github.andrexagris.ferramentas.base.notificar
import io.github.andrexagris.ferramentas.dados.BancoDados
import io.github.andrexagris.ferramentas.dados.Tarefa
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Lembretes da Lista de tarefas pelo alarme do sistema: avisam na hora com o app fechado. O banco é a verdade; o alarme só acorda o app. */
object Lembretes {
    private fun pendente(c: Context, tarefa: Long, criar: Boolean): PendingIntent? = PendingIntent.getBroadcast(
        c, 0, Intent(c, ReceptorLembrete::class.java).setData(Uri.parse("tarefa:$tarefa")), // o data torna cada alarme único
        PendingIntent.FLAG_IMMUTABLE or if (criar) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE,
    )

    /** Marca, remarca ou desmarca o alarme conforme a tarefa. */
    @android.annotation.SuppressLint("MissingPermission")
    fun agendar(c: Context, t: Tarefa) {
        val quando = t.lembrete
        if (quando == null || t.feita || t.avisada) { cancelar(c, t.id); return }
        val am = c.getSystemService(AlarmManager::class.java)
        val pi = pendente(c, t.id, true) ?: return
        if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, quando, pi)
    }

    fun cancelar(c: Context, tarefa: Long) {
        pendente(c, tarefa, false)?.let { c.getSystemService(AlarmManager::class.java).cancel(it); it.cancel() }
        c.getSystemService(NotificationManager::class.java).cancel(idLembrete(tarefa))
    }

    /** Ao abrir o app, reiniciar o aparelho ou restaurar um backup. Os que venceram com o aparelho desligado avisam já. */
    suspend fun reagendarTodos(c: Context) {
        val agora = System.currentTimeMillis()
        BancoDados.de(c).tarefas().comLembrete().forEach { if ((it.lembrete ?: 0) <= agora) avisar(c, it.id) else agendar(c, it) }
    }

    /** Avisa se a tarefa ainda existe, não foi feita e o lembrete já venceu (pode ter sido adiado depois do alarme). */
    suspend fun avisar(c: Context, id: Long) {
        val dao = BancoDados.de(c).tarefas()
        val t = dao.uma(id) ?: return
        val quando = t.lembrete ?: return
        if (t.feita || t.avisada) return
        if (quando > System.currentTimeMillis() + 1000) { agendar(c, t); return }
        dao.marcarAvisada(id)
        c.notificar(idLembrete(id), t.texto, "Lembrete da lista ${dao.nomeDaLista(t.lista) ?: "de tarefas"}", Canais.LEMBRETES, "utilidades.tarefas")
    }
}

class ReceptorLembrete : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val fim = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val id = i.data?.takeIf { it.scheme == "tarefa" }?.schemeSpecificPart?.toLongOrNull()
                if (id != null) Lembretes.avisar(c, id) else Lembretes.reagendarTodos(c)
            } finally { fim.finish() }
        }
    }
}
