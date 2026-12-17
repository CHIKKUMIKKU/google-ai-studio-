package com.example.fastdownloader

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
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

    /**
     * [FIX-NO-DOUBLE-STORAGE] Explicit user action (single Save or bulk Save All): exports a browser-stored
     * video to public Android system Files (`Downloads/Snagly`), verifies the MediaStore write succeeded,
     * and deletes the internal app-private copy immediately so zero double storage occurs.
     */
    suspend fun exportInternalJobToSystemFiles(
        context: Context,
        jobId: String,
        currentUriStr: String?,
        folderName: String? = null
    ): VaultMoveResult = withContext(Dispatchers.IO) {
        runCatching {
            val resolvedUri = resolvePlayableUri(context, jobId, currentUriStr)
                ?: return@withContext VaultMoveResult(false, "Downloaded file not found")
            if (isExportedToSystemFiles(context, jobId, resolvedUri)) {
                return@withContext VaultMoveResult(true, "Saved to Device", resolvedUri)
            }
            val parsed = Uri.parse(resolvedUri)
            val libPath = getInternalLibraryPath(context, jobId)
            val srcFile = parsed.path?.let { File(it) }
                ?: libPath?.let { File(it) }
                ?: return@withContext VaultMoveResult(false, "Cannot locate browser file")
            if (!srcFile.exists()) {
                return@withContext VaultMoveResult(false, "Downloaded file is missing")
            }

            val (_, exportedUri) = exportFileToPublicDownloads(context, srcFile, folderName)
            if (exportedUri.isNullOrBlank()) {
                return@withContext VaultMoveResult(false, "Failed to write to System Files")
            }

            // [FIX-NO-DOUBLE-STORAGE] Verify the exported public URI is readable before deleting the internal copy
            val exportVerified = runCatching {
                val u = Uri.parse(exportedUri)
                if (u.scheme == "file" && u.path != null) {
                    val f = File(u.path!!)
                    f.exists() && f.length() > 0L
                } else {
                    context.contentResolver.openAssetFileDescriptor(u, "r")?.use { it.length != 0L } ?: false
                }
            }.getOrDefault(false)

            if (!exportVerified) {
                return@withContext VaultMoveResult(false, "Could not verify saved file on device")
            }

            // [FIX-NO-DOUBLE-STORAGE] Permanently delete the internal app-private copy and any cached lib_path copy
            runCatching { srcFile.delete() }
            if (!libPath.isNullOrBlank() && libPath != srcFile.absolutePath) {
                runCatching { File(libPath).delete() }
            }
            context.getSharedPreferences(PREF_LIBRARY, 0).edit()
                .putBoolean("sys_moved_$jobId", true)
                .putString("sys_uri_$jobId", exportedUri)
                .remove("lib_path_$jobId")
                .commit()

            VaultMoveResult(true, "Saved to Device", exportedUri)
        }.getOrElse { e ->
            VaultMoveResult(false, e.message ?: "Unable to save file to device")
        }
    }

    /**
     * Moves or copies a completed download into a user-chosen Android Scoped Storage directory
     * picked via Storage Access Framework (`ActivityResultContracts.OpenDocumentTree`).
     */
    suspend fun exportJobToDocumentTree(
        context: Context,
        jobId: String,
        currentUriStr: String?,
        treeUri: Uri
    ): VaultMoveResult = withContext(Dispatchers.IO) {
        runCatching {
            val resolvedUri = resolvePlayableUri(context, jobId, currentUriStr)
                ?: return@withContext VaultMoveResult(false, "Downloaded file not found")
            val dir = DocumentFile.fromTreeUri(context, treeUri)
                ?: return@withContext VaultMoveResult(false, "Selected folder is unavailable")
            val (origName, _) = querySourceMeta(context, resolvedUri)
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

            val srcUri = Uri.parse(resolvedUri)
            val input = if (srcUri.scheme == "file" && srcUri.path != null) {
                File(srcUri.path!!).inputStream()
            } else {
                context.contentResolver.openInputStream(srcUri)
            } ?: return@withContext VaultMoveResult(false, "Cannot read source file")

            input.use { ins ->
                context.contentResolver.openOutputStream(destDoc.uri)?.use { outs ->
                    ins.copyTo(outs, 64 * 1024)
                } ?: return@withContext VaultMoveResult(false, "Cannot write to selected folder")
            }

            if (srcUri.scheme == "file" && srcUri.path != null && !isVaultUri(resolvedUri)) {
                runCatching { File(srcUri.path!!).delete() }
            }
            context.getSharedPreferences(PREF_LIBRARY, 0).edit()
                .putBoolean("sys_moved_$jobId", true)
                .putString("sys_uri_$jobId", destDoc.uri.toString())
                .remove("lib_path_$jobId")
                .commit()

            VaultMoveResult(true, "Moved $uniqueName to selected folder", destDoc.uri.toString())
        }.getOrElse { e ->
            VaultMoveResult(false, e.message ?: "Unable to move file to selected folder")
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

    fun deleteJobMedia(context: Context, jobId: String, publicUriStr: String?): Boolean {
        val prefs = context.getSharedPreferences(PREF_VAULT, 0)
        val libPrefs = context.getSharedPreferences(PREF_LIBRARY, 0)
        val vaultPath = prefs.getString("path_$jobId", null)
        val libPath = libPrefs.getString("lib_path_$jobId", null)
        val sysUriStr = libPrefs.getString("sys_uri_$jobId", null)
        var deleted = false
        if (!vaultPath.isNullOrBlank()) {
            val f = File(vaultPath)
            if (f.exists()) deleted = f.delete()
            clearWatchedTimestamp(context, Uri.fromFile(f).toString())
        }
        if (!libPath.isNullOrBlank()) {
            val lf = File(libPath)
            if (lf.exists()) deleted = deleted || lf.delete()
            clearWatchedTimestamp(context, Uri.fromFile(lf).toString())
        }
        val targetsToDelete = listOfNotNull(publicUriStr, sysUriStr).distinct()
        targetsToDelete.forEach { targetUriStr ->
            clearWatchedTimestamp(context, targetUriStr)
            val uri = Uri.parse(targetUriStr)
            if (uri.scheme == "file" && uri.path != null) {
                val f = File(uri.path!!)
                val res = runCatching { !f.exists() || f.delete() }.getOrDefault(false)
                deleted = deleted || res
                runCatching {
                    MediaScannerConnection.scanFile(context, arrayOf(f.absolutePath), null, null)
                }
            } else {
                var physicalPath: String? = null
                runCatching {
                    context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
                        if (c.moveToFirst()) {
                            val idx = c.getColumnIndex(MediaStore.MediaColumns.DATA)
                            if (idx >= 0) physicalPath = c.getString(idx)
                        }
                    }
                }
                val res = runCatching { context.contentResolver.delete(uri, null, null) > 0 }.getOrDefault(false)
                val physRes = if (!physicalPath.isNullOrBlank()) {
                    runCatching {
                        val pf = File(physicalPath!!)
                        !pf.exists() || pf.delete()
                    }.getOrDefault(false)
                } else false
                deleted = deleted || res || physRes
            }
        }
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
