package com.baquerolima.financas.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.baquerolima.financas.data.CategoriaEntity
import com.baquerolima.financas.data.ContaEntity
import com.baquerolima.financas.data.Repositorio
import com.baquerolima.financas.data.SubcontaEntity
import com.baquerolima.financas.domain.Campo
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.domain.DadosFormulario
import com.baquerolima.financas.domain.Escopo
import com.baquerolima.financas.domain.Natureza
import com.baquerolima.financas.domain.ResultadoValidacao
import com.baquerolima.financas.domain.TipoConta
import com.baquerolima.financas.domain.OPCOES_PARCELAS
import com.baquerolima.financas.domain.InicioCompetencia
import com.baquerolima.financas.domain.ehCartaoDeCredito
import com.baquerolima.financas.domain.parcelar
import com.baquerolima.financas.domain.separarCategoria
import com.baquerolima.financas.domain.tiposSugeridos
import com.baquerolima.financas.domain.validar
import com.baquerolima.financas.domain.valorParaEdicao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class FormularioEstado(
    /** Id do lançamento sendo editado; null quando é um lançamento novo. */
    val editandoId: Long? = null,
    /** Enquanto os dados do lançamento editado ainda estão sendo lidos do banco. */
    val carregando: Boolean = false,
    val valor: String = "",
    val data: LocalDate = LocalDate.now(),
    val descricao: String = "",
    val natureza: Natureza = Natureza.DESPESA,
    val contaDebitoId: Long? = null,
    val contaCreditoId: Long? = null,
    /** Subconta de cada lado (ex.: "CDB" em Investimentos); null = nenhuma. */
    val subcontaDebitoId: Long? = null,
    val subcontaCreditoId: Long? = null,
    val categoriaId: Long? = null,
    val subcategoriaId: Long? = null,
    val competencia: String = InicioCompetencia.PADRAO.competenciaDe(LocalDate.now()).toString(),
    /** Depois que o usuário mexe na competência, mudar a data não a altera mais. */
    val competenciaEditada: Boolean = false,
    val recorrente: Boolean = false,
    val escopo: Escopo = Escopo.PESSOAL,
    /** Compra parcelada no cartão: só vale quando a conta de débito é um cartão de crédito. */
    val parcelado: Boolean = false,
    val parcelas: Int = OPCOES_PARCELAS.first(),
    val erros: Map<Campo, String> = emptyMap(),
    val salvando: Boolean = false,
    val salvo: Boolean = false,
)

enum class LadoConta { DEBITO, CREDITO }

