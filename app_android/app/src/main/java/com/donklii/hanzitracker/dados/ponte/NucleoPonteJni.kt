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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Proxy

private const val CLASSE_PONTE_ANDROID = "ponteandroid.Ponteandroid"
private const val CLASSE_PONTE = "ponteandroid.Ponte"
private const val CLASSE_CALLBACK_NAVEGADOR = "ponteandroid.CallbackNavegador"
private const val MENSAGEM_AAR_AUSENTE =
    "Biblioteca nativa nucleo.aar ausente — gere-a com builds/build_nucleo_android.ps1"

class NucleoPonteJni : NucleoPonte {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    @Volatile
    private var classePonte: Class<*>? = null

    @Volatile
    private var instanciaPonte: Any? = null

    @Volatile
    private var capacidadesAudioPendentes: Pair<Boolean, Boolean>? = null



    // ----- Ciclo de Vida e Configuração -----
    override suspend fun iniciar(pastaDados: String, aoAbrirNavegador: (String) -> Unit) {
        withContext(Dispatchers.IO) {
            if (instanciaPonte != null) return@withContext

            val classeModulo = carregarClasseNativa(CLASSE_PONTE_ANDROID)
            val classePonteLocal = carregarClasseNativa(CLASSE_PONTE)
            val classeCallback = carregarClasseNativa(CLASSE_CALLBACK_NAVEGADOR)

            val proxyCallback = criarProxyNavegador(classeCallback, aoAbrirNavegador)
            val metodoIniciar = classeModulo.getMethod(
                "iniciar",
                String::class.java,
                classeCallback,
            )

            val novaInstancia = invocarMetodo(metodoIniciar, null, pastaDados, proxyCallback)
                ?: throw IllegalStateException("Ponteandroid.iniciar retornou instância nula")

            classePonte = classePonteLocal
            instanciaPonte = novaInstancia

            capacidadesAudioPendentes?.let { (temTts, temStt) ->
                aplicarCapacidadesAudio(temTts, temStt)
            }
        }
    }


    override suspend fun encerrar() {
        withContext(Dispatchers.IO) {
            val instancia = instanciaPonte ?: return@withContext
            val classe = classePonte ?: return@withContext

            try {
                val metodo = classe.getMethod("encerrar")
                invocarMetodo(metodo, instancia)
            } finally {
                instanciaPonte = null
            }
        }
    }


    override fun definirCapacidadesAudio(temTts: Boolean, temStt: Boolean) {
        capacidadesAudioPendentes = temTts to temStt
        if (instanciaPonte == null) return

        aplicarCapacidadesAudio(temTts, temStt)
    }


    override suspend fun registrarImagensDisponiveisJson(palavrasJson: String) {
        chamarSemRetorno(
            "registrarImagensDisponiveisJson",
            arrayOf(String::class.java),
            palavrasJson,
        )
    }


    override suspend fun obterConfig(): Config =
        chamarObjeto("obterConfigJson", emptyArray())


    override suspend fun salvarConfig(config: Config) {
        chamarSemRetorno(
            "salvarConfigJson",
            arrayOf(String::class.java),
            json.encodeToString(config),
        )
    }



    // ----- OCR, Tradução e Gemini -----
    override suspend fun processarOcr(resultados: List<ResultadoOcr>): ResultadoProcessamentoOcr =
        chamarObjeto(
            "processarOcrJson",
            arrayOf(String::class.java),
            json.encodeToString(resultados),
        )


    override suspend fun traduzirLinhas(linhas: List<LinhaTraduzida>): List<LinhaTraduzida> =
        chamarLista(
            "traduzirLinhasJson",
            arrayOf(String::class.java),
            json.encodeToString(linhas),
        )


    override suspend fun resumirTelaGemini(
        linhas: List<LinhaTraduzida>,
        imagemPng: ByteArray,
    ): String =
        chamarString(
            "resumirTelaGemini",
            arrayOf(String::class.java, ByteArray::class.java),
            json.encodeToString(linhas),
            imagemPng,
        )


    override suspend fun traduzirLinhasGemini(
        linhas: List<LinhaTraduzida>,
    ): List<LinhaTraduzida> =
        chamarLista(
            "traduzirLinhasGeminiJson",
            arrayOf(String::class.java),
            json.encodeToString(linhas),
        )


