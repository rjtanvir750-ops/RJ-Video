package com.vidflix.premium.ui.screens

import android.app.ActivityManager
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vidflix.premium.BuildConfig
import com.vidflix.premium.R
import com.vidflix.premium.RJFlixApp
import com.vidflix.premium.data.prefs.AppSettings
import com.vidflix.premium.network.UpdateInfo
import com.vidflix.premium.network.UpdateManager
import com.vidflix.premium.ui.util.Formatters
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as RJFlixApp
    val scope = rememberCoroutineScope()

    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }
    var isUpdating by remember { mutableStateOf(false) }

    val cacheBytes = remember {
        fun dirSize(f: File): Long = if (f.isDirectory) (f.listFiles()?.sumOf { dirSize(it) } ?: 0L) else f.length()
        dirSize(context.cacheDir)
    }
    val isLowRamDevice = remember {
        (context.getSystemService(ActivityManager::class.java))?.isLowRamDevice ?: false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("RJFlix Settings & Updates") }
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
            // About RJFlix Banner Card
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Image(
                        painter = painterResource(id = R.drawable.rjflix_banner),
                        contentDescription = "RJFlix Banner",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                            .clip(RoundedCornerShape(12.dp))
                    )
                    Text("RJFlix v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})", fontWeight = FontWeight.Bold)
                    Text("Explore More, Do More! Multi-module Android media, browser, AI & GitHub hub.")
                }
            }

            // In-App GitHub Auto-Updater
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("App Updates (GitHub)", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = {
                        updateStatus = "Checking GitHub..."
                        scope.launch {
                            UpdateManager.checkForUpdates()
                                .onSuccess { info ->
                                    updateInfo = info
                                    updateStatus = if (info.hasUpdate) {
                                        "New version ${info.versionName} available!"
                                    } else {
                                        "You are on the latest version (${info.versionName})."
                                    }
                                }
                                .onFailure { updateStatus = "Check failed: ${it.message}" }
                        }
                    }) { Text("Check for Updates") }

                    if (updateStatus != null) Text(updateStatus!!, style = MaterialTheme.typography.bodyMedium)

                    updateInfo?.takeIf { it.hasUpdate }?.let { info ->
                        Text(info.notes, style = MaterialTheme.typography.bodySmall)
                        if (isUpdating) {
                            LinearProgressIndicator(progress = { downloadProgress }, modifier = Modifier.fillMaxWidth())
                        }
                        Button(enabled = !isUpdating, onClick = {
                            isUpdating = true
                            scope.launch {
                                UpdateManager.downloadAndInstall(context, info) { downloadProgress = it }
                                    .onFailure { Toast.makeText(context, it.message, Toast.LENGTH_LONG).show() }
                                isUpdating = false
                            }
                        }) { Text("Download & Install ${info.versionName}") }
                    }
                }
            }

            // Theme & Appearance
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Theme & Personalization", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("PURPLE", "DARK", "LIGHT", "SYSTEM").forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { scope.launch { app.settingsStore.setThemeMode(mode) } },
                                label = { Text(mode) }
                            )
                        }
                    }
                    Text("Accent Color", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            0xFFA855F7L to "Purple",
                            0xFFEC4899L to "Pink",
                            0xFF22D3EEL to "Cyan",
                            0xFF10B981L to "Emerald"
                        ).forEach { (hex, label) ->
                            FilterChip(
                                selected = settings.accentHex == hex,
                                onClick = { scope.launch { app.settingsStore.setAccentHex(hex) } },
                                label = { Text(label) }
                            )
                        }
                    }
                    Text("Font Scale: ${"%.2f".format(settings.fontScale)}x")
                    Slider(
                        value = settings.fontScale,
                        onValueChange = { scope.launch { app.settingsStore.setFontScale(it) } },
                        valueRange = 0.85f..1.30f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = settings.language == "en",
                            onClick = { scope.launch { app.settingsStore.setLanguage("en") } },
                            label = { Text("English") }
                        )
                        FilterChip(
                            selected = settings.language == "bn",
                            onClick = { scope.launch { app.settingsStore.setLanguage("bn") } },
                            label = { Text("বাংলা") }
                        )
                    }
                }
            }

            // Performance & Cache
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Performance & Storage", style = MaterialTheme.typography.titleMedium)
                    Text("Device Low-RAM Flag: $isLowRamDevice • Cache: ${Formatters.formatBytes(cacheBytes)}")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Low-RAM Optimization Mode")
                        Switch(
                            checked = settings.lowRamMode,
                            onCheckedChange = { scope.launch { app.settingsStore.setLowRamMode(it) } }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Reduce UI Animations")
                        Switch(
                            checked = settings.reduceAnimations,
                            onCheckedChange = { scope.launch { app.settingsStore.setReduceAnimations(it) } }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            context.cacheDir.deleteRecursively()
                            Toast.makeText(context, "Cache cleared", Toast.LENGTH_SHORT).show()
                        }) { Text("Clear Cache") }
                        OutlinedButton(onClick = {
                            scope.launch {
                                app.settingsStore.resetAll()
                                Toast.makeText(context, "Settings reset to default", Toast.LENGTH_SHORT).show()
                            }
                        }) { Text("Reset Settings") }
                    }
                }
            }
        }
    }
}
