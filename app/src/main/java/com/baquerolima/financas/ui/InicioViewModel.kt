package com.baquerolima.financas.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baquerolima.financas.data.CategoriaEntity
import com.baquerolima.financas.data.ContaEntity
import com.baquerolima.financas.data.OrcamentoEntity
import com.baquerolima.financas.data.LancamentoEntity
import com.baquerolima.financas.data.Repositorio
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.ContaResumo
import com.baquerolima.financas.domain.ResumoDisponivel
import com.baquerolima.financas.domain.montarResumoDisponivel
import com.baquerolima.financas.domain.GastoCategorizado
import com.baquerolima.financas.domain.GrupoCategoria
import com.baquerolima.financas.domain.agruparPorCategoria
import com.baquerolima.financas.domain.LinhaOrcamento
import com.baquerolima.financas.domain.InicioCompetencia
import com.baquerolima.financas.domain.montarOrcamento
import com.baquerolima.financas.domain.saldoCentavos
import com.baquerolima.financas.domain.MovimentoSubconta
import com.baquerolima.financas.domain.SaldoSubconta
import com.baquerolima.financas.domain.normalizarNome
import com.baquerolima.financas.domain.saldosPorSubconta
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class InicioEstado(
    val competencia: Competencia = InicioCompetencia.PADRAO.competenciaDe(LocalDate.now()),
    val contas: List<ContaEntity> = emptyList(),
    val lancamentos: List<LancamentoEntity> = emptyList(),
    /** Lançamentos da competência agrupados por categoria principal e subcategoria. */
    val porCategoria: List<GrupoCategoria<LancamentoEntity>> = emptyList(),
    val saldos: Map<Long, Long> = emptyMap(),
    /** Cards do topo: conta corrente, Futuro, cartão e o saldo disponível da competência. */
    val resumo: ResumoDisponivel = montarResumoDisponivel(emptyList(), emptyMap()),
    /** Orçado vs. realizado da competência, por categoria principal. */
    val orcamento: List<LinhaOrcamento> = emptyList(),
    /** Categorias principais, para escolher onde definir uma meta. */
    val categoriasPrincipais: List<CategoriaEntity> = emptyList(),
    /** Competência anterior com metas, oferecida para copiar quando esta ainda não tem nenhuma. */
    val copiarOrcamentoDe: Competencia? = null,
    /**
     * Saldo de cada subconta da conta Investimentos somando todos os lançamentos, sem filtro de
     * competência. Vazio quando a conta não existe.
     */
    val investimentos: List<SaldoSubconta> = emptyList(),
)

class InicioViewModel(
    private val repositorio: Repositorio,
    inicioCompetencia: StateFlow<InicioCompetencia>,
) : ViewModel() {
    /** Competência escolhida na tela inicial; começa na competência de hoje, pelo dia de início configurado. */
    private val competencia = MutableStateFlow(inicioCompetencia.value.competenciaDe(LocalDate.now()))

    /**
     * Lançamentos e saldos: só os da competência escolhida. O saldo de cada conta é a
     * movimentação dela nessa competência, não o saldo acumulado.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val metasDoMes = competencia.flatMapLatest { comp ->
        repositorio.orcamentos(comp).map { metas ->
            Metas(comp, metas, if (metas.isEmpty()) repositorio.competenciaAnteriorComOrcamento(comp) else null)
        }
    }

    val estado: StateFlow<InicioEstado> =
        combine(repositorio.contas, repositorio.lancamentos, repositorio.categorias, metasDoMes, repositorio.subcontas) { contas, lancamentos, categorias, metas, subcontas ->
            val comp = metas.competencia
            val doMes = lancamentos.filter { it.competencia == comp.aaaamm }
            val movimentos = doMes.map { it.movimento() }
            val saldos = contas.associate { it.id to saldoCentavos(it.id, it.tipo, movimentos) }
            InicioEstado(
                competencia = comp,
                contas = contas,
                lancamentos = doMes,
                porCategoria = agruparPorCategoria(
                    doMes,
                    categoriaDe = { it.categoriaId },
                    valorDe = { it.valorCentavos },
                    paiDe = categorias.associate { it.id to it.paiId },
                    nomes = categorias.associate { it.id to it.nome },
                ),
                saldos = saldos,
                resumo = montarResumoDisponivel(contas.map { ContaResumo(it.id, it.nome, it.tipo) }, saldos),
                orcamento = montarOrcamento(
                    metas = metas.lista.associate { it.categoriaId to it.valorCentavos },
                    gastos = doMes.map { GastoCategorizado(it.categoriaId, it.natureza, it.valorCentavos) },
                    paiDe = categorias.associate { it.id to it.paiId },
                    nomes = categorias.associate { it.id to it.nome },
                ),
                categoriasPrincipais = categorias.filter { it.paiId == null },
                copiarOrcamentoDe = metas.copiarDe,
                investimentos = contas.firstOrNull { normalizarNome(it.nome) == "investimentos" }?.let { conta ->
                    saldosPorSubconta(
                        contaId = conta.id,
                        tipo = conta.tipo,
                        subcontas = subcontas.filter { it.contaId == conta.id }.map { it.id to it.nome },
                        movimentos = lancamentos.map {
                            MovimentoSubconta(it.contaDebitoId, it.subcontaDebitoId, it.contaCreditoId, it.subcontaCreditoId, it.valorCentavos)
                        },
                    )
                }.orEmpty(),
            )
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InicioEstado())

    fun escolherCompetencia(c: Competencia) {
        competencia.value = c
    }

    fun definirMeta(categoriaId: Long, valorCentavos: Long?) {
        val comp = competencia.value
        viewModelScope.launch { repositorio.definirOrcamento(categoriaId, comp, valorCentavos) }
    }

    fun copiarMetas(de: Competencia) {
        val comp = competencia.value
        viewModelScope.launch { repositorio.copiarOrcamentos(de, comp) }
    }

    private data class Metas(val competencia: Competencia, val lista: List<OrcamentoEntity>, val copiarDe: Competencia?)

    init {
        viewModelScope.launch { repositorio.garantirContasIniciais() }
        // Se o dia de início mudar, a tela inicial volta para a competência de hoje pela nova regra.
        viewModelScope.launch {
            inicioCompetencia.drop(1).collect { competencia.value = it.competenciaDe(LocalDate.now()) }
        }
    }
}