    override suspend fun obterCotaTraducao(): InfoCotaTraducao =
        chamarObjeto("obterCotaTraducaoJson", emptyArray())


    override suspend fun obterCotaGemini(): InfoCotaGemini =
        chamarObjeto("obterCotaGeminiJson", emptyArray())



    // ----- Dicionário, Busca e Vocabulário -----
    override suspend fun buscarPalavra(palavra: String): List<EntradaDicionario> =
        chamarLista("buscarPalavraJson", arrayOf(String::class.java), palavra)


    override suspend fun buscarNoDicionarioGeral(termo: String): List<FlashcardCard> =
        chamarLista("buscarNoDicionarioGeralJson", arrayOf(String::class.java), termo)


    override suspend fun buscarPorPinyin(pinyin: String): List<String> =
        chamarLista("buscarPorPinyinJson", arrayOf(String::class.java), pinyin)


    override suspend fun avaliarTipoHanzi(hanzi: String): String =
        chamarString("avaliarTipoHanzi", arrayOf(String::class.java), hanzi)


    override suspend fun obterInformacaoExpansao(palavra: String): InformacaoExpansao =
        chamarObjeto("obterInformacaoExpansaoJson", arrayOf(String::class.java), palavra)


    override suspend fun decomporCaractere(caractere: String): DecomposicaoHanzi? =
        chamarObjetoNulo("decomporCaractereJson", arrayOf(String::class.java), caractere)


    override suspend fun buscarCaracteresCompostosPor(caractere: String): List<String> =
        chamarLista("buscarCaracteresCompostosPorJson", arrayOf(String::class.java), caractere)


    override suspend fun caractereCompleto(abreviacao: String): String =
        chamarString("caractereCompleto", arrayOf(String::class.java), abreviacao)


    override suspend fun obterTotalHanzisDicionario(): Int =
        chamarInt("obterTotalHanzisDicionario", emptyArray())


    override suspend fun converterTexto(texto: String, tipo: String): String =
        chamarString(
            "converterTexto",
            arrayOf(String::class.java, String::class.java),
            texto,
            tipo,
        )


    override suspend fun segmentarTexto(texto: String): List<String> =
        chamarLista("segmentarTextoJson", arrayOf(String::class.java), texto)


    override suspend fun adicionarVocab(hanzi: String, status: String) {
        chamarSemRetorno(
            "adicionarVocab",
            arrayOf(String::class.java, String::class.java),
            hanzi,
            status,
        )
    }


    override suspend fun removerVocab(hanzi: String) {
        chamarSemRetorno("removerVocab", arrayOf(String::class.java), hanzi)
    }


    override suspend fun obterVocab(): List<Vocab> =
        chamarLista("obterVocabJson", emptyArray())


    override suspend fun marcarVistoSilencioso(hanzi: String) {
        chamarSemRetorno("marcarVistoSilencioso", arrayOf(String::class.java), hanzi)
    }


    override suspend fun obterSugestoesEstudoOcr(): List<Vocab> =
        chamarLista("obterSugestoesEstudoOcrJson", emptyArray())


    override suspend fun ocultarSugestoesEstudoOcr(hanzis: List<String>) {
        chamarSemRetorno(
            "ocultarSugestoesEstudoOcrJson",
            arrayOf(String::class.java),
            json.encodeToString(hanzis),
        )
    }


    override suspend fun obterRecomendacoesBaralho(forcarNovo: Boolean): List<RecomendacaoBaralho> =
        chamarLista(
            "obterRecomendacoesBaralhoJson",
            arrayOf(Boolean::class.javaPrimitiveType!!),
            forcarNovo,
        )


    override suspend fun virarCartaBaralho(hanzi: String, revelada: Boolean) {
        chamarSemRetorno(
            "virarCartaBaralho",
            arrayOf(String::class.java, Boolean::class.javaPrimitiveType!!),
            hanzi,
            revelada,
        )
    }



    // ----- Revisão, Jornada e IA -----
    override suspend fun obterDadosEscritaHanzi(caractere: String): String =
        chamarString("obterDadosEscritaHanzi", arrayOf(String::class.java), caractere)


