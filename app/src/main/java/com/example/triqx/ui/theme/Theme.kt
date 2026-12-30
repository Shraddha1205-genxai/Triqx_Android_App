package com.example.triqx.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val TriqxDarkColorScheme = darkColorScheme(
    surfaceTint = Color.Transparent,
    primary = TriqxPrimaryDark,
    onPrimary = TriqxOnPrimaryDark,
    primaryContainer = TriqxPrimaryContainerDark,
    onPrimaryContainer = TriqxOnPrimaryContainerDark,
    secondary = TriqxSecondaryDark,
    onSecondary = TriqxOnSecondaryDark,
    secondaryContainer = TriqxSecondaryContainerDark,
    onSecondaryContainer = TriqxOnSecondaryContainerDark,
    tertiary = TriqxTertiaryDark,
    onTertiary = TriqxOnTertiaryDark,
    tertiaryContainer = TriqxTertiaryContainerDark,
    onTertiaryContainer = TriqxOnTertiaryContainerDark,
    background = TriqxBackgroundDark,
    onBackground = TriqxOnBackgroundDark,
    surface = TriqxSurfaceDark,
    onSurface = TriqxOnSurfaceDark,
    surfaceVariant = TriqxSurfaceVariantDark,
    onSurfaceVariant = TriqxOnSurfaceVariantDark,
    surfaceContainerLowest = TriqxSurfaceContainerLowestDark,
    surfaceContainerLow = TriqxSurfaceContainerLowDark,
    surfaceContainer = TriqxSurfaceContainerDark,
    surfaceContainerHigh = TriqxSurfaceContainerHighDark,
    surfaceContainerHighest = TriqxSurfaceContainerHighestDark,
    outline = TriqxOutlineDark,
    outlineVariant = TriqxOutlineVariantDark,
    error = TriqxErrorDark,
    onError = TriqxOnErrorDark,
    errorContainer = TriqxErrorContainerDark,
    onErrorContainer = TriqxOnErrorContainerDark
)

private val TriqxLightColorScheme = lightColorScheme(
    surfaceTint = Color.Transparent,
    primary = TriqxPrimaryLight,
    onPrimary = TriqxOnPrimaryLight,
    primaryContainer = TriqxPrimaryContainerLight,
    onPrimaryContainer = TriqxOnPrimaryContainerLight,
    secondary = TriqxSecondaryLight,
    onSecondary = TriqxOnSecondaryLight,
    secondaryContainer = TriqxSecondaryContainerLight,
    onSecondaryContainer = TriqxOnSecondaryContainerLight,
    tertiary = TriqxTertiaryLight,
    onTertiary = TriqxOnTertiaryLight,
    tertiaryContainer = TriqxTertiaryContainerLight,
    onTertiaryContainer = TriqxOnTertiaryContainerLight,
    background = TriqxBackgroundLight,
    onBackground = TriqxOnBackgroundLight,
    surface = TriqxSurfaceLight,
    onSurface = TriqxOnSurfaceLight,
    surfaceVariant = TriqxSurfaceVariantLight,
    onSurfaceVariant = TriqxOnSurfaceVariantLight,
    surfaceContainerLowest = TriqxSurfaceContainerLowestLight,
    surfaceContainerLow = TriqxSurfaceContainerLowLight,
    surfaceContainer = TriqxSurfaceContainerLight,
    surfaceContainerHigh = TriqxSurfaceContainerHighLight,
    surfaceContainerHighest = TriqxSurfaceContainerHighestLight,
    outline = TriqxOutlineLight,
    outlineVariant = TriqxOutlineVariantLight,
    error = TriqxErrorLight,
    onError = TriqxOnErrorLight,
    errorContainer = TriqxErrorContainerLight,
    onErrorContainer = TriqxOnErrorContainerLight
)

@Composable
fun TriqxTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> TriqxDarkColorScheme
        else -> TriqxLightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = colorScheme.background.toArgb()
                window.navigationBarColor = colorScheme.background.toArgb()
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content
    )
}