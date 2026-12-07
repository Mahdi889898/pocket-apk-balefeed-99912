package com.example.data.repository

import android.content.Context
import com.example.data.local.BaleFeedDatabase
import com.example.data.local.BotMetaDao
import com.example.data.local.BotPostDao
import com.example.data.model.BaleMessage
import com.example.data.model.BaleUpdate
import com.example.data.model.BotMeta
import com.example.data.model.BotPost
import com.example.data.model.MediaType
import com.example.data.remote.BaleBotApiService
import com.example.data.remote.BaleBotConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

data class SyncSummary(
    val botName: String,
    val botUsername: String,
    val totalFetched: Int,
    val newPostsCount: Int,
)

class BaleFeedRepository(
    private val postDao: BotPostDao,
    private val metaDao: BotMetaDao,
    private val baleApi: BaleBotApiService = BaleBotApiService.create(),
) {
    constructor(context: Context) : this(
        postDao = BaleFeedDatabase.getInstance(context).botPostDao(),
        metaDao = BaleFeedDatabase.getInstance(context).botMetaDao(),
    )

    fun observeBotMeta(): Flow<BotMeta?> = metaDao.observeMeta()

    fun observePosts(): Flow<List<BotPost>> = postDao.observeVisiblePosts()

    suspend fun syncFromBaleBot(): Result<SyncSummary> {
        return try {
            if (!BaleBotConfig.isTokenConfigured()) {
                return Result.failure(
                    IllegalStateException("توکن ربات بله (BALE_BOT_TOKEN) هنوز در Secrets تنظیم نشده است.")
                )
            }
            val token = BaleBotConfig.rawToken()
            val meResp = baleApi.getMe(token)
            if (!meResp.ok || meResp.result == null) {
                return Result.failure(
                    IllegalStateException(meResp.description ?: "خطا در اتصال به ربات بله (getMe)")
                )
            }
            val botUser = meResp.result

            val updatesResp = baleApi.getUpdates(token = token, limit = 100)
            if (!updatesResp.ok) {
                return Result.failure(
                    IllegalStateException(updatesResp.description ?: "خطا در دریافت پیام‌های ربات بله")
                )
            }

            val updates = updatesResp.result.orEmpty()
            val mapped = mapUpdatesToPosts(token, updates)

            var newCount = 0
            val toUpsert = ArrayList<BotPost>(mapped.size)
            for (incoming in mapped) {
                val existing = postDao.getPostById(incoming.id)
                if (existing == null) {
                    newCount++
                    toUpsert.add(incoming)
                } else {
                    toUpsert.add(
                        incoming.copy(
                            pinned = existing.pinned,
                            bookmarked = existing.bookmarked,
                            deletedLocally = existing.deletedLocally,
                            mediaFilePath = incoming.mediaFilePath ?: existing.mediaFilePath,
                        )
                    )
                }
            }
            if (toUpsert.isNotEmpty()) {
                postDao.upsertPosts(toUpsert)
            }

            val botName = botUser.displayName().trim().take(100).ifBlank { "ربات بله" }
            val botUsername = (botUser.username ?: "").trim().take(64)
            metaDao.upsertMeta(
                BotMeta(
                    id = "main",
                    botId = botUser.id,
                    botName = botName,
                    botUsername = botUsername,
                    totalPosts = mapped.size.toLong(),
                    lastSyncedEpoch = System.currentTimeMillis() / 1000L,
                )
            )

            Result.success(
                SyncSummary(
                    botName = botName,
                    botUsername = botUsername,
                    totalFetched = mapped.size,
                    newPostsCount = newCount,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: retrofit2.HttpException) {
            val friendly = when (e.code()) {
                401, 404 -> "توکن ربات بله نامعتبر است یا یافت نشد (کد ${e.code()})."
                409 -> "برای این ربات وب‌هوک فعال است و دریافت مستقیم پیام‌ها مسدود شده است."
                else -> "خطای سرور بله (کد ${e.code()})"
            }
            Result.failure(IllegalStateException(friendly, e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun mapUpdatesToPosts(
        token: String,
        updates: List<BaleUpdate>,
    ): List<BotPost> {
        val byId = LinkedHashMap<String, BotPost>()
        for (update in updates) {
            val msg = update.primaryMessage() ?: continue
            val chatId = msg.chat?.id ?: 0L
            val docId = "msg_${chatId}_${msg.messageId}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            val post = buildPostFromMessage(token, update.updateId, msg, docId)
            if (post.text.isNotBlank() || !post.mediaFileId.isNullOrBlank()) {
                byId[docId] = post
            }
        }
        return byId.values.toList()
    }

    private suspend fun buildPostFromMessage(
        token: String,
        updateId: Long,
        msg: BaleMessage,
        docId: String,
    ): BotPost {
        val sender = msg.senderChat?.displayTitle()
            ?: msg.from?.displayName()
            ?: msg.chat?.displayTitle()
            ?: "ربات بله"
        val chatTitle = msg.chat?.displayTitle()
        val bodyText = (msg.text ?: msg.caption).orEmpty().trim().take(4096)

        var mediaType = MediaType.TEXT
        var fileId: String? = null
        var fileName: String? = null
        var mimeType: String? = null
        var fileSize: Long? = null
        var durationSec: Long? = null

        val largestPhoto = msg.photo?.maxByOrNull { it.width * it.height }
        when {
            largestPhoto != null -> {
                mediaType = MediaType.PHOTO
                fileId = largestPhoto.fileId
                fileSize = largestPhoto.fileSize
            }
            msg.video != null -> {
                mediaType = MediaType.VIDEO
                fileId = msg.video.fileId
                fileName = msg.video.fileName
                mimeType = msg.video.mimeType
                fileSize = msg.video.fileSize
                durationSec = msg.video.duration.toLong()
            }
            msg.document != null -> {
                mediaType = MediaType.DOCUMENT
                fileId = msg.document.fileId
                fileName = msg.document.fileName
                mimeType = msg.document.mimeType
                fileSize = msg.document.fileSize
            }
            msg.audio != null -> {
                mediaType = MediaType.AUDIO
                fileId = msg.audio.fileId
                fileName = listOfNotNull(msg.audio.performer, msg.audio.title)
                    .joinToString(" - ")
                    .takeIf { it.isNotBlank() }
                mimeType = msg.audio.mimeType
                fileSize = msg.audio.fileSize
                durationSec = msg.audio.duration.toLong()
            }
            msg.voice != null -> {
                mediaType = MediaType.VOICE
                fileId = msg.voice.fileId
                mimeType = msg.voice.mimeType
                fileSize = msg.voice.fileSize
                durationSec = msg.voice.duration.toLong()
            }
        }

        val resolvedPath = if (!fileId.isNullOrBlank()) {
            try {
                val fileResp = baleApi.getFile(token, fileId)
                if (fileResp.ok) fileResp.result?.filePath else null
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }

        return BotPost(
            id = docId,
            baleUpdateId = updateId.coerceAtLeast(0L),
            baleMessageId = msg.messageId.coerceAtLeast(0L),
            baleChatId = msg.chat?.id ?: 0L,
            baleDateEpoch = msg.date.coerceAtLeast(0L),
            senderName = sender.take(120),
            chatTitle = chatTitle?.take(120),
            mediaType = mediaType.name,
            text = bodyText,
            mediaFileId = fileId,
            mediaFilePath = resolvedPath,
            mediaFileName = fileName,
            mediaMimeType = mimeType,
            mediaFileSize = fileSize,
            mediaDurationSec = durationSec,
        )
    }

    suspend fun toggleBookmark(post: BotPost) {
        postDao.setBookmarked(post.id, !post.bookmarked)
    }

    suspend fun togglePin(post: BotPost) {
        postDao.setPinned(post.id, !post.pinned)
    }

    suspend fun deleteLocally(postId: String) {
        postDao.markDeletedLocally(postId)
    }
}
