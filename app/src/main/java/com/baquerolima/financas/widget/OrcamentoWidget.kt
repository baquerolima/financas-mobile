package com.baquerolima.financas.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.widget.RemoteViewsCompat
import com.baquerolima.financas.FinancasApp
import com.baquerolima.financas.R
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.LinhaOrcamento
import com.baquerolima.financas.domain.formatarCentavos
import com.baquerolima.financas.domain.metasPorDisponivel
import java.time.LocalDate

/**
 * Widget de 4x2 a 5x5 com o que ainda dá para gastar em cada categoria com meta, na competência
 * de hoje, da maior sobra para a menor. Os valores são os mesmos da seção Orçamentos do app.
 * A disposição se adapta ao tamanho (ver [gradeOrcamento]); o que não couber aparece rolando.
 */
class OrcamentoWidget : WidgetFinancas() {

    override suspend fun desenhar(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val app = context.applicationContext as FinancasApp
        val hoje = LocalDate.now()
        val competencia = app.inicioCompetencia.valor.value.competenciaDe(hoje)
        val metas = metasPorDisponivel(app.repositorio.orcamentoDaCompetencia(competencia))
        for (id in ids) {
            manager.updateAppWidget(id, montar(context, id, competencia, metas, tamanho(context, manager, id)))
        }
        agendarMeiaNoite(context, hoje)
    }

    internal fun montar(
        context: Context,
        id: Int,
        competencia: Competencia,
        metas: List<LinhaOrcamento>,
        tamanho: TamanhoWidget?,
    ): RemoteViews {
        val alturaLista = (tamanho?.alturaDp ?: ALTURA_PADRAO_DP) - ALTURA_FORA_DA_LISTA_DP
        val grade = gradeOrcamento(alturaLista.toFloat(), metas.size)
        val layout = if (grade.colunas == 1) R.layout.widget_orcamento_1 else R.layout.widget_orcamento_2
        return RemoteViews(context.packageName, layout).apply {
            setTextViewText(R.id.orcamento_titulo, "Disponível por categoria · $competencia")
            setTextViewText(R.id.orcamento_vazio, "Nenhuma meta em $competencia.\nToque para abrir o app.")
            setEmptyView(R.id.orcamento_lista, R.id.orcamento_vazio)
            setOnClickPendingIntent(R.id.orcamento_raiz, abrirApp(context, novoLancamento = false))
            // Itens de lista só aceitam toque por um modelo, que o Android exige que seja mutável.
            setPendingIntentTemplate(
                R.id.orcamento_lista,
                PendingIntent.getActivity(
                    context,
                    2,
                    intentApp(context, novoLancamento = false),
                    PendingIntent.FLAG_UPDATE_CURRENT or
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0,
                ),
            )
            val itens = RemoteViewsCompat.RemoteCollectionItems.Builder()
                .setHasStableIds(true)
                .setViewTypeCount(1)
            metas.forEach { itens.addItem(it.categoriaId, item(context, it, grade)) }
            RemoteViewsCompat.setRemoteAdapter(context, this, id, R.id.orcamento_lista, itens.build())
        }
    }

    private fun item(context: Context, linha: LinhaOrcamento, grade: GradeOrcamento): RemoteViews {
        val restante = linha.restanteCentavos ?: 0
        val estourou = restante < 0
        val layout = if (grade.colunas == 1) R.layout.widget_orcamento_item_1 else R.layout.widget_orcamento_item_2
        return RemoteViews(context.packageName, layout).apply {
            setTextViewText(R.id.item_nome, linha.nome)
            setTextViewText(R.id.item_valor, formatarCentavos(restante))
            setTextColor(R.id.item_valor, context.getColor(if (estourou) R.color.widget_negativo else R.color.widget_positivo))
            setTextViewText(
                R.id.item_detalhe,
                "Usado ${formatarCentavos(linha.realizadoCentavos)} de ${formatarCentavos(linha.orcadoCentavos ?: 0)}",
            )
            setViewVisibility(R.id.item_detalhe, if (grade.mostraDetalhe) View.VISIBLE else View.GONE)
            // A barra mostra o quanto da meta já foi usado, como no app; cheia e vermelha se estourou.
            setViewVisibility(R.id.item_barra, if (estourou) View.GONE else View.VISIBLE)
            setViewVisibility(R.id.item_barra_estouro, if (estourou) View.VISIBLE else View.GONE)
            setProgressBar(R.id.item_barra, 100, ((linha.fracaoUsada ?: 0f) * 100).toInt().coerceIn(0, 100), false)
            setOnClickFillInIntent(R.id.item_raiz, Intent())

            // Textos em dp, como no outro widget, para sempre caberem na altura do item.
            val altura = grade.alturaItemDp
            val dp = TypedValue.COMPLEX_UNIT_DIP
            if (grade.colunas == 1) {
                setTextViewTextSize(R.id.item_nome, dp, (altura * 0.34f).coerceIn(14f, 19f))
                setTextViewTextSize(R.id.item_valor, dp, (altura * 0.38f).coerceIn(16f, 22f))
            } else {
                setTextViewTextSize(R.id.item_nome, dp, (altura * 0.27f).coerceIn(11f, 15f))
                setTextViewTextSize(R.id.item_valor, dp, (altura * 0.36f).coerceIn(15f, 20f))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setViewLayoutHeight(R.id.item_conteudo, altura, dp)
        }
    }

    companion object {
        /** Título e margens do layout: 8 + 20 + 4 + 8 dp. */
        private const val ALTURA_FORA_DA_LISTA_DP = 40
        private const val ALTURA_PADRAO_DP = 180

        /** Redesenha todos os widgets de orçamento; chamado quando metas, lançamentos ou categorias mudam. */
        suspend fun atualizarTodos(context: Context) = OrcamentoWidget().redesenhar(context)
    }
}
