package com.baquerolima.financas.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.baquerolima.financas.domain.Escopo
import com.baquerolima.financas.domain.Movimento
import com.baquerolima.financas.domain.Natureza
import com.baquerolima.financas.domain.TipoConta
import java.time.LocalDate

@Entity(tableName = "contas")
data class ContaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nome: String,
    val tipo: TipoConta,
    val ativa: Boolean = true,
    /** Oculta não aparece na seção Contas do início, mas segue disponível nos lançamentos e no saldo. */
    @ColumnInfo(defaultValue = "0") val oculta: Boolean = false,
)

/**
 * Subconta de uma conta (ex.: "CDB", "Tesouro" dentro de "Investimentos"). O saldo continua sendo
 * da conta; a subconta só detalha para onde foi ou de onde saiu o valor.
 */
@Entity(
    tableName = "subcontas",
    foreignKeys = [ForeignKey(entity = ContaEntity::class, parentColumns = ["id"], childColumns = ["contaId"])],
    indices = [Index("contaId")],
)
data class SubcontaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contaId: Long,
    val nome: String,
)

/** Categoria com subcategorias: uma subcategoria aponta para a categoria pai. */
@Entity(
    tableName = "categorias",
    foreignKeys = [ForeignKey(entity = CategoriaEntity::class, parentColumns = ["id"], childColumns = ["paiId"])],
    indices = [Index("paiId")],
)
data class CategoriaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nome: String,
    val paiId: Long? = null,
)

@Entity(
    tableName = "lancamentos",
    foreignKeys = [
        ForeignKey(entity = ContaEntity::class, parentColumns = ["id"], childColumns = ["contaDebitoId"]),
        ForeignKey(entity = ContaEntity::class, parentColumns = ["id"], childColumns = ["contaCreditoId"]),
        ForeignKey(entity = CategoriaEntity::class, parentColumns = ["id"], childColumns = ["categoriaId"]),
    ],
    indices = [Index("contaDebitoId"), Index("contaCreditoId"), Index("categoriaId"), Index("competencia")],
)
data class LancamentoEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val data: LocalDate,
    val descricao: String,
    val valorCentavos: Long,
    /** Conta de onde o valor sai. */
    val contaDebitoId: Long,
    /** Conta para onde o valor vai. */
    val contaCreditoId: Long,
    val categoriaId: Long?,
    val natureza: Natureza,
    /** AAAAMM, ver [com.baquerolima.financas.domain.Competencia]. */
    val competencia: Int,
    val recorrente: Boolean,
    val escopo: Escopo,
    /** Subconta da conta de débito, quando a conta tem subcontas (opcional). */
    val subcontaDebitoId: Long? = null,
    /** Subconta da conta de crédito, quando a conta tem subcontas (opcional). */
    val subcontaCreditoId: Long? = null,
) {
    fun movimento() = Movimento(contaDebitoId, contaCreditoId, valorCentavos)
}

/** Valor-meta de gasto de uma categoria principal numa competência (AAAAMM). */
@Entity(
    tableName = "orcamentos",
    primaryKeys = ["categoriaId", "competencia"],
    foreignKeys = [ForeignKey(entity = CategoriaEntity::class, parentColumns = ["id"], childColumns = ["categoriaId"])],
    indices = [Index("competencia")],
)
data class OrcamentoEntity(
    val categoriaId: Long,
    val competencia: Int,
    val valorCentavos: Long,
)
