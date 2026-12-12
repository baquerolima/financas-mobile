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

    @Test fun saldoDeAtivo() = assertEquals(954_910L, saldoCentavos(corrente, TipoConta.ATIVO, movimentos))
    @Test fun cartaoQuitadoZera() = assertEquals(0L, saldoCentavos(cartao, TipoConta.PASSIVO, movimentos))
    @Test fun cartaoComCompraEmAberto() =
        assertEquals(45_090L, saldoCentavos(cartao, TipoConta.PASSIVO, movimentos.take(2)))
    @Test fun receitaCresceComDebito() = assertEquals(1_000_000L, saldoCentavos(salario, TipoConta.RECEITA, movimentos))
    @Test fun despesaCresceComCredito() = assertEquals(45_090L, saldoCentavos(mercado, TipoConta.DESPESA, movimentos))

    /** Externa funciona como Passivo: emprestar a alguém (sai da corrente, entra na Externa) reduz o saldo dela. */
    @Test fun externaFuncionaComoPassivo() {
        val fulano = 6L
        val emprestimo = listOf(Movimento(contaDebitoId = corrente, contaCreditoId = fulano, valorCentavos = 10_000))
        assertEquals(-10_000L, saldoCentavos(fulano, TipoConta.EXTERNA, emprestimo))
        assertEquals(saldoCentavos(fulano, TipoConta.PASSIVO, movimentos), saldoCentavos(fulano, TipoConta.EXTERNA, movimentos))
    }

    /** A aplicação relatada: com Investimentos como Ativo, a corrente cai e Investimentos sobe. */
    @Test fun aplicacaoEntreAtivos() {
        val investimentos = 5L
        val aplicacao = listOf(Movimento(contaDebitoId = corrente, contaCreditoId = investimentos, valorCentavos = 50_000))
        assertEquals(-50_000L, saldoCentavos(corrente, TipoConta.ATIVO, aplicacao))
        assertEquals(50_000L, saldoCentavos(investimentos, TipoConta.ATIVO, aplicacao))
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
        val linhas = extrato(corrente, TipoConta.ATIVO, movimentos) { it }
        assertEquals(listOf(1_000_000L, -45_090L), linhas.map { it.valorCentavos })
        assertEquals(listOf(1_000_000L, 954_910L), linhas.map { it.saldoAposCentavos })
    }

    @Test fun extratoDoCartaoCompraSomaPagamentoSubtrai() {
        val linhas = extrato(cartao, TipoConta.PASSIVO, movimentos) { it }
        assertEquals(listOf(45_090L, -45_090L), linhas.map { it.valorCentavos })
        assertEquals(0L, linhas.last().saldoAposCentavos)
    }

    @Test fun extratoIgnoraOutrasContas() =
        assertEquals(1, extrato(mercado, TipoConta.DESPESA, movimentos) { it }.size)

    @Test fun saldoFinalDoExtratoBateComSaldo() {
        for ((id, tipo) in listOf(corrente to TipoConta.ATIVO, salario to TipoConta.RECEITA, cartao to TipoConta.PASSIVO)) {
            assertEquals(saldoCentavos(id, tipo, movimentos), extrato(id, tipo, movimentos) { it }.lastOrNull()?.saldoAposCentavos ?: 0L)
        }
    }
}
