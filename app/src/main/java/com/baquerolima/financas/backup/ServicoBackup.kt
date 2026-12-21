package com.baquerolima.financas.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.baquerolima.financas.FinancasApp
import com.baquerolima.financas.data.BackupInvalidoException
import com.baquerolima.financas.data.DadosBackup
import com.baquerolima.financas.data.FormatoBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Situação do backup diário, mostrada na tela de Backup. */
data class EstadoBackup(
    /** Pasta escolhida para o backup diário; null = backup diário desligado. */
    val pasta: Uri? = null,
    val nomePasta: String? = null,
    val ultimoBackup: LocalDateTime? = null,
    /** Mensagem do último erro do backup diário; null se o último deu certo. */
    val ultimoErro: String? = null,
)

/**
 * Gera, grava e restaura backups. O backup é um arquivo JSON com todos os dados do app.
 *
 * - Exportar: o usuário escolhe onde salvar (Downloads, Drive...), uma vez.
 * - Backup diário: grava um arquivo por dia numa pasta escolhida pelo usuário, que continua
 *   existindo mesmo se o app for desinstalado. Guarda os [MANTER] mais recentes.
 * - Restaurar: substitui todos os dados atuais pelos de um arquivo de backup.
 */
class ServicoBackup(private val app: FinancasApp) {
    private val prefs = app.getSharedPreferences("backup", Context.MODE_PRIVATE)
    private val resolver get() = app.contentResolver

    private val _estado = MutableStateFlow(lerEstado())
    val estado: StateFlow<EstadoBackup> = _estado.asStateFlow()

    private fun lerEstado(): EstadoBackup {
        val pasta = prefs.getString(CHAVE_PASTA, null)?.let(Uri::parse)
        return EstadoBackup(
            pasta = pasta,
            nomePasta = prefs.getString(CHAVE_NOME_PASTA, null),
            ultimoBackup = prefs.getString(CHAVE_ULTIMO, null)?.let(LocalDateTime::parse),
            ultimoErro = prefs.getString(CHAVE_ERRO, null),
        )
    }

    /** Conteúdo atual do app no formato do arquivo de backup. */
    suspend fun gerarJson(): String {
        val dados = app.repositorio.dadosParaBackup(LocalDateTime.now())
            .copy(inicioCompetencia = app.inicioCompetencia.valor.value)
        return FormatoBackup.paraJson(dados)
    }

    /** Grava o backup no arquivo que o usuário acabou de criar no seletor do Android. */
    suspend fun exportarPara(destino: Uri) {
        val json = gerarJson()
        withContext(Dispatchers.IO) {
            val saida = resolver.openOutputStream(destino, "wt") ?: throw IOException("Não foi possível abrir o arquivo.")
            saida.bufferedWriter(Charsets.UTF_8).use { it.write(json) }
        }
    }

    /** Lê e confere um arquivo de backup escolhido pelo usuário, sem mudar nada ainda. */
    suspend fun ler(origem: Uri): DadosBackup = withContext(Dispatchers.IO) {
        val entrada = resolver.openInputStream(origem) ?: throw IOException("Não foi possível abrir o arquivo.")
        val texto = entrada.bufferedReader(Charsets.UTF_8).use { it.readText() }
        FormatoBackup.deJson(texto)
    }

    /**
     * Substitui todos os dados pelos do backup. Antes, se há pasta de backup diário, grava lá uma
     * cópia do estado atual ("financas-antes-de-restaurar-..."), para dar para voltar atrás.
     */
    suspend fun restaurar(dados: DadosBackup) {
        _estado.value.pasta?.let { pasta ->
            val momento = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmm"))
            gravarNaPasta(pasta, "financas-antes-de-restaurar-$momento.json", gerarJson())
        }
        app.repositorio.restaurar(dados)
        dados.inicioCompetencia?.let { app.inicioCompetencia.gravar(it) }
    }

    /** Liga o backup diário na pasta escolhida (permissão guardada para sempre) e já faz o primeiro. */
    suspend fun escolherPasta(pasta: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        resolver.takePersistableUriPermission(pasta, flags)
        // Se trocou de pasta, solta a anterior.
        _estado.value.pasta?.takeIf { it != pasta }?.let { antiga ->
            runCatching { resolver.releasePersistableUriPermission(antiga, flags) }
        }
        val nome = withContext(Dispatchers.IO) { nomeDaPasta(pasta) }
        prefs.edit().putString(CHAVE_PASTA, pasta.toString()).putString(CHAVE_NOME_PASTA, nome).apply()
        _estado.value = lerEstado()
        BackupDiarioWorker.agendar(app)
        fazerBackupDiario()
    }

