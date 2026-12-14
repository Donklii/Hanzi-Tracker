package com.donklii.hanzitracker.estudos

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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EstudosViewModelTest {

    private val despachante = StandardTestDispatcher()

    @Before
    fun ConfigurarMain() {
        Dispatchers.setMain(despachante)
    }

    @After
    fun RestaurarMain() {
        Dispatchers.resetMain()
    }


    // ----- Contagem e Filtragem -----
    @Test
    fun FiltrarOrdenarVocabs_SeparaAbasEhOrdenaPorRanking() {
        val amostra = listOf(
            Vocab(id = 1, hanzi = "水", pinyin = "shui3", significado = "água", status = "estudo", posicaoRanking = 40, vezesVistaOcr = 2),
            Vocab(id = 2, hanzi = "火", pinyin = "huo3", significado = "fogo", status = "estudo", posicaoRanking = 12, vezesVistaOcr = 8),
            Vocab(id = 3, hanzi = "山", pinyin = "shan1", significado = "montanha", status = "aprendido", posicaoRanking = 20, vezesVistaOcr = 5),
            Vocab(id = 4, hanzi = "木", pinyin = "mu4", significado = "madeira", status = "visto", posicaoRanking = 55, vezesVistaOcr = 9),
        )

        val contadores = ContarPorAba(amostra)
        assertEquals(2, contadores.emEstudo)
        assertEquals(1, contadores.aprendidas)
        assertEquals(1, contadores.jaVistas)
        assertEquals(4, contadores.totalDescobertas)

        val ordenadosPorRanking = FiltrarOrdenarVocabs(
            vocabs = amostra,
            aba = AbaEstudos.EM_ESTUDO,
            filtroTexto = "",
            ordenacao = OrdenacaoVocab.RANKING,
        )
        assertEquals(listOf("火", "水"), ordenadosPorRanking.map { it.hanzi })

        val filtradosPorSignificado = FiltrarOrdenarVocabs(
            vocabs = amostra,
            aba = AbaEstudos.EM_ESTUDO,
            filtroTexto = "água",
            ordenacao = OrdenacaoVocab.RECENTES,
        )
        assertEquals(listOf("水"), filtradosPorSignificado.map { it.hanzi })
    }


    // ----- Integração ViewModel com NucleoPonte -----
    @Test
    fun CarregarEhVirarCarta_AtualizaContadoresEhPersisteBaralho() = runTest {
        val ponte = PonteEstudosTeste(
            vocabsIniciais = listOf(
                Vocab(id = 1, hanzi = "学", pinyin = "xue2", significado = "estudar", status = "estudo"),
                Vocab(id = 2, hanzi = "书", pinyin = "shu1", significado = "livro", status = "aprendido"),
            ),
            baralhoInicial = listOf(
                RecomendacaoBaralho(hanzi = "心", pinyin = "xin1", significado = "coração", revelada = false),
            ),
        )

        val viewModel = EstudosViewModel(ponte)
        advanceUntilIdle()

        assertEquals(5000, viewModel.estado.value.totalDicionario)
        assertEquals(1, viewModel.estado.value.contadores.emEstudo)
        assertEquals(1, viewModel.estado.value.contadores.aprendidas)
        assertEquals(false, viewModel.estado.value.baralho.first().revelada)

        viewModel.VirarCarta("心")
        advanceUntilIdle()

        assertEquals(true, viewModel.estado.value.baralho.first().revelada)
        assertEquals(Pair("心", true), ponte.ultimaCartaVirada)
    }


    @Test
    fun CarregarComFalha_ExpõeErroSemDadosFalsos() = runTest {
        val ponte = PonteEstudosTeste(falharAoObterVocab = true)

        val viewModel = EstudosViewModel(ponte)
        advanceUntilIdle()

        assertEquals(false, viewModel.estado.value.carregando)
        assertNotNull(viewModel.estado.value.erro)
        assertTrue(viewModel.estado.value.vocabs.isEmpty())
    }
}



