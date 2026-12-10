package com.baquerolima.financas.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FormularioTest {
    @Test fun valoresNoFormatoBrasileiro() {
        assertEquals(123_456L, parseValorCentavos("1.234,56"))
        assertEquals(123_456L, parseValorCentavos("1234,56"))
        assertEquals(1_250L, parseValorCentavos("12,5"))
        assertEquals(1_200L, parseValorCentavos("R$ 12"))
        assertEquals(1_234_567L, parseValorCentavos("12.345,67"))
    }

    @Test fun pontoComoDecimalOuMilhar() {
        assertEquals(1_234L, parseValorCentavos("12.34"))
        assertEquals(123_400L, parseValorCentavos("1.234"))
        assertEquals(123_400_000L, parseValorCentavos("1.234.000"))
    }

    @Test fun valoresInvalidos() {
        assertNull(parseValorCentavos(""))
        assertNull(parseValorCentavos("0"))
        assertNull(parseValorCentavos("abc"))
        assertNull(parseValorCentavos("1,234"))
        assertNull(parseValorCentavos("-5"))
    }

    @Test fun competencia() {
        assertEquals(202703, parseCompetencia("03/2027")?.aaaamm)
        assertEquals(202703, parseCompetencia("3/2027")?.aaaamm)
        assertNull(parseCompetencia("13/2027"))
        assertNull(parseCompetencia("2027-03"))
        assertEquals("12/2026", competenciaDe(LocalDate.of(2026, 12, 10)).toString())
    }

    private val base = DadosFormulario(
        valor = "45,90",
        data = LocalDate.of(2026, 12, 10),
        descricao = " Mercado ",
        natureza = Natureza.DESPESA,
        contaDebitoId = 1,
        contaCreditoId = 2,
        categoriaId = 10,
        subcategoriaId = 11,
        competencia = "01/2027",
        recorrente = true,
        escopo = Escopo.FAMILIA,
    )

    @Test fun formularioValido() {
        val ok = validar(base) as ResultadoValidacao.Ok
        with(ok.lancamento) {
            assertEquals(4_590L, valorCentavos)
            assertEquals(11L, categoriaId) // subcategoria tem prioridade
            assertEquals(202701, competencia.aaaamm)
            assertEquals("Mercado", descricao)
            assertTrue(recorrente)
        }
    }

    @Test fun semSubcategoriaUsaCategoria() {
        val ok = validar(base.copy(subcategoriaId = null)) as ResultadoValidacao.Ok
        assertEquals(10L, ok.lancamento.categoriaId)
    }

    @Test fun errosDeValidacao() {
        val r = validar(base.copy(valor = "", contaCreditoId = 1, categoriaId = null, competencia = "1/27"))
        val erros = (r as ResultadoValidacao.Erros).erros
        assertEquals(setOf(Campo.VALOR, Campo.CONTA_CREDITO, Campo.CATEGORIA, Campo.COMPETENCIA), erros.keys)
    }

    @Test fun transferenciaDispensaCategoria() {
        val r = validar(base.copy(natureza = Natureza.TRANSFERENCIA, categoriaId = null, subcategoriaId = null))
        assertTrue(r is ResultadoValidacao.Ok)
    }
}
