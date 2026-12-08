package io.github.andrexagris.ferramentas.logica

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Calculadora (a mesma do Assistente de Tabuleiro): soma, subtração, multiplicação, divisão, divisão arredondando para baixo, potência,
 * raiz, parênteses e porcentagem.
 *
 * Símbolos aceitos: + − × ÷ ⌊÷⌋ ^ √ ( ) % e também - * / // para quem digita.
 * Precedência: parênteses; √ e potência (à direita); × ÷ ⌊÷⌋; + −.
 * Porcentagem como nas calculadoras de bolso: "200 + 10%" = 220, "200 × 10%" = 20, "10%" sozinho = 0,1.
 */
object Calculadora {
    class ErroConta(mensagem: String) : Exception(mensagem)

    private sealed interface Simbolo
    private data class Num(val v: Double) : Simbolo
    private data class Op(val s: String) : Simbolo

    fun calcular(expressao: String): Double {
        val t = tokens(expressao)
        if (t.isEmpty()) throw ErroConta("Conta vazia")
        val p = Analisador(t)
        val v = p.soma()
        if (!p.fim()) throw ErroConta("Conta incompleta")
        if (v.isNaN() || v.isInfinite()) throw ErroConta("Resultado indefinido")
        return v
    }

    /** Resultado como texto (vírgula decimal, até 10 algarismos significativos, sem zeros sobrando). */
    fun formatar(v: Double): String {
        if (v == floor(v) && kotlin.math.abs(v) < 1e15) return BigDecimal(v).toBigInteger().toString().replace("-", "−")
        val bd = BigDecimal(v).round(MathContext(10, RoundingMode.HALF_UP)).stripTrailingZeros()
        return bd.toPlainString().replace('.', ',').replace("-", "−")
    }

    private fun tokens(e: String): List<Simbolo> {
        val r = mutableListOf<Simbolo>()
        var i = 0
        val s = e.replace("⌊÷⌋", "\u0001").replace("//", "\u0001").replace('−', '-').replace('*', '×').replace('/', '÷').replace(" ", "")
        while (i < s.length) {
            val ch = s[i]
            when {
                ch.isDigit() || ch == ',' || ch == '.' -> {
                    val ini = i
                    while (i < s.length && (s[i].isDigit() || s[i] == ',' || s[i] == '.')) i++
                    val txt = s.substring(ini, i).replace(',', '.')
                    r += Num(txt.toDoubleOrNull() ?: throw ErroConta("Número inválido: ${s.substring(ini, i)}"))
                    continue
                }
                ch == '\u0001' -> r += Op("⌊÷⌋")
                ch in "+-×÷^√()%" -> r += Op(ch.toString())
                else -> throw ErroConta("Símbolo desconhecido: $ch")
            }
            i++
        }
        return r
    }

    private class Analisador(val t: List<Simbolo>) {
        var i = 0
        fun fim() = i >= t.size
        fun olhar(): Simbolo? = t.getOrNull(i)
        fun eOp(s: String) = (olhar() as? Op)?.s == s

        // soma := produto (('+'|'-') produto ['%'])*
        fun soma(): Double {
            var v = produto()
            while (eOp("+") || eOp("-")) {
                val op = (t[i++] as Op).s
                var d = produto(porcentoNaSoma = true)
                if (porcento) { d = v * d / 100; porcento = false }
                v = if (op == "+") v + d else v - d
            }
            return v
        }

        var porcento = false

        // produto := potencia (('×'|'÷'|'⌊÷⌋') potencia)*
        fun produto(porcentoNaSoma: Boolean = false): Double {
            var v = unario()
            if (eOp("%")) {
                i++
                if (porcentoNaSoma && !(eOp("×") || eOp("÷") || eOp("⌊÷⌋"))) { porcento = true; return v }
                v /= 100
            }
            while (eOp("×") || eOp("÷") || eOp("⌊÷⌋")) {
                val op = (t[i++] as Op).s
                var d = unario()
                if (eOp("%")) { i++; d /= 100 }
                v = when (op) {
                    "×" -> v * d
                    "÷" -> { if (d == 0.0) throw ErroConta("Divisão por zero"); v / d }
                    else -> { if (d == 0.0) throw ErroConta("Divisão por zero"); floor(v / d) }
                }
            }
            return v
        }

        // unario := '-' unario | potencia
        fun unario(): Double = if (eOp("-")) { i++; -unario() } else if (eOp("+")) { i++; unario() } else potencia()

        // potencia := raiz ('^' unario)?   (à direita: 2^3^2 = 2^9)
        fun potencia(): Double {
            val base = raiz()
            if (eOp("^")) { i++; return base.pow(unario()) }
            return base
        }

        // raiz := '√' raiz | primario
        fun raiz(): Double {
            if (eOp("√")) {
                i++
                val v = raiz()
                if (v < 0) throw ErroConta("Raiz de número negativo")
                return sqrt(v)
            }
            return primario()
        }

        fun primario(): Double {
            val s = olhar() ?: throw ErroConta("Conta incompleta")
            i++
            return when {
                s is Num -> s.v
                s is Op && s.s == "(" -> {
                    val v = soma()
                    if (eOp(")")) i++ // parêntese não fechado no fim conta como fechado
                    else if (!fim()) throw ErroConta("Falta fechar o parêntese")
                    v
                }
                else -> throw ErroConta("Conta incompleta")
            }
        }
    }
}
