package com.donklii.hanzitracker.configuracoes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.donklii.hanzitracker.ContainerDependencias
import com.donklii.hanzitracker.comum.ControladorOverlay
import com.donklii.hanzitracker.comum.EstadoCarregamento
import com.donklii.hanzitracker.dados.modelos.Config
import com.donklii.hanzitracker.dados.modelos.Info
import com.donklii.hanzitracker.dados.modelos.InfoCotaGemini
import com.donklii.hanzitracker.dados.modelos.InfoCotaTraducao
import com.donklii.hanzitracker.dados.modelos.ItemArmazenamento
import com.donklii.hanzitracker.dados.modelos.Nota
import com.donklii.hanzitracker.dados.ponte.NucleoPonte
import com.donklii.hanzitracker.nuvem.ESCOLHA_USAR_NUVEM
import com.donklii.hanzitracker.nuvem.ESTADO_NUVEM_CONFLITO
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ConfiguracoesUiState(
    val estadoCarga: EstadoCarregamento<Config> = EstadoCarregamento.Carregando,
    val salvando: Boolean = false,
    val mensagemFeedback: String? = null,
    val erroOperacao: String? = null,
    val cotaTraducao: InfoCotaTraducao? = null,
    val cotaGemini: InfoCotaGemini? = null,
    val erroCotas: String? = null,
    val infoNuvem: Info? = null,
    val nuvemOcupada: Boolean = false,
    val erroNuvem: String? = null,
    val conflitoNuvemAberto: Boolean = false,
    val itensArmazenamento: List<ItemArmazenamento> = emptyList(),
    val carregandoArmazenamento: Boolean = false,
    val erroArmazenamento: String? = null,
    val armazenamentoOcupado: Boolean = false,
    val itemPendenteConfirmacao: ItemArmazenamento? = null,
    val historicoNotasAberto: Boolean = false,
    val carregandoNotas: Boolean = false,
    val notasHistorico: List<Nota> = emptyList(),
    val erroNotas: String? = null,
    val temPermissaoOverlay: Boolean = false,
    val temaApp: TemaAplicativo = TemaAplicativo.SISTEMA,
)

