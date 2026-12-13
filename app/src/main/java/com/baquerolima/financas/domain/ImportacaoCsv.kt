package com.baquerolima.financas.domain

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

/*
 * Importação de lançamentos a partir de um arquivo CSV.
 *
 * Colunas obrigatórias: data, valor, natureza, conta_debito, conta_credito e categoria
 * (categoria pode ficar vazia só em Transferência).
 * Opcionais: descricao, subcategoria, competencia, recorrente, escopo.
 * O cabeçalho é comparado sem acento, maiúscula, espaço, hífen ou sublinhado, então
 * "Conta Débito", "conta_debito" e "CONTA-DEBITO" valem igual. A ordem das colunas é livre.
 */

/** Colunas que o arquivo pode ter. [apelidos] já vêm normalizados por [chaveColuna]. */
enum class ColunaCsv(val nome: String, val obrigatoria: Boolean, vararg val apelidos: String) {
    DATA("data", true, "data", "dt", "datalancamento"),
    VALOR("valor", true, "valor", "valorr", "quantia"),
    NATUREZA("natureza", true, "natureza", "tipo", "naturezadoevento"),
    CONTA_DEBITO("conta_debito", true, "contadebito", "debito", "de", "origem", "contadeorigem"),
    CONTA_CREDITO("conta_credito", true, "contacredito", "credito", "para", "destino", "contadedestino"),
    CATEGORIA("categoria", true, "categoria"),
    SUBCATEGORIA("subcategoria", false, "subcategoria"),
    DESCRICAO("descricao", false, "descricao", "historico", "observacao"),
    COMPETENCIA("competencia", false, "competencia", "mesdecompetencia", "mes"),
    RECORRENTE("recorrente", false, "recorrente", "recorrencia"),
    ESCOPO("escopo", false, "escopo", "pessoalfamilia", "pessoaloufamilia"),
}

/** Uma linha do arquivo já validada, com contas e categorias ainda pelo nome. */
data class LinhaCsv(
    /** Número da linha no arquivo (o cabeçalho é a linha 1). */
    val linha: Int,
    val data: LocalDate,
    val descricao: String,
    val valorCentavos: Long,
    val natureza: Natureza,
    val contaDebito: String,
    val contaCredito: String,
    val categoria: String?,
    val subcategoria: String?,
    val competencia: Competencia,
    val recorrente: Boolean,
    val escopo: Escopo,
)

data class ErroCsv(val linha: Int, val mensagem: String)

/** Resultado da leitura: linhas boas, linhas com problema e o separador detectado. */
data class LeituraCsv(val linhas: List<LinhaCsv>, val erros: List<ErroCsv>, val separador: Char)

/** "Conta Débito" -> "contadebito": só letras e números, sem acento e em minúsculas. */
fun chaveColuna(texto: String): String = normalizarNome(texto).filter { it.isLetterOrDigit() }

/**
 * Escolhe o separador pelo cabeçalho: ponto e vírgula (padrão do Excel em português),
 * vírgula ou tabulação, o que aparecer mais vezes fora de aspas.
 */
fun detectarSeparador(cabecalho: String): Char {
    val contagem = mutableMapOf(';' to 0, ',' to 0, '\t' to 0)
    var emAspas = false
    for (c in cabecalho) {
        if (c == '"') emAspas = !emAspas
        else if (!emAspas && c in contagem) contagem[c] = contagem.getValue(c) + 1
    }
    return contagem.entries.maxWith(compareBy<Map.Entry<Char, Int>> { it.value }.thenBy { if (it.key == ';') 1 else 0 })
        .takeIf { it.value > 0 }?.key ?: ';'
}

/**
 * Divide o texto em registros e campos. Campos entre aspas podem ter separador, quebra de linha
 * e aspas dobradas (""). Devolve cada registro com o número da linha onde ele começa.
 */
