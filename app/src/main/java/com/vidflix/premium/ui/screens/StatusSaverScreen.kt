package com.vidflix.premium.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import coil.compose.AsyncImage
import com.vidflix.premium.RJFlixApp
import com.vidflix.premium.ui.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class StatusItem(
    val name: String,
    val uri: Uri,
    val isVideo: Boolean,
    val sizeBytes: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusSaverScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as RJFlixApp
    val scope = rememberCoroutineScope()

    val savedDir = remember { File(app.downloadEngine.getDownloadDir(), "SavedStatuses").apply { mkdirs() } }
    var statusItems by remember { mutableStateOf<List<StatusItem>>(emptyList()) }
    var savedFiles by remember { mutableStateOf<List<File>>(savedDir.listFiles()?.toList() ?: emptyList()) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Detected, 1 = Saved

    // Try scanning legacy WhatsApp status paths automatically
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val candidates = listOf(
                File(Environment.getExternalStorageDirectory(), "WhatsApp/Media/.Statuses"),
                File(Environment.getExternalStorageDirectory(), "Android/media/com.whatsapp/WhatsApp/Media/.Statuses")
            )
            val found = mutableListOf<StatusItem>()
            candidates.forEach { dir ->
                dir.listFiles()?.forEach { f ->
                    val ext = f.extension.lowercase()
                    if (ext in listOf("jpg", "jpeg", "png", "mp4")) {
                        found.add(StatusItem(f.name, Uri.fromFile(f), ext == "mp4", f.length()))
                    }
                }
            }
            statusItems = found
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            scope.launch(Dispatchers.IO) {
                val doc = DocumentFile.fromTreeUri(context, treeUri)
                val list = doc?.listFiles()?.mapNotNull { df ->
                    val name = df.name ?: return@mapNotNull null
                    val ext = name.substringAfterLast('.', "").lowercase()
                    if (ext !in listOf("jpg", "jpeg", "png", "webp", "mp4")) return@mapNotNull null
                    StatusItem(name, df.uri, ext == "mp4", df.length())
                } ?: emptyList()
                withContext(Dispatchers.Main) {
                    statusItems = list
                    Toast.makeText(context, "Found ${list.size} statuses", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("Status Saver & Collection") },
                actions = {
                    TextButton(onClick = { folderPicker.launch(null) }) {
                        Text("Pick Folder")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Detected (${statusItems.size})") })
                Tab(selected = selectedTab == 1, onClick = {
                    selectedTab = 1
                    savedFiles = savedDir.listFiles()?.toList() ?: emptyList()
                }, text = { Text("Saved (${savedFiles.size})") })
            }

            if (selectedTab == 0) {
                if (statusItems.isEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No status folder detected automatically.", fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text("On Android 11+, tap 'Select Status Folder' and choose Android/media/com.whatsapp/WhatsApp/Media/.Statuses")
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = { folderPicker.launch(null) }) { Text("Select Status Folder") }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(statusItems, key = { it.uri.toString() }) { item ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    AsyncImage(
                                        model = item.uri,
                                        contentDescription = item.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                                        Text("${if (item.isVideo) "Video" else "Image"} • ${Formatters.formatBytes(item.sizeBytes)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    IconButton(onClick = {
                                        scope.launch(Dispatchers.IO) {
                                            val outFile = File(savedDir, item.name)
                                            context.contentResolver.openInputStream(item.uri)?.use { input ->
                                                outFile.outputStream().use { out -> input.copyTo(out) }
                                            }
                                            withContext(Dispatchers.Main) {
                                                savedFiles = savedDir.listFiles()?.toList() ?: emptyList()
                                                Toast.makeText(context, "Saved to RJFlix Collection", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }) {
                                        Icon(Icons.Default.Download, contentDescription = "Save")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(savedFiles, key = { it.absolutePath }) { f ->
                        ListItem(
                            headlineContent = { Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(Formatters.formatBytes(f.length())) },
                            leadingContent = { Icon(Icons.Default.PermMedia, contentDescription = null) },
                            trailingContent = {
                                IconButton(onClick = {
                                    f.delete()
                                    savedFiles = savedDir.listFiles()?.toList() ?: emptyList()
                                }) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
                            }
                        )
                    }
                }
            }
        }
    }
}
