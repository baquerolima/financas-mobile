package com.baquerolima.financas.domain

import java.text.NumberFormat
import java.util.Locale

/**
 * Um movimento de partida dobrada, na convenção do Alexandre (a do extrato bancário):
 * o valor é debitado da conta de débito (sai dela) e creditado na conta de crédito (entra nela).
 */
data class Movimento(val contaDebitoId: Long, val contaCreditoId: Long, val valorCentavos: Long)

/**
 * Saldo de uma conta a partir dos lançamentos.
 * Ativo e Despesa crescem quando recebem valor (crédito); Passivo, Receita e Patrimônio Líquido
 * crescem quando o valor sai deles (débito): a dívida do cartão aumenta a cada compra, por exemplo.
 */
fun saldoCentavos(contaId: Long, tipo: TipoConta, movimentos: List<Movimento>): Long {
    var debitos = 0L
    var creditos = 0L
    for (m in movimentos) {
        if (m.contaDebitoId == contaId) debitos += m.valorCentavos
        if (m.contaCreditoId == contaId) creditos += m.valorCentavos
    }
    return when (tipo) {
        TipoConta.ATIVO, TipoConta.DESPESA -> creditos - debitos
        TipoConta.PASSIVO, TipoConta.RECEITA, TipoConta.PATRIMONIO_LIQUIDO -> debitos - creditos
    }
}

private val formatoReal: NumberFormat = NumberFormat.getCurrencyInstance(Locale.of("pt", "BR"))

/** 123456 -> "R$ 1.234,56". Valores sempre em centavos para evitar erro de arredondamento. */
fun formatarCentavos(centavos: Long): String =
    synchronized(formatoReal) { formatoReal.format(centavos / 100.0) }
