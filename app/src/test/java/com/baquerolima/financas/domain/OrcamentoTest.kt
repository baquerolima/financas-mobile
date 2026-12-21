package com.baquerolima.financas.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OrcamentoTest {
    private val alimentacao = 1L
    private val mercado = 2L // subcategoria de Alimentação
    private val lazer = 3L
    private val investimentos = 4L
    private val renda = 5L

    private val paiDe = mapOf(alimentacao to null, mercado to alimentacao, lazer to null, investimentos to null, renda to null)
    private val nomes = mapOf(alimentacao to "Alimentação", mercado to "Mercado", lazer to "Lazer", investimentos to "Investimentos", renda to "Renda")

    private val gastos = listOf(
        GastoCategorizado(mercado, Natureza.DESPESA, 30_000),
        GastoCategorizado(alimentacao, Natureza.DESPESA, 5_000),
        GastoCategorizado(investimentos, Natureza.INVESTIMENTO, 100_000),
        GastoCategorizado(renda, Natureza.RENDA, 900_000),
        GastoCategorizado(null, Natureza.TRANSFERENCIA, 50_000),
        GastoCategorizado(lazer, Natureza.TRANSFERENCIA, 1_000),
    )

    private val linhas = montarOrcamento(mapOf(alimentacao to 40_000L, lazer to 20_000L), gastos, paiDe, nomes)

    @Test fun subcategoriaSomaNaCategoriaPai() =
        assertEquals(35_000L, linhas.first { it.categoriaId == alimentacao }.realizadoCentavos)

    @Test fun rendaETransferenciaNaoConsomem() {
        assertEquals(setOf(alimentacao, lazer, investimentos), linhas.map { it.categoriaId }.toSet())
        assertEquals(0L, linhas.first { it.categoriaId == lazer }.realizadoCentavos)
    }

    @Test fun comMetaPrimeiroDepoisSemMeta() =
        assertEquals(listOf("Alimentação", "Lazer", "Investimentos"), linhas.map { it.nome })

    @Test fun restanteEEstouro() {
        assertEquals(5_000L, linhas[0].restanteCentavos)
        assertNull(linhas[2].restanteCentavos)
        val estourada = montarOrcamento(mapOf(alimentacao to 20_000L), gastos, paiDe, nomes)[0]
        assertEquals(-15_000L, estourada.restanteCentavos)
        assertEquals(1.75f, estourada.fracaoUsada!!, 0.001f)
    }

    @Test fun widgetOrdenaPorDisponivelDecrescenteSoComMeta() {
        // Alimentação resta 50; Lazer resta 200; Investimentos estourou 100; sem meta fica fora.
        val metas = mapOf(alimentacao to 40_000L, lazer to 20_000L, investimentos to 90_000L)
        assertEquals(
            listOf("Lazer" to 20_000L, "Alimentação" to 5_000L, "Investimentos" to -10_000L),
            metasPorDisponivel(montarOrcamento(metas, gastos, paiDe, nomes)).map { it.nome to it.restanteCentavos },
        )
        assertEquals(listOf("Lazer", "Alimentação"), metasPorDisponivel(linhas).map { it.nome })
    }

    @Test fun totaisSoDasCategoriasComMeta() = assertEquals(60_000L to 35_000L, totaisOrcamento(linhas))
}
