package com.baquerolima.financas.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.baquerolima.financas.domain.Natureza
import com.baquerolima.financas.domain.formatarCentavos

/** Tipos de arquivo oferecidos no seletor; CSV aparece com tipos diferentes conforme o app de origem. */
val TIPOS_CSV = arrayOf(
    "text/*",
    "text/csv",
    "text/comma-separated-values",
    "application/csv",
    "application/vnd.ms-excel",
    "application/octet-stream",
)

private const val MAX_ERROS_LISTADOS = 50

/** Diálogos da importação: carregando, pré-visualização com o que será criado, resultado. */
@Composable
fun ImportacaoCsvDialogos(estado: ImportacaoEstado, onConfirmar: () -> Unit, onFechar: () -> Unit, onConcluir: () -> Unit) {
    when (estado) {
        ImportacaoEstado.Fechada -> Unit
        ImportacaoEstado.Lendo -> AlertDialog(
            onDismissRequest = {},
            title = { Text("Lendo arquivo…") },
            text = {
                Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(24.dp))
                }
            },
            confirmButton = {},
        )
        is ImportacaoEstado.Falhou -> AlertDialog(
            onDismissRequest = onFechar,
            title = { Text("Importação de CSV") },
            text = { Text(estado.mensagem) },
            confirmButton = { TextButton(onClick = onFechar) { Text("OK") } },
        )
        is ImportacaoEstado.Concluida -> AlertDialog(
            onDismissRequest = onConcluir,
            title = { Text("Importação concluída") },
            text = { Text("${estado.importadas} lançamento(s) importado(s).") },
            confirmButton = { TextButton(onClick = onConcluir) { Text("OK") } },
        )
        is ImportacaoEstado.Previa -> Previa(estado, onConfirmar, onFechar)
    }
}

@Composable
private fun Previa(p: ImportacaoEstado.Previa, onConfirmar: () -> Unit, onFechar: () -> Unit) {
    AlertDialog(
        onDismissRequest = { if (!p.gravando) onFechar() },
        title = { Text("Importar lançamentos") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (p.novas.isEmpty()) {
                    Text("Nenhum lançamento novo para importar.", fontWeight = FontWeight.Bold)
                } else {
                    val competencias = p.novas.map { it.competencia }
                    val de = competencias.minBy { it.aaaamm }
                    val ate = competencias.maxBy { it.aaaamm }
                    Text(
                        "${p.novas.size} lançamento(s) novo(s), competências $de a $ate.",
                        fontWeight = FontWeight.Bold,
                    )
                    Natureza.entries.forEach { n ->
                        val daNatureza = p.novas.filter { it.natureza == n }
                        if (daNatureza.isNotEmpty()) {
                            Text("• ${n.rotulo()}: ${daNatureza.size}, total ${formatarCentavos(daNatureza.sumOf { it.valorCentavos })}")
                        }
                    }
                }
                if (p.duplicadas > 0) {
                    Text("${p.duplicadas} linha(s) já existem no app (mesma data, valor, descrição e contas) e serão ignoradas.")
                }
                if (p.plano.contasNovas.isNotEmpty()) {
                    Secao("Contas que serão criadas")
                    p.plano.contasNovas.forEach { Text("• ${it.nome} · ${it.tipo.rotulo()}") }
                    Text(
                        "O tipo foi deduzido pela natureza; dá para mudar depois em Contas.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (p.plano.categoriasNovas.isNotEmpty()) {
                    Secao("Categorias que serão criadas")
                    Text(p.plano.categoriasNovas.joinToString(", "))
                }
                if (p.plano.subcategoriasNovas.isNotEmpty()) {
                    Secao("Subcategorias que serão criadas")
                    p.plano.subcategoriasNovas.forEach { (cat, sub) -> Text("• $cat › $sub") }
                }
                if (p.erros.isNotEmpty()) {
                    Secao("${p.erros.size} linha(s) com erro, não serão importadas", erro = true)
                    p.erros.take(MAX_ERROS_LISTADOS).forEach {
                        Text("Linha ${it.linha}: ${it.mensagem}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (p.erros.size > MAX_ERROS_LISTADOS) {
                        Text("… e mais ${p.erros.size - MAX_ERROS_LISTADOS}.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirmar, enabled = p.novas.isNotEmpty() && !p.gravando) {
                Text(if (p.gravando) "Importando…" else "Importar ${p.novas.size}")
            }
        },
        dismissButton = { TextButton(onClick = onFechar, enabled = !p.gravando) { Text("Cancelar") } },
    )
}

@Composable
private fun Secao(texto: String, erro: Boolean = false) = Text(
    texto,
    style = MaterialTheme.typography.titleSmall,
    color = if (erro) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
)
