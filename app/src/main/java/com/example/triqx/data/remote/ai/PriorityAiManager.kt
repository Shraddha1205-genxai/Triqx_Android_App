package com.example.triqx.data.remote.ai

import android.util.Log
import com.example.triqx.data.local.ActivityLogEntity
import com.example.triqx.data.local.ActivityType
import com.example.triqx.data.local.ChatMessage
import com.example.triqx.data.local.ObligationDao
import com.example.triqx.data.local.ObligationEntity
import com.example.triqx.data.local.isOpen
import com.example.triqx.data.remote.dto.KnownItemDto
import com.example.triqx.data.remote.dto.ObligationDto
import com.example.triqx.data.repository.ActivityLogger
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

private const val MAX_KNOWN_ITEMS = 30
private const val MAX_SOURCE_CHARS = 300

/** Every open item, then the most recently closed ones until there are 30 in total. */
internal fun knownItems(items: List<ObligationEntity>): List<KnownItemDto> {
    val (open, closed) = items.partition { it.isOpen }
    val recentlyClosed = closed
        .sortedByDescending { it.completedAt ?: it.createdAt }
        .take((MAX_KNOWN_ITEMS - open.size).coerceAtLeast(0))
    return (open + recentlyClosed).map {
        KnownItemDto(
            id = it.id,
            title = it.title,
            category = it.category.name,
            amount = it.amount,
            dueTimestamp = it.dueTimestamp,
            status = if (it.isOpen) "open" else "closed"
        )
    }
}

/**
 * Decides what to save from the AI's proposals. It may only change an open item of this conversation,
 * and never adds one whose title is already there in any status. A new item remembers [source], the message
 * that led to the check; later changes keep it.
 */
internal fun obligationChanges(
    conversationKey: String,
    conversationTitle: String,
    existing: List<ObligationEntity>,
    proposals: List<ObligationDto>,
    now: Long,
    source: ChatMessage? = null
): List<ObligationEntity> {
    val items = existing.toMutableList()
    val changes = mutableListOf<ObligationEntity>()

    for (proposal in proposals) {
        val index = items.indexOfFirst { it.id == proposal.itemId && it.isOpen }
        when (proposal.action) {
            "update" -> if (index >= 0) {
                val current = items[index]
                items[index] = current.copy(
                    title = proposal.title.ifBlank { current.title },
                    dueTimestamp = proposal.dueTimestamp ?: current.dueTimestamp,
                    urgency = proposal.urgencyEnum,
                    amount = proposal.amount ?: current.amount
                )
                changes += items[index]
            }
            "done" -> if (index >= 0) {
                items[index] = items[index].copy(status = "Done", completedAt = now)
                changes += items[index]
            }
            "new", null -> if (items.none { sameTitle(it.title, proposal.title) }) {
                val item = ObligationEntity(
                    title = proposal.title,
                    category = proposal.categoryEnum,
                    identity = proposal.identity.ifBlank { conversationTitle },
                    createdAt = now,
                    dueTimestamp = proposal.dueTimestamp,
                    urgency = proposal.urgencyEnum,
                    amount = proposal.amount,
                    conversationKey = conversationKey,
                    confidence = proposal.confidence,
                    sourceSender = source?.senderName?.ifBlank { conversationTitle },
                    sourceText = source?.bodyText?.take(MAX_SOURCE_CHARS),
                    sourceTimestamp = source?.timestamp
                )
                items += item
                changes += item
            }
        }
    }
    return changes
}

/** What to show in the activity list for a saved item, or null when it is still the same as [before]. */
internal fun activityFor(before: ObligationEntity?, saved: ObligationEntity): ActivityType? = when {
    before == null -> ActivityType.TaskAdded
    saved.status == "Done" -> ActivityType.TaskClosedByTriqx
    saved != before -> ActivityType.TaskUpdated
    else -> null
}

private val NOT_LETTER_OR_DIGIT = Regex("[^\\p{L}\\p{M}\\p{N}]")

/** Ignores case, spaces and punctuation: "Pay ₹5,000 rent" is the same as "pay 5000 rent." */
private fun sameTitle(a: String, b: String): Boolean =
    a.replace(NOT_LETTER_OR_DIGIT, "").equals(b.replace(NOT_LETTER_OR_DIGIT, ""), ignoreCase = true)

/** Keeps a conversation's obligations up to date with its latest messages. */
@Singleton
class PriorityAiManager @Inject constructor(
    private val backendPriorityAiService: BackendPriorityAiService,
    private val obligationDao: ObligationDao,
    private val activityLogger: ActivityLogger
) {

    companion object {
        private const val TAG = "PriorityAiManager"
    }

    // One check at a time per conversation, so the next one already knows what this one saved.
    private val checkLocks = ConcurrentHashMap<String, Mutex>()

    suspend fun extractAndSaveObligations(
        conversationKey: String,
        conversationTitle: String,
        packageName: String,
        messages: List<ChatMessage>
    ) {
        checkLocks.computeIfAbsent(conversationKey) { Mutex() }.withLock {
            val proposals = backendPriorityAiService.extractObligations(
                conversationTitle = conversationTitle,
                packageName = packageName,
                messages = messages,
                knownItems = knownItems(obligationDao.getByConversationKey(conversationKey))
            )
            if (proposals.isEmpty()) return

            // Messages are newest first, and a check always starts with an incoming one
            val source = messages.firstOrNull { !it.isFromYou }
            var before = emptyList<ObligationEntity>()
            val saved = obligationDao.applyChanges(conversationKey) { existing ->
                before = existing
                obligationChanges(conversationKey, conversationTitle, existing, proposals, System.currentTimeMillis(), source)
                    .also { Log.i(TAG, "'$conversationKey': ${proposals.size} proposed, ${it.size} applied") }
            }
            activityLogger.write {
                for (item in saved) {
                    val type = activityFor(before.find { it.id == item.id }, item) ?: continue
                    insert(
                        ActivityLogEntity(
                            type = type,
                            title = item.title,
                            obligationId = item.id,
                            conversationKey = conversationKey,
                            timestamp = System.currentTimeMillis()
                        )
                    )
                }
            }
        }
    }
}
