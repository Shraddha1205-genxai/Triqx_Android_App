package com.example.triqx

import com.example.triqx.service.email.EmailProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailProviderTest {

    @Test
    fun gmailAndOutlookAreEmailPackages() {
        assertEquals(EmailProvider.GMAIL, EmailProvider.fromPackageName("com.google.android.gm"))
        assertEquals(EmailProvider.OUTLOOK, EmailProvider.fromPackageName("com.microsoft.office.outlook"))
        assertTrue(EmailProvider.isEmailPackage("com.google.android.gm"))
    }

    @Test
    fun lookalikePackagesAreNotEmail() {
        assertNull(EmailProvider.fromPackageName("com.google.android.gms"))
        assertFalse(EmailProvider.isEmailPackage("com.whatsapp"))
        assertFalse(EmailProvider.isEmailPackage("com.example.mailbox"))
    }

    @Test
    fun conversationKeyMatchesOnPackagePrefixOnly() {
        assertTrue(EmailProvider.isEmailConversation("com.google.android.gm_email_a@b.com"))
        assertFalse(EmailProvider.isEmailConversation("com.google.android.gms_tag"))
        assertFalse(EmailProvider.isEmailConversation("com.whatsapp_mail group"))
    }
}
