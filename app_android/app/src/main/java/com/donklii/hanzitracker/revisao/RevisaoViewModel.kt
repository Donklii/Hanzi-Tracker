package com.donklii.hanzitracker.revisao

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.donklii.hanzitracker.ContainerDependencias
import com.donklii.hanzitracker.comum.ControladorAudio
import com.donklii.hanzitracker.comum.EstadoCarregamento
import com.donklii.hanzitracker.dados.modelos.Arvore
import com.donklii.hanzitracker.dados.modelos.Config
import com.donklii.hanzitracker.dados.modelos.ItemFocoRevisao
import com.donklii.hanzitracker.dados.modelos.ProgressoRevisaoPalavras
import com.donklii.hanzitracker.dados.modelos.QuestaoRevisao
import com.donklii.hanzitracker.dados.modelos.Vocab
import com.donklii.hanzitracker.dados.ponte.NucleoPonte
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AbaRevisaoHub {
    SELECAO,
    JORNADA,
    SESSAO,
}

data class EstadoSessaoRevisao(
    val tituloSessao: String = "",
    val modoPrincipal: String = "",
    val nivelIdJornada: String? = null,
    val revIndexJornada: Int? = null,
    val questoes: List<QuestaoRevisao> = emptyList(),
    val indiceAtual: Int = 0,
    val emRecuperacao: Boolean = false,
    val erradasNaRodadaPrincipal: List<QuestaoRevisao> = emptyList(),
    val acertos: Int = 0,
    val erros: Int = 0,
    val respondida: Boolean = false,
    val ultimoAcerto: Boolean = false,
    val feedbackResposta: String = "",
    val carregandoQuestoes: Boolean = false,
    val carregandoRestantes: Boolean = false,
    val erroSessao: String? = null,
    val concluida: Boolean = false,
    val jsonTracadoAtual: String? = null,
    val carregandoTracado: Boolean = false,
    val erroTracado: String? = null,
    val sugestoesAprendido: List<Vocab> = emptyList(),
    val progressoPalavras: ProgressoRevisaoPalavras? = null,
) {
    val questaoAtual: QuestaoRevisao?
        get() = questoes.getOrNull(indiceAtual)
}

data class RevisaoUiState(
    val abaAtual: AbaRevisaoHub = AbaRevisaoHub.SELECAO,
    val config: Config = Config(),
    val estadoFoco: EstadoCarregamento<List<ItemFocoRevisao>> = EstadoCarregamento.Carregando,
    val estadoJornada: EstadoCarregamento<Arvore> = EstadoCarregamento.Carregando,
    val progressoJornada: Map<String, Int> = emptyMap(),
    val gerandoIa: Boolean = false,
    val mensagemFeedback: String? = null,
    val erroGeral: String? = null,
    val sessao: EstadoSessaoRevisao? = null,
    val ttsDisponivel: Boolean = false,
    val sttDisponivel: Boolean = false,
)

