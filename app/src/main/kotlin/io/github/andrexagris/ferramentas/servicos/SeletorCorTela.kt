package io.github.andrexagris.ferramentas.servicos

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import io.github.andrexagris.ferramentas.R
import io.github.andrexagris.ferramentas.base.Canais
import io.github.andrexagris.ferramentas.base.intentAbrirApp
import io.github.andrexagris.ferramentas.ui.ferramentas.camera.nomeDaCor
import io.github.andrexagris.opendesign.OdTipografia
import io.github.andrexagris.opendesign.odCores
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Seletor de cor pela tela: um marcador que flutua sobre os outros apps (permissão "Sobrepor a outros apps") e a
 * captura de tela do Android (MediaProjection, com o consentimento do sistema a cada vez). Arraste o marcador; a
 * etiqueta mostra o HEX do pixel no centro dele. Tocar na etiqueta copia a cor e encerra.
 */
class ServicoSeletorCor : Service() {
    private var projecao: MediaProjection? = null
    private var tela: VirtualDisplay? = null
    private var leitor: ImageReader? = null
    private var linha: HandlerThread? = null
    private var marcador: View? = null
    private var etiqueta: LinearLayout? = null
    private val wm by lazy { getSystemService(WindowManager::class.java) }
    private val principal = Handler(Looper.getMainLooper())

