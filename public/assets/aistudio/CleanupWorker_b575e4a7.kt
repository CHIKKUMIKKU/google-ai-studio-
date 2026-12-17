package com.example.fastdownloader

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

class CleanupActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_DELETE_WATCHED = "com.example.fastdownloader.ACTION_DELETE_WATCHED"
        const val ACTION_KEEP_WATCHED = "com.example.fastdownloader.ACTION_KEEP_WATCHED"
        const val EXTRA_JOB_IDS = "extra_job_ids"
        const val EXTRA_URIS = "extra_uris"
        const val NOTIF_ID = 49088
    }

    override fun onReceive(context: Context, intent: Intent?) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        mgr?.cancel(NOTIF_ID)
        if (intent == null) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val jobIds = intent.getStringArrayListExtra(EXTRA_JOB_IDS).orEmpty()
                val uris = intent.getStringArrayListExtra(EXTRA_URIS).orEmpty()
                when (intent.action) {
                    ACTION_DELETE_WATCHED -> {
                        for (idx in jobIds.indices) {
                            val jid = jobIds[idx]
                            val uri = uris.getOrNull(idx)
                            VaultStorageManager.deleteJobMedia(context, jid, uri)
                            if (!uri.isNullOrBlank()) VaultStorageManager.clearWatchedTimestamp(context, uri)
                        }
                    }
                    ACTION_KEEP_WATCHED -> {
                        for (jid in jobIds) {
                            if (jid !in VaultStorageManager.getKeepIds(context)) {
                                VaultStorageManager.toggleKeepId(context, jid)
                            }
                        }
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class CleanupWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        // 1. Prune stale partial download folders (work_*) older than 7 days
        val baseWorkDir = applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: applicationContext.filesDir
        val sevenDaysMs = 7L * 24L * 3600L * 1000L
        val now = System.currentTimeMillis()
        baseWorkDir.listFiles()?.forEach { f ->
            if (f.isDirectory && f.name.startsWith("work_") && (now - f.lastModified()) > sevenDaysMs) {
                runCatching { f.deleteRecursively() }
            }
        }

        // 2. Auto-delete watched videos if enabled
        val settings = SettingsManager(applicationContext)
        val mode = settings.autoDeleteModeFlow.first()
        if (mode == "off") return Result.success()

        val includePrivate = settings.autoDeleteIncludePrivateFlow.first()
        val privateIds = VaultStorageManager.getPrivateIds(applicationContext)
        val keepIds = VaultStorageManager.getKeepIds(applicationContext)
        val twentyFourHoursMs = 24L * 3600L * 1000L

        val infos = runCatching {
            WorkManager.getInstance(applicationContext).getWorkInfosByTag("video_download").get()
        }.getOrDefault(emptyList())

        data class Candidate(val jobId: String, val uriStr: String, val sizeBytes: Long)
        val candidates = mutableListOf<Candidate>()

        for (info in infos) {
            if (info.state != WorkInfo.State.SUCCEEDED) continue
            val jid = info.id.toString()
            if (jid in keepIds) continue
            val isPriv = jid in privateIds
            if (isPriv && !includePrivate) continue

            val uriStr = VaultStorageManager.resolvePlayableUri(
                applicationContext,
                jid,
                info.outputData.getString("URI")
            ) ?: continue

            val watchedAt = VaultStorageManager.getWatchedTimestamp(applicationContext, uriStr) ?: continue
            if (now - watchedAt >= twentyFourHoursMs) {
                val (_, actualSize) = VaultStorageManager.querySourceMeta(applicationContext, uriStr)
                if (actualSize > 0L) {
                    candidates.add(Candidate(jid, uriStr, actualSize))
                }
            }
        }

        if (candidates.isEmpty()) return Result.success()

        if (mode == "24h") {
            for (c in candidates) {
                VaultStorageManager.deleteJobMedia(applicationContext, c.jobId, c.uriStr)
                VaultStorageManager.clearWatchedTimestamp(applicationContext, c.uriStr)
            }
        } else if (mode == "ask") {
            val totalBytes = candidates.sumOf { it.sizeBytes }
            val sizeLabel = formatHumanBytes(totalBytes).ifBlank { "${candidates.size} files" }
            val jobIds = ArrayList(candidates.map { it.jobId })
            val uris = ArrayList(candidates.map { it.uriStr })

            val deleteIntent = Intent(applicationContext, CleanupActionReceiver::class.java).apply {
                action = CleanupActionReceiver.ACTION_DELETE_WATCHED
                putStringArrayListExtra(CleanupActionReceiver.EXTRA_JOB_IDS, jobIds)
                putStringArrayListExtra(CleanupActionReceiver.EXTRA_URIS, uris)
            }
            val keepIntent = Intent(applicationContext, CleanupActionReceiver::class.java).apply {
                action = CleanupActionReceiver.ACTION_KEEP_WATCHED
                putStringArrayListExtra(CleanupActionReceiver.EXTRA_JOB_IDS, jobIds)
                putStringArrayListExtra(CleanupActionReceiver.EXTRA_URIS, uris)
            }

            val deletePending = PendingIntent.getBroadcast(
                applicationContext, 101, deleteIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val keepPending = PendingIntent.getBroadcast(
                applicationContext, 102, keepIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notif = NotificationCompat.Builder(applicationContext, "download_channel")
                .setContentTitle("${candidates.size} watched videos ($sizeLabel)")
                .setContentText("Delete watched videos to free up storage?")
                .setSmallIcon(android.R.drawable.ic_menu_delete)
                .setAutoCancel(true)
                .addAction(android.R.drawable.ic_menu_delete, "Delete", deletePending)
                .addAction(android.R.drawable.ic_menu_save, "Keep", keepPending)
                .build()

            val mgr = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            mgr?.notify(CleanupActionReceiver.NOTIF_ID, notif)
        }

        return Result.success()
    }
}
