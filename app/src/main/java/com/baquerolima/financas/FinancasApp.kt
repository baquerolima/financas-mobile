package com.baquerolima.financas

import android.app.Application
import androidx.room.withTransaction
import com.baquerolima.financas.backup.BackupDiarioWorker
import com.baquerolima.financas.backup.ServicoBackup
import com.baquerolima.financas.data.FinancasDatabase
import com.baquerolima.financas.data.PreferenciaInicioCompetencia
import com.baquerolima.financas.data.Repositorio
import com.baquerolima.financas.widget.OrcamentoWidget
import com.baquerolima.financas.widget.SaldoWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

/** Ponto de entrada do processo: cria o banco uma única vez e o compartilha com as telas. */
class FinancasApp : Application() {
    val repositorio: Repositorio by lazy {
        val banco = FinancasDatabase.criar(this)
        Repositorio(banco.dao()) { bloco -> banco.withTransaction { bloco() } }
    }

    /** Configuração "Dia de início da competência", lida por todas as telas. */
    val inicioCompetencia: PreferenciaInicioCompetencia by lazy { PreferenciaInicioCompetencia(this) }

    /** Exportar, restaurar e backup diário dos dados. */
    val backup: ServicoBackup by lazy { ServicoBackup(this) }

    private val escopo = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        // Garante que o backup diário continua agendado (ex.: depois de atualizar o APK).
        if (backup.estado.value.pasta != null) BackupDiarioWorker.agendar(this)
        // Enquanto o app está aberto, qualquer mudança em lançamentos, contas, metas, categorias ou
        // no dia de início atualiza os widgets da tela inicial (salvar, editar, excluir, importar CSV...).
        escopo.launch {
            combine(
                repositorio.lancamentos,
                repositorio.contas,
                repositorio.categorias,
                repositorio.todosOrcamentos,
                inicioCompetencia.valor,
            ) { _, _, _, _, _ -> }
                .debounce(500)
                .collect {
                    SaldoWidget.atualizarTodos(this@FinancasApp)
                    OrcamentoWidget.atualizarTodos(this@FinancasApp)
                }
        }
    }
}
