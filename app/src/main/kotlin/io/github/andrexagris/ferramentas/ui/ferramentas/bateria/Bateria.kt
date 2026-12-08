package io.github.andrexagris.ferramentas.ui.ferramentas.bateria

import android.app.usage.UsageStatsManager
import android.os.BatteryManager
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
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
import io.github.andrexagris.ferramentas.base.estadoBateriaAgora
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
import io.github.andrexagris.ferramentas.dados.Series
import io.github.andrexagris.ferramentas.dados.Tipos
import io.github.andrexagris.ferramentas.dados.rememberAjusteBool
import io.github.andrexagris.ferramentas.dados.rememberAjusteFloat
import io.github.andrexagris.ferramentas.servicos.ChavesPeriodicas
import io.github.andrexagris.ferramentas.servicos.ServicoMedicao
import io.github.andrexagris.ferramentas.servicos.TarefaMedicao
import io.github.andrexagris.ferramentas.servicos.TrabalhoPeriodico
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBarra
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotaoMedir
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtDeslizante
import io.github.andrexagris.ferramentas.ui.ferramentas.FtGraficoHistorico
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.ferramentas.ui.ferramentas.TelaDeFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.com
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdCartaoLeitura
import io.github.andrexagris.opendesign.OdChipEstado
import io.github.andrexagris.opendesign.OdEstadoRecurso
import io.github.andrexagris.opendesign.OdGrade
import io.github.andrexagris.ferramentas.ui.ferramentas.FtGraficoAoVivo
import io.github.andrexagris.ferramentas.ui.ferramentas.linha
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdLeitura
import io.github.andrexagris.opendesign.OdLinhaAcao
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaInterruptor
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTamanhoLeitura
import io.github.andrexagris.opendesign.OdTipoBotao
import io.github.andrexagris.opendesign.OdTipoChip
import io.github.andrexagris.opendesign.OdTipoEstado
import io.github.andrexagris.opendesign.odFormatar
import io.github.andrexagris.opendesign.odSerieResultante
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

