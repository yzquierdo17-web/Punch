package com.punch.hours.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object P {
    val bg = Color(0xFF0F1115)
    val card = Color(0xFF181B22)
    val card2 = Color(0xFF20242D)
    val line = Color(0xFF2A2F3A)
    val text = Color(0xFFEEF0F4)
    val muted = Color(0xFF8B93A3)
    val green = Color(0xFF4ADE80)
    val greenInk = Color(0xFF06210F)
    val amber = Color(0xFFFBBF24)
    val amberInk = Color(0xFF2B1D00)
    val red = Color(0xFFF87171)
    val redInk = Color(0xFF2A0707)
    val blue = Color(0xFF60A5FA)
}

@Composable
fun PunchTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = P.green, onPrimary = P.greenInk,
            background = P.bg, onBackground = P.text,
            surface = P.card, onSurface = P.text,
            surfaceVariant = P.card2, onSurfaceVariant = P.muted,
            surfaceContainer = P.bg, surfaceContainerHigh = P.card, surfaceContainerHighest = P.card2,
            outline = P.line, error = P.red,
        ),
        content = content,
    )
}
