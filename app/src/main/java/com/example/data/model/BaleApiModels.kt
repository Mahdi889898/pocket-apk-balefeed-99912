package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class BaleResponse<T>(
    val ok: Boolean = false,
    val result: T? = null,
    val description: String? = null,
    @Json(name = "error_code") val errorCode: Int? = null,
)

@JsonClass(generateAdapter = true)
data class BaleUser(
    val id: Long = 0L,
    @Json(name = "is_bot") val isBot: Boolean = false,
    @Json(name = "first_name") val firstName: String = "",
    @Json(name = "last_name") val lastName: String? = null,
    val username: String? = null,
) {
    fun displayName(): String =
        listOfNotNull(firstName.takeIf { it.isNotBlank() }, lastName?.takeIf { it.isNotBlank() })
            .joinToString(" ")
            .ifBlank { username ?: "ربات بله" }
}

@JsonClass(generateAdapter = true)
data class BaleChat(
    val id: Long = 0L,
    val type: String = "",
    val title: String? = null,
    val username: String? = null,
    @Json(name = "first_name") val firstName: String? = null,
    @Json(name = "last_name") val lastName: String? = null,
) {
    fun displayTitle(): String =
        title?.takeIf { it.isNotBlank() }
            ?: listOfNotNull(firstName?.takeIf { it.isNotBlank() }, lastName?.takeIf { it.isNotBlank() })
                .joinToString(" ")
                .takeIf { it.isNotBlank() }
            ?: username?.let { "@$it" }
            ?: "ربات بله"
}

@JsonClass(generateAdapter = true)
data class BalePhotoSize(
    @Json(name = "file_id") val fileId: String = "",
    val width: Int = 0,
    val height: Int = 0,
    @Json(name = "file_size") val fileSize: Long? = null,
)

@JsonClass(generateAdapter = true)
data class BaleVideo(
    @Json(name = "file_id") val fileId: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val duration: Int = 0,
    @Json(name = "file_name") val fileName: String? = null,
    @Json(name = "mime_type") val mimeType: String? = null,
    @Json(name = "file_size") val fileSize: Long? = null,
)

@JsonClass(generateAdapter = true)
data class BaleDocument(
    @Json(name = "file_id") val fileId: String = "",
    @Json(name = "file_name") val fileName: String? = null,
    @Json(name = "mime_type") val mimeType: String? = null,
    @Json(name = "file_size") val fileSize: Long? = null,
)

@JsonClass(generateAdapter = true)
data class BaleAudio(
    @Json(name = "file_id") val fileId: String = "",
    val duration: Int = 0,
    val performer: String? = null,
    val title: String? = null,
    @Json(name = "mime_type") val mimeType: String? = null,
    @Json(name = "file_size") val fileSize: Long? = null,
)

@JsonClass(generateAdapter = true)
data class BaleVoice(
    @Json(name = "file_id") val fileId: String = "",
    val duration: Int = 0,
    @Json(name = "mime_type") val mimeType: String? = null,
    @Json(name = "file_size") val fileSize: Long? = null,
)

@JsonClass(generateAdapter = true)
data class BaleMessage(
    @Json(name = "message_id") val messageId: Long = 0L,
    val from: BaleUser? = null,
    @Json(name = "sender_chat") val senderChat: BaleChat? = null,
    val chat: BaleChat? = null,
    val date: Long = 0L,
    val text: String? = null,
    val caption: String? = null,
    val photo: List<BalePhotoSize>? = null,
    val video: BaleVideo? = null,
    val document: BaleDocument? = null,
    val audio: BaleAudio? = null,
    val voice: BaleVoice? = null,
)

@JsonClass(generateAdapter = true)
data class BaleUpdate(
    @Json(name = "update_id") val updateId: Long = 0L,
    val message: BaleMessage? = null,
    @Json(name = "edited_message") val editedMessage: BaleMessage? = null,
    @Json(name = "channel_post") val channelPost: BaleMessage? = null,
    @Json(name = "edited_channel_post") val editedChannelPost: BaleMessage? = null,
) {
    fun primaryMessage(): BaleMessage? =
        channelPost ?: editedChannelPost ?: message ?: editedMessage
}

@JsonClass(generateAdapter = true)
data class BaleFile(
    @Json(name = "file_id") val fileId: String = "",
    @Json(name = "file_size") val fileSize: Long? = null,
    @Json(name = "file_path") val filePath: String? = null,
)

@JsonClass(generateAdapter = true)
data class BaleSendMessageRequest(
    @Json(name = "chat_id") val chatId: Long,
    val text: String,
)
