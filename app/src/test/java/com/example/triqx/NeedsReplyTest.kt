package com.example.triqx

import com.example.triqx.data.local.ChatMessage
import com.example.triqx.ui.home.mayNeedReply
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class NeedsReplyTest {

    private val now = TimeUnit.DAYS.toMillis(100)
    private val incoming = ChatMessage("Asha", bodyText = "Are you coming?", timestamp = now - 1000)

    private fun check(latest: ChatMessage?, sender: String = "Asha", answeredAt: Long? = null) =
        mayNeedReply(latest, sender, answeredAt, now)

    @Test
    fun theOtherSideWroteLast() {
        assertTrue(check(incoming))
        assertFalse(check(incoming.copy(isFromYou = true)))
        assertFalse(check(incoming.copy(bodyText = " ")))
        assertFalse(check(null))
    }

    @Test
    fun onlyTheLastSevenDaysCount() {
        assertTrue(check(incoming.copy(timestamp = now - TimeUnit.DAYS.toMillis(7))))
        assertFalse(check(incoming.copy(timestamp = now - TimeUnit.DAYS.toMillis(7) - 1)))
    }

    @Test
    fun answeredUntilANewerMessageArrives() {
        assertFalse(check(incoming, answeredAt = incoming.timestamp))
        assertTrue(check(incoming, answeredAt = incoming.timestamp - 1))
    }

    @Test
    fun noReplyAddressesAreSkipped() {
        for (sender in listOf("no-reply@bank.com", "NoReply@shop.in", "do_not_reply@x.com", "donotreply-alerts@x.com")) {
            assertFalse(sender, check(incoming, sender))
        }
        assertTrue(check(incoming, "asha@noreply.com"))
    }
}