    override suspend fun obterQuestoesRevisao(modo: String, quantidade: Int): List<QuestaoRevisao> =
        chamarLista(
            "obterQuestoesRevisaoJson",
            arrayOf(String::class.java, Long::class.javaPrimitiveType!!),
            modo,
            quantidade.toLong(),
        )


    override suspend fun obterPrimeiraQuestaoRevisao(modo: String): QuestaoRevisao =
        chamarObjeto("obterPrimeiraQuestaoRevisaoJson", arrayOf(String::class.java), modo)


    override suspend fun obterQuestoesRevisaoComPrimeira(
        modo: String,
        quantidade: Int,
        primeira: QuestaoRevisao,
    ): List<QuestaoRevisao> =
        chamarLista(
            "obterQuestoesRevisaoComPrimeiraJson",
            arrayOf(
                String::class.java,
                Long::class.javaPrimitiveType!!,
                String::class.java,
            ),
            modo,
            quantidade.toLong(),
            json.encodeToString(primeira),
        )


    override suspend fun decomporTextoRevisao(texto: String): List<PalavraRevisao> =
        chamarLista("decomporTextoRevisaoJson", arrayOf(String::class.java), texto)


    override suspend fun obterFocoRevisao(): List<ItemFocoRevisao> =
        chamarLista("obterFocoRevisaoJson", emptyArray())


    override suspend fun adicionarHanziFoco(texto: String) {
        chamarSemRetorno("adicionarHanziFoco", arrayOf(String::class.java), texto)
    }


    override suspend fun removerHanziFoco(texto: String) {
        chamarSemRetorno("removerHanziFoco", arrayOf(String::class.java), texto)
    }


    override suspend fun registrarRespostaRevisao(
        hanzi: String,
        categoria: String,
        acertou: Boolean,
    ) {
        chamarSemRetorno(
            "registrarRespostaRevisao",
            arrayOf(
                String::class.java,
                String::class.java,
                Boolean::class.javaPrimitiveType!!,
            ),
            hanzi,
            categoria,
            acertou,
        )
    }


    override suspend fun registrarRespostaFrase(
        palavras: List<PalavraRevisao>,
        categorias: List<String>,
        acertou: Boolean,
    ) {
        chamarSemRetorno(
            "registrarRespostaFraseJson",
            arrayOf(
                String::class.java,
                String::class.java,
                Boolean::class.javaPrimitiveType!!,
            ),
            json.encodeToString(palavras),
            json.encodeToString(categorias),
            acertou,
        )
    }


    override suspend fun obterEstatisticasPalavra(hanzi: String): Map<String, Int> =
        chamarMapa("obterEstatisticasPalavraJson", arrayOf(String::class.java), hanzi)


    override suspend fun obterSugestoesAprendidoLote(
        palavras: List<String>,
        modos: List<String>,
    ): List<Vocab> =
        chamarLista(
            "obterSugestoesAprendidoLoteJson",
            arrayOf(String::class.java, String::class.java),
            json.encodeToString(palavras),
            json.encodeToString(modos),
        )


    override suspend fun obterProgressoRevisaoPalavras(
        palavras: List<String>,
    ): ProgressoRevisaoPalavras =
        chamarObjeto(
            "obterProgressoRevisaoPalavrasJson",
            arrayOf(String::class.java),
            json.encodeToString(palavras),
        )


    override suspend fun obterArvoreJornada(): Arvore =
        chamarObjeto("obterArvoreJornadaJson", emptyArray())


    override suspend fun obterProgressoJornada(): Map<String, Int> =
        chamarMapa("obterProgressoJornadaJson", emptyArray())


    override suspend fun obterQuestoesJornada(
        nivelId: String,
        revIndex: Int,
    ): List<QuestaoRevisao> =
        chamarLista(
            "obterQuestoesJornadaJson",
            arrayOf(String::class.java, Long::class.javaPrimitiveType!!),
            nivelId,
            revIndex.toLong(),
        )


    override suspend fun obterPrimeiraQuestaoJornada(
        nivelId: String,
        revIndex: Int,
    ): QuestaoRevisao =
        chamarObjeto(
            "obterPrimeiraQuestaoJornadaJson",
            arrayOf(String::class.java, Long::class.javaPrimitiveType!!),
            nivelId,
            revIndex.toLong(),
        )


