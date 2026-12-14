package com.donklii.hanzitracker.dicionario

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.donklii.hanzitracker.ContainerDependencias
import com.donklii.hanzitracker.dados.modelos.DecomposicaoHanzi
import com.donklii.hanzitracker.dados.modelos.EntradaDicionario
import com.donklii.hanzitracker.dados.modelos.InformacaoExpansao
import com.donklii.hanzitracker.dados.ponte.NucleoPonte
import com.donklii.hanzitracker.revisao.AnalisarDadosEscritaHanzi
import com.donklii.hanzitracker.revisao.DadosEscritaHanzi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EstadoDetalheHanzi(
    val hanziOriginal: String = "",
    val hanziExibido: String = "",
    val exibindoTradicional: Boolean = false,
    val carregando: Boolean = false,
    val erro: String? = null,
    val entradas: List<EntradaDicionario> = emptyList(),
    val expansao: InformacaoExpansao? = null,
    val statusVocab: String = "",
    val caracteresIndividuais: List<String> = emptyList(),
    val caractereInspecionado: String = "",
    val decomposicaoAtual: DecomposicaoHanzi? = null,
    val compostosDoCaractere: List<String> = emptyList(),
    val estatisticas: Map<String, Int> = emptyMap(),
    val dadosEscrita: DadosEscritaHanzi? = null,
)

