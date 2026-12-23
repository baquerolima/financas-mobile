package com.baquerolima.financas.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.baquerolima.financas.FinancasApp
import com.baquerolima.financas.data.LancamentoEntity
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.FiltroCategoria
import com.baquerolima.financas.domain.LadoLancamento
import com.baquerolima.financas.domain.LinhaExtrato
import com.baquerolima.financas.domain.NOME_SEM_CATEGORIA
import com.baquerolima.financas.domain.TipoConta
import com.baquerolima.financas.domain.formatarCentavos
import java.time.format.DateTimeFormatter

private val formatoData = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val verde = Color(0xFF2E7D32)

/** "+R$ 10,00" / "−R$ 10,00": sinal explícito para deixar claro se aumentou ou reduziu o saldo. */
fun formatarComSinal(centavos: Long): String = when {
    centavos > 0 -> "+" + formatarCentavos(centavos)
    centavos < 0 -> "−" + formatarCentavos(-centavos)
    else -> formatarCentavos(0)
}

/** O que significa o saldo de cada tipo de conta, para não confundir dívida com dinheiro disponível. */
private fun TipoConta.legendaSaldo() = when (this) {
    TipoConta.ATIVO -> "Saldo disponível"
    TipoConta.PASSIVO -> "Saldo devedor"
    TipoConta.EXTERNA -> "Saldo devedor"
    TipoConta.RECEITA -> "Total recebido"
    TipoConta.DESPESA -> "Total gasto"
    TipoConta.PATRIMONIO_LIQUIDO -> "Saldo"
}

/** Cor do saldo: azul quando positivo, vermelho quando negativo (tom mais claro no tema escuro). */
@Composable
fun corDoSaldo(centavos: Long): Color {
    val escuro = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return when {
        centavos > 0 -> if (escuro) Color(0xFF64B5F6) else Color(0xFF1565C0)
        centavos < 0 -> if (escuro) Color(0xFFEF5350) else Color(0xFFC62828)
        else -> MaterialTheme.colorScheme.onSurface
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtratoScreen(contaId: Long, onVoltar: () -> Unit, onEditarLancamento: (Long) -> Unit) {
    val app = LocalContext.current.applicationContext as FinancasApp
    val vm: ExtratoViewModel = viewModel(
        key = "extrato-$contaId",
        factory = viewModelFactory { initializer { ExtratoViewModel(app.repositorio, contaId) } },
    )
    val estado by vm.estado.collectAsStateWithLifecycle()
    // O filtro sobrevive à edição de um lançamento, mas a conta sempre reabre mostrando tudo.
    val voltar = {
        vm.limparFiltros()
        onVoltar()
    }
    BackHandler(onBack = voltar)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(estado.conta?.nome ?: "Extrato") },
                navigationIcon = { IconButton(onClick = voltar) { Text("←", style = MaterialTheme.typography.titleLarge) } },
            )
        },
    ) { padding ->
        LazyColumn(modifier = Modifier.padding(padding)) {
            item {
                val conta = estado.conta
                Card(Modifier.fillMaxWidth().padding(16.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            conta?.let { "${it.tipo.rotulo()} · ${it.tipo.legendaSaldo()}" } ?: "Saldo",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            formatarCentavos(estado.saldoCentavos),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = corDoSaldo(estado.saldoCentavos),
                        )
                        Text(
                            "${estado.totalLancamentos} lançamento(s)",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                if (estado.totalLancamentos > 0) {
                    FiltrosDoExtrato(estado, vm::filtrarCompetencia, vm::filtrarCategoria, vm::filtrarLado, vm::limparFiltros)
                }
                if (estado.carregado && estado.linhas.isEmpty()) {
                    Text(
                        if (estado.filtro.ativo) "Nenhum lançamento com esse filtro." else "Nenhum lançamento nesta conta ainda.",
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
            items(estado.linhas, key = { it.item.id }) { linha ->
                LinhaDoExtrato(linha, estado, onClick = { onEditarLancamento(linha.item.id) })
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

private fun LadoLancamento.rotulo() = when (this) {
    LadoLancamento.CREDITO -> "Crédito"
    LadoLancamento.DEBITO -> "Débito"
}

/** Filtros de competência, categoria e crédito/débito e, com algum ativo, quantos lançamentos passaram e quanto somam. */
@Composable
private fun FiltrosDoExtrato(
    estado: ExtratoEstado,
    onCompetencia: (Competencia?) -> Unit,
    onCategoria: (FiltroCategoria?) -> Unit,
    onLado: (LadoLancamento?) -> Unit,
    onLimpar: () -> Unit,
) {
    val filtro = estado.filtro
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp)) {
        // Quebra de linha quando os chips não cabem (tela estreita ou nome de categoria longo).
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ChipComMenu(
                rotulo = filtro.competencia?.toString() ?: "Competência",
                ativo = filtro.competencia != null,
            ) { fechar ->
                ItemDoFiltro("Todas", filtro.competencia == null) { onCompetencia(null); fechar() }
                estado.competencias.forEach { c ->
                    ItemDoFiltro(c.toString(), filtro.competencia == c) { onCompetencia(c); fechar() }
                }
            }
            ChipComMenu(
                rotulo = filtro.categoria?.let { cat ->
                    if (cat.id == null) NOME_SEM_CATEGORIA else estado.categorias[cat.id]?.nome
                } ?: "Categoria",
                ativo = filtro.categoria != null,
            ) { fechar ->
                ItemDoFiltro("Todas", filtro.categoria == null) { onCategoria(null); fechar() }
                estado.opcoesCategoria.forEach { opcao ->
                    ItemDoFiltro(opcao.nome, filtro.categoria == opcao.filtro, recuado = opcao.subcategoria) {
                        onCategoria(opcao.filtro)
                        fechar()
                    }
                }
            }
            ChipComMenu(
                rotulo = filtro.lado?.rotulo() ?: "Crédito/Débito",
                ativo = filtro.lado != null,
            ) { fechar ->
                ItemDoFiltro("Todos", filtro.lado == null) { onLado(null); fechar() }
                ItemDoFiltro("Crédito (entrou na conta)", filtro.lado == LadoLancamento.CREDITO) {
                    onLado(LadoLancamento.CREDITO)
                    fechar()
                }
                ItemDoFiltro("Débito (saiu da conta)", filtro.lado == LadoLancamento.DEBITO) {
                    onLado(LadoLancamento.DEBITO)
                    fechar()
                }
            }
        }
        if (filtro.ativo) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${estado.linhas.size} de ${estado.totalLancamentos} lançamento(s) · " +
                        "total ${formatarComSinal(estado.totalFiltradoCentavos)}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onLimpar) { Text("Limpar") }
            }
        }
    }
}

/** Chip que abre um menu de opções; [menu] recebe a função que o fecha. */
@Composable
private fun ChipComMenu(rotulo: String, ativo: Boolean, menu: @Composable (fechar: () -> Unit) -> Unit) {
    var aberto by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = ativo,
            onClick = { aberto = true },
            label = { Text(rotulo, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = { Text("▾") },
        )
        DropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) { menu { aberto = false } }
    }
}

@Composable
private fun ItemDoFiltro(nome: String, escolhido: Boolean, recuado: Boolean = false, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(
                nome,
                modifier = Modifier.padding(start = if (recuado) 16.dp else 0.dp),
                fontWeight = if (escolhido) FontWeight.Bold else FontWeight.Normal,
            )
        },
        trailingIcon = if (escolhido) ({ Text("✓") }) else null,
        onClick = onClick,
    )
}

