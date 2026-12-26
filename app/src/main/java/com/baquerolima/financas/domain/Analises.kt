package com.baquerolima.financas.domain

/** Despesas de um lado da comparação (uma barra): o total e o detalhe por categoria, da maior para a menor. */
data class DespesasDoGrupo(val totalCentavos: Long = 0, val categorias: List<DespesasDaCategoria> = emptyList())

/** Despesas divididas em dois grupos que se completam, como Família e Pessoal ou recorrentes e não recorrentes. */
data class ComparacaoDespesas(
    val primeiro: DespesasDoGrupo = DespesasDoGrupo(),
    val segundo: DespesasDoGrupo = DespesasDoGrupo(),
) {
    val totalCentavos: Long get() = primeiro.totalCentavos + segundo.totalCentavos

    /** Parte do primeiro grupo no total, de 0 a 100; o segundo é o que falta, para os dois sempre somarem 100. */
    val percentualPrimeiro: Int
        get() = if (totalCentavos == 0L) 0 else Math.round(primeiro.totalCentavos * 100.0 / totalCentavos).toInt()
    val percentualSegundo: Int get() = if (totalCentavos == 0L) 0 else 100 - percentualPrimeiro
}

/**
 * Compara as despesas de dois grupos de lançamentos. Soma só os de natureza Despesa; renda,
 * investimento e transferência ficam de fora.
 *
 * @param paiDe categoriaId -> id do pai (null se já é principal).
 * @param nomes categoriaId -> nome.
 */
fun compararDespesas(
    primeiro: List<GastoCategorizado>,
    segundo: List<GastoCategorizado>,
    paiDe: Map<Long, Long?>,
    nomes: Map<Long, String>,
): ComparacaoDespesas {
    fun grupo(gastos: List<GastoCategorizado>): DespesasDoGrupo {
        val categorias = despesasPorCategoria(gastos, paiDe, nomes)
        return DespesasDoGrupo(categorias.sumOf { it.totalCentavos }, categorias)
    }
    return ComparacaoDespesas(grupo(primeiro), grupo(segundo))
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
