package com.example.triqx.ui.priority

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.triqx.data.local.ObligationEntity
import com.example.triqx.data.local.ObligationUrgency
import com.example.triqx.ui.components.M3ExpressivePillTabSwitcher
import com.example.triqx.ui.components.TriqxEmptyState
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons
import com.example.triqx.ui.theme.urgencyColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

/** Below this AI confidence an item is flagged "Needs review". */
private const val LOW_CONFIDENCE = 0.6f

/** Breathing room after the last item of a list. */
private val ListEndPadding = 24.dp

/** Corner radius of a group of rows, and the smaller radius where rows meet inside it. */
private val GroupOuterRadius = 18.dp
private val GroupInnerRadius = 4.dp

private enum class PriorityTab(val label: String) { Open("Open"), Done("Done") }

private data class PrioritySection(val bucket: DueBucket, val items: List<ObligationEntity>)

/**
 * Priority Manager: a calm, grouped to-do list.
 *
 * Each section (Overdue, Today, Tomorrow…) is one rounded group of rows. A row is just a
 * completion circle (coloured by urgency), the title, one line of context, and the amount.
 * Tap the circle (or swipe right) to finish an item; tap the row for everything else
 * (open the chat, snooze, dismiss, delete) in a bottom sheet. Every change can be undone.
 */
@Composable
fun PriorityScreen(
    viewModel: PriorityViewModel,
    onOpenChat: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val active by viewModel.activeObligations.collectAsStateWithLifecycle()
    val completed by viewModel.completedObligations.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(PriorityTab.Open) }
    var sheetItemId by rememberSaveable { mutableStateOf<Long?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val now = rememberNow()

    val overdueCount = remember(active, now) { active.count { PriorityTime.isOverdue(it.dueTimestamp, now) } }
    val dueTodayCount = remember(active, now) {
        active.count { PriorityTime.bucketFor(it.dueTimestamp, now) == DueBucket.Today }
    }
    val sections = remember(active, now) { groupIntoSections(active, now) }

    fun showUndo(message: String, undo: () -> Unit) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) undo()
        }
    }

    val actions = ObligationActions(
        markDone = { ob ->
            viewModel.markDone(ob.id)
            showUndo("Marked as done") { viewModel.restore(ob.id) }
        },
        dismiss = { ob ->
            viewModel.dismiss(ob.id)
            showUndo("Dismissed") { viewModel.restore(ob.id) }
        },
        snooze = { ob, option ->
            val previousDue = ob.dueTimestamp
            viewModel.snooze(ob.id, option.at)
            showUndo("Snoozed until ${option.hint}") { viewModel.setDueTimestamp(ob.id, previousDue) }
        },
        delete = { ob ->
            viewModel.delete(ob.id)
            showUndo("Deleted") { viewModel.reinsert(ob) }
        },
        openChat = { ob -> ob.conversationKey?.let(onOpenChat) }
    )

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
                .statusBarsPadding()
        ) {
            PriorityHeader(
                openCount = active.size,
                overdueCount = overdueCount,
                dueTodayCount = dueTodayCount
            )

            M3ExpressivePillTabSwitcher(
                tabs = PriorityTab.entries,
                selectedTab = tab,
                onTabSelected = { tab = it },
                tabLabel = { it.label },
                tabBadgeCount = { if (it == PriorityTab.Open) active.size else 0 },
                modifier = Modifier.padding(
                    horizontal = Dimens.SpacingStandard,
                    vertical = Dimens.SpacingSmall
                )
            )

            when (tab) {
                PriorityTab.Open -> OpenList(
                    sections = sections,
                    now = now,
                    onComplete = actions.markDone,
                    onDismiss = actions.dismiss,
                    onOpenDetails = { sheetItemId = it.id }
                )
                PriorityTab.Done -> DoneList(
                    items = completed,
                    now = now,
                    onRestore = { viewModel.restore(it.id) }
                )
            }
        }
    }

    // Look the item up again so the sheet always shows current data (and closes if it is gone).
    val sheetItem = sheetItemId?.let { id -> active.firstOrNull { it.id == id } }
    if (sheetItem != null) {
        val chatTitle by produceState<String?>(null, sheetItem.conversationKey) {
            value = sheetItem.conversationKey?.let { viewModel.chatTitle(it) }
        }
        ObligationSheet(
            obligation = sheetItem,
            chatTitle = chatTitle,
            now = now,
            actions = actions,
            onClose = { sheetItemId = null }
        )
    } else if (sheetItemId != null && active.isNotEmpty()) {
        LaunchedEffect(sheetItemId) { sheetItemId = null }
    }
}

