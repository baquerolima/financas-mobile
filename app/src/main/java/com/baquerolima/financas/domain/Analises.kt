package com.baquerolima.financas.domain

/** Lançamento reduzido ao que importa para a análise Família x Pessoal. */
data class GastoPorEscopo(val escopo: Escopo, val natureza: Natureza, val valorCentavos: Long)

/** Total das despesas da Família e das Pessoais. */
data class DespesasPorEscopo(val familiaCentavos: Long = 0, val pessoalCentavos: Long = 0) {
    val totalCentavos: Long get() = familiaCentavos + pessoalCentavos

    /** Parte da Família no total, de 0 a 100; a Pessoal é o que falta, para as duas sempre somarem 100. */
    val percentualFamilia: Int
        get() = if (totalCentavos == 0L) 0 else Math.round(familiaCentavos * 100.0 / totalCentavos).toInt()
    val percentualPessoal: Int get() = if (totalCentavos == 0L) 0 else 100 - percentualFamilia
}

/** Soma só os lançamentos de natureza Despesa; renda, investimento e transferência ficam de fora. */
fun despesasPorEscopo(gastos: List<GastoPorEscopo>): DespesasPorEscopo {
    val totais = gastos
        .filter { it.natureza == Natureza.DESPESA }
        .groupingBy { it.escopo }
        .fold(0L) { soma, g -> soma + g.valorCentavos }
    return DespesasPorEscopo(
        familiaCentavos = totais[Escopo.FAMILIA] ?: 0,
        pessoalCentavos = totais[Escopo.PESSOAL] ?: 0,
    )
}
