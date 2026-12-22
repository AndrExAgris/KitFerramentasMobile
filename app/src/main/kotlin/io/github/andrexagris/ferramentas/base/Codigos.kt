package io.github.andrexagris.ferramentas.base

import androidx.core.graphics.scale
import android.graphics.Bitmap
import androidx.camera.core.ImageProxy
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.MultiFormatWriter
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.Result
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

/** Gera um código (QR, EAN, Code 128…) como bitmap preto no branco, com margem. */
fun gerarCodigo(texto: String, formato: BarcodeFormat = BarcodeFormat.QR_CODE, largura: Int = 800, altura: Int = largura): Bitmap {
    val dicas = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8", EncodeHintType.MARGIN to 2) +
        if (formato == BarcodeFormat.QR_CODE) mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M) else emptyMap()
    val m = MultiFormatWriter().encode(texto, formato, largura, altura, dicas)
    val px = IntArray(m.width * m.height) { i -> if (m.get(i % m.width, i / m.width)) 0xFF000000.toInt() else 0xFFFFFFFF.toInt() }
    return Bitmap.createBitmap(px, m.width, m.height, Bitmap.Config.ARGB_8888)
}

/** Texto do QR de Wi-Fi que câmeras e o Android entendem. */
fun textoQrWifi(ssid: String, senha: String, seguranca: String, oculta: Boolean): String {
    fun esc(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace(":", "\\:").replace("\"", "\\\"")
    return "WIFI:T:$seguranca;S:${esc(ssid)};" + (if (seguranca != "nopass") "P:${esc(senha)};" else "") + "H:$oculta;;"
}

private val leitor = MultiFormatReader().apply {
    setHints(mapOf(DecodeHintType.TRY_HARDER to true, DecodeHintType.POSSIBLE_FORMATS to BarcodeFormat.entries.toList()))
}

/** Procura um código num quadro da câmera (plano Y). null se não achar. */
fun lerCodigo(img: ImageProxy): Result? {
    val p = img.planes[0]
    val buf = p.buffer
    val dados = ByteArray(buf.remaining()).also { buf.get(it) }
    val fonte = PlanarYUVLuminanceSource(dados, p.rowStride, img.height, 0, 0, img.width, img.height, false)
    return synchronized(leitor) {
        runCatching { leitor.decodeWithState(BinaryBitmap(HybridBinarizer(fonte))) }.recoverCatching {
            leitor.decodeWithState(BinaryBitmap(HybridBinarizer(fonte.invert())))
        }.getOrNull().also { leitor.reset() }
    }
}

fun nomeFormato(f: BarcodeFormat): String = when (f) {
    BarcodeFormat.QR_CODE -> "QR Code"; BarcodeFormat.EAN_13 -> "EAN-13"; BarcodeFormat.EAN_8 -> "EAN-8"; BarcodeFormat.CODE_128 -> "Code 128"
    BarcodeFormat.CODE_39 -> "Code 39"; BarcodeFormat.UPC_A -> "UPC-A"; BarcodeFormat.UPC_E -> "UPC-E"; BarcodeFormat.DATA_MATRIX -> "Data Matrix"
    BarcodeFormat.PDF_417 -> "PDF417"; BarcodeFormat.AZTEC -> "Aztec"; BarcodeFormat.ITF -> "ITF"; BarcodeFormat.CODABAR -> "Codabar"
    else -> f.name
}

/** Procura um código numa imagem (foto da galeria, captura de tela). Reduz imagens grandes antes. */
fun lerCodigo(bmp: Bitmap): Result? {
    val maior = maxOf(bmp.width, bmp.height)
    val b = if (maior > 2000) bmp.scale(bmp.width * 2000 / maior, bmp.height * 2000 / maior) else bmp
    val px = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
    val fonte = com.google.zxing.RGBLuminanceSource(b.width, b.height, px)
    return synchronized(leitor) {
        runCatching { leitor.decodeWithState(BinaryBitmap(HybridBinarizer(fonte))) }
            .recoverCatching { leitor.decodeWithState(BinaryBitmap(com.google.zxing.common.GlobalHistogramBinarizer(fonte))) }
            .recoverCatching { leitor.decodeWithState(BinaryBitmap(HybridBinarizer(fonte.invert()))) }
            .getOrNull().also { leitor.reset() }
    }
}

/** Formatos que o gerador sabe criar, com o que cada um aceita. */
enum class FormatoGerado(val zxing: BarcodeFormat, val nome: String, val aceita: String, val quadrado: Boolean) {
    Qr(BarcodeFormat.QR_CODE, "QR Code", "Qualquer texto ou endereço, até uns 2 mil caracteres.", true),
    DataMatrix(BarcodeFormat.DATA_MATRIX, "Data Matrix", "Qualquer texto curto; usado em peças e remédios.", true),
    Aztec(BarcodeFormat.AZTEC, "Aztec", "Qualquer texto; usado em passagens.", true),
    Pdf417(BarcodeFormat.PDF_417, "PDF417", "Qualquer texto; usado em documentos e boletos de embarque.", false),
    Code128(BarcodeFormat.CODE_128, "Code 128", "Letras sem acento, números e símbolos comuns; usado em etiquetas e logística.", false),
    Code39(BarcodeFormat.CODE_39, "Code 39", "Letras maiúsculas, números, espaço e - . \$ / + %.", false),
    Code93(BarcodeFormat.CODE_93, "Code 93", "Letras maiúsculas, números, espaço e - . \$ / + %.", false),
    Ean13(BarcodeFormat.EAN_13, "EAN-13", "12 dígitos (o 13º, verificador, é calculado) ou 13 com o verificador certo. Produtos no Brasil começam com 789.", false),
    Ean8(BarcodeFormat.EAN_8, "EAN-8", "7 dígitos (o verificador é calculado) ou 8.", false),
    UpcA(BarcodeFormat.UPC_A, "UPC-A", "11 dígitos (o verificador é calculado) ou 12.", false),
    UpcE(BarcodeFormat.UPC_E, "UPC-E", "7 dígitos começando com 0 ou 1 (ou 8 com o verificador).", false),
    Itf(BarcodeFormat.ITF, "ITF", "Só dígitos, em quantidade par; usado em caixas de transporte.", false),
    Codabar(BarcodeFormat.CODABAR, "Codabar", "Dígitos e - \$ : / . +; pode começar e terminar com A, B, C ou D.", false),
}

/** Dígito verificador de EAN-13, EAN-8 e UPC-A (pesos 3 e 1 a partir da direita). */
fun digitoVerificadorEan(semDigito: String): Int {
    val soma = semDigito.reversed().mapIndexed { i, ch -> (ch - '0') * if (i % 2 == 0) 3 else 1 }.sum()
    return (10 - soma % 10) % 10
}

/** O texto completo que vai no código (com o verificador nos formatos numéricos), ou null se não serve. */
fun conteudoCodigo(texto: String, f: FormatoGerado): String? {
    val t = texto.trim()
    fun numerico(curto: Int): String? {
        if (!t.all { it.isDigit() }) return null
        return when (t.length) {
            curto -> t + digitoVerificadorEan(t)
            curto + 1 -> t.takeIf { digitoVerificadorEan(t.dropLast(1)) == t.last() - '0' }
            else -> null
        }
    }
    return when (f) {
        FormatoGerado.Ean13 -> numerico(12)
        FormatoGerado.Ean8 -> numerico(7)
        FormatoGerado.UpcA -> numerico(11)
        FormatoGerado.UpcE -> t.takeIf { it.all(Char::isDigit) && (it.length == 7 || it.length == 8) && (it[0] == '0' || it[0] == '1') }
        FormatoGerado.Itf -> t.takeIf { it.isNotEmpty() && it.all(Char::isDigit) && it.length % 2 == 0 }
        FormatoGerado.Code39, FormatoGerado.Code93 -> t.uppercase().takeIf { s -> s.isNotEmpty() && s.all { it in 'A'..'Z' || it.isDigit() || it in " -.\$/+%" } }
        FormatoGerado.Codabar -> t.uppercase().takeIf { s -> s.isNotEmpty() && s.all { it.isDigit() || it in "-\$:/.+ABCD" } }
        FormatoGerado.Code128 -> t.takeIf { s -> s.isNotEmpty() && s.all { it.code in 32..126 } }
        else -> t.takeIf { it.isNotEmpty() }
    }
}
