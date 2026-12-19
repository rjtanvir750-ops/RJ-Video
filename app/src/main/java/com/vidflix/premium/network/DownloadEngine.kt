package com.vidflix.premium.network

import android.app.NotificationManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Environment
import android.os.StatFs
import androidx.core.app.NotificationCompat
import com.vidflix.premium.data.db.DownloadDao
import com.vidflix.premium.data.model.DownloadEntity
import com.vidflix.premium.data.prefs.SettingsStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class DownloadEngine(
    private val context: Context,
    private val dao: DownloadDao,
    private val settingsStore: SettingsStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun getDownloadDir(): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "downloads")
        val dir = File(base, "RJFlix")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getAvailableStorageBytes(): Long {
        return runCatching {
            val stat = StatFs(getDownloadDir().absolutePath)
            stat.availableBytes
        }.getOrDefault(0L)
    }

    fun isOnWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    fun enqueue(url: String, customTitle: String? = null, mimeType: String = "application/octet-stream", priority: Int = 0) {
        scope.launch {
            val existing = dao.findByUrl(url)
            if (existing != null && existing.status == "COMPLETED" && File(existing.filePath).exists()) {
                return@launch
            }
            val cleanName = sanitizeFileName(customTitle ?: guessFileName(url))
            val targetFile = File(getDownloadDir(), cleanName)
            val entity = existing?.copy(status = "QUEUED", errorMessage = null, priority = priority)
                ?: DownloadEntity(
                    id = UUID.randomUUID().toString(),
                    title = cleanName,
                    url = url,
                    filePath = targetFile.absolutePath,
                    mimeType = mimeType,
                    priority = priority,
                    status = "QUEUED"
                )
            dao.upsert(entity)
            startDownload(entity)
        }
    }

    fun startDownload(entity: DownloadEntity) {
        if (activeJobs[entity.id]?.isActive == true) return
        activeJobs[entity.id] = scope.launch {
            try {
                val settings = settingsStore.settings.first()
                if (settings.wifiOnlyDownloads && !isOnWifi()) {
                    dao.upsert(entity.copy(status = "PAUSED", errorMessage = "Waiting for Wi-Fi (Wi-Fi Only enabled)"))
                    return@launch
                }

                val outFile = File(entity.filePath)
                outFile.parentFile?.mkdirs()
                val existingBytes = if (outFile.exists()) outFile.length() else 0L

                val reqBuilder = Request.Builder()
                    .url(entity.url)
                    .header("User-Agent", "RJFlix/2.0 Android")
                if (existingBytes > 0L) {
                    reqBuilder.header("Range", "bytes=$existingBytes-")
                }

                dao.upsert(entity.copy(status = "DOWNLOADING", downloadedBytes = existingBytes, errorMessage = null))

                client.newCall(reqBuilder.build()).execute().use { resp ->
                    if (!resp.isSuccessful && resp.code != 206) {
                        dao.upsert(entity.copy(status = "FAILED", errorMessage = "HTTP ${resp.code}"))
                        return@launch
                    }

                    val body = resp.body ?: run {
                        dao.upsert(entity.copy(status = "FAILED", errorMessage = "Empty response body"))
                        return@launch
                    }

                    val isPartial = resp.code == 206
                    val startOffset = if (isPartial) existingBytes else 0L
                    val contentLen = body.contentLength()
                    val totalBytes = if (contentLen > 0) startOffset + contentLen else entity.totalBytes

                    RandomAccessFile(outFile, "rw").use { raf ->
                        raf.seek(startOffset)
                        val buf = ByteArray(16 * 1024)
                        var downloaded = startOffset
                        var lastReportTime = System.currentTimeMillis()
                        var bytesSinceLast = 0L

                        body.byteStream().use { input ->
                            while (isActive) {
                                val read = input.read(buf)
                                if (read == -1) break
                                raf.write(buf, 0, read)
                                downloaded += read
                                bytesSinceLast += read

                                val now = System.currentTimeMillis()
                                val dt = now - lastReportTime
                                if (dt >= 450L) {
                                    val speedBps = (bytesSinceLast * 1000L) / dt.coerceAtLeast(1L)
                                    dao.upsert(
                                        entity.copy(
                                            status = "DOWNLOADING",
                                            downloadedBytes = downloaded,
                                            totalBytes = totalBytes,
                                            speedBps = speedBps
                                        )
                                    )
                                    lastReportTime = now
                                    bytesSinceLast = 0L
                                }
                            }
                        }

                        if (isActive) {
                            dao.upsert(
                                entity.copy(
                                    status = "COMPLETED",
                                    downloadedBytes = downloaded,
                                    totalBytes = if (totalBytes > 0) totalBytes else downloaded,
                                    speedBps = 0L
                                )
                            )
                            notifyComplete(entity.title)
                        }
                    }
                }
            } catch (e: CancellationException) {
                // Paused or cancelled by user
            } catch (e: Exception) {
                dao.upsert(entity.copy(status = "FAILED", speedBps = 0L, errorMessage = e.message ?: "Download error"))
            } finally {
                activeJobs.remove(entity.id)
            }
        }
    }

    fun pause(entity: DownloadEntity) {
        activeJobs[entity.id]?.cancel()
        activeJobs.remove(entity.id)
        scope.launch {
            dao.upsert(entity.copy(status = "PAUSED", speedBps = 0L))
        }
    }

    fun resume(entity: DownloadEntity) {
        startDownload(entity)
    }

    fun cancel(entity: DownloadEntity) {
        activeJobs[entity.id]?.cancel()
        activeJobs.remove(entity.id)
        scope.launch {
            runCatching { File(entity.filePath).delete() }
            dao.upsert(entity.copy(status = "CANCELLED", speedBps = 0L))
        }
    }

    fun delete(entity: DownloadEntity) {
        activeJobs[entity.id]?.cancel()
        activeJobs.remove(entity.id)
        scope.launch {
            runCatching { File(entity.filePath).delete() }
            dao.deleteById(entity.id)
        }
    }

    fun clearFinished() {
        scope.launch { dao.clearFinished() }
    }

    private fun notifyComplete(title: String) {
        runCatching {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val notif = NotificationCompat.Builder(context, "rjflix_downloads")
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("Download Complete")
                .setContentText(title)
                .setAutoCancel(true)
                .build()
            nm.notify(title.hashCode(), notif)
        }
    }

    private fun guessFileName(url: String): String {
        val raw = url.substringBefore("?").substringAfterLast("/", "rjflix_file_${System.currentTimeMillis()}")
        return if (raw.contains(".")) raw else "$raw.bin"
    }

    private fun sanitizeFileName(name: String): String {
        return name.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(90)
    }
}
