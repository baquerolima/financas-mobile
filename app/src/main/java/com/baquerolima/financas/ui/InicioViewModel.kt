package com.baquerolima.financas.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baquerolima.financas.data.ContaEntity
import com.baquerolima.financas.data.LancamentoEntity
import com.baquerolima.financas.data.Repositorio
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.competenciaDe
import com.baquerolima.financas.domain.saldoCentavos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class InicioEstado(
    val competencia: Competencia = competenciaDe(LocalDate.now()),
    val contas: List<ContaEntity> = emptyList(),
    val lancamentos: List<LancamentoEntity> = emptyList(),
    val saldos: Map<Long, Long> = emptyMap(),
)

class InicioViewModel(private val repositorio: Repositorio) : ViewModel() {
    /** Competência escolhida na tela inicial; começa no mês atual. */
    private val competencia = MutableStateFlow(competenciaDe(LocalDate.now()))

    /**
     * Lançamentos: só os da competência escolhida.
     * Saldos: acumulados até o fim da competência escolhida (inclui todos os meses anteriores).
     */
    val estado: StateFlow<InicioEstado> =
        combine(repositorio.contas, repositorio.lancamentos, competencia) { contas, lancamentos, comp ->
            val movimentos = lancamentos.filter { it.competencia <= comp.aaaamm }.map { it.movimento() }
            InicioEstado(
                competencia = comp,
                contas = contas,
                lancamentos = lancamentos.filter { it.competencia == comp.aaaamm },
                saldos = contas.associate { it.id to saldoCentavos(it.id, it.tipo, movimentos) },
            )
        }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InicioEstado())

    fun escolherCompetencia(c: Competencia) {
        competencia.value = c
    }

    init {
        viewModelScope.launch { repositorio.garantirContasIniciais() }
    }
}
