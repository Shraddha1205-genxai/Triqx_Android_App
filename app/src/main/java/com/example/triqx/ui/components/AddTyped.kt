package com.example.triqx.ui.components

/**
 * [items] plus the text typed next to the add button, so saving a form doesn't drop it.
 * Null when that text is not valid.
 */
fun addTyped(items: List<String>, typed: String, isValid: (String) -> Boolean): List<String>? {
    val text = typed.trim()
    return when {
        text.isEmpty() || text in items -> items
        isValid(text) -> items + text
        else -> null
    }
}

fun looksLikeEmail(text: String) = text.contains("@") && text.contains(".")

fun looksLikePhone(text: String) = text.length >= 8
