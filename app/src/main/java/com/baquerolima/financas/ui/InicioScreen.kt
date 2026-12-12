package com.baquerolima.financas.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.baquerolima.financas.FinancasApp
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.formatarCentavos
import java.time.format.DateTimeFormatter

private val formatoData = DateTimeFormatter.ofPattern("dd/MM/yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InicioScreen(
    onNovoLancamento: () -> Unit,
    onAbrirConta: (Long) -> Unit,
    onEditarLancamento: (Long) -> Unit,
    avisoSalvo: Boolean = false,
    onAvisoMostrado: () -> Unit = {},
    temaEscuro: Boolean = false,
    onAlternarTema: () -> Unit = {},
) {
    val app = LocalContext.current.applicationContext as FinancasApp
    val vm: InicioViewModel = viewModel(factory = viewModelFactory { initializer { InicioViewModel(app.repositorio) } })
    val estado by vm.estado.collectAsStateWithLifecycle()

    val snackbar = remember { SnackbarHostState() }
    // O aviso é consumido depois de mostrado, para não reaparecer ao voltar de um extrato.
    LaunchedEffect(avisoSalvo) {
        if (avisoSalvo) {
            snackbar.showSnackbar("Lançamento salvo")
            onAvisoMostrado()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Finanças") },
                actions = {
                    // Mostra o tema para o qual o toque vai mudar.
                    IconButton(onClick = onAlternarTema) {
                        Text(
                            if (temaEscuro) "☀️" else "🌙",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.semantics {
                                contentDescription = if (temaEscuro) "Usar tema claro" else "Usar tema escuro"
                            },
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onNovoLancamento) { Text("+ Lançamento") }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        LazyColumn(modifier = Modifier.padding(padding)) {
            item {
                Text(
                    "Contas (${estado.contas.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }
            items(estado.contas, key = { "c${it.id}" }) { conta ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onAbrirConta(conta.id) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(conta.nome)
                        Text(conta.tipo.rotulo(), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(formatarCentavos(estado.saldos[conta.id] ?: 0))
                    Text("  ›", style = MaterialTheme.typography.titleMedium)
                }
            }
            item {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text("Lançamentos", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp))
                if (estado.lancamentos.isEmpty()) {
                    Text(
                        "Nenhum lançamento ainda. Toque em + Lançamento para cadastrar.",
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
            items(estado.lancamentos, key = { "l${it.id}" }) { l ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onEditarLancamento(l.id) }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(l.descricao.ifBlank { l.natureza.rotulo() })
                        Text(
                            "${l.data.format(formatoData)} · comp. ${Competencia(l.competencia)}",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text(formatarCentavos(l.valorCentavos))
                }
            }
            item { Spacer(Modifier.height(88.dp)) } // espaço para o botão flutuante não cobrir o último item
        }
    }
}
