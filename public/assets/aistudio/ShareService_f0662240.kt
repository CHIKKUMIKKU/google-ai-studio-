package com.example.fastdownloader

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ShareService : Service() {
    companion object {
        const val ACTION_START = "com.example.fastdownloader.SHARE_START"
        const val ACTION_STOP = "com.example.fastdownloader.SHARE_STOP"
        const val EXTRA_URI = "extra_uri"
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_MIME = "extra_mime"
        const val EXTRA_SIZE = "extra_size"
        private const val NOTIF_ID = 49012

        private val _progressState = MutableStateFlow<ShareProgressState?>(null)
        val progressState: StateFlow<ShareProgressState?> = _progressState.asStateFlow()

        fun startSharing(context: Context, uriStr: String, fileName: String, mimeType: String, sizeBytes: Long) {
            val intent = Intent(context, ShareService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_URI, uriStr)
                putExtra(EXTRA_NAME, fileName)
                putExtra(EXTRA_MIME, mimeType)
                putExtra(EXTRA_SIZE, sizeBytes)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopIfRunning(context: Context) {
            runCatching {
                context.stopService(Intent(context, ShareService::class.java))
            }
            _progressState.value = null
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var server: LocalShareServer? = null
    private var collectorJob: Job? = null
    private var idleWatchJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopEverything()
            return START_NOT_STICKY
        }

        val uriStr = intent?.getStringExtra(EXTRA_URI)
        val fileName = intent?.getStringExtra(EXTRA_NAME) ?: "Video"
        val mime = intent?.getStringExtra(EXTRA_MIME) ?: "video/mp4"
        val size = intent?.getLongExtra(EXTRA_SIZE, 0L) ?: 0L

        if (uriStr.isNullOrBlank()) {
            stopEverything()
            return START_NOT_STICKY
        }

        startForegroundNotification("Sharing $fileName")
        restartServer(uriStr, fileName, mime, size)
        return START_NOT_STICKY
    }

    private fun startForegroundNotification(text: String) {
        val stopIntent = Intent(this, ShareService::class.java).apply { action = ACTION_STOP }
        val stopPending = PendingIntent.getService(
            this,
            0,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(this, "download_channel")
            .setContentTitle("Snagly Share to Phone")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopPending)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun restartServer(uriStr: String, fileName: String, mime: String, size: Long) {
        collectorJob?.cancel()
        idleWatchJob?.cancel()
        runCatching { server?.stop() }

        val lanIp = QrShareUtils.findLanIpv4(this)
        val newServer = LocalShareServer(this, uriStr, fileName, mime, size, lanIp)
        server = newServer
        runCatching { newServer.startServer() }

        collectorJob = scope.launch {
            newServer.state.collect { st ->
                _progressState.value = st
            }
        }
        idleWatchJob = scope.launch {
            while (true) {
                delay(15_000L)
                val st = newServer.state.value
                if (st.activeClients == 0 && newServer.idleMillis() > 10 * 60_000L) {
                    stopEverything()
                    break
                }
            }
        }
    }

    private fun stopEverything() {
        collectorJob?.cancel()
        idleWatchJob?.cancel()
        runCatching { server?.stop() }
        server = null
        _progressState.value = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    override fun onDestroy() {
        runCatching { server?.stop() }
        _progressState.value = null
        scope.cancel()
        super.onDestroy()
    }
}
