package com.baquerolima.financas.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ImportacaoCsvTest {
    private val exemplo = """
        data;valor;natureza;conta_debito;conta_credito;categoria;subcategoria;descricao;competencia;recorrente;escopo
        05/03/2026;1.234,56;Despesa;Conta corrente;Despesas gerais;Moradia;Aluguel;Aluguel março;03/2026;Sim;Família
        10/03/2026;89,90;Despesa;Cartão Nubank;Despesas gerais;Alimentação;Restaurante;Jantar;04/2026;Não;Pessoal
        01/03/2026;8500;Renda;Salário;Conta corrente;Renda;Salário;Salário;;;
        15/03/2026;500,00;Transferência;Conta corrente;Cartão Nubank;;;Pagamento fatura;;;
    """.trimIndent()

    @Test fun leArquivoCompletoComPontoEVirgula() {
        val r = lerCsv(exemplo)
        assertEquals(';', r.separador)
        assertEquals(emptyList<ErroCsv>(), r.erros)
        assertEquals(4, r.linhas.size)
        val aluguel = r.linhas[0]
        assertEquals(2, aluguel.linha)
        assertEquals(LocalDate.of(2026, 3, 5), aluguel.data)
        assertEquals(123_456L, aluguel.valorCentavos)
        assertEquals(Natureza.DESPESA, aluguel.natureza)
        assertEquals("Aluguel", aluguel.subcategoria)
        assertTrue(aluguel.recorrente)
        assertEquals(Escopo.FAMILIA, aluguel.escopo)
        // Competência informada vale mesmo sendo de outro mês que a data.
        assertEquals(Competencia.de(4, 2026), r.linhas[1].competencia)
        // Opcionais vazios: competência do mês da data, não recorrente, pessoal.
        val salario = r.linhas[2]
        assertEquals(Competencia.de(3, 2026), salario.competencia)
        assertFalse(salario.recorrente)
        assertEquals(Escopo.PESSOAL, salario.escopo)
        // Transferência sem categoria é aceita.
        assertNull(r.linhas[3].categoria)
    }

    @Test fun soColunasMinimasComVirgulaEAspas() {
        val csv = "Data,Valor,Natureza,Conta Débito,Conta Crédito,Categoria\r\n" +
            "\"31/01/2026\",\"1.000,50\",despesa,Conta corrente,\"Despesas, gerais\",Lazer\r\n"
        val r = lerCsv(csv)
        assertEquals(',', r.separador)
        assertEquals(emptyList<ErroCsv>(), r.erros)
        val l = r.linhas.single()
        assertEquals(100_050L, l.valorCentavos)
        assertEquals("Despesas, gerais", l.contaCredito)
        assertEquals("", l.descricao)
        assertEquals(Competencia.de(1, 2026), l.competencia)
    }

    @Test fun cabecalhoSemColunaObrigatoria() {
        val r = lerCsv("data;valor;conta_debito;conta_credito\n01/01/2026;10;A;B")
        assertTrue(r.linhas.isEmpty())
        assertEquals("Faltam as colunas: natureza, categoria", r.erros.single().mensagem)
    }

    @Test fun linhasInvalidasViramErroComNumeroDaLinha() {
        val csv = """
            data;valor;natureza;conta_debito;conta_credito;categoria
            32/01/2026;10;Despesa;A;B;Lazer

            01/02/2026;abc;Gasto;A;A;
            01/02/2026;-25,00;Despesa;A;B;Lazer
        """.trimIndent()
        val r = lerCsv(csv)
        assertEquals(listOf(2, 4), r.erros.map { it.linha })
        assertTrue(r.erros[0].mensagem.startsWith("data inválida"))
        assertTrue(r.erros[1].mensagem.contains("valor inválido"))
        assertTrue(r.erros[1].mensagem.contains("mesma conta"))
        assertTrue(r.erros[1].mensagem.contains("categoria vazia"))
        // Valor negativo vale pelo módulo: o sentido vem das contas.
        assertEquals(2_500L, r.linhas.single().valorCentavos)
        assertEquals(5, r.linhas.single().linha)
    }

    @Test fun formatosDeData() {
        val d = LocalDate.of(2026, 1, 31)
        listOf("31/01/2026", "31/1/2026", "31/01/26", "2026-01-31", "31-01-2026", "31.01.2026", "31/01/2026 10:00")
            .forEach { assertEquals(it, d, parseDataCsv(it)) }
        assertNull(parseDataCsv("2026/31/01"))
        assertNull(parseDataCsv("30/02/2026"))
    }

    @Test fun naturezaSemAcentoEMaiuscula() {
        assertEquals(Natureza.TRANSFERENCIA, parseNaturezaCsv("TRANSFERENCIA"))
        assertEquals(Natureza.RENDA, parseNaturezaCsv("Receita"))
        assertNull(parseNaturezaCsv("outro"))
    }

    @Test fun textoEmWindows1252() {
        val bytes = "Família;Débito".toByteArray(charset("windows-1252"))
        assertEquals("Família;Débito", decodificarTexto(bytes))
        assertEquals("Família", decodificarTexto("﻿Família".toByteArray()).removePrefix("﻿"))
    }

    @Test fun planoCriaSoOQueNaoExiste() {
        val linhas = lerCsv(exemplo).linhas
        val plano = planejarImportacao(
            linhas,
            contas = listOf(
                ContaResumo(1, "Conta Corrente", TipoConta.ATIVO),
                ContaResumo(2, "Despesas gerais", TipoConta.DESPESA),
            ),
            categorias = listOf(CategoriaResumo("Moradia", null), CategoriaResumo("Aluguel", "Moradia")),
        )
        assertEquals(
            listOf(ContaNova("Cartão Nubank", TipoConta.PASSIVO), ContaNova("Salário", TipoConta.RECEITA)),
            plano.contasNovas,
        )
        assertEquals(listOf("Alimentação", "Renda"), plano.categoriasNovas)
        assertEquals(listOf("Alimentação" to "Restaurante", "Renda" to "Salário"), plano.subcategoriasNovas)
    }

    @Test fun ignoraLancamentosQueJaExistem() {
        val linhas = lerCsv(exemplo).linhas
        val existente = ChaveLancamento.de(LocalDate.of(2026, 3, 10), 8_990, "JANTAR", "cartao nubank", "Despesas Gerais")
        val (novas, duplicadas) = separarDuplicadas(linhas, setOf(existente))
        assertEquals(3, novas.size)
        assertEquals("Jantar", duplicadas.single().descricao)
    }
}
