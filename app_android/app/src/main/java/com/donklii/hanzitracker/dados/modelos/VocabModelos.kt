package com.donklii.hanzitracker.dados.modelos

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Vocab(
    @SerialName("Id") val id: Int = 0,
    @SerialName("Hanzi") val hanzi: String = "",
    @SerialName("Pinyin") val pinyin: String = "",
    @SerialName("Significado") val significado: String = "",
    @SerialName("Status") val status: String = "",
    @SerialName("DataAdd") val dataAdd: String = "",
    @SerialName("tipoHanzi") val tipoHanzi: String = "",
    @SerialName("acertosSequenciaSignificado") val acertosSequenciaSignificado: Int = 0,
    @SerialName("acertosSequenciaFonetica") val acertosSequenciaFonetica: Int = 0,
    @SerialName("acertosSequenciaDesenho") val acertosSequenciaDesenho: Int = 0,
    @SerialName("acertosSequenciaContexto") val acertosSequenciaContexto: Int = 0,
    @SerialName("acertosSequenciaPronuncia") val acertosSequenciaPronuncia: Int = 0,
    @SerialName("vezesVistaOcr") val vezesVistaOcr: Int = 0,
    @SerialName("posicaoRanking") val posicaoRanking: Int = 0,
)
