package io.github.andrexagris.ferramentas.servicos

import io.github.andrexagris.ferramentas.base.cargaParada
import android.content.Context
import android.os.SystemClock
import io.github.andrexagris.ferramentas.base.Lanterna
import io.github.andrexagris.ferramentas.base.correnteMa
import io.github.andrexagris.ferramentas.base.estadoBateriaAgora
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sqrt

/*
 * Teste guiado de saúde da bateria.
 *
 * Método: contagem de carga (coulomb counting), o mesmo usado na literatura e por apps abertos como o
 * BattWatch: soma-se a corrente que entra (na carga) ou sai (no uso) da bateria e divide-se pela variação do
 * nível. Capacidade = mAh somados ÷ pontos de nível × 100. Comparada com a capacidade de fábrica, dá a saúde.
 * O teste mede nas duas direções (carga e uso) e combina, pesando pela variação de nível de cada fase:
 * isso reduz o erro do nível, que só tem resolução de 1 ponto.
 * Extra: resistência interna por degrau de carga (lanterna e processador ligados por alguns segundos):
 * R = queda de tensão ÷ aumento de corrente. Sobe com o envelhecimento; serve para comparar testes no
 * mesmo aparelho, não tem valor de referência por modelo.
 */

enum class FaseSaude { Carga, Desconectar, Uso }

data class ResultadoSaude(
    val capacidadeMah: Float,
    val margemPct: Float,          // ± em pontos percentuais de saúde
    val saudePct: Float?,          // capacidade ÷ fábrica (null sem capacidade de fábrica)
    val capCarga: Float?,
    val capUso: Float?,
    val resistenciaMohm: Float?,
)

/** Cálculo puro da estimativa, para testar sem aparelho. */
object EstimativaSaude {
    /** Variação mínima de nível para uma fase entrar na conta. */
    const val MIN_DELTA = 8f

    fun calcular(mahCarga: Float, deltaCarga: Float, mahUso: Float, deltaUso: Float, fabricaMah: Int?, resistencia: Float? = null): ResultadoSaude? {
        val capCarga = if (deltaCarga >= MIN_DELTA && mahCarga > 0) mahCarga / deltaCarga * 100 else null
        val capUso = if (deltaUso >= MIN_DELTA && mahUso > 0) mahUso / deltaUso * 100 else null
        val pesos = listOfNotNull(capCarga?.let { it to deltaCarga }, capUso?.let { it to deltaUso })
        if (pesos.isEmpty()) return null
        val deltaTotal = pesos.sumOf { it.second.toDouble() }.toFloat()
        val cap = (pesos.sumOf { (c, d) -> (c * d).toDouble() } / deltaTotal).toFloat()
        // Erro: ±1 ponto de nível em cada ponta de cada fase (somados em quadratura) e uns 3% do sensor de corrente.
        val erroNivel = sqrt(pesos.size * 2.0).toFloat() / deltaTotal * 100
        val margemRel = sqrt(erroNivel * erroNivel + 3f * 3f)
        val saude = fabricaMah?.takeIf { it > 0 }?.let { cap / it * 100 }
        return ResultadoSaude(cap, if (saude != null) saude * margemRel / 100 else margemRel, saude, capCarga, capUso, resistencia)
    }

    fun veredito(saude: Float): String = when {
        saude >= 90 -> "Boa: perto da capacidade original"
        saude >= 80 -> "Desgaste normal para o uso"
        saude >= 70 -> "Desgastada: a autonomia já caiu bastante"
        else -> "Muito desgastada: vale pensar em trocar"
    }
}

/** Critérios de cada fase. */
private const val MIN_FASE_MS = 30 * 60_000L
private const val MAX_CARGA_MS = 90 * 60_000L
private const val MAX_USO_MS = 120 * 60_000L
private const val DELTA_CARGA = 20f
private const val DELTA_USO = 10f
private const val NIVEL_PARAR_CARGA = 95f
private const val PASSO_MS = 5_000L
private const val LEITURAS_CARGA_PARADA = 12 // 1 minuto

