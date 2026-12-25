package com.baquerolima.financas.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.baquerolima.financas.FinancasApp
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.DespesasPorEscopo
import com.baquerolima.financas.domain.formatarCentavos

private val ALTURA_MAXIMA_BARRA = 200.dp
private val LARGURA_BARRA = 64.dp

/** Análises das despesas de uma competência. Abre na [competenciaInicial], a mesma da tela inicial. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalisesScreen(competenciaInicial: Competencia, onVoltar: () -> Unit) {
    val app = LocalContext.current.applicationContext as FinancasApp
    val vm: AnalisesViewModel = viewModel(factory = viewModelFactory { initializer { AnalisesViewModel(app.repositorio) } })
    val porEscopo by vm.porEscopo.collectAsStateWithLifecycle()
    var aaaamm by rememberSaveable { mutableIntStateOf(competenciaInicial.aaaamm) }
    var escolhendoCompetencia by rememberSaveable { mutableStateOf(false) }
    val competencia = Competencia(aaaamm)
    BackHandler(onBack = onVoltar)

    if (escolhendoCompetencia) {
        SeletorCompetenciaDialog(
            inicial = competencia,
            onConfirmar = {
                aaaamm = it.aaaamm
                escolhendoCompetencia = false
            },
            onCancelar = { escolhendoCompetencia = false },
        )
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Análises de despesas") },
                navigationIcon = { IconButton(onClick = onVoltar) { Text("←", style = MaterialTheme.typography.titleLarge) } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState())) {
            BarraCompetencia(
                competencia = competencia,
                onAnterior = { aaaamm = competencia.anterior().aaaamm },
                onProxima = { aaaamm = competencia.proxima().aaaamm },
                onEscolher = { escolhendoCompetencia = true },
            )
            // Enquanto o banco não responde, não mostra "nenhuma despesa" à toa.
            porEscopo?.let { CardFamiliaPessoal(it[competencia] ?: DespesasPorEscopo(), competencia) }
        }
    }
}

/** Gráfico de duas barras com as despesas da Família e as Pessoais da competência. */
@Composable
private fun CardFamiliaPessoal(despesas: DespesasPorEscopo, competencia: Competencia) {
    Card(Modifier.fillMaxWidth().padding(16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text("Família x Pessoal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (despesas.totalCentavos == 0L) {
                Text("Nenhuma despesa na competência $competencia.", modifier = Modifier.padding(top = 8.dp))
                return@Column
            }
            Text(
                "Total de despesas: ${formatarCentavos(despesas.totalCentavos)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val escuro = MaterialTheme.colorScheme.background.luminance() < 0.5f
            GraficoBarras(
                listOf(
                    Barra(
                        nome = "Família",
                        valorCentavos = despesas.familiaCentavos,
                        percentual = despesas.percentualFamilia,
                        cor = if (escuro) Color(0xFF338CED) else Color(0xFF257DE0),
                    ),
                    Barra(
                        nome = "Pessoal",
                        valorCentavos = despesas.pessoalCentavos,
                        percentual = despesas.percentualPessoal,
                        cor = if (escuro) Color(0xFFE76624) else Color(0xFFF47230),
                    ),
                ),
                Modifier.padding(top = 24.dp),
            )
        }
    }
}

private data class Barra(val nome: String, val valorCentavos: Long, val percentual: Int, val cor: Color)

/** Barras verticais a partir de zero; a maior ocupa a altura toda. O valor fica em cima de cada uma. */
@Composable
private fun GraficoBarras(barras: List<Barra>, modifier: Modifier = Modifier) {
    val maior = barras.maxOf { it.valorCentavos }.coerceAtLeast(1)
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            barras.forEach { barra ->
                val fracao by animateFloatAsState(barra.valorCentavos.toFloat() / maior, label = "barra")
                Column(
                    Modifier.weight(1f).semantics(mergeDescendants = true) {},
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        formatarCentavos(barra.valorCentavos),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Box(
                        Modifier
                            .width(LARGURA_BARRA)
                            .height(ALTURA_MAXIMA_BARRA * fracao)
                            .background(barra.cor, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            barras.forEach { barra ->
                Column(
                    Modifier.weight(1f).semantics(mergeDescendants = true) {},
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(barra.nome, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${barra.percentual}% do total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
