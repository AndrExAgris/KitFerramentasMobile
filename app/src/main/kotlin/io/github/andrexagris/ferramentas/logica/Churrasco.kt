package io.github.andrexagris.ferramentas.logica

import kotlin.math.ceil

/**
 * Calculadora de churrasco. Referências das calculadoras da internet (Receiteria, TudoGostoso, Omni): cerca de
 * 450 g de carne por homem, 350 g por mulher e 200 g por criança num churrasco de até 4 horas, e uns 25% a mais
 * acima disso; 2 pães de alho por adulto; 1 kg de carvão por quilo de carne. Bebida alcoólica só para adultos.
 * O total de carne é dividido entre as carnes escolhidas pelo peso de cada uma (cortes de boi pesam mais que
 * asinha e coração). Código puro, testado.
 */
object Churrasco {
    enum class Animal(val nome: String) { Boi("Boi"), Porco("Porco"), Frango("Frango"), Outros("Outros") }

    enum class Unidade { Kg, Unidade, Litro, Pacote }

    data class Carne(val id: String, val nome: String, val animal: Animal)

    /**
     * Item com quantidade por pessoa. porHomem, porMulher e porCrianca na unidade do item. embalagem: tamanho da
     * unidade de compra (ex.: lata de 350 mL = 0,35 L), para dizer "x latas".
     */
    data class Item(
        val id: String, val nome: String, val unidade: Unidade,
        val porHomem: Double, val porMulher: Double, val porCrianca: Double,
        val embalagem: Pair<Double, String>? = null,
    )

    val carnes = listOf(
        Carne("picanha", "Picanha", Animal.Boi),
        Carne("alcatra", "Alcatra", Animal.Boi),
        Carne("contrafile", "Contrafilé", Animal.Boi),
        Carne("maminha", "Maminha", Animal.Boi),
        Carne("fraldinha", "Fraldinha", Animal.Boi),
        Carne("cupim", "Cupim", Animal.Boi),
        Carne("costela", "Costela", Animal.Boi),
        Carne("linguica-porco", "Linguiça toscana", Animal.Porco),
        Carne("costelinha", "Costelinha de porco", Animal.Porco),
        Carne("lombo", "Lombo", Animal.Porco),
        Carne("panceta", "Panceta", Animal.Porco),
        Carne("linguica-frango", "Linguiça de frango", Animal.Frango),
        Carne("asinha", "Asinha", Animal.Frango),
        Carne("coxinha-asa", "Coxinha da asa", Animal.Frango),
        Carne("sobrecoxa", "Coxa e sobrecoxa", Animal.Frango),
        Carne("coracao", "Coração de frango", Animal.Frango),
        Carne("cordeiro", "Paleta de cordeiro", Animal.Outros),
        Carne("peixe", "Peixe (tilápia, salmão)", Animal.Outros),
    )

    val acompanhamentos = listOf(
        Item("pao-frances", "Pão francês", Unidade.Unidade, 1.0, 1.0, 0.5),
        Item("pao-alho", "Pão de alho", Unidade.Unidade, 2.0, 2.0, 1.0),
        Item("queijo", "Queijo coalho (espeto)", Unidade.Unidade, 1.0, 1.0, 0.5),
        Item("arroz", "Arroz (cru)", Unidade.Kg, 0.06, 0.05, 0.03),
        Item("farofa", "Farofa pronta", Unidade.Kg, 0.05, 0.04, 0.02),
        Item("vinagrete", "Vinagrete (tomate e cebola)", Unidade.Kg, 0.1, 0.1, 0.05),
        Item("maionese", "Maionese de batata (batata)", Unidade.Kg, 0.12, 0.1, 0.06),
        Item("salada", "Salada verde (alface)", Unidade.Unidade, 0.1, 0.12, 0.05),
        Item("mandioca", "Mandioca", Unidade.Kg, 0.1, 0.08, 0.05),
        Item("abacaxi", "Abacaxi com canela", Unidade.Unidade, 0.12, 0.12, 0.1),
    )

    val bebidas = listOf(
        Item("cerveja", "Cerveja", Unidade.Litro, 1.6, 1.0, 0.0, 0.35 to "lata de 350 mL"),
        Item("refrigerante", "Refrigerante", Unidade.Litro, 0.6, 0.6, 0.8, 2.0 to "garrafa de 2 L"),
        Item("suco", "Suco", Unidade.Litro, 0.3, 0.4, 0.5, 1.0 to "caixa de 1 L"),
        Item("agua", "Água", Unidade.Litro, 0.5, 0.5, 0.4, 1.5 to "garrafa de 1,5 L"),
        Item("caipirinha", "Cachaça (caipirinha)", Unidade.Litro, 0.1, 0.06, 0.0, 1.0 to "garrafa de 1 L"),
    )