/**
 * Roda o teste no escopo do serviço. atualizar recebe o estado a cada leitura; aviso mostra uma notificação
 * (troca de fase, fim). Devolve quando termina ou é cancelado.
 */
fun CoroutineScope.rodarTesteSaude(
    c: Context,
    fabricaMah: Int?,
    atualizar: (TarefaMedicao.SaudeBateria) -> Unit,
    aviso: (titulo: String, texto: String) -> Unit,
    fim: (ResultadoSaude?, String?) -> Unit,
) = launch {
    val inicio = System.currentTimeMillis()
    var estado = TarefaMedicao.SaudeBateria(inicio, FaseSaude.Carga, inicio, c.estadoBateriaAgora()?.nivel ?: 0f, fabricaMah = fabricaMah)
    atualizar(estado)
    var mah = 0f
    var nivel0 = estado.nivelInicioFase
    var t0 = SystemClock.elapsedRealtime()
    var anterior = t0
    val leituras = mutableListOf<Pair<Long, Float>>()

    fun ler(): Pair<Float?, Boolean> {
        val e = c.estadoBateriaAgora()
        return c.correnteMa(e) to (e?.conectado == true)
    }

    // Conectado sem carregar: bateria cheia ou "Proteger bateria" ligado (os Galaxy param em 80% ou 85%).
    var leiturasParada = 0

    // Fase 1: carga.
    while (isActive) {
        delay(PASSO_MS)
        val agora = SystemClock.elapsedRealtime()
        val (ma, conectado) = ler()
        val nivel = c.estadoBateriaAgora()?.nivel ?: nivel0
        if (ma != null) { if (ma > 0) mah += ma * (agora - anterior) / 3_600_000f; leituras += System.currentTimeMillis() to ma }
        anterior = agora
        val delta = nivel - nivel0
        estado = estado.copy(nivelAgora = nivel, mahFase = mah, leituras = leituras.takeLast(1500))
        atualizar(estado)
        val dur = agora - t0
        leiturasParada = if (c.estadoBateriaAgora()?.cargaParada == true) leiturasParada + 1 else 0
        val parou = leiturasParada >= LEITURAS_CARGA_PARADA
        val acabou = parou || (dur >= MIN_FASE_MS && delta >= DELTA_CARGA) || nivel >= NIVEL_PARAR_CARGA || dur >= MAX_CARGA_MS || !conectado
        if (acabou) {
            if (delta < EstimativaSaude.MIN_DELTA) {
                fim(null, when {
                    !conectado -> "O carregador foi desligado cedo demais (o nível subiu só ${delta.toInt()} pontos). Recomece com a bateria abaixo de 60%."
                    parou -> "A carga parou em ${nivel.toInt()}% e o nível subiu só ${delta.toInt()} pontos. Se a opção \"Proteger bateria\" estiver ligada nas configurações do celular, comece com a bateria abaixo de 50%."
                    nivel >= NIVEL_PARAR_CARGA -> "A bateria chegou a ${nivel.toInt()}% com o nível subindo só ${delta.toInt()} pontos. Recomece com a bateria abaixo de 60%."
                    else -> "Em ${dur / 60_000} minutos o nível subiu só ${delta.toInt()} pontos: o carregador está fraco ou o celular está gastando muito. Use um carregador melhor e deixe o celular parado."
                })
                return@launch
            }
            estado = estado.copy(fase = FaseSaude.Desconectar, mahCarga = mah, deltaCarga = delta, inicioFase = System.currentTimeMillis())
            atualizar(estado)
            if (conectado) aviso("Fase de carga concluída", "Desconecte o carregador e use o celular normalmente por meia hora.")
            break
        }
    }

    // Espera desconectar.
    while (isActive && ler().second) { delay(2000) }

    // Degrau de carga para a resistência interna (lanterna + processador por 6 s).
    val resistencia = withContext(Dispatchers.Default) { medirResistencia(c) }

    // Fase 2: uso normal. Se o carregador voltar, a fase pausa e o trecho carregando não conta.
    mah = 0f
    var deltaAcumulado = 0f
    nivel0 = c.estadoBateriaAgora()?.nivel ?: 0f
    t0 = SystemClock.elapsedRealtime(); anterior = t0
    var tempoUso = 0L
    var pausado = false
    estado = estado.copy(fase = FaseSaude.Uso, inicioFase = System.currentTimeMillis(), nivelInicioFase = nivel0, nivelAgora = nivel0, mahFase = 0f, resistenciaMohm = resistencia)
    atualizar(estado)
    while (isActive) {
        delay(PASSO_MS)
        val agora = SystemClock.elapsedRealtime()
        val (ma, conectado) = ler()
        val nivel = c.estadoBateriaAgora()?.nivel ?: nivel0
        if (conectado) {
            if (!pausado) { deltaAcumulado += nivel0 - nivel; pausado = true }
        } else {
            if (pausado) { nivel0 = nivel; pausado = false }
            else {
                tempoUso += agora - anterior
                if (ma != null) { if (ma < 0) mah += -ma * (agora - anterior) / 3_600_000f; leituras += System.currentTimeMillis() to ma }
            }
        }
        anterior = agora
        val delta = deltaAcumulado + if (pausado) 0f else nivel0 - nivel
        estado = estado.copy(nivelAgora = nivel, mahFase = mah, deltaFase = delta, pausado = pausado, leituras = leituras.takeLast(1500))
        atualizar(estado)
        val acabou = (tempoUso >= MIN_FASE_MS && delta >= DELTA_USO) || tempoUso >= MAX_USO_MS || nivel <= 5f
        if (acabou) {
            val r = EstimativaSaude.calcular(estado.mahCarga, estado.deltaCarga, mah, delta, fabricaMah, resistencia)
            fim(r, if (r == null) "O nível variou pouco demais para estimar. Repita começando com a bateria abaixo de 60%." else null)
            return@launch
        }
    }
}