class DetalheHanziViewModel(
    private val nucleoPonte: NucleoPonte,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoDetalheHanzi())
    val estado: StateFlow<EstadoDetalheHanzi> = _estado.asStateFlow()


    // ----- Carregamento Principal -----
    fun CarregarHanzi(hanzi: String) {
        val limpo = hanzi.trim()
        if (limpo.isEmpty()) return

        _estado.value = EstadoDetalheHanzi(
            hanziOriginal = limpo,
            hanziExibido = limpo,
            carregando = true,
        )

        viewModelScope.launch {
            runCatching {
                val config = nucleoPonte.obterConfig()
                val usarTradicional = config.tipoHanziExibicao.equals("tradicional", ignoreCase = true)
                val tipoAlvo = if (usarTradicional) "tradicional" else "simplificado"
                val convertido = nucleoPonte.converterTexto(limpo, tipoAlvo).ifBlank { limpo }
                carregarDadosParaForma(
                    hanziOriginal = limpo,
                    hanziExibido = convertido,
                    exibindoTradicional = usarTradicional,
                )
            }.onSuccess { novoEstado ->
                _estado.value = novoEstado
            }.onFailure { falha ->
                _estado.update { atual ->
                    atual.copy(
                        carregando = false,
                        erro = falha.message ?: "Erro ao carregar detalhes do caractere",
                    )
                }
            }
        }
    }


    fun AlternarTradicional() {
        val atual = _estado.value
        if (atual.hanziOriginal.isEmpty()) return

        val novoModoTradicional = !atual.exibindoTradicional
        val tipoAlvo = if (novoModoTradicional) "tradicional" else "simplificado"

        _estado.update { it.copy(carregando = true, erro = null) }
        viewModelScope.launch {
            runCatching {
                val convertido = nucleoPonte.converterTexto(atual.hanziOriginal, tipoAlvo)
                    .ifBlank { atual.hanziOriginal }
                carregarDadosParaForma(
                    hanziOriginal = atual.hanziOriginal,
                    hanziExibido = convertido,
                    exibindoTradicional = novoModoTradicional,
                )
            }.onSuccess { novoEstado ->
                _estado.value = novoEstado
            }.onFailure { falha ->
                _estado.update { it.copy(carregando = false, erro = falha.message ?: "Erro ao converter escrita") }
            }
        }
    }


    fun SelecionarCaractere(caractere: String) {
        val limpo = caractere.trim()
        if (limpo.isEmpty()) return

        viewModelScope.launch {
            runCatching {
                nucleoPonte.marcarVistoSilencioso(limpo)
                val decomposicao = nucleoPonte.decomporCaractere(limpo)
                val compostos = nucleoPonte.buscarCaracteresCompostosPor(limpo)
                val escrita = carregarEscritaSegura(limpo)
                Triple(decomposicao, compostos, escrita)
            }.onSuccess { (decomposicao, compostos, escrita) ->
                _estado.update { atual ->
                    atual.copy(
                        caractereInspecionado = limpo,
                        decomposicaoAtual = decomposicao,
                        compostosDoCaractere = compostos,
                        dadosEscrita = escrita,
                        erro = null,
                    )
                }
            }.onFailure { falha ->
                _estado.update { it.copy(erro = falha.message ?: "Erro ao inspecionar caractere") }
            }
        }
    }



    // ----- Ações de Vocabulário -----
    fun DefinirStatusVocab(statusAlvo: String) {
        val atual = _estado.value
        val hanzi = atual.hanziExibido.ifBlank { atual.hanziOriginal }
        if (hanzi.isEmpty()) return

        viewModelScope.launch {
            runCatching {
                if (atual.statusVocab.equals(statusAlvo, ignoreCase = true)) {
                    nucleoPonte.removerVocab(hanzi)
                    ""
                } else {
                    nucleoPonte.adicionarVocab(hanzi, statusAlvo)
                    statusAlvo
                }
            }.onSuccess { novoStatus ->
                _estado.update { it.copy(statusVocab = novoStatus, erro = null) }
            }.onFailure { falha ->
                _estado.update { it.copy(erro = falha.message ?: "Erro ao salvar status do vocabulário") }
            }
        }
    }


    private suspend fun carregarDadosParaForma(
        hanziOriginal: String,
        hanziExibido: String,
        exibindoTradicional: Boolean,
    ): EstadoDetalheHanzi {
        val entradas = nucleoPonte.buscarPalavra(hanziExibido)
        val expansao = nucleoPonte.obterInformacaoExpansao(hanziExibido)
        val vocabs = nucleoPonte.obterVocab()
        val statusVocab = vocabs.firstOrNull {
            it.hanzi == hanziExibido || it.hanzi == hanziOriginal
        }?.status.orEmpty()
        val estatisticas = nucleoPonte.obterEstatisticasPalavra(hanziExibido)

        val caracteres = extrairCaracteresChineses(hanziExibido)
        val primeiroCaractere = caracteres.firstOrNull().orEmpty()
        val decomposicao = if (primeiroCaractere.isNotEmpty()) {
            nucleoPonte.decomporCaractere(primeiroCaractere)
        } else {
            null
        }
        val compostos = if (primeiroCaractere.isNotEmpty()) {
            nucleoPonte.buscarCaracteresCompostosPor(primeiroCaractere)
        } else {
            emptyList()
        }
        val escrita = if (primeiroCaractere.isNotEmpty()) {
            carregarEscritaSegura(primeiroCaractere)
        } else {
            null
        }

        return EstadoDetalheHanzi(
            hanziOriginal = hanziOriginal,
            hanziExibido = hanziExibido,
            exibindoTradicional = exibindoTradicional,
            carregando = false,
            erro = null,
            entradas = entradas,
            expansao = expansao,
            statusVocab = statusVocab,
            caracteresIndividuais = caracteres,
            caractereInspecionado = primeiroCaractere,
            decomposicaoAtual = decomposicao,
            compostosDoCaractere = compostos,
            estatisticas = estatisticas,
            dadosEscrita = escrita,
        )
    }


    private suspend fun carregarEscritaSegura(caractere: String): DadosEscritaHanzi? =
        runCatching {
            val bruto = nucleoPonte.obterDadosEscritaHanzi(caractere)
            if (bruto.isBlank()) null else AnalisarDadosEscritaHanzi(bruto)
        }.getOrNull()


    private fun extrairCaracteresChineses(texto: String): List<String> {
        val resultado = mutableListOf<String>()
        var indice = 0
        while (indice < texto.length) {
            val codePoint = texto.codePointAt(indice)
            val charStr = String(Character.toChars(codePoint))
            if (codePoint in 0x4E00..0x9FFF && charStr !in resultado) {
                resultado.add(charStr)
            }
            indice += Character.charCount(codePoint)
        }
        return resultado
    }
}



// ----- Factory -----
class DetalheHanziViewModelFactory(
    private val container: ContainerDependencias,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(DetalheHanziViewModel::class.java)) {
            throw IllegalArgumentException("ViewModel desconhecida: ${modelClass.name}")
        }
        return DetalheHanziViewModel(nucleoPonte = container.nucleoPonte) as T
    }
}
