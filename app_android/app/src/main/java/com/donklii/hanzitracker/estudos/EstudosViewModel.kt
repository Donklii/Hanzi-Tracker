package com.donklii.hanzitracker.estudos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.donklii.hanzitracker.ContainerDependencias
import com.donklii.hanzitracker.dados.modelos.RecomendacaoBaralho
import com.donklii.hanzitracker.dados.modelos.Vocab
import com.donklii.hanzitracker.dados.ponte.NucleoPonte
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AbaEstudos(val titulo: String, val statusBanco: String) {
    EM_ESTUDO("Em estudo", "estudo"),
    APRENDIDAS("Aprendidas", "aprendido"),
    JA_VISTAS("Já vistas", "visto"),
}

enum class OrdenacaoVocab(val titulo: String) {
    RECENTES("Recentes"),
    RANKING("Frequência"),
    MAIS_VISTAS("Mais vistas"),
}

data class ContadoresVocab(
    val emEstudo: Int = 0,
    val aprendidas: Int = 0,
    val jaVistas: Int = 0,
    val totalDescobertas: Int = 0,
)

data class EstadoEstudos(
    val totalDicionario: Int = 0,
    val vocabs: List<Vocab> = emptyList(),
    val contadores: ContadoresVocab = ContadoresVocab(),
    val baralho: List<RecomendacaoBaralho> = emptyList(),
    val sugestoesOcr: List<Vocab> = emptyList(),
    val abaSelecionada: AbaEstudos = AbaEstudos.EM_ESTUDO,
    val ordenacao: OrdenacaoVocab = OrdenacaoVocab.RECENTES,
    val filtroTexto: String = "",
    val carregando: Boolean = true,
    val atualizandoBaralho: Boolean = false,
    val exibirModalSugestoesOcr: Boolean = false,
    val erro: String? = null,
)

class EstudosViewModel(
    private val nucleoPonte: NucleoPonte,
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoEstudos())
    val estado: StateFlow<EstadoEstudos> = _estado.asStateFlow()

    init {
        Carregar()
    }


    // ----- Carregamento e Baralho -----
    fun Carregar() {
        _estado.update { it.copy(carregando = true, erro = null) }
        viewModelScope.launch {
            runCatching {
                val vocabs = nucleoPonte.obterVocab()
                val totalDicionario = nucleoPonte.obterTotalHanzisDicionario()
                val baralho = nucleoPonte.obterRecomendacoesBaralho(forcarNovo = false)
                val sugestoes = nucleoPonte.obterSugestoesEstudoOcr()
                Pair(Pair(vocabs, totalDicionario), Pair(baralho, sugestoes))
            }.onSuccess { (vocabInfo, extras) ->
                val (vocabs, totalDicionario) = vocabInfo
                val (baralho, sugestoes) = extras
                _estado.update { atual ->
                    atual.copy(
                        vocabs = vocabs,
                        contadores = ContarPorAba(vocabs),
                        totalDicionario = totalDicionario,
                        baralho = baralho,
                        sugestoesOcr = sugestoes,
                        carregando = false,
                        erro = null,
                    )
                }
            }.onFailure { falha ->
                _estado.update { atual ->
                    atual.copy(
                        carregando = false,
                        erro = falha.message ?: "Erro ao carregar estudos",
                    )
                }
            }
        }
    }


    fun GerarNovoBaralho() {
        _estado.update { it.copy(atualizandoBaralho = true, erro = null) }
        viewModelScope.launch {
            runCatching {
                nucleoPonte.obterRecomendacoesBaralho(forcarNovo = true)
            }.onSuccess { novoBaralho ->
                _estado.update { atual ->
                    atual.copy(
                        baralho = novoBaralho,
                        atualizandoBaralho = false,
                    )
                }
            }.onFailure { falha ->
                _estado.update { atual ->
                    atual.copy(
                        atualizandoBaralho = false,
                        erro = falha.message ?: "Erro ao gerar novo baralho",
                    )
                }
            }
        }
    }


    fun VirarCarta(hanzi: String) {
        val cartaAtual = _estado.value.baralho.firstOrNull { it.hanzi == hanzi } ?: return
        val novoRevelada = !cartaAtual.revelada

        _estado.update { atual ->
            atual.copy(
                baralho = atual.baralho.map { item ->
                    if (item.hanzi == hanzi) item.copy(revelada = novoRevelada) else item
                },
            )
        }

        viewModelScope.launch {
            runCatching {
                nucleoPonte.virarCartaBaralho(hanzi, novoRevelada)
            }.onFailure { falha ->
                _estado.update { it.copy(erro = falha.message ?: "Erro ao salvar estado da carta") }
            }
        }
    }



    // ----- Filtros e Vocabulário -----
    fun SelecionarAba(aba: AbaEstudos) {
        _estado.update { it.copy(abaSelecionada = aba) }
    }


    fun SelecionarOrdenacao(ordenacao: OrdenacaoVocab) {
        _estado.update { it.copy(ordenacao = ordenacao) }
    }


    fun AtualizarFiltroTexto(texto: String) {
        _estado.update { it.copy(filtroTexto = texto) }
    }


    fun AlterarStatusVocab(hanzi: String, novoStatus: String) {
        if (hanzi.isBlank()) return

        viewModelScope.launch {
            runCatching {
                nucleoPonte.adicionarVocab(hanzi, novoStatus)
                val vocabs = nucleoPonte.obterVocab()
                val sugestoes = nucleoPonte.obterSugestoesEstudoOcr()
                vocabs to sugestoes
            }.onSuccess { (vocabs, sugestoes) ->
                _estado.update { atual ->
                    atual.copy(
                        vocabs = vocabs,
                        contadores = ContarPorAba(vocabs),
                        sugestoesOcr = sugestoes,
                        erro = null,
                    )
                }
            }.onFailure { falha ->
                _estado.update { it.copy(erro = falha.message ?: "Erro ao alterar status da palavra") }
            }
        }
    }


    fun RemoverVocab(hanzi: String) {
        if (hanzi.isBlank()) return

        viewModelScope.launch {
            runCatching {
                nucleoPonte.removerVocab(hanzi)
                nucleoPonte.obterVocab()
            }.onSuccess { vocabs ->
                _estado.update { atual ->
                    atual.copy(
                        vocabs = vocabs,
                        contadores = ContarPorAba(vocabs),
                        erro = null,
                    )
                }
            }.onFailure { falha ->
                _estado.update { it.copy(erro = falha.message ?: "Erro ao remover palavra") }
            }
        }
    }



    // ----- Sugestões de Estudo por OCR -----
    fun DefinirModalSugestoesOcr(visivel: Boolean) {
        _estado.update { it.copy(exibirModalSugestoesOcr = visivel) }
    }


    fun DispensarTodasSugestoesOcr() {
        val hanzis = _estado.value.sugestoesOcr.map { it.hanzi }
        if (hanzis.isEmpty()) {
            _estado.update { it.copy(exibirModalSugestoesOcr = false) }
            return
        }

        viewModelScope.launch {
            runCatching {
                nucleoPonte.ocultarSugestoesEstudoOcr(hanzis)
            }.onSuccess {
                _estado.update {
                    it.copy(
                        sugestoesOcr = emptyList(),
                        exibirModalSugestoesOcr = false,
                        erro = null,
                    )
                }
            }.onFailure { falha ->
                _estado.update { it.copy(erro = falha.message ?: "Erro ao ocultar sugestões") }
            }
        }
    }
}



