package com.baquerolima.financas.data

import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.NovoLancamento
import com.baquerolima.financas.domain.TipoConta

class Repositorio(private val dao: FinancasDao) {
    val lancamentos = dao.observarLancamentos()
    val contas = dao.observarContas()
    val categorias = dao.observarCategorias()

    fun orcamentos(competencia: Competencia) = dao.observarOrcamentos(competencia.aaaamm)

    /** Define a meta da categoria na competência; null ou zero remove a meta. */
    suspend fun definirOrcamento(categoriaId: Long, competencia: Competencia, valorCentavos: Long?) {
        if (valorCentavos == null || valorCentavos <= 0) dao.apagarOrcamento(categoriaId, competencia.aaaamm)
        else dao.gravarOrcamentos(listOf(OrcamentoEntity(categoriaId, competencia.aaaamm, valorCentavos)))
    }

    /** Competência anterior mais recente que tem metas, para oferecer copiar. */
    suspend fun competenciaAnteriorComOrcamento(competencia: Competencia): Competencia? =
        dao.competenciaAnteriorComOrcamento(competencia.aaaamm)?.let { Competencia(it) }

    /** Copia as metas de [origem] para [destino], sem sobrescrever as que o destino já tem. */
    suspend fun copiarOrcamentos(origem: Competencia, destino: Competencia) {
        val existentes = dao.listarOrcamentos(destino.aaaamm).map { it.categoriaId }.toSet()
        dao.gravarOrcamentos(
            dao.listarOrcamentos(origem.aaaamm)
                .filter { it.categoriaId !in existentes }
                .map { it.copy(competencia = destino.aaaamm) },
        )
    }

    fun lancamentosDaConta(contaId: Long) = dao.observarLancamentosDaConta(contaId)

    /** Na primeira abertura cria um plano de contas mínimo, para já ter onde lançar. */
    suspend fun garantirContasIniciais() {
        if (dao.contarContas() == 0) {
            dao.inserirContas(
                listOf(
                    ContaEntity(nome = "Conta corrente", tipo = TipoConta.ATIVO),
                    ContaEntity(nome = "Carteira", tipo = TipoConta.ATIVO),
                    ContaEntity(nome = "Investimentos", tipo = TipoConta.ATIVO),
                    ContaEntity(nome = "Cartão de crédito", tipo = TipoConta.PASSIVO),
                    ContaEntity(nome = "Salário", tipo = TipoConta.RECEITA),
                    ContaEntity(nome = "Despesas gerais", tipo = TipoConta.DESPESA),
                    ContaEntity(nome = "Saldo inicial", tipo = TipoConta.PATRIMONIO_LIQUIDO),
                ),
            )
        }
        if (dao.contarCategorias() == 0) {
            for ((categoria, subs) in CATEGORIAS_INICIAIS) {
                val paiId = dao.inserirCategoria(CategoriaEntity(nome = categoria))
                subs.forEach { dao.inserirCategoria(CategoriaEntity(nome = it, paiId = paiId)) }
            }
        }
    }

    suspend fun criarConta(nome: String, tipo: TipoConta, oculta: Boolean = false): Long =
        dao.inserirConta(ContaEntity(nome = nome.trim(), tipo = tipo, oculta = oculta))

    /** Altera nome, tipo e visibilidade; os lançamentos continuam ligados à conta pelo id. */
    suspend fun atualizarConta(conta: ContaEntity) = dao.atualizarConta(conta.copy(nome = conta.nome.trim()))

    suspend fun criarCategoria(nome: String, paiId: Long?): Long =
        dao.inserirCategoria(CategoriaEntity(nome = nome.trim(), paiId = paiId))

    suspend fun buscarLancamento(id: Long): LancamentoEntity? = dao.buscarLancamento(id)

    suspend fun buscarCategoria(id: Long): CategoriaEntity? = dao.buscarCategoria(id)

    /** Grava um lançamento novo ou, com [id], substitui os dados de um já existente. */
    suspend fun salvar(l: NovoLancamento, id: Long? = null) {
        val entidade = LancamentoEntity(
            id = id ?: 0,
            data = l.data,
            descricao = l.descricao,
            valorCentavos = l.valorCentavos,
            contaDebitoId = l.contaDebitoId,
            contaCreditoId = l.contaCreditoId,
            categoriaId = l.categoriaId,
            natureza = l.natureza,
            competencia = l.competencia.aaaamm,
            recorrente = l.recorrente,
            escopo = l.escopo,
        )
        if (id == null) dao.inserirLancamento(entidade) else dao.atualizarLancamento(entidade)
    }

    private companion object {
        /** Ponto de partida; dá para criar outras direto na tela de cadastro. */
        val CATEGORIAS_INICIAIS = listOf(
            "Moradia" to listOf("Aluguel", "Condomínio", "Energia", "Água", "Internet"),
            "Alimentação" to listOf("Mercado", "Restaurante", "Delivery"),
            "Transporte" to listOf("Combustível", "Aplicativo", "Manutenção"),
            "Saúde" to listOf("Plano de saúde", "Farmácia", "Consultas"),
            "Educação" to listOf("Escola", "Cursos"),
            "Lazer" to listOf("Viagens", "Assinaturas"),
            "Renda" to listOf("Salário", "Outras rendas"),
            "Investimentos" to listOf("Aportes", "Resgates"),
        )
    }
}
