package com.example.triqx.data.local

/**
 * Represents a single message inside a conversation thread.
 */
data class ChatMessage(
    val senderName: String,               // Sender's name (e.g. "John Doe", "Mom") or "You"
    val subText: String? = null,          // Optional subtitle (e.g. Email Subject, Channel/Account)
    val bodyText: String,                 // Main message body content
    val timestamp: Long,                  // Time received/sent in milliseconds
    val isFromYou: Boolean = senderName.equals("You", ignoreCase = true),
    val mediaUri: String? = null,         // Image / Sticker URI if available
    val mediaType: String? = null,        // MIME type e.g. "image/jpeg", "image/webp"
    val copiedOnly: Boolean = false       // Your reply was only copied for you to paste, Triqx did not send it
)
