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
    entities = [ContaEntity::class, CategoriaEntity::class, LancamentoEntity::class, OrcamentoEntity::class, SubcontaEntity::class],
    version = 5,
    exportSchema = true,
)
@TypeConverters(Conversores::class)
abstract class FinancasDatabase : RoomDatabase() {
    abstract fun dao(): FinancasDao

    companion object {
        fun criar(context: Context): FinancasDatabase =
            Room.databaseBuilder(context, FinancasDatabase::class.java, "financas.db")
                .addMigrations(MIGRACAO_1_2, MIGRACAO_2_3, MIGRACAO_3_4, MIGRACAO_4_5)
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

        /** Versão 4: metas de gasto (orçamentos) por categoria e competência. */
        val MIGRACAO_3_4 = object : Migration(3, 4) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS `orcamentos` (`categoriaId` INTEGER NOT NULL, `competencia` INTEGER NOT NULL, " +
                        "`valorCentavos` INTEGER NOT NULL, PRIMARY KEY(`categoriaId`, `competencia`), " +
                        "FOREIGN KEY(`categoriaId`) REFERENCES `categorias`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
                )
                connection.execSQL("CREATE INDEX IF NOT EXISTS `index_orcamentos_competencia` ON `orcamentos` (`competencia`)")
            }
        }
    
        /** Versão 5: subcontas (ex.: dentro de Investimentos) e a subconta de cada lado do lançamento. */
        val MIGRACAO_4_5 = object : Migration(4, 5) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS `subcontas` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`contaId` INTEGER NOT NULL, `nome` TEXT NOT NULL, " +
                        "FOREIGN KEY(`contaId`) REFERENCES `contas`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION )",
                )
                connection.execSQL("CREATE INDEX IF NOT EXISTS `index_subcontas_contaId` ON `subcontas` (`contaId`)")
                connection.execSQL("ALTER TABLE lancamentos ADD COLUMN subcontaDebitoId INTEGER")
                connection.execSQL("ALTER TABLE lancamentos ADD COLUMN subcontaCreditoId INTEGER")
            }
        }
    }
}
