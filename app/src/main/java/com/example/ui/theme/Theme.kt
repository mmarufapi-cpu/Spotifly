package com.example.ui.theme

import android.app.Activity
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val SpotiflyLightColorScheme = lightColorScheme(
    primary = Color(0xFF161616),
    onPrimary = Color.White,
    secondary = Color(0xFF161616),
    onSecondary = Color.White,
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF161616),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF161616),
    surfaceVariant = Color(0xFFF4F4F4),
    onSurfaceVariant = Color(0xFF666666),
    outline = Color(0xFFE2E2E2),
    outlineVariant = Color(0xFFEBEBEB),
)

private val SpotiflyDarkColorScheme = darkColorScheme(
    primary = Color(0xFFF3F3F5),
    onPrimary = Color(0xFF121214),
    secondary = Color(0xFFF3F3F5),
    onSecondary = Color(0xFF121214),
    background = Color(0xFF0E0E10),
    onBackground = Color(0xFFF3F3F5),
    surface = Color(0xFF1A1A1E),
    onSurface = Color(0xFFF3F3F5),
    surfaceVariant = Color(0xFF1C1C21),
    onSurfaceVariant = Color(0xFFA0A0AA),
    outline = Color(0xFF2E2E36),
    outlineVariant = Color(0xFF26262C),
)

@OptIn(ExperimentalMaterial3Api::class)
private val SpotiflyLightRipple = RippleConfiguration(
    color = Color(0xFF161616),
    rippleAlpha = RippleAlpha(
        draggedAlpha = 0.06f,
        focusedAlpha = 0.05f,
        hoveredAlpha = 0.04f,
        pressedAlpha = 0.06f,
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
private val SpotiflyDarkRipple = RippleConfiguration(
    color = Color(0xFFF3F3F5),
    rippleAlpha = RippleAlpha(
        draggedAlpha = 0.12f,
        focusedAlpha = 0.10f,
        hoveredAlpha = 0.08f,
        pressedAlpha = 0.12f,
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpotiflyTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    SpotiflyThemeState.isDark = darkTheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }
    CompositionLocalProvider(
        LocalRippleConfiguration provides if (darkTheme) SpotiflyDarkRipple else SpotiflyLightRipple,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) SpotiflyDarkColorScheme else SpotiflyLightColorScheme,
            typography = SpotiflyTypography,
            content = content,
        )
    }
}
