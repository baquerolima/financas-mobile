package com.baquerolima.financas.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ParcelamentoTest {
    private val compra = NovoLancamento(
        data = LocalDate.of(2026, 11, 20),
        descricao = "Geladeira",
        valorCentavos = 100_000,
        contaDebitoId = 4,
        contaCreditoId = 6,
        categoriaId = 1,
        natureza = Natureza.DESPESA,
        competencia = Competencia.de(11, 2026),
        recorrente = false,
        escopo = Escopo.FAMILIA,
    )

    @Test fun divisaoExataEComSobra() {
        assertEquals(listOf(25_000L, 25_000L, 25_000L, 25_000L), dividirValor(100_000, 4))
        assertEquals(listOf(3_334L, 3_333L, 3_333L), dividirValor(10_000, 3))
        assertEquals(listOf(1L, 1L, 0L), dividirValor(2, 3))
        assertEquals(12_345L, dividirValor(12_345, 7).sum())
    }

    @Test fun competenciasConsecutivasAPartirDaInformada() {
        val parcelas = parcelar(compra, 3)
        assertEquals(listOf("11/2026", "12/2026", "01/2027"), parcelas.map { it.competencia.toString() })
        assertEquals(listOf("Geladeira (1/3)", "Geladeira (2/3)", "Geladeira (3/3)"), parcelas.map { it.descricao })
        assertEquals(100_000L, parcelas.sumOf { it.valorCentavos })
        assertEquals(listOf(33_334L, 33_333L, 33_333L), parcelas.map { it.valorCentavos })
        // O resto do lançamento é igual em todas as parcelas.
        assertTrue(parcelas.all { it.data == compra.data && it.contaDebitoId == 4L && it.escopo == Escopo.FAMILIA })
    }

    @Test fun semDescricaoEUmaParcela() {
        assertEquals("Parcela (1/2)", parcelar(compra.copy(descricao = ""), 2).first().descricao)
        assertEquals(listOf(compra), parcelar(compra, 1))
    }

    @Test fun reconheceCartao() {
        assertTrue(ehCartaoDeCredito("Cartão de Crédito"))
        assertTrue(ehCartaoDeCredito("cartao nubank"))
        assertFalse(ehCartaoDeCredito("Conta corrente"))
        assertFalse(ehCartaoDeCredito(null))
    }
}
