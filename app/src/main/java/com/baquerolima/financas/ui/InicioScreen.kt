package com.baquerolima.financas.ui

import androidx.compose.runtime.rememberCoroutineScope
import com.baquerolima.financas.data.PreferenciaWidget
import com.baquerolima.financas.widget.SaldoWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import com.baquerolima.financas.data.LancamentoEntity
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.semantics.Role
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.baquerolima.financas.FinancasApp
import com.baquerolima.financas.domain.CartaoSaldo
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.ResumoDisponivel
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import com.baquerolima.financas.domain.formatarCentavos
import com.baquerolima.financas.domain.totaisOrcamento
import java.time.format.DateTimeFormatter
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes

/** Marca de "criando meta nova" em metaEditada (ids de categoria são sempre positivos). */
private const val NOVA_META = -1L

/** Ícone de engrenagem (desenho do Material "Settings"), sem depender da biblioteca de ícones. */
private val IconeEngrenagem: ImageVector = ImageVector.Builder(
    name = "Engrenagem",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).addPath(
    pathData = addPathNodes(
        "M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58c0.18,-0.14 0.23,-0.41 0.12,-0.61" +
            "l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41" +
            "h-3.84c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87" +
            "C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61" +
            "l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84" +
            "c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32" +
            "c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6S13.98,15.6 12,15.6z",
    ),
    fill = SolidColor(Color.Black),
).build()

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
    onConfigurarContas: () -> Unit = {},
    onConfigurarDiaInicio: () -> Unit = {},
    onAbrirBackup: () -> Unit = {},
) {
    val app = LocalContext.current.applicationContext as FinancasApp
    val vm: InicioViewModel = viewModel(factory = viewModelFactory { initializer { InicioViewModel(app.repositorio, app.inicioCompetencia.valor) } })
    val estado by vm.estado.collectAsStateWithLifecycle()

    val snackbar = remember { SnackbarHostState() }
    val escopoTela = rememberCoroutineScope()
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
                    // Configurações ficam escondidas atrás da engrenagem.
                    var configAberta by remember { mutableStateOf(false) }
                    Box {
                        IconButton(onClick = { configAberta = true }) {
                            Icon(IconeEngrenagem, contentDescription = "Configurações")
                        }
                        DropdownMenu(expanded = configAberta, onDismissRequest = { configAberta = false }) {
                            DropdownMenuItem(
                                text = { Text("Contas") },
                                onClick = {
                                    configAberta = false
                                    onConfigurarContas()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Dia de início") },
                                onClick = {
                                    configAberta = false
                                    onConfigurarDiaInicio()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Backup") },
                                onClick = {
                                    configAberta = false
                                    onAbrirBackup()
                                },
                            )
                            // A linha da tela do celular tem 4 ou 5 colunas, conforme o aparelho; o toque alterna.
                            var colunasWidget by remember { mutableStateOf(PreferenciaWidget(app).colunas()) }
                            DropdownMenuItem(
                                text = { Text("Widget: $colunasWidget colunas") },
                                onClick = {
                                    val novas = if (colunasWidget == 5) 4 else 5
                                    colunasWidget = novas
                                    PreferenciaWidget(app).gravarColunas(novas)
                                    escopoTela.launch(Dispatchers.IO) { SaldoWidget.atualizarTodos(app) }
                                },
                            )
                            // Mostra o tema para o qual o toque vai mudar.
                            DropdownMenuItem(
                                text = { Text(if (temaEscuro) "☀️  Tema claro" else "🌙  Tema escuro") },
                                onClick = {
                                    configAberta = false
                                    onAlternarTema()
                                },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = onNovoLancamento) { Text("+ Lançamento") }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        // Cada seção abre e fecha tocando no cabeçalho; começam fechadas; o estado sobrevive à rotação e à volta de outras telas.
        val contasVisiveis = estado.contas.filterNot { it.oculta }
        var contasAbertas by rememberSaveable { mutableStateOf(false) }
        var orcamentosAbertos by rememberSaveable { mutableStateOf(false) }
        var porCategoriaAberta by rememberSaveable { mutableStateOf(false) }
        var investimentosAbertos by rememberSaveable { mutableStateOf(false) }
        // Chaves das categorias ("c<id>") e subcategorias ("s<id>_<sub>") abertas dentro da seção.
        val gruposAbertos = rememberSaveable(saver = listSaver<SnapshotStateList<String>, String>({ it.toList() }, { it.toMutableStateList() })) {
            mutableListOf<String>().toMutableStateList()
        }
        fun alternarGrupo(chave: String) {
            if (!gruposAbertos.remove(chave)) gruposAbertos.add(chave)
        }
        var escolhendoCompetencia by rememberSaveable { mutableStateOf(false) }
        // Meta em edição: null = nenhuma; NOVA_META = criando; outro valor = id da categoria editada.
        var metaEditada by rememberSaveable { mutableStateOf<Long?>(null) }
        metaEditada?.let { editada ->
            val linha = estado.orcamento.firstOrNull { it.categoriaId == editada }
            val comMeta = estado.orcamento.filter { it.orcadoCentavos != null }.map { it.categoriaId }.toSet()
            MetaDialog(
                competencia = estado.competencia,
                categorias = if (editada == NOVA_META) estado.categoriasPrincipais.filter { it.id !in comMeta } else estado.categoriasPrincipais,
                categoriaFixa = editada.takeIf { it != NOVA_META },
                valorAtual = linha?.orcadoCentavos,
                onSalvar = { id, valor ->
                    vm.definirMeta(id, valor)
                    metaEditada = null
                },
                onRemover = {
                    vm.definirMeta(it, null)
                    metaEditada = null
                },
                onCancelar = { metaEditada = null },
            )
        }
        if (escolhendoCompetencia) {
            SeletorCompetenciaDialog(
                inicial = estado.competencia,
                onConfirmar = {
                    vm.escolherCompetencia(it)
                    escolhendoCompetencia = false
                },
                onCancelar = { escolhendoCompetencia = false },
            )
        }
        LazyColumn(modifier = Modifier.padding(padding)) {
            item(key = "competencia") {
                BarraCompetencia(
                    competencia = estado.competencia,
                    onAnterior = { vm.escolherCompetencia(estado.competencia.anterior()) },
                    onProxima = { vm.escolherCompetencia(estado.competencia.proxima()) },
                    onEscolher = { escolhendoCompetencia = true },
                )
            }
            item(key = "resumo") {
                CardsDisponivel(estado.resumo, estado.competencia, onAbrirConta)
            }
            item(key = "cab_contas") {
                Column(Modifier.animateItem()) {
                    // Divisor entre os cards de saldo e as seções recolhíveis.
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    CabecalhoSecao(
                        titulo = "Contas (${contasVisiveis.size})",
                        aberta = contasAbertas,
                        onAlternar = { contasAbertas = !contasAbertas },
                    )
                }
            }
            if (contasAbertas) {
                items(contasVisiveis, key = { "c${it.id}" }) { conta ->
                    Row(
                        Modifier
                            .animateItem()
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
                        val saldo = estado.saldos[conta.id] ?: 0
                        Text(formatarCentavos(saldo), fontWeight = FontWeight.Bold, color = corDoSaldo(saldo))
                        Text("  ›", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            item(key = "cab_por_categoria") {
                Column(Modifier.animateItem()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    CabecalhoSecao(
                        titulo = "Lançamentos por Categoria (${estado.porCategoria.size})",
                        aberta = porCategoriaAberta,
                        onAlternar = { porCategoriaAberta = !porCategoriaAberta },
                    )
                }
            }
            if (porCategoriaAberta) {
                if (estado.porCategoria.isEmpty()) {
                    item(key = "pc_vazio") {
                        Text(
                            "Nenhum lançamento na competência ${estado.competencia}.",
                            modifier = Modifier.animateItem().padding(horizontal = 16.dp),
                        )
                    }
                }
                estado.porCategoria.forEach { cat ->
                    val chaveCat = "c${cat.categoriaId ?: 0}"
                    val catAberta = chaveCat in gruposAbertos
                    item(key = "pc_$chaveCat") {
                        LinhaGrupo(
                            nome = cat.nome,
                            quantidade = cat.quantidade,
                            totalCentavos = cat.totalCentavos,
                            aberta = catAberta,
                            nivel = 0,
                            onAlternar = { alternarGrupo(chaveCat) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    if (catAberta) {
                        cat.subcategorias.forEach { sub ->
                            val chaveSub = "s${cat.categoriaId ?: 0}_${sub.categoriaId ?: 0}"
                            val subAberta = chaveSub in gruposAbertos
                            item(key = "pc_$chaveSub") {
                                LinhaGrupo(
                                    nome = sub.nome,
                                    quantidade = sub.itens.size,
                                    totalCentavos = sub.totalCentavos,
                                    aberta = subAberta,
                                    nivel = 1,
                                    onAlternar = { alternarGrupo(chaveSub) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                            if (subAberta) {
                                items(sub.itens, key = { "pl${it.id}" }) { l ->
                                    LinhaLancamento(l, recuo = 48.dp, onClick = { onEditarLancamento(l.id) }, modifier = Modifier.animateItem())
                                }
                            }
                        }
                    }
                }
            }
            item(key = "cab_orcamentos") {
                Column(Modifier.animateItem()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    CabecalhoSecao(
                        titulo = "Orçamentos (${estado.orcamento.count { it.orcadoCentavos != null }})",
                        aberta = orcamentosAbertos,
                        onAlternar = { orcamentosAbertos = !orcamentosAbertos },
                    )
                }
            }
            if (orcamentosAbertos) {
                val (orcado, realizado) = totaisOrcamento(estado.orcamento)
                if (estado.orcamento.isEmpty()) {
                    item(key = "orc_vazio") {
                        Text(
                            "Nenhuma meta nem gasto de despesa/investimento em ${estado.competencia}.",
                            modifier = Modifier.animateItem().padding(horizontal = 16.dp),
                        )
                    }
                } else if (orcado > 0) {
                    item(key = "orc_total") { ResumoOrcamento(orcado, realizado, Modifier.animateItem()) }
                }
                items(estado.orcamento, key = { "o${it.categoriaId}" }) { linha ->
                    LinhaOrcamentoItem(linha, onClick = { metaEditada = linha.categoriaId }, modifier = Modifier.animateItem())
                }
                item(key = "orc_acoes") {
                    AcoesOrcamento(
                        copiarDe = estado.copiarOrcamentoDe,
                        onNovaMeta = { metaEditada = NOVA_META },
                        onCopiar = vm::copiarMetas,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            item(key = "cab_investimentos") {
                Column(Modifier.animateItem()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    CabecalhoSecao(
                        titulo = "Investimentos (${estado.investimentos.count { it.subcontaId != null }})",
                        aberta = investimentosAbertos,
                        onAlternar = { investimentosAbertos = !investimentosAbertos },
                    )
                }
            }
            if (investimentosAbertos) {
                if (estado.investimentos.isEmpty()) {
                    item(key = "inv_vazio") {
                        Text(
                            "Nenhuma subconta em Investimentos. Crie em Contas › Investimentos.",
                            modifier = Modifier.animateItem().padding(horizontal = 16.dp),
                        )
                    }
                } else {
                    item(key = "inv_nota") {
                        Text(
                            "Saldo acumulado de todos os lançamentos, sem filtro de competência.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.animateItem().padding(horizontal = 16.dp, vertical = 4.dp),
                        )
                    }
                }
                items(estado.investimentos, key = { "inv${it.subcontaId ?: 0}" }) { s ->
                    Row(
                        Modifier
                            .animateItem()
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(s.nome, modifier = Modifier.weight(1f))
                        Text(formatarCentavos(s.saldoCentavos), fontWeight = FontWeight.Bold, color = corDoSaldo(s.saldoCentavos))
                    }
                }
                if (estado.investimentos.isNotEmpty()) {
                    item(key = "inv_total") {
                        val total = estado.investimentos.sumOf { it.saldoCentavos }
                        Row(
                            Modifier
                                .animateItem()
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Total", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text(formatarCentavos(total), fontWeight = FontWeight.Bold, color = corDoSaldo(total))
                        }
                    }
                }
            }
            // Divisor depois da última seção recolhível (abaixo do conteúdo dela quando aberta).
            item(key = "fim_secoes") { HorizontalDivider(Modifier.animateItem().padding(vertical = 8.dp)) }
            item { Spacer(Modifier.height(88.dp)) } // espaço para o botão flutuante não cobrir o último item
        }
    }
}

/**
 * Barra da competência que filtra a tela inicial: as setas trocam de mês e o toque no meio
 * abre as rodas de mês/ano.
 */
@Composable
private fun BarraCompetencia(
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

/**
 * Quatro cards em duas colunas: conta corrente, Futuro, cartão de crédito e o saldo disponível
 * (soma dos três, com o cartão diminuindo). Todos só com a movimentação da competência escolhida.
 */
@Composable
private fun CardsDisponivel(resumo: ResumoDisponivel, competencia: Competencia, onAbrirConta: (Long) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CardConta(resumo.contaCorrente, onAbrirConta, Modifier.weight(1f))
            CardConta(resumo.futuro, onAbrirConta, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CardConta(resumo.cartao, onAbrirConta, Modifier.weight(1f))
            CardValor(
                titulo = "Disponível em $competencia",
                legenda = null,
                valor = resumo.disponivelCentavos,
                destaque = true,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CardConta(c: CartaoSaldo, onAbrirConta: (Long) -> Unit, modifier: Modifier) {
    CardValor(
        titulo = c.nome,
        legenda = if (c.contaId == null) "Conta não cadastrada" else null,
        valor = c.saldoCentavos,
        destaque = false,
        modifier = modifier,
        onClick = c.contaId?.let { id -> { onAbrirConta(id) } },
    )
}

@Composable
private fun CardValor(
    titulo: String,
    legenda: String?,
    valor: Long,
    destaque: Boolean,
    modifier: Modifier,
    onClick: (() -> Unit)? = null,
) {
    val cores = if (destaque) {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    } else {
        CardDefaults.cardColors()
    }
    val conteudo: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(titulo, style = MaterialTheme.typography.labelLarge, maxLines = 2)
            Text(
                formatarCentavos(valor),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = corDoSaldo(valor),
                maxLines = 1,
            )
            legenda?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
    }
    if (onClick != null) {
        Card(onClick = onClick, colors = cores, modifier = modifier.fillMaxHeight()) { conteudo() }
    } else {
        Card(colors = cores, modifier = modifier.fillMaxHeight()) { conteudo() }
    }
}

/** Cabeçalho tocável de uma seção recolhível (accordion) da tela inicial. */
@Composable
private fun CabecalhoSecao(
    titulo: String,
    aberta: Boolean,
    onAlternar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val giro by animateFloatAsState(if (aberta) 0f else -90f, label = "seta")
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        shape = MaterialTheme.shapes.medium,
    ) {
        Row(
            Modifier
                .clickable(
                    onClickLabel = if (aberta) "Recolher" else "Expandir",
                    role = Role.Button,
                    onClick = onAlternar,
                )
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(titulo, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(
                "▾",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.size(24.dp).rotate(giro),
            )
        }
    }
}

/** Um lançamento numa lista: descrição, data e valor. Tocar abre a edição. */
@Composable
private fun LinhaLancamento(l: LancamentoEntity, recuo: Dp, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = recuo, end = 16.dp, top = 6.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Text(l.descricao.ifBlank { l.natureza.rotulo() })
            Text(l.data.format(formatoData), style = MaterialTheme.typography.bodySmall)
        }
        Text(formatarCentavos(l.valorCentavos), fontWeight = FontWeight.Bold)
    }
}

/** Linha recolhível de categoria (nível 0) ou subcategoria (nível 1), com quantidade e total. */
@Composable
private fun LinhaGrupo(
    nome: String,
    quantidade: Int,
    totalCentavos: Long,
    aberta: Boolean,
    nivel: Int,
    onAlternar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val giro by animateFloatAsState(if (aberta) 0f else -90f, label = "seta_grupo")
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClickLabel = if (aberta) "Recolher" else "Expandir", role = Role.Button, onClick = onAlternar)
            .padding(start = if (nivel == 0) 16.dp else 32.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("▾", modifier = Modifier.size(20.dp).rotate(giro))
        Text(
            "$nome ($quantidade)",
            style = if (nivel == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            fontWeight = if (nivel == 0) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f).padding(start = 4.dp),
        )
        Text(formatarCentavos(totalCentavos), fontWeight = FontWeight.Bold)
    }
}
