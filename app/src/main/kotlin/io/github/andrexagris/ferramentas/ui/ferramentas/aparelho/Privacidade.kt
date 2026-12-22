package io.github.andrexagris.ferramentas.ui.ferramentas.aparelho

import androidx.core.net.toUri
import android.Manifest
import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import io.github.andrexagris.ferramentas.logica.Achado
import io.github.andrexagris.ferramentas.logica.CATEGORIAS_RASTREADOR
import io.github.andrexagris.ferramentas.logica.DetectorRastreadores
import io.github.andrexagris.ferramentas.logica.Rastreador
import io.github.andrexagris.ferramentas.logica.stringsDex
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdFolhaInferior
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdInterruptor
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaValor
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import io.github.andrexagris.opendesign.OdTipoToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipFile

/*
 * Auditor de privacidade (v0.10.0, pedido do André): permissões sensíveis pedidas e concedidas de cada app e
 * rastreadores achados dentro dos APKs, com a lista do εxodus Privacy (ETIP, AGPL-3.0) embutida em
 * assets/privacidade/rastreadores.json (gerada por ferramentas/rastreadores.py). "Atualizar lista" baixa a
 * mais nova só quando tocado. Só mostra: mudar uma permissão é nas configurações do app, pelo atalho.
 */

/** As permissões que o auditor acompanha. [destaque] = as mais sensíveis, no alto da visão por permissão. */
private enum class Sensivel(val nome: String, val verbo: String, val icone: ImageVector, val destaque: Boolean, val manifesto: List<String> = emptyList()) {
    Localizacao("Localização", "acessar sua localização", FtIcones.MapPin, true,
        listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_BACKGROUND_LOCATION)),
    Microfone("Microfone", "usar o microfone", FtIcones.Microphone, true, listOf(Manifest.permission.RECORD_AUDIO)),
    Camera("Câmera", "usar a câmera", FtIcones.Camera, true, listOf(Manifest.permission.CAMERA)),
    Acessibilidade("Serviço de acessibilidade", "ler a tela e tocar por você (acessibilidade)", FtIcones.Accessible, true),
    Administrador("Administrador do aparelho", "administrar o aparelho", FtIcones.UserShield, true),
    Notificacoes("Acesso às notificações", "ler todas as suas notificações", FtIcones.BellRinging, true),
    InstalarApps("Instalar apps desconhecidos", "instalar outros apps", FtIcones.PackageImport, true, listOf(Manifest.permission.REQUEST_INSTALL_PACKAGES)),
    Contatos("Contatos", "ler seus contatos", FtIcones.AddressBook, false, listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)),
    Sms("SMS", "ler ou mandar SMS", FtIcones.Message, false,
        listOf(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS, Manifest.permission.RECEIVE_MMS)),
    Chamadas("Telefone e chamadas", "ver e fazer chamadas", FtIcones.Phone, false,
        listOf(Manifest.permission.READ_CALL_LOG, Manifest.permission.WRITE_CALL_LOG, Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_NUMBERS, Manifest.permission.ANSWER_PHONE_CALLS)),
    Agenda("Agenda", "ler sua agenda", FtIcones.Calendar, false, listOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)),
    Arquivos("Fotos, vídeos e arquivos", "ver suas fotos, vídeos ou arquivos", FtIcones.Photo, false,
        listOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO,
            Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.MANAGE_EXTERNAL_STORAGE)),
    Corpo("Sensores corporais e atividade", "ler sensores do corpo ou sua atividade física", FtIcones.Heartbeat, false,
        listOf(Manifest.permission.BODY_SENSORS, Manifest.permission.ACTIVITY_RECOGNITION)),
    Proximos("Dispositivos próximos", "procurar aparelhos por perto (Bluetooth e Wi-Fi)", FtIcones.Bluetooth, false,
        listOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.NEARBY_WIFI_DEVICES, Manifest.permission.UWB_RANGING)),
}

/** Uma permissão sensível que o app pediu; [concedida] diz se ele tem hoje. */
private data class EstadoPermissao(val concedida: Boolean, val detalhe: String? = null)

private data class AppAuditado(
    val nome: String,
    val pacote: String,
    val sistema: Boolean,
    val atualizado: Long,
    val apks: List<String>,
    val permissoes: Map<Sensivel, EstadoPermissao>,
) {
    val concedidas get() = permissoes.count { it.value.concedida }
    val sensiveisConcedidas get() = permissoes.count { it.value.concedida && it.key.destaque }
}

