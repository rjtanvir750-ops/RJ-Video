package com.vidflix.premium.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vidflix.premium.RJFlixApp
import com.vidflix.premium.data.CatalogRepository
import com.vidflix.premium.data.model.TorrentHistoryEntity
import com.vidflix.premium.network.NetworkToolsManager
import com.vidflix.premium.network.SpeedTestResult
import com.vidflix.premium.torrent.BencodeParser
import com.vidflix.premium.ui.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolsHubScreen(
    onBack: () -> Unit,
    onOpenInBrowser: (String) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as RJFlixApp
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableIntStateOf(0) } // 0=Network, 1=Torrent, 2=RecycleBin, 3=Backup, 4=Platforms
    val tabs = listOf("Network", "Torrent", "Recycle Bin", "Backup", "Platforms")

    // Network state
    var netSnapshot by remember { mutableStateOf(NetworkToolsManager.getSnapshot(context)) }
    var speedResult by remember { mutableStateOf<SpeedTestResult?>(null) }
    var isTestingNet by remember { mutableStateOf(false) }

    // Torrent state
    val torrents by app.database.torrentHistoryDao().observeAll().collectAsState(initial = emptyList())
    var magnetInput by remember { mutableStateOf("") }
    val torrentFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                val parsed = bytes?.let { BencodeParser.parseTorrentBytes(it) }
                if (parsed != null) {
                    app.database.torrentHistoryDao().upsert(
                        TorrentHistoryEntity(
                            infoHash = parsed.infoHash,
                            name = parsed.name,
                            magnetOrPath = uri.toString(),
                            totalSize = parsed.totalSize,
                            fileCount = parsed.fileCount,
                            trackersCount = parsed.trackersCount,
                            filesSummary = parsed.filesSummary
                        )
                    )
                    Toast.makeText(context, "Parsed .torrent: ${parsed.name}", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Invalid .torrent file", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // Recycle bin
    val recycleItems by app.database.recycleBinDao().observeAll().collectAsState(initial = emptyList())

    // Backup state
    val bookmarks by app.database.browserDao().observeBookmarks().collectAsState(initial = emptyList())
    val aiSites by app.database.aiSiteDao().observeAll().collectAsState(initial = emptyList())
    var lastBackupPath by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("RJFlix Tools Hub") }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            ScrollableTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, title ->
                    Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(title) })
                }
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Network & VPN Diagnostics", style = MaterialTheme.typography.titleMedium)
                                    Text("Status: ${if (netSnapshot.isConnected) "Connected (${netSnapshot.transportType})" else "Offline"}")
                                    Text("VPN Active: ${if (netSnapshot.isVpnActive) "Yes" else "No"}")
                                    if (netSnapshot.linkSpeedMbps > 0) Text("Wi-Fi Link Speed: ${netSnapshot.linkSpeedMbps} Mbps")
                                    Text("DNS: ${netSnapshot.dnsServers.joinToString(", ").ifBlank { "System Default" }}")
                                    Text("Total Traffic (Session/Boot): RX ${netSnapshot.totalRxMb} MB • TX ${netSnapshot.totalTxMb} MB")
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            enabled = !isTestingNet,
                                            onClick = {
                                                netSnapshot = NetworkToolsManager.getSnapshot(context)
                                                isTestingNet = true
                                                scope.launch {
                                                    speedResult = NetworkToolsManager.runSpeedAndIpTest().getOrNull()
                                                    isTestingNet = false
                                                }
                                            }
                                        ) { Text(if (isTestingNet) "Testing..." else "Run Speed Test") }
                                        OutlinedButton(onClick = {
                                            runCatching { context.startActivity(Intent(Settings.ACTION_VPN_SETTINGS)) }
                                        }) { Text("VPN Settings") }
                                    }
                                    if (isTestingNet) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                    speedResult?.let { r ->
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text("Public IP: ${r.publicIp}", fontWeight = FontWeight.Bold)
                                        Text("Latency: ${r.latencyMs} ms • Download: ${"%.2f".format(r.downloadMbps)} Mbps")
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Torrent & Magnet Inspector", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Use torrents only for legal, authorized open-source distributions.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    OutlinedTextField(
                                        value = magnetInput,
                                        onValueChange = { magnetInput = it },
                                        label = { Text("Paste magnet:?xt=urn:btih:... link") },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = {
                                            val parsed = BencodeParser.parseMagnet(magnetInput.trim())
                                            if (parsed != null) {
                                                scope.launch {
                                                    app.database.torrentHistoryDao().upsert(
                                                        TorrentHistoryEntity(
                                                            infoHash = parsed.infoHash,
                                                            name = parsed.name,
                                                            magnetOrPath = magnetInput.trim(),
                                                            totalSize = parsed.totalSize,
                                                            fileCount = parsed.fileCount,
                                                            trackersCount = parsed.trackersCount,
                                                            filesSummary = parsed.filesSummary
                                                        )
                                                    )
                                                    magnetInput = ""
                                                }
                                            } else {
                                                Toast.makeText(context, "Invalid magnet link", Toast.LENGTH_SHORT).show()
                                            }
                                        }) { Text("Parse Magnet") }
                                        OutlinedButton(onClick = { torrentFileLauncher.launch(arrayOf("*/*")) }) {
                                            Text("Open .torrent")
                                        }
                                    }
                                }
                            }
                        }
                        items(torrents, key = { it.infoHash }) { t ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(t.name, fontWeight = FontWeight.Bold)
                                    Text("Hash: ${t.infoHash}", style = MaterialTheme.typography.bodySmall)
                                    Text("Files: ${t.fileCount} • Size: ${Formatters.formatBytes(t.totalSize)} • Trackers: ${t.trackersCount}", style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton(onClick = {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(t.magnetOrPath))) }
                                                .onFailure { Toast.makeText(context, "No external torrent client installed", Toast.LENGTH_SHORT).show() }
                                        }) { Text("Open in Client") }
                                        TextButton(onClick = { scope.launch { app.database.torrentHistoryDao().delete(t.infoHash) } }) {
                                            Text("Remove")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Deleted Files (${recycleItems.size})", style = MaterialTheme.typography.titleMedium)
                                TextButton(onClick = {
                                    scope.launch {
                                        recycleItems.forEach { runCatching { File(it.trashPath).delete() } }
                                        app.database.recycleBinDao().clearAll()
                                    }
                                }) { Text("Empty Bin") }
                            }
                        }
                        items(recycleItems, key = { it.id }) { item ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.fileName, fontWeight = FontWeight.Bold)
                                        Text("${Formatters.formatBytes(item.sizeBytes)} • Deleted ${Formatters.formatDate(item.deletedAt)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    TextButton(onClick = {
                                        scope.launch {
                                            val src = File(item.trashPath)
                                            val dst = File(item.originalPath)
                                            runCatching {
                                                dst.parentFile?.mkdirs()
                                                src.copyTo(dst, overwrite = true)
                                                src.delete()
                                            }
                                            app.database.recycleBinDao().deleteById(item.id)
                                            Toast.makeText(context, "Restored", Toast.LENGTH_SHORT).show()
                                        }
                                    }) { Text("Restore") }
                                    TextButton(onClick = {
                                        scope.launch {
                                            runCatching { File(item.trashPath).delete() }
                                            app.database.recycleBinDao().deleteById(item.id)
                                        }
                                    }) { Text("Delete") }
                                }
                            }
                        }
                    }
                }

                3 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Local Backup & Restore", style = MaterialTheme.typography.titleMedium)
                                    Text("Exports RJFlix bookmarks (${bookmarks.size}) and favourite AI tools (${aiSites.count { it.isFavorite }}) to JSON.")
                                    Button(onClick = {
                                        scope.launch {
                                            val backupFile = withContext(Dispatchers.IO) {
                                                val dir = File(app.downloadEngine.getDownloadDir(), "Backups").apply { mkdirs() }
                                                val out = File(dir, "rjflix_backup_${System.currentTimeMillis()}.json")
                                                val root = JSONObject().apply {
                                                    put("app", "RJFlix")
                                                    put("timestamp", System.currentTimeMillis())
                                                    put("bookmarks", JSONArray().apply {
                                                        bookmarks.forEach { b ->
                                                            put(JSONObject().put("title", b.title).put("url", b.url))
                                                        }
                                                    })
                                                    put("favoriteAiUrls", JSONArray().apply {
                                                        aiSites.filter { it.isFavorite }.forEach { put(it.url) }
                                                    })
                                                }
                                                out.writeText(root.toString(2))
                                                out.absolutePath
                                            }
                                            lastBackupPath = backupFile
                                            Toast.makeText(context, "Backup saved!", Toast.LENGTH_SHORT).show()
                                        }
                                    }) { Text("Create Local Backup") }
                                    if (lastBackupPath != null) {
                                        Text("Saved: $lastBackupPath", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }

                4 -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CatalogRepository.supportedPlatforms) { p ->
                            val launchUrl = when {
                                p.domain.contains(".") -> "https://${p.domain}"
                                else -> null
                            }
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (launchUrl != null) Modifier.clickable { onOpenInBrowser(launchUrl) }
                                        else Modifier
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${p.name} (${p.status})", fontWeight = FontWeight.Bold)
                                        Text("${p.category} • ${p.domain}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        Text(p.notes, style = MaterialTheme.typography.bodySmall)
                                    }
                                    if (launchUrl != null) {
                                        TextButton(onClick = { onOpenInBrowser(launchUrl) }) {
                                            Text("Open")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
