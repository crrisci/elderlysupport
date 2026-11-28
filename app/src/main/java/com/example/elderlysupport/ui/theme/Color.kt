package com.example.elderlysupport.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val Pine = Color(0xFF163E3C)
val Mint = Color(0xFFCCEFDA)
internal val Day = lightColorScheme(
    primary = Color(0xFF176457), onPrimary = Color.White,
    primaryContainer = Mint, onPrimaryContainer = Pine,
    background = Color(0xFFF6F6F0), surface = Color(0xFFFFFEF9),
    onBackground = Pine, onSurface = Pine, onSurfaceVariant = Color(0xFF465D56),
    surfaceVariant = Color(0xFFE7EBE2), outlineVariant = Color(0xFFCCD6CA),
)
internal val Night = darkColorScheme(
    primary = Color(0xFF94D8BE), onPrimary = Pine,
    primaryContainer = Color(0xFF285349), onPrimaryContainer = Mint,
    background = Color(0xFF101E1C), surface = Color(0xFF1B2B28),
    onSurface = Color(0xFFF1F3E9), onBackground = Color(0xFFF1F3E9),
    onSurfaceVariant = Color(0xFFC4D2CB), outlineVariant = Color(0xFF51645A),
)
