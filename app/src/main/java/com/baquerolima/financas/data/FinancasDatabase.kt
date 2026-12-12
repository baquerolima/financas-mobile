package com.baquerolima.financas.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import java.time.LocalDate

class Conversores {
    @TypeConverter fun deData(data: LocalDate): Long = data.toEpochDay()
    @TypeConverter fun paraData(dias: Long): LocalDate = LocalDate.ofEpochDay(dias)
}

@Database(
    entities = [ContaEntity::class, CategoriaEntity::class, LancamentoEntity::class],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Conversores::class)
abstract class FinancasDatabase : RoomDatabase() {
    abstract fun dao(): FinancasDao

    companion object {
        fun criar(context: Context): FinancasDatabase =
            Room.databaseBuilder(context, FinancasDatabase::class.java, "financas.db")
                .addMigrations(MIGRACAO_1_2, MIGRACAO_2_3)
                .build()

        /**
         * Na versão 1 a conta de débito era para onde o valor ia. Passou a ser de onde ele sai
         * (convenção do extrato bancário), então os lançamentos já gravados trocam as duas contas.
         */
        val MIGRACAO_1_2 = object : Migration(1, 2) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "UPDATE lancamentos SET contaDebitoId = contaCreditoId, contaCreditoId = contaDebitoId",
                )
            }
        }

        /** Versão 3: contas podem ser ocultadas da tela inicial. Todas começam visíveis. */
        val MIGRACAO_2_3 = object : Migration(2, 3) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE contas ADD COLUMN oculta INTEGER NOT NULL DEFAULT 0")
            }
        }
    }
}
