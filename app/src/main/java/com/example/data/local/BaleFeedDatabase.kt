package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.BotMeta
import com.example.data.model.BotPost
import kotlinx.coroutines.flow.Flow

@Dao
interface BotPostDao {
    @Query(
        "SELECT * FROM bot_posts WHERE deletedLocally = 0 " +
            "ORDER BY pinned DESC, baleDateEpoch DESC, baleMessageId DESC"
    )
    fun observeVisiblePosts(): Flow<List<BotPost>>

    @Query("SELECT * FROM bot_posts WHERE id = :id LIMIT 1")
    suspend fun getPostById(id: String): BotPost?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPosts(posts: List<BotPost>)

    @Query("UPDATE bot_posts SET bookmarked = :bookmarked WHERE id = :postId")
    suspend fun setBookmarked(postId: String, bookmarked: Boolean)

    @Query("UPDATE bot_posts SET pinned = :pinned WHERE id = :postId")
    suspend fun setPinned(postId: String, pinned: Boolean)

    @Query("UPDATE bot_posts SET deletedLocally = 1 WHERE id = :postId")
    suspend fun markDeletedLocally(postId: String)
}

@Dao
interface BotMetaDao {
    @Query("SELECT * FROM bot_meta WHERE id = 'main' LIMIT 1")
    fun observeMeta(): Flow<BotMeta?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeta(meta: BotMeta)
}

@Database(
    entities = [BotPost::class, BotMeta::class],
    version = 1,
    exportSchema = false,
)
abstract class BaleFeedDatabase : RoomDatabase() {
    abstract fun botPostDao(): BotPostDao
    abstract fun botMetaDao(): BotMetaDao

    companion object {
        @Volatile
        private var instance: BaleFeedDatabase? = null

        fun getInstance(context: Context): BaleFeedDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BaleFeedDatabase::class.java,
                    "bale_feed.db",
                ).build().also { instance = it }
            }
    }
}