@Composable
private fun LinhaDoExtrato(linha: LinhaExtrato<LancamentoEntity>, estado: ExtratoEstado, onClick: () -> Unit) {
    val l = linha.item
    val contaId = estado.conta?.id
    // A outra ponta do lançamento: de onde veio o valor (se entrou) ou para onde foi (se saiu).
    val saiu = l.contaDebitoId == contaId
    val outraId = if (saiu) l.contaCreditoId else l.contaDebitoId
    val subOutra = (if (saiu) l.subcontaCreditoId else l.subcontaDebitoId)?.let { estado.subcontas[it]?.nome }
    val subDesta = (if (saiu) l.subcontaDebitoId else l.subcontaCreditoId)?.let { estado.subcontas[it]?.nome }
    val outra = (estado.contas[outraId]?.nome ?: "conta removida") + (subOutra?.let { " › $it" } ?: "")
    val categoria = l.categoriaId?.let { estado.categorias[it] }?.let { cat ->
        val pai = cat.paiId?.let { estado.categorias[it]?.nome }
        if (pai != null) "$pai › ${cat.nome}" else cat.nome
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(l.descricao.ifBlank { l.natureza.rotulo() })
            Text(
                (subDesta?.let { "$it · " } ?: "") + (if (saiu) "para $outra" else "de $outra") +
                    (categoria?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "${l.data.format(formatoData)} · comp. ${Competencia(l.competencia)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                formatarComSinal(linha.valorCentavos),
                // Cor pelo fluxo real: vermelho quando o valor saiu da conta, verde quando entrou.
                color = if (saiu) MaterialTheme.colorScheme.error else verde,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "saldo ${formatarCentavos(linha.saldoAposCentavos)}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = corDoSaldo(linha.saldoAposCentavos),
            )
        }
    }
}
