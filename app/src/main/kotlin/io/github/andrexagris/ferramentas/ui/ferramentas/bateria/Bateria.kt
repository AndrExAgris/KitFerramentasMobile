package io.github.andrexagris.ferramentas.ui.ferramentas.bateria

import io.github.andrexagris.opendesign.OdBotaoIcone
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import io.github.andrexagris.ferramentas.ui.ferramentas.FtVerTambem
import io.github.andrexagris.ferramentas.servicos.ResultadoStandby
import io.github.andrexagris.ferramentas.base.rememberAoRetomar
import io.github.andrexagris.ferramentas.base.usoDosApps
import io.github.andrexagris.ferramentas.base.cargaParada
import io.github.andrexagris.ferramentas.base.textoTemperatura
import io.github.andrexagris.ferramentas.base.leitura
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import io.github.andrexagris.ferramentas.servicos.MotorBateria
import io.github.andrexagris.ferramentas.servicos.EstimativaSaude
import io.github.andrexagris.ferramentas.servicos.FaseSaude
import io.github.andrexagris.ferramentas.servicos.ChavesColeta
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColetaFechado
import androidx.compose.runtime.DisposableEffect
import io.github.andrexagris.ferramentas.base.Serie
import io.github.andrexagris.ferramentas.base.cargaMah
import io.github.andrexagris.ferramentas.base.correnteMa
import io.github.andrexagris.ferramentas.base.exportarCsv
import io.github.andrexagris.ferramentas.base.formatarDataHora
import io.github.andrexagris.ferramentas.base.formatarDuracao
import io.github.andrexagris.ferramentas.base.modeloBateria
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.base.rememberBateria
import io.github.andrexagris.ferramentas.base.rememberComPermissao
import io.github.andrexagris.ferramentas.base.rememberCorrente
import io.github.andrexagris.ferramentas.base.rotulo
import io.github.andrexagris.ferramentas.base.textoFonte
import io.github.andrexagris.ferramentas.base.textoAlertaBateria
import io.github.andrexagris.ferramentas.base.saudeOficial
import io.github.andrexagris.ferramentas.base.temCorrente
import io.github.andrexagris.ferramentas.base.ChavesCapacidade
import io.github.andrexagris.ferramentas.dados.rememberAjusteTexto
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLinha
import io.github.andrexagris.opendesign.OdTema
import androidx.compose.material3.Text
import android.os.SystemClock
import io.github.andrexagris.ferramentas.base.textoStatus
import io.github.andrexagris.ferramentas.catalogo.Permissao
import io.github.andrexagris.ferramentas.dados.BancoDados
import io.github.andrexagris.ferramentas.dados.ItemSalvo
import io.github.andrexagris.ferramentas.dados.Tipos
import io.github.andrexagris.ferramentas.dados.rememberAjusteFloat
import io.github.andrexagris.ferramentas.servicos.ServicoMedicao
import io.github.andrexagris.ferramentas.servicos.TarefaMedicao
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBarra
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtGraficoHistorico
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.ferramentas.ui.ferramentas.TelaDeFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.com
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdChipEstado
import io.github.andrexagris.opendesign.OdEstadoRecurso
import io.github.andrexagris.opendesign.OdGrade
import io.github.andrexagris.ferramentas.ui.ferramentas.FtGraficoAoVivo
import io.github.andrexagris.ferramentas.ui.ferramentas.linha
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCartaoLeitura
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLeitura
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTamanhoLeitura
import io.github.andrexagris.opendesign.OdTipoBotao
import io.github.andrexagris.opendesign.OdTipoChip
import io.github.andrexagris.opendesign.OdTipoEstado
import io.github.andrexagris.opendesign.odFormatar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

fun telasBateria(): Map<String, TelaDeFerramenta> = mapOf(
    "bateria.painel" com { PainelBateria() },
    "bateria.corrente" com { CorrentePotencia() },
    "bateria.tecnologia" com { TecnologiaSaude() },
    "bateria.capacidade" com { CapacidadeEstimada() },
    "bateria.ciclos" com { Ciclos() },
    "bateria.saude-oficial" com { SaudeOficial() },
    "bateria.teste-saude".com(emptyList()) { TesteSaudeBateria() },
    "bateria.standby".com(emptyList()) { TesteStandby() },
    "bateria.carregador" com { TesteCarregador() },
    "bateria.por-app" com { ConsumoPorApp() },
)