fun dividirCsv(texto: String, separador: Char): List<Pair<Int, List<String>>> {
    val registros = mutableListOf<Pair<Int, List<String>>>()
    var campos = mutableListOf<String>()
    val campo = StringBuilder()
    var emAspas = false
    var linha = 1
    var inicio = 1
    var i = 0
    fun fecharRegistro() {
        campos.add(campo.toString())
        campo.clear()
        if (campos.any { it.isNotBlank() }) registros.add(inicio to campos)
        campos = mutableListOf()
    }
    while (i < texto.length) {
        val c = texto[i]
        when {
            emAspas && c == '"' && texto.getOrNull(i + 1) == '"' -> { campo.append('"'); i++ }
            c == '"' -> emAspas = !emAspas
            emAspas -> { if (c == '\n') linha++; campo.append(c) }
            c == separador -> { campos.add(campo.toString()); campo.clear() }
            c == '\r' -> Unit
            c == '\n' -> { fecharRegistro(); linha++; inicio = linha }
            else -> campo.append(c)
        }
        i++
    }
    fecharRegistro()
    return registros
}

private val formatosData = listOf("dd/MM/uuuu", "d/M/uuuu", "dd/MM/uu", "d/M/uu", "uuuu-MM-dd", "dd-MM-uuuu", "dd.MM.uuuu")
    .map { DateTimeFormatter.ofPattern(it).withResolverStyle(ResolverStyle.STRICT) }

/** Aceita 31/01/2026, 1/2/2026, 31/01/26, 2026-01-31, 31-01-2026 e 31.01.2026. */
fun parseDataCsv(texto: String): LocalDate? {
    val t = texto.trim().substringBefore(' ') // ignora hora, se vier "31/01/2026 10:00"
    for (f in formatosData) {
        try {
            return LocalDate.parse(t, f)
        } catch (_: DateTimeParseException) {
        }
    }
    return null
}

/**
 * Valor do CSV em centavos. Além do que o campo de valor da tela aceita, ignora sinal negativo
 * (o sentido do dinheiro vem das contas de débito e crédito, não do sinal).
 */
fun parseValorCsv(texto: String): Long? {
    val t = texto.trim().removePrefix("R$").trim()
    val semSinal = when {
        t.startsWith("-") -> t.removePrefix("-")
        t.endsWith("-") -> t.removeSuffix("-")
        t.startsWith("(") && t.endsWith(")") -> t.removeSurrounding("(", ")")
        else -> t
    }
    return parseValorCentavos(semSinal.trim().removePrefix("R$"))
}

fun parseNaturezaCsv(texto: String): Natureza? = when (chaveColuna(texto)) {
    "renda", "receita", "r" -> Natureza.RENDA
    "despesa", "gasto", "d" -> Natureza.DESPESA
    "investimento", "investimentos", "i" -> Natureza.INVESTIMENTO
    "transferencia", "transf", "t" -> Natureza.TRANSFERENCIA
    else -> null
}

/** Vazio = não. Retorna null para valores que não dá para entender. */
fun parseSimNao(texto: String): Boolean? = when (chaveColuna(texto)) {
    "", "nao", "n", "false", "0", "no" -> false
    "sim", "s", "true", "1", "x", "yes" -> true
    else -> null
}

/** Vazio = Pessoal. */
fun parseEscopoCsv(texto: String): Escopo? = when (chaveColuna(texto)) {
    "", "pessoal", "p" -> Escopo.PESSOAL
    "familia", "f" -> Escopo.FAMILIA
    else -> null
}

/**
 * Converte os bytes do arquivo em texto: UTF-8 quando válido; senão Windows-1252, que é como o
 * Excel em português salva "CSV (separado por vírgulas)" e mantém os acentos.
 */
fun decodificarTexto(bytes: ByteArray): String = try {
    Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(bytes)).toString()
} catch (_: CharacterCodingException) {
    String(bytes, Charset.forName("windows-1252"))
}

