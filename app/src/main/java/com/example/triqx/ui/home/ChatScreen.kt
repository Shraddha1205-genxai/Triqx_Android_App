package com.example.triqx.ui.home

import com.example.triqx.ui.theme.TriqxIcons
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import com.example.triqx.ui.components.AppIcon
import com.example.triqx.ui.notifications.Conversation
import com.example.triqx.ui.notifications.NotificationViewModel
import com.example.triqx.service.email.EmailProvider
import com.example.triqx.utils.EmailUtils
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.components.ChatTime
import com.example.triqx.ui.components.DockFadeEdge
import com.example.triqx.ui.navigation.TriqxBottomBarHeight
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
    val cachedReplies by viewModel.cachedReplies.collectAsStateWithLifecycle()
    val loadingGroups by viewModel.loadingGroups.collectAsStateWithLifecycle()

    // Find active conversation matching groupKey
    val conversation = groups.find { it.groupKey == groupKey }
    val smartReplies = cachedReplies[groupKey] ?: emptyList()
    val isLoadingReplies = loadingGroups[groupKey] == true

    var manualReplyText by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var showDismissDialog by remember { mutableStateOf(false) }
    var showNotConnectedDialog by remember { mutableStateOf(false) }
    var showDetailsSheet by remember { mutableStateOf(false) }
    var pendingUnconnectedReplyText by remember { mutableStateOf("") }
    var fullScreenImageUri by remember { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()

    // Chronological messages (oldest first -> newest last at bottom)
    val chronologicalMessages = remember(conversation?.messages) {
        conversation?.messages?.reversed() ?: emptyList()
    }

    // Messages with a date separator before the first message of each day
    val chatItems = remember(chronologicalMessages) { buildChatItems(chronologicalMessages) }

    var showOverflowMenu by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Source app name (e.g. "WhatsApp") for the header subtitle
    val appLabel = remember(conversation?.packageName) {
        conversation?.packageName?.let { pkg ->
            runCatching {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrNull()
        }
    }

    // Hairline under the header only while older messages are scrolled beneath it
    val showTopDivider by remember { derivedStateOf { listState.canScrollBackward } }

    // Show "jump to latest" once the newest messages are scrolled out of view
    val showJumpToLatest by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && lastVisible < info.totalItemsCount - 2
        }
    }

    // Auto-scroll to latest message when messages update or keyboard opens
    val isImeVisible = WindowInsets.isImeVisible
    LaunchedEffect(chronologicalMessages.size, isImeVisible) {
        if (chronologicalMessages.isNotEmpty()) {
            listState.animateScrollToItem(chatItems.lastIndex)
        }
    }

    Scaffold(
        topBar = {
          Column {
            TopAppBar(
                title = {
                    if (conversation != null) {
                        ConversationTitle(
                            conversation = conversation,
                            appLabel = appLabel,
                            onClick = { showDetailsSheet = true }
                        )
                    } else {
                        Text("Chat", fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(TriqxIcons.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (conversation != null) {
                        IconButton(onClick = { showDetailsSheet = true }) {
                            Icon(
                                TriqxIcons.Tune,
                                contentDescription = "Reply settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box {
                            IconButton(onClick = { showOverflowMenu = true }) {
                                Icon(
                                    TriqxIcons.MoreVert,
                                    contentDescription = "More options",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                if (conversation.contact != null) {
                                    DropdownMenuItem(
                                        text = { Text("View contact") },
                                        leadingIcon = { Icon(TriqxIcons.Contacts, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            onViewContact("contact_id_${conversation.contact.id}")
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Clear conversation", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            TriqxIcons.DeleteSweep,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showDismissDialog = true
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
            if (showTopDivider) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
          }
        },
        contentWindowInsets = WindowInsets.navigationBars.union(WindowInsets.ime),
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (conversation == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (groups.isEmpty()) {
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
                                top = Dimens.SpacingSmall,
                                bottom = Dimens.SpacingMedium
                            )
                        ) {
                            items(
                                items = chatItems,
                                key = { item ->
                                    when (item) {
                                        is ChatListItem.DayHeader -> item.id
                                        is ChatListItem.Message ->
                                            "${item.message.timestamp}_${item.message.senderName}_${item.message.bodyText.hashCode()}"
                                    }
                                }
                            ) { item ->
                                when (item) {
                                    is ChatListItem.DayHeader -> DaySeparator(ChatTime.dayLabel(item.timestamp))
                                    is ChatListItem.Message -> GoogleMessageBubble(
                                        message = item.message,
                                        groupTitle = conversation.title,
                                        isFirstInGroup = item.isFirstInGroup,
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

                        // Same soft fade as above the docked search bar on pages with a bottom bar
                        DockFadeEdge(modifier = Modifier.align(Alignment.BottomCenter))

                        JumpToLatestButton(
                            visible = showJumpToLatest,
                            onClick = { scope.launch { listState.animateScrollToItem(chatItems.lastIndex) } },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(Dimens.SpacingStandard)
                        )
                    }
                }

                // Composer + suggested replies. Laid out like the docked search bar on pages with a
                // bottom bar: the input pill sits where the search bar is, and the reply chips take
                // the bottom bar's place underneath it.
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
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
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(TriqxBottomBarHeight),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            SmartRepliesBar(
                                replies = smartReplies,
                                isLoading = isLoadingReplies,
                                onRegenerate = { viewModel.regenerateRepliesForGroup(conversation) },
                                onPick = { replyText ->
                                    manualReplyText = TextFieldValue(replyText, TextRange(replyText.length))
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Conversation Details & AI Settings Bottom Sheet
    if (showDetailsSheet && conversation != null) {
        var customPromptInput by remember(conversation.customPrompt) {
            mutableStateOf(conversation.customPrompt ?: "")
        }
        var selectedReplyCount by remember(conversation.replyCount) {
            mutableIntStateOf(conversation.replyCount ?: 3)
        }

        ModalBottomSheet(
            onDismissRequest = { showDetailsSheet = false },
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 36.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top Conversation Info Header
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Surface(
                        modifier = Modifier.size(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shadowElevation = 1.dp
                    ) {
                        AppIcon(
                            packageName = conversation.packageName,
                            appName = conversation.title,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = conversation.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (conversation.contact != null) {
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "VIP",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }

                        val cleanSender = EmailUtils.cleanEmail(conversation.senderIdentifier)
                        val cleanReceiver = EmailUtils.cleanEmail(conversation.receiverIdentifier)
                        val showSender = !cleanSender.isNullOrBlank() && !cleanSender.equals(conversation.title, ignoreCase = true)
                        val showReceiver = !cleanReceiver.isNullOrBlank()

                        if (showSender || showReceiver) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (showSender) {
                                    Text(
                                        text = cleanSender!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                                if (showSender && showReceiver) {
                                    Text(
                                        text = "•",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                    )
                                }
                                if (showReceiver) {
                                    Text(
                                        text = "to: $cleanReceiver",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                }
                            }
                        }
                    }
                }

                if (conversation.contact != null) {
                    OutlinedButton(
                        onClick = {
                            showDetailsSheet = false
                            onViewContact("contact_id_${conversation.contact.id}")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(TriqxIcons.Contacts, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("View Contact")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                // Number of Replies Selector (1 to 5)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Replies",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        (1..5).forEach { count ->
                            FilterChip(
                                selected = selectedReplyCount == count,
                                onClick = { selectedReplyCount = count },
                                label = {
                                    Text(
                                        text = "$count",
                                        fontWeight = if (selectedReplyCount == count) FontWeight.Bold else FontWeight.Normal,
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Prompt Field
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Prompt",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    OutlinedTextField(
                        value = customPromptInput,
                        onValueChange = { customPromptInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        shape = Dimens.InputShape,
                        placeholder = { Text("Add instructions for this chat...") },
                        minLines = 2,
                        maxLines = 4
                    )
                }

                // Actions (Save, Reset)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!conversation.customPrompt.isNullOrBlank() || conversation.replyCount != null) {
                        OutlinedButton(
                            onClick = {
                                viewModel.updateConversationAiSettings(
                                    groupKey = conversation.groupKey,
                                    customPrompt = null,
                                    replyCount = null,
                                    packageName = conversation.packageName,
                                    title = conversation.title
                                )
                                showDetailsSheet = false
                                Toast.makeText(context, "Reset to defaults", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Reset", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    Button(
                        onClick = {
                            val cleanPrompt = customPromptInput.trim().ifBlank { null }
                            viewModel.updateConversationAiSettings(
                                groupKey = conversation.groupKey,
                                customPrompt = cleanPrompt,
                                replyCount = selectedReplyCount,
                                packageName = conversation.packageName,
                                title = conversation.title
                            )
                            showDetailsSheet = false
                            Toast.makeText(context, "Settings saved", Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Dismiss Dialog
    if (showDismissDialog && conversation != null) {
        AlertDialog(
            onDismissRequest = { showDismissDialog = false },
            title = { Text("Dismiss Conversation?", fontWeight = FontWeight.Bold) },
            text = { Text("This will clear this thread from your priority feed.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.dismissGroup(conversation)
                        showDismissDialog = false
                        onNavigateBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDismissDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showNotConnectedDialog) {
        val accountDisplay = EmailUtils.cleanEmail(conversation?.receiverIdentifier)?.ifBlank { null } ?: "Email"
        AlertDialog(
            onDismissRequest = { showNotConnectedDialog = false },
            title = {
                Text("Account Not Connected", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = "Account '$accountDisplay' is not connected. Connect your Google account in Settings for 1-stage AI replies, or copy the reply and open the email app.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNotConnectedDialog = false
                        onNavigateToSettings?.invoke()
                    }
                ) {
                    Text("Connect Account")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        showNotConnectedDialog = false
                        clipboardManager.setText(AnnotatedString(pendingUnconnectedReplyText))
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
                ) {
                    Text("Copy & Open App")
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
    val isEmailApp = conversation.packageName.let { pkg ->
        pkg.contains("gm") || pkg.contains("email") || pkg.contains("outlook") || pkg.contains("mail")
    }

    if (isEmailApp) {
        val cleanReceiver = EmailUtils.cleanEmail(conversation.receiverIdentifier)
        val isConnected = viewModel.isEmailAccountConnected(conversation.packageName, cleanReceiver)
        if (isConnected) {
            val emailAppName = when {
                conversation.packageName.contains("outlook", ignoreCase = true) -> "Outlook"
                conversation.packageName.contains("gm", ignoreCase = true) || conversation.packageName.contains("gmail", ignoreCase = true) -> "Gmail"
                else -> EmailProvider.fromPackageName(conversation.packageName)?.displayName ?: "Email"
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
        viewModel.recordOutgoingReply(
            packageName = conversation.packageName,
            replyText = replyText,
            notificationKey = conversation.latestNotificationKey,
            contact = conversation.contact,
            senderIdentifier = EmailUtils.cleanEmail(conversation.senderIdentifier) ?: conversation.senderIdentifier,
            receiverIdentifier = EmailUtils.cleanEmail(conversation.receiverIdentifier) ?: conversation.receiverIdentifier,
            groupKey = conversation.groupKey
        )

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
            color = MaterialTheme.colorScheme.surfaceContainerHigh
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

/**
 * Header title: app icon, name, VIP badge and one subtitle line. Email threads show the
 * addresses; chats show the source app and when the last message arrived.
 */
@Composable
private fun ConversationTitle(
    conversation: Conversation,
    appLabel: String?,
    onClick: () -> Unit
) {
    val senderEmail = EmailUtils.cleanEmail(conversation.senderIdentifier)
        ?.takeIf { it.isNotBlank() && !it.equals(conversation.title, ignoreCase = true) }
    val receiverEmail = EmailUtils.cleanEmail(conversation.receiverIdentifier)?.takeIf { it.isNotBlank() }
    val lastActivity = remember(conversation.latestTimestamp) {
        val label = ChatTime.listLabel(conversation.latestTimestamp)
        "Last message " + if (label == "Yesterday") "yesterday" else label
    }
    val subtitle = if (senderEmail != null || receiverEmail != null) {
        listOfNotNull(senderEmail, receiverEmail?.let { "to $it" }).joinToString("  ·  ")
    } else {
        listOfNotNull(appLabel, lastActivity).joinToString("  ·  ")
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.SpacingMedium))
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.SpacingMicro, vertical = Dimens.SpacingMicro)
    ) {
        // Same squircle app icon as the Home list
        AppIcon(
            packageName = conversation.packageName,
            appName = conversation.title,
            modifier = Modifier
                .size(Dimens.IconSizeAvatar)
                .clip(Dimens.SquircleShape)
        )

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingCompact)
            ) {
                Text(
                    text = conversation.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (conversation.contact != null) {
                    VipBadge()
                }
            }
            if (subtitle.isNotBlank()) {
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
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Icon(TriqxIcons.KeyboardArrowDown, contentDescription = "Jump to latest message")
        }
    }
}

/** How far the suggestion row must be pulled right to regenerate, and the furthest it can travel. */
private val PullThreshold = 64.dp
private val PullMax = 96.dp

/**
 * AI reply suggestions in a horizontally scrolling row, with no header or button:
 * pull the row to the right (from its start) and release to generate new suggestions.
 * A refresh icon is revealed while pulling, with a haptic tick once release will trigger it.
 */
@Composable
private fun SmartRepliesBar(
    replies: List<String>,
    isLoading: Boolean,
    onRegenerate: () -> Unit,
    onPick: (String) -> Unit
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val thresholdPx = with(density) { PullThreshold.toPx() }
    val maxPullPx = with(density) { PullMax.toPx() }
    val currentOnRegenerate by rememberUpdatedState(onRegenerate)
    val currentIsLoading by rememberUpdatedState(isLoading)

    var pullPx by remember { mutableFloatStateOf(0f) }
    val progress = (pullPx / thresholdPx).coerceIn(0f, 1f)
    val armed = pullPx >= thresholdPx

    LaunchedEffect(armed) {
        if (armed) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val pullConnection = remember(thresholdPx, maxPullPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Dragging back to the left first undoes the pull, before scrolling the chips.
                if (pullPx > 0f && available.x < 0f) {
                    val used = maxOf(available.x, -pullPx)
                    pullPx += used
                    return Offset(used, 0f)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // The row is already at its start and the finger keeps moving right: grow the pull.
                if (source == NestedScrollSource.UserInput && available.x > 0f && !currentIsLoading) {
                    pullPx = (pullPx + available.x * 0.5f).coerceAtMost(maxPullPx)
                    return Offset(available.x, 0f)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullPx <= 0f) return Velocity.Zero
                if (pullPx >= thresholdPx) currentOnRegenerate()
                animate(initialValue = pullPx, targetValue = 0f) { value, _ -> pullPx = value }
                return available
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("Regenerate reply suggestions") {
                        currentOnRegenerate()
                        true
                    }
                )
            }
    ) {
        // Revealed behind the chips as they are pulled
        Icon(
            imageVector = TriqxIcons.Refresh,
            contentDescription = null,
            tint = if (armed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = Dimens.SpacingStandard)
                .size(Dimens.IconSizeMedium)
                .graphicsLayer {
                    alpha = progress
                    rotationZ = progress * 270f
                    scaleX = 0.6f + 0.4f * progress
                    scaleY = 0.6f + 0.4f * progress
                }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(pullPx.roundToInt(), 0) }
                .nestedScroll(pullConnection)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = Dimens.SpacingStandard),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                isLoading -> listOf(132.dp, 176.dp, 104.dp).forEach { SmartReplyPlaceholder(it) }
                replies.isEmpty() -> Row(
                    modifier = Modifier.padding(vertical = Dimens.SpacingSmall),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMicro)
                ) {
                    Icon(
                        TriqxIcons.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Pull right to get reply suggestions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> replies.forEach { reply -> SmartReplyChip(text = reply, onClick = { onPick(reply) }) }
            }
        }
    }
}

@Composable
private fun SmartReplyChip(text: String, onClick: () -> Unit) {
    val borderBrush = Brush.horizontalGradient(
        listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
        )
    )
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(Dimens.ChipCornerRadius),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, borderBrush)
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
 * Full-width pill composer with the send button inside it. Same height, colour and side insets
 * as the docked search bar, so the input sits exactly where the search bar does on other pages.
 * It grows upwards for multi-line messages; the buttons stay on the bottom line.
 */
@Composable
private fun ReplyComposer(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    placeholder: String,
    onSend: () -> Unit
) {
    val canSend = value.text.isNotBlank()
    val sendContainer by animateColorAsState(
        targetValue = if (canSend) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "sendContainer"
    )
    val sendContent by animateColorAsState(
        targetValue = if (canSend) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        label = "sendContent"
    )
    // Single-line height equals the search bar: 20sp line + 15dp above and below = 50dp.
    val textVerticalPadding = (Dimens.SearchBarHeight - 20.dp) / 2
    val buttonSize = 38.dp
    val buttonBottomInset = (Dimens.SearchBarHeight - buttonSize) / 2

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = Dimens.SpacingStandard,
                end = Dimens.SpacingStandard,
                top = Dimens.SpacingMicro,
                bottom = Dimens.SpacingMicro
            )
            .heightIn(min = Dimens.SearchBarHeight),
        shape = RoundedCornerShape(Dimens.SearchBarHeight / 2),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(start = Dimens.SpacingLarge, end = Dimens.SpacingCompact),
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
                        .padding(bottom = buttonBottomInset)
                        .size(buttonSize)
                ) {
                    Icon(
                        TriqxIcons.Clear,
                        contentDescription = "Clear text",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(Dimens.IconSizeMedium)
                    )
                }
            }
            FilledIconButton(
                onClick = onSend,
                enabled = canSend,
                modifier = Modifier
                    .padding(bottom = buttonBottomInset)
                    .size(buttonSize),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = sendContainer,
                    contentColor = sendContent,
                    disabledContainerColor = sendContainer,
                    disabledContentColor = sendContent
                )
            ) {
                Icon(
                    TriqxIcons.Send,
                    contentDescription = "Send message",
                    modifier = Modifier.size(Dimens.IconSizeSmall + 2.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GoogleMessageBubble(
    message: ChatMessage,
    groupTitle: String,
    isFirstInGroup: Boolean = true,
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

    val round = 16.dp
    val tail = if (isFirstInGroup) 4.dp else round
    val bubbleShape = if (isFromYou) {
        RoundedCornerShape(topStart = round, topEnd = tail, bottomEnd = round, bottomStart = round)
    } else {
        RoundedCornerShape(topStart = tail, topEnd = round, bottomEnd = round, bottomStart = round)
    }

    // Your messages: solid ink bubble. Theirs: light grey.
    val bubbleColor = if (isFromYou) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.surfaceContainerHigh
    val textColor = if (isFromYou) MaterialTheme.colorScheme.onPrimary
    else MaterialTheme.colorScheme.onSurface
    val subTextColor = if (isFromYou) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
    else MaterialTheme.colorScheme.onSurfaceVariant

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
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {},
                    onLongClick = { onLongPress?.invoke(message) }
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = Dimens.SpacingMedium, vertical = Dimens.SpacingSmall)) {
                if (!message.subText.isNullOrBlank()) {
                    val subjectDisplay = message.subText.removePrefix("Subject:").trim()
                    Text(
                        text = subjectDisplay,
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
                        text = message.bodyText,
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
                    text = formattedTime,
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
                    .size(40.dp)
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
