package com.baquerolima.financas.domain

/** Categoria escolhida no filtro; [id] null = lançamentos sem categoria (ex.: transferências). */
data class FiltroCategoria(val id: Long?)

/** Filtros do extrato de uma conta; null = sem aquele filtro. Os dois se combinam. */
data class FiltroExtrato(val competencia: Competencia? = null, val categoria: FiltroCategoria? = null) {
    val ativo: Boolean get() = competencia != null || categoria != null

    /**
     * Diz se um lançamento passa no filtro. Escolher uma categoria principal inclui também os
     * lançamentos das subcategorias dela.
     *
     * @param paiDe categoriaId -> id do pai (null se já é principal).
     */
    fun aceita(competenciaDoItem: Competencia, categoriaDoItem: Long?, paiDe: Map<Long, Long?>): Boolean {
        if (competencia != null && competencia != competenciaDoItem) return false
        if (categoria == null) return true
        return categoriaDoItem == categoria.id ||
            (categoria.id != null && categoriaDoItem?.let { paiDe[it] } == categoria.id)
    }
}

/** Uma linha do menu de categorias do filtro. */
data class OpcaoCategoria(val filtro: FiltroCategoria, val nome: String, val subcategoria: Boolean)

/**
 * Opções do filtro de categoria: só as que aparecem nos lançamentos ([usadas]), cada principal
 * seguida das suas subcategorias, em ordem alfabética, com "Sem categoria" no fim.
 */
fun opcoesDeCategoria(
    usadas: Collection<Long?>,
    paiDe: Map<Long, Long?>,
    nomes: Map<Long, String>,
): List<OpcaoCategoria> {
    fun opcoes(ids: Collection<Long>, subcategoria: Boolean) = ids
        .map { OpcaoCategoria(FiltroCategoria(it), nomes[it] ?: "?", subcategoria) }
        .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { normalizarNome(it.nome) })

    val ids = usadas.filterNotNull().distinct()
    val subsPorPai = ids.filter { paiDe[it] != null }.groupBy { paiDe.getValue(it)!! }
    val principais = ids.filter { paiDe[it] == null }.toSet() + subsPorPai.keys
    return buildList {
        opcoes(principais, subcategoria = false).forEach { principal ->
            add(principal)
            addAll(opcoes(subsPorPai[principal.filtro.id].orEmpty(), subcategoria = true))
        }
        if (null in usadas) add(OpcaoCategoria(FiltroCategoria(null), NOME_SEM_CATEGORIA, subcategoria = false))
    }
}
