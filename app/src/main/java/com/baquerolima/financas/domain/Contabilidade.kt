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
 * (e as contas Externas, que funcionam como Passivo) crescem quando o valor sai deles (débito): a dívida do cartão aumenta a cada compra, por exemplo.
 */
fun saldoCentavos(contaId: Long, tipo: TipoConta, movimentos: List<Movimento>): Long =
    movimentos.sumOf { efeitoNoSaldo(contaId, tipo, it) }

/**
 * Quanto um movimento altera o saldo da conta: positivo aumenta, negativo reduz, zero não a envolve.
 * Numa conta corrente (Ativo) entrada é + e saída é −; no cartão (Passivo) compra é + (a dívida cresce)
 * e pagamento da fatura é −, como numa fatura de banco.
 */
fun efeitoNoSaldo(contaId: Long, tipo: TipoConta, m: Movimento): Long {
    var entra = 0L
    if (m.contaCreditoId == contaId) entra += m.valorCentavos
    if (m.contaDebitoId == contaId) entra -= m.valorCentavos
    return when (tipo) {
        TipoConta.ATIVO, TipoConta.DESPESA -> entra
        TipoConta.PASSIVO, TipoConta.EXTERNA, TipoConta.RECEITA, TipoConta.PATRIMONIO_LIQUIDO -> -entra
    }
}

/** Uma linha do extrato: o item original, seu efeito no saldo e o saldo logo depois dele. */
data class LinhaExtrato<T>(val item: T, val valorCentavos: Long, val saldoAposCentavos: Long)

/**
 * Extrato de uma conta. [itens] deve vir em ordem cronológica (mais antigo primeiro); itens que
 * não envolvem a conta são descartados. O resultado mantém a ordem cronológica.
 */
fun <T> extrato(contaId: Long, tipo: TipoConta, itens: List<T>, movimento: (T) -> Movimento): List<LinhaExtrato<T>> {
    var saldo = 0L
    return itens.mapNotNull { item ->
        val m = movimento(item)
        if (m.contaDebitoId != contaId && m.contaCreditoId != contaId) return@mapNotNull null
        val valor = efeitoNoSaldo(contaId, tipo, m)
        saldo += valor
        LinhaExtrato(item, valor, saldo)
    }
}

private val formatoReal: NumberFormat = NumberFormat.getCurrencyInstance(Locale.of("pt", "BR"))

/** 123456 -> "R$ 1.234,56". Valores sempre em centavos para evitar erro de arredondamento. */
fun formatarCentavos(centavos: Long): String =
    synchronized(formatoReal) { formatoReal.format(centavos / 100.0) }