@Composable
private fun PainelBateria() {
    val e by rememberBateria()
    val corrente by rememberCorrente()
    val b = e ?: return
    FtColuna {
        OdGrade(comMargem = false) {
            celula(compacta = 4) {
                FtCartaoLeitura("Nível", leitura(b.nivel), unidade = "%", icone = OdIcones.Bateria, detalhe = textoStatus(b.status),
                    chip = { OdChipEstado(OdTipoChip.Medindo, "Ao vivo") })
            }
            celula(compacta = 2) { FtCartaoLeitura("Temperatura", leitura(b.temperatura, 1), unidade = "°C", detalhe = textoTemperatura(b.temperatura)) }
            celula(compacta = 2) { FtCartaoLeitura("Voltagem", leitura(b.voltagem, 3), unidade = "V", detalhe = if (b.conectado) "Carregador ligado" else "Na bateria") }
            celula(compacta = 2) { FtCartaoLeitura("Corrente", corrente?.let { leitura(it) } ?: "—", unidade = "mA", detalhe = corrente.sentido()) }
            celula(compacta = 2) {
                FtCartaoLeitura("Potência", corrente?.let { leitura(abs(it) * b.voltagem / 1000, 2) } ?: "—", unidade = "W", detalhe = corrente.sentido())
            }
        }
        FtInfos("Estado", listOf("Fonte" to textoFonte(b.fonte), "Alerta do sistema" to textoAlertaBateria(b.saude), "Tecnologia" to b.tecnologia))
        FtVerTambem("bateria.corrente", "bateria.teste-saude", "bateria.carregador", "bateria.standby")
        FtNota("Corrente positiva entra na bateria, negativa sai. O alerta do sistema só acusa falhas, como superaquecimento: ele não mostra o desgaste.")
    }
}

/** O que o sinal da corrente quer dizer, por escrito. */
private fun Float?.sentido() = when { this == null -> "Não informada"; this > 0 -> "Entrando"; this < 0 -> "Saindo"; else -> "Parada" }

