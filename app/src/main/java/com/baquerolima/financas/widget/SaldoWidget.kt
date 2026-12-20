package com.baquerolima.financas.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.baquerolima.financas.FinancasApp
import com.baquerolima.financas.MainActivity
import com.baquerolima.financas.R
import com.baquerolima.financas.domain.formatarCentavos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Widget de uma linha na tela inicial do celular: "Disponível MM/AAAA", o valor e um botão "+"
 * que abre direto a tela de novo lançamento. O valor é o mesmo do card "Disponível" do app,
 * na competência de hoje (pelo dia de início configurado).
 */
class SaldoWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pendente = goAsync()
        escopo.launch {
            try {
                desenhar(context, manager, ids)
            } finally {
                pendente.finish()
            }
        }
    }

    companion object {
        private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** Redesenha todos os widgets colocados na tela; chamado quando lançamentos ou contas mudam. */
        suspend fun atualizarTodos(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, SaldoWidget::class.java))
            if (ids.isNotEmpty()) desenhar(context, manager, ids)
        }

        private suspend fun desenhar(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val app = context.applicationContext as FinancasApp
            val competencia = app.inicioCompetencia.valor.value.competenciaDe(LocalDate.now())
            val disponivel = app.repositorio.resumoDisponivel(competencia).disponivelCentavos

            val views = RemoteViews(context.packageName, R.layout.widget_saldo).apply {
                setTextViewText(R.id.widget_rotulo, "Disponível $competencia")
                setTextViewText(R.id.widget_valor, formatarCentavos(disponivel))
                setTextColor(
                    R.id.widget_valor,
                    context.getColor(if (disponivel < 0) R.color.widget_negativo else R.color.widget_positivo),
                )
                setOnClickPendingIntent(R.id.widget_saldo, abrirApp(context, novoLancamento = false))
                setOnClickPendingIntent(R.id.widget_novo, abrirApp(context, novoLancamento = true))
            }
            manager.updateAppWidget(ids, views)
        }

        private fun abrirApp(context: Context, novoLancamento: Boolean): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                // Começa o app do zero, para abrir na tela pedida mesmo se ele já estava aberto em outra.
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                putExtra(MainActivity.EXTRA_NOVO_LANCAMENTO, novoLancamento)
            }
            return PendingIntent.getActivity(
                context,
                if (novoLancamento) 1 else 0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
