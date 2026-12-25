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

/** Total gasto numa categoria principal e a subcategoria que mais pesou dentro dela. */
data class DespesasDaCategoria(
    /** null = despesas sem categoria. */
    val categoriaId: Long?,
    val nome: String,
    val totalCentavos: Long,
    /** Lançamentos gravados direto na categoria principal contam como "Sem subcategoria". */
    val maiorSubcategoria: String,
    val maiorSubcategoriaCentavos: Long,
)

/**
 * Soma só os lançamentos de natureza Despesa por categoria principal (subcategoria conta para o pai),
 * da maior para a menor.
 *
 * @param paiDe categoriaId -> id do pai (null se já é principal).
 * @param nomes categoriaId -> nome.
 */
fun despesasPorCategoria(
    gastos: List<GastoCategorizado>,
    paiDe: Map<Long, Long?>,
    nomes: Map<Long, String>,
): List<DespesasDaCategoria> =
    agruparPorCategoria(gastos.filter { it.natureza == Natureza.DESPESA }, { it.categoriaId }, { it.valorCentavos }, paiDe, nomes)
        .map { grupo ->
            val maior = grupo.subcategorias.maxBy { it.totalCentavos }
            DespesasDaCategoria(grupo.categoriaId, grupo.nome, grupo.totalCentavos, maior.nome, maior.totalCentavos)
        }
