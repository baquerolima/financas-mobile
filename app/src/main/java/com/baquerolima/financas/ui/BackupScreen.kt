package com.baquerolima.financas.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.baquerolima.financas.FinancasApp
import com.baquerolima.financas.backup.ServicoBackup
import com.baquerolima.financas.data.DadosBackup
import com.baquerolima.financas.data.FormatoBackup
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val FORMATO_MOMENTO = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm")

/**
 * Tela de Backup: exportar um arquivo agora, ligar o backup diário numa pasta e restaurar
 * todos os dados a partir de um arquivo de backup.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(onVoltar: () -> Unit) {
    val servico = (LocalContext.current.applicationContext as FinancasApp).backup
    val estado by servico.estado.collectAsStateWithLifecycle()
    val escopo = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var ocupado by remember { mutableStateOf(false) }
    var aRestaurar by remember { mutableStateOf<DadosBackup?>(null) }
    BackHandler(onBack = onVoltar)

    fun executar(sucesso: String?, bloco: suspend () -> Unit) {
        ocupado = true
        escopo.launch {
            val mensagem = try {
                bloco()
                sucesso
            } catch (e: Exception) {
                ServicoBackup.mensagemDeErro(e)
            }
            ocupado = false
            mensagem?.let { snackbar.showSnackbar(it) }
        }
    }

    val exportar = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) executar("Backup exportado") { servico.exportarPara(uri) }
    }
    val escolherPasta = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) executar(null) {
            servico.escolherPasta(uri)
            snackbar.showSnackbar(
                if (servico.estado.value.ultimoErro == null) "Backup diário ligado" else "Pasta escolhida, mas o backup falhou",
            )
        }
    }
    val abrirBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        // Primeiro só lê e confere; a troca dos dados acontece depois da confirmação.
        if (uri != null) executar(null) { aRestaurar = servico.ler(uri) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Backup") },
                navigationIcon = { TextButton(onClick = onVoltar) { Text("‹ Voltar") } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Secao("Exportar backup") {
                Text(
                    "Salva um arquivo com todos os lançamentos, contas, categorias e metas. " +
                        "Você escolhe onde: Downloads, Google Drive, e-mail...",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { exportar.launch(FormatoBackup.nomeArquivo(LocalDate.now())) },
                    enabled = !ocupado,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Exportar backup") }
            }

            Secao("Backup diário") {
                val pasta = estado.pasta
                if (pasta == null) {
                    Text(
                        "Desligado. Escolha uma pasta do celular (ex.: Documentos/Backup Finanças) e o app " +
                            "grava lá um backup por dia, mesmo fechado. A pasta continua existindo se o app for " +
                            "desinstalado. Ficam os ${ServicoBackup.MANTER} mais recentes.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { escolherPasta.launch(null) },
                        enabled = !ocupado,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Escolher pasta e ligar") }
                } else {
                    Text("Pasta: ${estado.nomePasta ?: pasta.lastPathSegment ?: "escolhida"}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Último backup: " + (estado.ultimoBackup?.format(FORMATO_MOMENTO) ?: "ainda não feito"),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    estado.ultimoErro?.let {
                        Text("Falhou da última vez: $it", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            executar(null) {
                                val ok = servico.fazerBackupDiario()
                                snackbar.showSnackbar(if (ok) "Backup feito" else "O backup falhou")
                            }
                        },
                        enabled = !ocupado,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Fazer backup agora") }
                    OutlinedButton(
                        onClick = { escolherPasta.launch(pasta) },
                        enabled = !ocupado,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Trocar pasta") }
                    TextButton(
                        onClick = { executar("Backup diário desligado") { servico.desligarBackupDiario() } },
                        enabled = !ocupado,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Desligar backup diário") }
                }
            }

            Secao("Restaurar") {
                Text(
                    "Troca todos os dados atuais pelos de um arquivo de backup (exportado ou diário).",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { abrirBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) },
                    enabled = !ocupado,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Restaurar de um arquivo") }
            }
        }
    }

    aRestaurar?.let { dados ->
        val temPasta = estado.pasta != null
        AlertDialog(
            onDismissRequest = { aRestaurar = null },
            title = { Text("Restaurar backup?") },
            text = {
                Text(
                    "Backup de ${dados.geradoEm.format(FORMATO_MOMENTO)}, com ${dados.lancamentos.size} lançamentos, " +
                        "${dados.contas.size} contas e ${dados.categorias.size} categorias.\n\n" +
                        "Todos os dados atuais serão substituídos. " +
                        if (temPasta) "Antes, uma cópia dos dados atuais será salva na pasta do backup diário."
                        else "Os dados atuais não têm backup: exporte um antes, se quiser guardá-los.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    aRestaurar = null
                    executar("Backup restaurado") { servico.restaurar(dados) }
                }) { Text("Restaurar") }
            },
            dismissButton = { TextButton(onClick = { aRestaurar = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun Secao(titulo: String, conteudo: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            conteudo()
        }
    }
}
