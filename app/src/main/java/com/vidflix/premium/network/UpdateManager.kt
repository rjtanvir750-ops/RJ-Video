package com.vidflix.premium.network

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.vidflix.premium.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val tag: String,
    val apkUrl: String,
    val sha256: String,
    val size: Long,
    val notes: String,
    val hasUpdate: Boolean
)

object UpdateManager {
    private const val UPDATE_JSON_URL =
        "https://raw.githubusercontent.com/rjtanvir750-ops/RJ-Video/main/update.json"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun checkForUpdates(): Result<UpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(UPDATE_JSON_URL).header("Cache-Control", "no-cache").build()
            val body = client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body?.string() ?: error("Empty response")
            }
            val json = JSONObject(body)
            val remoteCode = json.optInt("versionCode", 0)
            UpdateInfo(
                versionCode = remoteCode,
                versionName = json.optString("versionName", "2.0.0"),
                tag = json.optString("tag", ""),
                apkUrl = json.optString("apkUrl", ""),
                sha256 = json.optString("sha256", ""),
                size = json.optLong("size", 0L),
                notes = json.optString("notes", ""),
                hasUpdate = remoteCode > BuildConfig.VERSION_CODE
            )
        }
    }

    suspend fun downloadAndInstall(
        context: Context,
        info: UpdateInfo,
        onProgress: (Float) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val outFile = File(context.cacheDir, "RJFlix-${info.versionName}.apk")
            val req = Request.Builder().url(info.apkUrl).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Download failed: HTTP ${resp.code}")
                val body = resp.body ?: error("Empty APK body")
                val total = body.contentLength().coerceAtLeast(1L)
                var copied = 0L
                val digest = MessageDigest.getInstance("SHA-256")
                outFile.outputStream().use { out ->
                    body.byteStream().use { input ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n == -1) break
                            out.write(buf, 0, n)
                            digest.update(buf, 0, n)
                            copied += n
                            onProgress((copied.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
                if (info.sha256.isNotBlank()) {
                    val actualHash = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actualHash.equals(info.sha256, ignoreCase = true)) {
                        outFile.delete()
                        error("SHA-256 verification failed!")
                    }
                }
            }

            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        }
    }
}
