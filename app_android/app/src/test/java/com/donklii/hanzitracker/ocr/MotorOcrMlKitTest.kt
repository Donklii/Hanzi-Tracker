package com.donklii.hanzitracker.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class MotorOcrMlKitTest {

    @Test
    fun ConverterLinhasMlKitParaResultados_FiltraSemHanziEhNormalizaConfianca() {
        val linhas = listOf(
            LinhaOcrBruta(texto = "Menu Settings", esq = 10, topo = 10, dir = 100, base = 30, confianca = 0.99f),
            LinhaOcrBruta(texto = "   ", esq = 0, topo = 0, dir = 10, base = 10, confianca = 0.8f),
            LinhaOcrBruta(texto = "你好世界", esq = 20, topo = 40, dir = 180, base = 90, confianca = null),
            LinhaOcrBruta(texto = "学习中文", esq = -5, topo = 100, dir = 240, base = 150, confianca = 0.92f),
        )

        val convertidos = ConverterLinhasMlKitParaResultados(linhas)

        assertEquals(2, convertidos.size)

        assertEquals("你好世界", convertidos[0].texto)
        assertEquals(CONFIANCA_PADRAO_MLKIT, convertidos[0].confianca, 0.0001)
        assertEquals(listOf(20.0, 40.0, 180.0, 90.0), convertidos[0].caixa)

        assertEquals("学习中文", convertidos[1].texto)
        assertEquals(0.92, convertidos[1].confianca, 0.001)
        assertEquals(listOf(0.0, 100.0, 240.0, 150.0), convertidos[1].caixa)
    }
}