/**
 * Resistência interna por degrau de carga: média de tensão e corrente parado (3 s), depois com lanterna e
 * processador ocupados (6 s; usa os 3 últimos). R = ΔV ÷ ΔI. null se o degrau de corrente foi pequeno demais.
 */
private suspend fun medirResistencia(c: Context): Float? = runCatching {
    suspend fun media(ms: Long): Pair<Float, Float>? {
        val v = mutableListOf<Float>(); val i = mutableListOf<Float>()
        val fim = SystemClock.elapsedRealtime() + ms
        while (SystemClock.elapsedRealtime() < fim) {
            val e = c.estadoBateriaAgora() ?: return null
            c.correnteMa(e)?.let { i += -it } // positiva saindo
            v += e.voltagem
            delay(250)
        }
        return if (v.isEmpty() || i.isEmpty()) null else v.average().toFloat() to i.average().toFloat()
    }
    delay(2000)
    val (v0, i0) = media(3000) ?: return null
    val ocupado = java.util.concurrent.atomic.AtomicBoolean(true)
    val threads = List(Runtime.getRuntime().availableProcessors()) {
        Thread { var x = 0.0; while (ocupado.get()) x += sqrt(x + 1.0) }.apply { start() }
    }
    val lanterna = Lanterna.definir(c, true)
    try {
        delay(3000)
        val (v1, i1) = media(3000) ?: return null
        val di = i1 - i0
        if (di < 300f) return null
        abs(v0 - v1) / (di / 1000f) * 1000f // mΩ
    } finally {
        ocupado.set(false)
        if (lanterna) Lanterna.definir(c, false)
        threads.forEach { it.join(500) }
    }
}.getOrNull()
