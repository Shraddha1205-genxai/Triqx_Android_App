package com.example.triqx.ui.home

import com.example.triqx.ui.theme.TriqxIcons
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.triqx.data.local.ChatMessage
import com.example.triqx.ui.notifications.Conversation
import com.example.triqx.ui.notifications.NotificationViewModel
import com.example.triqx.service.email.EmailProvider
import com.example.triqx.utils.EmailUtils
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.components.ChatTime
import com.example.triqx.ui.components.ConfirmSheet
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChatScreen(
    groupKey: String,
    viewModel: NotificationViewModel,
    onNavigateBack: () -> Unit,
    onViewContact: (String) -> Unit,
    onNavigateToSettings: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val groups by viewModel.groupedPriorityNotifications.collectAsStateWithLifecycle()
    val conversationsLoaded by viewModel.conversationsLoaded.collectAsStateWithLifecycle()
    val cachedReplies by viewModel.cachedReplies.collectAsStateWithLifecycle()
    val loadingGroups by viewModel.loadingGroups.collectAsStateWithLifecycle()
    val defaultReplyCount by viewModel.defaultReplyCount.collectAsStateWithLifecycle()

    // Find active conversation matching groupKey
    val conversation = groups.find { it.groupKey == groupKey }
    val smartReplies = cachedReplies[groupKey] ?: emptyList()
    val isLoadingReplies = loadingGroups[groupKey] == true

    var manualReplyText by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var showDismissDialog by remember { mutableStateOf(false) }
    var showNotConnectedDialog by rememberSaveable { mutableStateOf(false) }
    var showDetailsSheet by rememberSaveable { mutableStateOf(false) }
    var pendingUnconnectedReplyText by rememberSaveable { mutableStateOf("") }
    var fullScreenImageUri by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()

    // Chronological messages (oldest first -> newest last at bottom)
    val chronologicalMessages = remember(conversation?.messages) {
        conversation?.messages?.reversed() ?: emptyList()
    }

    // Messages with a date separator before the first message of each day
    val chatItems = remember(chronologicalMessages) { buildChatItems(chronologicalMessages) }

    val scope = rememberCoroutineScope()

    // Show "jump to latest" once the newest messages are scrolled out of view
    val showJumpToLatest by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && lastVisible < info.totalItemsCount - 2
        }
    }

    // Search in this chat: null while closed
    var searchQuery by rememberSaveable { mutableStateOf<String?>(null) }
    val isSearching = searchQuery != null && conversation != null
    val matches = remember(chatItems, searchQuery) {
        val query = searchQuery.orEmpty()
        chatItems.indices.filter { (chatItems[it] as? ChatListItem.Message)?.message?.matches(query) == true }
    }
    // Place in [matches], which run from oldest to newest; starts at the newest one
    var pickedMatch by rememberSaveable(searchQuery) { mutableStateOf<Int?>(null) }
    val currentMatch = (pickedMatch ?: matches.lastIndex).coerceAtMost(matches.lastIndex)
    val currentMatchItem = matches.getOrNull(currentMatch)
    LaunchedEffect(currentMatchItem, searchQuery) {
        if (currentMatchItem != null) listState.animateScrollToItem(currentMatchItem)
    }
    BackHandler(enabled = isSearching) { searchQuery = null }

    // Auto-scroll to latest message when messages update or the keyboard opens, but never away from a search
    val isImeVisible = WindowInsets.isImeVisible
    LaunchedEffect(chronologicalMessages.size) {
        if (chronologicalMessages.isNotEmpty() && !isSearching) listState.animateScrollToItem(chatItems.lastIndex)
    }
    LaunchedEffect(isImeVisible) {
        if (isImeVisible && chronologicalMessages.isNotEmpty() && !isSearching) {
            listState.animateScrollToItem(chatItems.lastIndex)
        }
    }

    val chatColors = chatColors()

    Scaffold(
        topBar = {
            if (isSearching) {
                ChatSearchTopBar(
                    query = searchQuery.orEmpty(),
                    onQueryChange = { searchQuery = it },
                    position = matches.size - currentMatch,
                    matchCount = matches.size,
                    onOlder = { pickedMatch = currentMatch - 1 },
                    onNewer = { pickedMatch = currentMatch + 1 },
                    onClose = { searchQuery = null }
                )
            } else {
                ChatHeader(
                    conversation = conversation,
                    onBack = onNavigateBack,
                    onSearch = { searchQuery = "" },
                    onOpenReplySettings = { showDetailsSheet = true },
                    onViewContact = onViewContact,
                    onClearConversation = { showDismissDialog = true }
                )
            }
        },
        // The reply panel pads itself, so its colour reaches the bottom edge of the screen
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = chatColors.wallpaper
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize()) {
            if (conversation == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (!conversationsLoaded) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(36.dp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Text(
                            text = "Conversation no longer active",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    ChatWallpaper(modifier = Modifier.matchParentSize())
                    if (chronologicalMessages.isEmpty()) {
                        Text(
                            text = "No messages in this conversation",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = Dimens.SpacingMedium,
                                end = Dimens.SpacingMedium,
                                // Messages scroll behind the floating header; the first one starts below it
                                top = innerPadding.calculateTopPadding(),
                                bottom = Dimens.SpacingMedium
                            )
                        ) {
                            itemsIndexed(
                                items = chatItems,
                                key = { _, item ->
                                    when (item) {
                                        is ChatListItem.DayHeader -> item.id
                                        is ChatListItem.Message ->
                                            "${item.message.timestamp}_${item.message.senderName}_${item.message.bodyText.hashCode()}"
                                    }
                                }
                            ) { index, item ->
                                when (item) {
                                    is ChatListItem.DayHeader -> DaySeparator(ChatTime.dayLabel(item.timestamp))
                                    is ChatListItem.Message -> GoogleMessageBubble(
                                        message = item.message,
                                        groupTitle = conversation.title,
                                        isFirstInGroup = item.isFirstInGroup,
                                        searchQuery = searchQuery.orEmpty(),
                                        isCurrentMatch = index == currentMatchItem,
                                        onImageClick = { uri -> fullScreenImageUri = uri },
                                        onLongPress = { message ->
                                            if (message.bodyText.isNotBlank()) {
                                                clipboardManager.setText(AnnotatedString(message.bodyText))
                                                Toast.makeText(context, "Message copied", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        JumpToLatestButton(
                            visible = showJumpToLatest,
                            onClick = { scope.launch { listState.animateScrollToItem(chatItems.lastIndex) } },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(Dimens.SpacingStandard)
                        )
                    }
                }

                // Reply panel: suggested replies above the message box
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = chatColors.panel,
                    shadowElevation = 8.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                            .padding(top = Dimens.SpacingMicro, bottom = Dimens.SpacingSmall)
                    ) {
                        SmartReplies(
                            replies = smartReplies,
                            isLoading = isLoadingReplies,
                            onRegenerate = { viewModel.regenerateRepliesForGroup(conversation) },
                            onPick = { replyText ->
                                manualReplyText = TextFieldValue(replyText, TextRange(replyText.length))
                            }
                        )
                        ReplyComposer(
                            value = manualReplyText,
                            onValueChange = { manualReplyText = it },
                            placeholder = if (conversation.canReply) "Message ${conversation.title}"
                            else "Write a reply (copied, then the app opens)",
                            onSend = {
                                if (manualReplyText.text.isNotBlank()) {
                                    sendReply(
                                        viewModel = viewModel,
                                        context = context,
                                        clipboardManager = clipboardManager,
                                        conversation = conversation,
                                        replyText = manualReplyText.text.trim(),
                                        onUnconnectedEmail = { reply ->
                                            pendingUnconnectedReplyText = reply
                                            showNotConnectedDialog = true
                                        }
                                    )
                                    manualReplyText = TextFieldValue("")
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showDetailsSheet && conversation != null) {
        ChatReplySheet(
            conversation = conversation,
            defaultReplyCount = defaultReplyCount,
            onViewContact = onViewContact,
            onSave = { instructions, replyCount ->
                viewModel.updateConversationAiSettings(
                    groupKey = conversation.groupKey,
                    customPrompt = instructions,
                    replyCount = replyCount,
                    packageName = conversation.packageName,
                    title = conversation.title
                )
                showDetailsSheet = false
                Toast.makeText(context, "Settings saved", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showDetailsSheet = false }
        )
    }

    if (showDismissDialog && conversation != null) {
        val appName = AppNameResolver.getDisplayName(context, conversation.packageName)
        ConfirmSheet(
            title = "Clear this chat?",
            text = "The messages and this chat's reply settings are removed from Triqx only. The messages stay in $appName.",
            confirmText = "Clear chat",
            icon = TriqxIcons.DeleteSweep,
            onConfirm = {
                viewModel.dismissGroup(conversation)
                onNavigateBack()
            },
            onDismiss = { showDismissDialog = false }
        )
    }

    if (showNotConnectedDialog) {
        val account = EmailUtils.cleanEmail(conversation?.receiverIdentifier)?.ifBlank { null } ?: "This account"
        ConfirmSheet(
            title = "Email account not connected",
            text = "$account is not connected to Triqx. Connect it in Settings to send replies from here, " +
                "or copy this reply and open your email app.",
            confirmText = "Connect",
            icon = TriqxIcons.Email,
            isDestructive = false,
            onConfirm = { onNavigateToSettings?.invoke() },
            onDismiss = {
                showNotConnectedDialog = false
                // The reply was not sent, so put it back in the message box
                if (manualReplyText.text.isBlank()) {
                    manualReplyText = TextFieldValue(
                        pendingUnconnectedReplyText,
                        TextRange(pendingUnconnectedReplyText.length)
                    )
                }
            },
            cancelText = "Copy and open",
            onCancel = {
                showNotConnectedDialog = false
                clipboardManager.setText(AnnotatedString(pendingUnconnectedReplyText))
                conversation?.let { recordCopiedReply(viewModel, it, pendingUnconnectedReplyText) }
                val cleanEmail = EmailUtils.cleanEmail(conversation?.senderIdentifier)?.removePrefix("mailto:")?.trim()
                val titleStr = conversation?.contact?.displayName ?: conversation?.messages?.firstOrNull()?.senderName ?: conversation?.packageName
                val subject = if (titleStr?.startsWith("Re:", ignoreCase = true) == true) titleStr else "Re: $titleStr"

                val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:${cleanEmail ?: ""}")
                    if (!cleanEmail.isNullOrBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(cleanEmail))
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                    putExtra(Intent.EXTRA_TEXT, pendingUnconnectedReplyText)
                    conversation?.packageName?.let { setPackage(it) }
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }

                val sent = try { context.startActivity(emailIntent); true } catch (_: Exception) { false }
                if (!sent) {
                    val launchIntent = conversation?.packageName?.let { context.packageManager.getLaunchIntentForPackage(it) }
                    if (launchIntent != null) {
                        launchIntent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        context.startActivity(launchIntent)
                        Toast.makeText(context, "Copied reply! Opening app...", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Copied reply to clipboard", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    Toast.makeText(context, "Copied reply! Opening draft...", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    // Full-Screen Image Viewer Dialog
    if (fullScreenImageUri != null) {
        FullScreenImageViewerDialog(
            imageUri = fullScreenImageUri!!,
            onDismiss = { fullScreenImageUri = null }
        )
    }
}

private fun sendReply(
    viewModel: NotificationViewModel,
    context: android.content.Context,
    clipboardManager: androidx.compose.ui.platform.ClipboardManager,
    conversation: Conversation,
    replyText: String,
    onUnconnectedEmail: (String) -> Unit
) {
    val isEmailApp = EmailProvider.isEmailPackage(conversation.packageName)

    if (isEmailApp) {
        val cleanReceiver = EmailUtils.cleanEmail(conversation.receiverIdentifier)
        val isConnected = viewModel.isEmailAccountConnected(conversation.packageName, cleanReceiver)
        if (isConnected) {
            val emailAppName = when (EmailProvider.fromPackageName(conversation.packageName)) {
                EmailProvider.OUTLOOK -> "Outlook"
                EmailProvider.GMAIL -> "Gmail"
                null -> "Email"
            }
            Toast.makeText(context, "Sending via $emailAppName...", Toast.LENGTH_SHORT).show()
            viewModel.sendEmailReply(conversation, replyText) { success, errorMsg ->
                if (success) {
                    Toast.makeText(context, "Sent: $replyText", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Failed: ${errorMsg ?: "Check connection"}", Toast.LENGTH_LONG).show()
                }
            }
            return
        } else {
            onUnconnectedEmail(replyText)
            return
        }
    }

    val success = viewModel.replyToNotification(
        key = conversation.latestNotificationKey,
        replyMessage = replyText,
        packageName = conversation.packageName,
        contact = conversation.contact,
        senderIdentifier = EmailUtils.cleanEmail(conversation.senderIdentifier) ?: conversation.senderIdentifier,
        groupKey = conversation.groupKey
    )

    if (success) {
        Toast.makeText(context, "Sent: $replyText", Toast.LENGTH_SHORT).show()
    } else {
        recordCopiedReply(viewModel, conversation, replyText)

        clipboardManager.setText(AnnotatedString(replyText))
        val launchIntent = context.packageManager.getLaunchIntentForPackage(conversation.packageName)
        if (launchIntent != null) {
            Toast.makeText(context, "Copied reply! Opening app...", Toast.LENGTH_SHORT).show()
            context.startActivity(launchIntent)
        } else {
            Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
        }
    }
}

private fun recordCopiedReply(viewModel: NotificationViewModel, conversation: Conversation, replyText: String) {
    viewModel.recordOutgoingReply(
        packageName = conversation.packageName,
        replyText = replyText,
        sent = false,
        notificationKey = conversation.latestNotificationKey,
        contact = conversation.contact,
        senderIdentifier = EmailUtils.cleanEmail(conversation.senderIdentifier) ?: conversation.senderIdentifier,
        receiverIdentifier = EmailUtils.cleanEmail(conversation.receiverIdentifier) ?: conversation.receiverIdentifier,
        groupKey = conversation.groupKey
    )
}

/** A row in the conversation list: either a date separator or a message. */
private sealed interface ChatListItem {
    data class DayHeader(val id: String, val timestamp: Long) : ChatListItem

    /** [isFirstInGroup] is true when this message starts a run from the same sender. */
    data class Message(val message: ChatMessage, val isFirstInGroup: Boolean) : ChatListItem
}

/** Consecutive messages from one sender within this gap are visually grouped. */
private const val GROUP_GAP_MILLIS = 10 * 60 * 1000L

/**
 * Inserts a [ChatListItem.DayHeader] whenever the calendar day changes, and marks the
 * first message of each run from the same sender so the bubble can show the sender name
 * and its "tail" corner only once.
 */
private fun buildChatItems(messages: List<ChatMessage>): List<ChatListItem> {
    val result = ArrayList<ChatListItem>(messages.size + 8)
    var previousDay: java.time.LocalDate? = null
    var previous: ChatMessage? = null
    messages.forEach { message ->
        val day = ChatTime.dayOf(message.timestamp)
        val newDay = day != previousDay
        if (newDay) {
            // Position in the id keeps keys unique even if messages are not strictly ordered.
            result += ChatListItem.DayHeader(id = "day_${day}_${result.size}", timestamp = message.timestamp)
            previousDay = day
        }
        val prev = previous
        val sameSender = prev != null &&
            prev.isFromYou == message.isFromYou &&
            prev.senderName.equals(message.senderName, ignoreCase = true) &&
            message.timestamp - prev.timestamp in 0..GROUP_GAP_MILLIS
        result += ChatListItem.Message(message, isFirstInGroup = newDay || !sameSender)
        previous = message
    }
    return result
}

/** Centred date pill between messages, e.g. "Today", "Yesterday", "12 October". */
@Composable
private fun DaySeparator(label: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Dimens.SpacingMedium, bottom = Dimens.SpacingMicro),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(Dimens.ChipCornerRadius),
            color = chatColors().incoming,
            shadowElevation = 1.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Dimens.SpacingMedium, vertical = Dimens.SpacingMicro)
            )
        }
    }
}

/** Small button that appears when the user has scrolled up, to jump back to the newest message. */
@Composable
private fun JumpToLatestButton(visible: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut()
    ) {
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = chatColors().panel,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Icon(TriqxIcons.KeyboardArrowDown, contentDescription = "Jump to latest message")
        }
    }
}

/** AI reply suggestions: a title with a refresh button, and a row of chips that scrolls sideways. */
@Composable
private fun SmartReplies(
    replies: List<String>,
    isLoading: Boolean,
    onRegenerate: () -> Unit,
    onPick: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = Dimens.SpacingStandard, end = Dimens.SpacingMicro),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingCompact)
    ) {
        Icon(
            TriqxIcons.Reply,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(Dimens.IconSizeSmall)
        )
        Text(
            text = "Suggested replies",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onRegenerate, enabled = !isLoading) {
            Icon(
                TriqxIcons.Refresh,
                contentDescription = "Get new suggestions",
                modifier = Modifier.size(Dimens.IconSizeMedium)
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = Dimens.SpacingStandard),
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            isLoading -> listOf(132.dp, 176.dp, 104.dp).forEach { SmartReplyPlaceholder(it) }
            replies.isEmpty() -> Text(
                text = "Tap refresh to get suggestions",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> replies.forEach { reply -> SmartReplyChip(text = reply, onClick = { onPick(reply) }) }
        }
    }
}

@Composable
private fun SmartReplyChip(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(Dimens.ChipCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .widthIn(max = 260.dp)
                .padding(horizontal = Dimens.SpacingMedium, vertical = Dimens.SpacingCompact)
        )
    }
}

@Composable
private fun SmartReplyPlaceholder(width: Dp) {
    val transition = rememberInfiniteTransition(label = "replyPlaceholder")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 700), RepeatMode.Reverse),
        label = "replyPlaceholderAlpha"
    )
    Box(
        modifier = Modifier
            .width(width)
            .height(32.dp)
            .clip(RoundedCornerShape(Dimens.ChipCornerRadius))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = alpha))
    )
}

/**
 * Pill message box, the same height as the search bar, with a round send button beside it.
 * The box grows upwards for multi-line messages; the buttons stay on the bottom line.
 */
@Composable
private fun ReplyComposer(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    onSend: () -> Unit
) {
    val canSend = value.text.isNotBlank()
    // Single-line height equals the search bar: 20sp line + 15dp above and below = 50dp.
    val textVerticalPadding = (Dimens.SearchBarHeight - 20.dp) / 2
    val clearButtonSize = 38.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.SpacingStandard, vertical = Dimens.SpacingMicro),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
    ) {
        Surface(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = Dimens.SearchBarHeight),
            shape = RoundedCornerShape(Dimens.SearchBarHeight / 2),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Row(
                modifier = Modifier.padding(
                    start = Dimens.SpacingLarge,
                    end = if (value.text.isEmpty()) Dimens.SpacingLarge else Dimens.SpacingCompact
                ),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMicro)
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = false,
                    maxLines = 6,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = textVerticalPadding),
                    decorationBox = { innerTextField ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (value.text.isEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            innerTextField()
                        }
                    }
                )
                if (value.text.isNotEmpty()) {
                    IconButton(
                        onClick = { onValueChange(TextFieldValue("")) },
                        modifier = Modifier
                            .padding(bottom = (Dimens.SearchBarHeight - clearButtonSize) / 2)
                            .size(clearButtonSize)
                    ) {
                        Icon(
                            TriqxIcons.Clear,
                            contentDescription = "Clear text",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(Dimens.IconSizeMedium)
                        )
                    }
                }
            }
        }
        FilledIconButton(
            onClick = onSend,
            enabled = canSend,
            modifier = Modifier.size(Dimens.SearchBarHeight),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                disabledContainerColor = chatColors().sendDisabled,
                disabledContentColor = chatColors().onSendDisabled
            )
        ) {
            Icon(
                TriqxIcons.SendHorizontal,
                contentDescription = "Send message",
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GoogleMessageBubble(
    message: ChatMessage,
    groupTitle: String,
    isFirstInGroup: Boolean = true,
    searchQuery: String = "",
    isCurrentMatch: Boolean = false,
    onImageClick: ((String) -> Unit)? = null,
    onLongPress: ((ChatMessage) -> Unit)? = null
) {
    val formattedTime = remember(message.timestamp) {
        ChatTime.bubbleTime(message.timestamp)
    }
    val isFromYou = message.isFromYou
    // Sender names only matter in group chats, and only on the first bubble of a run.
    val showSenderName = isFirstInGroup && !isFromYou && message.senderName.isNotBlank() &&
        !message.senderName.equals(groupTitle, ignoreCase = true) &&
        !message.senderName.equals("You", ignoreCase = true)

    val round = 18.dp
    val tail = if (isFirstInGroup) 4.dp else round
    val bubbleShape = if (isFromYou) {
        RoundedCornerShape(topStart = round, topEnd = tail, bottomEnd = round, bottomStart = round)
    } else {
        RoundedCornerShape(topStart = tail, topEnd = round, bottomEnd = round, bottomStart = round)
    }

    // Your messages: solid ink bubble. Theirs: a light card on the wallpaper.
    val bubbleColor = if (isFromYou) MaterialTheme.colorScheme.primary
    else chatColors().incoming
    val textColor = if (isFromYou) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onSurface
    val subTextColor = if (isFromYou) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
    else MaterialTheme.colorScheme.onSurfaceVariant

    fun highlighted(text: String) = highlightMatches(text, searchQuery, isCurrentMatch, textColor, bubbleColor)

    val maxBubbleWidth = (LocalConfiguration.current.screenWidthDp * 0.8f).dp

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = if (isFirstInGroup) Dimens.SpacingSmall else Dimens.SpacingNano),
        horizontalAlignment = if (isFromYou) Alignment.End else Alignment.Start
    ) {
        if (showSenderName) {
            Text(
                text = message.senderName,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = Dimens.SpacingMedium, bottom = Dimens.SpacingNano)
            )
        }

        Surface(
            shape = bubbleShape,
            color = bubbleColor,
            modifier = Modifier
                .widthIn(max = maxBubbleWidth)
                .shadow(1.dp, bubbleShape)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {},
                    onLongClick = { onLongPress?.invoke(message) }
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = Dimens.SpacingMedium, vertical = Dimens.SpacingSmall)) {
                message.subject?.let { subject ->
                    Text(
                        text = highlighted(subject),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isFromYou) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(bottom = Dimens.SpacingMicro)
                    )
                }

                if (!message.mediaUri.isNullOrBlank()) {
                    coil.compose.AsyncImage(
                        model = message.mediaUri,
                        contentDescription = "Image attachment",
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 240.dp)
                            .clip(RoundedCornerShape(Dimens.SpacingMedium))
                            .clickable { onImageClick?.invoke(message.mediaUri) }
                    )
                    Spacer(Modifier.height(Dimens.SpacingCompact))
                }

                if (message.bodyText.isNotBlank()) {
                    Text(
                        text = highlighted(message.bodyText),
                        style = MaterialTheme.typography.bodyMedium,
                        color = textColor
                    )
                } else if (message.mediaUri.isNullOrBlank()) {
                    Text(
                        text = "No text content",
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = subTextColor
                    )
                }

                Text(
                    text = if (message.copiedOnly) "Copied, not sent by Triqx  ·  $formattedTime" else formattedTime,
                    style = MaterialTheme.typography.labelSmall,
                    color = subTextColor,
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(top = Dimens.SpacingNano)
                )
            }
        }
    }
}

@Composable
fun FullScreenImageViewerDialog(
    imageUri: String,
    onDismiss: () -> Unit
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            coil.compose.AsyncImage(
                model = imageUri,
                contentDescription = "Full Screen Image",
                contentScale = androidx.compose.ui.layout.ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(48.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
            ) {
                Icon(
                    imageVector = TriqxIcons.Close,
                    contentDescription = "Close",
                    tint = Color.White
                )
            }
        }
    }
}
