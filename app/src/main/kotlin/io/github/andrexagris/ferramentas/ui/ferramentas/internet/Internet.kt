package io.github.andrexagris.ferramentas.ui.ferramentas.internet

import androidx.activity.compose.BackHandler
import androidx.compose.ui.graphics.ImageBitmap
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLeitura
import io.github.andrexagris.ferramentas.base.iconeDoApp
import io.github.andrexagris.ferramentas.base.RedeUso
import io.github.andrexagris.ferramentas.base.usoPorAppDetalhado
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import io.github.andrexagris.ferramentas.base.formatarBytes
import io.github.andrexagris.ferramentas.base.formatarHora
import io.github.andrexagris.ferramentas.base.formatarVelocidade
import io.github.andrexagris.ferramentas.base.nomeDoUid
import io.github.andrexagris.ferramentas.base.rememberComPermissao
import io.github.andrexagris.ferramentas.catalogo.Permissao
import io.github.andrexagris.ferramentas.dados.rememberAjusteBool
import io.github.andrexagris.ferramentas.servicos.ChavesPeriodicas
import io.github.andrexagris.ferramentas.servicos.ServicoVelocidade
import io.github.andrexagris.ferramentas.servicos.ServicoVpnDns
import io.github.andrexagris.ferramentas.servicos.TrabalhoPeriodico
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.TelaDeFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.com
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdIcones
import io.github.andrexagris.opendesign.OdLeitura
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaInterruptor
import io.github.andrexagris.opendesign.OdTamanhoLeitura
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun telasInternet(): Map<String, TelaDeFerramenta> = mapOf(
    "internet.uso-por-app" com { UsoPorApp() },
    "internet.velocidade-barra".com(emptyList()) { VelocidadeNaBarra() },
    "internet.conexoes" com { ConexoesPorApp() },
    "internet.app-novo".com(listOf(Permissao.UsoDoApp)) { AvisoAppNovo() },
) + telasWifi() + telasDiagnostico()

/** Ícones de apps já carregados. Uns 100 ícones de 64 px, menos de 2 MB. */
private val iconesDeApps = android.util.LruCache<String, ImageBitmap>(100)

/** Ícone de um app, carregado fora da thread da tela (uma lista de 50 travava a rolagem ao abrir). */
@Composable
fun IconeApp(pacote: String?) {
    val c = LocalContext.current
    val bmp by produceState(pacote?.let { iconesDeApps.get(it) }, pacote) {
        value = if (pacote == null) null else iconesDeApps.get(pacote) ?: withContext(Dispatchers.IO) {
            c.iconeDoApp(pacote)?.toBitmap(64, 64)?.asImageBitmap()?.also { iconesDeApps.put(pacote, it) }
        }
    }
    bmp?.let { Image(it, null, Modifier.size(24.dp)) }
}

@Composable
private fun VelocidadeNaBarra() {
    val c = LocalContext.current
    val ativo by ServicoVelocidade.ativo.collectAsState()
    val v by ServicoVelocidade.atual.collectAsState()
    val comNotificacao = rememberComPermissao(Permissao.Notificacoes)
    FtColuna {
        OdGrupoConfig(null) {
            OdLinhaInterruptor("Mostrar velocidade na barra", ativo, { liga ->
                if (liga) comNotificacao { ServicoVelocidade.iniciar(c) } else ServicoVelocidade.parar(c)
            }, "O ícone da notificação vira o número, atualizado a cada segundo. Com a tela apagada, para sozinho para poupar bateria.")
        }
        if (ativo) FtPainel(titulo = "Agora") {
            FtLeitura(formatarVelocidade(v.descida), unidade = "descida", tamanho = OdTamanhoLeitura.Destaque)
            FtLeitura(formatarVelocidade(v.subida), unidade = "subida")
        }
        FtNota("Também dá para ligar pelo bloco \"Velocidade\" no painel rápido (deslize a barra de status para baixo e edite os blocos). Sem permissão de notificação, o número não aparece.")
    }
}

