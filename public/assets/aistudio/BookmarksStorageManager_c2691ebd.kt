package com.example.fastdownloader

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

// [FIX-BOOKMARKS-FOLDERS] Structured bookmark model supporting custom folders and a PIN/Biometric-protected Private Vault
data class BookmarkEntry(
    val id: String,
    val title: String,
    val url: String,
    val folder: String = BookmarksStorageManager.FOLDER_DEFAULT,
    val isPrivate: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * [FIX-BOOKMARKS-FOLDERS] Persistent Bookmark & Folder manager with automatic migration from legacy flat SharedPreferences.
 * Supports custom folders, Private Vault isolation, individual edit/move/delete, batch multi-select operations, and Clear All.
 */
object BookmarksStorageManager {
    private const val PREF_STRUCTURED = "snagly_bookmarks_v2"
    private const val PREF_LEGACY = "bookmarks"
    private const val KEY_ITEMS = "items_json"
    private const val KEY_FOLDERS = "folders_json"
    private const val KEY_MIGRATED = "migrated_v1"

    const val FOLDER_ALL = "All Bookmarks"
    const val FOLDER_DEFAULT = "General"
    const val FOLDER_PRIVATE_VAULT = "Private Vault"

    private fun ensureMigrated(context: Context) {
        val prefs = context.getSharedPreferences(PREF_STRUCTURED, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_MIGRATED, false)) return

        val legacy = context.getSharedPreferences(PREF_LEGACY, Context.MODE_PRIVATE)
        val existingItems = loadAllInternal(context).toMutableList()
        val seenUrls = existingItems.map { it.url }.toHashSet()

        legacy.all.forEach { (url, value) ->
            if (url.isNotBlank() && url !in seenUrls) {
                val title = (value as? String)?.ifBlank { url } ?: url
                existingItems.add(
                    BookmarkEntry(
                        id = UUID.randomUUID().toString(),
                        title = title,
                        url = url,
                        folder = FOLDER_DEFAULT,
                        isPrivate = false,
                        createdAt = System.currentTimeMillis()
                    )
                )
                seenUrls.add(url)
            }
        }
        saveAllInternal(context, existingItems)
        if (getFolders(context).isEmpty()) {
            saveFoldersInternal(context, listOf(FOLDER_DEFAULT))
        }
        prefs.edit().putBoolean(KEY_MIGRATED, true).apply()
    }

    private fun loadAllInternal(context: Context): List<BookmarkEntry> {
        val raw = context.getSharedPreferences(PREF_STRUCTURED, Context.MODE_PRIVATE)
            .getString(KEY_ITEMS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url").trim()
                    if (url.isBlank()) continue
                    add(
                        BookmarkEntry(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = obj.optString("title").ifBlank { url },
                            url = url,
                            folder = obj.optString("folder").ifBlank { FOLDER_DEFAULT },
                            isPrivate = obj.optBoolean("isPrivate", false),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveAllInternal(context: Context, items: List<BookmarkEntry>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("url", item.url)
                    put("folder", item.folder)
                    put("isPrivate", item.isPrivate)
                    put("createdAt", item.createdAt)
                }
            )
        }
        context.getSharedPreferences(PREF_STRUCTURED, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }

    private fun saveFoldersInternal(context: Context, folders: List<String>) {
        val arr = JSONArray()
        folders.distinct().forEach { arr.put(it) }
        context.getSharedPreferences(PREF_STRUCTURED, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FOLDERS, arr.toString())
            .apply()
    }

    fun getAllBookmarks(context: Context): List<BookmarkEntry> {
        ensureMigrated(context)
        return loadAllInternal(context).sortedByDescending { it.createdAt }
    }

    fun getFolders(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREF_STRUCTURED, Context.MODE_PRIVATE)
            .getString(KEY_FOLDERS, null)
        val parsed = runCatching {
            if (raw.isNullOrBlank()) emptyList()
            else {
                val arr = JSONArray(raw)
                List(arr.length()) { i -> arr.optString(i).trim() }.filter { it.isNotBlank() }
            }
        }.getOrDefault(emptyList())
        return (listOf(FOLDER_DEFAULT) + parsed)
            .filter { !it.equals(FOLDER_PRIVATE_VAULT, ignoreCase = true) && !it.equals(FOLDER_ALL, ignoreCase = true) }
            .distinct()
    }

    fun createFolder(context: Context, name: String): Boolean {
        ensureMigrated(context)
        val clean = name.trim().take(40)
        if (clean.isBlank() || clean.equals(FOLDER_PRIVATE_VAULT, ignoreCase = true) || clean.equals(FOLDER_ALL, ignoreCase = true)) {
            return false
        }
        val current = getFolders(context)
        if (current.any { it.equals(clean, ignoreCase = true) }) return false
        saveFoldersInternal(context, current + clean)
        return true
    }

    fun isBookmarked(context: Context, url: String): Boolean {
        ensureMigrated(context)
        val normalized = url.trim()
        if (normalized.isBlank()) return false
        return loadAllInternal(context).any { it.url == normalized }
    }

    fun addOrToggleBookmark(
        context: Context,
        title: String,
        url: String,
        folder: String = FOLDER_DEFAULT,
        isPrivate: Boolean = false
    ): Boolean {
        ensureMigrated(context)
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return false
        val items = loadAllInternal(context).toMutableList()
        val existingIdx = items.indexOfFirst { it.url == cleanUrl }
        return if (existingIdx >= 0) {
            items.removeAt(existingIdx)
            saveAllInternal(context, items)
            context.getSharedPreferences(PREF_LEGACY, Context.MODE_PRIVATE).edit().remove(cleanUrl).apply()
            false
        } else {
            val resolvedFolder = if (isPrivate) FOLDER_PRIVATE_VAULT else folder.ifBlank { FOLDER_DEFAULT }
            items.add(
                0,
                BookmarkEntry(
                    id = UUID.randomUUID().toString(),
                    title = title.ifBlank { cleanUrl },
                    url = cleanUrl,
                    folder = resolvedFolder,
                    isPrivate = isPrivate,
                    createdAt = System.currentTimeMillis()
                )
            )
            saveAllInternal(context, items)
            true
        }
    }

    fun updateBookmark(context: Context, id: String, newTitle: String, newUrl: String): Boolean {
        ensureMigrated(context)
        val cleanUrl = newUrl.trim()
        if (cleanUrl.isBlank()) return false
        val items = loadAllInternal(context).map { item ->
            if (item.id == id) {
                item.copy(title = newTitle.trim().ifBlank { cleanUrl }, url = cleanUrl)
            } else {
                item
            }
        }
        saveAllInternal(context, items)
        return true
    }

    fun moveBookmarks(context: Context, ids: Set<String>, targetFolder: String, moveToPrivateVault: Boolean) {
        ensureMigrated(context)
        if (ids.isEmpty()) return
        val resolvedFolder = if (moveToPrivateVault) FOLDER_PRIVATE_VAULT else targetFolder.ifBlank { FOLDER_DEFAULT }
        if (!moveToPrivateVault && resolvedFolder !in getFolders(context)) {
            createFolder(context, resolvedFolder)
        }
        val items = loadAllInternal(context).map { item ->
            if (item.id in ids) {
                item.copy(folder = resolvedFolder, isPrivate = moveToPrivateVault)
            } else {
                item
            }
        }
        saveAllInternal(context, items)
    }

    fun deleteBookmarks(context: Context, ids: Set<String>) {
        ensureMigrated(context)
        if (ids.isEmpty()) return
        val remaining = loadAllInternal(context).filterNot { it.id in ids }
        saveAllInternal(context, remaining)
    }

    // [FIX-BOOKMARKS-CLEAR-ALL] Clears all bookmarks only after explicit user confirmation dialog
    fun clearAllBookmarks(context: Context, includePrivateVault: Boolean = true) {
        ensureMigrated(context)
        val remaining = if (includePrivateVault) {
            emptyList()
        } else {
            loadAllInternal(context).filter { it.isPrivate }
        }
        saveAllInternal(context, remaining)
        if (includePrivateVault) {
            context.getSharedPreferences(PREF_LEGACY, Context.MODE_PRIVATE).edit().clear().apply()
        }
    }
}
