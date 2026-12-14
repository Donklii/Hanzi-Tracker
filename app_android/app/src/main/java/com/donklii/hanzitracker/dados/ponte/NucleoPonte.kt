package com.donklii.hanzitracker.dados.ponte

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

interface NucleoPonte {

    // ----- Ciclo de Vida e Configuração -----
    suspend fun iniciar(pastaDados: String, aoAbrirNavegador: (String) -> Unit)
    suspend fun encerrar()
    fun definirCapacidadesAudio(temTts: Boolean, temStt: Boolean)
    suspend fun registrarImagensDisponiveisJson(palavrasJson: String)
    suspend fun obterConfig(): Config
    suspend fun salvarConfig(config: Config)

    // ----- OCR, Tradução e Gemini -----
    suspend fun processarOcr(resultados: List<ResultadoOcr>): ResultadoProcessamentoOcr
    suspend fun traduzirLinhas(linhas: List<LinhaTraduzida>): List<LinhaTraduzida>
    suspend fun resumirTelaGemini(linhas: List<LinhaTraduzida>, imagemPng: ByteArray): String
    suspend fun traduzirLinhasGemini(linhas: List<LinhaTraduzida>): List<LinhaTraduzida>
    suspend fun obterCotaTraducao(): InfoCotaTraducao
    suspend fun obterCotaGemini(): InfoCotaGemini

    // ----- Dicionário, Busca e Vocabulário -----
    suspend fun buscarPalavra(palavra: String): List<EntradaDicionario>
    suspend fun buscarNoDicionarioGeral(termo: String): List<FlashcardCard>
    suspend fun buscarPorPinyin(pinyin: String): List<String>
    suspend fun avaliarTipoHanzi(hanzi: String): String
    suspend fun obterInformacaoExpansao(palavra: String): InformacaoExpansao
    suspend fun decomporCaractere(caractere: String): DecomposicaoHanzi?
    suspend fun buscarCaracteresCompostosPor(caractere: String): List<String>
    suspend fun caractereCompleto(abreviacao: String): String
    suspend fun obterTotalHanzisDicionario(): Int
    suspend fun converterTexto(texto: String, tipo: String): String
    suspend fun segmentarTexto(texto: String): List<String>
    suspend fun adicionarVocab(hanzi: String, status: String)
    suspend fun removerVocab(hanzi: String)
    suspend fun obterVocab(): List<Vocab>
    suspend fun marcarVistoSilencioso(hanzi: String)
    suspend fun obterSugestoesEstudoOcr(): List<Vocab>
    suspend fun ocultarSugestoesEstudoOcr(hanzis: List<String>)
    suspend fun obterRecomendacoesBaralho(forcarNovo: Boolean): List<RecomendacaoBaralho>
    suspend fun virarCartaBaralho(hanzi: String, revelada: Boolean)

    // ----- Revisão, Jornada e IA -----
    suspend fun obterDadosEscritaHanzi(caractere: String): String
    suspend fun obterQuestoesRevisao(modo: String, quantidade: Int): List<QuestaoRevisao>
    suspend fun obterPrimeiraQuestaoRevisao(modo: String): QuestaoRevisao
    suspend fun obterQuestoesRevisaoComPrimeira(
        modo: String,
        quantidade: Int,
        primeira: QuestaoRevisao,
    ): List<QuestaoRevisao>
    suspend fun decomporTextoRevisao(texto: String): List<PalavraRevisao>
    suspend fun obterFocoRevisao(): List<ItemFocoRevisao>
    suspend fun adicionarHanziFoco(texto: String)
    suspend fun removerHanziFoco(texto: String)
    suspend fun registrarRespostaRevisao(hanzi: String, categoria: String, acertou: Boolean)
    suspend fun registrarRespostaFrase(
        palavras: List<PalavraRevisao>,
        categorias: List<String>,
        acertou: Boolean,
    )
    suspend fun obterEstatisticasPalavra(hanzi: String): Map<String, Int>
    suspend fun obterSugestoesAprendidoLote(
        palavras: List<String>,
        modos: List<String>,
    ): List<Vocab>
    suspend fun obterProgressoRevisaoPalavras(palavras: List<String>): ProgressoRevisaoPalavras
    suspend fun obterArvoreJornada(): Arvore
    suspend fun obterProgressoJornada(): Map<String, Int>
    suspend fun obterQuestoesJornada(nivelId: String, revIndex: Int): List<QuestaoRevisao>
    suspend fun obterPrimeiraQuestaoJornada(nivelId: String, revIndex: Int): QuestaoRevisao
    suspend fun obterQuestoesJornadaComPrimeira(
        nivelId: String,
        revIndex: Int,
        primeira: QuestaoRevisao,
    ): List<QuestaoRevisao>
    suspend fun registrarRevisaoJornadaConcluida(nivelId: String, revIndex: Int)
    suspend fun gerarFrasesComIA(quantidade: Int): Int
    suspend fun obterFrasesIA(): List<FraseUsuario>
    suspend fun descartarFraseIA(chines: String): Boolean
    suspend fun gerarPerguntasCompreensaoComIA(quantidade: Int): Int
    suspend fun obterPerguntasCompreensaoIA(): List<PerguntaCompreensaoUsuario>
    suspend fun descartarPerguntaCompreensaoIA(contexto: String): Boolean

    // ----- Nuvem, Armazenamento e Notas de Versão -----
    suspend fun obterInfoNuvem(): Info
    suspend fun conectarNuvem(): Info
    suspend fun resolverConflitoNuvem(escolha: String): Info
    suspend fun sincronizarNuvem(): Info
    suspend fun desconectarNuvem(): Info
    suspend fun obterUsoArmazenamento(): List<ItemArmazenamento>
    suspend fun limparArmazenamento(chave: String)
    suspend fun obterNotasVersaoNaoVistas(): List<Nota>
    suspend fun marcarNotasVersaoVistas(ids: List<String>)
    suspend fun obterNotasVersao(): List<Nota>
}
