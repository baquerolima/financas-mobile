package com.baquerolima.financas

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.baquerolima.financas.domain.Competencia
import com.baquerolima.financas.ui.AnalisesScreen
import com.baquerolima.financas.ui.BackupScreen
import com.baquerolima.financas.ui.ContasScreen
import com.baquerolima.financas.ui.DiaInicioScreen
import com.baquerolima.financas.ui.ExtratoScreen
import com.baquerolima.financas.ui.InicioScreen
import com.baquerolima.financas.ui.LancamentoScreen
import com.baquerolima.financas.ui.theme.FinancasTheme
import com.baquerolima.financas.ui.theme.PreferenciaTema

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val preferenciaTema = PreferenciaTema(this)
        setContent {
            // Sem escolha salva, segue o tema do sistema; o botão no início grava a escolha.
            var temaEscolhido by remember { mutableStateOf(preferenciaTema.ler()) }
            val escuro = temaEscolhido ?: isSystemInDarkTheme()
            // Ícones da barra de status/navegação acompanham o tema do app, não o do sistema.
            LaunchedEffect(escuro) {
                val estilo = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { escuro }
                enableEdgeToEdge(statusBarStyle = estilo, navigationBarStyle = estilo)
            }
            FinancasTheme(escuro = escuro) {
                // Navegação simples por estado: início, cadastro/edição e extrato de uma conta.
                // Fechar o cadastro volta para onde estava (início ou o extrato aberto).
                // O botão "+" do widget abre o app direto no cadastro de novo lançamento.
                var cadastrando by rememberSaveable {
                    mutableStateOf(intent.getBooleanExtra(EXTRA_NOVO_LANCAMENTO, false))
                }
                var lancamentoEditado by rememberSaveable { mutableStateOf<Long?>(null) }
                var contaExtrato by rememberSaveable { mutableStateOf<Long?>(null) }
                var configurandoContas by rememberSaveable { mutableStateOf(false) }
                var configurandoDiaInicio by rememberSaveable { mutableStateOf(false) }
                var abrindoBackup by rememberSaveable { mutableStateOf(false) }
                // Competência (AAAAMM) em que as análises abrem; null = tela fechada.
                var analisesDe by rememberSaveable { mutableStateOf<Int?>(null) }
                var avisoSalvo by rememberSaveable { mutableStateOf(false) }
                val extrato = contaExtrato
                val analises = analisesDe
                val fecharCadastro = {
                    cadastrando = false
                    lancamentoEditado = null
                }
                if (cadastrando || lancamentoEditado != null) {
                    LancamentoScreen(
                        lancamentoId = lancamentoEditado,
                        onVoltar = fecharCadastro,
                        onSalvo = {
                            // No extrato a própria lista mostra a mudança; o aviso é só para o início.
                            if (contaExtrato == null) avisoSalvo = true
                            fecharCadastro()
                        },
                    )
                } else if (configurandoContas) {
                    ContasScreen(onVoltar = { configurandoContas = false })
                } else if (configurandoDiaInicio) {
                    DiaInicioScreen(onVoltar = { configurandoDiaInicio = false })
                } else if (abrindoBackup) {
                    BackupScreen(onVoltar = { abrindoBackup = false })
                } else if (analises != null) {
                    AnalisesScreen(competenciaInicial = Competencia(analises), onVoltar = { analisesDe = null })
                } else if (extrato != null) {
                    ExtratoScreen(
                        contaId = extrato,
                        onVoltar = { contaExtrato = null },
                        onEditarLancamento = { lancamentoEditado = it },
                    )
                } else {
                    InicioScreen(
                        onNovoLancamento = { cadastrando = true },
                        onAbrirConta = { contaExtrato = it },
                        onEditarLancamento = { lancamentoEditado = it },
                        avisoSalvo = avisoSalvo,
                        onAvisoMostrado = { avisoSalvo = false },
                        temaEscuro = escuro,
                        onConfigurarContas = { configurandoContas = true },
                        onConfigurarDiaInicio = { configurandoDiaInicio = true },
                        onAbrirBackup = { abrindoBackup = true },
                        onAbrirAnalises = { analisesDe = it.aaaamm },
                        onAlternarTema = {
                            temaEscolhido = !escuro
                            preferenciaTema.gravar(!escuro)
                        },
                    )
                }
            }
        }
    }

    companion object {
        /** Extra do Intent: true abre direto a tela de novo lançamento (vindo do widget). */
        const val EXTRA_NOVO_LANCAMENTO = "novo_lancamento"
    }
}
