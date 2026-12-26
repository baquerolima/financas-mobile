package com.baquerolima.financas.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baquerolima.financas.data.LancamentoEntity
import com.baquerolima.financas.data.Repositorio
import com.baquerolima.financas.domain.ComparacaoDespesas
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.Escopo
import com.baquerolima.financas.domain.GastoCategorizado
import com.baquerolima.financas.domain.compararDespesas
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

/** Análises de uma competência. */
data class AnaliseCompetencia(
    /** Família (primeiro) x Pessoal (segundo). */
    val porEscopo: ComparacaoDespesas = ComparacaoDespesas(),
    /** Recorrentes (primeiro) x não recorrentes (segundo). */
    val porRecorrencia: ComparacaoDespesas = ComparacaoDespesas(),
)

class AnalisesViewModel(repositorio: Repositorio) : ViewModel() {
    /** Análise de cada competência com lançamentos; null enquanto o banco não respondeu. */
    val analises: StateFlow<Map<Competencia, AnaliseCompetencia>?> =
        combine(repositorio.lancamentos, repositorio.categorias) { lancamentos, categorias ->
            val paiDe = categorias.associate { it.id to it.paiId }
            val nomes = categorias.associate { it.id to it.nome }
            fun comparar(doMes: List<LancamentoEntity>, noPrimeiro: (LancamentoEntity) -> Boolean): ComparacaoDespesas {
                val (primeiro, segundo) = doMes.partition(noPrimeiro)
                return compararDespesas(primeiro.map { it.gasto() }, segundo.map { it.gasto() }, paiDe, nomes)
            }
            lancamentos
                .groupBy { Competencia(it.competencia) }
                .mapValues { (_, doMes) ->
                    AnaliseCompetencia(
                        porEscopo = comparar(doMes) { it.escopo == Escopo.FAMILIA },
                        porRecorrencia = comparar(doMes) { it.recorrente },
                    )
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

private fun LancamentoEntity.gasto() = GastoCategorizado(categoriaId, natureza, valorCentavos)
