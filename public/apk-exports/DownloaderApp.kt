package com.example.fastdownloader

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import android.webkit.CookieManager
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class DownloaderApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cm.flush()
        }
        createNotificationChannel()
        scheduleCleanupWorker()
        // FIX: Schedule periodic background updates (every 3 days) for EasyList, EasyPrivacy, and hosts filter lists
        AdBlock.schedulePeriodicUpdates(this)
        appScope.launch { runCatching { AdBlock.load(this@DownloaderApp) } }
        appScope.launch {
            try {
                EngineManager.ensureInitialized(this@DownloaderApp)
                runCatching { EngineManager.updateExtractor(this@DownloaderApp) }
                Log.d("SnaglyApp", "Media engine initialized")
            } catch (e: Exception) {
                Log.e("SnaglyApp", "Engine init failed", e)
            }
        }
    }

    private fun scheduleCleanupWorker() {
        runCatching {
            val req = PeriodicWorkRequestBuilder<CleanupWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "snagly_cleanup_worker",
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mgr = getSystemService(NotificationManager::class.java)
            // DO NOT CHANGE: Channel ID "download_channel" is shared by AutoDownloadWorker and CleanupWorker
            val channel = NotificationChannel(
                AutoDownloadWorker.CHANNEL_DOWNLOAD,
                "Snagly Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows background video detection and download progress"
            }
            mgr.createNotificationChannel(channel)

            // FIX: Dedicated IMPORTANCE_MIN silent channel for Android's required single foreground service notification when "Show in notification bar" is OFF
            val silentChannel = NotificationChannel(
                AutoDownloadWorker.CHANNEL_SILENT_FOREGROUND,
                "Background Download Service",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Minimal silent service notification required by Android to keep background downloads running"
                setShowBadge(false)
                setSound(null, null)
                enableVibration(false)
                enableLights(false)
                lockscreenVisibility = Notification.VISIBILITY_SECRET
            }
            mgr.createNotificationChannel(silentChannel)
        }
    }
}
