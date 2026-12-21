package com.baquerolima.financas.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import com.baquerolima.financas.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** Largura e altura atuais de um widget na tela, em dp. */
data class TamanhoWidget(val larguraDp: Int, val alturaDp: Int)

/** O que os widgets do app têm em comum: quando redesenhar, o tamanho atual e abrir o app. */
abstract class WidgetFinancas : AppWidgetProvider() {

    protected abstract suspend fun desenhar(context: Context, manager: AppWidgetManager, ids: IntArray)

    /** Redesenha todos os widgets deste tipo colocados na tela. */
    suspend fun redesenhar(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, javaClass))
        if (ids.isNotEmpty()) desenhar(context, manager, ids)
    }

    override fun onReceive(context: Context, intent: Intent) {
        // O alarme da meia-noite chega sem a lista de widgets; redesenha todos.
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE &&
            !intent.hasExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
        ) {
            emSegundoPlano { redesenhar(context) }
            return
        }
        super.onReceive(context, intent)
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, opcoes: Bundle) {
        // Widget esticado ou encolhido: redesenha no tamanho novo.
        onUpdate(context, manager, intArrayOf(id))
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) =
        emSegundoPlano { desenhar(context, manager, ids) }

    private fun emSegundoPlano(bloco: suspend () -> Unit) {
        val pendente = goAsync()
        escopo.launch {
            try {
                bloco()
            } finally {
                pendente.finish()
            }
        }
    }

    /** Tamanho real do widget na orientação atual; null se o launcher não informou. */
    protected fun tamanho(context: Context, manager: AppWidgetManager, id: Int): TamanhoWidget? {
        val opcoes = manager.getAppWidgetOptions(id)
        val retrato = context.resources.configuration.orientation != Configuration.ORIENTATION_LANDSCAPE
        // Em retrato o widget usa a largura mínima e a altura máxima informadas pelo launcher.
        val largura = opcoes.getInt(if (retrato) AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH else AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH)
        val altura = opcoes.getInt(if (retrato) AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT else AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        return if (largura > 0 && altura > 0) TamanhoWidget(largura, altura) else null
    }

    /** O contador de dias e a competência mudam à meia-noite; agenda o redesenho. */
    protected fun agendarMeiaNoite(context: Context, hoje: LocalDate) {
        val quando = hoje.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 60_000
        val intent = Intent(context, javaClass).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
        val pendente = PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // Alarme comum (não exato e sem acordar o celular): basta rodar logo depois da meia-noite.
        context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, quando, pendente)
    }

    protected fun intentApp(context: Context, novoLancamento: Boolean): Intent =
        Intent(context, MainActivity::class.java).apply {
            // Começa o app do zero, para abrir na tela pedida mesmo se ele já estava aberto em outra.
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra(MainActivity.EXTRA_NOVO_LANCAMENTO, novoLancamento)
        }

    protected fun abrirApp(context: Context, novoLancamento: Boolean): PendingIntent = PendingIntent.getActivity(
        context,
        if (novoLancamento) 1 else 0,
        intentApp(context, novoLancamento),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        val escopo = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
