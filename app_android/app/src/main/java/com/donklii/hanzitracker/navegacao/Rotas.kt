package com.donklii.hanzitracker.navegacao

enum class RotaAba(
    val rota: String,
    val rotulo: String,
) {
    Descobrimento(rota = "descobrimento", rotulo = "Descobrir"),
    Estudos(rota = "estudos", rotulo = "Estudos"),
    Revisao(rota = "revisao", rotulo = "Revisão"),
    Busca(rota = "busca", rotulo = "Busca"),
    Configuracoes(rota = "configuracoes", rotulo = "Ajustes"),
}
