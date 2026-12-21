package com.baquerolima.financas.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FinancasDao {
    @Query("SELECT * FROM lancamentos ORDER BY data DESC, id DESC")
    fun observarLancamentos(): Flow<List<LancamentoEntity>>

    /** Lançamentos em que a conta aparece de um dos lados, do mais antigo ao mais recente. */
    @Query("SELECT * FROM lancamentos WHERE contaDebitoId = :contaId OR contaCreditoId = :contaId ORDER BY data, id")
    fun observarLancamentosDaConta(contaId: Long): Flow<List<LancamentoEntity>>

    @Query("SELECT * FROM contas WHERE ativa = 1 ORDER BY tipo, nome")
    fun observarContas(): Flow<List<ContaEntity>>

    @Query("SELECT COUNT(*) FROM contas")
    suspend fun contarContas(): Int

    @Insert
    suspend fun inserirContas(contas: List<ContaEntity>)

    @Insert
    suspend fun inserirConta(conta: ContaEntity): Long

    @Update
    suspend fun atualizarConta(conta: ContaEntity)

    @Query("SELECT * FROM categorias ORDER BY nome COLLATE NOCASE")
    fun observarCategorias(): Flow<List<CategoriaEntity>>

    @Query("SELECT COUNT(*) FROM categorias")
    suspend fun contarCategorias(): Int

    @Insert
    suspend fun inserirCategoria(categoria: CategoriaEntity): Long

    @Insert
    suspend fun inserirLancamento(lancamento: LancamentoEntity): Long

    @Insert
    suspend fun inserirLancamentos(lancamentos: List<LancamentoEntity>)

    @Query("SELECT * FROM lancamentos")
    suspend fun listarLancamentos(): List<LancamentoEntity>

    @Query("SELECT * FROM contas")
    suspend fun listarContas(): List<ContaEntity>

    @Query("SELECT * FROM categorias")
    suspend fun listarCategorias(): List<CategoriaEntity>

    @Update
    suspend fun atualizarLancamento(lancamento: LancamentoEntity)

    @Query("SELECT * FROM lancamentos WHERE id = :id")
    suspend fun buscarLancamento(id: Long): LancamentoEntity?

    @Query("DELETE FROM lancamentos WHERE id = :id")
    suspend fun excluirLancamento(id: Long)

    @Query("SELECT * FROM categorias WHERE id = :id")
    suspend fun buscarCategoria(id: Long): CategoriaEntity?

    @Query("SELECT * FROM orcamentos WHERE competencia = :competencia")
    fun observarOrcamentos(competencia: Int): Flow<List<OrcamentoEntity>>

    @Query("SELECT * FROM orcamentos WHERE competencia = :competencia")
    suspend fun listarOrcamentos(competencia: Int): List<OrcamentoEntity>

    /** Competência mais recente antes de [competencia] que tem alguma meta, ou null. */
    @Query("SELECT MAX(competencia) FROM orcamentos WHERE competencia < :competencia")
    suspend fun competenciaAnteriorComOrcamento(competencia: Int): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun gravarOrcamentos(orcamentos: List<OrcamentoEntity>)

    @Query("DELETE FROM orcamentos WHERE categoriaId = :categoriaId AND competencia = :competencia")
    suspend fun apagarOrcamento(categoriaId: Long, competencia: Int)

    @Query("SELECT * FROM subcontas ORDER BY nome COLLATE NOCASE")
    fun observarSubcontas(): Flow<List<SubcontaEntity>>

    @Insert
    suspend fun inserirSubconta(subconta: SubcontaEntity): Long

    @Query("UPDATE subcontas SET nome = :nome WHERE id = :id")
    suspend fun renomearSubconta(id: Long, nome: String)

    // --- Backup e restauração ---

    @Query("SELECT * FROM subcontas")
    suspend fun listarSubcontas(): List<SubcontaEntity>

    /** Metas de todas as competências; avisa o widget de orçamento quando alguma muda. */
    @Query("SELECT * FROM orcamentos")
    fun observarTodosOrcamentos(): Flow<List<OrcamentoEntity>>

    @Query("SELECT * FROM orcamentos")
    suspend fun listarTodosOrcamentos(): List<OrcamentoEntity>

    @Query("DELETE FROM lancamentos")
    suspend fun apagarLancamentos()

    @Query("DELETE FROM orcamentos")
    suspend fun apagarOrcamentos()

    @Query("DELETE FROM subcontas")
    suspend fun apagarSubcontas()

    @Query("DELETE FROM categorias")
    suspend fun apagarCategorias()

    @Query("DELETE FROM contas")
    suspend fun apagarContas()

    @Insert
    suspend fun inserirSubcontas(subcontas: List<SubcontaEntity>)

    @Insert
    suspend fun inserirCategorias(categorias: List<CategoriaEntity>)
}