@Composable
private fun ConexoesPorApp() {
    val c = LocalContext.current
    val ativo by ServicoVpnDns.ativo.collectAsState()
    val consultas by ServicoVpnDns.consultas.collectAsState()
    val comNotificacao = rememberComPermissao(Permissao.Notificacoes)
    var app by rememberSaveable { mutableStateOf<Int?>(null) }
    BackHandler(app != null) { app = null }
    val nomes = remember { HashMap<Int, Pair<String, String?>>() }
    fun nome(uid: Int) = nomes.getOrPut(uid) { c.nomeDoUid(uid) }
    FtColuna {
        OdGrupoConfig(null) {
            OdLinhaInterruptor("Ver conexões agora", ativo, { liga -> if (liga) comNotificacao { ServicoVpnDns.iniciar(c) } else ServicoVpnDns.parar(c) },
                "VPN local só para DNS; a internet continua normal")
        }
        if (app == null) {
            val porApp = consultas.groupBy { it.uid }.map { (uid, l) -> Triple(uid, l.size, l.first()) }.sortedByDescending { it.second }
            if (porApp.isNotEmpty()) OdGrupoConfig("Apps (toque para ver os endereços)") {
                porApp.forEach { (uid, n, ultima) ->
                    io.github.andrexagris.opendesign.OdLinhaValor(nome(uid).first, "$n", { app = uid }, descricao = "Último: ${ultima.dominio}")
                }
            }
        } else {
            val uid = app!!
            OdBotao("Voltar para todos os apps", { app = null }, Modifier.fillMaxWidth(), icone = OdIcones.Voltar)
            val doApp = consultas.filter { it.uid == uid }
            FtInfos(nome(uid).first, listOf("Consultas" to doApp.size.toString(), "Endereços diferentes" to doApp.map { it.dominio }.distinct().size.toString()))
            OdGrupoConfig("Endereços") {
                doApp.groupBy { it.dominio }.entries.sortedByDescending { it.value.size }.take(60).forEach { (d, l) ->
                    OdLinhaConfig(d, descricao = "${l.size}× · última às ${formatarHora(l.first().tempo)}")
                }
            }
        }
        FtNota("Mostra os endereços que cada app procura na internet, na hora. Não roda junto com outra VPN. Apps com DNS próprio ou o DNS privado estrito do Android não aparecem.")
    }
}

@Composable
private fun AvisoAppNovo() {
    val c = LocalContext.current
    var ativo by rememberAjusteBool(ChavesPeriodicas.APP_NOVO, false)
    val comNotificacao = rememberComPermissao(Permissao.Notificacoes)
    val lidos by produceState<List<Pair<String, Long>>?>(null) {
        value = withContext(Dispatchers.IO) {
            val agora = System.currentTimeMillis()
            c.usoPorAppDetalhado(agora - 7L * 24 * 3600 * 1000, agora).map { it.nome to it.de(RedeUso.Ambas).total }
                .filter { it.second > 0 }.sortedByDescending { it.second }
        }
    }
    FtColuna {
        OdGrupoConfig(null) {
            OdLinhaInterruptor("Avisar quando um app novo usar a rede", ativo, { v -> if (v) comNotificacao { ativo = true; TrabalhoPeriodico.agendar(c) } else ativo = false })
        }
        FtNota("Na primeira verificação o app aprende quem já usa a rede. Depois, avisa quando aparecer alguém novo, com até 15 minutos de atraso. Para ver na hora, use \"Conexões por app em tempo real\".")
        val recentes = lidos ?: run { FtNota("Lendo quem usou a rede…"); return@FtColuna }
        if (recentes.isNotEmpty()) OdGrupoConfig("Usaram a rede nos últimos 7 dias (${recentes.size})") {
            recentes.take(30).forEach { (nome, bytes) -> OdLinhaConfig(nome) { androidx.compose.material3.Text(formatarBytes(bytes), style = io.github.andrexagris.opendesign.OdTema.tipografia.ui) } }
        }
    }
}

