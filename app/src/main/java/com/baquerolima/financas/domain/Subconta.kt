package com.baquerolima.financas.domain

/**
 * O campo "Subconta" aparece no lançamento quando a conta escolhida já tem subcontas, ou quando é
 * a conta "Investimentos" (para dar para criar a primeira subconta direto no cadastro).
 */
fun mostrarSubcontas(nomeConta: String?, quantidadeSubcontas: Int): Boolean =
    quantidadeSubcontas > 0 || (nomeConta != null && normalizarNome(nomeConta) == "investimentos")

/** Um lançamento visto pelo lado das subcontas: as contas e subcontas de débito e crédito e o valor. */
data class MovimentoSubconta(
    val contaDebitoId: Long,
    val subcontaDebitoId: Long?,
    val contaCreditoId: Long,
    val subcontaCreditoId: Long?,
    val valorCentavos: Long,
)

/** Saldo de uma subconta; [subcontaId] nulo = parte da conta lançada sem subconta. */
data class SaldoSubconta(val subcontaId: Long?, val nome: String, val saldoCentavos: Long)

/**
 * Saldo de cada subconta da conta [contaId], somando todos os [movimentos] recebidos (sem filtro
 * de competência), com o mesmo sinal do saldo da conta (ver [efeitoNoSaldo]). Lista todas as
 * [subcontas] na ordem dada, mesmo com saldo zero; a linha "Sem subconta" só aparece quando há
 * valor lançado na conta sem subconta e esse saldo não é zero. A soma das linhas é o saldo da conta.
 */
fun saldosPorSubconta(
    contaId: Long,
    tipo: TipoConta,
    subcontas: List<Pair<Long, String>>,
    movimentos: List<MovimentoSubconta>,
): List<SaldoSubconta> {
    val saldos = HashMap<Long?, Long>()
    for (m in movimentos) {
        // Cada lado afeta a subconta daquele lado; trata os dois lados separadamente para que
        // uma transferência entre subcontas da mesma conta mexa nas duas.
        if (m.contaCreditoId == contaId) {
            val lado = Movimento(-1, contaId, m.valorCentavos)
            saldos.merge(m.subcontaCreditoId, efeitoNoSaldo(contaId, tipo, lado), Long::plus)
        }
        if (m.contaDebitoId == contaId) {
            val lado = Movimento(contaId, -1, m.valorCentavos)
            saldos.merge(m.subcontaDebitoId, efeitoNoSaldo(contaId, tipo, lado), Long::plus)
        }
    }
    val linhas = subcontas.map { (id, nome) -> SaldoSubconta(id, nome, saldos[id] ?: 0) }
    // Lançamentos que apontam para subconta de outra conta (não deveria acontecer) ficam em "Sem subconta".
    val conhecidas = subcontas.map { it.first }.toSet()
    val semSubconta = saldos.filterKeys { it == null || it !in conhecidas }.values.sum()
    return if (semSubconta != 0L) linhas + SaldoSubconta(null, "Sem subconta", semSubconta) else linhas
}
