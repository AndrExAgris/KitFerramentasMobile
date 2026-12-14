package io.github.andrexagris.ferramentas.ui.ferramentas.texto

import android.os.VibrationEffect
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import io.github.andrexagris.ferramentas.base.Lanterna
import io.github.andrexagris.ferramentas.base.Sons
import io.github.andrexagris.ferramentas.base.compartilharTexto
import io.github.andrexagris.ferramentas.base.copiarTexto
import io.github.andrexagris.ferramentas.base.num
import io.github.andrexagris.ferramentas.dados.rememberAjusteBool
import io.github.andrexagris.ferramentas.dados.rememberAjusteFloat
import io.github.andrexagris.ferramentas.dados.rememberAjusteTexto
import io.github.andrexagris.ferramentas.dados.rememberTextoSalvo
import io.github.andrexagris.ferramentas.logica.Morse
import io.github.andrexagris.ferramentas.logica.Textos
import io.github.andrexagris.ferramentas.ui.FtIcones
import io.github.andrexagris.ferramentas.ui.ferramentas.FtAvisoVolume
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotaoMedir
import io.github.andrexagris.ferramentas.ui.ferramentas.FtBotoes
import io.github.andrexagris.ferramentas.ui.ferramentas.FtCampo
import io.github.andrexagris.ferramentas.ui.ferramentas.FtColuna
import io.github.andrexagris.ferramentas.ui.ferramentas.FtDeslizante
import io.github.andrexagris.ferramentas.ui.ferramentas.FtInfos
import io.github.andrexagris.ferramentas.ui.ferramentas.FtLinhaMarcar
import io.github.andrexagris.ferramentas.ui.ferramentas.FtNota
import io.github.andrexagris.ferramentas.ui.ferramentas.FtPainel
import io.github.andrexagris.ferramentas.ui.ferramentas.FtResultado
import io.github.andrexagris.ferramentas.ui.ferramentas.LocalToasts
import io.github.andrexagris.ferramentas.ui.ferramentas.TelaDeFerramenta
import io.github.andrexagris.ferramentas.ui.ferramentas.com
import io.github.andrexagris.opendesign.OdBotao
import io.github.andrexagris.opendesign.OdEspacos
import io.github.andrexagris.opendesign.OdFolhaInferior
import io.github.andrexagris.opendesign.OdGrupoConfig
import io.github.andrexagris.opendesign.OdLinhaAcao
import io.github.andrexagris.opendesign.OdLinhaConfig
import io.github.andrexagris.opendesign.OdLinhaOpcao
import io.github.andrexagris.opendesign.OdLinhaValor
import io.github.andrexagris.opendesign.OdMedidas
import io.github.andrexagris.opendesign.OdRaios
import io.github.andrexagris.opendesign.OdSegmentado
import io.github.andrexagris.opendesign.OdTema
import io.github.andrexagris.opendesign.OdTipoBotao
import kotlinx.coroutines.delay
import java.security.SecureRandom
import java.util.Locale

fun telasTexto(): Map<String, TelaDeFerramenta> = mapOf(
    "texto.estilos" com { Estilos() },
    "texto.inverter" com { Inverter() },
    "texto.simbolos" com { Simbolos() },
    "texto.cifras" com { Cifras() },
    "texto.morse" com { TelaMorse() },
    "texto.senhas" com { Senhas() },
    "texto.regex" com { TestadorRegex() },
    "texto.contador" com { ContarTransformar() },
    "texto.voz" com { LeituraEmVoz() },
    "texto.leitor-rapido" com { LeitorRapidoTela() },
)

/** Toque copia: o texto todo da linha vai para a área de transferência. */
@Composable
private fun LinhaCopiar(titulo: String, texto: String) {
    val c = LocalContext.current
    val toasts = LocalToasts.current
    OdLinhaConfig(
        titulo,
        Modifier.clickable(role = Role.Button, onClickLabel = "Copiar") { copiarTexto(c, texto); toasts.mostrar("Copiado.") },
        descricao = texto.ifEmpty { " " },
    ) { androidx.compose.material3.Icon(FtIcones.Copy, null, Modifier.sizeIn(maxWidth = 20.dp, maxHeight = 20.dp), tint = OdTema.cores.texto2) }
}

