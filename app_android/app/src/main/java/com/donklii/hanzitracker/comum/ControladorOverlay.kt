package com.donklii.hanzitracker.comum

import kotlinx.coroutines.flow.StateFlow

sealed interface EstadoOverlay {
    data object Inativo : EstadoOverlay
    data object Ativo : EstadoOverlay
    data object Escaneando : EstadoOverlay
    data class Erro(val mensagem: String) : EstadoOverlay
}

interface ControladorOverlay {
    val estadoCaptura: StateFlow<EstadoOverlay>
    fun temPermissaoOverlay(): Boolean
    fun iniciarCapturaTela()
    fun pararCapturaTela()
}
