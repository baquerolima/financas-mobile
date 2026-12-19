package com.baquerolima.financas.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AgrupamentoCategoriaTest {
    private data class L(val id: Int, val cat: Long?, val valor: Long)

    private val alimentacao = 1L
    private val mercado = 2L
    private val restaurante = 3L
    private val lazer = 4L
    private val paiDe = mapOf(alimentacao to null, mercado to alimentacao, restaurante to alimentacao, lazer to null)
    private val nomes = mapOf(alimentacao to "Alimentação", mercado to "Mercado", restaurante to "Restaurante", lazer to "Lazer")

    private val grupos = agruparPorCategoria(
        listOf(
            L(1, mercado, 30_000),
            L(2, restaurante, 8_000),
            L(3, mercado, 2_000),
            L(4, alimentacao, 1_000),
            L(5, lazer, 5_000),
            L(6, null, 100_000),
        ),
        categoriaDe = { it.cat },
        valorDe = { it.valor },
        paiDe = paiDe,
        nomes = nomes,
    )

    @Test fun ordenaCategoriasPorTotal() =
        assertEquals(listOf(NOME_SEM_CATEGORIA, "Alimentação", "Lazer"), grupos.map { it.nome })

    @Test fun subcategoriaSomaNoPai() {
        val alim = grupos.first { it.categoriaId == alimentacao }
        assertEquals(41_000L, alim.totalCentavos)
        assertEquals(4, alim.quantidade)
    }

    @Test fun separaSubcategoriasEDiretoNaPrincipal() {
        val subs = grupos.first { it.categoriaId == alimentacao }.subcategorias
        assertEquals(listOf("Mercado", "Restaurante", NOME_SEM_SUBCATEGORIA), subs.map { it.nome })
        assertEquals(listOf(1, 3), subs[0].itens.map { it.id })
        assertEquals(32_000L, subs[0].totalCentavos)
        assertEquals(null, subs[2].categoriaId)
    }
}
