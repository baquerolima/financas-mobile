package com.baquerolima.financas.domain

import java.text.Normalizer

/** Uma conta do resumo de saldo disponível: o saldo como aparece na tela, ou null se a conta não existe. */
data class CartaoSaldo(val contaId: Long?, val nome: String, val tipo: TipoConta?, val saldoCentavos: Long)

/** Os 4 cards do topo da tela inicial: conta corrente, Futuro, cartão de crédito e o disponível. */
data class ResumoDisponivel(
    val contaCorrente: CartaoSaldo,
    val futuro: CartaoSaldo,
    val cartao: CartaoSaldo,
    /**
     * Saldo disponível = soma das três contas. Ativos somam; Passivo/Externas (o cartão) diminuem,
     * porque o saldo deles na tela é a dívida (positivo quando a fatura cresce).
     */
    val disponivelCentavos: Long,
)

/** Conta mínima para montar o resumo, independente do Room. */
data class ContaResumo(val id: Long, val nome: String, val tipo: TipoConta)

/** "Cartão de Crédito" -> "cartao de credito"; hífens e espaços repetidos viram um espaço. */
fun normalizarNome(nome: String): String =
    Normalizer.normalize(nome, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase()
        .replace(Regex("[-_\\s]+"), " ")
        .trim()

/**
 * Acha a conta pelo nome cadastrado: primeiro o nome exato (sem acento/maiúscula/hífen),
 * depois o primeiro nome que contém o termo. Entre várias, prefere Ativo/Passivo às contas de resultado.
 */
fun acharConta(contas: List<ContaResumo>, vararg termos: String): ContaResumo? {
    val alvos = termos.map(::normalizarNome)
    val ordenadas = contas.sortedBy { if (it.tipo == TipoConta.ATIVO || it.tipo == TipoConta.PASSIVO) 0 else 1 }
    return ordenadas.firstOrNull { normalizarNome(it.nome) in alvos }
        ?: alvos.firstNotNullOfOrNull { alvo -> ordenadas.firstOrNull { normalizarNome(it.nome).contains(alvo) } }
}

/** Quanto o saldo exibido de uma conta pesa no disponível: Passivo e Externas entram subtraindo. */
fun contribuicaoNoDisponivel(tipo: TipoConta?, saldoCentavos: Long): Long = when (tipo) {
    TipoConta.PASSIVO, TipoConta.EXTERNA -> -saldoCentavos
    null -> 0
    else -> saldoCentavos
}

/** Monta os cards com os saldos da competência ([saldos] = saldo exibido de cada conta por id). */
fun montarResumoDisponivel(contas: List<ContaResumo>, saldos: Map<Long, Long>): ResumoDisponivel {
    fun cartao(rotulo: String, conta: ContaResumo?) =
        CartaoSaldo(conta?.id, conta?.nome ?: rotulo, conta?.tipo, conta?.let { saldos[it.id] } ?: 0L)

    val corrente = cartao("Conta corrente", acharConta(contas, "conta corrente", "corrente"))
    val futuro = cartao("Futuro", acharConta(contas, "futuro"))
    val cartaoCredito = cartao("Cartão de crédito", acharConta(contas, "cartao de credito", "cartao"))
    val total = listOf(corrente, futuro, cartaoCredito)
        .distinctBy { it.contaId ?: it.nome }
        .sumOf { contribuicaoNoDisponivel(it.tipo, it.saldoCentavos) }
    return ResumoDisponivel(corrente, futuro, cartaoCredito, total)
}
