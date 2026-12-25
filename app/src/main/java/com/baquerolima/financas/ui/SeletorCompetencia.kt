package com.baquerolima.financas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.baquerolima.financas.domain.Competencia
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.abs

private val MESES = listOf(
    "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
    "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro",
)
private val ALTURA_ITEM = 44.dp
private const val ITENS_VISIVEIS = 5

/**
 * Barra da competência que filtra a tela (início e análises): as setas trocam de mês e o toque no meio
 * abre as rodas de mês/ano.
 */
@Composable
fun BarraCompetencia(
    competencia: Competencia,
    onAnterior: () -> Unit,
    onProxima: () -> Unit,
    onEscolher: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onAnterior, modifier = Modifier.semantics { contentDescription = "Competência anterior" }) {
            Text("‹", style = MaterialTheme.typography.headlineMedium)
        }
        Surface(
            color = MaterialTheme.colorScheme.secondaryContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.weight(1f),
        ) {
            Column(
                Modifier
                    .clickable(onClickLabel = "Escolher competência", role = Role.Button, onClick = onEscolher)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Competência", style = MaterialTheme.typography.labelMedium)
                Text(competencia.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
        IconButton(onClick = onProxima, modifier = Modifier.semantics { contentDescription = "Próxima competência" }) {
            Text("›", style = MaterialTheme.typography.headlineMedium)
        }
    }
}

/** Diálogo com duas rodas (mês e ano) para escolher a competência, sem dia. */
@Composable
fun SeletorCompetenciaDialog(
    inicial: Competencia,
    onConfirmar: (Competencia) -> Unit,
    onCancelar: () -> Unit,
) {
    val anoAtual = LocalDate.now().year
    val anos = remember(inicial) {
        (minOf(anoAtual - 30, inicial.ano)..maxOf(anoAtual + 10, inicial.ano)).toList()
    }
    var mes by rememberSaveable { mutableIntStateOf(inicial.mes) }
    var ano by rememberSaveable { mutableIntStateOf(inicial.ano) }

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Competência") },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Roda(
                    itens = MESES,
                    inicial = mes - 1,
                    onSelecionar = { mes = it + 1 },
                    modifier = Modifier.weight(1.4f),
                )
                Roda(
                    itens = anos.map { it.toString() },
                    inicial = anos.indexOf(ano),
                    onSelecionar = { ano = anos[it] },
                    modifier = Modifier.weight(1f),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirmar(Competencia.de(mes, ano)) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}

/** Roda rolável no estilo spinner: o item no centro (destacado) é o escolhido. */
@Composable
private fun Roda(
    itens: List<String>,
    inicial: Int,
    onSelecionar: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val estado = rememberLazyListState(initialFirstVisibleItemIndex = inicial.coerceIn(0, itens.lastIndex))
    val fling = rememberSnapFlingBehavior(lazyListState = estado, snapPosition = SnapPosition.Center)
    val escopo = rememberCoroutineScope()
    val centro by remember {
        derivedStateOf {
            val info = estado.layoutInfo
            val meio = (info.viewportStartOffset + info.viewportEndOffset) / 2
            info.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - meio) }?.index ?: inicial
        }
    }
    LaunchedEffect(centro) { onSelecionar(centro) }

    Box(modifier.height(ALTURA_ITEM * ITENS_VISIVEIS)) {
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(ALTURA_ITEM)
                .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(12.dp)),
        )
        LazyColumn(
            state = estado,
            flingBehavior = fling,
            contentPadding = PaddingValues(vertical = ALTURA_ITEM * (ITENS_VISIVEIS / 2)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            items(itens.size) { i ->
                val escolhido = i == centro
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(ALTURA_ITEM)
                        .clickable { escopo.launch { estado.animateScrollToItem(i) } },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        itens[i],
                        style = if (escolhido) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyLarge,
                        fontWeight = if (escolhido) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (escolhido) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        },
                    )
                }
            }
        }
    }
}
