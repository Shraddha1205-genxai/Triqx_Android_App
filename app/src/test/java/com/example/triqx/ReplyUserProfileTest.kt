package com.example.triqx

import com.example.triqx.data.local.UserProfile
import com.example.triqx.data.remote.dto.ReplyUserProfileDto
import com.example.triqx.data.remote.dto.toReplyUserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReplyUserProfileTest {

    @Test
    fun blankProfileIsLeftOut() {
        val profile = UserProfile(aboutMe = "  ", phoneNumbers = listOf("123"), emails = listOf("a@example.com"))
        assertNull(profile.toReplyUserProfile())
    }

    @Test
    fun blankPartsAreNull() {
        val profile = UserProfile(firstName = "Asha", aboutMe = " Likes short replies ")
        assertEquals(ReplyUserProfileDto("Asha", "Likes short replies", null), profile.toReplyUserProfile())
    }
}
