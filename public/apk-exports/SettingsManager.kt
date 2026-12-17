package com.example.fastdownloader

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

private val Context.dataStore by preferencesDataStore(name = "snagly_prefs")

enum class MaxResolution(val height: Int, val label: String, val shortLabel: String) {
    BEST(9999, "Best Available", "Best"),
    P2160(2160, "4K Ultra HD (2160p)", "4K"),
    P1080(1080, "1080p Full HD", "1080p"),
    P720(720, "720p HD", "720p"),
    P480(480, "480p Data Saver", "480p"),
    AUDIO_ONLY(0, "Audio Only (M4A)", "Audio");

    companion object {
        fun fromHeight(height: Int): MaxResolution =
            entries.find { it.height == height } ?: BEST
    }
}

enum class AccentTheme(
    val label: String,
    val darkPrimary: Color,
    val lightPrimary: Color,
    val containerDark: Color,
    val containerLight: Color,
    val heroTint: Color
) {
    SNAGLY_BLUE(
        label = "Blue",
        darkPrimary = Color(0xFF3B82F6),
        lightPrimary = Color(0xFF2563EB),
        containerDark = Color(0xFF172554),
        containerLight = Color(0xFFDBEAFE),
        heroTint = Color(0xFF172554)
    ),
    OCEAN_TEAL(
        label = "Ocean Teal",
        darkPrimary = Color(0xFF14B8A6),
        lightPrimary = Color(0xFF0D9488),
        containerDark = Color(0xFF133836),
        containerLight = Color(0xFFCCFBF1),
        heroTint = Color(0xFF133836)
    ),
    ROYAL_VIOLET(
        label = "Violet",
        darkPrimary = Color(0xFF8B5CF6),
        lightPrimary = Color(0xFF7C3AED),
        containerDark = Color(0xFF2E1065),
        containerLight = Color(0xFFEDE9FE),
        heroTint = Color(0xFF2E1065)
    ),
    EMERALD(
        label = "Emerald",
        darkPrimary = Color(0xFF10B981),
        lightPrimary = Color(0xFF059669),
        containerDark = Color(0xFF064E3B),
        containerLight = Color(0xFFD1FAE5),
        heroTint = Color(0xFF064E3B)
    ),
    CORAL(
        label = "Coral",
        darkPrimary = Color(0xFFF43F5E),
        lightPrimary = Color(0xFFE11D48),
        containerDark = Color(0xFF4C0519),
        containerLight = Color(0xFFFFE4E6),
        heroTint = Color(0xFF4C0519)
    );

    companion object {
        fun fromName(name: String?): AccentTheme = when (name) {
            "SUNSET_AMBER" -> CORAL
            else -> entries.find { it.name == name } ?: SNAGLY_BLUE
        }
    }
}

enum class UserAgentProfile(val label: String, val ua: String) {
    // [FIX-OAUTH-UA] Clean Chrome Android Mobile UA without '; wv' or 'Version/4.0' so Google OAuth, Instagram, and X never reject WebView
    MOBILE_CHROME(
        "Mobile Chrome",
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    ),
    DESKTOP_CHROME(
        "Desktop Chrome",
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    ),
    FIREFOX_PRIVACY(
        "Firefox Privacy",
        "Mozilla/5.0 (X11; Linux x86_64; rv:133.0) Gecko/20100101 Firefox/133.0"
    );

    fun resolveUserAgent(context: Context): String {
        if (this != MOBILE_CHROME) return ua
        return runCatching {
            val raw = android.webkit.WebSettings.getDefaultUserAgent(context)
            val chromeMajor = Regex("Chrome/(\\d+)").find(raw)?.groupValues?.get(1)?.toIntOrNull()
            val effectiveMajor = if (chromeMajor != null && chromeMajor >= 131) chromeMajor else 131
            // [FIX-OAUTH-UA] Always build a clean Chrome Mobile UA (never includes '; wv' or 'Version/4.0')
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$effectiveMajor.0.0.0 Mobile Safari/537.36"
        }.getOrDefault(ua)
    }