private const val URL_LISTA = "https://reports.exodus-privacy.eu.org/api/trackers"
private const val ARQUIVO_LISTA = "privacidade/rastreadores.json"

/** A lista em uso: a baixada pelo botão, se houver, senão a embutida. */
private class ListaRastreadores(val itens: List<Rastreador>, val data: String, val baixada: Boolean) {
    /** Muda quando a lista muda, para refazer a busca dos apps já vistos. */
    val chave = "${itens.size}-$data"
}

private fun lerLista(texto: String): List<Rastreador> {
    val t = JSONObject(texto).getJSONObject("trackers")
    return t.keys().asSequence().mapNotNull { k ->
        val o = t.getJSONObject(k)
        val cat = o.optJSONArray("categories")
        Rastreador(
            id = k.toIntOrNull() ?: o.optInt("id"),
            nome = o.optString("name"),
            categorias = List(cat?.length() ?: 0) { cat!!.getString(it) },
            site = o.optString("website"),
            codigo = o.optString("code_signature").split('|').filter { it.isNotBlank() },
            rede = o.optString("network_signature").split('|').filter { it.isNotBlank() },
        ).takeIf { it.codigo.isNotEmpty() || it.rede.isNotEmpty() }
    }.sortedBy { it.id }.toList()
}

private fun carregarLista(c: Context): ListaRastreadores {
    val baixada = File(c.filesDir, ARQUIVO_LISTA)
    if (baixada.isFile) runCatching {
        val l = lerLista(baixada.readText())
        if (l.isNotEmpty()) return ListaRastreadores(l, SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).format(Date(baixada.lastModified())), true)
    }
    val texto = c.assets.open(ARQUIVO_LISTA).bufferedReader().readText()
    val data = JSONObject(texto).optString("data").split('-').let { if (it.size == 3) "${it[2]}/${it[1]}/${it[0]}" else "" }
    return ListaRastreadores(lerLista(texto), data, false)
}

/** Baixa a lista mais nova do εxodus. Só roda quando a pessoa toca em "Atualizar lista". */
private fun baixarLista(c: Context): ListaRastreadores {
    val con = URL(URL_LISTA).openConnection() as HttpURLConnection
    con.connectTimeout = 15_000; con.readTimeout = 30_000
    con.setRequestProperty("Accept", "application/json")
    con.setRequestProperty("User-Agent", "Ferramentas (app Android de codigo aberto)")
    try {
        if (con.responseCode != 200) error("HTTP ${con.responseCode}")
        val texto = con.inputStream.bufferedReader().readText()
        val l = lerLista(texto)
        if (l.size < 50) error("Lista incompleta")
        File(c.filesDir, ARQUIVO_LISTA).apply { parentFile?.mkdirs() }.writeText(texto)
        return carregarLista(c)
    } finally {
        con.disconnect()
    }
}

