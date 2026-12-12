package com.baquerolima.financas.ui.theme

import android.content.Context

/**
 * Guarda a escolha de tema entre aberturas do app.
 * null = ainda não escolheu (segue o tema do sistema); true = escuro; false = claro.
 */
class PreferenciaTema(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("preferencias", Context.MODE_PRIVATE)

    fun ler(): Boolean? = if (prefs.contains(CHAVE)) prefs.getBoolean(CHAVE, false) else null

    fun gravar(escuro: Boolean) {
        prefs.edit().putBoolean(CHAVE, escuro).apply()
    }

    private companion object {
        const val CHAVE = "tema_escuro"
    }
}
