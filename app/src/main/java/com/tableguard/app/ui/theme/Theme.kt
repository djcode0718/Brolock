package com.tableguard.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val TrueBlackColorScheme = darkColorScheme(
    primary = TextPrimary,
    onPrimary = BgTrueBlack,
    primaryContainer = Surface2,
    onPrimaryContainer = TextPrimary,
    secondary = TextSecondary,
    onSecondary = BgTrueBlack,
    secondaryContainer = Surface2,
    onSecondaryContainer = TextPrimary,
    tertiary = StatusWarning,
    onTertiary = BgTrueBlack,
    background = BgTrueBlack,
    onBackground = TextPrimary,
    surface = Surface1,
    onSurface = TextPrimary,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextSecondary,
    outline = BorderSubtle,
    outlineVariant = BorderModal,
    error = StatusIncorrect,
    onError = TextPrimary,
    errorContainer = StatusIncorrectBg,
    onErrorContainer = StatusIncorrect
)

@Composable
fun TableGuardTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TrueBlackColorScheme,
        typography = TableGuardTypography,
        content = content
    )
}