@Composable
private fun CorrentePotencia() {
    val c = LocalContext.current
    val e by rememberBateria()
    // A série vem do MotorBateria: com "Ferramentas em segundo plano" ligado, o gráfico já abre preenchido.
    DisposableEffect(Unit) { MotorBateria.adquirir(c, "bateria.corrente"); onDispose { MotorBateria.liberar("bateria.corrente") } }
    val serie = MotorBateria.corrente
    val pontos = serie.instantaneo()
    val atual = pontos.lastOrNull()?.second
    val v = e?.voltagem ?: 0f
    FtColuna {
        FtPainel {
            FtLeitura(atual?.let { leitura(it) } ?: "—", unidade = "mA", tamanho = OdTamanhoLeitura.Destaque)
            FtLeitura(atual?.let { leitura(abs(it) * v / 1000, 2) } ?: "—", unidade = "W")
            Text(when { atual == null -> "Esperando a primeira leitura…"; atual > 0 -> "Carregando: a corrente está entrando na bateria."; atual < 0 -> "Descarregando: a corrente está saindo da bateria."; else -> "Sem corrente: a bateria está em repouso na tomada." }, style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
        }
        FtGraficoAoVivo(listOf(serie.linha("Corrente")), "Corrente (mA): positiva carregando, negativa descarregando", incluirZero = true)
        FtInfos("No período do gráfico", listOf(
            "Mínima" to pontos.minOfOrNull { it.second }?.let { "${num(it, 0)} mA" },
            "Máxima" to pontos.maxOfOrNull { it.second }?.let { "${num(it, 0)} mA" },
            "Média" to pontos.takeIf { it.isNotEmpty() }?.map { it.second }?.average()?.let { "${num(it, 0)} mA" },
        ))
        OdBotao("Exportar CSV", {
            val desloc = System.currentTimeMillis() - SystemClock.elapsedRealtime()
            exportarCsv(c, "corrente", listOf("tempo_ms", "corrente_ma"), pontos.map { listOf(it.first + desloc, it.second) })
        }, Modifier.fillMaxWidth())
        FtColetaFechado(ChavesColeta.FECHADO_BATERIA, "Segue lendo a corrente em segundo plano, com uma notificação, para o gráfico dos últimos 10 minutos estar pronto ao abrir.")
    }
}

@Composable
private fun TecnologiaSaude() {
    val c = LocalContext.current
    val e by rememberBateria()
    val b = e ?: return
    val m = modeloBateria()
    val oficial = remember { c.saudeOficial() }
    val medida by rememberAjusteFloat(ChavesCapacidade.MEDIDA_MAH, 0f)
    val quando by rememberAjusteTexto(ChavesCapacidade.MEDIDA_QUANDO, "")
    FtColuna {
        FtPainel(titulo = "Desgaste da bateria") {
            when {
                oficial != null -> {
                    FtLeitura(oficial.toString(), unidade = "% da capacidade original", tamanho = OdTamanhoLeitura.Destaque)
                    Text("Valor oficial, calculado pelo controlador da bateria.", style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
                }
                medida > 0 && m != null -> {
                    FtLeitura("≈ " + odFormatar((medida / m.mah * 100).toDouble().coerceAtMost(100.0), 0), unidade = "% (estimativa)", tamanho = OdTamanhoLeitura.Destaque)
                    Text("Estimativa pela carga medida${quando.toLongOrNull()?.let { " em ${formatarDataHora(it)}" } ?: ""}: ${num(medida, 0)} mAh de ${m.mah} mAh de fábrica. Pode errar alguns pontos para mais ou para menos.",
                        style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
                }
                else -> {
                    Text("Não disponível", style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto)
                    Text("Este aparelho não informa o desgaste da bateria para outros apps. Para ter uma estimativa, meça a capacidade durante uma carga em \"Capacidade estimada\".",
                        style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
                }
            }
        }
        FtInfos("Bateria", listOf(
            "Tecnologia informada" to (b.tecnologia ?: "Não informada"),
            "Tipo (tabela do app)" to (m?.tipo ?: "Modelo fora da tabela"),
            "Capacidade de fábrica" to (m?.let { "${it.mah} mAh" } ?: "Modelo fora da tabela"),
            "Alerta do sistema" to textoAlertaBateria(b.saude),
            "Temperatura" to "${num(b.temperatura, 1)} °C",
            "Voltagem" to "${num(b.voltagem, 3)} V",
        ))
        FtInfos("Aparelho", listOf("Modelo" to "${Build.MANUFACTURER} ${Build.MODEL}", "Identificado como" to m?.nome))
        FtNota("O campo que o Android chama de \"saúde\" é só um alerta de falha (superaquecimento, sobretensão, frio): uma bateria gasta continua aparecendo como \"boa\". Por isso o app mostra esse campo como \"alerta do sistema\". O analisador da Samsung lê dados internos que o Android não libera para outros apps; aqui o desgaste só aparece pela saúde oficial (Android 14 ou mais novo, liberada por ADB) ou como estimativa medida numa carga.")
    }
}

@Composable
private fun CapacidadeEstimada() {
    val c = LocalContext.current
    val e by rememberBateria()
    val carga by produceState<Float?>(null) { while (true) { value = c.cargaMah(); delay(5000) } }
    var medida by rememberAjusteFloat(ChavesCapacidade.MEDIDA_MAH, 0f)
    var quando by rememberAjusteTexto(ChavesCapacidade.MEDIDA_QUANDO, "")
    // Medição da capacidade numa carga: soma a corrente que entra (mAh) e divide pelos pontos de nível que subiram.
    // Guardada com rememberSaveable para não se perder ao girar a tela. inicio = 0: sem medição.
    var inicio by rememberSaveable { mutableLongStateOf(0L) }
    var nivel0 by rememberSaveable { mutableFloatStateOf(0f) }
    var mah by rememberSaveable { mutableFloatStateOf(0f) }
    val medindo = inicio > 0
    fun encerrar() { inicio = 0L; mah = 0f }
    fun salvar(v: Float) { medida = v; quando = System.currentTimeMillis().toString(); encerrar() }
    val toasts = LocalToasts.current
    val b = e ?: return
    val m = modeloBateria()
    if (medindo) {
        io.github.andrexagris.ferramentas.base.ManterTelaLigada()
        LaunchedEffect(inicio) {
            var anterior = SystemClock.elapsedRealtime()
            while (true) {
                delay(1000)
                val agora = SystemClock.elapsedRealtime()
                c.correnteMa()?.takeIf { it > 0 }?.let { mah += it * (agora - anterior) / 3_600_000f }
                anterior = agora
            }
        }
    }
    val subiu = if (medindo) b.nivel - nivel0 else 0f
    val estimativa = if (medindo && subiu >= 10f) mah / subiu * 100f else null
    // A carga acabou (carregador solto, bateria cheia ou "Proteger bateria"): aproveita o que já foi medido.
    LaunchedEffect(medindo, b.carregando) {
        if (!medindo || b.carregando) return@LaunchedEffect
        delay(5000) // um mau contato ou a troca de fase do carregador não encerra
        val motivo = if (b.conectado) "a carga parou em ${num(b.nivel, 0)}%" else "o carregador foi desligado"
        val valor = if (subiu >= 10f) mah / subiu * 100f else null
        if (valor != null) { salvar(valor); toasts.mostrar("Capacidade salva: $motivo.") }
        else { encerrar(); toasts.mostrar("Medição encerrada: $motivo antes de subir 10 pontos.", io.github.andrexagris.opendesign.OdTipoToast.Aviso) }
    }
    FtColuna {
        FtPainel(titulo = "Capacidade medida numa carga") {
            when {
                medindo -> {
                    FtLeitura(estimativa?.let { leitura(it) } ?: "Medindo…", unidade = if (estimativa != null) "mAh (estimativa)" else null, tamanho = OdTamanhoLeitura.Destaque)
                    Text("Subiu ${num(subiu, 0)} pontos de nível e entraram ${num(mah, 0)} mAh em ${formatarDuracao(SystemClock.elapsedRealtime() - inicio)}." +
                        if (estimativa == null) " O resultado aparece depois de 10 pontos; quanto mais a carga subir, mais preciso." else "",
                        style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
                }
                medida > 0 -> {
                    FtLeitura(leitura(medida), unidade = "mAh (estimativa)", tamanho = OdTamanhoLeitura.Destaque)
                    if (m != null) FtLeitura("≈ " + odFormatar((medida / m.mah * 100).toDouble().coerceAtMost(100.0), 0), unidade = "% da capacidade de fábrica")
                    quando.toLongOrNull()?.let { Text("Medida em ${formatarDataHora(it)}.", style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2) }
                }
                else -> Text("Ainda não medida.", style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto)
            }
        }
        when {
            medindo -> FtBotoes {
                OdBotao("Salvar resultado", {
                    estimativa?.let { salvar(it); toasts.mostrar("Capacidade salva.") }
                }, Modifier.weight(1f), tipo = OdTipoBotao.Primario, habilitado = estimativa != null)
                OdBotao("Cancelar", { encerrar() }, Modifier.weight(1f))
            }
            b.conectado && !b.carregando -> OdEstadoRecurso(OdTipoEstado.Indisponivel, "A carga está parada", "A bateria está em ${num(b.nivel, 0)}% e não está recebendo carga: está cheia ou a opção \"Proteger bateria\" do celular segurou o nível. Use o celular até ficar abaixo de 50% e conecte de novo.")
            !b.carregando -> OdEstadoRecurso(OdTipoEstado.Indisponivel, "Conecte o carregador", "Para medir, carregue com a bateria abaixo de 50% e deixe esta tela aberta até passar de 80%.")
            !c.temCorrente() -> OdEstadoRecurso(OdTipoEstado.Indisponivel, "Corrente indisponível", "Este aparelho não informa a corrente da bateria, então não dá para medir a capacidade.")
            else -> OdBotao("Medir nesta carga", { nivel0 = b.nivel; mah = 0f; inicio = SystemClock.elapsedRealtime() }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = OdIcones.Iniciar)
        }
        FtNota("A medição soma a corrente que entra na bateria e divide pela subida do nível. Com uma subida de 30 pontos ou mais (por exemplo, de 30% a 80%) o erro fica em poucos por cento. A tela fica ligada durante a medição.")
        FtInfos("Contador de carga do sistema", listOf(
            "Carga agora" to carga?.let { "${num(it, 0)} mAh" },
            "Nível" to "${num(b.nivel, 0)}%",
            "Total pelo contador" to carga?.let { "${num(it / (b.nivel / 100f), 0)} mAh" },
            "Capacidade de fábrica" to m?.let { "${it.mah} mAh" },
        ))
        if (carga != null) FtNota("O total pelo contador divide a carga informada pelo sistema pelo nível. Em muitos aparelhos (Samsung incluída) esse contador é calculado a partir da capacidade de fábrica, então não mostra o desgaste: use como referência, não como saúde.")
    }
}

@Composable
private fun Ciclos() {
    val e by rememberBateria()
    val b = e ?: return
    FtColuna {
        if (b.ciclos != null) FtPainel(titulo = "Ciclos de carga") { FtLeitura(b.ciclos.toString(), unidade = "ciclos", tamanho = OdTamanhoLeitura.Destaque) }
        else OdEstadoRecurso(OdTipoEstado.Indisponivel, "O fabricante não informa", "O Android 14 tem o campo de ciclos, mas este aparelho deixa vazio.")
        FtNota("Um ciclo equivale a usar 100% da bateria, somando cargas parciais. Baterias de lítio costumam manter 80% da capacidade até 500 a 800 ciclos.")
    }
}

@Composable
private fun SaudeOficial() {
    val c = LocalContext.current
    val soh = remember { c.saudeOficial() }
    FtColuna {
        if (soh != null) FtPainel(titulo = "Saúde oficial") { FtLeitura(soh.toString(), unidade = "%", tamanho = OdTamanhoLeitura.Destaque) }
        else OdEstadoRecurso(OdTipoEstado.Indisponivel, "Não disponível", "A permissão foi dada, mas este aparelho não preenche a saúde oficial da bateria. O app não mostra um valor que não venha do controlador.")
        FtNota("É a capacidade atual em relação à de fábrica, calculada pelo próprio controlador da bateria.")
    }
}

@Composable
private fun TesteStandby() {
    val c = LocalContext.current
    val tarefa by ServicoMedicao.estadoAtual.collectAsState()
    var minutos by rememberSaveable { mutableStateOf(10) }
    var intervalo by rememberAjusteFloat("bateria.standby.intervalo", 60f)
    val comNotificacao = rememberComPermissao(Permissao.Notificacoes)
    val historico by produceState(emptyList<ItemSalvo>()) { BancoDados.de(c).itens().observar(Tipos.STANDBY).collect { value = it } }
    val t = tarefa as? TarefaMedicao.Standby
    val bateria by rememberBateria()
    val conectado = bateria?.conectado == true
    val linha = t?.let { listOf(FtLinha("Corrente", OdTema.cores.graficoResultante, it.leituras, true)) }
    FtColuna {
        when {
            t?.resultado != null -> {
                val r = t.resultado
                FtPainel(titulo = "Resultado") {
                    FtLeitura(num(r.porcentoHora, 2), unidade = "% por hora", tamanho = OdTamanhoLeitura.Destaque)
                    Text(when (r.fonte) {
                        ResultadoStandby.Fonte.Contador -> "Pela carga gasta no contador da bateria."
                        ResultadoStandby.Fonte.Corrente -> "Pela corrente média: o contador da bateria não mudou no período."
                        ResultadoStandby.Fonte.Nivel -> "Pela queda do nível, que só anda de 1 em 1 ponto. Um teste mais longo dá um valor melhor."
                    }, style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
                }
                FtInfos(null, listOf(
                    "Duração" to formatarDuracao(r.duracaoMs),
                    "Consumo médio" to r.correnteMediaMa?.let { "${num(abs(it), 0)} mA" },
                    "Carga gasta" to r.mahGastos?.let { "${num(it, 0)} mAh" },
                    "Autonomia em standby" to r.autonomiaH?.let { "${num(it, 0)} h" },
                    "Leituras" to "${t.amostras}, uma a cada ${t.intervaloMs / 1000} s",
                ))
                FtPainel { FtGraficoHistorico(linha!!, "Corrente (mA, negativa saindo da bateria)", inicio = t.inicio, fim = t.inicio + r.duracaoMs) }
                OdBotao("Fazer outro teste", { ServicoMedicao.limpar() }, Modifier.fillMaxWidth())
            }
            t != null -> {
                OdEstadoRecurso(OdTipoEstado.Medindo, "Medindo", "Apague a tela e deixe o celular parado. ${t.amostras} leituras até agora, uma a cada ${t.intervaloMs / 1000} s.", acao = "Encerrar agora", aoAgir = { ServicoMedicao.parar(c) })
                FtInfos(null, listOf("Faltam" to formatarDuracao((t.inicio + t.duracaoMs - System.currentTimeMillis()).coerceAtLeast(0))))
                FtNota("Encerrar depois de 5 minutos mostra e salva o resultado até ali. Antes disso, o teste é descartado.")
                FtPainel { FtGraficoHistorico(linha!!, "Corrente (mA, negativa saindo da bateria)", inicio = t.inicio, fim = t.inicio + t.duracaoMs) }
            }
            else -> {
                OdGrupoConfig("Duração") {
                    Column(Modifier.fillMaxWidth()) {
                        OdSegmentado(listOf(10 to "10 min", 30 to "30 min", 60 to "1 h", 180 to "3 h"), minutos, { minutos = it })
                    }
                }
                OdGrupoConfig("Ler a corrente a cada") {
                    Column(Modifier.fillMaxWidth()) {
                        OdSegmentado(listOf(15f to "15 s", 30f to "30 s", 60f to "60 s"), intervalo, { intervalo = it })
                    }
                }
                if (conectado) OdEstadoRecurso(OdTipoEstado.Indisponivel, "Desconecte o carregador", "Com o carregador ligado não há consumo da bateria para medir.")
                OdBotao("Iniciar teste", {
                    comNotificacao { ServicoMedicao.iniciar(c, ServicoMedicao.ACAO_STANDBY, minutos * 60_000L, intervalo.toLong() * 1000) }
                }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = OdIcones.Iniciar, habilitado = !conectado)
                FtNota("Desconecte o carregador, inicie e apague a tela. O teste mede quanto o aparelho consome parado, não a saúde da bateria.")
                FtNota("Para ler no intervalo escolhido com a tela apagada, o app mantém o processador acordado durante o teste (a tela continua apagada). Isso soma um pouco ao consumo medido.")
            }
        }
        if (historico.isNotEmpty()) OdGrupoConfig("Testes anteriores") {
            historico.take(10).forEach { i ->
                val f = i.campos()
                val dur = f["duracao"]?.toLongOrNull() ?: 1
                val pct = f["pctHora"]?.toFloatOrNull() ?: ((f["nivelInicio"]?.toFloatOrNull() ?: 0f) - (f["nivelFim"]?.toFloatOrNull() ?: 0f)) / (dur / 3_600_000f)
                OdLinhaConfig(i.nome, descricao = "${formatarDataHora(i.criado)} · ${num(pct, 2)}% por hora")
            }
        }
    }
}

private const val ESPERA_CARREGADOR_MS = 5_000L
private const val MIN_LEITURAS_CARREGADOR = 10

@Composable
private fun TesteCarregador() {
    val c = LocalContext.current
    val e by rememberBateria()
    // Janela nova a cada vez que o carregador entra: leituras de antes (descarregando) puxavam a média para baixo.
    val janela = remember(e?.conectado) { Serie(30) }
    val escopo = rememberCoroutineScope()
    val toasts = LocalToasts.current
    var nome by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(janela) {
        delay(ESPERA_CARREGADOR_MS) // o carregador e o celular levam alguns segundos para combinar a potência
        while (true) { c.correnteMa()?.let { janela.add(it) }; delay(1000) }
    }
    val historico by produceState(emptyList<ItemSalvo>()) { BancoDados.de(c).itens().observar(Tipos.CARREGADOR).collect { value = it } }
    val b = e ?: return
    val leituras = janela.pontos
    val media = leituras.takeIf { it.isNotEmpty() }?.average()?.toFloat()
    val pronta = leituras.size >= MIN_LEITURAS_CARREGADOR
    FtColuna {
        if (!b.conectado) OdEstadoRecurso(OdTipoEstado.Indisponivel, "Conecte o carregador", "Ligue o carregador e o cabo que quer testar. A medição começa sozinha.")
        else {
            FtPainel(titulo = "Média dos últimos 30 s") {
                FtLeitura(media?.let { leitura(it) } ?: "—", unidade = "mA", tamanho = OdTamanhoLeitura.Destaque)
                FtLeitura(media?.let { leitura(it * b.voltagem / 1000, 2) } ?: "—", unidade = "W")
                Text(when {
                    leituras.isEmpty() -> "Esperando o carregador estabilizar…"
                    !pronta -> "Medindo: ${leituras.size} de $MIN_LEITURAS_CARREGADOR leituras para salvar."
                    media != null && media < 0 -> "O celular está gastando mais do que o carregador entrega."
                    b.cargaParada -> "A carga está parada em ${num(b.nivel, 0)}%: teste com a bateria mais baixa."
                    else -> "É o que chega à bateria. O carregador entrega um pouco mais, que o celular usa para funcionar."
                }, style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
            }
            FtInfos(null, listOf("Fonte" to textoFonte(b.fonte), "Nível" to "${num(b.nivel, 0)}%", "Temperatura" to "${num(b.temperatura, 1)} °C"))
            FtCampo(nome, { nome = it }, "Nome do carregador ou cabo")
            OdBotao("Salvar resultado", {
                escopo.launch {
                    BancoDados.de(c).itens().salvar(ItemSalvo.de(Tipos.CARREGADOR, nome.ifBlank { "Carregador" }, mapOf("ma" to media, "w" to media?.let { it * b.voltagem / 1000 }, "nivel" to b.nivel, "fonte" to textoFonte(b.fonte))))
                    toasts.mostrar("Resultado salvo.")
                }
            }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, habilitado = pronta)
        }
        FtNota("Compare carregadores e cabos na mesma faixa de nível (ex.: entre 20% e 50%) e com o mesmo brilho de tela: perto de 100% todo carregador fica lento.")
        if (historico.isNotEmpty()) {
            val max = historico.maxOf { it.campos()["ma"]?.toFloatOrNull() ?: 0f }.coerceAtLeast(1f)
            FtPainel(titulo = "Comparação") {
                historico.forEach { i ->
                    val f = i.campos()
                    val ma = f["ma"]?.toFloatOrNull() ?: 0f
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            FtBarra(i.nome, ma, max, "${num(f["w"]?.toFloatOrNull() ?: 0f, 1)} W")
                            Text(listOfNotNull("${num(ma, 0)} mA", f["nivel"]?.toFloatOrNull()?.let { "bateria em ${it.toInt()}%" }, f["fonte"], formatarDataHora(i.criado)).joinToString(" · "),
                                style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
                        }
                        OdBotaoIcone(OdIcones.Lixeira, "Apagar ${i.nome}", {
                            escopo.launch {
                                BancoDados.de(c).itens().apagar(i.id)
                                toasts.mostrar("${i.nome} apagado.", acao = "Desfazer", aoAgir = { escopo.launch { BancoDados.de(c).itens().salvar(i) } })
                            }
                        })
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsumoPorApp() {
    val c = LocalContext.current
    var dias by rememberSaveable { mutableStateOf(1) }
    val retomadas = rememberAoRetomar()
    val lidos by produceState<List<Pair<String, Long>>?>(null, dias, retomadas) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val fim = System.currentTimeMillis()
            val ini = if (dias == 1) io.github.andrexagris.ferramentas.base.inicioDeHoje() else fim - dias * 24L * 3600 * 1000
            c.usoDosApps(ini, fim).porApp.filterValues { it > 60_000 }.entries.sortedByDescending { it.value }.map { c.packageManager.rotulo(it.key) to it.value }
        }
    }
    FtColuna {
        OdSegmentado(listOf(1 to "Hoje", 7 to "7 dias"), dias, { dias = it })
        val lista = lidos ?: run { FtNota("Calculando…"); return@FtColuna }
        val total = lista.sumOf { it.second }.coerceAtLeast(1)
        FtPainel(titulo = "Parcela do tempo de tela") {
            if (lista.isEmpty()) io.github.andrexagris.opendesign.OdEstadoRecurso(OdTipoEstado.Indisponivel, "Sem uso registrado", "Nenhum app ficou mais de 1 minuto na tela neste período.")
            lista.take(25).forEach { (nome, ms) -> FtBarra(nome, ms.toFloat(), lista.first().second.toFloat(), "${num(ms * 100.0 / total, 0)}% · ${formatarDuracao(ms)}") }
        }
        FtNota("O Android não informa a bateria gasta por cada app a outros apps. O tempo na tela dá uma ideia, porque a tela costuma ser o maior gasto. O que o app gasta em segundo plano não aparece aqui: veja em Configurações > Bateria.")
    }
}

/**
 * Teste guiado de saúde: carga de pelo menos 30 min, depois uso normal de pelo menos 30 min, somando a
 * corrente nas duas fases (contagem de carga). O serviço continua com o app em segundo plano.
 */
@Composable
private fun TesteSaudeBateria() {
    val c = LocalContext.current
    val e by rememberBateria()
    val tarefa by ServicoMedicao.estadoAtual.collectAsState()
    val t = tarefa as? TarefaMedicao.SaudeBateria
    val m = modeloBateria()
    var fabricaTexto by rememberAjusteTexto("bateria.teste-saude.fabrica", "")
    val fabrica = m?.mah ?: fabricaTexto.toIntOrNull()
    val comNotificacao = rememberComPermissao(Permissao.Notificacoes)
    val historico by produceState(emptyList<ItemSalvo>()) { BancoDados.de(c).itens().observar(Tipos.SAUDE_BATERIA).collect { value = it } }
    val b = e ?: return
    val cor = OdTema.cores.graficoResultante
    FtColuna {
        when {
            t?.resultado != null -> {
                val r = t.resultado
                FtPainel(titulo = "Resultado") {
                    if (r.saudePct != null) {
                        FtLeitura(odFormatar(r.saudePct.toDouble().coerceAtMost(100.0), 0), unidade = "% de saúde (± ${num(r.margemPct, 0)})", tamanho = OdTamanhoLeitura.Destaque)
                        Text(EstimativaSaude.veredito(r.saudePct), style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto)
                    } else FtLeitura(odFormatar(r.capacidadeMah.toDouble(), 0), unidade = "mAh (± ${num(r.margemPct, 0)}%)", tamanho = OdTamanhoLeitura.Destaque)
                }
                FtInfos("Detalhes", listOf(
                    "Capacidade estimada" to "${num(r.capacidadeMah, 0)} mAh",
                    "Capacidade de fábrica" to t.fabricaMah?.let { "$it mAh" },
                    "Pela fase de carga" to r.capCarga?.let { "${num(it, 0)} mAh (nível subiu ${num(t.deltaCarga, 0)} pontos)" },
                    "Pela fase de uso" to r.capUso?.let { "${num(it, 0)} mAh (nível caiu ${num(t.deltaFase, 0)} pontos)" },
                    "Resistência interna" to r.resistenciaMohm?.let { "${num(it, 0)} mΩ (para comparar com testes futuros)" },
                ))
                FtNota("É uma estimativa: o nível da bateria só muda de 1 em 1 ponto e o sensor de corrente do celular tem erro de alguns por cento. Repetir o teste em outro dia e comparar dá mais confiança.")
                OdBotao("Fazer outro teste", { ServicoMedicao.limpar() }, Modifier.fillMaxWidth())
            }
            t?.erro != null -> {
                OdEstadoRecurso(OdTipoEstado.Indisponivel, "Teste interrompido", t.erro, acao = "Voltar ao início", aoAgir = { ServicoMedicao.limpar() })
            }
            t != null -> {
                val (titulo, texto) = when (t.fase) {
                    FaseSaude.Carga -> "1 de 2: carregando" to "Deixe o celular carregando, de preferência parado. Pode sair do app: o teste continua. Termina depois de 30 minutos com o nível 20 pontos acima, ou ao chegar em 95%."
                    FaseSaude.Desconectar -> "Desconecte o carregador" to "A fase de carga terminou. Tire da tomada e use o celular normalmente; a lanterna acende por alguns segundos para medir a resistência interna."
                    FaseSaude.Uso -> (if (t.pausado) "2 de 2: pausado" else "2 de 2: uso normal") to
                        (if (t.pausado) "O carregador voltou: a fase de uso fica pausada até desconectar." else "Use o celular como sempre (vídeo, navegação, jogos). Termina depois de 30 minutos de uso com o nível 10 pontos abaixo.")
                }
                OdEstadoRecurso(OdTipoEstado.Medindo, titulo, texto, acao = "Cancelar teste", aoAgir = { ServicoMedicao.parar(c) })
                val passou = System.currentTimeMillis() - t.inicioFase
                FtInfos(null, listOf(
                    "Nesta fase há" to formatarDuracao(passou),
                    "Nível" to "${num(t.nivelAgora, 0)}%" + when (t.fase) {
                        FaseSaude.Carga -> " (subiu ${num(t.nivelAgora - t.nivelInicioFase, 0)} pontos)"
                        FaseSaude.Uso -> " (caiu ${num(t.deltaFase, 0)} pontos)"
                        FaseSaude.Desconectar -> ""
                    },
                    "Carga medida nesta fase" to if (t.fase != FaseSaude.Desconectar) "${num(t.mahFase, 0)} mAh" else null,
                    "Fase de carga" to if (t.fase != FaseSaude.Carga) "${num(t.mahCarga, 0)} mAh em ${num(t.deltaCarga, 0)} pontos" else null,
                ))
                FtPainel { FtGraficoHistorico(listOf(FtLinha("Corrente", cor, t.leituras, true)), "Corrente (mA): positiva carregando, negativa em uso") }
            }
            else -> {
                FtNota("Nem todo celular informa a saúde da bateria aos apps (o S20 FE e o A24 não informam). Este teste estima pela contagem de carga: soma a corrente que entra e sai da bateria e divide pela variação do nível, como fazem os apps de bateria e os testes de laboratório.")
                OdGrupoConfig("Como funciona") {
                    OdLinhaConfig("1. Carga, 30 min ou mais", descricao = "Comece com a bateria abaixo de 60% e o carregador ligado. Deixe carregando, de preferência parado.")
                    OdLinhaConfig("2. Uso normal, 30 min ou mais", descricao = "Quando o app avisar, desconecte e use o celular como sempre.")
                    OdLinhaConfig("3. Resultado", descricao = "Capacidade estimada, saúde em % da capacidade de fábrica e a margem de erro.")
                }
                if (m == null) FtCampo(fabricaTexto, { fabricaTexto = it.filter(Char::isDigit) }, "Capacidade de fábrica (mAh)", numerico = true,
                    erro = if (fabricaTexto.isNotEmpty() && fabrica == null) "Digite só números." else null)
                else FtInfos(null, listOf("Capacidade de fábrica (${m.nome})" to "${m.mah} mAh"))
                when {
                    !b.conectado -> OdEstadoRecurso(OdTipoEstado.Indisponivel, "Conecte o carregador para começar", "O teste começa pela fase de carga.")
                    b.nivel >= 85f -> OdEstadoRecurso(OdTipoEstado.Indisponivel, "Bateria cheia demais para começar", "A bateria está em ${num(b.nivel, 0)}%. O teste precisa que o nível suba pelo menos 20 pontos: comece abaixo de 60% (abaixo de 85% no mínimo).")
                    b.nivel > 60f -> FtNota("A bateria está em ${num(b.nivel, 0)}%. Perto de 100% a carga fica lenta e o nível sobe pouco: o resultado fica melhor começando abaixo de 60%.")
                }
                OdBotao("Iniciar teste", {
                    comNotificacao { ServicoMedicao.iniciar(c, ServicoMedicao.ACAO_SAUDE, fabricaMah = fabrica) }
                }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = OdIcones.Iniciar, habilitado = b.conectado && b.nivel < 85f)
            }
        }
        if (historico.isNotEmpty()) OdGrupoConfig("Testes anteriores") {
            historico.take(10).forEach { i ->
                val f = i.campos()
                val saude = f["saude"]?.toFloatOrNull()
                OdLinhaConfig(saude?.let { "${num(it.coerceAtMost(100f), 0)}% de saúde" } ?: "${f["capacidade"]?.toFloatOrNull()?.let { num(it, 0) }} mAh",
                    descricao = listOfNotNull(formatarDataHora(i.criado), f["capacidade"]?.toFloatOrNull()?.let { "${num(it, 0)} mAh" },
                        f["resistencia"]?.toFloatOrNull()?.let { "${num(it, 0)} mΩ" }).joinToString(" · "))
            }
        }
    }
}
