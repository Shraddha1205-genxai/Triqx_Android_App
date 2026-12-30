package com.example.triqx.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.triqx.ui.navigation.TriqxBottomBarHeight
import com.example.triqx.ui.theme.Dimens

/** Height of the soft fade above a bottom panel, so content dissolves into it. */
val DockFadeHeight = 16.dp

/**
 * The soft fade drawn just above a bottom panel (docked search bar, chat composer): scrolling
 * content fades into the page background instead of meeting a hard edge.
 */
@Composable
fun DockFadeEdge(modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.background
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(DockFadeHeight)
            .background(Brush.verticalGradient(listOf(background.copy(alpha = 0f), background)))
    )
}

/**
 * Search bar docked directly on top of the bottom navigation bar, on the same background, so
 * the two read as one bottom panel. Call it inside a full-screen Box: it aligns itself to the
 * bottom of the page (which ends where the bottom bar starts), and while the keyboard is open
 * it moves up to sit just above the keyboard.
 */
@Composable
fun BoxScope.DockedSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val navBottomPx = WindowInsets.navigationBars.getBottom(density)
    val barPx = with(density) { TriqxBottomBarHeight.roundToPx() }
    // The keyboard covers the bottom bar too; only the part of it taller than the bar needs lifting over.
    val liftPx = (imeBottomPx - (navBottomPx + barPx)).coerceAtLeast(0)
    val background = MaterialTheme.colorScheme.background

    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
    ) {
        DockFadeEdge()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(background)
                .padding(
                    start = Dimens.SpacingStandard,
                    end = Dimens.SpacingStandard,
                    top = Dimens.SpacingMicro,
                    bottom = with(density) { liftPx.toDp() } + Dimens.SpacingMicro
                )
        ) {
            TriqxSearchBar(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = placeholder,
                contentPadding = PaddingValues(0.dp),
                trailingContent = trailingContent
            )
        }
    }
}

/** Bottom padding a scrolling list needs so its last item clears the docked search bar. */
@Composable
fun dockedSearchBarClearance(): Dp = Dimens.SearchBarHeight + DockFadeHeight + Dimens.SpacingStandard