/** Everything a row or the sheet can do, bundled so it can be passed down in one argument. */
private class ObligationActions(
    val markDone: (ObligationEntity) -> Unit,
    val dismiss: (ObligationEntity) -> Unit,
    val snooze: (ObligationEntity, SnoozeOption) -> Unit,
    val delete: (ObligationEntity) -> Unit,
    val openChat: (ObligationEntity) -> Unit
)

/** Current time, refreshed every minute and when the app comes back, so "Due in 5 min" and the sections stay correct. */
@Composable
internal fun rememberNow(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                now = System.currentTimeMillis()
                delay(60_000L)
            }
        }
    }
    return now
}

private fun groupIntoSections(items: List<ObligationEntity>, now: Long): List<PrioritySection> =
    items.groupBy { PriorityTime.bucketFor(it.dueTimestamp, now) }
        .map { (bucket, list) ->
            PrioritySection(
                bucket = bucket,
                items = list.sortedWith(
                    compareBy<ObligationEntity> { it.urgency.ordinal }
                        .thenBy { it.dueTimestamp ?: Long.MAX_VALUE }
                        .thenByDescending { it.createdAt }
                )
            )
        }
        .sortedBy { it.bucket.ordinal }

/** Rounded only on the outside of a group, so stacked rows read as one block. */
internal fun groupShape(index: Int, count: Int): Shape = RoundedCornerShape(
    topStart = if (index == 0) GroupOuterRadius else GroupInnerRadius,
    topEnd = if (index == 0) GroupOuterRadius else GroupInnerRadius,
    bottomStart = if (index == count - 1) GroupOuterRadius else GroupInnerRadius,
    bottomEnd = if (index == count - 1) GroupOuterRadius else GroupInnerRadius
)

// ─── Header ──────────────────────────────────────────────────────────────────

