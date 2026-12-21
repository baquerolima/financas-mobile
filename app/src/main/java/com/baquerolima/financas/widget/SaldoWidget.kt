package com.baquerolima.financas.widget

import android.app.AlarmManager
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
import com.baquerolima.financas.data.PreferenciaWidget
import com.baquerolima.financas.domain.formatarCentavos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/**
 * Widget de uma linha na tela inicial do celular, em 4 ou 5 colunas: "Disponível MM/AAAA" e o
 * valor nas colunas da esquerda, um círculo com os dias até o fim da competência na penúltima e
 * o botão "+" (novo lançamento) na última. O valor é o mesmo do card "Disponível" do app, na
 * competência de hoje (pelo dia de início configurado).
 */
class SaldoWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        // O alarme da meia-noite chega sem a lista de widgets; redesenha todos.
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE &&
            !intent.hasExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS)
        ) {
            val pendente = goAsync()
            escopo.launch {
                try {
                    atualizarTodos(context)
                } finally {
                    pendente.finish()
                }
            }
            return
        }
        super.onReceive(context, intent)
    }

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
            val hoje = LocalDate.now()
            val inicio = app.inicioCompetencia.valor.value
            val competencia = inicio.competenciaDe(hoje)
            val disponivel = app.repositorio.resumoDisponivel(competencia).disponivelCentavos
            val dias = inicio.diasAteFim(hoje)
            val layout = if (PreferenciaWidget(context).colunas() == 5) R.layout.widget_saldo_5 else R.layout.widget_saldo_4

            val views = RemoteViews(context.packageName, layout).apply {
                setTextViewText(R.id.widget_rotulo, "Disponível $competencia")
                setTextViewText(R.id.widget_dias, dias.toString())
                setContentDescription(
                    R.id.widget_dias,
                    if (dias == 1) "Último dia da competência" else "Faltam $dias dias para o fim da competência",
                )
                setTextViewText(R.id.widget_valor, formatarCentavos(disponivel))
                setTextColor(
                    R.id.widget_valor,
                    context.getColor(if (disponivel < 0) R.color.widget_negativo else R.color.widget_positivo),
                )
                setOnClickPendingIntent(R.id.widget_saldo, abrirApp(context, novoLancamento = false))
                setOnClickPendingIntent(R.id.widget_novo, abrirApp(context, novoLancamento = true))
            }
            manager.updateAppWidget(ids, views)
            agendarMeiaNoite(context, hoje)
        }

        /** O contador de dias (e a competência, na virada) muda à meia-noite; agenda o redesenho. */
        private fun agendarMeiaNoite(context: Context, hoje: LocalDate) {
            val quando = hoje.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() + 60_000
            val intent = Intent(context, SaldoWidget::class.java).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
            val pendente = PendingIntent.getBroadcast(
                context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            // Alarme comum (não exato e sem acordar o celular): basta rodar logo depois da meia-noite.
            context.getSystemService(AlarmManager::class.java).set(AlarmManager.RTC, quando, pendente)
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
