package com.example.triqx.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.triqx.data.local.ObligationEntity
import com.example.triqx.ui.components.ChatTime
import com.example.triqx.ui.priority.DueBucket
import com.example.triqx.ui.priority.PriorityTime
import com.example.triqx.ui.settings.Chevron
import com.example.triqx.ui.settings.SettingsRow
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun needsAttentionToday(task: ObligationEntity, now: Long): Boolean =
    PriorityTime.bucketFor(task.dueTimestamp, now) in setOf(DueBucket.Overdue, DueBucket.Today)

/** What needs the user today. Rows with nothing in them are left out. */
@Composable
fun TodayCard(
    chatsToAnswer: List<String>,
    openTasks: List<ObligationEntity>,
    now: Long,
    onShowChatsToAnswer: () -> Unit,
    onOpenPriority: () -> Unit
) {
    val dueToday = openTasks.filter { PriorityTime.bucketFor(it.dueTimestamp, now) == DueBucket.Today }
    val overdue = openTasks.filter { PriorityTime.isOverdue(it.dueTimestamp, now) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.SpacingStandard, vertical = Dimens.SpacingSmall)
    ) {
        Column(modifier = Modifier.padding(bottom = Dimens.SpacingMicro)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(
                    start = Dimens.SpacingStandard,
                    end = Dimens.SpacingStandard,
                    top = Dimens.SpacingMedium
                )
            ) {
                Text(
                    text = "Today",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())
                        .format(ChatTime.dayOf(now)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (chatsToAnswer.isNotEmpty()) {
                SettingsRow(
                    icon = TriqxIcons.ChatBubbleOutline,
                    title = if (chatsToAnswer.size == 1) "1 chat may need a reply"
                    else "${chatsToAnswer.size} chats may need a reply",
                    subtitle = chatsToAnswer.take(3).joinToString(", "),
                    onClick = onShowChatsToAnswer,
                    trailing = { Chevron() }
                )
            }
            if (dueToday.isNotEmpty()) {
                SettingsRow(
                    icon = TriqxIcons.Schedule,
                    title = if (dueToday.size == 1) "1 thing due today" else "${dueToday.size} things due today",
                    subtitle = dueToday.take(2).joinToString(", ") { it.title },
                    onClick = onOpenPriority,
                    trailing = { Chevron() }
                )
            }
            overdue.firstOrNull()?.let { first ->
                SettingsRow(
                    icon = TriqxIcons.ErrorOutline,
                    title = "${overdue.size} overdue",
                    subtitle = first.title + first.dueTimestamp?.let { ", due ${PriorityTime.relativePast(it, now)}" }.orEmpty(),
                    iconContainer = MaterialTheme.colorScheme.errorContainer,
                    iconTint = MaterialTheme.colorScheme.onErrorContainer,
                    titleColor = MaterialTheme.colorScheme.error,
                    onClick = onOpenPriority,
                    trailing = { Chevron() }
                )
            }
        }
    }
}