// ------------------------------------------------------------------ Letras estilizadas

@Composable
private fun Estilos() {
    var texto by rememberTextoSalvo("texto.estilos.texto", "Ferramentas")
    FtColuna {
        FtCampo(texto, { texto = it }, "Seu texto", linhas = 2)
        OdGrupoConfig("Toque para copiar") {
            Textos.estilos.forEach { e -> LinhaCopiar(e.nome, e.converter(texto)) }
        }
        FtNota("São caracteres especiais do Unicode, não uma fonte: funcionam em nomes, bios e posts. Leitores de tela podem ler letra por letra, e alguns aparelhos antigos mostram quadradinhos.")
    }
}

@Composable
private fun Inverter() {
    var texto by rememberTextoSalvo("texto.inverter.texto", "Olá, mundo!")
    FtColuna {
        FtCampo(texto, { texto = it }, "Seu texto", linhas = 3)
        OdGrupoConfig("Toque para copiar") {
            LinhaCopiar("De trás para frente", Textos.inverter(texto))
            LinhaCopiar("De cabeça para baixo", Textos.deCabecaParaBaixo(texto))
            LinhaCopiar("Palavras na ordem inversa", texto.split(Regex("\\s+")).reversed().joinToString(" "))
            LinhaCopiar("Cada palavra invertida", texto.split(" ").joinToString(" ") { Textos.inverter(it) })
        }
        FtNota("De cabeça para baixo usa letras parecidas viradas; acentos saem.")
    }
}

// ------------------------------------------------------------------ Emojis e símbolos

