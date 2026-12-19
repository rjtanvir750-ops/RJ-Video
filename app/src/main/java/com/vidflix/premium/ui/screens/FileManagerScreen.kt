package com.vidflix.premium.ui.screens

import android.content.Intent
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.core.content.FileProvider
import com.vidflix.premium.RJFlixApp
import com.vidflix.premium.data.model.RecycleBinEntity
import com.vidflix.premium.ui.util.Formatters
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileManagerScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as RJFlixApp
    val scope = rememberCoroutineScope()

    val rootDir = remember { Environment.getExternalStorageDirectory() }
    var currentDir by remember { mutableStateOf(app.downloadEngine.getDownloadDir()) }
    var searchQuery by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("All") } // All, Video, Audio, Image, Docs, APK
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<File?>(null) }
    var renameText by remember { mutableStateOf("") }

    val stat = remember(refreshTrigger) {
        runCatching {
            val sf = StatFs(rootDir.absolutePath)
            sf.availableBytes to sf.totalBytes
        }.getOrDefault(0L to 0L)
    }

    val files = remember(currentDir, searchQuery, typeFilter, refreshTrigger) {
        val raw = currentDir.listFiles()?.toList() ?: emptyList()
        raw.filter { f ->
            val nameMatch = searchQuery.isBlank() || f.name.contains(searchQuery, true)
            val ext = f.extension.lowercase()
            val catMatch = when (typeFilter) {
                "Video" -> f.isDirectory || ext in listOf("mp4", "mkv", "webm", "mov", "avi")
                "Audio" -> f.isDirectory || ext in listOf("mp3", "m4a", "wav", "ogg", "flac")
                "Image" -> f.isDirectory || ext in listOf("jpg", "jpeg", "png", "webp", "gif")
                "Docs" -> f.isDirectory || ext in listOf("pdf", "txt", "doc", "docx", "json", "md")
                "APK" -> f.isDirectory || ext == "apk"
                else -> true
            }
            nameMatch && catMatch
        }.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
    }

    fun moveToRecycleBin(file: File) {
        scope.launch {
            val trashDir = File(context.filesDir, "recycle_bin").apply { mkdirs() }
            val trashFile = File(trashDir, "${System.currentTimeMillis()}_${file.name}")
            val copied = runCatching {
                file.copyTo(trashFile, overwrite = true)
                file.delete()
            }.getOrDefault(false)
            if (copied) {
                app.database.recycleBinDao().insert(
                    RecycleBinEntity(
                        originalPath = file.absolutePath,
                        trashPath = trashFile.absolutePath,
                        fileName = file.name,
                        mediaType = file.extension.ifBlank { "file" },
                        sizeBytes = trashFile.length()
                    )
                )
                refreshTrigger++
                Toast.makeText(context, "Moved to Recycle Bin", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Permission needed to delete this file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = {
                        val parent = currentDir.parentFile
                        if (parent != null && currentDir.absolutePath != rootDir.absolutePath) {
                            currentDir = parent
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text(currentDir.name.ifBlank { "Storage" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                actions = {
                    IconButton(onClick = { currentDir = rootDir }) {
                        Icon(Icons.Default.SdStorage, contentDescription = "Internal Root")
                    }
                    IconButton(onClick = { showNewFolderDialog = true }) {
                        Icon(Icons.Default.CreateNewFolder, contentDescription = "New Folder")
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
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Free: ${Formatters.formatBytes(stat.first)} / ${Formatters.formatBytes(stat.second)}", fontWeight = FontWeight.Bold)
                        Text(currentDir.absolutePath, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !Environment.isExternalStorageManager()) {
                        TextButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                            }
                        }) { Text("Grant Access") }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search files in folder") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All", "Video", "Audio", "Image", "Docs", "APK")) { f ->
                    FilterChip(selected = typeFilter == f, onClick = { typeFilter = f }, label = { Text(f) })
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(files, key = { it.absolutePath }) { f ->
                    ListItem(
                        headlineContent = { Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            Text(if (f.isDirectory) "Folder" else "${Formatters.formatBytes(f.length())} • ${Formatters.formatDate(f.lastModified())}")
                        },
                        leadingContent = {
                            Icon(if (f.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile, contentDescription = null)
                        },
                        trailingContent = {
                            if (!f.isDirectory) {
                                Row {
                                    IconButton(onClick = {
                                        renameTarget = f
                                        renameText = f.name
                                    }) { Icon(Icons.Default.Edit, contentDescription = "Rename") }
                                    IconButton(onClick = {
                                        runCatching {
                                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "*/*"
                                                putExtra(Intent.EXTRA_STREAM, uri)
                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Share File"))
                                        }
                                    }) { Icon(Icons.Default.Share, contentDescription = "Share") }
                                    IconButton(onClick = { moveToRecycleBin(f) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete")
                                    }
                                }
                            }
                        },
                        modifier = Modifier.clickable {
                            if (f.isDirectory) currentDir = f
                        }
                    )
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create Folder") },
            text = {
                OutlinedTextField(value = newFolderName, onValueChange = { newFolderName = it }, label = { Text("Folder Name") })
            },
            confirmButton = {
                Button(onClick = {
                    if (newFolderName.isNotBlank()) {
                        File(currentDir, newFolderName.trim()).mkdirs()
                        newFolderName = ""
                        showNewFolderDialog = false
                        refreshTrigger++
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename File") },
            text = {
                OutlinedTextField(value = renameText, onValueChange = { renameText = it }, label = { Text("New Name") })
            },
            confirmButton = {
                Button(onClick = {
                    if (renameText.isNotBlank()) {
                        target.renameTo(File(target.parentFile, renameText.trim()))
                        renameTarget = null
                        refreshTrigger++
                    }
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }
}
