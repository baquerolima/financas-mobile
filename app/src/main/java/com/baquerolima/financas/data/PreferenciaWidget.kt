package com.baquerolima.financas.data

import android.content.Context

/**
 * Quantas colunas a linha da tela inicial do celular tem (4 ou 5, depende do aparelho). O Android
 * não informa isso ao widget, então a escolha fica no menu de engrenagem; o padrão é 4.
 */
class PreferenciaWidget(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("preferencias", Context.MODE_PRIVATE)

    fun colunas(): Int = if (prefs.getInt(CHAVE_COLUNAS, 4) == 5) 5 else 4

    fun gravarColunas(colunas: Int) {
        prefs.edit().putInt(CHAVE_COLUNAS, colunas).apply()
    }

    private companion object {
        const val CHAVE_COLUNAS = "widget_colunas"
    }
}
