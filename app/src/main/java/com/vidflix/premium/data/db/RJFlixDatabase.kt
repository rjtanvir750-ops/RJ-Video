package com.vidflix.premium.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import com.vidflix.premium.data.model.*
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray

@Dao
interface AiSiteDao {
    @Query("SELECT * FROM ai_sites ORDER BY isFavorite DESC, name ASC")
    fun observeAll(): Flow<List<AiSiteEntity>>

    @Query("SELECT COUNT(*) FROM ai_sites")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<AiSiteEntity>)

    @Update
    suspend fun update(item: AiSiteEntity)
}

@Dao
interface GitHubRepoDao {
    @Query("SELECT * FROM github_repos ORDER BY isFavorite DESC, stars DESC")
    fun observeAll(): Flow<List<GitHubRepoEntity>>

    @Query("SELECT COUNT(*) FROM github_repos")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<GitHubRepoEntity>)

    @Update
    suspend fun update(item: GitHubRepoEntity)
}

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY priority DESC, createdAt DESC")
    fun observeAll(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): DownloadEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: DownloadEntity)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM downloads WHERE status IN ('COMPLETED', 'FAILED', 'CANCELLED')")
    suspend fun clearFinished()
}

@Dao
interface PlaybackHistoryDao {
    @Query("SELECT * FROM playback_history ORDER BY updatedAt DESC LIMIT 50")
    fun observeRecent(): Flow<List<PlaybackHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: PlaybackHistoryEntity)

    @Query("DELETE FROM playback_history")
    suspend fun clearAll()
}

@Dao
interface BrowserDao {
    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addBookmark(item: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)

    @Query("SELECT * FROM browser_history ORDER BY visitedAt DESC LIMIT 200")
    fun observeHistory(): Flow<List<BrowserHistoryEntity>>

    @Insert
    suspend fun addHistory(item: BrowserHistoryEntity)

