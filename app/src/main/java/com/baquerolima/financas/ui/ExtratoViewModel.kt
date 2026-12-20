package com.baquerolima.financas.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baquerolima.financas.data.CategoriaEntity
import com.baquerolima.financas.data.ContaEntity
import com.baquerolima.financas.data.LancamentoEntity
import com.baquerolima.financas.data.Repositorio
import com.baquerolima.financas.data.SubcontaEntity
import com.baquerolima.financas.domain.LinhaExtrato
import com.baquerolima.financas.domain.extrato
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class ExtratoEstado(
    val conta: ContaEntity? = null,
    /** Mais recente primeiro, como num extrato de app de banco. */
    val linhas: List<LinhaExtrato<LancamentoEntity>> = emptyList(),
    val saldoCentavos: Long = 0,
    val contas: Map<Long, ContaEntity> = emptyMap(),
    val categorias: Map<Long, CategoriaEntity> = emptyMap(),
    val subcontas: Map<Long, SubcontaEntity> = emptyMap(),
    val carregado: Boolean = false,
)

class ExtratoViewModel(repositorio: Repositorio, contaId: Long) : ViewModel() {
    val estado: StateFlow<ExtratoEstado> =
        combine(
            repositorio.contas, repositorio.categorias, repositorio.subcontas, repositorio.lancamentosDaConta(contaId),
        ) { contas, categorias, subcontas, lancamentos ->
            val conta = contas.firstOrNull { it.id == contaId }
            val linhas = conta?.let { extrato(contaId, it.tipo, lancamentos) { l -> l.movimento() } }.orEmpty()
            ExtratoEstado(
                conta = conta,
                linhas = linhas.asReversed(),
                saldoCentavos = linhas.lastOrNull()?.saldoAposCentavos ?: 0,
                contas = contas.associateBy { it.id },
                categorias = categorias.associateBy { it.id },
                subcontas = subcontas.associateBy { it.id },
                carregado = true,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExtratoEstado())
}
