package com.example.triqx.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.example.triqx.ui.components.M3ExpressiveButton
import com.example.triqx.ui.components.M3ExpressiveTextField
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons

/** The backend reads this much of each profile text. */
private const val MAX_PROFILE_CHARS = 1000

private enum class SaveState { Idle, Saving, Saved, NotSynced }

/** Shows and edits everything about the user that goes to the AI with a reply request. */
@OptIn(ExperimentalMaterial3Api::class)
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("What Triqx knows about you", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(TriqxIcons.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(Dimens.SpacingStandard),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpacingLarge)
        ) {
            Text(
                text = "Your name and these texts go to the AI when it writes replies. " +
                    "The phone numbers and email addresses in your profile do not.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column {
                Text(
                    text = "Your name",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${profile?.firstName.orEmpty()} ${profile?.lastName.orEmpty()}".trim().ifBlank { "Not set" },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            LabeledField(
                label = "About me",
                value = aboutMe,
                onValueChange = { aboutMe = it; saveState = SaveState.Idle },
                placeholder = "How you like to write, your family, your interests",
                maxChars = MAX_PROFILE_CHARS
            )
            LabeledField(
                label = "Professional details",
                value = professionalDetails,
                onValueChange = { professionalDetails = it; saveState = SaveState.Idle },
                placeholder = "What you do and where",
                maxChars = MAX_PROFILE_CHARS
            )
            LabeledField(
                label = "Instructions for all replies",
                value = instructions,
                onValueChange = { instructions = it; saveState = SaveState.Idle },
                placeholder = "For example: keep it short, no emojis"
            )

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
            M3ExpressiveButton(
                text = "Save",
                onClick = {
                    saveState = SaveState.Saving
                    viewModel.saveAboutYou(aboutMe, professionalDetails, instructions) { synced ->
                        saveState = if (synced) SaveState.Saved else SaveState.NotSynced
                    }
                },
                isLoading = saveState == SaveState.Saving,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    maxChars: Int = Int.MAX_VALUE
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMicro)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        M3ExpressiveTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            singleLine = false,
            supportingText = if (value.trim().length > maxChars) {
                { Text("Only the first $maxChars characters are used.") }
            } else null
        )
    }
}
