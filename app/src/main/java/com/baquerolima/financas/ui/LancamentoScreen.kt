package com.baquerolima.financas.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.baquerolima.financas.FinancasApp
import com.baquerolima.financas.data.ContaEntity
import com.baquerolima.financas.data.SubcontaEntity
import com.baquerolima.financas.domain.Campo
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.Escopo
import com.baquerolima.financas.domain.Natureza
import com.baquerolima.financas.domain.OPCOES_PARCELAS
import com.baquerolima.financas.domain.TipoConta
import com.baquerolima.financas.domain.competenciaDe
import com.baquerolima.financas.domain.dividirValor
import com.baquerolima.financas.domain.formatarCentavos
import com.baquerolima.financas.domain.mostrarSubcontas
import com.baquerolima.financas.domain.parseCompetencia
import com.baquerolima.financas.domain.parseValorCentavos
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val formatoData = DateTimeFormatter.ofPattern("dd/MM/yyyy")

fun Natureza.rotulo() = when (this) {
    Natureza.RENDA -> "Renda"
    Natureza.DESPESA -> "Despesa"
    Natureza.INVESTIMENTO -> "Investimento"
    Natureza.TRANSFERENCIA -> "Transferência"
}

fun TipoConta.rotulo() = when (this) {
    TipoConta.ATIVO -> "Ativo"
    TipoConta.PASSIVO -> "Passivo"
    TipoConta.EXTERNA -> "Externa"
    TipoConta.RECEITA -> "Receita"
    TipoConta.DESPESA -> "Despesa"
    TipoConta.PATRIMONIO_LIQUIDO -> "Patrimônio líquido"
}

private const val NOVO = -1L