/** Lê o conteúdo de um arquivo CSV e valida cada linha. */
fun lerCsv(texto: String): LeituraCsv {
    val limpo = texto.removePrefix("﻿")
    val primeira = limpo.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty()
    val separador = detectarSeparador(primeira)
    val registros = dividirCsv(limpo, separador)
    if (registros.isEmpty()) return LeituraCsv(emptyList(), listOf(ErroCsv(1, "Arquivo vazio")), separador)

    val (linhaCabecalho, cabecalho) = registros.first()
    val indice = mutableMapOf<ColunaCsv, Int>()
    cabecalho.forEachIndexed { i, nome ->
        val chave = chaveColuna(nome)
        ColunaCsv.entries.firstOrNull { chave in it.apelidos }?.let { indice.putIfAbsent(it, i) }
    }
    val faltando = ColunaCsv.entries.filter { it.obrigatoria && it !in indice }
    if (faltando.isNotEmpty()) {
        val nomes = faltando.joinToString(", ") { it.nome }
        return LeituraCsv(emptyList(), listOf(ErroCsv(linhaCabecalho, "Faltam as colunas: $nomes")), separador)
    }

    val linhas = mutableListOf<LinhaCsv>()
    val erros = mutableListOf<ErroCsv>()
    for ((numero, campos) in registros.drop(1)) {
        fun campo(c: ColunaCsv) = indice[c]?.let { campos.getOrNull(it) }?.trim().orEmpty()
        val problemas = mutableListOf<String>()

        val data = parseDataCsv(campo(ColunaCsv.DATA))
        if (data == null) problemas += "data inválida \"${campo(ColunaCsv.DATA)}\" (use DD/MM/AAAA)"
        val valor = parseValorCsv(campo(ColunaCsv.VALOR))
        if (valor == null) problemas += "valor inválido \"${campo(ColunaCsv.VALOR)}\""
        val natureza = parseNaturezaCsv(campo(ColunaCsv.NATUREZA))
        if (natureza == null) problemas += "natureza \"${campo(ColunaCsv.NATUREZA)}\" não é Renda, Despesa, Investimento ou Transferência"
        val debito = campo(ColunaCsv.CONTA_DEBITO)
        val credito = campo(ColunaCsv.CONTA_CREDITO)
        if (debito.isEmpty()) problemas += "conta de débito vazia"
        if (credito.isEmpty()) problemas += "conta de crédito vazia"
        if (debito.isNotEmpty() && normalizarNome(debito) == normalizarNome(credito)) {
            problemas += "débito e crédito são a mesma conta"
        }
        val categoria = campo(ColunaCsv.CATEGORIA).ifEmpty { null }
        val subcategoria = campo(ColunaCsv.SUBCATEGORIA).ifEmpty { null }
        if (categoria == null && natureza != null && natureza != Natureza.TRANSFERENCIA) problemas += "categoria vazia"
        if (categoria == null && subcategoria != null) problemas += "subcategoria sem categoria"
        val textoCompetencia = campo(ColunaCsv.COMPETENCIA)
        val competencia = if (textoCompetencia.isEmpty()) data?.let(::competenciaDe) else parseCompetencia(textoCompetencia)
        if (textoCompetencia.isNotEmpty() && competencia == null) problemas += "competência inválida \"$textoCompetencia\" (use MM/AAAA)"
        val recorrente = parseSimNao(campo(ColunaCsv.RECORRENTE))
        if (recorrente == null) problemas += "recorrente deve ser Sim ou Não"
        val escopo = parseEscopoCsv(campo(ColunaCsv.ESCOPO))
        if (escopo == null) problemas += "escopo deve ser Pessoal ou Família"

        if (problemas.isNotEmpty()) {
            erros += ErroCsv(numero, problemas.joinToString("; "))
            continue
        }
        linhas += LinhaCsv(
            linha = numero,
            data = data!!,
            descricao = campo(ColunaCsv.DESCRICAO),
            valorCentavos = valor!!,
            natureza = natureza!!,
            contaDebito = debito,
            contaCredito = credito,
            categoria = categoria,
            subcategoria = subcategoria,
            competencia = competencia!!,
            recorrente = recorrente!!,
            escopo = escopo!!,
        )
    }
    return LeituraCsv(linhas, erros, separador)
}