    val utensilios = listOf(
        Item("guardanapo", "Guardanapo", Unidade.Unidade, 5.0, 5.0, 5.0, 50.0 to "pacote de 50"),
        Item("copo", "Copo descartável", Unidade.Unidade, 4.0, 4.0, 3.0, 50.0 to "pacote de 50"),
        Item("prato", "Prato descartável", Unidade.Unidade, 2.0, 2.0, 2.0, 10.0 to "pacote de 10"),
        Item("talher", "Garfo e faca descartáveis", Unidade.Unidade, 2.0, 2.0, 2.0, 50.0 to "pacote de 50"),
        Item("palito", "Palito de dente", Unidade.Unidade, 2.0, 2.0, 0.0, 100.0 to "caixa de 100"),
        Item("saco-lixo", "Saco de lixo (100 L)", Unidade.Unidade, 0.1, 0.1, 0.1),
    )

    /** Itens da churrasqueira, sempre na lista (dependem do total de carne). */
    data class Linha(val nome: String, val quantidade: Double, val unidade: Unidade, val compra: String? = null)

    data class Convidados(val homens: Int, val mulheres: Int, val criancas: Int) {
        val total: Int get() = homens + mulheres + criancas
        val adultos: Int get() = homens + mulheres
    }

    const val CARNE_HOMEM = 0.45
    const val CARNE_MULHER = 0.35
    const val CARNE_CRIANCA = 0.20

    /** Fator de duração: até 4 horas = 1; mais que isso, 25% a mais de comida e bebida. */
    fun fatorDuracao(longo: Boolean) = if (longo) 1.25 else 1.0

    fun totalCarne(c: Convidados, longo: Boolean): Double = (c.homens * CARNE_HOMEM + c.mulheres * CARNE_MULHER + c.criancas * CARNE_CRIANCA) * fatorDuracao(longo)

    /** Kg de cada carne escolhida: o total dividido igualmente entre os tipos marcados. */
    fun divisaoCarne(escolhidas: List<Carne>, total: Double): List<Pair<Carne, Double>> {
        if (escolhidas.isEmpty()) return emptyList()
        return escolhidas.map { it to total / escolhidas.size }
    }

    fun quantidade(i: Item, c: Convidados, longo: Boolean): Double =
        (i.porHomem * c.homens + i.porMulher * c.mulheres + i.porCrianca * c.criancas) * fatorDuracao(longo)

    /** Quantidade arredondada para comprar: inteiros para unidades; kg com 0,1 de folga; embalagens inteiras. */
    fun linha(i: Item, c: Convidados, longo: Boolean): Linha? {
        val q = quantidade(i, c, longo)
        if (q <= 0) return null
        val arredondada = when (i.unidade) {
            Unidade.Unidade, Unidade.Pacote -> ceil(q - 1e-9)
            Unidade.Kg -> ceil(q * 10 - 1e-9) / 10
            Unidade.Litro -> ceil(q * 10 - 1e-9) / 10
        }
        val compra = i.embalagem?.let { (tam, nome) -> val n = ceil(arredondada / tam - 1e-9).toInt(); "$n × $nome" }
        return Linha(i.nome, arredondada, i.unidade, compra)
    }

    /** Carvão (1 kg por kg de carne, em sacos de 5 kg), sal grosso (50 g por kg) e gelo (1 kg por pessoa com bebida). */
    fun churrasqueira(carneKg: Double, convidados: Convidados, comBebida: Boolean): List<Linha> = buildList {
        if (carneKg > 0) {
            val carvao = ceil(carneKg)
            add(Linha("Carvão", carvao, Unidade.Kg, "${ceil(carvao / 5 - 1e-9).toInt()} × saco de 5 kg"))
            add(Linha("Sal grosso", ceil(carneKg * 0.05 * 10) / 10, Unidade.Kg, "${ceil(carneKg * 0.05 - 1e-9).toInt()} × pacote de 1 kg"))
        }
        if (comBebida && convidados.total > 0) {
            val gelo = convidados.total.toDouble()
            add(Linha("Gelo", gelo, Unidade.Kg, "${ceil(gelo / 5 - 1e-9).toInt()} × saco de 5 kg"))
        }
    }
}
