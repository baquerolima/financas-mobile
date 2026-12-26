package com.baquerolima.financas.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AnalisesTest {
    private fun comparar(primeiro: List<GastoCategorizado>, segundo: List<GastoCategorizado>) =
        compararDespesas(primeiro, segundo, paiDe = mapOf(1L to null), nomes = mapOf(1L to "Moradia"))

    @Test fun comparaDoisGruposSoComDespesas() {
        val r = comparar(
            listOf(
                GastoCategorizado(1, Natureza.DESPESA, 30_000),
                GastoCategorizado(null, Natureza.DESPESA, 15_000),
                GastoCategorizado(1, Natureza.INVESTIMENTO, 100_000),
            ),
            listOf(
                GastoCategorizado(1, Natureza.DESPESA, 15_000),
                GastoCategorizado(null, Natureza.RENDA, 900_000),
                GastoCategorizado(null, Natureza.TRANSFERENCIA, 50_000),
            ),
        )
        assertEquals(45_000L to 15_000L, r.primeiro.totalCentavos to r.segundo.totalCentavos)
        assertEquals(60_000L, r.totalCentavos)
        assertEquals(75 to 25, r.percentualPrimeiro to r.percentualSegundo)
        assertEquals(listOf("Moradia" to 30_000L, NOME_SEM_CATEGORIA to 15_000L), r.primeiro.categorias.map { it.nome to it.totalCentavos })
        assertEquals(listOf("Moradia" to 15_000L), r.segundo.categorias.map { it.nome to it.totalCentavos })
    }

    @Test fun semDespesasFicaZerado() {
        val r = comparar(emptyList(), listOf(GastoCategorizado(null, Natureza.RENDA, 100)))
        assertEquals(ComparacaoDespesas(), r)
        assertEquals(0 to 0, r.percentualPrimeiro to r.percentualSegundo)
    }

    @Test fun percentuaisArredondadosSomamCem() {
        val r = ComparacaoDespesas(DespesasDoGrupo(125), DespesasDoGrupo(875))
        assertEquals(100, r.percentualPrimeiro + r.percentualSegundo)
    }

    @Test fun categoriasSomamSubcategoriasEGuardamAMaiorSubcategoria() {
        val alimentacao = 1L
        val mercado = 2L
        val restaurante = 3L
        val lazer = 4L
        fun despesa(categoria: Long?, valor: Long) = GastoCategorizado(categoria, Natureza.DESPESA, valor)
        val r = despesasPorCategoria(
            listOf(
                despesa(lazer, 8_000),
                // O maior lançamento é de Restaurante, mas Mercado soma mais.
                despesa(restaurante, 30_000),
                despesa(mercado, 20_000),
                despesa(mercado, 20_000),
                despesa(alimentacao, 5_000),
                despesa(null, 1_000),
                GastoCategorizado(lazer, Natureza.INVESTIMENTO, 99_000),
            ),
            paiDe = mapOf(alimentacao to null, mercado to alimentacao, restaurante to alimentacao, lazer to null),
            nomes = mapOf(alimentacao to "Alimentação", mercado to "Mercado", restaurante to "Restaurante", lazer to "Lazer"),
        )
        assertEquals(
            listOf(
                DespesasDaCategoria(alimentacao, "Alimentação", 75_000, "Mercado", 40_000),
                DespesasDaCategoria(lazer, "Lazer", 8_000, NOME_SEM_SUBCATEGORIA, 8_000),
            ),
            r.take(2),
        )
        assertEquals(listOf(null to 1_000L), r.drop(2).map { it.categoriaId to it.totalCentavos })
    }
}
