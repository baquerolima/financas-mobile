package com.baquerolima.financas.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SaldoDisponivelTest {
    private val contas = listOf(
        ContaResumo(1, "Conta-Corrente", TipoConta.ATIVO),
        ContaResumo(2, "Futuro", TipoConta.ATIVO),
        ContaResumo(3, "Cartão de Crédito", TipoConta.PASSIVO),
        ContaResumo(4, "Despesas futuras", TipoConta.DESPESA),
    )

    @Test fun achaContasPeloNomeSemAcentoNemHifen() {
        val r = montarResumoDisponivel(contas, emptyMap())
        assertEquals(1L, r.contaCorrente.contaId)
        assertEquals(2L, r.futuro.contaId)
        assertEquals(3L, r.cartao.contaId)
    }

    @Test fun cartaoDiminuiODisponivel() {
        // Corrente +5.000, Futuro +1.000, fatura do cartão em 1.500 (saldo devedor positivo).
        val r = montarResumoDisponivel(contas, mapOf(1L to 500_000, 2L to 100_000, 3L to 150_000))
        assertEquals(450_000L, r.disponivelCentavos)
    }

    @Test fun contaInexistenteValeZero() {
        val r = montarResumoDisponivel(listOf(ContaResumo(1, "Conta corrente", TipoConta.ATIVO)), mapOf(1L to 20_000))
        assertNull(r.futuro.contaId)
        assertEquals("Futuro", r.futuro.nome)
        assertEquals(0L, r.futuro.saldoCentavos)
        assertEquals(20_000L, r.disponivelCentavos)
    }

    @Test fun nomeExatoTemPrioridade() {
        val lista = listOf(ContaResumo(7, "Futuro viagem", TipoConta.ATIVO), ContaResumo(8, "futuro", TipoConta.ATIVO))
        assertEquals(8L, acharConta(lista, "futuro")?.id)
    }
}
