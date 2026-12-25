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
}
