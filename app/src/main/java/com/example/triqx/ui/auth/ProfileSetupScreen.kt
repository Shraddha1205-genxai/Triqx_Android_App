package com.example.triqx.ui.auth

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.example.triqx.ui.components.FormCard
import com.example.triqx.ui.components.FormListField
import com.example.triqx.ui.components.FormPage
import com.example.triqx.ui.components.M3StepTopBar
import com.example.triqx.ui.profile.AboutYouField
import com.example.triqx.ui.profile.NameFields
import com.example.triqx.ui.profile.VerifiedPhone
import com.example.triqx.ui.profile.WhatYouDoField
import com.example.triqx.ui.theme.Dimens

@Composable
fun ProfileSetupScreen(
    viewModel: ProfileSetupViewModel,
    onSetupComplete: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.event.collect { event ->
            when (event) {
                is ProfileSetupEvent.SetupComplete -> onSetupComplete()
            }
        }
    }

    FormPage(
        title = "Complete your profile",
        subtitle = "Triqx uses this to write replies that sound like you.",
        buttonText = "Continue",
        onButtonClick = viewModel::onSaveProfile,
        buttonEnabled = uiState.firstName.isNotBlank(),
        isLoading = uiState.isSaving,
        // The profile is required, so there is no back or skip
        topBar = {
            M3StepTopBar(totalSteps = 2, currentStep = 1, modifier = Modifier.padding(top = Dimens.ScreenTopPadding))
        }
    ) {
        FormCard {
            NameFields(
                firstName = uiState.firstName,
                onFirstNameChange = viewModel::onFirstNameChange,
                lastName = uiState.lastName,
                onLastNameChange = viewModel::onLastNameChange,
                firstNameError = uiState.firstNameError
            )
        }
        FormCard {
            WhatYouDoField(uiState.professionalDetails, viewModel::onProfessionalDetailsChange)
            AboutYouField(uiState.aboutMe, viewModel::onAboutMeChange)
        }
        FormCard {
            if (uiState.primaryPhoneNumber.isNotBlank()) VerifiedPhone(uiState.primaryPhoneNumber)
            FormListField(
                label = "More phone numbers",
                items = uiState.additionalPhoneNumbers,
                onRemove = viewModel::onRemoveAdditionalPhone,
                typed = uiState.newPhoneInput,
                onTypedChange = viewModel::onNewPhoneInputChange,
                onAdd = { viewModel.onAddPhoneNumber() },
                addText = "Add a phone number",
                keyboardType = KeyboardType.Phone,
                error = uiState.phoneError
            )
            FormListField(
                label = "Emails",
                items = uiState.emails,
                onRemove = viewModel::onRemoveEmail,
                typed = uiState.newEmailInput,
                onTypedChange = viewModel::onNewEmailInputChange,
                onAdd = { viewModel.onAddEmail() },
                addText = "Add an email",
                keyboardType = KeyboardType.Email,
                error = uiState.emailError
            )
        }
    }
}
