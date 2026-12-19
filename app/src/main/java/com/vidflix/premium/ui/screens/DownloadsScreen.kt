package com.vidflix.premium.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vidflix.premium.RJFlixApp
import com.vidflix.premium.data.prefs.AppSettings
import com.vidflix.premium.ui.util.Formatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    settings: AppSettings,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as RJFlixApp
    val scope = rememberCoroutineScope()
    val downloads by app.database.downloadDao().observeAll().collectAsState(initial = emptyList())

    var searchQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var newUrl by remember { mutableStateOf("") }
    var newTitle by remember { mutableStateOf("") }

    val availableSpace = remember(downloads.size) { app.downloadEngine.getAvailableStorageBytes() }
    val filtered = remember(downloads, searchQuery) {
        if (searchQuery.isBlank()) downloads
        else downloads.filter { it.title.contains(searchQuery, true) || it.url.contains(searchQuery, true) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Downloads (${downloads.size})") },
                actions = {
                    IconButton(onClick = { app.downloadEngine.clearFinished() }) {
                        Icon(Icons.Default.CleaningServices, contentDescription = "Clear Finished")
                    }
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "Add URL")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Free Space: ${Formatters.formatBytes(availableSpace)}", fontWeight = FontWeight.Bold)
                        Text("Folder: ${app.downloadEngine.getDownloadDir().name}", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Wi-Fi Only", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.width(6.dp))
                        Switch(
                            checked = settings.wifiOnlyDownloads,
                            onCheckedChange = { scope.launch { app.settingsStore.setWifiOnly(it) } }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search downloads") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No downloads yet. Tap + to add a direct URL.")
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filtered, key = { it.id }) { item ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(item.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(modifier = Modifier.height(4.dp))
                                val progress = if (item.totalBytes > 0) {
                                    (item.downloadedBytes.toFloat() / item.totalBytes).coerceIn(0f, 1f)
                                } else 0f
                                if (item.status == "DOWNLOADING" || item.status == "PAUSED") {
                                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                                    Spacer(modifier = Modifier.height(4.dp))
                                }
                                Text(
                                    "${item.status} • ${Formatters.formatBytes(item.downloadedBytes)} / ${Formatters.formatBytes(item.totalBytes)}" +
                                        if (item.speedBps > 0) " • ${Formatters.formatBytes(item.speedBps)}/s" else "",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (!item.errorMessage.isNullOrBlank()) {
                                    Text(item.errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (item.status == "DOWNLOADING") {
                                        TextButton(onClick = { app.downloadEngine.pause(item) }) { Text("Pause") }
                                    } else if (item.status == "PAUSED" || item.status == "FAILED") {
                                        TextButton(onClick = { app.downloadEngine.resume(item) }) { Text("Resume / Retry") }
                                    }
                                    if (item.status == "DOWNLOADING" || item.status == "QUEUED") {
                                        TextButton(onClick = { app.downloadEngine.cancel(item) }) { Text("Cancel") }
                                    }
                                    TextButton(onClick = { app.downloadEngine.delete(item) }) { Text("Delete") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("New URL Download") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newUrl, onValueChange = { newUrl = it }, label = { Text("Direct File / Media URL") })
                    OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("File Name (optional)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (newUrl.startsWith("http")) {
                        app.downloadEngine.enqueue(newUrl.trim(), newTitle.ifBlank { null })
                        newUrl = ""
                        newTitle = ""
                        showAddDialog = false
                    }
                }) { Text("Start") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }
}
