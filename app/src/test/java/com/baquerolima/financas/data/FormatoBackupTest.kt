package com.baquerolima.financas.data

import com.baquerolima.financas.domain.Escopo
import com.baquerolima.financas.domain.InicioCompetencia
import com.baquerolima.financas.domain.Natureza
import com.baquerolima.financas.domain.TipoConta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class FormatoBackupTest {
    private val dados = DadosBackup(
        geradoEm = LocalDateTime.of(2026, 12, 20, 3, 0),
        contas = listOf(
            ContaEntity(1, "Conta corrente", TipoConta.ATIVO),
            ContaEntity(2, "Cartão de crédito", TipoConta.PASSIVO, oculta = true),
            ContaEntity(3, "Investimentos", TipoConta.ATIVO, ativa = false),
        ),
        subcontas = listOf(SubcontaEntity(7, 3, "CDB")),
        categorias = listOf(
            CategoriaEntity(11, "Mercado", paiId = 10),
            CategoriaEntity(10, "Alimentação"),
        ),
        lancamentos = listOf(
            LancamentoEntity(
                id = 100, data = LocalDate.of(2026, 12, 5), descricao = "Pão \"francês\" & café",
                valorCentavos = 1234, contaDebitoId = 2, contaCreditoId = 1, categoriaId = 11,
                natureza = Natureza.DESPESA, competencia = 202612, recorrente = true, escopo = Escopo.FAMILIA,
            ),
            LancamentoEntity(
                id = 101, data = LocalDate.of(2026, 12, 6), descricao = "Aporte",
                valorCentavos = 50000, contaDebitoId = 1, contaCreditoId = 3, categoriaId = null,
                natureza = Natureza.INVESTIMENTO, competencia = 202612, recorrente = false, escopo = Escopo.PESSOAL,
                subcontaCreditoId = 7,
            ),
        ),
        orcamentos = listOf(OrcamentoEntity(10, 202612, 80000)),
        inicioCompetencia = InicioCompetencia(25, mesAnterior = true),
    )

    @Test
    fun idaEVoltaPreservaTudo() {
        assertEquals(dados, FormatoBackup.deJson(FormatoBackup.paraJson(dados)))
    }

    @Test
    fun backupSemDiaDeInicioContinuaValido() {
        val semDia = dados.copy(inicioCompetencia = null)
        assertEquals(semDia, FormatoBackup.deJson(FormatoBackup.paraJson(semDia)))
    }

    @Test
    fun recusaArquivoQueNaoEBackup() {
        assertThrows(BackupInvalidoException::class.java) { FormatoBackup.deJson("data;descricao;valor") }
        assertThrows(BackupInvalidoException::class.java) { FormatoBackup.deJson("""{"a": 1}""") }
    }

    @Test
    fun recusaVersaoMaisNova() {
        val json = FormatoBackup.paraJson(dados).replace("\"versao\": 1", "\"versao\": 99")
        assertThrows(BackupInvalidoException::class.java) { FormatoBackup.deJson(json) }
    }

    @Test
    fun recusaLancamentoComContaInexistente() {
        val quebrado = dados.copy(contas = dados.contas.filter { it.id != 3L }, subcontas = emptyList())
        val json = FormatoBackup.paraJson(quebrado.copy(lancamentos = quebrado.lancamentos.take(1)))
            .replace("\"contaCreditoId\": 1", "\"contaCreditoId\": 3")
        assertThrows(BackupInvalidoException::class.java) { FormatoBackup.deJson(json) }
    }

    @Test
    fun categoriasPaisAntesDasSubcategorias() {
        val ordem = FormatoBackup.categoriasPaisPrimeiro(dados.categorias).map { it.id }
        assertEquals(listOf(10L, 11L), ordem)
    }

    @Test
    fun nomeDoArquivoTemAData() {
        assertEquals("financas-backup-2026-12-20.json", FormatoBackup.nomeArquivo(LocalDate.of(2026, 12, 20)))
    }
}
