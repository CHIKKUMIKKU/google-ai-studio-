package com.example.fastdownloader

import android.app.Application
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
            val channel = NotificationChannel(
                "download_channel",
                "Snagly Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows background video detection and download progress"
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}