/** Ícone de lixeira (desenho do Material "Delete"), sem depender da biblioteca de ícones. */
private val IconeLixeira: ImageVector = ImageVector.Builder(
    name = "Lixeira",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).addPath(
    pathData = addPathNodes("M6,19c0,1.1 0.9,2 2,2h8c1.1,0 2,-0.9 2,-2V7H6v12zM19,4h-3.5l-1,-1h-5l-1,1H5v2h14V4z"),
    fill = SolidColor(Color.Black),
).build()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LancamentoScreen(onVoltar: () -> Unit, onSalvo: () -> Unit, lancamentoId: Long? = null) {
    val app = LocalContext.current.applicationContext as FinancasApp
    val vm: LancamentoViewModel =
        viewModel(factory = viewModelFactory { initializer { LancamentoViewModel(app.repositorio, app.inicioCompetencia.valor) } })
    val f by vm.form.collectAsStateWithLifecycle()
    val contas by vm.contas.collectAsStateWithLifecycle()
    val categorias by vm.categorias.collectAsStateWithLifecycle()
    val subcontas by vm.subcontas.collectAsStateWithLifecycle()
    val importacao: ImportacaoViewModel =
        viewModel(factory = viewModelFactory { initializer { ImportacaoViewModel(app.repositorio) } })
    val estadoImportacao by importacao.estado.collectAsStateWithLifecycle()
    val resolver = LocalContext.current.contentResolver
    val escolherCsv = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) importacao.ler { resolver.openInputStream(uri)?.use { it.readBytes() } }
    }

    // Com id, abre preenchido para editar; sem id (botão + Lançamento), garante formulário vazio.
    LaunchedEffect(lancamentoId) {
        if (lancamentoId != null) vm.editar(lancamentoId)
        else if (vm.form.value.editandoId != null) vm.limpar()
    }
    LaunchedEffect(f.salvo) {
        if (f.salvo) {
            vm.limpar()
            onSalvo()
        }
    }
    val voltar = {
        vm.limpar()
        onVoltar()
    }
    BackHandler(onBack = voltar)

    var escolhendoData by rememberSaveable { mutableStateOf(false) }
    var escolhendoCompetencia by rememberSaveable { mutableStateOf(false) }
    var novaContaLado by rememberSaveable { mutableStateOf<LadoConta?>(null) }
    var novaCategoria by rememberSaveable { mutableStateOf(false) }
    var novaSubcategoria by rememberSaveable { mutableStateOf(false) }
    var novaSubcontaLado by rememberSaveable { mutableStateOf<LadoConta?>(null) }
    var confirmandoExclusao by rememberSaveable { mutableStateOf(false) }

    val raizes = categorias.filter { it.paiId == null }
    val subs = categorias.filter { it.paiId != null && it.paiId == f.categoriaId }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (lancamentoId != null) "Editar lançamento" else "Novo lançamento") },
                navigationIcon = { IconButton(onClick = voltar) { Text("←", style = MaterialTheme.typography.titleLarge) } },
                actions = {
                    // Importar faz sentido só no cadastro novo, não ao editar um lançamento.
                    if (lancamentoId == null) {
                        TextButton(onClick = { escolherCsv.launch(TIPOS_CSV) }) { Text("Importar CSV") }
                    } else {
                        IconButton(onClick = { confirmandoExclusao = true }, enabled = !f.carregando && !f.salvando) {
                            Icon(IconeLixeira, contentDescription = "Excluir lançamento")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = f.valor,
                onValueChange = vm::valor,
                label = { Text("Valor (R$)") },
                placeholder = { Text("0,00") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = Campo.VALOR in f.erros,
                supportingText = f.erros[Campo.VALOR]?.let { { Text(it) } },
                modifier = Modifier.fillMaxWidth(),
            )

            Titulo("Natureza")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Natureza.entries.forEach { n ->
                    FilterChip(selected = f.natureza == n, onClick = { vm.natureza(n) }, label = { Text(n.rotulo()) })
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CampoClicavel(
                    rotulo = "Data",
                    valor = f.data.format(formatoData),
                    onClick = { escolhendoData = true },
                    modifier = Modifier.weight(1f),
                )
                CampoClicavel(
                    rotulo = "Competência",
                    valor = f.competencia,
                    onClick = { escolhendoCompetencia = true },
                    modifier = Modifier.weight(1f),
                )
            }

            OutlinedTextField(
                value = f.descricao,
                onValueChange = vm::descricao,
                label = { Text("Descrição (opcional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Seletor(
                rotulo = "Categoria",
                opcoes = raizes.map { it.id to it.nome } + (NOVO to "+ Nova categoria…"),
                selecionado = f.categoriaId,
                onEscolher = { if (it == NOVO) novaCategoria = true else vm.categoria(it) },
                erro = f.erros[Campo.CATEGORIA],
            )
            if (f.categoriaId != null) {
                Seletor(
                    rotulo = "Subcategoria (opcional)",
                    opcoes = listOf(0L to "Nenhuma") + subs.map { it.id to it.nome } + (NOVO to "+ Nova subcategoria…"),
                    selecionado = f.subcategoriaId ?: 0L,
                    onEscolher = {
                        when (it) {
                            NOVO -> novaSubcategoria = true
                            0L -> vm.subcategoria(null)
                            else -> vm.subcategoria(it)
                        }
                    },
                )
            }

            HorizontalDivider()
            Titulo("Contas")
            SeletorConta(
                rotulo = "Débito (de onde sai)",
                contas = contas,
                selecionado = f.contaDebitoId,
                onEscolher = { if (it == NOVO) novaContaLado = LadoConta.DEBITO else vm.conta(LadoConta.DEBITO, it) },
                erro = f.erros[Campo.CONTA_DEBITO],
            )
            SeletorSubconta(
                rotulo = "Subconta de débito",
                conta = contas.firstOrNull { it.id == f.contaDebitoId },
                subcontas = subcontas,
                selecionado = f.subcontaDebitoId,
                onEscolher = { vm.subconta(LadoConta.DEBITO, it) },
                onNova = { novaSubcontaLado = LadoConta.DEBITO },
            )
            SeletorConta(
                rotulo = "Crédito (para onde vai)",
                contas = contas,
                selecionado = f.contaCreditoId,
                onEscolher = { if (it == NOVO) novaContaLado = LadoConta.CREDITO else vm.conta(LadoConta.CREDITO, it) },
                erro = f.erros[Campo.CONTA_CREDITO],
            )
            SeletorSubconta(
                rotulo = "Subconta de crédito",
                conta = contas.firstOrNull { it.id == f.contaCreditoId },
                subcontas = subcontas,
                selecionado = f.subcontaCreditoId,
                onEscolher = { vm.subconta(LadoConta.CREDITO, it) },
                onNova = { novaSubcontaLado = LadoConta.CREDITO },
            )
            if (vm.podeParcelar(f, contas)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Compra parcelada", modifier = Modifier.weight(1f))
                    Switch(checked = f.parcelado, onCheckedChange = vm::parcelado)
                }
                if (f.parcelado) {
                    Seletor(
                        rotulo = "Número de parcelas",
                        opcoes = OPCOES_PARCELAS.map { it.toLong() to "${it}x" },
                        selecionado = f.parcelas.toLong(),
                        onEscolher = { vm.parcelas(it.toInt()) },
                    )
                    val total = parseValorCentavos(f.valor)
                    val inicio = parseCompetencia(f.competencia)
                    if (total != null && inicio != null) {
                        val valores = dividirValor(total, f.parcelas)
                        var fim: Competencia = inicio
                        repeat(f.parcelas - 1) { fim = fim.proxima() }
                        val resumo = if (valores.first() == valores.last()) {
                            "${f.parcelas}x de ${formatarCentavos(valores.first())}"
                        } else {
                            "${f.parcelas}x: ${formatarCentavos(valores.first())} nas primeiras, " +
                                "${formatarCentavos(valores.last())} nas demais"
                        }
                        Text(
                            "$resumo, competências $inicio a $fim",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Recorrente", modifier = Modifier.weight(1f))
                Switch(checked = f.recorrente, onCheckedChange = vm::recorrente)
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                Escopo.entries.forEachIndexed { i, e ->
                    SegmentedButton(
                        selected = f.escopo == e,
                        onClick = { vm.escopo(e) },
                        shape = SegmentedButtonDefaults.itemShape(i, Escopo.entries.size),
                        label = { Text(if (e == Escopo.PESSOAL) "Pessoal" else "Família") },
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(onClick = vm::salvar, enabled = !f.salvando && !f.carregando, modifier = Modifier.fillMaxWidth()) {
                Text("Salvar")
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    ImportacaoCsvDialogos(
        estado = estadoImportacao,
        onConfirmar = importacao::confirmar,
        onFechar = importacao::fechar,
        onConcluir = {
            importacao.fechar()
            voltar()
        },
    )

    if (confirmandoExclusao) {
        AlertDialog(
            onDismissRequest = { confirmandoExclusao = false },
            title = { Text("Excluir lançamento?") },
            text = { Text("Esta ação não pode ser desfeita.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmandoExclusao = false
                    vm.excluir()
                }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmandoExclusao = false }) { Text("Cancelar") } },
        )
    }

    if (escolhendoData) {
        val estado = rememberDatePickerState(
            initialSelectedDateMillis = f.data.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { escolhendoData = false },
            confirmButton = {
                TextButton(onClick = {
                    estado.selectedDateMillis?.let {
                        vm.data(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    escolhendoData = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { escolhendoData = false }) { Text("Cancelar") } },
        ) { DatePicker(state = estado) }
    }

    if (escolhendoCompetencia) {
        SeletorCompetenciaDialog(
            inicial = parseCompetencia(f.competencia) ?: competenciaDe(f.data),
            onConfirmar = {
                vm.competencia(it.toString())
                escolhendoCompetencia = false
            },
            onCancelar = { escolhendoCompetencia = false },
        )
    }

    novaContaLado?.let { lado ->
        NovaContaDialog(
            onCancelar = { novaContaLado = null },
            onCriar = { nome, tipo -> vm.criarConta(lado, nome, tipo); novaContaLado = null },
        )
    }
    novaSubcontaLado?.let { lado ->
        NomeDialog("Nova subconta", onCancelar = { novaSubcontaLado = null }) {
            vm.criarSubconta(lado, it); novaSubcontaLado = null
        }
    }
    if (novaCategoria) {
        NomeDialog("Nova categoria", onCancelar = { novaCategoria = false }) {
            vm.criarCategoria(it); novaCategoria = false
        }
    }
    if (novaSubcategoria) {
        NomeDialog("Nova subcategoria", onCancelar = { novaSubcategoria = false }) {
            vm.criarSubcategoria(it); novaSubcategoria = false
        }
    }
}

@Composable
private fun Titulo(texto: String) =
    Text(texto, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)

/** Campo que parece um texto, mas abre algo ao tocar (ex.: seletor de data). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CampoClicavel(rotulo: String, valor: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    // ExposedDropdownMenuBox dá o comportamento de "campo tocável" sem precisar de um menu.
    ExposedDropdownMenuBox(expanded = false, onExpandedChange = { onClick() }, modifier = modifier) {
        OutlinedTextField(
            value = valor,
            onValueChange = {},
            readOnly = true,
            label = { Text(rotulo) },
            singleLine = true,
            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Seletor(
    rotulo: String,
    opcoes: List<Pair<Long, String>>,
    selecionado: Long?,
    onEscolher: (Long) -> Unit,
    erro: String? = null,
) {
    var aberto by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = aberto, onExpandedChange = { aberto = it }) {
        OutlinedTextField(
            value = opcoes.firstOrNull { it.first == selecionado }?.second.orEmpty(),
            onValueChange = {},
            readOnly = true,
            label = { Text(rotulo) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = aberto) },
            isError = erro != null,
            supportingText = erro?.let { { Text(it) } },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
            opcoes.forEach { (id, nome) ->
                DropdownMenuItem(text = { Text(nome) }, onClick = { onEscolher(id); aberto = false })
            }
        }
    }
}

@Composable
private fun SeletorConta(
    rotulo: String,
    contas: List<ContaEntity>,
    selecionado: Long?,
    onEscolher: (Long) -> Unit,
    erro: String?,
) = Seletor(
    rotulo = rotulo,
    opcoes = contas.map { it.id to "${it.nome} · ${it.tipo.rotulo()}" } + (NOVO to "+ Nova conta…"),
    selecionado = selecionado,
    onEscolher = onEscolher,
    erro = erro,
)

/**
 * Campo "Subconta" logo abaixo da conta escolhida. Só aparece quando a conta tem subcontas (ou é
 * Investimentos); é opcional, com "Nenhuma" como primeira opção.
 */
@Composable
private fun SeletorSubconta(
    rotulo: String,
    conta: ContaEntity?,
    subcontas: List<SubcontaEntity>,
    selecionado: Long?,
    onEscolher: (Long?) -> Unit,
    onNova: () -> Unit,
) {
    if (conta == null) return
    val daConta = subcontas.filter { it.contaId == conta.id }
    if (!mostrarSubcontas(conta.nome, daConta.size)) return
    Seletor(
        rotulo = "$rotulo · ${conta.nome} (opcional)",
        opcoes = listOf(0L to "Nenhuma") + daConta.map { it.id to it.nome } + (NOVO to "+ Nova subconta…"),
        selecionado = selecionado ?: 0L,
        onEscolher = {
            when (it) {
                NOVO -> onNova()
                0L -> onEscolher(null)
                else -> onEscolher(it)
            }
        },
    )
}

@Composable
private fun NomeDialog(titulo: String, onCancelar: () -> Unit, onCriar: (String) -> Unit) {
    var nome by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = {
            OutlinedTextField(value = nome, onValueChange = { nome = it }, label = { Text("Nome") }, singleLine = true)
        },
        confirmButton = { TextButton(onClick = { onCriar(nome) }, enabled = nome.isNotBlank()) { Text("Criar") } },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}

@Composable
private fun NovaContaDialog(onCancelar: () -> Unit, onCriar: (String, TipoConta) -> Unit) {
    var nome by rememberSaveable { mutableStateOf("") }
    var tipo by rememberSaveable { mutableStateOf(TipoConta.ATIVO) }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Nova conta") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = nome, onValueChange = { nome = it }, label = { Text("Nome") }, singleLine = true)
                Text("Tipo (cartão de crédito é Passivo)", style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TipoConta.entries.forEach { t ->
                        FilterChip(selected = tipo == t, onClick = { tipo = t }, label = { Text(t.rotulo()) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onCriar(nome, tipo) }, enabled = nome.isNotBlank()) { Text("Criar") } },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}