/** Categoria já cadastrada, pelo nome, com o nome do pai quando é subcategoria. */
data class CategoriaResumo(val nome: String, val pai: String?)

/** Conta que a importação vai criar, com o tipo deduzido. */
data class ContaNova(val nome: String, val tipo: TipoConta)

/** O que falta cadastrar para importar as linhas. */
data class PlanoImportacao(
    val contasNovas: List<ContaNova>,
    val categoriasNovas: List<String>,
    /** (categoria, subcategoria). */
    val subcategoriasNovas: List<Pair<String, String>>,
)

/**
 * Tipo de uma conta que não existe, pelo lado em que aparece e a natureza do lançamento
 * (o mesmo que a tela sugere). Nome com "cartão" vira Passivo, porque cartão de crédito é Passivo.
 */
fun tipoDeduzido(nome: String, natureza: Natureza, debito: Boolean): TipoConta {
    if ("cartao" in normalizarNome(nome)) return TipoConta.PASSIVO
    val (tiposDebito, tiposCredito) = tiposSugeridos(natureza)
    return (if (debito) tiposDebito else tiposCredito).first()
}

/** Lista as contas, categorias e subcategorias que ainda não existem, na ordem em que aparecem. */
fun planejarImportacao(
    linhas: List<LinhaCsv>,
    contas: List<ContaResumo>,
    categorias: List<CategoriaResumo>,
): PlanoImportacao {
    val contasConhecidas = contas.map { normalizarNome(it.nome) }.toMutableSet()
    val raizes = categorias.filter { it.pai == null }.map { normalizarNome(it.nome) }.toMutableSet()
    val subs = categorias.filter { it.pai != null }
        .map { normalizarNome(it.pai!!) to normalizarNome(it.nome) }.toMutableSet()
    val contasNovas = mutableListOf<ContaNova>()
    val categoriasNovas = mutableListOf<String>()
    val subcategoriasNovas = mutableListOf<Pair<String, String>>()
    for (l in linhas) {
        for ((nome, debito) in listOf(l.contaDebito to true, l.contaCredito to false)) {
            if (contasConhecidas.add(normalizarNome(nome))) contasNovas += ContaNova(nome, tipoDeduzido(nome, l.natureza, debito))
        }
        val cat = l.categoria ?: continue
        if (raizes.add(normalizarNome(cat))) categoriasNovas += cat
        val sub = l.subcategoria ?: continue
        if (subs.add(normalizarNome(cat) to normalizarNome(sub))) subcategoriasNovas += cat to sub
    }
    return PlanoImportacao(contasNovas, categoriasNovas, subcategoriasNovas)
}

/** O que identifica um lançamento repetido: mesma data, valor, descrição e contas. */
data class ChaveLancamento(
    val data: LocalDate,
    val valorCentavos: Long,
    val descricao: String,
    val contaDebito: String,
    val contaCredito: String,
) {
    companion object {
        fun de(data: LocalDate, valorCentavos: Long, descricao: String, contaDebito: String, contaCredito: String) =
            ChaveLancamento(data, valorCentavos, normalizarNome(descricao), normalizarNome(contaDebito), normalizarNome(contaCredito))

        fun de(l: LinhaCsv) = de(l.data, l.valorCentavos, l.descricao, l.contaDebito, l.contaCredito)
    }
}

/**
 * Separa as linhas que já existem no app (para não duplicar se o mesmo arquivo for importado
 * duas vezes). Repetições dentro do próprio arquivo são mantidas: podem ser gastos iguais de verdade.
 */
fun separarDuplicadas(linhas: List<LinhaCsv>, existentes: Set<ChaveLancamento>): Pair<List<LinhaCsv>, List<LinhaCsv>> =
    linhas.partition { ChaveLancamento.de(it) !in existentes }
