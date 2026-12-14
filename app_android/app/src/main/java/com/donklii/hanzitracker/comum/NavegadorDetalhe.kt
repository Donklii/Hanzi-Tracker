package com.donklii.hanzitracker.comum

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface NavegadorDetalhe {
    val hanziSelecionado: StateFlow<String?>
    fun abrirDetalhe(hanzi: String)
    fun fecharDetalhe()
}

class EstadoNavegadorDetalhe : NavegadorDetalhe {
    private val _hanziSelecionado = MutableStateFlow<String?>(null)
    override val hanziSelecionado: StateFlow<String?> = _hanziSelecionado.asStateFlow()

    override fun abrirDetalhe(hanzi: String) {
        val limpo = hanzi.trim()
        if (limpo.isEmpty()) return

        _hanziSelecionado.value = limpo
    }

    override fun fecharDetalhe() {
        _hanziSelecionado.value = null
    }
}