class LancamentoViewModel(
    private val repositorio: Repositorio,
    private val inicioCompetencia: StateFlow<InicioCompetencia>,
) : ViewModel() {
    /** Competência de uma data pelo dia de início configurado. */
    private fun competenciaDe(data: LocalDate) = inicioCompetencia.value.competenciaDe(data)

    /** Formulário vazio: data de hoje e a competência em que estamos hoje. */
    private fun formularioNovo(): FormularioEstado {
        val hoje = LocalDate.now()
        return FormularioEstado(data = hoje, competencia = competenciaDe(hoje).toString())
    }

    private val _form = MutableStateFlow(formularioNovo())
    val form: StateFlow<FormularioEstado> = _form.asStateFlow()

    val contas: StateFlow<List<ContaEntity>> =
        repositorio.contas.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val categorias: StateFlow<List<CategoriaEntity>> =
        repositorio.categorias.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val subcontas: StateFlow<List<SubcontaEntity>> =
        repositorio.subcontas.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            repositorio.garantirContasIniciais()
            // Assim que as contas chegam, pré-seleciona as sugeridas para a natureza padrão.
            val lista = contas.first { it.isNotEmpty() }
            // Na edição as contas gravadas são mantidas como estão.
            _form.update { if (it.editandoId != null) it else sugerirContas(it, lista) }
        }
    }

    private fun alterar(campo: Campo? = null, f: (FormularioEstado) -> FormularioEstado) =
        _form.update { atual -> f(atual).let { if (campo != null) it.copy(erros = it.erros - campo) else it } }

    fun valor(v: String) = alterar(Campo.VALOR) { it.copy(valor = v) }
    fun descricao(v: String) = alterar { it.copy(descricao = v) }
    fun recorrente(v: Boolean) = alterar { it.copy(recorrente = v) }
    fun escopo(v: Escopo) = alterar { it.copy(escopo = v) }
    fun parcelado(v: Boolean) = alterar { it.copy(parcelado = v) }
    fun parcelas(v: Int) = alterar { it.copy(parcelas = v) }

    /** Mostra "Compra parcelada" quando a conta de débito é um cartão de crédito (no cadastro e na edição). */
    fun podeParcelar(f: FormularioEstado, lista: List<ContaEntity>): Boolean =
        ehCartaoDeCredito(lista.firstOrNull { it.id == f.contaDebitoId }?.nome)

    fun data(v: LocalDate) = alterar {
        if (it.competenciaEditada) it.copy(data = v)
        else it.copy(data = v, competencia = competenciaDe(v).toString(), erros = it.erros - Campo.COMPETENCIA)
    }

    fun competencia(v: String) = alterar(Campo.COMPETENCIA) { it.copy(competencia = v, competenciaEditada = true) }

    fun natureza(v: Natureza) = alterar(Campo.NATUREZA) {
        sugerirContas(it.copy(natureza = v), contas.value).copy(erros = it.erros - Campo.CATEGORIA)
    }

    /** Troca a conta de um lado; a subconta daquele lado só se mantém se a conta for a mesma. */
    fun conta(lado: LadoConta, id: Long) = when (lado) {
        LadoConta.DEBITO -> alterar(Campo.CONTA_DEBITO) {
            if (it.contaDebitoId == id) it else it.copy(contaDebitoId = id, subcontaDebitoId = null)
        }
        LadoConta.CREDITO -> alterar(Campo.CONTA_CREDITO) {
            if (it.contaCreditoId == id) it else it.copy(contaCreditoId = id, subcontaCreditoId = null)
        }
    }

    // Trocar a subconta pode resolver o erro "mesma conta" (ex.: do CDB para o Tesouro).
    fun subconta(lado: LadoConta, id: Long?) = when (lado) {
        LadoConta.DEBITO -> alterar(Campo.CONTA_CREDITO) { it.copy(subcontaDebitoId = id) }
        LadoConta.CREDITO -> alterar(Campo.CONTA_CREDITO) { it.copy(subcontaCreditoId = id) }
    }

    /** Cria uma subconta na conta escolhida naquele lado e já a seleciona. */
    fun criarSubconta(lado: LadoConta, nome: String) {
        val f = _form.value
        val contaId = (if (lado == LadoConta.DEBITO) f.contaDebitoId else f.contaCreditoId) ?: return
        if (nome.isBlank()) return
        viewModelScope.launch { subconta(lado, repositorio.criarSubconta(contaId, nome)) }
    }

    fun categoria(id: Long) = alterar(Campo.CATEGORIA) {
        if (it.categoriaId == id) it else it.copy(categoriaId = id, subcategoriaId = null)
    }

    fun subcategoria(id: Long?) = alterar { it.copy(subcategoriaId = id) }

    fun criarConta(lado: LadoConta, nome: String, tipo: TipoConta) {
        if (nome.isBlank()) return
        viewModelScope.launch { conta(lado, repositorio.criarConta(nome, tipo)) }
    }

    fun criarCategoria(nome: String) {
        if (nome.isBlank()) return
        viewModelScope.launch { categoria(repositorio.criarCategoria(nome, paiId = null)) }
    }

    fun criarSubcategoria(nome: String) {
        val pai = _form.value.categoriaId ?: return
        if (nome.isBlank()) return
        viewModelScope.launch { subcategoria(repositorio.criarCategoria(nome, paiId = pai)) }
    }

    /**
     * Volta o formulário ao estado inicial. O ViewModel vive enquanto a Activity vive, então sem
     * isso o próximo cadastro abriria com o formulário anterior (e com "salvo" ainda marcado,
     * o que fazia a tela fechar sozinha).
     */
    fun limpar() = _form.update { sugerirContas(formularioNovo(), contas.value) }

    /**
     * Preenche o formulário com um lançamento já gravado, para editar. Se já está editando esse
     * mesmo lançamento (por exemplo depois de girar a tela), mantém o que foi alterado.
     */
    fun editar(id: Long) {
        if (_form.value.editandoId == id) return
        _form.value = FormularioEstado(editandoId = id, carregando = true)
        viewModelScope.launch {
            val l = repositorio.buscarLancamento(id)
            if (l == null) {
                _form.value = formularioNovo()
                return@launch
            }
            val (categoria, subcategoria) =
                separarCategoria(l.categoriaId, l.categoriaId?.let { repositorio.buscarCategoria(it) }?.paiId)
            val competencia = Competencia(l.competencia)
            _form.update {
                if (it.editandoId != id) it
                else FormularioEstado(
                    editandoId = id,
                    valor = valorParaEdicao(l.valorCentavos),
                    data = l.data,
                    descricao = l.descricao,
                    natureza = l.natureza,
                    contaDebitoId = l.contaDebitoId,
                    contaCreditoId = l.contaCreditoId,
                    subcontaDebitoId = l.subcontaDebitoId,
                    subcontaCreditoId = l.subcontaCreditoId,
                    categoriaId = categoria,
                    subcategoriaId = subcategoria,
                    competencia = competencia.toString(),
                    // Se a competência gravada não é a que a data daria (pelo dia de início), não deixa a troca de data mexer nela.
                    competenciaEditada = competencia != competenciaDe(l.data),
                    recorrente = l.recorrente,
                    escopo = l.escopo,
                )
            }
        }
    }

    fun salvar() {
        val f = _form.value
        if (f.salvando || f.carregando) return
        val resultado = validar(
            DadosFormulario(
                valor = f.valor,
                data = f.data,
                descricao = f.descricao,
                natureza = f.natureza,
                contaDebitoId = f.contaDebitoId,
                contaCreditoId = f.contaCreditoId,
                categoriaId = f.categoriaId,
                subcategoriaId = f.subcategoriaId,
                competencia = f.competencia,
                recorrente = f.recorrente,
                escopo = f.escopo,
                subcontaDebitoId = f.subcontaDebitoId,
                subcontaCreditoId = f.subcontaCreditoId,
            ),
        )
        when (resultado) {
            is ResultadoValidacao.Erros -> _form.update { it.copy(erros = resultado.erros) }
            is ResultadoValidacao.Ok -> {
                _form.update { it.copy(salvando = true) }
                val parcelas = if (f.parcelado && podeParcelar(f, contas.value)) f.parcelas else 1
                viewModelScope.launch {
                    if (parcelas > 1) repositorio.salvarParcelas(parcelar(resultado.lancamento, parcelas), f.editandoId)
                    else repositorio.salvar(resultado.lancamento, f.editandoId)
                    _form.update { it.copy(salvando = false, salvo = true) }
                }
            }
        }
    }

    /** Exclui o lançamento que está sendo editado; a tela fecha como depois de salvar. */
    fun excluir() {
        val f = _form.value
        val id = f.editandoId ?: return
        if (f.salvando) return
        _form.update { it.copy(salvando = true) }
        viewModelScope.launch {
            repositorio.excluirLancamento(id)
            _form.update { it.copy(salvando = false, salvo = true) }
        }
    }

    /** Troca a conta de cada lado pela primeira sugerida, se a atual não combinar com a natureza. */
    private fun sugerirContas(f: FormularioEstado, lista: List<ContaEntity>): FormularioEstado {
        val (tiposDebito, tiposCredito) = tiposSugeridos(f.natureza)
        fun tipoDe(id: Long?) = lista.firstOrNull { it.id == id }?.tipo
        fun primeira(tipos: Set<TipoConta>, exceto: Long?) =
            tipos.firstNotNullOfOrNull { t -> lista.firstOrNull { it.tipo == t && it.id != exceto } }?.id
        val debito = if (tipoDe(f.contaDebitoId) in tiposDebito) f.contaDebitoId else primeira(tiposDebito, null)
        val credito =
            if (tipoDe(f.contaCreditoId) in tiposCredito && f.contaCreditoId != debito) f.contaCreditoId
            else primeira(tiposCredito, debito)
        val novoDebito = debito ?: f.contaDebitoId
        val novoCredito = credito ?: f.contaCreditoId
        return f.copy(
            contaDebitoId = novoDebito,
            contaCreditoId = novoCredito,
            subcontaDebitoId = f.subcontaDebitoId.takeIf { novoDebito == f.contaDebitoId },
            subcontaCreditoId = f.subcontaCreditoId.takeIf { novoCredito == f.contaCreditoId },
        )
    }
}
