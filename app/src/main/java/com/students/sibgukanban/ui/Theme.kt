package com.students.sibgukanban.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Primary = Color(0xFF4F70ED)
val Mint = Color(0xFF27B3A0)
val Warm = Color(0xFFEAAF60)
val Background = Color(0xFFF6F8FC)
val Ink = Color(0xFF17243D)
val Muted = Color(0xFF66738D)
val Danger = Color(0xFFD14F60)

private val colors = lightColorScheme(
    primary = Primary,
    secondary = Mint,
    tertiary = Warm,
    background = Background,
    surface = Color.White,
    onPrimary = Color.White,
    onBackground = Ink,
    onSurface = Ink,
    error = Danger
)

@Composable
fun KanbanTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = Typography(), content = content)
}
internal val accent=Color(0xFF4F70ED)
internal val textColor=Color(0xFF17243D)
internal val faint=Color(0xFF65748B)
internal val warn=Color(0xFFB84D3C)
