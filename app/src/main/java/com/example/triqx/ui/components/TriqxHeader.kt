package com.example.triqx.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.triqx.service.TriqxNotificationListenerService
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons

private val HeaderHeight = 100.dp
private val SideButtonSize = 44.dp
private val AvatarSize = 60.dp
private val WatchingGreen = Color(0xFF2E9E5B)

/** Who the header shows and where its buttons lead; the same on every main screen. */
class HeaderActions(
    val initials: String,
    val onOpenSettings: () -> Unit,
    val onOpenAboutYou: () -> Unit,
    val onOpenActivity: () -> Unit
)

data class HeaderStatus(val text: String, val isAlert: Boolean)

/** What the label under the initials says. Lost notification access matters more than overdue tasks. */
fun headerStatus(isWatching: Boolean, overdueCount: Int = 0): HeaderStatus = when {
    !isWatching -> HeaderStatus("Not watching", isAlert = true)
    overdueCount > 0 -> HeaderStatus("$overdueCount overdue", isAlert = true)
    else -> HeaderStatus("Watching your chats", isAlert = false)
}

/** Space a page needs at the top so its first item starts below the floating header. */
@Composable
fun triqxHeaderClearance(): Dp =
    WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + HeaderHeight

/**
 * The header of the main screens: a menu, the user's initials with a live status, and Activity.
 * It floats: call it last inside a full-screen Box, so the page scrolls and fades out behind it.
 */
@Composable
fun BoxScope.TriqxHeader(
    actions: HeaderActions,
    overdueCount: Int = 0,
    onDeleteAllChats: (() -> Unit)? = null
) {
    val background = MaterialTheme.colorScheme.background
    val isWatching by TriqxNotificationListenerService.isConnected.collectAsStateWithLifecycle()
    var showMenu by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .background(Brush.verticalGradient(0.45f to background, 1f to background.copy(alpha = 0f)))
            .statusBarsPadding()
            .height(HeaderHeight)
            .padding(start = Dimens.SpacingStandard, end = Dimens.SpacingStandard, top = Dimens.SpacingSmall),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box {
            HeaderButton(TriqxIcons.Menu, "Menu", onClick = { showMenu = true })
            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                DropdownMenuItem(
                    text = { Text("What Triqx knows about you") },
                    leadingIcon = { Icon(TriqxIcons.Person, contentDescription = null) },
                    onClick = {
                        showMenu = false
                        actions.onOpenAboutYou()
                    }
                )
                if (onDeleteAllChats != null) {
                    DropdownMenuItem(
                        text = { Text("Delete all chats", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                TriqxIcons.DeleteSweep,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            showMenu = false
                            onDeleteAllChats()
                        }
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(
                onClick = actions.onOpenSettings,
                modifier = Modifier
                    .size(AvatarSize)
                    .semantics { contentDescription = "Your profile and settings" },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                border = BorderStroke(3.dp, MaterialTheme.colorScheme.surface),
                shadowElevation = 4.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = actions.initials,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
            StatusLabel(headerStatus(isWatching, overdueCount), modifier = Modifier.offset(y = (-6).dp))
        }

        HeaderButton(TriqxIcons.History, "Activity", onClick = actions.onOpenActivity)
    }
}

/** The page's name, for the main screens that have one. */
@Composable
fun PageTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
    )
}

@Composable
internal fun HeaderButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    size: Dp = SideButtonSize
) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(size),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = description, modifier = Modifier.size(Dimens.IconSizeMedium))
        }
    }
}

@Composable
private fun StatusLabel(status: HeaderStatus, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.SpacingMedium, vertical = Dimens.SpacingMicro),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingCompact)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(if (status.isAlert) MaterialTheme.colorScheme.error else WatchingGreen, CircleShape)
            )
            Text(
                text = status.text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}