// ----- Dublê de Teste para NucleoPonte -----
private class PonteEstudosTeste(
    private val vocabsIniciais: List<Vocab> = emptyList(),
    private val baralhoInicial: List<RecomendacaoBaralho> = emptyList(),
    private val falharAoObterVocab: Boolean = false,
) : NucleoPonte {

    var ultimaCartaVirada: Pair<String, Boolean>? = null

    override suspend fun iniciar(pastaDados: String, aoAbrirNavegador: (String) -> Unit) = Unit
    override suspend fun encerrar() = Unit
    override fun definirCapacidadesAudio(temTts: Boolean, temStt: Boolean) = Unit
    override suspend fun registrarImagensDisponiveisJson(palavrasJson: String) = Unit
    override suspend fun obterConfig(): Config = Config()
    override suspend fun salvarConfig(config: Config) = Unit

    override suspend fun processarOcr(resultados: List<ResultadoOcr>) = ResultadoProcessamentoOcr()
    override suspend fun traduzirLinhas(linhas: List<LinhaTraduzida>) = linhas
    override suspend fun resumirTelaGemini(linhas: List<LinhaTraduzida>, imagemPng: ByteArray): String = ""
    override suspend fun traduzirLinhasGemini(linhas: List<LinhaTraduzida>): List<LinhaTraduzida> = linhas
    override suspend fun obterCotaTraducao() = InfoCotaTraducao()
    override suspend fun obterCotaGemini() = InfoCotaGemini()

    override suspend fun buscarPalavra(palavra: String): List<EntradaDicionario> = emptyList()
    override suspend fun buscarNoDicionarioGeral(termo: String): List<FlashcardCard> = emptyList()
    override suspend fun buscarPorPinyin(pinyin: String): List<String> = emptyList()
    override suspend fun avaliarTipoHanzi(hanzi: String): String = ""
    override suspend fun obterInformacaoExpansao(palavra: String) = InformacaoExpansao()
    override suspend fun decomporCaractere(caractere: String): DecomposicaoHanzi? = null
    override suspend fun buscarCaracteresCompostosPor(caractere: String): List<String> = emptyList()
    override suspend fun caractereCompleto(abreviacao: String): String = abreviacao
    override suspend fun obterTotalHanzisDicionario(): Int = 5000
    override suspend fun converterTexto(texto: String, tipo: String): String = texto
    override suspend fun segmentarTexto(texto: String): List<String> = emptyList()
    override suspend fun adicionarVocab(hanzi: String, status: String) = Unit
    override suspend fun removerVocab(hanzi: String) = Unit

    override suspend fun obterVocab(): List<Vocab> {
        if (falharAoObterVocab) error("Falha simulada no banco")
        return vocabsIniciais
    }

    override suspend fun marcarVistoSilencioso(hanzi: String) = Unit
    override suspend fun obterSugestoesEstudoOcr(): List<Vocab> = emptyList()
    override suspend fun ocultarSugestoesEstudoOcr(hanzis: List<String>) = Unit

    override suspend fun obterRecomendacoesBaralho(forcarNovo: Boolean): List<RecomendacaoBaralho> =
        baralhoInicial

    override suspend fun virarCartaBaralho(hanzi: String, revelada: Boolean) {
        ultimaCartaVirada = Pair(hanzi, revelada)
    }

    override suspend fun obterDadosEscritaHanzi(caractere: String): String = ""
    override suspend fun obterQuestoesRevisao(modo: String, quantidade: Int): List<QuestaoRevisao> = emptyList()
    override suspend fun obterPrimeiraQuestaoRevisao(modo: String) = QuestaoRevisao()
    override suspend fun obterQuestoesRevisaoComPrimeira(
        modo: String,
        quantidade: Int,
        primeira: QuestaoRevisao,
    ): List<QuestaoRevisao> = emptyList()

    override suspend fun decomporTextoRevisao(texto: String): List<PalavraRevisao> = emptyList()
    override suspend fun obterFocoRevisao(): List<ItemFocoRevisao> = emptyList()
    override suspend fun adicionarHanziFoco(texto: String) = Unit
    override suspend fun removerHanziFoco(texto: String) = Unit
    override suspend fun registrarRespostaRevisao(hanzi: String, categoria: String, acertou: Boolean) = Unit
    override suspend fun registrarRespostaFrase(
        palavras: List<PalavraRevisao>,
        categorias: List<String>,
        acertou: Boolean,
    ) = Unit

    override suspend fun obterEstatisticasPalavra(hanzi: String): Map<String, Int> = emptyMap()
    override suspend fun obterSugestoesAprendidoLote(palavras: List<String>, modos: List<String>): List<Vocab> =
        emptyList()

    override suspend fun obterProgressoRevisaoPalavras(palavras: List<String>) = ProgressoRevisaoPalavras()
    override suspend fun obterArvoreJornada() = Arvore()
    override suspend fun obterProgressoJornada(): Map<String, Int> = emptyMap()
    override suspend fun obterQuestoesJornada(nivelId: String, revIndex: Int): List<QuestaoRevisao> = emptyList()
    override suspend fun obterPrimeiraQuestaoJornada(nivelId: String, revIndex: Int) = QuestaoRevisao()
    override suspend fun obterQuestoesJornadaComPrimeira(
        nivelId: String,
        revIndex: Int,
        primeira: QuestaoRevisao,
    ): List<QuestaoRevisao> = emptyList()

    override suspend fun registrarRevisaoJornadaConcluida(nivelId: String, revIndex: Int) = Unit
    override suspend fun gerarFrasesComIA(quantidade: Int): Int = 0
    override suspend fun obterFrasesIA(): List<FraseUsuario> = emptyList()
    override suspend fun descartarFraseIA(chines: String): Boolean = false
    override suspend fun gerarPerguntasCompreensaoComIA(quantidade: Int): Int = 0
    override suspend fun obterPerguntasCompreensaoIA(): List<PerguntaCompreensaoUsuario> = emptyList()
    override suspend fun descartarPerguntaCompreensaoIA(contexto: String): Boolean = false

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
