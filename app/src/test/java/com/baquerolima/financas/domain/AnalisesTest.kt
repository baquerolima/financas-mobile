package com.baquerolima.financas.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class AnalisesTest {
    @Test fun somaPorEscopoSoDespesas() {
        val r = despesasPorEscopo(
            listOf(
                GastoPorEscopo(Escopo.FAMILIA, Natureza.DESPESA, 30_000),
                GastoPorEscopo(Escopo.FAMILIA, Natureza.DESPESA, 15_000),
                GastoPorEscopo(Escopo.PESSOAL, Natureza.DESPESA, 15_000),
                GastoPorEscopo(Escopo.FAMILIA, Natureza.INVESTIMENTO, 100_000),
                GastoPorEscopo(Escopo.PESSOAL, Natureza.RENDA, 900_000),
                GastoPorEscopo(Escopo.PESSOAL, Natureza.TRANSFERENCIA, 50_000),
            ),
        )
        assertEquals(DespesasPorEscopo(familiaCentavos = 45_000, pessoalCentavos = 15_000), r)
        assertEquals(60_000L, r.totalCentavos)
        assertEquals(75 to 25, r.percentualFamilia to r.percentualPessoal)
    }

    @Test fun semDespesasFicaZerado() {
        val r = despesasPorEscopo(listOf(GastoPorEscopo(Escopo.PESSOAL, Natureza.RENDA, 100)))
        assertEquals(DespesasPorEscopo(0, 0), r)
        assertEquals(0 to 0, r.percentualFamilia to r.percentualPessoal)
    }

    @Test fun percentuaisArredondadosSomamCem() {
        val r = DespesasPorEscopo(familiaCentavos = 125, pessoalCentavos = 875)
        assertEquals(100, r.percentualFamilia + r.percentualPessoal)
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
