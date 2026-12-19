package com.vidflix.premium.ui.util

data class AppStrings(
    val home: String,
    val browser: String,
    val aiHub: String,
    val downloads: String,
    val tools: String,
    val quickAccess: String,
    val continueWatching: String,
    val loadMore: String,
    val refresh: String,
    val settingsTitle: String,
    val checkUpdates: String,
    val searchPlaceholder: String,
    val statusSaver: String
)

fun getStrings(lang: String): AppStrings {
    return if (lang == "bn") {
        AppStrings(
            home = "হোম",
            browser = "ব্রাউজার",
            aiHub = "AI হাব",
            downloads = "ডাউনলোড",
            tools = "টুলস",
            quickAccess = "কুইক অ্যাক্সেস",
            continueWatching = "যেখান থেকে দেখেছিলেন",
            loadMore = "আরো ভিডিও লোড করুন",
            refresh = "রিফ্রেশ",
            settingsTitle = "RJFlix সেটিংস ও আপডেট",
            checkUpdates = "আপডেট চেক করুন",
            searchPlaceholder = "ভিডিও, AI, GitHub বা URL খুঁজুন",
            statusSaver = "স্ট্যাটাস সেভার"
        )
    } else {
        AppStrings(
            home = "Home",
            browser = "Browser",
            aiHub = "AI Hub",
            downloads = "Downloads",
            tools = "Tools",
            quickAccess = "Quick Access",
            continueWatching = "Continue Watching",
            loadMore = "Load More Videos",
            refresh = "Refresh",
            settingsTitle = "RJFlix Settings & Updates",
            checkUpdates = "Check for Updates",
            searchPlaceholder = "Search videos, AI, GitHub, or paste URL",
            statusSaver = "Status Saver"
        )
    }
}
