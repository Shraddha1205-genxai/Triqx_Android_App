package com.example.triqx.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.triqx.ui.components.FormCard
import com.example.triqx.ui.components.FormField
import com.example.triqx.ui.components.FormLabel
import com.example.triqx.ui.components.FormPage
import com.example.triqx.ui.profile.AboutYouField
import com.example.triqx.ui.profile.WhatYouDoField
import com.example.triqx.ui.theme.Dimens

/** The backend reads this much of each profile text. */
private const val MAX_PROFILE_CHARS = 1000

private enum class SaveState { Idle, Saving, Saved, NotSynced }

/** Shows and edits everything about the user that goes to the AI with a reply request. */
@Composable
fun AboutYouScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit
) {
    val profile by viewModel.userProfile.collectAsState()
    val savedInstructions by viewModel.additionalPrompt.collectAsState()
    var aboutMe by rememberSaveable { mutableStateOf(profile?.aboutMe.orEmpty()) }
    var professionalDetails by rememberSaveable { mutableStateOf(profile?.professionalDetails.orEmpty()) }
    var instructions by rememberSaveable { mutableStateOf(savedInstructions) }
    var saveState by remember { mutableStateOf(SaveState.Idle) }

    val isEdited = aboutMe.trim() != profile?.aboutMe.orEmpty().trim() ||
        professionalDetails.trim() != profile?.professionalDetails.orEmpty().trim() ||
        instructions.trim() != savedInstructions.trim()

    FormPage(
        title = "What Triqx knows about you",
        subtitle = "Your name and these texts go to the AI when it writes replies. " +
            "The phone numbers and email addresses in your profile do not.",
        buttonText = "Save",
        onBack = onNavigateBack,
        hasUnsavedChanges = isEdited,
        isLoading = saveState == SaveState.Saving,
        onButtonClick = {
            saveState = SaveState.Saving
            viewModel.saveAboutYou(aboutMe, professionalDetails, instructions) { synced ->
                saveState = if (synced) SaveState.Saved else SaveState.NotSynced
            }
        }
    ) {
        FormCard {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMicro)) {
                FormLabel("Your name")
                Text(
                    text = "${profile?.firstName.orEmpty()} ${profile?.lastName.orEmpty()}".trim().ifBlank { "Not set" },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            WhatYouDoField(
                value = professionalDetails,
                onValueChange = { professionalDetails = it; saveState = SaveState.Idle },
                hint = tooLongHint(professionalDetails)
            )
            AboutYouField(
                value = aboutMe,
                onValueChange = { aboutMe = it; saveState = SaveState.Idle },
                hint = tooLongHint(aboutMe)
            )
        }
        FormCard {
            FormField(
                label = "Instructions for all replies",
                value = instructions,
                onValueChange = { instructions = it; saveState = SaveState.Idle },
                placeholder = "For example: keep it short, no emojis",
                optional = true,
                minLines = 3
            )
        }
        Text(
            text = when (saveState) {
                SaveState.Saved -> "Saved. New replies will use this."
                SaveState.NotSynced ->
                    "Saved on this phone, but not to your account. Check your internet and tap Save again."
                else -> "Changes apply to new replies, not to ones already suggested."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (saveState == SaveState.NotSynced) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun tooLongHint(text: String): String? =
    if (text.trim().length > MAX_PROFILE_CHARS) "Only the first $MAX_PROFILE_CHARS characters are used." else null
