package com.vidflix.premium.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vidflix.premium.RJFlixApp
import com.vidflix.premium.data.model.GitHubRepoEntity
import com.vidflix.premium.network.GitHubApiClient
import com.vidflix.premium.network.GitHubFileEntry
import com.vidflix.premium.network.GitHubRepoDetail
import com.vidflix.premium.ui.util.Formatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitHubHubScreen(
    onBack: () -> Unit,
    onOpenInBrowser: (String) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as RJFlixApp
    val scope = rememberCoroutineScope()
    val repos by app.database.githubRepoDao().observeAll().collectAsState(initial = emptyList())

    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf("All") }
    var minStars by remember { mutableIntStateOf(0) }
    var onlyFavorites by remember { mutableStateOf(false) }

    var activeRepo by remember { mutableStateOf<GitHubRepoEntity?>(null) }
    var repoDetail by remember { mutableStateOf<GitHubRepoDetail?>(null) }
    var readmeText by remember { mutableStateOf<String?>(null) }
    var fileTree by remember { mutableStateOf<List<GitHubFileEntry>>(emptyList()) }
    var codePreview by remember { mutableStateOf<Pair<String, String>?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    val categories = remember(repos) { listOf("All") + repos.map { it.category }.distinct().sorted() }
    val filtered = remember(repos, query, selectedCat, minStars, onlyFavorites) {
        repos.filter { r ->
            (!onlyFavorites || r.isFavorite) &&
                r.stars >= minStars &&
                (selectedCat == "All" || r.category == selectedCat) &&
                (query.isBlank() || r.name.contains(query, true) || r.description.contains(query, true) || r.fullName.contains(query, true))
        }
    }

    fun openRepoInspector(repo: GitHubRepoEntity) {
        activeRepo = repo
        repoDetail = null
        readmeText = null
        fileTree = emptyList()
        codePreview = null
        isLoading = true
        scope.launch {
            app.database.githubRepoDao().update(repo.copy(lastVisitedAt = System.currentTimeMillis()))
            repoDetail = GitHubApiClient.fetchRepoDetail(repo.fullName).getOrNull()
            fileTree = GitHubApiClient.fetchContents(repo.fullName).getOrDefault(emptyList())
            isLoading = false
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
                title = { Text("GitHub AI (${filtered.size})") },
                actions = {
                    IconButton(onClick = { onlyFavorites = !onlyFavorites }) {
                        Icon(
                            if (onlyFavorites) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "Favorites"
                        )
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
                label = { Text("Search 100 GitHub AI repositories") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(categories) { cat ->
                    FilterChip(selected = selectedCat == cat, onClick = { selectedCat = cat }, label = { Text(cat) })
                }
                items(listOf(0 to "Any ★", 10_000 to "10k+ ★", 50_000 to "50k+ ★")) { (stars, label) ->
                    FilterChip(selected = minStars == stars, onClick = { minStars = stars }, label = { Text(label) })
                }
            }

            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { it.fullName }) { repo ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openRepoInspector(repo) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(repo.fullName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("★ ${repo.stars} • ${repo.category}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                Text(repo.description, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = {
                                scope.launch { app.database.githubRepoDao().update(repo.copy(isFavorite = !repo.isFavorite)) }
                            }) {
                                Icon(
                                    if (repo.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                    contentDescription = "Favorite"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    activeRepo?.let { repo ->
        AlertDialog(
            onDismissRequest = { activeRepo = null },
            title = { Text(repo.fullName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isLoading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    repoDetail?.let { d ->
                        Text("★ ${d.stars}  |  Forks: ${d.forks}  |  Issues: ${d.openIssues}")
                        Text("Lang: ${d.language}  |  License: ${d.license}  |  Release: ${d.latestRelease}")
                        Text("Updated: ${d.updatedAt}")
                    } ?: Text(repo.description)

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = {
                            scope.launch {
                                readmeText = GitHubApiClient.fetchReadme(repo.fullName).getOrElse { "README unavailable" }
                            }
                        }) { Text("README") }
                        OutlinedButton(onClick = {
                            val zipUrl = repoDetail?.zipUrl ?: "https://github.com/${repo.fullName}/archive/refs/heads/main.zip"
                            app.downloadEngine.enqueue(zipUrl, "${repo.name}.zip", "application/zip")
                            Toast.makeText(context, "Downloading ZIP", Toast.LENGTH_SHORT).show()
                        }) { Text("ZIP") }
                        OutlinedButton(onClick = { Formatters.shareText(context, repo.fullName, repo.url) }) { Text("Share") }
                    }

                    if (readmeText != null) {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Text(
                                readmeText!!.take(2500),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }

                    if (codePreview != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(codePreview!!.first, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { Formatters.copyToClipboard(context, "Code", codePreview!!.second) }) {
                                Text("Copy Code")
                            }
                        }
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                            Text(
                                codePreview!!.second.take(3000),
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }

                    if (fileTree.isNotEmpty()) {
                        Text("Repository Files", fontWeight = FontWeight.Bold)
                        fileTree.take(25).forEach { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        scope.launch {
                                            if (entry.type == "dir") {
                                                fileTree = GitHubApiClient.fetchContents(repo.fullName, entry.path).getOrDefault(emptyList())
                                            } else if (entry.downloadUrl != null) {
                                                val txt = GitHubApiClient.fetchRawText(entry.downloadUrl).getOrElse { "Unable to load file" }
                                                codePreview = entry.name to txt
                                            }
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    if (entry.type == "dir") Icons.Default.Folder else Icons.Default.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(entry.name, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    activeRepo = null
                    onOpenInBrowser(repo.url)
                }) { Text("Open Browser") }
            },
            dismissButton = {
                TextButton(onClick = {
                    activeRepo = null
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repo.url))) }
                }) { Text("GitHub App") }
            }
        )
    }
}
