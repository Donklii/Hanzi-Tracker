package com.donklii.hanzitracker.descobrimento

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.donklii.hanzitracker.ContainerDependencias
import com.donklii.hanzitracker.dados.modelos.FlashcardCard
import com.donklii.hanzitracker.dados.modelos.LinhaTraduzida
import com.donklii.hanzitracker.dados.ponte.NucleoPonte
import com.donklii.hanzitracker.ocr.MotorOcrMlKit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private const val LARGURA_MAX_DECODIFICACAO = 1920

data class EstadoDescobrimento(
    val bitmapPreview: Bitmap? = null,
    val imagemPngBytes: ByteArray? = null,
    val cards: List<FlashcardCard> = emptyList(),
    val linhas: List<LinhaTraduzida> = emptyList(),
    val mapaStatusVocab: Map<String, String> = emptyMap(),
    val resumoGemini: String = "",
    val processandoOcr: Boolean = false,
    val traduzindoLinhas: Boolean = false,
    val resumindoGemini: Boolean = false,
    val erro: String? = null,
    val aviso: String? = null,
)

class DescobrimentoViewModel(
    private val nucleoPonte: NucleoPonte,
    private val motorOcr: MotorOcrMlKit = MotorOcrMlKit(),
) : ViewModel() {

    private val _estado = MutableStateFlow(EstadoDescobrimento())
    val estado: StateFlow<EstadoDescobrimento> = _estado.asStateFlow()


    // ----- Processamento de Imagem e OCR -----
    fun ProcessarUri(contentResolver: ContentResolver, uri: Uri) {
        _estado.update { it.copy(processandoOcr = true, erro = null, aviso = null) }

        viewModelScope.launch {
            runCatching {
                val bitmap = withContext(Dispatchers.IO) {
                    decodificarBitmapReduzido(contentResolver, uri)
                } ?: throw IllegalStateException("Não foi possível decodificar a imagem selecionada.")
                processarBitmapInterno(bitmap)
            }.onFailure { falha ->
                _estado.update { atual ->
                    atual.copy(
                        processandoOcr = false,
                        erro = falha.message ?: "Erro ao processar imagem no OCR",
                    )
                }
            }
        }
    }


    fun ProcessarBitmap(bitmap: Bitmap) {
        _estado.update { it.copy(processandoOcr = true, erro = null, aviso = null) }
        viewModelScope.launch {
            runCatching {
                processarBitmapInterno(bitmap)
            }.onFailure { falha ->
                _estado.update { atual ->
                    atual.copy(
                        processandoOcr = false,
                        erro = falha.message ?: "Erro ao executar OCR na foto",
                    )
                }
            }
        }
    }


    private suspend fun processarBitmapInterno(bitmap: Bitmap) {
        val bytesPng = withContext(Dispatchers.Default) {
            ByteArrayOutputStream().use { saida ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 90, saida)
                saida.toByteArray()
            }
        }

        val resultadosOcr = motorOcr.ReconhecerBitmap(bitmap)
        val processado = nucleoPonte.processarOcr(resultadosOcr)
        val config = nucleoPonte.obterConfig()
        val vocabs = nucleoPonte.obterVocab().associate { it.hanzi to it.status }

        val linhasFinais = if (config.traducaoAtiva && processado.linhas.isNotEmpty()) {
            runCatching { nucleoPonte.traduzirLinhas(processado.linhas) }
                .getOrDefault(processado.linhas)
        } else {
            processado.linhas
        }

        val mensagemAviso = if (processado.cards.isEmpty() && linhasFinais.isEmpty()) {
            "Nenhum texto chinês foi detectado na imagem."
        } else {
            null
        }

        _estado.update { atual ->
            atual.copy(
                bitmapPreview = bitmap,
                imagemPngBytes = bytesPng,
                cards = processado.cards,
                linhas = linhasFinais,
                mapaStatusVocab = vocabs,
                resumoGemini = "",
                processandoOcr = false,
                erro = null,
                aviso = mensagemAviso,
            )
        }
    }



    // ----- Tradução e Resumo com IA -----
    fun TraduzirLinhas(usarGemini: Boolean = false) {
        val linhasAtuais = _estado.value.linhas
        if (linhasAtuais.isEmpty()) return

        _estado.update { it.copy(traduzindoLinhas = true, erro = null) }
        viewModelScope.launch {
            runCatching {
                if (usarGemini) {
                    nucleoPonte.traduzirLinhasGemini(linhasAtuais)
                } else {
                    nucleoPonte.traduzirLinhas(linhasAtuais)
                }
            }.onSuccess { linhasTraduzidas ->
                _estado.update { atual ->
                    atual.copy(
                        linhas = linhasTraduzidas,
                        traduzindoLinhas = false,
                        erro = null,
                    )
                }
            }.onFailure { falha ->
                _estado.update { atual ->
                    atual.copy(
                        traduzindoLinhas = false,
                        erro = falha.message ?: "Erro ao traduzir linhas detectadas",
                    )
                }
            }
        }
    }


    fun ResumirTelaComGemini() {
        val atual = _estado.value
        if (atual.linhas.isEmpty() && atual.imagemPngBytes == null) return

        _estado.update { it.copy(resumindoGemini = true, erro = null) }
        viewModelScope.launch {
            runCatching {
                nucleoPonte.resumirTelaGemini(
                    linhas = atual.linhas,
                    imagemPng = atual.imagemPngBytes ?: ByteArray(0),
                )
            }.onSuccess { resumo ->
                _estado.update { estadoAtual ->
                    estadoAtual.copy(
                        resumoGemini = resumo,
                        resumindoGemini = false,
                        erro = null,
                    )
                }
            }.onFailure { falha ->
                _estado.update { estadoAtual ->
                    estadoAtual.copy(
                        resumindoGemini = false,
                        erro = falha.message ?: "Falha ao gerar resumo com Gemini",
                    )
                }
            }
        }
    }



    // ----- Vocabulário -----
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
        viewModelScope.launch {
            runCatching {
                nucleoPonte.obterVocab().associate { it.hanzi to it.status }
            }.onSuccess { mapa ->
                _estado.update { it.copy(mapaStatusVocab = mapa) }
            }
        }
    }


    override fun onCleared() {
        motorOcr.Fechar()
        super.onCleared()
    }


    private fun decodificarBitmapReduzido(contentResolver: ContentResolver, uri: Uri): Bitmap? {
        val opcoesMedida = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        contentResolver.openInputStream(uri)?.use { fluxo ->
            BitmapFactory.decodeStream(fluxo, null, opcoesMedida)
        }

        var fator = 1
        val maiorLado = maxOf(opcoesMedida.outWidth, opcoesMedida.outHeight)
        while (maiorLado / fator > LARGURA_MAX_DECODIFICACAO) {
            fator *= 2
        }

        val opcoesDecodificacao = BitmapFactory.Options().apply { inSampleSize = fator }
        return contentResolver.openInputStream(uri)?.use { fluxo ->
            BitmapFactory.decodeStream(fluxo, null, opcoesDecodificacao)
        }
    }
}



// ----- Factory -----
class DescobrimentoViewModelFactory(
    private val container: ContainerDependencias,
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (!modelClass.isAssignableFrom(DescobrimentoViewModel::class.java)) {
            throw IllegalArgumentException("ViewModel desconhecida: ${modelClass.name}")
        }
        return DescobrimentoViewModel(nucleoPonte = container.nucleoPonte) as T
    }
}
