package io.github.andrexagris.ferramentas.logica

import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sqrt

/** Contas pequenas: estatística de uma lista, formas, IMC, energia do exercício e medidas de cozinha. Código puro, testado. */
object Contas {
    // ------------------------------------------------------------------ Lista de números

    /**
     * Números de um texto livre: separados por espaço, ponto e vírgula, quebra de linha ou vírgula seguida de
     * espaço. A vírgula sem espaço é decimal ("1,5"); o ponto também ("1.5").
     */
    fun lerNumeros(texto: String): List<Double> =
        texto.split(Regex(";|\\n|\\s+|,(?=\\s)|,$")).map { it.trim().trimEnd(',') }.filter { it.isNotEmpty() }
            .mapNotNull { it.replace(',', '.').toDoubleOrNull() }

    data class Resumo(
        val n: Int, val soma: Double, val media: Double, val mediana: Double, val modas: List<Double>,
        val minimo: Double, val maximo: Double, val desvioAmostral: Double?, val desvioPopulacional: Double,
    ) {
        val amplitude: Double get() = maximo - minimo
    }

    fun resumo(x: List<Double>): Resumo? {
        if (x.isEmpty()) return null
        val o = x.sorted()
        val n = o.size
        val media = o.sum() / n
        val mediana = if (n % 2 == 1) o[n / 2] else (o[n / 2 - 1] + o[n / 2]) / 2
        val contagem = o.groupingBy { it }.eachCount()
        val maior = contagem.values.max()
        // Sem repetição não há moda (todos aparecem uma vez).
        val modas = if (maior == 1) emptyList() else contagem.filterValues { it == maior }.keys.sorted()
        val ss = o.sumOf { (it - media).pow(2) }
        return Resumo(n, o.sum(), media, mediana, modas, o.first(), o.last(), if (n > 1) sqrt(ss / (n - 1)) else null, sqrt(ss / n))
    }

    // ------------------------------------------------------------------ Formas

    data class Campo(val id: String, val rotulo: String)

    /** Forma com os campos de entrada e a conta de área e perímetro (null quando a medida não forma a figura). */
    class Forma(val nome: String, val campos: List<Campo>, val nota: String? = null, val calcular: (Map<String, Double>) -> Pair<Double, Double>?)

    val formas: List<Forma> = listOf(
        Forma("Quadrado", listOf(Campo("l", "Lado"))) { v -> v.getValue("l").let { it * it to 4 * it } },
        Forma("Retângulo", listOf(Campo("b", "Base"), Campo("h", "Altura"))) { v -> (v.getValue("b") * v.getValue("h")) to 2 * (v.getValue("b") + v.getValue("h")) },
        Forma("Círculo", listOf(Campo("r", "Raio"))) { v -> v.getValue("r").let { PI * it * it to 2 * PI * it } },
        Forma("Triângulo (3 lados)", listOf(Campo("a", "Lado a"), Campo("b", "Lado b"), Campo("c", "Lado c")), "Área pela fórmula de Herão. Cada lado precisa ser menor que a soma dos outros dois.") { v ->
            val a = v.getValue("a"); val b = v.getValue("b"); val c = v.getValue("c")
            if (a + b <= c || a + c <= b || b + c <= a) null
            else { val s = (a + b + c) / 2; sqrt(s * (s - a) * (s - b) * (s - c)) to a + b + c }
        },
        Forma("Triângulo retângulo", listOf(Campo("a", "Cateto a"), Campo("b", "Cateto b"))) { v ->
            val a = v.getValue("a"); val b = v.getValue("b"); a * b / 2 to a + b + sqrt(a * a + b * b)
        },
        Forma("Trapézio", listOf(Campo("B", "Base maior"), Campo("b", "Base menor"), Campo("h", "Altura"), Campo("l1", "Lado 1"), Campo("l2", "Lado 2"))) { v ->
            (v.getValue("B") + v.getValue("b")) * v.getValue("h") / 2 to v.getValue("B") + v.getValue("b") + v.getValue("l1") + v.getValue("l2")
        },
        Forma("Losango", listOf(Campo("D", "Diagonal maior"), Campo("d", "Diagonal menor"))) { v ->
            val D = v.getValue("D"); val d = v.getValue("d"); D * d / 2 to 4 * sqrt((D / 2).pow(2) + (d / 2).pow(2))
        },
        Forma("Paralelogramo", listOf(Campo("b", "Base"), Campo("h", "Altura"), Campo("l", "Lado inclinado"))) { v ->
            v.getValue("b") * v.getValue("h") to 2 * (v.getValue("b") + v.getValue("l"))
        },
        Forma("Hexágono regular", listOf(Campo("l", "Lado"))) { v -> v.getValue("l").let { 3 * sqrt(3.0) / 2 * it * it to 6 * it } },
        Forma("Elipse", listOf(Campo("a", "Semieixo maior"), Campo("b", "Semieixo menor")), "Perímetro pela aproximação de Ramanujan (erro muito pequeno).") { v ->
            val a = v.getValue("a"); val b = v.getValue("b")
            val h = (a - b).pow(2) / (a + b).pow(2)
            PI * a * b to PI * (a + b) * (1 + 3 * h / (10 + sqrt(4 - 3 * h)))
        },
        Forma("Setor circular", listOf(Campo("r", "Raio"), Campo("g", "Ângulo (graus)"))) { v ->
            val r = v.getValue("r"); val ang = v.getValue("g") * PI / 180
            r * r * ang / 2 to 2 * r + r * ang
        },
    )

