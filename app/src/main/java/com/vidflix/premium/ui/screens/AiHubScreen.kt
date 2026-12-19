package com.vidflix.premium.ui.screens

import android.content.Intent
import android.net.Uri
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
import com.vidflix.premium.RJFlixApp
import com.vidflix.premium.data.model.AiSiteEntity
import com.vidflix.premium.network.GitHubApiClient
import com.vidflix.premium.ui.util.Formatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiHubScreen(
    onBack: () -> Unit,
    onOpenInBrowser: (String) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as RJFlixApp
    val scope = rememberCoroutineScope()
    val sites by app.database.aiSiteDao().observeAll().collectAsState(initial = emptyList())

    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("All") }
    var onlyFavorites by remember { mutableStateOf(false) }
    var sortByName by remember { mutableStateOf(false) }
    var selectedDetail by remember { mutableStateOf<AiSiteEntity?>(null) }
    var compareFirst by remember { mutableStateOf<AiSiteEntity?>(null) }
    var compareSecond by remember { mutableStateOf<AiSiteEntity?>(null) }
    var availabilityStatus by remember { mutableStateOf<String?>(null) }

    val categories = remember(sites) {
        listOf("All") + sites.map { it.category }.distinct().sorted()
    }

    val filtered = remember(sites, query, selectedCat, onlyFavorites, sortByName) {
        sites.filter { s ->
            (!onlyFavorites || s.isFavorite) &&
                (selectedCat == "All" || s.category == selectedCat) &&
                (query.isBlank() || s.name.contains(query, true) || s.url.contains(query, true) || s.category.contains(query, true))
        }.let { list -> if (sortByName) list.sortedBy { it.name } else list }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text("AI Directory (${filtered.size})") },
                actions = {
                    IconButton(onClick = { onlyFavorites = !onlyFavorites }) {
                        Icon(
                            if (onlyFavorites) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorites",
                            tint = if (onlyFavorites) MaterialTheme.colorScheme.secondary else LocalContentColor.current
                        )
                    }
                    IconButton(onClick = { sortByName = !sortByName }) {
                        Icon(Icons.Default.SortByAlpha, contentDescription = "Sort")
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
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search 100 AI websites & models") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    FilterChip(selected = selectedCat == cat, onClick = { selectedCat = cat }, label = { Text(cat) })
                }
            }

            if (compareFirst != null && compareSecond == null) {
                AssistChip(
                    onClick = { compareFirst = null },
                    label = { Text("Comparing ${compareFirst?.name} — tap another tool to compare (tap to cancel)") }
                )
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.url }) { site ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (compareFirst != null && compareFirst?.url != site.url) {
                                    compareSecond = site
                                } else {
                                    selectedDetail = site
                                    availabilityStatus = null
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(site.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${site.category} • ${site.pricing} • ${site.provider}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                Text(site.url, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = {
                                scope.launch { app.database.aiSiteDao().update(site.copy(isFavorite = !site.isFavorite)) }
                            }) {
                                Icon(
                                    if (site.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favorite",
                                    tint = if (site.isFavorite) MaterialTheme.colorScheme.secondary else LocalContentColor.current
                                )
                            }
                            IconButton(onClick = {
                                scope.launch { app.database.aiSiteDao().update(site.copy(lastVisitedAt = System.currentTimeMillis())) }
                                onOpenInBrowser(site.url)
                            }) {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = "Open")
                            }
                        }
                    }
                }
            }
        }
    }

    selectedDetail?.let { site ->
        AlertDialog(
            onDismissRequest = { selectedDetail = null },
            title = { Text(site.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Category: ${site.category}")
                    Text("Pricing: ${site.pricing}")
                    Text("Provider: ${site.provider}")
                    Text("URL: ${site.url}")
                    if (availabilityStatus != null) {
                        Text("Status Check: $availabilityStatus", fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            availabilityStatus = "Checking..."
                            scope.launch {
                                val ok = GitHubApiClient.checkUrlReachable(site.url)
                                availabilityStatus = if (ok) "Online (Reachable)" else "Unreachable / Blocked"
                            }
                        }) { Text("Check Status") }
                        TextButton(onClick = {
                            compareFirst = site
                            selectedDetail = null
                        }) { Text("Compare") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { Formatters.copyToClipboard(context, "URL", site.url) }) { Text("Copy URL") }
                        TextButton(onClick = { Formatters.shareText(context, site.name, site.url) }) { Text("Share") }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    selectedDetail = null
                    scope.launch { app.database.aiSiteDao().update(site.copy(lastVisitedAt = System.currentTimeMillis())) }
                    onOpenInBrowser(site.url)
                }) { Text("Open in RJFlix") }
            },
            dismissButton = {
                TextButton(onClick = {
                    selectedDetail = null
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(site.url))) }
                }) { Text("Open External") }
            }
        )
    }

    if (compareFirst != null && compareSecond != null) {
        val a = compareFirst!!
        val b = compareSecond!!
        AlertDialog(
            onDismissRequest = {
                compareFirst = null
                compareSecond = null
            },
            title = { Text("AI Tool Comparison") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${a.name}  vs  ${b.name}", fontWeight = FontWeight.Bold)
                    Text("Category: ${a.category}  |  ${b.category}")
                    Text("Pricing: ${a.pricing}  |  ${b.pricing}")
                    Text("Provider: ${a.provider}  |  ${b.provider}")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    compareFirst = null
                    compareSecond = null
                }) { Text("Close") }
            }
        )
    }
}
