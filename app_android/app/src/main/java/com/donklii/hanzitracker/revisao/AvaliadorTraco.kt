package com.donklii.hanzitracker.revisao

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.hypot

const val TAMANHO_QUADRO_HANZI = 1024f
const val TOPO_COORDENADA_HANZI = 900f
private const val DISTANCIA_MAX_INICIO_NORMALIZADA = 0.28f
private const val DISTANCIA_MAX_MEDIANA_NORMALIZADA = 0.25f
private const val COMPRIMENTO_MIN_TRACO_NORMALIZADO = 0.04f

private val JSON_TRACADO = Json { ignoreUnknownKeys = true }

@Serializable
data class DadosEscritaHanzi(
    val strokes: List<String> = emptyList(),
    val medians: List<List<List<Double>>> = emptyList(),
)

data class Ponto2D(
    val x: Float,
    val y: Float,
)

data class CaixaNormalizada(
    val esq: Float,
    val topo: Float,
    val dir: Float,
    val base: Float,
) {
    val largura: Float get() = (dir - esq).coerceAtLeast(0.05f)
    val altura: Float get() = (base - topo).coerceAtLeast(0.05f)
    val area: Float get() = largura * altura
}

data class ResultadoAvaliacaoTraco(
    val aceito: Boolean,
    val motivo: String = "",
)

// ----- Parsing e Normalização de Coordenadas -----
fun AnalisarDadosEscritaHanzi(jsonBruto: String): DadosEscritaHanzi {
    val limpo = jsonBruto.trim()
    if (limpo.isEmpty()) {
        throw IllegalArgumentException("Dados de traçado vazios")
    }
    return JSON_TRACADO.decodeFromString<DadosEscritaHanzi>(limpo)
}


fun ConverterMedianaParaPontosNormalizados(mediana: List<List<Double>>): List<Ponto2D> =
    mediana.mapNotNull { par ->
        if (par.size < 2) return@mapNotNull null

        val nx = (par[0].toFloat() / TAMANHO_QUADRO_HANZI).coerceIn(0f, 1f)
        val ny = ((TOPO_COORDENADA_HANZI - par[1].toFloat()) / TAMANHO_QUADRO_HANZI).coerceIn(0f, 1f)
        Ponto2D(x = nx, y = ny)
    }


fun CalcularCaixaNormalizadaDeTracos(
    dados: DadosEscritaHanzi,
    indicesTracos: List<Int>,
    folgaUnidades: Float = 60f,
): CaixaNormalizada? {
    val pontos = indicesTracos
        .filter { it in dados.medians.indices }
        .flatMap { ConverterMedianaParaPontosNormalizados(dados.medians[it]) }
    if (pontos.isEmpty()) return null

    val folga = folgaUnidades / TAMANHO_QUADRO_HANZI
    val minX = (pontos.minOf { it.x } - folga).coerceIn(0f, 1f)
    val minY = (pontos.minOf { it.y } - folga).coerceIn(0f, 1f)
    val maxX = (pontos.maxOf { it.x } + folga).coerceIn(0f, 1f)
    val maxY = (pontos.maxOf { it.y } + folga).coerceIn(0f, 1f)
    return CaixaNormalizada(esq = minX, topo = minY, dir = maxX, base = maxY)
}



