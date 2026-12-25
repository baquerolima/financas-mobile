package com.baquerolima.financas.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baquerolima.financas.data.Repositorio
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.DespesasDaCategoria
import com.baquerolima.financas.domain.DespesasPorEscopo
import com.baquerolima.financas.domain.Escopo
import com.baquerolima.financas.domain.GastoCategorizado
import com.baquerolima.financas.domain.GastoPorEscopo
import com.baquerolima.financas.domain.despesasPorCategoria
import com.baquerolima.financas.domain.despesasPorEscopo
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Análises de uma competência. */
data class AnaliseCompetencia(
    val porEscopo: DespesasPorEscopo = DespesasPorEscopo(),
    /** Detalhe de cada barra: as categorias da Família e as Pessoais, da maior para a menor. */
    val categorias: Map<Escopo, List<DespesasDaCategoria>> = emptyMap(),
)

class AnalisesViewModel(repositorio: Repositorio) : ViewModel() {
    /** Análise de cada competência com lançamentos; null enquanto o banco não respondeu. */
    val analises: StateFlow<Map<Competencia, AnaliseCompetencia>?> =
        combine(repositorio.lancamentos, repositorio.categorias) { lancamentos, categorias ->
            val paiDe = categorias.associate { it.id to it.paiId }
            val nomes = categorias.associate { it.id to it.nome }
            lancamentos
                .groupBy { Competencia(it.competencia) }
                .mapValues { (_, doMes) ->
                    AnaliseCompetencia(
                        porEscopo = despesasPorEscopo(doMes.map { GastoPorEscopo(it.escopo, it.natureza, it.valorCentavos) }),
                        categorias = doMes
                            .groupBy({ it.escopo }) { GastoCategorizado(it.categoriaId, it.natureza, it.valorCentavos) }
                            .mapValues { (_, gastos) -> despesasPorCategoria(gastos, paiDe, nomes) },
                    )
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
