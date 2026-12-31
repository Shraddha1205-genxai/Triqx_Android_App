package com.example.triqx.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Greys that forms and sheets use on top of the theme. */
class FormColors(
    /** Behind cards and sheets. */
    val surface: Color,
    /** Fields, unselected options and the Cancel button. */
    val field: Color,
    /** The circle behind a destructive action's icon. */
    val danger: Color
)

private val LightFormColors = FormColors(Color(0xFFFFFFFF), Color(0xFFF0F0F0), Color(0xFFF9E3E1))
private val DarkFormColors = FormColors(Color(0xFF1A1A1A), Color(0xFF282828), Color(0xFF43201D))

/** Follows the app's theme, which can differ from the phone's. */
@Composable
fun formColors(): FormColors =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) DarkFormColors else LightFormColors