private val SIMBOLOS: List<Pair<String, List<String>>> = listOf(
    "Rostos" to "😀 😃 😄 😁 😆 😅 🤣 😂 🙂 🙃 😉 😊 😇 🥰 😍 🤩 😘 😋 😛 😜 🤪 😝 🤑 🤗 🤭 🤫 🤔 🤐 🤨 😐 😑 😶 😏 😒 🙄 😬 😌 😔 😪 🤤 😴 😷 🤒 🤕 🤢 🤮 🥵 🥶 🥴 😵 🤯 🤠 🥳 😎 🤓 🧐 😕 😟 🙁 😮 😯 😲 😳 🥺 😦 😧 😨 😰 😥 😢 😭 😱 😖 😣 😞 😓 😩 😫 🥱 😤 😡 😠 🤬 😈 👿 💀 💩 🤡 👻 👽 🤖".split(" "),
    "Gestos" to "👍 👎 👌 🤌 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ ✋ 🤚 🖐️ 🖖 👋 👏 🙌 👐 🤲 🤝 🙏 ✍️ 💪 🦾 👀 🧠".split(" "),
    "Corações" to "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 💟".split(" "),
    "Comemorar" to "🎉 🎊 🎈 🎂 🎁 🏆 🥇 🥈 🥉 ⭐ 🌟 ✨ 💫 🔥 💯 ✅ ❌ ⚠️ ❗ ❓ 💡 📌 📍 🔔".split(" "),
    "Natureza" to "☀️ 🌤️ ⛅ 🌧️ ⛈️ 🌈 ❄️ ⚡ 🌊 🌙 🌍 🌱 🌳 🌵 🌻 🌹 🍀 🐶 🐱 🐭 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🐔 🐧 🐦 🦋 🐝 🐢 🐍 🐙 🐟 🐬 🐳".split(" "),
    "Comida" to "🍎 🍊 🍋 🍌 🍉 🍇 🍓 🍒 🍍 🥭 🥑 🍅 🌽 🥕 🥔 🍞 🧀 🥚 🍳 🥓 🍔 🍟 🍕 🌭 🥪 🌮 🍝 🍣 🍦 🍩 🍪 🎂 🍫 🍿 ☕ 🍺 🍻 🥂 🍷 🥤 🧉".split(" "),
    "Objetos" to "📱 💻 ⌚ 📷 🎮 🎧 🎵 🎶 📚 ✏️ 📝 📎 ✂️ 🔑 🔒 💰 💳 🛒 🏠 🚗 🚲 ✈️ 🚀 ⚽ 🏀 🎲 🧩 🕹️ ⏰ ⌛ 📅 🗓️".split(" "),
    "Emoticons" to listOf("¯\\_(ツ)_/¯", "(╯°□°)╯︵ ┻━┻", "┬─┬ノ( º _ ºノ)", "( ͡° ͜ʖ ͡°)", "ಠ_ಠ", "(ᵔᴥᵔ)", "ʕ•ᴥ•ʔ", "(◕‿◕)", "(づ｡◕‿‿◕｡)づ", "♥‿♥", "(•_•)", "( •_•)>⌐■-■", "(⌐■_■)", "(ﾉ◕ヮ◕)ﾉ*:･ﾟ✧", "(｡♥‿♥｡)", "(T_T)", "(^_^)", "(^_−)☆", "(>_<)", "o_O", "^_^", ":-)", ";-)", ":-D", ":-P", ":-(", "<3", "xD"),
    "Setas" to "← → ↑ ↓ ↔ ↕ ↖ ↗ ↘ ↙ ⇐ ⇒ ⇑ ⇓ ⇔ ➜ ➔ ➤ ⟵ ⟶ ↩ ↪ ↻ ↺ ⤴ ⤵".split(" "),
    "Matemática" to "± × ÷ ≠ ≈ ≡ ≤ ≥ ∞ √ ∛ ∑ ∏ ∫ ∂ ∆ ∇ π µ ° ‰ ½ ⅓ ¼ ¾ ² ³ ¹ ⁿ ∈ ∉ ⊂ ⊃ ∩ ∪ ∅ ∀ ∃ ¬ ∧ ∨".split(" "),
    "Moedas e marcas" to "R$ $ € £ ¥ ₿ ¢ © ® ™ § ¶ † ‡ № ℃ ℉ Ω ℓ".split(" "),
    "Formas" to "★ ☆ ✦ ✧ ● ○ ◆ ◇ ■ □ ▲ △ ▼ ▽ ◀ ▶ ♠ ♣ ♥ ♦ ♤ ♧ ♡ ♢ ✓ ✔ ✗ ✘ ☐ ☑ ☒ ♪ ♫ ☼ ☾ ☂ ☯ ☮ ⚑ ⚐ • · … ‣".split(" "),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Simbolos() {
    val ctx = LocalContext.current
    val toasts = LocalToasts.current
    var categoria by rememberAjusteTexto("texto.simbolos.categoria", SIMBOLOS.first().first)
    var juntos by rememberSaveable { mutableStateOf("") }
    var escolhendo by remember { mutableStateOf(false) }
    val lista = SIMBOLOS.firstOrNull { it.first == categoria } ?: SIMBOLOS.first()
    val c = OdTema.cores
    FtColuna {
        OdGrupoConfig(null) { OdLinhaValor("Categoria", lista.first, { escolhendo = true }) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(OdEspacos.e1), verticalArrangement = Arrangement.spacedBy(OdEspacos.e1)) {
            lista.second.filter { it.isNotBlank() }.forEach { s ->
                val forma = RoundedCornerShape(OdRaios.controle)
                Box(
                    Modifier.sizeIn(minWidth = OdMedidas.alvoToque, minHeight = OdMedidas.alvoToque).background(c.superficie, forma).border(OdMedidas.bordaFina, c.borda, forma)
                        .clickable(role = Role.Button, onClickLabel = "Copiar") { copiarTexto(ctx, s); juntos += s; toasts.mostrar("$s copiado.") }
                        .padding(horizontal = OdEspacos.e2),
                    contentAlignment = Alignment.Center,
                ) { Text(s, style = OdTema.tipografia.uiSubtitulo, color = c.texto) }
            }
        }
        if (juntos.isNotEmpty()) FtPainel(titulo = "Os que você tocou") {
            Text(juntos, style = OdTema.tipografia.uiSubtitulo, color = c.texto)
            FtBotoes {
                OdBotao("Copiar todos", { copiarTexto(ctx, juntos); toasts.mostrar("Copiado.") }, Modifier.weight(1f), tipo = OdTipoBotao.Primario)
                OdBotao("Limpar", { juntos = "" }, Modifier.weight(1f))
            }
        }
        FtNota("Toque num símbolo para copiar. Os tocados vão se juntando embaixo, para copiar vários de uma vez.")
    }
    if (escolhendo) OdFolhaInferior({ escolhendo = false }, titulo = "Categoria") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = OdEspacos.e4).padding(bottom = OdEspacos.e6)) {
            OdGrupoConfig(null) { SIMBOLOS.forEach { (nome, itens) -> OdLinhaOpcao(nome, nome == lista.first, { categoria = nome; escolhendo = false }, descricao = itens.take(6).joinToString(" ")) } }
        }
    }
}

