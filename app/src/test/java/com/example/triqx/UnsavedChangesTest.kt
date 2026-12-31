package com.example.triqx

import com.example.triqx.data.local.ContactEntity
import com.example.triqx.data.local.UserProfile
import com.example.triqx.ui.contacts.ContactForm
import com.example.triqx.ui.contacts.toForm
import com.example.triqx.ui.profile.toForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class UnsavedChangesTest {

    private val contact = ContactEntity(displayName = "Asha", phoneNumbers = listOf("+1 555 0100"))
    private val profile = UserProfile(
        firstName = "Asha",
        phoneNumbers = listOf("+1 555 0100", "+1 555 0101"),
        emails = listOf("a@example.com")
    )

    @Test
    fun emptyRowsAndSpacesAreNotChangesToAContact() {
        val form = contact.toForm()
        assertEquals(form, form.copy(name = "Asha ", phones = form.phones + "").cleaned())
        assertEquals(ContactForm(), ContactForm(phones = listOf("", " ")).cleaned())
    }

    @Test
    fun editedRowIsAChangeToAContact() {
        val form = contact.toForm()
        assertNotEquals(form, form.copy(phones = listOf("+1 555 0199")).cleaned())
    }

    @Test
    fun emailNotAddedYetIsAChangeToTheProfile() {
        assertEquals(profile.toForm(), profile.toForm())
        assertNotEquals(profile.toForm(), profile.toForm().copy(typedEmail = "b@example.com"))
    }

    @Test
    fun savingTheProfileKeepsWhatThePageDoesNotShow() {
        val saved = profile.toForm().copy(firstName = " Asha R ").applyTo(profile)
        assertEquals(profile.copy(firstName = "Asha R", isFirstLogin = false), saved)
    }
}
