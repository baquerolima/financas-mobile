package com.baquerolima.financas.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class InicioCompetenciaTest {
    private fun d(dia: Int, mes: Int, ano: Int = 2026) = LocalDate.of(ano, mes, dia)
    private fun c(mes: Int, ano: Int = 2026) = Competencia.de(mes, ano)

    @Test
    fun padraoEhOMesDoCalendario() {
        val p = InicioCompetencia.PADRAO
        assertEquals(c(12), p.competenciaDe(d(1, 12)))
        assertEquals(c(12), p.competenciaDe(d(31, 12)))
        assertEquals(d(1, 12), p.inicioDe(c(12)))
        assertEquals(d(31, 12), p.fimDe(c(12)))
    }

    @Test
    fun mesAtual() {
        val p = InicioCompetencia(dia = 5, mesAnterior = false)
        assertEquals(c(11), p.competenciaDe(d(4, 12)))
        assertEquals(c(12), p.competenciaDe(d(5, 12)))
        assertEquals(c(12), p.competenciaDe(d(4, 1, 2027)))
        assertEquals(c(1, 2027), p.competenciaDe(d(5, 1, 2027)))
        assertEquals(d(4, 1, 2027), p.fimDe(c(12)))
    }

    @Test
    fun mesAnterior() {
        val p = InicioCompetencia(dia = 25, mesAnterior = true)
        assertEquals(c(12), p.competenciaDe(d(24, 12)))
        assertEquals(c(1, 2027), p.competenciaDe(d(25, 12)))
        assertEquals(c(1, 2027), p.competenciaDe(d(24, 1, 2027)))
        assertEquals(d(25, 12), p.inicioDe(c(1, 2027)))
    }

    @Test
    fun diaMaiorQueOMesUsaOUltimoDia() {
        val p = InicioCompetencia(dia = 31, mesAnterior = false)
        assertEquals(d(28, 2), p.inicioDe(c(2)))
        assertEquals(c(1), p.competenciaDe(d(27, 2)))
        assertEquals(c(2), p.competenciaDe(d(28, 2)))
        assertEquals(c(2), p.competenciaDe(d(30, 3)))
        assertEquals(c(3), p.competenciaDe(d(31, 3)))
        val q = InicioCompetencia(dia = 30, mesAnterior = true)
        assertEquals(d(28, 2), q.inicioDe(c(3)))
        assertEquals(c(3), q.competenciaDe(d(1, 3)))
        assertEquals(c(2), q.competenciaDe(d(27, 2)))
    }
}
