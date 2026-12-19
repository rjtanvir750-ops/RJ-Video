package com.vidflix.premium

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.vidflix.premium.data.CatalogRepository
import com.vidflix.premium.data.model.MediaItem
import com.vidflix.premium.data.prefs.AppSettings
import com.vidflix.premium.ui.NavRoutes
import com.vidflix.premium.ui.screens.*
import com.vidflix.premium.ui.theme.RJFlixTheme
import com.vidflix.premium.ui.util.getStrings

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as RJFlixApp
        val sharedText = extractIncomingLink(intent)

        setContent {
            val settings by app.settingsStore.settings.collectAsState(initial = AppSettings())
            RJFlixTheme(settings = settings) {
                val navController = rememberNavController()
                var currentMedia by remember { mutableStateOf(CatalogRepository.mediaFeed.first()) }
                var browserUrl by remember { mutableStateOf<String?>(sharedText) }

                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route

                val showBottomBar = currentRoute in setOf(
                    NavRoutes.HOME,
                    NavRoutes.BROWSER,
                    NavRoutes.AI_HUB,
                    NavRoutes.DOWNLOADS,
                    NavRoutes.TOOLS_HUB
                )

                Scaffold(
                    bottomBar = {
                        if (showBottomBar) {
                            val strings = getStrings(settings.language)
                            NavigationBar {
                                val navItems = listOf(
                                    Triple(NavRoutes.HOME, strings.home, Icons.Default.Home),
                                    Triple(NavRoutes.BROWSER, strings.browser, Icons.Default.Language),
                                    Triple(NavRoutes.AI_HUB, strings.aiHub, Icons.Default.AutoAwesome),
                                    Triple(NavRoutes.DOWNLOADS, strings.downloads, Icons.Default.Download),
                                    Triple(NavRoutes.TOOLS_HUB, strings.tools, Icons.Default.Build)
                                )
                                navItems.forEach { (route, label, icon) ->
                                    NavigationBarItem(
                                        selected = currentRoute == route,
                                        onClick = {
                                            navController.navigate(route) {
                                                popUpTo(NavRoutes.HOME) { saveState = true }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = { Icon(icon, contentDescription = label) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = NavRoutes.SPLASH,
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable(NavRoutes.SPLASH) {
                            SplashScreen(
                                onFinished = {
                                    val target = if (!sharedText.isNullOrBlank()) NavRoutes.BROWSER else NavRoutes.HOME
                                    navController.navigate(target) {
                                        popUpTo(NavRoutes.SPLASH) { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable(NavRoutes.HOME) {
                            HomeScreen(
                                settings = settings,
                                onPlayMedia = { media ->
                                    currentMedia = media
                                    navController.navigate(NavRoutes.PLAYER)
                                },
                                onOpenUrlInBrowser = { url ->
                                    browserUrl = url
                                    navController.navigate(NavRoutes.BROWSER)
                                },
                                onNavigate = { route -> navController.navigate(route) }
                            )
                        }
                        composable(NavRoutes.SEARCH) {
                            SearchScreen(
                                onBack = { navController.popBackStack() },
                                onPlayMedia = { media ->
                                    currentMedia = media
                                    navController.navigate(NavRoutes.PLAYER)
                                },
                                onOpenUrlInBrowser = { url ->
                                    browserUrl = url
                                    navController.navigate(NavRoutes.BROWSER)
                                }
                            )
                        }
                        composable(NavRoutes.PLAYER) {
                            PlayerScreen(
                                mediaItem = currentMedia,
                                onBack = { navController.popBackStack() },
                                onSelectRelated = { rel -> currentMedia = rel },
                                onOpenInBrowser = { url ->
                                    browserUrl = url
                                    navController.navigate(NavRoutes.BROWSER)
                                }
                            )
                        }
                        composable(NavRoutes.BROWSER) {
                            BrowserScreen(
                                initialUrl = browserUrl,
                                appSettings = settings,
                                onBack = { navController.popBackStack() },
                                onPlayMedia = { media ->
                                    currentMedia = media
                                    navController.navigate(NavRoutes.PLAYER)
                                }
                            )
                        }
                        composable(NavRoutes.DOWNLOADS) {
                            DownloadsScreen(
                                settings = settings,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable(NavRoutes.AI_HUB) {
                            AiHubScreen(
                                onBack = { navController.popBackStack() },
                                onOpenInBrowser = { url ->
                                    browserUrl = url
                                    navController.navigate(NavRoutes.BROWSER)
                                }
                            )
                        }
                        composable(NavRoutes.GITHUB_HUB) {
                            GitHubHubScreen(
                                onBack = { navController.popBackStack() },
                                onOpenInBrowser = { url ->
                                    browserUrl = url
                                    navController.navigate(NavRoutes.BROWSER)
                                }
                            )
                        }
                        composable(NavRoutes.MEDIA_STUDIO) {
                            MediaStudioScreen(onBack = { navController.popBackStack() })
                        }
                        composable(NavRoutes.TRANSLATE_OCR) {
                            TranslateOcrScreen(onBack = { navController.popBackStack() })
                        }
                        composable(NavRoutes.FILE_MANAGER) {
                            FileManagerScreen(onBack = { navController.popBackStack() })
                        }
                        composable(NavRoutes.STATUS_SAVER) {
                            StatusSaverScreen(onBack = { navController.popBackStack() })
                        }
                        composable(NavRoutes.VAULT) {
                            VaultScreen(settings = settings, onBack = { navController.popBackStack() })
                        }
                        composable(NavRoutes.TOOLS_HUB) {
                            ToolsHubScreen(
                                onBack = { navController.popBackStack() },
                                onOpenInBrowser = { url ->
                                    browserUrl = url
                                    navController.navigate(NavRoutes.BROWSER)
                                }
                            )
                        }
                        composable(NavRoutes.SETTINGS) {
                            SettingsScreen(settings = settings, onBack = { navController.popBackStack() })
                        }
                    }
                }
            }
        }
    }

    private fun extractIncomingLink(intent: Intent?): String? {
        if (intent == null) return null
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val txt = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
            val urlMatch = Regex("https?://\\S+").find(txt)?.value
            return urlMatch ?: txt
        }
        if (intent.action == Intent.ACTION_VIEW) {
            return intent.dataString
        }
        return null
    }
}
