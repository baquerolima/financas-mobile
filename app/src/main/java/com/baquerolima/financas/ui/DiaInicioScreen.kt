package com.baquerolima.financas.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.baquerolima.financas.FinancasApp
import com.baquerolima.financas.domain.InicioCompetencia
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val FORMATO_DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/**
 * Configuração "Dia de início da competência": o dia (1 a 31) e se ele cai no mês anterior
 * ou no mês atual da competência. Mostra como fica a competência de hoje antes de salvar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiaInicioScreen(onVoltar: () -> Unit) {
    val preferencia = (LocalContext.current.applicationContext as FinancasApp).inicioCompetencia
    val atual = preferencia.valor.value
    BackHandler(onBack = onVoltar)

    var diaTexto by rememberSaveable { mutableStateOf(atual.dia.toString()) }
    var mesAnterior by rememberSaveable { mutableStateOf(atual.mesAnterior) }
    val dia = diaTexto.toIntOrNull()?.takeIf { it in InicioCompetencia.DIAS }
    val escolha = dia?.let { InicioCompetencia(it, mesAnterior) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dia de início") },
                navigationIcon = { TextButton(onClick = onVoltar) { Text("‹ Voltar") } },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            Text(
                "Dia de início da competência: define em que dia cada competência começa. " +
                    "O app abre na competência em que estamos e a usa como padrão nos lançamentos.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = diaTexto,
                onValueChange = { novo -> diaTexto = novo.filter { it.isDigit() }.take(2) },
                label = { Text("Dia") },
                singleLine = true,
                isError = dia == null,
                supportingText = {
                    Text(if (dia == null) "Informe um dia de 1 a 31" else "Em meses mais curtos, vale o último dia do mês")
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text("Esse dia é do", style = MaterialTheme.typography.titleSmall)
            Column(Modifier.selectableGroup()) {
                OpcaoMes("Mês anterior", selecionada = mesAnterior) { mesAnterior = true }
                OpcaoMes("Mês atual", selecionada = !mesAnterior) { mesAnterior = false }
            }
            Spacer(Modifier.height(16.dp))
            if (escolha != null) Exemplo(escolha)
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = {
                    if (escolha != null) {
                        preferencia.gravar(escolha)
                        onVoltar()
                    }
                },
                enabled = escolha != null,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Salvar") }
        }
    }
}

@Composable
private fun OpcaoMes(texto: String, selecionada: Boolean, onSelecionar: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selecionada, onClick = onSelecionar, role = Role.RadioButton)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selecionada, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(texto)
    }
}

/** Mostra a competência de hoje e o período dela com a configuração escolhida. */
@Composable
private fun Exemplo(escolha: InicioCompetencia) {
    val hoje = LocalDate.now()
    val competencia = escolha.competenciaDe(hoje)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Hoje estamos na competência", style = MaterialTheme.typography.bodySmall)
            Text(competencia.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "De ${escolha.inicioDe(competencia).format(FORMATO_DATA)} a ${escolha.fimDe(competencia).format(FORMATO_DATA)}",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
