package com.example.triqx.ui.home

import com.example.triqx.data.local.ChatMessage
import java.util.concurrent.TimeUnit

private val REPLY_WINDOW_MS = TimeUnit.DAYS.toMillis(7)
private val NO_REPLY_NAMES = listOf("noreply", "donotreply")

/**
 * True when the other side wrote last, within the last week, and the user hasn't marked the chat as answered since.
 * [sender] is the sender's address, or the chat title when there is none.
 */
internal fun mayNeedReply(latest: ChatMessage?, sender: String, answeredAt: Long?, now: Long): Boolean {
    if (latest == null || latest.isFromYou || latest.bodyText.isBlank()) return false
    if (now - latest.timestamp > REPLY_WINDOW_MS) return false
    if (answeredAt != null && latest.timestamp <= answeredAt) return false
    // "no-reply@", "no_reply@" and "do.not.reply@" are all the same
    val name = sender.substringBefore('@').filter { it.isLetter() }.lowercase()
    return NO_REPLY_NAMES.none { it in name }
}
