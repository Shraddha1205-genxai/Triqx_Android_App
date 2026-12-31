package com.example.triqx.ui.profile

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.sp
import com.example.triqx.ui.components.FormField
import com.example.triqx.ui.components.FormLabel
import com.example.triqx.ui.theme.Dimens
import com.example.triqx.ui.theme.TriqxIcons

/** First and last name side by side, or stacked where that would be too tight. */
@Composable
fun NameFields(
    firstName: String,
    onFirstNameChange: (String) -> Unit,
    lastName: String,
    onLastNameChange: (String) -> Unit,
    firstNameError: String?
) {
    BoxWithConstraints {
        val sideBySide = maxWidth >= with(LocalDensity.current) { 280.sp.toDp() }
        val first: @Composable (Modifier) -> Unit = { modifier ->
            FormField("First name", firstName, onFirstNameChange, modifier, error = firstNameError)
        }
        val last: @Composable (Modifier) -> Unit = { modifier ->
            FormField("Last name", lastName, onLastNameChange, modifier, optional = true)
        }
        if (sideBySide) {
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpacingMedium)) {
                first(Modifier.weight(1f))
                last(Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpacingStandard)) {
                first(Modifier)
                last(Modifier)
            }
        }
    }
}

@Composable
fun WhatYouDoField(value: String, onValueChange: (String) -> Unit, hint: String? = null) {
    FormField("What you do", value, onValueChange, placeholder = "Your work and where", optional = true, hint = hint)
}

@Composable
fun AboutYouField(value: String, onValueChange: (String) -> Unit, hint: String? = null) {
    FormField(
        label = "About you",
        value = value,
        onValueChange = onValueChange,
        placeholder = "How you like to write, your family, your interests",
        optional = true,
        hint = hint,
        minLines = 3
    )
}

/** The number the user signed in with, which can't be changed here. */
@Composable
fun VerifiedPhone(phone: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.SpacingMicro)) {
            FormLabel("Phone number")
            Text(phone, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            Text(
                text = "Verified when you signed in",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            TriqxIcons.Lock,
            contentDescription = "Can't be changed",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(Dimens.IconSizeMedium)
        )
    }
}
