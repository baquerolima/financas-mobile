package com.baquerolima.financas.data

import com.baquerolima.financas.domain.CategoriaResumo
import com.baquerolima.financas.domain.ChaveLancamento
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.ContaResumo
import com.baquerolima.financas.domain.GastoCategorizado
import com.baquerolima.financas.domain.LinhaCsv
import com.baquerolima.financas.domain.LinhaOrcamento
import com.baquerolima.financas.domain.NovoLancamento
import com.baquerolima.financas.domain.ResumoDisponivel
import com.baquerolima.financas.domain.montarOrcamento
import com.baquerolima.financas.domain.montarResumoDisponivel
import com.baquerolima.financas.domain.saldoCentavos
import com.baquerolima.financas.domain.TipoConta
import com.baquerolima.financas.domain.normalizarNome
import com.baquerolima.financas.domain.tipoDeduzido
import java.time.LocalDateTime

/** Cadastros e lançamentos que já existem, no formato que a importação de CSV compara. */
data class SituacaoAtual(
    val contas: List<ContaResumo>,
    val categorias: List<CategoriaResumo>,
    val chaves: Set<ChaveLancamento>,
)

class Repositorio(
    private val dao: FinancasDao,
    /** Roda o bloco numa transação do banco; nos testes pode simplesmente rodar o bloco. */
    private val emTransacao: suspend (suspend () -> Unit) -> Unit = { it() },
) {
    val lancamentos = dao.observarLancamentos()
    val contas = dao.observarContas()
    val categorias = dao.observarCategorias()
    val subcontas = dao.observarSubcontas()
    val todosOrcamentos = dao.observarTodosOrcamentos()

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

    /** Mesmo cálculo dos cards do topo da tela inicial, lido uma vez (usado pelo widget). */
    suspend fun resumoDisponivel(competencia: Competencia): ResumoDisponivel {
        val contas = dao.listarContas().filter { it.ativa }
        val movimentos = dao.listarLancamentos().filter { it.competencia == competencia.aaaamm }.map { it.movimento() }
        val saldos = contas.associate { it.id to saldoCentavos(it.id, it.tipo, movimentos) }
        return montarResumoDisponivel(contas.map { ContaResumo(it.id, it.nome, it.tipo) }, saldos)
    }

    /** Mesmas linhas da seção Orçamentos da tela inicial, lidas uma vez (usado pelo widget). */
    suspend fun orcamentoDaCompetencia(competencia: Competencia): List<LinhaOrcamento> {
        val categorias = dao.listarCategorias()
        return montarOrcamento(
            metas = dao.listarOrcamentos(competencia.aaaamm).associate { it.categoriaId to it.valorCentavos },
            gastos = dao.listarLancamentos()
                .filter { it.competencia == competencia.aaaamm }
                .map { GastoCategorizado(it.categoriaId, it.natureza, it.valorCentavos) },
            paiDe = categorias.associate { it.id to it.paiId },
            nomes = categorias.associate { it.id to it.nome },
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

    suspend fun criarSubconta(contaId: Long, nome: String): Long =
        dao.inserirSubconta(SubcontaEntity(contaId = contaId, nome = nome.trim()))

    suspend fun renomearSubconta(id: Long, nome: String) = dao.renomearSubconta(id, nome.trim())

    suspend fun criarCategoria(nome: String, paiId: Long?): Long =
        dao.inserirCategoria(CategoriaEntity(nome = nome.trim(), paiId = paiId))

    suspend fun buscarLancamento(id: Long): LancamentoEntity? = dao.buscarLancamento(id)

    /** Apaga só este lançamento (numa compra parcelada, as outras parcelas continuam). */
    suspend fun excluirLancamento(id: Long) = dao.excluirLancamento(id)

    suspend fun buscarCategoria(id: Long): CategoriaEntity? = dao.buscarCategoria(id)

    /** Grava um lançamento novo ou, com [id], substitui os dados de um já existente. */
    suspend fun salvar(l: NovoLancamento, id: Long? = null) {
        val entidade = entidade(l, id)
        if (id == null) dao.inserirLancamento(entidade) else dao.atualizarLancamento(entidade)
    }

    /**
     * Grava as parcelas de uma compra no cartão, de uma vez. Com [id] (editando um lançamento já
     * gravado), a 1ª parcela substitui esse lançamento e as demais são criadas.
     */
    suspend fun salvarParcelas(parcelas: List<NovoLancamento>, id: Long? = null) = emTransacao {
        if (id == null) {
            dao.inserirLancamentos(parcelas.map { entidade(it, null) })
        } else {
            dao.atualizarLancamento(entidade(parcelas.first(), id))
            dao.inserirLancamentos(parcelas.drop(1).map { entidade(it, null) })
        }
    }

    private fun entidade(l: NovoLancamento, id: Long?) = LancamentoEntity(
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
            subcontaDebitoId = l.subcontaDebitoId,
            subcontaCreditoId = l.subcontaCreditoId,
        )

    /** Contas, categorias e lançamentos atuais, para pré-visualizar uma importação. */
    suspend fun situacaoAtual(): SituacaoAtual {
        val contas = dao.listarContas()
        val nomeConta = contas.associate { it.id to it.nome }
        val categorias = dao.listarCategorias()
        val nomeCategoria = categorias.associate { it.id to it.nome }
        return SituacaoAtual(
            contas = contas.map { ContaResumo(it.id, it.nome, it.tipo) },
            categorias = categorias.map { CategoriaResumo(it.nome, it.paiId?.let(nomeCategoria::get)) },
            chaves = dao.listarLancamentos().map {
                ChaveLancamento.de(
                    it.data, it.valorCentavos, it.descricao,
                    nomeConta[it.contaDebitoId].orEmpty(), nomeConta[it.contaCreditoId].orEmpty(),
                )
            }.toSet(),
        )
    }

    /**
     * Grava as linhas importadas de uma vez (ou nada, se algo falhar). Contas, categorias e
     * subcategorias que não existem são criadas pelo nome; contas novas ganham o tipo deduzido
     * pela natureza (dá para mudar depois na tela de Contas).
     */
    suspend fun importar(linhas: List<LinhaCsv>) = emTransacao {
        val contas = dao.listarContas().associateTo(mutableMapOf()) { normalizarNome(it.nome) to it.id }
        val categorias = dao.listarCategorias()
        val raizes = categorias.filter { it.paiId == null }
            .associateTo(mutableMapOf()) { normalizarNome(it.nome) to it.id }
        val subs = categorias.filter { it.paiId != null }
            .associateTo(mutableMapOf()) { (it.paiId!! to normalizarNome(it.nome)) to it.id }

        suspend fun conta(nome: String, linha: LinhaCsv, debito: Boolean): Long =
            contas.getOrPut(normalizarNome(nome)) { criarConta(nome, tipoDeduzido(nome, linha.natureza, debito)) }

        suspend fun categoria(l: LinhaCsv): Long? {
            val nomeCat = l.categoria ?: return null
            val pai = raizes.getOrPut(normalizarNome(nomeCat)) { criarCategoria(nomeCat, null) }
            val nomeSub = l.subcategoria ?: return pai
            return subs.getOrPut(pai to normalizarNome(nomeSub)) { criarCategoria(nomeSub, pai) }
        }

        val entidades = linhas.map { l ->
            LancamentoEntity(
                data = l.data,
                descricao = l.descricao,
                valorCentavos = l.valorCentavos,
                contaDebitoId = conta(l.contaDebito, l, debito = true),
                contaCreditoId = conta(l.contaCredito, l, debito = false),
                categoriaId = categoria(l),
                natureza = l.natureza,
                competencia = l.competencia.aaaamm,
                recorrente = l.recorrente,
                escopo = l.escopo,
            )
        }
        dao.inserirLancamentos(entidades)
    }

    /** Lê tudo o que o backup guarda (o "Dia de início" vem das preferências, fora do banco). */
    suspend fun dadosParaBackup(agora: LocalDateTime): DadosBackup = DadosBackup(
        geradoEm = agora,
        contas = dao.listarContas(),
        subcontas = dao.listarSubcontas(),
        categorias = dao.listarCategorias(),
        lancamentos = dao.listarLancamentos(),
        orcamentos = dao.listarTodosOrcamentos(),
    )

    /**
     * Troca todos os dados atuais pelos do backup, de uma vez (se algo falhar, nada muda).
     * Os ids são mantidos, então os lançamentos voltam ligados às mesmas contas e categorias.
     */
    suspend fun restaurar(d: DadosBackup) = emTransacao {
        dao.apagarLancamentos()
        dao.apagarOrcamentos()
        dao.apagarSubcontas()
        dao.apagarCategorias()
        dao.apagarContas()
        dao.inserirContas(d.contas)
        dao.inserirSubcontas(d.subcontas)
        dao.inserirCategorias(FormatoBackup.categoriasPaisPrimeiro(d.categorias))
        dao.inserirLancamentos(d.lancamentos)
        dao.gravarOrcamentos(d.orcamentos)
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
