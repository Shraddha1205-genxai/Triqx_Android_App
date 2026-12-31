package com.example.triqx.ui.filters

import com.example.triqx.data.local.ContactEntity

/** Matches a contact by name, or by number however it is written ("98765 43210" finds "+91-9876543210"). */
internal fun contactMatches(contact: ContactEntity, query: String): Boolean {
    val text = query.trim()
    val digits = text.filter { it.isDigit() }
    return contact.displayName.contains(text, ignoreCase = true) ||
        contact.officialName?.contains(text, ignoreCase = true) == true ||
        (digits.isNotEmpty() && text.none { it.isLetter() } &&
            contact.phoneNumbers.any { number -> digits in number.filter { it.isDigit() } })
}
