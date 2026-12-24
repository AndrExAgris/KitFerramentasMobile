package io.github.andrexagris.ferramentas.ui.ferramentas.saude

import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.andrexagris.ferramentas.dados.Ajustes
import io.github.andrexagris.ferramentas.logica.PassosDoDia
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLeitura
import android.hardware.Sensor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.base.rememberSensor
import io.github.andrexagris.ferramentas.dados.rememberAjusteFloat
import io.github.andrexagris.ferramentas.dados.rememberAjusteTexto
import io.github.andrexagris.ferramentas.dados.rememberTextoSalvo
import io.github.andrexagris.ferramentas.logica.Contas
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtComoCalcula
import io.github.andrexagris.ferramentas.ui.ferramentas.FtDeslizante
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.TelaDeFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.com
import io.github.andrexagris.ferramentas.ui.ferramentas.numero
import io.github.andrexagris.opendesign.OdEscalaLinear
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdFaixa
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdLinhaOpcao
import io.github.andrexagris.opendesign.OdTamanhoLeitura
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoFaixa
import java.time.LocalDate

fun telasSaude(): Map<String, TelaDeFerramenta> = mapOf(
    "saude.pedometro" com { Pedometro() },
    "saude.imc" com { Imc() },
    "saude.calorias" com { CaloriasExercicio() },
)

@Composable
private fun Pedometro() {
    val l by rememberSensor(Sensor.TYPE_STEP_COUNTER)
    val c = LocalContext.current
    var estado by remember { mutableStateOf<PassosDoDia?>(null) }
    var passo by rememberAjusteFloat("saude.pedometro.passo", 0.75f)
    val total = l?.get(0)
    LaunchedEffect(total) {
        total ?: return@LaunchedEffect
        // Lê o guardado antes de contar: usar o valor padrão enquanto o arquivo carrega zerava os passos do dia.
        val atual = estado ?: PassosDoDia.de(Ajustes.texto(c, "saude.pedometro.estado", ""))
            ?: PassosDoDia(Ajustes.texto(c, "saude.pedometro.dia", ""), Ajustes.float(c, "saude.pedometro.base", -1f))
        val novo = atual.com(total, LocalDate.now().toString())
        estado = novo
        Ajustes.definirTexto(c, "saude.pedometro.estado", novo.texto())
    }
    val hoje = estado?.takeIf { it.ultimo >= 0 }?.passos
    FtColuna {
        FtPainel(titulo = "Passos hoje") { FtLeitura(hoje?.let { num(it, 0) } ?: "—", tamanho = OdTamanhoLeitura.Destaque) }
        FtInfos(null, listOf(
            "Distância" to hoje?.let { "${num(it * passo / 1000, 2)} km" },
            "Calorias (estimativa)" to hoje?.let { "${num(it * 0.04, 0)} kcal" },
            "Desde que o aparelho ligou" to total?.let { num(it, 0) },
        ))
        FtDeslizante("Tamanho do passo", passo, { passo = it }, 0.4f..1.1f, "${num(passo * 100, 0)} cm")
        FtNota("A contagem começa quando você abre esta ferramenta pela primeira vez no dia. O sensor conta mesmo com o app fechado.")
    }
}

@Composable
private fun Imc() {
    var altura by rememberTextoSalvo("saude.imc.altura", "")
    var peso by rememberTextoSalvo("saude.imc.peso", "")
    // Aceita altura em metros (1,75) ou em centímetros (175).
    val a = altura.numero()?.let { if (it > 3) it / 100 else it }?.takeIf { it in 0.5..2.6 }
    val p = peso.numero()?.takeIf { it in 2.0..400.0 }
    val imc = if (a != null && p != null) Contas.imc(p, a) else null
    FtColuna {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
            FtCampo(altura, { altura = it }, "Altura", Modifier.weight(1f), numerico = true, sufixo = "m")
            FtCampo(peso, { peso = it }, "Peso", Modifier.weight(1f), numerico = true, sufixo = "kg")
        }
        if (imc == null) { FtNota("Digite a altura (ex.: 1,75) e o peso (ex.: 72)."); return@FtColuna }
        val faixa = Contas.faixaImc(imc)
        FtPainel(titulo = "Seu IMC") {
            FtLeitura(num(imc, 1), unidade = "kg/m²", tamanho = OdTamanhoLeitura.Destaque)
            Text(faixa.nome, style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto)
            OdEscalaLinear(imc.toFloat().coerceIn(15f, 40f), 15f, 40f, passoMenor = 1f, passoMaior = 5f, faixas = listOf(
                OdFaixa(15f, 18.5f, OdTipoFaixa.Atencao), OdFaixa(18.5f, 25f, OdTipoFaixa.Ok), OdFaixa(25f, 30f, OdTipoFaixa.Atencao), OdFaixa(30f, 40f, OdTipoFaixa.Perigo),
            ))
        }
        val normal = Contas.pesoNormal(a!!)
        FtInfos(null, listOf("Peso normal nessa altura" to "${num(normal.start, 1)} a ${num(normal.endInclusive, 1)} kg"))
        OdGrupoConfig("Faixas (OMS, adultos)") {
            var inicio = 0.0
            Contas.faixasImc.forEach { f ->
                val texto = if (f.ate == Double.MAX_VALUE) "40 ou mais" else if (inicio == 0.0) "Menos de ${num(f.ate, 1)}" else "${num(inicio, 1)} a ${num(f.ate - 0.1, 1)}"
                OdLinhaOpcao(f.nome, f == faixa, {}, descricao = texto)
                inicio = f.ate
            }
        }
        FtNota(
            "As faixas valem para adultos. O IMC não separa músculo de gordura: atletas podem dar sobrepeso sem ter. Para crianças, idosos e gestantes as faixas são outras.",
        )
    }
}