class ConfiguracoesViewModel(
    private val nucleoPonte: NucleoPonte,
    private val controladorOverlay: ControladorOverlay? = null,
    temaInicial: TemaAplicativo = TemaAplicativo.SISTEMA,
    private val aoAlterarTemaLocal: ((TemaAplicativo) -> Unit)? = null,
    carregarAutomaticamente: Boolean = true,
) : ViewModel() {

    private val mutexConfig = Mutex()
    private var configBase: Config? = null

    private val _uiState = MutableStateFlow(
        ConfiguracoesUiState(
            temPermissaoOverlay = controladorOverlay?.temPermissaoOverlay() ?: false,
            temaApp = temaInicial,
        ),
    )
    val uiState: StateFlow<ConfiguracoesUiState> = _uiState.asStateFlow()

    init {
        if (carregarAutomaticamente) {
            CarregarDadosIniciais()
        }
    }



    // ----- Carga Inicial e Permissões -----
    fun CarregarDadosIniciais() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    estadoCarga = EstadoCarregamento.Carregando,
                    erroOperacao = null,
                )
            }

            val resultadoConfig = runCatching { nucleoPonte.obterConfig() }
            val erroConfig = resultadoConfig.exceptionOrNull()
            if (erroConfig != null) {
                _uiState.update {
                    it.copy(
                        estadoCarga = EstadoCarregamento.Erro(
                            erroConfig.message ?: "Não foi possível carregar as configurações.",
                        ),
                    )
                }
                return@launch
            }

            val configCarregada = resultadoConfig.getOrThrow()
            configBase = configCarregada

            _uiState.update {
                it.copy(
                    estadoCarga = EstadoCarregamento.Sucesso(configCarregada),
                    temPermissaoOverlay = controladorOverlay?.temPermissaoOverlay() ?: false,
                )
            }

            carregarPainelAuxiliar()
        }
    }


    fun AtualizarPermissaoOverlay() {
        val permissao = controladorOverlay?.temPermissaoOverlay() ?: false
        _uiState.update { it.copy(temPermissaoOverlay = permissao) }
    }


    fun AlternarCapturaOverlay(ativoAtualmente: Boolean) {
        val controlador = controladorOverlay ?: return
        if (!controlador.temPermissaoOverlay()) {
            _uiState.update {
                it.copy(erroOperacao = "Conceda a permissão de sobreposição antes de iniciar o overlay.")
            }
            return
        }

        if (ativoAtualmente) {
            controlador.pararCapturaTela()
        } else {
            controlador.iniciarCapturaTela()
        }
    }


    fun AlterarTema(tema: TemaAplicativo) {
        _uiState.update { it.copy(temaApp = tema) }
        aoAlterarTemaLocal?.invoke(tema)
    }


    fun LimparFeedback() {
        _uiState.update { it.copy(mensagemFeedback = null, erroOperacao = null) }
    }



    // ----- Edição e Persistência Segura de Config -----
    fun AtualizarConfig(
        mensagemSucesso: String? = null,
        transformar: (Config) -> Config,
    ) {
        viewModelScope.launch {
            mutexConfig.withLock {
                val base = configBase ?: return@withLock
                val candidata = transformar(base)
                val segura = PreservarCamposDesktopEhNormalizar(base = base, editada = candidata)
                if (segura == base) return@withLock

                _uiState.update { it.copy(salvando = true, erroOperacao = null) }

                val resultado = runCatching { nucleoPonte.salvarConfig(segura) }
                val erro = resultado.exceptionOrNull()
                if (erro != null) {
                    _uiState.update {
                        it.copy(
                            salvando = false,
                            erroOperacao = erro.message ?: "Falha ao salvar configuração.",
                        )
                    }
                    return@withLock
                }

                configBase = segura
                _uiState.update {
                    it.copy(
                        estadoCarga = EstadoCarregamento.Sucesso(segura),
                        salvando = false,
                        mensagemFeedback = mensagemSucesso ?: it.mensagemFeedback,
                    )
                }
            }
        }
    }


    fun AlternarTraducaoAtiva(ativar: Boolean) {
        AtualizarConfig { atual ->
            if (ativar) {
                atual.copy(traducaoAtiva = true, geminiAtivo = false)
            } else {
                atual.copy(traducaoAtiva = false)
            }
        }
    }


    fun AlternarGeminiAtivo(ativar: Boolean) {
        AtualizarConfig { atual ->
            if (!ativar) return@AtualizarConfig atual.copy(geminiAtivo = false)

            val precisaAtivarResumo = !atual.geminiPopupResumo && !atual.geminiPopupLinha
            atual.copy(
                geminiAtivo = true,
                traducaoAtiva = false,
                geminiPopupResumo = if (precisaAtivarResumo) true else atual.geminiPopupResumo,
            )
        }
    }


    fun SelecionarModeloGemini(modelo: String) {
        val limitePadrao = if (modelo.contains("pro", ignoreCase = true)) {
            LIMITE_GEMINI_PRO_PADRAO
        } else {
            LIMITE_GEMINI_FLASH_PADRAO
        }

        AtualizarConfig { atual ->
            atual.copy(
                geminiModelo = modelo,
                geminiLimiteRequisicoesDia = limitePadrao,
            )
        }
    }


    fun AlternarModoRevisao(chaveModo: String) {
        AtualizarConfig { atual ->
            val desativados = atual.modosRevisaoGeralDesativados
            val estaDesligado = chaveModo in desativados
            val ativos = MODOS_REVISAO_CATALOGO.count { it.chave !in desativados }
            if (!estaDesligado && ativos <= 1) return@AtualizarConfig atual

            val novos = if (estaDesligado) {
                desativados.filter { it != chaveModo }
            } else {
                desativados + chaveModo
            }
            atual.copy(modosRevisaoGeralDesativados = novos)
        }
    }


    fun AlternarSubAtividade(
        chaveModo: String,
        chaveSubAtividade: String,
    ) {
        val listaModo = SUB_ATIVIDADES_POR_MODO[chaveModo].orEmpty()
        if (listaModo.isEmpty()) return

        AtualizarConfig { atual ->
            val desativadas = atual.atividadesDesativadas
            val estaDesligada = chaveSubAtividade in desativadas
            val ativasNoModo = listaModo.count { it.chave !in desativadas }
            if (!estaDesligada && ativasNoModo <= 1) return@AtualizarConfig atual

            val novas = if (estaDesligada) {
                desativadas.filter { it != chaveSubAtividade }
            } else {
                desativadas + chaveSubAtividade
            }
            atual.copy(atividadesDesativadas = novas)
        }
    }



    // ----- Google Drive (Nuvem) -----
    fun ConectarNuvem() {
        executarOperacaoNuvem(
            acao = { nucleoPonte.conectarNuvem() },
            aoConcluir = { info ->
                if (info.estado == ESTADO_NUVEM_CONFLITO) {
                    _uiState.update { it.copy(conflitoNuvemAberto = true) }
                    return@executarOperacaoNuvem
                }
                _uiState.update {
                    it.copy(mensagemFeedback = "Google Drive conectado e sincronizado.")
                }
            },
        )
    }


    fun SincronizarNuvem() {
        executarOperacaoNuvem(
            acao = { nucleoPonte.sincronizarNuvem() },
            aoConcluir = {
                _uiState.update {
                    it.copy(mensagemFeedback = "Sincronização com o Google Drive concluída.")
                }
            },
        )
    }


    fun DesconectarNuvem() {
        executarOperacaoNuvem(
            acao = { nucleoPonte.desconectarNuvem() },
            aoConcluir = {
                _uiState.update {
                    it.copy(
                        conflitoNuvemAberto = false,
                        mensagemFeedback = "Google Drive desconectado.",
                    )
                }
            },
        )
    }


    fun AbrirConflitoNuvem() {
        _uiState.update { it.copy(conflitoNuvemAberto = true) }
    }


    fun FecharConflitoNuvem() {
        _uiState.update { it.copy(conflitoNuvemAberto = false) }
    }


    fun ResolverConflitoNuvem(escolha: String) {
        executarOperacaoNuvem(
            acao = { nucleoPonte.resolverConflitoNuvem(escolha) },
            aoConcluir = {
                _uiState.update {
                    it.copy(
                        conflitoNuvemAberto = false,
                        mensagemFeedback = "Conflito resolvido e sincronização concluída.",
                    )
                }
                if (escolha == ESCOLHA_USAR_NUVEM) {
                    recarregarConfigEhAuxiliares()
                }
            },
        )
    }


    private fun executarOperacaoNuvem(
        acao: suspend () -> Info,
        aoConcluir: (Info) -> Unit,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(nuvemOcupada = true, erroNuvem = null, erroOperacao = null) }

            val resultado = runCatching { acao() }
            val erro = resultado.exceptionOrNull()
            if (erro != null) {
                _uiState.update {
                    it.copy(
                        nuvemOcupada = false,
                        erroNuvem = erro.message ?: "Falha na operação com o Google Drive.",
                    )
                }
                return@launch
            }

            val info = resultado.getOrThrow()
            _uiState.update { it.copy(nuvemOcupada = false, infoNuvem = info) }
            aoConcluir(info)
        }
    }



    // ----- Armazenamento -----
    fun SolicitarLimpezaArmazenamento(item: ItemArmazenamento) {
        if (!item.limpavel || item.bytes <= 0L) return

        if (item.perigoso || item.chave == CHAVE_ARMAZENAMENTO_BANCO) {
            _uiState.update { it.copy(itemPendenteConfirmacao = item) }
            return
        }

        executarLimpeza(item)
    }


    fun ConfirmarLimpezaArmazenamento() {
        val item = _uiState.value.itemPendenteConfirmacao ?: return
        _uiState.update { it.copy(itemPendenteConfirmacao = null) }
        executarLimpeza(item)
    }


    fun CancelarLimpezaArmazenamento() {
        _uiState.update { it.copy(itemPendenteConfirmacao = null) }
    }


    private fun executarLimpeza(item: ItemArmazenamento) {
        viewModelScope.launch {
            _uiState.update { it.copy(armazenamentoOcupado = true, erroOperacao = null) }

            val resultado = runCatching { nucleoPonte.limparArmazenamento(item.chave) }
            val erro = resultado.exceptionOrNull()
            if (erro != null) {
                _uiState.update {
                    it.copy(
                        armazenamentoOcupado = false,
                        erroOperacao = erro.message ?: "Falha ao limpar ${item.rotulo}.",
                    )
                }
                return@launch
            }

            carregarArmazenamento()
            _uiState.update {
                it.copy(
                    armazenamentoOcupado = false,
                    mensagemFeedback = "${item.rotulo} limpo com sucesso.",
                )
            }
        }
    }



    // ----- Notas de Versão (Histórico) -----
    fun AbrirHistoricoNotasVersao() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    historicoNotasAberto = true,
                    carregandoNotas = true,
                    erroNotas = null,
                )
            }

            val resultado = runCatching { nucleoPonte.obterNotasVersao() }
            val erro = resultado.exceptionOrNull()
            if (erro != null) {
                _uiState.update {
                    it.copy(
                        carregandoNotas = false,
                        erroNotas = erro.message ?: "Não foi possível carregar as notas de versão.",
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    carregandoNotas = false,
                    notasHistorico = resultado.getOrThrow(),
                )
            }
        }
    }


    fun FecharHistoricoNotasVersao() {
        _uiState.update { it.copy(historicoNotasAberto = false) }
    }



    // ----- Helpers Privados -----
    private suspend fun carregarPainelAuxiliar() = coroutineScope {
        val nuvemDeferred = async { runCatching { nucleoPonte.obterInfoNuvem() } }
        val cotaTraducaoDeferred = async { runCatching { nucleoPonte.obterCotaTraducao() } }
        val cotaGeminiDeferred = async { runCatching { nucleoPonte.obterCotaGemini() } }

        carregarArmazenamento()

        val nuvem = nuvemDeferred.await()
        val cotaTraducao = cotaTraducaoDeferred.await()
        val cotaGemini = cotaGeminiDeferred.await()

        val erroCotas = cotaTraducao.exceptionOrNull()?.message
            ?: cotaGemini.exceptionOrNull()?.message

        _uiState.update {
            it.copy(
                infoNuvem = nuvem.getOrNull(),
                erroNuvem = nuvem.exceptionOrNull()?.message,
                cotaTraducao = cotaTraducao.getOrNull(),
                cotaGemini = cotaGemini.getOrNull(),
                erroCotas = erroCotas,
            )
        }
    }


    private suspend fun carregarArmazenamento() {
        _uiState.update { it.copy(carregandoArmazenamento = true, erroArmazenamento = null) }

        val resultado = runCatching { nucleoPonte.obterUsoArmazenamento() }
        val erro = resultado.exceptionOrNull()
        if (erro != null) {
            _uiState.update {
                it.copy(
                    carregandoArmazenamento = false,
                    erroArmazenamento = erro.message ?: "Não foi possível calcular o armazenamento.",
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                carregandoArmazenamento = false,
                itensArmazenamento = resultado.getOrThrow(),
            )
        }
    }


    private fun recarregarConfigEhAuxiliares() {
        viewModelScope.launch {
            val resultado = runCatching { nucleoPonte.obterConfig() }
            resultado.getOrNull()?.let { nova ->
                configBase = nova
                _uiState.update { it.copy(estadoCarga = EstadoCarregamento.Sucesso(nova)) }
            }
            carregarPainelAuxiliar()
        }
    }
}

class ConfiguracoesViewModelFactory(
    private val container: ContainerDependencias,
    private val temaInicial: TemaAplicativo = TemaAplicativo.SISTEMA,
    private val aoAlterarTemaLocal: ((TemaAplicativo) -> Unit)? = null,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(ConfiguracoesViewModel::class.java)) {
            throw IllegalArgumentException("ViewModel desconhecido: ${modelClass.name}")
        }

        return ConfiguracoesViewModel(
            nucleoPonte = container.nucleoPonte,
            controladorOverlay = container.controladorOverlay,
            temaInicial = temaInicial,
            aoAlterarTemaLocal = aoAlterarTemaLocal,
        ) as T
    }
}