fun telasBateria(): Map<String, TelaDeFerramenta> = mapOf(
    "bateria.painel" com { PainelBateria() },
    "bateria.corrente" com { CorrentePotencia() },
    "bateria.tempo-restante" com { TempoRestante() },
    "bateria.tecnologia" com { TecnologiaSaude() },
    "bateria.capacidade" com { CapacidadeEstimada() },
    "bateria.ciclos" com { Ciclos() },
    "bateria.saude-oficial" com { SaudeOficial() },
    "bateria.teste-saude".com(emptyList()) { TesteSaudeBateria() },
    "bateria.standby".com(emptyList()) { TesteStandby() },
    "bateria.carregador" com { TesteCarregador() },
    "bateria.historico" com { HistoricoBateria() },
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
                OdCartaoLeitura("Nível", odFormatar(b.nivel.toDouble(), 0), unidade = "%", largura = 4, icone = OdIcones.Bateria, detalhe = textoStatus(b.status),
                    chip = { OdChipEstado(OdTipoChip.Medindo, "Ao vivo") })
            }
            celula(compacta = 2) { OdCartaoLeitura("Temperatura", odFormatar(b.temperatura.toDouble(), 1), unidade = "°C", largura = 5) }
            celula(compacta = 2) { OdCartaoLeitura("Voltagem", odFormatar(b.voltagem.toDouble(), 3), unidade = "V", largura = 6) }
            celula(compacta = 2) { OdCartaoLeitura("Corrente", corrente?.let { odFormatar(it.toDouble(), 0, largura = 5) } ?: "—", unidade = "mA", largura = 5) }
            celula(compacta = 2) {
                OdCartaoLeitura("Potência", corrente?.let { odFormatar((it * b.voltagem / 1000).toDouble(), 2, largura = 6) } ?: "—", unidade = "W", largura = 6)
            }
        }
        FtInfos("Estado", listOf("Fonte" to textoFonte(b.fonte), "Alerta do sistema" to textoAlertaBateria(b.saude), "Tecnologia" to b.tecnologia))
        FtNota("Corrente positiva entrando na bateria, negativa saindo. O app corrige a unidade e o sinal que cada fabricante usa. O alerta do sistema só acusa falhas como superaquecimento, não o desgaste: veja \"Tecnologia e saúde básica\".")
    }
}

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
            OdLeitura(atual?.let { odFormatar(it.toDouble(), 0, largura = 6) } ?: "—", unidade = "mA", largura = 6, tamanho = OdTamanhoLeitura.Destaque)
            OdLeitura(atual?.let { odFormatar((it * v / 1000).toDouble(), 2, largura = 6) } ?: "—", unidade = "W", largura = 6)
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
private fun TempoRestante() {
    val c = LocalContext.current
    val e by rememberBateria()
    DisposableEffect(Unit) { MotorBateria.adquirir(c, "bateria.tempo"); onDispose { MotorBateria.liberar("bateria.tempo") } }
    MotorBateria.corrente.pontos.size // lê o estado: recalcula a cada leitura nova
    val b = e ?: return
    val bm = c.getSystemService(BatteryManager::class.java)
    val carga = c.cargaMah()
    val media = MotorBateria.media(120_000)
    val estimativa: Long? = when {
        b.carregando -> bm.computeChargeTimeRemaining().takeIf { it > 0 } ?: if (media != null && media > 0 && carga != null) {
            val total = carga / (b.nivel / 100f)
            ((total - carga) / media * 3_600_000).toLong()
        } else null
        media != null && media < 0 && carga != null -> (carga / -media * 3_600_000).toLong()
        else -> null
    }
    FtColuna {
        FtPainel(titulo = if (b.carregando) "Até encher" else "Até esvaziar") {
            OdLeitura(estimativa?.let { formatarDuracao(it) } ?: "Calculando…", tamanho = OdTamanhoLeitura.Destaque)
        }
        FtInfos(null, listOf("Nível" to "${num(b.nivel, 0)}%", "Corrente média (últimos 2 min)" to media?.let { "${num(it, 0)} mA" }, "Carga restante" to carga?.let { "${num(it, 0)} mAh" }))
        FtNota("A estimativa usa a corrente média dos últimos minutos e muda com o uso. Carregando, usa a previsão do próprio Android quando ele informa.")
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
                    OdLeitura(oficial.toString(), unidade = "% da capacidade original", tamanho = OdTamanhoLeitura.Destaque)
                    Text("Valor oficial, calculado pelo controlador da bateria.", style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
                }
                medida > 0 && m != null -> {
                    OdLeitura("≈ " + odFormatar((medida / m.mah * 100).toDouble().coerceAtMost(100.0), 0), unidade = "% (estimativa)", tamanho = OdTamanhoLeitura.Destaque)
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

/** Medição da capacidade numa carga: soma a corrente que entra (mAh) e divide pelos pontos de nível que subiram. */
private class MedicaoCarga(val nivel0: Float) {
    val inicio = SystemClock.elapsedRealtime()
    var mah by mutableFloatStateOf(0f)
}

@Composable
private fun CapacidadeEstimada() {
    val c = LocalContext.current
    val e by rememberBateria()
    val carga by produceState<Float?>(null) { while (true) { value = c.cargaMah(); delay(5000) } }
    var medida by rememberAjusteFloat(ChavesCapacidade.MEDIDA_MAH, 0f)
    var quando by rememberAjusteTexto(ChavesCapacidade.MEDIDA_QUANDO, "")
    var medicao by remember { mutableStateOf<MedicaoCarga?>(null) }
    val toasts = LocalToasts.current
    val b = e ?: return
    val m = modeloBateria()
    val med = medicao
    if (med != null) {
        io.github.andrexagris.ferramentas.base.ManterTelaLigada()
        LaunchedEffect(med) {
            var anterior = SystemClock.elapsedRealtime()
            while (true) {
                delay(1000)
                val agora = SystemClock.elapsedRealtime()
                c.correnteMa()?.takeIf { it > 0 }?.let { med.mah += it * (agora - anterior) / 3_600_000f }
                anterior = agora
            }
        }
        LaunchedEffect(b.carregando) { if (!b.carregando) { medicao = null; toasts.mostrar("Medição interrompida: o carregador foi desligado.") } }
    }
    val subiu = med?.let { b.nivel - it.nivel0 } ?: 0f
    val estimativa = if (med != null && subiu >= 10f) med.mah / subiu * 100f else null
    FtColuna {
        FtPainel(titulo = "Capacidade medida numa carga") {
            when {
                med != null -> {
                    OdLeitura(estimativa?.let { odFormatar(it.toDouble(), 0) } ?: "Medindo…", unidade = if (estimativa != null) "mAh (estimativa)" else null, tamanho = OdTamanhoLeitura.Destaque)
                    Text("Subiu ${num(subiu, 0)} pontos de nível e entraram ${num(med.mah, 0)} mAh em ${formatarDuracao(SystemClock.elapsedRealtime() - med.inicio)}." +
                        if (estimativa == null) " O resultado aparece depois de 10 pontos; quanto mais a carga subir, mais preciso." else "",
                        style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2)
                }
                medida > 0 -> {
                    OdLeitura(odFormatar(medida.toDouble(), 0), unidade = "mAh (estimativa)", tamanho = OdTamanhoLeitura.Destaque)
                    if (m != null) OdLeitura("≈ " + odFormatar((medida / m.mah * 100).toDouble().coerceAtMost(100.0), 0), unidade = "% da capacidade de fábrica")
                    quando.toLongOrNull()?.let { Text("Medida em ${formatarDataHora(it)}.", style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2) }
                }
                else -> Text("Ainda não medida.", style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto)
            }
        }
        when {
            med != null -> FtBotoes {
                OdBotao("Salvar resultado", {
                    estimativa?.let { medida = it; quando = System.currentTimeMillis().toString(); medicao = null; toasts.mostrar("Capacidade salva.") }
                }, Modifier.weight(1f), tipo = OdTipoBotao.Primario, habilitado = estimativa != null)
                OdBotao("Cancelar", { medicao = null }, Modifier.weight(1f))
            }
            !b.carregando -> OdEstadoRecurso(OdTipoEstado.Indisponivel, "Conecte o carregador", "Para medir, carregue com a bateria abaixo de 50% e deixe esta tela aberta até passar de 80%.")
            !c.temCorrente() -> OdEstadoRecurso(OdTipoEstado.Indisponivel, "Corrente indisponível", "Este aparelho não informa a corrente da bateria, então não dá para medir a capacidade.")
            else -> OdBotao("Medir nesta carga", { medicao = MedicaoCarga(b.nivel) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = OdIcones.Iniciar)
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
        if (b.ciclos != null) FtPainel(titulo = "Ciclos de carga") { OdLeitura(b.ciclos.toString(), unidade = "ciclos", tamanho = OdTamanhoLeitura.Destaque) }
        else OdEstadoRecurso(OdTipoEstado.Indisponivel, "O fabricante não informa", "O Android 14 tem o campo de ciclos, mas este aparelho deixa vazio.")
        FtNota("Um ciclo equivale a usar 100% da bateria, somando cargas parciais. Baterias de lítio costumam manter 80% da capacidade até 500 a 800 ciclos.")
    }
}

@Composable
private fun SaudeOficial() {
    val c = LocalContext.current
    val soh = remember { c.saudeOficial() }
    FtColuna {
        if (soh != null) FtPainel(titulo = "Saúde oficial") { OdLeitura(soh.toString(), unidade = "%", tamanho = OdTamanhoLeitura.Destaque) }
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
    val linha = t?.let { listOf(FtLinha("Corrente", OdTema.cores.graficoResultante, it.leituras, true)) }
    FtColuna {
        when {
            t?.resultado != null -> {
                val r = t.resultado
                FtPainel(titulo = "Resultado") {
                    OdLeitura(num(r.porcentoHora, 2), unidade = "% por hora", tamanho = OdTamanhoLeitura.Destaque)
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
                OdEstadoRecurso(OdTipoEstado.Medindo, "Medindo", "Apague a tela e deixe o celular parado. ${t.amostras} leituras até agora, uma a cada ${t.intervaloMs / 1000} s.", acao = "Parar", aoAgir = { ServicoMedicao.parar(c) })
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
                OdBotao("Iniciar teste", {
                    comNotificacao { ServicoMedicao.iniciar(c, ServicoMedicao.ACAO_STANDBY, minutos * 60_000L, intervalo.toLong() * 1000) }
                }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = OdIcones.Iniciar)
                FtNota("Desconecte o carregador, inicie e apague a tela. O teste mede quanto o aparelho consome parado, não a saúde da bateria.")
                FtNota("Para ler no intervalo escolhido com a tela apagada, o app mantém o processador acordado durante o teste (a tela continua apagada). Isso soma um pouco ao consumo medido. O resultado em %/hora e mAh vem do início e do fim do teste e não depende do intervalo.")
            }
        }
        if (historico.isNotEmpty()) OdGrupoConfig("Testes anteriores") {
            historico.take(10).forEach { i ->
                val f = i.campos()
                val dur = f["duracao"]?.toLongOrNull() ?: 1
                val pct = ((f["nivelInicio"]?.toFloatOrNull() ?: 0f) - (f["nivelFim"]?.toFloatOrNull() ?: 0f)) / (dur / 3_600_000f)
                OdLinhaConfig(i.nome, descricao = "${formatarDataHora(i.criado)} · ${num(pct, 2)} %/hora")
            }
        }
    }
}

@Composable
private fun TesteCarregador() {
    val c = LocalContext.current
    val e by rememberBateria()
    val janela = remember { Serie(30) }
    val escopo = rememberCoroutineScope()
    val toasts = LocalToasts.current
    var nome by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { while (true) { c.correnteMa()?.let { janela.add(it) }; delay(1000) } }
    val historico by produceState(emptyList<ItemSalvo>()) { BancoDados.de(c).itens().observar(Tipos.CARREGADOR).collect { value = it } }
    val b = e ?: return
    val media = janela.pontos.takeIf { it.isNotEmpty() }?.average()?.toFloat()
    FtColuna {
        if (!b.conectado) OdEstadoRecurso(OdTipoEstado.Indisponivel, "Conecte o carregador", "Ligue o carregador e o cabo que quer testar. A medição começa sozinha.")
        else {
            FtPainel(titulo = "Média dos últimos 30 s") {
                OdLeitura(media?.let { odFormatar(it.toDouble(), 0) } ?: "—", unidade = "mA", tamanho = OdTamanhoLeitura.Destaque)
                OdLeitura(media?.let { odFormatar((it * b.voltagem / 1000).toDouble(), 2) } ?: "—", unidade = "W")
            }
            FtInfos(null, listOf("Fonte" to textoFonte(b.fonte), "Nível" to "${num(b.nivel, 0)}%", "Temperatura" to "${num(b.temperatura, 1)} °C"))
            FtCampo(nome, { nome = it }, "Nome do carregador ou cabo")
            OdBotao("Salvar resultado", {
                escopo.launch {
                    BancoDados.de(c).itens().salvar(ItemSalvo.de(Tipos.CARREGADOR, nome.ifBlank { "Carregador" }, mapOf("ma" to media, "w" to media?.let { it * b.voltagem / 1000 }, "nivel" to b.nivel, "fonte" to textoFonte(b.fonte))))
                    toasts.mostrar("Resultado salvo.")
                }
            }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, habilitado = media != null)
        }
        FtNota("Compare carregadores e cabos na mesma faixa de nível (ex.: entre 20% e 50%) e com a tela apagada: perto de 100% todo carregador fica lento.")
        if (historico.isNotEmpty()) {
            val max = historico.maxOf { it.campos()["ma"]?.toFloatOrNull() ?: 0f }.coerceAtLeast(1f)
            FtPainel(titulo = "Comparação") {
                historico.forEach { i ->
                    val f = i.campos()
                    val ma = f["ma"]?.toFloatOrNull() ?: 0f
                    FtBarra(i.nome, ma, max, "${num(ma, 0)} mA · ${num(f["w"]?.toFloatOrNull() ?: 0f, 1)} W (${f["nivel"]?.toFloatOrNull()?.toInt()}%)")
                }
            }
        }
    }
}

@Composable
private fun HistoricoBateria() {
    val c = LocalContext.current
    var ativo by rememberAjusteBool(ChavesPeriodicas.HISTORICO_BATERIA, false)
    var dias by rememberSaveable { mutableStateOf(1) }
    val agora = remember(dias) { System.currentTimeMillis() }
    val desde = agora - dias * 24L * 3600 * 1000
    val amostras by produceState(emptyList<io.github.andrexagris.ferramentas.dados.Amostra>(), dias) {
        BancoDados.de(c).amostras().observar(Series.BATERIA, desde).collect { value = it }
    }
    val ultima by produceState<Long?>(null) {
        BancoDados.de(c).amostras().observar(Series.BATERIA, 0).collect { l -> value = l.lastOrNull()?.tempo }
    }
    val escopo = rememberCoroutineScope()
    val cor = OdTema.cores.graficoResultante
    // Com a tela aberta e o registro ligado, grava uma leitura se a última tiver mais de 15 minutos:
    // a tarefa do Android pode atrasar horas num aparelho que poupa bateria.
    LaunchedEffect(ativo) {
        if (!ativo) return@LaunchedEffect
        TrabalhoPeriodico.agendar(c)
        while (true) {
            val ult = BancoDados.de(c).amostras().listar(Series.BATERIA, System.currentTimeMillis() - 15 * 60_000L).lastOrNull()
            if (ult == null) TrabalhoPeriodico.registrarBateria(c)
            kotlinx.coroutines.delay(60_000)
        }
    }
    val retomar = io.github.andrexagris.ferramentas.base.rememberAoRetomar()
    val pm = c.getSystemService(android.os.PowerManager::class.java)
    val economizando = remember(retomar) { !pm.isIgnoringBatteryOptimizations(c.packageName) }
    val balde = remember(retomar) { c.getSystemService(android.app.usage.UsageStatsManager::class.java)?.appStandbyBucket }
    FtColuna {
        OdGrupoConfig(null) {
            OdLinhaInterruptor("Registrar histórico", ativo, { ativo = it; TrabalhoPeriodico.agendar(c) }, "Uma leitura a cada 15 minutos, mesmo com o app fechado")
        }
        if (ativo) FtInfos(null, listOf(
            "Última leitura" to (ultima?.let { io.github.andrexagris.ferramentas.base.formatarHora(it) + " (" + formatarDuracao(System.currentTimeMillis() - it) + " atrás)" } ?: "ainda nenhuma"),
            "Economia de bateria" to if (economizando) "limitando o app" else "liberado",
        ))
        if (ativo && economizando) FtPainel(titulo = "O Android pode atrasar as leituras") {
            Text(
                "Com a economia de bateria ligada para o Ferramentas, a leitura a cada 15 minutos pode virar uma por hora ou menos, principalmente com o celular parado." +
                    (if (balde != null && balde >= android.app.usage.UsageStatsManager.STANDBY_BUCKET_RARE) " Hoje o Android trata o app como pouco usado, o que deixa as leituras ainda mais raras." else "") +
                    " Em aparelhos Samsung, confira também se o app não está em Bateria > Limites de uso em segundo plano > Apps em suspensão profunda.",
                style = OdTema.tipografia.uiPequeno, color = OdTema.cores.texto2,
            )
            OdBotao("Liberar da economia de bateria", {
                @android.annotation.SuppressLint("BatteryLife")
                val i = android.content.Intent(android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:${c.packageName}"))
                runCatching { c.startActivity(i) }.onFailure { runCatching { c.startActivity(android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } }
            }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario)
        }
        OdSegmentado(listOf(1 to "24 h", 7 to "7 dias", 30 to "30 dias"), dias, { dias = it })
        FtPainel { FtGraficoHistorico(listOf(FtLinha("Nível", cor, amostras.mapNotNull { a -> a.v1?.let { a.tempo to it.toFloat() } }, true)), "Nível da bateria (%)", minimo = 0f, maximo = 100f, inicio = desde, fim = agora) }
        FtPainel { FtGraficoHistorico(listOf(FtLinha("Temperatura", cor, amostras.mapNotNull { a -> a.v2?.let { a.tempo to it.toFloat() } }, true)), "Temperatura da bateria (°C)", inicio = desde, fim = agora) }
        FtPainel {
            FtGraficoHistorico(listOf(FtLinha("Corrente", cor, amostras.mapNotNull { a -> a.v3?.takeIf { !it.isNaN() }?.let { a.tempo to it.toFloat() } }, true)),
                "Corrente (mA): positiva carregando, negativa descarregando", inicio = desde, fim = agora)
        }
        FtNota("Cada ponto é uma leitura do registro, a cada 15 minutos ou mais (o Android pode atrasar para poupar bateria). Com esta tela aberta, o app também grava uma leitura se a última tiver mais de 15 minutos. Trechos sem leitura, como com o aparelho desligado, ficam em branco.")
        OdGrupoConfig(null) {
            OdLinhaAcao("Exportar CSV", { exportarCsv(c, "bateria", listOf("tempo_ms", "nivel", "temperatura_c", "corrente_ma", "voltagem_v"), amostras.map { listOf(it.tempo, it.v1, it.v2, it.v3, it.v4) }) })
            OdLinhaAcao("Apagar histórico", { escopo.launch { BancoDados.de(c).amostras().apagarSerie(Series.BATERIA) } }, OdIcones.Lixeira, perigo = true)
        }
        if (!ativo && amostras.isEmpty()) FtNota("Ligue o registro para começar. A primeira leitura é feita na hora.")
    }
}

@Composable
private fun ConsumoPorApp() {
    val c = LocalContext.current
    var dias by rememberSaveable { mutableStateOf(1) }
    val lista by produceState(emptyList<Pair<String, Long>>(), dias) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val usm = c.getSystemService(UsageStatsManager::class.java)
            val fim = System.currentTimeMillis()
            val ini = if (dias == 1) io.github.andrexagris.ferramentas.base.inicioDe(io.github.andrexagris.ferramentas.base.Periodo.Hoje) else fim - dias * 24L * 3600 * 1000
            usm.queryAndAggregateUsageStats(ini, fim).values.filter { it.totalTimeInForeground > 60_000 }
                .sortedByDescending { it.totalTimeInForeground }.map { c.packageManager.rotulo(it.packageName) to it.totalTimeInForeground }
        }
    }
    FtColuna {
        OdSegmentado(listOf(1 to "Hoje", 7 to "7 dias"), dias, { dias = it })
        val total = lista.sumOf { it.second }.coerceAtLeast(1)
        FtPainel(titulo = "Parcela estimada do consumo") {
            if (lista.isEmpty()) io.github.andrexagris.opendesign.OdEstadoRecurso(OdTipoEstado.Indisponivel, "Sem uso registrado", "Nenhum app ficou mais de 1 minuto na tela neste período.")
            lista.take(25).forEach { (nome, ms) -> FtBarra(nome, ms.toFloat(), lista.first().second.toFloat(), "${num(ms * 100.0 / total, 0)}% · ${formatarDuracao(ms)}") }
        }
        FtNota("O Android não informa o consumo de bateria por app para outros apps. A estimativa usa o tempo de cada app na tela, que é a maior parte do gasto.")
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
                        OdLeitura(odFormatar(r.saudePct.toDouble().coerceAtMost(100.0), 0), unidade = "% de saúde (± ${num(r.margemPct, 0)})", tamanho = OdTamanhoLeitura.Destaque)
                        Text(EstimativaSaude.veredito(r.saudePct), style = OdTema.tipografia.uiSubtitulo, color = OdTema.cores.texto)
                    } else OdLeitura(odFormatar(r.capacidadeMah.toDouble(), 0), unidade = "mAh (± ${num(r.margemPct, 0)}%)", tamanho = OdTamanhoLeitura.Destaque)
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
