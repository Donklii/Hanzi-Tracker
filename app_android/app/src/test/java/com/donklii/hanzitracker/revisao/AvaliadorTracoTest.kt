package com.donklii.hanzitracker.revisao

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AvaliadorTracoTest {

    @Test
    fun analisarDadosEscritaHanziDecodificaStrokesEhMedians() {
        val json = """{"strokes":["M 100 500 L 900 500"],"medians":[[[100,500],[500,500],[900,500]]]}"""
        val dados = AnalisarDadosEscritaHanzi(json)

        assertEquals(1, dados.strokes.size)
        assertEquals(1, dados.medians.size)

        val pontos = ConverterMedianaParaPontosNormalizados(dados.medians[0])
        assertEquals(3, pontos.size)
        assertEquals(100f / 1024f, pontos[0].x, 0.001f)
        assertEquals((900f - 500f) / 1024f, pontos[0].y, 0.001f)
    }


    @Test
    fun avaliarTracoDesenhadoAceitaTracoNaDirecaoCorretaEhRejeitaInvertido() {
        val mediana = listOf(
            Ponto2D(0.15f, 0.40f),
            Ponto2D(0.50f, 0.40f),
            Ponto2D(0.85f, 0.40f),
        )

        val tracoCorreto = listOf(
            Ponto2D(0.17f, 0.42f),
            Ponto2D(0.50f, 0.41f),
            Ponto2D(0.83f, 0.40f),
        )
        val ok = AvaliarTracoDesenhado(tracoCorreto, mediana)
        assertTrue("Traço alinhado deveria ser aceito: ${ok.motivo}", ok.aceito)

        val tracoInvertido = tracoCorreto.reversed()
        val falhaInvertido = AvaliarTracoDesenhado(tracoInvertido, mediana)
        assertFalse("Traço invertido deveria ser rejeitado", falhaInvertido.aceito)

        val tracoAfastado = listOf(
            Ponto2D(0.15f, 0.85f),
            Ponto2D(0.85f, 0.85f),
        )
        val falhaAfastado = AvaliarTracoDesenhado(tracoAfastado, mediana)
        assertFalse("Traço distante deveria ser rejeitado", falhaAfastado.aceito)
    }


    @Test
    fun calcularCaixaNormalizadaDeTracosAplicaFolgaEhLimites() {
        val dados = DadosEscritaHanzi(
            strokes = listOf("M 200 700 L 400 700", "M 600 300 L 800 300"),
            medians = listOf(
                listOf(listOf(200.0, 700.0), listOf(400.0, 700.0)),
                listOf(listOf(600.0, 300.0), listOf(800.0, 300.0)),
            ),
        )

        val caixa = CalcularCaixaNormalizadaDeTracos(dados, listOf(0))
        assertNotNull(caixa)
        assertTrue(caixa!!.esq < 200f / 1024f)
        assertTrue(caixa.dir > 400f / 1024f)
        assertTrue(caixa.area > 0f)
    }
}
