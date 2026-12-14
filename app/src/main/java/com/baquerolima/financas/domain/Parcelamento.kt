package com.baquerolima.financas.domain

/** Opções do seletor "Número de parcelas" da compra parcelada no cartão. */
val OPCOES_PARCELAS: List<Int> = (2..24).toList()

/** A conta de débito é um cartão de crédito? Reconhece pelo nome ("Cartão de crédito", "Cartão Nubank"...). */
fun ehCartaoDeCredito(nomeConta: String?): Boolean =
    nomeConta != null && normalizarNome(nomeConta).contains("cartao")

/**
 * Divide o valor em [n] parcelas cuja soma é exatamente o total. Os centavos que sobram da
 * divisão vão para as primeiras parcelas (ex.: R$ 100,00 em 3 = 33,34 + 33,33 + 33,33).
 */
fun dividirValor(totalCentavos: Long, n: Int): List<Long> {
    require(n >= 1) { "Número de parcelas precisa ser ao menos 1" }
    val base = totalCentavos / n
    val resto = (totalCentavos % n).toInt()
    return List(n) { i -> base + if (i < resto) 1 else 0 }
}

/**
 * Transforma uma compra parcelada em [n] lançamentos, um por competência consecutiva: a 1ª
 * parcela fica na competência informada, a 2ª no mês seguinte, e assim por diante. A data da
 * compra é mantida em todas e a descrição ganha o sufixo "(1/n)", "(2/n)"...
 */
fun parcelar(l: NovoLancamento, n: Int): List<NovoLancamento> {
    if (n <= 1) return listOf(l)
    var competencia = l.competencia
    return dividirValor(l.valorCentavos, n).mapIndexed { i, valor ->
        val sufixo = "(${i + 1}/$n)"
        l.copy(
            valorCentavos = valor,
            competencia = competencia,
            descricao = if (l.descricao.isBlank()) "Parcela $sufixo" else "${l.descricao} $sufixo",
        ).also { competencia = competencia.proxima() }
    }
}
