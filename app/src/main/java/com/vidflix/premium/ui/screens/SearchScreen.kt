package com.vidflix.premium.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.unit.dp
import com.vidflix.premium.RJFlixApp
import com.vidflix.premium.data.CatalogRepository
import com.vidflix.premium.data.model.MediaItem
import com.vidflix.premium.data.model.SearchHistoryEntity
import com.vidflix.premium.ui.util.Formatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onPlayMedia: (MediaItem) -> Unit,
    onOpenUrlInBrowser: (String) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as RJFlixApp
    val scope = rememberCoroutineScope()

    val aiSites by app.database.aiSiteDao().observeAll().collectAsState(initial = emptyList())
    val ghRepos by app.database.githubRepoDao().observeAll().collectAsState(initial = emptyList())
    val history by app.database.searchHistoryDao().observeAll().collectAsState(initial = emptyList())

    var query by remember { mutableStateOf("") }
    var scopeFilter by remember { mutableStateOf("All") } // All, Videos, AI Tools, GitHub
    var sortBy by remember { mutableStateOf("Relevant") } // Relevant, Name, Stars

    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val spoken = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                query = spoken
                scope.launch { app.database.searchHistoryDao().upsert(SearchHistoryEntity(spoken)) }
            }
        }
    }

    val videoMatches = remember(query, scopeFilter) {
        if (query.isBlank() || (scopeFilter != "All" && scopeFilter != "Videos")) emptyList()
        else CatalogRepository.mediaFeed.filter {
            it.title.contains(query, true) || it.category.contains(query, true) || it.creator.contains(query, true)
        }
    }

    val aiMatches = remember(query, scopeFilter, aiSites, sortBy) {
        if (query.isBlank() || (scopeFilter != "All" && scopeFilter != "AI Tools")) emptyList()
        else aiSites.filter {
            it.name.contains(query, true) || it.category.contains(query, true) || it.url.contains(query, true)
        }.let { if (sortBy == "Name") it.sortedBy { s -> s.name } else it }
    }

    val ghMatches = remember(query, scopeFilter, ghRepos, sortBy) {
        if (query.isBlank() || (scopeFilter != "All" && scopeFilter != "GitHub")) emptyList()
        else ghRepos.filter {
            it.name.contains(query, true) || it.description.contains(query, true) || it.fullName.contains(query, true)
        }.let {
            when (sortBy) {
                "Stars" -> it.sortedByDescending { r -> r.stars }
                "Name" -> it.sortedBy { r -> r.name }
                else -> it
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
                title = {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search videos, AI, GitHub, or paste URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        trailingIcon = {
                            Row {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear")
                                    }
                                }
                                IconButton(onClick = {
                                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    }
                                    runCatching { voiceLauncher.launch(intent) }
                                }) {
                                    Icon(Icons.Default.Mic, contentDescription = "Voice Search")
                                }
                            }
                        }
                    )
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("All", "Videos", "AI Tools", "GitHub")) { f ->
                        FilterChip(selected = scopeFilter == f, onClick = { scopeFilter = f }, label = { Text(f) })
                    }
                    items(listOf("Relevant", "Name", "Stars")) { s ->
                        AssistChip(
                            onClick = { sortBy = s },
                            label = { Text("Sort: $s") },
                            leadingIcon = if (sortBy == s) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null
                        )
                    }
                }
            }

            if (query.startsWith("http://") || query.startsWith("https://")) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("Direct URL Detected", fontWeight = FontWeight.Bold)
                            Text(query, style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    scope.launch { app.database.searchHistoryDao().upsert(SearchHistoryEntity(query)) }
                                    onPlayMedia(
                                        MediaItem(
                                            id = query, title = "Stream URL", creator = "Direct",
                                            category = "Stream", duration = "Live", quality = "Auto",
                                            thumbnailUrl = "", streamUrl = query, description = query
                                        )
                                    )
                                }) { Text("Play Stream") }
                                OutlinedButton(onClick = { onOpenUrlInBrowser(query) }) { Text("Open Browser") }
                                OutlinedButton(onClick = { app.downloadEngine.enqueue(query) }) { Text("Download") }
                            }
                        }
                    }
                }
            }

            if (query.isBlank() && history.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Recent Searches", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { scope.launch { app.database.searchHistoryDao().clearAll() } }) {
                            Text("Clear All")
                        }
                    }
                }
                items(history) { item ->
                    ListItem(
                        headlineContent = { Text(item.query) },
                        leadingContent = { Icon(Icons.Default.History, contentDescription = null) },
                        trailingContent = {
                            IconButton(onClick = { scope.launch { app.database.searchHistoryDao().delete(item.query) } }) {
                                Icon(Icons.Default.Close, contentDescription = "Remove")
                            }
                        },
                        modifier = Modifier.clickable { query = item.query }
                    )
                }
            }

            if (videoMatches.isNotEmpty()) {
                item { Text("Videos (${videoMatches.size})", style = MaterialTheme.typography.titleMedium) }
                items(videoMatches) { media ->
                    ListItem(
                        headlineContent = { Text(media.title) },
                        supportingContent = { Text("${media.creator} • ${media.quality} • ${media.duration}") },
                        leadingContent = { Icon(Icons.Default.PlayCircle, contentDescription = null) },
                        trailingContent = {
                            IconButton(onClick = { app.downloadEngine.enqueue(media.streamUrl, "${media.title}.mp4") }) {
                                Icon(Icons.Default.Download, contentDescription = "Download")
                            }
                        },
                        modifier = Modifier.clickable {
                            scope.launch { app.database.searchHistoryDao().upsert(SearchHistoryEntity(query)) }
                            onPlayMedia(media)
                        }
                    )
                }
            }

            if (aiMatches.isNotEmpty()) {
                item { Text("AI Websites (${aiMatches.size})", style = MaterialTheme.typography.titleMedium) }
                items(aiMatches) { site ->
                    ListItem(
                        headlineContent = { Text(site.name) },
                        supportingContent = { Text("${site.category} • ${site.url}") },
                        leadingContent = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                        trailingContent = {
                            IconButton(onClick = { Formatters.shareText(context, site.name, site.url) }) {
                                Icon(Icons.Default.Share, contentDescription = "Share")
                            }
                        },
                        modifier = Modifier.clickable {
                            scope.launch { app.database.searchHistoryDao().upsert(SearchHistoryEntity(query)) }
                            onOpenUrlInBrowser(site.url)
                        }
                    )
                }
            }

            if (ghMatches.isNotEmpty()) {
                item { Text("GitHub AI Repos (${ghMatches.size})", style = MaterialTheme.typography.titleMedium) }
                items(ghMatches) { repo ->
                    ListItem(
                        headlineContent = { Text(repo.name) },
                        supportingContent = { Text("★ ${repo.stars} • ${repo.description}") },
                        leadingContent = { Icon(Icons.Default.Code, contentDescription = null) },
                        modifier = Modifier.clickable {
                            scope.launch { app.database.searchHistoryDao().upsert(SearchHistoryEntity(query)) }
                            onOpenUrlInBrowser(repo.url)
                        }
                    )
                }
            }
        }
    }
}
