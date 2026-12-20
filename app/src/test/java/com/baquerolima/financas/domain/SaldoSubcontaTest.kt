package com.baquerolima.financas.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class SaldoSubcontaTest {
    private val corrente = 1L
    private val invest = 3L
    private val subs = listOf(10L to "CDB", 11L to "Tesouro", 12L to "Ações")

    private fun mov(deb: Long, subDeb: Long?, cred: Long, subCred: Long?, valor: Long) =
        MovimentoSubconta(deb, subDeb, cred, subCred, valor)

    @Test
    fun somaAportesResgatesETransferenciasEntreSubcontas() {
        val movimentos = listOf(
            mov(corrente, null, invest, 10, 1_000_00), // aporte no CDB
            mov(corrente, null, invest, 11, 500_00), // aporte no Tesouro
            mov(invest, 10, corrente, null, 200_00), // resgate do CDB
            mov(invest, 10, invest, 11, 100_00), // CDB -> Tesouro
            mov(corrente, null, 99, null, 50_00), // não envolve Investimentos
        )
        val r = saldosPorSubconta(invest, TipoConta.ATIVO, subs, movimentos)
        assertEquals(
            listOf(
                SaldoSubconta(10, "CDB", 700_00),
                SaldoSubconta(11, "Tesouro", 600_00),
                SaldoSubconta(12, "Ações", 0),
            ),
            r,
        )
    }

    @Test
    fun valorSemSubcontaApareceEmLinhaPropria() {
        val movimentos = listOf(
            mov(corrente, null, invest, 10, 300_00),
            mov(corrente, null, invest, null, 80_00),
        )
        val r = saldosPorSubconta(invest, TipoConta.ATIVO, subs.take(1), movimentos)
        assertEquals(listOf(SaldoSubconta(10, "CDB", 300_00), SaldoSubconta(null, "Sem subconta", 80_00)), r)
        assertEquals(380_00, r.sumOf { it.saldoCentavos })
    }
}
