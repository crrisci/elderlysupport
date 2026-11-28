package com.example.elderlysupport.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val Pine = Color(0xFF163E3C)
val Mint = Color(0xFFCCEFDA)
internal val Day = lightColorScheme(
    primary = Color(0xFF176457), onPrimary = Color.White,
    primaryContainer = Mint, onPrimaryContainer = Pine,
    background = Color(0xFFF5F7F9), surface = Color(0xFFFCFDFE),
    onBackground = Pine, onSurface = Pine, onSurfaceVariant = Color(0xFF465D56),
    surfaceVariant = Color(0xFFE7ECEE), outlineVariant = Color(0xFFCCD5D8),
)
internal val Night = darkColorScheme(
    primary = Color(0xFF94D8BE), onPrimary = Pine,
    primaryContainer = Color(0xFF285349), onPrimaryContainer = Mint,
    background = Color(0xFF13191D), surface = Color(0xFF202A2F),
    onSurface = Color(0xFFECF2F4), onBackground = Color(0xFFECF2F4),
    onSurfaceVariant = Color(0xFFBDCBCF), outlineVariant = Color(0xFF4B5B61),
)
