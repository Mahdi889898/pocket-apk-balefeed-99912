package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class MediaType {
    TEXT,
    PHOTO,
    VIDEO,
    DOCUMENT,
    AUDIO,
    VOICE;

    companion object {
        fun fromRaw(raw: String?): MediaType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TEXT
    }
}

@Entity(tableName = "bot_meta")
data class BotMeta(
    @PrimaryKey val id: String = "main",
    val botId: Long = 0L,
    val botName: String = "",
    val botUsername: String = "",
    val totalPosts: Long = 0L,
    val lastSyncedEpoch: Long = 0L,
)

@Entity(tableName = "bot_posts")
data class BotPost(
    @PrimaryKey val id: String,
    val baleUpdateId: Long = 0L,
    val baleMessageId: Long = 0L,
    val baleChatId: Long = 0L,
    val baleDateEpoch: Long = 0L,
    val senderName: String = "",
    val chatTitle: String? = null,
    val mediaType: String = MediaType.TEXT.name,
    val text: String = "",
    val mediaFileId: String? = null,
    val mediaFilePath: String? = null,
    val mediaFileName: String? = null,
    val mediaMimeType: String? = null,
    val mediaFileSize: Long? = null,
    val mediaDurationSec: Long? = null,
    val pinned: Boolean = false,
    val bookmarked: Boolean = false,
    val deletedLocally: Boolean = false,
) {
    fun parsedMediaType(): MediaType = MediaType.fromRaw(mediaType)
}
