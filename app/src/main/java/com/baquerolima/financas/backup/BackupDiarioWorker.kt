package com.baquerolima.financas.backup

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.baquerolima.financas.FinancasApp
import java.util.concurrent.TimeUnit

/** Roda uma vez por dia, mesmo com o app fechado, e grava o backup na pasta escolhida. */
class BackupDiarioWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {
    override suspend fun doWork(): Result {
        val servico = (applicationContext as FinancasApp).backup
        if (servico.estado.value.pasta == null) return Result.success()
        // Falha de gravação: tenta de novo mais tarde (o WorkManager espaça as tentativas).
        return if (servico.fazerBackupDiario()) Result.success() else if (runAttemptCount < 3) Result.retry() else Result.failure()
    }

    companion object {
        private const val NOME = "backup-diario"

        /** Agenda (ou mantém, se já agendado) o backup a cada 24 h, só com bateria boa. */
        fun agendar(contexto: Context) {
            val pedido = PeriodicWorkRequestBuilder<BackupDiarioWorker>(1, TimeUnit.DAYS)
                .setConstraints(Constraints.Builder().setRequiresBatteryNotLow(true).build())
                .build()
            WorkManager.getInstance(contexto).enqueueUniquePeriodicWork(NOME, ExistingPeriodicWorkPolicy.KEEP, pedido)
        }

        fun cancelar(contexto: Context) {
            WorkManager.getInstance(contexto).cancelUniqueWork(NOME)
        }
    }
}
