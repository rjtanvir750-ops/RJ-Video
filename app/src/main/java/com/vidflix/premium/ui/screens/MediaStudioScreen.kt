package com.vidflix.premium.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vidflix.premium.media.MediaMetadataInfo
import com.vidflix.premium.media.MediaStudioEngine
import com.vidflix.premium.ui.util.Formatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaStudioScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedMediaUri by remember { mutableStateOf<Uri?>(null) }
    var metadata by remember { mutableStateOf<MediaMetadataInfo?>(null) }
    var trimStartSec by remember { mutableStateOf("0") }
    var trimEndSec by remember { mutableStateOf("10") }
    var frameAtSec by remember { mutableStateOf("2") }

    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var imageQuality by remember { mutableFloatStateOf(85f) }
    var imageFormat by remember { mutableStateOf(Bitmap.CompressFormat.JPEG) }
    var rotateDeg by remember { mutableFloatStateOf(0f) }

    var busyMessage by remember { mutableStateOf<String?>(null) }
    var lastOutputPath by remember { mutableStateOf<String?>(null) }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            selectedMediaUri = uri
            scope.launch {
                metadata = MediaStudioEngine.inspectMedia(context, uri).getOrNull()
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) selectedImageUri = uri
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("RJFlix Media Studio") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (busyMessage != null) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(busyMessage!!, color = MaterialTheme.colorScheme.primary)
            }
            if (lastOutputPath != null) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Last Exported File", fontWeight = FontWeight.Bold)
                        Text(lastOutputPath!!, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            // Video / Audio Inspector, Trimmer, Mute, Frame Capture
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Video & Audio Lab", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = { mediaPicker.launch(arrayOf("video/*", "audio/*")) }) {
                        Text(if (selectedMediaUri == null) "Pick Video or Audio" else "Change Media File")
                    }
                    metadata?.let { info ->
                        Text("Title: ${info.title}")
                        Text("Duration: ${Formatters.formatDuration(info.durationMs)} • Size: ${Formatters.formatBytes(info.fileSizeBytes)}")
                        Text("Resolution: ${info.width}x${info.height} • Bitrate: ${info.bitrate / 1000} kbps • FPS: ${info.frameRate}")
                        Text("MIME: ${info.mimeType} • Video: ${info.hasVideo} • Audio: ${info.hasAudio}")
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = trimStartSec,
                            onValueChange = { trimStartSec = it },
                            label = { Text("Start (s)") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = trimEndSec,
                            onValueChange = { trimEndSec = it },
                            label = { Text("End (s)") },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = frameAtSec,
                            onValueChange = { frameAtSec = it },
                            label = { Text("Frame (s)") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = selectedMediaUri != null,
                            onClick = {
                                val uri = selectedMediaUri ?: return@Button
                                scope.launch {
                                    busyMessage = "Trimming media..."
                                    val s = (trimStartSec.toLongOrNull() ?: 0L) * 1000L
                                    val e = (trimEndSec.toLongOrNull() ?: 10L) * 1000L
                                    MediaStudioEngine.trimOrMuteMedia(context, uri, s, e, muteAudio = false)
                                        .onSuccess { lastOutputPath = it.absolutePath; Toast.makeText(context, "Trimmed!", Toast.LENGTH_SHORT).show() }
                                        .onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                                    busyMessage = null
                                }
                            }
                        ) { Text("Trim") }

                        OutlinedButton(
                            enabled = selectedMediaUri != null,
                            onClick = {
                                val uri = selectedMediaUri ?: return@OutlinedButton
                                scope.launch {
                                    busyMessage = "Muting audio track..."
                                    MediaStudioEngine.trimOrMuteMedia(context, uri, 0L, 0L, muteAudio = true)
                                        .onSuccess { lastOutputPath = it.absolutePath; Toast.makeText(context, "Muted video saved!", Toast.LENGTH_SHORT).show() }
                                        .onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                                    busyMessage = null
                                }
                            }
                        ) { Text("Mute") }

                        OutlinedButton(
                            enabled = selectedMediaUri != null,
                            onClick = {
                                val uri = selectedMediaUri ?: return@OutlinedButton
                                scope.launch {
                                    busyMessage = "Capturing frame..."
                                    val t = (frameAtSec.toLongOrNull() ?: 2L) * 1000L
                                    MediaStudioEngine.extractFrame(context, uri, t)
                                        .onSuccess { lastOutputPath = it.absolutePath; Toast.makeText(context, "Frame saved!", Toast.LENGTH_SHORT).show() }
                                        .onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                                    busyMessage = null
                                }
                            }
                        ) { Text("Frame") }
                    }
                }
            }

            // Image Converter, Compressor & Rotator
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Image Converter & Compressor", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = { imagePicker.launch("image/*") }) {
                        Text(if (selectedImageUri == null) "Pick Image" else "Change Image")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Bitmap.CompressFormat.JPEG to "JPEG",
                            Bitmap.CompressFormat.PNG to "PNG",
                            Bitmap.CompressFormat.WEBP_LOSSY to "WEBP"
                        ).forEach { (fmt, label) ->
                            FilterChip(selected = imageFormat == fmt, onClick = { imageFormat = fmt }, label = { Text(label) })
                        }
                    }
                    Text("Compression Quality: ${imageQuality.toInt()}%")
                    Slider(value = imageQuality, onValueChange = { imageQuality = it }, valueRange = 15f..100f)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0f, 90f, 180f, 270f).forEach { deg ->
                            FilterChip(selected = rotateDeg == deg, onClick = { rotateDeg = deg }, label = { Text("${deg.toInt()}°") })
                        }
                    }

                    Button(
                        enabled = selectedImageUri != null,
                        onClick = {
                            val uri = selectedImageUri ?: return@Button
                            scope.launch {
                                busyMessage = "Processing image..."
                                MediaStudioEngine.convertOrCompressImage(context, uri, imageFormat, imageQuality.toInt(), rotateDeg)
                                    .onSuccess { lastOutputPath = it.absolutePath; Toast.makeText(context, "Image exported!", Toast.LENGTH_SHORT).show() }
                                    .onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                                busyMessage = null
                            }
                        }
                    ) { Text("Convert & Compress Image") }
                }
            }
        }
    }
}
