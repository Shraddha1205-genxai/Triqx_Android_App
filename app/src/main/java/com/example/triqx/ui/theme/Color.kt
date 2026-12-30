package com.example.triqx.ui.theme

import androidx.compose.ui.graphics.Color

// Triqx monochrome palette.
// Black (light theme) / near-white (dark theme) is the only accent; everything else is neutral grey.
// Red stays for errors and destructive actions, and urgency colours live in PriorityColors.kt.

// ─── Light ──────────────────────────────────────────────────────────────────
val TriqxPrimaryLight = Color(0xFF111111)               // Ink black: selected icons, buttons, links
val TriqxOnPrimaryLight = Color(0xFFFFFFFF)
val TriqxPrimaryContainerLight = Color(0xFFE8E8E8)
val TriqxOnPrimaryContainerLight = Color(0xFF111111)

val TriqxSecondaryLight = Color(0xFF3D3D3D)
val TriqxOnSecondaryLight = Color(0xFFFFFFFF)
val TriqxSecondaryContainerLight = Color(0xFFECECEC)   // Selected chips / pills
val TriqxOnSecondaryContainerLight = Color(0xFF111111)

val TriqxTertiaryLight = Color(0xFF5E5E5E)
val TriqxOnTertiaryLight = Color(0xFFFFFFFF)
val TriqxTertiaryContainerLight = Color(0xFFE3E3E3)
val TriqxOnTertiaryContainerLight = Color(0xFF1B1B1B)

val TriqxBackgroundLight = Color(0xFFFAFAFA)            // Same off-white as the bottom bar
val TriqxOnBackgroundLight = Color(0xFF111111)
val TriqxSurfaceLight = Color(0xFFFFFFFF)
val TriqxOnSurfaceLight = Color(0xFF111111)
val TriqxSurfaceVariantLight = Color(0xFFE6E6E6)
val TriqxOnSurfaceVariantLight = Color(0xFF6B6B6B)      // Grey of unselected bottom-bar icons
val TriqxOutlineLight = Color(0xFF8A8A8A)
val TriqxOutlineVariantLight = Color(0xFFD6D6D6)

val TriqxSurfaceContainerLowestLight = Color(0xFFFFFFFF)
val TriqxSurfaceContainerLowLight = Color(0xFFF3F3F3)   // Cards
val TriqxSurfaceContainerLight = Color(0xFFEEEEEE)
val TriqxSurfaceContainerHighLight = Color(0xFFE8E8E8)  // Search bar, chips, incoming bubbles
val TriqxSurfaceContainerHighestLight = Color(0xFFE1E1E1)

// ─── Dark ───────────────────────────────────────────────────────────────────
val TriqxPrimaryDark = Color(0xFFF2F2F2)
val TriqxOnPrimaryDark = Color(0xFF111111)
val TriqxPrimaryContainerDark = Color(0xFF2E2E2E)
val TriqxOnPrimaryContainerDark = Color(0xFFF2F2F2)

val TriqxSecondaryDark = Color(0xFFCFCFCF)
val TriqxOnSecondaryDark = Color(0xFF1A1A1A)
val TriqxSecondaryContainerDark = Color(0xFF2A2A2A)
val TriqxOnSecondaryContainerDark = Color(0xFFEDEDED)

val TriqxTertiaryDark = Color(0xFFB5B5B5)
val TriqxOnTertiaryDark = Color(0xFF1A1A1A)
val TriqxTertiaryContainerDark = Color(0xFF333333)
val TriqxOnTertiaryContainerDark = Color(0xFFE6E6E6)

val TriqxBackgroundDark = Color(0xFF0F0F0F)
val TriqxOnBackgroundDark = Color(0xFFEDEDED)
val TriqxSurfaceDark = Color(0xFF0F0F0F)
val TriqxOnSurfaceDark = Color(0xFFEDEDED)
val TriqxSurfaceVariantDark = Color(0xFF3A3A3A)
val TriqxOnSurfaceVariantDark = Color(0xFFA8A8A8)
val TriqxOutlineDark = Color(0xFF7A7A7A)
val TriqxOutlineVariantDark = Color(0xFF333333)

val TriqxSurfaceContainerLowestDark = Color(0xFF0A0A0A)
val TriqxSurfaceContainerLowDark = Color(0xFF171717)
val TriqxSurfaceContainerDark = Color(0xFF1C1C1C)
val TriqxSurfaceContainerHighDark = Color(0xFF242424)
val TriqxSurfaceContainerHighestDark = Color(0xFF2E2E2E)

// ─── Error (kept red: it signals danger, not decoration) ──────────────────────
val TriqxErrorLight = Color(0xFFBA1A1A)
val TriqxOnErrorLight = Color(0xFFFFFFFF)
val TriqxErrorContainerLight = Color(0xFFFFDAD6)
val TriqxOnErrorContainerLight = Color(0xFF410002)

val TriqxErrorDark = Color(0xFFFFB4AB)
val TriqxOnErrorDark = Color(0xFF690005)
val TriqxErrorContainerDark = Color(0xFF93000A)
val TriqxOnErrorContainerDark = Color(0xFFFFDAD6)

// Avatar colours for people's initials. Muted tones so they sit well in the monochrome UI.
object PixelAvatarColors {
    private val colorPairs = listOf(
        Color(0xFF3D3D3D) to Color(0xFFFFFFFF), // Graphite
        Color(0xFF2E7D4F) to Color(0xFFFFFFFF), // Green
        Color(0xFFC0602A) to Color(0xFFFFFFFF), // Orange
        Color(0xFFB3403A) to Color(0xFFFFFFFF), // Red
        Color(0xFF6B5B95) to Color(0xFFFFFFFF), // Purple
        Color(0xFF8D6E63) to Color(0xFFFFFFFF), // Brown
        Color(0xFFD9A441) to Color(0xFF2B1D00)  // Mustard
    )

    fun getColorsForName(name: String): Pair<Color, Color> {
        if (name.isBlank()) return colorPairs[0]
        val index = kotlin.math.abs(name.trim().hashCode()) % colorPairs.size
        return colorPairs[index]
    }
}
