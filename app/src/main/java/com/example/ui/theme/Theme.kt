package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val RoyalWoodColorScheme = darkColorScheme(
    primary = BrassGold,
    onPrimary = MahoganyDark,
    primaryContainer = WalnutElevated,
    onPrimaryContainer = BrassGoldBright,
    secondary = AmberYellow,
    onSecondary = MahoganyDark,
    secondaryContainer = WalnutSurface,
    onSecondaryContainer = CreamText,
    tertiary = EmeraldGreenLight,
    onTertiary = MahoganyDark,
    background = MahoganyDark,
    onBackground = CreamText,
    surface = MahoganyMid,
    onSurface = CreamText,
    surfaceVariant = WalnutSurface,
    onSurfaceVariant = MutedSandText,
    outline = WalnutBorder,
    outlineVariant = BrassGoldDeep.copy(alpha = 0.4f),
    error = StatusDanger,
    onError = CreamText,
)

@Composable
fun RoyalLudoTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = RoyalWoodColorScheme,
        typography = Typography,
        content = content,
    )
}
