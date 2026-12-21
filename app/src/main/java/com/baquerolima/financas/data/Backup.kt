package com.baquerolima.financas.data

import com.baquerolima.financas.domain.Escopo
import com.baquerolima.financas.domain.InicioCompetencia
import com.baquerolima.financas.domain.Natureza
import com.baquerolima.financas.domain.TipoConta
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Cópia completa dos dados do app: contas, subcontas, categorias, lançamentos, metas e o
 * "Dia de início da competência". Os ids são mantidos, então restaurar devolve tudo exatamente
 * como estava no momento do backup.
 */
data class DadosBackup(
    val geradoEm: LocalDateTime,
    val contas: List<ContaEntity>,
    val subcontas: List<SubcontaEntity>,
    val categorias: List<CategoriaEntity>,
    val lancamentos: List<LancamentoEntity>,
    val orcamentos: List<OrcamentoEntity>,
    val inicioCompetencia: InicioCompetencia? = null,
)

class BackupInvalidoException(mensagem: String, causa: Throwable? = null) : Exception(mensagem, causa)

/**
 * Formato do arquivo de backup (JSON legível). Campos novos no futuro devem ser opcionais na
 * leitura, para que backups antigos continuem restaurando.
 */
object FormatoBackup {
    private const val FORMATO = "financas-backup"
    const val VERSAO = 1

    fun paraJson(d: DadosBackup): String = JSONObject().apply {
        put("formato", FORMATO)
        put("versao", VERSAO)
        put("geradoEm", d.geradoEm.toString())
        put("contas", JSONArray(d.contas.map {
            JSONObject()
                .put("id", it.id).put("nome", it.nome).put("tipo", it.tipo.name)
                .put("ativa", it.ativa).put("oculta", it.oculta)
        }))
        put("subcontas", JSONArray(d.subcontas.map {
            JSONObject().put("id", it.id).put("contaId", it.contaId).put("nome", it.nome)
        }))
        put("categorias", JSONArray(d.categorias.map {
            JSONObject().put("id", it.id).put("nome", it.nome).put("paiId", it.paiId ?: JSONObject.NULL)
        }))
        put("lancamentos", JSONArray(d.lancamentos.map {
            JSONObject()
                .put("id", it.id)
                .put("data", it.data.toString())
                .put("descricao", it.descricao)
                .put("valorCentavos", it.valorCentavos)
                .put("contaDebitoId", it.contaDebitoId)
                .put("contaCreditoId", it.contaCreditoId)
                .put("categoriaId", it.categoriaId ?: JSONObject.NULL)
                .put("natureza", it.natureza.name)
                .put("competencia", it.competencia)
                .put("recorrente", it.recorrente)
                .put("escopo", it.escopo.name)
                .put("subcontaDebitoId", it.subcontaDebitoId ?: JSONObject.NULL)
                .put("subcontaCreditoId", it.subcontaCreditoId ?: JSONObject.NULL)
        }))
        put("orcamentos", JSONArray(d.orcamentos.map {
            JSONObject().put("categoriaId", it.categoriaId).put("competencia", it.competencia).put("valorCentavos", it.valorCentavos)
        }))
        d.inicioCompetencia?.let {
            put("inicioCompetencia", JSONObject().put("dia", it.dia).put("mesAnterior", it.mesAnterior))
        }
    }.toString(1)

