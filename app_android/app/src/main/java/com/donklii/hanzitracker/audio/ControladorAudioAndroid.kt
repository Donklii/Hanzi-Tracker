package com.donklii.hanzitracker.audio

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.core.content.ContextCompat
import com.donklii.hanzitracker.comum.ControladorAudio
import com.donklii.hanzitracker.dados.ponte.NucleoPonte
import java.util.Locale

private const val IDIOMA_STT_CHINES = "zh-CN"
private const val TIMEOUT_ESCUTA_MS = 12_000L
private const val LIMITE_CARACTERES_ID_UTTERANCE = 16

class ControladorAudioAndroid(
    private val contextoApp: Context,
    private val nucleoPonte: NucleoPonte,
) : ControladorAudio {

    private val handlerPrincipal = Handler(Looper.getMainLooper())

    @Volatile
    private var tts: TextToSpeech? = null

    @Volatile
    private var ttsPronto = false

    @Volatile
    private var temSimplificado = false

    @Volatile
    private var temTradicional = false

    @Volatile
    private var sttSuportado = SpeechRecognizer.isRecognitionAvailable(contextoApp)

    private var reconhecedor: SpeechRecognizer? = null
    private var escutaAtiva = false
    private var timeoutEscutaRunnable: Runnable? = null

    init {
        nucleoPonte.definirCapacidadesAudio(false, sttSuportado)
        inicializarTts()
    }



    // ----- Controle de TTS -----
    override fun falar(texto: String, tradicional: Boolean) {
        val limpo = texto.trim()
        if (limpo.isEmpty() || !ttsDisponivel()) return

        val instancia = tts ?: return
        val idioma = selecionarIdiomaTts(tradicional) ?: return
        instancia.language = idioma

        val idFala = "hanzi_${System.nanoTime()}_${limpo.take(LIMITE_CARACTERES_ID_UTTERANCE)}"
        instancia.speak(limpo, TextToSpeech.QUEUE_FLUSH, null, idFala)
    }


    override fun pararFala() {
        tts?.stop()
    }


    override fun ttsDisponivel(): Boolean =
        ttsPronto && (temSimplificado || temTradicional)


    private fun inicializarTts() {
        try {
            tts = TextToSpeech(contextoApp.applicationContext) { status ->
                if (status != TextToSpeech.SUCCESS) {
                    ttsPronto = false
                    temSimplificado = false
                    temTradicional = false
                    atualizarCapacidadesNoNucleo()
                    return@TextToSpeech
                }

                val instancia = tts
                temSimplificado = idiomaTtsInstalado(instancia, Locale.SIMPLIFIED_CHINESE)
                temTradicional = idiomaTtsInstalado(instancia, Locale.TRADITIONAL_CHINESE)
                ttsPronto = temSimplificado || temTradicional

                selecionarIdiomaTts(tradicional = false)?.let { instancia?.language = it }
                atualizarCapacidadesNoNucleo()
            }
        } catch (_erro: Exception) {
            ttsPronto = false
            temSimplificado = false
            temTradicional = false
            atualizarCapacidadesNoNucleo()
        }
    }


    private fun idiomaTtsInstalado(instancia: TextToSpeech?, locale: Locale): Boolean {
        if (instancia == null) return false

        val codigo = instancia.isLanguageAvailable(locale)
        return codigo == TextToSpeech.LANG_AVAILABLE ||
            codigo == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
            codigo == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
    }


    private fun selecionarIdiomaTts(tradicional: Boolean): Locale? {
        if (tradicional && temTradicional) return Locale.TRADITIONAL_CHINESE
        if (temSimplificado) return Locale.SIMPLIFIED_CHINESE
        if (temTradicional) return Locale.TRADITIONAL_CHINESE
        return null
    }



    // ----- Controle de STT -----
    override fun escutar(
        onParcial: (String) -> Unit,
        onResultado: (String) -> Unit,
        onErro: (String) -> Unit,
    ) {
        executarNaMain {
            if (!temPermissaoMicrofone()) {
                onErro("Permissão de microfone (RECORD_AUDIO) não concedida.")
                return@executarNaMain
            }
            if (!sttDisponivel()) {
                onErro("Reconhecimento de fala indisponível neste dispositivo.")
                return@executarNaMain
            }

            encerrarReconhecedorAtual()
            iniciarSessaoEscuta(onParcial, onResultado, onErro)
        }
    }


    override fun pararEscuta() {
        executarNaMain {
            cancelarTimeoutEscuta()
            escutaAtiva = false
            runCatching { reconhecedor?.stopListening() }
        }
    }


    override fun sttDisponivel(): Boolean {
        val disponivelAgora = SpeechRecognizer.isRecognitionAvailable(contextoApp)
        if (disponivelAgora != sttSuportado) {
            sttSuportado = disponivelAgora
            atualizarCapacidadesNoNucleo()
        }
        return sttSuportado
    }


    fun temPermissaoMicrofone(): Boolean =
        ContextCompat.checkSelfPermission(
            contextoApp,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED


    fun liberar() {
        pararFala()
        runCatching { tts?.shutdown() }
        tts = null
        ttsPronto = false
        temSimplificado = false
        temTradicional = false

        executarNaMain {
            encerrarReconhecedorAtual()
        }
    }


    private fun iniciarSessaoEscuta(
        onParcial: (String) -> Unit,
        onResultado: (String) -> Unit,
        onErro: (String) -> Unit,
    ) {
        val novoReconhecedor = runCatching {
            SpeechRecognizer.createSpeechRecognizer(contextoApp)
        }.getOrNull()
        if (novoReconhecedor == null) {
            onErro("Não foi possível inicializar o reconhecedor de fala.")
            return
        }

        reconhecedor = novoReconhecedor
        escutaAtiva = true

        novoReconhecedor.setRecognitionListener(
            criarListenerReconhecimento(
                onParcial = onParcial,
                onResultado = onResultado,
                onErro = onErro,
            ),
        )

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, IDIOMA_STT_CHINES)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, IDIOMA_STT_CHINES)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }

        agendarTimeoutEscuta(onErro)
        try {
            novoReconhecedor.startListening(intent)
        } catch (_erro: Exception) {
            cancelarTimeoutEscuta()
            escutaAtiva = false
            encerrarReconhecedorAtual()
            onErro("Falha ao iniciar escuta de voz.")
        }
    }


    private fun criarListenerReconhecimento(
        onParcial: (String) -> Unit,
        onResultado: (String) -> Unit,
        onErro: (String) -> Unit,
    ): RecognitionListener =
        object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                agendarTimeoutEscuta(onErro)
            }

            override fun onBeginningOfSpeech() {
                agendarTimeoutEscuta(onErro)
            }

            override fun onRmsChanged(rmsdB: Float) = Unit

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                if (!escutaAtiva) return

                cancelarTimeoutEscuta()
                escutaAtiva = false
                encerrarReconhecedorAtual()
                onErro(traduzirErroStt(error))
            }

            override fun onResults(results: Bundle?) {
                if (!escutaAtiva) return

                cancelarTimeoutEscuta()
                escutaAtiva = false
                val texto = extrairMelhorTexto(results)
                encerrarReconhecedorAtual()

                if (texto.isBlank()) {
                    onErro("Nenhuma fala reconhecida.")
                    return
                }
                onResultado(texto)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (!escutaAtiva) return

                val parcial = extrairMelhorTexto(partialResults)
                if (parcial.isBlank()) return

                agendarTimeoutEscuta(onErro)
                onParcial(parcial)
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        }


    private fun extrairMelhorTexto(bundle: Bundle?): String {
        val lista = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION) ?: return ""
        return lista.firstOrNull { it.isNotBlank() }?.trim().orEmpty()
    }


    private fun agendarTimeoutEscuta(onErro: (String) -> Unit) {
        cancelarTimeoutEscuta()
        val acaoTimeout = Runnable {
            if (!escutaAtiva) return@Runnable

            escutaAtiva = false
            encerrarReconhecedorAtual()
            onErro("Tempo limite de escuta excedido sem reconhecimento.")
        }
        timeoutEscutaRunnable = acaoTimeout
        handlerPrincipal.postDelayed(acaoTimeout, TIMEOUT_ESCUTA_MS)
    }


    private fun cancelarTimeoutEscuta() {
        timeoutEscutaRunnable?.let { handlerPrincipal.removeCallbacks(it) }
        timeoutEscutaRunnable = null
    }


    private fun encerrarReconhecedorAtual() {
        cancelarTimeoutEscuta()
        escutaAtiva = false
        val atual = reconhecedor ?: return
        reconhecedor = null
        runCatching { atual.cancel() }
        runCatching { atual.destroy() }
    }



    // ----- Utilitários -----
    private fun atualizarCapacidadesNoNucleo() {
        sttSuportado = SpeechRecognizer.isRecognitionAvailable(contextoApp)
        nucleoPonte.definirCapacidadesAudio(ttsDisponivel(), sttSuportado)
    }


    private fun executarNaMain(acao: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            acao()
            return
        }
        handlerPrincipal.post(acao)
    }


    private fun traduzirErroStt(codigo: Int): String =
        when (codigo) {
            SpeechRecognizer.ERROR_AUDIO -> "Erro ao capturar áudio do microfone."
            SpeechRecognizer.ERROR_CLIENT -> "Erro interno no serviço de voz."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permissão de microfone (RECORD_AUDIO) não concedida."
            SpeechRecognizer.ERROR_NETWORK,
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Sem conexão ou timeout no reconhecimento de fala."
            SpeechRecognizer.ERROR_NO_MATCH -> "Não foi possível reconhecer a pronúncia."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Serviço de reconhecimento ocupado; tente novamente."
            SpeechRecognizer.ERROR_SERVER -> "Serviço de reconhecimento indisponível no momento."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Nenhuma fala detectada dentro do tempo limite."
            else -> "Falha no reconhecimento de fala (código $codigo)."
        }
}
