package com.donklii.hanzitracker.comum

sealed interface EstadoCarregamento<out T> {
    data object Carregando : EstadoCarregamento<Nothing>
    data class Sucesso<T>(val dados: T) : EstadoCarregamento<T>
    data class Vazio(val mensagem: String = "") : EstadoCarregamento<Nothing>
    data class Erro(val mensagem: String) : EstadoCarregamento<Nothing>
}