    companion object {
        fun fromName(name: String?): UserAgentProfile =
            entries.find { it.name == name } ?: MOBILE_CHROME
    }
}

// [FIX-THEME-LIGHT-DEFAULT] 3-way app theme mode defaulting to LIGHT on fresh installs while supporting DARK and SYSTEM (Auto)
enum class AppThemeMode(val id: String, val label: String) {
    LIGHT("light", "Light"),
    DARK("dark", "Dark"),
    SYSTEM("system", "System Default");

    companion object {
        fun fromId(raw: String?): AppThemeMode =
            entries.find { it.id.equals(raw, ignoreCase = true) } ?: LIGHT
    }
}

/**
 * [FIX-SEARCH-BRANDS] Built-in search engines shown inside the URL bar icon selector popup with authentic brand logos.
 * The user's selection is persisted in DataStore and shared across Home & webpage bars.
 */
enum class SearchEngine(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val badgeColorHex: Long,
    val searchUrlPrefix: String,
    val homeUrl: String
) {
    GOOGLE(
        id = "google",
        displayName = "Google",
        shortBadge = "G",
        badgeColorHex = 0xFF4285F4,
        searchUrlPrefix = "https://www.google.com/search?q=",
        homeUrl = "https://www.google.com"
    ),
    DUCKDUCKGO(
        id = "duckduckgo",
        displayName = "DuckDuckGo",
        shortBadge = "D",
        badgeColorHex = 0xFFDE5833,
        searchUrlPrefix = "https://duckduckgo.com/?q=",
        homeUrl = "https://duckduckgo.com"
    ),
    BING(
        id = "bing",
        displayName = "Bing",
        shortBadge = "b",
        badgeColorHex = 0xFF008373,
        searchUrlPrefix = "https://www.bing.com/search?q=",
        homeUrl = "https://www.bing.com"
    ),
    BRAVE(
        id = "brave",
        displayName = "Brave Search",
        shortBadge = "B",
        badgeColorHex = 0xFFFB542B,
        searchUrlPrefix = "https://search.brave.com/search?q=",
        homeUrl = "https://search.brave.com"
    ),
    YANDEX(
        id = "yandex",
        displayName = "Yandex",
        shortBadge = "Ya",
        badgeColorHex = 0xFFFC3F1D,
        searchUrlPrefix = "https://yandex.com/search/?text=",
        homeUrl = "https://yandex.com"
    );

    companion object {
        fun fromId(raw: String?): SearchEngine =
            entries.find { it.id.equals(raw, ignoreCase = true) } ?: GOOGLE
    }
}

private object PinCrypto {
    private val rng = SecureRandom()

    fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        rng.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun sha256Bytes(saltHex: String, secret: String): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(saltHex.toByteArray(Charsets.UTF_8))
        md.update(':'.code.toByte())
        md.update(secret.toByteArray(Charsets.UTF_8))
        return md.digest()
    }

    fun sha256Hex(saltHex: String, secret: String): String =
        sha256Bytes(saltHex, secret).joinToString("") { "%02x".format(it) }

    fun verifyHex(saltHex: String, expectedHashHex: String, candidate: String): Boolean {
        if (saltHex.isBlank() || expectedHashHex.isBlank()) return false
        val actual = sha256Bytes(saltHex, candidate)
        val expected = hexToBytes(expectedHashHex) ?: return false
        return MessageDigest.isEqual(actual, expected)
    }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return runCatching {
            ByteArray(hex.length / 2) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }
}

