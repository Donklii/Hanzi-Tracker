package com.donklii.hanzitracker.configuracoes

import com.donklii.hanzitracker.comum.EstadoCarregamento
import com.donklii.hanzitracker.dados.modelos.Arvore
import com.donklii.hanzitracker.dados.modelos.Config
import com.donklii.hanzitracker.dados.modelos.DecomposicaoHanzi
import com.donklii.hanzitracker.dados.modelos.EntradaDicionario
import com.donklii.hanzitracker.dados.modelos.FlashcardCard
import com.donklii.hanzitracker.dados.modelos.FraseUsuario
import com.donklii.hanzitracker.dados.modelos.Info
import com.donklii.hanzitracker.dados.modelos.InfoCotaGemini
import com.donklii.hanzitracker.dados.modelos.InfoCotaTraducao
import com.donklii.hanzitracker.dados.modelos.InformacaoExpansao
import com.donklii.hanzitracker.dados.modelos.ItemArmazenamento
import com.donklii.hanzitracker.dados.modelos.ItemFocoRevisao
import com.donklii.hanzitracker.dados.modelos.LinhaTraduzida
import com.donklii.hanzitracker.dados.modelos.Nota
import com.donklii.hanzitracker.dados.modelos.PalavraRevisao
import com.donklii.hanzitracker.dados.modelos.PerguntaCompreensaoUsuario
import com.donklii.hanzitracker.dados.modelos.ProgressoRevisaoPalavras
import com.donklii.hanzitracker.dados.modelos.QuestaoRevisao
import com.donklii.hanzitracker.dados.modelos.RecomendacaoBaralho
import com.donklii.hanzitracker.dados.modelos.ResultadoOcr
import com.donklii.hanzitracker.dados.modelos.ResultadoProcessamentoOcr
import com.donklii.hanzitracker.dados.modelos.Vocab
import com.donklii.hanzitracker.dados.ponte.NucleoPonte
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConfiguracoesViewModelTest {

    private val dispatcherTeste = StandardTestDispatcher()

    @Before
    fun prepararMain() {
        Dispatchers.setMain(dispatcherTeste)
    }

    @After
    fun restaurarMain() {
        Dispatchers.resetMain()
    }


    @Test
    fun preservarCamposDesktopEhNormalizarMantemMotoresEhAtalhosDesktop() {
        val base = Config(
            motorOcrAtivo = "EasyOCR",
            motorTtsAtivo = "ChatTTS",
            motorSttAtivo = "Zipformer-ZH-Streaming",
            atalhoEscanear = "alt+q",
            atalhoPopupTodos = "alt+w",
            atalhoMarcarEstudo = "alt+e",
            atalhoAlternarPopupHover = "alt+r",
            monitorAlvo = 2,
            threadsCpuOcr = 8,
            idiomaTraducao = "en",
            confiancaMinimaOcr = 0.5,
        )

        val editada = base.copy(
            motorOcrAtivo = "",
            motorTtsAtivo = "",
            motorSttAtivo = "",
            atalhoEscanear = "",
            monitorAlvo = 0,
            threadsCpuOcr = 1,
            idiomaTraducao = "pt-BR",
            confiancaMinimaOcr = 0.77,
            revisaoQuantidadeQuestoes = 999,
        )

        val resultado = PreservarCamposDesktopEhNormalizar(base = base, editada = editada)

        assertEquals("EasyOCR", resultado.motorOcrAtivo)
        assertEquals("ChatTTS", resultado.motorTtsAtivo)
        assertEquals("Zipformer-ZH-Streaming", resultado.motorSttAtivo)
        assertEquals("alt+q", resultado.atalhoEscanear)
        assertEquals("alt+w", resultado.atalhoPopupTodos)
        assertEquals("alt+e", resultado.atalhoMarcarEstudo)
        assertEquals("alt+r", resultado.atalhoAlternarPopupHover)
        assertEquals(2, resultado.monitorAlvo)
        assertEquals(8, resultado.threadsCpuOcr)
        assertEquals("pt-BR", resultado.idiomaTraducao)
        assertEquals(0.75, resultado.confiancaMinimaOcr, 0.001)
        assertEquals(QUESTOES_REVISAO_MAX, resultado.revisaoQuantidadeQuestoes)
    }


    @Test
    fun atualizarConfigNoViewModelPreservaCamposDesktopEhSalva() = runTest {
        val ponteFalsa = PonteConfiguracoesFalsa(
            configInicial = Config(
                motorOcrAtivo = "Tesseract",
                motorTtsAtivo = "Kokoro-82M",
                motorSttAtivo = "Paraformer-ZH",
                atalhoEscanear = "ctrl+alt+z",
                idiomaTraducao = "en",
            ),
        )
        val viewModel = ConfiguracoesViewModel(
            nucleoPonte = ponteFalsa,
            carregarAutomaticamente = false,
        )

        viewModel.CarregarDadosIniciais()
        advanceUntilIdle()

        viewModel.AtualizarConfig { atual ->
            atual.copy(
                idiomaTraducao = "pt-BR",
                motorOcrAtivo = "sobrescrito",
                motorTtsAtivo = "sobrescrito",
                motorSttAtivo = "sobrescrito",
            )
        }
        advanceUntilIdle()

        val salva = ponteFalsa.ultimaConfigSalva!!
        assertEquals("pt-BR", salva.idiomaTraducao)
        assertEquals("Tesseract", salva.motorOcrAtivo)
        assertEquals("Kokoro-82M", salva.motorTtsAtivo)
        assertEquals("Paraformer-ZH", salva.motorSttAtivo)
        assertEquals("ctrl+alt+z", salva.atalhoEscanear)
    }


    @Test
    fun falhaAoObterConfigExpoeEstadoDeErroExplicito() = runTest {
        val ponteFalsa = PonteConfiguracoesFalsa(
            erroAoObterConfig = IllegalStateException("Biblioteca nativa ausente"),
        )
        val viewModel = ConfiguracoesViewModel(
            nucleoPonte = ponteFalsa,
            carregarAutomaticamente = false,
        )

        viewModel.CarregarDadosIniciais()
        advanceUntilIdle()

        val carga = viewModel.uiState.value.estadoCarga
        assertTrue(carga is EstadoCarregamento.Erro)
        assertEquals("Biblioteca nativa ausente", (carga as EstadoCarregamento.Erro).mensagem)
    }
}

