package com.baquerolima.financas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
                // Navegação simples por estado: início, cadastro e extrato de uma conta.
                var cadastrando by rememberSaveable { mutableStateOf(false) }
                var contaExtrato by rememberSaveable { mutableStateOf<Long?>(null) }
                var salvos by rememberSaveable { mutableIntStateOf(0) }
                val extrato = contaExtrato
                if (cadastrando) {
                    LancamentoScreen(
                        onVoltar = { cadastrando = false },
                        onSalvo = { salvos++; cadastrando = false },
                    )
                } else if (extrato != null) {
                    ExtratoScreen(contaId = extrato, onVoltar = { contaExtrato = null })
                } else {
                    InicioScreen(
                        onNovoLancamento = { cadastrando = true },
                        onAbrirConta = { contaExtrato = it },
                        avisoSalvo = salvos,
                    )
                }
            }
        }
    }
}
