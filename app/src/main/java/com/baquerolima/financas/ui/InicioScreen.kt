package com.baquerolima.financas.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.baquerolima.financas.FinancasApp
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.formatarCentavos

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InicioScreen() {
    val app = LocalContext.current.applicationContext as FinancasApp
    val vm: InicioViewModel = viewModel(factory = viewModelFactory { initializer { InicioViewModel(app.repositorio) } })
    val estado by vm.estado.collectAsStateWithLifecycle()

    Scaffold(topBar = { TopAppBar(title = { Text("Finanças") }) }) { padding ->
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
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(conta.nome)
                    Text(conta.tipo.name.lowercase().replace('_', ' '), style = MaterialTheme.typography.bodySmall)
                }
            }
            item {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text("Lançamentos", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp))
                if (estado.lancamentos.isEmpty()) {
                    Text(
                        "Nenhum lançamento ainda. A tela de cadastro é o próximo passo.",
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
            items(estado.lancamentos, key = { "l${it.id}" }) { l ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("${l.data} · ${l.descricao} · ${Competencia(l.competencia)}")
                    Text(formatarCentavos(l.valorCentavos))
                }
            }
        }
    }
}
