package com.baquerolima.financas

import android.app.Application
import com.baquerolima.financas.data.FinancasDatabase
import com.baquerolima.financas.data.Repositorio

/** Ponto de entrada do processo: cria o banco uma única vez e o compartilha com as telas. */
class FinancasApp : Application() {
    val repositorio: Repositorio by lazy { Repositorio(FinancasDatabase.criar(this).dao()) }
}
