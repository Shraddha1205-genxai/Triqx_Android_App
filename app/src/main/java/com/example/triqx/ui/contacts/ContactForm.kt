package com.example.triqx.ui.contacts

import com.example.triqx.data.local.ContactEntity
import java.io.Serializable

/** What the contact page shows. Serializable, so typed text survives a rotation. */
data class ContactForm(
    val name: String = "",
    val officialName: String = "",
    val phones: List<String> = emptyList(),
    val emails: List<String> = emptyList(),
    val notes: String = ""
) : Serializable {

    /** As it would be saved: trimmed, without the empty rows. Two forms that save the same are equal here. */
    fun cleaned() = ContactForm(
        name = name.trim(),
        officialName = officialName.trim(),
        phones = phones.map { it.trim() }.filter { it.isNotEmpty() },
        emails = emails.map { it.trim() }.filter { it.isNotEmpty() },
        notes = notes.trim()
    )
}

fun ContactEntity.toForm() = ContactForm(
    name = displayName,
    officialName = officialName.orEmpty(),
    phones = phoneNumbers,
    emails = emails,
    notes = about.orEmpty()
).cleaned()