@Suppress("DEPRECATION")
private fun auditarApps(c: Context): List<AppAuditado> {
    val pm = c.packageManager
    val cr = c.contentResolver
    val acessibilidade = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
    val ouvintes = Settings.Secure.getString(cr, "enabled_notification_listeners").orEmpty()
    val admins = runCatching { c.getSystemService(DevicePolicyManager::class.java).activeAdmins?.map { it.packageName }?.toSet() }.getOrNull().orEmpty()
    val ops = c.getSystemService(AppOpsManager::class.java)
    fun op(nome: String, ai: ApplicationInfo) = runCatching { ops.unsafeCheckOpNoThrow(nome, ai.uid, ai.packageName) == AppOpsManager.MODE_ALLOWED }.getOrDefault(false)
    val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or PackageManager.MATCH_DISABLED_COMPONENTS

    return pm.getInstalledPackages(0).mapNotNull { base ->
        val p: PackageInfo = runCatching { pm.getPackageInfo(base.packageName, flags) }.getOrNull() ?: base
        val ai = p.applicationInfo ?: return@mapNotNull null
        val pedidas = p.requestedPermissions.orEmpty()
        val estados = p.requestedPermissionsFlags
        val concedidas = pedidas.filterIndexed { i, _ -> estados != null && i < estados.size && estados[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED != 0 }.toSet()
        val mapa = LinkedHashMap<Sensivel, EstadoPermissao>()
        for (s in Sensivel.entries) {
            when (s) {
                Sensivel.Acessibilidade -> if (p.services.orEmpty().any { it.permission == Manifest.permission.BIND_ACCESSIBILITY_SERVICE })
                    mapa[s] = EstadoPermissao(acessibilidade.contains("${p.packageName}/"), null)
                Sensivel.Notificacoes -> if (p.services.orEmpty().any { it.permission == Manifest.permission.BIND_NOTIFICATION_LISTENER_SERVICE })
                    mapa[s] = EstadoPermissao(ouvintes.contains("${p.packageName}/"), null)
                Sensivel.Administrador -> if (p.receivers.orEmpty().any { it.permission == Manifest.permission.BIND_DEVICE_ADMIN })
                    mapa[s] = EstadoPermissao(p.packageName in admins, null)
                Sensivel.InstalarApps -> if (Manifest.permission.REQUEST_INSTALL_PACKAGES in pedidas)
                    mapa[s] = EstadoPermissao(op("android:request_install_packages", ai), null)
                Sensivel.Localizacao -> if (s.manifesto.any { it in pedidas }) {
                    val fina = Manifest.permission.ACCESS_FINE_LOCATION in concedidas
                    val aprox = Manifest.permission.ACCESS_COARSE_LOCATION in concedidas
                    val fundo = Manifest.permission.ACCESS_BACKGROUND_LOCATION in concedidas
                    mapa[s] = EstadoPermissao(fina || aprox, when {
                        !fina && !aprox -> null
                        fundo -> if (fina) "Precisa, também em segundo plano" else "Aproximada, também em segundo plano"
                        else -> if (fina) "Precisa, só com o app em uso" else "Aproximada, só com o app em uso"
                    })
                }
                Sensivel.Arquivos -> if (s.manifesto.any { it in pedidas }) {
                    val todos = Manifest.permission.MANAGE_EXTERNAL_STORAGE in pedidas && op("android:manage_external_storage", ai)
                    val algum = todos || s.manifesto.any { it != Manifest.permission.MANAGE_EXTERNAL_STORAGE && it in concedidas }
                    mapa[s] = EstadoPermissao(algum, if (todos) "Todos os arquivos" else null)
                }
                else -> if (s.manifesto.any { it in pedidas }) mapa[s] = EstadoPermissao(s.manifesto.any { it in concedidas })
            }
        }
        AppAuditado(
            nome = pm.getApplicationLabel(ai).toString(),
            pacote = p.packageName,
            sistema = ai.flags and ApplicationInfo.FLAG_SYSTEM != 0,
            atualizado = p.lastUpdateTime,
            apks = listOfNotNull(ai.sourceDir) + ai.splitSourceDirs.orEmpty(),
            permissoes = mapa,
        )
    }.sortedBy { it.nome.lowercase() }
}

/** Lê os DEX de todos os APKs do app e procura as assinaturas. */
private fun procurarRastreadores(app: AppAuditado, detector: DetectorRastreadores): List<Achado> {
    val zips = app.apks.mapNotNull { runCatching { ZipFile(it) }.getOrNull() }
    try {
        val strings = zips.asSequence().flatMap { z ->
            z.entries().asSequence()
                .filter { !it.isDirectory && Regex("classes\\d*\\.dex").matches(it.name) }
                .flatMap { e -> runCatching { z.getInputStream(e).use { it.readBytes() } }.getOrNull()?.let { stringsDex(it) } ?: emptySequence() }
        }
        return detector.analisar(strings)
    } finally {
        zips.forEach { runCatching { it.close() } }
    }
}

/** Resultados guardados por app (pacote → atualização do app, chave da lista e os ids achados), para não reler os APKs a cada abertura. */
private class CacheRastreadores(private val arquivo: File) {
    private data class Linha(val atualizado: Long, val lista: String, val achados: List<Triple<Int, Boolean, Boolean>>)
    private val linhas = ConcurrentHashMap<String, Linha>()

    init {
        runCatching {
            if (arquivo.isFile) arquivo.readLines().forEach { l ->
                val p = l.split('\t')
                if (p.size == 4) linhas[p[0]] = Linha(p[1].toLong(), p[2], p[3].split(',').filter { it.isNotBlank() }.map {
                    val q = it.split(':'); Triple(q[0].toInt(), q[1] == "1", q[2] == "1")
                })
            }
        }
    }

    fun ler(app: AppAuditado, lista: ListaRastreadores): List<Achado>? {
        val l = linhas[app.pacote] ?: return null
        if (l.atualizado != app.atualizado || l.lista != lista.chave) return null
        val porId = lista.itens.associateBy { it.id }
        return l.achados.mapNotNull { (id, c, r) -> porId[id]?.let { Achado(it, c, r) } }
    }

    fun guardar(app: AppAuditado, lista: ListaRastreadores, achados: List<Achado>) {
        linhas[app.pacote] = Linha(app.atualizado, lista.chave, achados.map { Triple(it.rastreador.id, it.porCodigo, it.porRede) })
    }

    fun gravar() = runCatching {
        arquivo.parentFile?.mkdirs()
        arquivo.writeText(linhas.entries.joinToString("\n") { (k, v) ->
            "$k\t${v.atualizado}\t${v.lista}\t" + v.achados.joinToString(",") { "${it.first}:${if (it.second) 1 else 0}:${if (it.third) 1 else 0}" }
        })
    }
}

private fun abrirConfiguracoes(c: Context, pacote: String) {
    c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$pacote".toUri()))
}

private fun apps(n: Int) = if (n == 1) "1 app" else "$n apps"

/**
 * Só o achado no código conta como rastreador (como na análise estática do εxodus). Domínio citado no código é
 * indício fraco: o Chrome cita facebook.com e quase todo app do Google cita google.com, e no εxodus as
 * assinaturas de rede servem para o tráfego, não para o APK. Esses aparecem à parte, no detalhe do app.
 */
private fun List<Achado>.rastreadores() = filter { it.porCodigo }
private fun List<Achado>.soEnderecos() = filter { !it.porCodigo }
private fun Rastreador.categoriasPt() = categorias.joinToString(", ") { CATEGORIAS_RASTREADOR[it] ?: it }

@Composable
internal fun AuditorPrivacidade() {
    val c = LocalContext.current
    val toasts = LocalToasts.current
    val escopo = rememberCoroutineScope()
    var vista by rememberSaveable { mutableStateOf("permissao") }
    var soMeus by rememberSaveable { mutableStateOf(true) }
    var busca by rememberSaveable { mutableStateOf("") }
    var permissaoAberta by rememberSaveable { mutableStateOf<String?>(null) }
    var appAberto by rememberSaveable { mutableStateOf<String?>(null) }
    var rastreadoresAbertos by rememberSaveable { mutableStateOf(false) }
    var lista by remember { mutableStateOf<ListaRastreadores?>(null) }
    var baixando by remember { mutableStateOf(false) }
    val achados = remember { mutableStateMapOf<String, List<Achado>>() }
    var vistos by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) { lista = withContext(Dispatchers.IO) { runCatching { carregarLista(c) }.getOrNull() } }
    val todos by produceState<List<AppAuditado>?>(null) { value = withContext(Dispatchers.IO) { auditarApps(c) } }
    val lst = todos?.filter { !soMeus || !it.sistema }

    // Busca de rastreadores em segundo plano: os apps instalados pela pessoa primeiro, guardando o resultado.
    LaunchedEffect(todos, lista) {
        val l = lista ?: return@LaunchedEffect
        val t = todos ?: return@LaunchedEffect
        val cache = CacheRastreadores(File(c.filesDir, "privacidade/cache.tsv"))
        val detector = DetectorRastreadores(l.itens)
        achados.clear(); vistos = 0
        try {
            for (app in t.sortedBy { it.sistema }) {
                val r = cache.ler(app, l) ?: withContext(Dispatchers.Default) {
                    runCatching { procurarRastreadores(app, detector) }.getOrElse { emptyList() }
                }.also { cache.guardar(app, l, it) }
                achados[app.pacote] = r
                vistos++
            }
        } finally {
            withContext(NonCancellable + Dispatchers.IO) { cache.gravar() }
        }
    }

    FtColuna {
        OdSegmentado(listOf("permissao" to "Por permissão", "app" to "Por app"), vista, { vista = it })
        OdLinhaConfig("Só apps que instalei", descricao = "Esconde os apps que vieram com o aparelho") {
            OdInterruptor(soMeus, { soMeus = it })
        }
        if (lst == null) {
            FtNota("Lendo os apps instalados…")
        } else if (vista == "permissao") {
            for ((titulo, grupo) in listOf("Mais sensíveis" to Sensivel.entries.filter { it.destaque }, "Outras" to Sensivel.entries.filter { !it.destaque })) {
                OdGrupoConfig(titulo) {
                    grupo.forEach { s ->
                        val com = lst.count { it.permissoes[s]?.concedida == true }
                        val pediram = lst.count { s in it.permissoes }
                        OdLinhaValor(
                            "${apps(com)} ${if (com == 1) "pode" else "podem"} ${s.verbo}", null, { permissaoAberta = s.name },
                            descricao = "${s.nome}: ${when { pediram == 0 -> "nenhum app pediu"; pediram == com -> "todos os que pediram têm"; else -> "$pediram pediram, $com têm" }}",
                            icone = s.icone,
                        )
                    }
                }
            }
            val comRastreador = lst.count { achados[it.pacote].orEmpty().rastreadores().isNotEmpty() }
            val faltam = lst.count { it.pacote !in achados }
            OdGrupoConfig("Rastreadores") {
                OdLinhaValor(
                    "${apps(comRastreador)} com rastreadores", null, { rastreadoresAbertos = true },
                    descricao = if (faltam > 0) "Procurando nos apps: faltam $faltam" else "Procurado em ${apps(lst.size)}",
                    icone = FtIcones.Spy,
                )
            }
        } else {
            FtCampo(busca, { busca = it }, "Buscar app")
            val l = lst.filter { busca.isBlank() || it.nome.contains(busca, true) || it.pacote.contains(busca, true) }
                .sortedWith(compareByDescending<AppAuditado> { it.sensiveisConcedidas * 10 + (achados[it.pacote]?.rastreadores()?.size ?: 0) }.thenBy { it.nome.lowercase() })
            OdGrupoConfig(apps(l.size)) {
                l.take(200).forEach { a ->
                    val r = achados[a.pacote]?.rastreadores()
                    val rTexto = when {
                        r == null -> "rastreadores: procurando…"
                        r.isEmpty() -> "nenhum rastreador conhecido"
                        r.size == 1 -> "1 rastreador"
                        else -> "${r.size} rastreadores"
                    }
                    OdLinhaValor(a.nome, null, { appAberto = a.pacote },
                        descricao = "${a.concedidas} de ${a.permissoes.size} permissões sensíveis concedidas · $rTexto")
                }
            }
        }

        FtPainel(titulo = "Lista de rastreadores") {
            val li = lista
            Text(
                if (li == null) "Carregando…" else "εxodus Privacy, ${li.itens.size} rastreadores, de ${li.data} (${if (li.baixada) "baixada" else "embutida no app"}).",
                style = OdTema.tipografia.ui, color = OdTema.cores.texto2,
            )
            OdBotao("Atualizar lista", {
                baixando = true
                escopo.launch {
                    val nova = withContext(Dispatchers.IO) { runCatching { baixarLista(c) } }
                    baixando = false
                    nova.onSuccess { lista = it; toasts.mostrar("Lista atualizada: ${it.itens.size} rastreadores.") }
                        .onFailure { toasts.mostrar("Não deu para baixar a lista. Confira a internet e tente de novo.", OdTipoToast.Erro) }
                }
            }, Modifier.fillMaxWidth(), icone = FtIcones.Refresh, carregando = baixando, habilitado = !baixando)
        }
        FtNota("Só mostra: para tirar uma permissão, abra o app e toque em \"Abrir configurações do app\". Os rastreadores são procurados pelo código de cada APK (nomes de classes e endereços), como no εxodus; um rastreador no código pode estar desligado pelo app, e o que é baixado depois da instalação não aparece.")
    }

    // Folha: apps de uma permissão.
    Sensivel.entries.firstOrNull { it.name == permissaoAberta }?.let { s ->
        val l = lst.orEmpty()
        val com = l.filter { it.permissoes[s]?.concedida == true }
        val sem = l.filter { it.permissoes[s]?.concedida == false }
        OdFolhaInferior({ permissaoAberta = null }, titulo = s.nome, descricao = "${apps(com.size)} ${if (com.size == 1) "pode" else "podem"} ${s.verbo}.") {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = OdEspacos.e4).padding(bottom = OdEspacos.e6),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(OdEspacos.e4)) {
                if (com.isNotEmpty()) OdGrupoConfig("Têm acesso") {
                    com.forEach { a -> OdLinhaValor(a.nome, null, { abrirConfiguracoes(c, a.pacote) }, descricao = a.permissoes[s]?.detalhe ?: a.pacote) }
                }
                if (sem.isNotEmpty()) OdGrupoConfig("Pediram, mas não têm") {
                    sem.forEach { a -> OdLinhaValor(a.nome, null, { abrirConfiguracoes(c, a.pacote) }, descricao = a.pacote) }
                }
                if (com.isEmpty() && sem.isEmpty()) FtNota("Nenhum app pediu esta permissão.")
                FtNota("Toque num app para abrir as configurações dele no Android.")
            }
        }
    }

    // Folha: um app.
    todos?.firstOrNull { it.pacote == appAberto }?.let { a ->
        val r = achados[a.pacote]?.rastreadores()
        val enderecos = achados[a.pacote]?.soEnderecos().orEmpty()
        OdFolhaInferior({ appAberto = null }, titulo = a.nome, descricao = a.pacote) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = OdEspacos.e4).padding(bottom = OdEspacos.e6),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(OdEspacos.e4)) {
                OdBotao("Abrir configurações do app", { abrirConfiguracoes(c, a.pacote) }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, navega = true)
                OdGrupoConfig("Permissões sensíveis") {
                    if (a.permissoes.isEmpty()) OdLinhaConfig("Nenhuma pedida")
                    a.permissoes.forEach { (s, e) ->
                        OdLinhaConfig(s.nome, descricao = if (e.concedida) e.detalhe ?: "Concedida" else "Pedida, não concedida", icone = s.icone) {
                            Text(if (e.concedida) "Tem" else "Não tem", style = OdTema.tipografia.ui, color = if (e.concedida) OdTema.cores.texto else OdTema.cores.texto2)
                        }
                    }
                }
                OdGrupoConfig(if (r.isNullOrEmpty()) "Rastreadores" else "Rastreadores (${r.size})") {
                    when {
                        r == null -> OdLinhaConfig("Procurando…")
                        r.isEmpty() -> OdLinhaConfig("Nenhum rastreador conhecido achado")
                        else -> r.forEach { x ->
                            OdLinhaConfig(x.rastreador.nome, descricao = listOf(x.rastreador.categoriasPt(), if (x.porRede) "classes e endereço no código" else "classes no código").filter { it.isNotBlank() }.joinToString(" · "))
                        }
                    }
                }
                if (enderecos.isNotEmpty()) {
                    OdGrupoConfig("Endereços citados no código") {
                        enderecos.forEach { x -> OdLinhaConfig(x.rastreador.nome, descricao = x.rastreador.categoriasPt().ifBlank { null }) }
                    }
                    FtNota("O código cita endereços destas empresas, mas não traz a biblioteca delas. Pode ser só um link (como um botão de compartilhar), por isso não conta como rastreador.")
                }
            }
        }
    }

    // Folha: rastreadores mais comuns.
    if (rastreadoresAbertos) {
        val l = lst.orEmpty()
        val porRastreador = l.flatMap { a -> achados[a.pacote].orEmpty().rastreadores().map { it.rastreador to a } }
            .groupBy({ it.first.id }, { it }).values
            .map { par -> par.first().first to par.map { it.second } }
            .sortedByDescending { it.second.size }
        OdFolhaInferior({ rastreadoresAbertos = false }, titulo = "Rastreadores", descricao = "Os mais comuns nos apps da lista.") {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = OdEspacos.e4).padding(bottom = OdEspacos.e6),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(OdEspacos.e4)) {
                if (porRastreador.isEmpty()) FtNota(if (l.any { it.pacote !in achados }) "Ainda procurando nos apps…" else "Nenhum rastreador conhecido nos apps da lista.")
                else OdGrupoConfig(null) {
                    porRastreador.forEach { (r, aps) ->
                        OdLinhaConfig(r.nome, descricao = "${r.categoriasPt().ifBlank { "Sem categoria" }} · ${aps.take(6).joinToString(", ") { it.nome }}${if (aps.size > 6) " e mais ${aps.size - 6}" else ""}") {
                            Text(apps(aps.size), style = OdTema.tipografia.ui, color = OdTema.cores.texto2)
                        }
                    }
                }
            }
        }
    }
}
