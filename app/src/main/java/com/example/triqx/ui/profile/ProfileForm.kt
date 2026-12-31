package com.example.triqx.ui.profile

import com.example.triqx.data.local.UserProfile
import java.io.Serializable

/** What the profile page shows. Serializable, so typed text survives a rotation. */
data class ProfileForm(
    val firstName: String,
    val lastName: String,
    val whatYouDo: String,
    val aboutYou: String,
    val emails: List<String>,
    /** Typed next to the add button, but not added yet. */
    val typedEmail: String = ""
) : Serializable {

    /** The profile with this form's values; everything the page doesn't show stays as it was. */
    fun applyTo(profile: UserProfile) = profile.copy(
        firstName = firstName.trim(),
        lastName = lastName.trim(),
        phoneNumbers = listOf(profile.primaryPhone).filter { it.isNotBlank() } + profile.phoneNumbers.drop(1),
        emails = emails,
        aboutMe = aboutYou.trim(),
        professionalDetails = whatYouDo.trim(),
        isFirstLogin = false
    )
}

fun UserProfile.toForm() = ProfileForm(
    firstName = firstName,
    lastName = lastName,
    whatYouDo = professionalDetails,
    aboutYou = aboutMe,
    emails = emails
)