// ------------------------------------------------------------------ Cifras

@Composable
private fun Cifras() {
    val ctx = LocalContext.current
    var metodo by rememberAjusteTexto("texto.cifras.metodo", Textos.Cifra.Cesar.name)
    var chave by rememberTextoSalvo("texto.cifras.chave", "3")
    var texto by rememberTextoSalvo("texto.cifras.texto")
    var decifrar by rememberSaveable { mutableStateOf(false) }
    var escolhendo by remember { mutableStateOf(false) }
    val cifra = Textos.Cifra.entries.firstOrNull { it.name == metodo } ?: Textos.Cifra.Cesar
    val resultado = runCatching { Textos.aplicar(cifra, texto, chave, decifrar) }
    FtColuna {
        OdGrupoConfig(null) { OdLinhaValor("Método", cifra.nome, { escolhendo = true }, descricao = cifra.explicacao) }
        OdSegmentado(listOf(false to "Cifrar", true to "Decifrar"), decifrar, { decifrar = it })
        if (cifra.chave != null) FtCampo(chave, { chave = it }, cifra.chave, numerico = cifra == Textos.Cifra.Cesar)
        FtCampo(texto, { texto = it }, if (decifrar) "Texto cifrado" else "Texto", linhas = 3)
        if (texto.isNotEmpty()) {
            val r = resultado.getOrNull()
            if (r != null) {
                FtResultado("Resultado (toque para copiar)", r, copiar = r)
                FtBotoes {
                    OdBotao("Usar o resultado", { texto = r; decifrar = !decifrar }, Modifier.weight(1f))
                    OdBotao("Compartilhar", { compartilharTexto(ctx, r) }, Modifier.weight(1f))
                }
            } else FtNota(resultado.exceptionOrNull()?.message ?: "Não deu para converter este texto.")
        }
        FtNota("Cifras clássicas servem para brincadeiras e enigmas; não protegem segredos de verdade. Base64, hexadecimal e binário são só codificações.")
    }
    if (escolhendo) OdFolhaInferior({ escolhendo = false }, titulo = "Método") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = OdEspacos.e4).padding(bottom = OdEspacos.e6)) {
            OdGrupoConfig(null) {
                Textos.Cifra.entries.forEach { cf -> OdLinhaOpcao(cf.nome, cf == cifra, { metodo = cf.name; escolhendo = false }) }
            }
        }
    }
}

// ------------------------------------------------------------------ Morse

