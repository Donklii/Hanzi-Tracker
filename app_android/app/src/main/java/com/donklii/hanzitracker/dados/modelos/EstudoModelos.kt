package com.donklii.hanzitracker.dados.modelos

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LinhaTraduzida(
    val texto: String = "",
    val traducao: String = "",
    val caixa: List<Double> = emptyList(),
)

@Serializable
data class ResultadoOcr(
    val texto: String = "",
    val confianca: Double = 0.0,
    val caixa: List<Double> = emptyList(),
)

@Serializable
data class FlashcardCard(
    val hanzi: String = "",
    val pinyin: String = "",
    val significados: List<String> = emptyList(),
    val confianca: Double = 0.0,
    val caixa: List<Double> = emptyList(),
    val imageId: Int = 0,
    val tipoHanzi: String = "",
    val posicaoRanking: Int = 0,
    val nivelHSK: Int = 0,
    val fantasma: Boolean = false,
)

@Serializable
data class ResultadoProcessamentoOcr(
    @SerialName("Cards") val cards: List<FlashcardCard> = emptyList(),
    @SerialName("Linhas") val linhas: List<LinhaTraduzida> = emptyList(),
    @SerialName("EntradasPorCard") val entradasPorCard: List<EntradaDicionario?> = emptyList(),
)

@Serializable
data class InformacaoExpansao(
    val posicaoRanking: Int = 0,
    val alternativa: String = "",
    val tipoHanzi: String = "",
    val nivelHSK: Int = 0,
)

@Serializable
data class RecomendacaoBaralho(
    val hanzi: String = "",
    val pinyin: String = "",
    val significado: String = "",
    val motivo: String = "",
    val revelada: Boolean = false,
    val nivelHSK: Int = 0,
    val posicaoRanking: Int = 0,
)

@Serializable
data class InfoCotaTraducao(
    val caracteresUsados: Int = 0,
    val cotaTotal: Int = 0,
    val percentual: Double = 0.0,
    val anoMes: String = "",
)

@Serializable
data class InfoCotaGemini(
    val requisicoesUsadas: Int = 0,
    val data: String = "",
)
