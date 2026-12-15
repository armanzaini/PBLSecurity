package com.example.rtconnect.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val RTColorScheme = lightColorScheme(
    primary = RTTeal,
    onPrimary = RTWhite,
    primaryContainer = RTMint,
    onPrimaryContainer = RTTeal,
    secondary = RTNavy,
    onSecondary = RTWhite,
    secondaryContainer = RTMint,
    onSecondaryContainer = RTNavy,
    tertiary = RTTeal,
    onTertiary = RTWhite,
    tertiaryContainer = RTMint,
    onTertiaryContainer = RTTeal,
    background = RTCanvas,
    onBackground = RTText,
    surface = RTWhite,
    onSurface = RTText,
    surfaceVariant = RTCanvas,
    onSurfaceVariant = RTMuted,
    outline = RTBorder,
    error = RTRed,
    onError = RTWhite,
    errorContainer = RTDanger,
    onErrorContainer = RTRed
)

@Composable
fun RTConnectTheme(
    darkStatusBarIcons: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = RTColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = darkStatusBarIcons
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RTTypography,
        content = content
    )
}
