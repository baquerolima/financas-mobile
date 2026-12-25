package com.baquerolima.financas.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baquerolima.financas.data.Repositorio
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.DespesasPorEscopo
import com.baquerolima.financas.domain.GastoPorEscopo
import com.baquerolima.financas.domain.despesasPorEscopo
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class AnalisesViewModel(repositorio: Repositorio) : ViewModel() {
    /** Despesas Família x Pessoal de cada competência com lançamentos; null enquanto o banco não respondeu. */
    val porEscopo: StateFlow<Map<Competencia, DespesasPorEscopo>?> =
        repositorio.lancamentos.map { lancamentos ->
            lancamentos
                .groupBy { Competencia(it.competencia) }
                .mapValues { (_, doMes) ->
                    despesasPorEscopo(doMes.map { GastoPorEscopo(it.escopo, it.natureza, it.valorCentavos) })
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
