package com.donklii.hanzitracker.dados.modelos

import kotlinx.serialization.Serializable

@Serializable
data class Info(
    val estado: String = "desconectado",
    val email: String = "",
    val ultimaSincronizacao: String = "",
    val remotoBytes: Long = 0L,
    val remotoModificadoEm: String = "",
    val localBytes: Long = 0L,
    val erro: String = "",
)

@Serializable
data class GrupoNota(
    val titulo: String = "",
    val itens: List<String> = emptyList(),
)

@Serializable
data class Nota(
    val id: String = "",
    val data: String = "",
    val titulo: String = "",
    val grupos: List<GrupoNota> = emptyList(),
)

@Serializable
data class ItemArmazenamento(
    val chave: String = "",
    val rotulo: String = "",
    val descricao: String = "",
    val caminho: String = "",
    val bytes: Long = 0L,
    val limpavel: Boolean = false,
    val perigoso: Boolean = false,
)
