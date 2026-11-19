package com.android.bingo.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MidnightColorScheme = darkColorScheme(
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

private val CosmicColorScheme = darkColorScheme(
    primary = Color(0xFF7657FF),
    onPrimary = Color(0xFF0D091A),
    primaryContainer = Color(0x267657FF),
    onPrimaryContainer = Color(0xFFC4B5FF),
    secondary = BingoLime,
    onSecondary = BingoDarkBg,
    secondaryContainer = Color(0x1FA6F000),
    onSecondaryContainer = BingoLime,
    background = Color(0xFF161126),
    onBackground = Color.White,
    surface = Color(0xFF221B38),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF2F264C),
    onSurfaceVariant = Color(0xFFA59BC8),
    outline = Color(0x267657FF),
    outlineVariant = Color(0x14FFFFFF),
    error = BingoDanger,
    onError = Color.White
)

private val DeepSeaColorScheme = darkColorScheme(
    primary = Color(0xFF36D399),
    onPrimary = Color(0xFF061015),
    primaryContainer = Color(0x2636D399),
    onPrimaryContainer = Color(0xFF36D399),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color.White,
    secondaryContainer = Color(0x2638BDF8),
    onSecondaryContainer = Color(0xFF7DD3FC),
    background = Color(0xFF0C1A20),
    onBackground = Color.White,
    surface = Color(0xFF152730),
    onSurface = Color.White,
    surfaceVariant = Color(0xFF1D3542),
    onSurfaceVariant = Color(0xFF8BA5B5),
    outline = Color(0x2636D399),
    outlineVariant = Color(0x14FFFFFF),
    error = BingoDanger,
    onError = Color.White
)

@Composable
fun BingoTheme(
    themeName: String = "Midnight",
    content: @Composable () -> Unit
) {
    val colorScheme = when (themeName) {
        "Cosmic" -> CosmicColorScheme
        "Deep sea" -> DeepSeaColorScheme
        else -> MidnightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