    // ------------------------------------------------------------------ IMC

    data class FaixaImc(val ate: Double, val nome: String)

    /** Faixas da OMS para adultos (iguais para homens e mulheres). */
    val faixasImc = listOf(
        FaixaImc(18.5, "Abaixo do peso"), FaixaImc(25.0, "Peso normal"), FaixaImc(30.0, "Sobrepeso"),
        FaixaImc(35.0, "Obesidade grau I"), FaixaImc(40.0, "Obesidade grau II"), FaixaImc(Double.MAX_VALUE, "Obesidade grau III"),
    )

    fun imc(pesoKg: Double, alturaM: Double): Double = pesoKg / (alturaM * alturaM)

    fun faixaImc(imc: Double): FaixaImc = faixasImc.first { imc < it.ate }

    /** Peso para ficar entre 18,5 e 24,9 nessa altura. */
    fun pesoNormal(alturaM: Double): ClosedFloatingPointRange<Double> = 18.5 * alturaM * alturaM..24.9 * alturaM * alturaM

    // ------------------------------------------------------------------ Energia do exercício

    const val G = 9.80665
    const val JOULES_POR_KCAL = 4184.0

    /**
     * Exercício: fração do peso do corpo que sobe a cada repetição e de onde vem o deslocamento (que fração do
     * comprimento informado o centro de massa percorre).
     */
    data class Exercicio(val id: String, val nome: String, val fracaoPeso: Double, val medida: String, val fracaoMedida: Double, val explicacao: String)

    val exercicios = listOf(
        Exercicio("barra", "Barra fixa", 1.0, "Comprimento do braço (ombro ao punho)", 0.9,
            "O corpo inteiro sobe quase o comprimento do braço: dos braços esticados até o queixo na barra."),
        Exercicio("flexao", "Flexão de braço", 0.64, "Comprimento do braço (ombro ao punho)", 0.75,
            "Nas mãos fica cerca de 64% do peso; o peito desce até perto do chão."),
        Exercicio("agachamento", "Agachamento", 0.86, "Comprimento da perna (quadril ao chão)", 0.45,
            "Sobe quase todo o corpo (tirando as canelas e os pés); o quadril desce perto de metade da perna."),
        Exercicio("paralela", "Paralelas (mergulho)", 0.95, "Comprimento do braço (ombro ao punho)", 0.5,
            "Quase todo o corpo sobe cerca de metade do comprimento do braço."),
        Exercicio("panturrilha", "Elevação de panturrilha", 1.0, "Comprimento do pé", 0.35,
            "O corpo todo sobe o quanto o calcanhar sai do chão, perto de um terço do pé."),
        Exercicio("degrau", "Subir degrau", 1.0, "Altura do degrau", 1.0, "O corpo todo sobe a altura do degrau a cada subida."),
    )

    /** Eficiência mecânica típica do músculo humano (cerca de 20 a 25%; usamos 22%). */
    const val EFICIENCIA = 0.22

    data class Energia(val trabalhoJ: Double, val gastoKcal: Double)

    /**
     * Trabalho de subir: m × g × h por repetição, com h = medida × fração do exercício e m = peso × fração do peso.
     * A descida também custa (frear), estimada em 1/3 da subida. Gasto do corpo = trabalho ÷ eficiência.
     */
    fun energia(e: Exercicio, pesoKg: Double, medidaM: Double, repeticoes: Int, cargaKg: Double = 0.0, descida: Double = 1.0 / 3, eficiencia: Double = EFICIENCIA): Energia {
        val massa = pesoKg * e.fracaoPeso + cargaKg
        val h = medidaM * e.fracaoMedida
        val trabalho = massa * G * h * repeticoes * (1 + descida)
        return Energia(trabalho, trabalho / eficiencia / JOULES_POR_KCAL)
    }

    // ------------------------------------------------------------------ Cozinha

    /** Medida de cozinha em mL (padrão brasileiro: xícara 240 mL, colher de sopa 15 mL, colher de chá 5 mL, gota 0,05 mL). */
    data class Medida(val nome: String, val ml: Double, val plural: String = nome + "s")

    val medidasCozinha = listOf(
        Medida("xícara", 240.0, "xícaras"),
        Medida("copo americano", 190.0, "copos americanos"),
        Medida("colher de sopa", 15.0, "colheres de sopa"),
        Medida("colher de sobremesa", 10.0, "colheres de sobremesa"),
        Medida("colher de chá", 5.0, "colheres de chá"),
        Medida("colher de café", 2.5, "colheres de café"),
        Medida("gota", 0.05, "gotas"),
        Medida("mL", 1.0, "mL"),
        Medida("litro", 1000.0, "litros"),
        Medida("g (água)", 1.0, "g (água)"),
    )

    /** Densidade aproximada (g/mL) de ingredientes comuns, para converter volume em peso. */
    val densidades = listOf(
        "Água, leite, suco" to 1.0,
        "Óleo, azeite" to 0.92,
        "Mel" to 1.42,
        "Açúcar refinado" to 0.85,
        "Farinha de trigo" to 0.53,
        "Arroz cru" to 0.85,
        "Manteiga" to 0.96,
        "Sal refinado" to 1.2,
        "Chocolate em pó" to 0.45,
    )
}