    override suspend fun obterQuestoesJornadaComPrimeira(
        nivelId: String,
        revIndex: Int,
        primeira: QuestaoRevisao,
    ): List<QuestaoRevisao> =
        chamarLista(
            "obterQuestoesJornadaComPrimeiraJson",
            arrayOf(
                String::class.java,
                Long::class.javaPrimitiveType!!,
                String::class.java,
            ),
            nivelId,
            revIndex.toLong(),
            json.encodeToString(primeira),
        )


    override suspend fun registrarRevisaoJornadaConcluida(nivelId: String, revIndex: Int) {
        chamarSemRetorno(
            "registrarRevisaoJornadaConcluida",
            arrayOf(String::class.java, Long::class.javaPrimitiveType!!),
            nivelId,
            revIndex.toLong(),
        )
    }


    override suspend fun gerarFrasesComIA(quantidade: Int): Int =
        chamarInt(
            "gerarFrasesComIA",
            arrayOf(Long::class.javaPrimitiveType!!),
            quantidade.toLong(),
        )


    override suspend fun obterFrasesIA(): List<FraseUsuario> =
        chamarLista("obterFrasesIAJson", emptyArray())


    override suspend fun descartarFraseIA(chines: String): Boolean =
        chamarBooleano("descartarFraseIA", arrayOf(String::class.java), chines)


    override suspend fun gerarPerguntasCompreensaoComIA(quantidade: Int): Int =
        chamarInt(
            "gerarPerguntasCompreensaoComIA",
            arrayOf(Long::class.javaPrimitiveType!!),
            quantidade.toLong(),
        )


    override suspend fun obterPerguntasCompreensaoIA(): List<PerguntaCompreensaoUsuario> =
        chamarLista("obterPerguntasCompreensaoIAJson", emptyArray())


    override suspend fun descartarPerguntaCompreensaoIA(contexto: String): Boolean =
        chamarBooleano("descartarPerguntaCompreensaoIA", arrayOf(String::class.java), contexto)



    // ----- Nuvem, Armazenamento e Notas de Versão -----
    override suspend fun obterInfoNuvem(): Info =
        chamarObjeto("obterInfoNuvemJson", emptyArray())


    override suspend fun conectarNuvem(): Info =
        chamarObjeto("conectarNuvemJson", emptyArray())


    override suspend fun resolverConflitoNuvem(escolha: String): Info =
        chamarObjeto("resolverConflitoNuvemJson", arrayOf(String::class.java), escolha)


    override suspend fun sincronizarNuvem(): Info =
        chamarObjeto("sincronizarNuvemJson", emptyArray())


    override suspend fun desconectarNuvem(): Info =
        chamarObjeto("desconectarNuvemJson", emptyArray())


    override suspend fun obterUsoArmazenamento(): List<ItemArmazenamento> =
        chamarLista("obterUsoArmazenamentoJson", emptyArray())


    override suspend fun limparArmazenamento(chave: String) {
        chamarSemRetorno("limparArmazenamento", arrayOf(String::class.java), chave)
    }


    override suspend fun obterNotasVersaoNaoVistas(): List<Nota> =
        chamarLista("obterNotasVersaoNaoVistasJson", emptyArray())


    override suspend fun marcarNotasVersaoVistas(ids: List<String>) {
        chamarSemRetorno(
            "marcarNotasVersaoVistasJson",
            arrayOf(String::class.java),
            json.encodeToString(ids),
        )
    }


    override suspend fun obterNotasVersao(): List<Nota> =
        chamarLista("obterNotasVersaoJson", emptyArray())



    // ----- Helpers de Reflexão JNI -----
    private fun carregarClasseNativa(nomeClasse: String): Class<*> =
        try {
            Class.forName(nomeClasse)
        } catch (erro: ClassNotFoundException) {
            throw IllegalStateException(MENSAGEM_AAR_AUSENTE, erro)
        }


    private fun garantirAtiva(): Pair<Class<*>, Any> {
        val classe = classePonte
        val instancia = instanciaPonte
        if (classe != null && instancia != null) return classe to instancia

        carregarClasseNativa(CLASSE_PONTE_ANDROID)
        throw IllegalStateException("Ponte do núcleo ainda não foi inicializada")
    }


