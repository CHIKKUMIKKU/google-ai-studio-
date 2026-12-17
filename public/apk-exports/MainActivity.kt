package com.example.fastdownloader

import android.Manifest
import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.text.format.DateFormat
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.GTranslate
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkQuery
import androidx.work.workDataOf
import com.yausername.youtubedl_android.YoutubeDL
import android.content.ContentValues
import android.content.ContextWrapper
import android.provider.MediaStore
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.abs

// Internal feature toggle: keep direct URL video detection engine in app code, hidden from user UI
private const val SHOW_MANUAL_LINK_DETECTOR = false

tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}

// Unified color theme matched to https://www.snagly.video/
private fun buildSnaglyDarkScheme(accent: AccentTheme) = darkColorScheme(
    primary = accent.darkPrimary,
    onPrimary = Color.White,
    primaryContainer = accent.containerDark,
    onPrimaryContainer = accent.darkPrimary,
    background = Color(0xFF0B1120),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF0F172A),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1E293B),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155),
    error = Color(0xFFEF4444)
)

private fun buildSnaglyLightScheme(accent: AccentTheme) = lightColorScheme(
    primary = accent.lightPrimary,
    onPrimary = Color.White,
    primaryContainer = accent.containerLight,
    onPrimaryContainer = accent.lightPrimary,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626)
)

private val BaseTypography = Typography()
private val SnaglyTypography = BaseTypography.copy(
    titleLarge = BaseTypography.titleLarge.copy(fontSize = 24.sp, lineHeight = 30.sp),
    titleMedium = BaseTypography.titleMedium.copy(fontSize = 18.sp, lineHeight = 25.sp),
    titleSmall = BaseTypography.titleSmall.copy(fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = BaseTypography.bodyLarge.copy(fontSize = 17.5.sp, lineHeight = 25.sp),
    bodyMedium = BaseTypography.bodyMedium.copy(fontSize = 15.5.sp, lineHeight = 22.sp),
    bodySmall = BaseTypography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 18.sp),
    labelLarge = BaseTypography.labelLarge.copy(fontSize = 15.5.sp, lineHeight = 21.sp),
    labelMedium = BaseTypography.labelMedium.copy(fontSize = 13.5.sp, lineHeight = 18.sp),
    labelSmall = BaseTypography.labelSmall.copy(fontSize = 12.5.sp, lineHeight = 17.sp)
)

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        val shared = if (savedInstanceState == null && intent?.action == Intent.ACTION_SEND) {
            findUrl(intent.getStringExtra(Intent.EXTRA_TEXT))
        } else null

        setContent {
            val context = LocalContext.current
            val view = LocalView.current
            val settings = remember { SettingsManager(context) }
            // [FIX-THEME-LIGHT-DEFAULT] Default fresh installs to Light Theme while supporting Light / Dark / System Default
            val themeMode by settings.themeModeFlow.collectAsState(initial = AppThemeMode.LIGHT)
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeMode) {
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
                AppThemeMode.SYSTEM -> systemDark
            }
            val accentTheme by settings.accentThemeFlow.collectAsState(initial = AccentTheme.SNAGLY_BLUE)

            SideEffect {
                val win = (view.context as? Activity)?.window
                if (win != null) {
                    win.statusBarColor = Color.Transparent.toArgb()
                    win.navigationBarColor = Color.Transparent.toArgb()
                    val insetsCtrl = WindowCompat.getInsetsController(win, view)
                    insetsCtrl.isAppearanceLightStatusBars = !darkTheme
                    insetsCtrl.isAppearanceLightNavigationBars = !darkTheme
                }
            }

            MaterialTheme(
                colorScheme = if (darkTheme) {
                    buildSnaglyDarkScheme(accentTheme)
                } else {
                    buildSnaglyLightScheme(accentTheme)
                },
                typography = SnaglyTypography
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SnaglyApp(shared, settings, themeMode, darkTheme, accentTheme)
                }
            }
        }
    }
}

fun findUrl(text: String?): String? = text?.let { Regex("https?://\\S+").find(it)?.value }

fun enqueue(
    context: Context,
    url: String,
    height: Int,
    fastAria: Boolean = true,
    media: String? = null,
    title: String? = null,
    agent: String? = null,
    referer: String? = null,
    knownSize: Long = 0L,
    audioUrl: String? = null,
    folder: String? = null,
    audioFormat: String = "m4a",
    isPrivate: Boolean = false
) {
    // FIX: Block video downloads from YouTube, paid streaming sites, Amazon Prime Video pages, embedded streaming CDNs, or DRM URLs
    if (RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(url, referer) ||
        RestrictedMediaPolicy.isDrmUrl(url) ||
        (!audioUrl.isNullOrBlank() && (RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(audioUrl, referer) || RestrictedMediaPolicy.isDrmUrl(audioUrl)))
    ) {
        toast(context, "Video downloads are not available on this site")
        return
    }
    val effectivePrivate = isPrivate || folder == "__private__"
    val effectiveFolder = folder?.takeIf { it != "__private__" && it.isNotBlank() }
    val resumeKey = computeResumeKey(url, height, audioUrl)
    val wm = WorkManager.getInstance(context)
    val alreadyActive = runCatching {
        val activeQuery = WorkQuery.Builder
            .fromTags(listOf("video_download"))
            .addStates(listOf(WorkInfo.State.RUNNING, WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED))
            .build()
        wm.getWorkInfos(activeQuery).get().any { info ->
            saved(context, info.id)?.getOrNull(10) == resumeKey
        }
    }.getOrDefault(false)
    if (alreadyActive) {
        toast(context, "Already downloading")
        return
    }

    var size = 0
    val streams = media.orEmpty().lines().filter { size += it.length; size < 5000 }.joinToString("\n")
    val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()
    val request = OneTimeWorkRequestBuilder<AutoDownloadWorker>()
        .addTag("video_download")
        .setConstraints(constraints)
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
        .setInputData(
            workDataOf(
                "URL" to url,
                "MAX_HEIGHT" to height,
                "FAST_ARIA" to fastAria,
                "MEDIA" to streams,
                "PAGE_TITLE" to title,
                "AGENT" to agent,
                "REFERER" to referer,
                "KNOWN_SIZE" to knownSize,
                "AUDIO_URL" to audioUrl,
                "FOLDER" to effectiveFolder,
                "AUDIO_FORMAT" to audioFormat,
                "RESUME_KEY" to resumeKey,
                "IS_PRIVATE" to effectivePrivate
            )
        )
        .build()
    context.getSharedPreferences("requests", 0).edit().putString(
        request.id.toString(),
        listOf(
            url,
            "$height",
            streams,
            title.orEmpty(),
            agent.orEmpty(),
            referer.orEmpty(),
            "$knownSize",
            audioUrl.orEmpty(),
            effectiveFolder.orEmpty(),
            audioFormat,
            resumeKey,
            if (effectivePrivate) "1" else "0"
        ).joinToString("\u0001")
    ).apply()
    if (effectivePrivate) {
        VaultStorageManager.markJobPrivate(context, request.id.toString())
    }
    if (!effectiveFolder.isNullOrBlank()) {
        VaultStorageManager.assignJobFolder(context, request.id.toString(), effectiveFolder)
    }
    wm.enqueue(request)
    val toastMsg = when {
        effectivePrivate && !effectiveFolder.isNullOrBlank() -> "Saving privately to $effectiveFolder"
        effectivePrivate -> "Saving privately to Private Vault"
        !effectiveFolder.isNullOrBlank() -> "Saving to $effectiveFolder"
        else -> "Added to Snagly Downloads"
    }
    toast(context, toastMsg)
}

// FIX: Enqueue any general website file download (PDF, ZIP, APK, image, audio, docs, blob:, data:, POST) directly to Downloads/Snagly and track it in Downloads tab
fun enqueueGeneralFileDownload(
    context: Context,
    url: String,
    suggestedFilename: String,
    mimeType: String = "",
    contentDisposition: String = "",
    userAgent: String = UserAgentProfile.MOBILE_CHROME.ua,
    referer: String = "",
    cookieHeader: String = "",
    knownSize: Long = 0L,
    postMethod: String = "GET",
    postBody: String = "",
    postContentType: String = "",
    localStagedPath: String = "",
    isIncognito: Boolean = false
) {
    val wm = WorkManager.getInstance(context)
    val resumeKey = "${url.hashCode()}_${suggestedFilename.hashCode()}_${System.currentTimeMillis()}"
    val request = OneTimeWorkRequestBuilder<AutoDownloadWorker>()
        .addTag("downloads")
        .setInputData(
            workDataOf(
                "DOWNLOAD_MODE" to AutoDownloadWorker.MODE_GENERAL_FILE,
                "URL" to url,
                "FILENAME" to suggestedFilename,
                "PAGE_TITLE" to suggestedFilename,
                "MIME_TYPE" to mimeType,
                "CONTENT_DISPOSITION" to contentDisposition,
                "AGENT" to userAgent,
                "REFERER" to referer,
                "COOKIE_HEADER" to cookieHeader,
                "KNOWN_SIZE" to knownSize,
                "POST_METHOD" to postMethod,
                "POST_BODY" to postBody,
                "POST_CONTENT_TYPE" to postContentType,
                "LOCAL_STAGED_PATH" to localStagedPath,
                "IS_INCOGNITO" to isIncognito,
                "RESUME_KEY" to resumeKey
            )
        )
        .build()

    context.getSharedPreferences("requests", 0).edit().putString(
        request.id.toString(),
        listOf(
            "__GENERAL__",
            url,
            suggestedFilename,
            mimeType,
            contentDisposition,
            userAgent,
            referer,
            cookieHeader,
            "$knownSize",
            postMethod,
            postBody,
            postContentType,
            if (isIncognito) "1" else "0"
        ).joinToString("\u0001")
    ).apply()

    wm.enqueue(request)
    toast(context, if (localStagedPath.isNotBlank()) "Saving $suggestedFilename" else "Downloading $suggestedFilename")
}

fun saved(context: Context, id: UUID) =
    context.getSharedPreferences("requests", 0).getString(id.toString(), null)?.split("\u0001")

fun retry(context: Context, id: UUID) {
    val r = saved(context, id) ?: return toast(context, "Download link unavailable")
    // FIX: Support retrying general website file downloads stored with __GENERAL__ marker
    if (r.firstOrNull() == "__GENERAL__") {
        val dlUrl = r.getOrNull(1).orEmpty()
        if (dlUrl.startsWith("blob:", true) || dlUrl.startsWith("data:", true)) {
            toast(context, "Temporary blob/data link expired — tap the download button on the webpage again")
            return
        }
        enqueueGeneralFileDownload(
            context = context,
            url = dlUrl,
            suggestedFilename = r.getOrNull(2).orEmpty().ifBlank { "download.bin" },
            mimeType = r.getOrNull(3).orEmpty(),
            contentDisposition = r.getOrNull(4).orEmpty(),
            userAgent = r.getOrNull(5).orEmpty().ifBlank { UserAgentProfile.MOBILE_CHROME.ua },
            referer = r.getOrNull(6).orEmpty(),
            cookieHeader = r.getOrNull(7).orEmpty(),
            knownSize = r.getOrNull(8)?.toLongOrNull() ?: 0L,
            postMethod = r.getOrNull(9).orEmpty().ifBlank { "GET" },
            postBody = r.getOrNull(10).orEmpty(),
            postContentType = r.getOrNull(11).orEmpty(),
            isIncognito = r.getOrNull(12) == "1"
        )
        return
    }
    enqueue(
        context = context,
        url = r[0],
        height = r[1].toIntOrNull() ?: 1080,
        fastAria = true,
        media = r.getOrNull(2),
        title = r.getOrNull(3)?.ifEmpty { null },
        agent = r.getOrNull(4)?.ifEmpty { null },
        referer = r.getOrNull(5)?.ifEmpty { null },
        knownSize = r.getOrNull(6)?.toLongOrNull() ?: 0L,
        audioUrl = r.getOrNull(7)?.ifEmpty { null },
        folder = r.getOrNull(8)?.ifEmpty { null },
        audioFormat = r.getOrNull(9)?.ifEmpty { null } ?: "m4a",
        isPrivate = (r.getOrNull(11) == "1") || (r.getOrNull(8) == "__private__")
    )
}

/**
 * Moves a downloaded video to a chosen folder while preserving its browser-internal isolation:
 * - Browser-internal files stay inside `library/<folder>` until user explicitly moves them to System Files.
 * - Already-exported `content://` files update their `Downloads/Snagly/<folder>` MediaStore path.
 */
fun moveMediaToSnaglySubfolder(context: Context, jobId: String, uriStr: String, folderName: String?) {
    val cleanFolder = folderName?.trim()?.replace(Regex("[\\\\/:*?\"<>|]"), "_")?.takeIf { it.isNotBlank() }
    val relPath = if (cleanFolder != null) "${Environment.DIRECTORY_DOWNLOADS}/Snagly/$cleanFolder" else "${Environment.DIRECTORY_DOWNLOADS}/Snagly"
    runCatching {
        val uri = Uri.parse(uriStr)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && uri.scheme == "content") {
            val cv = ContentValues().apply {
                put(MediaStore.Downloads.RELATIVE_PATH, relPath)
            }
            context.contentResolver.update(uri, cv, null, null)
        } else if (uri.scheme == "file" && uri.path != null) {
            if (uriStr.contains("/library/") || VaultStorageManager.getInternalLibraryPath(context, jobId) != null) {
                VaultStorageManager.moveInternalLibraryFolder(context, jobId, uriStr, cleanFolder)
            } else {
                val src = File(uri.path!!)
                if (src.exists()) {
                    val destDir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                        if (cleanFolder != null) "Snagly/$cleanFolder" else "Snagly"
                    ).apply { mkdirs() }
                    val dst = File(destDir, src.name)
                    if (src.absolutePath != dst.absolutePath) {
                        src.copyTo(dst, overwrite = true)
                        src.delete()
                    }
                }
            }
        }
        Unit
    }
}

fun toast(context: Context, text: String) {
    Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
}

val portalSites = listOf(
    "Google" to "https://www.google.com",
    "Vimeo" to "vimeo.com",
    "Dailymotion" to "dailymotion.com",
    "Blender" to "studio.blender.org/films/",
    "Archive" to "archive.org/details/movies",
    "Reddit" to "reddit.com",
    "Instagram" to "instagram.com",
    "X" to "x.com"
)

data class PlayerLaunchRequest(
    val title: String,
    val uriString: String,
    val webSubtitles: List<WebSubtitleTrack> = emptyList(),
    val referer: String = "",
    val userAgent: String = UserAgentProfile.MOBILE_CHROME.ua
)

