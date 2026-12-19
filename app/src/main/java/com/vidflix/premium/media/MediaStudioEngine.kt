package com.vidflix.premium.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.*
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer

data class MediaMetadataInfo(
    val title: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val bitrate: Int,
    val mimeType: String,
    val frameRate: String,
    val hasAudio: Boolean,
    val hasVideo: Boolean,
    val fileSizeBytes: Long
)

object MediaStudioEngine {
    fun getStudioOutputDir(context: Context): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
            ?: File(context.filesDir, "studio")
        val dir = File(base, "RJFlix_Studio")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun inspectMedia(context: Context, uri: Uri): Result<MediaMetadataInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val bitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toIntOrNull() ?: 0
            val mime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE) ?: "unknown"
            val fps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE) ?: "Auto"
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE) ?: uri.lastPathSegment ?: "Media"
            retriever.release()

            val size = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L

            MediaMetadataInfo(
                title = title,
                durationMs = duration,
                width = width,
                height = height,
                bitrate = bitrate,
                mimeType = mime,
                frameRate = fps,
                hasAudio = hasAudio,
                hasVideo = hasVideo,
                fileSizeBytes = size
            )
        }
    }

    suspend fun extractFrame(context: Context, uri: Uri, timeMs: Long): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)
            val bmp = retriever.getFrameAtTime(timeMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: error("Could not extract frame at ${timeMs}ms")
            retriever.release()

            val outFile = File(getStudioOutputDir(context), "frame_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            bmp.recycle()
            outFile
        }
    }

    suspend fun trimOrMuteMedia(
        context: Context,
        uri: Uri,
        startMs: Long,
        endMs: Long,
        muteAudio: Boolean
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val extractor = MediaExtractor()
            extractor.setDataSource(context, uri, null)

            val outFile = File(
                getStudioOutputDir(context),
                (if (muteAudio) "muted_" else "trimmed_") + "${System.currentTimeMillis()}.mp4"
            )
            val muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val trackIndexMap = mutableMapOf<Int, Int>()
            var maxBufSize = 256 * 1024

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (muteAudio && mime.startsWith("audio/")) continue
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    extractor.selectTrack(i)
                    val dstIndex = muxer.addTrack(format)
                    trackIndexMap[i] = dstIndex
                    if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxBufSize = maxOf(maxBufSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                }
            }

            if (trackIndexMap.isEmpty()) error("No compatible audio/video tracks found")

            muxer.start()
            val buffer = ByteBuffer.allocate(maxBufSize)
            val bufferInfo = MediaCodec.BufferInfo()

            if (startMs > 0) {
                extractor.seekTo(startMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            val endUs = if (endMs > startMs) endMs * 1000L else Long.MAX_VALUE

            while (true) {
                bufferInfo.offset = 0
                bufferInfo.size = extractor.readSampleData(buffer, 0)
                if (bufferInfo.size < 0) {
                    bufferInfo.size = 0
                    break
                }
                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs > endUs) break

                val srcTrack = extractor.sampleTrackIndex
                val dstTrack = trackIndexMap[srcTrack]
                if (dstTrack != null) {
                    bufferInfo.presentationTimeUs = sampleTimeUs
                    bufferInfo.flags = extractor.sampleFlags
                    muxer.writeSampleData(dstTrack, buffer, bufferInfo)
                }
                extractor.advance()
            }

            muxer.stop()
            muxer.release()
            extractor.release()
            outFile
        }
    }

    suspend fun convertOrCompressImage(
        context: Context,
        uri: Uri,
        format: Bitmap.CompressFormat,
        quality: Int,
        rotateDegrees: Float = 0f
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(uri) ?: error("Unable to open image")
            var bmp = input.use { BitmapFactory.decodeStream(it) } ?: error("Invalid image file")

            if (rotateDegrees != 0f) {
                val matrix = Matrix().apply { postRotate(rotateDegrees) }
                val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                bmp.recycle()
                bmp = rotated
            }

            val ext = when (format) {
                Bitmap.CompressFormat.PNG -> "png"
                Bitmap.CompressFormat.JPEG -> "jpg"
                else -> "webp"
            }
            val outFile = File(getStudioOutputDir(context), "img_${System.currentTimeMillis()}.$ext")
            FileOutputStream(outFile).use { fos ->
                bmp.compress(format, quality.coerceIn(10, 100), fos)
            }
            bmp.recycle()
            outFile
        }
    }
}