class SettingsManager(private val context: Context) {
    // FIX: Mirror "Show in notification bar" preference in SharedPreferences so background workers read it synchronously with zero delay while DataStore remains the Compose source of truth
    companion object {
        private const val PREF_NOTIF_SYNC = "snagly_notif_prefs"
        private const val KEY_SHOW_DOWNLOAD_NOTIFICATIONS = "show_download_notifications"

        fun isShowDownloadNotificationsEnabled(context: Context): Boolean {
            return context.applicationContext
                .getSharedPreferences(PREF_NOTIF_SYNC, Context.MODE_PRIVATE)
                .getBoolean(KEY_SHOW_DOWNLOAD_NOTIFICATIONS, true)
        }

        private fun syncShowDownloadNotificationsMirror(context: Context, enabled: Boolean) {
            context.applicationContext
                .getSharedPreferences(PREF_NOTIF_SYNC, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_SHOW_DOWNLOAD_NOTIFICATIONS, enabled)
                .commit()
        }
    }

    private val maxResKey = intPreferencesKey("max_resolution_height")
    private val fastModeKey = booleanPreferencesKey("aria2_fast_mode")
    private val darkThemeKey = booleanPreferencesKey("dark_theme_enabled")
    // [FIX-THEME-LIGHT-DEFAULT] Persist explicit 3-way theme mode (light / dark / system) defaulting to LIGHT
    private val themeModeKey = stringPreferencesKey("app_theme_mode")
    // [FIX-FONT-SIZE] Persist webpage text zoom percentage (75..150, default 100%) across sessions
    private val textZoomKey = intPreferencesKey("webpage_text_zoom_pct")
    // [FIX-TRANSLATE-PAGE] Persist preferred target translation language code (defaults to device locale)
    private val translateLangKey = stringPreferencesKey("webpage_translate_lang")
    private val accentThemeKey = stringPreferencesKey("accent_theme")
    private val uaProfileKey = stringPreferencesKey("user_agent_profile")
    private val searchEngineKey = stringPreferencesKey("selected_search_engine")
    private val sortBiggestFirstKey = booleanPreferencesKey("sort_biggest_first")
    private val hideSmallClipsKey = booleanPreferencesKey("hide_small_clips")
    private val saveProgressKey = booleanPreferencesKey("save_playback_progress")
    private val pinHomeKey = booleanPreferencesKey("pin_home_button")
    private val vaultPinKey = stringPreferencesKey("vault_pin") // legacy fallback migration only
    private val vaultPinHashKey = stringPreferencesKey("vault_pin_hash")
    private val vaultPinSaltKey = stringPreferencesKey("vault_pin_salt")
    private val vaultPinLengthKey = intPreferencesKey("vault_pin_len")
    private val hasCustomPinKey = booleanPreferencesKey("has_custom_pin")
    private val recoveryQuestionKey = stringPreferencesKey("pin_recovery_question")
    private val recoverySaltKey = stringPreferencesKey("pin_recovery_salt")
    private val recoveryHashKey = stringPreferencesKey("pin_recovery_hash")
    private val biometricLockKey = booleanPreferencesKey("biometric_vault_lock")
    private val backgroundPlayKey = booleanPreferencesKey("background_audio_play")
    private val hideInRecentsKey = booleanPreferencesKey("hide_vault_in_recents")
    private val shakeToHideKey = booleanPreferencesKey("private_shake_to_hide")
    private val legacyShakeToHideKey = booleanPreferencesKey("panic_shake_to_hide")
    private val privateMinimizeKey = booleanPreferencesKey("private_minimize_app")
    private val legacyPrivateMinimizeKey = booleanPreferencesKey("panic_minimize_app")
    private val audioFormatKey = stringPreferencesKey("audio_download_format")
    private val autoDeleteModeKey = stringPreferencesKey("auto_delete_watched_mode")
    private val autoDeleteIncludePrivateKey = booleanPreferencesKey("auto_delete_include_private")
    private val autoDeleteConfirmedKey = booleanPreferencesKey("auto_delete_confirmed_once")
    private val halfScreenSwipeKey = booleanPreferencesKey("player_half_screen_swipe")
    // FIX: Persist Downloads tab "Show in notification bar" preference permanently (default ON)
    private val showDownloadNotificationsKey = booleanPreferencesKey(KEY_SHOW_DOWNLOAD_NOTIFICATIONS)

