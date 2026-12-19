package com.baquerolima.financas.domain

/** Lançamentos de uma subcategoria (ou os gravados direto na categoria, com [categoriaId] = a própria). */
data class GrupoSubcategoria<T>(
    /** Id da subcategoria; null = lançamentos gravados direto na categoria principal. */
    val categoriaId: Long?,
    val nome: String,
    val totalCentavos: Long,
    val itens: List<T>,
)

/** Lançamentos de uma categoria principal, separados por subcategoria. */
data class GrupoCategoria<T>(
    /** Id da categoria principal; null = lançamentos sem categoria (transferências). */
    val categoriaId: Long?,
    val nome: String,
    val totalCentavos: Long,
    val subcategorias: List<GrupoSubcategoria<T>>,
) {
    val quantidade: Int get() = subcategorias.sumOf { it.itens.size }
}

const val NOME_SEM_CATEGORIA = "Sem categoria"
const val NOME_SEM_SUBCATEGORIA = "Sem subcategoria"

/**
 * Agrupa lançamentos por categoria principal e, dentro dela, por subcategoria. Um lançamento numa
 * subcategoria vai para o pai; um gravado direto na principal fica em "Sem subcategoria"; um sem
 * categoria vai para "Sem categoria". Categorias e subcategorias por maior total, depois nome; os
 * lançamentos mantêm a ordem recebida.
 *
 * @param categoriaDe categoria gravada no lançamento (a mais específica).
 * @param valorDe valor em centavos do lançamento.
 * @param paiDe categoriaId -> id do pai (null se já é principal).
 * @param nomes categoriaId -> nome.
 */
fun <T> agruparPorCategoria(
    itens: List<T>,
    categoriaDe: (T) -> Long?,
    valorDe: (T) -> Long,
    paiDe: Map<Long, Long?>,
    nomes: Map<Long, String>,
): List<GrupoCategoria<T>> {
    val ordem = compareByDescending<Pair<String, Long>> { it.second }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.first }
    return itens
        .groupBy { item -> categoriaDe(item)?.let { paiDe[it] ?: it } }
        .map { (principal, doGrupo) ->
            val subs = doGrupo
                .groupBy { item -> categoriaDe(item)?.takeIf { it != principal } }
                .map { (sub, lista) ->
                    GrupoSubcategoria(
                        categoriaId = sub,
                        nome = sub?.let { nomes[it] ?: "?" } ?: NOME_SEM_SUBCATEGORIA,
                        totalCentavos = lista.sumOf(valorDe),
                        itens = lista,
                    )
                }
                .sortedWith(compareBy(ordem) { it.nome to it.totalCentavos })
            GrupoCategoria(
                categoriaId = principal,
                nome = principal?.let { nomes[it] ?: "?" } ?: NOME_SEM_CATEGORIA,
                totalCentavos = subs.sumOf { it.totalCentavos },
                subcategorias = subs,
            )
        }
        .sortedWith(compareBy(ordem) { it.nome to it.totalCentavos })
}
