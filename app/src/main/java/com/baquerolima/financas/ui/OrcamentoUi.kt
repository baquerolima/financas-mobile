package com.baquerolima.financas.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.baquerolima.financas.data.CategoriaEntity
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.LinhaOrcamento
import com.baquerolima.financas.domain.formatarCentavos
import com.baquerolima.financas.domain.parseValorCentavos
import com.baquerolima.financas.domain.valorParaEdicao

/** Total orçado x realizado da competência (só das categorias com meta). */
@Composable
fun ResumoOrcamento(orcado: Long, realizado: Long, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Total", fontWeight = FontWeight.Bold)
            Text("${formatarCentavos(realizado)} de ${formatarCentavos(orcado)}", fontWeight = FontWeight.Bold)
        }
        BarraUso(if (orcado > 0) realizado.toFloat() / orcado else 0f)
        TextoRestante(orcado - realizado)
    }
}

/** Uma categoria: meta, gasto e quanto resta. Tocar edita a meta. */
@Composable
fun LinhaOrcamentoItem(linha: LinhaOrcamento, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clickable(onClickLabel = "Editar meta", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(linha.nome, modifier = Modifier.weight(1f))
            val orcado = linha.orcadoCentavos
            Text(
                if (orcado == null) formatarCentavos(linha.realizadoCentavos)
                else "${formatarCentavos(linha.realizadoCentavos)} de ${formatarCentavos(orcado)}",
                fontWeight = FontWeight.Bold,
            )
        }
        val fracao = linha.fracaoUsada
        val restante = linha.restanteCentavos
        if (fracao != null && restante != null) {
            BarraUso(fracao)
            TextoRestante(restante)
        } else {
            Text("Sem meta · toque para definir", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun BarraUso(fracao: Float) {
    val estourou = fracao > 1f
    LinearProgressIndicator(
        progress = { fracao.coerceIn(0f, 1f) },
        color = if (estourou) corDoSaldo(-1) else MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    )
}

@Composable
private fun TextoRestante(restante: Long) {
    Text(
        if (restante >= 0) "Resta ${formatarCentavos(restante)}" else "Estourou ${formatarCentavos(-restante)}",
        style = MaterialTheme.typography.bodySmall,
        color = corDoSaldo(restante),
    )
}

/** Botões ao pé da seção: definir nova meta e, se for o caso, copiar as metas de outro mês. */
@Composable
fun AcoesOrcamento(copiarDe: Competencia?, onNovaMeta: () -> Unit, onCopiar: (Competencia) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onNovaMeta) { Text("+ Meta") }
        if (copiarDe != null) OutlinedButton(onClick = { onCopiar(copiarDe) }) { Text("Copiar metas de $copiarDe") }
    }
}

/**
 * Cria ou edita a meta de uma categoria na competência. Com [categoriaFixa] só edita o valor
 * (e permite remover); sem ela, escolhe a categoria entre [categorias].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MetaDialog(
    competencia: Competencia,
    categorias: List<CategoriaEntity>,
    categoriaFixa: Long?,
    valorAtual: Long?,
    onSalvar: (categoriaId: Long, valorCentavos: Long) -> Unit,
    onRemover: (categoriaId: Long) -> Unit,
    onCancelar: () -> Unit,
) {
    var categoriaId by rememberSaveable { mutableStateOf(categoriaFixa) }
    var valor by rememberSaveable { mutableStateOf(valorAtual?.let(::valorParaEdicao).orEmpty()) }
    var aberto by rememberSaveable { mutableStateOf(false) }
    val centavos = parseValorCentavos(valor)
    val escolhida = categorias.firstOrNull { it.id == categoriaId }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (valorAtual == null) "Meta de $competencia" else "${escolhida?.nome ?: "Meta"} · $competencia") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (categoriaFixa == null) {
                    ExposedDropdownMenuBox(expanded = aberto, onExpandedChange = { aberto = it }) {
                        OutlinedTextField(
                            value = escolhida?.nome.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Categoria") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = aberto) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                        )
                        ExposedDropdownMenu(expanded = aberto, onDismissRequest = { aberto = false }) {
                            categorias.forEach { c ->
                                DropdownMenuItem(text = { Text(c.nome) }, onClick = { categoriaId = c.id; aberto = false })
                            }
                        }
                    }
                } else if (valorAtual == null) {
                    Text(escolhida?.nome.orEmpty(), fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = valor,
                    onValueChange = { valor = it },
                    label = { Text("Quanto pode gastar (R$)") },
                    singleLine = true,
                    isError = valor.isNotBlank() && centavos == null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSalvar(categoriaId!!, centavos!!) },
                enabled = categoriaId != null && centavos != null,
            ) { Text("Salvar") }
        },
        dismissButton = {
            Row {
                if (valorAtual != null && categoriaFixa != null) {
                    TextButton(onClick = { onRemover(categoriaFixa) }) { Text("Remover", color = corDoSaldo(-1)) }
                }
                TextButton(onClick = onCancelar) { Text("Cancelar") }
            }
        },
    )
}
