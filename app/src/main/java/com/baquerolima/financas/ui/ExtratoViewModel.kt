package com.baquerolima.financas.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baquerolima.financas.data.CategoriaEntity
import com.baquerolima.financas.data.ContaEntity
import com.baquerolima.financas.data.LancamentoEntity
import com.baquerolima.financas.data.Repositorio
import com.baquerolima.financas.data.SubcontaEntity
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.FiltroCategoria
import com.baquerolima.financas.domain.FiltroExtrato
import com.baquerolima.financas.domain.LadoLancamento
import com.baquerolima.financas.domain.LinhaExtrato
import com.baquerolima.financas.domain.OpcaoCategoria
import com.baquerolima.financas.domain.extrato
import com.baquerolima.financas.domain.opcoesDeCategoria
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class ExtratoEstado(
    val conta: ContaEntity? = null,
    /** Só as que passam no [filtro]; mais recente primeiro, como num extrato de app de banco. */
    val linhas: List<LinhaExtrato<LancamentoEntity>> = emptyList(),
    /** Saldo da conta com todos os lançamentos, mesmo com filtro. */
    val saldoCentavos: Long = 0,
    val filtro: FiltroExtrato = FiltroExtrato(),
    /** Quantos lançamentos a conta tem ao todo, sem filtro. */
    val totalLancamentos: Int = 0,
    /** Competências com lançamento nesta conta, da mais recente para a mais antiga. */
    val competencias: List<Competencia> = emptyList(),
    val opcoesCategoria: List<OpcaoCategoria> = emptyList(),
    val contas: Map<Long, ContaEntity> = emptyMap(),
    val categorias: Map<Long, CategoriaEntity> = emptyMap(),
    val subcontas: Map<Long, SubcontaEntity> = emptyMap(),
    val carregado: Boolean = false,
) {
    /** Quanto os lançamentos filtrados somam no saldo da conta. */
    val totalFiltradoCentavos: Long get() = linhas.sumOf { it.valorCentavos }
}

class ExtratoViewModel(repositorio: Repositorio, contaId: Long) : ViewModel() {
    private val filtro = MutableStateFlow(FiltroExtrato())

    val estado: StateFlow<ExtratoEstado> =
        combine(
            repositorio.contas, repositorio.categorias, repositorio.subcontas, repositorio.lancamentosDaConta(contaId), filtro,
        ) { contas, categorias, subcontas, lancamentos, filtro ->
            val conta = contas.firstOrNull { it.id == contaId }
            val linhas = conta?.let { extrato(contaId, it.tipo, lancamentos) { l -> l.movimento() } }.orEmpty()
            val paiDe = categorias.associate { it.id to it.paiId }
            ExtratoEstado(
                conta = conta,
                // O filtro entra depois do extrato pronto, para o saldo de cada linha continuar o real.
                linhas = linhas.asReversed().filter {
                    filtro.aceita(Competencia(it.item.competencia), it.item.categoriaId, paiDe) &&
                        filtro.aceitaLado(contaId, it.item.movimento())
                },
                saldoCentavos = linhas.lastOrNull()?.saldoAposCentavos ?: 0,
                filtro = filtro,
                totalLancamentos = linhas.size,
                competencias = linhas.map { it.item.competencia }.distinct().sortedDescending().map { Competencia(it) },
                opcoesCategoria = opcoesDeCategoria(
                    usadas = linhas.map { it.item.categoriaId }.distinct(),
                    paiDe = paiDe,
                    nomes = categorias.associate { it.id to it.nome },
                ),
                contas = contas.associateBy { it.id },
                categorias = categorias.associateBy { it.id },
                subcontas = subcontas.associateBy { it.id },
                carregado = true,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExtratoEstado())

    /** null = todas as competências. */
    fun filtrarCompetencia(competencia: Competencia?) = filtro.update { it.copy(competencia = competencia) }

    /** null = todas as categorias. */
    fun filtrarCategoria(categoria: FiltroCategoria?) = filtro.update { it.copy(categoria = categoria) }

    /** null = créditos e débitos. */
    fun filtrarLado(lado: LadoLancamento?) = filtro.update { it.copy(lado = lado) }

    fun limparFiltros() {
        filtro.value = FiltroExtrato()
    }
}