    private fun aplicarCapacidadesAudio(temTts: Boolean, temStt: Boolean) {
        val (classe, instancia) = garantirAtiva()
        val metodo = classe.getMethod(
            "definirCapacidadesAudio",
            Boolean::class.javaPrimitiveType,
            Boolean::class.javaPrimitiveType,
        )
        invocarMetodo(metodo, instancia, temTts, temStt)
    }


    private fun criarProxyNavegador(
        classeCallback: Class<*>,
        aoAbrirNavegador: (String) -> Unit,
    ): Any =
        Proxy.newProxyInstance(
            classeCallback.classLoader,
            arrayOf(classeCallback),
        ) { proxy, metodo, args ->
            when (metodo.name) {
                "abrirUrl" -> {
                    val url = args?.firstOrNull() as? String
                    if (!url.isNullOrBlank()) aoAbrirNavegador(url)
                    null
                }
                "toString" -> "CallbackNavegadorProxy"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args?.firstOrNull()
                else -> null
            }
        }


    private suspend fun chamarSemRetorno(
        nomeMetodo: String,
        tipos: Array<Class<*>>,
        vararg args: Any?,
    ) {
        withContext(Dispatchers.IO) {
            val (classe, instancia) = garantirAtiva()
            val metodo = classe.getMethod(nomeMetodo, *tipos)
            invocarMetodo(metodo, instancia, *args)
        }
    }


    private suspend fun chamarString(
        nomeMetodo: String,
        tipos: Array<Class<*>>,
        vararg args: Any?,
    ): String =
        withContext(Dispatchers.IO) {
            val (classe, instancia) = garantirAtiva()
            val metodo = classe.getMethod(nomeMetodo, *tipos)
            (invocarMetodo(metodo, instancia, *args) as? String).orEmpty()
        }


    private suspend fun chamarInt(
        nomeMetodo: String,
        tipos: Array<Class<*>>,
        vararg args: Any?,
    ): Int =
        withContext(Dispatchers.IO) {
            val (classe, instancia) = garantirAtiva()
            val metodo = classe.getMethod(nomeMetodo, *tipos)
            val resultado = invocarMetodo(metodo, instancia, *args) as? Number
                ?: throw IllegalStateException("Retorno numérico esperado em $nomeMetodo")

            resultado.toInt()
        }


    private suspend fun chamarBooleano(
        nomeMetodo: String,
        tipos: Array<Class<*>>,
        vararg args: Any?,
    ): Boolean =
        withContext(Dispatchers.IO) {
            val (classe, instancia) = garantirAtiva()
            val metodo = classe.getMethod(nomeMetodo, *tipos)
            (invocarMetodo(metodo, instancia, *args) as? Boolean) ?: false
        }


    private suspend inline fun <reified T> chamarObjeto(
        nomeMetodo: String,
        tipos: Array<Class<*>>,
        vararg args: Any?,
    ): T {
        val texto = chamarString(nomeMetodo, tipos, *args)
        return json.decodeFromString<T>(texto)
    }


    private suspend inline fun <reified T> chamarObjetoNulo(
        nomeMetodo: String,
        tipos: Array<Class<*>>,
        vararg args: Any?,
    ): T? {
        val texto = chamarString(nomeMetodo, tipos, *args).trim()
        if (texto.isEmpty() || texto == "null") return null

        return json.decodeFromString<T>(texto)
    }


    private suspend inline fun <reified T> chamarLista(
        nomeMetodo: String,
        tipos: Array<Class<*>>,
        vararg args: Any?,
    ): List<T> {
        val texto = chamarString(nomeMetodo, tipos, *args).trim()
        if (texto.isEmpty() || texto == "null") return emptyList()

        return json.decodeFromString<List<T>>(texto)
    }


    private suspend inline fun <reified K, reified V> chamarMapa(
        nomeMetodo: String,
        tipos: Array<Class<*>>,
        vararg args: Any?,
    ): Map<K, V> {
        val texto = chamarString(nomeMetodo, tipos, *args).trim()
        if (texto.isEmpty() || texto == "null") return emptyMap()

        return json.decodeFromString<Map<K, V>>(texto)
    }


    private fun invocarMetodo(
        metodo: java.lang.reflect.Method,
        instancia: Any?,
        vararg args: Any?,
    ): Any? =
        try {
            metodo.invoke(instancia, *args)
        } catch (erro: InvocationTargetException) {
            throw erro.cause ?: erro
        }
}
