package com.example.triqx.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.triqx.data.local.ObligationUrgency

/**
 * Semantic colours for obligation urgency. Use these everywhere an urgency is shown
 * (Priority Manager cards, Activity Cards, badges) instead of picking colours per screen.
 *
 * Critical and Medium map to the theme's error and primary roles, and Low is neutral.
 * High has no matching Material role, so it gets a dedicated orange tonal set
 * with separate light and dark values.
 */
@Immutable
data class UrgencyColors(
    /** Strong colour: accent stripe, icons, text on the surface. */
    val accent: Color,
    /** Soft fill for chips and badges. */
    val container: Color,
    /** Text and icons placed on [container]. */
    val onContainer: Color
)

private val HighAccentLight = Color(0xFF8B5000)
private val HighContainerLight = Color(0xFFFFDCBE)
private val HighOnContainerLight = Color(0xFF2C1600)

private val HighAccentDark = Color(0xFFFFB870)
private val HighContainerDark = Color(0xFF693C00)
private val HighOnContainerDark = Color(0xFFFFDCBE)

@Composable
@ReadOnlyComposable
fun urgencyColors(urgency: ObligationUrgency): UrgencyColors {
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.surface.luminance() < 0.5f
    return when (urgency) {
        ObligationUrgency.Critical -> UrgencyColors(scheme.error, scheme.errorContainer, scheme.onErrorContainer)
        ObligationUrgency.High -> if (isDark) {
            UrgencyColors(HighAccentDark, HighContainerDark, HighOnContainerDark)
        } else {
            UrgencyColors(HighAccentLight, HighContainerLight, HighOnContainerLight)
        }
        ObligationUrgency.Medium -> UrgencyColors(scheme.primary, scheme.primaryContainer, scheme.onPrimaryContainer)
        ObligationUrgency.Low -> UrgencyColors(scheme.outline, scheme.surfaceContainerHighest, scheme.onSurfaceVariant)
    }
}
