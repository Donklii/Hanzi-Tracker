package com.donklii.hanzitracker.dados.modelos

import kotlinx.serialization.Serializable

@Serializable
data class Mapa(
    val largura: Int = 0,
    val altura: Int = 0,
)

@Serializable
data class Nivel(
    val id: String = "",
    val titulo: String = "",
    val pos: List<Int> = emptyList(),
    val palavras: List<String> = emptyList(),
    val revisoes: List<String> = emptyList(),
)

@Serializable
data class Ramo(
    val id: String = "",
    val nome: String = "",
    val icone: String = "",
    val dificuldade: String = "",
    val pai: String = "",
    val tema: String = "",
    val rotuloMapa: List<Int> = emptyList(),
    val niveis: List<Nivel> = emptyList(),
)

@Serializable
data class Arvore(
    val mapa: Mapa = Mapa(),
    val ramos: List<Ramo> = emptyList(),
)
