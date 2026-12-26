package com.baquerolima.financas.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.baquerolima.financas.FinancasApp
import com.baquerolima.financas.domain.ComparacaoDespesas
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.DespesasDaCategoria
import com.baquerolima.financas.domain.formatarCentavos

private val ALTURA_MAXIMA_BARRA = 200.dp
private val LARGURA_BARRA = 64.dp

/** Análises das despesas de uma competência. Abre na [competenciaInicial], a mesma da tela inicial. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalisesScreen(competenciaInicial: Competencia, onVoltar: () -> Unit) {
    val app = LocalContext.current.applicationContext as FinancasApp
    val vm: AnalisesViewModel = viewModel(factory = viewModelFactory { initializer { AnalisesViewModel(app.repositorio) } })
    val analises by vm.analises.collectAsStateWithLifecycle()
    var aaaamm by rememberSaveable { mutableIntStateOf(competenciaInicial.aaaamm) }
    // Barra tocada em cada gráfico, cujas categorias aparecem embaixo; continua aberta ao trocar de competência.
    var escopoAberto by rememberSaveable { mutableStateOf<Grupo?>(null) }
    var recorrenciaAberta by rememberSaveable { mutableStateOf<Grupo?>(null) }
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
            analises?.let {
                val analise = it[competencia] ?: AnaliseCompetencia()
                Comparacao(
                    titulo = "Família x Pessoal",
                    despesas = analise.porEscopo,
                    primeiro = Grupo.FAMILIA,
                    segundo = Grupo.PESSOAL,
                    competencia = competencia,
                    aberto = escopoAberto,
                    onAbrir = { escopoAberto = it },
                )
                Comparacao(
                    titulo = "Recorrentes x Não recorrentes",
                    despesas = analise.porRecorrencia,
                    primeiro = Grupo.RECORRENTES,
                    segundo = Grupo.NAO_RECORRENTES,
                    competencia = competencia,
                    aberto = recorrenciaAberta,
                    onAbrir = { recorrenciaAberta = it },
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

/** Cada barra das comparações, com nome e cor fixos (a cor muda de tom no tema escuro). */
private enum class Grupo(val rotulo: String, private val corClara: Color, private val corEscura: Color) {
    FAMILIA("Família", Color(0xFF257DE0), Color(0xFF338CED)),
    PESSOAL("Pessoal", Color(0xFFF47230), Color(0xFFE76624)),
    RECORRENTES("Recorrentes", Color(0xFF6A4CE2), Color(0xFF9887EF)),
    NAO_RECORRENTES("Não recorrentes", Color(0xFF00B894), Color(0xFF00A888)),
    ;

    @Composable
    fun cor(): Color = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) corEscura else corClara
}

/** A cor misturada com o fundo do card: a mesma família, mais fraca. */
@Composable
private fun Color.suave(): Color = lerp(CardDefaults.cardColors().containerColor, this, 0.45f)

/** Uma análise: o gráfico de duas barras e, com uma delas tocada, as categorias dessa barra. */
@Composable
private fun Comparacao(
    titulo: String,
    despesas: ComparacaoDespesas,
    primeiro: Grupo,
    segundo: Grupo,
    competencia: Competencia,
    aberto: Grupo?,
    onAbrir: (Grupo?) -> Unit,
) {
    CardDuasBarras(titulo, despesas, primeiro, segundo, competencia, aberto, onTocar = { onAbrir(if (aberto == it) null else it) })
    if (aberto != null && despesas.totalCentavos > 0) {
        val detalhe = if (aberto == primeiro) despesas.primeiro else despesas.segundo
        CardCategorias(aberto, detalhe.categorias, competencia)
    }
}