    @Query("DELETE FROM browser_history")
    suspend fun clearHistory()
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 25")
    fun observeAll(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun delete(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface TranslationHistoryDao {
    @Query("SELECT * FROM translation_history ORDER BY timestamp DESC LIMIT 100")
    fun observeAll(): Flow<List<TranslationHistoryEntity>>

    @Insert
    suspend fun insert(item: TranslationHistoryEntity)

    @Query("DELETE FROM translation_history")
    suspend fun clearAll()
}

@Dao
interface RecycleBinDao {
    @Query("SELECT * FROM recycle_bin ORDER BY deletedAt DESC")
    fun observeAll(): Flow<List<RecycleBinEntity>>

    @Insert
    suspend fun insert(item: RecycleBinEntity)

    @Query("DELETE FROM recycle_bin WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM recycle_bin")
    suspend fun clearAll()
}

@Dao
interface TorrentHistoryDao {
    @Query("SELECT * FROM torrent_history ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<TorrentHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: TorrentHistoryEntity)

    @Query("DELETE FROM torrent_history WHERE infoHash = :infoHash")
    suspend fun delete(infoHash: String)
}

@Dao
interface VaultLogDao {
    @Query("SELECT * FROM vault_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeAll(): Flow<List<VaultAccessLogEntity>>

    @Insert
    suspend fun insert(item: VaultAccessLogEntity)
}

@Database(
    entities = [
        AiSiteEntity::class,
        GitHubRepoEntity::class,
        DownloadEntity::class,
        PlaybackHistoryEntity::class,
        BookmarkEntity::class,
        BrowserHistoryEntity::class,
        SearchHistoryEntity::class,
        TranslationHistoryEntity::class,
        RecycleBinEntity::class,
        TorrentHistoryEntity::class,
        VaultAccessLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RJFlixDatabase : RoomDatabase() {
    abstract fun aiSiteDao(): AiSiteDao
    abstract fun githubRepoDao(): GitHubRepoDao
    abstract fun downloadDao(): DownloadDao
    abstract fun playbackHistoryDao(): PlaybackHistoryDao
    abstract fun browserDao(): BrowserDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun translationHistoryDao(): TranslationHistoryDao
    abstract fun recycleBinDao(): RecycleBinDao
    abstract fun torrentHistoryDao(): TorrentHistoryDao
    abstract fun vaultLogDao(): VaultLogDao

    companion object {
        @Volatile
        private var INSTANCE: RJFlixDatabase? = null

        fun getInstance(context: Context): RJFlixDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RJFlixDatabase::class.java,
                    "rjflix_main.db"
                ).build().also { INSTANCE = it }
            }
        }

        suspend fun seedAssetsIfNeeded(context: Context, db: RJFlixDatabase) {
            if (db.aiSiteDao().count() == 0) {
                runCatching {
                    val jsonText = context.assets.open("free_ai_websites_100.json").bufferedReader().use { it.readText() }
                    val arr = JSONArray(jsonText)
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            val name = obj.optString("name")
                            val url = obj.optString("url")
                            add(
                                AiSiteEntity(
                                    url = url,
                                    name = name,
                                    category = classifyAiCategory(name, url),
                                    pricing = if (url.contains("huggingface.co")) "Open / Free" else "Free Tier",
                                    provider = extractHost(url),
                                    description = "Verified AI tool & workspace on ${extractHost(url)}"
                                )
                            )
                        }
                    }
                    db.aiSiteDao().insertAll(list)
                }
            }

            if (db.githubRepoDao().count() == 0) {
                runCatching {
                    val jsonText = context.assets.open("github_ai_100.json").bufferedReader().use { it.readText() }
                    val arr = JSONArray(jsonText)
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            val fullName = obj.optString("full_name")
                            val desc = obj.optString("desc")
                            add(
                                GitHubRepoEntity(
                                    fullName = fullName,
                                    name = obj.optString("name").removePrefix("GH: "),
                                    url = obj.optString("url"),
                                    stars = obj.optInt("stars", 0),
                                    description = desc,
                                    category = classifyRepoCategory(fullName, desc)
                                )
                            )
                        }
                    }
                    db.githubRepoDao().insertAll(list)
                }
            }
        }

        private fun extractHost(url: String): String {
            return url.removePrefix("https://").removePrefix("http://").substringBefore("/").removePrefix("www.")
        }

        private fun classifyAiCategory(name: String, url: String): String {
            val s = "$name $url".lowercase()
            return when {
                s.contains("code") || s.contains("cursor") || s.contains("replit") || s.contains("v0") || s.contains("bolt") || s.contains("dev") -> "Coding"
                s.contains("image") || s.contains("flux") || s.contains("leonardo") || s.contains("ideogram") || s.contains("midjourney") || s.contains("canva") -> "Image"
                s.contains("video") || s.contains("runway") || s.contains("pika") || s.contains("luma") || s.contains("kling") -> "Video"
                s.contains("audio") || s.contains("suno") || s.contains("udio") || s.contains("eleven") || s.contains("tts") || s.contains("voice") -> "Audio"
                s.contains("translate") || s.contains("deepl") -> "Translation"
                s.contains("write") || s.contains("grammar") || s.contains("quill") || s.contains("notion") -> "Writing"
                s.contains("search") || s.contains("perplexity") || s.contains("scholar") || s.contains("elicit") -> "Research"
                s.contains("huggingface") || s.contains("ollama") || s.contains("groq") || s.contains("together") -> "Models"
                else -> "Chatbot"
            }
        }

        private fun classifyRepoCategory(name: String, desc: String): String {
            val s = "$name $desc".lowercase()
            return when {
                s.contains("agent") || s.contains("autogen") || s.contains("crew") || s.contains("swarm") -> "AI Agents"
                s.contains("image") || s.contains("diffusion") || s.contains("flux") || s.contains("comfy") -> "Image Gen"
                s.contains("video") || s.contains("sora") || s.contains("animate") -> "Video Gen"
                s.contains("code") || s.contains("coder") || s.contains("copilot") || s.contains("aider") -> "Coding"
                s.contains("llm") || s.contains("llama") || s.contains("qwen") || s.contains("deepseek") || s.contains("gemma") -> "LLM Models"
                else -> "ML / Deep Learning"
            }
        }
    }
}