@Composable
private fun TelaMorse() {
    val ctx = LocalContext.current
    var texto by rememberTextoSalvo("texto.morse.texto", "SOS")
    var deMorse by rememberSaveable { mutableStateOf(false) }
    var lanterna by rememberAjusteBool("texto.morse.lanterna", true)
    var tela by rememberAjusteBool("texto.morse.tela", true)
    var som by rememberAjusteBool("texto.morse.som", false)
    var vibrar by rememberAjusteBool("texto.morse.vibrar", false)
    var velocidade by rememberAjusteFloat("texto.morse.ppm", 12f)
    var repetir by rememberAjusteBool("texto.morse.repetir", false)
    var transmitindo by remember { mutableStateOf(false) }
    var aceso by remember { mutableStateOf(false) }
    val temFlash = remember { Lanterna.idCamera(ctx) != null }
    val codigo = if (deMorse) texto else Morse.codificar(texto)
    val claro = if (deMorse) Morse.decodificar(texto) else texto
    LaunchedEffect(transmitindo) {
        if (!transmitindo) return@LaunchedEffect
        // Palavras por minuto (padrão PARIS): unidade = 1200 / ppm ms.
        val unidade = (1200 / velocidade).toLong()
        val vibrador = runCatching { ctx.getSystemService(VibratorManager::class.java).defaultVibrator }.getOrNull()
        try {
            do {
                for ((ligado, n) in Morse.sinais(claro)) {
                    if (!transmitindo) break
                    val ms = unidade * n
                    if (ligado) {
                        aceso = true
                        if (lanterna && temFlash) Lanterna.definir(ctx, true)
                        if (som) Sons.bipe(700.0, ms.toInt(), 0.6f)
                        if (vibrar) vibrador?.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE))
                        delay(ms)
                        aceso = false
                        if (lanterna && temFlash) Lanterna.definir(ctx, false)
                    } else delay(ms)
                }
                if (repetir) delay(unidade * 7)
            } while (repetir && transmitindo)
        } finally {
            aceso = false
            if (temFlash) Lanterna.definir(ctx, false)
            transmitindo = false
        }
    }
    DisposableEffect(Unit) { onDispose { if (temFlash) Lanterna.definir(ctx, false) } }
    val c = OdTema.cores
    Column(Modifier.fillMaxSize()) {
        // Modo tela: a área pisca em branco (a cor de texto do tema escuro) enquanto transmite.
        if (transmitindo && tela) {
            val claroTela = remember { io.github.andrexagris.opendesign.odCores() }
            Box(
                Modifier.fillMaxWidth().weight(1f).background(if (aceso) claroTela.texto else claroTela.fundo).clickable(role = Role.Button, onClickLabel = "Parar") { transmitindo = false }
                    .semantics { contentDescription = if (aceso) "Sinal ligado" else "Sinal desligado" },
                contentAlignment = Alignment.BottomCenter,
            ) { Text("Toque para parar", style = OdTema.tipografia.ui, color = claroTela.texto2, modifier = Modifier.padding(OdEspacos.e4)) }
            return@Column
        }
        FtColuna {
            OdSegmentado(listOf(false to "Texto para Morse", true to "Morse para texto"), deMorse, { deMorse = it; texto = if (it) Morse.codificar(texto) else Morse.decodificar(texto) })
            FtCampo(texto, { texto = it }, if (deMorse) "Código (. e -, letras separadas por espaço, palavras por /)" else "Frase", linhas = 2)
            FtResultado(if (deMorse) "Texto" else "Código Morse", (if (deMorse) claro else codigo).ifBlank { "—" })
            OdGrupoConfig("Transmitir por") {
                FtLinhaMarcar("Lanterna", lanterna && temFlash, { lanterna = it }, if (temFlash) null else "Este aparelho não tem flash.")
                FtLinhaMarcar("Tela (pisca em branco)", tela, { tela = it })
                FtLinhaMarcar("Som", som, { som = it })
                FtLinhaMarcar("Vibração", vibrar, { vibrar = it })
                FtLinhaMarcar("Repetir sem parar", repetir, { repetir = it })
            }
            FtDeslizante("Velocidade", velocidade, { velocidade = it.toInt().toFloat() }, 5f..25f, "${velocidade.toInt()} palavras por minuto", passos = 19)
            if (som) FtAvisoVolume()
            FtBotaoMedir(transmitindo, { transmitindo = it }, iniciar = "Transmitir", parar = "Parar")
            FtNota("Ponto = 1 tempo, traço = 3, entre letras 3 e entre palavras 7. Em ${velocidade.toInt()} palavras por minuto, o ponto dura ${(1200 / velocidade).toInt()} ms.")
        }
    }
}

