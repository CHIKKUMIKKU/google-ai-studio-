package com.example.fastdownloader

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Environment
import androidx.core.app.NotificationManagerCompat
import androidx.work.WorkManager
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import java.util.UUID

/**
 * Handles Pause and Cancel action buttons directly from Snagly's active download foreground notification.
 */
class DownloadActionReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_PAUSE_DOWNLOAD = "com.example.fastdownloader.ACTION_PAUSE_DOWNLOAD"
        const val ACTION_CANCEL_DOWNLOAD = "com.example.fastdownloader.ACTION_CANCEL_DOWNLOAD"
        const val EXTRA_JOB_ID = "extra_job_id"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_RESUME_KEY = "extra_resume_key"
        const val PREF_PAUSED = "snagly_paused_jobs"

        fun getPausedIds(context: Context): Set<String> =
            HashSet(context.getSharedPreferences(PREF_PAUSED, 0).getStringSet("ids", emptySet()).orEmpty())

        fun markPaused(context: Context, jobId: String) {
            val prefs = context.getSharedPreferences(PREF_PAUSED, 0)
            val next = HashSet(prefs.getStringSet("ids", emptySet()).orEmpty()).apply { add(jobId) }
            prefs.edit().putStringSet("ids", next).apply()
        }

        fun clearPaused(context: Context, jobId: String) {
            val prefs = context.getSharedPreferences(PREF_PAUSED, 0)
            val next = HashSet(prefs.getStringSet("ids", emptySet()).orEmpty()).apply { remove(jobId) }
            prefs.edit().putStringSet("ids", next).apply()
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val jobIdStr = intent.getStringExtra(EXTRA_JOB_ID) ?: return
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, jobIdStr.hashCode())
        val resumeKey = intent.getStringExtra(EXTRA_RESUME_KEY)
        val uuid = runCatching { UUID.fromString(jobIdStr) }.getOrNull() ?: return

        when (intent.action) {
            ACTION_PAUSE_DOWNLOAD -> {
                markPaused(context, jobIdStr)
                runCatching { WorkManager.getInstance(context).cancelWorkById(uuid) }
                runCatching { YoutubeDL.getInstance().destroyProcessById(jobIdStr) }
                runCatching { NotificationManagerCompat.from(context).cancel(notificationId) }
                toast(context, "Download paused")
            }
            ACTION_CANCEL_DOWNLOAD -> {
                clearPaused(context, jobIdStr)
                runCatching { WorkManager.getInstance(context).cancelWorkById(uuid) }
                runCatching { YoutubeDL.getInstance().destroyProcessById(jobIdStr) }
                if (!resumeKey.isNullOrBlank()) {
                    runCatching {
                        val baseWorkDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                        File(baseWorkDir, "work_$resumeKey").deleteRecursively()
                    }
                }
                runCatching { NotificationManagerCompat.from(context).cancel(notificationId) }
                toast(context, "Download canceled")
            }
        }
    }
}
