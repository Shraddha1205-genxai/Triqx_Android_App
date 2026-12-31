package com.example.triqx.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons
import com.example.triqx.ui.theme.formColors
import kotlinx.coroutines.launch

internal val FormButtonHeight = 52.dp

/** The look every bottom sheet shares. With unsaved changes, closing it asks before losing them. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TriqxSheetContainer(
    onDismiss: () -> Unit,
    hasUnsavedChanges: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    var askToDiscard by remember { mutableStateOf(false) }
    val unsaved by rememberUpdatedState(hasUnsavedChanges)
    // Remembered, because a new function would reset the sheet's state
    val confirmValueChange = remember {
        { target: SheetValue ->
            val blocked = target == SheetValue.Hidden && unsaved
            if (blocked) askToDiscard = true
            !blocked
        }
    }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = confirmValueChange
    )

    ModalBottomSheet(
        onDismissRequest = { if (unsaved) askToDiscard = true else onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = formColors().surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = { BottomSheetDefaults.DragHandle(width = 36.dp, height = 4.dp) }
    ) {
        Column(modifier = Modifier.imePadding(), content = content)
    }

    if (askToDiscard) {
        DiscardChangesSheet(
            onDiscard = onDismiss,
            onKeepEditing = {
                askToDiscard = false
                // The Back button may already have slid the sheet away
                scope.launch { sheetState.show() }
            }
        )
    }
}

/** A sheet with a title, content that scrolls when it is long, and up to two equal buttons. */
@Composable
fun TriqxSheet(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    hasUnsavedChanges: Boolean = false,
    confirmText: String? = null,
    onConfirm: () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    TriqxSheetContainer(onDismiss, hasUnsavedChanges) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.SpacingLarge),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium)
        ) {
            leading?.invoke()
            SheetTitle(title, subtitle)
        }
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.SpacingLarge, vertical = Dimens.SpacingStandard),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingStandard),
            content = content
        )
        if (confirmText != null) {
            SheetButtons(confirmText, onConfirm, onCancel = onDismiss)
        }
    }
}

@Composable
fun SheetTitle(title: String, subtitle: String? = null) {
    Column {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, lineHeight = 26.sp),
            color = MaterialTheme.colorScheme.onSurface
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SheetButtons(
    confirmText: String,
    onConfirm: () -> Unit,
    cancelText: String = "Cancel",
    onCancel: () -> Unit,
    isDestructive: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.padding(horizontal = Dimens.SpacingLarge).padding(bottom = Dimens.SpacingLarge),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSemiMedium)
    ) {
        M3ExpressiveButton(
            text = cancelText,
            onClick = onCancel,
            containerColor = formColors().field,
            contentColor = scheme.onSurface,
            modifier = Modifier.weight(1f).heightIn(min = FormButtonHeight)
        )
        M3ExpressiveButton(
            text = confirmText,
            onClick = onConfirm,
            containerColor = if (isDestructive) scheme.error else scheme.primary,
            contentColor = if (isDestructive) scheme.onError else scheme.onPrimary,
            modifier = Modifier.weight(1f).heightIn(min = FormButtonHeight)
        )
    }
}

/** Asks before doing something. [onDismiss] closes the sheet and also runs after [onConfirm]. */
@Composable
fun ConfirmSheet(
    title: String,
    text: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    icon: ImageVector = TriqxIcons.Delete,
    isDestructive: Boolean = true,
    cancelText: String = "Cancel",
    onCancel: () -> Unit = onDismiss
) {
    TriqxSheetContainer(onDismiss) {
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.SpacingLarge)
                .padding(bottom = Dimens.SpacingLarge),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSemiMedium)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(if (isDestructive) formColors().danger else formColors().field, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        SheetButtons(
            confirmText = confirmText,
            onConfirm = {
                onConfirm()
                onDismiss()
            },
            cancelText = cancelText,
            onCancel = onCancel,
            isDestructive = isDestructive
        )
    }
}

@Composable
internal fun DiscardChangesSheet(onDiscard: () -> Unit, onKeepEditing: () -> Unit) {
    ConfirmSheet(
        title = "Discard changes?",
        text = "What you changed here has not been saved.",
        confirmText = "Discard",
        cancelText = "Keep editing",
        onConfirm = onDiscard,
        onDismiss = onKeepEditing
    )
}

/** One choice in a sheet that lists what to do next. */
@Composable
fun ChoiceRow(icon: ImageVector, title: String, text: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(vertical = Dimens.SpacingSmall),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium)
    ) {
        SheetIcon(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            TriqxIcons.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(Dimens.IconSizeMedium)
        )
    }
}

@Composable
fun SheetIcon(icon: ImageVector) {
    Box(
        modifier = Modifier.size(46.dp).background(formColors().field, Dimens.SquircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface)
    }
}
