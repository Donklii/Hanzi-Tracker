package com.donklii.hanzitracker.ocr

import android.graphics.Bitmap
import com.donklii.hanzitracker.dados.modelos.ResultadoOcr
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

const val CONFIANCA_PADRAO_MLKIT = 0.85

private val REGEX_HANZI_OCR = Regex("[\\u4E00-\\u9FFF]")

data class LinhaOcrBruta(
    val texto: String,
    val esq: Int,
    val topo: Int,
    val dir: Int,
    val base: Int,
    val confianca: Float? = null,
)

class MotorOcrMlKit {

    private val reconhecedor: TextRecognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }


    // ----- Reconhecimento em Bitmap -----
    suspend fun ReconhecerBitmap(bitmap: Bitmap): List<ResultadoOcr> {
        val imagem = InputImage.fromBitmap(bitmap, 0)
        val texto = processarImagem(imagem)
        val linhasBrutas = texto.textBlocks.flatMap { bloco ->
            bloco.lines.map { linha ->
                val caixa = linha.boundingBox
                LinhaOcrBruta(
                    texto = linha.text,
                    esq = caixa?.left ?: 0,
                    topo = caixa?.top ?: 0,
                    dir = caixa?.right ?: 0,
                    base = caixa?.bottom ?: 0,
                    confianca = linha.confidence,
                )
            }
        }
        return ConverterLinhasMlKitParaResultados(linhasBrutas)
    }


    fun Fechar() {
        reconhecedor.close()
    }


    private suspend fun processarImagem(imagem: InputImage): Text =
        suspendCancellableCoroutine { continuacao ->
            reconhecedor.process(imagem)
                .addOnSuccessListener { resultado ->
                    if (continuacao.isActive) {
                        continuacao.resume(resultado)
                    }
                }
                .addOnFailureListener { erro ->
                    if (continuacao.isActive) {
                        continuacao.resumeWithException(erro)
                    }
                }
        }
}



// ----- Conversão Pura de Resultados -----
fun ConverterLinhasMlKitParaResultados(linhas: List<LinhaOcrBruta>): List<ResultadoOcr> =
    linhas.mapNotNull { linha ->
        val textoLimpo = linha.texto.trim()
        if (textoLimpo.isEmpty() || !REGEX_HANZI_OCR.containsMatchIn(textoLimpo)) {
            return@mapNotNull null
        }

        val confianca = when (val bruta = linha.confianca) {
            null -> CONFIANCA_PADRAO_MLKIT
            else -> if (bruta > 0f && bruta <= 1f) bruta.toDouble() else CONFIANCA_PADRAO_MLKIT
        }

        ResultadoOcr(
            texto = textoLimpo,
            confianca = confianca,
            caixa = listOf(
                linha.esq.coerceAtLeast(0).toDouble(),
                linha.topo.coerceAtLeast(0).toDouble(),
                linha.dir.coerceAtLeast(0).toDouble(),
                linha.base.coerceAtLeast(0).toDouble(),
            ),
        )
    }