@Composable
private fun CaloriasExercicio() {
    var exercicioId by rememberAjusteTexto("saude.calorias.exercicio", "barra")
    var peso by rememberTextoSalvo("saude.calorias.peso", "")
    var medida by rememberTextoSalvo("saude.calorias.medida.$exercicioId", "")
    var reps by rememberSaveable { mutableStateOf("10") }
    var carga by rememberSaveable { mutableStateOf("") }
    var eficiencia by rememberAjusteFloat("saude.calorias.eficiencia", (Contas.EFICIENCIA * 100).toFloat())
    val e = Contas.exercicios.firstOrNull { it.id == exercicioId } ?: Contas.exercicios.first()
    val p = peso.numero()?.takeIf { it > 0 }
    // Medida em centímetros.
    val m = medida.numero()?.takeIf { it > 0 }?.div(100)
    val n = reps.numero()?.toInt()?.takeIf { it > 0 }
    FtColuna {
        OdGrupoConfig("Exercício") {
            Contas.exercicios.forEach { x -> OdLinhaOpcao(x.nome, x.id == e.id, { exercicioId = x.id }) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(OdEspacos.e2)) {
            FtCampo(peso, { peso = it }, "Seu peso", Modifier.weight(1f), numerico = true, sufixo = "kg")
            FtCampo(reps, { reps = it }, "Repetições", Modifier.weight(1f), numerico = true)
        }
        FtCampo(medida, { medida = it }, e.medida, numerico = true, sufixo = "cm")
        FtCampo(carga, { carga = it }, "Peso extra (colete, mochila), opcional", numerico = true, sufixo = "kg")
        FtDeslizante("Eficiência do corpo", eficiencia, { eficiencia = it.toInt().toFloat() }, 15f..30f, "${eficiencia.toInt()}%", passos = 14)
        if (p == null || m == null || n == null) { FtNota("Preencha o peso, a medida e as repetições."); return@FtColuna }
        val r = Contas.energia(e, p, m, n, carga.numero() ?: 0.0, eficiencia = eficiencia / 100.0)
        FtPainel(titulo = "Gasto estimado") {
            FtLeitura(num(r.gastoKcal, 1), unidade = "kcal", tamanho = OdTamanhoLeitura.Destaque)
            Text("Trabalho mecânico: ${num(r.trabalhoJ, 0)} J (${num(r.trabalhoJ / Contas.JOULES_POR_KCAL, 2)} kcal)", style = OdTema.tipografia.ui, color = OdTema.cores.texto2)
        }
        FtNota("É uma estimativa: conta só a energia de subir e descer o corpo. O coração, a respiração e o esforço para se equilibrar gastam mais, que não entra aqui.")
        FtComoCalcula("Como é a conta", """
            1. Massa que sobe: ${num(e.fracaoPeso * 100, 0)}% do seu peso no ${e.nome.lowercase()}, mais o peso extra. ${e.explicacao}

            2. Altura que o corpo sobe a cada repetição: ${num(e.fracaoMedida * 100, 0)}% da medida informada.

            3. Trabalho de uma subida: massa × gravidade (9,81 m/s²) × altura, em joules. A descida, freando o corpo, custa mais ou menos um terço da subida.

            4. Trabalho total = (subida + descida) × repetições.

            5. O músculo transforma só uns 20 a 25% da energia dos alimentos em movimento; o resto vira calor. Por isso o gasto do corpo = trabalho ÷ eficiência (padrão: 22%).

            6. 1 kcal = 4.184 J.

            Exemplo: 70 kg na barra com braço de 60 cm sobem 54 cm; uma subida = 70 × 9,81 × 0,54 ≈ 371 J. Com a descida, ≈ 494 J; 10 repetições ≈ 4.940 J de trabalho; ÷ 0,22 ≈ 22.500 J ≈ 5,4 kcal.
        """.trimIndent())
    }
}
