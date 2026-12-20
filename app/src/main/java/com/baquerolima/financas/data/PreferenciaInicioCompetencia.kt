package com.baquerolima.financas.data

import android.content.Context
import com.baquerolima.financas.domain.InicioCompetencia
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Guarda o "Dia de início da competência" entre aberturas do app; sem escolha salva, vale dia 1 do mês atual. */
class PreferenciaInicioCompetencia(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("preferencias", Context.MODE_PRIVATE)
    private val _valor = MutableStateFlow(ler())
    val valor: StateFlow<InicioCompetencia> = _valor.asStateFlow()

    private fun ler(): InicioCompetencia {
        val dia = prefs.getInt(CHAVE_DIA, 1)
        return InicioCompetencia(
            dia = dia.coerceIn(InicioCompetencia.DIAS),
            mesAnterior = prefs.getBoolean(CHAVE_MES_ANTERIOR, false),
        )
    }

    fun gravar(novo: InicioCompetencia) {
        prefs.edit().putInt(CHAVE_DIA, novo.dia).putBoolean(CHAVE_MES_ANTERIOR, novo.mesAnterior).apply()
        _valor.value = novo
    }

    private companion object {
        const val CHAVE_DIA = "inicio_competencia_dia"
        const val CHAVE_MES_ANTERIOR = "inicio_competencia_mes_anterior"
    }
}
