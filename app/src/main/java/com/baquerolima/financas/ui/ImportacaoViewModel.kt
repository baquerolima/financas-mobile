package com.baquerolima.financas.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baquerolima.financas.data.Repositorio
import com.baquerolima.financas.domain.ErroCsv
import com.baquerolima.financas.domain.LinhaCsv
import com.baquerolima.financas.domain.PlanoImportacao
import com.baquerolima.financas.domain.decodificarTexto
import com.baquerolima.financas.domain.lerCsv
import com.baquerolima.financas.domain.planejarImportacao
import com.baquerolima.financas.domain.separarDuplicadas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Passos da importação de CSV: nada aberto, lendo, pré-visualização, gravando, concluído. */
sealed interface ImportacaoEstado {
    data object Fechada : ImportacaoEstado
    data object Lendo : ImportacaoEstado

    data class Previa(
        val novas: List<LinhaCsv>,
        val duplicadas: Int,
        val erros: List<ErroCsv>,
        val plano: PlanoImportacao,
        val gravando: Boolean = false,
    ) : ImportacaoEstado

    data class Concluida(val importadas: Int) : ImportacaoEstado
    data class Falhou(val mensagem: String) : ImportacaoEstado
}

class ImportacaoViewModel(private val repositorio: Repositorio) : ViewModel() {
    private val _estado = MutableStateFlow<ImportacaoEstado>(ImportacaoEstado.Fechada)
    val estado: StateFlow<ImportacaoEstado> = _estado.asStateFlow()

    /** Lê o arquivo escolhido e monta a pré-visualização; nada é gravado ainda. */
    fun ler(lerBytes: () -> ByteArray?) {
        _estado.value = ImportacaoEstado.Lendo
        viewModelScope.launch {
            _estado.value = try {
                val bytes = withContext(Dispatchers.IO) { lerBytes() }
                    ?: throw IllegalStateException("não foi possível abrir o arquivo")
                val leitura = withContext(Dispatchers.Default) { lerCsv(decodificarTexto(bytes)) }
                val atual = repositorio.situacaoAtual()
                val (novas, duplicadas) = separarDuplicadas(leitura.linhas, atual.chaves)
                ImportacaoEstado.Previa(
                    novas = novas,
                    duplicadas = duplicadas.size,
                    erros = leitura.erros,
                    plano = planejarImportacao(novas, atual.contas, atual.categorias),
                )
            } catch (e: Exception) {
                ImportacaoEstado.Falhou("Erro ao ler o arquivo: ${e.message ?: e::class.simpleName}")
            }
        }
    }

    fun confirmar() {
        val previa = _estado.value as? ImportacaoEstado.Previa ?: return
        if (previa.gravando || previa.novas.isEmpty()) return
        _estado.update { previa.copy(gravando = true) }
        viewModelScope.launch {
            _estado.value = try {
                repositorio.importar(previa.novas)
                ImportacaoEstado.Concluida(previa.novas.size)
            } catch (e: Exception) {
                ImportacaoEstado.Falhou("Nada foi importado: ${e.message ?: e::class.simpleName}")
            }
        }
    }

    fun fechar() {
        _estado.value = ImportacaoEstado.Fechada
    }
}
