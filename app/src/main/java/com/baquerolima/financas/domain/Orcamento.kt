package com.baquerolima.financas.domain

/** Lançamento reduzido ao que importa para o orçamento. [categoriaId] é a mais específica gravada. */
data class GastoCategorizado(val categoriaId: Long?, val natureza: Natureza, val valorCentavos: Long)

/** Orçado vs. realizado de uma categoria principal numa competência. */
data class LinhaOrcamento(
    val categoriaId: Long,
    val nome: String,
    /** null quando a categoria tem gasto mas nenhuma meta definida. */
    val orcadoCentavos: Long?,
    val realizadoCentavos: Long,
) {
    /** Quanto ainda pode gastar (negativo = estourou). null sem meta. */
    val restanteCentavos: Long? get() = orcadoCentavos?.let { it - realizadoCentavos }

    /** Fração usada da meta, para a barra de progresso (pode passar de 1). */
    val fracaoUsada: Float? get() = orcadoCentavos?.takeIf { it > 0 }?.let { realizadoCentavos.toFloat() / it }
}

/** Só despesas e investimentos consomem orçamento; renda e transferências ficam de fora. */
fun consomeOrcamento(n: Natureza) = n == Natureza.DESPESA || n == Natureza.INVESTIMENTO

/**
 * Monta o orçado vs. realizado de uma competência. As metas são por categoria principal: um gasto
 * numa subcategoria conta para a categoria pai. Aparecem as categorias com meta ou com gasto;
 * ordem: com meta primeiro, depois por nome.
 *
 * @param metas categoriaId principal -> valor-meta em centavos.
 * @param paiDe categoriaId -> id do pai (null se já é principal).
 * @param nomes categoriaId -> nome.
 */
fun montarOrcamento(
    metas: Map<Long, Long>,
    gastos: List<GastoCategorizado>,
    paiDe: Map<Long, Long?>,
    nomes: Map<Long, String>,
): List<LinhaOrcamento> {
    val realizado = gastos
        .filter { consomeOrcamento(it.natureza) && it.categoriaId != null }
        .groupBy { paiDe[it.categoriaId] ?: it.categoriaId!! }
        .mapValues { (_, g) -> g.sumOf { it.valorCentavos } }
    return (metas.keys + realizado.keys)
        .map { id -> LinhaOrcamento(id, nomes[id] ?: "?", metas[id], realizado[id] ?: 0) }
        .sortedWith(compareBy<LinhaOrcamento> { it.orcadoCentavos == null }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.nome })
}

/** Só as categorias com meta, da que tem mais dinheiro disponível para a que tem menos (estouradas por último). */
fun metasPorDisponivel(linhas: List<LinhaOrcamento>): List<LinhaOrcamento> = linhas
    .filter { it.orcadoCentavos != null }
    .sortedWith(compareByDescending<LinhaOrcamento> { it.restanteCentavos }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.nome })

/** Total das metas e do realizado (só das categorias que têm meta, para comparar laranja com laranja). */
fun totaisOrcamento(linhas: List<LinhaOrcamento>): Pair<Long, Long> {
    val comMeta = linhas.filter { it.orcadoCentavos != null }
    return comMeta.sumOf { it.orcadoCentavos!! } to comMeta.sumOf { it.realizadoCentavos }
}