// ----- Funções Puras de Filtragem e Contagem -----
fun ContarPorAba(vocabs: List<Vocab>): ContadoresVocab {
    var estudo = 0
    var aprendidas = 0
    var vistas = 0

    vocabs.forEach { item ->
        when (item.status.lowercase()) {
            "estudo" -> estudo++
            "aprendido" -> aprendidas++
            else -> vistas++
        }
    }

    return ContadoresVocab(
        emEstudo = estudo,
        aprendidas = aprendidas,
        jaVistas = vistas,
        totalDescobertas = vocabs.size,
    )
}


fun FiltrarOrdenarVocabs(
    vocabs: List<Vocab>,
    aba: AbaEstudos,
    filtroTexto: String,
    ordenacao: OrdenacaoVocab,
): List<Vocab> {
    val consulta = filtroTexto.trim().lowercase()
    val filtrados = vocabs.filter { item ->
        val statusNormalizado = item.status.lowercase()
        val pertenceAba = when (aba) {
            AbaEstudos.EM_ESTUDO -> statusNormalizado == "estudo"
            AbaEstudos.APRENDIDAS -> statusNormalizado == "aprendido"
            AbaEstudos.JA_VISTAS -> statusNormalizado != "estudo" && statusNormalizado != "aprendido"
        }
        if (!pertenceAba) return@filter false

        if (consulta.isEmpty()) return@filter true

        item.hanzi.lowercase().contains(consulta) ||
            item.pinyin.lowercase().contains(consulta) ||
            item.significado.lowercase().contains(consulta)
    }

    return when (ordenacao) {
        OrdenacaoVocab.RECENTES -> filtrados.sortedByDescending { it.id }
        OrdenacaoVocab.RANKING -> filtrados.sortedBy {
            if (it.posicaoRanking > 0) it.posicaoRanking else Int.MAX_VALUE
        }
        OrdenacaoVocab.MAIS_VISTAS -> filtrados.sortedByDescending { it.vezesVistaOcr }
    }
}



// ----- Factory -----
class EstudosViewModelFactory(
    private val container: ContainerDependencias,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(EstudosViewModel::class.java)) {
            throw IllegalArgumentException("ViewModel desconhecida: ${modelClass.name}")
        }
        return EstudosViewModel(nucleoPonte = container.nucleoPonte) as T
    }
}
