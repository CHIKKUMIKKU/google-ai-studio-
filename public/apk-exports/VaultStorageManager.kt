package com.example.fastdownloader

import android.content.ContentValues
import android.content.Context
import android.content.res.AssetFileDescriptor
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

object VaultStorageManager {
    private const val PREF_VAULT = "snagly_private_vault"
    private const val PREF_LIBRARY = "snagly_internal_library"
    private const val PREF_WATCHED = "snagly_watched_tracker"
    private const val PREF_DELETED = "snagly_deleted_jobs"
    private const val PREF_FOLDERS = "snagly_folders"

    /**
     * Private Vault storage inside app-specific external files dir (.nomedia prevents Gallery/Files indexing).
     */
    fun getVaultDir(context: Context): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        val dir = File(base, "vault").apply { mkdirs() }
        val nomedia = File(dir, ".nomedia")
        if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        return dir
    }

    /**
     * Browser-internal Normal download storage (.nomedia keeps downloads inside Snagly
     * until the user explicitly chooses "Move to Files").
     */
    fun getInternalLibraryDir(context: Context, subFolder: String? = null): File {
        val base = context.getExternalFilesDir(null) ?: context.filesDir
        val root = File(base, "library").apply { mkdirs() }
        val nomedia = File(root, ".nomedia")
        if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
        val cleanFolder = subFolder?.trim()?.replace(Regex("[\\\\/:*?\"<>|]"), "_")?.takeIf { it.isNotBlank() }
        return if (cleanFolder != null) File(root, cleanFolder).apply { mkdirs() } else root
    }

    fun isVaultUri(uriStr: String?): Boolean {
        if (uriStr.isNullOrBlank()) return false
        return "/vault/" in uriStr
    }

    // DO NOT CHANGE: Restricts all in-app file deletions strictly to Snagly's app-private directories so saved device copies in Movies/Snagly can never be deleted.
    fun isAppPrivateFile(context: Context, file: File): Boolean {
        val targetPath = runCatching { file.canonicalPath }.getOrElse { file.absolutePath }
        val roots = listOfNotNull(
            context.filesDir,
            context.cacheDir,
            context.getExternalFilesDir(null),
            context.externalCacheDir
        ).mapNotNull { root ->
            runCatching { root.canonicalPath }.getOrElse { root.absolutePath }
        }
        return roots.any { root ->
            targetPath == root || targetPath.startsWith("$root${File.separator}")
        }
    }

    // FIX: Collect every local URI and path associated with a job so playback can be stopped reliably before deleting or finalizing Save.
    fun collectLocalCandidateUris(context: Context, jobId: String, fallbackUri: String? = null): List<String> {
        val candidates = LinkedHashSet<String>()
        getVaultPath(context, jobId)?.takeIf { it.isNotBlank() }?.let { p ->
            candidates.add(p)
            candidates.add(Uri.fromFile(File(p)).toString())
        }
        getInternalLibraryPath(context, jobId)?.takeIf { it.isNotBlank() }?.let { p ->
            candidates.add(p)
            candidates.add(Uri.fromFile(File(p)).toString())
        }
        fallbackUri?.takeIf { it.isNotBlank() }?.let { raw ->
            candidates.add(raw)
            val parsed = Uri.parse(raw)
            if (parsed.scheme == "file" && !parsed.path.isNullOrBlank()) {
                candidates.add(parsed.path!!)
            }
        }
        return candidates.toList()
    }

    fun getPrivateIds(context: Context): Set<String> =
        HashSet(context.getSharedPreferences(PREF_VAULT, 0).getStringSet("ids", emptySet()).orEmpty())

    fun markJobPrivate(context: Context, jobId: String) {
        val prefs = context.getSharedPreferences(PREF_VAULT, 0)
        val next = HashSet(prefs.getStringSet("ids", emptySet()).orEmpty()).apply { add(jobId) }
        prefs.edit().putStringSet("ids", next).commit()
    }

    fun getDeletedJobIds(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREF_DELETED, 0)
        return prefs.all.entries
            .filter { it.key.startsWith("del_") && it.value == true }
            .map { it.key.removePrefix("del_") }
            .toSet()
    }

    fun markJobDeleted(context: Context, jobId: String) {
        context.getSharedPreferences(PREF_DELETED, 0).edit().putBoolean("del_$jobId", true).commit()
    }

    fun markJobsDeleted(context: Context, jobIds: Collection<String>) {
        if (jobIds.isEmpty()) return
        val editor = context.getSharedPreferences(PREF_DELETED, 0).edit()
        jobIds.forEach { editor.putBoolean("del_$it", true) }
        editor.commit()
    }

    fun unmarkJobsDeleted(context: Context, jobIds: Collection<String>) {
        if (jobIds.isEmpty()) return
        val editor = context.getSharedPreferences(PREF_DELETED, 0).edit()
        jobIds.forEach { editor.remove("del_$it") }
        editor.commit()
    }

    fun getFolders(context: Context, isPrivate: Boolean): List<String> {
        val key = if (isPrivate) "private_folders" else "folders"
        return context.getSharedPreferences(PREF_FOLDERS, 0)
            .getStringSet(key, emptySet())
            .orEmpty()
            .sorted()
    }

    fun createFolder(context: Context, rawName: String, isPrivate: Boolean): String? {
        val clean = rawName.trim().replace(Regex("[\\\\/:*?\"<>|]"), "_")
        if (clean.isEmpty()) return null
        val key = if (isPrivate) "private_folders" else "folders"
        val prefs = context.getSharedPreferences(PREF_FOLDERS, 0)
        val next = HashSet(prefs.getStringSet(key, emptySet()).orEmpty()).apply { add(clean) }
        prefs.edit().putStringSet(key, next).commit()
        return clean
    }

    fun assignJobFolder(context: Context, jobId: String, folderName: String?) {
        val prefs = context.getSharedPreferences(PREF_FOLDERS, 0)
        if (folderName.isNullOrBlank()) {
            prefs.edit().remove("map_$jobId").commit()
        } else {
            prefs.edit().putString("map_$jobId", folderName).commit()
        }
    }

    fun getVaultPath(context: Context, jobId: String): String? =
        context.getSharedPreferences(PREF_VAULT, 0).getString("path_$jobId", null)

    fun getInternalLibraryPath(context: Context, jobId: String): String? =
        context.getSharedPreferences(PREF_LIBRARY, 0).getString("lib_path_$jobId", null)

    fun getSystemExportedUri(context: Context, jobId: String): String? =
        context.getSharedPreferences(PREF_LIBRARY, 0).getString("sys_uri_$jobId", null)

    /**
     * Returns true only after the user explicitly exports a browser-stored download to Android system Files.
     */
    fun isExportedToSystemFiles(context: Context, jobId: String, fallbackUri: String?): Boolean {
        val libPrefs = context.getSharedPreferences(PREF_LIBRARY, 0)
        if (libPrefs.getBoolean("sys_moved_$jobId", false)) return true
        // Treat legacy MediaStore content:// downloads (not inside internal library/) as already in system Files
        val uriStr = getSystemExportedUri(context, jobId) ?: fallbackUri.orEmpty()
        return uriStr.startsWith("content://", ignoreCase = true)
    }

    /**
     * Resolves the playable URI for a download job in priority order:
     * Private Vault file -> Exported system Files URI -> Browser-internal library file -> fallback outputData URI.
     */
    fun resolvePlayableUri(context: Context, jobId: String, fallbackUri: String?): String? {
        val vaultPath = getVaultPath(context, jobId)
        if (!vaultPath.isNullOrBlank()) {
            val f = File(vaultPath)
            if (f.exists()) return Uri.fromFile(f).toString()
        }
        val sysUri = getSystemExportedUri(context, jobId)
        if (!sysUri.isNullOrBlank()) {
            return sysUri
        }
        val libPath = getInternalLibraryPath(context, jobId)
        if (!libPath.isNullOrBlank()) {
            val lf = File(libPath)
            if (lf.exists()) return Uri.fromFile(lf).toString()
        }
        return fallbackUri
    }

    fun getShareableUri(context: Context, uriStr: String): Uri {
        val parsed = Uri.parse(uriStr)
        if (parsed.scheme == "file" && parsed.path != null) {
            val f = File(parsed.path!!)
            if (f.exists()) {
                return runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                }.getOrDefault(parsed)
            }
        }
        return parsed
    }

    fun querySourceMeta(context: Context, uriStr: String): Pair<String, Long> {
        val uri = Uri.parse(uriStr)
        if (uri.scheme == "file" && uri.path != null) {
            val f = File(uri.path!!)
            return f.name to f.length()
        }
        var name = "video.mp4"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val si = c.getColumnIndex(OpenableColumns.SIZE)
                    if (ni >= 0) c.getString(ni)?.takeIf { it.isNotBlank() }?.let { name = it }
                    if (si >= 0) size = c.getLong(si)
                }
            }
        }
        return name to size
    }

    fun mimeTypeForName(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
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
     * Resolves duplicate filenames cleanly using auto-incremented suffixes:
     * `video.mp4` -> `video (1).mp4` -> `video (2).mp4` instead of overwriting existing files.
     */
    fun resolveUniqueFile(dir: File, rawName: String): File {
        val cleanName = rawName.trim().ifBlank { "video.mp4" }
        var candidate = File(dir, cleanName)
        if (!candidate.exists()) return candidate
        val dot = cleanName.lastIndexOf('.')
        val base = if (dot > 0) cleanName.substring(0, dot) else cleanName
        val ext = if (dot > 0) cleanName.substring(dot) else ".mp4"
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($index)$ext")
            index++
        }
        return candidate
    }

    fun resolveUniqueMediaStoreName(context: Context, relPath: String, rawName: String): String {
        val cleanName = rawName.trim().ifBlank { "video.mp4" }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return cleanName
        val existing = mutableSetOf<String>()
        runCatching {
            val normalizedRel = if (relPath.endsWith("/")) relPath else "$relPath/"
            context.contentResolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Downloads.DISPLAY_NAME),
                "${MediaStore.Downloads.RELATIVE_PATH} = ? OR ${MediaStore.Downloads.RELATIVE_PATH} = ?",
                arrayOf(relPath, normalizedRel),
                null
            )?.use { cursor ->
                val idx = cursor.getColumnIndex(MediaStore.Downloads.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (idx >= 0) cursor.getString(idx)?.let { existing.add(it.lowercase()) }
                }
            }
        }
        if (cleanName.lowercase() !in existing) return cleanName
        val dot = cleanName.lastIndexOf('.')
        val base = if (dot > 0) cleanName.substring(0, dot) else cleanName
        val ext = if (dot > 0) cleanName.substring(dot) else ".mp4"
        var index = 1
        while (true) {
            val candidate = "$base ($index)$ext"
            if (candidate.lowercase() !in existing) return candidate
            index++
        }
    }

    /**
     * Saves Normal downloads directly inside Snagly's internal browser directory (`library/`)
     * so nothing appears in system Files / Gallery until the user explicitly taps Save.
     */
    fun saveDirectFileToInternalLibrary(
        context: Context,
        sourceFile: File,
        jobId: String,
        subFolder: String? = null
    ): Pair<Long, String> {
        val destDir = getInternalLibraryDir(context, subFolder)
        val dest = resolveUniqueFile(destDir, sourceFile.name)
        sourceFile.inputStream().use { input ->
            dest.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
        }
        context.getSharedPreferences(PREF_LIBRARY, 0).edit()
            .putString("lib_path_$jobId", dest.absolutePath)
            .putString("lib_name_$jobId", dest.name)
            .remove("sys_moved_$jobId")
            .remove("sys_uri_$jobId")
            .commit()
        return dest.length() to Uri.fromFile(dest).toString()
    }

    /**
     * Moves a browser-internal Normal download between internal subfolders without exposing it to system Files.
     */
    fun moveInternalLibraryFolder(
        context: Context,
        jobId: String,
        currentUriStr: String,
        folderName: String?
    ): String? {
        val parsed = Uri.parse(currentUriStr)
        val srcPath = parsed.path?.takeIf { parsed.scheme == "file" } ?: getInternalLibraryPath(context, jobId) ?: return null
        val srcFile = File(srcPath)
        if (!srcFile.exists()) return null
        val destDir = getInternalLibraryDir(context, folderName)
        if (srcFile.parentFile?.absolutePath == destDir.absolutePath) return Uri.fromFile(srcFile).toString()
        val dest = resolveUniqueFile(destDir, srcFile.name)
        srcFile.inputStream().use { input -> dest.outputStream().use { out -> input.copyTo(out, 64 * 1024) } }
        if (dest.exists() && dest.length() > 0L) {
            runCatching { srcFile.delete() }
            context.getSharedPreferences(PREF_LIBRARY, 0).edit()
                .putString("lib_path_$jobId", dest.absolutePath)
                .commit()
            return Uri.fromFile(dest).toString()
        }
        return null
    }

    // FIX: Resolve unique display name inside MediaStore Movies/Snagly (or Music/Snagly for audio) without overwriting existing saved files.
    private fun resolveUniqueCollectionMediaStoreName(
        context: Context,
        collectionUri: Uri,
        relPath: String,
        rawName: String
    ): String {
        val cleanName = rawName.trim().ifBlank { "video.mp4" }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return cleanName
        val existing = mutableSetOf<String>()
        runCatching {
            val normalizedRel = if (relPath.endsWith("/")) relPath else "$relPath/"
            context.contentResolver.query(
                collectionUri,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                "${MediaStore.MediaColumns.RELATIVE_PATH} = ? OR ${MediaStore.MediaColumns.RELATIVE_PATH} = ?",
                arrayOf(relPath, normalizedRel),
                null
            )?.use { cursor ->
                val idx = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    if (idx >= 0) cursor.getString(idx)?.let { existing.add(it.lowercase()) }
                }
            }
        }
        if (cleanName.lowercase() !in existing) return cleanName
        val dot = cleanName.lastIndexOf('.')
        val base = if (dot > 0) cleanName.substring(0, dot) else cleanName
        val ext = if (dot > 0) cleanName.substring(dot) else ".mp4"
        var index = 1
        while (true) {
            val candidate = "$base ($index)$ext"
            if (candidate.lowercase() !in existing) return candidate
            index++
        }
    }

    // FIX: Verify exact saved byte size on MediaStore before removing the internal copy and Downloads entry.
    private fun verifyMediaStoreFileSize(context: Context, uri: Uri, expectedSize: Long): Boolean {
        if (expectedSize <= 0L) return false
        val queriedSize = runCatching {
            context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(MediaStore.MediaColumns.SIZE)
                    if (idx >= 0) c.getLong(idx) else -1L
                } else -1L
            } ?: -1L
        }.getOrDefault(-1L)
        if (queriedSize == expectedSize) return true

        val afdSize = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        }.getOrDefault(-1L)
        if (afdSize == expectedSize) return true
        if (afdSize > 0L && afdSize != AssetFileDescriptor.UNKNOWN_LENGTH) return false

        // Fallback byte count verification if provider returned UNKNOWN_LENGTH
        val counted = runCatching {
            context.contentResolver.openInputStream(uri)?.use { ins ->
                val buf = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val n = ins.read(buf)
                    if (n == -1) break
                    total += n
                }
                total
            } ?: -1L
        }.getOrDefault(-1L)
        return counted == expectedSize
    }

    // FIX: Copy completed video to Movies/Snagly via MediaStore (or Music/Snagly for audio-only), verifying exact byte size and cleaning up partial writes on failure or cancellation.
    fun exportFileToPublicMovies(
        context: Context,
        sourceFile: File,
        customMime: String? = null,
        isCancelled: () -> Boolean = { false }
    ): Pair<Long, String> {
        val expectedSize = sourceFile.length()
        if (!sourceFile.exists() || expectedSize <= 0L) {
            throw IllegalStateException("Source file is missing or empty")
        }
        val mime = customMime ?: mimeTypeForName(sourceFile.name)
        val isAudio = mime.startsWith("audio/", ignoreCase = true)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val collectionUri = if (isAudio) {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }
            val relPath = if (isAudio) {
                "${Environment.DIRECTORY_MUSIC}/Snagly"
            } else {
                "${Environment.DIRECTORY_MOVIES}/Snagly"
            }
            val uniqueDisplayName = resolveUniqueCollectionMediaStoreName(context, collectionUri, relPath, sourceFile.name)
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, uniqueDisplayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = resolver.insert(collectionUri, values)
                ?: throw IllegalStateException("MediaStore write unavailable")
            try {
                var copied = 0L
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            if (isCancelled() || Thread.currentThread().isInterrupted) {
                                throw CancellationException("Save cancelled")
                            }
                            val n = input.read(buf)
                            if (n == -1) break
                            out.write(buf, 0, n)
                            copied += n
                        }
                        out.flush()
                    }
                } ?: throw IllegalStateException("Storage output stream unavailable")

                if (copied != expectedSize) {
                    throw IllegalStateException("Incomplete copy ($copied / $expectedSize bytes)")
                }

                val doneValues = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                resolver.update(uri, doneValues, null, null)

                if (!verifyMediaStoreFileSize(context, uri, expectedSize)) {
                    throw IllegalStateException("Saved file size verification failed")
                }
                return expectedSize to uri.toString()
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
        } else {
            val baseDir = Environment.getExternalStoragePublicDirectory(
                if (isAudio) Environment.DIRECTORY_MUSIC else Environment.DIRECTORY_MOVIES
            )
            val publicFolder = File(baseDir, "Snagly").apply { mkdirs() }
            val dest = resolveUniqueFile(publicFolder, sourceFile.name)
            try {
                var copied = 0L
                sourceFile.inputStream().use { input ->
                    dest.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            if (isCancelled() || Thread.currentThread().isInterrupted) {
                                throw CancellationException("Save cancelled")
                            }
                            val n = input.read(buf)
                            if (n == -1) break
                            out.write(buf, 0, n)
                            copied += n
                        }
                        out.flush()
                    }
                }
                if (copied != expectedSize || !dest.exists() || dest.length() != expectedSize) {
                    throw IllegalStateException("Saved file size verification failed")
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(dest.absolutePath),
                    arrayOf(mime),
                    null
                )
                return expectedSize to Uri.fromFile(dest).toString()
            } catch (t: Throwable) {
                runCatching { dest.delete() }
                throw t
            }
        }
    }

    // FIX: Clear all app-local metadata, links, and Downloads list entry for a job without touching any public device file.
    private fun purgeJobLocalMetadataAndMarkRemoved(context: Context, jobId: String, candidateUris: Collection<String>) {
        candidateUris.forEach { clearWatchedTimestamp(context, it) }
        val prefs = context.getSharedPreferences(PREF_VAULT, 0)
        val libPrefs = context.getSharedPreferences(PREF_LIBRARY, 0)
        val nextIds = HashSet(prefs.getStringSet("ids", emptySet()).orEmpty()).apply { remove(jobId) }
        prefs.edit().putStringSet("ids", nextIds).remove("path_$jobId").remove("name_$jobId").commit()
        libPrefs.edit()
            .remove("lib_path_$jobId")
            .remove("lib_name_$jobId")
            .remove("sys_uri_$jobId")
            .remove("sys_moved_$jobId")
            .commit()

        // Purge all local index records & persist permanent deletion tombstone
        context.getSharedPreferences("requests", 0).edit().remove(jobId).commit()
        context.getSharedPreferences(PREF_FOLDERS, 0).edit().remove("map_$jobId").commit()
        val pausedPrefs = context.getSharedPreferences("snagly_paused_jobs", 0)
        val nextPaused = HashSet(pausedPrefs.getStringSet("ids", emptySet()).orEmpty()).apply { remove(jobId) }
        pausedPrefs.edit().putStringSet("ids", nextPaused).commit()
        val watchedPrefs = context.getSharedPreferences(PREF_WATCHED, 0)
        val nextKeeps = HashSet(watchedPrefs.getStringSet("keep_ids", emptySet()).orEmpty()).apply { remove(jobId) }
        watchedPrefs.edit().putStringSet("keep_ids", nextKeeps).commit()

        markJobDeleted(context, jobId)
    }

    /**
     * [FIX-NO-DOUBLE-STORAGE] Explicit user action (single Save or bulk Save All):
     * Copies a completed app-private video to Movies/Snagly via MediaStore, verifies exact byte size,
     * stops playback if this video is currently playing, then deletes the internal copy and removes
     * its Downloads entry with zero retained link to the public device file.
     * If saving fails or is cancelled, both the internal copy and Downloads entry remain untouched.
     */
    // FIX: Save to Movies/Snagly with exact size verification, playback stop on playing video, and full unlinking of the public copy.
    suspend fun exportInternalJobToSystemFiles(
        context: Context,
        jobId: String,
        currentUriStr: String?,
        folderName: String? = null
    ): VaultMoveResult = withContext(Dispatchers.IO) {
        try {
            val libPath = getInternalLibraryPath(context, jobId)
            val vaultPath = getVaultPath(context, jobId)
            val resolvedUri = resolvePlayableUri(context, jobId, currentUriStr)
            val parsed = resolvedUri?.let { Uri.parse(it) }
            val candidateFile = when {
                !libPath.isNullOrBlank() && File(libPath).exists() -> File(libPath)
                !vaultPath.isNullOrBlank() && File(vaultPath).exists() -> File(vaultPath)
                parsed?.scheme == "file" && !parsed.path.isNullOrBlank() -> File(parsed.path!!)
                else -> null
            }

            if (candidateFile == null || !candidateFile.exists() || candidateFile.length() <= 0L) {
                return@withContext VaultMoveResult(false, "Downloaded file not found")
            }
            if (!isAppPrivateFile(context, candidateFile)) {
                return@withContext VaultMoveResult(false, "File is already outside app storage")
            }

            val expectedSize = candidateFile.length()
            val ctx = currentCoroutineContext()
            val (writtenSize, _) = exportFileToPublicMovies(
                context = context,
                sourceFile = candidateFile,
                isCancelled = { !ctx.isActive }
            )
            if (writtenSize != expectedSize) {
                return@withContext VaultMoveResult(false, "Saved file size verification failed")
            }

            // Stop playback (foreground, background, or PiP) BEFORE deleting the internal copy if this video is playing
            val candidateUris = collectLocalCandidateUris(context, jobId, resolvedUri)
            PlaybackService.stopIfPlayingMatching(context, candidateUris)

            // [FIX-NO-DOUBLE-STORAGE] Only after verified copy: delete app-private internal copy and remove Downloads entry with no public link kept
            if (isAppPrivateFile(context, candidateFile)) {
                runCatching { candidateFile.delete() }
            }
            if (!libPath.isNullOrBlank() && libPath != candidateFile.absolutePath) {
                val lf = File(libPath)
                if (isAppPrivateFile(context, lf)) runCatching { lf.delete() }
            }
            if (!vaultPath.isNullOrBlank() && vaultPath != candidateFile.absolutePath) {
                val vf = File(vaultPath)
                if (isAppPrivateFile(context, vf)) runCatching { vf.delete() }
            }
            purgeJobLocalMetadataAndMarkRemoved(context, jobId, candidateUris)

            VaultMoveResult(true, "Saved to Movies/Snagly", null)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            VaultMoveResult(false, e.message ?: "Unable to save video to Movies/Snagly")
        }
    }

    /**
     * Moves or copies a completed download into a user-chosen Android Scoped Storage directory
     * picked via Storage Access Framework (`ActivityResultContracts.OpenDocumentTree`).
     */
    // FIX: Verify exact copied size, stop playback if active, delete only app-private source, and keep no link to exported public file.
    suspend fun exportJobToDocumentTree(
        context: Context,
        jobId: String,
        currentUriStr: String?,
        treeUri: Uri
    ): VaultMoveResult = withContext(Dispatchers.IO) {
        var createdDoc: DocumentFile? = null
        try {
            val resolvedUri = resolvePlayableUri(context, jobId, currentUriStr)
                ?: return@withContext VaultMoveResult(false, "Downloaded file not found")
            val dir = DocumentFile.fromTreeUri(context, treeUri)
                ?: return@withContext VaultMoveResult(false, "Selected folder is unavailable")
            val (origName, expectedSize) = querySourceMeta(context, resolvedUri)
            val mime = mimeTypeForName(origName)

            val dot = origName.lastIndexOf('.')
            val base = if (dot > 0) origName.substring(0, dot) else origName
            val ext = if (dot > 0) origName.substring(dot) else ".mp4"
            var uniqueName = origName
            var idx = 1
            while (dir.findFile(uniqueName) != null) {
                uniqueName = "$base ($idx)$ext"
                idx++
            }

            val destDoc = dir.createFile(mime, uniqueName)
                ?: return@withContext VaultMoveResult(false, "Cannot create file in selected folder")
            createdDoc = destDoc

            val srcUri = Uri.parse(resolvedUri)
            val input = if (srcUri.scheme == "file" && srcUri.path != null) {
                File(srcUri.path!!).inputStream()
            } else {
                context.contentResolver.openInputStream(srcUri)
            } ?: run {
                runCatching { destDoc.delete() }
                return@withContext VaultMoveResult(false, "Cannot read source file")
            }

            val ctx = currentCoroutineContext()
            var copied = 0L
            input.use { ins ->
                context.contentResolver.openOutputStream(destDoc.uri)?.use { outs ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (!ctx.isActive || Thread.currentThread().isInterrupted) {
                            throw CancellationException("Move cancelled")
                        }
                        val n = ins.read(buf)
                        if (n == -1) break
                        outs.write(buf, 0, n)
                        copied += n
                    }
                    outs.flush()
                } ?: throw IllegalStateException("Cannot write to selected folder")
            }

            val verified = copied > 0L && (expectedSize <= 0L || copied == expectedSize) &&
                verifyMediaStoreFileSize(context, destDoc.uri, copied)
            if (!verified) {
                runCatching { destDoc.delete() }
                return@withContext VaultMoveResult(false, "Saved file size verification failed")
            }

            val candidateUris = collectLocalCandidateUris(context, jobId, resolvedUri)
            PlaybackService.stopIfPlayingMatching(context, candidateUris)

            if (srcUri.scheme == "file" && srcUri.path != null) {
                val srcFile = File(srcUri.path!!)
                if (isAppPrivateFile(context, srcFile)) {
                    runCatching { srcFile.delete() }
                }
            }
            purgeJobLocalMetadataAndMarkRemoved(context, jobId, candidateUris)

            VaultMoveResult(true, "Saved $uniqueName to selected folder", null)
        } catch (ce: CancellationException) {
            runCatching { createdDoc?.delete() }
            throw ce
        } catch (e: Exception) {
            runCatching { createdDoc?.delete() }
            VaultMoveResult(false, e.message ?: "Unable to save file to selected folder")
        }
    }

    fun exportFileToPublicDownloads(
        context: Context,
        sourceFile: File,
        subFolder: String? = null,
        customMime: String? = null
    ): Pair<Long, String?> {
        val fileSize = sourceFile.length()
        val cleanFolder = subFolder?.trim()?.replace(Regex("[\\\\/:*?\"<>|]"), "_")?.takeIf { it.isNotBlank() }
        val relPath = if (cleanFolder != null) "${Environment.DIRECTORY_DOWNLOADS}/Snagly/$cleanFolder" else "${Environment.DIRECTORY_DOWNLOADS}/Snagly"
        val mime = customMime ?: mimeTypeForName(sourceFile.name)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val uniqueDisplayName = resolveUniqueMediaStoreName(context, relPath, sourceFile.name)
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, uniqueDisplayName)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, relPath)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Storage write unavailable")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out, 64 * 1024) }
                } ?: throw IllegalStateException("Storage stream unavailable")
                val doneValues = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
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
            val dest = resolveUniqueFile(publicFolder, sourceFile.name)
            sourceFile.inputStream().use { input ->
                dest.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
            }
            MediaScannerConnection.scanFile(
                context,
                arrayOf(dest.absolutePath),
                arrayOf(mime),
                null
            )
            return fileSize to Uri.fromFile(dest).toString()
        }
    }

    fun saveDirectFileToVault(context: Context, sourceFile: File, jobId: String): Pair<Long, String> {
        val vaultDir = getVaultDir(context)
        val ext = sourceFile.extension.ifBlank { "mp4" }
        val dest = File(vaultDir, "${UUID.randomUUID()}.$ext")
        sourceFile.inputStream().use { input ->
            dest.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
        }
        val prefs = context.getSharedPreferences(PREF_VAULT, 0)
        val nextIds = HashSet(prefs.getStringSet("ids", emptySet()).orEmpty()).apply { add(jobId) }
        prefs.edit()
            .putStringSet("ids", nextIds)
            .putString("path_$jobId", dest.absolutePath)
            .putString("name_$jobId", sourceFile.name)
            .commit()
        return dest.length() to Uri.fromFile(dest).toString()
    }

    data class VaultMoveResult(
        val success: Boolean,
        val message: String,
        val vaultUri: String? = null
    )

    suspend fun movePublicUriToVault(
        context: Context,
        jobId: String,
        sourceUriStr: String,
        onProgress: (Int) -> Unit = {}
    ): VaultMoveResult = withContext(Dispatchers.IO) {
        runCatching {
            val existingPath = getVaultPath(context, jobId)
            if (!existingPath.isNullOrBlank() && File(existingPath).exists()) {
                val prefs = context.getSharedPreferences(PREF_VAULT, 0)
                val nextIds = HashSet(prefs.getStringSet("ids", emptySet()).orEmpty()).apply { add(jobId) }
                prefs.edit().putStringSet("ids", nextIds).commit()
                return@withContext VaultMoveResult(true, "Already hidden in Private Vault", Uri.fromFile(File(existingPath)).toString())
            }

            val (origName, srcSize) = querySourceMeta(context, sourceUriStr)
            val vaultDir = getVaultDir(context)
            val stat = StatFs(vaultDir.absolutePath)
            val avail = stat.availableBlocksLong * stat.blockSizeLong
            if (srcSize > 0L && avail < srcSize + 10L * 1024L * 1024L) {
                return@withContext VaultMoveResult(false, "Not enough free storage to move to Private Vault")
            }

            val ext = origName.substringAfterLast('.', "mp4").ifBlank { "mp4" }
            val dest = File(vaultDir, "${UUID.randomUUID()}.$ext")
            val srcUri = Uri.parse(sourceUriStr)

            var copied = 0L
            val opened = if (srcUri.scheme == "file" && srcUri.path != null) {
                File(srcUri.path!!).inputStream()
            } else {
                context.contentResolver.openInputStream(srcUri)
            } ?: return@withContext VaultMoveResult(false, "Cannot read original file")

            opened.use { input ->
                dest.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n == -1) break
                        out.write(buf, 0, n)
                        copied += n
                        if (srcSize > 0L) onProgress(((copied * 100L) / srcSize).toInt().coerceIn(0, 99))
                    }
                }
            }

            if (!dest.exists() || dest.length() == 0L || (srcSize > 0L && dest.length() != srcSize)) {
                runCatching { dest.delete() }
                return@withContext VaultMoveResult(false, "Copy verification failed — original kept intact")
            }

            val prefs = context.getSharedPreferences(PREF_VAULT, 0)
            val nextIds = HashSet(prefs.getStringSet("ids", emptySet()).orEmpty()).apply { add(jobId) }
            prefs.edit()
                .putStringSet("ids", nextIds)
                .putString("path_$jobId", dest.absolutePath)
                .putString("name_$jobId", origName)
                .commit()

            // Remove internal library / public MediaStore entry only AFTER verified vault copy
            val deletedOrig = runCatching {
                if (srcUri.scheme == "file" && srcUri.path != null) {
                    File(srcUri.path!!).delete()
                } else {
                    context.contentResolver.delete(srcUri, null, null) > 0
                }
            }.getOrElse { false }

            // Clear any library / system export flags for this job so Vault owns the single canonical file
            context.getSharedPreferences(PREF_LIBRARY, 0).edit()
                .remove("lib_path_$jobId")
                .remove("sys_uri_$jobId")
                .remove("sys_moved_$jobId")
                .commit()

            onProgress(100)
            val msg = if (deletedOrig) "Moved to Private Vault"
            else "Moved to Private Vault (system prevented deleting old public copy)"
            VaultMoveResult(true, msg, Uri.fromFile(dest).toString())
        }.getOrElse { e ->
            VaultMoveResult(false, e.message ?: "Unable to secure video")
        }
    }

    /**
     * Unvaults a Private video back into Snagly's browser-internal Normal downloads (`library/`)
     * rather than immediately pushing it to system Files, preserving browser-only isolation.
     */
    suspend fun removeVaultToPublic(
        context: Context,
        jobId: String,
        folderName: String? = null
    ): VaultMoveResult = withContext(Dispatchers.IO) {
        runCatching {
            val prefs = context.getSharedPreferences(PREF_VAULT, 0)
            val vaultPath = prefs.getString("path_$jobId", null)
            val origName = prefs.getString("name_$jobId", null)
            val nextIds = HashSet(prefs.getStringSet("ids", emptySet()).orEmpty()).apply { remove(jobId) }

            if (vaultPath.isNullOrBlank() || !File(vaultPath).exists()) {
                prefs.edit().putStringSet("ids", nextIds).remove("path_$jobId").remove("name_$jobId").commit()
                return@withContext VaultMoveResult(true, "Removed from Private Vault")
            }

            val srcFile = File(vaultPath)
            val restoreName = origName?.takeIf { it.isNotBlank() } ?: srcFile.name
            val destDir = getInternalLibraryDir(context, folderName)
            var destFile = File(destDir, restoreName)
            if (destFile.exists()) {
                val base = restoreName.substringBeforeLast('.')
                val ext = restoreName.substringAfterLast('.', "mp4")
                destFile = File(destDir, "${base}_${System.currentTimeMillis() % 10000}.$ext")
            }
            srcFile.inputStream().use { input -> destFile.outputStream().use { out -> input.copyTo(out, 64 * 1024) } }
            runCatching { srcFile.delete() }

            context.getSharedPreferences(PREF_LIBRARY, 0).edit()
                .putString("lib_path_$jobId", destFile.absolutePath)
                .putString("lib_name_$jobId", restoreName)
                .remove("sys_moved_$jobId")
                .remove("sys_uri_$jobId")
                .commit()

            prefs.edit()
                .putStringSet("ids", nextIds)
                .remove("path_$jobId")
                .remove("name_$jobId")
                .commit()
            VaultMoveResult(true, "Restored to Snagly Downloads", Uri.fromFile(destFile).toString())
        }.getOrElse { e ->
            VaultMoveResult(false, e.message ?: "Unable to restore from vault")
        }
    }

    // FIX: Stop matching playback first, delete ONLY app-private files (never saved public MediaStore/device copies), and remove local metadata.
    // DO NOT CHANGE: Never call contentResolver.delete() on public URIs or delete files outside app-private storage here.
    fun deleteJobMedia(context: Context, jobId: String, publicUriStr: String?): Boolean {
        val candidateUris = collectLocalCandidateUris(context, jobId, publicUriStr)
        PlaybackService.stopIfPlayingMatching(context, candidateUris)

        val prefs = context.getSharedPreferences(PREF_VAULT, 0)
        val libPrefs = context.getSharedPreferences(PREF_LIBRARY, 0)
        val vaultPath = prefs.getString("path_$jobId", null)
        val libPath = libPrefs.getString("lib_path_$jobId", null)
        var deleted = false
        if (!vaultPath.isNullOrBlank()) {
            val f = File(vaultPath)
            if (isAppPrivateFile(context, f) && f.exists()) {
                deleted = runCatching { f.delete() }.getOrDefault(false)
            }
            clearWatchedTimestamp(context, Uri.fromFile(f).toString())
        }
        if (!libPath.isNullOrBlank()) {
            val lf = File(libPath)
            if (isAppPrivateFile(context, lf) && lf.exists()) {
                deleted = deleted || runCatching { lf.delete() }.getOrDefault(false)
            }
            clearWatchedTimestamp(context, Uri.fromFile(lf).toString())
        }
        if (!publicUriStr.isNullOrBlank()) {
            clearWatchedTimestamp(context, publicUriStr)
            val uri = Uri.parse(publicUriStr)
            if (uri.scheme == "file" && uri.path != null) {
                val f = File(uri.path!!)
                if (isAppPrivateFile(context, f)) {
                    val res = runCatching { !f.exists() || f.delete() }.getOrDefault(false)
                    deleted = deleted || res
                }
            }
        }

        purgeJobLocalMetadataAndMarkRemoved(context, jobId, candidateUris)
        return deleted
    }

    fun recordWatched(context: Context, uriString: String) {
        if (uriString.startsWith("http", ignoreCase = true)) return
        val prefs = context.getSharedPreferences(PREF_WATCHED, 0)
        if (!prefs.contains("w_$uriString")) {
            prefs.edit().putLong("w_$uriString", System.currentTimeMillis()).apply()
        }
    }

    fun getWatchedTimestamp(context: Context, uriString: String): Long? {
        val prefs = context.getSharedPreferences(PREF_WATCHED, 0)
        val ts = prefs.getLong("w_$uriString", -1L)
        return if (ts > 0L) ts else null
    }

    fun clearWatchedTimestamp(context: Context, uriString: String) {
        context.getSharedPreferences(PREF_WATCHED, 0).edit().remove("w_$uriString").apply()
    }

    fun getKeepIds(context: Context): Set<String> =
        HashSet(context.getSharedPreferences(PREF_WATCHED, 0).getStringSet("keep_ids", emptySet()).orEmpty())

    fun toggleKeepId(context: Context, jobId: String): Boolean {
        val prefs = context.getSharedPreferences(PREF_WATCHED, 0)
        val next = HashSet(prefs.getStringSet("keep_ids", emptySet()).orEmpty())
        val kept = if (jobId in next) {
            next.remove(jobId)
            false
        } else {
            next.add(jobId)
            true
        }
        prefs.edit().putStringSet("keep_ids", next).commit()
        return kept
    }
}
