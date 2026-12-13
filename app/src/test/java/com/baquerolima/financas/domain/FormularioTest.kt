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

    @Test fun competenciaAnteriorEProxima() {
        assertEquals("11/2026", Competencia.de(12, 2026).anterior().toString())
        assertEquals("12/2025", Competencia.de(1, 2026).anterior().toString())
        assertEquals("01/2027", Competencia.de(12, 2026).proxima().toString())
        assertEquals("07/2026", Competencia.de(6, 2026).proxima().toString())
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

    @Test fun valorParaEdicaoVoltaIgualPeloParse() {
        assertEquals("1234,56", valorParaEdicao(123_456L))
        assertEquals("0,05", valorParaEdicao(5L))
        assertEquals("12,50", valorParaEdicao(1_250L))
        listOf(1L, 99L, 100L, 123_456L, 1_234_567_89L).forEach {
            assertEquals(it, parseValorCentavos(valorParaEdicao(it)))
        }
    }

    @Test fun separarCategoriaEmCategoriaESubcategoria() {
        assertEquals(null to null, separarCategoria(null, null))
        assertEquals(7L to null, separarCategoria(7L, null))
        assertEquals(3L to 7L, separarCategoria(7L, 3L))
    }
}
