package com.example.triqx

import com.example.triqx.data.local.ContactEntity
import com.example.triqx.data.local.ObligationEntity
import com.example.triqx.ui.filters.contactMatches
import com.example.triqx.ui.home.matchRanges
import com.example.triqx.ui.priority.searchTasks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchTest {

    private val bill = task(1, "Pay electricity bill", "Tata Power", amount = 1500.0, due = 20)
    private val call = task(2, "Call back", "Rahul", due = 10)
    private val paid = task(3, "Pay rent", "Landlord", amount = 21500.0, status = "Done", completedAt = 5)
    private val dismissed = task(4, "Pay parking fine", "City", amount = 99.5, status = "Dismissed", completedAt = 9)
    private val deleted = task(5, "Pay old bill", "Tata Power", amount = 1500.0, status = "Deleted")
    private val tasks = listOf(bill, call, paid, dismissed, deleted)

    private fun task(
        id: Long, title: String, identity: String, amount: Double? = null, due: Long? = null,
        status: String = "Pending", completedAt: Long? = null
    ) = ObligationEntity(
        id = id, title = title, identity = identity, createdAt = 0, dueTimestamp = due,
        amount = amount, status = status, completedAt = completedAt
    )

    private fun find(query: String) = searchTasks(tasks, query).map { it.id }

    @Test
    fun findsByTitleAndPersonInAnyCase() {
        assertEquals(listOf(1L, 4L, 3L), find("PAY"))
        assertEquals(listOf(2L), find(" rahul "))
        assertEquals(emptyList<Long>(), find("nothing like this"))
    }

    @Test
    fun neverFindsDeletedTasks() {
        assertEquals(listOf(1L), find("tata"))
    }

    @Test
    fun findsAmountsHoweverTheyAreTyped() {
        listOf("1500", "1,500", "₹1,500", "1500.00", "15").forEach { assertEquals(it, listOf(1L), find(it)) }
        assertEquals(listOf(4L), find("99.5"))
        assertEquals(emptyList<Long>(), find("500"))
    }

    @Test
    fun findsEveryPlaceInAMessage() {
        assertEquals(listOf(0..3, 10..13), matchRanges("Rent, the rent", " rent "))
        assertEquals(listOf(0..1, 2..3), matchRanges("aaaa", "aa"))
        assertEquals(emptyList<IntRange>(), matchRanges("Rent", " "))
        assertEquals(emptyList<IntRange>(), matchRanges("Rent", "bill"))
    }

    @Test
    fun findsContactsByNameOrNumber() {
        val contact = ContactEntity(displayName = "Asha", officialName = "Asha Rao", phoneNumbers = listOf("+91-9876543210"))
        listOf("asha", "RAO", "98765 43210", "+91 987", "3210").forEach { assertTrue(it, contactMatches(contact, it)) }
        listOf("ravi", "555", "a1").forEach { assertFalse(it, contactMatches(contact, it)) }
    }
}
