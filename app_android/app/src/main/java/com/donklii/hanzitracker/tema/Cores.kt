package com.donklii.hanzitracker.tema

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val CorDestaque = Color(0xFF6366F1)
val CorDestaqueSuave = Color(0xFF818CF8)
val CorDestaqueEscura = Color(0xFF4F46E5)

val CorSucesso = Color(0xFF10B981)
val CorAlerta = Color(0xFFF59E0B)
val CorPerigo = Color(0xFFEF4444)
val CorEstudo = Color(0xFF2196F3)
val CorSimplificado = Color(0xFFFFB74D)
val CorTradicional = Color(0xFFF44336)

val FundoJanelaEscuro = Color(0xFF0A0A0A)
val FundoPainelEscuro = Color(0xFF171717)
val FundoCartaoEscuro = Color(0xFF262626)
val BordaEscura = Color(0xFF404040)
val TextoPrimarioEscuro = Color(0xFFFAFAFA)
val TextoSecundarioEscuro = Color(0xFFA3A3A3)

val FundoJanelaClaro = Color(0xFFF8FAFC)
val FundoPainelClaro = Color(0xFFFFFFFF)
val FundoCartaoClaro = Color(0xFFF1F5F9)
val BordaClara = Color(0xFFCBD5E1)
val TextoPrimarioClaro = Color(0xFF0F172A)
val TextoSecundarioClaro = Color(0xFF475569)

@Immutable
data class CoresHanzi(
    val pinyin: Color,
    val sucesso: Color,
    val alerta: Color,
    val perigo: Color,
    val estudo: Color,
    val simplificado: Color,
    val tradicional: Color,
    val borda: Color,
    val cartao: Color,
)

val CoresHanziEscuro = CoresHanzi(
    pinyin = Color(0xFFA5B4FC),
    sucesso = CorSucesso,
    alerta = CorAlerta,
    perigo = CorPerigo,
    estudo = CorEstudo,
    simplificado = CorSimplificado,
    tradicional = CorTradicional,
    borda = BordaEscura,
    cartao = FundoCartaoEscuro,
)

val CoresHanziClaro = CoresHanzi(
    pinyin = CorDestaqueEscura,
    sucesso = Color(0xFF059669),
    alerta = Color(0xFFD97706),
    perigo = Color(0xFFDC2626),
    estudo = Color(0xFF1976D2),
    simplificado = Color(0xFFD97706),
    tradicional = Color(0xFFD32F2F),
    borda = BordaClara,
    cartao = FundoCartaoClaro,
)

val LocalCoresHanzi = staticCompositionLocalOf { CoresHanziEscuro }

val EsquemaCoresEscuro = darkColorScheme(
    primary = CorDestaque,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF312E81),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = CorDestaqueSuave,
    onSecondary = Color(0xFF1E1B4B),
    secondaryContainer = FundoCartaoEscuro,
    onSecondaryContainer = TextoPrimarioEscuro,
    tertiary = CorSucesso,
    onTertiary = Color.White,
    background = FundoJanelaEscuro,
    onBackground = TextoPrimarioEscuro,
    surface = FundoPainelEscuro,
    onSurface = TextoPrimarioEscuro,
    surfaceVariant = FundoCartaoEscuro,
    onSurfaceVariant = TextoSecundarioEscuro,
    outline = BordaEscura,
    error = CorPerigo,
    onError = Color.White,
)

val EsquemaCoresClaro = lightColorScheme(
    primary = CorDestaqueEscura,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = CorDestaque,
    onSecondary = Color.White,
    secondaryContainer = FundoCartaoClaro,
    onSecondaryContainer = TextoPrimarioClaro,
    tertiary = Color(0xFF059669),
    onTertiary = Color.White,
    background = FundoJanelaClaro,
    onBackground = TextoPrimarioClaro,
    surface = FundoPainelClaro,
    onSurface = TextoPrimarioClaro,
    surfaceVariant = FundoCartaoClaro,
    onSurfaceVariant = TextoSecundarioClaro,
    outline = BordaClara,
    error = Color(0xFFDC2626),
    onError = Color.White,
)
