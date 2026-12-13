package com.baquerolima.financas.domain

/** Natureza econômica do lançamento. Transferências ficam fora dos totais de despesa/renda. */
enum class Natureza { RENDA, DESPESA, INVESTIMENTO, TRANSFERENCIA }

/**
 * Tipo contábil da conta. Cartão de crédito é uma conta de PASSIVO.
 * EXTERNA é uma conta de terceiros (pessoa, empresa) e se comporta como PASSIVO no saldo.
 * O nome do enum é o que fica gravado no banco: não renomear os existentes.
 */
enum class TipoConta { ATIVO, PASSIVO, EXTERNA, RECEITA, DESPESA, PATRIMONIO_LIQUIDO }

/** A quem o lançamento se refere. */
enum class Escopo { PESSOAL, FAMILIA }

/**
 * Mês de competência (MM/AAAA), informado à mão e independente da data do lançamento.
 * Guardado como inteiro AAAAMM (ex.: 202612) para ordenar e filtrar fácil no banco.
 */
@JvmInline
value class Competencia(val aaaamm: Int) {
    init {
        require(mes in 1..12) { "Mês inválido em $aaaamm" }
    }

    val ano: Int get() = aaaamm / 100
    val mes: Int get() = aaaamm % 100

    override fun toString(): String = "%02d/%04d".format(mes, ano)

    /** Mês anterior (12/2025 vem antes de 01/2026). */
    fun anterior(): Competencia = if (mes == 1) de(12, ano - 1) else de(mes - 1, ano)

    /** Mês seguinte (01/2027 vem depois de 12/2026). */
    fun proxima(): Competencia = if (mes == 12) de(1, ano + 1) else de(mes + 1, ano)

    companion object {
        fun de(mes: Int, ano: Int) = Competencia(ano * 100 + mes)

        /** Converte "MM/AAAA" em Competencia. */
        fun parse(texto: String): Competencia {
            val (m, a) = texto.trim().split("/").map { it.toInt() }
            return de(m, a)
        }
    }
}
