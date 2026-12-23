package com.baquerolima.financas.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FiltroExtratoTest {
    private val alimentacao = 1L
    private val mercado = 2L
    private val restaurante = 3L
    private val agua = 4L
    private val lazer = 5L
    private val paiDe = mapOf(alimentacao to null, mercado to alimentacao, restaurante to alimentacao, agua to null, lazer to null)
    private val nomes = mapOf(
        alimentacao to "Alimentação", mercado to "Mercado", restaurante to "Restaurante", agua to "Água", lazer to "Lazer",
    )
    private val dez = Competencia.de(12, 2026)
    private val jan = Competencia.de(1, 2027)

    @Test fun semFiltroAceitaTudo() {
        assertFalse(FiltroExtrato().ativo)
        assertTrue(FiltroExtrato().aceita(dez, null, paiDe))
        assertTrue(FiltroExtrato().aceita(jan, mercado, paiDe))
    }

    @Test fun filtraPorCompetencia() {
        val f = FiltroExtrato(competencia = dez)
        assertTrue(f.aceita(dez, mercado, paiDe))
        assertFalse(f.aceita(jan, mercado, paiDe))
    }

    @Test fun categoriaPrincipalIncluiSubcategorias() {
        val f = FiltroExtrato(categoria = FiltroCategoria(alimentacao))
        assertTrue(f.aceita(dez, alimentacao, paiDe))
        assertTrue(f.aceita(dez, mercado, paiDe))
        assertFalse(f.aceita(dez, lazer, paiDe))
        assertFalse(f.aceita(dez, null, paiDe))
    }

    @Test fun subcategoriaNaoIncluiIrmasNemPai() {
        val f = FiltroExtrato(categoria = FiltroCategoria(mercado))
        assertTrue(f.aceita(dez, mercado, paiDe))
        assertFalse(f.aceita(dez, restaurante, paiDe))
        assertFalse(f.aceita(dez, alimentacao, paiDe))
    }

    @Test fun semCategoriaSoAceitaLancamentoSemCategoria() {
        val f = FiltroExtrato(categoria = FiltroCategoria(null))
        assertTrue(f.aceita(dez, null, paiDe))
        // Uma categoria principal tem pai null, mas não é "sem categoria".
        assertFalse(f.aceita(dez, lazer, paiDe))
    }

    @Test fun combinaOsDoisFiltros() {
        val f = FiltroExtrato(dez, FiltroCategoria(alimentacao))
        assertTrue(f.aceita(dez, mercado, paiDe))
        assertFalse(f.aceita(jan, mercado, paiDe))
        assertFalse(f.aceita(dez, lazer, paiDe))
    }

    @Test fun filtraPeloLadoDaConta() {
        val conta = 10L
        val entrou = Movimento(contaDebitoId = 20, contaCreditoId = conta, valorCentavos = 100)
        val saiu = Movimento(contaDebitoId = conta, contaCreditoId = 20, valorCentavos = 100)
        val credito = FiltroExtrato(lado = LadoLancamento.CREDITO)
        val debito = FiltroExtrato(lado = LadoLancamento.DEBITO)
        assertTrue(credito.ativo)
        assertTrue(credito.aceitaLado(conta, entrou))
        assertFalse(credito.aceitaLado(conta, saiu))
        assertTrue(debito.aceitaLado(conta, saiu))
        assertFalse(debito.aceitaLado(conta, entrou))
        assertTrue(FiltroExtrato().aceitaLado(conta, entrou))
        assertTrue(FiltroExtrato().aceitaLado(conta, saiu))
    }

    @Test fun transferenciaNaMesmaContaPassaNosDoisLados() {
        val entreSubcontas = Movimento(contaDebitoId = 10, contaCreditoId = 10, valorCentavos = 100)
        assertTrue(FiltroExtrato(lado = LadoLancamento.CREDITO).aceitaLado(10, entreSubcontas))
        assertTrue(FiltroExtrato(lado = LadoLancamento.DEBITO).aceitaLado(10, entreSubcontas))
    }

    @Test fun opcoesSoComCategoriasUsadasEmOrdemAlfabetica() {
        val opcoes = opcoesDeCategoria(listOf(null, restaurante, mercado, agua, mercado), paiDe, nomes)
        // Alimentação entra por causa das subcategorias; Lazer não aparece em nenhum lançamento.
        assertEquals(
            listOf("Água" to false, "Alimentação" to false, "Mercado" to true, "Restaurante" to true, NOME_SEM_CATEGORIA to false),
            opcoes.map { it.nome to it.subcategoria },
        )
    }

    @Test fun semLancamentosNaoHaOpcoes() = assertEquals(emptyList<OpcaoCategoria>(), opcoesDeCategoria(emptyList(), paiDe, nomes))
}
