package com.vidflix.premium.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

data class MediaItem(
    val id: String,
    val title: String,
    val creator: String,
    val category: String,
    val duration: String,
    val quality: String,
    val thumbnailUrl: String,
    val streamUrl: String,
    val description: String,
    val isLive: Boolean = false,
    val isShort: Boolean = false,
    val viewCount: String = "1.2M"
)

@Entity(tableName = "ai_sites")
data class AiSiteEntity(
    @PrimaryKey val url: String,
    val name: String,
    val category: String,
    val pricing: String = "Free",
    val provider: String = "Web AI",
    val description: String = "",
    val isFavorite: Boolean = false,
    val collectionName: String = "General",
    val lastVisitedAt: Long = 0L
)

@Entity(tableName = "github_repos")
data class GitHubRepoEntity(
    @PrimaryKey val fullName: String,
    val name: String,
    val url: String,
    val stars: Int,
    val description: String,
    val category: String = "AI Model",
    val language: String = "Python",
    val isFavorite: Boolean = false,
    val lastVisitedAt: Long = 0L
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val filePath: String,
    val mimeType: String = "video/mp4",
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val status: String = "QUEUED", // QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, CANCELLED
    val speedBps: Long = 0L,
    val priority: Int = 0,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playback_history")
data class PlaybackHistoryEntity(
    @PrimaryKey val url: String,
    val title: String,
    val thumbnailUrl: String,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val folder: String = "Default",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "browser_history")
data class BrowserHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "translation_history")
data class TranslationHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sourceText: String,
    val translatedText: String,
    val sourceLang: String,
    val targetLang: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "recycle_bin")
data class RecycleBinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originalPath: String,
    val trashPath: String,
    val fileName: String,
    val mediaType: String,
    val sizeBytes: Long,
    val deletedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "torrent_history")
data class TorrentHistoryEntity(
    @PrimaryKey val infoHash: String,
    val name: String,
    val magnetOrPath: String,
    val totalSize: Long,
    val fileCount: Int,
    val trackersCount: Int,
    val filesSummary: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_logs")
data class VaultAccessLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val action: String,
    val success: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)
