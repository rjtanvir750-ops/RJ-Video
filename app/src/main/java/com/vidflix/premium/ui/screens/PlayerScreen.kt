package com.vidflix.premium.ui.screens

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.os.Build
import android.util.Rational
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.vidflix.premium.RJFlixApp
import com.vidflix.premium.data.CatalogRepository
import com.vidflix.premium.data.model.MediaItem
import com.vidflix.premium.data.model.PlaybackHistoryEntity
import com.vidflix.premium.network.LiveVideoFeedClient
import com.vidflix.premium.ui.util.Formatters
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    mediaItem: MediaItem,
    onBack: () -> Unit,
    onSelectRelated: (MediaItem) -> Unit,
    onOpenInBrowser: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val app = context.applicationContext as RJFlixApp
    val scope = rememberCoroutineScope()

    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var isLocked by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }
    var repeatEnabled by remember { mutableStateOf(false) }
    var bassBoostLevel by remember { mutableFloatStateOf(0f) }
    var eqPresetIndex by remember { mutableIntStateOf(0) }
    var sleepTimerMinutes by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var resolvedUrl by remember(mediaItem.streamUrl) { mutableStateOf<String?>(null) }

    val exoPlayer = remember(mediaItem.streamUrl) {
        val dataSourceFactory = OkHttpDataSource.Factory(LiveVideoFeedClient.sharedOkHttpClient)
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/124.0.0.0 Mobile Safari/537.36")
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .build()
    }

    LaunchedEffect(mediaItem.streamUrl) {
        errorMsg = null
        val target = LiveVideoFeedClient.resolvePlayableUrl(mediaItem.streamUrl)
        resolvedUrl = target
        exoPlayer.setMediaItem(ExoMediaItem.fromUri(target))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    // Audio Equalizer & Bass Boost attached to player audio session
    val equalizer = remember(exoPlayer) {
        runCatching { Equalizer(0, exoPlayer.audioSessionId).apply { enabled = true } }.getOrNull()
    }
    val bassBoost = remember(exoPlayer) {
        runCatching { BassBoost(0, exoPlayer.audioSessionId).apply { enabled = true } }.getOrNull()
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                errorMsg = error.localizedMessage ?: "Playback failed"
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            scope.launch {
                val pos = exoPlayer.currentPosition
                val dur = exoPlayer.duration.coerceAtLeast(0L)
                if (pos > 0L) {
                    app.database.playbackHistoryDao().upsert(
                        PlaybackHistoryEntity(
                            url = mediaItem.streamUrl,
                            title = mediaItem.title,
                            thumbnailUrl = mediaItem.thumbnailUrl,
                            positionMs = pos,
                            durationMs = dur
                        )
                    )
                }
            }
            runCatching { equalizer?.release() }
            runCatching { bassBoost?.release() }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Sleep timer countdown
    LaunchedEffect(sleepTimerMinutes) {
        if (sleepTimerMinutes > 0) {
            delay(sleepTimerMinutes * 60_000L)
            exoPlayer.pause()
            sleepTimerMinutes = 0
            Toast.makeText(context, "Sleep timer paused playback", Toast.LENGTH_SHORT).show()
        }
    }

    val audioManager = remember { context.getSystemService(AudioManager::class.java) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // Video Surface with brightness (left) & volume (right) vertical swipe gestures
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isLandscape) 300.dp else 250.dp)
                .pointerInput(isLocked) {
                    if (isLocked) return@pointerInput
                    detectVerticalDragGestures { change, dragAmount ->
                        val isLeft = change.position.x < size.width / 2f
                        if (isLeft && activity != null) {
                            val lp = activity.window.attributes
                            val curr = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                            lp.screenBrightness = (curr - dragAmount / 600f).coerceIn(0.05f, 1f)
                            activity.window.attributes = lp
                        } else if (!isLeft && audioManager != null) {
                            val dir = if (dragAmount < 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                            audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, 0)
                        }
                    }
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = !isLocked
                        this.resizeMode = resizeMode
                    }
                },
                update = { view ->
                    view.useController = !isLocked
                    view.resizeMode = resizeMode
                },
                modifier = Modifier.fillMaxSize()
            )

            // Top overlay controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    onBack()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Row {
                    IconButton(onClick = { isLocked = !isLocked }) {
                        Icon(
                            if (isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = "Lock Screen",
                            tint = Color.White
                        )
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && activity != null) {
                        IconButton(onClick = {
                            val params = PictureInPictureParams.Builder()
                                .setAspectRatio(Rational(16, 9))
                                .build()
                            activity.enterPictureInPictureMode(params)
                        }) {
                            Icon(Icons.Default.PictureInPictureAlt, contentDescription = "PiP", tint = Color.White)
                        }
                    }
                    IconButton(onClick = {
                        isLandscape = !isLandscape
                        activity?.requestedOrientation = if (isLandscape) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                        }
                    }) {
                        Icon(Icons.Default.ScreenRotation, contentDescription = "Orientation", tint = Color.White)
                    }
                }
            }
        }

        if (errorMsg != null) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth().padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(errorMsg ?: "", modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(onClick = {
                            errorMsg = null
                            exoPlayer.prepare()
                            exoPlayer.play()
                        }) { Text("Retry") }
                        OutlinedButton(onClick = {
                            val webUrl = if (mediaItem.streamUrl.startsWith("dm:")) {
                                "https://www.dailymotion.com/video/${mediaItem.streamUrl.removePrefix("dm:")}"
                            } else {
                                resolvedUrl ?: mediaItem.streamUrl
                            }
                            onOpenInBrowser(webUrl)
                        }) { Text("Browser") }
                    }
                }
            }
        }

        // Scrollable Player Controls & Related Videos
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(mediaItem.title, style = MaterialTheme.typography.titleLarge)
            Text("${mediaItem.creator} • ${mediaItem.quality} • ${mediaItem.category}", color = MaterialTheme.colorScheme.primary)
            Text(mediaItem.description, style = MaterialTheme.typography.bodyMedium)

            // Action Row: Skip, Speed, Aspect, Repeat, Download, Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                IconButton(onClick = { exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L)) }) {
                    Icon(Icons.Default.Replay10, contentDescription = "-10s")
                }
                IconButton(onClick = { exoPlayer.seekTo(exoPlayer.currentPosition + 10_000L) }) {
                    Icon(Icons.Default.Forward10, contentDescription = "+10s")
                }
                TextButton(onClick = {
                    playbackSpeed = when (playbackSpeed) {
                        1.0f -> 1.25f
                        1.25f -> 1.5f
                        1.5f -> 2.0f
                        2.0f -> 0.5f
                        else -> 1.0f
                    }
                    exoPlayer.setPlaybackSpeed(playbackSpeed)
                }) {
                    Text("${playbackSpeed}x")
                }
                TextButton(onClick = {
                    resizeMode = when (resizeMode) {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                }) {
                    Text(
                        when (resizeMode) {
                            AspectRatioFrameLayout.RESIZE_MODE_FILL -> "Fill"
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> "Zoom"
                            else -> "Fit"
                        }
                    )
                }
                IconButton(onClick = {
                    repeatEnabled = !repeatEnabled
                    exoPlayer.repeatMode = if (repeatEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                }) {
                    Icon(
                        Icons.Default.RepeatOne,
                        contentDescription = "Repeat",
                        tint = if (repeatEnabled) MaterialTheme.colorScheme.primary else LocalContentColor.current
                    )
                }
                IconButton(onClick = { app.downloadEngine.enqueue(mediaItem.streamUrl, "${mediaItem.title}.mp4") }) {
                    Icon(Icons.Default.Download, contentDescription = "Download")
                }
                IconButton(onClick = { Formatters.shareText(context, mediaItem.title, mediaItem.streamUrl) }) {
                    Icon(Icons.Default.Share, contentDescription = "Share")
                }
            }

            // Equalizer & Bass Boost + Sleep Timer Card
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Audio Equalizer & Sleep Timer", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Normal", 1 to "Bass", 2 to "Vocal").forEach { (idx, label) ->
                            FilterChip(
                                selected = eqPresetIndex == idx,
                                onClick = {
                                    eqPresetIndex = idx
                                    runCatching {
                                        equalizer?.let { eq ->
                                            if (eq.numberOfPresets > idx) eq.usePreset(idx.toShort())
                                        }
                                    }
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                    Text("Bass Boost: ${(bassBoostLevel * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = bassBoostLevel,
                        onValueChange = {
                            bassBoostLevel = it
                            runCatching { bassBoost?.setStrength((it * 1000).toInt().toShort()) }
                        }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Sleep Timer:", style = MaterialTheme.typography.labelMedium)
                        listOf(0, 15, 30, 60).forEach { min ->
                            FilterChip(
                                selected = sleepTimerMinutes == min,
                                onClick = { sleepTimerMinutes = min },
                                label = { Text(if (min == 0) "Off" else "${min}m") }
                            )
                        }
                    }
                }
            }

            Text("Related & Up Next", style = MaterialTheme.typography.titleMedium)
            CatalogRepository.mediaFeed.filter { it.id != mediaItem.id }.take(5).forEach { rel ->
                ListItem(
                    headlineContent = { Text(rel.title) },
                    supportingContent = { Text("${rel.creator} • ${rel.duration} • ${rel.quality}") },
                    leadingContent = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { onSelectRelated(rel) }) { Text("Play Now") }
            }
        }
    }
}
