package com.baquerolima.financas.domain

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Configuração "Dia de início da competência": em que dia começa cada competência.
 *
 * - [mesAnterior] = false ("mês atual"): a competência 01/2027 começa no [dia] de janeiro de 2027.
 * - [mesAnterior] = true ("mês anterior"): a competência 01/2027 começa no [dia] de dezembro de 2026.
 *
 * O padrão (dia 1, mês atual) é o mês do calendário. Num mês mais curto que o [dia]
 * (ex.: dia 31 em fevereiro), a competência começa no último dia desse mês.
 */
data class InicioCompetencia(val dia: Int = 1, val mesAnterior: Boolean = false) {
    init {
        require(dia in DIAS) { "Dia de início inválido: $dia" }
    }

    /** Primeiro dia da [competencia] segundo esta configuração. */
    fun inicioDe(competencia: Competencia): LocalDate {
        val mes = YearMonth.of(competencia.ano, competencia.mes).let { if (mesAnterior) it.minusMonths(1) else it }
        return mes.atDay(minOf(dia, mes.lengthOfMonth()))
    }

    /** Último dia da [competencia] (véspera do início da seguinte). */
    fun fimDe(competencia: Competencia): LocalDate = inicioDe(competencia.proxima()).minusDays(1)

    /** Competência em que a [data] cai. */
    fun competenciaDe(data: LocalDate): Competencia {
        val doMes = Competencia.de(data.monthValue, data.year)
        val candidata = if (mesAnterior) doMes.proxima() else doMes
        return if (data < inicioDe(candidata)) candidata.anterior() else candidata
    }

    /**
     * Quantos dias faltam para acabar a competência em que [hoje] cai, contando o próprio dia
     * de hoje: no último dia da competência dá 1.
     */
    fun diasAteFim(hoje: LocalDate): Int =
        ChronoUnit.DAYS.between(hoje, fimDe(competenciaDe(hoje))).toInt() + 1

    companion object {
        val DIAS = 1..31
        val PADRAO = InicioCompetencia()
    }
}