private class PonteConfiguracoesFalsa(
    private var configInicial: Config = Config(),
    private val erroAoObterConfig: Throwable? = null,
) : NucleoPonte {
    var ultimaConfigSalva: Config? = null

    override suspend fun iniciar(pastaDados: String, aoAbrirNavegador: (String) -> Unit) = Unit
    override suspend fun encerrar() = Unit
    override fun definirCapacidadesAudio(temTts: Boolean, temStt: Boolean) = Unit
    override suspend fun registrarImagensDisponiveisJson(palavrasJson: String) = Unit

    override suspend fun obterConfig(): Config {
        erroAoObterConfig?.let { throw it }
        return configInicial
    }

    override suspend fun salvarConfig(config: Config) {
        ultimaConfigSalva = config
        configInicial = config
    }

    override suspend fun processarOcr(resultados: List<ResultadoOcr>) = ResultadoProcessamentoOcr()
    override suspend fun traduzirLinhas(linhas: List<LinhaTraduzida>) = linhas
    override suspend fun resumirTelaGemini(linhas: List<LinhaTraduzida>, imagemPng: ByteArray) = ""
    override suspend fun traduzirLinhasGemini(linhas: List<LinhaTraduzida>) = linhas
    override suspend fun obterCotaTraducao() = InfoCotaTraducao()
    override suspend fun obterCotaGemini() = InfoCotaGemini()
    override suspend fun buscarPalavra(palavra: String): List<EntradaDicionario> = emptyList()
    override suspend fun buscarNoDicionarioGeral(termo: String): List<FlashcardCard> = emptyList()
    override suspend fun buscarPorPinyin(pinyin: String): List<String> = emptyList()
    override suspend fun avaliarTipoHanzi(hanzi: String) = ""
    override suspend fun obterInformacaoExpansao(palavra: String) = InformacaoExpansao()
    override suspend fun decomporCaractere(caractere: String): DecomposicaoHanzi? = null
    override suspend fun buscarCaracteresCompostosPor(caractere: String): List<String> = emptyList()
    override suspend fun caractereCompleto(abreviacao: String) = ""
    override suspend fun obterTotalHanzisDicionario() = 0
    override suspend fun converterTexto(texto: String, tipo: String) = texto
    override suspend fun segmentarTexto(texto: String): List<String> = emptyList()
    override suspend fun adicionarVocab(hanzi: String, status: String) = Unit
    override suspend fun removerVocab(hanzi: String) = Unit
    override suspend fun obterVocab(): List<Vocab> = emptyList()
    override suspend fun marcarVistoSilencioso(hanzi: String) = Unit
    override suspend fun obterSugestoesEstudoOcr(): List<Vocab> = emptyList()
    override suspend fun ocultarSugestoesEstudoOcr(hanzis: List<String>) = Unit
    override suspend fun obterRecomendacoesBaralho(forcarNovo: Boolean): List<RecomendacaoBaralho> = emptyList()
    override suspend fun virarCartaBaralho(hanzi: String, revelada: Boolean) = Unit
    override suspend fun obterDadosEscritaHanzi(caractere: String) = ""
    override suspend fun obterQuestoesRevisao(modo: String, quantidade: Int): List<QuestaoRevisao> = emptyList()
    override suspend fun obterPrimeiraQuestaoRevisao(modo: String) = QuestaoRevisao()
    override suspend fun obterQuestoesRevisaoComPrimeira(modo: String, quantidade: Int, primeira: QuestaoRevisao): List<QuestaoRevisao> = emptyList()
    override suspend fun decomporTextoRevisao(texto: String): List<PalavraRevisao> = emptyList()
    override suspend fun obterFocoRevisao(): List<ItemFocoRevisao> = emptyList()
    override suspend fun adicionarHanziFoco(texto: String) = Unit
    override suspend fun removerHanziFoco(texto: String) = Unit
    override suspend fun registrarRespostaRevisao(hanzi: String, categoria: String, acertou: Boolean) = Unit
    override suspend fun registrarRespostaFrase(palavras: List<PalavraRevisao>, categorias: List<String>, acertou: Boolean) = Unit
    override suspend fun obterEstatisticasPalavra(hanzi: String): Map<String, Int> = emptyMap()
    override suspend fun obterSugestoesAprendidoLote(palavras: List<String>, modos: List<String>): List<Vocab> = emptyList()
    override suspend fun obterProgressoRevisaoPalavras(palavras: List<String>) = ProgressoRevisaoPalavras()
    override suspend fun obterArvoreJornada() = Arvore()
    override suspend fun obterProgressoJornada(): Map<String, Int> = emptyMap()
    override suspend fun obterQuestoesJornada(nivelId: String, revIndex: Int): List<QuestaoRevisao> = emptyList()
    override suspend fun obterPrimeiraQuestaoJornada(nivelId: String, revIndex: Int) = QuestaoRevisao()
    override suspend fun obterQuestoesJornadaComPrimeira(nivelId: String, revIndex: Int, primeira: QuestaoRevisao): List<QuestaoRevisao> = emptyList()
    override suspend fun registrarRevisaoJornadaConcluida(nivelId: String, revIndex: Int) = Unit
    override suspend fun gerarFrasesComIA(quantidade: Int) = 0
    override suspend fun obterFrasesIA(): List<FraseUsuario> = emptyList()
    override suspend fun descartarFraseIA(chines: String) = false
    override suspend fun gerarPerguntasCompreensaoComIA(quantidade: Int) = 0
    override suspend fun obterPerguntasCompreensaoIA(): List<PerguntaCompreensaoUsuario> = emptyList()
    override suspend fun descartarPerguntaCompreensaoIA(contexto: String) = false
    override suspend fun obterInfoNuvem() = Info()
    override suspend fun conectarNuvem() = Info()
    override suspend fun resolverConflitoNuvem(escolha: String) = Info()
    override suspend fun sincronizarNuvem() = Info()
    override suspend fun desconectarNuvem() = Info()
    override suspend fun obterUsoArmazenamento(): List<ItemArmazenamento> = emptyList()
    override suspend fun limparArmazenamento(chave: String) = Unit
    override suspend fun obterNotasVersaoNaoVistas(): List<Nota> = emptyList()
    override suspend fun marcarNotasVersaoVistas(ids: List<String>) = Unit
    override suspend fun obterNotasVersao(): List<Nota> = emptyList()
}