// ------------------------------------------------------------------ Senhas

@Composable
private fun Senhas() {
    var tamanho by rememberAjusteFloat("texto.senhas.tamanho", 16f)
    var maiusculas by rememberAjusteBool("texto.senhas.maiusculas", true)
    var minusculas by rememberAjusteBool("texto.senhas.minusculas", true)
    var numeros by rememberAjusteBool("texto.senhas.numeros", true)
    var simbolos by rememberAjusteBool("texto.senhas.simbolos", true)
    var semParecidos by rememberAjusteBool("texto.senhas.parecidos", false)
    var versao by remember { mutableIntStateOf(0) }
    val parecidos = "Il1O0o"
    val grupos = listOfNotNull(
        "ABCDEFGHIJKLMNOPQRSTUVWXYZ".takeIf { maiusculas }, "abcdefghijklmnopqrstuvwxyz".takeIf { minusculas },
        "0123456789".takeIf { numeros }, "!@#\$%&*-_=+?.:;".takeIf { simbolos },
    ).map { g -> if (semParecidos) g.filter { it !in parecidos } else g }
    val n = tamanho.toInt()
    val senhas = remember(versao, n, grupos) {
        val r = SecureRandom()
        if (grupos.isEmpty()) emptyList() else List(5) {
            // Uma de cada grupo escolhido garantida, o resto de todos, embaralhado.
            val todos = grupos.joinToString("")
            val chars = (grupos.map { g -> g[r.nextInt(g.length)] } + List((n - grupos.size).coerceAtLeast(0)) { todos[r.nextInt(todos.length)] }).toMutableList()
            chars.shuffle(r)
            chars.take(n).joinToString("")
        }
    }
    val entropia = if (grupos.isEmpty()) 0.0 else n * kotlin.math.log2(grupos.sumOf { it.length }.toDouble())
    FtColuna {
        if (senhas.isEmpty()) FtNota("Escolha pelo menos um tipo de caractere.")
        else {
            OdGrupoConfig("Toque para copiar") { senhas.forEachIndexed { i, s -> LinhaCopiarMono("Senha ${i + 1}", s) } }
            FtInfos(null, listOf("Força" to "${num(entropia, 0)} bits (${when { entropia < 50 -> "fraca"; entropia < 80 -> "boa"; else -> "forte" }})"))
        }
        OdBotao("Gerar outras", { versao++ }, Modifier.fillMaxWidth(), tipo = OdTipoBotao.Primario, icone = FtIcones.Refresh)
        FtDeslizante("Tamanho", tamanho, { tamanho = it.toInt().toFloat() }, 6f..64f, "$n caracteres", passos = 57)
        OdGrupoConfig("Usar") {
            FtLinhaMarcar("Maiúsculas (A-Z)", maiusculas, { maiusculas = it })
            FtLinhaMarcar("Minúsculas (a-z)", minusculas, { minusculas = it })
            FtLinhaMarcar("Números (0-9)", numeros, { numeros = it })
            FtLinhaMarcar("Símbolos (!@#…)", simbolos, { simbolos = it })
            FtLinhaMarcar("Sem caracteres parecidos (I, l, 1, O, 0)", semParecidos, { semParecidos = it })
        }
        FtNota("As senhas são sorteadas no próprio celular (SecureRandom) e não são guardadas nem enviadas.")
    }
}

