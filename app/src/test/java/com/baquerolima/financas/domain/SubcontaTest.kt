package com.baquerolima.financas.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SubcontaTest {
    private val base = DadosFormulario(
        valor = "1.000,00",
        data = LocalDate.of(2026, 12, 20),
        descricao = "Aporte",
        natureza = Natureza.INVESTIMENTO,
        contaDebitoId = 1,
        contaCreditoId = 3,
        categoriaId = 10,
        subcategoriaId = null,
        competencia = "12/2026",
        recorrente = false,
        escopo = Escopo.PESSOAL,
    )

    @Test fun campoApareceEmInvestimentosOuQuandoHaSubcontas() {
        assertTrue(mostrarSubcontas("Investimentos", 0))
        assertTrue(mostrarSubcontas(" investimentos ", 0))
        assertTrue(mostrarSubcontas("Previdência", 2))
        assertFalse(mostrarSubcontas("Conta corrente", 0))
        assertFalse(mostrarSubcontas(null, 0))
    }

    @Test fun subcontasVaoParaOLancamento() {
        val ok = validar(base.copy(subcontaCreditoId = 7)) as ResultadoValidacao.Ok
        assertEquals(7L, ok.lancamento.subcontaCreditoId)
        assertEquals(null, ok.lancamento.subcontaDebitoId)
        // Parcelas mantêm as subcontas.
        assertTrue(parcelar(ok.lancamento, 3).all { it.subcontaCreditoId == 7L })
    }

    @Test fun mesmaContaSoEntreSubcontasDiferentes() {
        val mesma = base.copy(contaDebitoId = 3, contaCreditoId = 3)
        assertTrue(validar(mesma) is ResultadoValidacao.Erros)
        assertTrue(validar(mesma.copy(subcontaDebitoId = 7, subcontaCreditoId = 7)) is ResultadoValidacao.Erros)
        assertTrue(validar(mesma.copy(subcontaDebitoId = 7)) is ResultadoValidacao.Erros)
        val ok = validar(mesma.copy(subcontaDebitoId = 7, subcontaCreditoId = 8)) as ResultadoValidacao.Ok
        assertEquals(7L, ok.lancamento.subcontaDebitoId)
        assertEquals(8L, ok.lancamento.subcontaCreditoId)
    }
}
