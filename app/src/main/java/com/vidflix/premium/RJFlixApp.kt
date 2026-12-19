package com.vidflix.premium

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.vidflix.premium.data.db.RJFlixDatabase
import com.vidflix.premium.data.prefs.SettingsStore
import com.vidflix.premium.network.DownloadEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RJFlixApp : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var database: RJFlixDatabase
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var downloadEngine: DownloadEngine
        private set

    override fun onCreate() {
        super.onCreate()
        database = RJFlixDatabase.getInstance(this)
        settingsStore = SettingsStore(this)
        downloadEngine = DownloadEngine(this, database.downloadDao(), settingsStore)
        createNotificationChannels()

        applicationScope.launch {
            RJFlixDatabase.seedAssetsIfNeeded(this@RJFlixApp, database)
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val dlChannel = NotificationChannel(
                "rjflix_downloads",
                "RJFlix Downloads",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(dlChannel)
        }
    }
}
