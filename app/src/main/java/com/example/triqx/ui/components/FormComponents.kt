package com.example.triqx.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons
import com.example.triqx.ui.theme.formColors

/** A form that fills the screen: title, scrolling content, and one button fixed above the keyboard. */
@Composable
fun FormPage(
    title: String,
    subtitle: String,
    buttonText: String,
    onButtonClick: () -> Unit,
    onBack: () -> Unit = {},
    hasUnsavedChanges: Boolean = false,
    buttonEnabled: Boolean = true,
    isLoading: Boolean = false,
    /** Replaces the back button. */
    topBar: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val focusManager = LocalFocusManager.current
    var askToDiscard by remember { mutableStateOf(false) }
    BackHandler(enabled = hasUnsavedChanges) { askToDiscard = true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        if (topBar != null) {
            topBar()
        } else {
            Box(Modifier.padding(horizontal = Dimens.SpacingStandard, vertical = Dimens.SpacingSmall)) {
                HeaderButton(
                    TriqxIcons.ArrowBack,
                    "Back",
                    onClick = { if (hasUnsavedChanges) askToDiscard = true else onBack() },
                    size = 46.dp
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.SpacingStandard, vertical = Dimens.SpacingSmall),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingStandard)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMicro)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 25.sp, lineHeight = 32.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            content()
        }
        M3ExpressiveButton(
            text = buttonText,
            onClick = {
                focusManager.clearFocus()
                onButtonClick()
            },
            enabled = buttonEnabled,
            isLoading = isLoading,
            modifier = Modifier
                .padding(horizontal = Dimens.SpacingStandard, vertical = Dimens.SpacingMedium)
                .heightIn(min = FormButtonHeight)
        )
    }

    if (askToDiscard) {
        DiscardChangesSheet(onDiscard = onBack, onKeepEditing = { askToDiscard = false })
    }
}

/** Groups the fields that belong together. */
@Composable
fun FormCard(content: @Composable ColumnScope.() -> Unit) {
    TriqxCard(
        shape = RoundedCornerShape(22.dp),
        containerColor = formColors().surface,
        tonalElevation = 0.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingStandard), content = content)
    }
}

@Composable
fun FormLabel(text: String, optional: Boolean = false) {
    val style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingCompact)) {
        Text(text, style = style, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        if (optional) Text("optional", style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A text field with its label above and, when something is wrong, a short error below. */
@Composable
fun FormField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    optional: Boolean = false,
    error: String? = null,
    hint: String? = null,
    minLines: Int = 1
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Dimens.SpacingCompact)) {
        FormLabel(label, optional)
        FormTextBox(value, onValueChange, placeholder, isError = error != null, minLines = minLines)
        FormMessage(error, hint)
    }
}

/**
 * Several phone numbers or emails: the ones added so far, each with a remove button,
 * and a box to type the next one.
 */
@Composable
fun FormListField(
    label: String,
    items: List<String>,
    onRemove: (String) -> Unit,
    typed: String,
    onTypedChange: (String) -> Unit,
    onAdd: () -> Unit,
    addText: String,
    keyboardType: KeyboardType,
    error: String? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)) {
        FormLabel(label, optional = true)
        items.forEach { item ->
            Surface(shape = Dimens.InputShape, color = formColors().field) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .padding(start = Dimens.SpacingStandard, end = Dimens.SpacingMicro),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onRemove(item) }) {
                        Icon(
                            TriqxIcons.Close,
                            contentDescription = "Remove $item",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(Dimens.IconSizeMedium)
                        )
                    }
                }
            }
        }
        FormTextBox(
            value = typed,
            onValueChange = onTypedChange,
            placeholder = addText,
            isError = error != null,
            keyboardType = keyboardType,
            trailingIcon = {
                IconButton(onClick = onAdd, enabled = typed.isNotBlank()) {
                    Icon(TriqxIcons.Add, contentDescription = addText)
                }
            }
        )
        FormMessage(error)
    }
}

/** The box alone, for lists where every row is a field. */
@Composable
fun FormTextBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    isError: Boolean = false,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    M3ExpressiveTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = placeholder,
        trailingIcon = trailingIcon,
        isError = isError,
        keyboardType = keyboardType,
        singleLine = minLines == 1,
        minLines = minLines,
        maxLines = if (minLines == 1) 1 else 8,
        containerColor = formColors().field,
        borderColor = Color.Transparent
    )
}

@Composable
private fun FormMessage(error: String?, hint: String? = null) {
    val text = error ?: hint ?: return
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    )
}

@Composable
fun ReplyInstructionsField(value: String, onValueChange: (String) -> Unit) {
    FormField(
        label = "Instructions",
        value = value,
        onValueChange = onValueChange,
        placeholder = "For example: reply in Hindi, keep it short, no emojis",
        optional = true,
        minLines = 3
    )
}

/** Pick one of a few short options, laid out in equal columns. */
@Composable
fun <T> OptionGrid(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    columns: Int,
    label: (T) -> String = { it.toString() }
) {
    Column {
        options.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)) {
                row.forEach { option ->
                    val isSelected = option == selected
                    // 44 dp to look at, 48 dp to touch
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(Dimens.SquircleShape)
                            .selectable(isSelected, role = Role.RadioButton, onClick = { onSelect(option) })
                            .padding(vertical = Dimens.SpacingNano)
                            .height(44.dp)
                            .background(
                                if (isSelected) MaterialTheme.colorScheme.primary else formColors().field,
                                Dimens.SquircleShape
                            )
                            .padding(horizontal = Dimens.SpacingCompact),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label(option),
                            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.sp),
                            maxLines = 1,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
