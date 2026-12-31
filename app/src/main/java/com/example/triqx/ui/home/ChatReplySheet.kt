package com.example.triqx.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.triqx.ui.components.ChoiceRow
import com.example.triqx.ui.components.FormLabel
import com.example.triqx.ui.components.OptionGrid
import com.example.triqx.ui.components.ReplyInstructionsField
import com.example.triqx.ui.components.TriqxSheet
import com.example.triqx.ui.notifications.Conversation
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons

/** Number of replies and instructions for one chat. */
@Composable
internal fun ChatReplySheet(
    conversation: Conversation,
    onViewContact: (String) -> Unit,
    /** Both null means back to the default. */
    onSave: (instructions: String?, replyCount: Int?) -> Unit,
    onDismiss: () -> Unit
) {
    val savedCount = conversation.replyCount ?: 3
    var replyCount by rememberSaveable { mutableIntStateOf(savedCount) }
    var instructions by rememberSaveable { mutableStateOf(conversation.customPrompt.orEmpty()) }

    TriqxSheet(
        title = conversation.title,
        subtitle = emailAddresses(conversation) ?: "Reply settings for this chat",
        leading = { ConversationAvatar(conversation.title, conversation.packageName, size = 46.dp) },
        onDismiss = onDismiss,
        hasUnsavedChanges = replyCount != savedCount || instructions != conversation.customPrompt.orEmpty(),
        confirmText = "Save",
        onConfirm = { onSave(instructions.trim().ifBlank { null }, replyCount) }
    ) {
        if (conversation.contact != null) {
            ChoiceRow(TriqxIcons.Person, "View contact", "Phone numbers, emails and notes") {
                onDismiss()
                onViewContact("contact_id_${conversation.contact.id}")
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingCompact)) {
            FormLabel("Number of replies")
            OptionGrid((1..5).toList(), selected = replyCount, onSelect = { replyCount = it }, columns = 5)
        }
        ReplyInstructionsField(instructions, onValueChange = { instructions = it })
        if (!conversation.customPrompt.isNullOrBlank() || conversation.replyCount != null) {
            TextButton(onClick = { onSave(null, null) }) {
                Text("Reset to default", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
