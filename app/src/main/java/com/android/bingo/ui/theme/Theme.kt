package com.android.bingo.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BingoColorScheme = darkColorScheme(
    primary = BingoLime,
    onPrimary = BingoDarkBg,
    primaryContainer = Color(0x1FA6F000),
    onPrimaryContainer = BingoLime,
    secondary = BingoPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0x267657FF),
    onSecondaryContainer = Color(0xFFC4B5FF),
    background = BingoBackground,
    onBackground = Color.White,
    surface = BingoSurface,
    onSurface = Color.White,
    surfaceVariant = BingoElevated,
    onSurfaceVariant = BingoMuted,
    outline = BingoBorder,
    outlineVariant = Color(0x14FFFFFF),
    error = BingoDanger,
    onError = Color.White
)

@Composable
fun BingoTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BingoColorScheme,
        typography = Typography,
        content = content
    )
}
