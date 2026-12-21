package com.baquerolima.financas.widget

/** Como as metas ocupam o widget: colunas, altura de cada item (dp) e se cabe a linha de detalhe. */
data class GradeOrcamento(val colunas: Int, val alturaItemDp: Float) {
    val mostraDetalhe: Boolean get() = alturaItemDp >= 58f
}

private const val ALTURA_MINIMA = 40f
private const val ALTURA_MAXIMA = 84f

/**
 * Escolhe a grade para [quantidade] metas em [alturaDp] de espaço útil. Se todas cabem numa
 * coluna, usa a linha inteira para cada uma; senão, duas colunas. Os itens crescem para preencher
 * a altura (até um limite). Quando nem em duas colunas cabem, mostra um número inteiro de linhas
 * e o resto aparece rolando.
 */
fun gradeOrcamento(alturaDp: Float, quantidade: Int): GradeOrcamento {
    val cabem = (alturaDp / ALTURA_MINIMA).toInt().coerceAtLeast(1)
    val colunas = if (quantidade <= cabem) 1 else 2
    val linhas = ((quantidade + colunas - 1) / colunas).coerceIn(1, cabem)
    return GradeOrcamento(colunas, (alturaDp / linhas).coerceIn(ALTURA_MINIMA, ALTURA_MAXIMA))
}