@Composable
fun SnaglyApp(
    shared: String?,
    settings: SettingsManager,
    themeMode: AppThemeMode,
    darkTheme: Boolean,
    accentTheme: AccentTheme
) {
    val context = LocalContext.current
    val activity = context.findFragmentActivity() ?: (context as? Activity)
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val fastAria by settings.fastModeFlow.collectAsState(initial = true)
    val uaProfile by settings.userAgentProfileFlow.collectAsState(initial = UserAgentProfile.MOBILE_CHROME)
    val searchEngine by settings.searchEngineFlow.collectAsState(initial = SearchEngine.GOOGLE)
    val maxRes by settings.maxResolutionFlow.collectAsState(initial = MaxResolution.BEST)
    val sortBiggestFirst by settings.sortBiggestFirstFlow.collectAsState(initial = true)
    // [FIX-FONT-SIZE] Collect persisted webpage font scaling percentage (75..150, default 100)
    val textZoom by settings.textZoomFlow.collectAsState(initial = 100)
    // [FIX-TRANSLATE-PAGE] Collect persisted default target language for built-in webpage translate
    val defaultTranslateLang by settings.translateLangFlow.collectAsState(
        initial = Locale.getDefault().language.lowercase(Locale.ROOT).ifBlank { "en" }
    )
    val vaultPinLength by settings.vaultPinLengthFlow.collectAsState(initial = 4)
    val recoveryQuestion by settings.recoveryQuestionFlow.collectAsState(initial = "")
    val biometricEnabled by settings.biometricLockFlow.collectAsState(initial = false)
    val backgroundPlayEnabled by settings.backgroundPlayFlow.collectAsState(initial = true)
    val hideInRecents by settings.hideInRecentsFlow.collectAsState(initial = false)
    val shakeToHide by settings.shakeToHideFlow.collectAsState(initial = false)
    val privateMinimize by settings.privateMinimizeFlow.collectAsState(initial = false)
    val audioFormat by settings.audioFormatFlow.collectAsState(initial = "m4a")
    val autoDeleteMode by settings.autoDeleteModeFlow.collectAsState(initial = "off")
    val autoDeleteIncludePrivate by settings.autoDeleteIncludePrivateFlow.collectAsState(initial = false)
    val autoDeleteConfirmed by settings.autoDeleteConfirmedFlow.collectAsState(initial = false)
    val halfScreenSwipe by settings.halfScreenSwipeFlow.collectAsState(initial = false)

    val jobs by remember { WorkManager.getInstance(context).getWorkInfosByTagLiveData("video_download") }
        .observeAsState(emptyList())
    val pausedPrefs = remember { context.getSharedPreferences("snagly_paused_jobs", 0) }
    var pausedIds by remember { mutableStateOf(pausedPrefs.getStringSet("ids", emptySet()).orEmpty()) }
    LaunchedEffect(jobs) {
        pausedIds = DownloadActionReceiver.getPausedIds(context)
    }
    var deletedJobIds by remember { mutableStateOf(VaultStorageManager.getDeletedJobIds(context)) }
    var dismissedStatusIds by remember { mutableStateOf(emptySet<UUID>()) }
    var baselineInitialized by remember { mutableStateOf(false) }

    var route by rememberSaveable { mutableIntStateOf(0) } // 0 = Browser, 1 = Downloads, 2 = Settings
    var prevRoute by remember { mutableIntStateOf(0) }
    var showSplash by rememberSaveable { mutableStateOf(shared == null) }
    var tabSwitcherOpen by remember { mutableStateOf(false) }
    var privateUnlocked by rememberSaveable { mutableStateOf(false) }
    var playingQueue by remember { mutableStateOf<Pair<List<PlayerLaunchRequest>, Int>?>(null) }
    val browserController = remember { MultiTabBrowserController(context) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    // Apply FLAG_SECURE when Private Vault is unlocked and setting is enabled
    LaunchedEffect(privateUnlocked, hideInRecents) {
        val win = activity?.window ?: return@LaunchedEffect
        if (privateUnlocked && hideInRecents) {
            win.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            win.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    // [FIX-LOGIN-COOKIES] Flush WebView cookies asynchronously on Dispatchers.IO during ON_PAUSE/ON_STOP
    // so Google OAuth, Instagram, X/Twitter, and Cloudflare clearance cookies persist reliably across restarts.
    DisposableEffect(lifecycleOwner) {
        val cookieObs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                scope.launch(Dispatchers.IO) {
                    runCatching { CookieManager.getInstance().flush() }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(cookieObs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(cookieObs) }
    }

    // Foreground-only Shake-to-Hide Private detector
    DisposableEffect(shakeToHide, lifecycleOwner) {
        val detector = ShakePrivateDetector(context) { PrivateHideController.trigger() }
        val obs = LifecycleEventObserver { _, event ->
            if (shakeToHide) {
                when (event) {
                    Lifecycle.Event.ON_RESUME -> detector.start()
                    Lifecycle.Event.ON_PAUSE -> detector.stop()
                    else -> Unit
                }
            } else {
                detector.stop()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        if (shakeToHide && lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            detector.start()
        }
        onDispose {
            detector.stop()
            lifecycleOwner.lifecycle.removeObserver(obs)
        }
    }

    // Private Hide Event Bus (no toast, no animation, keep active downloads running)
    LaunchedEffect(Unit) {
        PrivateHideController.hideEvents.collect {
            playingQueue = null
            privateUnlocked = false
            tabSwitcherOpen = false
            route = 0
            browserController.privateReset(uaProfile)
            ShareService.stopIfRunning(context)
            if (privateMinimize) {
                activity?.moveTaskToBack(true)
            }
        }
    }

    // FIX: Dismiss active foreground player / PiP overlay immediately whenever PlaybackService stops a video for Delete or Save.
    LaunchedEffect(Unit) {
        PlaybackService.playbackStoppedEvents.collect { stoppedKeys ->
            val currentQueue = playingQueue
            val shouldClose = currentQueue != null && (
                "*" in stoppedKeys ||
                    currentQueue.first.any { req ->
                        val key = PlaybackService.normalizeMediaKey(req.uriString)
                        key != null && key in stoppedKeys
                    }
                )
            if (shouldClose) {
                playingQueue = null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity?.isInPictureInPictureMode == true) {
                    runCatching { activity.moveTaskToBack(true) }
                }
            }
        }
    }

    // FIX: Stop foreground, background, or PiP playback (clearing media item, audio focus, notification, and active player UI) before deleting or finalizing Save.
    val stopPlaybackForUris: (Collection<String>) -> Unit = { targetUris ->
        val normalizedTargets = targetUris.mapNotNull { PlaybackService.normalizeMediaKey(it) }.toSet()
        val currentQueue = playingQueue
        if (currentQueue != null && normalizedTargets.isNotEmpty()) {
            val matchesQueue = currentQueue.first.any { req ->
                val key = PlaybackService.normalizeMediaKey(req.uriString)
                key != null && key in normalizedTargets
            }
            if (matchesQueue) {
                playingQueue = null
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && activity?.isInPictureInPictureMode == true) {
                    runCatching { activity.moveTaskToBack(true) }
                }
            }
        }
        PlaybackService.stopIfPlayingMatching(context, targetUris)
    }

    // [FIX-VIDEO-GPU] Pause background WebViews whenever full-screen Media3 playback is active so GPU stays 100% dedicated to 60fps video
    LaunchedEffect(playingQueue != null) {
        if (playingQueue != null) {
            browserController.pauseAllWebViews()
        } else {
            browserController.resumeActiveWebView()
        }
    }

    LaunchedEffect(darkTheme) {
        context.theme.applyStyle(
            if (darkTheme) android.R.style.Theme_Material_NoActionBar else android.R.style.Theme_Material_Light_NoActionBar,
            true
        )
        // [FIX-TAB-HIBERNATION] Only dispatch configuration updates to live WebViews so hibernated background tabs stay asleep
        browserController.tabs.filter { it.isWebViewAlive }.forEach {
            it.web.dispatchConfigurationChanged(it.web.resources.configuration)
            if (!it.isStartPage) it.web.reload()
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        else if (Build.VERSION.SDK_INT <= 28) permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        if (shared != null) {
            if (RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(shared) || RestrictedMediaPolicy.isDrmUrl(shared)) {
                toast(context, "Video downloads are not available on this site")
            } else {
                enqueue(
                    context = context,
                    url = shared,
                    height = settings.maxResolutionFlow.first().height,
                    fastAria = settings.fastModeFlow.first(),
                    audioFormat = settings.audioFormatFlow.first()
                )
                route = 1
            }
        }
    }

    // Initialize dismissedStatusIds with already-finished jobs from prior sessions so fresh open starts IDLE (default color)
    LaunchedEffect(jobs) {
        deletedJobIds = VaultStorageManager.getDeletedJobIds(context)
        if (!baselineInitialized && jobs.isNotEmpty()) {
            baselineInitialized = true
            dismissedStatusIds = jobs
                .filter { it.state.isFinished && it.id.toString() !in pausedIds }
                .map { it.id }
                .toSet()
        } else {
            val activeIds = jobs.filter { !it.state.isFinished }.map { it.id }.toSet()
            if (activeIds.any { it in dismissedStatusIds }) {
                dismissedStatusIds = dismissedStatusIds - activeIds
            }
        }
    }

    // Reset finished status back to IDLE after user leaves the Downloads screen with no active/paused jobs left
    LaunchedEffect(route) {
        if (prevRoute == 1 && route != 1) {
            val stillRunningOrPaused = jobs.any {
                it.id.toString() !in deletedJobIds && (!it.state.isFinished || it.id.toString() in pausedIds)
            }
            if (!stillRunningOrPaused) {
                dismissedStatusIds = jobs.filter { it.state.isFinished }.map { it.id }.toSet()
            }
        }
        prevRoute = route
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { CookieManager.getInstance().flush() }
            browserController.tabs.forEach { it.destroy() }
        }
    }

    val runningCount = jobs.count { !it.state.isFinished && it.id.toString() !in pausedIds && it.id.toString() !in deletedJobIds }
    val pausedCount = jobs.count { it.id.toString() in pausedIds && it.id.toString() !in deletedJobIds && (it.state == WorkInfo.State.CANCELLED || !it.state.isFinished) }
    val failedInBatchCount = jobs.count {
        (it.state == WorkInfo.State.FAILED || it.state == WorkInfo.State.CANCELLED) &&
            it.id.toString() !in pausedIds &&
            it.id.toString() !in deletedJobIds &&
            it.id !in dismissedStatusIds
    }
    val succeededInBatchCount = jobs.count {
        it.state == WorkInfo.State.SUCCEEDED &&
            it.id.toString() !in deletedJobIds &&
            it.id !in dismissedStatusIds
    }

    val downloadState = when {
        runningCount > 0 && failedInBatchCount > 0 -> DownloadIndicatorState.DOWNLOADING_ERROR_RED
        runningCount > 0 -> DownloadIndicatorState.DOWNLOADING_YELLOW
        pausedCount > 0 && failedInBatchCount > 0 -> DownloadIndicatorState.DOWNLOADING_ERROR_RED
        pausedCount > 0 -> DownloadIndicatorState.PAUSED_YELLOW
        failedInBatchCount > 0 -> DownloadIndicatorState.ALL_FAILED_RED
        succeededInBatchCount > 0 -> DownloadIndicatorState.COMPLETED_GREEN
        else -> DownloadIndicatorState.IDLE
    }

    val activeTab = browserController.activeTab
    val animationsEnabled = rememberSnaglyAnimationsEnabled()
    val navTapGuard = rememberSnaglyTapGuard()
    // FIX: Track the exact screen anchor of the button tapped to open Settings so Settings grows from it and shrinks back into it on close
    var settingsAnchorOrigin by remember { mutableStateOf(TransformOrigin(0.92f, 0.08f)) }

    Box(Modifier.fillMaxSize()) {
        // DO NOT CHANGE: Keep BrowserScreen mounted as the base layer so WebView NEVER reloads or detaches while Downloads or Settings animate over it
        BrowserScreen(
            controller = browserController,
            settingsManager = settings,
            fastAria = fastAria,
            audioFormat = audioFormat,
            userAgentProfile = uaProfile,
            searchEngine = searchEngine,
            onSelectSearchEngine = { selected -> scope.launch { settings.setSearchEngine(selected) } },
            accentTheme = accentTheme,
            darkTheme = darkTheme,
            maxResolution = maxRes,
            sortBiggestFirst = sortBiggestFirst,
            textZoom = textZoom,
            onChangeTextZoom = { zoom -> scope.launch { settings.setTextZoom(zoom) } },
            defaultTranslateLang = defaultTranslateLang,
            onChangeTranslateLang = { lang -> scope.launch { settings.setTranslateLang(lang) } },
            vaultPinLength = vaultPinLength,
            biometricEnabled = biometricEnabled,
            recoveryQuestion = recoveryQuestion,
            downloadState = downloadState,
            tabSwitcherOpen = tabSwitcherOpen,
            onSetTabSwitcherOpen = { open ->
                if (open) navTapGuard.run { tabSwitcherOpen = true } else tabSwitcherOpen = false
            },
            onToggleDarkTheme = { scope.launch { settings.setDarkTheme(!darkTheme) } },
            onPlayStream = { playlist, idx ->
                if (playlist.isNotEmpty()) {
                    navTapGuard.run { playingQueue = playlist to idx.coerceIn(0, playlist.lastIndex) }
                }
            },
            onNavigateDownloads = { navTapGuard.run { route = 1 } },
            onNavigateSettings = { anchor ->
                navTapGuard.run {
                    settingsAnchorOrigin = anchor
                    route = 2
                }
            }
        )

        // FIX: Downloads screen animates as a GPU slide-in panel with dimmed backdrop + Back/swipe reverse animation while keeping WebView intact underneath
        SnaglyAnimatedSidePanel(
            visible = route == 1,
            onDismiss = { route = 0 }
        ) {
            VaultDownloadsScreen(
                jobs = jobs,
                settings = settings,
                maxResolution = maxRes,
                vaultPinLength = vaultPinLength,
                recoveryQuestion = recoveryQuestion,
                biometricEnabled = biometricEnabled,
                privateUnlocked = privateUnlocked,
                onPrivateUnlockedChange = { privateUnlocked = it },
                accentTheme = accentTheme,
                darkTheme = darkTheme,
                tabCount = browserController.tabs.size,
                downloadState = downloadState,
                pausedIds = pausedIds,
                onPausedIdsChange = { next ->
                    pausedIds = next
                    pausedPrefs.edit().putStringSet("ids", next).apply()
                },
                deletedIds = deletedJobIds,
                onDeletedIdsChange = { next ->
                    deletedJobIds = next
                },
                onDismissBatchIds = { ids ->
                    dismissedStatusIds = dismissedStatusIds + ids
                },
                hasDetectedStreams = activeTab != null &&
                    !activeTab.isStartPage &&
                    !activeTab.isDownloadBlockedOnPage &&
                    !RestrictedMediaPolicy.isBlockedPageUrl(activeTab.pageUrl) &&
                    activeTab.streams.isNotEmpty(),
                canGoBack = activeTab?.canNavigateBack == true,
                canGoForward = activeTab?.canNavigateForward == true,
                onBack = { route = 0 },
                onForward = {
                    route = 0
                    activeTab?.goForward()
                },
                onHome = {
                    activeTab?.goHome()
                    route = 0
                },
                onOpenTabs = {
                    navTapGuard.run {
                        route = 0
                        tabSwitcherOpen = true
                    }
                },
                onPlayMedia = { playlist, idx ->
                    if (playlist.isNotEmpty()) {
                        navTapGuard.run { playingQueue = playlist to idx.coerceIn(0, playlist.lastIndex) }
                    }
                },
                onStopPlaybackForUris = stopPlaybackForUris
            )
        }

        // FIX: Settings screen grows smoothly from the tapped button anchor (small to full) and shrinks straight back into it on Back, Close, or swipe-down
        SnaglyAnchorGrowOverlay(
            visible = route == 2,
            anchorOrigin = settingsAnchorOrigin,
            onDismiss = { route = 0 }
        ) {
            SettingsScreen(
                settings = settings,
                themeMode = themeMode,
                darkTheme = darkTheme,
                accentTheme = accentTheme,
                textZoom = textZoom,
                defaultTranslateLang = defaultTranslateLang,
                vaultPinLength = vaultPinLength,
                recoveryQuestion = recoveryQuestion,
                biometricEnabled = biometricEnabled,
                backgroundPlayEnabled = backgroundPlayEnabled,
                hideInRecents = hideInRecents,
                shakeToHide = shakeToHide,
                privateMinimize = privateMinimize,
                audioFormat = audioFormat,
                autoDeleteMode = autoDeleteMode,
                autoDeleteIncludePrivate = autoDeleteIncludePrivate,
                autoDeleteConfirmed = autoDeleteConfirmed,
                halfScreenSwipe = halfScreenSwipe,
                tabCount = browserController.tabs.size,
                downloadState = downloadState,
                hasDetectedStreams = activeTab != null &&
                    !activeTab.isStartPage &&
                    !activeTab.isDownloadBlockedOnPage &&
                    !RestrictedMediaPolicy.isBlockedPageUrl(activeTab.pageUrl) &&
                    activeTab.streams.isNotEmpty(),
                canGoBack = activeTab?.canNavigateBack == true,
                canGoForward = activeTab?.canNavigateForward == true,
                onBack = { route = 0 },
                onForward = {
                    route = 0
                    activeTab?.goForward()
                },
                onHome = {
                    activeTab?.goHome()
                    route = 0
                },
                onOpenTabs = {
                    navTapGuard.run {
                        route = 0
                        tabSwitcherOpen = true
                    }
                },
                onOpenDownloads = { navTapGuard.run { route = 1 } },
                onClearBrowserCache = {
                    // [FIX-TAB-HIBERNATION] Only clear cache on live WebViews so hibernated tabs remain asleep
                    browserController.tabs.filter { it.isWebViewAlive }.forEach { it.web.clearCache(true) }
                    CookieManager.getInstance().flush()
                    toast(context, "Browser cache cleared")
                },
                onReloadActiveTab = {
                    val active = browserController.activeTab
                    if (active != null && !active.isStartPage) active.web.reload()
                }
            )
        }

        // Opening Window: Clean borderless Snagly logo + smooth ease-out animation only (respects Remove animations)
        AnimatedVisibility(
            visible = showSplash,
            enter = fadeIn(animationSpec = SnaglyMotion.openTween(animationsEnabled, 220)),
            exit = fadeOut(animationSpec = SnaglyMotion.closeTween(animationsEnabled, 240))
        ) {
            SnaglyLaunchSplash(
                onFinish = { showSplash = false }
            )
        }
        // Render Media3 player as a full-bleed in-root overlay instead of Dialog so fullscreen spans edge-to-edge cleanly
        AnimatedVisibility(
            visible = playingQueue != null,
            enter = fadeIn(SnaglyMotion.openTween(animationsEnabled, SnaglyMotion.OPEN_MS)),
            exit = fadeOut(SnaglyMotion.closeTween(animationsEnabled, SnaglyMotion.CLOSE_MS))
        ) {
            playingQueue?.let { (playlist, startIndex) ->
                if (playlist.isNotEmpty()) {
                    Media3PlayerDialog(
                        playlist = playlist,
                        initialIndex = startIndex,
                        darkTheme = darkTheme,
                        backgroundPlayEnabled = backgroundPlayEnabled,
                        halfScreenSwipeEnabled = halfScreenSwipe,
                        onToggleBackgroundPlay = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= 33) {
                                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            scope.launch { settings.setBackgroundPlay(enabled) }
                        },
                        onDismiss = { playingQueue = null }
                    )
                }
            }
        }
    }
}

@Composable
fun SnaglyLaunchSplash(
    onFinish: () -> Unit
) {
    val animationsEnabled = rememberSnaglyAnimationsEnabled()
    val logoScale = remember { Animatable(if (animationsEnabled) 0.86f else 1f) }
    val contentAlpha = remember { Animatable(if (animationsEnabled) 0f else 1f) }

    val glowTransition = rememberInfiniteTransition(label = "splash_glow")
    val glowPulse by glowTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.44f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    LaunchedEffect(Unit) {
        if (animationsEnabled) {
            launch {
                logoScale.animateTo(
                    targetValue = 1.0f,
                    animationSpec = tween(280, easing = SnaglyMotion.EASE_OUT)
                )
            }
            launch {
                contentAlpha.animateTo(1f, animationSpec = tween(260, easing = SnaglyMotion.EASE_OUT))
            }
            delay(1050L)
        } else {
            logoScale.snapTo(1f)
            contentAlpha.snapTo(1f)
            delay(450L)
        }
        onFinish()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F1417))
            .clickable { onFinish() },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .scale(logoScale.value)
                .alpha(contentAlpha.value)
        ) {
            SnaglyLogoMark(size = 94.dp, glowAlpha = glowPulse)
            Text(
                text = "Snagly",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFF1F5F9),
                letterSpacing = (-0.3).sp
            )
        }
    }
}

private fun getAvailableDeviceStorageText(): Pair<String, Boolean> {
    return runCatching {
        val stat = StatFs(Environment.getExternalStorageDirectory().path)
        val availBytes = stat.availableBlocksLong * stat.blockSizeLong
        val gb = availBytes / (1024.0 * 1024.0 * 1024.0)
        val low = gb < 1.5
        val label = if (gb >= 1.0) String.format("%.1f GB free", gb) else String.format("%.0f MB free", availBytes / (1024.0 * 1024.0))
        label to low
    }.getOrDefault("" to false)
}

