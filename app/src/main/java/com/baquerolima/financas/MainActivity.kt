package com.baquerolima.financas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.baquerolima.financas.ui.InicioScreen
import com.baquerolima.financas.ui.LancamentoScreen
import com.baquerolima.financas.ui.theme.FinancasTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FinancasTheme {
                // Navegação simples por estado: só duas telas por enquanto.
                var cadastrando by rememberSaveable { mutableStateOf(false) }
                var salvos by rememberSaveable { mutableIntStateOf(0) }
                if (cadastrando) {
                    BackHandler { cadastrando = false }
                    LancamentoScreen(
                        onVoltar = { cadastrando = false },
                        onSalvo = { salvos++; cadastrando = false },
                    )
                } else {
                    InicioScreen(onNovoLancamento = { cadastrando = true }, avisoSalvo = salvos)
                }
            }
        }
    }
}