    /** Lê e confere o arquivo; lança [BackupInvalidoException] se não for um backup do app ou estiver inconsistente. */
    fun deJson(texto: String): DadosBackup {
        val raiz = try {
            JSONObject(texto)
        } catch (e: Exception) {
            throw BackupInvalidoException("O arquivo não é um backup do app.", e)
        }
        if (raiz.optString("formato") != FORMATO) throw BackupInvalidoException("O arquivo não é um backup do app.")
        val versao = raiz.optInt("versao", 0)
        if (versao > VERSAO) throw BackupInvalidoException("Este backup foi feito por uma versão mais nova do app. Atualize o app antes de restaurar.")

        val dados = try {
            DadosBackup(
                geradoEm = LocalDateTime.parse(raiz.getString("geradoEm")),
                contas = raiz.lista("contas") {
                    ContaEntity(
                        id = getLong("id"), nome = getString("nome"), tipo = TipoConta.valueOf(getString("tipo")),
                        ativa = optBoolean("ativa", true), oculta = optBoolean("oculta", false),
                    )
                },
                subcontas = raiz.lista("subcontas") {
                    SubcontaEntity(id = getLong("id"), contaId = getLong("contaId"), nome = getString("nome"))
                },
                categorias = raiz.lista("categorias") {
                    CategoriaEntity(id = getLong("id"), nome = getString("nome"), paiId = longOuNull("paiId"))
                },
                lancamentos = raiz.lista("lancamentos") {
                    LancamentoEntity(
                        id = getLong("id"),
                        data = LocalDate.parse(getString("data")),
                        descricao = getString("descricao"),
                        valorCentavos = getLong("valorCentavos"),
                        contaDebitoId = getLong("contaDebitoId"),
                        contaCreditoId = getLong("contaCreditoId"),
                        categoriaId = longOuNull("categoriaId"),
                        natureza = Natureza.valueOf(getString("natureza")),
                        competencia = getInt("competencia"),
                        recorrente = getBoolean("recorrente"),
                        escopo = Escopo.valueOf(getString("escopo")),
                        subcontaDebitoId = longOuNull("subcontaDebitoId"),
                        subcontaCreditoId = longOuNull("subcontaCreditoId"),
                    )
                },
                orcamentos = raiz.lista("orcamentos") {
                    OrcamentoEntity(categoriaId = getLong("categoriaId"), competencia = getInt("competencia"), valorCentavos = getLong("valorCentavos"))
                },
                inicioCompetencia = raiz.optJSONObject("inicioCompetencia")?.let {
                    InicioCompetencia(
                        dia = it.getInt("dia").coerceIn(InicioCompetencia.DIAS),
                        mesAnterior = it.optBoolean("mesAnterior", false),
                    )
                },
            )
        } catch (e: BackupInvalidoException) {
            throw e
        } catch (e: Exception) {
            throw BackupInvalidoException("O backup está incompleto ou corrompido.", e)
        }
        conferirReferencias(dados)
        return dados
    }

    /** Garante que todo lançamento, subconta, subcategoria e meta aponta para algo que existe no próprio backup. */
    private fun conferirReferencias(d: DadosBackup) {
        val contas = d.contas.map { it.id }.toSet()
        val categorias = d.categorias.map { it.id }.toSet()
        val subcontas = d.subcontas.map { it.id }.toSet()
        val ok = d.subcontas.all { it.contaId in contas } &&
            d.categorias.all { it.paiId == null || it.paiId in categorias } &&
            d.orcamentos.all { it.categoriaId in categorias } &&
            d.lancamentos.all {
                it.contaDebitoId in contas && it.contaCreditoId in contas &&
                    (it.categoriaId == null || it.categoriaId in categorias) &&
                    (it.subcontaDebitoId == null || it.subcontaDebitoId in subcontas) &&
                    (it.subcontaCreditoId == null || it.subcontaCreditoId in subcontas)
            }
        if (!ok) throw BackupInvalidoException("O backup está incompleto ou corrompido.")
    }

    /** Categorias em ordem de gravação: cada pai antes das suas subcategorias. */
    fun categoriasPaisPrimeiro(categorias: List<CategoriaEntity>): List<CategoriaEntity> {
        val ordenadas = mutableListOf<CategoriaEntity>()
        val gravadas = mutableSetOf<Long>()
        var pendentes = categorias
        while (pendentes.isNotEmpty()) {
            val (prontas, resto) = pendentes.partition { it.paiId == null || it.paiId in gravadas }
            if (prontas.isEmpty()) throw BackupInvalidoException("O backup tem categorias em ciclo.")
            ordenadas += prontas
            gravadas += prontas.map { it.id }
            pendentes = resto
        }
        return ordenadas
    }

    /** Nome sugerido para o arquivo, ex.: financas-backup-2026-12-20.json. */
    fun nomeArquivo(data: LocalDate): String = "$PREFIXO_ARQUIVO$data.json"

    const val PREFIXO_ARQUIVO = "financas-backup-"

    private fun <T> JSONObject.lista(chave: String, ler: JSONObject.() -> T): List<T> {
        val array = optJSONArray(chave) ?: return emptyList()
        return (0 until array.length()).map { array.getJSONObject(it).ler() }
    }

    private fun JSONObject.longOuNull(chave: String): Long? = if (isNull(chave)) null else getLong(chave)
}
