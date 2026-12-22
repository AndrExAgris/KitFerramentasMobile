package io.github.andrexagris.ferramentas.catalogo

import android.content.Context
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Build
import android.content.Intent
import android.content.IntentFilter
import android.location.LocationManager
import android.os.BatteryManager
import io.github.andrexagris.ferramentas.base.correnteMa
import io.github.andrexagris.ferramentas.base.saudeOficial
import io.github.andrexagris.ferramentas.base.temPermissao
import io.github.andrexagris.ferramentas.base.temChip

/** Se a ferramenta roda neste aparelho. Indisponível traz o motivo, mostrado em vez de abrir e falhar. */
sealed interface Disponibilidade {
    data object Disponivel : Disponibilidade

    /**
     * Não funciona agora neste aparelho. abrivel: dá para resolver por fora do app (ex.: permissão dada por
     * ADB); nesse caso a ferramenta abre e explica como, em vez de mostrar só o motivo.
     */
    data class Indisponivel(val motivo: String, val abrivel: Boolean = false) : Disponibilidade
}

val Disponibilidade.disponivel: Boolean get() = this is Disponibilidade.Disponivel

/**
 * Confere se cada ferramenta funciona neste aparelho: recursos de hardware, sensores, versão do Android,
 * dados que o fabricante pode não preencher (corrente, ciclos, saúde da bateria), chip e permissões que só
 * se dão por ADB. Os requisitos fixos ficam em cache; os dinâmicos são conferidos a cada verificação.
 */
class VerificadorDisponibilidade(private val contexto: Context) {
    private val pm = contexto.packageManager
    private val sensores = contexto.getSystemService(SensorManager::class.java)
    private val cameras = contexto.getSystemService(CameraManager::class.java)

    private val cache = HashMap<Requisito, Boolean>()

    fun atende(r: Requisito): Boolean = if (r is Requisito.Dinamico) atendeDinamico(r) else cache.getOrPut(r) {
        when (r) {
            is Requisito.Recurso -> pm.hasSystemFeature(r.recurso)
            is Requisito.Sensor -> sensores?.getDefaultSensor(r.tipo) != null
            is Requisito.AndroidMinimo -> Build.VERSION.SDK_INT >= r.api
            Requisito.CameraProfundidade -> temCameraDeProfundidade()
            is Requisito.Dinamico -> true
        }
    }

    private fun atendeDinamico(r: Requisito.Dinamico): Boolean = runCatching {
        when (r) {
            Requisito.CorrenteBateria -> contexto.correnteMa() != null
            Requisito.CiclosBateria -> Build.VERSION.SDK_INT >= 34 &&
                (contexto.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1) ?: -1) >= 0
            Requisito.Chip -> contexto.temChip()
            Requisito.GnssDuplaFrequencia -> duplaFrequencia()
        }
    }.getOrDefault(true)


    /** Android 14+: a lista de sinais do GNSS diz se ele recebe L5/E5a (~1176 MHz). Antes disso, só abrindo. */
    private fun duplaFrequencia(): Boolean {
        if (Build.VERSION.SDK_INT < 34) return true
        val sinais = contexto.getSystemService(LocationManager::class.java)?.gnssCapabilities?.gnssSignalTypes.orEmpty()
        return sinais.isEmpty() || sinais.any { it.carrierFrequencyHz < 1.2e9 }
    }

    fun verificar(f: Ferramenta): Disponibilidade =
        decidir(f, ::atende, { contexto.temPermissao(Permissao.EstatisticasBateria) }, { contexto.saudeOficial() })

    fun verificarTodas(): Map<String, Disponibilidade> = Catalogo.ferramentas.associate { it.id to verificar(it) }

    private fun temCameraDeProfundidade(): Boolean = try {
        cameras?.cameraIdList.orEmpty().any { id ->
            cameras!!.getCameraCharacteristics(id).get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
                ?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_DEPTH_OUTPUT) == true
        }
    } catch (e: Exception) {
        false
    }

    companion object {
        /**
         * A decisão, sem Android: o primeiro requisito que falta dá o motivo. Saúde oficial: sem a permissão de ADB
         * a ferramenta abre e explica como dar; com ela, dá para saber se o fabricante preenche o valor.
         */
        fun decidir(f: Ferramenta, atende: (Requisito) -> Boolean, temPermissaoAdb: () -> Boolean, saudeOficial: () -> Int?): Disponibilidade {
            f.requisitos.firstOrNull { !atende(it) }?.let { return Disponibilidade.Indisponivel(it.falta) }
            if (Permissao.EstatisticasBateria in f.permissoes) {
                if (!temPermissaoAdb()) return Disponibilidade.Indisponivel("Precisa de uma permissão dada uma vez pelo computador (ADB).", abrivel = true)
                if (saudeOficial() == null) return Disponibilidade.Indisponivel("Este aparelho não informa a saúde oficial da bateria.")
            }
            return Disponibilidade.Disponivel
        }
    }
}