// ----- Avaliação Geométrica de Traço -----
fun AvaliarTracoDesenhado(
    pontosUsuario: List<Ponto2D>,
    pontosMedianaEsperada: List<Ponto2D>,
): ResultadoAvaliacaoTraco {
    if (pontosUsuario.size < 2 || pontosMedianaEsperada.size < 2) {
        return ResultadoAvaliacaoTraco(aceito = false, motivo = "Traço curto demais")
    }

    val comprimentoUsuario = calcularComprimentoPolilinha(pontosUsuario)
    if (comprimentoUsuario < COMPRIMENTO_MIN_TRACO_NORMALIZADO) {
        return ResultadoAvaliacaoTraco(aceito = false, motivo = "Traço curto demais")
    }

    val inicioUsuario = pontosUsuario.first()
    val fimUsuario = pontosUsuario.last()
    val inicioEsperado = pontosMedianaEsperada.first()
    val fimEsperado = pontosMedianaEsperada.last()

    val distInicio = distancia(inicioUsuario, inicioEsperado)
    if (distInicio > DISTANCIA_MAX_INICIO_NORMALIZADA) {
        return ResultadoAvaliacaoTraco(aceito = false, motivo = "Ponto inicial fora da posição")
    }

    val distFim = distancia(fimUsuario, fimEsperado)
    val distFimInvertido = distancia(inicioUsuario, fimEsperado) + distancia(fimUsuario, inicioEsperado)
    val distDireta = distInicio + distFim
    if (distDireta > distFimInvertido && distFim > DISTANCIA_MAX_INICIO_NORMALIZADA) {
        return ResultadoAvaliacaoTraco(aceito = false, motivo = "Direção do traço invertida")
    }

    val amostrasUsuario = reamostrarPolilinha(pontosUsuario, 16)
    val erroMedio = amostrasUsuario.map { p ->
        distanciaMinimaParaPolilinha(p, pontosMedianaEsperada)
    }.average().toFloat()

    if (erroMedio > DISTANCIA_MAX_MEDIANA_NORMALIZADA) {
        return ResultadoAvaliacaoTraco(aceito = false, motivo = "Traço afastado do formato esperado")
    }

    val amostrasEsperadas = reamostrarPolilinha(pontosMedianaEsperada, 12)
    val coberturaMedia = amostrasEsperadas.map { p ->
        distanciaMinimaParaPolilinha(p, pontosUsuario)
    }.average().toFloat()

    if (coberturaMedia > DISTANCIA_MAX_MEDIANA_NORMALIZADA * 1.25f) {
        return ResultadoAvaliacaoTraco(aceito = false, motivo = "Traço incompleto")
    }

    return ResultadoAvaliacaoTraco(aceito = true)
}


private fun calcularComprimentoPolilinha(pontos: List<Ponto2D>): Float {
    var total = 0f
    for (i in 1 until pontos.size) {
        total += distancia(pontos[i - 1], pontos[i])
    }
    return total
}


private fun reamostrarPolilinha(pontos: List<Ponto2D>, quantidade: Int): List<Ponto2D> {
    if (pontos.size <= 1 || quantidade <= 1) return pontos

    val resultado = mutableListOf<Ponto2D>()
    val passoTotal = pontos.size - 1
    for (i in 0 until quantidade) {
        val fracao = i.toFloat() / (quantidade - 1).toFloat()
        val indiceFlutuante = fracao * passoTotal
        val idxBase = indiceFlutuante.toInt().coerceIn(0, passoTotal - 1)
        val t = indiceFlutuante - idxBase
        val a = pontos[idxBase]
        val b = pontos[idxBase + 1]
        resultado += Ponto2D(
            x = a.x + (b.x - a.x) * t,
            y = a.y + (b.y - a.y) * t,
        )
    }
    return resultado
}


private fun distanciaMinimaParaPolilinha(ponto: Ponto2D, polilinha: List<Ponto2D>): Float {
    var melhor = Float.MAX_VALUE
    for (i in 1 until polilinha.size) {
        val d = distanciaPontoSegmento(ponto, polilinha[i - 1], polilinha[i])
        if (d < melhor) melhor = d
    }
    return melhor
}


private fun distanciaPontoSegmento(p: Ponto2D, a: Ponto2D, b: Ponto2D): Float {
    val dx = b.x - a.x
    val dy = b.y - a.y
    val lenSq = dx * dx + dy * dy
    if (lenSq == 0f) return distancia(p, a)

    val t = (((p.x - a.x) * dx + (p.y - a.y) * dy) / lenSq).coerceIn(0f, 1f)
    val proj = Ponto2D(x = a.x + t * dx, y = a.y + t * dy)
    return distancia(p, proj)
}


private fun distancia(a: Ponto2D, b: Ponto2D): Float =
    hypot(a.x - b.x, a.y - b.y)