    /** Desliga o backup diário. Os arquivos já gravados ficam na pasta. */
    fun desligarBackupDiario() {
        val pasta = _estado.value.pasta
        BackupDiarioWorker.cancelar(app)
        prefs.edit().remove(CHAVE_PASTA).remove(CHAVE_NOME_PASTA).remove(CHAVE_ERRO).apply()
        pasta?.let {
            runCatching {
                resolver.releasePersistableUriPermission(
                    it, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
        }
        _estado.value = lerEstado()
    }

    /**
     * Grava o backup do dia na pasta (substitui o do mesmo dia, se já houver) e apaga os mais
     * antigos além dos [MANTER] mais recentes. Devolve false se não há pasta ou se falhou.
     */
    suspend fun fazerBackupDiario(): Boolean {
        val pasta = _estado.value.pasta ?: return false
        return try {
            val agora = LocalDateTime.now()
            gravarNaPasta(pasta, FormatoBackup.nomeArquivo(agora.toLocalDate()), gerarJson())
            withContext(Dispatchers.IO) { apagarAntigos(pasta) }
            prefs.edit().putString(CHAVE_ULTIMO, agora.toString()).remove(CHAVE_ERRO).apply()
            _estado.value = lerEstado()
            true
        } catch (e: Exception) {
            val mensagem = if (e is SecurityException) {
                "Sem permissão para gravar na pasta. Escolha a pasta de novo."
            } else {
                e.message ?: "Erro desconhecido"
            }
            prefs.edit().putString(CHAVE_ERRO, mensagem).apply()
            _estado.value = lerEstado()
            false
        }
    }

    private suspend fun gravarNaPasta(pasta: Uri, nome: String, json: String) = withContext(Dispatchers.IO) {
        val idPasta = DocumentsContract.getTreeDocumentId(pasta)
        val uriPasta = DocumentsContract.buildDocumentUriUsingTree(pasta, idPasta)
        // Um arquivo por dia: o do mesmo dia é substituído em vez de virar "nome (1).json".
        filhos(pasta).filter { it.second == nome }.forEach { (id, _) ->
            DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(pasta, id))
        }
        val arquivo = DocumentsContract.createDocument(resolver, uriPasta, "application/json", nome)
            ?: throw IOException("Não foi possível criar o arquivo na pasta.")
        val saida = resolver.openOutputStream(arquivo, "wt") ?: throw IOException("Não foi possível abrir o arquivo.")
        saida.bufferedWriter(Charsets.UTF_8).use { it.write(json) }
    }

    private fun apagarAntigos(pasta: Uri) {
        filhos(pasta)
            .filter { (_, nome) -> nome.startsWith(FormatoBackup.PREFIXO_ARQUIVO) && nome.endsWith(".json") }
            .sortedByDescending { it.second } // o nome tem a data AAAA-MM-DD, então ordena por data
            .drop(MANTER)
            .forEach { (id, _) ->
                runCatching { DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(pasta, id)) }
            }
    }

    /** (id, nome) dos arquivos diretamente dentro da pasta. */
    private fun filhos(pasta: Uri): List<Pair<String, String>> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(pasta, DocumentsContract.getTreeDocumentId(pasta))
        val colunas = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME)
        val lista = mutableListOf<Pair<String, String>>()
        resolver.query(uri, colunas, null, null, null)?.use { c ->
            while (c.moveToNext()) lista += c.getString(0) to (c.getString(1) ?: "")
        }
        return lista
    }

    private fun nomeDaPasta(pasta: Uri): String? = runCatching {
        val uri = DocumentsContract.buildDocumentUriUsingTree(pasta, DocumentsContract.getTreeDocumentId(pasta))
        resolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    companion object {
        /** Quantos backups diários ficam guardados na pasta. */
        const val MANTER = 30

        private const val CHAVE_PASTA = "pasta"
        private const val CHAVE_NOME_PASTA = "nome_pasta"
        private const val CHAVE_ULTIMO = "ultimo_backup"
        private const val CHAVE_ERRO = "ultimo_erro"

        /** Mensagem amigável para mostrar quando ler ou restaurar falha. */
        fun mensagemDeErro(e: Throwable): String = when (e) {
            is BackupInvalidoException -> e.message ?: "Arquivo de backup inválido."
            else -> "Não foi possível concluir: ${e.message ?: e.javaClass.simpleName}"
        }
    }
}
