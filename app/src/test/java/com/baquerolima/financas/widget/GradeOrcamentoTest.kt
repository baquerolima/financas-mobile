package com.baquerolima.financas.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GradeOrcamentoTest {
    @Test fun poucasMetasUsamUmaColunaEPreenchemAAltura() =
        assertEquals(GradeOrcamento(1, 50f), gradeOrcamento(150f, 3))

    @Test fun muitasMetasPassamParaDuasColunas() =
        assertEquals(GradeOrcamento(2, 50f), gradeOrcamento(150f, 5))

    @Test fun quandoNaoCabeMostraLinhasInteirasERola() =
        assertEquals(GradeOrcamento(2, 50f), gradeOrcamento(150f, 20))

    @Test fun widgetAltoVoltaParaUmaColunaComDetalhe() {
        val grade = gradeOrcamento(500f, 8)
        assertEquals(GradeOrcamento(1, 62.5f), grade)
        assertTrue(grade.mostraDetalhe)
        assertFalse(gradeOrcamento(500f, 12).mostraDetalhe)
    }

    @Test fun itemNaoCresceSemLimiteNemSomeEmEspacoMinimo() {
        assertEquals(84f, gradeOrcamento(500f, 1).alturaItemDp, 0f)
        assertEquals(GradeOrcamento(2, 40f), gradeOrcamento(20f, 4))
    }
}
