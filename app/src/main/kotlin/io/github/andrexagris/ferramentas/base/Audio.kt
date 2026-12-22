package io.github.andrexagris.ferramentas.base

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.currentCoroutineContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

const val TAXA_AUDIO = 44100

/** true enquanto o microfone não abre (em uso por outro app ou numa ligação). As telas de som mostram o aviso. */
val microfoneOcupado = MutableStateFlow(false)

@SuppressLint("MissingPermission")
private fun abrirGravador(fonte: Int, taxa: Int, bytes: Int): AudioRecord? =
    runCatching { AudioRecord(fonte, taxa, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT, bytes) }.getOrNull()
        ?.let { if (it.state == AudioRecord.STATE_INITIALIZED) it else { it.release(); null } }

/**
 * Blocos de áudio do microfone, em amostras de −1 a 1. Usa a fonte UNPROCESSED quando o aparelho tem
 * (sem controle automático de ganho, o melhor para medir), senão VOICE_RECOGNITION.
 * Se o microfone não abre ou cai no meio (outro app gravando, ligação), marca [microfoneOcupado] e tenta de novo
 * a cada segundo, sem emitir nada.
 * Exige RECORD_AUDIO (a ferramenta passa pela PortaPermissoes antes).
 */
fun fluxoMicrofone(tamanhoBloco: Int = 4096, taxa: Int = TAXA_AUDIO): Flow<FloatArray> = flow {
    val minimo = AudioRecord.getMinBufferSize(taxa, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT)
    val bytes = maxOf(minimo, tamanhoBloco * 4 * 2)
    while (currentCoroutineContext().isActive) {
        val gravador = abrirGravador(MediaRecorder.AudioSource.UNPROCESSED, taxa, bytes)
            ?: abrirGravador(MediaRecorder.AudioSource.VOICE_RECOGNITION, taxa, bytes)
        if (gravador == null) { microfoneOcupado.value = true; delay(1000); continue }
        try {
            runCatching { gravador.startRecording() }
            var falhou = gravador.recordingState != AudioRecord.RECORDSTATE_RECORDING
            if (!falhou) microfoneOcupado.value = false
            while (!falhou && currentCoroutineContext().isActive) {
                val bloco = FloatArray(tamanhoBloco)
                var lidos = 0
                while (lidos < tamanhoBloco) {
                    val n = gravador.read(bloco, lidos, tamanhoBloco - lidos, AudioRecord.READ_BLOCKING)
                    if (n < 0) { falhou = true; break }
                    lidos += n
                }
                if (!falhou) emit(bloco)
            }
            if (falhou) microfoneOcupado.value = true
        } finally {
            runCatching { gravador.stop() }
            gravador.release()
        }
        if (microfoneOcupado.value) delay(1000)
    }
}.onCompletion { microfoneOcupado.value = false }.flowOn(Dispatchers.IO)

fun rms(x: FloatArray): Double {
    var s = 0.0
    for (v in x) s += v * v
    return sqrt(s / x.size)
}

/** dB em relação ao fundo de escala (0 dBFS = máximo do microfone). */
fun dbfs(rms: Double): Double = 20 * log10(rms.coerceAtLeast(1e-9))

/** FFT radix-2 no lugar (re e im com tamanho potência de 2). */
fun fft(re: DoubleArray, im: DoubleArray) {
    val n = re.size
    var j = 0
    for (i in 1 until n) {
        var bit = n shr 1
        while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
        j = j xor bit
        if (i < j) {
            var t = re[i]; re[i] = re[j]; re[j] = t
            t = im[i]; im[i] = im[j]; im[j] = t
        }
    }
    var len = 2
    while (len <= n) {
        val ang = -2 * PI / len
        val wr = cos(ang); val wi = sin(ang)
        var i = 0
        while (i < n) {
            var cr = 1.0; var ci = 0.0
            for (k in 0 until len / 2) {
                val ar = re[i + k + len / 2] * cr - im[i + k + len / 2] * ci
                val ai = re[i + k + len / 2] * ci + im[i + k + len / 2] * cr
                re[i + k + len / 2] = re[i + k] - ar; im[i + k + len / 2] = im[i + k] - ai
                re[i + k] += ar; im[i + k] += ai
                val ncr = cr * wr - ci * wi
                ci = cr * wi + ci * wr; cr = ncr
            }
            i += len
        }
        len = len shl 1
    }
}

/** Espectro de magnitude (metade útil) com janela de Hann. Tamanho da entrada: potência de 2. */
fun espectro(x: FloatArray): DoubleArray {
    val n = x.size
    val re = DoubleArray(n) { x[it] * (0.5 - 0.5 * cos(2 * PI * it / (n - 1))) }
    val im = DoubleArray(n)
    fft(re, im)
    return DoubleArray(n / 2) { sqrt(re[it] * re[it] + im[it] * im[it]) / (n / 4.0) }
}

