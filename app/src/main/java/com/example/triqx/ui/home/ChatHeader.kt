package com.example.triqx.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.triqx.ui.components.ChatTime
import com.example.triqx.ui.notifications.Conversation
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons
import com.example.triqx.utils.EmailUtils

internal val ChatHeaderPartHeight = 50.dp

/** The chat page's floating header: back, who the chat is with, then search and a menu. */
@Composable
internal fun ChatHeader(
    conversation: Conversation?,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onOpenReplySettings: () -> Unit,
    onViewContact: (String) -> Unit,
    onClearConversation: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    ChatHeaderRow {
        ChatHeaderPart {
            ChatHeaderIcon(TriqxIcons.ArrowBack, "Back", onBack, width = ChatHeaderPartHeight)
        }
        if (conversation == null) {
            Text(
                text = "Chat",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            return@ChatHeaderRow
        }
        ChatHeaderPart(modifier = Modifier.weight(1f)) {
            ConversationTitle(conversation, onClick = onOpenReplySettings)
        }
        ChatHeaderPart {
            Row {
                ChatHeaderIcon(TriqxIcons.Search, "Search in this chat", onSearch)
                Box {
                    ChatHeaderIcon(TriqxIcons.MoreVert, "More options", onClick = { showMenu = true })
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Reply settings") },
                            leadingIcon = { Icon(TriqxIcons.Tune, contentDescription = null) },
                            onClick = {
                                showMenu = false
                                onOpenReplySettings()
                            }
                        )
                        if (conversation.contact != null) {
                            DropdownMenuItem(
                                text = { Text("View contact") },
                                leadingIcon = { Icon(TriqxIcons.Contacts, contentDescription = null) },
                                onClick = {
                                    showMenu = false
                                    onViewContact("contact_id_${conversation.contact.id}")
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Clear chat", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(
                                    TriqxIcons.DeleteSweep,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                showMenu = false
                                onClearConversation()
                            }
                        )
                    }
                }
            }
        }
    }
}

/** Lays out the floating parts, with a fade behind them so the status bar stays readable over messages. */
@Composable
internal fun ChatHeaderRow(content: @Composable RowScope.() -> Unit) {
    val background = chatColors().wallpaper
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(0.5f to background, 1f to background.copy(alpha = 0f)))
            .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
            .padding(horizontal = Dimens.SpacingMedium)
            .padding(top = Dimens.SpacingSmall, bottom = Dimens.SpacingMedium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall),
        content = content
    )
}

/** One floating piece: a circle around a single icon, a capsule around anything wider. */
@Composable
internal fun ChatHeaderPart(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = chatColors()
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = colors.panel,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, colors.headerBorder),
        shadowElevation = 2.dp,
        content = content
    )
}

@Composable
internal fun ChatHeaderIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    width: Dp = 44.dp,
    enabled: Boolean = true
) {
    Box(
        modifier = Modifier
            .size(width, ChatHeaderPartHeight)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            modifier = Modifier.size(Dimens.IconSizeMedium),
            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f)
        )
    }
}

/** "sender · to receiver" for an email thread; null for chats. */
internal fun emailAddresses(conversation: Conversation): String? {
    val sender = EmailUtils.cleanEmail(conversation.senderIdentifier)
        ?.takeIf { it.isNotBlank() && !it.equals(conversation.title, ignoreCase = true) }
    val receiver = EmailUtils.cleanEmail(conversation.receiverIdentifier)?.takeIf { it.isNotBlank() }
    return listOfNotNull(sender, receiver?.let { "to $it" }).joinToString(" · ").ifEmpty { null }
}

/**
 * Avatar, name, VIP badge and one more line. Email threads show the addresses there;
 * chats show the source app and when the last message arrived.
 */
@Composable
private fun ConversationTitle(conversation: Conversation, onClick: () -> Unit) {
    val context = LocalContext.current
    val appLabel = remember(conversation.packageName) {
        runCatching {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(conversation.packageName, 0)).toString()
        }.getOrNull()
    }
    val lastActivity = remember(conversation.latestTimestamp) { ChatTime.listLabel(conversation.latestTimestamp) }
    val subtitle = emailAddresses(conversation) ?: listOfNotNull(appLabel, lastActivity).joinToString(" · ")

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp),
        modifier = Modifier
            .clickable(onClickLabel = "Open reply settings", role = Role.Button, onClick = onClick)
            .heightIn(min = ChatHeaderPartHeight)
            .padding(start = Dimens.SpacingCompact, end = 14.dp)
    ) {
        ConversationAvatar(
            title = conversation.title,
            packageName = conversation.packageName,
            size = 37.dp,
            shape = CircleShape
        )

        BoxWithConstraints(modifier = Modifier.weight(1f)) {
            // On a narrow screen or with large text, the name needs the room more than the badge does
            val hasRoomForBadge = maxWidth >= with(LocalDensity.current) { 120.sp.toDp() }
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingCompact)
                ) {
                    Text(
                        text = conversation.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp, lineHeight = 20.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (conversation.contact != null && hasRoomForBadge) {
                        VipBadge()
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun VipBadge() {
    Surface(
        shape = RoundedCornerShape(Dimens.SpacingSmall),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.SpacingCompact, vertical = Dimens.SpacingNano),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingNano)
        ) {
            Icon(
                TriqxIcons.Star,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(10.dp)
            )
            Text(
                text = "VIP",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}