@Composable
private fun LinhaCopiarMono(titulo: String, texto: String) {
    val c = LocalContext.current
    val toasts = LocalToasts.current
    OdLinhaConfig(titulo, Modifier.clickable(role = Role.Button, onClickLabel = "Copiar") { copiarTexto(c, texto); toasts.mostrar("Senha copiada.") }) {
        Text(texto, style = OdTema.tipografia.ui.copy(fontFamily = FontFamily.Monospace), color = OdTema.cores.texto, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

// ------------------------------------------------------------------ Regex

@Composable
private fun TestadorRegex() {
    var padrao by rememberTextoSalvo("texto.regex.padrao", "\\d+")
    var texto by rememberTextoSalvo("texto.regex.texto", "Comprei 3 pães e 12 ovos por R$ 25,90.")
    var ignorarCaixa by rememberAjusteBool("texto.regex.caixa", false)
    var multilinha by rememberAjusteBool("texto.regex.multilinha", false)
    var substituir by rememberSaveable { mutableStateOf("") }
    val opcoes = buildSet {
        if (ignorarCaixa) add(RegexOption.IGNORE_CASE)
        if (multilinha) add(RegexOption.MULTILINE)
    }
    val regex = runCatching { Regex(padrao, opcoes) }
    val c = OdTema.cores
    FtColuna {
        FtCampo(padrao, { padrao = it }, "Expressão regular", erro = regex.exceptionOrNull()?.message?.lineSequence()?.firstOrNull()?.let { "Expressão inválida: $it" })
        FtCampo(texto, { texto = it }, "Texto de teste", linhas = 4)
        OdGrupoConfig(null) {
            FtLinhaMarcar("Ignorar maiúsculas e minúsculas", ignorarCaixa, { ignorarCaixa = it })
            FtLinhaMarcar("Multilinha (^ e $ em cada linha)", multilinha, { multilinha = it })
        }
        val r = regex.getOrNull() ?: return@FtColuna
        val achados = if (padrao.isEmpty()) emptyList() else runCatching { r.findAll(texto).take(500).filter { it.value.isNotEmpty() }.toList() }.getOrDefault(emptyList())
        FtPainel(titulo = if (achados.isEmpty()) "Nenhum trecho casa" else if (achados.size == 1) "1 trecho casa" else "${achados.size} trechos casam") {
            val anotado = buildAnnotatedString {
                var i = 0
                achados.forEach { m ->
                    append(texto.substring(i, m.range.first))
                    withStyle(SpanStyle(background = c.primaria.fundo, color = c.primaria.texto)) { append(m.value) }
                    i = m.range.last + 1
                }
                append(texto.substring(i.coerceAtMost(texto.length)))
            }
            Text(anotado, style = OdTema.tipografia.ui.copy(fontFamily = FontFamily.Monospace), color = c.texto)
        }
        if (achados.isNotEmpty()) OdGrupoConfig("Trechos") {
            achados.take(50).forEachIndexed { k, m ->
                val grupos = m.groupValues.drop(1).mapIndexed { g, v -> "grupo ${g + 1}: \"$v\"" }.joinToString(" · ")
                OdLinhaConfig("${k + 1}. \"${m.value}\"", descricao = "posição ${m.range.first}" + if (grupos.isNotEmpty()) " · $grupos" else "")
            }
        }
        FtCampo(substituir, { substituir = it }, "Substituir por (opcional; \$1 = grupo 1)")
        if (substituir.isNotEmpty()) runCatching { r.replace(texto, substituir) }.getOrNull()?.let { FtResultado("Texto com a substituição", it) }
        FtNota("Sintaxe do Java: \\d dígito, \\w letra ou número, \\s espaço, . qualquer caractere, * zero ou mais, + um ou mais, ? opcional, [abc] um destes, (…) grupo, ^ início e $ fim.")
    }
}

// ------------------------------------------------------------------ Contar e transformar

@Composable
private fun ContarTransformar() {
    var texto by rememberTextoSalvo("texto.contador.texto")
    FtColuna {
        FtCampo(texto, { texto = it }, "Texto", linhas = 5)
        FtInfos(null, listOf(
            "Caracteres" to Textos.caracteres(texto).toString(),
            "Sem espaços" to Textos.caracteres(texto.filterNot { it.isWhitespace() }).toString(),
            "Palavras" to Textos.palavras(texto).toString(),
            "Linhas" to (if (texto.isEmpty()) 0 else texto.count { it == '\n' } + 1).toString(),
            "Frases" to Regex("[^.!?]+[.!?]+").findAll(texto).count().toString(),
            "Parágrafos" to texto.split(Regex("\\n\\s*\\n")).count { it.isNotBlank() }.toString(),
            "Tempo de leitura" to "${num(Textos.palavras(texto) / 200.0, 1)} min",
        ))
        OdGrupoConfig("Toque para copiar") {
            LinhaCopiar("MAIÚSCULAS", texto.uppercase())
            LinhaCopiar("minúsculas", texto.lowercase())
            LinhaCopiar("Primeira Letra Maiúscula", Textos.titulo(texto))
            LinhaCopiar("Como frase", Textos.frase(texto))
            LinhaCopiar("Sem acentos", Textos.semAcentos(texto))
            LinhaCopiar("Sem espaços sobrando", texto.trim().replace(Regex("[ \\t]+"), " ").replace(Regex("\\n{3,}"), "\n\n"))
            LinhaCopiar("Sem quebras de linha", texto.replace(Regex("\\s*\\n\\s*"), " ").trim())
        }
    }
}

// ------------------------------------------------------------------ Leitura em voz alta

@Composable
private fun LeituraEmVoz() {
    val ctx = LocalContext.current
    var texto by rememberTextoSalvo("texto.voz.texto", "Olá! Eu leio em voz alta o texto que você escrever ou colar aqui.")
    var velocidade by rememberAjusteFloat("texto.voz.velocidade", 1f)
    var tom by rememberAjusteFloat("texto.voz.tom", 1f)
    var pronto by remember { mutableStateOf<Boolean?>(null) }
    var falando by remember { mutableStateOf(false) }
    val tts = remember {
        val holder = arrayOfNulls<TextToSpeech>(1)
        holder[0] = TextToSpeech(ctx.applicationContext) { status ->
            val t = holder[0]
            pronto = status == TextToSpeech.SUCCESS && t != null && t.setLanguage(Locale.forLanguageTag("pt-BR")) >= TextToSpeech.LANG_AVAILABLE
        }
        holder[0]!!
    }
    DisposableEffect(Unit) {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) { falando = true }
            override fun onDone(id: String?) { if (id == "fim") falando = false }
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { falando = false }
            override fun onStop(id: String?, interrupted: Boolean) { falando = false }
        })
        onDispose { tts.stop(); tts.shutdown() }
    }
    fun falar() {
        tts.setSpeechRate(velocidade)
        tts.setPitch(tom)
        val max = TextToSpeech.getMaxSpeechInputLength().coerceAtMost(3900)
        // Textos longos vão em pedaços, quebrados no fim de frase quando dá.
        val pedacos = mutableListOf<String>()
        var resto = texto.trim()
        while (resto.length > max) {
            val corte = resto.lastIndexOfAny(charArrayOf('.', '!', '?', '\n'), max).takeIf { it > max / 2 } ?: resto.lastIndexOf(' ', max).takeIf { it > 0 } ?: max
            pedacos += resto.substring(0, corte + 1); resto = resto.substring(corte + 1)
        }
        if (resto.isNotBlank()) pedacos += resto
        pedacos.forEachIndexed { i, p -> tts.speak(p, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, if (i == pedacos.lastIndex) "fim" else "p$i") }
    }
    FtColuna {
        FtCampo(texto, { texto = it }, "Texto", linhas = 6)
        when (pronto) {
            null -> FtNota("Preparando o leitor de voz…")
            false -> FtNota("O leitor de voz do Android não tem português instalado. Instale em Configurações > Acessibilidade > Saída de texto para fala.")
            true -> FtBotaoMedir(falando, { if (it) falar() else { tts.stop(); falando = false } }, iniciar = "Ler em voz alta", parar = "Parar")
        }
        FtDeslizante("Velocidade", velocidade, { velocidade = (it * 10).toInt() / 10f }, 0.5f..2.5f, "${num(velocidade, 1)}×")
        FtDeslizante("Tom", tom, { tom = (it * 10).toInt() / 10f }, 0.5f..2f, "${num(tom, 1)}×")
        FtAvisoVolume()
        FtNota("Usa o leitor de voz nativo do Android, sem internet. Velocidade e tom valem a partir da próxima leitura.")
    }
}
