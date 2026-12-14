package com.donklii.hanzitracker.tema

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

val MaterialTheme.coresHanzi: CoresHanzi
    @Composable
    @ReadOnlyComposable
    get() = LocalCoresHanzi.current

@Composable
fun HanziTrackerTheme(
    temaEscuro: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val esquema = if (temaEscuro) EsquemaCoresEscuro else EsquemaCoresClaro
    val coresHanzi = if (temaEscuro) CoresHanziEscuro else CoresHanziClaro

    CompositionLocalProvider(LocalCoresHanzi provides coresHanzi) {
        MaterialTheme(
            colorScheme = esquema,
            typography = TipografiaHanzi,
            content = content,
        )
    }
}
