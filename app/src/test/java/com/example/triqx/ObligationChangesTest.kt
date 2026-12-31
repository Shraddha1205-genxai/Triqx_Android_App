package com.example.triqx

import com.example.triqx.data.local.ActivityType
import com.example.triqx.data.local.ChatMessage
import com.example.triqx.data.local.ObligationEntity
import com.example.triqx.data.local.ObligationUrgency
import com.example.triqx.data.remote.ai.activityFor
import com.example.triqx.data.remote.ai.knownItems
import com.example.triqx.data.remote.ai.obligationChanges
import com.example.triqx.data.remote.dto.ExtractObligationsResponse
import com.example.triqx.data.remote.dto.ObligationDto
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ObligationChangesTest {

    private val now = 1_000L

    private fun item(id: Long, title: String, status: String = "Pending", completedAt: Long? = null) =
        ObligationEntity(
            id = id, title = title, identity = "Asha", createdAt = 1, dueTimestamp = 50, amount = 5000.0,
            status = status, conversationKey = "chat", completedAt = completedAt
        )

    private fun apply(existing: List<ObligationEntity>, vararg proposals: ObligationDto) =
        obligationChanges("chat", "Asha", existing, proposals.toList(), now)

    @Test
    fun updateChangesTheOpenItem() {
        val changed = apply(
            listOf(item(1, "Pay rent")),
            ObligationDto("Pay January rent", dueTimestamp = 90, urgency = "High", action = "update", itemId = 1)
        ).single()

        assertEquals(1L, changed.id)
        assertEquals("Pay January rent", changed.title)
        assertEquals(90L, changed.dueTimestamp)
        assertEquals(ObligationUrgency.High, changed.urgency)
        assertEquals("Pending", changed.status)
    }

    @Test
    fun updateWithoutDateOrAmountKeepsTheOldOnes() {
        val changed = apply(listOf(item(1, "Pay rent")), ObligationDto("Pay rent", action = "update", itemId = 1)).single()

        assertEquals(50L, changed.dueTimestamp)
        assertEquals(5000.0, changed.amount!!, 0.0)
    }

    @Test
    fun doneClosesTheItemLikeTheUserDoes() {
        val changed = apply(listOf(item(1, "Pay rent")), ObligationDto("Pay rent", action = "done", itemId = 1)).single()

        assertEquals(item(1, "Pay rent", "Done", now), changed)
    }

    @Test
    fun activityIsOnlyListedForRealChanges() {
        val old = item(1, "Pay rent")
        assertEquals(ActivityType.TaskAdded, activityFor(null, old))
        assertEquals(ActivityType.TaskUpdated, activityFor(old, old.copy(dueTimestamp = 90)))
        assertEquals(ActivityType.TaskClosedByTriqx, activityFor(old, old.copy(status = "Done", completedAt = now)))
        assertEquals(null, activityFor(old, old.copy()))
    }

    @Test
    fun onlyNewItemsTakeTheSourceMessage() {
        val old = item(1, "Pay rent").copy(sourceSender = "Ravi", sourceText = "Rent please", sourceTimestamp = 5)
        val message = ChatMessage("Asha", bodyText = "x".repeat(400), timestamp = 900)

        val (updated, closed, added) = obligationChanges(
            "chat", "Asha", listOf(old, old.copy(id = 2, title = "Call Ravi")),
            listOf(
                ObligationDto("Pay January rent", action = "update", itemId = 1),
                ObligationDto("Call Ravi", action = "done", itemId = 2),
                ObligationDto("Send the file", action = "new")
            ),
            now, message
        )

        for (kept in listOf(updated, closed)) {
            assertEquals("Ravi", kept.sourceSender)
            assertEquals("Rent please", kept.sourceText)
            assertEquals(5L, kept.sourceTimestamp)
        }
        assertEquals("Asha", added.sourceSender)
        assertEquals(300, added.sourceText!!.length)
        assertEquals(900L, added.sourceTimestamp)
    }

    @Test
    fun changesToClosedItemsAreIgnored() {
        for (status in listOf("Done", "Dismissed", "Deleted")) {
            val existing = listOf(item(1, "Pay rent", status))
            assertTrue(apply(existing, ObligationDto("Call Asha", action = "update", itemId = 1)).isEmpty())
            assertTrue(apply(existing, ObligationDto("Call Asha", action = "done", itemId = 1)).isEmpty())
        }
    }

    @Test
    fun changesToUnknownItemsAreIgnored() {
        val existing = listOf(item(1, "Pay rent"))
        assertTrue(apply(existing, ObligationDto("Call Asha", action = "update", itemId = 7)).isEmpty())
        assertTrue(apply(existing, ObligationDto("Call Asha", action = "done", itemId = null)).isEmpty())
    }

    @Test
    fun sameTitleIsNotAddedAgainInAnyStatus() {
        for (status in listOf("Pending", "Done", "Dismissed", "Deleted")) {
            val existing = listOf(item(1, "Pay ₹5,000 rent", status))
            assertTrue(apply(existing, ObligationDto("pay 5000 Rent.", action = "new")).isEmpty())
        }
    }

    @Test
    fun repeatWithinOneAnswerIsAddedOnce() {
        assertEquals(1, apply(emptyList(), ObligationDto("Pay rent"), ObligationDto("Pay rent!")).size)
    }

    @Test
    fun twoBillsOfTheSameAmountAreBothKept() {
        val changes = apply(
            listOf(item(1, "Pay rent")),
            ObligationDto("Pay electricity bill", category = "Payment", amount = 5000.0, action = "new"),
            ObligationDto("Pay school fees", category = "Payment", amount = 5000.0, action = "new")
        )
        assertEquals(listOf("Pay electricity bill", "Pay school fees"), changes.map { it.title })
    }

    @Test
    fun answerFromAnOlderBackendCountsAsNew() {
        val json = """{"obligations":[{"title":"Pay rent","category":"Payment","identity":"Asha","dueTimestamp":null,"urgency":"High","amount":null,"confidence":0.9}]}"""
        val proposals = Gson().fromJson(json, ExtractObligationsResponse::class.java).obligations

        val added = apply(emptyList(), *proposals.toTypedArray()).single()
        assertEquals(0L, added.id)
        assertEquals("Pending", added.status)
    }

    @Test
    fun closedItemsFillUpTo30NewestFirst() {
        val open = (1L..28L).map { item(it, "open $it") }
        val closed = listOf(
            item(101, "old", "Done", 10), item(102, "newest", "Deleted", 30), item(103, "newer", "Dismissed", 20)
        )
        assertEquals((1L..28L) + listOf(102L, 103L), knownItems(closed + open).map { it.id })
    }

    @Test
    fun allOpenItemsAreSentBeyond30() {
        val open = (1L..35L).map { item(it, "open $it") }
        assertEquals(35, knownItems(open + item(99, "closed", "Done", 10)).size)
    }
}
