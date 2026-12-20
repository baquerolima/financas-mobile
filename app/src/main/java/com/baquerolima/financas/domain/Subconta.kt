package com.baquerolima.financas.domain

/**
 * O campo "Subconta" aparece no lançamento quando a conta escolhida já tem subcontas, ou quando é
 * a conta "Investimentos" (para dar para criar a primeira subconta direto no cadastro).
 */
fun mostrarSubcontas(nomeConta: String?, quantidadeSubcontas: Int): Boolean =
    quantidadeSubcontas > 0 || (nomeConta != null && normalizarNome(nomeConta) == "investimentos")
