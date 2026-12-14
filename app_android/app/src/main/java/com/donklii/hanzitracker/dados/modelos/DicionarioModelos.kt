package com.donklii.hanzitracker.dados.modelos

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class EntradaDicionario(
    @SerialName("Tradicional") val tradicional: String = "",
    @SerialName("Simplificado") val simplificado: String = "",
    @SerialName("Pinyin") val pinyin: String = "",
    @SerialName("Significados") val significados: List<String> = emptyList(),
    @SerialName("Tipo") val tipo: String = "",
)

@Serializable
data class Etimologia(
    @SerialName("type") val tipo: String = "",
    @SerialName("phonetic") val fonetica: String = "",
    @SerialName("semantic") val semantica: String = "",
    @SerialName("hint") val dica: String = "",
)

@Serializable
data class DecomposicaoHanzi(
    @SerialName("character") val caractere: String = "",
    @SerialName("definition") val definicao: String = "",
    @SerialName("pinyin") val pinyin: List<String> = emptyList(),
    @SerialName("decomposition") val decomposicao: String = "",
    @SerialName("etymology") val etimologia: Etimologia = Etimologia(),
    @SerialName("radical") val radical: String = "",
    @SerialName("abreviacoes") val abreviacoes: List<String> = emptyList(),
    @SerialName("matches") val correspondencias: List<List<Int>> = emptyList(),
)

@Serializable
data class ComponenteHanzi(
    val caractere: String = "",
    val tracos: List<Int> = emptyList(),
)
