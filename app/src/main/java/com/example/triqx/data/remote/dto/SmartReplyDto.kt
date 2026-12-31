package com.example.triqx.data.remote.dto

import com.example.triqx.data.local.UserProfile
import com.google.gson.annotations.SerializedName

/**
 * Request payload sent to backend for AI smart reply generation.
 */
data class SmartReplyRequest(
    @SerializedName("appPackage") val appPackage: String,
    @SerializedName("conversationTitle") val conversationTitle: String,
    @SerializedName("replyStyle") val replyStyle: String = "concise",
    @SerializedName("additionalPrompt") val additionalPrompt: String? = null,
    @SerializedName("replyCount") val replyCount: Int = 3,
    @SerializedName("messages") val messages: List<ReplyMessageDto>,
    @SerializedName("userProfile") val userProfile: ReplyUserProfileDto? = null,
    // The phone's clock and timezone, so the backend can make the prompt time-aware.
    @SerializedName("clientNow") val clientNow: Long = System.currentTimeMillis(),
    @SerializedName("timeZone") val timeZone: String = java.util.TimeZone.getDefault().id
)

/** What the AI is told about the user. Phone numbers and email addresses are left out on purpose. */
data class ReplyUserProfileDto(
    @SerializedName("name") val name: String?,
    @SerializedName("aboutMe") val aboutMe: String?,
    @SerializedName("professionalDetails") val professionalDetails: String?
)

/** Null when the user hasn't filled in anything the AI could use. */
fun UserProfile.toReplyUserProfile(): ReplyUserProfileDto? {
    val profile = ReplyUserProfileDto(
        // Not fullName: that says "User" when there is no name
        name = "$firstName $lastName".trim().ifBlank { null },
        aboutMe = aboutMe.trim().ifBlank { null },
        professionalDetails = professionalDetails.trim().ifBlank { null }
    )
    return profile.takeIf { it != ReplyUserProfileDto(null, null, null) }
}

/**
 * Individual message item in the conversation history.
 */
data class ReplyMessageDto(
    @SerializedName("sender") val sender: String,
    @SerializedName("text") val text: String,
    @SerializedName("timestamp") val timestamp: Long,
    @SerializedName("isFromUser") val isFromUser: Boolean,
    @SerializedName("mediaType") val mediaType: String? = null,
    @SerializedName("mediaBase64") val mediaBase64: String? = null
)

/**
 * Response payload received from backend AI service.
 */
data class SmartReplyResponse(
    @SerializedName("success") val success: Boolean = true,
    @SerializedName("replies") val replies: List<String> = emptyList(),
    @SerializedName("error") val error: String? = null
)
