package com.vidflix.premium.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.vidflix.premium.R
import com.vidflix.premium.RJFlixApp
import com.vidflix.premium.data.CatalogRepository
import com.vidflix.premium.data.model.MediaItem
import com.vidflix.premium.data.prefs.AppSettings
import com.vidflix.premium.ui.NavRoutes
import com.vidflix.premium.ui.util.Formatters
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    settings: AppSettings,
    onPlayMedia: (MediaItem) -> Unit,
    onOpenUrlInBrowser: (String) -> Unit,
    onNavigate: (String) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as RJFlixApp
    val scope = rememberCoroutineScope()
    val history by app.database.playbackHistoryDao().observeRecent().collectAsState(initial = emptyList())
    val aiSites by app.database.aiSiteDao().observeAll().collectAsState(initial = emptyList())
    val ghRepos by app.database.githubRepoDao().observeAll().collectAsState(initial = emptyList())

    var selectedCategory by remember { mutableStateOf("All") }
    var visibleCount by remember { mutableIntStateOf(6) }
    var showCustomizeDialog by remember { mutableStateOf(false) }

    val filteredFeed = remember(selectedCategory, visibleCount) {
        val base = if (selectedCategory == "All") CatalogRepository.mediaFeed
        else CatalogRepository.mediaFeed.filter {
            it.category.equals(selectedCategory, ignoreCase = true) ||
                it.quality.equals(selectedCategory, ignoreCase = true)
        }
        base.take(visibleCount)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.rjflix_logo),
                            contentDescription = "RJFlix",
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("RJFlix", fontWeight = FontWeight.ExtraBold)
                    }
                },
                actions = {
                    IconButton(onClick = { onNavigate(NavRoutes.SEARCH) }) {
                        Icon(Icons.Default.Search, contentDescription = "Search")
                    }
                    IconButton(onClick = { showCustomizeDialog = true }) {
                        Icon(Icons.Default.Tune, contentDescription = "Customize Feed")
                    }
                    IconButton(onClick = { onNavigate(NavRoutes.SETTINGS) }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Banner
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF4C1D95), Color(0xFF9D174D))
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column {
                            Text(
                                text = "Explore More, Do More!",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${aiSites.size} Free AI Tools • ${ghRepos.size} GitHub AI Repos • 4K Player & Studio",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFF3E8FF)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { onNavigate(NavRoutes.AI_HUB) },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFACC15), contentColor = Color.Black)
                                ) {
                                    Text("AI Hub", fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(
                                    onClick = { onNavigate(NavRoutes.GITHUB_HUB) },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                                ) {
                                    Text("GitHub AI")
                                }
                            }
                        }
                    }
                }
            }

            // Quick Access Modules Grid (No fake buttons — every tile opens a real working module)
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    Text("Quick Access", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    val quickItems = listOf(
                        Triple("Browser", Icons.Default.Language, NavRoutes.BROWSER),
                        Triple("Downloads", Icons.Default.Download, NavRoutes.DOWNLOADS),
                        Triple("Studio", Icons.Default.MovieEdit, NavRoutes.MEDIA_STUDIO),
                        Triple("OCR / Trans", Icons.Default.Translate, NavRoutes.TRANSLATE_OCR),
                        Triple("Files", Icons.Default.Folder, NavRoutes.FILE_MANAGER),
                        Triple("Vault", Icons.Default.Lock, NavRoutes.VAULT),
                        Triple("Tools & Net", Icons.Default.Speed, NavRoutes.TOOLS_HUB),
                        Triple("GitHub AI", Icons.Default.Code, NavRoutes.GITHUB_HUB)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(quickItems) { (label, icon, route) ->
                            QuickTile(label = label, icon = icon) { onNavigate(route) }
                        }
                    }
                }
            }

            // Continue Watching
            if (history.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text("Continue Watching", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(history.take(10)) { item ->
                                Card(
                                    modifier = Modifier
                                        .width(200.dp)
                                        .clickable {
                                            onPlayMedia(
                                                MediaItem(
                                                    id = item.url,
                                                    title = item.title,
                                                    creator = "Resume",
                                                    category = "Recent",
                                                    duration = Formatters.formatDuration(item.durationMs),
                                                    quality = "HD",
                                                    thumbnailUrl = item.thumbnailUrl,
                                                    streamUrl = item.url,
                                                    description = "Resuming from ${Formatters.formatDuration(item.positionMs)}"
                                                )
                                            )
                                        }
                                ) {
                                    Column {
                                        AsyncImage(
                                            model = item.thumbnailUrl,
                                            contentDescription = item.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(105.dp)
                                        )
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                                            Text("At ${Formatters.formatDuration(item.positionMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Category Shortcuts
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(CatalogRepository.categories) { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                visibleCount = 6
                            },
                            label = { Text(cat) }
                        )
                    }
                }
            }

            // Trending / For You Video Cards (Thumbnail-focused)
            if (settings.showTrendingSection) {
                items(filteredFeed, key = { it.id }) { media ->
                    MediaThumbnailCard(
                        item = media,
                        onPlay = { onPlayMedia(media) },
                        onDownload = { app.downloadEngine.enqueue(media.streamUrl, "${media.title}.mp4") },
                        onShare = { Formatters.shareText(context, media.title, "${media.title}\n${media.streamUrl}") }
                    )
                }

                if (visibleCount < CatalogRepository.mediaFeed.size && selectedCategory == "All") {
                    item {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            OutlinedButton(onClick = { visibleCount += 6 }) {
                                Text("Load More Videos")
                            }
                        }
                    }
                }
            }

            // AI Quick Preview Strip
            if (settings.showAiSection && aiSites.isNotEmpty()) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Popular AI Tools", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { onNavigate(NavRoutes.AI_HUB) }) {
                                Text("See All (${aiSites.size})")
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(aiSites.take(10)) { site ->
                                Card(
                                    modifier = Modifier
                                        .width(160.dp)
                                        .clickable { onOpenUrlInBrowser(site.url) }
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(site.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(site.category, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomizeDialog) {
        AlertDialog(
            onDismissRequest = { showCustomizeDialog = false },
            title = { Text("Customize Home Feed") },
            text = {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Trending & Video Feed")
                        Switch(
                            checked = settings.showTrendingSection,
                            onCheckedChange = { scope.launch { app.settingsStore.setHomeSection("trending", it) } }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("AI Tools Strip")
                        Switch(
                            checked = settings.showAiSection,
                            onCheckedChange = { scope.launch { app.settingsStore.setHomeSection("ai", it) } }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCustomizeDialog = false }) { Text("Done") }
            }
        )
    }
}

@Composable
private fun QuickTile(label: String, icon: ImageVector, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .width(88.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(6.dp))
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun MediaThumbnailCard(
    item: MediaItem,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable(onClick = onPlay),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth().height(195.dp)) {
                AsyncImage(
                    model = item.thumbnailUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    color = Color.Black.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "${item.quality} • ${item.duration}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        "${item.creator} • ${item.category} • ${item.viewCount} views",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDownload) {
                    Icon(Icons.Default.Download, contentDescription = "Download")
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Default.Share, contentDescription = "Share")
                }
            }
        }
    }
}
