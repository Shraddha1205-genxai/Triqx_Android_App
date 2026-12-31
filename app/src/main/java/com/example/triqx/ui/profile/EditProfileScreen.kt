package com.example.triqx.ui.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import com.example.triqx.data.local.UserProfile
import com.example.triqx.ui.components.FormCard
import com.example.triqx.ui.components.FormListField
import com.example.triqx.ui.components.FormPage
import com.example.triqx.ui.components.addTyped
import com.example.triqx.ui.components.looksLikeEmail

@Composable
fun EditProfileScreen(
    profile: UserProfile,
    onSave: (UserProfile) -> Unit,
    onClose: () -> Unit
) {
    var form by rememberSaveable { mutableStateOf(profile.toForm()) }
    var showNameError by rememberSaveable { mutableStateOf(false) }
    var showEmailError by rememberSaveable { mutableStateOf(false) }

    /** The form with the typed email added, or null (and an error) if that isn't an email. */
    fun withTypedEmail(): ProfileForm? {
        val emails = addTyped(form.emails, form.typedEmail, ::looksLikeEmail)
        showEmailError = emails == null
        return emails?.let { form.copy(emails = it, typedEmail = "") }
    }

    FormPage(
        title = "Your profile",
        subtitle = "Triqx uses this to write replies that sound like you.",
        buttonText = "Save",
        onBack = onClose,
        hasUnsavedChanges = form != profile.toForm(),
        onButtonClick = {
            showNameError = form.firstName.isBlank()
            val complete = withTypedEmail()
            if (complete != null && !showNameError) {
                onSave(complete.applyTo(profile))
                onClose()
            }
        }
    ) {
        FormCard {
            NameFields(
                firstName = form.firstName,
                onFirstNameChange = { form = form.copy(firstName = it) },
                lastName = form.lastName,
                onLastNameChange = { form = form.copy(lastName = it) },
                firstNameError = if (showNameError && form.firstName.isBlank()) "Enter a name" else null
            )
        }
        FormCard {
            WhatYouDoField(form.whatYouDo, { form = form.copy(whatYouDo = it) })
            AboutYouField(form.aboutYou, { form = form.copy(aboutYou = it) })
        }
        FormCard {
            if (profile.primaryPhone.isNotBlank()) VerifiedPhone(profile.primaryPhone)
            FormListField(
                label = "Emails",
                items = form.emails,
                onRemove = { email -> form = form.copy(emails = form.emails - email) },
                typed = form.typedEmail,
                onTypedChange = {
                    form = form.copy(typedEmail = it)
                    showEmailError = false
                },
                onAdd = { withTypedEmail()?.let { form = it } },
                addText = "Add an email",
                keyboardType = KeyboardType.Email,
                error = if (showEmailError) "Enter a full email address" else null
            )
        }
    }
}
