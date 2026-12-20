package com.baquerolima.financas.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.baquerolima.financas.FinancasApp
import com.baquerolima.financas.data.ContaEntity
import com.baquerolima.financas.data.Repositorio
import com.baquerolima.financas.data.SubcontaEntity
import com.baquerolima.financas.domain.TipoConta
import com.baquerolima.financas.domain.formatarCentavos
import com.baquerolima.financas.domain.saldoCentavos
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ContasEstado(
    val contas: List<ContaEntity> = emptyList(),
    val saldos: Map<Long, Long> = emptyMap(),
    /** Subcontas agrupadas pela conta a que pertencem. */
    val subcontas: Map<Long, List<SubcontaEntity>> = emptyMap(),
)

class ContasViewModel(private val repositorio: Repositorio) : ViewModel() {
    val estado: StateFlow<ContasEstado> =
        combine(repositorio.contas, repositorio.lancamentos, repositorio.subcontas) { contas, lancamentos, subcontas ->
            val movimentos = lancamentos.map { it.movimento() }
            ContasEstado(
                contas,
                contas.associate { it.id to saldoCentavos(it.id, it.tipo, movimentos) },
                subcontas.groupBy { it.contaId },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContasEstado())

    /** Cria uma conta (sem [id]) ou altera a existente. */
    fun salvar(id: Long?, nome: String, tipo: TipoConta, oculta: Boolean) {
        if (nome.isBlank()) return
        viewModelScope.launch {
            val atual = id?.let { i -> estado.value.contas.firstOrNull { it.id == i } }
            if (atual == null) repositorio.criarConta(nome, tipo, oculta)
            else repositorio.atualizarConta(atual.copy(nome = nome, tipo = tipo, oculta = oculta))
        }
    }

    fun criarSubconta(contaId: Long, nome: String) {
        if (nome.isBlank()) return
        viewModelScope.launch { repositorio.criarSubconta(contaId, nome) }
    }

    fun renomearSubconta(id: Long, nome: String) {
        if (nome.isBlank()) return
        viewModelScope.launch { repositorio.renomearSubconta(id, nome) }
    }

    fun alternarOculta(conta: ContaEntity) {
        viewModelScope.launch { repositorio.atualizarConta(conta.copy(oculta = !conta.oculta)) }
    }
}

private const val NOVA = -1L

/** Configuração das contas: criar, renomear, mudar o tipo e ocultar da tela inicial. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContasScreen(onVoltar: () -> Unit) {
    val app = LocalContext.current.applicationContext as FinancasApp
    val vm: ContasViewModel = viewModel(factory = viewModelFactory { initializer { ContasViewModel(app.repositorio) } })
    val estado by vm.estado.collectAsStateWithLifecycle()
    BackHandler(onBack = onVoltar)
    // Id da conta no diálogo de edição; NOVA para criar uma conta; null sem diálogo aberto.
    var editando by rememberSaveable { mutableStateOf<Long?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Contas") },
                navigationIcon = { TextButton(onClick = onVoltar) { Text("‹ Voltar") } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { editando = NOVA }) { Text("+ Conta") }
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding)) {
            item {
                Text(
                    "Toque numa conta para editar. Contas ocultas não aparecem no início, " +
                        "mas continuam nos lançamentos e no saldo.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
            items(estado.contas, key = { it.id }) { conta ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { editando = conta.id }
                        .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(conta.nome)
                        val qtdSub = estado.subcontas[conta.id]?.size ?: 0
                        Text(
                            conta.tipo.rotulo() + (if (qtdSub > 0) " · $qtdSub subconta${if (qtdSub > 1) "s" else ""}" else "") +
                                if (conta.oculta) " · oculta no início" else "",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    val saldo = estado.saldos[conta.id] ?: 0
                    Text(formatarCentavos(saldo), fontWeight = FontWeight.Bold, color = corDoSaldo(saldo))
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(start = 8.dp)) {
                        Switch(checked = !conta.oculta, onCheckedChange = { vm.alternarOculta(conta) })
                        Text("no início", style = MaterialTheme.typography.labelSmall)
                    }
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
            item { Spacer(Modifier.height(88.dp)) } // espaço para o botão flutuante
        }
    }

    editando?.let { id ->
        val conta = estado.contas.firstOrNull { it.id == id }
        // Conta ainda não carregada (ex.: logo após girar a tela): espera a lista chegar.
        if (id != NOVA && conta == null) return@let
        ContaDialog(
            conta = conta,
            subcontas = conta?.let { estado.subcontas[it.id] }.orEmpty(),
            onCriarSubconta = { nome -> conta?.let { vm.criarSubconta(it.id, nome) } },
            onRenomearSubconta = vm::renomearSubconta,
            onCancelar = { editando = null },
            onSalvar = { nome, tipo, oculta ->
                vm.salvar(conta?.id, nome, tipo, oculta)
                editando = null
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ContaDialog(
    conta: ContaEntity?,
    subcontas: List<SubcontaEntity>,
    onCriarSubconta: (String) -> Unit,
    onRenomearSubconta: (Long, String) -> Unit,
    onCancelar: () -> Unit,
    onSalvar: (String, TipoConta, Boolean) -> Unit,
) {
    // Subconta sendo renomeada; NOVA para criar uma; null sem diálogo.
    var subcontaEditando by rememberSaveable { mutableStateOf<Long?>(null) }
    var nome by rememberSaveable { mutableStateOf(conta?.nome ?: "") }
    var tipo by rememberSaveable { mutableStateOf(conta?.tipo ?: TipoConta.ATIVO) }
    var oculta by rememberSaveable { mutableStateOf(conta?.oculta ?: false) }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (conta == null) "Nova conta" else "Editar conta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = nome, onValueChange = { nome = it }, label = { Text("Nome") }, singleLine = true)
                Text("Tipo", style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TipoConta.entries.forEach { t ->
                        FilterChip(selected = tipo == t, onClick = { tipo = t }, label = { Text(t.rotulo()) })
                    }
                }
                Text(tipo.explicacao(), style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ocultar no início", modifier = Modifier.weight(1f))
                    Switch(checked = oculta, onCheckedChange = { oculta = it })
                }
                // Subcontas só existem depois que a conta foi criada (precisam do id dela).
                if (conta != null) {
                    HorizontalDivider()
                    Text("Subcontas", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Aparecem como um campo extra no lançamento quando esta conta é escolhida. " +
                            "Toque numa subconta para renomear.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    subcontas.forEach { sub ->
                        Text(
                            "• ${sub.nome}",
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { subcontaEditando = sub.id }
                                .padding(vertical = 4.dp),
                        )
                    }
                    TextButton(onClick = { subcontaEditando = NOVA }) { Text("+ Subconta") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSalvar(nome, tipo, oculta) }, enabled = nome.isNotBlank()) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )

    subcontaEditando?.let { id ->
        val atual = subcontas.firstOrNull { it.id == id }
        if (id != NOVA && atual == null) return@let
        SubcontaDialog(
            nomeInicial = atual?.nome.orEmpty(),
            onCancelar = { subcontaEditando = null },
            onSalvar = { nome ->
                if (atual == null) onCriarSubconta(nome) else onRenomearSubconta(atual.id, nome)
                subcontaEditando = null
            },
        )
    }
}

@Composable
private fun SubcontaDialog(nomeInicial: String, onCancelar: () -> Unit, onSalvar: (String) -> Unit) {
    var nome by rememberSaveable { mutableStateOf(nomeInicial) }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (nomeInicial.isEmpty()) "Nova subconta" else "Renomear subconta") },
        text = {
            OutlinedTextField(value = nome, onValueChange = { nome = it }, label = { Text("Nome") }, singleLine = true)
        },
        confirmButton = { TextButton(onClick = { onSalvar(nome) }, enabled = nome.isNotBlank()) { Text("Salvar") } },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}

/** Como o saldo de cada tipo se comporta, para ajudar na escolha. */
private fun TipoConta.explicacao() = when (this) {
    TipoConta.ATIVO -> "Dinheiro seu (conta corrente, carteira, investimentos): sobe quando entra, cai quando sai."
    TipoConta.PASSIVO -> "Dívida (cartão de crédito): sobe com compras, cai com pagamentos."
    TipoConta.EXTERNA -> "Terceiros (pessoas, empresas): funciona como Passivo, sobe quando o valor sai dela."
    TipoConta.RECEITA -> "Origem de renda (salário): soma o que já foi recebido."
    TipoConta.DESPESA -> "Destino de gastos: soma o que já foi gasto."
    TipoConta.PATRIMONIO_LIQUIDO -> "Saldos iniciais e ajustes."
}