@Composable
fun VaultDownloadsScreen(
    jobs: List<WorkInfo>,
    settings: SettingsManager,
    maxResolution: MaxResolution,
    vaultPinLength: Int,
    recoveryQuestion: String,
    biometricEnabled: Boolean,
    privateUnlocked: Boolean,
    onPrivateUnlockedChange: (Boolean) -> Unit,
    accentTheme: AccentTheme,
    darkTheme: Boolean,
    tabCount: Int,
    downloadState: DownloadIndicatorState,
    pausedIds: Set<String>,
    onPausedIdsChange: (Set<String>) -> Unit,
    deletedIds: Set<String>,
    onDeletedIdsChange: (Set<String>) -> Unit,
    onDismissBatchIds: (Set<UUID>) -> Unit,
    hasDetectedStreams: Boolean,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onOpenTabs: () -> Unit,
    onPlayMedia: (List<PlayerLaunchRequest>, Int) -> Unit,
    onStopPlaybackForUris: (Collection<String>) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val work = WorkManager.getInstance(context)
    val snackbarHostState = remember { SnackbarHostState() }

    val activeAccent = if (darkTheme) accentTheme.darkPrimary else accentTheme.lightPrimary
    val activeContainer = if (darkTheme) accentTheme.containerDark else accentTheme.containerLight

    var pinSheetOpen by remember { mutableStateOf(false) }
    var selectedVaultTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Downloads, 1 = Private
    // FIX: Observe permanent "Show in notification bar" toggle (default ON) for Downloads tab
    val initialShowDownloadNotifs = remember(context) {
        SettingsManager.isShowDownloadNotificationsEnabled(context)
    }
    val showDownloadNotifications by settings.showDownloadNotificationsFlow.collectAsState(
        initial = initialShowDownloadNotifs
    )

    var qrShareTarget by remember { mutableStateOf<QrShareTarget?>(null) }
    var deleteConfirmTarget by remember { mutableStateOf<Triple<UUID, String, String?>?>(null) }
    var migratingVault by remember { mutableStateOf(false) }
    var keepTick by remember { mutableIntStateOf(0) }

    // Long-press Multi-Select State (supports Completed, Ongoing, Paused, and Failed/Canceled items)
    val haptic = LocalHapticFeedback.current
    var selectedJobIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    val selectionMode = selectedJobIds.isNotEmpty()
    var bulkMoveDialogOpen by remember { mutableStateOf(false) }
    var bulkDeleteDialogOpen by remember { mutableStateOf(false) }
    var bulkDeleteFilesFromDisk by remember { mutableStateOf(true) }
    var pendingSafMoveJobs by remember { mutableStateOf<List<Pair<String, String?>>>(emptyList()) }

    // Custom Folder & Private Vault State
    val folderPrefs = remember { context.getSharedPreferences("snagly_folders", 0) }
    var folderTick by remember { mutableIntStateOf(0) }
    val privatePrefs = remember { context.getSharedPreferences("snagly_private_vault", 0) }
    var privateTick by remember { mutableIntStateOf(0) }
    var selectedFolder by rememberSaveable { mutableStateOf<String?>(null) } // null = All folders
    var createFolderDialogOpen by remember { mutableStateOf(false) }
    var newFolderDraft by remember { mutableStateOf("") }
    var moveFolderTargetJob by remember { mutableStateOf<Pair<UUID, String?>?>(null) }

    val safMoveTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        val targets = pendingSafMoveJobs
        pendingSafMoveJobs = emptyList()
        if (treeUri != null && targets.isNotEmpty()) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            scope.launch {
                var movedOk = 0
                targets.forEach { (jid, uriStr) ->
                    val res = VaultStorageManager.exportJobToDocumentTree(context, jid, uriStr, treeUri)
                    if (res.success) movedOk++
                }
                onDeletedIdsChange(VaultStorageManager.getDeletedJobIds(context))
                folderTick++
                privateTick++
                selectedJobIds = emptySet()
                toast(context, if (movedOk > 0) "Saved $movedOk file(s) to selected folder" else "Unable to save selected files")
            }
        }
    }

    val isPrivateTab = selectedVaultTab == 1
    LaunchedEffect(selectedVaultTab) {
        selectedFolder = null
        selectedJobIds = emptySet()
    }
    val customFolders = remember(folderTick, isPrivateTab) {
        VaultStorageManager.getFolders(context, isPrivate = isPrivateTab)
    }
    val jobFolderMap = remember(folderTick, jobs.size) {
        folderPrefs.all.entries
            .filter { it.key.startsWith("map_") && it.value is String }
            .associate { it.key.removePrefix("map_") to (it.value as String) }
    }

    // Internal URL detection state (kept in codebase, hidden from user UI via SHOW_MANUAL_LINK_DETECTOR)
    var pasteUrl by rememberSaveable { mutableStateOf("") }
    var probing by remember { mutableStateOf(false) }
    var probedTitle by remember { mutableStateOf("Video") }
    var probedStreams by remember { mutableStateOf<List<DetectedStream>>(emptyList()) }

    fun triggerProbe(targetUrl: String, targetRes: MaxResolution) {
        probing = true
        probedStreams = emptyList()
        scope.launch {
            val (title, streams) = StreamDetector.detectFromUrl(context, targetUrl, targetRes.height)
            probedTitle = sanitizeMediaTitle(title)
            probedStreams = StreamDetector.sortStreamsBiggestFirst(streams)
            probing = false
        }
    }

    var showUninstallNotice by remember(privateUnlocked, selectedVaultTab) {
        mutableStateOf(privateUnlocked && selectedVaultTab == 1 && !privatePrefs.getBoolean("warned_uninstall", false))
    }

    LaunchedEffect(jobs) {
        privateTick++
        folderTick++
        onDeletedIdsChange(VaultStorageManager.getDeletedJobIds(context))
    }

    val privateIds = remember(privateTick, jobs.size) {
        privatePrefs.getStringSet("ids", emptySet()).orEmpty()
    }
    val keepIds = remember(keepTick) {
        VaultStorageManager.getKeepIds(context)
    }
    val unmigratedPrivateJobs = remember(jobs, privateIds, privateTick, deletedIds) {
        jobs.filter { job ->
            val jid = job.id.toString()
            jid !in deletedIds &&
                jid in privateIds &&
                job.state == WorkInfo.State.SUCCEEDED &&
                VaultStorageManager.getVaultPath(context, jid).isNullOrBlank() &&
                !job.outputData.getString("URI").isNullOrBlank()
        }
    }

    // Show all visible downloads directly without All/Active/Saved/Stopped filter chips
    val visibleJobs = remember(jobs, selectedVaultTab, selectedFolder, jobFolderMap, privateIds, privateUnlocked, deletedIds) {
        jobs.reversed().filter { job ->
            val jid = job.id.toString()
            if (jid in deletedIds) return@filter false
            val isPriv = jid in privateIds
            if (selectedVaultTab == 1) {
                isPriv && privateUnlocked && (selectedFolder == null || jobFolderMap[jid] == selectedFolder)
            } else {
                if (isPriv) return@filter false
                val assignedFolder = jobFolderMap[jid]
                selectedFolder == null || assignedFolder == selectedFolder
            }
        }
    }

    val activeDownloadCount = jobs.count { !it.state.isFinished && it.id.toString() !in pausedIds && it.id.toString() !in deletedIds }
    val savedCount = jobs.count { it.state == WorkInfo.State.SUCCEEDED && it.id.toString() !in deletedIds && it.id.toString() !in privateIds }
    val (storageText, isLowStorage) = remember(jobs.size, deletedIds.size) { getAvailableDeviceStorageText() }

    val visibleJobIdSet = remember(visibleJobs) { visibleJobs.map { it.id.toString() }.toSet() }
    LaunchedEffect(visibleJobIdSet) {
        if (selectedJobIds.any { it !in visibleJobIdSet }) {
            selectedJobIds = selectedJobIds.intersect(visibleJobIdSet)
        }
    }

    // Pressing Android Back exits multi-select mode first before leaving Downloads
    BackHandler(enabled = !selectionMode, onBack = onBack)
    BackHandler(enabled = selectionMode) {
        selectedJobIds = emptySet()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            SnaglyBottomToolbar(
                canGoBack = canGoBack,
                canGoForward = canGoForward,
                isHomeActive = false,
                tabCount = tabCount,
                downloadState = downloadState,
                hasDetectedStreams = hasDetectedStreams,
                accentTheme = accentTheme,
                darkTheme = darkTheme,
                onBack = onBack,
                onForward = onForward,
                onHome = onHome,
                onTabs = onOpenTabs,
                onDownloads = {}
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Selection Action Bar when Long-Press Multi-Select Mode is active
            if (selectionMode) {
                val allVisibleSelected = visibleJobs.isNotEmpty() && selectedJobIds.size == visibleJobs.size
                val selectedJobsList = visibleJobs.filter { it.id.toString() in selectedJobIds }
                val completedSelected = selectedJobsList.filter { it.state == WorkInfo.State.SUCCEEDED }
                val incompleteSelectedCount = selectedJobsList.size - completedSelected.size

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.2.dp, activeAccent.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = { selectedJobIds = emptySet() },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = "Exit selection mode")
                                }
                                Text(
                                    text = "${selectedJobIds.size} selected",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            TextButton(
                                onClick = {
                                    selectedJobIds = if (allVisibleSelected) {
                                        emptySet()
                                    } else {
                                        visibleJobs.map { it.id.toString() }.toSet()
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                            ) {
                                Icon(Icons.Default.SelectAll, null, tint = activeAccent, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = if (allVisibleSelected) "Deselect All" else "Select All",
                                    color = activeAccent,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // FIX: Save All copies each completed video to Movies/Snagly via MediaStore, verifies exact size, stops playback if playing, and removes only verified items from Downloads.
                            // Save All: exports all selected completed files to device storage
                            Button(
                                onClick = {
                                    if (completedSelected.isEmpty()) {
                                        toast(context, "Only completed files can be saved")
                                    } else {
                                        scope.launch {
                                            var savedOk = 0
                                            var failedCount = 0
                                            for (job in completedSelected) {
                                                val jid = job.id.toString()
                                                val rawUri = job.outputData.getString("URI")?.ifBlank { null }
                                                val resolvedUri = VaultStorageManager.resolvePlayableUri(context, jid, rawUri)
                                                val res = VaultStorageManager.exportInternalJobToSystemFiles(
                                                    context = context,
                                                    jobId = jid,
                                                    currentUriStr = resolvedUri,
                                                    folderName = jobFolderMap[jid]
                                                )
                                                if (res.success) {
                                                    savedOk++
                                                } else {
                                                    failedCount++
                                                }
                                            }
                                            onDeletedIdsChange(VaultStorageManager.getDeletedJobIds(context))
                                            folderTick++
                                            privateTick++
                                            selectedJobIds = emptySet()
                                            val msg = when {
                                                savedOk == 0 -> "Save failed — original files kept"
                                                failedCount > 0 -> "Saved $savedOk file(s) to Movies/Snagly ($failedCount failed, kept in Downloads)"
                                                incompleteSelectedCount > 0 -> "Saved $savedOk file(s) to Movies/Snagly. Only completed files can be saved"
                                                else -> "Saved $savedOk file(s) to Movies/Snagly"
                                            }
                                            toast(context, msg)
                                        }
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f).height(36.dp)
                            ) {
                                Icon(Icons.Default.Download, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save All", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }

                            // Move: moves selected completed files to a custom folder or system SAF folder
                            OutlinedButton(
                                onClick = {
                                    if (completedSelected.isEmpty()) {
                                        toast(context, "Only completed files can be moved")
                                    } else {
                                        if (incompleteSelectedCount > 0) {
                                            toast(context, "Only completed files can be moved")
                                        }
                                        bulkMoveDialogOpen = true
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f).height(36.dp)
                            ) {
                                Icon(Icons.Default.DriveFileMove, null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Move", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }

                            // Delete All: cancels ongoing downloads and deletes selected items with confirmation
                            OutlinedButton(
                                onClick = {
                                    bulkDeleteFilesFromDisk = true
                                    bulkDeleteDialogOpen = true
                                },
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.weight(1f).height(36.dp)
                            ) {
                                Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Delete All", color = MaterialTheme.colorScheme.error, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                }
            } else {
                // Compact Screen Header (no Private video count exposed; eye icon removed)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Column {
                            Text(
                                text = if (selectedVaultTab == 1) "Private" else "Downloads",
                                fontSize = 23.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (selectedVaultTab == 0) {
                                val countSubtitle = if (activeDownloadCount > 0) {
                                    "$activeDownloadCount active · $savedCount saved"
                                } else {
                                    "$savedCount saved"
                                }
                                Text(
                                    text = countSubtitle,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    text = "PIN & Biometric protected",
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { context.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.FolderOpen, "System Downloads", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        }
                        // [FIX-CLEAR-CANCELED-FAILED] Strictly clear ONLY failed and canceled (non-paused) downloads.
                        // Never delete SUCCEEDED (completed), active (RUNNING/ENQUEUED), or PAUSED downloads,
                        // and never call work.pruneWork() because WorkManager pruning also wipes SUCCEEDED records.
                        TextButton(
                            onClick = {
                                val clearableJobs = jobs.filter { job ->
                                    val jid = job.id.toString()
                                    val isCanceledNotPaused = job.state == WorkInfo.State.CANCELLED && jid !in pausedIds
                                    (job.state == WorkInfo.State.FAILED || isCanceledNotPaused) && jid !in deletedIds
                                }
                                val clearableStr = clearableJobs.map { it.id.toString() }.toSet()
                                val clearableUuids = clearableJobs.map { it.id }.toSet()
                                if (clearableStr.isEmpty()) {
                                    toast(context, "No canceled or failed downloads to clear")
                                } else {
                                    VaultStorageManager.markJobsDeleted(context, clearableStr)
                                    onDeletedIdsChange(deletedIds + clearableStr)
                                    onDismissBatchIds(clearableUuids)
                                    scope.launch {
                                        val res = snackbarHostState.showSnackbar(
                                            message = "Cleared ${clearableStr.size} canceled/failed item(s)",
                                            actionLabel = "UNDO",
                                            duration = SnackbarDuration.Short
                                        )
                                        if (res == SnackbarResult.ActionPerformed) {
                                            VaultStorageManager.unmarkJobsDeleted(context, clearableStr)
                                            onDeletedIdsChange(VaultStorageManager.getDeletedJobIds(context))
                                        }
                                    }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.wrapContentWidth()
                        ) {
                            Icon(Icons.Default.DeleteSweep, null, tint = activeAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Clear Failed",
                                color = activeAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (storageText.isNotEmpty() && !selectionMode) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = storageText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isLowStorage) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Top Switcher: Create New Folder (left) vs Private (right, no count)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = if (selectedVaultTab == 0) BorderStroke(1.5.dp, activeAccent) else null,
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .clickable {
                            if (selectedVaultTab == 1) {
                                selectedVaultTab = 0
                            } else {
                                newFolderDraft = ""
                                createFolderDialogOpen = true
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(activeContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (selectedVaultTab == 1) Icons.Default.Folder else Icons.Default.CreateNewFolder,
                                null,
                                tint = activeAccent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (selectedVaultTab == 1) "Downloads" else "Create New Folder",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (selectedVaultTab == 1) "Back to folders" else "Organize videos",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = if (selectedVaultTab == 1) BorderStroke(1.5.dp, Color(0xFF8B5CF6)) else null,
                    modifier = Modifier
                        .weight(1f)
                        .height(64.dp)
                        .clickable {
                            if (selectedVaultTab == 1) {
                                selectedVaultTab = 0
                            } else if (privateUnlocked) {
                                selectedVaultTab = 1
                            } else {
                                pinSheetOpen = true
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF2E1065).copy(alpha = 0.65f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (privateUnlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                null,
                                tint = Color(0xFFA78BFA),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column {
                            Text("Private", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(
                                text = if (privateUnlocked) "Unlocked" else "PIN protected",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // FIX: Downloads tab toggle for progress & completion notifications (default ON, saved permanently)
            if (selectedVaultTab == 0 && !selectionMode) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val next = !showDownloadNotifications
                            scope.launch {
                                settings.setShowDownloadNotifications(next)
                                AutoDownloadWorker.onNotificationPreferenceChanged(context, next)
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (showDownloadNotifications) activeContainer
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (showDownloadNotifications) Icons.Default.Notifications else Icons.Default.NotificationsOff,
                                contentDescription = null,
                                tint = if (showDownloadNotifications) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Show in notification bar",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.5.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (showDownloadNotifications) {
                                    "Download progress & completion alerts"
                                } else {
                                    "Hidden · no notifications (downloads run in-app & auto-resume)"
                                },
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        // FIX: Smooth non-bouncy animated toggle respecting system Remove Animations
                        SnaglySwitch(
                            checked = showDownloadNotifications,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    settings.setShowDownloadNotifications(enabled)
                                    AutoDownloadWorker.onNotificationPreferenceChanged(context, enabled)
                                }
                            }
                        )
                    }
                }
            }

            // Private Vault one-time storage notice + unmigrated gallery migration banner
            if (selectedVaultTab == 1 && privateUnlocked) {
                if (showUninstallNotice) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF2E1065).copy(alpha = 0.25f),
                        border = BorderStroke(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Private videos are hidden from Gallery & other apps. They are removed if you uninstall Snagly.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    privatePrefs.edit().putBoolean("warned_uninstall", true).apply()
                                    showUninstallNotice = false
                                }
                            ) { Text("Got it", fontSize = 11.sp) }
                        }
                    }
                }
                if (unmigratedPrivateJobs.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = activeContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${unmigratedPrivateJobs.size} private video(s) still visible in Gallery",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                enabled = !migratingVault,
                                onClick = {
                                    scope.launch {
                                        migratingVault = true
                                        var okCount = 0
                                        for (j in unmigratedPrivateJobs) {
                                            val uri = j.outputData.getString("URI") ?: continue
                                            val res = VaultStorageManager.movePublicUriToVault(context, j.id.toString(), uri)
                                            if (res.success) okCount++
                                        }
                                        migratingVault = false
                                        privateTick++
                                        toast(context, "Hidden $okCount video(s) from Gallery")
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(32.dp)
                            ) {
                                Text(if (migratingVault) "Moving..." else "Hide Now", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            // Custom Folders Filter Bar (when viewing standard Downloads)
            if (selectedVaultTab == 1 && privateUnlocked) {
                TextButton(onClick = { newFolderDraft = ""; createFolderDialogOpen = true }) { Text("+ New private folder") }
            }
            if ((selectedVaultTab == 0 || privateUnlocked) && customFolders.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val folderTabs = listOf<String?>(null) + customFolders
                    folderTabs.forEach { folder ->
                        val active = selectedFolder == folder
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) activeContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (active) activeAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .height(32.dp)
                                .clickable { selectedFolder = folder }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Default.Folder,
                                    null,
                                    tint = if (active) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = folder ?: "All Videos",
                                    fontSize = 12.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (active) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Internal Manual Video Link Detector (kept in code for app architecture, hidden from user UI)
            if (SHOW_MANUAL_LINK_DETECTOR) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.height(54.dp).padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.ContentPaste, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                        BasicTextField(
                            value = pasteUrl,
                            onValueChange = { pasteUrl = it },
                            singleLine = true,
                            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { pasteUrl = findUrl(clipboard.getText()?.text) ?: pasteUrl }) {
                            Text("Paste", color = activeAccent, fontSize = 12.sp)
                        }
                        Button(
                            onClick = { findUrl(pasteUrl)?.let { triggerProbe(it, maxResolution) } },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Icon(Icons.Default.Bolt, null, modifier = Modifier.size(15.dp))
                            Text("Find", fontSize = 12.sp)
                        }
                    }
                }
            }

            if (visibleJobs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(bottom = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.widthIn(max = 260.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (selectedVaultTab == 1) Icons.Default.Lock else Icons.Default.Folder,
                                null,
                                tint = if (selectedVaultTab == 1) Color(0xFFA78BFA) else activeAccent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = when {
                                selectedVaultTab == 1 -> "Private is empty"
                                selectedFolder != null -> "No videos in $selectedFolder"
                                else -> "No downloads yet"
                            },
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = when {
                                selectedVaultTab == 1 -> "Tap Lock on any saved download to hide videos behind your PIN."
                                selectedFolder != null -> "Tap Folder on any downloaded video to move it into $selectedFolder."
                                else -> "Browse any video website and tap Download when a video is ready."
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleJobs, key = { it.id }) { job ->
                        val savedMeta = remember(job.id) { saved(context, job.id) }
                        val isGeneralFile = job.outputData.getBoolean("IS_GENERAL_FILE", false) ||
                            job.progress.getBoolean("IS_GENERAL_FILE", false) ||
                            (savedMeta?.firstOrNull() == "__GENERAL__")
                        val generalMime = job.outputData.getString("MIME_TYPE")?.ifBlank { null }
                            ?: job.progress.getString("MIME_TYPE")?.ifBlank { null }
                            ?: (if (isGeneralFile) savedMeta?.getOrNull(3)?.ifBlank { null } else null)
                            ?: "*/*"
                        val percent = job.progress.getInt("PROGRESS", 0)
                        val rawTitle = job.outputData.getString("TITLE")
                            ?: job.progress.getString("TITLE")
                            ?: (if (isGeneralFile) savedMeta?.getOrNull(2)?.ifBlank { null } else savedMeta?.getOrNull(3)?.ifBlank { null })
                            ?: if (isGeneralFile) "Downloaded File" else "Video"
                        val title = if (isGeneralFile) rawTitle else sanitizeMediaTitle(rawTitle)

                        val downloadedBytes = job.outputData.getLong("DOWNLOADED_BYTES", -1L)
                            .takeIf { it >= 0L }
                            ?: job.progress.getLong("DOWNLOADED_BYTES", 0L)
                        val downloadedHuman = formatHumanBytes(downloadedBytes)
                        val sizeText = job.outputData.getString("SIZE")?.ifBlank { null }
                            ?: job.progress.getString("SIZE")?.ifBlank { null }
                            ?: downloadedHuman
                        val speedText = job.progress.getString("SPEED")?.ifBlank { null } ?: ""
                        val resText = job.outputData.getString("RES")?.ifBlank { null }
                            ?: job.progress.getString("RES")?.ifBlank { null }
                            ?: if (isGeneralFile) AutoDownloadWorker.badgeForGeneralFile(title, generalMime) else "HD"
                        val rawSavedUriStr = job.outputData.getString("URI")?.ifBlank { null }
                        val savedUriStr = VaultStorageManager.resolvePlayableUri(context, job.id.toString(), rawSavedUriStr)
                        val isInSystemFiles = isGeneralFile || (selectedVaultTab == 0 && VaultStorageManager.isExportedToSystemFiles(context, job.id.toString(), savedUriStr))
                        val isPaused = job.id.toString() in pausedIds
                        val isKept = job.id.toString() in keepIds
                        val isPriv = job.id.toString() in privateIds
                        val assignedFolder = jobFolderMap[job.id.toString()]
                        var cardMenuOpen by remember { mutableStateOf(false) }

                        val thumbBitmap by produceState<Bitmap?>(initialValue = null, key1 = savedUriStr, key2 = isGeneralFile) {
                            if (savedUriStr != null && (!isGeneralFile || generalMime.startsWith("video/", ignoreCase = true))) {
                                value = withContext(Dispatchers.IO) {
                                    val mmr = MediaMetadataRetriever()
                                    try {
                                        mmr.setDataSource(context, Uri.parse(savedUriStr))
                                        mmr.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                                    } catch (_: Exception) {
                                        null
                                    } finally {
                                        runCatching { mmr.release() }
                                    }
                                }
                            }
                        }

                        val jobIdStr = job.id.toString()
                        val isSelected = jobIdStr in selectedJobIds
                        val toggleSelection: () -> Unit = {
                            selectedJobIds = if (isSelected) selectedJobIds - jobIdStr else selectedJobIds + jobIdStr
                        }

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) activeContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) activeAccent else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (selectionMode) {
                                            toggleSelection()
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        if (!selectionMode) {
                                            selectedJobIds = setOf(jobIdStr)
                                        } else {
                                            toggleSelection()
                                        }
                                    }
                                )
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (selectionMode) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { toggleSelection() },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = activeAccent,
                                                uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(width = 96.dp, height = 56.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                Brush.linearGradient(
                                                    listOf(Color(0xFF1E293B), Color(0xFF0F172A))
                                                )
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (thumbBitmap != null) {
                                            Image(
                                                bitmap = thumbBitmap!!.asImageBitmap(),
                                                contentDescription = title,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            val fileIcon = when {
                                                !isGeneralFile && resText.contains("Audio", ignoreCase = true) -> Icons.Default.MusicNote
                                                !isGeneralFile -> Icons.Default.Movie
                                                generalMime.contains("pdf", true) || title.endsWith(".pdf", true) -> Icons.Default.PictureAsPdf
                                                generalMime.contains("zip", true) || title.endsWith(".zip", true) || title.endsWith(".rar", true) || title.endsWith(".7z", true) -> Icons.Default.FolderZip
                                                generalMime.startsWith("image/", true) -> Icons.Default.Image
                                                generalMime.startsWith("audio/", true) -> Icons.Default.MusicNote
                                                generalMime.contains("word", true) || generalMime.contains("document", true) || generalMime.contains("sheet", true) || generalMime.startsWith("text/", true) -> Icons.Default.Description
                                                else -> Icons.Default.InsertDriveFile
                                            }
                                            Icon(
                                                fileIcon,
                                                null,
                                                tint = activeAccent.copy(alpha = 0.85f),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .padding(4.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color.Black.copy(alpha = 0.72f))
                                                .padding(horizontal = 5.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = resText,
                                                color = Color.White,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = title,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val metaLine = listOfNotNull(
                                            resText.takeIf { it.isNotEmpty() },
                                            sizeText.takeIf { it.isNotEmpty() },
                                            assignedFolder?.takeIf { selectedVaultTab == 0 && !isGeneralFile },
                                            if (isGeneralFile) "Downloads/Snagly" else if (selectedVaultTab == 0) { if (isInSystemFiles) "In Files" else "In Browser" } else null,
                                            "Pinned".takeIf { isKept },
                                            speedText.takeIf { it.isNotEmpty() }
                                        ).joinToString(" · ")
                                        if (metaLine.isNotEmpty()) {
                                            Text(
                                                text = metaLine,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                when (job.state) {
                                    WorkInfo.State.SUCCEEDED -> {
                                        if (isGeneralFile) {
                                            // FIX: General website file downloads save directly to Downloads/Snagly; Open, Share, and Remove (list-only, never deletes public file)
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = Color(0xFF059669).copy(alpha = 0.14f),
                                                        border = BorderStroke(1.dp, Color(0xFF059669).copy(alpha = 0.35f))
                                                    ) {
                                                        Text(
                                                            text = "Downloads/Snagly",
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = Color(0xFF059669),
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                        )
                                                    }
                                                    if (savedUriStr != null) {
                                                        IconButton(
                                                            onClick = {
                                                                val shareUri = VaultStorageManager.getShareableUri(context, savedUriStr)
                                                                val send = Intent(Intent.ACTION_SEND).apply {
                                                                    type = generalMime.ifBlank { "*/*" }
                                                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                                }
                                                                runCatching {
                                                                    context.startActivity(Intent.createChooser(send, "Share file"))
                                                                }.onFailure {
                                                                    toast(context, "Unable to share file")
                                                                }
                                                            },
                                                            modifier = Modifier.size(34.dp)
                                                        ) {
                                                            Icon(Icons.Default.Share, "Share", modifier = Modifier.size(18.dp))
                                                        }
                                                    }
                                                    IconButton(
                                                        onClick = {
                                                            // Remove from Snagly Downloads list only; public Downloads/Snagly copy stays untouched
                                                            val jid = job.id.toString()
                                                            VaultStorageManager.markJobDeleted(context, jid)
                                                            onDeletedIdsChange(VaultStorageManager.getDeletedJobIds(context))
                                                            toast(context, "Removed from list (saved file kept)")
                                                        },
                                                        modifier = Modifier.size(34.dp)
                                                    ) {
                                                        Icon(Icons.Default.Close, "Remove from list", modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                                if (savedUriStr != null) {
                                                    Button(
                                                        onClick = {
                                                            val openUri = VaultStorageManager.getShareableUri(context, savedUriStr)
                                                            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                                                setDataAndType(openUri, generalMime.ifBlank { "*/*" })
                                                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            }
                                                            runCatching {
                                                                context.startActivity(viewIntent)
                                                            }.onFailure {
                                                                toast(context, "No app installed to open $resText files")
                                                            }
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier.height(34.dp).wrapContentWidth()
                                                    ) {
                                                        Icon(Icons.Default.OpenInNew, null, modifier = Modifier.size(15.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text("Open", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                                                    }
                                                }
                                            }
                                        } else {
                                        // [FIX-BUTTON-TEXT-CLIPPING] Split completed download actions into a spacious
                                        // 2-row layout with wrapContentWidth(), maxLines = 1, softWrap = false, and
                                        // 12dp-16dp horizontal padding so "Play", "Save", "Private", and "Folder" never clip.
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (savedUriStr != null) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        if (selectedVaultTab == 0) {
                                                            if (!isInSystemFiles) {
                                                                OutlinedButton(
                                                                    onClick = {
                                                                        val jid = job.id.toString()
                                                                        scope.launch {
                                                                            // FIX: Copy to Movies/Snagly, verify exact size, and only on success stop playback (if active) and remove internal copy + Downloads entry.
                                                                            val res = VaultStorageManager.exportInternalJobToSystemFiles(
                                                                                context = context,
                                                                                jobId = jid,
                                                                                currentUriStr = savedUriStr,
                                                                                folderName = jobFolderMap[jid]
                                                                            )
                                                                            if (res.success) {
                                                                                onDeletedIdsChange(VaultStorageManager.getDeletedJobIds(context))
                                                                            }
                                                                            folderTick++
                                                                            privateTick++
                                                                            toast(context, res.message)
                                                                        }
                                                                    },
                                                                    shape = CircleShape,
                                                                    border = BorderStroke(1.dp, activeAccent),
                                                                    colors = ButtonDefaults.outlinedButtonColors(
                                                                        containerColor = activeContainer.copy(alpha = 0.55f),
                                                                        contentColor = activeAccent
                                                                    ),
                                                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                                                    modifier = Modifier
                                                                        .height(34.dp)
                                                                        .wrapContentWidth()
                                                                ) {
                                                                    Text(
                                                                        text = "Save",
                                                                        fontSize = 12.sp,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        maxLines = 1,
                                                                        softWrap = false,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                            } else {
                                                                // [FIX-NO-DOUBLE-STORAGE] Exported item points directly to MediaStore URI with internal copy removed
                                                                Surface(
                                                                    shape = CircleShape,
                                                                    color = Color(0xFF059669).copy(alpha = 0.14f),
                                                                    border = BorderStroke(1.dp, Color(0xFF059669).copy(alpha = 0.35f)),
                                                                    modifier = Modifier.wrapContentWidth()
                                                                ) {
                                                                    Text(
                                                                        text = "Saved to Device",
                                                                        fontSize = 11.sp,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        color = Color(0xFF059669),
                                                                        maxLines = 1,
                                                                        softWrap = false,
                                                                        overflow = TextOverflow.Ellipsis,
                                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        IconButton(
                                                            onClick = {
                                                                val shareUri = VaultStorageManager.getShareableUri(context, savedUriStr)
                                                                val send = Intent(Intent.ACTION_SEND).apply {
                                                                    type = if (resText.contains("Audio", ignoreCase = true)) "audio/*" else "video/*"
                                                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                                }
                                                                context.startActivity(Intent.createChooser(send, "Share media"))
                                                            },
                                                            modifier = Modifier.size(34.dp)
                                                        ) {
                                                            Icon(Icons.Default.Share, "Share", modifier = Modifier.size(18.dp))
                                                        }
                                                        Box {
                                                            IconButton(
                                                                onClick = { cardMenuOpen = true },
                                                                modifier = Modifier.size(34.dp)
                                                            ) {
                                                                Icon(Icons.Default.MoreVert, "More Actions", modifier = Modifier.size(18.dp))
                                                            }
                                                            DropdownMenu(
                                                                expanded = cardMenuOpen,
                                                                onDismissRequest = { cardMenuOpen = false },
                                                                modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                                            ) {
                                                                if (selectedVaultTab == 0 && !isInSystemFiles) {
                                                                    DropdownMenuItem(
                                                                        leadingIcon = { Icon(Icons.Default.UploadFile, null, tint = activeAccent, modifier = Modifier.size(18.dp)) },
                                                                        text = { Text("Move to System Files", fontSize = 15.sp) },
                                                                        onClick = {
                                                                            cardMenuOpen = false
                                                                            val jid = job.id.toString()
                                                                            scope.launch {
                                                                                // FIX: Same verified Movies/Snagly Save flow as the primary Save button; keeps both copies on failure/cancel.
                                                                                val res = VaultStorageManager.exportInternalJobToSystemFiles(
                                                                                    context = context,
                                                                                    jobId = jid,
                                                                                    currentUriStr = savedUriStr,
                                                                                    folderName = jobFolderMap[jid]
                                                                                )
                                                                                if (res.success) {
                                                                                    onDeletedIdsChange(VaultStorageManager.getDeletedJobIds(context))
                                                                                }
                                                                                folderTick++
                                                                                privateTick++
                                                                                toast(context, res.message)
                                                                            }
                                                                        }
                                                                    )
                                                                }
                                                                DropdownMenuItem(
                                                                    leadingIcon = { Icon(Icons.Default.QrCode2, null, modifier = Modifier.size(18.dp)) },
                                                                    text = { Text("Share to Phone (QR)", fontSize = 15.sp) },
                                                                    onClick = {
                                                                        cardMenuOpen = false
                                                                        qrShareTarget = QrShareTarget(title, savedUriStr)
                                                                    }
                                                                )
                                                                DropdownMenuItem(
                                                                    leadingIcon = {
                                                                        Icon(
                                                                            if (isKept) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                                            null,
                                                                            modifier = Modifier.size(18.dp)
                                                                        )
                                                                    },
                                                                    text = { Text(if (isKept) "Unpin (Allow Auto-Delete)" else "Keep (Pin Forever)", fontSize = 15.sp) },
                                                                    onClick = {
                                                                        cardMenuOpen = false
                                                                        val pinned = VaultStorageManager.toggleKeepId(context, job.id.toString())
                                                                        keepTick++
                                                                        toast(context, if (pinned) "Pinned — protected from auto-delete" else "Unpinned")
                                                                    }
                                                                )
                                                                DropdownMenuItem(
                                                                    leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp)) },
                                                                    text = { Text("Delete", color = MaterialTheme.colorScheme.error, fontSize = 15.sp) },
                                                                    onClick = {
                                                                        cardMenuOpen = false
                                                                        deleteConfirmTarget = Triple(job.id, title, savedUriStr)
                                                                    }
                                                                )
                                                            }
                                                        }
                                                    }

                                                    Button(
                                                        onClick = {
                                                            val playlist = visibleJobs
                                                                .filter { it.state == WorkInfo.State.SUCCEEDED && !it.outputData.getBoolean("IS_GENERAL_FILE", false) }
                                                                .mapNotNull { j ->
                                                                    val jUri = VaultStorageManager.resolvePlayableUri(
                                                                        context,
                                                                        j.id.toString(),
                                                                        j.outputData.getString("URI")?.ifBlank { null }
                                                                    ) ?: return@mapNotNull null
                                                                    val jRawTitle = j.outputData.getString("TITLE")
                                                                        ?: j.progress.getString("TITLE")
                                                                        ?: saved(context, j.id)?.getOrNull(3)?.ifBlank { null }
                                                                        ?: "Video"
                                                                    PlayerLaunchRequest(
                                                                        title = sanitizeMediaTitle(jRawTitle),
                                                                        uriString = jUri,
                                                                        webSubtitles = emptyList(),
                                                                        referer = "",
                                                                        userAgent = UserAgentProfile.MOBILE_CHROME.ua
                                                                    )
                                                                }
                                                            val clickedIdx = playlist.indexOfFirst { it.uriString == savedUriStr }.coerceAtLeast(0)
                                                            if (playlist.isNotEmpty()) {
                                                                onPlayMedia(playlist, clickedIdx)
                                                            } else {
                                                                onPlayMedia(
                                                                    listOf(PlayerLaunchRequest(title = title, uriString = savedUriStr)),
                                                                    0
                                                                )
                                                            }
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                                                        shape = RoundedCornerShape(10.dp),
                                                        modifier = Modifier
                                                            .height(36.dp)
                                                            .wrapContentWidth()
                                                    ) {
                                                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(
                                                            text = "Play",
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                TextButton(
                                                    onClick = {
                                                        val jid = job.id.toString()
                                                        scope.launch {
                                                            if (jid in privateIds) {
                                                                val res = VaultStorageManager.removeVaultToPublic(context, jid, jobFolderMap[jid])
                                                                privateTick++
                                                                toast(context, res.message)
                                                            } else if (savedUriStr != null) {
                                                                val res = VaultStorageManager.movePublicUriToVault(context, jid, savedUriStr)
                                                                privateTick++
                                                                toast(context, res.message)
                                                            }
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                                    modifier = Modifier
                                                        .height(32.dp)
                                                        .wrapContentWidth()
                                                ) {
                                                    Icon(
                                                        if (selectedVaultTab == 1) Icons.Default.LockOpen else Icons.Default.Lock,
                                                        null,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = if (selectedVaultTab == 1) "Unvault" else "Private",
                                                        fontSize = 12.sp,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }

                                                if (selectedVaultTab == 0 || privateUnlocked) {
                                                    TextButton(
                                                        onClick = { moveFolderTargetJob = job.id to savedUriStr },
                                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                                                        modifier = Modifier
                                                            .height(32.dp)
                                                            .wrapContentWidth()
                                                    ) {
                                                        Icon(Icons.Default.DriveFileMove, null, modifier = Modifier.size(15.dp))
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(
                                                            text = "Folder",
                                                            fontSize = 12.sp,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        }
                                    }
                                    WorkInfo.State.FAILED, WorkInfo.State.CANCELLED -> {
                                        // [FIX-INDIVIDUAL-REMOVE] Provide a direct "Remove" button alongside Resume/Retry
                                        // on every Paused, Canceled, and Failed download card, with non-clipping text layout.
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = if (isPaused) "Paused" else (job.outputData.getString("ERROR") ?: "Download interrupted"),
                                                color = if (isPaused) Color(0xFFF59E0B) else MaterialTheme.colorScheme.error,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.End,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedButton(
                                                    onClick = {
                                                        val jid = job.id.toString()
                                                        VaultStorageManager.markJobDeleted(context, jid)
                                                        onPausedIdsChange(pausedIds - jid)
                                                        onDeletedIdsChange(deletedIds + jid)
                                                        onDismissBatchIds(setOf(job.id))
                                                        scope.launch(Dispatchers.IO) {
                                                            runCatching { work.cancelWorkById(job.id) }
                                                            runCatching { YoutubeDL.getInstance().destroyProcessById(jid) }
                                                            val resumeKey = saved(context, job.id)?.getOrNull(5)?.ifBlank { null }
                                                            if (resumeKey != null) {
                                                                runCatching { File(context.cacheDir, "work_$resumeKey").deleteRecursively() }
                                                            }
                                                        }
                                                        toast(context, "Removed from list")
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .height(34.dp)
                                                        .wrapContentWidth()
                                                ) {
                                                    Icon(Icons.Default.Close, null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = "Remove",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Spacer(Modifier.width(8.dp))
                                                OutlinedButton(
                                                    onClick = {
                                                        onPausedIdsChange(pausedIds - job.id.toString())
                                                        retry(context, job.id)
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                                    modifier = Modifier
                                                        .height(34.dp)
                                                        .wrapContentWidth()
                                                ) {
                                                    Icon(if (isPaused) Icons.Default.PlayArrow else Icons.Default.Refresh, null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = if (isPaused) "Resume" else "Retry",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    else -> {
                                        if (percent > 0) {
                                            LinearProgressIndicator(
                                                progress = { percent / 100f },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .clip(CircleShape),
                                                color = activeAccent,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                                            )
                                        } else {
                                            LinearProgressIndicator(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .clip(CircleShape),
                                                color = activeAccent,
                                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                                            )
                                        }
                                        val progressStatus = job.progress.getString("STATUS")?.ifBlank { null }
                                        val activeLabel = when {
                                            job.state == WorkInfo.State.ENQUEUED -> "Waiting for network..."
                                            progressStatus != null && percent > 0 -> "$progressStatus · $percent%"
                                            progressStatus != null -> progressStatus
                                            percent > 0 -> "Downloading · $percent%"
                                            else -> "Connecting..."
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = activeLabel,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                TextButton(
                                                    onClick = {
                                                        onPausedIdsChange(pausedIds + job.id.toString())
                                                        work.cancelWorkById(job.id)
                                                        YoutubeDL.getInstance().destroyProcessById(job.id.toString())
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    modifier = Modifier.wrapContentWidth()
                                                ) {
                                                    Icon(Icons.Default.Pause, null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        text = "Pause",
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                TextButton(
                                                    onClick = {
                                                        onPausedIdsChange(pausedIds - job.id.toString())
                                                        work.cancelWorkById(job.id)
                                                        YoutubeDL.getInstance().destroyProcessById(job.id.toString())
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                                    modifier = Modifier.wrapContentWidth()
                                                ) {
                                                    Icon(Icons.Default.Close, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(3.dp))
                                                    Text(
                                                        text = "Cancel",
                                                        color = MaterialTheme.colorScheme.error,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (createFolderDialogOpen) {
        SnaglyAlertDialog(
            onDismissRequest = { createFolderDialogOpen = false },
            title = { Text("Create New Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderDraft,
                    onValueChange = { newFolderDraft = it },
                    singleLine = true,
                    placeholder = { Text("Folder name (e.g. Movies, Music)") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val created = VaultStorageManager.createFolder(context, newFolderDraft, isPrivate = isPrivateTab)
                        if (created != null) {
                            folderTick++
                            selectedFolder = created
                            createFolderDialogOpen = false
                            toast(context, "Folder \"$created\" created")
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { createFolderDialogOpen = false }) { Text("Cancel") }
            }
        )
    }

    moveFolderTargetJob?.let { (jobId, savedUri) ->
        val jid = jobId.toString()
        val currentFolder = jobFolderMap[jid]
        SnaglyAlertDialog(
            onDismissRequest = { moveFolderTargetJob = null },
            title = { Text("Move to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (currentFolder == null) activeContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                VaultStorageManager.assignJobFolder(context, jid, null)
                                folderTick++
                                if (savedUri != null) {
                                    if (selectedVaultTab == 0) scope.launch(Dispatchers.IO) { moveMediaToSnaglySubfolder(context, jid, savedUri, null) }
                                }
                                moveFolderTargetJob = null
                                toast(context, "Moved to Default Downloads")
                            }
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Folder, null, tint = activeAccent, modifier = Modifier.size(18.dp))
                            Text(if (selectedVaultTab == 1) "No folder" else "Default Downloads", fontWeight = FontWeight.Medium)
                        }
                    }
                    customFolders.forEach { folder ->
                        val active = currentFolder == folder
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) activeContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    VaultStorageManager.assignJobFolder(context, jid, folder)
                                    folderTick++
                                    if (savedUri != null) {
                                        if (selectedVaultTab == 0) scope.launch(Dispatchers.IO) { moveMediaToSnaglySubfolder(context, jid, savedUri, folder) }
                                    }
                                    moveFolderTargetJob = null
                                    toast(context, "Moved to $folder")
                                }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.Folder, null, tint = activeAccent, modifier = Modifier.size(18.dp))
                                Text(folder, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            moveFolderTargetJob = null
                            newFolderDraft = ""
                            createFolderDialogOpen = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CreateNewFolder, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create New Folder")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveFolderTargetJob = null }) { Text("Close") }
            }
        )
    }

    if (pinSheetOpen) {
        MaskedPinKeypadBottomSheet(
            title = "Unlock Private",
            subtitle = "Enter your PIN or use Biometrics",
            settings = settings,
            mode = PinSheetMode.UNLOCK,
            pinLengthHint = vaultPinLength,
            recoveryQuestion = recoveryQuestion,
            biometricEnabled = biometricEnabled,
            accentColor = activeAccent,
            onDismiss = { pinSheetOpen = false },
            onPinVerified = {
                onPrivateUnlockedChange(true)
                selectedVaultTab = 1
                pinSheetOpen = false
            }
        )
    }

    qrShareTarget?.let { target ->
        QrShareBottomSheet(
            target = target,
            accentColor = activeAccent,
            onDismiss = { qrShareTarget = null }
        )
    }

    deleteConfirmTarget?.let { (jobId, delTitle, delUri) ->
        SnaglyAlertDialog(
            onDismissRequest = { deleteConfirmTarget = null },
            title = { Text("Delete Video?") },
            text = { Text("Delete \"$delTitle\" permanently from storage?", fontSize = 14.sp) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val jid = jobId.toString()
                        // FIX: Stop foreground, background, or PiP playback and remove media notification/mini-player BEFORE deleting the video.
                        val candidateUris = VaultStorageManager.collectLocalCandidateUris(context, jid, delUri)
                        onStopPlaybackForUris(candidateUris)
                        VaultStorageManager.markJobDeleted(context, jid)
                        onDeletedIdsChange(deletedIds + jid)
                        deleteConfirmTarget = null
                        toast(context, "Deleted")
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                VaultStorageManager.deleteJobMedia(context, jid, delUri)
                                runCatching { work.cancelWorkById(jobId) }
                                // [FIX-CLEAR-CANCELED-FAILED] Do not call work.pruneWork() so sibling SUCCEEDED downloads remain intact
                            }
                            privateTick++
                            folderTick++
                            onDeletedIdsChange(VaultStorageManager.getDeletedJobIds(context))
                        }
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Bulk Move Dialog for Multi-Select Mode (Custom Snagly Folders + Android SAF System Folder Picker)
    if (bulkMoveDialogOpen) {
        val completedToMove = visibleJobs.filter { it.id.toString() in selectedJobIds && it.state == WorkInfo.State.SUCCEEDED }
        SnaglyAlertDialog(
            onDismissRequest = { bulkMoveDialogOpen = false },
            title = { Text("Move ${completedToMove.size} Completed File(s)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = activeContainer,
                        border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                bulkMoveDialogOpen = false
                                pendingSafMoveJobs = completedToMove.map { j ->
                                    j.id.toString() to VaultStorageManager.resolvePlayableUri(
                                        context,
                                        j.id.toString(),
                                        j.outputData.getString("URI")?.ifBlank { null }
                                    )
                                }
                                safMoveTreeLauncher.launch(null)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.FolderOpen, null, tint = activeAccent, modifier = Modifier.size(18.dp))
                            Column {
                                Text("Choose Device Folder (Storage)", fontWeight = FontWeight.SemiBold, color = activeAccent, fontSize = 13.sp)
                                Text("Pick any folder on internal storage or SD card", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                bulkMoveDialogOpen = false
                                scope.launch {
                                    completedToMove.forEach { j ->
                                        val jid = j.id.toString()
                                        val uri = VaultStorageManager.resolvePlayableUri(context, jid, j.outputData.getString("URI")?.ifBlank { null })
                                        VaultStorageManager.assignJobFolder(context, jid, null)
                                        if (uri != null && selectedVaultTab == 0) {
                                            withContext(Dispatchers.IO) { moveMediaToSnaglySubfolder(context, jid, uri, null) }
                                        }
                                    }
                                    folderTick++
                                    selectedJobIds = emptySet()
                                    toast(context, "Moved ${completedToMove.size} file(s) to Default Downloads")
                                }
                            }
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Folder, null, tint = activeAccent, modifier = Modifier.size(18.dp))
                            Text(if (selectedVaultTab == 1) "No folder" else "Default Downloads", fontWeight = FontWeight.Medium)
                        }
                    }

                    customFolders.forEach { folder ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    bulkMoveDialogOpen = false
                                    scope.launch {
                                        completedToMove.forEach { j ->
                                            val jid = j.id.toString()
                                            val uri = VaultStorageManager.resolvePlayableUri(context, jid, j.outputData.getString("URI")?.ifBlank { null })
                                            VaultStorageManager.assignJobFolder(context, jid, folder)
                                            if (uri != null && selectedVaultTab == 0) {
                                                withContext(Dispatchers.IO) { moveMediaToSnaglySubfolder(context, jid, uri, folder) }
                                            }
                                        }
                                        folderTick++
                                        selectedJobIds = emptySet()
                                        toast(context, "Moved ${completedToMove.size} file(s) to $folder")
                                    }
                                }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.Folder, null, tint = activeAccent, modifier = Modifier.size(18.dp))
                                Text(folder, fontWeight = FontWeight.Medium)
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            bulkMoveDialogOpen = false
                            newFolderDraft = ""
                            createFolderDialogOpen = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CreateNewFolder, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create New Folder")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { bulkMoveDialogOpen = false }) { Text("Cancel") }
            }
        )
    }

    // [FIX-DELETE-ALL-WARNING] Mandatory confirmation dialog before Delete All in Downloads so accidental taps never wipe files
    if (bulkDeleteDialogOpen) {
        val jobsToDelete = visibleJobs.filter { it.id.toString() in selectedJobIds }
        val activeToCancelCount = jobsToDelete.count { !it.state.isFinished }
        SnaglyAlertDialog(
            onDismissRequest = { bulkDeleteDialogOpen = false },
            icon = { Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Delete Downloads?", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (activeToCancelCount > 0) {
                            "Delete ${jobsToDelete.size} selected download(s)? $activeToCancelCount active download(s) will be canceled. This action cannot be undone."
                        } else {
                            "Delete ${jobsToDelete.size} selected download(s)? This action cannot be undone."
                        },
                        fontSize = 14.sp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { bulkDeleteFilesFromDisk = !bulkDeleteFilesFromDisk }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = bulkDeleteFilesFromDisk,
                            onCheckedChange = { bulkDeleteFilesFromDisk = it },
                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.error)
                        )
                        Text(
                            text = "Also delete downloaded file(s) from device storage",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        val deleteFiles = bulkDeleteFilesFromDisk
                        val idsStr = jobsToDelete.map { it.id.toString() }.toSet()
                        // FIX: Stop foreground, background, or PiP playback for any selected video BEFORE bulk deleting entries or files.
                        val allCandidateUris = jobsToDelete.flatMap { j ->
                            val jid = j.id.toString()
                            val raw = j.outputData.getString("URI")?.ifBlank { null }
                            val resolved = VaultStorageManager.resolvePlayableUri(context, jid, raw)
                            VaultStorageManager.collectLocalCandidateUris(context, jid, resolved)
                        }
                        onStopPlaybackForUris(allCandidateUris)
                        bulkDeleteDialogOpen = false
                        selectedJobIds = emptySet()
                        VaultStorageManager.markJobsDeleted(context, idsStr)
                        onDeletedIdsChange(deletedIds + idsStr)
                        onPausedIdsChange(pausedIds - idsStr)
                        toast(context, "Deleted ${jobsToDelete.size} item(s)")
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                jobsToDelete.forEach { j ->
                                    val jid = j.id.toString()
                                    if (!j.state.isFinished) {
                                        runCatching { work.cancelWorkById(j.id) }
                                        runCatching { YoutubeDL.getInstance().destroyProcessById(jid) }
                                    }
                                    if (deleteFiles) {
                                        val uri = VaultStorageManager.resolvePlayableUri(
                                            context,
                                            jid,
                                            j.outputData.getString("URI")?.ifBlank { null }
                                        )
                                        VaultStorageManager.deleteJobMedia(context, jid, uri)
                                    }
                                }
                                runCatching { work.pruneWork() }
                            }
                            privateTick++
                            folderTick++
                            onDeletedIdsChange(VaultStorageManager.getDeletedJobIds(context))
                        }
                    }
                ) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { bulkDeleteDialogOpen = false }) { Text("Cancel") }
            }
        )
    }
}

enum class PinSheetMode {
    UNLOCK,
    VERIFY_TO_CHANGE,
    SET_NEW_PIN
}

@Composable
fun MaskedPinKeypadBottomSheet(
    title: String,
    subtitle: String,
    settings: SettingsManager,
    mode: PinSheetMode,
    pinLengthHint: Int = 4,
    recoveryQuestion: String = "",
    biometricEnabled: Boolean = false,
    accentColor: Color,
    onDismiss: () -> Unit,
    onPinVerified: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var step by remember(mode) { mutableStateOf(mode) }
    var pinBuffer by remember { mutableStateOf("") }
    var firstEntry by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var recoveryDialogOpen by remember { mutableStateOf(false) }
    var recoveryAnswerDraft by remember { mutableStateOf("") }
    var recoveryError by remember { mutableStateOf<String?>(null) }

    val targetLength = if (step == PinSheetMode.SET_NEW_PIN) 6 else pinLengthHint.coerceIn(4, 6)
    val isVerifyStep = step == PinSheetMode.UNLOCK || step == PinSheetMode.VERIFY_TO_CHANGE

    val currentTitle = when (step) {
        PinSheetMode.UNLOCK -> title
        PinSheetMode.VERIFY_TO_CHANGE -> "Verify Current PIN"
        PinSheetMode.SET_NEW_PIN -> if (firstEntry == null) "Set New PIN" else "Confirm New PIN"
    }
    val currentSubtitle = when (step) {
        PinSheetMode.UNLOCK -> subtitle
        PinSheetMode.VERIFY_TO_CHANGE -> "Enter your current PIN or use Biometrics first"
        PinSheetMode.SET_NEW_PIN -> if (firstEntry == null) "Enter a new 4–6 digit PIN" else "Re-enter your new PIN to confirm"
    }

    fun launchBiometric(allowDeviceCredential: Boolean = false) {
        val activity = context.findFragmentActivity()
        if (activity == null) {
            errorMsg = "Biometric prompt unavailable in current window"
            return
        }
        val mgr = BiometricManager.from(context)
        val authenticators = if (allowDeviceCredential) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        }
        val status = mgr.canAuthenticate(authenticators)
        if (status != BiometricManager.BIOMETRIC_SUCCESS) {
            errorMsg = when (status) {
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "No fingerprint, face, or screen lock enrolled on this device."
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "Biometric hardware unavailable on this device."
                else -> "Biometric authentication unavailable."
            }
            return
        }

        val executor = ContextCompat.getMainExecutor(context)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    pinBuffer = ""
                    errorMsg = null
                    if (step == PinSheetMode.VERIFY_TO_CHANGE || allowDeviceCredential) {
                        step = PinSheetMode.SET_NEW_PIN
                        firstEntry = null
                        recoveryDialogOpen = false
                    } else {
                        onPinVerified("")
                    }
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        errorMsg = errString.toString()
                    }
                }
            }
        )
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(if (allowDeviceCredential) "Recover Private PIN" else "Unlock Private")
            .setSubtitle(
                if (allowDeviceCredential) "Verify your device screen lock or biometrics to reset PIN"
                else "Use fingerprint or face unlock"
            )
            .setAllowedAuthenticators(authenticators)
        if (!allowDeviceCredential) {
            builder.setNegativeButtonText("Use PIN")
        }
        runCatching { prompt.authenticate(builder.build()) }.onFailure {
            errorMsg = "Unable to start biometric prompt"
        }
    }

    LaunchedEffect(biometricEnabled, step) {
        if (biometricEnabled && isVerifyStep) {
            val mgr = BiometricManager.from(context)
            val auths = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
            if (mgr.canAuthenticate(auths) == BiometricManager.BIOMETRIC_SUCCESS) {
                launchBiometric(allowDeviceCredential = false)
            }
        }
    }

    fun verifyCurrentPinAttempt(candidate: String) {
        scope.launch {
            val valid = settings.verifyVaultPin(candidate)
            if (valid) {
                errorMsg = null
                pinBuffer = ""
                if (step == PinSheetMode.VERIFY_TO_CHANGE) {
                    step = PinSheetMode.SET_NEW_PIN
                    firstEntry = null
                } else {
                    onPinVerified(candidate)
                }
            } else {
                errorMsg = "Incorrect PIN. Try again."
                pinBuffer = ""
            }
        }
    }

    fun submitDigit(d: String) {
        if (pinBuffer.length >= 6) return
        pinBuffer += d
        errorMsg = null
        if (isVerifyStep && pinBuffer.length == pinLengthHint.coerceIn(4, 6)) {
            verifyCurrentPinAttempt(pinBuffer)
        }
    }

    fun confirmAction() {
        if (isVerifyStep) {
            if (pinBuffer.length < 4) {
                errorMsg = "Enter your PIN"
                return
            }
            verifyCurrentPinAttempt(pinBuffer)
            return
        }
        if (pinBuffer.length < 4) {
            errorMsg = "Enter at least 4 digits"
            return
        }
        if (firstEntry == null) {
            firstEntry = pinBuffer
            pinBuffer = ""
            errorMsg = null
        } else {
            if (pinBuffer == firstEntry) {
                onPinVerified(pinBuffer)
            } else {
                errorMsg = "PINs did not match. Try again."
                firstEntry = null
                pinBuffer = ""
            }
        }
    }

    SnaglyAnimatedBottomSheetDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(currentTitle, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(currentSubtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 6.dp)
            ) {
                repeat(targetLength) { i ->
                    val filled = i < pinBuffer.length
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(if (filled) accentColor else MaterialTheme.colorScheme.surfaceVariant)
                            .border(
                                width = 1.dp,
                                color = if (filled) accentColor else MaterialTheme.colorScheme.outline,
                                shape = CircleShape
                            )
                    )
                }
            }

            if (errorMsg != null) {
                Text(errorMsg!!, fontSize = 12.sp, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
            }

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf(if (biometricEnabled && isVerifyStep) "BIO" else "CLR", "0", "DEL")
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.widthIn(max = 280.dp)) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        row.forEach { keyLabel ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                                    .clickable {
                                        when (keyLabel) {
                                            "DEL" -> if (pinBuffer.isNotEmpty()) pinBuffer = pinBuffer.dropLast(1)
                                            "CLR" -> { pinBuffer = ""; errorMsg = null }
                                            "BIO" -> launchBiometric(allowDeviceCredential = false)
                                            else -> submitDigit(keyLabel)
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when (keyLabel) {
                                        "DEL" -> Icon(Icons.AutoMirrored.Filled.Backspace, "Backspace", modifier = Modifier.size(20.dp))
                                        "CLR" -> Text("Clear", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        "BIO" -> Icon(Icons.Default.Fingerprint, "Biometrics", tint = accentColor, modifier = Modifier.size(22.dp))
                                        else -> Text(keyLabel, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isVerifyStep || pinBuffer.length >= 4) {
                Button(
                    onClick = { confirmAction() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(
                        text = if (step == PinSheetMode.SET_NEW_PIN && firstEntry == null) "Continue" else "Confirm",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (isVerifyStep) {
                TextButton(
                    onClick = {
                        recoveryAnswerDraft = ""
                        recoveryError = null
                        recoveryDialogOpen = true
                    }
                ) {
                    Text("Forgot PIN? Recover", fontSize = 13.sp, color = accentColor, fontWeight = FontWeight.Medium)
                }
            }
        }
    }

    if (recoveryDialogOpen) {
        SnaglyAlertDialog(
            onDismissRequest = { recoveryDialogOpen = false },
            title = { Text("Recover Private PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (recoveryQuestion.isNotBlank()) {
                        Text(
                            text = "Security Question: $recoveryQuestion",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp
                        )
                        OutlinedTextField(
                            value = recoveryAnswerDraft,
                            onValueChange = {
                                recoveryAnswerDraft = it
                                recoveryError = null
                            },
                            singleLine = true,
                            placeholder = { Text("Enter recovery answer") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (recoveryError != null) {
                            Text(recoveryError!!, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        Text(
                            text = "Verify with your device screen lock (PIN, pattern, or biometrics) to securely reset your Private PIN.",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { launchBiometric(allowDeviceCredential = true) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Fingerprint, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Verify with Device Lock")
                    }
                }
            },
            confirmButton = {
                if (recoveryQuestion.isNotBlank()) {
                    Button(
                        onClick = {
                            scope.launch {
                                val ok = settings.verifyRecoveryAnswer(recoveryAnswerDraft)
                                if (ok) {
                                    recoveryDialogOpen = false
                                    step = PinSheetMode.SET_NEW_PIN
                                    firstEntry = null
                                    pinBuffer = ""
                                    errorMsg = null
                                } else {
                                    recoveryError = "Incorrect recovery answer"
                                }
                            }
                        }
                    ) { Text("Verify") }
                }
            },
            dismissButton = {
                TextButton(onClick = { recoveryDialogOpen = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .snaglyClickable { onCheckedChange(!checked) }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontWeight = FontWeight.Medium, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SnaglySwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun SettingsScreen(
    settings: SettingsManager,
    themeMode: AppThemeMode,
    darkTheme: Boolean,
    accentTheme: AccentTheme,
    textZoom: Int,
    defaultTranslateLang: String,
    vaultPinLength: Int,
    recoveryQuestion: String,
    biometricEnabled: Boolean,
    backgroundPlayEnabled: Boolean,
    hideInRecents: Boolean,
    shakeToHide: Boolean,
    privateMinimize: Boolean,
    audioFormat: String,
    autoDeleteMode: String,
    autoDeleteIncludePrivate: Boolean,
    autoDeleteConfirmed: Boolean,
    halfScreenSwipe: Boolean,
    tabCount: Int,
    downloadState: DownloadIndicatorState,
    hasDetectedStreams: Boolean,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onOpenTabs: () -> Unit,
    onOpenDownloads: () -> Unit,
    onClearBrowserCache: () -> Unit,
    onReloadActiveTab: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    var adMaster by remember { mutableStateOf(AdBlock.masterEnabled) }
    var adPopups by remember { mutableStateOf(AdBlock.popupsEnabled) }
    var adTrackers by remember { mutableStateOf(AdBlock.trackersEnabled) }

    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var changePinSheetOpen by remember { mutableStateOf(false) }
    var recoverySetupOpen by remember { mutableStateOf(false) }
    var recoveryPinInput by remember { mutableStateOf("") }
    var recoveryQDraft by remember(recoveryQuestion) { mutableStateOf(recoveryQuestion) }
    var recoveryADraft by remember { mutableStateOf("") }
    var recoverySetupError by remember { mutableStateOf<String?>(null) }
    var pendingAutoDeleteMode by remember { mutableStateOf<String?>(null) }

    val activeAccent = if (darkTheme) accentTheme.darkPrimary else accentTheme.lightPrimary
    val activeContainer = if (darkTheme) accentTheme.containerDark else accentTheme.containerLight
    val dividerColor = if (darkTheme) Color(0xFF222B30) else Color(0xFFE2E8F0)

    fun matchesQuery(vararg text: String): Boolean {
        if (searchQuery.isBlank()) return true
        return text.any { it.contains(searchQuery.trim(), ignoreCase = true) }
    }

    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            SnaglyBottomToolbar(
                canGoBack = canGoBack,
                canGoForward = canGoForward,
                isHomeActive = false,
                tabCount = tabCount,
                downloadState = downloadState,
                hasDetectedStreams = hasDetectedStreams,
                accentTheme = accentTheme,
                darkTheme = darkTheme,
                onBack = onBack,
                onForward = onForward,
                onHome = onHome,
                onTabs = onOpenTabs,
                onDownloads = onOpenDownloads
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(bottom = innerPadding.calculateBottomPadding())
            ) {
            // Settings Top Bar with Live Search & 3-dot Menu
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (searchExpanded) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp),
                                cursorBrush = SolidColor(activeAccent),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = {
                                    searchQuery = ""
                                    searchExpanded = false
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Default.Close, "Close Search", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Text(
                            text = "Settings",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { searchExpanded = true }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Search, "Search Settings", modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.MoreVert, "More", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Card 1: Theme & Accent
                if (matchesQuery("theme", "accent", "dark", "light", "color", "blue", "teal", "violet", "emerald", "coral")) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                                // [FIX-THEME-LIGHT-DEFAULT] 3-way Theme Selector (Light / Dark / System Default) defaulting to Light
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Theme & Accent", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(3.dp),
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            AppThemeMode.entries.forEach { option ->
                                                val selected = themeMode == option
                                                Surface(
                                                    shape = RoundedCornerShape(9.dp),
                                                    color = if (selected) activeAccent else Color.Transparent,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clickable {
                                                            scope.launch { settings.setThemeMode(option) }
                                                        }
                                                ) {
                                                    Box(
                                                        modifier = Modifier.padding(vertical = 8.dp),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = if (option == AppThemeMode.SYSTEM) "System" else option.label,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AccentTheme.entries.forEach { theme ->
                                        val selected = accentTheme == theme
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.clickable {
                                                scope.launch { settings.setAccentTheme(theme) }
                                            }
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .then(
                                                        if (selected) {
                                                            Modifier.border(2.dp, theme.darkPrimary, CircleShape)
                                                        } else Modifier
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(theme.darkPrimary),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (selected) {
                                                        Icon(Icons.Default.Check, contentDescription = theme.label, tint = Color.White, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                            Text(
                                                text = theme.label,
                                                fontSize = 11.sp,
                                                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Card 2: Ad Blocker
                if (matchesQuery("ad blocker", "pop-ups", "trackers", "private browsing", "shield")) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(activeContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Shield, null, tint = activeAccent, modifier = Modifier.size(19.dp))
                                        }
                                        Text("Ad Blocker", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = activeContainer
                                    ) {
                                        Text(
                                            text = if (adMaster) "Protected" else "Disabled",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = activeAccent,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                SettingsToggleRow("Enable Ad Blocker", "Hide banner ads and video ads on websites", adMaster) {
                                    adMaster = it
                                    AdBlock.masterEnabled = it
                                    AdBlock.savePreferences(context)
                                    onReloadActiveTab()
                                }
                                HorizontalDivider(color = dividerColor, thickness = 1.dp)
                                SettingsToggleRow("Block Pop-ups", "Block unwanted pop-ups while allowing sign-in & checkout dialogs", adPopups) {
                                    adPopups = it
                                    AdBlock.popupsEnabled = it
                                    AdBlock.savePreferences(context)
                                }
                                HorizontalDivider(color = dividerColor, thickness = 1.dp)
                                SettingsToggleRow("Private Browsing Protection", "Block website trackers with EasyPrivacy", adTrackers) {
                                    adTrackers = it
                                    AdBlock.trackersEnabled = it
                                    AdBlock.savePreferences(context)
                                }
                                HorizontalDivider(color = dividerColor, thickness = 1.dp)
                                // FIX: Display EasyList + EasyPrivacy rule counts, manual update trigger, and GPLv3 / CC BY-SA 3.0 license attribution
                                var updatingLists by remember { mutableStateOf(false) }
                                var listStatsTick by remember { mutableIntStateOf(0) }
                                val ruleCount = remember(listStatsTick) { AdBlock.totalCompiledRuleCount() }
                                val lastUpdatedText = remember(listStatsTick) {
                                    val ts = AdBlock.lastListUpdatedAt
                                    if (ts <= 0L) "Built-in rules active · updates every 3 days"
                                    else "Updated ${DateFormat.format("MMM d, HH:mm", ts)} · auto-updates every 3 days"
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = "EasyList & EasyPrivacy ($ruleCount rules)",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = lastUpdatedText,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(
                                        enabled = !updatingLists,
                                        onClick = {
                                            updatingLists = true
                                            scope.launch {
                                                val ok = withContext(Dispatchers.IO) { AdBlock.forceSyncHosts(context) }
                                                updatingLists = false
                                                listStatsTick++
                                                toast(
                                                    context,
                                                    if (ok) "Filter lists updated (${AdBlock.totalCompiledRuleCount()} rules)" else "Filter lists are up to date"
                                                )
                                            }
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.height(34.dp)
                                    ) {
                                        Text(if (updatingLists) "Updating..." else "Update Now", fontSize = 12.sp)
                                    }
                                }
                                Text(
                                    text = AdBlock.FILTER_LIST_LICENSE_NOTICE,
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 14.sp
                                )
                            }
                        }
                    }
                }

                // FIX: Site Permissions management card (Location, Camera, Microphone) with per-site clear and Reset All
                if (matchesQuery("permission", "permissions", "site", "location", "camera", "microphone", "reset", "privacy")) {
                    item {
                        var sitePermRefresh by remember { mutableIntStateOf(0) }
                        val savedSites = remember(sitePermRefresh) { SitePermissionStore.getAllSites(context) }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(activeContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.PrivacyTip, null, tint = activeAccent, modifier = Modifier.size(19.dp))
                                        }
                                        Column {
                                            Text("Site Permissions", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                            Text(
                                                text = "Location, camera & microphone access per site",
                                                fontSize = 11.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    if (savedSites.isNotEmpty()) {
                                        TextButton(
                                            onClick = {
                                                SitePermissionStore.resetAll(context)
                                                sitePermRefresh++
                                                toast(context, "All site permissions reset")
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text("Reset All", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }

                                if (savedSites.isEmpty()) {
                                    Text(
                                        text = "No site permissions saved yet. Websites will always ask you first before requesting Android access.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    savedSites.entries.forEachIndexed { idx, (siteHost, perms) ->
                                        if (idx > 0) {
                                            HorizontalDivider(color = dividerColor, thickness = 1.dp)
                                        }
                                        val summary = perms.entries.joinToString(" · ") { (type, decision) ->
                                            "${type.label}: ${if (decision == SitePermissionDecision.ALLOW) "Allowed" else "Blocked"}"
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                                Text(
                                                    text = siteHost,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = summary,
                                                    fontSize = 11.5.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    SitePermissionStore.resetSite(context, siteHost)
                                                    sitePermRefresh++
                                                    toast(context, "Reset permissions for $siteHost")
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Default.Close, "Reset $siteHost", modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Card 3: Private Lock (PIN + Biometrics + Quick Hide + Hide in Recents)
                if (matchesQuery("private", "pin", "lock", "fingerprint", "biometric", "security", "recovery", "shake", "hide", "recents", "minimize")) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Private Lock & Quick Hide", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clickable { changePinSheetOpen = true },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Default.Lock, null, tint = activeAccent, modifier = Modifier.size(19.dp))
                                        Text("Change Private PIN", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = "Verified",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    }
                                }

                                HorizontalDivider(color = dividerColor, thickness = 1.dp)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .clickable {
                                            recoveryPinInput = ""
                                            recoveryADraft = ""
                                            recoverySetupError = null
                                            recoverySetupOpen = true
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Default.HelpOutline, null, tint = activeAccent, modifier = Modifier.size(19.dp))
                                        Column {
                                            Text("PIN Recovery Question", fontSize = 15.sp, fontWeight = FontWeight.Medium)
                                            Text(
                                                text = if (recoveryQuestion.isNotBlank()) "Configured" else "Add a backup question if you forget your PIN",
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }

                                HorizontalDivider(color = dividerColor, thickness = 1.dp)

                                SettingsToggleRow(
                                    title = "Unlock with Biometrics",
                                    subtitle = "Use Fingerprint or Face Unlock for Private",
                                    checked = biometricEnabled
                                ) { enabled ->
                                    if (enabled) {
                                        val mgr = BiometricManager.from(context)
                                        val res = mgr.canAuthenticate(
                                            BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK
                                        )
                                        if (res == BiometricManager.BIOMETRIC_SUCCESS) {
                                            scope.launch { settings.setBiometricLock(true) }
                                            toast(context, "Biometric unlock enabled")
                                        } else {
                                            toast(context, "Enroll fingerprint or face unlock in Android Settings first")
                                        }
                                    } else {
                                        scope.launch { settings.setBiometricLock(false) }
                                    }
                                }

                                HorizontalDivider(color = dividerColor, thickness = 1.dp)

                                SettingsToggleRow(
                                    title = "Hide in Recent Apps",
                                    subtitle = "Blank screenshots and app switcher preview while Private is unlocked",
                                    checked = hideInRecents
                                ) { enabled ->
                                    scope.launch { settings.setHideInRecents(enabled) }
                                }

                                HorizontalDivider(color = dividerColor, thickness = 1.dp)

                                SettingsToggleRow(
                                    title = "Shake to Hide (Private)",
                                    subtitle = "Shake firmly while using Snagly to lock Private & reset tab",
                                    checked = shakeToHide
                                ) { enabled ->
                                    scope.launch { settings.setShakeToHide(enabled) }
                                }

                                HorizontalDivider(color = dividerColor, thickness = 1.dp)

                                SettingsToggleRow(
                                    title = "Minimize App on Private Hide",
                                    subtitle = "Also send Snagly to background when Private Quick Hide is triggered",
                                    checked = privateMinimize
                                ) { enabled ->
                                    scope.launch { settings.setPrivateMinimize(enabled) }
                                }
                            }
                        }
                    }
                }

                // Card 4: Player & Downloads
                if (matchesQuery("player", "background", "audio", "mp3", "m4a", "gesture", "swipe", "brightness", "volume", "download")) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Player & Downloads", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)

                                SettingsToggleRow(
                                    title = "Background Audio Play",
                                    subtitle = "Keep playing audio with lock-screen controls when screen is off",
                                    checked = backgroundPlayEnabled
                                ) { enabled ->
                                    if (enabled && Build.VERSION.SDK_INT >= 33) {
                                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    scope.launch { settings.setBackgroundPlay(enabled) }
                                }

                                HorizontalDivider(color = dividerColor, thickness = 1.dp)

                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                        Text("Audio Download Format", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                        Text("Format used for Audio Only downloads", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            listOf("m4a" to "M4A", "mp3" to "MP3").forEach { (fmt, label) ->
                                                val selected = audioFormat == fmt
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (selected) activeAccent else Color.Transparent,
                                                    modifier = Modifier.clickable {
                                                        scope.launch { settings.setAudioFormat(fmt) }
                                                    }
                                                ) {
                                                    Text(
                                                        text = label,
                                                        fontSize = 12.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(color = dividerColor, thickness = 1.dp)

                                SettingsToggleRow(
                                    title = "Half-Screen Brightness & Volume Swipe",
                                    subtitle = "Drag anywhere on left/right half of player instead of side rails",
                                    checked = halfScreenSwipe
                                ) { enabled ->
                                    scope.launch { settings.setHalfScreenSwipe(enabled) }
                                }
                            }
                        }
                    }
                }

                // Card 5: Storage & Auto-Cleanup
                if (matchesQuery("storage", "cleanup", "auto", "delete", "watched", "private")) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Storage & Auto-Cleanup", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)

                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Delete videos after watching", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                                    Text(
                                        text = "Applies 24h after reaching 90%+ of a downloaded video (pinned videos are always safe).",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            listOf("off" to "Off", "ask" to "Ask First", "24h" to "After 24h").forEach { (mode, label) ->
                                                val selected = autoDeleteMode == mode
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = if (selected) activeAccent else Color.Transparent,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clickable {
                                                            if (mode != "off" && !autoDeleteConfirmed) {
                                                                pendingAutoDeleteMode = mode
                                                            } else {
                                                                if (mode == "ask" && Build.VERSION.SDK_INT >= 33) {
                                                                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                                }
                                                                scope.launch { settings.setAutoDeleteMode(mode) }
                                                            }
                                                        }
                                                ) {
                                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 7.dp)) {
                                                        Text(
                                                            text = label,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (autoDeleteMode != "off") {
                                    HorizontalDivider(color = dividerColor, thickness = 1.dp)
                                    SettingsToggleRow(
                                        title = "Include Private Vault",
                                        subtitle = "Also auto-clean watched Private videos when unpinned",
                                        checked = autoDeleteIncludePrivate
                                    ) { enabled ->
                                        scope.launch { settings.setAutoDeleteIncludePrivate(enabled) }
                                    }
                                }
                            }
                        }
                    }
                }

                // [FIX-FONT-SIZE] & [FIX-TRANSLATE-PAGE] Reading, Font Size & Webpage Translate Card
                if (matchesQuery("font", "size", "text", "zoom", "scale", "translate", "language", "reading")) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.FormatSize, null, tint = activeAccent, modifier = Modifier.size(18.dp))
                                    Text("Webpage Font Size (${textZoom}%)", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SUPPORTED_TEXT_ZOOM_STEPS.forEach { pct ->
                                        val selected = textZoom == pct
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selected) activeAccent else MaterialTheme.colorScheme.surfaceVariant,
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { scope.launch { settings.setTextZoom(pct) } }
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "${pct}%",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                                HorizontalDivider(color = dividerColor, thickness = 1.dp)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.GTranslate, null, tint = activeAccent, modifier = Modifier.size(18.dp))
                                    Text("Default Translate Language", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SUPPORTED_TRANSLATE_LANGUAGES.forEach { lang ->
                                        val selected = defaultTranslateLang.equals(lang.code, ignoreCase = true)
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = if (selected) activeContainer else MaterialTheme.colorScheme.surfaceVariant,
                                            border = if (selected) BorderStroke(1.dp, activeAccent) else null,
                                            modifier = Modifier.clickable { scope.launch { settings.setTranslateLang(lang.code) } }
                                        ) {
                                            Text(
                                                text = lang.label,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) activeAccent else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Card 6: About & Storage Summary
                if (matchesQuery("about", "snagly", "version", "cache", "storage")) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    SnaglyLogoMark(size = 36.dp, glowAlpha = 0.22f)
                                    Column(Modifier.weight(1f)) {
                                        Text("Snagly Browser", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                                        Text(
                                            text = "Version 4.7.0 · Fast private browser & media vault",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                HorizontalDivider(color = dividerColor, thickness = 1.dp)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(42.dp)
                                        .clickable { onClearBrowserCache() },
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                        Text("Clear Browser Cache", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                    }
                                    Icon(Icons.Default.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
            }

            // FIX: Top-anchored Settings overflow menu slides smoothly down from the top with dimmed backdrop and Back reverse animation
            SnaglyAnimatedTopMenu(
                expanded = menuOpen,
                onDismiss = { menuOpen = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Reset All Settings") },
                    onClick = {
                        menuOpen = false
                        scope.launch {
                            settings.resetAllSettings()
                            AutoDownloadWorker.onNotificationPreferenceChanged(context, true)
                        }
                        toast(context, "Settings reset to defaults")
                    }
                )
            }
        }
    }

    if (changePinSheetOpen) {
        MaskedPinKeypadBottomSheet(
            title = "Change Private PIN",
            subtitle = "Verify current PIN or biometrics first",
            settings = settings,
            mode = PinSheetMode.VERIFY_TO_CHANGE,
            pinLengthHint = vaultPinLength,
            recoveryQuestion = recoveryQuestion,
            biometricEnabled = biometricEnabled,
            accentColor = activeAccent,
            onDismiss = { changePinSheetOpen = false },
            onPinVerified = { newPin ->
                if (newPin.isNotBlank()) {
                    scope.launch { settings.setVaultPin(newPin) }
                    changePinSheetOpen = false
                    toast(context, "Private PIN updated")
                }
            }
        )
    }

    if (recoverySetupOpen) {
        SnaglyAlertDialog(
            onDismissRequest = { recoverySetupOpen = false },
            title = { Text("PIN Recovery Question") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = recoveryPinInput,
                        onValueChange = { recoveryPinInput = it.filter { ch -> ch.isDigit() }.take(6); recoverySetupError = null },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        label = { Text("Current Private PIN") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = recoveryQDraft,
                        onValueChange = { recoveryQDraft = it; recoverySetupError = null },
                        singleLine = true,
                        label = { Text("Recovery Question") },
                        placeholder = { Text("e.g. Childhood pet name?") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = recoveryADraft,
                        onValueChange = { recoveryADraft = it; recoverySetupError = null },
                        singleLine = true,
                        label = { Text("Recovery Answer") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (recoverySetupError != null) {
                        Text(recoverySetupError!!, fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            val pinOk = settings.verifyVaultPin(recoveryPinInput)
                            if (!pinOk) {
                                recoverySetupError = "Current PIN is incorrect"
                                return@launch
                            }
                            if (recoveryQDraft.isBlank() || recoveryADraft.isBlank()) {
                                recoverySetupError = "Enter both question and answer"
                                return@launch
                            }
                            settings.setRecoveryQuestion(recoveryQDraft, recoveryADraft)
                            recoverySetupOpen = false
                            toast(context, "Recovery question saved")
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { recoverySetupOpen = false }) { Text("Cancel") }
            }
        )
    }

    pendingAutoDeleteMode?.let { pendingMode ->
        SnaglyAlertDialog(
            onDismissRequest = { pendingAutoDeleteMode = null },
            title = { Text("Enable Watched Cleanup?") },
            text = {
                Text(
                    text = if (pendingMode == "24h") {
                        "Downloaded videos watched to 90%+ will be deleted automatically 24 hours later unless pinned with Keep. Private Vault videos remain excluded unless enabled below."
                    } else {
                        "Snagly will show a notification 24 hours after you finish watching a downloaded video so you can choose to Delete or Keep it."
                    },
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (pendingMode == "ask" && Build.VERSION.SDK_INT >= 33) {
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                    scope.launch {
                        settings.markAutoDeleteConfirmed()
                        settings.setAutoDeleteMode(pendingMode)
                    }
                    pendingAutoDeleteMode = null
                }) { Text("Enable") }
            },
            dismissButton = {
                TextButton(onClick = { pendingAutoDeleteMode = null }) { Text("Cancel") }
            }
        )
    }
}

private fun formatPlayerClock(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
    else String.format("%02d:%02d", m, s)
}

/** Hides status bar + navigation bar (true immersive fullscreen) and lets the video use the notch area. */
fun hideSystemBarsForPlayer(win: android.view.Window) {
    WindowCompat.setDecorFitsSystemWindows(win, false)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val attrs = win.attributes
        attrs.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        win.attributes = attrs
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        val attrs = win.attributes
        attrs.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        win.attributes = attrs
    }
    val ctrl = WindowCompat.getInsetsController(win, win.decorView)
    ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    ctrl.hide(WindowInsetsCompat.Type.systemBars())
}

/**
 * Transparent top-right video overlay showing ONLY current device Time and Battery % directly
 * on top of the fullscreen canvas while Android's system notification bar is completely hidden.
 */
@Composable
fun PlayerTimeAndBatteryOverlay(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var clockText by remember { mutableStateOf(DateFormat.getTimeFormat(context).format(Date())) }
    var batteryPct by remember { mutableIntStateOf(100) }
    var isCharging by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            clockText = DateFormat.getTimeFormat(context).format(Date())
            delay(5_000L)
        }
    }

    DisposableEffect(context) {
        fun readBattery(intent: Intent?) {
            if (intent == null) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            if (level >= 0) {
                batteryPct = ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100)
            }
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        }

        val initialIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        readBattery(initialIntent)

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) = readBattery(intent)
        }
        context.registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        onDispose { runCatching { context.unregisterReceiver(receiver) } }
    }

    val textShadow = Shadow(color = Color.Black.copy(alpha = 0.85f), offset = Offset(0f, 1f), blurRadius = 4f)
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = clockText,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(shadow = textShadow)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = if (isCharging) Icons.Default.BatteryChargingFull else Icons.Default.BatteryFull,
                contentDescription = "Battery",
                tint = if (batteryPct <= 15 && !isCharging) Color(0xFFFCA5A5) else Color.White,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "$batteryPct%",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(shadow = textShadow)
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun Media3PlayerDialog(
    playlist: List<PlayerLaunchRequest>,
    initialIndex: Int = 0,
    darkTheme: Boolean = true,
    backgroundPlayEnabled: Boolean = true,
    halfScreenSwipeEnabled: Boolean = false,
    onToggleBackgroundPlay: (Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val activity = context.findFragmentActivity() ?: (context as? Activity)
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val maxSystemVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }

    var currentIndex by remember(playlist, initialIndex) {
        mutableIntStateOf(initialIndex.coerceIn(0, (playlist.size - 1).coerceAtLeast(0)))
    }
    val currentReq = playlist.getOrNull(currentIndex.coerceIn(0, (playlist.size - 1).coerceAtLeast(0))) ?: return
    val title = currentReq.title
    val uriString = currentReq.uriString
    val webSubtitles = currentReq.webSubtitles
    val referer = currentReq.referer
    val userAgent = currentReq.userAgent
    val hasPlaylist = playlist.size > 1

    fun playPrevious() {
        if (playlist.size > 1) {
            currentIndex = (currentIndex - 1 + playlist.size) % playlist.size
        }
    }

    fun playNext() {
        if (playlist.size > 1) {
            currentIndex = (currentIndex + 1) % playlist.size
        }
    }

    var controller by remember { mutableStateOf<MediaController?>(null) }
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

    LaunchedEffect(Unit) {
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        val mc = suspendCancellableCoroutine<MediaController?> { cont ->
            future.addListener(
                { cont.resume(runCatching { future.get() }.getOrNull()) },
                ContextCompat.getMainExecutor(context)
            )
            cont.invokeOnCancellation { future.cancel(true) }
        }
        if (mc != null) {
            controller = mc
        }
    }

    // [FIX-PLAYER-SEEK] Forward live WebView Cookie + Referer + User-Agent headers to PlaybackService
    // so HTTP byte-range seek requests on online streams succeed instead of resetting to 0:00.
    LaunchedEffect(uriString, controller) {
        val mc = controller ?: return@LaunchedEffect
        val liveCookie = runCatching {
            if (uriString.startsWith("http", ignoreCase = true)) {
                CookieManager.getInstance().getCookie(uriString)
                    ?: referer.takeIf { it.isNotBlank() }?.let { CookieManager.getInstance().getCookie(it) }
                    ?: ""
            } else ""
        }.getOrDefault("")
        val args = Bundle().apply {
            putString(PlaybackService.ARG_URI, uriString)
            putString(PlaybackService.ARG_TITLE, title)
            putString(PlaybackService.ARG_UA, userAgent)
            putString(PlaybackService.ARG_REFERER, referer)
            putString(PlaybackService.ARG_COOKIE, liveCookie)
        }
        mc.sendCustomCommand(SessionCommand(PlaybackService.CMD_SET_SOURCE, Bundle.EMPTY), args)
    }

    var displayTitle by remember(uriString) { mutableStateOf(title) }
    var renameDialogOpen by remember { mutableStateOf(false) }
    var renameDraft by remember(uriString) { mutableStateOf(title) }
    var shareMenuOpen by remember { mutableStateOf(false) }
    var qrShareTarget by remember { mutableStateOf<QrShareTarget?>(null) }

    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    var loopEnabled by remember { mutableStateOf(false) }
    var fitZoom by remember { mutableStateOf(false) }
    val config = LocalConfiguration.current
    var isLandscape by remember(config.orientation) {
        mutableStateOf(config.orientation == Configuration.ORIENTATION_LANDSCAPE)
    }
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var isLongPress2x by remember { mutableStateOf(false) }
    var speedBeforeHold by remember { mutableFloatStateOf(1f) }
    var positionMs by remember(uriString) { mutableLongStateOf(0L) }
    var durationMs by remember(uriString) { mutableLongStateOf(0L) }
    // [FIX-PLAYER-SEEK] Dedicated scrubbing state so the 250ms polling loop never fights the user's thumb
    var isUserScrubbing by remember(uriString) { mutableStateOf(false) }
    var scrubPositionMs by remember(uriString) { mutableLongStateOf(0L) }
    // FIX: Track a short post-seek grace window so MediaController IPC lag never snaps the seek bar back to the old position.
    var pendingSeekTargetMs by remember(uriString) { mutableLongStateOf(-1L) }
    var pendingSeekUntilMs by remember(uriString) { mutableLongStateOf(0L) }
    var watchedRecorded by remember(uriString) { mutableStateOf(false) }

    // Horizontal gesture seek & optional half-screen swipe state
    var isHorizontalSeeking by remember { mutableStateOf(false) }
    var seekPreviewMs by remember { mutableLongStateOf(0L) }
    var seekDeltaMs by remember { mutableLongStateOf(0L) }
    var verticalSwipePill by remember { mutableStateOf<String?>(null) }

    // Subtitle Engine State (Local .srt + Web Extract + Offset Sync + Translation + Preview)
    var subtitleSheetOpen by remember { mutableStateOf(false) }
    var subtitlesEnabled by remember { mutableStateOf(true) }
    var useTranslatedSubtitles by remember(uriString) { mutableStateOf(false) }
    var subtitleSourceLabel by remember(uriString) { mutableStateOf("None loaded") }
    var originalCues by remember(uriString) { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var translatedCues by remember(uriString) { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var targetLangCode by remember { mutableStateOf("en") }
    var targetLangName by remember { mutableStateOf("English") }
    var isFetchingSubtitle by remember { mutableStateOf(false) }
    var isTranslatingSubtitle by remember { mutableStateOf(false) }
    var previewTab by remember { mutableIntStateOf(0) } // 0 = Original Preview, 1 = Translated Preview

    val subOffsetPrefs = remember { context.getSharedPreferences("snagly_sub_offsets", 0) }
    var subtitleOffsetMs by remember(uriString) {
        mutableLongStateOf(subOffsetPrefs.getLong("off_$uriString", 0L))
    }
    fun updateSubOffset(nextMs: Long) {
        val clamped = nextMs.coerceIn(-30_000L, 30_000L)
        subtitleOffsetMs = clamped
        subOffsetPrefs.edit().putLong("off_$uriString", clamped).apply()
    }

    val activeCues = remember(originalCues, translatedCues, useTranslatedSubtitles) {
        if (useTranslatedSubtitles && translatedCues.isNotEmpty()) translatedCues else originalCues
    }
    val currentSubtitleLine = remember(activeCues, positionMs, subtitlesEnabled, subtitleOffsetMs) {
        if (!subtitlesEnabled) null
        else SubtitleManager.activeCueTextAt(activeCues, (positionMs - subtitleOffsetMs).coerceAtLeast(0L))
    }

    val srtFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isFetchingSubtitle = true
            val rawText = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openInputStream(uri)?.use { SubtitleManager.decodeSubtitle(it.readBytes()) } }.getOrNull()
            }
            isFetchingSubtitle = false
            if (!rawText.isNullOrBlank()) {
                val parsed = SubtitleManager.parseSrtCues(rawText)
                if (parsed.isNotEmpty()) {
                    originalCues = parsed
                    translatedCues = emptyList()
                    useTranslatedSubtitles = false
                    subtitlesEnabled = true
                    previewTab = 0
                    subtitleSourceLabel = uri.lastPathSegment?.substringAfterLast('/') ?: "Local SRT"
                    toast(context, "Loaded ${parsed.size} subtitle lines")
                } else {
                    toast(context, "No valid SRT/VTT/ASS cues found in file")
                }
            } else {
                toast(context, "Could not read this file")
            }
        }
    }

    var brightness by remember { mutableFloatStateOf(0.8f) }
    var volumeLevel by remember {
        mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxSystemVol.toFloat())
    }

    val latestController by androidx.compose.runtime.rememberUpdatedState(controller)
    val latestBackgroundPlay by androidx.compose.runtime.rememberUpdatedState(backgroundPlayEnabled)
    val latestIsPlaying by androidx.compose.runtime.rememberUpdatedState(isPlaying)
    val latestUri by androidx.compose.runtime.rememberUpdatedState(uriString)

    // FIX: Centralized duration resolution + seekTo() helper used by Slider, ±10s buttons, double-tap, and swipe seek.
    fun resolveDurationMs(mc: MediaController?): Long {
        val fromPlayer = mc?.duration?.takeIf { it != C.TIME_UNSET && it > 0L }
            ?: mc?.contentDuration?.takeIf { it != C.TIME_UNSET && it > 0L }
        return fromPlayer ?: durationMs.takeIf { it > 0L } ?: 0L
    }

    fun commitSeek(targetMs: Long) {
        val mc = controller ?: return
        val knownDur = resolveDurationMs(mc)
        val clamped = if (knownDur > 0L) targetMs.coerceIn(0L, knownDur) else targetMs.coerceAtLeast(0L)
        if (knownDur > 0L) durationMs = knownDur
        pendingSeekTargetMs = clamped
        pendingSeekUntilMs = SystemClock.elapsedRealtime() + 800L
        positionMs = clamped
        scrubPositionMs = clamped
        mc.seekTo(clamped)
    }

    // [FIX-PLAYER-SEEK] Pause position polling while the user drags the seekbar or swipe-seeks,
    // and never reset a valid durationMs back to 0L when Media3 reports C.TIME_UNSET during buffering/seeking.
    LaunchedEffect(controller) {
        val mc = controller ?: return@LaunchedEffect
        while (true) {
            isPlaying = mc.isPlaying
            val rawDuration = mc.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                ?: mc.contentDuration.takeIf { it != C.TIME_UNSET && it > 0L }
            if (rawDuration != null && rawDuration > 0L) {
                durationMs = rawDuration
            }
            if (!isUserScrubbing && !isHorizontalSeeking) {
                val rawPos = mc.currentPosition
                if (rawPos != C.TIME_UNSET && rawPos >= 0L) {
                    val now = SystemClock.elapsedRealtime()
                    if (now < pendingSeekUntilMs && pendingSeekTargetMs >= 0L) {
                        if (kotlin.math.abs(rawPos - pendingSeekTargetMs) <= 1_500L) {
                            pendingSeekUntilMs = 0L
                            pendingSeekTargetMs = -1L
                            positionMs = rawPos
                        }
                    } else {
                        pendingSeekTargetMs = -1L
                        positionMs = rawPos
                    }
                }
            }
            val activeUri = latestUri
            if (!watchedRecorded && !activeUri.startsWith("http", ignoreCase = true)) {
                val ended = mc.playbackState == Player.STATE_ENDED
                val ninetyPct = durationMs > 5_000L && positionMs >= (durationMs * 9L) / 10L
                if (ended || ninetyPct) {
                    watchedRecorded = true
                    VaultStorageManager.recordWatched(context, activeUri)
                }
            }
            delay(250L)
        }
    }

    DisposableEffect(lifecycleOwner, controller, backgroundPlayEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (backgroundPlayEnabled) {
                        playerViewRef?.player = null
                    } else {
                        controller?.pause()
                    }
                }
                Lifecycle.Event.ON_START -> {
                    playerViewRef?.player = controller
                }
                Lifecycle.Event.ON_RESUME -> {
                    activity?.window?.let { hideSystemBarsForPlayer(it) }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        onDispose {
            val lp = activity?.window?.attributes
            if (lp != null) {
                lp.screenBrightness = -1f
                activity.window.attributes = lp
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            latestController?.let { mc ->
                if (isLongPress2x) {
                    mc.setPlaybackSpeed(speedBeforeHold)
                }
                if (!latestBackgroundPlay || !latestIsPlaying) {
                    mc.pause()
                }
                mc.release()
            }
        }
    }

    fun toggleRotation() {
        val next = !isLandscape
        isLandscape = next
        activity?.requestedOrientation = if (next) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
    }

    fun applyBrightness(value: Float) {
        val clamped = value.coerceIn(0.05f, 1f)
        brightness = clamped
        val lp = activity?.window?.attributes
        if (lp != null) {
            lp.screenBrightness = clamped
            activity.window.attributes = lp
        }
    }

    fun applyVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        volumeLevel = clamped
        val targetVol = (clamped * maxSystemVol).toInt().coerceIn(0, maxSystemVol)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
    }

    // Render directly edge-to-edge over the Activity window (no Compose Dialog inset/scaling bugs)
    BackHandler(onBack = onDismiss)

    DisposableEffect(activity, darkTheme) {
        val win = activity?.window
        val decor = win?.decorView
        val focusListener = android.view.ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            // Bars can come back after a dialog / notification shade / app switch: hide them again
            if (hasFocus) win?.let { hideSystemBarsForPlayer(it) }
        }
        if (win != null) {
            win.statusBarColor = android.graphics.Color.TRANSPARENT
            win.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                win.isStatusBarContrastEnforced = false
                win.isNavigationBarContrastEnforced = false
            }
            win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            // Hide system notification bar + bottom nav bar completely while video player is open
            hideSystemBarsForPlayer(win)
            decor?.viewTreeObserver?.addOnWindowFocusChangeListener(focusListener)
        }
        onDispose {
            val w = activity?.window ?: return@onDispose
            runCatching {
                w.decorView.viewTreeObserver.takeIf { it.isAlive }?.removeOnWindowFocusChangeListener(focusListener)
            }
            w.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val attrs = w.attributes
                attrs.layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                w.attributes = attrs
            }
            val ctrl = WindowCompat.getInsetsController(w, w.decorView)
            ctrl.show(WindowInsetsCompat.Type.systemBars())
            ctrl.isAppearanceLightStatusBars = !darkTheme
            ctrl.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    // Re-apply immersive mode after every rotation (system can bring the bars back on config change)
    LaunchedEffect(config.orientation) {
        activity?.window?.let { hideSystemBarsForPlayer(it) }
    }

    // DO NOT CHANGE: Auto-rotate matches video aspect ratio once per loaded video without fighting manual rotation.
    // Auto-rotate to match the video: landscape video -> landscape fullscreen, portrait video -> portrait
    var autoOrientationDone by remember(uriString) { mutableStateOf(false) }
    DisposableEffect(controller, uriString) {
        val mc = controller
        // FIX: Sync duration immediately on STATE_READY / timeline changes so the seek bar becomes active right away for local remuxed videos.
        fun syncReadyDuration() {
            val resolved = mc?.duration?.takeIf { it != C.TIME_UNSET && it > 0L }
                ?: mc?.contentDuration?.takeIf { it != C.TIME_UNSET && it > 0L }
            if (resolved != null && resolved > 0L) {
                durationMs = resolved
            }
        }
        syncReadyDuration()
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    syncReadyDuration()
                }
            }

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                syncReadyDuration()
            }

            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                if (autoOrientationDone || videoSize.width <= 0 || videoSize.height <= 0) return
                autoOrientationDone = true
                val landscapeVideo = videoSize.width * videoSize.pixelWidthHeightRatio >= videoSize.height
                isLandscape = landscapeVideo
                activity?.requestedOrientation = if (landscapeVideo) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                }
            }
        }
        mc?.addListener(listener)
        onDispose { mc?.removeListener(listener) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // FIX: Keep gesture modifiers off the parent container of the controls/Slider so parent drags/holds never steal seek bar touches.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        playerViewRef = this
                        player = controller
                        useController = false
                        resizeMode = if (fitZoom) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                },
                update = { view ->
                    playerViewRef = view
                    if (view.player !== controller) view.player = controller
                    view.resizeMode = if (fitZoom) AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            )

            // FIX: Dedicated fullscreen gesture layer placed as a sibling BEHIND the HUD controls/seekbar.
            // Touches on the Slider or buttons are handled by the controls layer above and never intercepted here.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(locked, controller) {
                        detectTapGestures(
                            onPress = {
                                if (!locked) {
                                    var triggered2x = false
                                    val holdJob = scope.launch {
                                        delay(350L)
                                        triggered2x = true
                                        speedBeforeHold = playbackSpeed
                                        isLongPress2x = true
                                        controller?.setPlaybackSpeed(2.0f)
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    try {
                                        tryAwaitRelease()
                                    } finally {
                                        holdJob.cancel()
                                        if (triggered2x) {
                                            isLongPress2x = false
                                            playbackSpeed = speedBeforeHold
                                            controller?.setPlaybackSpeed(speedBeforeHold)
                                        }
                                    }
                                }
                            },
                            onTap = { controlsVisible = !controlsVisible },
                            onDoubleTap = { offset ->
                                val mc = controller ?: return@detectTapGestures
                                if (!locked) {
                                    val delta = if (offset.x < size.width / 2f) -10_000L else 10_000L
                                    val basePos = mc.currentPosition.coerceAtLeast(0L)
                                    commitSeek(basePos + delta)
                                }
                            }
                        )
                    }
                    .then(
                        if (!halfScreenSwipeEnabled) {
                            Modifier.pointerInput(locked, durationMs, controller) {
                                if (!locked) {
                                    var dragStartPos = 0L
                                    detectHorizontalDragGestures(
                                        onDragStart = {
                                            dragStartPos = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L
                                            seekPreviewMs = dragStartPos
                                            seekDeltaMs = 0L
                                            isHorizontalSeeking = true
                                        },
                                        onHorizontalDrag = { change, dragAmount ->
                                            change.consume()
                                            val knownDur = resolveDurationMs(controller)
                                            val spanMs = if (knownDur > 0L) knownDur.coerceIn(45_000L, 180_000L) else 90_000L
                                            val deltaMs = ((dragAmount / size.width.coerceAtLeast(1)) * spanMs).toLong()
                                            val maxPos = if (knownDur > 0L) knownDur else (dragStartPos + 600_000L)
                                            seekPreviewMs = (seekPreviewMs + deltaMs).coerceIn(0L, maxPos)
                                            seekDeltaMs = seekPreviewMs - dragStartPos
                                        },
                                        onDragEnd = {
                                            commitSeek(seekPreviewMs)
                                            isHorizontalSeeking = false
                                        },
                                        onDragCancel = {
                                            isHorizontalSeeking = false
                                        }
                                    )
                                }
                            }
                        } else {
                            Modifier.pointerInput(locked, durationMs, controller) {
                                if (!locked) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = true)
                                        val startX = down.position.x
                                        var totalDx = 0f
                                        var totalDy = 0f
                                        var mode = 0 // 0=none, 1=seek, 2=brightness, 3=volume
                                        var dragStartPos = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L
                                        val touchSlop = viewConfiguration.touchSlop

                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) break
                                            val delta = change.position - change.previousPosition
                                            totalDx += delta.x
                                            totalDy += delta.y

                                            if (mode == 0) {
                                                if (abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy)) {
                                                    mode = 1
                                                    dragStartPos = controller?.currentPosition?.coerceAtLeast(0L) ?: 0L
                                                    seekPreviewMs = dragStartPos
                                                    seekDeltaMs = 0L
                                                    isHorizontalSeeking = true
                                                } else if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx)) {
                                                    mode = if (startX < size.width * 0.45f) 2 else if (startX > size.width * 0.55f) 3 else 0
                                                }
                                            }

                                            when (mode) {
                                                1 -> {
                                                    change.consume()
                                                    val knownDur = resolveDurationMs(controller)
                                                    val spanMs = if (knownDur > 0L) knownDur.coerceIn(45_000L, 180_000L) else 90_000L
                                                    val deltaMs = ((delta.x / size.width.coerceAtLeast(1)) * spanMs).toLong()
                                                    val maxPos = if (knownDur > 0L) knownDur else (dragStartPos + 600_000L)
                                                    seekPreviewMs = (seekPreviewMs + deltaMs).coerceIn(0L, maxPos)
                                                    seekDeltaMs = seekPreviewMs - dragStartPos
                                                }
                                                2 -> {
                                                    change.consume()
                                                    applyBrightness(brightness - delta.y / (size.height.coerceAtLeast(1) * 0.6f))
                                                    verticalSwipePill = "Brightness ${(brightness * 100).toInt()}%"
                                                }
                                                3 -> {
                                                    change.consume()
                                                    applyVolume(volumeLevel - delta.y / (size.height.coerceAtLeast(1) * 0.6f))
                                                    verticalSwipePill = "Volume ${(volumeLevel * 100).toInt()}%"
                                                }
                                            }
                                        }

                                        if (mode == 1) {
                                            commitSeek(seekPreviewMs)
                                        }
                                        isHorizontalSeeking = false
                                        verticalSwipePill = null
                                    }
                                }
                            }
                        }
                    )
            )

            // Minimal transparent Time + Battery overlay directly over fullscreen video (system notification bar hidden)
            PlayerTimeAndBatteryOverlay(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .displayCutoutPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )

            if (controller == null) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.Center).size(36.dp)
                )
            }

            if (brightness < 0.75f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = ((0.75f - brightness) * 0.65f).coerceIn(0f, 0.55f)))
                )
            }

            // Live Synced Subtitle Overlay
            if (!currentSubtitleLine.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = if (controlsVisible && !locked) 130.dp else 36.dp)
                ) {
                    Text(
                        text = currentSubtitleLine,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            // 2x Hold Pill
            if (isLongPress2x) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xDD111622),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 64.dp)
                ) {
                    Text(
                        text = "2x ▶▶",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }

            // Half-screen vertical swipe brightness/volume pill
            verticalSwipePill?.let { pillLabel ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xDD111622),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Text(
                        text = pillLabel,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            }

            // Live Horizontal Swipe Seek Indicator Pill
            if (isHorizontalSeeking) {
                val sign = if (seekDeltaMs >= 0L) "+" else "-"
                val absSec = kotlin.math.abs(seekDeltaMs) / 1000L
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xDD111622),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = formatPlayerClock(seekPreviewMs),
                            color = Color.White,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${sign}${absSec}s",
                            color = MaterialTheme.colorScheme.primary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (controlsVisible && locked) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Black.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 24.dp)
                        .clickable { locked = false }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.LockOpen, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("Unlock Screen", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                }
            }

            AnimatedVisibility(
                visible = controlsVisible && !locked,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                        .displayCutoutPadding()
                        .padding(horizontal = 14.dp, vertical = 14.dp)
                ) {
                    // Top Floating Capsule Bar (spaced cleanly below the Time + Battery overlay corner)
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xCC111622),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 34.dp)
                            .fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onDismiss) {
                                Icon(Icons.Default.Close, "Close", tint = Color.White)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = displayTitle,
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (hasPlaylist) {
                                    Text(
                                        text = "${currentIndex + 1} / ${playlist.size}",
                                        color = Color.White.copy(alpha = 0.72f),
                                        fontSize = 11.5.sp
                                    )
                                }
                            }
                            IconButton(onClick = {
                                val nextBg = !backgroundPlayEnabled
                                onToggleBackgroundPlay(nextBg)
                                toast(context, if (nextBg) "Background audio play ON" else "Background audio play OFF")
                            }) {
                                Icon(
                                    Icons.Default.Headphones,
                                    "Background Audio Play",
                                    tint = if (backgroundPlayEnabled) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.7f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(onClick = {
                                renameDraft = displayTitle
                                renameDialogOpen = true
                            }) {
                                Icon(Icons.Default.Edit, "Rename", tint = Color.White, modifier = Modifier.size(19.dp))
                            }
                            Box {
                                IconButton(onClick = { shareMenuOpen = true }) {
                                    Icon(Icons.Default.Share, "Share", tint = Color.White, modifier = Modifier.size(19.dp))
                                }
                                DropdownMenu(
                                    expanded = shareMenuOpen,
                                    onDismissRequest = { shareMenuOpen = false },
                                    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    if (!uriString.startsWith("http", ignoreCase = true)) {
                                        DropdownMenuItem(
                                            leadingIcon = { Icon(Icons.Default.QrCode2, null, modifier = Modifier.size(18.dp)) },
                                            text = { Text("Share to Phone (QR)") },
                                            onClick = {
                                                shareMenuOpen = false
                                                qrShareTarget = QrShareTarget(displayTitle, uriString)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Default.Share, null, modifier = Modifier.size(18.dp)) },
                                        text = { Text("Share Video / Link") },
                                        onClick = {
                                            shareMenuOpen = false
                                            if (uriString.startsWith("http", ignoreCase = true)) {
                                                val send = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, uriString)
                                                }
                                                context.startActivity(Intent.createChooser(send, "Share video"))
                                            } else {
                                                val shareUri = VaultStorageManager.getShareableUri(context, uriString)
                                                val send = Intent(Intent.ACTION_SEND).apply {
                                                    type = "video/*"
                                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(send, "Share video"))
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Left Vertical Brightness Rail
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xBB111622),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(40.dp)
                            .height(176.dp)
                            .pointerInput(Unit) {
                                detectVerticalDragGestures { _, dragAmount ->
                                    applyBrightness(brightness - dragAmount / 240f)
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(Icons.Default.Brightness6, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Box(
                                modifier = Modifier
                                    .width(6.dp)
                                    .weight(1f)
                                    .padding(vertical = 8.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(brightness)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }

                    // Right Vertical Volume Rail
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color(0xBB111622),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .width(40.dp)
                            .height(176.dp)
                            .pointerInput(Unit) {
                                detectVerticalDragGestures { _, dragAmount ->
                                    applyVolume(volumeLevel - dragAmount / 240f)
                                }
                            }
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Icon(
                                if (volumeLevel <= 0.01f) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Box(
                                modifier = Modifier
                                    .width(6.dp)
                                    .weight(1f)
                                    .padding(vertical = 8.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f)),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .fillMaxHeight(volumeLevel.coerceAtLeast(0.02f))
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }

                    // Center Transport Controls (Previous Video, 10s Back, Play/Pause, 10s Forward, Next Video)
                    if (!isHorizontalSeeking) {
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xCC111622),
                                modifier = Modifier
                                    .size(44.dp)
                                    .alpha(if (hasPlaylist) 1f else 0.38f)
                                    .clickable(enabled = hasPlaylist) { playPrevious() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.SkipPrevious, "Previous Video", tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color(0xCC111622),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable {
                                        val mc = controller ?: return@clickable
                                        commitSeek(mc.currentPosition.coerceAtLeast(0L) - 10_000L)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Replay10, "Back 10s", tint = Color.White, modifier = Modifier.size(25.dp))
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clickable {
                                        val mc = controller ?: return@clickable
                                        if (mc.isPlaying) mc.pause() else mc.play()
                                        isPlaying = mc.isPlaying
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        "Play or Pause",
                                        tint = Color.White,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color(0xCC111622),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable {
                                        val mc = controller ?: return@clickable
                                        commitSeek(mc.currentPosition.coerceAtLeast(0L) + 10_000L)
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Forward10, "Forward 10s", tint = Color.White, modifier = Modifier.size(25.dp))
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = Color(0xCC111622),
                                modifier = Modifier
                                    .size(44.dp)
                                    .alpha(if (hasPlaylist) 1f else 0.38f)
                                    .clickable(enabled = hasPlaylist) { playNext() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.SkipNext, "Next Video", tint = Color.White, modifier = Modifier.size(24.dp))
                                }
                            }
                        }
                    }

                    // Bottom Timeline + Floating Action Dock (Rotate, Fit, Subtitles, Loop, Speed, Lock)
                    // FIX: Absorb stray taps on the bottom seekbar dock so touches near the Slider never leak to the background gesture layer.
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .pointerInput(Unit) {
                                detectTapGestures { /* Keep controls open when tapping around seek bar */ }
                            },
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // [FIX-PLAYER-SEEK] Track scrubPositionMs while dragging (isUserScrubbing = true)
                        // and commit a single clamped player.seekTo() on release via onValueChangeFinished.
                        val effectiveDurationMs = resolveDurationMs(controller)
                        val displayedPosMs = when {
                            isUserScrubbing -> scrubPositionMs
                            isHorizontalSeeking -> seekPreviewMs
                            else -> positionMs
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(formatPlayerClock(displayedPosMs), color = Color.White, fontSize = 12.sp)
                            Slider(
                                value = if (effectiveDurationMs > 0L) (displayedPosMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                                onValueChange = { frac ->
                                    val dur = resolveDurationMs(controller)
                                    if (dur > 0L) {
                                        durationMs = dur
                                        isUserScrubbing = true
                                        scrubPositionMs = (frac * dur.toFloat()).toLong().coerceIn(0L, dur)
                                    }
                                },
                                onValueChangeFinished = {
                                    val dur = resolveDurationMs(controller)
                                    if (dur > 0L) {
                                        commitSeek(scrubPositionMs.coerceIn(0L, dur))
                                    }
                                    isUserScrubbing = false
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(formatPlayerClock(effectiveDurationMs), color = Color.White, fontSize = 12.sp)
                        }

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Color(0xCC111622),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                IconButton(onClick = { toggleRotation() }) {
                                    Icon(
                                        Icons.Default.ScreenRotation,
                                        "Rotate",
                                        tint = if (isLandscape) MaterialTheme.colorScheme.primary else Color.White
                                    )
                                }
                                IconButton(onClick = { fitZoom = !fitZoom }) {
                                    Icon(Icons.Default.FitScreen, "Aspect", tint = if (fitZoom) MaterialTheme.colorScheme.primary else Color.White)
                                }
                                IconButton(onClick = { subtitleSheetOpen = true }) {
                                    Icon(
                                        Icons.Default.ClosedCaption,
                                        "Subtitles",
                                        tint = if (activeCues.isNotEmpty() && subtitlesEnabled) MaterialTheme.colorScheme.primary else Color.White
                                    )
                                }
                                IconButton(onClick = {
                                    loopEnabled = !loopEnabled
                                    controller?.repeatMode = if (loopEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                }) {
                                    Icon(Icons.Default.Repeat, "Loop", tint = if (loopEnabled) MaterialTheme.colorScheme.primary else Color.White)
                                }
                                TextButton(onClick = {
                                    val speeds = listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f)
                                    val next = speeds[(speeds.indexOf(playbackSpeed) + 1) % speeds.size]
                                    playbackSpeed = next
                                    controller?.setPlaybackSpeed(next)
                                }) {
                                    Text("${playbackSpeed}x", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                                IconButton(onClick = { locked = true }) {
                                    Icon(Icons.Default.Lock, "Lock", tint = Color.White)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Subtitles, Local .SRT Import, Web Extraction, Translation & Side-by-Side Preview Modal
    if (subtitleSheetOpen) {
        SnaglyAnimatedBottomSheetDialog(
            onDismissRequest = { subtitleSheetOpen = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) { _ ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Subtitles, null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Subtitles (SRT)", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Text(
                                text = subtitleSourceLabel,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    // FIX: Smooth non-bouncy animated toggle respecting system Remove Animations
                    SnaglySwitch(
                        checked = subtitlesEnabled,
                        onCheckedChange = { subtitlesEnabled = it }
                    )
                }

                // Import Local .SRT File
                Button(
                    onClick = {
                        srtFilePicker.launch(arrayOf("application/x-subrip", "text/vtt", "text/plain", "*/*"))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.UploadFile, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Import .srt from Device Storage")
                }

                // Detected Web Subtitles with Resolved Language Names
                if (webSubtitles.isNotEmpty()) {
                    Text("Detected Web Subtitles", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        webSubtitles.take(5).forEach { track ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(track.languageName, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                        Text(track.format, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(
                                            enabled = !isFetchingSubtitle,
                                            onClick = {
                                                scope.launch {
                                                    isFetchingSubtitle = true
                                                    val raw = SubtitleManager.fetchSubtitleText(track.url, referer, userAgent)
                                                    isFetchingSubtitle = false
                                                    if (!raw.isNullOrBlank()) {
                                                        val cues = SubtitleManager.parseSrtCues(raw)
                                                        if (cues.isNotEmpty()) {
                                                            originalCues = cues
                                                            translatedCues = emptyList()
                                                            useTranslatedSubtitles = false
                                                            subtitlesEnabled = true
                                                            previewTab = 0
                                                            subtitleSourceLabel = "${track.languageName} (Web)"
                                                            toast(context, "Loaded ${track.languageName} subtitles")
                                                        }
                                                    } else {
                                                        toast(context, "Unable to fetch subtitle track")
                                                    }
                                                }
                                            }
                                        ) { Text("Load", fontSize = 12.sp) }

                                        OutlinedButton(
                                            enabled = !isFetchingSubtitle,
                                            onClick = {
                                                scope.launch {
                                                    isFetchingSubtitle = true
                                                    val raw = SubtitleManager.fetchSubtitleText(track.url, referer, userAgent)
                                                    isFetchingSubtitle = false
                                                    if (!raw.isNullOrBlank()) {
                                                        val cues = SubtitleManager.parseSrtCues(raw)
                                                        val srtOut = if (cues.isNotEmpty()) SubtitleManager.buildSrt(cues) else raw
                                                        val savedUri = SubtitleManager.saveSrtToDownloads(context, displayTitle, track.languageName, srtOut)
                                                        toast(
                                                            context,
                                                            if (savedUri != null) "Saved ${track.languageName} .srt to Downloads" else "Unable to save subtitle"
                                                        )
                                                    }
                                                }
                                            },
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                        ) { Text("Download .srt", fontSize = 11.sp) }
                                    }
                                }
                            }
                        }
                    }
                }

                // Subtitle Sync Timing Control (-0.5s / +0.5s / Reset)
                if (originalCues.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Timing", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(
                                    onClick = { updateSubOffset(subtitleOffsetMs - 500L) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(32.dp)
                                ) { Text("−0.5s", fontSize = 12.sp) }
                                val sec = subtitleOffsetMs / 1000.0
                                val offsetLabel = if (subtitleOffsetMs == 0L) "0.0s" else String.format(java.util.Locale.US, "%+.1fs", sec)
                                Text(
                                    text = offsetLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp)
                                )
                                OutlinedButton(
                                    onClick = { updateSubOffset(subtitleOffsetMs + 500L) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    modifier = Modifier.height(32.dp)
                                ) { Text("+0.5s", fontSize = 12.sp) }
                                TextButton(
                                    enabled = subtitleOffsetMs != 0L,
                                    onClick = { updateSubOffset(0L) },
                                    contentPadding = PaddingValues(horizontal = 6.dp)
                                ) { Text("Reset", fontSize = 11.sp) }
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    Text("Translate Subtitles", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SubtitleManager.supportedTargetLanguages.forEach { (code, langName) ->
                            val selected = targetLangCode == code
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier.clickable {
                                    targetLangCode = code
                                    targetLangName = langName
                                }
                            ) {
                                Text(
                                    text = langName,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            enabled = !isTranslatingSubtitle,
                            onClick = {
                                scope.launch {
                                    isTranslatingSubtitle = true
                                    val (resultCues, ok) = SubtitleManager.translateCues(originalCues, targetLangCode)
                                    isTranslatingSubtitle = false
                                    if (ok) {
                                        translatedCues = resultCues
                                        useTranslatedSubtitles = true
                                        subtitlesEnabled = true
                                        previewTab = 1
                                        toast(context, "Translated to $targetLangName")
                                    } else {
                                        toast(context, "Translation unavailable offline")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (isTranslatingSubtitle) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                            } else {
                                Icon(Icons.Default.Translate, null, modifier = Modifier.size(16.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (isTranslatingSubtitle) "Translating..." else "Translate to $targetLangName", fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = {
                                val cuesToExport = SubtitleManager.shiftCues(
                                    if (useTranslatedSubtitles && translatedCues.isNotEmpty()) translatedCues else originalCues,
                                    subtitleOffsetMs
                                )
                                val srtOut = SubtitleManager.buildSrt(cuesToExport)
                                val langTag = if (useTranslatedSubtitles && translatedCues.isNotEmpty()) targetLangName else "Synced"
                                val saved = SubtitleManager.saveSrtToDownloads(context, displayTitle, langTag, srtOut)
                                toast(context, if (saved != null) "Saved $langTag .srt" else "Failed to save")
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Save .srt", fontSize = 12.sp)
                        }
                    }

                    // Original Preview & Translated Preview Tabs
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "Original Preview", 1 to "Translated Preview").forEach { (idx, label) ->
                            val selected = previewTab == idx
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        previewTab = idx
                                        if (idx == 0) useTranslatedSubtitles = false
                                        else if (translatedCues.isNotEmpty()) useTranslatedSubtitles = true
                                    }
                            ) {
                                Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                    Text(
                                        text = label,
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    val previewList = if (previewTab == 1) translatedCues else originalCues
                    if (previewList.isEmpty()) {
                        Text(
                            text = if (previewTab == 1) "Tap Translate above to preview translated subtitles." else "No subtitle cues loaded.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(previewList.take(80)) { cue ->
                                Column {
                                    Text(
                                        text = "${formatPlayerClock(cue.startMs)} → ${formatPlayerClock(cue.endMs)}",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = cue.text,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            useTranslatedSubtitles = previewTab == 1 && translatedCues.isNotEmpty()
                            subtitlesEnabled = true
                            subtitleSheetOpen = false
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Apply to Video", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (renameDialogOpen) {
        SnaglyAlertDialog(
            onDismissRequest = { renameDialogOpen = false },
            title = { Text("Rename Video") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (renameDraft.isNotBlank()) displayTitle = renameDraft.trim()
                    renameDialogOpen = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameDialogOpen = false }) { Text("Cancel") }
            }
        )
    }

    qrShareTarget?.let { target ->
        QrShareBottomSheet(
            target = target,
            accentColor = MaterialTheme.colorScheme.primary,
            onDismiss = { qrShareTarget = null }
        )
    }
}
