package com.vidflix.premium.network

import com.vidflix.premium.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object LiveVideoFeedClient {
    val sharedOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    suspend fun fetchFeed(category: String = "All", page: Int = 1): Result<List<MediaItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val channelParam = when (category.lowercase()) {
                "music" -> "&channel=music"
                "movies" -> "&channel=shortfilms"
                "sports" -> "&channel=sport"
                "gaming" -> "&channel=videogames"
                "news" -> "&channel=news"
                "education" -> "&channel=tech"
                "shorts" -> "&shorter_than=2"
                else -> ""
            }
            val sortParam = if (category.equals("Trending", true) || category == "All") "trending" else "visited-week"
            val url = "https://api.dailymotion.com/videos?fields=id,title,thumbnail_720_url,duration,views_total,owner.screenname,channel&sort=$sortParam$channelParam&limit=15&page=$page"

            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "RJFlix/2.1 Android")
                .build()

            val body = sharedOkHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body?.string() ?: error("Empty response")
            }

            parseVideoList(body, category)
        }
    }

    suspend fun searchVideos(query: String, page: Int = 1): Result<List<MediaItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://api.dailymotion.com/videos?fields=id,title,thumbnail_720_url,duration,views_total,owner.screenname,channel&search=$encoded&limit=15&page=$page"
            val req = Request.Builder().url(url).header("User-Agent", "RJFlix/2.1 Android").build()
            val body = sharedOkHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body?.string() ?: error("Empty response")
            }
            parseVideoList(body, "Search")
        }
    }

    suspend fun resolvePlayableUrl(rawStreamUrl: String): String = withContext(Dispatchers.IO) {
        if (!rawStreamUrl.startsWith("dm:")) return@withContext rawStreamUrl
        val videoId = rawStreamUrl.removePrefix("dm:")
        runCatching {
            val req = Request.Builder()
                .url("https://www.dailymotion.com/player/metadata/video/$videoId")
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0.0.0 Mobile Safari/537.36")
                .build()
            val body = sharedOkHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body?.string() ?: ""
            }
            val json = JSONObject(body)
            val qualities = json.optJSONObject("qualities")
            val autoArr = qualities?.optJSONArray("auto")
            val hlsUrl = autoArr?.optJSONObject(0)?.optString("url")
            if (!hlsUrl.isNullOrBlank()) hlsUrl else "https://www.dailymotion.com/video/$videoId"
        }.getOrElse { "https://www.dailymotion.com/video/$videoId" }
    }

    private fun parseVideoList(jsonStr: String, fallbackCat: String): List<MediaItem> {
        val list = JSONObject(jsonStr).optJSONArray("list") ?: return emptyList()
        return buildList {
            for (i in 0 until list.length()) {
                val o = list.getJSONObject(i)
                val id = o.optString("id")
                val sec = o.optInt("duration", 0)
                val mm = sec / 60
                val ss = sec % 60
                val views = o.optLong("views_total", 0L)
                val viewLabel = when {
                    views >= 1_000_000 -> "${views / 1_000_000}M"
                    views >= 1_000 -> "${views / 1_000}K"
                    else -> views.toString()
                }
                add(
                    MediaItem(
                        id = "dm_$id",
                        title = o.optString("title", "Video"),
                        creator = o.optString("owner.screenname", "Creator"),
                        category = o.optString("channel", fallbackCat).replaceFirstChar { it.uppercase() },
                        duration = "%02d:%02d".format(mm, ss),
                        quality = "720p",
                        thumbnailUrl = o.optString("thumbnail_720_url", ""),
                        streamUrl = "dm:$id",
                        description = "Live video from RJFlix Feed (ID: $id)",
                        isShort = sec in 1..60,
                        viewCount = viewLabel
                    )
                )
            }
        }
    }
}
