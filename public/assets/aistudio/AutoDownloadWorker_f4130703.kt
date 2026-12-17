package com.example.fastdownloader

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
import android.provider.MediaStore
import android.util.Log
import android.webkit.CookieManager
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.nio.ByteBuffer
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
    private val notificationId = params.id.hashCode()
    @Volatile
    private var activeResumeKey: String = ""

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

    private fun mimeTypeForFile(file: File): String = when (file.extension.lowercase()) {
        "mp4" -> "video/mp4"
        "webm" -> "video/webm"
        "mkv" -> "video/x-matroska"
        "mov" -> "video/quicktime"
        "ts" -> "video/mp2t"
        "m4a" -> "audio/mp4"
        "mp3" -> "audio/mpeg"
        else -> "video/mp4"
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

    private fun exportToPublicDownloads(sourceFile: File, folderName: String? = null): Pair<Long, String?> {
        val fileSize = sourceFile.length()
        val cleanFolder = folderName?.trim()?.replace(Regex("[\\\\/:*?\"<>|]"), "_")?.takeIf { it.isNotBlank() }
        val relPath = if (cleanFolder != null) "${Environment.DIRECTORY_DOWNLOADS}/Snagly/$cleanFolder" else "${Environment.DIRECTORY_DOWNLOADS}/Snagly"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = applicationContext.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, sourceFile.name)
                put(MediaStore.Downloads.MIME_TYPE, mimeTypeForFile(sourceFile))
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
            val dest = File(publicFolder, sourceFile.name)
            sourceFile.inputStream().use { input ->
                dest.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
            }
            MediaScannerConnection.scanFile(
                applicationContext,
                arrayOf(dest.absolutePath),
                arrayOf(mimeTypeForFile(dest)),
                null
            )
            return fileSize to Uri.fromFile(dest).toString()
        }
    }

    private fun safeNotifyProgress(text: String, progress: Int, indeterminate: Boolean) {
        runCatching { setForegroundAsync(createForegroundInfo(text, progress, indeterminate)) }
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

        if ((listOf(url, referer, audioUrl) + streams).any { Policy.isBlocked(it) }) {
            return@withContext Result.failure(workDataOf("ERROR" to "Downloading from this site is not allowed", "URL" to url))
        }

        val baseWorkDir = applicationContext.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: applicationContext.filesDir
        val workFolder = File(baseWorkDir, "work_$resumeKey").apply { mkdirs() }
        val isResuming = workFolder.listFiles()?.any { it.length() > 0L && it.name != "cookies.txt" } == true
        val resLabel = resTag(height, audioFormat)
        val cleanBase = sanitizeMediaTitle(
            pageTitle ?: runCatching { URL(url).path.substringAfterLast('/').substringBefore('.') }.getOrDefault("Video")
        )
            .replace(Regex("[\\\\/:*?\"<>|%\\n]"), "_")
            .take(44)
            .ifBlank { "Snagly_${System.currentTimeMillis()}" }
        val displayTitle = cleanBase
        var downloadedBytesSnapshot = workFolder.listFiles()?.filter { it.isFile && it.name != "cookies.txt" && !it.name.endsWith(".state") }?.sumOf { it.length() } ?: 0L

        try {
            runCatching { setForeground(createForegroundInfo(if (isResuming) "Resuming download..." else "Starting download...", 0, true)) }
            setProgress(
                workDataOf(
                    "STATUS" to if (isResuming) "Resuming" else "Connecting",
                    "PROGRESS" to 0,
                    "RES" to resLabel,
                    "SIZE" to formatSize(knownSize),
                    "DOWNLOADED_BYTES" to downloadedBytesSnapshot,
                    "TITLE" to displayTitle,
                    "URL" to url
                )
            )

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
                    }
                    val (savedBytes, savedUri) = saveOutput(finalOut, targetFolder, isPrivate)
                    runCatching { workFolder.deleteRecursively() }
                    return@withContext Result.success(
                        workDataOf(
                            "TITLE" to displayTitle,
                            "RES" to resLabel,
                            "SIZE" to formatSize(savedBytes),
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
                        return@withContext Result.success(
                            workDataOf(
                                "TITLE" to displayTitle,
                                "RES" to resLabel,
                                "SIZE" to formatSize(savedBytes),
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
                return@withContext Result.failure(
                    workDataOf(
                        "ERROR" to "Paused",
                        "TITLE" to displayTitle,
                        "RES" to resLabel,
                        "SIZE" to formatSize(partialBytes),
                        "DOWNLOADED_BYTES" to partialBytes,
                        "URL" to url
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
                        "URL" to url
                    )
                )
                return@withContext Result.retry()
            }

            Result.failure(
                workDataOf(
                    "ERROR" to if (isExpired) "Link expired — tap Retry" else friendly(e.message.orEmpty()),
                    "TITLE" to displayTitle,
                    "RES" to resLabel,
                    "SIZE" to formatSize(partialBytes),
                    "DOWNLOADED_BYTES" to partialBytes,
                    "URL" to url
                )
            )
        }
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
        } else {
            runCatching { tempFast.delete() }
        }
    }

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

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxVideoTrack = muxer!!.addTrack(vFmt)
            val muxAudioTrack = muxer!!.addTrack(aFmt)
            muxer!!.start()

            val buffer = ByteBuffer.allocate(1024 * 1024)
            val info = MediaCodec.BufferInfo()

            fun copyTrack(extractor: MediaExtractor, dstTrack: Int) {
                while (true) {
                    buffer.clear()
                    val sampleSize = extractor.readSampleData(buffer, 0)
                    if (sampleSize < 0) break
                    info.offset = 0
                    info.size = sampleSize
                    info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                    info.flags = extractor.sampleFlags
                    muxer!!.writeSampleData(dstTrack, buffer, info)
                    extractor.advance()
                }
            }

            copyTrack(videoExtractor!!, muxVideoTrack)
            copyTrack(audioExtractor!!, muxAudioTrack)
            muxer!!.stop()
            outFile.exists() && outFile.length() > 1024L
        }.getOrElse {
            runCatching { outFile.delete() }
            false
        }.also {
            runCatching { muxer?.release() }
            runCatching { videoExtractor?.release() }
            runCatching { audioExtractor?.release() }
        }
    }

    private fun muxVideoAndAudioWithFfmpeg(videoFile: File, audioFile: File, outFile: File): Boolean {
        val base = listOf("-nostdin", "-y", "-loglevel", "error", "-fflags", "+genpts", "-i", videoFile.absolutePath, "-i", audioFile.absolutePath, "-map", "0:v:0", "-map", "1:a:0")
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
        val base = listOf("-nostdin", "-y", "-loglevel", "error", "-fflags", "+genpts", "-i", tsFile.absolutePath, "-map", "0:v?", "-map", "0:a?", "-sn", "-dn")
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
        runCatching { segDir.deleteRecursively() }

        val finalMp4 = VaultStorageManager.resolveUniqueFile(workFolder, "$cleanBase [$resLabel].mp4")

        // If a companion #EXT-X-MEDIA audio playlist exists, download its segments and mux video + audio cleanly!
        var companionAudioFile: File? = null
        if (!companionAudioUrl.isNullOrBlank() && companionAudioUrl != playlistUrl) {
            runCatching {
                val (audPlUrl, audPlBody) = fetchText(companionAudioUrl)
                if ("#EXTINF:" in audPlBody) {
                    val audBase = URL(audPlUrl)
                    var audInitBytes: ByteArray? = null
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
                        val aOut = File(workFolder, "merged_audio.m4a")
                        aOut.outputStream().buffered(64 * 1024).use { out ->
                            if (audInitBytes != null) out.write(audInitBytes)
                            for (aUrl in audSegUrls) {
                                out.write(fetchBytes(aUrl))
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

        if (companionAudioFile != null && companionAudioFile!!.exists()) {
            if (muxVideoAndAudio(rawMerged, companionAudioFile!!, finalMp4)) {
                rawMerged.delete()
                companionAudioFile?.delete()
                return@coroutineScope finalMp4
            }
        }

        if (isFmp4) {
            // [FIX-MP4-FASTSTART] Remux concatenated fMP4 segments with -movflags +faststart to rebuild a clean seek table
            if (remuxTsToMp4(rawMerged, finalMp4)) {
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

        val fallbackTs = VaultStorageManager.resolveUniqueFile(workFolder, "$cleanBase [$resLabel].ts")
        rawMerged.renameTo(fallbackTs)
        fallbackTs
    }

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

        if (acceptRanges && totalLen >= 2L * 1024L * 1024L) {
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

            val jobs = (0 until threads).map { idx ->
                async(Dispatchers.IO) {
                    val start = chunkStarts[idx]
                    val end = chunkEnds[idx]
                    var chunkWritten = chunkWrittenArr[idx]
                    var retries = 0

                    while (start + chunkWritten <= end) {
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
                            if (conn.responseCode !in 200..299) {
                                val code = conn.responseCode
                                conn.disconnect()
                                throw IllegalStateException("HTTP $code")
                            }
                            conn.inputStream.use { input ->
                                RandomAccessFile(outFile, "rw").use { raf ->
                                    raf.seek(curOffset)
                                    val buf = ByteArray(32 * 1024)
                                    while (true) {
                                        if (isStopped) {
                                            chunkWrittenArr[idx] = chunkWritten
                                            persistState()
                                            throw InterruptedException("Cancelled")
                                        }
                                        val n = input.read(buf)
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
            runCatching { stateFile.delete() }
            return@coroutineScope true
        } else {
            // Single stream with persistent file-length resume if Range supported
            var copied = if (outFile.exists() && outFile.length() > 0L) outFile.length() else 0L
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
                    if (code == 416 && knownLen > 0L && copied >= knownLen) {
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
                    break
                } catch (e: Exception) {
                    if (isStopped) throw e
                    retries++
                    if (retries > 4 || !acceptRanges) throw e
                    Thread.sleep(700L * retries)
                }
            }
            return@coroutineScope copied > 1024L
        }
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

        val notification = NotificationCompat.Builder(applicationContext, "download_channel")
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
