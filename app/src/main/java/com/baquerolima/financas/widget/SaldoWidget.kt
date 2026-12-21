package com.baquerolima.financas.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.os.Build
import android.util.TypedValue
import android.widget.RemoteViews
import com.baquerolima.financas.FinancasApp
import com.baquerolima.financas.R
import com.baquerolima.financas.data.PreferenciaWidget
import com.baquerolima.financas.domain.formatarCentavos
import java.time.LocalDate

/**
 * Widget de uma linha na tela inicial do celular, em 4 ou 5 colunas: "Disponível MM/AAAA" e o
 * valor nas colunas da esquerda, um círculo com os dias até o fim da competência na penúltima e
 * o botão "+" (novo lançamento) na última. O valor é o mesmo do card "Disponível" do app, na
 * competência de hoje (pelo dia de início configurado).
 */
class SaldoWidget : WidgetFinancas() {

    override suspend fun desenhar(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext as FinancasApp
        val hoje = LocalDate.now()
        val inicio = app.inicioCompetencia.valor.value
        val competencia = inicio.competenciaDe(hoje)
        val disponivel = app.repositorio.resumoDisponivel(competencia).disponivelCentavos
        val dias = inicio.diasAteFim(hoje)
        val colunas = PreferenciaWidget(context).colunas()
        val layout = if (colunas == 5) R.layout.widget_saldo_5 else R.layout.widget_saldo_4

        // Cada widget é desenhado no seu tamanho: o tamanho real só é conhecido por widget.
        for (id in ids) {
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
            ajustarTamanhos(views, tamanho(context, manager, id), colunas)
            manager.updateAppWidget(id, views)
        }
        agendarMeiaNoite(context, hoje)
    }

    /**
     * Faz o texto, o círculo e o botão ocuparem quase todo o espaço, deixando só uma margem
     * pequena. No Android 12+ calcula pelo tamanho real do widget; antes disso valem os
     * tamanhos fixos do layout.
     */
    private fun ajustarTamanhos(views: RemoteViews, tamanho: TamanhoWidget?, colunas: Int) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || tamanho == null) return
        val (largura, altura) = tamanho

        val coluna = largura.toFloat() / colunas
        val diametro = (minOf(coluna, altura.toFloat()) - 2 * MARGEM_DP).coerceAtLeast(24f)
        val dp = TypedValue.COMPLEX_UNIT_DIP
        for (alvo in intArrayOf(R.id.widget_dias, R.id.widget_novo_icone)) {
            views.setViewLayoutWidth(alvo, diametro, dp)
            views.setViewLayoutHeight(alvo, diametro, dp)
        }
        views.setTextViewTextSize(R.id.widget_dias, dp, diametro * 0.42f)
        val folga = (diametro * 0.22f).toInt()
        views.setViewPadding(R.id.widget_novo_icone, folga, folga, folga, folga)

        // Saldo: rótulo e valor dividem a altura; o valor também precisa caber na largura
        // ("R$ 12.345,67" tem uns 7 "em" de largura em negrito).
        val larguraSaldo = coluna * (colunas - 2) - 16
        val valor = minOf(altura * 0.36f, larguraSaldo / 7f).coerceAtLeast(14f)
        val rotulo = minOf(altura * 0.22f, larguraSaldo / 11f, valor * 0.75f).coerceAtLeast(11f)
        views.setTextViewTextSize(R.id.widget_valor, dp, valor)
        views.setTextViewTextSize(R.id.widget_rotulo, dp, rotulo)
    }

    companion object {
        private const val MARGEM_DP = 5f

        /** Redesenha todos os widgets colocados na tela; chamado quando lançamentos ou contas mudam. */
        suspend fun atualizarTodos(context: Context) = SaldoWidget().redesenhar(context)
    }
}
