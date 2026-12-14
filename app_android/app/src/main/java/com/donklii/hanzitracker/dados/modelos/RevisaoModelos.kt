package com.donklii.hanzitracker.dados.modelos

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class OpcaoRevisao(
    val hanzi: String = "",
    val pinyin: String = "",
    val definicao: String = "",
    val correta: Boolean = false,
)

@Serializable
data class ElementoOrdenacao(
    val texto: String = "",
    val pinyin: String = "",
    val definicao: String = "",
    val correta: Boolean = false,
)

@Serializable
data class PalavraRevisao(
    val texto: String = "",
    val pinyin: String = "",
    val significados: List<String> = emptyList(),
    val ehChines: Boolean = false,
    val ehLacuna: Boolean = false,
    val ehNaoVista: Boolean = false,
)

@Serializable
data class QuestaoRevisao(
    val modo: String = "",
    val variante: String = "",
    val hanzi: String = "",
    val palavraFoco: String = "",
    val pinyin: String = "",
    val definicao: String = "",
    val componenteAlvo: String = "",
    val tracosAlvo: List<Int> = emptyList(),
    val componentesMontagem: List<ComponenteHanzi> = emptyList(),
    val distratoresMontagem: List<String> = emptyList(),
    val emEstudo: Boolean = false,
    val emFoco: Boolean = false,
    val fraseLacuna: String = "",
    val fraseOriginal: String = "",
    val fraseOculta: String = "",
    val fraseLacunaSegmentada: List<PalavraRevisao> = emptyList(),
    val fraseOriginalSegmentada: List<PalavraRevisao> = emptyList(),
    val fraseOriginalLacunaSegmentada: List<PalavraRevisao> = emptyList(),
    val fraseTraducao: String = "",
    val fraseAtribuicao: String = "",
    val fraseTema: String = "",
    val fraseDificuldade: String = "",
    val dificuldade: String = "",
    val opcoes: List<OpcaoRevisao> = emptyList(),
    val pilhaOrdenacao: List<OpcaoRevisao> = emptyList(),
    val pecasEsperadas: List<String> = emptyList(),
    val elementosOrdenacao: List<ElementoOrdenacao> = emptyList(),
    val perguntaCompreensao: String = "",
    val perguntaCompreensaoSegmentada: List<PalavraRevisao> = emptyList(),
    val perguntaTraduzida: String = "",
    val contextoTraduzido: String = "",
    val indiceRespostaCorreta: Int = 0,
)

@Serializable
data class ItemFocoRevisao(
    val hanzi: String = "",
    val pinyin: String = "",
    val significados: List<String> = emptyList(),
    val areasConcluidas: Int = 0,
)

@Serializable
data class ProgressoPalavraRevisao(
    val hanzi: String = "",
    val pinyin: String = "",
    val significados: List<String> = emptyList(),
    val status: String = "",
    val streaks: Map<String, Int> = emptyMap(),
)

@Serializable
data class ProgressoRevisaoPalavras(
    val meta: Int = 3,
    val palavras: List<ProgressoPalavraRevisao> = emptyList(),
)

@Serializable
data class FraseUsuario(
    @SerialName("Chines") val chines: String = "",
    @SerialName("Ingles") val ingles: String = "",
    @SerialName("Atribuicao") val atribuicao: String = "",
    @SerialName("Tema") val tema: String = "",
    @SerialName("Dificuldade") val dificuldade: String = "",
)

@Serializable
data class PerguntaCompreensaoUsuario(
    val contexto: String = "",
    val pergunta: String = "",
    val opcoes: List<String> = emptyList(),
    @SerialName("indice_resposta_correta") val indiceRespostaCorreta: Int = 0,
    @SerialName("pergunta_traduzida") val perguntaTraduzida: String = "",
    @SerialName("contexto_traduzido") val contextoTraduzido: String = "",
    val tema: String = "",
    val dificuldade: String = "",
    val atribuicao: String = "",
    val script: String = "",
)
