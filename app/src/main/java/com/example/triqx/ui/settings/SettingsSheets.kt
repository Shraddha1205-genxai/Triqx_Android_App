package com.example.triqx.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.example.triqx.data.local.EmailAccountEntity
import com.example.triqx.ui.components.ConfirmSheet
import com.example.triqx.ui.components.FormField
import com.example.triqx.ui.components.M3ExpressiveButton
import com.example.triqx.ui.components.OptionGrid
import com.example.triqx.ui.components.SheetIcon
import com.example.triqx.ui.components.TriqxSheet
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons
import com.example.triqx.ui.theme.formColors

/** How many replies to suggest in chats without their own setting, and a check that the server answers. */
@Composable
fun SmartRepliesSheet(
    defaultReplyCount: Int,
    isTesting: Boolean,
    testResult: TestResult?,
    onTestConnection: () -> Unit,
    onSaveReplyCount: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var replyCount by rememberSaveable { mutableIntStateOf(defaultReplyCount) }

    TriqxSheet(
        title = "Smart replies",
        subtitle = "How many replies to suggest for each message. Chats with their own number keep it.",
        leading = { SheetIcon(TriqxIcons.AutoAwesome) },
        onDismiss = onDismiss,
        confirmText = "Save",
        onConfirm = { onSaveReplyCount(replyCount) }
    ) {
        OptionGrid((1..5).toList(), selected = replyCount, onSelect = { replyCount = it }, columns = 5)
        M3ExpressiveButton(
            text = "Check the connection",
            onClick = onTestConnection,
            isLoading = isTesting,
            containerColor = formColors().field,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
        if (testResult != null) {
            val scheme = MaterialTheme.colorScheme
            Surface(
                shape = Dimens.CardShape,
                color = if (testResult.isError) scheme.errorContainer else scheme.primaryContainer,
                contentColor = if (testResult.isError) scheme.onErrorContainer else scheme.onPrimaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = testResult.text,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(Dimens.SpacingMedium)
                )
            }
        }
    }
}

/** The name shown on replies sent from a connected email account, and a way to disconnect it. */
@Composable
fun EmailAccountSheet(
    account: EmailAccountEntity,
    onSaveDisplayName: (String) -> Unit,
    onDisconnect: () -> Unit,
    onDismiss: () -> Unit
) {
    var senderName by rememberSaveable { mutableStateOf(account.displayName.orEmpty()) }
    var askToDisconnect by remember { mutableStateOf(false) }

    TriqxSheet(
        title = "Email account",
        subtitle = account.emailAddress,
        leading = { SheetIcon(TriqxIcons.Email) },
        onDismiss = onDismiss,
        hasUnsavedChanges = senderName != account.displayName.orEmpty(),
        confirmText = "Save",
        onConfirm = { onSaveDisplayName(senderName.trim()) }
    ) {
        FormField(
            label = "Sender name",
            value = senderName,
            onValueChange = { senderName = it },
            placeholder = "Name shown on your replies",
            optional = true
        )
        TextButton(onClick = { askToDisconnect = true }) {
            Icon(
                TriqxIcons.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(Dimens.IconSizeMedium)
            )
            Text(
                text = "Disconnect account",
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = Dimens.SpacingSmall)
            )
        }
    }

    if (askToDisconnect) {
        ConfirmSheet(
            title = "Disconnect this account?",
            text = "You can't send replies from ${account.emailAddress} in Triqx until you connect it again. " +
                "Your emails are not affected.",
            confirmText = "Disconnect",
            onConfirm = onDisconnect,
            onDismiss = { askToDisconnect = false }
        )
    }
}

@Composable
fun SignOutSheet(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmSheet(
        title = "Sign out of Triqx?",
        text = "Your chats, contacts, tasks, reply settings and connected email accounts are removed from this phone. " +
            "The permissions you gave stay on.",
        confirmText = "Sign out",
        icon = TriqxIcons.Logout,
        onConfirm = onConfirm,
        onDismiss = onDismiss
    )
}
