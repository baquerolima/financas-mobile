package com.baquerolima.financas.data

import com.baquerolima.financas.domain.TipoConta

class Repositorio(private val dao: FinancasDao) {
    val lancamentos = dao.observarLancamentos()
    val contas = dao.observarContas()

    /** Na primeira abertura cria um plano de contas mínimo, para já ter onde lançar. */
    suspend fun garantirContasIniciais() {
        if (dao.contarContas() > 0) return
        dao.inserirContas(
            listOf(
                ContaEntity(nome = "Conta corrente", tipo = TipoConta.ATIVO),
                ContaEntity(nome = "Carteira", tipo = TipoConta.ATIVO),
                ContaEntity(nome = "Cartão de crédito", tipo = TipoConta.PASSIVO),
                ContaEntity(nome = "Salário", tipo = TipoConta.RECEITA),
                ContaEntity(nome = "Despesas gerais", tipo = TipoConta.DESPESA),
                ContaEntity(nome = "Saldo inicial", tipo = TipoConta.PATRIMONIO_LIQUIDO),
            ),
        )
    }
}
