package com.example.triqx.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.example.triqx.data.local.ActivityType
import com.example.triqx.ui.components.ChatTime
import com.example.triqx.ui.components.TriqxEmptyState
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons

/** What Triqx and the user did in the last 30 days, newest first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActivityScreen(
    viewModel: ActivityViewModel,
    onOpenChat: (String) -> Unit,
    onNavigateBack: () -> Unit
) {
    val entries by viewModel.entries.collectAsState()
    val chatKeys by viewModel.chatKeys.collectAsState()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Activity", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(TriqxIcons.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        val list = entries ?: return@Scaffold
        if (list.isEmpty()) {
            TriqxEmptyState(
                icon = TriqxIcons.History,
                title = "Nothing here yet",
                description = "Tasks Triqx adds and replies you send will show up here.",
                modifier = Modifier.fillMaxSize().padding(innerPadding)
            )
            return@Scaffold
        }
        val days = remember(list) { list.groupBy { ChatTime.dayOf(it.timestamp) } }
        LazyColumn(modifier = Modifier.fillMaxSize().padding(innerPadding).navigationBarsPadding()) {
            days.forEach { (day, dayEntries) ->
                item(key = day.toString()) {
                    Text(
                        text = ChatTime.dayLabel(dayEntries.first().timestamp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(
                            start = Dimens.SpacingStandard,
                            top = Dimens.SpacingStandard,
                            bottom = Dimens.SpacingMicro
                        )
                    )
                }
                items(dayEntries, key = { it.id }) { entry ->
                    val chatKey = entry.conversationKey?.takeIf { it in chatKeys }
                    SettingsRow(
                        icon = entry.type.icon,
                        title = entry.title,
                        subtitle = "${entry.type.label}  ·  ${ChatTime.bubbleTime(entry.timestamp)}",
                        onClick = chatKey?.let { { onOpenChat(it) } },
                        trailing = chatKey?.let { { Chevron() } }
                    )
                }
            }
        }
    }
}

private val ActivityType.label: String
    get() = when (this) {
        ActivityType.TaskAdded -> "Task added"
        ActivityType.TaskUpdated -> "Task updated"
        ActivityType.TaskClosedByTriqx -> "Task closed by Triqx"
        ActivityType.TaskDone -> "Task done by you"
        ActivityType.TaskDismissed -> "Task dismissed by you"
        ActivityType.ReplySent -> "Reply sent"
        ActivityType.ReplyCopied -> "Reply copied, not sent by Triqx"
    }

private val ActivityType.icon: ImageVector
    @Composable get() = when (this) {
        ActivityType.TaskAdded -> TriqxIcons.Add
        ActivityType.TaskUpdated -> TriqxIcons.Edit
        ActivityType.TaskClosedByTriqx -> TriqxIcons.AutoAwesome
        ActivityType.TaskDone -> TriqxIcons.Check
        ActivityType.TaskDismissed -> TriqxIcons.DoNotDisturbOn
        ActivityType.ReplySent -> TriqxIcons.Send
        ActivityType.ReplyCopied -> TriqxIcons.ContentCopy
    }