    val maxResolutionFlow: Flow<MaxResolution> = context.dataStore.data.map { prefs ->
        MaxResolution.fromHeight(prefs[maxResKey] ?: MaxResolution.BEST.height)
    }

    val fastModeFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[fastModeKey] ?: true
    }

    // [FIX-THEME-LIGHT-DEFAULT] Default fresh installs to Light Theme (AppThemeMode.LIGHT) instead of Dark
    val themeModeFlow: Flow<AppThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[themeModeKey]
        if (!raw.isNullOrBlank()) {
            AppThemeMode.fromId(raw)
        } else {
            AppThemeMode.LIGHT
        }
    }

    // [FIX-THEME-LIGHT-DEFAULT] Legacy boolean flow stays synchronized with themeModeFlow (Light default)
    val darkThemeFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        val raw = prefs[themeModeKey]
        when (raw) {
            AppThemeMode.DARK.id -> true
            AppThemeMode.LIGHT.id -> false
            else -> prefs[darkThemeKey] ?: false
        }
    }

    // [FIX-FONT-SIZE] Emits webpage text scaling percentage clamped to 75..150 (100% default)
    val textZoomFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[textZoomKey] ?: 100).coerceIn(75, 150)
    }

    // [FIX-TRANSLATE-PAGE] Emits target translation language code, defaulting to device locale language
    val translateLangFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[translateLangKey]?.takeIf { it.isNotBlank() }
            ?: Locale.getDefault().language.lowercase(Locale.ROOT).ifBlank { "en" }
    }

    val accentThemeFlow: Flow<AccentTheme> = context.dataStore.data.map { prefs ->
        AccentTheme.fromName(prefs[accentThemeKey])
    }

    val userAgentProfileFlow: Flow<UserAgentProfile> = context.dataStore.data.map { prefs ->
        UserAgentProfile.fromName(prefs[uaProfileKey])
    }

    // Stream emitting currently chosen search engine (defaults to Google)
    val searchEngineFlow: Flow<SearchEngine> = context.dataStore.data.map { prefs ->
        SearchEngine.fromId(prefs[searchEngineKey])
    }

    val sortBiggestFirstFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[sortBiggestFirstKey] ?: true
    }

    val hideSmallClipsFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[hideSmallClipsKey] ?: true
    }

    val saveProgressFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[saveProgressKey] ?: true
    }

    val pinHomeFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[pinHomeKey] ?: false
    }

    val vaultPinLengthFlow: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[vaultPinLengthKey] ?: prefs[vaultPinKey]?.length ?: 4).coerceIn(4, 6)
    }

    val hasCustomPinFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[hasCustomPinKey] ?: (!prefs[vaultPinHashKey].isNullOrBlank() || !prefs[vaultPinKey].isNullOrBlank())
    }

    val recoveryQuestionFlow: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[recoveryQuestionKey].orEmpty()
    }

    val biometricLockFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[biometricLockKey] ?: false
    }

    val backgroundPlayFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[backgroundPlayKey] ?: true
    }

    val hideInRecentsFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[hideInRecentsKey] ?: false
    }

    val shakeToHideFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[shakeToHideKey] ?: prefs[legacyShakeToHideKey] ?: false
    }

    val privateMinimizeFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[privateMinimizeKey] ?: prefs[legacyPrivateMinimizeKey] ?: false
    }

    val audioFormatFlow: Flow<String> = context.dataStore.data.map { prefs ->
        (prefs[audioFormatKey] ?: "m4a").lowercase(Locale.ROOT).let { if (it == "mp3") "mp3" else "m4a" }
    }

    val autoDeleteModeFlow: Flow<String> = context.dataStore.data.map { prefs ->
        when (prefs[autoDeleteModeKey]) {
            "ask", "24h" -> prefs[autoDeleteModeKey]!!
            else -> "off"
        }
    }

    val autoDeleteIncludePrivateFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[autoDeleteIncludePrivateKey] ?: false
    }

    val autoDeleteConfirmedFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[autoDeleteConfirmedKey] ?: false
    }

    val halfScreenSwipeFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[halfScreenSwipeKey] ?: false
    }

    // FIX: Emits Downloads tab "Show in notification bar" state (defaults to ON)
    val showDownloadNotificationsFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[showDownloadNotificationsKey] ?: true
    }

    suspend fun setMaxResolution(resolution: MaxResolution) {
        context.dataStore.edit { prefs -> prefs[maxResKey] = resolution.height }
    }

    suspend fun setFastMode(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[fastModeKey] = enabled }
    }

    // [FIX-THEME-LIGHT-DEFAULT] Persist 3-way theme mode (Light / Dark / System Default) cleanly
    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[themeModeKey] = mode.id
            if (mode != AppThemeMode.SYSTEM) {
                prefs[darkThemeKey] = (mode == AppThemeMode.DARK)
            }
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        setThemeMode(if (enabled) AppThemeMode.DARK else AppThemeMode.LIGHT)
    }

    // [FIX-FONT-SIZE] Persist user-selected webpage text zoom (75%..150%) for immediate WebView scaling
    suspend fun setTextZoom(percent: Int) {
        context.dataStore.edit { prefs -> prefs[textZoomKey] = percent.coerceIn(75, 150) }
    }

    // [FIX-TRANSLATE-PAGE] Persist preferred webpage translation target language code
    suspend fun setTranslateLang(langCode: String) {
        val clean = langCode.trim().lowercase(Locale.ROOT).ifBlank { "en" }
        context.dataStore.edit { prefs -> prefs[translateLangKey] = clean }
    }

    suspend fun setAccentTheme(theme: AccentTheme) {
        context.dataStore.edit { prefs -> prefs[accentThemeKey] = theme.name }
    }

    suspend fun setUserAgentProfile(profile: UserAgentProfile) {
        context.dataStore.edit { prefs -> prefs[uaProfileKey] = profile.name }
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.dataStore.edit { prefs -> prefs[searchEngineKey] = engine.id }
    }

    suspend fun setSortBiggestFirst(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[sortBiggestFirstKey] = enabled }
    }

    suspend fun setHideSmallClips(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[hideSmallClipsKey] = enabled }
    }

    suspend fun setSaveProgress(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[saveProgressKey] = enabled }
    }

    suspend fun setPinHome(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[pinHomeKey] = enabled }
    }

    suspend fun setVaultPin(pin: String) {
        val cleanPin = pin.trim()
        val salt = PinCrypto.generateSaltHex()
        val hash = PinCrypto.sha256Hex(salt, cleanPin)
        context.dataStore.edit { prefs ->
            prefs[vaultPinSaltKey] = salt
            prefs[vaultPinHashKey] = hash
            prefs[vaultPinLengthKey] = cleanPin.length.coerceIn(4, 6)
            prefs[hasCustomPinKey] = true
            prefs.remove(vaultPinKey)
        }
    }

    suspend fun verifyVaultPin(candidate: String): Boolean {
        val prefs = context.dataStore.data.first()
        val hash = prefs[vaultPinHashKey]
        val salt = prefs[vaultPinSaltKey]
        if (!hash.isNullOrBlank() && !salt.isNullOrBlank()) {
            return PinCrypto.verifyHex(salt, hash, candidate)
        }
        val legacyPlain = prefs[vaultPinKey] ?: "1234"
        val ok = MessageDigest.isEqual(
            legacyPlain.toByteArray(Charsets.UTF_8),
            candidate.toByteArray(Charsets.UTF_8)
        )
        if (ok && prefs[vaultPinKey] != null) {
            setVaultPin(legacyPlain)
        }
        return ok
    }

    suspend fun setRecoveryQuestion(question: String, answer: String) {
        val q = question.trim()
        val a = answer.trim().lowercase(Locale.ROOT)
        if (q.isBlank() || a.isBlank()) return
        val salt = PinCrypto.generateSaltHex()
        val hash = PinCrypto.sha256Hex(salt, a)
        context.dataStore.edit { prefs ->
            prefs[recoveryQuestionKey] = q
            prefs[recoverySaltKey] = salt
            prefs[recoveryHashKey] = hash
        }
    }

    suspend fun verifyRecoveryAnswer(answer: String): Boolean {
        val prefs = context.dataStore.data.first()
        val salt = prefs[recoverySaltKey] ?: return false
        val hash = prefs[recoveryHashKey] ?: return false
        return PinCrypto.verifyHex(salt, hash, answer.trim().lowercase(Locale.ROOT))
    }

    suspend fun setBiometricLock(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[biometricLockKey] = enabled }
    }

    suspend fun setBackgroundPlay(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[backgroundPlayKey] = enabled }
    }

    suspend fun setHideInRecents(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[hideInRecentsKey] = enabled }
    }

    suspend fun setShakeToHide(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[shakeToHideKey] = enabled }
    }

    suspend fun setPrivateMinimize(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[privateMinimizeKey] = enabled }
    }

    suspend fun setAudioFormat(format: String) {
        val clean = if (format.equals("mp3", ignoreCase = true)) "mp3" else "m4a"
        context.dataStore.edit { prefs -> prefs[audioFormatKey] = clean }
    }

    suspend fun setAutoDeleteMode(mode: String) {
        val clean = when (mode) {
            "ask", "24h" -> mode
            else -> "off"
        }
        context.dataStore.edit { prefs -> prefs[autoDeleteModeKey] = clean }
    }

    suspend fun setAutoDeleteIncludePrivate(include: Boolean) {
        context.dataStore.edit { prefs -> prefs[autoDeleteIncludePrivateKey] = include }
    }

    suspend fun markAutoDeleteConfirmed() {
        context.dataStore.edit { prefs -> prefs[autoDeleteConfirmedKey] = true }
    }

    suspend fun setHalfScreenSwipe(enabled: Boolean) {
        context.dataStore.edit { prefs -> prefs[halfScreenSwipeKey] = enabled }
    }

    // FIX: Save "Show in notification bar" toggle synchronously to SharedPreferences first so in-flight workers observe it immediately, then persist in DataStore
    suspend fun setShowDownloadNotifications(enabled: Boolean) {
        syncShowDownloadNotificationsMirror(context, enabled)
        context.dataStore.edit { prefs -> prefs[showDownloadNotificationsKey] = enabled }
    }

    suspend fun resetAllSettings() {
        syncShowDownloadNotificationsMirror(context, true)
        context.dataStore.edit { prefs ->
            // [FIX-THEME-LIGHT-DEFAULT] Resetting settings restores the default Light theme and 100% text zoom
            prefs[themeModeKey] = AppThemeMode.LIGHT.id
            prefs[darkThemeKey] = false
            prefs[textZoomKey] = 100
            prefs[translateLangKey] = Locale.getDefault().language.lowercase(Locale.ROOT).ifBlank { "en" }
            prefs[accentThemeKey] = AccentTheme.SNAGLY_BLUE.name
            prefs[maxResKey] = MaxResolution.BEST.height
            prefs[fastModeKey] = true
            prefs[uaProfileKey] = UserAgentProfile.MOBILE_CHROME.name
            prefs[searchEngineKey] = SearchEngine.GOOGLE.id
            prefs[sortBiggestFirstKey] = true
            prefs[hideSmallClipsKey] = true
            prefs[saveProgressKey] = true
            prefs[pinHomeKey] = false
            prefs[biometricLockKey] = false
            prefs[backgroundPlayKey] = true
            prefs[hideInRecentsKey] = false
            prefs[shakeToHideKey] = false
            prefs[privateMinimizeKey] = false
            prefs[audioFormatKey] = "m4a"
            prefs[autoDeleteModeKey] = "off"
            prefs[autoDeleteIncludePrivateKey] = false
            prefs[halfScreenSwipeKey] = false
            prefs[showDownloadNotificationsKey] = true
        }
    }
}