@Composable
private fun PriorityHeader(openCount: Int, overdueCount: Int, dueTodayCount: Int) {
    val error = MaterialTheme.colorScheme.error
    val summary = buildAnnotatedString {
        if (openCount == 0) {
            append("Nothing needs your attention")
            return@buildAnnotatedString
        }
        append("$openCount open")
        if (overdueCount > 0) {
            append("  ·  ")
            withStyle(SpanStyle(color = error, fontWeight = FontWeight.SemiBold)) {
                append("$overdueCount overdue")
            }
        }
        if (dueTodayCount > 0) {
            append("  ·  ")
            append("$dueTodayCount due today")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Dimens.SpacingStandard, vertical = Dimens.SpacingSmall)
    ) {
        Text(
            text = "Priority Manager",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(Dimens.SpacingMicro))
        Text(
            text = summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ─── Open tab ────────────────────────────────────────────────────────────────

@Composable
private fun OpenList(
    sections: List<PrioritySection>,
    now: Long,
    onComplete: (ObligationEntity) -> Unit,
    onDismiss: (ObligationEntity) -> Unit,
    onOpenDetails: (ObligationEntity) -> Unit
) {
    if (sections.isEmpty()) {
        TriqxEmptyState(
            icon = TriqxIcons.TaskAlt,
            title = "You're all caught up",
            description = "Bills, deadlines and promises Triqx finds in your messages will show up here.",
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = ListEndPadding)
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Dimens.SpacingStandard,
            end = Dimens.SpacingStandard,
            top = Dimens.SpacingMicro,
            bottom = ListEndPadding
        )
    ) {
        sections.forEachIndexed { sectionIndex, section ->
            item(key = "header_${section.bucket.name}") {
                SectionHeader(
                    bucket = section.bucket,
                    count = section.items.size,
                    isFirst = sectionIndex == 0,
                    modifier = Modifier.animateItem()
                )
            }
            itemsIndexed(section.items, key = { _, item -> item.id }) { index, obligation ->
                val shape = groupShape(index, section.items.size)
                SwipeableRow(
                    shape = shape,
                    onSwipeDone = { onComplete(obligation) },
                    onSwipeDismiss = { onDismiss(obligation) },
                    modifier = Modifier
                        .animateItem()
                        .padding(top = if (index == 0) 0.dp else 2.dp)
                ) {
                    ObligationRow(
                        obligation = obligation,
                        now = now,
                        shape = shape,
                        onComplete = { onComplete(obligation) },
                        onClick = { onOpenDetails(obligation) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(bucket: DueBucket, count: Int, isFirst: Boolean, modifier: Modifier = Modifier) {
    val color = if (bucket == DueBucket.Overdue) MaterialTheme.colorScheme.error
    else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = Dimens.SpacingMicro,
                top = if (isFirst) Dimens.SpacingSmall else Dimens.SpacingLarge,
                bottom = Dimens.SpacingSmall
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingCompact)
    ) {
        Text(
            text = bucket.label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = color
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.labelLarge,
            color = color.copy(alpha = 0.6f)
        )
    }
}

/** One item: completion circle, title, a single line of context, and the amount if any. */
@Composable
private fun ObligationRow(
    obligation: ObligationEntity,
    now: Long,
    shape: Shape,
    onComplete: () -> Unit,
    onClick: () -> Unit
) {
    val isOverdue = PriorityTime.isOverdue(obligation.dueTimestamp, now)
    val dueLabel = PriorityTime.dueLabel(obligation.dueTimestamp, now)
    val error = MaterialTheme.colorScheme.error
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val review = MaterialTheme.colorScheme.tertiary

    val context = buildAnnotatedString {
        val parts = mutableListOf<() -> Unit>()
        if (obligation.identity.isNotBlank()) parts += { append(obligation.identity) }
        if (dueLabel != null) parts += {
            if (isOverdue) withStyle(SpanStyle(color = error, fontWeight = FontWeight.Medium)) { append(dueLabel) }
            else append(dueLabel)
        }
        if (obligation.confidence < LOW_CONFIDENCE) parts += {
            withStyle(SpanStyle(color = review)) { append("Needs review") }
        }
        parts.forEachIndexed { i, add ->
            if (i > 0) append("  ·  ")
            add()
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(start = Dimens.SpacingMicro, end = Dimens.SpacingStandard, top = Dimens.SpacingSmall, bottom = Dimens.SpacingSmall),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompletionCircle(urgency = obligation.urgency, onClick = onComplete)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = Dimens.SpacingMicro)
        ) {
            Text(
                text = obligation.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (context.isNotEmpty()) {
                Text(
                    text = context,
                    style = MaterialTheme.typography.bodySmall,
                    color = muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        obligation.amount?.let { amount ->
            Spacer(Modifier.width(Dimens.SpacingSmall))
            Text(
                text = formatAmount(amount),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** Empty ring to tick an item off. Its colour carries the urgency, so the row needs no badge. */
@Composable
private fun CompletionCircle(urgency: ObligationUrgency, onClick: () -> Unit) {
    val ring = urgencyColors(urgency).accent
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics { contentDescription = "Mark as done (${urgency.displayName} priority)" },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .border(width = 2.dp, color = ring, shape = CircleShape)
        )
    }
}

private data class SwipeVisual(
    val container: Color,
    val content: Color,
    val icon: ImageVector?,
    val label: String,
    val alignment: Alignment
)

/** Swipe right to mark done, swipe left to dismiss. Both can be undone from the snackbar. */
@Composable
private fun SwipeableRow(
    shape: Shape,
    onSwipeDone: () -> Unit,
    onSwipeDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val state = rememberSwipeToDismissBoxState()
    val currentOnDone by rememberUpdatedState(onSwipeDone)
    val currentOnDismiss by rememberUpdatedState(onSwipeDismiss)

    LaunchedEffect(state.currentValue) {
        when (state.currentValue) {
            SwipeToDismissBoxValue.StartToEnd -> currentOnDone()
            SwipeToDismissBoxValue.EndToStart -> currentOnDismiss()
            SwipeToDismissBoxValue.Settled -> Unit
        }
    }

    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        backgroundContent = {
            val visual = when (state.dismissDirection) {
                SwipeToDismissBoxValue.StartToEnd -> SwipeVisual(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.onPrimary,
                    TriqxIcons.Check, "Done", Alignment.CenterStart
                )
                SwipeToDismissBoxValue.EndToStart -> SwipeVisual(
                    MaterialTheme.colorScheme.surfaceContainerHighest,
                    MaterialTheme.colorScheme.onSurfaceVariant,
                    TriqxIcons.Close, "Dismiss", Alignment.CenterEnd
                )
                SwipeToDismissBoxValue.Settled -> SwipeVisual(
                    Color.Transparent, Color.Transparent, null, "", Alignment.Center
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(visual.container)
                    .padding(horizontal = Dimens.SpacingExtraLarge),
                contentAlignment = visual.alignment
            ) {
                if (visual.icon != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
                    ) {
                        Icon(visual.icon, contentDescription = null, tint = visual.content, modifier = Modifier.size(Dimens.IconSizeMedium))
                        Text(
                            visual.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = visual.content
                        )
                    }
                }
            }
        }
    ) {
        content()
    }
}

// ─── Details & actions sheet ─────────────────────────────────────────────────

/** Says "after" because the AI doesn't report which message the item is in. Items from before this only know their chat. */
@Composable
private fun WhyIsThisHere(obligation: ObligationEntity, chatTitle: String?, now: Long) {
    val reason = when {
        obligation.sourceSender != null -> "Added after this message from ${obligation.sourceSender}"
        chatTitle != null -> "Found in your chat with $chatTitle"
        else -> return
    }
    Spacer(Modifier.height(Dimens.SpacingStandard))
    Text(
        text = "Why is this here?",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurface
    )
    Text(
        text = reason,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    obligation.sourceText?.let {
        Text(
            text = "“$it”",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = Dimens.SpacingMicro)
        )
    }
    obligation.sourceTimestamp?.let {
        Text(
            text = PriorityTime.relativePast(it, now),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ObligationSheet(
    obligation: ObligationEntity,
    chatTitle: String?,
    now: Long,
    actions: ObligationActions,
    onClose: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isOverdue = PriorityTime.isOverdue(obligation.dueTimestamp, now)
    val dueLabel = PriorityTime.dueLabel(obligation.dueTimestamp, now)
    val snoozeOptions = remember(now) { PriorityTime.snoozeOptions(System.currentTimeMillis()) }

    fun run(action: () -> Unit) {
        onClose()
        action()
    }

    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = Dimens.SpacingStandard)
        ) {
            // Summary
            Column(modifier = Modifier.padding(horizontal = Dimens.SpacingExtraLarge)) {
                Text(
                    text = obligation.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(Dimens.SpacingSmall))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)
                ) {
                    UrgencyTag(obligation.urgency)
                    Text(
                        text = listOfNotNull(
                            obligation.category.displayName,
                            obligation.identity.takeIf { it.isNotBlank() }
                        ).joinToString("  ·  "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (dueLabel != null || obligation.amount != null) {
                    Spacer(Modifier.height(Dimens.SpacingSmall))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (dueLabel != null) {
                            Text(
                                text = dueLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isOverdue) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (isOverdue) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        obligation.amount?.let {
                            Text(
                                text = formatAmount(it),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                WhyIsThisHere(obligation, chatTitle, now)
            }

            Spacer(Modifier.height(Dimens.SpacingStandard))

            SheetAction(TriqxIcons.Check, "Mark as done") { run { actions.markDone(obligation) } }
            if (obligation.conversationKey != null) {
                SheetAction(TriqxIcons.OpenInNew, "Open conversation") { run { actions.openChat(obligation) } }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = Dimens.SpacingSmall, horizontal = Dimens.SpacingExtraLarge),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
            Text(
                text = "Snooze",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Dimens.SpacingExtraLarge, vertical = Dimens.SpacingMicro)
            )
            snoozeOptions.forEach { option ->
                SheetAction(TriqxIcons.Snooze, option.label, trailing = option.hint) {
                    run { actions.snooze(obligation, option) }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = Dimens.SpacingSmall, horizontal = Dimens.SpacingExtraLarge),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )
            SheetAction(TriqxIcons.DoNotDisturbOn, "Dismiss") { run { actions.dismiss(obligation) } }
            SheetAction(TriqxIcons.Delete, "Delete", color = MaterialTheme.colorScheme.error) {
                run { actions.delete(obligation) }
            }
        }
    }
}

@Composable
private fun SheetAction(
    icon: ImageVector,
    label: String,
    trailing: String? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = Dimens.SpacingExtraLarge),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingStandard)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(Dimens.IconSizeMedium))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = color,
            modifier = Modifier.weight(1f)
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UrgencyTag(urgency: ObligationUrgency) {
    val colors = urgencyColors(urgency)
    Surface(shape = CircleShape, color = colors.container) {
        Text(
            text = urgency.displayName,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.onContainer,
            modifier = Modifier.padding(horizontal = Dimens.SpacingSmall + 2.dp, vertical = Dimens.SpacingNano)
        )
    }
}

// ─── Done tab ────────────────────────────────────────────────────────────────

@Composable
private fun DoneList(
    items: List<ObligationEntity>,
    now: Long,
    onRestore: (ObligationEntity) -> Unit
) {
    if (items.isEmpty()) {
        TriqxEmptyState(
            icon = TriqxIcons.History,
            title = "Nothing completed yet",
            description = "Items you mark done or dismiss appear here, so you can restore them if needed.",
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = ListEndPadding)
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = Dimens.SpacingStandard,
            end = Dimens.SpacingStandard,
            top = Dimens.SpacingSmall,
            bottom = ListEndPadding
        )
    ) {
        itemsIndexed(items, key = { _, item -> item.id }) { index, obligation ->
            CompletedRow(
                obligation = obligation,
                now = now,
                shape = groupShape(index, items.size),
                onRestore = { onRestore(obligation) },
                modifier = Modifier
                    .animateItem()
                    .padding(top = if (index == 0) 0.dp else 2.dp)
            )
        }
    }
}

@Composable
private fun CompletedRow(
    obligation: ObligationEntity,
    now: Long,
    shape: Shape,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDone = obligation.status == "Done"
    val whenText = obligation.completedAt?.let { PriorityTime.relativePast(it, now) }
    val subtitle = listOfNotNull(
        (if (isDone) "Done" else "Dismissed") + (whenText?.let { " $it" } ?: ""),
        obligation.identity.takeIf { it.isNotBlank() }
    ).joinToString("  ·  ")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(start = Dimens.SpacingStandard, end = Dimens.SpacingMicro, top = Dimens.SpacingMicro, bottom = Dimens.SpacingMicro),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isDone) TriqxIcons.CheckCircle else TriqxIcons.DoNotDisturbOn,
            contentDescription = if (isDone) "Done" else "Dismissed",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(Dimens.IconSizeMedium)
        )
        Spacer(Modifier.width(Dimens.SpacingMedium))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = Dimens.SpacingSmall)
        ) {
            Text(
                text = obligation.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textDecoration = if (isDone) TextDecoration.LineThrough else null,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        TextButton(onClick = onRestore) {
            Text("Restore", style = MaterialTheme.typography.labelLarge)
        }
    }
}

// ─── Helpers ─────────────────────────────────────────────────────────────────

private val RupeeFormat: NumberFormat by lazy {
    NumberFormat.getCurrencyInstance(Locale.Builder().setLanguage("en").setRegion("IN").build())
}

/** ₹3,200 for whole amounts, ₹3,200.50 otherwise (Indian digit grouping). */
private fun formatAmount(amount: Double): String {
    val fmt = (RupeeFormat.clone() as NumberFormat).apply {
        maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        minimumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
    }
    return fmt.format(amount)
}
