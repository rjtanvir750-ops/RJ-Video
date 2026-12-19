package com.vidflix.premium.network

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class GitHubRepoDetail(
    val fullName: String,
    val description: String,
    val stars: Int,
    val forks: Int,
    val language: String,
    val license: String,
    val defaultBranch: String,
    val openIssues: Int,
    val updatedAt: String,
    val latestRelease: String,
    val zipUrl: String
)

data class GitHubFileEntry(
    val name: String,
    val path: String,
    val type: String, // file or dir
    val size: Long,
    val downloadUrl: String?
)

object GitHubApiClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private fun getJson(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "RJFlix-Android")
            .build()
        return client.newCall(req).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
        }
    }

    suspend fun fetchRepoDetail(fullName: String): Result<GitHubRepoDetail> = withContext(Dispatchers.IO) {
        runCatching {
            val body = getJson("https://api.github.com/repos/$fullName")
                ?: error("GitHub API rate limit or repo not found")
            val json = JSONObject(body)
            val branch = json.optString("default_branch", "main")
            val licenseObj = json.optJSONObject("license")
            val licenseName = licenseObj?.optString("spdx_id")?.takeIf { it.isNotBlank() && it != "null" } ?: "Unspecified"

            val releaseTag = runCatching {
                val relBody = getJson("https://api.github.com/repos/$fullName/releases/latest")
                if (relBody != null) JSONObject(relBody).optString("tag_name", "None") else "None"
            }.getOrDefault("None")

            GitHubRepoDetail(
                fullName = fullName,
                description = json.optString("description", ""),
                stars = json.optInt("stargazers_count", 0),
                forks = json.optInt("forks_count", 0),
                language = json.optString("language", "Unknown"),
                license = licenseName,
                defaultBranch = branch,
                openIssues = json.optInt("open_issues_count", 0),
                updatedAt = json.optString("updated_at", "").take(10),
                latestRelease = releaseTag,
                zipUrl = "https://github.com/$fullName/archive/refs/heads/$branch.zip"
            )
        }
    }

    suspend fun fetchReadme(fullName: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val body = getJson("https://api.github.com/repos/$fullName/readme")
                ?: error("README not found")
            val json = JSONObject(body)
            val encoded = json.optString("content", "").replace("\n", "")
            String(Base64.decode(encoded, Base64.DEFAULT))
        }
    }

    suspend fun fetchContents(fullName: String, path: String = ""): Result<List<GitHubFileEntry>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanPath = path.trim('/')
            val url = if (cleanPath.isEmpty()) {
                "https://api.github.com/repos/$fullName/contents"
            } else {
                "https://api.github.com/repos/$fullName/contents/$cleanPath"
            }
            val body = getJson(url) ?: error("Unable to load directory")
            val arr = JSONArray(body)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        GitHubFileEntry(
                            name = obj.optString("name"),
                            path = obj.optString("path"),
                            type = obj.optString("type"),
                            size = obj.optLong("size", 0L),
                            downloadUrl = obj.optString("download_url").takeIf { it.isNotBlank() && it != "null" }
                        )
                    )
                }
            }.sortedWith(compareBy({ it.type != "dir" }, { it.name.lowercase() }))
        }
    }

    suspend fun fetchRawText(downloadUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(downloadUrl).header("User-Agent", "RJFlix-Android").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body?.string()?.take(60_000) ?: ""
            }
        }
    }

    suspend fun checkUrlReachable(url: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(url).head().header("User-Agent", "RJFlix/2.0").build()
            client.newCall(req).execute().use { it.code in 200..499 }
        }.getOrDefault(false)
    }
}
