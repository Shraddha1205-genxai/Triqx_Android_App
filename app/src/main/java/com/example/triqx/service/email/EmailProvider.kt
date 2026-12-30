package com.example.triqx.service.email

/**
 * Supported email providers for 1-stage AI notification replies.
 */
enum class EmailProvider(
    val id: String,
    val displayName: String,
    val supportedPackages: List<String>
) {
    GMAIL(
        id = "GMAIL",
        displayName = "Google / Gmail",
        supportedPackages = listOf("com.google.android.gm")
    ),
    OUTLOOK(
        id = "OUTLOOK",
        displayName = "Microsoft / Outlook",
        supportedPackages = listOf("com.microsoft.office.outlook")
    );

    companion object {
        fun fromString(value: String?): EmailProvider = when (value?.uppercase()?.trim()) {
            "OUTLOOK" -> OUTLOOK
            else -> GMAIL
        }

        fun fromPackageName(packageName: String): EmailProvider? {
            return entries.firstOrNull { packageName in it.supportedPackages }
        }

        fun isEmailPackage(packageName: String): Boolean = fromPackageName(packageName) != null

        /** conversationKey is "${packageName}_$chatTag". */
        fun isEmailConversation(conversationKey: String): Boolean {
            return entries.any { provider ->
                provider.supportedPackages.any { conversationKey.startsWith("${it}_") }
            }
        }
    }
}
