package com.example.triqx.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.example.triqx.ui.navigation.TriqxBottomBarHeight
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons

/** Height of the soft fade above a bottom panel, so content dissolves into it. */
val DockFadeHeight = 16.dp

/**
 * The soft fade drawn just above a bottom panel (docked search bar): scrolling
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

/** Closed width as a share of the row inside the side margins: about 60% of the screen, like One UI 9's app list. */
private const val ClosedWidthFraction = 0.65f

/**
 * Search bar docked directly on top of the bottom navigation bar, on the same background, so
 * the two read as one bottom panel. Call it inside a full-screen Box: it aligns itself to the
 * bottom of the page (which ends where the bottom bar starts), and while the keyboard is open
 * it moves up to sit just above the keyboard.
 *
 * It rests as a short pill and opens to full width while it has focus or text. Back clears and closes it.
 */
@Composable
fun BoxScope.DockedSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val background = MaterialTheme.colorScheme.background

    var hasFocus by remember { mutableStateOf(false) }
    val isOpen = hasFocus || query.isNotEmpty()
    BackHandler(enabled = isOpen) {
        onQueryChange("")
        focusManager.clearFocus()
    }
    val widthFraction by animateFloatAsState(
        targetValue = if (isOpen) 1f else ClosedWidthFraction,
        animationSpec = tween(Dimens.AnimDurationMedium),
        label = "searchBarWidth"
    )

    // Hiding the keyboard with an empty search closes the bar again
    val isKeyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    var wasKeyboardOpen by remember { mutableStateOf(false) }
    LaunchedEffect(isKeyboardOpen, query.isEmpty()) {
        if (wasKeyboardOpen && !isKeyboardOpen && query.isEmpty()) focusManager.clearFocus()
        if (isKeyboardOpen) wasKeyboardOpen = true
    }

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
                    bottom = keyboardLift() + Dimens.SpacingMicro
                ),
            contentAlignment = Alignment.Center
        ) {
            TriqxSearchBar(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = if (isOpen) placeholder else "Search",
                modifier = Modifier
                    .fillMaxWidth(widthFraction)
                    .onFocusChanged {
                        hasFocus = it.hasFocus
                        if (!it.hasFocus) wasKeyboardOpen = false
                    }
                    .focusRequester(focusRequester)
                    // The text field is only one line tall, so taps on the rest of the bar open it too
                    .pointerInput(Unit) { detectTapGestures { focusRequester.requestFocus() } },
                contentPadding = PaddingValues(0.dp),
                trailingContent = {
                    if (isOpen && query.isEmpty()) {
                        IconButton(onClick = { focusManager.clearFocus() }, modifier = Modifier.size(24.dp)) {
                            Icon(
                                TriqxIcons.Close,
                                contentDescription = "Close search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    trailingContent?.invoke()
                }
            )
        }
    }
}

/** How far the open keyboard reaches above the bottom navigation bar, which it covers too. */
@Composable
private fun keyboardLift(): Dp {
    val density = LocalDensity.current
    val keyboardPx = WindowInsets.ime.getBottom(density) - WindowInsets.navigationBars.getBottom(density)
    return (with(density) { keyboardPx.toDp() } - TriqxBottomBarHeight).coerceAtLeast(0.dp)
}

/** Bottom padding a scrolling list needs so its last item clears the docked search bar, also above the keyboard. */
@Composable
fun dockedSearchBarClearance(): Dp =
    Dimens.SearchBarHeight + DockFadeHeight + Dimens.SpacingStandard + keyboardLift()
