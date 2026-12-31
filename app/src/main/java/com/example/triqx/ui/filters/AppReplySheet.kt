package com.example.triqx.ui.filters

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.triqx.ui.apps.AppInfo
import com.example.triqx.ui.components.AppIcon
import com.example.triqx.ui.components.FormField
import com.example.triqx.ui.components.FormLabel
import com.example.triqx.ui.components.OptionGrid
import com.example.triqx.ui.components.ReplyInstructionsField
import com.example.triqx.ui.components.TriqxSheet
import com.example.triqx.ui.theme.Dimens

private const val CUSTOM_STYLE = "Custom"
private val PresetStyles = listOf("Concise", "Professional", "Friendly", "Casual", "Detailed")

/** Reply style and instructions for one app. */
@Composable
fun AppReplySheet(
    app: AppInfo,
    onSave: (prompt: String?, replyStyle: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val savedStyle = app.replyStyle ?: PresetStyles.first()
    val savedPreset = PresetStyles.find { it.equals(savedStyle, ignoreCase = true) }
    val savedCustomStyle = if (savedPreset == null) savedStyle else ""

    var style by rememberSaveable { mutableStateOf(savedPreset ?: CUSTOM_STYLE) }
    var customStyle by rememberSaveable { mutableStateOf(savedCustomStyle) }
    var instructions by rememberSaveable { mutableStateOf(app.prompt.orEmpty()) }

    TriqxSheet(
        title = "${app.appName} replies",
        subtitle = "How Triqx writes suggested replies for this app",
        leading = {
            AppIcon(app.packageName, app.appName, Modifier.size(46.dp).clip(Dimens.SquircleShape))
        },
        onDismiss = onDismiss,
        hasUnsavedChanges = style != (savedPreset ?: CUSTOM_STYLE) ||
            customStyle != savedCustomStyle ||
            instructions != app.prompt.orEmpty(),
        confirmText = "Save",
        onConfirm = {
            onSave(
                instructions.trim().ifBlank { null },
                if (style == CUSTOM_STYLE) customStyle.trim().ifBlank { null } else style
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingCompact)) {
            FormLabel("Style")
            OptionGrid(PresetStyles + CUSTOM_STYLE, selected = style, onSelect = { style = it }, columns = 3)
        }
        if (style == CUSTOM_STYLE) {
            FormField(
                label = "Your style",
                value = customStyle,
                onValueChange = { customStyle = it },
                placeholder = "For example: warm and funny"
            )
        }
        ReplyInstructionsField(instructions, onValueChange = { instructions = it })
    }
}
