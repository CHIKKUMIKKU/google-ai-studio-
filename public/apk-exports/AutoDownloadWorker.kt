package com.example.fastdownloader

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.Log
import android.webkit.CookieManager
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.nio.ByteBuffer
import java.nio.ByteOrder
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

fun computeResumeKey(url: String, height: Int, audioUrl: String?): String {
    val raw = "$url|$height|${audioUrl.orEmpty()}"
    val digest = MessageDigest.getInstance("SHA-1").digest(raw.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { "%02x".format(it) }.take(24)
}

class AutoDownloadWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    // FIX: Track active download workers and manage live Show-in-notification-bar toggles mid-download without cancelling downloads
    companion object {
        const val CHANNEL_DOWNLOAD = "download_channel"
        const val CHANNEL_SILENT_FOREGROUND = "download_silent_channel"
        const val SILENT_FOREGROUND_NOTIFICATION_ID = 49099
        const val MODE_GENERAL_FILE = "GENERAL_FILE"

        private val activeWorkers = ConcurrentHashMap<UUID, AutoDownloadWorker>()
        private val postedCompletionIds = ConcurrentHashMap.newKeySet<Int>()
        private val mainHandler = Handler(Looper.getMainLooper())

        fun ensureSilentChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val mgr = context.getSystemService(NotificationManager::class.java) ?: return
                if (mgr.getNotificationChannel(CHANNEL_SILENT_FOREGROUND) == null) {
                    val silentChannel = NotificationChannel(
                        CHANNEL_SILENT_FOREGROUND,
                        "Background Download Service",
                        NotificationManager.IMPORTANCE_MIN
                    ).apply {
                        description = "Legacy silent channel (unused when download notifications are disabled)"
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

        // FIX: Stop WorkManager's foreground service cleanly when notifications are turned OFF so ZERO notifications remain without cancelling running in-process downloads
        // DO NOT CHANGE: Using setClassName avoids restricted WorkManager internal imports and only stops the foreground service wrapper, leaving the running CoroutineWorker intact
        fun stopDownloadForegroundService(context: Context) {
            val appCtx = context.applicationContext
            runCatching {
                val intent = Intent().setClassName(
                    appCtx,
                    "androidx.work.impl.foreground.SystemForegroundService"
                )
                appCtx.stopService(intent)
            }
        }

        // FIX: Clear all progress, completion, and legacy silent download notifications immediately without touching watched-video cleanup prompts
        fun cancelAllDownloadNotifications(context: Context, includeSilentForeground: Boolean) {
            val appCtx = context.applicationContext
            val compat = NotificationManagerCompat.from(appCtx)
            activeWorkers.values.forEach { worker ->
                runCatching { compat.cancel(worker.notificationId) }
            }
            val completionSnapshot = postedCompletionIds.toList()
            postedCompletionIds.clear()
            completionSnapshot.forEach { cid ->
                runCatching { compat.cancel(cid) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val nm = appCtx.getSystemService(NotificationManager::class.java)
                runCatching {
                    nm?.activeNotifications?.forEach { sbn ->
                        val notifId = sbn.id
                        if (notifId == CleanupActionReceiver.NOTIF_ID) return@forEach
                        val ch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) sbn.notification.channelId else null
                        if (ch == CHANNEL_DOWNLOAD) {
                            nm.cancel(sbn.tag, notifId)
                        } else if (includeSilentForeground && (notifId == SILENT_FOREGROUND_NOTIFICATION_ID || ch == CHANNEL_SILENT_FOREGROUND)) {
                            nm.cancel(sbn.tag, notifId)
                        }
                    }
                }
            }
            if (includeSilentForeground) {
                runCatching { compat.cancel(SILENT_FOREGROUND_NOTIFICATION_ID) }
            }
        }

        // FIX: Live-apply Downloads tab "Show in notification bar" toggle even mid-download:
        // OFF -> stop foreground service and clear EVERY download notification (zero notifications) while active downloads continue in-process.
        // ON  -> restore rich progress foreground notifications for active downloads immediately.
        fun onNotificationPreferenceChanged(context: Context, enabled: Boolean) {
            val appCtx = context.applicationContext
            if (!enabled) {
                activeWorkers.values.forEach { worker ->
                    worker.hasPromotedForeground = false
                }
                stopDownloadForegroundService(appCtx)
                cancelAllDownloadNotifications(appCtx, includeSilentForeground = true)
                // Re-clear once after 200ms in case an in-flight setForegroundAsync completed right after toggling OFF
                mainHandler.postDelayed({
                    if (!SettingsManager.isShowDownloadNotificationsEnabled(appCtx)) {
                        stopDownloadForegroundService(appCtx)
                        cancelAllDownloadNotifications(appCtx, includeSilentForeground = true)
                    }
                }, 200L)
            } else {
                if (activeWorkers.isEmpty()) {
                    cancelAllDownloadNotifications(appCtx, includeSilentForeground = true)
                } else {
                    activeWorkers.values.forEach { worker ->
                        worker.restoreProgressForeground()
                    }
                }
            }
        }
    }

    private val notificationId = params.id.hashCode()
    private val completionNotificationId = params.id.toString().hashCode() xor 0x5A5A
    @Volatile
    private var activeResumeKey: String = ""
    @Volatile
    private var lastNotifText: String = "Starting download..."
    @Volatile
    private var lastNotifProgress: Int = 0
    @Volatile
    private var lastNotifIndeterminate: Boolean = true
    @Volatile
    private var hasPromotedForeground: Boolean = false

    private fun resTag(height: Int, audioFmt: String = "m4a"): String = when {
        height == 0 -> "Audio ${audioFmt.uppercase()}"
        height >= 9999 -> "HD"
        height >= 2160 -> "4K"
        height > 0 -> "${height}p"
        else -> "HD"
    }

    private fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) String.format("%.2f GB", mb / 1024.0)
        else if (mb >= 1.0) String.format("%.1f MB", mb)
        else String.format("%.0f KB", bytes / 1024.0)
    }

    private fun isDirectBinaryMedia(urlStr: String): Boolean {
        val lower = urlStr.lowercase()
        return Regex("\\.(mp4|webm|m4a|mp3|mov)(\\?|$)").containsMatchIn(lower)
    }

    private fun isAdaptiveStream(urlStr: String): Boolean {
        val lower = urlStr.lowercase()
        return Regex("\\.(m3u8|mpd)(\\?|$)").containsMatchIn(lower)
    }

    // FIX: Support accurate MIME types for all general web download file types (PDF, ZIP, APK, images, audio, docs, video)
    private fun mimeTypeForFile(file: File, fallbackMime: String? = null): String {
        val ext = file.extension.lowercase()
        val mapped = when (ext) {
            "mp4" -> "video/mp4"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            "mov" -> "video/quicktime"
            "ts" -> "video/mp2t"
            "m4a" -> "audio/mp4"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "ogg" -> "audio/ogg"
            "flac" -> "audio/flac"
            "aac" -> "audio/aac"
            "opus" -> "audio/opus"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            "rar" -> "application/vnd.rar"
            "7z" -> "application/x-7z-compressed"
            "tar" -> "application/x-tar"
            "gz" -> "application/gzip"
            "apk" -> "application/vnd.android.package-archive"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "svg" -> "image/svg+xml"
            "bmp" -> "image/bmp"
            "heic" -> "image/heic"
            "txt" -> "text/plain"
            "csv" -> "text/csv"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "ppt" -> "application/vnd.ms-powerpoint"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "epub" -> "application/epub+zip"
            "rtf" -> "application/rtf"
            else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
        }
        return mapped
            ?: fallbackMime?.substringBefore(';')?.trim()?.takeIf { it.contains('/') }
            ?: "application/octet-stream"
    }

    // FIX: Parse Content-Disposition (RFC 5987 filename* and standard filename) + MIME type to get the exact filename and extension
    private fun resolveGeneralFileName(
        urlStr: String,
        contentDisposition: String?,
        mimeType: String?,
        suggestedName: String?
    ): String {
        val cleanMime = mimeType?.substringBefore(';')?.trim()?.lowercase().orEmpty()
        var candidate: String? = null

        if (!contentDisposition.isNullOrBlank()) {
            // RFC 5987: filename*=UTF-8''my%20file.pdf
            val starMatch = Regex("filename\\*\\s*=\\s*(?:UTF-8|utf-8)?''([^;\\r\\n]+)", RegexOption.IGNORE_CASE)
                .find(contentDisposition)
            if (starMatch != null) {
                candidate = runCatching {
                    java.net.URLDecoder.decode(starMatch.groupValues[1].trim().trim('"'), "UTF-8")
                }.getOrNull()
            }
            if (candidate.isNullOrBlank()) {
                val quotedMatch = Regex("filename\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                    .find(contentDisposition)
                if (quotedMatch != null) {
                    candidate = quotedMatch.groupValues[1].trim()
                }
            }
            if (candidate.isNullOrBlank()) {
                val bareMatch = Regex("filename\\s*=\\s*([^;\\r\\n]+)", RegexOption.IGNORE_CASE)
                    .find(contentDisposition)
                if (bareMatch != null) {
                    candidate = bareMatch.groupValues[1].trim().trim('"')
                }
            }
        }

        if (candidate.isNullOrBlank() && !suggestedName.isNullOrBlank()) {
            candidate = suggestedName.trim()
        }
        if (candidate.isNullOrBlank() && urlStr.startsWith("http", ignoreCase = true)) {
            candidate = runCatching {
                URLUtil.guessFileName(urlStr, contentDisposition, cleanMime.ifBlank { null })
            }.getOrNull()
        }

        var safe = (candidate ?: "download_${System.currentTimeMillis()}")
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .trim()
            .trim('.')
            .take(120)
            .ifBlank { "download_${System.currentTimeMillis()}" }

        val desiredExt = when (cleanMime) {
            "application/pdf" -> "pdf"
            "application/zip", "application/x-zip-compressed" -> "zip"
            "application/vnd.android.package-archive" -> "apk"
            "application/vnd.rar", "application/x-rar-compressed" -> "rar"
            "application/x-7z-compressed" -> "7z"
            "image/jpeg", "image/jpg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "image/svg+xml" -> "svg"
            "audio/mpeg" -> "mp3"
            "audio/mp4", "audio/x-m4a" -> "m4a"
            "audio/wav", "audio/x-wav" -> "wav"
            "audio/ogg" -> "ogg"
            "audio/flac" -> "flac"
            "video/mp4" -> "mp4"
            "video/webm" -> "webm"
            "application/msword" -> "doc"
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
            "application/vnd.ms-excel" -> "xls"
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xlsx"
            "application/vnd.ms-powerpoint" -> "ppt"
            "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "pptx"
            "application/epub+zip" -> "epub"
            "text/plain" -> "txt"
            "text/csv" -> "csv"
            "application/json" -> "json"
            else -> if (cleanMime.isNotBlank() && cleanMime != "application/octet-stream" && cleanMime != "binary/octet-stream") {
                MimeTypeMap.getSingleton().getExtensionFromMimeType(cleanMime)
            } else null
        }

        val currentExt = safe.substringAfterLast('.', "").lowercase()
        val hasReasonableExt = currentExt.length in 1..6 && currentExt.all { it.isLetterOrDigit() }
        if (!desiredExt.isNullOrBlank()) {
            if (!hasReasonableExt || currentExt == "bin" || currentExt == "php" || currentExt == "aspx" || currentExt == "jsp" || currentExt == "do") {
                val stem = if (hasReasonableExt) safe.substringBeforeLast('.') else safe
                safe = "$stem.$desiredExt"
            }
        }
        return safe
    }

    private fun badgeForGeneralFile(fileName: String, mimeType: String): String {
        val ext = fileName.substringAfterLast('.', "").uppercase()
        return when {
            ext in listOf("PDF", "ZIP", "RAR", "7Z", "APK", "DOC", "DOCX", "XLS", "XLSX", "PPT", "PPTX", "TXT", "CSV", "EPUB", "MP3", "M4A", "WAV", "FLAC", "MP4", "MKV", "WEBM") -> ext.take(4)
            mimeType.startsWith("image/") || ext in listOf("JPG", "JPEG", "PNG", "WEBP", "GIF", "SVG") -> "IMG"
            mimeType.startsWith("audio/") -> "AUDIO"
            mimeType.startsWith("video/") -> "VIDEO"
            ext.length in 1..4 -> ext
            else -> "FILE"
        }
    }

    // FIX: Follow GET/POST redirects cleanly for general web downloads (preserving 307/308 POST bodies, switching 301/302/303 to GET, sending cookies, UA & Referer)
    private fun openGeneralDownloadConnection(
        urlStr: String,
        method: String,
        postBody: String?,
        postContentType: String?,
        userAgent: String,
        referer: String,
        explicitCookies: String?,
        isIncognito: Boolean,
        rangeHeader: String? = null
    ): HttpURLConnection {
        var current = urlStr
        var currentMethod = if (method.equals("POST", ignoreCase = true)) "POST" else "GET"
        var currentBody = if (currentMethod == "POST") postBody else null

        repeat(8) {
            val cookies = when {
                !explicitCookies.isNullOrBlank() -> explicitCookies
                !isIncognito -> resolveCombinedCookies(current, referer)
                else -> null
            }
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = currentMethod
                connectTimeout = 25000
                readTimeout = 40000
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "*/*")
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("Connection", "keep-alive")
                if (rangeHeader != null && currentMethod == "GET") {
                    setRequestProperty("Range", rangeHeader)
                }
                if (referer.isNotBlank()) {
                    setRequestProperty("Referer", referer)
                    runCatching {
                        val refUri = URL(referer)
                        setRequestProperty("Origin", "${refUri.protocol}://${refUri.host}")
                    }
                }
                if (!cookies.isNullOrBlank()) {
                    setRequestProperty("Cookie", cookies)
                }
                if (currentMethod == "POST") {
                    doOutput = true
                    val ct = postContentType?.takeIf { it.isNotBlank() } ?: "application/x-www-form-urlencoded"
                    setRequestProperty("Content-Type", ct)
                    val payloadBytes = (currentBody ?: "").toByteArray(Charsets.UTF_8)
                    setFixedLengthStreamingMode(payloadBytes.size)
                    outputStream.use { os -> os.write(payloadBytes) }
                }
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Server sent an empty redirect")
                current = URL(URL(current), loc).toString()
                if (code == 301 || code == 302 || code == 303) {
                    currentMethod = "GET"
                    currentBody = null
                }
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects while downloading file")
    }

    /**
     * Collects active browser session cookies for both the media target URL and the originating page referer
     * so CDN endpoints relying on parent-domain auth tokens do not reject downloads with HTTP 403.
     */
    private fun resolveCombinedCookies(targetUrl: String, referer: String): String? {
        val cm = runCatching { CookieManager.getInstance() }.getOrNull() ?: return null
        val cookieMap = linkedMapOf<String, String>()
        listOf(referer, targetUrl)
            .filter { it.startsWith("http://", true) || it.startsWith("https://", true) }
            .forEach { source ->
                val raw = runCatching { cm.getCookie(source) }.getOrNull().orEmpty()
                raw.split(';').forEach { part ->
                    val idx = part.indexOf('=')
                    if (idx > 0) {
                        val k = part.substring(0, idx).trim()
                        val v = part.substring(idx + 1).trim()
                        if (k.isNotEmpty()) cookieMap[k] = v
                    }
                }
            }
        return if (cookieMap.isEmpty()) null else cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    // Follows redirects manually across http <-> https (HttpURLConnection skips cross-protocol 301/302!)
    private fun openFollowingRedirects(
        urlStr: String,
        method: String = "GET",
        userAgent: String,
        referer: String,
        rangeHeader: String? = null,
        connectMs: Int = 22000,
        readMs: Int = 30000
    ): HttpURLConnection {
        var current = urlStr
        repeat(6) {
            val cookies = resolveCombinedCookies(current, referer)
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                requestMethod = method
                connectTimeout = connectMs
                readTimeout = readMs
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "*/*")
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("Connection", "keep-alive")
                if (rangeHeader != null) setRequestProperty("Range", rangeHeader)
                if (referer.isNotBlank()) {
                    setRequestProperty("Referer", referer)
                    runCatching {
                        val refUri = URL(referer)
                        setRequestProperty("Origin", "${refUri.protocol}://${refUri.host}")
                    }
                }
                if (!cookies.isNullOrBlank()) setRequestProperty("Cookie", cookies)
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Empty redirect")
                current = URL(URL(current), loc).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private fun writeNetscapeCookiesFile(urlStr: String, referer: String, workFolder: File): File? {
        val sources = listOf(urlStr, referer)
            .filter { it.startsWith("http://", true) || it.startsWith("https://", true) }
            .distinct()
        if (sources.isEmpty()) return null
        val expiry = (System.currentTimeMillis() / 1000L) + 86400L * 30L
        val lines = mutableListOf<String>()
        val seenKeys = mutableSetOf<String>()

        for (src in sources) {
            val cookieStr = runCatching { CookieManager.getInstance().getCookie(src) }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: continue
            val host = runCatching { URL(src).host }.getOrNull()?.takeIf { it.isNotBlank() } ?: continue
            val isSecure = src.startsWith("https://", ignoreCase = true)
            cookieStr.split(';').forEach { pair ->
                val idx = pair.indexOf('=')
                if (idx > 0) {
                    val name = pair.substring(0, idx).trim()
                    val value = pair.substring(idx + 1).trim()
                    val dedupKey = "$host|$name"
                    if (name.isNotEmpty() && seenKeys.add(dedupKey)) {
                        lines.add(".$host\tTRUE\t/\t${if (isSecure) "TRUE" else "FALSE"}\t$expiry\t$name\t$value")
                    }
                }
            }
        }
        if (lines.isEmpty()) return null
        val file = File(workFolder, "cookies.txt")
        file.bufferedWriter().use { w ->
            w.write("# Netscape HTTP Cookie File\n")
            lines.forEach { w.write("$it\n") }
        }
        return file
    }

    private data class UrlProbeResult(
        val finalUrl: String,
        val contentType: String,
        val isHlsManifest: Boolean,
        val isDirectBinary: Boolean,
        val contentLength: Long
    )

    private fun probeTargetUrl(urlStr: String, agent: String, referer: String): UrlProbeResult? {
        return runCatching {
            val conn = openFollowingRedirects(
                urlStr = urlStr,
                method = "GET",
                userAgent = agent,
                referer = referer,
                rangeHeader = "bytes=0-1023",
                connectMs = 20000,
                readMs = 20000
            )
            val code = conn.responseCode
            val cType = conn.contentType.orEmpty().lowercase()
            val finalU = conn.url?.toString() ?: urlStr
            val cr = conn.getHeaderField("Content-Range")
            val totalLen = cr?.substringAfterLast('/')?.toLongOrNull() ?: conn.contentLengthLong
            val snippet = if (code in 200..299) {
                runCatching {
                    val buf = ByteArray(512)
                    val n = conn.inputStream.read(buf)
                    if (n > 0) String(buf, 0, n, Charsets.UTF_8) else ""
                }.getOrDefault("")
            } else ""
            conn.disconnect()

            val isHls = "mpegurl" in cType || snippet.trimStart().startsWith("#EXTM3U") || isAdaptiveStream(finalU)
            val isBinary = cType.startsWith("video/") || cType.startsWith("audio/") ||
                ("octet-stream" in cType && totalLen > 64 * 1024L) ||
                (!isHls && isDirectBinaryMedia(finalU) && "text/html" !in cType)

            UrlProbeResult(
                finalUrl = finalU,
                contentType = cType,
                isHlsManifest = isHls,
                isDirectBinary = isBinary,
                contentLength = totalLen
            )
        }.getOrNull()
    }

    private fun exportToPublicDownloads(
        sourceFile: File,
        folderName: String? = null,
        mimeTypeOverride: String? = null
    ): Pair<Long, String?> {
        val fileSize = sourceFile.length()
        val resolvedMime = mimeTypeForFile(sourceFile, mimeTypeOverride)
        val cleanFolder = folderName?.trim()?.replace(Regex("[\\\\/:*?\"<>|]"), "_")?.takeIf { it.isNotBlank() }
        val relPath = if (cleanFolder != null) "${Environment.DIRECTORY_DOWNLOADS}/Snagly/$cleanFolder" else "${Environment.DIRECTORY_DOWNLOADS}/Snagly"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = applicationContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, sourceFile.name)
                put(MediaStore.Downloads.MIME_TYPE, resolvedMime)
                put(MediaStore.Downloads.RELATIVE_PATH, relPath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Storage write unavailable")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out, 64 * 1024)
                    }
                } ?: throw IllegalStateException("Storage stream unavailable")

                val doneValues = ContentValues().apply {
                    put(MediaStore.Downloads.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                return fileSize to uri.toString()
            } catch (e: Exception) {
                runCatching { resolver.delete(uri, null, null) }
                throw e
            }
        } else {
            val publicFolder = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                if (cleanFolder != null) "Snagly/$cleanFolder" else "Snagly"
            ).apply { mkdirs() }
            var dest = File(publicFolder, sourceFile.name)
            if (dest.exists()) {
                val base = sourceFile.nameWithoutExtension
                val ext = sourceFile.extension
                var suffix = 1
                while (dest.exists()) {
                    val candidateName = if (ext.isNotBlank()) "$base ($suffix).$ext" else "$base ($suffix)"
                    dest = File(publicFolder, candidateName)
                    suffix++
                }
            }
            sourceFile.inputStream().use { input ->
                dest.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
            }
            MediaScannerConnection.scanFile(
                applicationContext,
                arrayOf(dest.absolutePath),
                arrayOf(resolvedMime),
                null
            )
            return fileSize to Uri.fromFile(dest).toString()
        }
    }

    // FIX: Respect "Show in notification bar" toggle during progress ticks.
    // When OFF: NEVER start foreground service or post ANY notification; clear any existing notification while keeping the in-process download running.
    // When ON: update rich progress foreground notification as normal.
    private fun safeNotifyProgress(text: String, progress: Int, indeterminate: Boolean) {
        lastNotifText = text
        lastNotifProgress = progress
        lastNotifIndeterminate = indeterminate
        if (SettingsManager.isShowDownloadNotificationsEnabled(applicationContext)) {
            hasPromotedForeground = true
            runCatching { setForegroundAsync(createForegroundInfo(text, progress, indeterminate)) }
        } else if (hasPromotedForeground) {
            hasPromotedForeground = false
            stopDownloadForegroundService(applicationContext)
            cancelAllDownloadNotifications(applicationContext, includeSilentForeground = true)
        }
    }

    // FIX: Immediately restore rich progress notification for an ongoing download when "Show in notification bar" is turned back ON
    private fun restoreProgressForeground() {
        if (!SettingsManager.isShowDownloadNotificationsEnabled(applicationContext)) return
        hasPromotedForeground = true
        runCatching {
            setForegroundAsync(createForegroundInfo(lastNotifText, lastNotifProgress, lastNotifIndeterminate))
        }
    }

    // FIX: Post completion notification only when "Show in notification bar" is ON; never post when OFF
    private fun notifyDownloadComplete(title: String, sizeLabel: String) {
        if (!SettingsManager.isShowDownloadNotificationsEnabled(applicationContext)) return
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            applicationContext,
            completionNotificationId,
            openIntent,
            piFlags
        )
        val subtitle = if (sizeLabel.isNotBlank()) "$title · $sizeLabel" else title
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_DOWNLOAD)
            .setContentTitle("Download complete")
            .setContentText(subtitle)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPending)
            .build()
        postedCompletionIds.add(completionNotificationId)
        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(completionNotificationId, notification)
        }
    }

    /**
     * Persists finished downloads inside Snagly's private/internal directories only:
     * - Private Vault (`vault/`) when marked private.
     * - Browser-internal library (`library/`) for normal downloads (not exposed to system Files/Gallery
     *   until the user explicitly triggers "Move to Files").
     */
    private fun saveOutput(sourceFile: File, targetFolder: String?, isPrivate: Boolean): Pair<Long, String?> {
        return if (isPrivate) {
            VaultStorageManager.saveDirectFileToVault(applicationContext, sourceFile, id.toString())
        } else {
            VaultStorageManager.saveDirectFileToInternalLibrary(applicationContext, sourceFile, id.toString(), targetFolder)
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val url = inputData.getString("URL") ?: return@withContext Result.failure()
        val height = inputData.getInt("MAX_HEIGHT", 1080)
        val audioUrl = inputData.getString("AUDIO_URL")?.takeIf { it.isNotBlank() }
        val rawFolder = inputData.getString("FOLDER")?.takeIf { it.isNotBlank() }
        val isPrivate = inputData.getBoolean("IS_PRIVATE", false) || rawFolder == "__private__"
        val targetFolder = rawFolder?.takeIf { it != "__private__" }
        val audioFormat = inputData.getString("AUDIO_FORMAT")?.lowercase()?.let { if (it == "mp3") "mp3" else "m4a" } ?: "m4a"
        val resumeKey = inputData.getString("RESUME_KEY")?.takeIf { it.isNotBlank() } ?: computeResumeKey(url, height, audioUrl)
        activeResumeKey = resumeKey
        val streams = inputData.getString("MEDIA").orEmpty().lines().filter { it.isNotBlank() }
        val agent = inputData.getString("AGENT") ?: UserAgentProfile.MOBILE_CHROME.ua
        val referer = inputData.getString("REFERER").orEmpty()
        val pageTitle = inputData.getString("PAGE_TITLE")?.takeIf { it.isNotBlank() }
        val knownSize = inputData.getLong("KNOWN_SIZE", 0L)

        val downloadMode = inputData.getString("DOWNLOAD_MODE").orEmpty()
        val isGeneralFileMode = downloadMode == MODE_GENERAL_FILE
        val suggestedFilename = inputData.getString("SUGGESTED_FILENAME")?.takeIf { it.isNotBlank() }
        val inputMimeType = inputData.getString("MIME_TYPE")?.takeIf { it.isNotBlank() }
        val inputContentDisposition = inputData.getString("CONTENT_DISPOSITION")?.takeIf { it.isNotBlank() }
        val postMethod = inputData.getString("POST_METHOD")?.takeIf { it.isNotBlank() } ?: "GET"
        val postBody = inputData.getString("POST_BODY")
        val postContentType = inputData.getString("POST_CONTENT_TYPE")
        val localStagedPath = inputData.getString("LOCAL_STAGED_PATH")?.takeIf { it.isNotBlank() }
        val explicitCookies = inputData.getString("COOKIE_HEADER")?.takeIf { it.isNotBlank() }
        val isIncognitoDownload = inputData.getBoolean("IS_INCOGNITO", false)

        // FIX: Refuse video downloads from YouTube, paid streaming domains, Amazon Prime Video pages, embedded streaming CDNs, or DRM-protected streams
        if (!isGeneralFileMode && (listOf(url, referer, audioUrl) + streams).any { candidate ->
                Policy.isBlocked(candidate) ||
                    RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(candidate, referer) ||
                    RestrictedMediaPolicy.isDrmUrl(candidate)
            }
        ) {
            return@withContext Result.failure(workDataOf("ERROR" to "Downloading from this site is not supported", "URL" to url))
        }

        val baseWorkDir = applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: applicationContext.filesDir
        val workFolder = File(baseWorkDir, "work_$resumeKey").apply { mkdirs() }
        val isResuming = workFolder.listFiles()?.any { it.length() > 0L && it.name != "cookies.txt" } == true
        val initialGeneralFileName = if (isGeneralFileMode) {
            resolveGeneralFileName(url, inputContentDisposition, inputMimeType, suggestedFilename ?: pageTitle)
        } else ""
        val resLabel = if (isGeneralFileMode) {
            badgeForGeneralFile(initialGeneralFileName, inputMimeType.orEmpty())
        } else {
            resTag(height, audioFormat)
        }
        val cleanBase = if (isGeneralFileMode) {
            initialGeneralFileName
        } else {
            sanitizeMediaTitle(
                pageTitle ?: runCatching { URL(url).path.substringAfterLast('/').substringBefore('.') }.getOrDefault("Video")
            )
                .replace(Regex("[\\\\/:*?\"<>|%\\n]"), "_")
                .take(44)
                .ifBlank { "Snagly_${System.currentTimeMillis()}" }
        }
        val displayTitle = cleanBase
        var downloadedBytesSnapshot = workFolder.listFiles()?.filter { it.isFile && it.name != "cookies.txt" && !it.name.endsWith(".state") }?.sumOf { it.length() } ?: 0L

        activeWorkers[id] = this
        try {
            val initialText = if (isResuming) "Resuming download..." else "Starting download..."
            lastNotifText = initialText
            lastNotifProgress = 0
            lastNotifIndeterminate = true
            // FIX: Only start foreground service and post a notification when "Show in notification bar" is ON.
            // When OFF, run purely inside the app process with ZERO notifications (WorkManager preserves partial files and resumes automatically if Android stops the process).
            if (SettingsManager.isShowDownloadNotificationsEnabled(applicationContext)) {
                hasPromotedForeground = true
                runCatching { setForeground(createForegroundInfo(initialText, 0, true)) }
            } else {
                hasPromotedForeground = false
            }
            setProgress(
                workDataOf(
                    "STATUS" to if (isResuming) "Resuming" else "Connecting",
                    "PROGRESS" to 0,
                    "RES" to resLabel,
                    "SIZE" to formatSize(knownSize),
                    "DOWNLOADED_BYTES" to downloadedBytesSnapshot,
                    "TITLE" to displayTitle,
                    "URL" to url,
                    "IS_GENERAL_FILE" to isGeneralFileMode,
                    "MIME_TYPE" to (inputMimeType ?: "")
                )
            )

            // FIX: General web file download path (PDF, ZIP, APK, image, audio, docs, blob:, data:, redirects, POST) saving directly to Downloads/Snagly
            if (isGeneralFileMode) {
                return@withContext executeGeneralFileDownload(
                    url = url,
                    workFolder = workFolder,
                    initialFileName = initialGeneralFileName,
                    inputMimeType = inputMimeType,
                    inputContentDisposition = inputContentDisposition,
                    userAgent = agent,
                    referer = referer,
                    postMethod = postMethod,
                    postBody = postBody,
                    postContentType = postContentType,
                    localStagedPath = localStagedPath,
                    explicitCookies = explicitCookies,
                    isIncognito = isIncognitoDownload,
                    targetFolder = targetFolder,
                    knownSize = knownSize,
                    onBytes = { bytesNow -> downloadedBytesSnapshot = bytesNow }
                )
            }

            val probed = probeTargetUrl(url, agent, referer)
            val resolvedUrl = probed?.finalUrl ?: url
            val isAudioOnlyHit = (probed?.contentType?.startsWith("audio/") == true ||
                ".m4a" in resolvedUrl.lowercase() ||
                ".mp3" in resolvedUrl.lowercase())

            // If user wanted Video (height != 0) but intercepted track is audio-only .m4a,
            // fall through to Path C (extractor on referer page) or non-audio video stream instead of saving audio-only.
            val shouldAvoidAudioOnlyDirect = height != 0 && isAudioOnlyHit

            // PATH A: Resilient 4-thread Range Downloader + optional companion audio muxing
            if (!shouldAvoidAudioOnlyDirect && (isDirectBinaryMedia(resolvedUrl) || probed?.isDirectBinary == true) && height != 0) {
                val ext = when {
                    ".webm" in resolvedUrl.lowercase() || "webm" in (probed?.contentType ?: "") -> "webm"
                    ".mov" in resolvedUrl.lowercase() -> "mov"
                    else -> "mp4"
                }
                val videoFile = File(workFolder, "$cleanBase [$resLabel].$ext")
                val downloadedOk = downloadDirectResilient(
                    targetUrl = resolvedUrl,
                    outFile = videoFile,
                    displayTitle = displayTitle,
                    resLabel = resLabel,
                    userAgent = agent,
                    referer = referer
                ) { bytesNow -> downloadedBytesSnapshot = bytesNow }

                if (downloadedOk && videoFile.exists() && videoFile.length() > 1024L) {
                    var finalOut = videoFile
                    if (!audioUrl.isNullOrBlank() && audioUrl != resolvedUrl) {
                        val audioFile = File(workFolder, "companion_audio_$resumeKey.m4a")
                        val audioOk = runCatching {
                            downloadDirectResilient(
                                targetUrl = audioUrl,
                                outFile = audioFile,
                                displayTitle = displayTitle,
                                resLabel = resLabel,
                                userAgent = agent,
                                referer = referer
                            ) {}
                        }.getOrDefault(false)
                        if (audioOk && audioFile.exists() && audioFile.length() > 1024L) {
                            val muxed = File(workFolder, "$cleanBase [$resLabel].mp4")
                            if (muxVideoAndAudio(videoFile, audioFile, muxed)) {
                                finalOut = muxed
                            }
                        }
                    } else if (finalOut.extension.equals("mp4", ignoreCase = true)) {
                        // FIX: Direct MP4 saved video seek — relocate trailing moov atom to front so local and device players seek immediately
                        ensureMp4Faststart(finalOut)
                    }
                    val (savedBytes, savedUri) = saveOutput(finalOut, targetFolder, isPrivate)
                    runCatching { workFolder.deleteRecursively() }
                    val finalSizeLabel = formatSize(savedBytes)
                    notifyDownloadComplete(displayTitle, finalSizeLabel)
                    return@withContext Result.success(
                        workDataOf(
                            "TITLE" to displayTitle,
                            "RES" to resLabel,
                            "SIZE" to finalSizeLabel,
                            "DOWNLOADED_BYTES" to savedBytes,
                            "URI" to (savedUri ?: ""),
                            "URL" to url
                        )
                    )
                }
            }

            // PATH B: Native Kotlin HLS (.m3u8) Segment Downloader + companion #EXT-X-MEDIA audio muxing
            if (!shouldAvoidAudioOnlyDirect && ((isAdaptiveStream(resolvedUrl) && ".mpd" !in resolvedUrl.lowercase()) || probed?.isHlsManifest == true)) {
                if (height != 0) {
                    val hlsResult = downloadHlsNative(
                        masterOrMediaUrl = resolvedUrl,
                        explicitAudioUrl = audioUrl,
                        workFolder = workFolder,
                        cleanBase = cleanBase,
                        resLabel = resLabel,
                        maxHeight = height,
                        displayTitle = displayTitle,
                        userAgent = agent,
                        referer = referer,
                        knownSize = knownSize
                    ) { bytesNow -> downloadedBytesSnapshot = bytesNow }

                    if (hlsResult != null && hlsResult.exists() && hlsResult.length() > 1024L) {
                        val (savedBytes, savedUri) = saveOutput(hlsResult, targetFolder, isPrivate)
                        runCatching { workFolder.deleteRecursively() }
                        val finalSizeLabel = formatSize(savedBytes)
                        notifyDownloadComplete(displayTitle, finalSizeLabel)
                        return@withContext Result.success(
                            workDataOf(
                                "TITLE" to displayTitle,
                                "RES" to resLabel,
                                "SIZE" to finalSizeLabel,
                                "DOWNLOADED_BYTES" to savedBytes,
                                "URI" to (savedUri ?: ""),
                                "URL" to url
                            )
                        )
                    }
                }
            }

            // PATH C: Engine Fallback (Social/Webpage URLs, DASH .mpd, Audio M4A/MP3)
            EngineManager.ensureInitialized(applicationContext)
            val cookiesFile = writeNetscapeCookiesFile(resolvedUrl, referer, workFolder)

            fun buildRequest(target: String): YoutubeDLRequest = YoutubeDLRequest(target).apply {
                addOption("--no-playlist")
                addOption("--no-warnings")
                addOption("--no-check-certificate")
                addOption("--geo-bypass")
                addOption("--continue")
                addOption("--no-mtime")
                addOption("--legacy-server-connect")
                addOption("--retries", "15")
                addOption("--fragment-retries", "15")
                addOption("--socket-timeout", "30")
                addOption("--concurrent-fragments", "4")
                addOption("--user-agent", agent)
                val ref = if (referer.isNotBlank() && target != referer) referer else if (target != url) url else ""
                if (ref.isNotBlank()) {
                    addOption("--referer", ref)
                }
                if (cookiesFile != null && cookiesFile.exists()) {
                    addOption("--cookies", cookiesFile.absolutePath)
                }
            }

            var target = if (shouldAvoidAudioOnlyDirect && referer.isNotBlank()) referer else resolvedUrl
            var rawTitle = pageTitle ?: "Snagly_Video"
            var detectedHeight = height
            var estimatedBytes = knownSize

            val candidatePool = buildList {
                if (shouldAvoidAudioOnlyDirect && referer.isNotBlank()) add(referer)
                add(resolvedUrl)
                streams.filterNot { ".m4a" in it.lowercase() || ".mp3" in it.lowercase() }.forEach { add(it) }
            }.distinct()

            if (shouldAvoidAudioOnlyDirect || (!isAdaptiveStream(resolvedUrl) && !isDirectBinaryMedia(resolvedUrl))) {
                for (candidate in candidatePool) {
                    val info = runCatching {
                        val probeReq = buildRequest(candidate).apply { addOption("--skip-download") }
                        YoutubeDL.getInstance().getInfo(probeReq)
                    }.getOrNull()
                    if (info != null) {
                        target = candidate
                        if (!info.title.isNullOrBlank()) rawTitle = sanitizeMediaTitle(info.title!!)
                        if (info.height > 0) {
                            detectedHeight = if (height in 1..4000) minOf(info.height, height) else info.height
                        }
                        if (info.fileSize > 0L) estimatedBytes = info.fileSize
                        else if (info.fileSizeApproximate > 0L) estimatedBytes = info.fileSizeApproximate
                        break
                    }
                }
            }

            val finalResTag = if (height == 0) "Audio ${audioFormat.uppercase()}" else resTag(detectedHeight, audioFormat)
            val safeName = sanitizeMediaTitle(rawTitle).replace(Regex("[\\\\/:*?\"<>|%\\n]"), "_").take(44).ifBlank { "video" }
            val finalDisplayTitle = safeName
            val estSizeText = formatSize(estimatedBytes)

            setProgress(
                workDataOf(
                    "STATUS" to if (isResuming) "Resuming" else "Preparing",
                    "PROGRESS" to 5,
                    "TITLE" to finalDisplayTitle,
                    "RES" to finalResTag,
                    "SIZE" to estSizeText,
                    "DOWNLOADED_BYTES" to downloadedBytesSnapshot,
                    "URL" to url
                )
            )

            val request = buildRequest(target).apply {
                addOption("-o", "${workFolder.absolutePath}/$safeName [$finalResTag].%(ext)s")
                if (height == 0) {
                    addOption("-f", "ba/b")
                    addOption("-x")
                    addOption("--audio-format", audioFormat)
                } else {
                    val fmtExpr = if (height in 1..4000) {
                        "bv*[height<=$height]+ba/b[height<=$height]/bv*+ba/b"
                    } else {
                        "bv*+ba/b"
                    }
                    addOption("-f", fmtExpr)
                    addOption("--merge-output-format", "mp4")
                    // [FIX-MP4-FASTSTART] Write the moov metadata atom at the start of merged MP4 files so local playback seeks instantly
                    addOption("--postprocessor-args", "Merger+ffmpeg:-movflags +faststart")
                }
            }

            YoutubeDL.getInstance().execute(request, id.toString()) { progress, _, line ->
                val percent = progress.toInt().coerceIn(0, 100)
                val speedMatch = Regex("(\\d+(?:\\.\\d+)?\\s*[KMG]i?B/s)", RegexOption.IGNORE_CASE).find(line)?.value.orEmpty()
                val sizeMatch = Regex("of\\s+~?(\\d+(?:\\.\\d+)?\\s*[KMG]i?B)", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1) ?: estSizeText
                val currentSaved = workFolder.listFiles()?.filter { it.name != "cookies.txt" && !it.name.endsWith(".state") }?.sumOf { it.length() } ?: 0L
                if (currentSaved > 0L) downloadedBytesSnapshot = currentSaved
                safeNotifyProgress("$finalDisplayTitle · $percent%", percent, percent == 0)
                setProgressAsync(
                    workDataOf(
                        "STATUS" to if (percent > 0) "Downloading" else "Connecting",
                        "PROGRESS" to percent,
                        "TITLE" to finalDisplayTitle,
                        "RES" to finalResTag,
                        "SIZE" to if (sizeMatch.isNotEmpty()) "${formatSize(downloadedBytesSnapshot)} / $sizeMatch" else formatSize(downloadedBytesSnapshot),
                        "DOWNLOADED_BYTES" to downloadedBytesSnapshot,
                        "SPEED" to speedMatch,
                        "URL" to url
                    )
                )
            }

            val exportedFile = workFolder.listFiles()
                ?.filter {
                    it.isFile &&
                        it.length() > 1024L &&
                        it.name != "cookies.txt" &&
                        !it.name.endsWith(".part") &&
                        !it.name.endsWith(".ytdl") &&
                        !it.name.endsWith(".state")
                }
                ?.maxByOrNull { it.lastModified() }
                ?: throw IllegalStateException("No media file produced")

            val (savedBytes, savedUri) = saveOutput(exportedFile, targetFolder, isPrivate)
            val actualSize = formatSize(savedBytes).ifBlank { estSizeText }
            runCatching { workFolder.deleteRecursively() }
            notifyDownloadComplete(finalDisplayTitle, actualSize)

            Result.success(
                workDataOf(
                    "TITLE" to finalDisplayTitle,
                    "RES" to finalResTag,
                    "SIZE" to actualSize,
                    "DOWNLOADED_BYTES" to savedBytes,
                    "URI" to (savedUri ?: ""),
                    "URL" to url
                )
            )
        } catch (e: Exception) {
            Log.e("SnaglyDownloader", "Download interrupted/failed", e)
            val partialBytes = (workFolder.listFiles()?.filter { it.name != "cookies.txt" && !it.name.endsWith(".state") }?.sumOf { it.length() } ?: 0L)
                .coerceAtLeast(downloadedBytesSnapshot)
            val msgLower = e.message.orEmpty().lowercase()
            val isNetworkDrop = e is IOException || e is SocketTimeoutException || e is UnknownHostException ||
                "timed out" in msgLower || "unable to resolve host" in msgLower || "failed to connect" in msgLower || "connection reset" in msgLower
            val isExpired = "http 403" in msgLower || "http 410" in msgLower || "403" in msgLower || "410" in msgLower

            if (isStopped) {
                // FIX: Distinguish user Pause/Cancel from Android OS background kill/preemption so non-foreground downloads automatically resume from saved partial files
                val userPaused = VaultStorageManager.isJobPaused(applicationContext, id.toString())
                val userDeleted = id.toString() in VaultStorageManager.getDeletedJobIds(applicationContext)
                val cancelledByApp = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    stopReason == WorkInfo.STOP_REASON_CANCELLED_BY_APP
                if (!userPaused && !userDeleted && !cancelledByApp) {
                    return@withContext Result.retry()
                }
                return@withContext Result.failure(
                    workDataOf(
                        "ERROR" to "Paused",
                        "TITLE" to displayTitle,
                        "RES" to resLabel,
                        "SIZE" to formatSize(partialBytes),
                        "DOWNLOADED_BYTES" to partialBytes,
                        "URL" to url,
                        "IS_GENERAL_FILE" to isGeneralFileMode
                    )
                )
            }

            if (isNetworkDrop && !isExpired) {
                setProgress(
                    workDataOf(
                        "STATUS" to "Waiting for network",
                        "PROGRESS" to 0,
                        "TITLE" to displayTitle,
                        "RES" to resLabel,
                        "SIZE" to formatSize(partialBytes),
                        "DOWNLOADED_BYTES" to partialBytes,
                        "URL" to url,
                        "IS_GENERAL_FILE" to isGeneralFileMode
                    )
                )
                return@withContext Result.retry()
            }

            val clearError = if (isGeneralFileMode) {
                e.message?.takeIf { it.isNotBlank() } ?: "File download failed — tap Retry"
            } else {
                if (isExpired) "Link expired — tap Retry" else friendly(e.message.orEmpty())
            }
            Result.failure(
                workDataOf(
                    "ERROR" to clearError,
                    "TITLE" to displayTitle,
                    "RES" to resLabel,
                    "SIZE" to formatSize(partialBytes),
                    "DOWNLOADED_BYTES" to partialBytes,
                    "URL" to url,
                    "IS_GENERAL_FILE" to isGeneralFileMode
                )
            )
        } finally {
            // FIX: Unregister finished/stopped worker and clear its notification; if notifications are OFF, ensure foreground service is stopped
            activeWorkers.remove(id)
            runCatching { NotificationManagerCompat.from(applicationContext).cancel(notificationId) }
            if (activeWorkers.isEmpty()) {
                runCatching { NotificationManagerCompat.from(applicationContext).cancel(SILENT_FOREGROUND_NOTIFICATION_ID) }
                if (!SettingsManager.isShowDownloadNotificationsEnabled(applicationContext)) {
                    stopDownloadForegroundService(applicationContext)
                }
            }
        }
    }

    // FIX: Execute general web file downloads (PDF, ZIP, APK, images, audio, docs, blob:, data:, redirects, POST) and save to Downloads/Snagly
    private suspend fun executeGeneralFileDownload(
        url: String,
        workFolder: File,
        initialFileName: String,
        inputMimeType: String?,
        inputContentDisposition: String?,
        userAgent: String,
        referer: String,
        postMethod: String,
        postBody: String?,
        postContentType: String?,
        localStagedPath: String?,
        explicitCookies: String?,
        isIncognito: Boolean,
        targetFolder: String?,
        knownSize: Long,
        onBytes: (Long) -> Unit
    ): Result {
        // Case 1: Already decoded blob: or data: file staged locally by BrowserScreen
        if (!localStagedPath.isNullOrBlank()) {
            val staged = File(localStagedPath)
            if (!staged.exists() || staged.length() <= 0L) {
                return Result.failure(
                    workDataOf(
                        "ERROR" to "Downloaded file data was empty or expired",
                        "TITLE" to initialFileName,
                        "RES" to badgeForGeneralFile(initialFileName, inputMimeType.orEmpty()),
                        "URL" to url,
                        "IS_GENERAL_FILE" to true
                    )
                )
            }
            val finalName = resolveGeneralFileName(url, inputContentDisposition, inputMimeType, initialFileName)
            val finalMime = mimeTypeForFile(File(finalName), inputMimeType)
            val badge = badgeForGeneralFile(finalName, finalMime)
            val namedFile = File(workFolder, finalName)
            staged.copyTo(namedFile, overwrite = true)
            runCatching { staged.delete() }
            val (savedBytes, savedUri) = exportToPublicDownloads(namedFile, targetFolder, finalMime)
            runCatching { workFolder.deleteRecursively() }
            val sizeLabel = formatSize(savedBytes)
            notifyDownloadComplete(finalName, sizeLabel)
            return Result.success(
                workDataOf(
                    "TITLE" to finalName,
                    "FILENAME" to finalName,
                    "RES" to badge,
                    "SIZE" to sizeLabel,
                    "DOWNLOADED_BYTES" to savedBytes,
                    "URI" to (savedUri ?: ""),
                    "URL" to url,
                    "IS_GENERAL_FILE" to true,
                    "MIME_TYPE" to finalMime
                )
            )
        }

        // Case 2: HTTP / HTTPS GET or POST download with full redirect, cookie, UA, Referer, and resume support
        val partialFile = File(workFolder, "file_download.part")
        var copied = if (partialFile.exists() && !postMethod.equals("POST", ignoreCase = true)) partialFile.length() else 0L
        var totalLen = knownSize
        var resolvedFileName = initialFileName
        var resolvedMime = inputMimeType.orEmpty()
        val startTime = System.currentTimeMillis()
        var lastReport = 0L
        var retries = 0

        while (true) {
            if (isStopped) throw InterruptedException("Cancelled")
            try {
                val rangeHdr = if (copied > 0L && !postMethod.equals("POST", ignoreCase = true)) "bytes=$copied-" else null
                val conn = openGeneralDownloadConnection(
                    urlStr = url,
                    method = postMethod,
                    postBody = postBody,
                    postContentType = postContentType,
                    userAgent = userAgent,
                    referer = referer,
                    explicitCookies = explicitCookies,
                    isIncognito = isIncognito,
                    rangeHeader = rangeHdr
                )
                val code = conn.responseCode
                if (code == 416 && totalLen > 0L && copied == totalLen && partialFile.length() == totalLen) {
                    conn.disconnect()
                    break
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    val reason = when (code) {
                        401, 403 -> "Access denied (HTTP $code) — sign in to the website first"
                        404 -> "File not found on server (HTTP 404)"
                        405 -> "Server rejected download method (HTTP 405)"
                        410 -> "Download link expired (HTTP 410)"
                        in 500..599 -> "Server error (HTTP $code) — tap Retry"
                        else -> "Download failed (HTTP $code)"
                    }
                    if (code in 500..599 && retries < 2) {
                        retries++
                        Thread.sleep(900L * retries)
                        continue
                    }
                    throw IllegalStateException(reason)
                }

                val respFinalUrl = conn.url?.toString() ?: url
                val respDisposition = conn.getHeaderField("Content-Disposition") ?: inputContentDisposition
                val respContentType = conn.contentType?.substringBefore(';')?.trim()?.lowercase()
                if (!respContentType.isNullOrBlank() && respContentType != "application/octet-stream") {
                    resolvedMime = respContentType
                }
                resolvedFileName = resolveGeneralFileName(
                    urlStr = respFinalUrl,
                    contentDisposition = respDisposition,
                    mimeType = resolvedMime.ifBlank { inputMimeType },
                    suggestedName = initialFileName
                )
                val badge = badgeForGeneralFile(resolvedFileName, resolvedMime)

                val contentRange = conn.getHeaderField("Content-Range")
                val rangeTotal = contentRange?.substringAfterLast('/')?.toLongOrNull()
                if (rangeTotal != null && rangeTotal > 0L) {
                    totalLen = rangeTotal
                } else if (copied == 0L && conn.contentLengthLong > 0L) {
                    totalLen = conn.contentLengthLong
                }

                val appendMode = copied > 0L && code == 206
                if (copied > 0L && code != 206) {
                    copied = 0L
                }

                conn.inputStream.use { input ->
                    java.io.FileOutputStream(partialFile, appendMode).use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            if (isStopped) throw InterruptedException("Cancelled")
                            val n = input.read(buf)
                            if (n == -1) break
                            out.write(buf, 0, n)
                            copied += n
                            onBytes(copied)
                            val now = System.currentTimeMillis()
                            if (now - lastReport > 350L) {
                                lastReport = now
                                val pct = if (totalLen > 0L) ((copied * 100L) / totalLen).toInt().coerceIn(0, 99) else 0
                                val elapsedSec = ((now - startTime) / 1000.0).coerceAtLeast(0.2)
                                val speedBps = (copied / elapsedSec).toLong()
                                safeNotifyProgress("$resolvedFileName · ${if (totalLen > 0L) "$pct%" else formatSize(copied)}", pct, totalLen <= 0L)
                                setProgressAsync(
                                    workDataOf(
                                        "STATUS" to "Downloading",
                                        "PROGRESS" to pct,
                                        "TITLE" to resolvedFileName,
                                        "RES" to badge,
                                        "SIZE" to if (totalLen > 0L) "${formatSize(copied)} / ${formatSize(totalLen)}" else formatSize(copied),
                                        "DOWNLOADED_BYTES" to copied,
                                        "SPEED" to "${formatSize(speedBps)}/s",
                                        "URL" to url,
                                        "IS_GENERAL_FILE" to true,
                                        "MIME_TYPE" to resolvedMime
                                    )
                                )
                            }
                        }
                    }
                }
                conn.disconnect()
                if (totalLen > 0L && partialFile.length() < totalLen) {
                    throw IOException("Incomplete download (${formatSize(partialFile.length())} of ${formatSize(totalLen)})")
                }
                break
            } catch (e: IOException) {
                if (isStopped) throw e
                retries++
                if (retries > 3 || postMethod.equals("POST", ignoreCase = true)) {
                    throw IOException("Network interrupted while downloading $resolvedFileName — tap Retry", e)
                }
                Thread.sleep(800L * retries)
            }
        }

        if (!partialFile.exists() || partialFile.length() <= 0L) {
            return Result.failure(
                workDataOf(
                    "ERROR" to "Downloaded file was empty (0 bytes)",
                    "TITLE" to resolvedFileName,
                    "RES" to badgeForGeneralFile(resolvedFileName, resolvedMime),
                    "URL" to url,
                    "IS_GENERAL_FILE" to true
                )
            )
        }

        val finalNamed = File(workFolder, resolvedFileName)
        if (!partialFile.renameTo(finalNamed)) {
            partialFile.copyTo(finalNamed, overwrite = true)
            runCatching { partialFile.delete() }
        }
        val finalMime = mimeTypeForFile(finalNamed, resolvedMime)
        val badge = badgeForGeneralFile(resolvedFileName, finalMime)
        val (savedBytes, savedUri) = exportToPublicDownloads(finalNamed, targetFolder, finalMime)
        runCatching { workFolder.deleteRecursively() }
        val sizeLabel = formatSize(savedBytes)
        notifyDownloadComplete(resolvedFileName, sizeLabel)

        return Result.success(
            workDataOf(
                "TITLE" to resolvedFileName,
                "FILENAME" to resolvedFileName,
                "RES" to badge,
                "SIZE" to sizeLabel,
                "DOWNLOADED_BYTES" to savedBytes,
                "URI" to (savedUri ?: ""),
                "URL" to url,
                "IS_GENERAL_FILE" to true,
                "MIME_TYPE" to finalMime
            )
        )
    }

    /**
     * Runs the bundled ffmpeg binary the same way youtubedl-android does: the executable lives in
     * nativeLibraryDir (libffmpeg.so) but it needs LD_LIBRARY_PATH pointing at the extracted
     * support libs (packages/ffmpeg/usr/lib). Without that env the binary fails to start, which
     * silently left HLS downloads as raw .ts files (choppy playback). Output is drained so the
     * process can never block on a full pipe, and success == exit code 0 within the timeout.
     */
    private fun runFfmpeg(args: List<String>, timeoutSec: Long = 900L): Boolean {
        val nativeDir = applicationContext.applicationInfo.nativeLibraryDir
        val bin = File(nativeDir, "libffmpeg.so")
        if (!bin.exists()) return false
        runCatching { EngineManager.ensureInitialized(applicationContext) }
        val extractedLib = File(applicationContext.noBackupFilesDir, "youtubedl-android/packages/ffmpeg/usr/lib")
        val libPath = listOfNotNull(
            extractedLib.takeIf { it.exists() }?.absolutePath,
            nativeDir
        ).joinToString(":")
        return runCatching {
            val pb = ProcessBuilder(listOf(bin.absolutePath) + args).redirectErrorStream(true)
            pb.environment()["LD_LIBRARY_PATH"] = libPath
            pb.environment()["TMPDIR"] = applicationContext.cacheDir.absolutePath
            val proc = pb.start()
            val drain = Thread {
                runCatching {
                    val buf = ByteArray(8192)
                    val input = proc.inputStream
                    while (input.read(buf) >= 0) { /* discard */ }
                }
            }.apply { isDaemon = true; start() }
            val finished = proc.waitFor(timeoutSec, TimeUnit.SECONDS)
            if (!finished) {
                proc.destroyForcibly()
                runCatching { drain.join(1000) }
                false
            } else {
                runCatching { drain.join(2000) }
                proc.exitValue() == 0
            }
        }.getOrDefault(false)
    }

    /**
     * [FIX-MP4-FASTSTART] Merges separate video and audio streams into a single MP4 with audio and moov atom at start.
     * Prefers FFmpeg (-movflags +faststart) and falls back to Android MediaMuxer followed by a faststart remux pass.
     */
    // FIX: HLS/DASH video+audio mux seek — normalize timestamps from 0, interleave tracks for A/V sync, and guarantee moov at front even without FFmpeg
    private fun muxVideoAndAudio(videoFile: File, audioFile: File, outFile: File): Boolean {
        if (muxVideoAndAudioWithFfmpeg(videoFile, audioFile, outFile)) return true
        val muxed = muxVideoAndAudioWithMediaMuxer(videoFile, audioFile, outFile)
        if (muxed) {
            ensureMp4Faststart(outFile)
        }
        return muxed
    }

    /**
     * [FIX-MP4-FASTSTART] Rewrites MP4 container metadata with -movflags +faststart so the moov atom is placed
     * at the start of the file, preventing seek failures on concatenated fMP4 or MediaMuxer outputs.
     */
    // FIX: MP4 faststart without FFmpeg — try FFmpeg first, then fall back to pure-Kotlin moov-before-mdat atom relocator
    private fun ensureMp4Faststart(mp4File: File) {
        if (!mp4File.exists() || !mp4File.name.endsWith(".mp4", ignoreCase = true) || mp4File.length() < 1024L) return
        val tempFast = File(mp4File.parentFile ?: return, "${mp4File.nameWithoutExtension}_faststart.mp4")
        runCatching { tempFast.delete() }
        val args = listOf(
            "-nostdin", "-y", "-loglevel", "error",
            "-i", mp4File.absolutePath,
            "-c", "copy",
            "-movflags", "+faststart",
            tempFast.absolutePath
        )
        if (runFfmpeg(args) && tempFast.exists() && tempFast.length() > 1024L) {
            if (mp4File.delete()) {
                tempFast.renameTo(mp4File)
            } else {
                runCatching { tempFast.delete() }
            }
            return
        }
        runCatching { tempFast.delete() }
        relocateMoovAtomToFront(mp4File)
    }

    // FIX: Pure-Kotlin ISO BMFF faststart relocator — moves MediaMuxer's trailing moov box before mdat and shifts all stco/co64 chunk offsets
    private data class Mp4TopBox(val type: String, val offset: Long, val size: Long)

    private fun relocateMoovAtomToFront(mp4File: File): Boolean {
        val fileLen = mp4File.length()
        if (fileLen < 32L) return false
        val tempOut = File(mp4File.parentFile ?: return false, "${mp4File.nameWithoutExtension}_moov.mp4")
        return runCatching {
            val boxes = mutableListOf<Mp4TopBox>()
            RandomAccessFile(mp4File, "r").use { raf ->
                var pos = 0L
                val hdr = ByteArray(8)
                val ext = ByteArray(8)
                while (pos + 8L <= fileLen) {
                    raf.seek(pos)
                    raf.readFully(hdr)
                    val bb = ByteBuffer.wrap(hdr).order(ByteOrder.BIG_ENDIAN)
                    val rawSize = bb.int.toLong() and 0xFFFFFFFFL
                    val type = String(hdr, 4, 4, Charsets.ISO_8859_1)
                    val boxSize = when (rawSize) {
                        0L -> fileLen - pos
                        1L -> {
                            if (pos + 16L > fileLen) return@runCatching false
                            raf.readFully(ext)
                            ByteBuffer.wrap(ext).order(ByteOrder.BIG_ENDIAN).long
                        }
                        else -> rawSize
                    }
                    if (boxSize < 8L || pos + boxSize > fileLen) return@runCatching false
                    boxes.add(Mp4TopBox(type, pos, boxSize))
                    pos += boxSize
                }
            }

            val moovIdx = boxes.indexOfFirst { it.type == "moov" }
            val mdatIdx = boxes.indexOfFirst { it.type == "mdat" }
            if (moovIdx < 0 || mdatIdx < 0) return@runCatching false
            // Already faststart (moov precedes mdat)
            if (moovIdx < mdatIdx) return@runCatching true

            val moovBox = boxes[moovIdx]
            // Guard memory on unusually huge moov atoms (>32 MB)
            if (moovBox.size > 32L * 1024L * 1024L) return@runCatching false

            val moovBytes = ByteArray(moovBox.size.toInt())
            RandomAccessFile(mp4File, "r").use { raf ->
                raf.seek(moovBox.offset)
                raf.readFully(moovBytes)
            }

            // Do not blindly shift fragmented MP4s (mvex); those must be remuxed into a standard MP4 first
            if (containsMp4Box(moovBytes, 8, moovBytes.size, "mvex")) {
                return@runCatching false
            }

            // Patch every stco / co64 chunk offset inside moov by +moovBox.size
            val patchedOk = patchMoovChunkOffsets(moovBytes, 8, moovBytes.size, moovBox.size)
            if (!patchedOk) return@runCatching false

            runCatching { tempOut.delete() }
            RandomAccessFile(mp4File, "r").use { src ->
                tempOut.outputStream().buffered(128 * 1024).use { dst ->
                    val copyBuf = ByteArray(64 * 1024)
                    fun copyBox(box: Mp4TopBox) {
                        src.seek(box.offset)
                        var remaining = box.size
                        while (remaining > 0L) {
                            val toRead = minOf(remaining, copyBuf.size.toLong()).toInt()
                            val n = src.read(copyBuf, 0, toRead)
                            if (n <= 0) throw IOException("Unexpected EOF copying ${box.type}")
                            dst.write(copyBuf, 0, n)
                            remaining -= n.toLong()
                        }
                    }

                    // Write all boxes before the first mdat (typically ftyp)
                    for (i in 0 until mdatIdx) {
                        copyBox(boxes[i])
                    }
                    // Write patched moov immediately before mdat
                    dst.write(moovBytes)
                    // Write mdat and any trailing boxes except the original moov
                    for (i in mdatIdx until boxes.size) {
                        if (i != moovIdx) copyBox(boxes[i])
                    }
                }
            }

            if (tempOut.length() != fileLen) {
                runCatching { tempOut.delete() }
                return@runCatching false
            }
            if (mp4File.delete() && tempOut.renameTo(mp4File)) {
                true
            } else {
                runCatching { tempOut.delete() }
                false
            }
        }.getOrElse {
            runCatching { tempOut.delete() }
            false
        }
    }

    private fun containsMp4Box(data: ByteArray, start: Int, end: Int, targetType: String): Boolean {
        var pos = start
        while (pos + 8 <= end) {
            val rawSize = ByteBuffer.wrap(data, pos, 4).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xFFFFFFFFL
            val type = String(data, pos + 4, 4, Charsets.ISO_8859_1)
            val headerLen = if (rawSize == 1L) 16 else 8
            val boxSize = when (rawSize) {
                0L -> (end - pos).toLong()
                1L -> if (pos + 16 <= end) ByteBuffer.wrap(data, pos + 8, 8).order(ByteOrder.BIG_ENDIAN).long else return false
                else -> rawSize
            }
            if (boxSize < headerLen || pos + boxSize > end) return false
            if (type == targetType) return true
            pos += boxSize.toInt()
        }
        return false
    }

    private fun patchMoovChunkOffsets(data: ByteArray, start: Int, end: Int, delta: Long): Boolean {
        val containerTypes = setOf("moov", "trak", "mdia", "minf", "stbl", "edts", "dinf", "udta")
        var pos = start
        while (pos + 8 <= end) {
            val rawSize = ByteBuffer.wrap(data, pos, 4).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xFFFFFFFFL
            val type = String(data, pos + 4, 4, Charsets.ISO_8859_1)
            val headerLen = if (rawSize == 1L) 16 else 8
            val boxSize = when (rawSize) {
                0L -> (end - pos).toLong()
                1L -> if (pos + 16 <= end) ByteBuffer.wrap(data, pos + 8, 8).order(ByteOrder.BIG_ENDIAN).long else return false
                else -> rawSize
            }
            if (boxSize < headerLen || pos + boxSize > end) return false
            val boxEnd = pos + boxSize.toInt()
            val payloadStart = pos + headerLen

            when {
                type == "stco" -> {
                    if (payloadStart + 8 > boxEnd) return false
                    val entryCount = ByteBuffer.wrap(data, payloadStart + 4, 4).order(ByteOrder.BIG_ENDIAN).int
                    if (entryCount < 0 || payloadStart + 8L + entryCount * 4L > boxEnd) return false
                    for (i in 0 until entryCount) {
                        val offPos = payloadStart + 8 + i * 4
                        val oldOff = ByteBuffer.wrap(data, offPos, 4).order(ByteOrder.BIG_ENDIAN).int.toLong() and 0xFFFFFFFFL
                        val newOff = oldOff + delta
                        if (newOff > 0xFFFFFFFFL) return false
                        ByteBuffer.wrap(data, offPos, 4).order(ByteOrder.BIG_ENDIAN).putInt(newOff.toInt())
                    }
                }
                type == "co64" -> {
                    if (payloadStart + 8 > boxEnd) return false
                    val entryCount = ByteBuffer.wrap(data, payloadStart + 4, 4).order(ByteOrder.BIG_ENDIAN).int
                    if (entryCount < 0 || payloadStart + 8L + entryCount * 8L > boxEnd) return false
                    for (i in 0 until entryCount) {
                        val offPos = payloadStart + 8 + i * 8
                        val oldOff = ByteBuffer.wrap(data, offPos, 8).order(ByteOrder.BIG_ENDIAN).long
                        ByteBuffer.wrap(data, offPos, 8).order(ByteOrder.BIG_ENDIAN).putLong(oldOff + delta)
                    }
                }
                type in containerTypes -> {
                    if (!patchMoovChunkOffsets(data, payloadStart, boxEnd, delta)) return false
                }
                type == "meta" && payloadStart + 4 < boxEnd -> {
                    // FullBox meta has 4 bytes version/flags before child boxes
                    patchMoovChunkOffsets(data, payloadStart + 4, boxEnd, delta)
                }
            }
            pos = boxEnd
        }
        return true
    }

    // FIX: Interleaved MediaMuxer muxing — normalizes timestamps to start at 0, enforces strictly monotonic PTS, and interleaves video & audio to keep tracks in sync
    private fun muxVideoAndAudioWithMediaMuxer(videoFile: File, audioFile: File, outFile: File): Boolean {
        var videoExtractor: MediaExtractor? = null
        var audioExtractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        return runCatching {
            runCatching { outFile.delete() }
            videoExtractor = MediaExtractor().apply { setDataSource(videoFile.absolutePath) }
            audioExtractor = MediaExtractor().apply { setDataSource(audioFile.absolutePath) }

            var videoTrackSrc = -1
            var videoFormat: MediaFormat? = null
            for (i in 0 until videoExtractor!!.trackCount) {
                val fmt = videoExtractor!!.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/")) {
                    videoTrackSrc = i
                    videoFormat = fmt
                    break
                }
            }

            var audioTrackSrc = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until audioExtractor!!.trackCount) {
                val fmt = audioExtractor!!.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackSrc = i
                    audioFormat = fmt
                    break
                }
            }

            val vFmt = videoFormat
            val aFmt = audioFormat
            if (videoTrackSrc < 0 || audioTrackSrc < 0 || vFmt == null || aFmt == null) {
                return@runCatching false
            }

            videoExtractor!!.selectTrack(videoTrackSrc)
            audioExtractor!!.selectTrack(audioTrackSrc)

            val firstVideoPts = videoExtractor!!.sampleTime.takeIf { it >= 0L } ?: 0L
            val firstAudioPts = audioExtractor!!.sampleTime.takeIf { it >= 0L } ?: 0L
            // Preserve true A/V sync offset when tracks share a timeline (within 5s); otherwise align both starts to 0
            val shareTimeline = kotlin.math.abs(firstVideoPts - firstAudioPts) <= 5_000_000L
            val videoBasePts = if (shareTimeline) minOf(firstVideoPts, firstAudioPts) else firstVideoPts
            val audioBasePts = if (shareTimeline) minOf(firstVideoPts, firstAudioPts) else firstAudioPts

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            if (vFmt.containsKey(MediaFormat.KEY_ROTATION)) {
                runCatching { muxer!!.setOrientationHint(vFmt.getInteger(MediaFormat.KEY_ROTATION)) }
            }
            val muxVideoTrack = muxer!!.addTrack(vFmt)
            val muxAudioTrack = muxer!!.addTrack(aFmt)
            muxer!!.start()

            val maxBufSize = maxOf(
                if (vFmt.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) vFmt.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0,
                if (aFmt.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) aFmt.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE) else 0,
                1024 * 1024
            ).coerceAtLeast(1024 * 1024)
            val buffer = ByteBuffer.allocate(maxBufSize)
            val info = MediaCodec.BufferInfo()

            var videoDone = false
            var audioDone = false
            var lastVideoPts = -1L
            var lastAudioPts = -1L
            var writtenVideo = 0
            var writtenAudio = 0

            fun normalizePts(rawPts: Long, basePts: Long, lastPts: Long): Long {
                val shifted = (rawPts - basePts).coerceAtLeast(0L)
                return if (lastPts < 0L) shifted else maxOf(shifted, lastPts + 1L)
            }

            fun mapFlags(extractorFlags: Int): Int {
                var flags = 0
                if ((extractorFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                    flags = flags or MediaCodec.BUFFER_FLAG_KEY_FRAME
                }
                return flags
            }

            // Interleave samples in presentation-time order for smooth local and external player seeking
            while (!videoDone || !audioDone) {
                val rawV = if (!videoDone) videoExtractor!!.sampleTime else Long.MAX_VALUE
                val rawA = if (!audioDone) audioExtractor!!.sampleTime else Long.MAX_VALUE
                if (rawV < 0L) {
                    videoDone = true
                    continue
                }
                if (rawA < 0L) {
                    audioDone = true
                    continue
                }

                val nextV = if (!videoDone) (rawV - videoBasePts).coerceAtLeast(0L) else Long.MAX_VALUE
                val nextA = if (!audioDone) (rawA - audioBasePts).coerceAtLeast(0L) else Long.MAX_VALUE

                if (!videoDone && (audioDone || nextV <= nextA)) {
                    buffer.clear()
                    val sampleSize = videoExtractor!!.readSampleData(buffer, 0)
                    if (sampleSize < 0) {
                        videoDone = true
                    } else {
                        val pts = normalizePts(rawV, videoBasePts, lastVideoPts)
                        lastVideoPts = pts
                        info.set(0, sampleSize, pts, mapFlags(videoExtractor!!.sampleFlags))
                        muxer!!.writeSampleData(muxVideoTrack, buffer, info)
                        writtenVideo++
                        if (!videoExtractor!!.advance()) videoDone = true
                    }
                } else if (!audioDone) {
                    buffer.clear()
                    val sampleSize = audioExtractor!!.readSampleData(buffer, 0)
                    if (sampleSize < 0) {
                        audioDone = true
                    } else {
                        val pts = normalizePts(rawA, audioBasePts, lastAudioPts)
                        lastAudioPts = pts
                        info.set(0, sampleSize, pts, mapFlags(audioExtractor!!.sampleFlags))
                        muxer!!.writeSampleData(muxAudioTrack, buffer, info)
                        writtenAudio++
                        if (!audioExtractor!!.advance()) audioDone = true
                    }
                }
            }

            muxer!!.stop()
            writtenVideo > 0 && writtenAudio > 0 && outFile.exists() && outFile.length() > 1024L
        }.getOrElse {
            runCatching { outFile.delete() }
            false
        }.also {
            runCatching { muxer?.release() }
            runCatching { videoExtractor?.release() }
            runCatching { audioExtractor?.release() }
        }
    }

    // FIX: Pure-Android TS/fMP4 -> seekable MP4 remuxer fallback when FFmpeg is unavailable (Play build)
    private fun remuxSingleToSeekableMp4WithMediaMuxer(sourceFile: File, outFile: File): Boolean {
        var extractor: MediaExtractor? = null
        var muxer: MediaMuxer? = null
        return runCatching {
            runCatching { outFile.delete() }
            extractor = MediaExtractor().apply { setDataSource(sourceFile.absolutePath) }
            val trackCount = extractor!!.trackCount
            if (trackCount <= 0) return@runCatching false

            val trackMap = LinkedHashMap<Int, Int>()
            var maxBufSize = 1024 * 1024
            var orientationHint = 0
            var hasVideoOrAudio = false

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            for (i in 0 until trackCount) {
                val fmt = extractor!!.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("video/") || mime.startsWith("audio/")) {
                    hasVideoOrAudio = true
                    if (mime.startsWith("video/") && fmt.containsKey(MediaFormat.KEY_ROTATION)) {
                        runCatching { orientationHint = fmt.getInteger(MediaFormat.KEY_ROTATION) }
                    }
                    if (fmt.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                        maxBufSize = maxOf(maxBufSize, fmt.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
                    }
                    val dstIdx = muxer!!.addTrack(fmt)
                    trackMap[i] = dstIdx
                    extractor!!.selectTrack(i)
                }
            }
            if (!hasVideoOrAudio || trackMap.isEmpty()) return@runCatching false
            if (orientationHint != 0) runCatching { muxer!!.setOrientationHint(orientationHint) }
            muxer!!.start()

            val buffer = ByteBuffer.allocate(maxBufSize.coerceAtLeast(1024 * 1024))
            val info = MediaCodec.BufferInfo()
            var sharedBasePts = -1L
            val lastPtsByTrack = HashMap<Int, Long>()
            var samplesWritten = 0

            while (true) {
                val srcTrack = extractor!!.sampleTrackIndex
                if (srcTrack < 0) break
                val dstTrack = trackMap[srcTrack]
                if (dstTrack == null) {
                    if (!extractor!!.advance()) break
                    continue
                }
                buffer.clear()
                val sampleSize = extractor!!.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                val rawPts = extractor!!.sampleTime
                if (rawPts >= 0L) {
                    if (sharedBasePts < 0L) sharedBasePts = rawPts
                    val prev = lastPtsByTrack[dstTrack]
                    val normalized = (rawPts - sharedBasePts).coerceAtLeast(0L)
                    val safePts = if (prev == null) normalized else maxOf(normalized, prev + 1L)
                    lastPtsByTrack[dstTrack] = safePts
                    val flags = if ((extractor!!.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                        MediaCodec.BUFFER_FLAG_KEY_FRAME
                    } else 0
                    info.set(0, sampleSize, safePts, flags)
                    muxer!!.writeSampleData(dstTrack, buffer, info)
                    samplesWritten++
                }
                if (!extractor!!.advance()) break
            }

            muxer!!.stop()
            val ok = samplesWritten > 0 && outFile.exists() && outFile.length() > 1024L
            if (ok) ensureMp4Faststart(outFile)
            ok
        }.getOrElse {
            runCatching { outFile.delete() }
            false
        }.also {
            runCatching { muxer?.release() }
            runCatching { extractor?.release() }
        }
    }

    // FIX: HLS fMP4 segment-by-segment remuxer — avoids concatenating fragmented moof boxes into unseekable MP4s when FFmpeg is absent
    private fun remuxSegmentedHlsToSeekableMp4(
        initBytes: ByteArray?,
        segmentFiles: List<File>,
        workFolder: File,
        outFile: File
    ): Boolean {
        if (segmentFiles.isEmpty()) return false
        var muxer: MediaMuxer? = null
        val scratchSeg = File(workFolder, "remux_seg_tmp.${if (initBytes != null) "mp4" else "ts"}")
        return runCatching {
            runCatching { outFile.delete() }
            var muxerStarted = false
            val dstTrackByMimePrefix = LinkedHashMap<String, Int>()
            val trackCursorUs = HashMap<Int, Long>()
            var buffer = ByteBuffer.allocate(1024 * 1024)
            val info = MediaCodec.BufferInfo()
            var totalSamples = 0

            for (seg in segmentFiles) {
                if (isStopped) throw InterruptedException("Cancelled")
                scratchSeg.outputStream().buffered(64 * 1024).use { out ->
                    if (initBytes != null) out.write(initBytes)
                    seg.inputStream().use { it.copyTo(out, 64 * 1024) }
                }

                var extractor: MediaExtractor? = null
                try {
                    extractor = MediaExtractor().apply { setDataSource(scratchSeg.absolutePath) }
                    val srcToDst = HashMap<Int, Int>()
                    if (!muxerStarted) {
                        muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                        var orientationHint = 0
                        for (i in 0 until extractor.trackCount) {
                            val fmt = extractor.getTrackFormat(i)
                            val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                            val kind = when {
                                mime.startsWith("video/") -> "video"
                                mime.startsWith("audio/") -> "audio"
                                else -> null
                            } ?: continue
                            if (kind in dstTrackByMimePrefix) continue
                            if (kind == "video" && fmt.containsKey(MediaFormat.KEY_ROTATION)) {
                                runCatching { orientationHint = fmt.getInteger(MediaFormat.KEY_ROTATION) }
                            }
                            if (fmt.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                                val req = fmt.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
                                if (req > buffer.capacity()) buffer = ByteBuffer.allocate(req)
                            }
                            val dstIdx = muxer!!.addTrack(fmt)
                            dstTrackByMimePrefix[kind] = dstIdx
                            srcToDst[i] = dstIdx
                            extractor.selectTrack(i)
                        }
                        if (dstTrackByMimePrefix.isEmpty()) return@runCatching false
                        if (orientationHint != 0) runCatching { muxer!!.setOrientationHint(orientationHint) }
                        muxer!!.start()
                        muxerStarted = true
                    } else {
                        for (i in 0 until extractor.trackCount) {
                            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME).orEmpty()
                            val kind = when {
                                mime.startsWith("video/") -> "video"
                                mime.startsWith("audio/") -> "audio"
                                else -> null
                            } ?: continue
                            val dstIdx = dstTrackByMimePrefix[kind] ?: continue
                            srcToDst[i] = dstIdx
                            extractor.selectTrack(i)
                        }
                    }

                    // Normalize each segment's timestamps relative to its own start and stitch monotonically onto the cumulative timeline
                    var segBasePts = -1L
                    val segMaxDeltaByTrack = HashMap<Int, Long>()
                    val segLastRawByTrack = HashMap<Int, Long>()
                    val segLastStepByTrack = HashMap<Int, Long>()
                    val segStartCursor = HashMap(trackCursorUs)

                    while (true) {
                        val srcTrack = extractor.sampleTrackIndex
                        if (srcTrack < 0) break
                        val dstTrack = srcToDst[srcTrack]
                        if (dstTrack == null) {
                            if (!extractor.advance()) break
                            continue
                        }
                        buffer.clear()
                        val sampleSize = extractor.readSampleData(buffer, 0)
                        if (sampleSize < 0) break
                        val rawPts = extractor.sampleTime
                        if (rawPts >= 0L) {
                            if (segBasePts < 0L) segBasePts = rawPts
                            val prevRaw = segLastRawByTrack[dstTrack]
                            if (prevRaw != null && rawPts > prevRaw) {
                                segLastStepByTrack[dstTrack] = (rawPts - prevRaw).coerceIn(1_000L, 100_000L)
                            }
                            segLastRawByTrack[dstTrack] = rawPts

                            val relUs = (rawPts - segBasePts).coerceAtLeast(0L)
                            val baseCursor = segStartCursor[dstTrack] ?: 0L
                            val prevWritten = trackCursorUs[dstTrack]
                            val candidatePts = baseCursor + relUs
                            val safePts = if (prevWritten == null) candidatePts else maxOf(candidatePts, prevWritten + 1L)
                            trackCursorUs[dstTrack] = safePts
                            segMaxDeltaByTrack[dstTrack] = maxOf(segMaxDeltaByTrack[dstTrack] ?: 0L, relUs)

                            val flags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                                MediaCodec.BUFFER_FLAG_KEY_FRAME
                            } else 0
                            info.set(0, sampleSize, safePts, flags)
                            muxer!!.writeSampleData(dstTrack, buffer, info)
                            totalSamples++
                        }
                        if (!extractor.advance()) break
                    }

                    // Advance each track's next-segment start cursor by one frame duration so segments never overlap
                    for ((dstTrack, lastPts) in trackCursorUs) {
                        val stepUs = segLastStepByTrack[dstTrack] ?: 33_333L
                        trackCursorUs[dstTrack] = lastPts + stepUs
                    }
                } finally {
                    runCatching { extractor?.release() }
                }
            }

            if (!muxerStarted || totalSamples == 0) return@runCatching false
            muxer!!.stop()
            val ok = outFile.exists() && outFile.length() > 1024L
            if (ok) ensureMp4Faststart(outFile)
            ok
        }.getOrElse {
            runCatching { outFile.delete() }
            false
        }.also {
            runCatching { scratchSeg.delete() }
            runCatching { muxer?.release() }
        }
    }

    private fun muxVideoAndAudioWithFfmpeg(videoFile: File, audioFile: File, outFile: File): Boolean {
        val base = listOf("-nostdin", "-y", "-loglevel", "error", "-fflags", "+genpts+discardcorrupt", "-i", videoFile.absolutePath, "-i", audioFile.absolutePath, "-map", "0:v:0", "-map", "1:a:0")
        val tails = listOf(
            listOf("-c", "copy", "-avoid_negative_ts", "make_zero", "-movflags", "+faststart", outFile.absolutePath),
            listOf("-c:v", "copy", "-c:a", "aac", "-b:a", "192k", "-avoid_negative_ts", "make_zero", "-movflags", "+faststart", outFile.absolutePath)
        )
        for (tail in tails) {
            runCatching { outFile.delete() }
            if (runFfmpeg(base + tail) && outFile.exists() && outFile.length() > 1024L) return true
        }
        runCatching { outFile.delete() }
        return false
    }

    /** Lossless TS -> MP4 remux with regenerated timestamps so playback is smooth and seekable. */
    private fun remuxTsToMp4(tsFile: File, outFile: File): Boolean {
        val base = listOf("-nostdin", "-y", "-loglevel", "error", "-fflags", "+genpts+discardcorrupt", "-i", tsFile.absolutePath, "-map", "0:v?", "-map", "0:a?", "-sn", "-dn")
        val common = listOf("-avoid_negative_ts", "make_zero", "-movflags", "+faststart", outFile.absolutePath)
        val tails = listOf(
            listOf("-c", "copy", "-bsf:a", "aac_adtstoasc") + common,
            listOf("-c", "copy") + common,
            listOf("-c:v", "copy", "-c:a", "aac", "-b:a", "192k") + common
        )
        for (tail in tails) {
            runCatching { outFile.delete() }
            if (runFfmpeg(base + tail) && outFile.exists() && outFile.length() > 1024L) return true
        }
        runCatching { outFile.delete() }
        return false
    }

    private suspend fun downloadHlsNative(
        masterOrMediaUrl: String,
        explicitAudioUrl: String?,
        workFolder: File,
        cleanBase: String,
        resLabel: String,
        maxHeight: Int,
        displayTitle: String,
        userAgent: String,
        referer: String,
        knownSize: Long,
        onBytes: (Long) -> Unit
    ): File? = coroutineScope {
        fun fetchText(targetUrl: String): Pair<String, String> {
            val conn = openFollowingRedirects(targetUrl, "GET", userAgent, referer, null, 25000, 30000)
            if (conn.responseCode !in 200..299) {
                val code = conn.responseCode
                conn.disconnect()
                throw IllegalStateException("HTTP $code")
            }
            val finalUrl = conn.url?.toString() ?: targetUrl
            val body = conn.inputStream.bufferedReader().readText()
            conn.disconnect()
            return finalUrl to body
        }

        fun fetchBytes(targetUrl: String): ByteArray {
            var lastErr: Exception? = null
            val backoffs = longArrayOf(500L, 1200L, 2500L, 4000L, 5000L)
            for (attempt in 0..4) {
                if (isStopped) throw InterruptedException("Cancelled")
                try {
                    val conn = openFollowingRedirects(targetUrl, "GET", userAgent, referer, null, 25000, 35000)
                    if (conn.responseCode !in 200..299) {
                        val code = conn.responseCode
                        conn.disconnect()
                        throw IllegalStateException("HTTP $code")
                    }
                    val bytes = conn.inputStream.use { it.readBytes() }
                    conn.disconnect()
                    return bytes
                } catch (e: Exception) {
                    lastErr = e
                    if (attempt < 4) Thread.sleep(backoffs[attempt])
                }
            }
            throw (lastErr ?: IllegalStateException("Segment failed"))
        }

        var companionAudioUrl = explicitAudioUrl
        var (playlistUrl, playlistBody) = fetchText(masterOrMediaUrl)
        if ("#EXT-X-STREAM-INF" in playlistBody) {
            val base = URL(playlistUrl)
            val lines = playlistBody.lines().map { it.trim() }
            val audioGroupMap = mutableMapOf<String, String>()
            var defaultAudioUri: String? = null
            for (line in lines) {
                if (line.startsWith("#EXT-X-MEDIA:") && line.contains("TYPE=AUDIO", ignoreCase = true)) {
                    val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                    val gid = Regex("GROUP-ID=\"([^\"]+)\"").find(line)?.groupValues?.get(1).orEmpty()
                    val isDef = line.contains("DEFAULT=YES", ignoreCase = true)
                    if (!uri.isNullOrBlank()) {
                        val abs = URL(base, uri).toString()
                        if (gid.isNotEmpty() && (isDef || gid !in audioGroupMap)) audioGroupMap[gid] = abs
                        if (defaultAudioUri == null || isDef) defaultAudioUri = abs
                    }
                }
            }
            val candidates = mutableListOf<Triple<Int, String, String?>>()
            for (i in lines.indices) {
                if (lines[i].startsWith("#EXT-X-STREAM-INF:")) {
                    val next = lines.getOrNull(i + 1) ?: continue
                    if (next.isBlank() || next.startsWith("#")) continue
                    val h = Regex("RESOLUTION=\\d+x(\\d+)", RegexOption.IGNORE_CASE)
                        .find(lines[i])?.groupValues?.get(1)?.toIntOrNull() ?: 1080
                    val gid = Regex("AUDIO=\"([^\"]+)\"").find(lines[i])?.groupValues?.get(1).orEmpty()
                    val matchedAud = audioGroupMap[gid] ?: defaultAudioUri
                    candidates.add(Triple(h, URL(base, next).toString(), matchedAud))
                }
            }
            if (candidates.isNotEmpty()) {
                val chosen = if (maxHeight >= 9999) {
                    candidates.maxByOrNull { it.first }!!
                } else {
                    candidates.filter { it.first <= maxHeight }.maxByOrNull { it.first }
                        ?: candidates.minByOrNull { it.first }!!
                }
                if (companionAudioUrl.isNullOrBlank()) companionAudioUrl = chosen.third
                val fetched = fetchText(chosen.second)
                playlistUrl = fetched.first
                playlistBody = fetched.second
            }
        }

        if ("#EXTINF:" !in playlistBody) return@coroutineScope null
        val mediaBase = URL(playlistUrl)
        val lines = playlistBody.lines().map { it.trim() }

        var aesKeyBytes: ByteArray? = null
        var keyIv: ByteArray? = null
        var initMapUrl: String? = null
        val segmentUrls = mutableListOf<String>()

        for (line in lines) {
            if (line.startsWith("#EXT-X-KEY:")) {
                val method = Regex("METHOD=([^,]+)").find(line)?.groupValues?.get(1)?.uppercase()
                val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                if (method == "AES-128" && !uri.isNullOrBlank()) {
                    aesKeyBytes = fetchBytes(URL(mediaBase, uri).toString())
                    val ivHex = Regex("IV=0x([0-9a-fA-F]+)").find(line)?.groupValues?.get(1)
                    if (ivHex != null) {
                        val padded = ivHex.padStart(32, '0').takeLast(32)
                        keyIv = ByteArray(16) { i -> padded.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
                    }
                } else if (method == "NONE") {
                    aesKeyBytes = null
                }
            } else if (line.startsWith("#EXT-X-MAP:")) {
                val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                if (!uri.isNullOrBlank()) initMapUrl = URL(mediaBase, uri).toString()
            } else if (line.isNotEmpty() && !line.startsWith("#")) {
                segmentUrls.add(URL(mediaBase, line).toString())
            }
        }

        if (segmentUrls.isEmpty()) return@coroutineScope null

        val segDir = File(workFolder, "segments").apply { mkdirs() }
        val initBytes = initMapUrl?.let { fetchBytes(it) }
        val totalCount = segmentUrls.size
        val doneCount = AtomicInteger(0)
        val totalBytesDownloaded = AtomicLong(initBytes?.size?.toLong() ?: 0L)
        val startTime = System.currentTimeMillis()
        val lastReport = AtomicLong(0L)
        val estText = formatSize(knownSize)

        val sem = kotlinx.coroutines.sync.Semaphore(4)
        val segmentFiles = segmentUrls.mapIndexed { idx, segUrl ->
            async(Dispatchers.IO) {
                sem.acquire()
                try {
                    if (isStopped) throw InterruptedException("Cancelled")
                    val f = File(segDir, String.format("%06d.seg", idx))
                    val dataSize: Long
                    if (f.exists() && f.length() > 0L) {
                        dataSize = f.length()
                    } else {
                        var data = fetchBytes(segUrl)
                        val key = aesKeyBytes
                        if (key != null && key.size == 16) {
                            val iv = keyIv ?: ByteArray(16).also { arr ->
                                arr[14] = ((idx shr 8) and 0xFF).toByte()
                                arr[15] = (idx and 0xFF).toByte()
                            }
                            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
                            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
                            data = cipher.doFinal(data)
                        }
                        f.writeBytes(data)
                        dataSize = data.size.toLong()
                    }

                    val finished = doneCount.incrementAndGet()
                    val bytesNow = totalBytesDownloaded.addAndGet(dataSize)
                    onBytes(bytesNow)
                    val now = System.currentTimeMillis()
                    val prev = lastReport.get()
                    if (now - prev > 350L && lastReport.compareAndSet(prev, now)) {
                        val pct = ((finished * 95L) / totalCount).toInt().coerceIn(1, 95)
                        val elapsed = ((now - startTime) / 1000.0).coerceAtLeast(0.2)
                        val speedBps = (bytesNow / elapsed).toLong()
                        val sizeStr = if (estText.isNotEmpty()) "${formatSize(bytesNow)} / ~$estText" else formatSize(bytesNow)
                        safeNotifyProgress("$displayTitle · $pct%", pct, false)
                        setProgressAsync(
                            workDataOf(
                                "STATUS" to "Downloading",
                                "PROGRESS" to pct,
                                "TITLE" to displayTitle,
                                "RES" to resLabel,
                                "SIZE" to sizeStr,
                                "DOWNLOADED_BYTES" to bytesNow,
                                "SPEED" to "${formatSize(speedBps)}/s",
                                "URL" to masterOrMediaUrl
                            )
                        )
                    }
                    f
                } finally {
                    sem.release()
                }
            }
        }.awaitAll()

        val isFmp4 = initBytes != null
        val rawMerged = File(workFolder, if (isFmp4) "merged.mp4" else "merged.ts")
        rawMerged.outputStream().buffered(128 * 1024).use { out ->
            if (initBytes != null) out.write(initBytes)
            for (seg in segmentFiles) {
                seg.inputStream().use { it.copyTo(out, 64 * 1024) }
            }
        }

        val finalMp4 = VaultStorageManager.resolveUniqueFile(workFolder, "$cleanBase [$resLabel].mp4")

        // If a companion #EXT-X-MEDIA audio playlist exists, download its segments and mux video + audio cleanly!
        var companionAudioFile: File? = null
        val audSegDir = File(workFolder, "audio_segments")
        var audInitBytes: ByteArray? = null
        val audSegFiles = mutableListOf<File>()
        if (!companionAudioUrl.isNullOrBlank() && companionAudioUrl != playlistUrl) {
            runCatching {
                val (audPlUrl, audPlBody) = fetchText(companionAudioUrl)
                if ("#EXTINF:" in audPlBody) {
                    val audBase = URL(audPlUrl)
                    val audSegUrls = mutableListOf<String>()
                    for (aline in audPlBody.lines().map { it.trim() }) {
                        if (aline.startsWith("#EXT-X-MAP:")) {
                            Regex("URI=\"([^\"]+)\"").find(aline)?.groupValues?.get(1)?.let {
                                audInitBytes = fetchBytes(URL(audBase, it).toString())
                            }
                        } else if (aline.isNotEmpty() && !aline.startsWith("#")) {
                            audSegUrls.add(URL(audBase, aline).toString())
                        }
                    }
                    if (audSegUrls.isNotEmpty()) {
                        audSegDir.mkdirs()
                        val aOut = File(workFolder, "merged_audio.m4a")
                        aOut.outputStream().buffered(64 * 1024).use { out ->
                            if (audInitBytes != null) out.write(audInitBytes)
                            audSegUrls.forEachIndexed { idx, aUrl ->
                                val bytes = fetchBytes(aUrl)
                                val sf = File(audSegDir, String.format("%06d.aseg", idx))
                                sf.writeBytes(bytes)
                                audSegFiles.add(sf)
                                out.write(bytes)
                            }
                        }
                        if (aOut.length() > 1024L) companionAudioFile = aOut
                    }
                } else {
                    val aOut = File(workFolder, "merged_audio.m4a")
                    val bytes = fetchBytes(companionAudioUrl)
                    aOut.writeBytes(bytes)
                    if (aOut.length() > 1024L) companionAudioFile = aOut
                }
            }
        }

        // FIX: HLS saved video seek — always remux segmented HLS (fMP4 or TS) into a standard seekable MP4 with timestamps starting at 0 and moov at front; never rename raw concatenated fMP4 directly to .mp4
        try {
            if (companionAudioFile != null && companionAudioFile!!.exists()) {
                // If FFmpeg is unavailable and inputs are segmented fMP4, remux each stream into continuous MP4 first so MediaMuxer sees full duration
                var muxVideoSrc = rawMerged
                var muxAudioSrc = companionAudioFile!!
                val preRemuxedVideo = File(workFolder, "pre_video_track.mp4")
                val preRemuxedAudio = File(workFolder, "pre_audio_track.mp4")

                if (muxVideoAndAudioWithFfmpeg(rawMerged, companionAudioFile!!, finalMp4)) {
                    rawMerged.delete()
                    companionAudioFile?.delete()
                    return@coroutineScope finalMp4
                }
                if (isFmp4 && remuxSegmentedHlsToSeekableMp4(initBytes, segmentFiles, workFolder, preRemuxedVideo)) {
                    muxVideoSrc = preRemuxedVideo
                }
                if (audInitBytes != null && audSegFiles.isNotEmpty() &&
                    remuxSegmentedHlsToSeekableMp4(audInitBytes, audSegFiles, workFolder, preRemuxedAudio)
                ) {
                    muxAudioSrc = preRemuxedAudio
                }
                if (muxVideoAndAudioWithMediaMuxer(muxVideoSrc, muxAudioSrc, finalMp4)) {
                    ensureMp4Faststart(finalMp4)
                    runCatching { preRemuxedVideo.delete() }
                    runCatching { preRemuxedAudio.delete() }
                    rawMerged.delete()
                    companionAudioFile?.delete()
                    return@coroutineScope finalMp4
                }
                runCatching { preRemuxedVideo.delete() }
                runCatching { preRemuxedAudio.delete() }
            }

            if (isFmp4) {
                // [FIX-MP4-FASTSTART] Remux concatenated fMP4 segments with -movflags +faststart to rebuild a clean seek table
                if (remuxTsToMp4(rawMerged, finalMp4)) {
                    rawMerged.delete()
                    return@coroutineScope finalMp4
                }
                // Pure-Android MediaMuxer remux across segments so Play build produces a true seekable MP4 with moov at front
                if (remuxSegmentedHlsToSeekableMp4(initBytes, segmentFiles, workFolder, finalMp4)) {
                    rawMerged.delete()
                    return@coroutineScope finalMp4
                }
                if (remuxSingleToSeekableMp4WithMediaMuxer(rawMerged, finalMp4)) {
                    rawMerged.delete()
                    return@coroutineScope finalMp4
                }
                rawMerged.renameTo(finalMp4)
                ensureMp4Faststart(finalMp4)
                return@coroutineScope finalMp4
            }

            // Lossless remux (.ts -> .mp4): regenerates timestamps so the file plays smoothly and can be seeked
            if (remuxTsToMp4(rawMerged, finalMp4)) {
                rawMerged.delete()
                return@coroutineScope finalMp4
            }
            // Pure-Android TS -> MP4 remux fallback when FFmpeg is absent
            if (remuxSingleToSeekableMp4WithMediaMuxer(rawMerged, finalMp4)) {
                rawMerged.delete()
                return@coroutineScope finalMp4
            }
            if (remuxSegmentedHlsToSeekableMp4(null, segmentFiles, workFolder, finalMp4)) {
                rawMerged.delete()
                return@coroutineScope finalMp4
            }

            val fallbackTs = VaultStorageManager.resolveUniqueFile(workFolder, "$cleanBase [$resLabel].ts")
            rawMerged.renameTo(fallbackTs)
            fallbackTs
        } finally {
            runCatching { segDir.deleteRecursively() }
            runCatching { audSegDir.deleteRecursively() }
        }
    }

    // FIX: Direct MP4 Range chunk integrity — enforce HTTP 206 + Content-Range offset match, clamp writes to chunk bounds, verify every chunk & final file size, and fall back to single-stream if server ignores Range
    private class RangeIgnoredException : IOException("Server ignored Range header")

    private suspend fun downloadDirectResilient(
        targetUrl: String,
        outFile: File,
        displayTitle: String,
        resLabel: String,
        userAgent: String,
        referer: String,
        onBytes: (Long) -> Unit
    ): Boolean = coroutineScope {
        val head = openFollowingRedirects(targetUrl, "HEAD", userAgent, referer, null, 15000, 15000)
        val totalLen = head.contentLengthLong
        val acceptRanges = head.getHeaderField("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
        val resolvedDirect = head.url?.toString() ?: targetUrl
        head.disconnect()

        val sizeText = formatSize(totalLen)
        var tryMultiThread = acceptRanges && totalLen >= 2L * 1024L * 1024L

        if (tryMultiThread) {
            val stateFile = File(outFile.parentFile, "${outFile.name}.state")
            val threads = 4
            val chunkSize = totalLen / threads
            val chunkWrittenArr = LongArray(threads)
            val chunkStarts = LongArray(threads) { idx -> idx * chunkSize }
            val chunkEnds = LongArray(threads) { idx -> if (idx == threads - 1) totalLen - 1 else ((idx + 1) * chunkSize - 1) }
            val stateLock = Any()

            var restored = false
            if (outFile.exists() && outFile.length() == totalLen && stateFile.exists()) {
                runCatching {
                    val json = JSONObject(stateFile.readText())
                    if (json.optLong("totalLen", -1L) == totalLen) {
                        val arr = json.optJSONArray("chunks")
                        if (arr != null && arr.length() == threads) {
                            for (i in 0 until threads) {
                                val obj = arr.getJSONObject(i)
                                val maxW = (chunkEnds[i] - chunkStarts[i] + 1L)
                                chunkWrittenArr[i] = obj.optLong("written", 0L).coerceIn(0L, maxW)
                            }
                            restored = true
                        }
                    }
                }
            }

            if (!restored) {
                RandomAccessFile(outFile, "rw").use { it.setLength(totalLen) }
            }

            fun persistState() {
                synchronized(stateLock) {
                    runCatching {
                        val root = JSONObject().apply {
                            put("totalLen", totalLen)
                            val arr = JSONArray()
                            for (i in 0 until threads) {
                                arr.put(JSONObject().apply {
                                    put("start", chunkStarts[i])
                                    put("end", chunkEnds[i])
                                    put("written", chunkWrittenArr[i])
                                })
                            }
                            put("chunks", arr)
                        }
                        val tmp = File(stateFile.parentFile, "${stateFile.name}.tmp")
                        tmp.writeText(root.toString())
                        tmp.renameTo(stateFile)
                    }
                }
            }

            val initialSaved = chunkWrittenArr.sum()
            val downloaded = AtomicLong(initialSaved)
            val startTime = System.currentTimeMillis()
            val lastReport = AtomicLong(0L)
            val lastStateSave = AtomicLong(0L)

            val multiOk = try {
                // DO NOT CHANGE: Parallel chunks must strictly verify HTTP 206 and Content-Range start offset to prevent byte-0 overwrites that break MP4 seek tables
                val jobs = (0 until threads).map { idx ->
                    async(Dispatchers.IO) {
                        val start = chunkStarts[idx]
                        val end = chunkEnds[idx]
                        val expectedLen = end - start + 1L
                        var chunkWritten = chunkWrittenArr[idx]
                        var retries = 0

                        while (chunkWritten < expectedLen) {
                            if (isStopped) {
                                persistState()
                                throw InterruptedException("Cancelled")
                            }
                            val curOffset = start + chunkWritten
                            try {
                                val conn = openFollowingRedirects(
                                    urlStr = resolvedDirect,
                                    method = "GET",
                                    userAgent = userAgent,
                                    referer = referer,
                                    rangeHeader = "bytes=$curOffset-$end",
                                    connectMs = 22000,
                                    readMs = 30000
                                )
                                val code = conn.responseCode
                                if (code == 200) {
                                    conn.disconnect()
                                    throw RangeIgnoredException()
                                }
                                if (code != 206) {
                                    conn.disconnect()
                                    throw IllegalStateException("HTTP $code")
                                }
                                val contentRange = conn.getHeaderField("Content-Range").orEmpty()
                                val rangeMatch = Regex("bytes\\s+(\\d+)-(\\d+)/(\\d+|\\*)", RegexOption.IGNORE_CASE)
                                    .find(contentRange)
                                if (rangeMatch != null) {
                                    val respStart = rangeMatch.groupValues[1].toLongOrNull() ?: -1L
                                    if (respStart != curOffset) {
                                        conn.disconnect()
                                        throw RangeIgnoredException()
                                    }
                                }
                                conn.inputStream.use { input ->
                                    RandomAccessFile(outFile, "rw").use { raf ->
                                        raf.seek(curOffset)
                                        val buf = ByteArray(32 * 1024)
                                        while (chunkWritten < expectedLen) {
                                            if (isStopped) {
                                                chunkWrittenArr[idx] = chunkWritten
                                                persistState()
                                                throw InterruptedException("Cancelled")
                                            }
                                            val remaining = expectedLen - chunkWritten
                                            val toRead = minOf(buf.size.toLong(), remaining).toInt()
                                            val n = input.read(buf, 0, toRead)
                                            if (n == -1) break
                                            raf.write(buf, 0, n)
                                            chunkWritten += n
                                            chunkWrittenArr[idx] = chunkWritten
                                            val totalNow = downloaded.addAndGet(n.toLong())
                                            onBytes(totalNow)
                                            val now = System.currentTimeMillis()
                                            val prevSave = lastStateSave.get()
                                            if (now - prevSave > 1500L && lastStateSave.compareAndSet(prevSave, now)) {
                                                persistState()
                                            }
                                            val prev = lastReport.get()
                                            if (now - prev > 350L && lastReport.compareAndSet(prev, now)) {
                                                val pct = ((totalNow * 100L) / totalLen).toInt().coerceIn(0, 99)
                                                val elapsedSec = ((now - startTime) / 1000.0).coerceAtLeast(0.2)
                                                val speedBps = ((totalNow - initialSaved).coerceAtLeast(0L) / elapsedSec).toLong()
                                                safeNotifyProgress("$displayTitle · $pct%", pct, false)
                                                setProgressAsync(
                                                    workDataOf(
                                                        "STATUS" to if (restored && totalNow == initialSaved) "Resuming" else "Downloading",
                                                        "PROGRESS" to pct,
                                                        "TITLE" to displayTitle,
                                                        "RES" to resLabel,
                                                        "SIZE" to "${formatSize(totalNow)} / $sizeText",
                                                        "DOWNLOADED_BYTES" to totalNow,
                                                        "SPEED" to "${formatSize(speedBps)}/s",
                                                        "URL" to targetUrl
                                                    )
                                                )
                                            }
                                        }
                                    }
                                }
                                conn.disconnect()
                            } catch (e: RangeIgnoredException) {
                                throw e
                            } catch (e: Exception) {
                                chunkWrittenArr[idx] = chunkWritten
                                persistState()
                                if (isStopped) throw e
                                retries++
                                if (retries > 4) throw e
                                Thread.sleep(700L * retries)
                            }
                        }
                        chunkWrittenArr[idx] = chunkWritten
                        persistState()
                    }
                }
                jobs.awaitAll()

                // Verify every chunk completed in exact order and final file size matches totalLen
                val allChunksExact = (0 until threads).all { i ->
                    chunkWrittenArr[i] == (chunkEnds[i] - chunkStarts[i] + 1L)
                }
                if (allChunksExact && outFile.exists() && outFile.length() == totalLen) {
                    runCatching { stateFile.delete() }
                    true
                } else {
                    Log.w("SnaglyDownloader", "Range chunk size mismatch (${outFile.length()} != $totalLen); falling back to single-stream")
                    runCatching { outFile.delete() }
                    runCatching { stateFile.delete() }
                    false
                }
            } catch (e: RangeIgnoredException) {
                Log.w("SnaglyDownloader", "Server ignored Range header during multi-thread download; falling back to single-stream")
                runCatching { outFile.delete() }
                runCatching { stateFile.delete() }
                false
            }

            if (multiOk) return@coroutineScope true
            tryMultiThread = false
        }

        // Single stream with persistent file-length resume if Range supported, plus final size verification
        var copied = if (outFile.exists() && outFile.length() > 0L && (totalLen <= 0L || outFile.length() < totalLen)) outFile.length() else 0L
        if (copied == 0L && outFile.exists()) runCatching { outFile.delete() }
        var knownLen = totalLen
        val startTime = System.currentTimeMillis()
        var lastReport = 0L
        var retries = 0

        while (true) {
            if (isStopped) throw InterruptedException("Cancelled")
            try {
                val conn = openFollowingRedirects(
                    urlStr = resolvedDirect,
                    method = "GET",
                    userAgent = userAgent,
                    referer = referer,
                    rangeHeader = if (copied > 0L) "bytes=$copied-" else null,
                    connectMs = 22000,
                    readMs = 30000
                )
                val code = conn.responseCode
                if (code == 416 && knownLen > 0L && copied == knownLen && outFile.length() == knownLen) {
                    conn.disconnect()
                    return@coroutineScope true
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    throw IllegalStateException("HTTP $code")
                }
                if (copied == 0L && conn.contentLengthLong > 0L) {
                    knownLen = conn.contentLengthLong
                }
                val appendMode = copied > 0L && code == 206
                if (copied > 0L && code != 206) {
                    copied = 0L
                }
                conn.inputStream.use { input ->
                    java.io.FileOutputStream(outFile, appendMode).use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            if (isStopped) throw InterruptedException("Cancelled")
                            val n = input.read(buf)
                            if (n == -1) break
                            out.write(buf, 0, n)
                            copied += n
                            onBytes(copied)
                            val now = System.currentTimeMillis()
                            if (now - lastReport > 350L) {
                                lastReport = now
                                val pct = if (knownLen > 0) ((copied * 100L) / knownLen).toInt().coerceIn(0, 99) else 0
                                val elapsedSec = ((now - startTime) / 1000.0).coerceAtLeast(0.2)
                                val speedBps = (copied / elapsedSec).toLong()
                                safeNotifyProgress("$displayTitle · $pct%", pct, pct == 0)
                                setProgressAsync(
                                    workDataOf(
                                        "STATUS" to "Downloading",
                                        "PROGRESS" to pct,
                                        "TITLE" to displayTitle,
                                        "RES" to resLabel,
                                        "SIZE" to if (knownLen > 0) "${formatSize(copied)} / ${formatSize(knownLen)}" else formatSize(copied),
                                        "DOWNLOADED_BYTES" to copied,
                                        "SPEED" to "${formatSize(speedBps)}/s",
                                        "URL" to targetUrl
                                    )
                                )
                            }
                        }
                    }
                }
                conn.disconnect()
                // Verify final file size if Content-Length was known so truncated MP4s missing trailing moov are retried
                if (knownLen > 0L && outFile.length() < knownLen) {
                    throw IOException("Truncated download: ${outFile.length()} of $knownLen bytes")
                }
                break
            } catch (e: Exception) {
                if (isStopped) throw e
                retries++
                if (retries > 4 || !acceptRanges) throw e
                Thread.sleep(700L * retries)
            }
        }
        return@coroutineScope outFile.exists() && outFile.length() > 1024L && (knownLen <= 0L || outFile.length() == knownLen)
    }

    private fun friendly(message: String): String {
        val m = message.lowercase()
        return when {
            "drm" in m -> "This video is DRM protected"
            "403" in m || "login" in m || "private" in m -> "Access blocked — play video in Browser tab first"
            "timed out" in m || "ssl" in m || "resolve host" in m -> "Connection timed out — tap Retry"
            "unsupported url" in m -> "No playable video found on this link"
            else -> "Download interrupted — tap Retry"
        }
    }

    private fun createForegroundInfo(text: String, progress: Int, indeterminate: Boolean): ForegroundInfo {
        val jobIdStr = id.toString()
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)

        val pauseIntent = Intent(applicationContext, DownloadActionReceiver::class.java).apply {
            action = DownloadActionReceiver.ACTION_PAUSE_DOWNLOAD
            putExtra(DownloadActionReceiver.EXTRA_JOB_ID, jobIdStr)
            putExtra(DownloadActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(DownloadActionReceiver.EXTRA_RESUME_KEY, activeResumeKey)
        }
        val pausePending = PendingIntent.getBroadcast(
            applicationContext,
            notificationId * 31 + 1,
            pauseIntent,
            piFlags
        )

        val cancelIntent = Intent(applicationContext, DownloadActionReceiver::class.java).apply {
            action = DownloadActionReceiver.ACTION_CANCEL_DOWNLOAD
            putExtra(DownloadActionReceiver.EXTRA_JOB_ID, jobIdStr)
            putExtra(DownloadActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(DownloadActionReceiver.EXTRA_RESUME_KEY, activeResumeKey)
        }
        val cancelPending = PendingIntent.getBroadcast(
            applicationContext,
            notificationId * 31 + 2,
            cancelIntent,
            piFlags
        )

        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_DOWNLOAD)
            .setContentTitle("Snagly Download")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progress, indeterminate)
            .addAction(android.R.drawable.ic_media_pause, "Pause", pausePending)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelPending)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId, notification)
        }
    }
}
