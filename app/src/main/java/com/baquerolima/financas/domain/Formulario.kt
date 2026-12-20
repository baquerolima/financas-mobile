package com.baquerolima.financas.domain

import java.time.LocalDate

/**
 * Converte o valor digitado em centavos. Aceita "1234,56", "1.234,56", "1234.56", "R$ 12" e "12,5".
 * Retorna null se não for um número válido maior que zero.
 */
fun parseValorCentavos(texto: String): Long? {
    var t = texto.trim().removePrefix("R$").trim().replace(" ", "").replace(" ", "")
    if (t.isEmpty()) return null
    val virgula = t.lastIndexOf(',')
    val ponto = t.lastIndexOf('.')
    t = when {
        // Vírgula é o separador decimal (padrão brasileiro); pontos são milhar.
        virgula >= 0 -> t.replace(".", "").replace(',', '.')
        // Só pontos: um único ponto com 1 ou 2 casas depois é decimal; senão é milhar.
        ponto >= 0 && t.count { it == '.' } == 1 && t.length - ponto - 1 in 1..2 -> t
        else -> t.replace(".", "")
    }
    if (!Regex("""\d+(\.\d{1,2})?""").matches(t)) return null
    val partes = t.split('.')
    val reais = partes[0].toLongOrNull() ?: return null
    val centavos = partes.getOrNull(1)?.padEnd(2, '0')?.toLong() ?: 0L
    val total = reais * 100 + centavos
    return total.takeIf { it > 0 }
}

/** Valor em centavos no formato que o campo de valor aceita de volta, sem milhar: "1234,56". */
fun valorParaEdicao(centavos: Long): String =
    "${centavos / 100},${(centavos % 100).toString().padStart(2, '0')}"

/**
 * O lançamento guarda só a categoria mais específica (a subcategoria, se houver). Para editar,
 * separa de volta em (categoria, subcategoria) a partir do pai da categoria gravada.
 */
fun separarCategoria(categoriaId: Long?, paiId: Long?): Pair<Long?, Long?> = when {
    categoriaId == null -> null to null
    paiId == null -> categoriaId to null
    else -> paiId to categoriaId
}

/** Converte "MM/AAAA" (ou "M/AAAA") em Competencia, ou null se inválido. */
fun parseCompetencia(texto: String): Competencia? {
    val m = Regex("""\s*(\d{1,2})\s*/\s*(\d{4})\s*""").matchEntire(texto) ?: return null
    val mes = m.groupValues[1].toInt()
    val ano = m.groupValues[2].toInt()
    if (mes !in 1..12 || ano < 1900) return null
    return Competencia.de(mes, ano)
}

/** Competência sugerida a partir de uma data (o usuário pode alterar). */
fun competenciaDe(data: LocalDate): Competencia = Competencia.de(data.monthValue, data.year)

/** O que o usuário preencheu na tela de cadastro, ainda como texto e escolhas. */
data class DadosFormulario(
    val valor: String,
    val data: LocalDate,
    val descricao: String,
    val natureza: Natureza?,
    val contaDebitoId: Long?,
    val contaCreditoId: Long?,
    val categoriaId: Long?,
    val subcategoriaId: Long?,
    val competencia: String,
    val recorrente: Boolean,
    val escopo: Escopo,
    val subcontaDebitoId: Long? = null,
    val subcontaCreditoId: Long? = null,
)

/** Lançamento validado, pronto para gravar. */
data class NovoLancamento(
    val data: LocalDate,
    val descricao: String,
    val valorCentavos: Long,
    val contaDebitoId: Long,
    val contaCreditoId: Long,
    /** A subcategoria, se escolhida; senão a categoria. */
    val categoriaId: Long?,
    val natureza: Natureza,
    val competencia: Competencia,
    val recorrente: Boolean,
    val escopo: Escopo,
    val subcontaDebitoId: Long? = null,
    val subcontaCreditoId: Long? = null,
)

enum class Campo { VALOR, NATUREZA, CONTA_DEBITO, CONTA_CREDITO, CATEGORIA, COMPETENCIA }

sealed interface ResultadoValidacao {
    data class Ok(val lancamento: NovoLancamento) : ResultadoValidacao
    data class Erros(val erros: Map<Campo, String>) : ResultadoValidacao
}

/** Valida o formulário. Categoria é obrigatória, exceto em transferências entre contas próprias. */
fun validar(d: DadosFormulario): ResultadoValidacao {
    val erros = mutableMapOf<Campo, String>()
    val valor = parseValorCentavos(d.valor)
    if (valor == null) erros[Campo.VALOR] = "Informe um valor maior que zero"
    if (d.natureza == null) erros[Campo.NATUREZA] = "Escolha a natureza"
    if (d.contaDebitoId == null) erros[Campo.CONTA_DEBITO] = "Escolha a conta de débito"
    if (d.contaCreditoId == null) erros[Campo.CONTA_CREDITO] = "Escolha a conta de crédito"
    if (d.contaDebitoId != null && d.contaDebitoId == d.contaCreditoId) {
        // Mesma conta só vale entre duas subcontas diferentes (ex.: do CDB para o Tesouro, dentro de Investimentos).
        val entreSubcontas = d.subcontaDebitoId != null && d.subcontaCreditoId != null &&
            d.subcontaDebitoId != d.subcontaCreditoId
        if (!entreSubcontas) {
            erros[Campo.CONTA_CREDITO] = "Débito e crédito precisam ser contas (ou subcontas) diferentes"
        }
    }
    if (d.categoriaId == null && d.natureza != Natureza.TRANSFERENCIA) {
        erros[Campo.CATEGORIA] = "Escolha a categoria"
    }
    val competencia = parseCompetencia(d.competencia)
    if (competencia == null) erros[Campo.COMPETENCIA] = "Use o formato MM/AAAA"

    if (erros.isNotEmpty()) return ResultadoValidacao.Erros(erros)
    return ResultadoValidacao.Ok(
        NovoLancamento(
            data = d.data,
            descricao = d.descricao.trim(),
            valorCentavos = valor!!,
            contaDebitoId = d.contaDebitoId!!,
            contaCreditoId = d.contaCreditoId!!,
            categoriaId = d.subcategoriaId ?: d.categoriaId,
            natureza = d.natureza!!,
            competencia = competencia!!,
            recorrente = d.recorrente,
            escopo = d.escopo,
            subcontaDebitoId = d.subcontaDebitoId,
            subcontaCreditoId = d.subcontaCreditoId,
        ),
    )
}

/**
 * Contas sugeridas para cada natureza, pelo tipo contábil: (tipos de débito, tipos de crédito).
 * O valor sai da conta de débito e entra na de crédito. Ex.: numa despesa, debita-se o Ativo
 * (conta corrente) ou o Passivo (cartão) e credita-se uma conta de Despesa.
 */
fun tiposSugeridos(natureza: Natureza): Pair<Set<TipoConta>, Set<TipoConta>> = when (natureza) {
    Natureza.DESPESA -> setOf(TipoConta.ATIVO, TipoConta.PASSIVO, TipoConta.EXTERNA) to setOf(TipoConta.DESPESA)
    Natureza.RENDA -> setOf(TipoConta.RECEITA) to setOf(TipoConta.ATIVO)
    Natureza.INVESTIMENTO -> setOf(TipoConta.ATIVO) to setOf(TipoConta.ATIVO)
    Natureza.TRANSFERENCIA -> setOf(TipoConta.ATIVO, TipoConta.PASSIVO, TipoConta.EXTERNA) to
        setOf(TipoConta.ATIVO, TipoConta.PASSIVO, TipoConta.EXTERNA)
}
