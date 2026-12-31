package com.example.triqx.ui.contacts

import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.example.triqx.ui.components.FormCard
import com.example.triqx.ui.components.FormField
import com.example.triqx.ui.components.FormLabel
import com.example.triqx.ui.components.FormPage
import com.example.triqx.ui.components.FormTextBox
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons
import kotlinx.coroutines.flow.flowOf

/** Adds a priority contact, or edits the one with [contactId]. */
@Composable
fun ContactFormScreen(
    contactId: Int?,
    viewModel: ContactViewModel,
    onClose: () -> Unit
) {
    val contact by remember(contactId) {
        if (contactId == null) flowOf(null) else viewModel.getContactById(contactId)
    }.collectAsState(initial = null)

    // Null until the contact being edited is loaded
    var form by rememberSaveable { mutableStateOf(if (contactId == null) ContactForm() else null) }
    LaunchedEffect(contact) {
        if (form == null) form = contact?.toForm()
    }
    var showNameError by rememberSaveable { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val current = form
    if (current == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val original = if (contactId == null) ContactForm() else contact?.toForm()

    FormPage(
        title = if (contactId == null) "Add contact" else "Edit contact",
        subtitle = "Messages from this person always reach you in Triqx.",
        buttonText = if (contactId == null) "Add contact" else "Save",
        onBack = onClose,
        hasUnsavedChanges = original != null && current.cleaned() != original,
        isLoading = isSaving,
        onButtonClick = {
            val saved = current.cleaned()
            if (saved.name.isEmpty()) {
                showNameError = true
                return@FormPage
            }
            isSaving = true
            val editing = contact
            if (editing == null) {
                viewModel.addContact(
                    displayName = saved.name,
                    officialName = saved.officialName,
                    phoneNumbers = saved.phones,
                    emails = saved.emails,
                    about = saved.notes,
                    onSaved = onClose
                )
            } else {
                viewModel.updateContact(
                    editing.copy(
                        displayName = saved.name,
                        officialName = saved.officialName,
                        phoneNumbers = saved.phones,
                        emails = saved.emails,
                        about = saved.notes
                    ),
                    onSaved = onClose
                )
            }
        }
    ) {
        FormCard {
            FormField(
                label = "Name",
                value = current.name,
                onValueChange = { form = current.copy(name = it) },
                error = if (showNameError && current.name.isBlank()) "Enter a name" else null
            )
            FormField(
                label = "Official name",
                value = current.officialName,
                onValueChange = { form = current.copy(officialName = it) },
                optional = true
            )
        }
        FormCard {
            FieldRows(
                label = "Phone numbers",
                rows = current.phones,
                onRowsChange = { form = current.copy(phones = it) },
                placeholder = "Phone number",
                addText = "Add another phone",
                removeText = "Remove phone number",
                keyboardType = KeyboardType.Phone
            )
        }
        FormCard {
            FieldRows(
                label = "Emails",
                rows = current.emails,
                onRowsChange = { form = current.copy(emails = it) },
                placeholder = "name@example.com",
                addText = "Add another email",
                removeText = "Remove email",
                keyboardType = KeyboardType.Email
            )
        }
        FormCard {
            FormField(
                label = "Notes",
                value = current.notes,
                onValueChange = { form = current.copy(notes = it) },
                placeholder = "Anything you want to remember about them",
                optional = true,
                minLines = 3
            )
        }
    }
}

/** One text box per phone number or email, always showing at least one. */
@Composable
private fun FieldRows(
    label: String,
    rows: List<String>,
    onRowsChange: (List<String>) -> Unit,
    placeholder: String,
    addText: String,
    removeText: String,
    keyboardType: KeyboardType
) {
    val shown = rows.ifEmpty { listOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingSmall)) {
        FormLabel(label, optional = true)
        shown.forEachIndexed { index, row ->
            FormTextBox(
                value = row,
                onValueChange = { text -> onRowsChange(shown.mapIndexed { i, old -> if (i == index) text else old }) },
                placeholder = placeholder,
                keyboardType = keyboardType,
                trailingIcon = if (shown.size > 1 || row.isNotEmpty()) {
                    {
                        IconButton(onClick = { onRowsChange(shown.filterIndexed { i, _ -> i != index }) }) {
                            Icon(
                                TriqxIcons.Delete,
                                contentDescription = removeText,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(Dimens.IconSizeMedium)
                            )
                        }
                    }
                } else null
            )
        }
        TextButton(onClick = { onRowsChange(shown + "") }) {
            Icon(TriqxIcons.Add, contentDescription = null, modifier = Modifier.size(Dimens.IconSizeMedium))
            Spacer(Modifier.width(Dimens.SpacingSmall))
            Text(addText, fontWeight = FontWeight.SemiBold)
        }
    }
}