/** Ganho da ponderação A (IEC 61672) em dB, numa frequência. */
fun ponderacaoA(f: Double): Double {
    if (f <= 0) return -200.0
    val f2 = f * f
    val ra = (12194.0.pow(2) * f2 * f2) / ((f2 + 20.6.pow(2)) * sqrt((f2 + 107.7.pow(2)) * (f2 + 737.9.pow(2))) * (f2 + 12194.0.pow(2)))
    return 20 * log10(ra) + 2.0
}

/** Nível em dBFS com ponderação A, a partir do espectro de um bloco. */
fun dbfsPonderadoA(espectro: DoubleArray, taxa: Int = TAXA_AUDIO): Double {
    val n = espectro.size * 2
    var energia = 0.0
    for (k in 1 until espectro.size) {
        val f = k.toDouble() * taxa / n
        val g = 10.0.pow(ponderacaoA(f) / 10)
        energia += espectro[k] * espectro[k] * g / 2
    }
    return 10 * log10(energia.coerceAtLeast(1e-18))
}

/** Frequência fundamental pelo algoritmo YIN (de Cheveigné e Kawahara). null quando não há nota clara. */
fun yin(x: FloatArray, taxa: Int = TAXA_AUDIO, limiar: Double = 0.12): Double? {
    val metade = x.size / 2
    val d = DoubleArray(metade)
    for (tau in 1 until metade) {
        var s = 0.0
        for (i in 0 until metade) { val dif = x[i] - x[i + tau]; s += dif * dif }
        d[tau] = s
    }
    val cmnd = DoubleArray(metade)
    cmnd[0] = 1.0
    var soma = 0.0
    for (tau in 1 until metade) {
        soma += d[tau]
        cmnd[tau] = if (soma == 0.0) 1.0 else d[tau] * tau / soma
    }
    val minTau = taxa / 2000
    var tau = minTau.coerceAtLeast(2)
    while (tau < metade) {
        if (cmnd[tau] < limiar) {
            while (tau + 1 < metade && cmnd[tau + 1] < cmnd[tau]) tau++
            val t0 = tau - 1; val t2 = (tau + 1).coerceAtMost(metade - 1)
            val s0 = cmnd[t0]; val s1 = cmnd[tau]; val s2 = cmnd[t2]
            val denom = 2 * (2 * s1 - s2 - s0)
            val melhor = if (denom != 0.0) tau + (s2 - s0) / denom else tau.toDouble()
            return taxa / melhor
        }
        tau++
    }
    return null
}

private val NOMES_NOTAS = listOf("Dó", "Dó♯", "Ré", "Ré♯", "Mi", "Fá", "Fá♯", "Sol", "Sol♯", "Lá", "Lá♯", "Si")

/** Nota mais próxima: nome, oitava, frequência ideal e desvio em cents (lá4 = referência). */
data class Nota(val nome: String, val oitava: Int, val alvo: Double, val cents: Double)

fun notaDe(freq: Double, la4: Double = 440.0): Nota {
    val semitons = 12 * log2(freq / la4)
    val n = semitons.roundToInt()
    val alvo = la4 * 2.0.pow(n / 12.0)
    val indice = ((n + 9) % 12 + 12) % 12
    val oitava = 4 + Math.floorDiv(n + 9, 12)
    return Nota(NOMES_NOTAS[indice], oitava, alvo, 1200 * log2(freq / alvo))
}

/**
 * Saída de áudio contínua: chama gerar(buffer, taxa) para preencher cada bloco de amostras estéreo
 * intercaladas (esquerda, direita). Pare com parar().
 */
class SaidaAudio(private val taxa: Int = TAXA_AUDIO, private val gerar: (FloatArray) -> Unit) {
    @Volatile private var rodando = false
    private var thread: Thread? = null

    fun iniciar() {
        if (rodando) return
        rodando = true
        thread = Thread {
            val tamanho = AudioTrack.getMinBufferSize(taxa, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_FLOAT).coerceAtLeast(4096)
            val faixa = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(taxa).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
                    .setBufferSizeInBytes(tamanho * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            }.getOrNull()
            if (faixa == null || faixa.state != AudioTrack.STATE_INITIALIZED) { rodando = false; faixa?.release(); return@Thread }
            val bloco = FloatArray(1024 * 2)
            try {
                faixa.play()
                while (rodando) {
                    gerar(bloco)
                    if (faixa.write(bloco, 0, bloco.size, AudioTrack.WRITE_BLOCKING) < 0) break
                }
            } finally {
                runCatching { faixa.stop() }
                faixa.release()
            }
        }.apply { priority = Thread.MAX_PRIORITY; start() }
    }

    fun parar() {
        rodando = false
        thread?.join(500)
        thread = null
    }

    val tocando: Boolean get() = rodando
}

/**
 * Bipes curtos para as ferramentas que avisam por som (detector de metal, ponto cego do Wi-Fi, achar
 * dispositivo, contador de repetições, leitor de códigos).
 *
 * A versão anterior criava um AudioTrack estático por bipe e o liberava logo depois do tempo do som. Em
 * aparelhos com latência de saída alta (os Galaxy passam de 100 ms), o som era cortado antes de sair, e criar
 * dezenas de faixas por minuto esgotava o limite do sistema: por isso o som falhava "às vezes".
 * Agora há uma única faixa em fluxo, aberta enquanto houver bipes: entre eles ela toca silêncio (não perde o
 * começo do próximo bipe) e fecha sozinha depois de 3 s sem som. Os bipes saem no volume de mídia.
 */
