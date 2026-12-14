package com.donklii.hanzitracker.busca

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.donklii.hanzitracker.ContainerDependencias
import com.donklii.hanzitracker.dados.modelos.FlashcardCard
import com.donklii.hanzitracker.dados.ponte.NucleoPonte
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val ATRASO_SUGESTAO_PINYIN_MS = 220L
private val REGEX_CARACTER_CHINES = Regex("[\\u4E00-\\u9FFF]")

data class EstadoBusca(
    val termoBusca: String = "",
    val cardsResultado: List<FlashcardCard> = emptyList(),
    val sugestoesPinyin: List<String> = emptyList(),
    val mapaStatusVocab: Map<String, String> = emptyMap(),
    val buscando: Boolean = false,
    val buscaExecutada: Boolean = false,
    val erro: String? = null,
)

class BuscaViewModel(
    private val nucleoPonte: NucleoPonte,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoBusca())
    val estado: StateFlow<EstadoBusca> = _estado.asStateFlow()

    private var trabalhoSugestao: Job? = null

    init {
        carregarMapaVocab()
    }


    // ----- Ações de Pesquisa -----
    fun AtualizarTermo(novoTermo: String) {
        _estado.update { atual ->
            atual.copy(
                termoBusca = novoTermo,
                erro = null,
            )
        }

        val limpo = novoTermo.trim()
        if (limpo.isEmpty()) {
            trabalhoSugestao?.cancel()
            _estado.update { atual ->
                atual.copy(
                    cardsResultado = emptyList(),
                    sugestoesPinyin = emptyList(),
                    buscaExecutada = false,
                )
            }
            return
        }

        if (!contemHanzi(limpo)) {
            agendarSugestoesPinyin(limpo)
        } else {
            _estado.update { it.copy(sugestoesPinyin = emptyList()) }
        }
    }


    fun ExecutarBusca(termoOpcional: String? = null) {
        val termoEfetivo = (termoOpcional ?: _estado.value.termoBusca).trim()
        if (termoEfetivo.isEmpty()) return

        trabalhoSugestao?.cancel()
        _estado.update { atual ->
            atual.copy(
                termoBusca = termoEfetivo,
                buscando = true,
                erro = null,
            )
        }

        viewModelScope.launch {
            runCatching {
                val cards = nucleoPonte.buscarNoDicionarioGeral(termoEfetivo)
                val sugestoes = if (!contemHanzi(termoEfetivo)) {
                    nucleoPonte.buscarPorPinyin(termoEfetivo)
                } else {
                    emptyList()
                }
                val vocabs = nucleoPonte.obterVocab()
                Triple(cards, sugestoes, vocabs.associate { it.hanzi to it.status })
            }.onSuccess { (cards, sugestoes, mapaVocab) ->
                _estado.update { atual ->
                    atual.copy(
                        cardsResultado = cards,
                        sugestoesPinyin = sugestoes,
                        mapaStatusVocab = mapaVocab,
                        buscando = false,
                        buscaExecutada = true,
                        erro = null,
                    )
                }
            }.onFailure { falha ->
                _estado.update { atual ->
                    atual.copy(
                        buscando = false,
                        buscaExecutada = true,
                        erro = falha.message ?: "Falha ao buscar no dicionário",
                    )
                }
            }
        }
    }


    fun LimparBusca() {
        trabalhoSugestao?.cancel()
        _estado.update { atual ->
            atual.copy(
                termoBusca = "",
                cardsResultado = emptyList(),
                sugestoesPinyin = emptyList(),
                buscando = false,
                buscaExecutada = false,
                erro = null,
            )
        }
    }



    // ----- Ações de Vocabulário -----
    fun AlternarStatusVocab(hanzi: String, statusAlvo: String) {
        if (hanzi.isBlank()) return

        val statusAtual = _estado.value.mapaStatusVocab[hanzi].orEmpty()
        viewModelScope.launch {
            runCatching {
                if (statusAtual.equals(statusAlvo, ignoreCase = true)) {
                    nucleoPonte.removerVocab(hanzi)
                } else {
                    nucleoPonte.adicionarVocab(hanzi, statusAlvo)
                }
                nucleoPonte.obterVocab().associate { it.hanzi to it.status }
            }.onSuccess { novoMapa ->
                _estado.update { it.copy(mapaStatusVocab = novoMapa, erro = null) }
            }.onFailure { falha ->
                _estado.update { it.copy(erro = falha.message ?: "Erro ao atualizar vocabulário") }
            }
        }
    }


    fun RecarregarVocab() {
        carregarMapaVocab()
    }


    private fun agendarSugestoesPinyin(termo: String) {
        trabalhoSugestao?.cancel()
        trabalhoSugestao = viewModelScope.launch {
            delay(ATRASO_SUGESTAO_PINYIN_MS)
            runCatching {
                nucleoPonte.buscarPorPinyin(termo)
            }.onSuccess { lista ->
                _estado.update { it.copy(sugestoesPinyin = lista) }
            }
        }
    }


    private fun carregarMapaVocab() {
        viewModelScope.launch {
            runCatching {
                nucleoPonte.obterVocab().associate { it.hanzi to it.status }
            }.onSuccess { mapa ->
                _estado.update { it.copy(mapaStatusVocab = mapa) }
            }
        }
    }


    private fun contemHanzi(texto: String): Boolean = REGEX_CARACTER_CHINES.containsMatchIn(texto)
}



// ----- Factory -----
class BuscaViewModelFactory(
    private val container: ContainerDependencias,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(BuscaViewModel::class.java)) {
            throw IllegalArgumentException("ViewModel desconhecida: ${modelClass.name}")
        }
        return BuscaViewModel(nucleoPonte = container.nucleoPonte) as T
    }
}