    // Último quadro da tela, copiado em bloco (a tela parada não gera quadros novos); o pixel é lido só quando preciso.
    private class Quadro(val bytes: ByteArray, val passoLinha: Int, val passoPixel: Int)
    @Volatile private var quadro: Quadro? = null
    @Volatile private var largura = 0
    @Volatile private var altura = 0
    private var manipulador: Handler? = null
    private var corAtual = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACAO_PARAR) { encerrar(); return START_NOT_STICKY }
        // No Android 14+, startForeground (tipo mediaProjection) tem de vir antes de pegar a projeção.
        val ok = runCatching { ServiceCompat.startForeground(this, ID_NOTIFICACAO, notificacao(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION) }.isSuccess
        val codigo = intent?.getIntExtra(EXTRA_CODIGO, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val dados = intent?.getParcelableExtra<Intent>(EXTRA_DADOS)
        if (!ok || codigo != Activity.RESULT_OK || dados == null || !Settings.canDrawOverlays(this) || projecao != null) {
            if (projecao == null) encerrar()
            return START_NOT_STICKY
        }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        val p = runCatching { mpm.getMediaProjection(codigo, dados) }.getOrNull() ?: run { encerrar(); return START_NOT_STICKY }
        projecao = p
        val t = HandlerThread("seletor-cor").also { it.start() }
        linha = t
        val h = Handler(t.looper).also { manipulador = it }
        // O callback é obrigatório antes de criar a tela virtual (Android 14+); se a pessoa parar pelo sistema, encerra.
        p.registerCallback(object : MediaProjection.Callback() { override fun onStop() { principal.post { encerrar() } } }, h)
        val m = resources.displayMetrics
        // Tamanho real da tela (com barras), na orientação atual.
        val limites = wm.currentWindowMetrics.bounds
        largura = limites.width(); altura = limites.height()
        val r = ImageReader.newInstance(largura, altura, PixelFormat.RGBA_8888, 2)
        leitor = r
        r.setOnImageAvailableListener({ ir ->
            val img = runCatching { ir.acquireLatestImage() }.getOrNull() ?: return@setOnImageAvailableListener
            try {
                val plano = img.planes[0]
                val buf = plano.buffer
                val atual = quadro
                val destino = atual?.bytes?.takeIf { it.size == buf.remaining() } ?: ByteArray(buf.remaining())
                buf.get(destino)
                quadro = Quadro(destino, plano.rowStride, plano.pixelStride)
                largura = img.width; altura = img.height
            } catch (_: IllegalStateException) {
                return@setOnImageAvailableListener // leitor fechado no meio do quadro: está encerrando
            } finally { runCatching { img.close() } }
            principal.post { atualizar() }
        }, h)
        tela = runCatching { p.createVirtualDisplay("seletor-cor", largura, altura, m.densityDpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, r.surface, null, h) }.getOrNull()
        if (tela == null) { encerrar(); return START_NOT_STICKY }
        mostrarSobreposicao()
        ativo.value = true
        return START_NOT_STICKY
    }

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    /** Marcador (anel com o miolo vazado, para a captura ver o pixel de baixo) e etiqueta com amostra e HEX. */
    @SuppressLint("ClickableViewAccessibility", "SetTextI18n")
    private fun mostrarSobreposicao() {
        val cores = odCores()
        val tipo = OdTipografia()
        val lado = dp(56f).toInt()
        val anelCor = cores.primaria.cor.toArgb()
        val contorno = cores.fundo.toArgb()
        val v = object : View(this) {
            private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
            override fun onDraw(canvas: Canvas) {
                val cx = width / 2f; val cy = height / 2f
                // Contorno escuro por baixo para o marcador aparecer em fundo claro e escuro.
                p.color = contorno; p.strokeWidth = dp(5f)
                canvas.drawCircle(cx, cy, dp(18f), p)
                p.color = anelCor; p.strokeWidth = dp(2.5f)
                canvas.drawCircle(cx, cy, dp(18f), p)
                val vao = dp(5f); val fim = dp(14f)
                p.strokeWidth = dp(1.5f)
                canvas.drawLine(cx - fim, cy, cx - vao, cy, p); canvas.drawLine(cx + vao, cy, cx + fim, cy, p)
                canvas.drawLine(cx, cy - fim, cx, cy - vao, p); canvas.drawLine(cx, cy + vao, cx, cy + fim, p)
            }
        }
        v.contentDescription = "Marcador do seletor de cor. Arraste até a cor."
        val pm = parametros(lado, lado).apply { x = largura / 2 - lado / 2; y = altura / 2 - lado / 2 }
        var inicioX = 0f; var inicioY = 0f; var px0 = 0; var py0 = 0
        v.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { inicioX = e.rawX; inicioY = e.rawY; px0 = pm.x; py0 = pm.y }
                MotionEvent.ACTION_MOVE -> {
                    pm.x = (px0 + (e.rawX - inicioX)).toInt().coerceIn(-lado / 2, largura - lado / 2)
                    pm.y = (py0 + (e.rawY - inicioY)).toInt().coerceIn(-lado / 2, altura - lado / 2)
                    runCatching { wm.updateViewLayout(v, pm) }
                    atualizar()
                }
            }
            true
        }
        // Etiqueta: amostra, HEX e "toque para copiar".
        val fundoEtiqueta = GradientDrawable().apply { setColor(cores.superficie.toArgb()); cornerRadius = dp(12f); setStroke(dp(1f).toInt(), cores.borda.toArgb()) }
        val amostra = View(this).apply { background = GradientDrawable().apply { cornerRadius = dp(6f); setStroke(dp(1f).toInt(), cores.borda.toArgb()) } }
        val texto = TextView(this).apply {
            setTextColor(cores.texto.toArgb()); setTextSize(TypedValue.COMPLEX_UNIT_SP, tipo.uiMedio.fontSize.value)
            setPadding(dp(10f).toInt(), 0, 0, 0)
        }
        val e = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = fundoEtiqueta
            setPadding(dp(12f).toInt(), dp(8f).toInt(), dp(14f).toInt(), dp(8f).toInt())
            minimumHeight = dp(48f).toInt()
            addView(amostra, LinearLayout.LayoutParams(dp(28f).toInt(), dp(28f).toInt()))
            addView(texto)
            setOnClickListener { copiarEEncerrar() }
            tag = texto
            amostra.tag = "amostra"
        }
        etiqueta = e
        wm.addView(v, pm)
        wm.addView(e, parametros(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(56f).toInt() })
        marcador = v
        atualizar()
    }

    private fun parametros(w: Int, h: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.START }

    /** Lê o pixel no centro do marcador e atualiza a etiqueta. */
    @SuppressLint("SetTextI18n")
    private fun atualizar() {
        val v = marcador ?: return
        val e = etiqueta ?: return
        val pm = v.layoutParams as? WindowManager.LayoutParams ?: return
        val q = quadro
        val texto = e.tag as TextView
        val amostra = (0 until e.childCount).map { e.getChildAt(it) }.first { it.tag == "amostra" }
        if (q == null) { texto.text = "Arraste o marcador"; return }
        val cx = (pm.x + v.width / 2).coerceIn(0, largura - 1)
        val cy = (pm.y + v.height / 2).coerceIn(0, altura - 1)
        val i = cy * q.passoLinha + cx * q.passoPixel
        if (i + 2 >= q.bytes.size) return
        val rgb = ((q.bytes[i].toInt() and 255) shl 16) or ((q.bytes[i + 1].toInt() and 255) shl 8) or (q.bytes[i + 2].toInt() and 255)
        corAtual = rgb
        val r = rgb shr 16 and 255; val g = rgb shr 8 and 255; val b = rgb and 255
        (amostra.background as GradientDrawable).setColor(0xFF000000.toInt() or rgb)
        texto.text = "#%02X%02X%02X · %s\nToque para copiar e sair".format(r, g, b, nomeDaCor(r, g, b))
        e.contentDescription = "Cor ${nomeDaCor(r, g, b)}, %02X %02X %02X. Toque para copiar e sair.".format(r, g, b)
    }

    private fun copiarEEncerrar() {
        val hex = "#%06X".format(corAtual and 0xFFFFFF)
        getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Cor", hex))
        ultimaCor.value = hex
        Toast.makeText(this, "$hex copiado.", Toast.LENGTH_SHORT).show()
        encerrar()
    }

    private fun notificacao(): Notification = NotificationCompat.Builder(this, Canais.MEDICOES)
        .setSmallIcon(R.drawable.ic_notificacao).setContentTitle("Seletor de cor na tela")
        .setContentText("Arraste o marcador; toque na etiqueta para copiar a cor.")
        .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(intentAbrirApp("camera.cores"))
        .addAction(0, "Parar", PendingIntent.getService(this, 3, Intent(this, ServicoSeletorCor::class.java).setAction(ACAO_PARAR), PendingIntent.FLAG_IMMUTABLE))
        .build()

    private fun encerrar() {
        marcador?.let { runCatching { wm.removeView(it) } }; marcador = null
        etiqueta?.let { runCatching { wm.removeView(it) } }; etiqueta = null
        runCatching { tela?.release() }; tela = null
        runCatching { projecao?.stop() }; projecao = null
        // O leitor fecha na própria thread, depois de qualquer quadro em andamento.
        val r = leitor; leitor = null
        val h = manipulador; manipulador = null
        if (r != null) { if (h == null || !h.post { runCatching { r.close() } }) runCatching { r.close() } }
        linha?.quitSafely(); linha = null
        quadro = null
        ativo.value = false
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (projecao != null || marcador != null) encerrar()
        super.onDestroy()
    }

    companion object {
        private const val ID_NOTIFICACAO = 204
        private const val ACAO_PARAR = "parar"
        private const val EXTRA_CODIGO = "codigo"
        private const val EXTRA_DADOS = "dados"
        private val ativo = MutableStateFlow(false)
        val estaAtivo: StateFlow<Boolean> get() = ativo
        /** A última cor copiada pela etiqueta (a tela do app mostra ao voltar). */
        val ultimaCor = MutableStateFlow<String?>(null)

        /** Chame com o resultado do pedido de captura de tela (com o app na frente). */
        fun iniciar(c: Context, codigo: Int, dados: Intent) {
            c.startForegroundService(Intent(c, ServicoSeletorCor::class.java).putExtra(EXTRA_CODIGO, codigo).putExtra(EXTRA_DADOS, dados))
        }

        fun parar(c: Context) { runCatching { c.startService(Intent(c, ServicoSeletorCor::class.java).setAction(ACAO_PARAR)) } }
    }
}
