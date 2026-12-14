package com.donklii.hanzitracker.comum

interface ControladorAudio {
    fun falar(texto: String, tradicional: Boolean = false)
    fun pararFala()
    fun escutar(
        onParcial: (String) -> Unit,
        onResultado: (String) -> Unit,
        onErro: (String) -> Unit,
    )
    fun pararEscuta()
    fun ttsDisponivel(): Boolean
    fun sttDisponivel(): Boolean
}