class RevisaoViewModel(
    private val nucleoPonte: NucleoPonte,
    private val controladorAudio: ControladorAudio? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        RevisaoUiState(
            ttsDisponivel = controladorAudio?.ttsDisponivel() ?: false,
            sttDisponivel = controladorAudio?.sttDisponivel() ?: false,
        ),
    )
    val uiState: StateFlow<RevisaoUiState> = _uiState.asStateFlow()

    init {
        CarregarDadosHub()
    }



    // ----- Carga do Hub e Jornada -----
    fun CarregarDadosHub() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    ttsDisponivel = controladorAudio?.ttsDisponivel() ?: false,
                    sttDisponivel = controladorAudio?.sttDisponivel() ?: false,
                    erroGeral = null,
                )
            }

            coroutineScope {
                val cfgDef = async { runCatching { nucleoPonte.obterConfig() } }
                val focoDef = async { runCatching { nucleoPonte.obterFocoRevisao() } }
                val arvoreDef = async { runCatching { nucleoPonte.obterArvoreJornada() } }
                val progDef = async { runCatching { nucleoPonte.obterProgressoJornada() } }

                val cfgRes = cfgDef.await()
                val focoRes = focoDef.await()
                val arvoreRes = arvoreDef.await()
                val progRes = progDef.await()

                _uiState.update { atual ->
                    atual.copy(
                        config = cfgRes.getOrDefault(atual.config),
                        estadoFoco = focoRes.fold(
                            onSuccess = { lista ->
                                if (lista.isEmpty()) EstadoCarregamento.Vazio("Nenhuma palavra no grupo de foco.")
                                else EstadoCarregamento.Sucesso(lista)
                            },
                            onFailure = { e -> EstadoCarregamento.Erro(e.message ?: "Falha ao carregar foco.") },
                        ),
                        estadoJornada = arvoreRes.fold(
                            onSuccess = { EstadoCarregamento.Sucesso(it) },
                            onFailure = { e -> EstadoCarregamento.Erro(e.message ?: "Falha ao carregar Jornada.") },
                        ),
                        progressoJornada = progRes.getOrDefault(emptyMap()),
                    )
                }
            }
        }
    }


    fun SelecionarAbaHub(aba: AbaRevisaoHub) {
        if (aba != AbaRevisaoHub.SESSAO) {
            controladorAudio?.pararFala()
            controladorAudio?.pararEscuta()
        }
        _uiState.update { it.copy(abaAtual = aba, erroGeral = null) }
    }


    fun AdicionarAoFoco(texto: String) {
        val limpo = texto.trim()
        if (limpo.isEmpty()) return

        viewModelScope.launch {
            val res = runCatching { nucleoPonte.adicionarHanziFoco(limpo) }
            if (res.isFailure) {
                _uiState.update { it.copy(erroGeral = res.exceptionOrNull()?.message ?: "Falha ao adicionar ao foco.") }
                return@launch
            }
            CarregarDadosHub()
        }
    }


    fun RemoverDoFoco(texto: String) {
        viewModelScope.launch {
            val res = runCatching { nucleoPonte.removerHanziFoco(texto) }
            if (res.isFailure) {
                _uiState.update { it.copy(erroGeral = res.exceptionOrNull()?.message ?: "Falha ao remover do foco.") }
                return@launch
            }
            CarregarDadosHub()
        }
    }


    fun GerarConteudoIa(tipo: String, quantidade: Int = 5) {
        viewModelScope.launch {
            _uiState.update { it.copy(gerandoIa = true, erroGeral = null, mensagemFeedback = null) }
            val res = runCatching {
                if (tipo == "compreensao") {
                    nucleoPonte.gerarPerguntasCompreensaoComIA(quantidade)
                } else {
                    nucleoPonte.gerarFrasesComIA(quantidade)
                }
            }
            res.fold(
                onSuccess = { qtd ->
                    _uiState.update {
                        it.copy(
                            gerandoIa = false,
                            mensagemFeedback = "$qtd novo(s) exercício(s) gerado(s) com Gemini.",
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            gerandoIa = false,
                            erroGeral = e.message ?: "Falha ao gerar conteúdo com Gemini.",
                        )
                    }
                },
            )
        }
    }



    // ----- Início e Fluxo de Sessão -----
    fun IniciarRevisao(modo: String, titulo: String) {
        val quantidade = _uiState.value.config.revisaoQuantidadeQuestoes.coerceIn(8, 50)
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    abaAtual = AbaRevisaoHub.SESSAO,
                    erroGeral = null,
                    sessao = EstadoSessaoRevisao(
                        tituloSessao = titulo,
                        modoPrincipal = modo,
                        carregandoQuestoes = true,
                    ),
                )
            }

            val primeiraRes = runCatching { nucleoPonte.obterPrimeiraQuestaoRevisao(modo) }
            val primeira = primeiraRes.getOrNull()
            if (primeira == null) {
                _uiState.update {
                    it.copy(
                        sessao = it.sessao?.copy(
                            carregandoQuestoes = false,
                            erroSessao = primeiraRes.exceptionOrNull()?.message
                                ?: "Não há questões disponíveis para este modo.",
                        ),
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    sessao = it.sessao?.copy(
                        questoes = listOf(primeira),
                        carregandoQuestoes = false,
                        carregandoRestantes = true,
                    ),
                )
            }
            carregarTracadoSeNecessario(primeira)

            val todasRes = runCatching {
                nucleoPonte.obterQuestoesRevisaoComPrimeira(modo, quantidade, primeira)
            }
            todasRes.fold(
                onSuccess = { lista ->
                    _uiState.update {
                        it.copy(
                            sessao = it.sessao?.copy(
                                questoes = if (lista.isNotEmpty()) lista else listOf(primeira),
                                carregandoRestantes = false,
                            ),
                        )
                    }
                },
                onFailure = {
                    _uiState.update { it.copy(sessao = it.sessao?.copy(carregandoRestantes = false)) }
                },
            )
        }
    }


    fun IniciarJornada(nivelId: String, revIndex: Int, tituloNivel: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    abaAtual = AbaRevisaoHub.SESSAO,
                    erroGeral = null,
                    sessao = EstadoSessaoRevisao(
                        tituloSessao = "Jornada • $tituloNivel",
                        modoPrincipal = "jornada",
                        nivelIdJornada = nivelId,
                        revIndexJornada = revIndex,
                        carregandoQuestoes = true,
                    ),
                )
            }

            val primeiraRes = runCatching { nucleoPonte.obterPrimeiraQuestaoJornada(nivelId, revIndex) }
            val primeira = primeiraRes.getOrNull()
            if (primeira == null) {
                _uiState.update {
                    it.copy(
                        sessao = it.sessao?.copy(
                            carregandoQuestoes = false,
                            erroSessao = primeiraRes.exceptionOrNull()?.message
                                ?: "Não foi possível carregar este nível da Jornada.",
                        ),
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    sessao = it.sessao?.copy(
                        questoes = listOf(primeira),
                        carregandoQuestoes = false,
                        carregandoRestantes = true,
                    ),
                )
            }
            carregarTracadoSeNecessario(primeira)

            val todasRes = runCatching {
                nucleoPonte.obterQuestoesJornadaComPrimeira(nivelId, revIndex, primeira)
            }
            todasRes.fold(
                onSuccess = { lista ->
                    _uiState.update {
                        it.copy(
                            sessao = it.sessao?.copy(
                                questoes = if (lista.isNotEmpty()) lista else listOf(primeira),
                                carregandoRestantes = false,
                            ),
                        )
                    }
                },
                onFailure = {
                    _uiState.update { it.copy(sessao = it.sessao?.copy(carregandoRestantes = false)) }
                },
            )
        }
    }


    fun RegistrarResultadoQuestaoAtual(acertou: Boolean, feedback: String = "") {
        val sessao = _uiState.value.sessao ?: return
        val questao = sessao.questaoAtual ?: return
        if (sessao.respondida) return

        val novasErradas = if (!acertou && !sessao.emRecuperacao) {
            sessao.erradasNaRodadaPrincipal + questao
        } else {
            sessao.erradasNaRodadaPrincipal
        }

        _uiState.update {
            it.copy(
                sessao = sessao.copy(
                    respondida = true,
                    ultimoAcerto = acertou,
                    feedbackResposta = feedback,
                    acertos = if (acertou) sessao.acertos + 1 else sessao.acertos,
                    erros = if (!acertou) sessao.erros + 1 else sessao.erros,
                    erradasNaRodadaPrincipal = novasErradas,
                ),
            )
        }

        viewModelScope.launch {
            registrarProgressoNoNucleo(questao, acertou)
        }
    }


    fun AvancarQuestao() {
        val sessao = _uiState.value.sessao ?: return
        controladorAudio?.pararFala()
        controladorAudio?.pararEscuta()

        val proximoIndice = sessao.indiceAtual + 1
        if (proximoIndice < sessao.questoes.size) {
            val proxima = sessao.questoes[proximoIndice]
            _uiState.update {
                it.copy(
                    sessao = sessao.copy(
                        indiceAtual = proximoIndice,
                        respondida = false,
                        ultimoAcerto = false,
                        feedbackResposta = "",
                        jsonTracadoAtual = null,
                        erroTracado = null,
                    ),
                )
            }
            carregarTracadoSeNecessario(proxima)
            return
        }

        val deveRecuperar = _uiState.value.config.revisarErradasAoFinal &&
            !sessao.emRecuperacao &&
            sessao.erradasNaRodadaPrincipal.isNotEmpty()

        if (deveRecuperar) {
            val listaRecuperacao = sessao.erradasNaRodadaPrincipal
            _uiState.update {
                it.copy(
                    sessao = sessao.copy(
                        questoes = listaRecuperacao,
                        indiceAtual = 0,
                        emRecuperacao = true,
                        erradasNaRodadaPrincipal = emptyList(),
                        respondida = false,
                        ultimoAcerto = false,
                        feedbackResposta = "",
                        jsonTracadoAtual = null,
                        erroTracado = null,
                    ),
                )
            }
            carregarTracadoSeNecessario(listaRecuperacao.first())
            return
        }

        finalizarSessao(sessao)
    }


    fun MarcarSugestaoAprendida(hanzi: String) {
        viewModelScope.launch {
            val res = runCatching { nucleoPonte.adicionarVocab(hanzi, "aprendido") }
            if (res.isFailure) {
                _uiState.update { it.copy(erroGeral = res.exceptionOrNull()?.message ?: "Falha ao atualizar status.") }
                return@launch
            }
            _uiState.update { atual ->
                val s = atual.sessao ?: return@update atual
                atual.copy(
                    sessao = s.copy(
                        sugestoesAprendido = s.sugestoesAprendido.filterNot { it.hanzi == hanzi },
                    ),
                )
            }
        }
    }


    fun EncerrarSessaoVoltarHub() {
        controladorAudio?.pararFala()
        controladorAudio?.pararEscuta()
        _uiState.update { it.copy(abaAtual = AbaRevisaoHub.SELECAO, sessao = null) }
        CarregarDadosHub()
    }



    // ----- Helpers Internos -----
    private fun carregarTracadoSeNecessario(questao: QuestaoRevisao) {
        if (questao.modo != "desenho" || questao.hanzi.isBlank()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(sessao = it.sessao?.copy(carregandoTracado = true, erroTracado = null, jsonTracadoAtual = null))
            }
            val res = runCatching { nucleoPonte.obterDadosEscritaHanzi(questao.hanzi) }
            res.fold(
                onSuccess = { json ->
                    _uiState.update {
                        it.copy(sessao = it.sessao?.copy(carregandoTracado = false, jsonTracadoAtual = json))
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            sessao = it.sessao?.copy(
                                carregandoTracado = false,
                                erroTracado = e.message ?: "Traçado indisponível.",
                            ),
                        )
                    }
                },
            )
        }
    }


    private suspend fun registrarProgressoNoNucleo(questao: QuestaoRevisao, acertou: Boolean) {
        val variante = questao.variante.lowercase()
        val ehFraseMontada = variante.startsWith("ordenacao") || variante == "fonetica_fila_pinyin"
        if (ehFraseMontada && questao.fraseOriginalSegmentada.isNotEmpty()) {
            val categorias = when {
                variante.startsWith("ordenacao") -> listOf("significado", "contexto")
                else -> listOf("fonetica")
            }
            runCatching {
                nucleoPonte.registrarRespostaFrase(questao.fraseOriginalSegmentada, categorias, acertou)
            }
            return
        }

        val alvo = questao.palavraFoco.ifBlank { questao.hanzi }
        if (alvo.isBlank() || questao.modo.isBlank()) return

        runCatching {
            nucleoPonte.registrarRespostaRevisao(alvo, questao.modo, acertou)
        }
    }


    private fun finalizarSessao(sessao: EstadoSessaoRevisao) {
        viewModelScope.launch {
            if (sessao.nivelIdJornada != null && sessao.revIndexJornada != null) {
                runCatching {
                    nucleoPonte.registrarRevisaoJornadaConcluida(
                        sessao.nivelIdJornada,
                        sessao.revIndexJornada,
                    )
                }
            }

            val palavras = sessao.questoes
                .map { it.palavraFoco.ifBlank { it.hanzi } }
                .filter { it.isNotBlank() }
                .distinct()

            val modosAtivos = listOf("significado", "fonetica", "desenho", "contexto", "pronuncia")
                .filter { it !in _uiState.value.config.modosRevisaoGeralDesativados }

            val sugs = runCatching {
                if (palavras.isEmpty()) emptyList() else nucleoPonte.obterSugestoesAprendidoLote(palavras, modosAtivos)
            }.getOrDefault(emptyList())

            val prog = runCatching {
                if (palavras.isEmpty()) null else nucleoPonte.obterProgressoRevisaoPalavras(palavras)
            }.getOrNull()

            _uiState.update {
                it.copy(
                    sessao = sessao.copy(
                        concluida = true,
                        sugestoesAprendido = sugs,
                        progressoPalavras = prog,
                    ),
                )
            }
            CarregarDadosHub()
        }
    }
}

class RevisaoViewModelFactory(
    private val container: ContainerDependencias,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(RevisaoViewModel::class.java)) {
            throw IllegalArgumentException("ViewModel desconhecido: ${modelClass.name}")
        }

        return RevisaoViewModel(
            nucleoPonte = container.nucleoPonte,
            controladorAudio = container.controladorAudio,
        ) as T
    }
}
