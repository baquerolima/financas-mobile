package com.baquerolima.financas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.baquerolima.financas.ui.ExtratoScreen
import com.baquerolima.financas.ui.InicioScreen
import com.baquerolima.financas.ui.LancamentoScreen
import com.baquerolima.financas.ui.theme.FinancasTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FinancasTheme {
                // Navegação simples por estado: início, cadastro/edição e extrato de uma conta.
                // Fechar o cadastro volta para onde estava (início ou o extrato aberto).
                var cadastrando by rememberSaveable { mutableStateOf(false) }
                var lancamentoEditado by rememberSaveable { mutableStateOf<Long?>(null) }
                var contaExtrato by rememberSaveable { mutableStateOf<Long?>(null) }
                var avisoSalvo by rememberSaveable { mutableStateOf(false) }
                val extrato = contaExtrato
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
                    )
                }
            }
        }
    }
}