object Sons {
    private val taxa: Int by lazy { AudioTrack.getNativeOutputSampleRate(android.media.AudioManager.STREAM_MUSIC).takeIf { it > 0 } ?: 48000 }
    private val fila = java.util.concurrent.LinkedBlockingQueue<FloatArray>(2)
    private var thread: Thread? = null

    /** Toca um bipe. Se já houver dois esperando, este é descartado (o som não atrasa em relação ao que mede). */
    fun bipe(freq: Double = 1000.0, duracaoMs: Int = 70, volume: Float = 0.7f) {
        val n = taxa * duracaoMs.coerceAtLeast(40) / 1000
        val rampa = (taxa * 0.005).toInt().coerceAtLeast(1) // 5 ms de entrada e saída, sem estalo
        val dados = FloatArray(n) { i ->
            val env = minOf(1f, i / rampa.toFloat(), (n - i) / rampa.toFloat())
            (sin(2 * PI * freq * i / taxa) * volume * env).toFloat()
        }
        fila.offer(dados)
        garantirThread()
    }

    /**
     * Nota de referência parecida com uma corda dedilhada: fundamental e 5 harmônicos que caem aos poucos.
     * Os harmônicos fazem as notas graves (Mi1, Mi2) aparecerem no alto-falante pequeno do celular.
     */
    fun nota(freq: Double, duracaoMs: Int = 2000, volume: Float = 0.6f) {
        val n = taxa * duracaoMs / 1000
        val rampa = (taxa * 0.005).toInt().coerceAtLeast(1)
        val harmonicos = (1..6).filter { freq * it < taxa / 2.5 }
        val soma = harmonicos.sumOf { 1.0 / it }
        val dados = FloatArray(n) { i ->
            val t = i.toDouble() / taxa
            val env = minOf(1.0, i / rampa.toDouble(), (n - i) / rampa.toDouble()) * kotlin.math.exp(-1.6 * t)
            var v = 0.0
            for (k in harmonicos) v += sin(2 * PI * freq * k * t) * kotlin.math.exp(-0.8 * (k - 1) * t) / k
            (v / soma * volume * env).toFloat()
        }
        fila.clear()
        fila.offer(dados)
        garantirThread()
    }

    @Synchronized
    private fun garantirThread() {
        if (thread?.isAlive == true) return
        thread = Thread({ tocar() }, "Ferramentas-bipes").apply { priority = Thread.MAX_PRIORITY; start() }
    }

    private fun tocar() {
        val minimo = AudioTrack.getMinBufferSize(taxa, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT).coerceAtLeast(1024)
        val faixa = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(taxa).setEncoding(AudioFormat.ENCODING_PCM_FLOAT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(minimo * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                .build()
        }.getOrNull() ?: run { fila.clear(); return }
        try {
            val silencio = FloatArray(taxa / 100) // 10 ms
            faixa.play()
            // Um pouco de silêncio na abertura: alguns aparelhos engolem o começo do primeiro som.
            repeat(3) { faixa.write(silencio, 0, silencio.size, AudioTrack.WRITE_BLOCKING) }
            var ultimoSom = android.os.SystemClock.elapsedRealtime()
            while (android.os.SystemClock.elapsedRealtime() - ultimoSom < 3000) {
                val b = fila.poll()
                if (b != null) {
                    faixa.write(b, 0, b.size, AudioTrack.WRITE_BLOCKING)
                    ultimoSom = android.os.SystemClock.elapsedRealtime()
                } else faixa.write(silencio, 0, silencio.size, AudioTrack.WRITE_BLOCKING)
            }
        } catch (_: Exception) {
            fila.clear()
        } finally {
            runCatching { faixa.stop() }
            faixa.release()
        }
        // Chegou bipe enquanto fechava: abre de novo.
        if (fila.isNotEmpty()) { thread = null; garantirThread() }
    }

    /** O volume de mídia está no zero? Os bipes e os geradores de som saem por ele. */
    fun volumeZerado(c: android.content.Context): Boolean =
        c.getSystemService(android.media.AudioManager::class.java)?.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) == 0
}

/** Atalho antigo: toca um bipe pelo [Sons]. */
fun bipe(freq: Double = 1000.0, duracaoMs: Int = 70, volume: Float = 0.7f) = Sons.bipe(freq, duracaoMs, volume)

/** Pico (índice e magnitude) de um espectro entre duas frequências. */
fun picoEspectro(esp: DoubleArray, taxa: Int, fMin: Double, fMax: Double): Pair<Double, Double> {
    val n = esp.size * 2
    val i0 = (fMin * n / taxa).toInt().coerceAtLeast(1)
    val i1 = (fMax * n / taxa).toInt().coerceAtMost(esp.size - 1)
    var melhor = i0
    for (i in i0..i1) if (esp[i] > esp[melhor]) melhor = i
    return melhor.toDouble() * taxa / n to esp[melhor]
}

