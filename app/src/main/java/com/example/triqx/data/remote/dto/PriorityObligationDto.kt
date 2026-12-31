package com.example.triqx.data.remote.dto

import com.example.triqx.data.local.ObligationCategory
import com.example.triqx.data.local.ObligationUrgency
import com.google.gson.annotations.SerializedName

/**
 * Request payload sent to backend /ai/extract-obligations endpoint.
 */
data class ExtractObligationsRequest(
    @SerializedName("appPackage")
    val appPackage: String,
    @SerializedName("conversationTitle")
    val conversationTitle: String,
    @SerializedName("messages")
    val messages: List<ReplyMessageDto>,
    @SerializedName("knownItems")
    val knownItems: List<KnownItemDto>,
    @SerializedName("clientNow")
    val clientNow: Long = System.currentTimeMillis(),
    @SerializedName("timeZone")
    val timeZone: String = java.util.TimeZone.getDefault().id
)

/** An item Triqx already holds for the conversation, so the AI can update or close it. */
data class KnownItemDto(
    @SerializedName("id")
    val id: Long,
    @SerializedName("title")
    val title: String,
    @SerializedName("category")
    val category: String,
    @SerializedName("amount")
    val amount: Double?,
    @SerializedName("dueTimestamp")
    val dueTimestamp: Long?,
    @SerializedName("status")
    val status: String
)

/**
 * Single obligation item returned by AI extraction.
 */
data class ObligationDto(
    @SerializedName("title")
    val title: String,
    @SerializedName("category")
    val category: String = "Personal",
    @SerializedName("identity")
    val identity: String = "",
    @SerializedName("dueTimestamp")
    val dueTimestamp: Long? = null,
    @SerializedName("urgency")
    val urgency: String = "Medium",
    @SerializedName("amount")
    val amount: Double? = null,
    @SerializedName("confidence")
    val confidence: Float = 1.0f,
    /** "new", "update" or "done". Missing from older backends, which only return new items. */
    @SerializedName("action")
    val action: String? = null,
    @SerializedName("itemId")
    val itemId: Long? = null
) {
    val categoryEnum: ObligationCategory
        get() = ObligationCategory.fromString(category)

    val urgencyEnum: ObligationUrgency
        get() = ObligationUrgency.fromString(urgency)
}

/**
 * Response payload returned from /ai/extract-obligations.
 */
data class ExtractObligationsResponse(
    @SerializedName("obligations")
    val obligations: List<ObligationDto> = emptyList()
)