@Composable
private fun CardDuasBarras(
    titulo: String,
    despesas: ComparacaoDespesas,
    primeiro: Grupo,
    segundo: Grupo,
    competencia: Competencia,
    aberto: Grupo?,
    onTocar: (Grupo) -> Unit,
) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (despesas.totalCentavos == 0L) {
                Text("Nenhuma despesa na competência $competencia.", modifier = Modifier.padding(top = 8.dp))
                return@Column
            }
            Text(
                "Total de despesas: ${formatarCentavos(despesas.totalCentavos)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val maior = maxOf(despesas.primeiro.totalCentavos, despesas.segundo.totalCentavos)
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.Bottom) {
                BarraGrupo(
                    primeiro, despesas.primeiro.totalCentavos, despesas.percentualPrimeiro, maior, aberto, onTocar, Modifier.weight(1f),
                )
                BarraGrupo(
                    segundo, despesas.segundo.totalCentavos, despesas.percentualSegundo, maior, aberto, onTocar, Modifier.weight(1f),
                )
            }
            Text(
                if (aberto == null) "Toque em uma barra para ver as categorias." else "Toque de novo na barra para fechar as categorias.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
    }
}

/** Uma barra vertical a partir de zero, com valor em cima e nome embaixo; [maiorCentavos] ocupa a altura toda. */
@Composable
private fun BarraGrupo(
    grupo: Grupo,
    valorCentavos: Long,
    percentual: Int,
    maiorCentavos: Long,
    aberto: Grupo?,
    onTocar: (Grupo) -> Unit,
    modifier: Modifier,
) {
    val fracao by animateFloatAsState(valorCentavos.toFloat() / maiorCentavos, label = "barra")
    // Com uma barra aberta, a outra enfraquece para mostrar de quem são as categorias embaixo.
    val cor = if (aberto == null || aberto == grupo) grupo.cor() else grupo.cor().suave()
    Column(
        modifier.selectable(selected = aberto == grupo, role = Role.Button, onClick = { onTocar(grupo) }).padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(formatarCentavos(valorCentavos), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Box(
            Modifier
                .padding(top = 6.dp)
                .width(LARGURA_BARRA)
                .height(ALTURA_MAXIMA_BARRA * fracao)
                .background(cor, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Text(
            grupo.rotulo,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (aberto == grupo) FontWeight.Bold else null,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            "$percentual% do total",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Categorias da barra tocada: cada barra é o total da categoria, com a maior subcategoria dentro, em cor mais forte. */
@Composable
private fun CardCategorias(grupo: Grupo, categorias: List<DespesasDaCategoria>, competencia: Competencia) {
    val cor = grupo.cor()
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                "${grupo.rotulo} por categoria",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            if (categorias.isEmpty()) {
                Text("${grupo.rotulo}: nenhuma despesa na competência $competencia.")
                return@Column
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ItemLegenda("Total da categoria", cor.suave())
                ItemLegenda("Maior subcategoria", cor)
            }
            val maior = categorias.maxOf { it.totalCentavos }.coerceAtLeast(1)
            categorias.forEach { BarraCategoria(it, maior, cor) }
        }
    }
}

@Composable
private fun ItemLegenda(texto: String, cor: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(12.dp).background(cor, RoundedCornerShape(2.dp)))
        Text(texto, style = MaterialTheme.typography.bodySmall)
    }
}

/** Barra horizontal de uma categoria; as duas barras usam a mesma escala, em que [maiorCentavos] ocupa a largura toda. */
@Composable
private fun BarraCategoria(categoria: DespesasDaCategoria, maiorCentavos: Long, cor: Color) {
    val ponta = RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(categoria.nome, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(formatarCentavos(categoria.totalCentavos), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
            Box(
                Modifier
                    .fillMaxWidth(categoria.totalCentavos.toFloat() / maiorCentavos)
                    .height(24.dp)
                    .background(cor.suave(), ponta),
            )
            if (categoria.categoriaId != null) Box(
                Modifier
                    .fillMaxWidth(categoria.maiorSubcategoriaCentavos.toFloat() / maiorCentavos)
                    .height(12.dp)
                    .background(cor, ponta),
            )
        }
        Text(
            // Despesas sem categoria não têm subcategoria para citar.
            if (categoria.categoriaId == null) "Lançamentos sem categoria"
            else "${categoria.maiorSubcategoria}: ${formatarCentavos(categoria.maiorSubcategoriaCentavos)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
