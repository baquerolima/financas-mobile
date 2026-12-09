package com.baquerolima.financas.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import java.time.LocalDate

class Conversores {
    @TypeConverter fun deData(data: LocalDate): Long = data.toEpochDay()
    @TypeConverter fun paraData(dias: Long): LocalDate = LocalDate.ofEpochDay(dias)
}

@Database(
    entities = [ContaEntity::class, CategoriaEntity::class, LancamentoEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Conversores::class)
abstract class FinancasDatabase : RoomDatabase() {
    abstract fun dao(): FinancasDao

    companion object {
        fun criar(context: Context): FinancasDatabase =
            Room.databaseBuilder(context, FinancasDatabase::class.java, "financas.db").build()
    }
}
