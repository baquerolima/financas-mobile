package com.baquerolima.financas.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class ContabilidadeTest {
    private val corrente = 1L
    private val cartao = 2L
    private val salario = 3L
    private val mercado = 4L

    private val movimentos = listOf(
        Movimento(contaDebitoId = salario, contaCreditoId = corrente, valorCentavos = 1_000_000), // recebe salário
        Movimento(contaDebitoId = cartao, contaCreditoId = mercado, valorCentavos = 45_090),      // compra no cartão
        Movimento(contaDebitoId = corrente, contaCreditoId = cartao, valorCentavos = 45_090),     // paga a fatura
    )

    @Test fun saldoDaCorrente() = assertEquals(954_910L, saldoCentavos(corrente, movimentos))
    @Test fun cartaoQuitadoZera() = assertEquals(0L, saldoCentavos(cartao, movimentos))
    @Test fun cartaoComCompraEmAbertoFicaNegativo() =
        assertEquals(-45_090L, saldoCentavos(cartao, movimentos.take(2)))
    @Test fun salarioFicaNegativoAoPagar() = assertEquals(-1_000_000L, saldoCentavos(salario, movimentos))
    @Test fun despesaCresceComCredito() = assertEquals(45_090L, saldoCentavos(mercado, movimentos))

    /** Bug relatado: aplicação da corrente para Investimentos deixava as duas contas negativas. */
    @Test fun aplicacaoTiraDaCorrenteEPoeEmInvestimentos() {
        val investimentos = 5L
        val aplicacao = listOf(Movimento(contaDebitoId = corrente, contaCreditoId = investimentos, valorCentavos = 50_000))
        assertEquals(-50_000L, saldoCentavos(corrente, aplicacao))
        assertEquals(50_000L, saldoCentavos(investimentos, aplicacao))
    }

    @Test fun competenciaIdaEVolta() {
        val c = Competencia.parse("03/2027")
        assertEquals(202703, c.aaaamm)
        assertEquals("03/2027", c.toString())
    }

    @Test(expected = IllegalArgumentException::class)
    fun competenciaMesInvalido() { Competencia.de(13, 2026) }

    @Test fun formataReal() = assertEquals("R$ 1.234,56", formatarCentavos(123_456).replace(' ', ' '))

    @Test fun extratoDaContaCorrente() {
        val linhas = extrato(corrente, movimentos) { it }
        assertEquals(listOf(1_000_000L, -45_090L), linhas.map { it.valorCentavos })
        assertEquals(listOf(1_000_000L, 954_910L), linhas.map { it.saldoAposCentavos })
    }

    @Test fun extratoDoCartaoCompraSubtraiPagamentoSoma() {
        val linhas = extrato(cartao, movimentos) { it }
        assertEquals(listOf(-45_090L, 45_090L), linhas.map { it.valorCentavos })
        assertEquals(0L, linhas.last().saldoAposCentavos)
    }

    @Test fun extratoIgnoraOutrasContas() =
        assertEquals(1, extrato(mercado, movimentos) { it }.size)

    @Test fun saldoFinalDoExtratoBateComSaldo() {
        for (id in listOf(corrente, salario, cartao, mercado)) {
            assertEquals(saldoCentavos(id, movimentos), extrato(id, movimentos) { it }.lastOrNull()?.saldoAposCentavos ?: 0L)
        }
    }
}
