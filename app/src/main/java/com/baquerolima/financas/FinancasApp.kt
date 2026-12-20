package com.baquerolima.financas

import android.app.Application
import androidx.room.withTransaction
import com.baquerolima.financas.data.FinancasDatabase
import com.baquerolima.financas.data.PreferenciaInicioCompetencia
import com.baquerolima.financas.data.Repositorio

/** Ponto de entrada do processo: cria o banco uma única vez e o compartilha com as telas. */
class FinancasApp : Application() {
    val repositorio: Repositorio by lazy {
        val banco = FinancasDatabase.criar(this)
        Repositorio(banco.dao()) { bloco -> banco.withTransaction { bloco() } }
    }

    /** Configuração "Dia de início da competência", lida por todas as telas. */
    val inicioCompetencia: PreferenciaInicioCompetencia by lazy { PreferenciaInicioCompetencia(this) }
}
