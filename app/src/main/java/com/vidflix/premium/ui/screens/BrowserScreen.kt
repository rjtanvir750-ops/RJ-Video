package com.vidflix.premium.ui.screens

import android.annotation.SuppressLint
import android.webkit.*
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.vidflix.premium.RJFlixApp
import com.vidflix.premium.data.model.BookmarkEntity
import com.vidflix.premium.data.model.BrowserHistoryEntity
import com.vidflix.premium.data.model.MediaItem
import com.vidflix.premium.data.prefs.AppSettings
import com.vidflix.premium.ui.util.Formatters
import kotlinx.coroutines.launch

data class BrowserTab(
    val id: Long,
    var title: String = "New Tab",
    var url: String,
    var isPrivate: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    initialUrl: String?,
    appSettings: AppSettings,
    onBack: () -> Unit,
    onPlayMedia: (MediaItem) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as RJFlixApp
    val scope = rememberCoroutineScope()

    val bookmarks by app.database.browserDao().observeBookmarks().collectAsState(initial = emptyList())
    val history by app.database.browserDao().observeHistory().collectAsState(initial = emptyList())

    val startUrl = initialUrl?.takeIf { it.isNotBlank() } ?: appSettings.homepageUrl
    var tabs by remember { mutableStateOf(listOf(BrowserTab(1L, "RJFlix Browser", startUrl))) }
    var activeTabId by remember { mutableLongStateOf(1L) }
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    var addressInput by remember(activeTab.id, activeTab.url) { mutableStateOf(activeTab.url) }
    var pageProgress by remember { mutableIntStateOf(0) }
    var desktopMode by remember { mutableStateOf(false) }
    var textZoom by remember { mutableIntStateOf(100) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val detectedMedia = remember { mutableStateListOf<String>() }
    var showMediaSheet by remember { mutableStateOf(false) }
    var showTabsDialog by remember { mutableStateOf(false) }
    var showBookmarksSheet by remember { mutableStateOf(false) }

    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank() && initialUrl != activeTab.url) {
            addressInput = initialUrl
            webViewRef?.loadUrl(initialUrl)
        }
    }

    fun navigateTo(raw: String) {
        val trimmed = raw.trim()
        val finalUrl = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${android.net.Uri.encode(trimmed)}"
        }
        addressInput = finalUrl
        webViewRef?.loadUrl(finalUrl)
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    title = {
                        OutlinedTextField(
                            value = addressInput,
                            onValueChange = { addressInput = it },
                            singleLine = true,
                            placeholder = { Text("Search or enter URL") },
                            modifier = Modifier.fillMaxWidth(),
                            trailingIcon = {
                                IconButton(onClick = { navigateTo(addressInput) }) {
                                    Icon(Icons.Default.Search, contentDescription = "Go")
                                }
                            }
                        )
                    },
                    actions = {
                        IconButton(onClick = { showTabsDialog = true }) {
                            BadgeBoxCount(tabs.size)
                        }
                        IconButton(onClick = { showMediaSheet = true }) {
                            Icon(
                                Icons.Default.DownloadForOffline,
                                contentDescription = "Detected Media",
                                tint = if (detectedMedia.isNotEmpty()) MaterialTheme.colorScheme.primary else LocalContentColor.current
                            )
                        }
                    }
                )
                if (pageProgress in 1..99) {
                    LinearProgressIndicator(progress = { pageProgress / 100f }, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        bottomBar = {
            BottomAppBar {
                IconButton(onClick = { if (webViewRef?.canGoBack() == true) webViewRef?.goBack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Page Back")
                }
                IconButton(onClick = { if (webViewRef?.canGoForward() == true) webViewRef?.goForward() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Page Forward")
                }
                IconButton(onClick = { webViewRef?.reload() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                }
                IconButton(onClick = {
                    scope.launch {
                        app.database.browserDao().addBookmark(
                            BookmarkEntity(title = activeTab.title, url = activeTab.url)
                        )
                        Toast.makeText(context, "Bookmarked", Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Icon(Icons.Default.BookmarkAdd, contentDescription = "Bookmark")
                }
                IconButton(onClick = { showBookmarksSheet = true }) {
                    Icon(Icons.Default.Bookmarks, contentDescription = "Bookmarks & History")
                }
                IconButton(onClick = {
                    desktopMode = !desktopMode
                    webViewRef?.settings?.userAgentString = if (desktopMode) {
                        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36"
                    } else null
                    webViewRef?.reload()
                }) {
                    Icon(
                        Icons.Default.DesktopWindows,
                        contentDescription = "Desktop Mode",
                        tint = if (desktopMode) MaterialTheme.colorScheme.primary else LocalContentColor.current
                    )
                }
                IconButton(onClick = { Formatters.shareText(context, activeTab.title, activeTab.url) }) {
                    Icon(Icons.Default.Share, contentDescription = "Share")
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.builtInZoomControls = true
                        settings.displayZoomControls = false
                        settings.textZoom = textZoom

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                pageProgress = newProgress
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                if (!title.isNullOrBlank()) {
                                    tabs = tabs.map { if (it.id == activeTabId) it.copy(title = title) else it }
                                }
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) {
                                    addressInput = url
                                    tabs = tabs.map { if (it.id == activeTabId) it.copy(url = url) else it }
                                    if (!activeTab.isPrivate) {
                                        scope.launch {
                                            app.database.browserDao().addHistory(
                                                BrowserHistoryEntity(title = view?.title ?: url, url = url)
                                            )
                                        }
                                    }
                                    // Scan DOM for direct video/audio links
                                    view?.evaluateJavascript(
                                        "(function(){var urls=[];document.querySelectorAll('video,audio,source,a[href]').forEach(function(e){var u=e.src||e.href;if(u&&/\\.(mp4|webm|mp3|m4a|m3u8)(\\?|$)/i.test(u))urls.push(u);});return JSON.stringify(urls.slice(0,20));})()"
                                    ) { raw ->
                                        runCatching {
                                            val clean = raw?.trim('"')?.replace("\\\"", "\"") ?: return@runCatching
                                            val arr = org.json.JSONArray(clean)
                                            for (i in 0 until arr.length()) {
                                                val u = arr.getString(i)
                                                if (!detectedMedia.contains(u)) detectedMedia.add(0, u)
                                            }
                                        }
                                    }
                                }
                            }

                            override fun onLoadResource(view: WebView?, url: String?) {
                                if (url != null && Regex(".*\\.(mp4|webm|mp3|m4a|m3u8|mpd)(\\?.*)?$", RegexOption.IGNORE_CASE).matches(url)) {
                                    if (!detectedMedia.contains(url)) detectedMedia.add(0, url)
                                }
                            }
                        }

                        setDownloadListener { url, _, contentDisposition, mimeType, _ ->
                            val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                            app.downloadEngine.enqueue(url, fileName, mimeType ?: "application/octet-stream")
                            Toast.makeText(ctx, "Queued download: $fileName", Toast.LENGTH_SHORT).show()
                        }

                        loadUrl(activeTab.url)
                        webViewRef = this
                    }
                },
                update = { wv ->
                    wv.settings.textZoom = textZoom
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    if (showMediaSheet) {
        AlertDialog(
            onDismissRequest = { showMediaSheet = false },
            title = { Text("Detected Media (${detectedMedia.size})") },
            text = {
                if (detectedMedia.isEmpty()) {
                    Text("No direct video/audio streams detected on this page yet. Play a video on the page to sniff its stream URL.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(detectedMedia) { url ->
                            ListItem(
                                headlineContent = { Text(url.substringAfterLast("/").substringBefore("?"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                supportingContent = { Text(url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                trailingContent = {
                                    Row {
                                        IconButton(onClick = {
                                            showMediaSheet = false
                                            onPlayMedia(
                                                MediaItem(
                                                    id = url, title = "Detected Stream", creator = "Browser",
                                                    category = "Stream", duration = "Auto", quality = "HD",
                                                    thumbnailUrl = "", streamUrl = url, description = url
                                                )
                                            )
                                        }) { Icon(Icons.Default.PlayArrow, contentDescription = "Play") }
                                        IconButton(onClick = {
                                            app.downloadEngine.enqueue(url)
                                            Toast.makeText(context, "Download started", Toast.LENGTH_SHORT).show()
                                        }) { Icon(Icons.Default.Download, contentDescription = "Download") }
                                    }
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMediaSheet = false }) { Text("Close") }
            }
        )
    }

    if (showTabsDialog) {
        AlertDialog(
            onDismissRequest = { showTabsDialog = false },
            title = { Text("Browser Tabs (${tabs.size})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val newId = System.currentTimeMillis()
                            tabs = tabs + BrowserTab(newId, "New Tab", appSettings.homepageUrl, false)
                            activeTabId = newId
                            webViewRef?.loadUrl(appSettings.homepageUrl)
                            showTabsDialog = false
                        }) { Text("+ Tab") }
                        OutlinedButton(onClick = {
                            val newId = System.currentTimeMillis()
                            tabs = tabs + BrowserTab(newId, "Private Tab", appSettings.homepageUrl, true)
                            activeTabId = newId
                            webViewRef?.loadUrl(appSettings.homepageUrl)
                            showTabsDialog = false
                        }) { Text("+ Private") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Zoom: $textZoom%")
                        Slider(
                            value = textZoom.toFloat(),
                            onValueChange = { textZoom = it.toInt() },
                            valueRange = 75f..150f,
                            modifier = Modifier.weight(1f).padding(start = 8.dp)
                        )
                    }
                    tabs.forEach { t ->
                        ListItem(
                            headlineContent = { Text((if (t.isPrivate) "[Private] " else "") + t.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(t.url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            trailingContent = {
                                if (tabs.size > 1) {
                                    IconButton(onClick = {
                                        tabs = tabs.filterNot { it.id == t.id }
                                        if (activeTabId == t.id) {
                                            activeTabId = tabs.first().id
                                            webViewRef?.loadUrl(tabs.first().url)
                                        }
                                    }) { Icon(Icons.Default.Close, contentDescription = "Close Tab") }
                                }
                            },
                            modifier = Modifier.clickable {
                                activeTabId = t.id
                                webViewRef?.loadUrl(t.url)
                                showTabsDialog = false
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTabsDialog = false }) { Text("Done") } }
        )
    }

    if (showBookmarksSheet) {
        AlertDialog(
            onDismissRequest = { showBookmarksSheet = false },
            title = { Text("Bookmarks & History") },
            text = {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    item { Text("Bookmarks (${bookmarks.size})", fontWeight = FontWeight.Bold) }
                    items(bookmarks) { bm ->
                        ListItem(
                            headlineContent = { Text(bm.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(bm.url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            trailingContent = {
                                IconButton(onClick = { scope.launch { app.database.browserDao().deleteBookmark(bm.id) } }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete")
                                }
                            },
                            modifier = Modifier.clickable {
                                navigateTo(bm.url)
                                showBookmarksSheet = false
                            }
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("History (${history.size})", fontWeight = FontWeight.Bold)
                            TextButton(onClick = { scope.launch { app.database.browserDao().clearHistory() } }) { Text("Clear") }
                        }
                    }
                    items(history.take(20)) { h ->
                        ListItem(
                            headlineContent = { Text(h.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = { Text(h.url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            modifier = Modifier.clickable {
                                navigateTo(h.url)
                                showBookmarksSheet = false
                            }
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showBookmarksSheet = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun BadgeBoxCount(count: Int) {
    BadgedBox(badge = { Badge { Text("$count") } }) {
        Icon(Icons.Default.Tab, contentDescription = "Tabs")
    }
}
