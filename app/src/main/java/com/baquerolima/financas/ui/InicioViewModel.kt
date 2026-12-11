package com.baquerolima.financas.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baquerolima.financas.data.ContaEntity
import com.baquerolima.financas.data.LancamentoEntity
import com.baquerolima.financas.data.Repositorio
import com.baquerolima.financas.domain.saldoCentavos
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InicioEstado(
    val contas: List<ContaEntity> = emptyList(),
    val lancamentos: List<LancamentoEntity> = emptyList(),
    val saldos: Map<Long, Long> = emptyMap(),
)

class InicioViewModel(private val repositorio: Repositorio) : ViewModel() {
    val estado: StateFlow<InicioEstado> =
        combine(repositorio.contas, repositorio.lancamentos) { contas, lancamentos ->
            val movimentos = lancamentos.map { it.movimento() }
            InicioEstado(contas, lancamentos, contas.associate { it.id to saldoCentavos(it.id, it.tipo, movimentos) })
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InicioEstado())

    init {
        viewModelScope.launch { repositorio.garantirContasIniciais() }
    }
}
