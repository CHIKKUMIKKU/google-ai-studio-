package com.example.fastdownloader

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.provider.MediaStore
import android.util.Base64
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChromeReaderMode
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.GTranslate
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tab
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Crisp infinite-resolution Canvas Snagly logo mark matching the exact borderless brand silhouette.
 */
@Composable
fun SnaglyLogoMark(
    size: Dp = 64.dp,
    glowAlpha: Float = 0.28f
) {
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            if (glowAlpha > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF3B82F6).copy(alpha = glowAlpha),
                            Color(0xFF7C3AED).copy(alpha = glowAlpha * 0.45f),
                            Color.Transparent
                        ),
                        center = Offset(w * 0.5f, h * 0.52f),
                        radius = w * 0.62f
                    ),
                    center = Offset(w * 0.5f, h * 0.52f),
                    radius = w * 0.62f
                )
            }
            val path = Path().apply {
                // Rounded inverted triangular chevron with subtle concave top dip
                moveTo(w * 0.21f, h * 0.165f)
                lineTo(w * 0.455f, h * 0.248f)
                cubicTo(w * 0.484f, h * 0.258f, w * 0.516f, h * 0.258f, w * 0.545f, h * 0.248f)
                lineTo(w * 0.790f, h * 0.165f)
                cubicTo(w * 0.880f, h * 0.135f, w * 0.955f, h * 0.222f, w * 0.908f, h * 0.306f)
                lineTo(w * 0.578f, h * 0.844f)
                cubicTo(w * 0.542f, h * 0.903f, w * 0.458f, h * 0.903f, w * 0.422f, h * 0.844f)
                lineTo(w * 0.092f, h * 0.306f)
                cubicTo(w * 0.045f, h * 0.222f, w * 0.120f, h * 0.135f, w * 0.210f, h * 0.165f)
                close()
            }
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color(0xFF1D4ED8),
                        Color(0xFF3B43E8),
                        Color(0xFF6D28D9)
                    ),
                    start = Offset(w * 0.32f, h * 0.14f),
                    end = Offset(w * 0.68f, h * 0.90f)
                ),
                style = Fill
            )
        }
    }
}

private fun darkWebPagesJs(enable: Boolean): String = if (enable) {
    """
    (function(){
      var id = '__snagly_dark_style';
      if (!document.getElementById(id)) {
        var s = document.createElement('style');
        s.id = id;
        s.textContent = 'html{filter:invert(0.92) hue-rotate(180deg);background:#111!important;} img,video,picture,canvas,iframe{filter:invert(1) hue-rotate(180deg)!important;}';
        (document.head || document.documentElement).appendChild(s);
      }
    })();
    """.trimIndent()
} else {
    "var el=document.getElementById('__snagly_dark_style'); if(el) el.remove();"
}

data class HistoryVisit(
    val url: String,
    val title: String,
    val blockedCount: Int,
    val timestampMs: Long = System.currentTimeMillis()
)

fun formatRelativeTime(timestampMs: Long): String {
    val diff = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val mins = diff / 60_000L
    val hours = diff / 3_600_000L
    val days = diff / 86_400_000L
    return when {
        mins < 1 -> "Just now"
        mins < 60 -> "${mins}m ago"
        hours < 24 -> if (hours == 1L) "1 hour ago" else "$hours hours ago"
        days == 1L -> "Yesterday"
        else -> "$days days ago"
    }
}

private const val INCOGNITO_PROFILE_NAME = "snagly_incognito"

data class FileChooserRequest(
    val callback: ValueCallback<Array<Uri>>,
    val acceptTypes: Array<String>,
    val allowMultiple: Boolean,
    val captureEnabled: Boolean = false
)

// FIX: Per-site permission persistence store for WebView geolocation, camera, and microphone prompts (with per-site and global reset)
enum class SitePermissionType(val label: String) {
    LOCATION("Location"),
    CAMERA("Camera"),
    MICROPHONE("Microphone")
}

enum class SitePermissionDecision {
    ALLOW,
    BLOCK
}

object SitePermissionStore {
    private const val PREFS_NAME = "snagly_site_permissions_v1"

    fun normalizeOrigin(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return ""
        val parsed = runCatching { Uri.parse(trimmed) }.getOrNull()
        val host = parsed?.host?.lowercase(Locale.ROOT)?.removePrefix("www.")
        return if (!host.isNullOrBlank()) host else trimmed.lowercase(Locale.ROOT).trimEnd('/')
    }

    private fun keyFor(origin: String, type: SitePermissionType): String =
        "${normalizeOrigin(origin)}|${type.name}"

    fun getDecision(context: Context, origin: String, type: SitePermissionType): SitePermissionDecision? {
        val norm = normalizeOrigin(origin)
        if (norm.isBlank()) return null
        val raw = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(keyFor(norm, type), null) ?: return null
        return runCatching { SitePermissionDecision.valueOf(raw) }.getOrNull()
    }

    fun setDecision(
        context: Context,
        origin: String,
        type: SitePermissionType,
        decision: SitePermissionDecision
    ) {
        val norm = normalizeOrigin(origin)
        if (norm.isBlank()) return
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(keyFor(norm, type), decision.name)
            .apply()
    }

    fun hasSavedPermissions(context: Context, origin: String?): Boolean {
        val norm = normalizeOrigin(origin)
        if (norm.isBlank()) return false
        val all = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).all
        val prefix = "$norm|"
        return all.keys.any { it.startsWith(prefix) }
    }

    fun getAllSites(context: Context): Map<String, Map<SitePermissionType, SitePermissionDecision>> {
        val all = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).all
        val grouped = sortedMapOf<String, MutableMap<SitePermissionType, SitePermissionDecision>>()
        all.forEach { (k, v) ->
            val parts = k.split('|')
            if (parts.size == 2) {
                val site = parts[0]
                val type = runCatching { SitePermissionType.valueOf(parts[1]) }.getOrNull()
                val decision = runCatching { SitePermissionDecision.valueOf(v.toString()) }.getOrNull()
                if (site.isNotBlank() && type != null && decision != null) {
                    grouped.getOrPut(site) { linkedMapOf() }[type] = decision
                }
            }
        }
        return grouped
    }

    fun resetSite(context: Context, origin: String) {
        val norm = normalizeOrigin(origin)
        if (norm.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        val prefix = "$norm|"
        prefs.all.keys.filter { it.startsWith(prefix) }.forEach { editor.remove(it) }
        editor.apply()
        runCatching {
            val geo = GeolocationPermissions.getInstance()
            geo.clear(origin)
            geo.clear("https://$norm/")
            geo.clear("http://$norm/")
            geo.clear("https://www.$norm/")
        }
    }

    fun resetAll(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        runCatching { GeolocationPermissions.getInstance().clearAll() }
    }
}

// FIX: Pending WebChromeClient.onPermissionRequest state for per-site camera & microphone Allow/Block dialog
data class WebPermissionPromptState(
    val origin: String,
    val request: PermissionRequest,
    val asksCamera: Boolean,
    val asksMic: Boolean,
    val rawResources: List<String>
)

// FIX: Captures recent POST form submissions (15s TTL) so POST-based website download buttons replay accurately
private data class PendingPostFormSubmission(
    val actionUrl: String,
    val body: String,
    val contentType: String,
    val capturedAtMs: Long
)

// FIX: Staged blob: file stream state written in base64 chunks so large browser-generated downloads never OOM
private class StagedBlobDownload(
    val token: String,
    val file: File,
    val suggestedFilename: String,
    val mimeType: String,
    val contentDisposition: String,
    val referer: String,
    val userAgent: String,
    val isIncognito: Boolean
) {
    @Volatile
    var output: FileOutputStream? = null
    @Volatile
    var detectedMime: String = mimeType
}

// FIX: Chunked JS bridge for blob: file downloads and POST form download capture
private class BlobDownloadBridge(
    private val context: Context,
    private val activeBlobs: ConcurrentHashMap<String, StagedBlobDownload>,
    private val recentPostForms: CopyOnWriteArrayList<PendingPostFormSubmission>,
    private val onBlobReady: (StagedBlobDownload) -> Unit,
    private val onBlobFailed: (String) -> Unit
) {
    @JavascriptInterface
    fun beginBlob(token: String?, mime: String?) {
        val state = token?.let { activeBlobs[it] } ?: return
        if (!mime.isNullOrBlank()) state.detectedMime = mime.trim()
        runCatching {
            state.file.parentFile?.mkdirs()
            state.output = FileOutputStream(state.file, false)
        }.onFailure {
            failBlob(token, it.message ?: "Unable to create temporary file")
        }
    }

    @JavascriptInterface
    fun appendBlobChunk(token: String?, base64Chunk: String?) {
        val state = token?.let { activeBlobs[it] } ?: return
        if (base64Chunk.isNullOrEmpty()) return
        runCatching {
            val bytes = Base64.decode(base64Chunk, Base64.DEFAULT)
            state.output?.write(bytes)
        }.onFailure {
            failBlob(token, it.message ?: "Failed while writing downloaded blob")
        }
    }

    @JavascriptInterface
    fun finishBlob(token: String?) {
        val state = token?.let { activeBlobs.remove(it) } ?: return
        runCatching {
            state.output?.flush()
            state.output?.close()
            state.output = null
        }
        if (state.file.exists() && state.file.length() > 0L) {
            onBlobReady(state)
        } else {
            runCatching { state.file.delete() }
            onBlobFailed("Downloaded blob file was empty")
        }
    }

    @JavascriptInterface
    fun failBlob(token: String?, reason: String?) {
        val state = token?.let { activeBlobs.remove(it) }
        runCatching {
            state?.output?.close()
            state?.output = null
            state?.file?.delete()
        }
        onBlobFailed(reason?.takeIf { it.isNotBlank() } ?: "Unable to read blob download")
    }

    @JavascriptInterface
    fun onPostFormSubmit(actionUrl: String?, body: String?, contentType: String?) {
        val url = actionUrl?.trim().orEmpty()
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return
        val now = System.currentTimeMillis()
        recentPostForms.removeAll { now - it.capturedAtMs > 15_000L }
        if (recentPostForms.size >= 8) {
            runCatching { recentPostForms.removeAt(0) }
        }
        recentPostForms.add(
            PendingPostFormSubmission(
                actionUrl = url,
                body = body.orEmpty(),
                contentType = contentType?.ifBlank { "application/x-www-form-urlencoded" }
                    ?: "application/x-www-form-urlencoded",
                capturedAtMs = now
            )
        )
    }
}

// FIX: Lightweight DOM listener capturing POST form payloads so download buttons backed by <form method="post"> work cleanly
private fun postFormCaptureJs(): String = """
    (function(){
      if (window.__snaglyPostCaptureHooked) return;
      window.__snaglyPostCaptureHooked = true;
      function serializeForm(form){
        try {
          var action = form.getAttribute('action') || location.href;
          var abs = new URL(action, location.href).href;
          var method = (form.getAttribute('method') || 'get').toLowerCase();
          if (method !== 'post') return;
          var params = new URLSearchParams();
          var fd = new FormData(form);
          fd.forEach(function(val, key){
            if (typeof val === 'string') params.append(key, val);
          });
          var enc = (form.getAttribute('enctype') || 'application/x-www-form-urlencoded').toLowerCase();
          if (window.__snaglyDlBridge && window.__snaglyDlBridge.onPostFormSubmit) {
            window.__snaglyDlBridge.onPostFormSubmit(abs, params.toString(), enc.indexOf('multipart') >= 0 ? 'application/x-www-form-urlencoded' : enc);
          }
        } catch(e){}
      }
      document.addEventListener('submit', function(ev){
        if (ev && ev.target && ev.target.tagName === 'FORM') serializeForm(ev.target);
      }, true);
      var origSubmit = HTMLFormElement.prototype.submit;
      HTMLFormElement.prototype.submit = function(){
        serializeForm(this);
        return origSubmit.apply(this, arguments);
      };
    })();
""".trimIndent()

// FIX: Detect direct file download URLs so target="_blank" download links hand off to WebView download handler instead of being swallowed
private fun isLikelyDirectDownloadUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val lower = url.lowercase(Locale.ROOT)
    if (lower.startsWith("blob:") || lower.startsWith("data:")) return true
    val path = runCatching { Uri.parse(url).path?.lowercase(Locale.ROOT).orEmpty() }.getOrDefault("")
    val ext = path.substringAfterLast('.', "")
    if (ext in setOf(
            "pdf", "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "apk", "xapk", "apks",
            "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "csv", "epub", "rtf",
            "mp3", "m4a", "wav", "flac", "ogg", "aac", "opus", "dmg", "exe", "msi", "iso", "bin", "torrent"
        )
    ) {
        return true
    }
    return "download=1" in lower || "download=true" in lower || "response-content-disposition=attachment" in lower
}

data class LongPressLinkState(
    val url: String,
    val title: String? = null
)

// FIX: State for webpage image long-press bottom sheet (supports IMAGE_TYPE, SRC_IMAGE_ANCHOR_TYPE, http/https, data:, and blob: images)
data class LongPressImageState(
    val imageUrl: String,
    val linkUrl: String? = null,
    val title: String? = null,
    val pageReferer: String = "",
    val userAgent: String = UserAgentProfile.MOBILE_CHROME.ua
)

// FIX: Lightweight token-scoped JS bridge used exclusively to convert origin-scoped blob: image URLs into data: URIs inside the originating WebView
private class BlobImageBridge(
    private val pending: ConcurrentHashMap<String, CompletableDeferred<String?>>
) {
    @JavascriptInterface
    fun onBlobResolved(token: String?, dataUrl: String?) {
        if (token.isNullOrBlank()) return
        val deferred = pending.remove(token) ?: return
        deferred.complete(dataUrl?.takeIf { it.startsWith("data:", ignoreCase = true) })
    }
}

private data class ResolvedWebImage(
    val bytes: ByteArray,
    val mimeType: String,
    val extension: String,
    val fileName: String
)

private fun normalizeLongPressImageUrl(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    return if (trimmed.startsWith("//")) "https:$trimmed" else trimmed
}

private fun isSupportedWebImageUrl(url: String): Boolean {
    val lower = url.lowercase(Locale.ROOT)
    return lower.startsWith("http://") ||
        lower.startsWith("https://") ||
        lower.startsWith("data:") ||
        lower.startsWith("blob:")
}

private fun displayImageSubtitle(imageUrl: String): String {
    val lower = imageUrl.lowercase(Locale.ROOT)
    return when {
        lower.startsWith("data:") -> {
            val mime = imageUrl.substringAfter("data:").substringBefore(';').substringBefore(',').ifBlank { "image" }
            "Embedded image ($mime)"
        }
        lower.startsWith("blob:") -> "Blob image (${imageUrl.removePrefix("blob:").take(64)})"
        else -> imageUrl
    }
}

private fun deriveImageDisplayTitle(imageUrl: String, title: String?): String {
    if (!title.isNullOrBlank()) return title.trim()
    val lower = imageUrl.lowercase(Locale.ROOT)
    if (lower.startsWith("data:") || lower.startsWith("blob:")) return "Image"
    val seg = runCatching { URL(imageUrl).path.substringAfterLast('/') }.getOrNull().orEmpty()
    return seg.takeIf { it.isNotBlank() }?.take(48) ?: "Image"
}

// FIX: Resolve http/https, data:, and blob: webpage images (with active browser cookies + Referer), save to Pictures/Snagly, and share actual files via FileProvider
private object WebImageHelper {
    private const val MAX_IMAGE_BYTES = 50L * 1024L * 1024L

    private fun extensionForMime(mime: String?): String = when (mime?.lowercase(Locale.ROOT)?.substringBefore(';')?.trim()) {
        "image/png" -> "png"
        "image/webp" -> "webp"
        "image/gif" -> "gif"
        "image/bmp", "image/x-ms-bmp" -> "bmp"
        "image/svg+xml" -> "svg"
        "image/avif" -> "avif"
        "image/heic", "image/heif" -> "heic"
        "image/x-icon", "image/vnd.microsoft.icon" -> "ico"
        "image/jpeg", "image/jpg" -> "jpg"
        else -> "jpg"
    }

    private fun mimeForExtension(ext: String?): String? = when (ext?.lowercase(Locale.ROOT)) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        "gif" -> "image/gif"
        "bmp" -> "image/bmp"
        "svg" -> "image/svg+xml"
        "avif" -> "image/avif"
        "heic", "heif" -> "image/heic"
        "ico" -> "image/x-icon"
        else -> null
    }

    private fun sniffMimeFromBytes(bytes: ByteArray): String? {
        if (bytes.size >= 3 &&
            (bytes[0].toInt() and 0xFF) == 0xFF &&
            (bytes[1].toInt() and 0xFF) == 0xD8 &&
            (bytes[2].toInt() and 0xFF) == 0xFF
        ) return "image/jpeg"
        if (bytes.size >= 8 &&
            (bytes[0].toInt() and 0xFF) == 0x89 &&
            bytes[1] == 'P'.code.toByte() &&
            bytes[2] == 'N'.code.toByte() &&
            bytes[3] == 'G'.code.toByte()
        ) return "image/png"
        if (bytes.size >= 6 &&
            bytes[0] == 'G'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == '8'.code.toByte()
        ) return "image/gif"
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) return "image/webp"
        if (bytes.size >= 2 && bytes[0] == 'B'.code.toByte() && bytes[1] == 'M'.code.toByte()) {
            return "image/bmp"
        }
        if (bytes.size >= 12 &&
            bytes[4] == 'f'.code.toByte() &&
            bytes[5] == 't'.code.toByte() &&
            bytes[6] == 'y'.code.toByte() &&
            bytes[7] == 'p'.code.toByte()
        ) {
            val brand = String(bytes, 8, 4, Charsets.US_ASCII).lowercase(Locale.ROOT)
            if (brand == "avif" || brand == "avis") return "image/avif"
            if (brand == "heic" || brand == "heix" || brand == "mif1") return "image/heic"
        }
        val headText = runCatching {
            String(bytes, 0, minOf(bytes.size, 256), Charsets.UTF_8).trimStart()
        }.getOrNull().orEmpty()
        if (headText.startsWith("<svg", ignoreCase = true) ||
            (headText.startsWith("<?xml", ignoreCase = true) && headText.contains("<svg", ignoreCase = true))
        ) {
            return "image/svg+xml"
        }
        return null
    }

    private fun buildFileName(imageUrl: String, extension: String): String {
        val rawSeg = if (imageUrl.startsWith("http://", true) || imageUrl.startsWith("https://", true)) {
            runCatching {
                URLDecoder.decode(URL(imageUrl).path.substringAfterLast('/'), "UTF-8")
            }.getOrNull().orEmpty()
        } else {
            ""
        }
        val base = rawSeg
            .substringBeforeLast('.', rawSeg)
            .replace(Regex("[^a-zA-Z0-9._ -]"), "_")
            .trim('_', '.', ' ')
            .take(40)
            .ifBlank { "Snagly_IMG_${System.currentTimeMillis()}" }
        return "$base.$extension"
    }

    fun resolveCombinedCookies(targetUrl: String, referer: String, incognito: Boolean): String? {
        val cm = runCatching {
            if (incognito && WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                ProfileStore.getInstance().getProfile(INCOGNITO_PROFILE_NAME)?.cookieManager
            } else {
                CookieManager.getInstance()
            }
        }.getOrNull() ?: runCatching { CookieManager.getInstance() }.getOrNull() ?: return null

        val cookieMap = linkedMapOf<String, String>()
        listOf(referer, targetUrl)
            .filter { it.startsWith("http://", true) || it.startsWith("https://", true) }
            .forEach { src ->
                val raw = runCatching { cm.getCookie(src) }.getOrNull().orEmpty()
                raw.split(';').forEach { part ->
                    val eq = part.indexOf('=')
                    if (eq > 0) {
                        val k = part.substring(0, eq).trim()
                        val v = part.substring(eq + 1).trim()
                        if (k.isNotEmpty()) cookieMap[k] = v
                    }
                }
            }
        return if (cookieMap.isEmpty()) null else cookieMap.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    fun decodeDataImageUrl(dataUrl: String): ResolvedWebImage? {
        val commaIdx = dataUrl.indexOf(',')
        if (commaIdx <= 0 || !dataUrl.startsWith("data:", ignoreCase = true)) return null
        val header = dataUrl.substring(5, commaIdx)
        val payload = dataUrl.substring(commaIdx + 1)
        val parts = header.split(';').map { it.trim() }.filter { it.isNotEmpty() }
        val declaredMime = parts.firstOrNull { '/' in it }?.lowercase(Locale.ROOT)
        val isBase64 = parts.any { it.equals("base64", ignoreCase = true) }

        val bytes = runCatching {
            if (isBase64) {
                Base64.decode(payload.replace("\\s".toRegex(), ""), Base64.DEFAULT)
            } else {
                URLDecoder.decode(payload, "UTF-8").toByteArray(Charsets.UTF_8)
            }
        }.getOrNull() ?: return null
        if (bytes.isEmpty()) return null

        val finalMime = sniffMimeFromBytes(bytes)
            ?: declaredMime?.takeIf { it.startsWith("image/") }
            ?: "image/png"
        val ext = extensionForMime(finalMime)
        return ResolvedWebImage(
            bytes = bytes,
            mimeType = finalMime,
            extension = ext,
            fileName = "Snagly_IMG_${System.currentTimeMillis()}.$ext"
        )
    }

    private suspend fun downloadHttpImage(
        imageUrl: String,
        referer: String,
        userAgent: String,
        incognito: Boolean
    ): ResolvedWebImage? = withContext(Dispatchers.IO) {
        var currentUrl = imageUrl
        var redirects = 0
        while (redirects < 6) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 15_000
                    readTimeout = 25_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", userAgent)
                    setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8")
                    if (referer.startsWith("http://", true) || referer.startsWith("https://", true)) {
                        setRequestProperty("Referer", referer)
                    }
                    val cookieHeader = resolveCombinedCookies(currentUrl, referer, incognito)
                    if (!cookieHeader.isNullOrBlank()) {
                        setRequestProperty("Cookie", cookieHeader)
                    }
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location")?.trim().orEmpty()
                    conn.disconnect()
                    if (loc.isBlank()) return@withContext null
                    currentUrl = URL(URL(currentUrl), loc).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    return@withContext null
                }
                val headerMime = conn.contentType?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
                val out = ByteArrayOutputStream()
                var total = 0L
                conn.inputStream.use { input ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_IMAGE_BYTES) return@withContext null
                        out.write(buf, 0, read)
                    }
                }
                conn.disconnect()
                val bytes = out.toByteArray()
                if (bytes.isEmpty()) return@withContext null

                val urlExt = runCatching {
                    URL(currentUrl).path.substringAfterLast('/').substringAfterLast('.', "")
                }.getOrNull()
                val finalMime = sniffMimeFromBytes(bytes)
                    ?: headerMime?.takeIf { it.startsWith("image/") }
                    ?: mimeForExtension(urlExt)
                    ?: "image/jpeg"
                val ext = extensionForMime(finalMime)
                return@withContext ResolvedWebImage(
                    bytes = bytes,
                    mimeType = finalMime,
                    extension = ext,
                    fileName = buildFileName(currentUrl, ext)
                )
            } catch (_: Exception) {
                runCatching { conn?.disconnect() }
                return@withContext null
            }
        }
        null
    }

    suspend fun resolvePayload(
        tabState: BrowserTabState,
        image: LongPressImageState
    ): ResolvedWebImage? {
        val url = image.imageUrl
        val lower = url.lowercase(Locale.ROOT)
        return when {
            lower.startsWith("blob:") -> {
                val dataUrl = tabState.resolveBlobToDataUrl(url) ?: return null
                withContext(Dispatchers.Default) { decodeDataImageUrl(dataUrl) }
            }
            lower.startsWith("data:") -> {
                withContext(Dispatchers.Default) { decodeDataImageUrl(url) }
            }
            lower.startsWith("http://") || lower.startsWith("https://") -> {
                downloadHttpImage(
                    imageUrl = url,
                    referer = image.pageReferer,
                    userAgent = image.userAgent,
                    incognito = tabState.incognito
                )
            }
            else -> null
        }
    }

    // FIX: Save downloaded/decoded image to Pictures/Snagly via MediaStore (API 29+) or Pictures/Snagly + MediaScanner (API < 29)
    suspend fun saveImageToPicturesSnagly(
        context: Context,
        payload: ResolvedWebImage
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val uniqueName = payload.fileName.let { raw ->
                val stem = raw.substringBeforeLast('.', raw)
                val ext = raw.substringAfterLast('.', payload.extension)
                val stamp = System.currentTimeMillis() % 100_000L
                if (stem.startsWith("Snagly_IMG_")) "$stem.$ext" else "${stem}_$stamp.$ext"
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, uniqueName)
                    put(MediaStore.Images.Media.MIME_TYPE, payload.mimeType)
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Snagly")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext false
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.bytes)
                        out.flush()
                    } ?: run {
                        resolver.delete(uri, null, null)
                        return@withContext false
                    }
                    val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                    resolver.update(uri, done, null, null)
                    true
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
            } else {
                @Suppress("DEPRECATION")
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "Snagly"
                ).apply { mkdirs() }
                var dest = File(dir, uniqueName)
                var idx = 1
                while (dest.exists()) {
                    val stem = uniqueName.substringBeforeLast('.', uniqueName)
                    val ext = uniqueName.substringAfterLast('.', payload.extension)
                    dest = File(dir, "${stem}_$idx.$ext")
                    idx++
                }
                dest.outputStream().use { out ->
                    out.write(payload.bytes)
                    out.flush()
                }
                MediaScannerConnection.scanFile(
                    context.applicationContext,
                    arrayOf(dest.absolutePath),
                    arrayOf(payload.mimeType),
                    null
                )
                true
            }
        }.getOrDefault(false)
    }

    // FIX: Write actual image file to cacheDir/shared_images (covered by file_paths.xml share_cache) and return FileProvider content URI
    suspend fun prepareShareFileUri(
        context: Context,
        payload: ResolvedWebImage
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val shareDir = File(context.cacheDir, "shared_images").apply { mkdirs() }
            val cutoff = System.currentTimeMillis() - 2L * 3600L * 1000L
            shareDir.listFiles()?.forEach { old ->
                if (old.isFile && old.lastModified() < cutoff) runCatching { old.delete() }
            }
            val safeName = "share_${System.currentTimeMillis()}_${payload.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
            val outFile = File(shareDir, safeName)
            outFile.outputStream().use { out ->
                out.write(payload.bytes)
                out.flush()
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile
            )
        }.getOrNull()
    }
}

// [FIX-GEOLOCATION] Pending WebChromeClient geolocation prompt awaiting runtime GPS permission + user Allow/Block choice
data class GeolocationPromptState(
    val origin: String,
    val callback: GeolocationPermissions.Callback
)

// [FIX-TRANSLATE-PAGE] Built-in webpage translation target languages (first option dynamically respects device locale)
data class TranslateLanguageOption(val code: String, val label: String)

val SUPPORTED_TRANSLATE_LANGUAGES = listOf(
    TranslateLanguageOption("en", "English"),
    TranslateLanguageOption("es", "Español"),
    TranslateLanguageOption("fr", "Français"),
    TranslateLanguageOption("de", "Deutsch"),
    TranslateLanguageOption("hi", "हिन्दी"),
    TranslateLanguageOption("ja", "日本語"),
    TranslateLanguageOption("ar", "العربية"),
    TranslateLanguageOption("pt", "Português"),
    TranslateLanguageOption("zh-CN", "中文"),
    TranslateLanguageOption("ko", "한국어")
)

val SUPPORTED_TEXT_ZOOM_STEPS = listOf(75, 90, 100, 115, 130, 150)

fun normalizeAcceptMimeTypes(rawAccept: Array<String>?): Array<String> {
    if (rawAccept.isNullOrEmpty()) return arrayOf("*/*")
    val mimeMap = MimeTypeMap.getSingleton()
    val resolved = LinkedHashSet<String>()
    rawAccept
        .flatMap { it.split(',') }
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .forEach { token ->
            when {
                token == "*/*" -> return arrayOf("*/*")
                token.contains('/') -> resolved.add(token)
                token.startsWith('.') -> {
                    val ext = token.removePrefix(".").lowercase()
                    val mapped = mimeMap.getMimeTypeFromExtension(ext)
                    if (!mapped.isNullOrBlank()) resolved.add(mapped) else resolved.add("*/*")
                }
                else -> {
                    val mapped = mimeMap.getMimeTypeFromExtension(token.lowercase())
                    if (!mapped.isNullOrBlank()) resolved.add(mapped)
                }
            }
        }
    return if (resolved.isEmpty() || "*/*" in resolved) arrayOf("*/*") else resolved.toTypedArray()
}

private fun configureTabCookieAndSession(webView: WebView, incognito: Boolean) {
    if (incognito) {
        webView.settings.cacheMode = WebSettings.LOAD_NO_CACHE
        @Suppress("DEPRECATION")
        webView.settings.saveFormData = false
        var multiProfileConfigured = false
        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                WebViewCompat.setProfile(webView, INCOGNITO_PROFILE_NAME)
                val incognitoProfile = WebViewCompat.getProfile(webView)
                incognitoProfile.cookieManager.setAcceptCookie(true)
                incognitoProfile.cookieManager.setAcceptThirdPartyCookies(webView, true)
                multiProfileConfigured = true
            }
        }
        if (!multiProfileConfigured) {
            runCatching {
                CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)
            }
        }
    } else {
        webView.settings.cacheMode = WebSettings.LOAD_DEFAULT
        runCatching {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            cm.setAcceptThirdPartyCookies(webView, true)
            cm.flush()
        }
    }
}

sealed interface TabNavEntry {
    data object Home : TabNavEntry
    data class Web(val url: String) : TabNavEntry
}

@SuppressLint("SetJavaScriptEnabled")
class BrowserTabState(
    private val context: Context,
    val id: String,
    val incognito: Boolean = false,
    private val onHistoryVisit: (url: String, title: String, blocked: Int) -> Unit
) {
    var pageUrl by mutableStateOf("")
    var pageTitle by mutableStateOf(if (incognito) "Private Tab" else "New Tab")
    var progress by mutableIntStateOf(100)
    // FIX: Immediate per-tab flag hiding all video detection/download UI on YouTube, paid streaming, Amazon Prime Video, and DRM-only pages
    var isDownloadBlockedOnPage by mutableStateOf(false)
    var hasDrmOnlyOnPage by mutableStateOf(false)

    fun refreshDownloadRestrictionForUrl(url: String?) {
        val blocked = !isStartPage && RestrictedMediaPolicy.isBlockedPageUrl(url)
        isDownloadBlockedOnPage = blocked
        if (blocked) {
            cancelActiveScan()
            streams.clear()
            subtitles.clear()
            synchronized(probedUrls) { probedUrls.clear() }
        }
    }
    val streams = mutableStateListOf<DetectedStream>()
    val subtitles = mutableStateListOf<WebSubtitleTrack>()
    var isRescanning by mutableStateOf(false)
    var blockedOnPage by mutableIntStateOf(0)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var isStartPage by mutableStateOf(true)
    var desktopMode by mutableStateOf(false)
    var readerApplied by mutableStateOf(false)
    var forceDarkPages by mutableStateOf(false)
    var previewSnapshot by mutableStateOf<Bitmap?>(null)
    var loadErrorMessage by mutableStateOf<String?>(null)

    var customView by mutableStateOf<View?>(null)
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    var popupWindowWebView by mutableStateOf<WebView?>(null)
    var blockedRedirectUrl by mutableStateOf<String?>(null)

    // File upload chooser (<input type="file">) state
    var pendingFileChooserRequest by mutableStateOf<FileChooserRequest?>(null)
    private var activeFileChooserCallback: ValueCallback<Array<Uri>>? = null

    // Link & image long-press context menu state
    var longPressedLink by mutableStateOf<LongPressLinkState?>(null)
    // FIX: Track long-pressed webpage image (standalone or linked) for the image context bottom sheet
    var longPressedImage by mutableStateOf<LongPressImageState?>(null)
    private val pendingBlobRequests = ConcurrentHashMap<String, CompletableDeferred<String?>>()

    // [FIX-GEOLOCATION] Active site location permission prompt state
    var pendingGeolocationPrompt by mutableStateOf<GeolocationPromptState?>(null)
    // FIX: Active site camera/microphone permission prompt state (per-site Allow/Block dialog BEFORE Android runtime permission)
    var pendingWebPermissionPrompt by mutableStateOf<WebPermissionPromptState?>(null)

    // [FIX-TRANSLATE-PAGE] Non-destructive in-page translation state + floating translate bar visibility
    var translateBarVisible by mutableStateOf(false)
    var translatedLang by mutableStateOf<String?>(null)
    var isTranslating by mutableStateOf(false)
    private var translateJob: Job? = null

    // [FIX-FONT-SIZE] Current webpage text zoom percentage applied to live and restored WebViews
    var currentTextZoom by mutableIntStateOf(100)

    // [FIX-TAB-HIBERNATION] LRU memory management state so 35+ open tabs never exhaust RAM or cause OOM
    var isHibernated by mutableStateOf(false)
    var lastActiveAt: Long = System.currentTimeMillis()
    private var savedWebState: Bundle? = null
    private var _web: WebView? = null

    private val navStack = mutableStateListOf<TabNavEntry>(TabNavEntry.Home)
    private var navCursor by mutableIntStateOf(0)
    private var navigatingViaStack = false

    // [FIX-HOME-NO-FLASH] Keeps an opaque theme-matched shield over WebView when opening a new URL from Home
    // until the new document commits its first visual frame (onPageCommitVisible), eliminating old-page flashes.
    var awaitingFreshPageLoad by mutableStateOf(false)
    @Volatile
    private var ignoringBlankUrl = false

    val canNavigateBack: Boolean get() = navCursor > 0
    val canNavigateForward: Boolean get() = navCursor < navStack.lastIndex

    @Volatile
    private var allowedOnceUrl: String? = null

    @Volatile
    private var cachedPageUrl: String = ""

    @Volatile
    private var cachedUserAgent: String = UserAgentProfile.MOBILE_CHROME.ua

    private val probedUrls = HashSet<String>()
    private val probeScope = CoroutineScope(Dispatchers.IO)
    private var rescanJob: Job? = null

    @Volatile
    private var activeScanGeneration: Long = 0L

    // FIX: Per-tab page load generation counter prevents async video probes from a previous page leaking into the current page
    @Volatile
    private var pageLoadGeneration: Long = 0L

    // FIX: Active chunked blob: downloads and recent POST form submissions for WebView general file downloads
    private val activeBlobDownloads = ConcurrentHashMap<String, StagedBlobDownload>()
    private val recentPostForms = CopyOnWriteArrayList<PendingPostFormSubmission>()

    private val streamRegex = Regex(
        "(\\.(m3u8|mpd|mp4|webm|m4a|mp3|mkv|mov|ts)(\\?|$)|videoplayback\\?|mime=video|mime=audio)",
        RegexOption.IGNORE_CASE
    )
    private val subtitleRegex = Regex("\\.(srt|vtt)(\\?|$)", RegexOption.IGNORE_CASE)

    fun currentUa(): String = cachedUserAgent

    fun cancelActiveScan() {
        activeScanGeneration++
        rescanJob?.cancel()
        rescanJob = null
        isRescanning = false
    }

    private fun syncNavFlags() {
        canGoBack = navCursor > 0 || (!isStartPage && (_web?.canGoBack() == true))
        canGoForward = navCursor < navStack.lastIndex || (!isStartPage && (_web?.canGoForward() == true))
    }

    // [FIX-IG-META] Build authentic Chrome Mobile headers with device-matched Accept-Language so Meta/Instagram fraud telemetry trusts the session
    private fun buildBrowserHeaders(referer: String? = null): Map<String, String> {
        val localeTag = Locale.getDefault().toLanguageTag().ifBlank { "en-US" }
        val langPrimary = localeTag.substringBefore('-').ifBlank { "en" }
        val acceptLang = "$localeTag,$langPrimary;q=0.9"
        return buildMap {
            put("Accept-Language", acceptLang)
            if (!referer.isNullOrBlank() && (referer.startsWith("http://") || referer.startsWith("https://"))) {
                put("Referer", referer)
            }
        }
    }

    /**
     * [FIX-HOME-NAV] Keep the active WebView tab alive in memory when tapping Home.
     * Pushes TabNavEntry.Home onto navStack instead of destroying/clearing the tab or loading about:blank,
     * so pressing Android Back or toolbar Back restores the exact webpage, scroll position, and history intact.
     */
    fun goHome() {
        if (isStartPage) return
        cancelActiveScan()
        exitFullscreen()
        captureSnapshot()
        // Pause active video/audio tags cleanly without destroying the WebView DOM or scroll position
        runCatching {
            web.evaluateJavascript(
                "document.querySelectorAll('video,audio').forEach(function(m){m.pause();});",
                null
            )
        }
        if (navCursor < navStack.lastIndex) {
            navStack.subList(navCursor + 1, navStack.size).clear()
        }
        if (navStack.getOrNull(navCursor) != TabNavEntry.Home) {
            navStack.add(TabNavEntry.Home)
            navCursor = navStack.lastIndex
        }
        isStartPage = true
        awaitingFreshPageLoad = false
        loadErrorMessage = null
        blockedRedirectUrl = null
        isDownloadBlockedOnPage = false
        hasDrmOnlyOnPage = false
        syncNavFlags()
    }

    fun goBack() {
        cancelActiveScan()
        if (navCursor > 0) {
            navCursor--
            when (val target = navStack[navCursor]) {
                TabNavEntry.Home -> {
                    // [FIX-HOME-NAV] Show Home overlay without wiping the preserved WebView state
                    runCatching {
                        web.evaluateJavascript(
                            "document.querySelectorAll('video,audio').forEach(function(m){m.pause();});",
                            null
                        )
                    }
                    awaitingFreshPageLoad = false
                    isStartPage = true
                    loadErrorMessage = null
                    blockedRedirectUrl = null
                    isDownloadBlockedOnPage = false
                    hasDrmOnlyOnPage = false
                }
                is TabNavEntry.Web -> {
                    // [FIX-HOME-NAV] Restore the live WebView tab directly when returning from Home without reloading if URL matches
                    ignoringBlankUrl = false
                    awaitingFreshPageLoad = false
                    isStartPage = false
                    loadErrorMessage = null
                    pageUrl = target.url
                    cachedPageUrl = target.url
                    refreshDownloadRestrictionForUrl(target.url)
                    val currentWebUrl = web.url?.substringBefore('#')
                    val targetBase = target.url.substringBefore('#')
                    if (currentWebUrl != targetBase) {
                        navigatingViaStack = true
                        val list = web.copyBackForwardList()
                        val prevItem = list.getItemAtIndex(list.currentIndex - 1)?.url?.substringBefore('#')
                        if (web.canGoBack() && prevItem == targetBase) {
                            web.goBack()
                        } else {
                            web.loadUrl(target.url)
                        }
                    } else {
                        pageTitle = sanitizeMediaTitle(web.title?.takeIf { it.isNotBlank() } ?: target.url)
                    }
                }
            }
            syncNavFlags()
            return
        }
        if (!isStartPage && web.canGoBack()) {
            web.goBack()
        } else {
            goHome()
        }
    }

    fun goForward() {
        cancelActiveScan()
        if (navCursor < navStack.lastIndex) {
            navCursor++
            when (val target = navStack[navCursor]) {
                TabNavEntry.Home -> {
                    isStartPage = true
                    loadErrorMessage = null
                    isDownloadBlockedOnPage = false
                    hasDrmOnlyOnPage = false
                }
                is TabNavEntry.Web -> {
                    isStartPage = false
                    loadErrorMessage = null
                    pageUrl = target.url
                    cachedPageUrl = target.url
                    refreshDownloadRestrictionForUrl(target.url)
                    val currentWebUrl = web.url?.substringBefore('#')
                    val targetBase = target.url.substringBefore('#')
                    if (currentWebUrl != targetBase) {
                        navigatingViaStack = true
                        val list = web.copyBackForwardList()
                        val nextItem = list.getItemAtIndex(list.currentIndex + 1)?.url?.substringBefore('#')
                        if (web.canGoForward() && nextItem == targetBase) {
                            web.goForward()
                        } else {
                            web.loadUrl(target.url)
                        }
                    } else {
                        pageTitle = sanitizeMediaTitle(web.title?.takeIf { it.isNotBlank() } ?: target.url)
                    }
                }
            }
            syncNavFlags()
            return
        }
        if (!isStartPage && web.canGoForward()) {
            web.goForward()
        }
    }

    fun captureSnapshot() {
        val w = _web ?: return
        if (isStartPage || w.width <= 0 || w.height <= 0) return
        runCatching {
            val targetW = (w.width * 0.28f).toInt().coerceIn(160, 360)
            val targetH = (w.height * 0.28f).toInt().coerceIn(100, 240)
            val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.RGB_565)
            val canvas = AndroidCanvas(bmp)
            val scaleX = targetW.toFloat() / w.width.toFloat()
            val scaleY = targetH.toFloat() / w.height.toFloat()
            canvas.scale(scaleX, scaleY)
            w.draw(canvas)
            previewSnapshot = bmp
        }
    }

    fun exitFullscreen() {
        runCatching { customViewCallback?.onCustomViewHidden() }
        customView = null
        customViewCallback = null
    }

    fun requestFileChooser(
        filePathCallback: ValueCallback<Array<Uri>>,
        fileChooserParams: WebChromeClient.FileChooserParams?
    ): Boolean {
        runCatching { activeFileChooserCallback?.onReceiveValue(null) }
        activeFileChooserCallback = filePathCallback
        val acceptTypes = normalizeAcceptMimeTypes(fileChooserParams?.acceptTypes)
        val allowMultiple = fileChooserParams?.mode == WebChromeClient.FileChooserParams.MODE_OPEN_MULTIPLE
        val captureEnabled = fileChooserParams?.isCaptureEnabled == true
        pendingFileChooserRequest = FileChooserRequest(
            callback = filePathCallback,
            acceptTypes = acceptTypes,
            allowMultiple = allowMultiple,
            captureEnabled = captureEnabled
        )
        return true
    }

    fun resolveFileChooser(uris: Array<Uri>?) {
        val cb = activeFileChooserCallback
        activeFileChooserCallback = null
        pendingFileChooserRequest = null
        runCatching { cb?.onReceiveValue(uris) }
    }

    fun cancelPendingFileChooser() {
        resolveFileChooser(null)
    }

    // FIX: Check saved per-site location decision first; only auto-grant if both site Allow and Android runtime permission are already granted
    fun handleWebGeolocationPrompt(origin: String, callback: GeolocationPermissions.Callback) {
        val saved = SitePermissionStore.getDecision(context, origin, SitePermissionType.LOCATION)
        when (saved) {
            SitePermissionDecision.BLOCK -> {
                runCatching { callback.invoke(origin, false, false) }
            }
            SitePermissionDecision.ALLOW -> {
                val hasOsLoc =
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                if (hasOsLoc) {
                    runCatching { callback.invoke(origin, true, false) }
                } else {
                    pendingGeolocationPrompt = GeolocationPromptState(origin = origin, callback = callback)
                }
            }
            null -> {
                pendingGeolocationPrompt = GeolocationPromptState(origin = origin, callback = callback)
            }
        }
    }

    // [FIX-GEOLOCATION] Resolve and clear any pending site geolocation permission prompt safely
    fun resolveGeolocationPrompt(allow: Boolean, remember: Boolean) {
        val pending = pendingGeolocationPrompt ?: return
        pendingGeolocationPrompt = null
        if (remember) {
            SitePermissionStore.setDecision(
                context,
                pending.origin,
                SitePermissionType.LOCATION,
                if (allow) SitePermissionDecision.ALLOW else SitePermissionDecision.BLOCK
            )
        }
        // Keep WebView's own retain=false so SitePermissionStore stays the single resettable source of truth
        runCatching { pending.callback.invoke(pending.origin, allow, false) }
    }

    // FIX: Handle WebChromeClient.onPermissionRequest for camera/microphone with per-site Allow/Block prompt FIRST
    fun handleWebPermissionRequest(request: PermissionRequest?) {
        if (request == null) return
        val requested = request.resources?.toList().orEmpty()
        if (requested.isEmpty()) {
            runCatching { request.deny() }
            return
        }
        val asksCamera = PermissionRequest.RESOURCE_VIDEO_CAPTURE in requested
        val asksMic = PermissionRequest.RESOURCE_AUDIO_CAPTURE in requested
        val asksProtected = PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID in requested
        if (!asksCamera && !asksMic) {
            if (asksProtected) {
                runCatching { request.grant(arrayOf(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID)) }
            } else {
                runCatching { request.deny() }
            }
            return
        }

        val originStr = request.origin?.toString()?.takeIf { it.isNotBlank() } ?: cachedPageUrl
        val camDecision = if (asksCamera) SitePermissionStore.getDecision(context, originStr, SitePermissionType.CAMERA) else null
        val micDecision = if (asksMic) SitePermissionStore.getDecision(context, originStr, SitePermissionType.MICROPHONE) else null

        if (camDecision == SitePermissionDecision.BLOCK || micDecision == SitePermissionDecision.BLOCK) {
            runCatching { request.deny() }
            return
        }

        val allAllowedBySite = (!asksCamera || camDecision == SitePermissionDecision.ALLOW) &&
            (!asksMic || micDecision == SitePermissionDecision.ALLOW)
        val hasOsCamera = !asksCamera || ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val hasOsMic = !asksMic || ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

        if (allAllowedBySite && hasOsCamera && hasOsMic) {
            val toGrant = requested.filter {
                it == PermissionRequest.RESOURCE_VIDEO_CAPTURE ||
                    it == PermissionRequest.RESOURCE_AUDIO_CAPTURE ||
                    it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
            }.toTypedArray()
            runCatching { request.grant(toGrant) }
            return
        }

        Handler(Looper.getMainLooper()).post {
            pendingWebPermissionPrompt?.let { old -> runCatching { old.request.deny() } }
            pendingWebPermissionPrompt = WebPermissionPromptState(
                origin = originStr,
                request = request,
                asksCamera = asksCamera,
                asksMic = asksMic,
                rawResources = requested
            )
        }
    }

    // FIX: Resolve pending WebChromeClient camera/microphone prompt and optionally persist per-site decision
    fun resolveWebPermissionPrompt(allow: Boolean, remember: Boolean) {
        val pending = pendingWebPermissionPrompt ?: return
        pendingWebPermissionPrompt = null
        if (remember) {
            val dec = if (allow) SitePermissionDecision.ALLOW else SitePermissionDecision.BLOCK
            if (pending.asksCamera) SitePermissionStore.setDecision(context, pending.origin, SitePermissionType.CAMERA, dec)
            if (pending.asksMic) SitePermissionStore.setDecision(context, pending.origin, SitePermissionType.MICROPHONE, dec)
        }
        if (allow) {
            val toGrant = pending.rawResources.filter {
                it == PermissionRequest.RESOURCE_VIDEO_CAPTURE ||
                    it == PermissionRequest.RESOURCE_AUDIO_CAPTURE ||
                    it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
            }.toTypedArray()
            runCatching { pending.request.grant(toGrant) }
        } else {
            runCatching { pending.request.deny() }
        }
    }

    // FIX: Clear per-tab video detection list and DRM state and advance pageLoadGeneration so stale probes never leak across pages
    private fun resetPageDetectionState() {
        pageLoadGeneration++
        hasDrmOnlyOnPage = false
        streams.clear()
        subtitles.clear()
        synchronized(probedUrls) {
            probedUrls.clear()
        }
    }

    // FIX: Full WebView general file download handler supporting HTTP(S), redirects, POST forms, data: URLs, blob: URLs, cookies, UA, and Referer
    fun handleWebDownloadRequest(
        url: String?,
        userAgent: String?,
        contentDisposition: String?,
        mimeType: String?,
        contentLength: Long,
        sourceWebView: WebView?
    ) {
        val targetUrl = url?.trim().orEmpty()
        if (targetUrl.isBlank()) {
            toast(context, "Download failed: empty download URL")
            return
        }
        val effectiveUa = userAgent?.takeIf { it.isNotBlank() } ?: cachedUserAgent
        val effectiveReferer = cachedPageUrl.ifBlank { sourceWebView?.url.orEmpty() }
        val resolvedName = AutoDownloadWorker.resolveGeneralFileName(
            url = targetUrl,
            contentDisposition = contentDisposition,
            mimeType = mimeType
        )

        // 1) data: URL downloads (inline base64 or URL-encoded files)
        if (targetUrl.startsWith("data:", ignoreCase = true)) {
            probeScope.launch {
                val staged = runCatching {
                    val comma = targetUrl.indexOf(',')
                    if (comma <= 0) error("Malformed data URL")
                    val header = targetUrl.substring(5, comma)
                    val payload = targetUrl.substring(comma + 1)
                    val parts = header.split(';').map { it.trim() }.filter { it.isNotEmpty() }
                    val declaredMime = parts.firstOrNull { '/' in it }?.lowercase(Locale.ROOT)
                        ?: mimeType?.takeIf { it.isNotBlank() }
                        ?: "application/octet-stream"
                    val isBase64 = parts.any { it.equals("base64", ignoreCase = true) }
                    val bytes = if (isBase64) {
                        Base64.decode(payload.replace("\\s".toRegex(), ""), Base64.DEFAULT)
                    } else {
                        URLDecoder.decode(payload, "UTF-8").toByteArray(Charsets.UTF_8)
                    }
                    if (bytes.isEmpty()) error("Data file is empty")
                    val stageDir = File(context.cacheDir, "web_downloads").apply { mkdirs() }
                    val stageFile = File(stageDir, "data_${UUID.randomUUID()}.bin")
                    stageFile.writeBytes(bytes)
                    val finalName = AutoDownloadWorker.resolveGeneralFileName(
                        url = targetUrl,
                        contentDisposition = contentDisposition,
                        mimeType = declaredMime,
                        fallbackBase = "Snagly_file_${System.currentTimeMillis()}"
                    )
                    Triple(stageFile.absolutePath, finalName, declaredMime)
                }
                withContext(Dispatchers.Main) {
                    staged.onSuccess { (path, finalName, finalMime) ->
                        enqueueGeneralFileDownload(
                            context = context,
                            url = targetUrl.take(256),
                            suggestedFilename = finalName,
                            mimeType = finalMime,
                            contentDisposition = contentDisposition.orEmpty(),
                            userAgent = effectiveUa,
                            referer = effectiveReferer,
                            cookieHeader = "",
                            knownSize = File(path).length(),
                            localStagedPath = path,
                            isIncognito = incognito
                        )
                    }.onFailure { err ->
                        toast(context, "Download failed: ${err.message ?: "invalid data URL"}")
                    }
                }
            }
            return
        }

        // 2) blob: URL downloads (fetched inside the originating WebView and streamed in 384KB base64 chunks via BlobDownloadBridge)
        if (targetUrl.startsWith("blob:", ignoreCase = true)) {
            val wv = sourceWebView ?: _web
            if (wv == null) {
                toast(context, "Download failed: page closed before blob could be read")
                return
            }
            val token = UUID.randomUUID().toString()
            val stageDir = File(context.cacheDir, "web_downloads").apply { mkdirs() }
            val stageFile = File(stageDir, "blob_$token.bin")
            val staged = StagedBlobDownload(
                token = token,
                file = stageFile,
                suggestedFilename = resolvedName,
                mimeType = mimeType.orEmpty(),
                contentDisposition = contentDisposition.orEmpty(),
                referer = effectiveReferer,
                userAgent = effectiveUa,
                isIncognito = incognito
            )
            activeBlobDownloads[token] = staged
            val jsUrl = JSONObject.quote(targetUrl)
            val jsTok = JSONObject.quote(token)
            val script = """
                (function(u, tok){
                  var bridge = window.__snaglyDlBridge;
                  if (!bridge) return;
                  fetch(u).then(function(r){
                    if (!r.ok) throw new Error('HTTP ' + r.status);
                    return r.blob();
                  }).then(function(b){
                    bridge.beginBlob(tok, b.type || '');
                    var chunkSize = 384 * 1024;
                    var offset = 0;
                    function nextChunk(){
                      if (offset >= b.size) {
                        bridge.finishBlob(tok);
                        return;
                      }
                      var slice = b.slice(offset, Math.min(offset + chunkSize, b.size));
                      offset += chunkSize;
                      var fr = new FileReader();
                      fr.onloadend = function(){
                        var res = typeof fr.result === 'string' ? fr.result : '';
                        var idx = res.indexOf(',');
                        var b64 = idx >= 0 ? res.substring(idx + 1) : '';
                        bridge.appendBlobChunk(tok, b64);
                        nextChunk();
                      };
                      fr.onerror = function(){ bridge.failBlob(tok, 'Failed reading blob chunk'); };
                      fr.readAsDataURL(slice);
                    }
                    nextChunk();
                  }).catch(function(e){
                    bridge.failBlob(tok, (e && e.message) ? String(e.message) : 'Blob fetch failed');
                  });
                })($jsUrl, $jsTok);
            """.trimIndent()
            wv.post {
                runCatching {
                    wv.evaluateJavascript(script, null)
                }.onFailure { err ->
                    activeBlobDownloads.remove(token)
                    runCatching { stageFile.delete() }
                    toast(context, "Download failed: ${err.message ?: "blob error"}")
                }
            }
            return
        }

        // 3) Standard HTTP(S) downloads (GET or matched recent POST form) with active tab cookies, User-Agent, and Referer
        if (!targetUrl.startsWith("http://", ignoreCase = true) && !targetUrl.startsWith("https://", ignoreCase = true)) {
            toast(context, "Download failed: unsupported link scheme")
            return
        }
        val cookieHeader = WebImageHelper.resolveCombinedCookies(targetUrl, effectiveReferer, incognito).orEmpty()
        val now = System.currentTimeMillis()
        val matchedPost = recentPostForms.lastOrNull { form ->
            now - form.capturedAtMs <= 15_000L &&
                (form.actionUrl.equals(targetUrl, ignoreCase = true) ||
                    form.actionUrl.substringBefore('?').equals(targetUrl.substringBefore('?'), ignoreCase = true))
        }
        if (matchedPost != null) {
            recentPostForms.remove(matchedPost)
        }
        enqueueGeneralFileDownload(
            context = context,
            url = targetUrl,
            suggestedFilename = resolvedName,
            mimeType = mimeType.orEmpty(),
            contentDisposition = contentDisposition.orEmpty(),
            userAgent = effectiveUa,
            referer = effectiveReferer,
            cookieHeader = cookieHeader,
            knownSize = contentLength.coerceAtLeast(0L),
            postMethod = if (matchedPost != null) "POST" else "GET",
            postBody = matchedPost?.body.orEmpty(),
            postContentType = matchedPost?.contentType.orEmpty(),
            isIncognito = incognito
        )
    }

    // FIX: Attach DownloadListener + BlobDownloadBridge to both main WebView and popup/new-window WebViews
    private fun attachDownloadSupport(targetWebView: WebView, isPopupTransport: Boolean = false) {
        val bridge = BlobDownloadBridge(
            context = context,
            activeBlobs = activeBlobDownloads,
            recentPostForms = recentPostForms,
            onBlobReady = { staged ->
                Handler(Looper.getMainLooper()).post {
                    val finalName = AutoDownloadWorker.resolveGeneralFileName(
                        url = staged.suggestedFilename,
                        contentDisposition = staged.contentDisposition,
                        mimeType = staged.detectedMime.ifBlank { staged.mimeType },
                        fallbackBase = staged.suggestedFilename.substringBeforeLast('.', staged.suggestedFilename)
                    )
                    enqueueGeneralFileDownload(
                        context = context,
                        url = "blob://${finalName}",
                        suggestedFilename = finalName,
                        mimeType = staged.detectedMime.ifBlank { staged.mimeType },
                        contentDisposition = staged.contentDisposition,
                        userAgent = staged.userAgent,
                        referer = staged.referer,
                        cookieHeader = "",
                        knownSize = staged.file.length(),
                        localStagedPath = staged.file.absolutePath,
                        isIncognito = staged.isIncognito
                    )
                    if (isPopupTransport) {
                        if (popupWindowWebView === targetWebView) popupWindowWebView = null
                        runCatching { targetWebView.stopLoading(); targetWebView.destroy() }
                    }
                }
            },
            onBlobFailed = { reason ->
                Handler(Looper.getMainLooper()).post {
                    toast(context, "Download failed: $reason")
                    if (isPopupTransport) {
                        if (popupWindowWebView === targetWebView) popupWindowWebView = null
                        runCatching { targetWebView.stopLoading(); targetWebView.destroy() }
                    }
                }
            }
        )
        targetWebView.addJavascriptInterface(bridge, "__snaglyDlBridge")
        targetWebView.setDownloadListener(
            DownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
                handleWebDownloadRequest(
                    url = url,
                    userAgent = userAgent,
                    contentDisposition = contentDisposition,
                    mimeType = mimeType,
                    contentLength = contentLength,
                    sourceWebView = targetWebView
                )
                if (isPopupTransport && !url.orEmpty().startsWith("blob:", ignoreCase = true)) {
                    targetWebView.post {
                        if (popupWindowWebView === targetWebView) popupWindowWebView = null
                        runCatching { targetWebView.stopLoading(); targetWebView.destroy() }
                    }
                }
            }
        )
    }

    // [FIX-COOKIE-FLUSH] Flush persistent cookies asynchronously on Dispatchers.IO so login/OAuth sessions survive restarts without blocking UI
    private fun flushPersistentCookies() {
        if (!incognito) {
            probeScope.launch {
                runCatching { CookieManager.getInstance().flush() }
            }
        }
    }

    // [FIX-TAB-HIBERNATION] Lazy-initialized WebView getter that transparently restores hibernated tabs on demand
    val web: WebView
        get() = ensureWebView()

    val isWebViewAlive: Boolean
        get() = _web != null && !isHibernated

    // [FIX-TAB-HIBERNATION] Re-create WebView and restore Bundle back-forward state (or reload saved URL) when waking a hibernated tab
    fun ensureWebView(): WebView {
        _web?.let {
            if (isHibernated) {
                isHibernated = false
                runCatching { it.onResume() }
            }
            return it
        }
        val created = createWebView()
        _web = created
        isHibernated = false
        val bundle = savedWebState
        val restored = if (bundle != null) runCatching { created.restoreState(bundle) }.getOrNull() else null
        if ((restored == null || restored.size == 0) && !isStartPage && pageUrl.startsWith("http")) {
            created.loadUrl(pageUrl, buildBrowserHeaders())
        } else if ((restored == null || restored.size == 0) && !isStartPage && cachedPageUrl.startsWith("data:", ignoreCase = true)) {
            val safeSrc = cachedPageUrl
                .replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
            val html = """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=5,user-scalable=yes"></head><body style="margin:0;background:#0e0e0e;display:flex;align-items:center;justify-content:center;min-height:100vh;"><img src="$safeSrc" style="max-width:100%;max-height:100vh;object-fit:contain;display:block;"/></body></html>"""
            created.loadDataWithBaseURL("about:blank", html, "text/html", "UTF-8", null)
        }
        syncNavFlags()
        return created
    }

    // [FIX-TAB-HIBERNATION] Freeze older background tabs beyond the 3-tab RAM cap: save state Bundle, snapshot, detach, and destroy WebView.
    // Note: Intentionally avoids process-wide WebView.pauseTimers() while another tab is active so foreground tabs keep running smoothly.
    fun hibernate() {
        val w = _web ?: return
        if (isHibernated) return
        captureSnapshot()
        cancelActiveScan()
        exitFullscreen()
        translateJob?.cancel()
        val bundle = Bundle()
        runCatching { w.saveState(bundle) }
        savedWebState = bundle
        runCatching {
            w.evaluateJavascript("document.querySelectorAll('video,audio').forEach(function(m){m.pause();});", null)
        }
        runCatching { w.onPause() }
        runCatching { w.stopLoading() }
        runCatching { (w.parent as? ViewGroup)?.removeView(w) }
        runCatching { w.loadUrl("about:blank") }
        runCatching { w.destroy() }
        _web = null
        isHibernated = true
    }

    // [FIX-VIDEO-GPU] Pause background WebView rendering & media during full-screen Media3 playback so GPU stays 100% locked on 60fps video
    fun pauseForVideoPlayback() {
        val w = _web ?: return
        runCatching {
            w.evaluateJavascript("document.querySelectorAll('video,audio').forEach(function(m){m.pause();});", null)
            w.onPause()
        }
    }

    fun resumeAfterVideoPlayback() {
        val w = _web ?: return
        runCatching { w.onResume() }
    }

    private fun createWebView(): WebView = WebView(context).apply {
        layoutParams = ViewGroup.LayoutParams(-1, -1)
        // Configure profile & cookie isolation BEFORE any navigation occurs
        configureTabCookieAndSession(this, incognito)

        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.databaseEnabled = true
        // [FIX-GEOLOCATION] Enable HTML5 Geolocation API on every WebView so Google Maps & location-aware websites work accurately
        settings.setGeolocationEnabled(true)
        settings.allowFileAccess = true
        settings.allowContentAccess = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        settings.setSupportMultipleWindows(true)
        settings.javaScriptCanOpenWindowsAutomatically = true
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        // [FIX-FONT-SIZE] Apply persisted user webpage font scaling immediately on WebView creation
        settings.textZoom = currentTextZoom.coerceIn(75, 150)
        val nativeUa = UserAgentProfile.MOBILE_CHROME.resolveUserAgent(context)
        settings.userAgentString = nativeUa
        cachedUserAgent = nativeUa

        // FIX: Bridge origin-scoped blob: image reads safely using per-request random tokens
        addJavascriptInterface(BlobImageBridge(pendingBlobRequests), "__snaglyImageBridge")
        // FIX: Enable full WebView file downloads (HTTP/HTTPS, POST forms, blob:, data:, redirects)
        attachDownloadSupport(this, isPopupTransport = false)

        // Enable long-press detection on hyperlinks (<a> tags), standalone images, and linked images
        isLongClickable = true
        setOnLongClickListener { view ->
            val wv = view as? WebView ?: return@setOnLongClickListener false
            val hit = wv.hitTestResult
            when (hit.type) {
                WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                    val href = hit.extra?.trim().orEmpty()
                    if (href.startsWith("http://") || href.startsWith("https://")) {
                        longPressedLink = LongPressLinkState(url = href)
                        true
                    } else {
                        false
                    }
                }
                // FIX: Standalone webpage image long-press opens the image bottom sheet (supports http/https, data:, and blob:)
                WebView.HitTestResult.IMAGE_TYPE -> {
                    val imgSrc = normalizeLongPressImageUrl(hit.extra)
                    if (isSupportedWebImageUrl(imgSrc)) {
                        longPressedImage = LongPressImageState(
                            imageUrl = imgSrc,
                            linkUrl = null,
                            title = null,
                            pageReferer = cachedPageUrl.ifBlank { wv.url.orEmpty() },
                            userAgent = cachedUserAgent
                        )
                        true
                    } else {
                        false
                    }
                }
                // FIX: Linked image long-press uses requestFocusNodeHref to retrieve both image src and link href for the combined image+link bottom sheet
                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                    val fallbackImgSrc = normalizeLongPressImageUrl(hit.extra)
                    val refererSnapshot = cachedPageUrl.ifBlank { wv.url.orEmpty() }
                    val uaSnapshot = cachedUserAgent
                    val msg = Handler(Looper.getMainLooper()) { m ->
                        val href = m.data?.getString("url")?.trim().orEmpty()
                            .takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }
                        val imgSrc = normalizeLongPressImageUrl(m.data?.getString("src"))
                            .ifBlank { fallbackImgSrc }
                        val title = m.data?.getString("title")?.trim()?.takeIf { it.isNotBlank() }
                        if (isSupportedWebImageUrl(imgSrc)) {
                            longPressedImage = LongPressImageState(
                                imageUrl = imgSrc,
                                linkUrl = href,
                                title = title,
                                pageReferer = refererSnapshot,
                                userAgent = uaSnapshot
                            )
                        } else if (href != null) {
                            longPressedLink = LongPressLinkState(url = href, title = title)
                        }
                        true
                    }.obtainMessage()
                    wv.requestFocusNodeHref(msg)
                    true
                }
                else -> false
            }
        }

        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                WebViewCompat.addDocumentStartJavaScript(this, AdBlock.chromeStealthJs(), setOf("*"))
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                this@BrowserTabState.progress = newProgress
                // [FIX-HOME-NO-FLASH] Fallback release of the Home->Web loading shield once enough content has loaded
                if (awaitingFreshPageLoad && newProgress >= 35 && !isStartPage && view.url != "about:blank") {
                    awaitingFreshPageLoad = false
                }
            }

            override fun onReceivedTitle(view: WebView, title: String?) {
                if (!title.isNullOrBlank()) {
                    pageTitle = sanitizeMediaTitle(title)
                }
            }

            // [FIX-GEOLOCATION] Check saved per-site decision first, then show per-site Allow/Block dialog BEFORE Android runtime GPS permission
            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                if (origin.isNullOrBlank() || callback == null) return
                handleWebGeolocationPrompt(origin, callback)
            }

            override fun onGeolocationPermissionsHidePrompt() {
                pendingGeolocationPrompt = null
            }

            // FIX: Handle website camera & microphone requests with per-site Allow/Block popup BEFORE Android runtime permission
            override fun onPermissionRequest(request: PermissionRequest?) {
                handleWebPermissionRequest(request)
            }

            override fun onPermissionRequestCanceled(request: PermissionRequest?) {
                if (pendingWebPermissionPrompt?.request === request) {
                    pendingWebPermissionPrompt = null
                }
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback == null) return false
                return requestFileChooser(filePathCallback, fileChooserParams)
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view == null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customViewCallback?.onCustomViewHidden()
                customView = view
                customViewCallback = callback
            }

            override fun onHideCustomView() {
                customView = null
                customViewCallback = null
            }

            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val pageHost = runCatching { Uri.parse(cachedPageUrl).host }.getOrNull()
                val currentReferer = cachedPageUrl
                val isAuthSourcePage = AdBlock.isAuthOrCaptchaDomain(pageHost, cachedPageUrl)

                fun routeToCurrentTab(rawTargetUrl: String) {
                    val cleanTarget = AdBlock.cleanUrl(rawTargetUrl.trim())
                    if (cleanTarget.isBlank()) return
                    val headers = if (currentReferer.startsWith("http://") || currentReferer.startsWith("https://")) {
                        mapOf("Referer" to currentReferer)
                    } else {
                        emptyMap()
                    }
                    view.post {
                        isStartPage = false
                        loadErrorMessage = null
                        blockedRedirectUrl = null
                        pageUrl = cleanTarget
                        cachedPageUrl = cleanTarget
                        refreshDownloadRestrictionForUrl(cleanTarget)
                        if (navCursor < navStack.lastIndex) {
                            navStack.subList(navCursor + 1, navStack.size).clear()
                        }
                        val curEntry = navStack.getOrNull(navCursor) as? TabNavEntry.Web
                        if (curEntry?.url != cleanTarget) {
                            navStack.add(TabNavEntry.Web(cleanTarget))
                            navCursor = navStack.lastIndex
                        }
                        navigatingViaStack = true
                        syncNavFlags()
                        flushPersistentCookies()
                        if (headers.isNotEmpty()) {
                            web.loadUrl(cleanTarget, headers)
                        } else {
                            web.loadUrl(cleanTarget)
                        }
                    }
                }

                // Route standard thumbnail/link window.open(..., '_blank') & target="_blank" directly into the
                // current active tab (preserving Referer & session state) instead of spawning an unwanted popup.
                if (resultMsg != null) {
                    val transport = resultMsg.obj as? WebView.WebViewTransport
                    if (transport != null) {
                        val hitHref = runCatching {
                            val hit = view.hitTestResult
                            if (hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE) hit.extra?.trim() else null
                        }.getOrNull()

                        // [FIX-OAUTH-POPUP] User-gesture modal dialogs (e.g., Sign in with Google, Apple, Facebook, X, Instagram)
                        // must stay in a bridged WebViewTransport overlay so window.opener receives the OAuth token cleanly.
                        val isLikelyOAuthDialog = isDialog && isUserGesture

                        if (
                            !isLikelyOAuthDialog &&
                            !isDialog &&
                            !isAuthSourcePage &&
                            !hitHref.isNullOrBlank() &&
                            (hitHref.startsWith("http://") || hitHref.startsWith("https://"))
                        ) {
                            val hitUri = runCatching { Uri.parse(hitHref) }.getOrNull()
                            val hitAuth = AdBlock.isAuthOrCaptchaDomain(hitUri?.host, hitHref)
                            if (!hitAuth) {
                                // FIX: Direct download links opened with target="_blank" hand off straight to general file downloader
                                if (isLikelyDirectDownloadUrl(hitHref)) {
                                    handleWebDownloadRequest(
                                        url = hitHref,
                                        userAgent = cachedUserAgent,
                                        contentDisposition = "",
                                        mimeType = "",
                                        contentLength = -1L,
                                        sourceWebView = view
                                    )
                                    return false
                                }
                                val blocked = AdBlock.evaluateRequest(pageHost, hitUri?.host, hitHref)
                                if (blocked != null || AdBlock.shouldBlockPopup(pageHost, hitHref) || AdBlock.isSuspiciousRedirectDomain(hitUri?.host)) {
                                    view.post {
                                        blockedOnPage++
                                        AdBlock.recordBlocked(
                                            context,
                                            blocked ?: BlockedEvent(hitUri?.host ?: "popup", "Popup", "Blocked popup", 32_000L)
                                        )
                                    }
                                } else {
                                    // [FIX-THUMBNAIL-NAV] Regular webpage / video thumbnail _blank links load in current active tab
                                    routeToCurrentTab(hitHref)
                                }
                                return false
                            }
                        }

                        var promotedToAuthModal = false
                        val transportWeb = WebView(context).apply {
                            // [FIX-OAUTH-POPUP] Enable first-party + third-party cookies and clean Chrome Mobile UA on child OAuth WebView
                            configureTabCookieAndSession(this, incognito)
                            if (!incognito) {
                                runCatching {
                                    val cm = CookieManager.getInstance()
                                    cm.setAcceptCookie(true)
                                    cm.setAcceptThirdPartyCookies(this, true)
                                }
                            }
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            settings.setGeolocationEnabled(true)
                            settings.allowFileAccess = true
                            settings.allowContentAccess = true
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            settings.setSupportMultipleWindows(true)
                            settings.javaScriptCanOpenWindowsAutomatically = true
                            settings.userAgentString = cachedUserAgent
                            // FIX: Attach DownloadListener & BlobDownloadBridge to new-window WebViews so target="_blank" / JS-triggered downloads work
                            attachDownloadSupport(this, isPopupTransport = true)
                            runCatching {
                                if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                                    WebViewCompat.addDocumentStartJavaScript(this, AdBlock.chromeStealthJs(), setOf("*"))
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onGeolocationPermissionsShowPrompt(
                                    origin: String?,
                                    callback: GeolocationPermissions.Callback?
                                ) {
                                    if (origin.isNullOrBlank() || callback == null) return
                                    handleWebGeolocationPrompt(origin, callback)
                                }

                                override fun onPermissionRequest(request: PermissionRequest?) {
                                    handleWebPermissionRequest(request)
                                }

                                override fun onShowFileChooser(
                                    webView: WebView?,
                                    filePathCallback: ValueCallback<Array<Uri>>?,
                                    fileChooserParams: FileChooserParams?
                                ): Boolean {
                                    if (filePathCallback == null) return false
                                    return requestFileChooser(filePathCallback, fileChooserParams)
                                }

                                override fun onCloseWindow(window: WebView?) {
                                    // [FIX-OAUTH-POPUP] Flush cookies and auto-dismiss OAuth dialog so parent tab receives the auth token
                                    flushPersistentCookies()
                                    if (popupWindowWebView === window) popupWindowWebView = null
                                    runCatching { window?.destroy() }
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    v: WebView,
                                    req: WebResourceRequest
                                ): Boolean {
                                    val target = req.url
                                    val targetStr = target.toString()
                                    if (target.scheme in listOf("about", "data", "blob")) return false
                                    // FIX: Let direct file downloads opened in a new window proceed straight to DownloadListener
                                    if (isLikelyDirectDownloadUrl(targetStr)) {
                                        return false
                                    }
                                    val isAuthTarget = AdBlock.isAuthOrCaptchaDomain(target.host, targetStr) ||
                                        isLikelyOAuthDialog ||
                                        (isDialog && AdBlock.isTrustedPopupSite(target.host))
                                    val blocked = AdBlock.evaluateRequest(pageHost, target.host, targetStr)
                                    if (blocked != null || (!isAuthTarget && (AdBlock.shouldBlockPopup(pageHost, targetStr) || AdBlock.isSuspiciousRedirectDomain(target.host)))) {
                                        view.post {
                                            blockedOnPage++
                                            AdBlock.recordBlocked(
                                                context,
                                                blocked ?: BlockedEvent(target.host ?: "popup", "Popup", "Blocked popup", 32_000L)
                                            )
                                            if (popupWindowWebView === v) popupWindowWebView = null
                                            runCatching { v.destroy() }
                                        }
                                        return true
                                    }

                                    // [FIX-OAUTH-POPUP] Genuine OAuth/SSO/social login modal dialog -> keep in bridged overlay WebView
                                    if (isAuthTarget) {
                                        if (!promotedToAuthModal) {
                                            promotedToAuthModal = true
                                            view.post { popupWindowWebView = v }
                                        }
                                        flushPersistentCookies()
                                        return false
                                    }

                                    // [FIX-THUMBNAIL-NAV] Regular thumbnail/link new-window navigation -> load directly in current active tab
                                    if (!promotedToAuthModal) {
                                        routeToCurrentTab(targetStr)
                                        view.post {
                                            if (popupWindowWebView === v) popupWindowWebView = null
                                            runCatching { v.stopLoading(); v.destroy() }
                                        }
                                        return true
                                    }
                                    flushPersistentCookies()
                                    return false
                                }

                                override fun onPageStarted(v: WebView, u: String, f: Bitmap?) {
                                    if (isLikelyDirectDownloadUrl(u)) return
                                    val targetUri = runCatching { Uri.parse(u) }.getOrNull()
                                    val isAuthTarget = AdBlock.isAuthOrCaptchaDomain(targetUri?.host, u) ||
                                        isLikelyOAuthDialog ||
                                        (isDialog && AdBlock.isTrustedPopupSite(targetUri?.host))
                                    if (!promotedToAuthModal && u.startsWith("http") && !isAuthTarget) {
                                        routeToCurrentTab(u)
                                        view.post {
                                            if (popupWindowWebView === v) popupWindowWebView = null
                                            runCatching { v.stopLoading(); v.destroy() }
                                        }
                                        return
                                    }
                                    if (isAuthTarget && !promotedToAuthModal) {
                                        promotedToAuthModal = true
                                        view.post { popupWindowWebView = v }
                                    }
                                    v.evaluateJavascript(AdBlock.chromeStealthJs(), null)
                                    flushPersistentCookies()
                                }

                                override fun onPageFinished(v: WebView, u: String) {
                                    v.evaluateJavascript(AdBlock.chromeStealthJs(), null)
                                    flushPersistentCookies()
                                }

                                override fun shouldInterceptRequest(v: WebView, req: WebResourceRequest): WebResourceResponse? {
                                    val blocked = AdBlock.evaluateRequest(
                                        pageHost = pageHost,
                                        requestHost = req.url.host,
                                        fullUrl = req.url.toString(),
                                        acceptHeader = req.requestHeaders["Accept"].orEmpty()
                                    )
                                    if (blocked != null) {
                                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                    }
                                    return null
                                }
                            }
                        }
                        if (isLikelyOAuthDialog || (isDialog && isAuthSourcePage)) {
                            promotedToAuthModal = true
                            popupWindowWebView = transportWeb
                        }
                        transport.webView = transportWeb
                        resultMsg.sendToTarget()
                        return true
                    }
                }

                if (AdBlock.masterEnabled && AdBlock.popupsEnabled && !isAuthSourcePage) {
                    view.post {
                        blockedOnPage++
                        AdBlock.recordBlocked(
                            context,
                            BlockedEvent("popup-window", "Popup", "Blocked popup", 32_000L)
                        )
                    }
                }
                return false
            }
        }

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val targetUri = request.url
                val targetUrlStr = targetUri.toString()

                if (allowedOnceUrl == targetUrlStr) {
                    allowedOnceUrl = null
                    return false
                }

                val scheme = targetUri.scheme?.lowercase().orEmpty()
                if (scheme in listOf("about", "data", "blob")) {
                    return false
                }

                if (scheme == "intent") {
                    val fallbackUrl = runCatching {
                        Intent.parseUri(targetUrlStr, Intent.URI_INTENT_SCHEME)
                            .getStringExtra("browser_fallback_url")
                    }.getOrNull()
                    if (!fallbackUrl.isNullOrBlank() && (fallbackUrl.startsWith("http://") || fallbackUrl.startsWith("https://"))) {
                        view.post { view.loadUrl(fallbackUrl) }
                    }
                    return true
                }

                if (scheme !in listOf("http", "https")) {
                    return true
                }

                val pageHost = runCatching { Uri.parse(cachedPageUrl).host }.getOrNull()
                val blocked = AdBlock.evaluateRequest(pageHost, targetUri.host, targetUrlStr)
                if (blocked != null) {
                    view.post {
                        blockedOnPage++
                        AdBlock.recordBlocked(context, blocked)
                    }
                    return true
                }

                // Never block auth/OAuth/captcha flows or whitelisted/search pages in redirect lock
                val isAuthOrChallengeFlow = AdBlock.isAuthOrCaptchaDomain(targetUri.host, targetUrlStr) ||
                    AdBlock.isAuthOrCaptchaDomain(pageHost, cachedPageUrl) ||
                    AdBlock.isTrustedPopupSite(targetUri.host)
                if (
                    AdBlock.masterEnabled &&
                    AdBlock.strictRedirectLock &&
                    request.isForMainFrame &&
                    !isAuthOrChallengeFlow &&
                    !AdBlock.isWhitelisted(pageHost) &&
                    pageHost != null &&
                    !AdBlock.isSearchEngine(pageHost)
                ) {
                    val currentRoot = AdBlock.rootDomain(pageHost)
                    val targetRoot = AdBlock.rootDomain(targetUri.host)
                    if (currentRoot.isNotEmpty() && targetRoot.isNotEmpty() && currentRoot != targetRoot) {
                        val isUnsolicitedOrSuspicious =
                            !request.hasGesture() ||
                            AdBlock.shouldBlockPopup(pageHost, targetUrlStr) ||
                            AdBlock.isSuspiciousRedirectDomain(targetUri.host)
                        if (isUnsolicitedOrSuspicious) {
                            view.post {
                                blockedOnPage++
                                blockedRedirectUrl = targetUrlStr
                                AdBlock.recordBlocked(
                                    context,
                                    BlockedEvent(targetUri.host ?: targetRoot, "Redirect", "Prevented off-site redirect", 42_000L)
                                )
                            }
                            return true
                        }
                    }
                }
                flushPersistentCookies()
                return false
            }

            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                // Ignore the internal about:blank reset used to wipe old WebView frames on Home
                if (url == "about:blank" || isStartPage || (ignoringBlankUrl && !url.startsWith("http"))) {
                    return
                }
                // [FIX-HOME-NO-FLASH] Keep awaitingFreshPageLoad true until onPageCommitVisible fires so old webpage never flashes
                cancelActiveScan()
                pageUrl = url
                cachedPageUrl = url
                loadErrorMessage = null
                blockedRedirectUrl = null
                translatedLang = null
                translateBarVisible = false
                resetPageDetectionState()
                refreshDownloadRestrictionForUrl(url)
                blockedOnPage = 0
                readerApplied = false
                syncNavFlags()
                flushPersistentCookies()
                val pageHost = runCatching { Uri.parse(url).host }.getOrNull()
                // [FIX-IG-META] Zero script injection or request tampering on Meta/Instagram domains so anti-scam checks pass natively
                if (!AdBlock.isMetaIntegrityDomain(pageHost)) {
                    view.evaluateJavascript(AdBlock.chromeStealthJs(), null)
                    view.evaluateJavascript(postFormCaptureJs(), null)
                    if (!isDownloadBlockedOnPage) {
                        view.evaluateJavascript(AdBlock.drmMonitorJs(), null)
                    }
                    if (AdBlock.masterEnabled && !AdBlock.isWhitelisted(pageHost)) {
                        view.evaluateJavascript(
                            AdBlock.earlyHardcoreShieldJs(
                                cosmetic = AdBlock.cosmeticEnabled,
                                blockPopups = AdBlock.popupsEnabled,
                                isSearchEnginePage = AdBlock.isSearchEngine(pageHost),
                                isTrustedPopupSite = AdBlock.isTrustedPopupSite(pageHost),
                                pageHost = pageHost
                            ),
                            null
                        )
                    }
                    if (forceDarkPages) {
                        view.evaluateJavascript(darkWebPagesJs(true), null)
                    }
                }
            }

            // [FIX-HOME-NO-FLASH] Clear the Home->Web transition shield only once the new document actually paints its first visual frame
            override fun onPageCommitVisible(view: WebView, url: String) {
                if (url != "about:blank" && !isStartPage) {
                    awaitingFreshPageLoad = false
                }
            }

            override fun onPageFinished(view: WebView, url: String) {
                if (url == "about:blank" || isStartPage) {
                    return
                }
                awaitingFreshPageLoad = false
                pageTitle = sanitizeMediaTitle(view.title?.takeIf { it.isNotBlank() } ?: url)
                cachedPageUrl = url
                refreshDownloadRestrictionForUrl(url)
                syncNavFlags()
                flushPersistentCookies()
                val pageHost = runCatching { Uri.parse(url).host }.getOrNull()
                val genSnap = pageLoadGeneration
                // [FIX-IG-META] Skip all JS injections (stealth, ad-shield, fetch/XHR hooks) on Meta/Instagram domains to avoid "Weird Traffic" blocks
                if (!AdBlock.isMetaIntegrityDomain(pageHost)) {
                    view.evaluateJavascript(AdBlock.chromeStealthJs(), null)
                    view.evaluateJavascript(postFormCaptureJs(), null)
                    if (AdBlock.masterEnabled && !AdBlock.isWhitelisted(pageHost)) {
                        view.evaluateJavascript(
                            AdBlock.earlyHardcoreShieldJs(
                                cosmetic = AdBlock.cosmeticEnabled,
                                blockPopups = AdBlock.popupsEnabled,
                                isSearchEnginePage = AdBlock.isSearchEngine(pageHost),
                                isTrustedPopupSite = AdBlock.isTrustedPopupSite(pageHost),
                                pageHost = pageHost
                            ),
                            null
                        )
                    }
                    if (forceDarkPages) {
                        view.evaluateJavascript(darkWebPagesJs(true), null)
                    }
                    // FIX: Skip video & subtitle detection completely on YouTube, paid streaming, and Amazon Prime Video pages while leaving normal playback untouched
                    if (!isDownloadBlockedOnPage) {
                        view.evaluateJavascript(AdBlock.drmMonitorJs(), null)
                        val ua = cachedUserAgent
                        view.evaluateJavascript(AdBlock.streamSnifferJs()) { raw ->
                            parseAndDiscoverSnifferOutput(raw, url, ua, genSnap)
                        }
                        view.evaluateJavascript(AdBlock.subtitleSnifferJs()) { raw ->
                            val cleaned = raw?.trim('"')?.replace("\\n", "\n").orEmpty()
                            cleaned.lines().forEach { entry ->
                                val parts = entry.split('|')
                                val subUrl = parts.getOrNull(0)?.trim().orEmpty()
                                if (subUrl.startsWith("http")) {
                                    val rawLang = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: parts.getOrNull(2)
                                    registerWebSubtitle(subUrl, rawLang)
                                }
                            }
                        }
                    }
                }
                if (!incognito && !isStartPage) {
                    onHistoryVisit(url, pageTitle, blockedOnPage)
                }
                view.postDelayed({ captureSnapshot() }, 450L)
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (!request.isForMainFrame || isStartPage || request.url?.toString() == "about:blank") return
                awaitingFreshPageLoad = false
                val desc = error.description?.toString().orEmpty()
                if (error.errorCode == ERROR_UNSAFE_RESOURCE || desc.contains("ERR_ABORTED", ignoreCase = true)) {
                    return
                }
                loadErrorMessage = desc.ifBlank { "Unable to load this page" }
            }

            override fun doUpdateVisitedHistory(view: WebView, url: String, isReload: Boolean) {
                // Ignore blank surface clears so about:blank never enters navigation history
                if (url == "about:blank" || isStartPage) {
                    return
                }
                if (url.substringBefore('#') != pageUrl.substringBefore('#')) {
                    resetPageDetectionState()
                }
                if (!isReload && !isStartPage && url.startsWith("http")) {
                    if (navigatingViaStack) {
                        navigatingViaStack = false
                        if (navCursor in navStack.indices && navStack[navCursor] is TabNavEntry.Web) {
                            navStack[navCursor] = TabNavEntry.Web(url)
                        }
                    } else {
                        val cur = navStack.getOrNull(navCursor) as? TabNavEntry.Web
                        if (cur?.url?.substringBefore('#') != url.substringBefore('#')) {
                            if (navCursor < navStack.lastIndex) {
                                navStack.subList(navCursor + 1, navStack.size).clear()
                            }
                            navStack.add(TabNavEntry.Web(url))
                            navCursor = navStack.lastIndex
                        }
                    }
                }
                pageUrl = url
                cachedPageUrl = url
                refreshDownloadRestrictionForUrl(url)
                syncNavFlags()
                flushPersistentCookies()
            }

            @android.annotation.TargetApi(Build.VERSION_CODES.O)
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                view.stopLoading()
                return true
            }

            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? {
                val snapPageUrl = cachedPageUrl
                val snapUa = cachedUserAgent
                val snapGen = pageLoadGeneration
                val pageHost = runCatching { Uri.parse(snapPageUrl).host }.getOrNull()
                val reqUrl = request.url.toString()
                val rawAccept = request.requestHeaders["Accept"].orEmpty()
                val reqOriginOrReferer = request.requestHeaders["Origin"]
                    ?: request.requestHeaders["Referer"]

                if (!request.isForMainFrame) {
                    val blocked = AdBlock.evaluateRequest(
                        pageHost = pageHost,
                        requestHost = request.url.host,
                        fullUrl = reqUrl,
                        acceptHeader = rawAccept
                    )
                    if (blocked != null) {
                        view.post {
                            blockedOnPage++
                            AdBlock.recordBlocked(context, blocked)
                        }
                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                    }
                }
                // FIX: Skip all video detection on YouTube, paid streaming, Amazon Prime Video, embedded streaming frames/CDNs, and DRM license requests while allowing normal playback
                if (isDownloadBlockedOnPage || RestrictedMediaPolicy.isBlockedPageUrl(snapPageUrl)) {
                    return null
                }
                if (RestrictedMediaPolicy.isDrmUrl(reqUrl)) {
                    view.post {
                        if (pageLoadGeneration == snapGen) {
                            hasDrmOnlyOnPage = true
                        }
                    }
                    return null
                }
                if (RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(reqUrl, snapPageUrl, reqOriginOrReferer)) {
                    return null
                }
                if (subtitleRegex.containsMatchIn(reqUrl)) {
                    view.post { registerWebSubtitle(reqUrl, null) }
                } else {
                    // [FIX-FAST-DETECT] Prioritize main video/playlist detection immediately on Dispatchers.IO without waiting for page scripts
                    val acceptHeader = rawAccept.lowercase()
                    val isVideoHeaderHint = "video/" in acceptHeader && !reqUrl.endsWith(".jpg", true) && !reqUrl.endsWith(".png", true) && !reqUrl.endsWith(".webp", true)
                    if (streamRegex.containsMatchIn(reqUrl) || isVideoHeaderHint) {
                        discoverStream(
                            streamUrl = reqUrl,
                            referer = snapPageUrl,
                            userAgent = snapUa,
                            expectedGen = snapGen,
                            frameUrl = reqOriginOrReferer
                        )
                    }
                }
                return null
            }
        }
    }

    private fun registerWebSubtitle(subUrl: String, rawLangOrLabel: String?) {
        if (subtitles.any { it.url == subUrl }) return
        val (code, niceName) = SubtitleManager.resolveLanguageName(rawLangOrLabel, subUrl)
        val fmt = if (".vtt" in subUrl.lowercase()) "VTT" else "SRT"
        subtitles.add(WebSubtitleTrack(url = subUrl, languageCode = code, languageName = niceName, format = fmt))
    }

    private fun reRankStreams() {
        val sorted = StreamDetector.pairSplitStreams(streams.toList())
        streams.clear()
        streams.addAll(sorted)
    }

    // FIX: Parse player-aware JSON returned by AdBlock.streamSnifferJs() so main player videos are prioritized, embedded streaming/DRM videos are excluded, and ad clips are filtered cleanly
    private fun parseAndDiscoverSnifferOutput(
        raw: String?,
        referer: String,
        userAgent: String,
        expectedGen: Long
    ) {
        if (raw.isNullOrBlank() || raw == "null" || pageLoadGeneration != expectedGen) return
        if (isDownloadBlockedOnPage || RestrictedMediaPolicy.isBlockedPageUrl(referer)) return
        val decoded = runCatching { JSONObject("{\"v\":$raw}").getString("v") }
            .getOrElse { raw.trim('"').replace("\\\"", "\"").replace("\\n", "\n") }
            .trim()
        if (decoded.isBlank()) return

        if (decoded.startsWith("{")) {
            val parsed = runCatching { JSONObject(decoded) }.getOrNull()
            if (parsed != null) {
                val pageDrmDetected = parsed.optBoolean("drmDetected", false)
                if (pageDrmDetected) {
                    hasDrmOnlyOnPage = true
                }
                val iframeUrls = mutableListOf<String>()
                parsed.optJSONArray("iframeUrls")?.let { arr ->
                    for (i in 0 until arr.length()) {
                        val fu = arr.optString(i).trim()
                        if (fu.startsWith("http", ignoreCase = true)) iframeUrls.add(fu)
                    }
                }
                val hasBlockedEmbedIframe = iframeUrls.any { RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(it, referer, it) }

                val players = parsed.optJSONArray("players")
                if (players != null) {
                    for (i in 0 until players.length()) {
                        val obj = players.optJSONObject(i) ?: continue
                        if (obj.optBoolean("isAd", false)) continue
                        if (obj.optBoolean("isDrm", false) || pageDrmDetected) {
                            hasDrmOnlyOnPage = true
                            continue
                        }
                        val u = obj.optString("url").trim()
                        if (!u.startsWith("http", ignoreCase = true)) continue
                        if (RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(u, referer)) continue
                        discoverStream(
                            streamUrl = u,
                            referer = referer,
                            userAgent = userAgent,
                            expectedGen = expectedGen,
                            isMainPlayer = obj.optBoolean("isMain", false),
                            playerAreaPx = obj.optLong("area", 0L),
                            domDurationSec = obj.optDouble("duration", 0.0).takeIf { !it.isNaN() && it > 0.0 },
                            isUncertainHint = obj.optBoolean("isUncertain", false)
                        )
                    }
                }
                val extras = parsed.optJSONArray("extras")
                if (extras != null && !pageDrmDetected) {
                    for (i in 0 until extras.length()) {
                        val u = extras.optString(i).trim()
                        if (!u.startsWith("http", ignoreCase = true)) continue
                        if (RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(u, referer)) continue
                        if (hasBlockedEmbedIframe && RestrictedMediaPolicy.isDrmUrl(u)) continue
                        discoverStream(
                            streamUrl = u,
                            referer = referer,
                            userAgent = userAgent,
                            expectedGen = expectedGen
                        )
                    }
                }
                return
            }
        }

        decoded.lines().filter { it.startsWith("http", ignoreCase = true) }.forEach { candidate ->
            if (!RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(candidate, referer)) {
                discoverStream(candidate, referer, userAgent, expectedGen = expectedGen)
            }
        }
    }

    fun rescanStreams(maxResolution: MaxResolution, userAgentProfile: UserAgentProfile) {
        if (isStartPage || pageUrl.isBlank() || isDownloadBlockedOnPage || RestrictedMediaPolicy.isBlockedPageUrl(pageUrl)) {
            cancelActiveScan()
            return
        }
        cancelActiveScan()
        val scanGen = activeScanGeneration
        isRescanning = true
        val targetUrl = pageUrl
        val ua = if (desktopMode) UserAgentProfile.DESKTOP_CHROME.ua else userAgentProfile.resolveUserAgent(context)
        resetPageDetectionState()
        val genSnap = pageLoadGeneration

        web.evaluateJavascript(AdBlock.streamSnifferJs()) { raw ->
            if (activeScanGeneration == scanGen && pageLoadGeneration == genSnap) {
                parseAndDiscoverSnifferOutput(raw, targetUrl, ua, genSnap)
            }
        }

        rescanJob = probeScope.launch {
            try {
                val result = withTimeoutOrNull(12_500L) {
                    StreamDetector.detectFromUrl(context, targetUrl, maxResolution.height)
                }
                if (activeScanGeneration == scanGen && pageLoadGeneration == genSnap && result != null) {
                    val (_, detected) = result
                    withContext(Dispatchers.Main) {
                        if (activeScanGeneration == scanGen && pageLoadGeneration == genSnap && !isDownloadBlockedOnPage) {
                            detected
                                .filterNot { RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(it.url, targetUrl) || RestrictedMediaPolicy.isDrmUrl(it.url) }
                                .filterNot { StreamDetector.isAdOrTrackerVideoUrl(it.url, targetUrl) }
                                .forEach { d ->
                                    StreamDetector.upsertStream(streams, d)
                                }
                            reRankStreams()
                        }
                    }
                }
            } finally {
                withContext(Dispatchers.Main + NonCancellable) {
                    if (activeScanGeneration == scanGen) {
                        isRescanning = false
                    }
                }
            }
        }
    }

    // FIX: Per-tab generation-guarded video detector — rejects blocked streaming domains/embeds, DRM manifests, ad-network URLs, non-media responses, and short ad clips
    private fun discoverStream(
        streamUrl: String,
        referer: String,
        userAgent: String,
        expectedGen: Long = pageLoadGeneration,
        isMainPlayer: Boolean = false,
        playerAreaPx: Long = 0L,
        domDurationSec: Double? = null,
        isUncertainHint: Boolean = false,
        frameUrl: String? = null
    ) {
        if (pageLoadGeneration != expectedGen) return
        if (isDownloadBlockedOnPage || RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(streamUrl, referer, frameUrl)) return
        if (RestrictedMediaPolicy.isDrmUrl(streamUrl)) {
            Handler(Looper.getMainLooper()).post {
                if (pageLoadGeneration == expectedGen) hasDrmOnlyOnPage = true
            }
            return
        }
        if (StreamDetector.isChunkOrRangeUrl(streamUrl)) return
        if (StreamDetector.isAdOrTrackerVideoUrl(streamUrl, referer)) return
        val normalizedKey = StreamDetector.normalizeStreamBaseUrl(streamUrl)
        if (normalizedKey.isBlank()) return
        val alreadyProbed = synchronized(probedUrls) {
            if (normalizedKey in probedUrls) {
                true
            } else if (probedUrls.size >= 48) {
                return
            } else {
                probedUrls.add(normalizedKey)
                false
            }
        }
        // If DOM sniffer later identifies this already-discovered URL as the main player or uncertain, enrich its existing entry
        if (alreadyProbed) {
            if (isMainPlayer || playerAreaPx > 0L || domDurationSec != null || isUncertainHint) {
                Handler(Looper.getMainLooper()).post {
                    if (pageLoadGeneration != expectedGen) return@post
                    val idx = streams.indexOfFirst { StreamDetector.normalizeStreamBaseUrl(it.url) == normalizedKey }
                    if (idx >= 0) {
                        val cur = streams[idx]
                        streams[idx] = cur.copy(
                            isMainPlayer = cur.isMainPlayer || isMainPlayer,
                            playerAreaPx = maxOf(cur.playerAreaPx, playerAreaPx),
                            durationSec = cur.durationSec ?: domDurationSec,
                            isUncertain = if (isMainPlayer) false else (cur.isUncertain || isUncertainHint)
                        )
                        reRankStreams()
                    }
                }
            }
            return
        }

        val lower = streamUrl.lowercase()
        val isHls = ".m3u8" in lower
        val isDash = ".mpd" in lower
        val isAudio = ".m4a" in lower || ".mp3" in lower || "mime=audio" in lower
        val fmt = when {
            isHls -> "HLS"
            isDash -> "DASH"
            ".webm" in lower -> "WEBM"
            ".m4a" in lower -> "M4A"
            ".mp3" in lower -> "MP3"
            else -> "MP4"
        }
        val inferredH = if (isAudio) 0 else (StreamDetector.inferHeightFromUrlOrNull(streamUrl) ?: 0)

        probeScope.launch {
            if (pageLoadGeneration != expectedGen) return@launch
            if (isHls) {
                val bundle = StreamDetector.parseHlsPlaylistWithSubtitles(streamUrl, referer, userAgent)
                if (pageLoadGeneration != expectedGen) return@launch
                if (bundle.isDrm) {
                    withContext(Dispatchers.Main) {
                        if (pageLoadGeneration == expectedGen) hasDrmOnlyOnPage = true
                    }
                    return@launch
                }
                if (bundle.streams.isNotEmpty() || bundle.subtitles.isNotEmpty()) {
                    withContext(Dispatchers.Main) {
                        if (pageLoadGeneration != expectedGen) return@withContext
                        streams.removeAll { StreamDetector.normalizeStreamBaseUrl(it.url) == normalizedKey }
                        bundle.streams.forEach { v ->
                            val tagged = v.copy(
                                isMainPlayer = v.isMainPlayer || isMainPlayer,
                                playerAreaPx = maxOf(v.playerAreaPx, playerAreaPx),
                                durationSec = v.durationSec ?: domDurationSec,
                                isUncertain = if (isMainPlayer) false else (v.isUncertain || isUncertainHint)
                            )
                            if (!StreamDetector.isShortAdClip(tagged.url, tagged.sizeBytes, tagged.durationSec, tagged.isAudio, referer)) {
                                StreamDetector.upsertStream(streams, tagged)
                            }
                        }
                        bundle.subtitles.forEach { st ->
                            if (subtitles.none { it.url == st.url }) subtitles.add(st)
                        }
                        reRankStreams()
                    }
                } else {
                    val meta = StreamDetector.probeStreamMeta(streamUrl, referer, userAgent)
                    if (meta?.isNonMediaDocument == true || pageLoadGeneration != expectedGen) return@launch
                    val fallback = DetectedStream(
                        url = streamUrl,
                        label = StreamDetector.formatStreamLabel(inferredH, isAudio = false, format = "HLS"),
                        height = inferredH,
                        format = "HLS",
                        durationSec = domDurationSec,
                        isHls = true,
                        isAudio = false,
                        isMainPlayer = isMainPlayer,
                        playerAreaPx = playerAreaPx,
                        isUncertain = isUncertainHint
                    )
                    if (StreamDetector.isShortAdClip(fallback.url, fallback.sizeBytes, fallback.durationSec, false, referer)) return@launch
                    withContext(Dispatchers.Main) {
                        if (pageLoadGeneration != expectedGen) return@withContext
                        StreamDetector.upsertStream(streams, fallback)
                        reRankStreams()
                    }
                }
            } else {
                // FIX: Inspect DASH MPD manifests for <ContentProtection> / Widevine DRM before allowing download
                if (isDash) {
                    val mpdIsDrm = runCatching {
                        val cookies = runCatching { CookieManager.getInstance().getCookie(streamUrl) }.getOrNull()
                        val conn = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                            instanceFollowRedirects = true
                            connectTimeout = 5000
                            readTimeout = 5000
                            setRequestProperty("User-Agent", userAgent)
                            if (referer.isNotBlank()) setRequestProperty("Referer", referer)
                            if (!cookies.isNullOrBlank()) setRequestProperty("Cookie", cookies)
                        }
                        val snippet = conn.inputStream.bufferedReader().use { it.readText().take(32_768) }
                        conn.disconnect()
                        RestrictedMediaPolicy.isDrmManifest(snippet)
                    }.getOrDefault(false)
                    if (mpdIsDrm) {
                        withContext(Dispatchers.Main) {
                            if (pageLoadGeneration == expectedGen) hasDrmOnlyOnPage = true
                        }
                        return@launch
                    }
                }
                // FIX: Probe Content-Type AND Content-Length FIRST so HTML pages, JSON, images, and tiny ad fragments never enter the video list
                val meta = StreamDetector.probeStreamMeta(streamUrl, referer, userAgent)
                if (pageLoadGeneration != expectedGen || meta?.isNonMediaDocument == true) return@launch
                val size = meta?.sizeBytes
                val minRequired = if (isAudio) StreamDetector.MIN_AUDIO_SIZE_BYTES else StreamDetector.MIN_VIDEO_SIZE_BYTES
                if (size != null && size in 1L until minRequired) {
                    return@launch
                }
                if (StreamDetector.isShortAdClip(streamUrl, size, domDurationSec, isAudio, referer)) {
                    return@launch
                }

                // [FIX-FAST-DETECT] Emit detected video immediately upon verifying media headers
                val immediate = DetectedStream(
                    url = streamUrl,
                    label = StreamDetector.formatStreamLabel(inferredH, isAudio = isAudio, format = fmt),
                    height = inferredH,
                    format = fmt,
                    sizeBytes = size?.takeIf { it >= minRequired },
                    durationSec = domDurationSec,
                    isHls = false,
                    isAudio = isAudio,
                    isMainPlayer = isMainPlayer,
                    playerAreaPx = playerAreaPx,
                    isUncertain = isUncertainHint
                )
                if (StreamDetector.isBelowMinimumSize(immediate)) return@launch

                withContext(Dispatchers.Main) {
                    if (pageLoadGeneration != expectedGen) return@withContext
                    StreamDetector.upsertStream(streams, immediate)
                    reRankStreams()
                }

                // Enrich video resolution & duration asynchronously without delaying main video appearance
                if (!isAudio && (inferredH == 0 || domDurationSec == null)) {
                    val dimMeta = StreamDetector.probeVideoDimensions(streamUrl, referer, userAgent)
                    if (dimMeta != null && pageLoadGeneration == expectedGen) {
                        val realH = dimMeta.first.takeIf { it > 0 } ?: inferredH
                        val realDur = dimMeta.second ?: domDurationSec
                        if (StreamDetector.isShortAdClip(streamUrl, size, realDur, false)) {
                            withContext(Dispatchers.Main) {
                                if (pageLoadGeneration == expectedGen) {
                                    streams.removeAll { StreamDetector.normalizeStreamBaseUrl(it.url) == normalizedKey }
                                }
                            }
                            return@launch
                        }
                        val enriched = immediate.copy(
                            height = realH,
                            label = StreamDetector.formatStreamLabel(realH, isAudio = false, format = fmt),
                            durationSec = realDur
                        )
                        withContext(Dispatchers.Main) {
                            if (pageLoadGeneration != expectedGen) return@withContext
                            StreamDetector.upsertStream(streams, enriched)
                            reRankStreams()
                        }
                    }
                }
            }
        }
    }

    fun allowRedirectOnce(url: String, profile: UserAgentProfile) {
        blockedRedirectUrl = null
        allowedOnceUrl = url
        open(url, profile)
    }

    fun applyUserAgent(profile: UserAgentProfile) {
        val ua = if (desktopMode) UserAgentProfile.DESKTOP_CHROME.ua else profile.resolveUserAgent(context)
        cachedUserAgent = ua
        _web?.let { w ->
            w.settings.userAgentString = ua
            w.settings.useWideViewPort = desktopMode
            w.settings.loadWithOverviewMode = desktopMode
        }
    }

    // [FIX-FONT-SIZE] Apply webpage text zoom immediately (75%..150%) and persist on the tab for post-hibernation restores
    fun applyTextZoom(percent: Int) {
        val clamped = percent.coerceIn(75, 150)
        currentTextZoom = clamped
        _web?.settings?.textZoom = clamped
    }

    // [FIX-TRANSLATE-PAGE] Non-destructive in-page DOM translation with instant Original revert
    fun translatePage(targetLang: String) {
        if (isStartPage || pageUrl.isBlank()) return
        val w = ensureWebView()
        translateBarVisible = true
        isTranslating = true
        translateJob?.cancel()

        // Step 1: Collect unique visible text nodes from DOM while preserving original text in __snaglyOrig
        val extractJs = """
            (function(){
              try {
                if (!window.__snaglyTransNodes) {
                  var walker = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT, {
                    acceptNode: function(n) {
                      if (!n || !n.parentElement) return NodeFilter.FILTER_REJECT;
                      var tag = n.parentElement.tagName;
                      if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'NOSCRIPT' || tag === 'CODE' || tag === 'PRE') return NodeFilter.FILTER_REJECT;
                      var t = (n.nodeValue || '').trim();
                      if (t.length < 2 || t.length > 420) return NodeFilter.FILTER_REJECT;
                      return NodeFilter.FILTER_ACCEPT;
                    }
                  });
                  var list = [];
                  var node;
                  while ((node = walker.nextNode()) && list.length < 180) {
                    node.__snaglyOrig = node.nodeValue;
                    list.push(node);
                  }
                  window.__snaglyTransNodes = list;
                }
                return JSON.stringify(window.__snaglyTransNodes.map(function(n){ return (n.__snaglyOrig || n.nodeValue || '').trim(); }));
              } catch(e) { return '[]'; }
            })();
        """.trimIndent()

        w.evaluateJavascript(extractJs) { rawJson ->
            translateJob = probeScope.launch {
                val decodedList = runCatching {
                    val unquoted = JSONTokenerUnquote(rawJson)
                    val arr = JSONArray(unquoted)
                    List(arr.length()) { i -> arr.optString(i) }
                }.getOrDefault(emptyList())

                if (decodedList.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        isTranslating = false
                        toast(context, "No translatable text found on this page")
                    }
                    return@launch
                }

                val translatedResults = MutableList(decodedList.size) { decodedList[it] }
                val sep = "\n§§§\n"
                val chunkSize = 24
                var anyTranslated = false

                var idx = 0
                while (idx < decodedList.size) {
                    val end = (idx + chunkSize).coerceAtMost(decodedList.size)
                    val slice = decodedList.subList(idx, end)
                    val joined = slice.joinToString(sep)
                    val translatedJoined = runCatching {
                        val endpoint = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=${URLEncoder.encode(targetLang, "UTF-8")}&dt=t&q=${URLEncoder.encode(joined, "UTF-8")}"
                        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 8000
                            readTimeout = 10000
                            setRequestProperty("User-Agent", cachedUserAgent)
                        }
                        try {
                            if (conn.responseCode in 200..299) {
                                val body = conn.inputStream.bufferedReader().use { it.readText() }
                                val root = JSONArray(body)
                                val segs = root.optJSONArray(0)
                                buildString {
                                    if (segs != null) {
                                        for (s in 0 until segs.length()) {
                                            val piece = segs.optJSONArray(s)?.optString(0).orEmpty()
                                            append(piece)
                                        }
                                    }
                                }
                            } else null
                        } finally {
                            conn.disconnect()
                        }
                    }.getOrNull()

                    if (!translatedJoined.isNullOrBlank()) {
                        val parts = translatedJoined.split(Regex("\\s*§§§\\s*"))
                        for (k in slice.indices) {
                            val t = parts.getOrNull(k)?.trim()
                            if (!t.isNullOrBlank()) {
                                translatedResults[idx + k] = t
                                anyTranslated = true
                            }
                        }
                    }
                    idx = end
                }

                withContext(Dispatchers.Main) {
                    isTranslating = false
                    if (anyTranslated) {
                        translatedLang = targetLang
                        val payload = JSONArray(translatedResults).toString()
                        val applyJs = """
                            (function(items){
                              try {
                                var list = window.__snaglyTransNodes || [];
                                for (var i = 0; i < list.length && i < items.length; i++) {
                                  if (items[i]) list[i].nodeValue = items[i];
                                }
                              } catch(e) {}
                            })($payload);
                        """.trimIndent()
                        _web?.evaluateJavascript(applyJs, null)
                    } else {
                        toast(context, "Translation unavailable — check your connection")
                    }
                }
            }
        }
    }

    // [FIX-TRANSLATE-PAGE] Instantly restore original webpage text without reloading the page
    fun restoreOriginalPage() {
        translateJob?.cancel()
        isTranslating = false
        translatedLang = null
        _web?.evaluateJavascript(
            """
            (function(){
              try {
                var list = window.__snaglyTransNodes || [];
                for (var i = 0; i < list.length; i++) {
                  if (typeof list[i].__snaglyOrig === 'string') {
                    list[i].nodeValue = list[i].__snaglyOrig;
                  }
                }
              } catch(e) {}
            })();
            """.trimIndent(),
            null
        )
    }

    private fun JSONTokenerUnquote(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return "[]"
        return runCatching { JSONObject("{\"v\":$raw}").getString("v") }.getOrDefault("[]")
    }

    /**
     * [FIX-HOME-NO-FLASH] Navigates to a direct URL or performs a search using the currently active SearchEngine.
     * When navigating from Home, immediately masks the WebView with a theme-matched loading canvas until
     * onPageCommitVisible fires so the previous webpage never flashes underneath while remaining preserved in navStack.
     */
    fun open(
        input: String,
        profile: UserAgentProfile,
        searchEngine: SearchEngine = SearchEngine.GOOGLE
    ) {
        val text = input.trim()
        if (text.isEmpty()) return
        cancelActiveScan()
        resetPageDetectionState()
        val w = ensureWebView()
        val wasOnHome = isStartPage
        ignoringBlankUrl = false
        // [FIX-HOME-NO-FLASH] Mask WebView immediately when transitioning Home -> New URL until new document paints
        awaitingFreshPageLoad = wasOnHome
        isStartPage = false
        loadErrorMessage = null
        blockedRedirectUrl = null
        translatedLang = null
        translateBarVisible = false
        applyUserAgent(profile)
        val rawTarget = when {
            text.startsWith("http://") || text.startsWith("https://") -> text
            "." in text && " " !in text -> "https://$text"
            else -> searchEngine.searchUrlPrefix + Uri.encode(text)
        }
        val clean = AdBlock.cleanUrl(rawTarget)
        if (navCursor < navStack.lastIndex) {
            navStack.subList(navCursor + 1, navStack.size).clear()
        }
        val curEntry = navStack.getOrNull(navCursor) as? TabNavEntry.Web
        if (curEntry?.url != clean) {
            navStack.add(TabNavEntry.Web(clean))
            navCursor = navStack.lastIndex
        }
        navigatingViaStack = true
        pageUrl = clean
        cachedPageUrl = clean
        refreshDownloadRestrictionForUrl(clean)
        syncNavFlags()
        w.loadUrl(clean, buildBrowserHeaders())
    }

    // FIX: Convert an origin-scoped blob: image URL inside this tab's live WebView into a portable data: URI for Save, Share, or opening in another tab
    suspend fun resolveBlobToDataUrl(blobUrl: String): String? {
        val w = _web ?: return null
        val token = UUID.randomUUID().toString()
        val deferred = CompletableDeferred<String?>()
        pendingBlobRequests[token] = deferred
        val jsUrl = JSONObject.quote(blobUrl)
        val jsToken = JSONObject.quote(token)
        val script = """
            (function(u, tok){
              function finish(res){
                try { window.__snaglyImageBridge.onBlobResolved(tok, res || ""); } catch(e){}
              }
              function fallbackCanvas(){
                try {
                  var imgs = document.querySelectorAll('img');
                  for (var i = 0; i < imgs.length; i++) {
                    if (imgs[i].currentSrc === u || imgs[i].src === u) {
                      var c = document.createElement('canvas');
                      c.width = imgs[i].naturalWidth || imgs[i].width;
                      c.height = imgs[i].naturalHeight || imgs[i].height;
                      if (c.width > 0 && c.height > 0) {
                        c.getContext('2d').drawImage(imgs[i], 0, 0);
                        finish(c.toDataURL('image/png'));
                        return;
                      }
                    }
                  }
                } catch(e){}
                finish("");
              }
              try {
                fetch(u).then(function(r){
                  if (!r.ok) throw new Error('HTTP ' + r.status);
                  return r.blob();
                }).then(function(b){
                  var fr = new FileReader();
                  fr.onloadend = function(){ finish(typeof fr.result === 'string' ? fr.result : ""); };
                  fr.onerror = function(){ fallbackCanvas(); };
                  fr.readAsDataURL(b);
                }).catch(function(){ fallbackCanvas(); });
              } catch(e) {
                fallbackCanvas();
              }
            })($jsUrl, $jsToken);
        """.trimIndent()
        return try {
            withContext(Dispatchers.Main) {
                runCatching { w.evaluateJavascript(script, null) }.onFailure { deferred.complete(null) }
            }
            withTimeoutOrNull(15_000L) { deferred.await() }
        } finally {
            pendingBlobRequests.remove(token)
        }
    }

    // FIX: Open an http/https or data: image cleanly inside a tab (preserving Referer for hotlink-protected CDNs and rendering data: images zoomably without URL-length truncation)
    fun openImageUrl(
        imageUrl: String,
        referer: String? = null,
        profile: UserAgentProfile = UserAgentProfile.MOBILE_CHROME
    ) {
        val text = imageUrl.trim()
        if (text.isEmpty()) return
        cancelActiveScan()
        val w = ensureWebView()
        ignoringBlankUrl = false
        awaitingFreshPageLoad = false
        isStartPage = false
        loadErrorMessage = null
        blockedRedirectUrl = null
        translatedLang = null
        translateBarVisible = false
        applyUserAgent(profile)

        if (text.startsWith("data:", ignoreCase = true)) {
            val label = displayImageSubtitle(text)
            if (navCursor < navStack.lastIndex) {
                navStack.subList(navCursor + 1, navStack.size).clear()
            }
            navStack.add(TabNavEntry.Web(label))
            navCursor = navStack.lastIndex
            navigatingViaStack = true
            pageUrl = label
            cachedPageUrl = text
            pageTitle = "Image"
            syncNavFlags()
            val safeSrc = text
                .replace("&", "&amp;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
            val html = """<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=5,user-scalable=yes"></head><body style="margin:0;background:#0e0e0e;display:flex;align-items:center;justify-content:center;min-height:100vh;"><img src="$safeSrc" style="max-width:100%;max-height:100vh;object-fit:contain;display:block;"/></body></html>"""
            w.loadDataWithBaseURL("about:blank", html, "text/html", "UTF-8", null)
        } else {
            if (navCursor < navStack.lastIndex) {
                navStack.subList(navCursor + 1, navStack.size).clear()
            }
            val curEntry = navStack.getOrNull(navCursor) as? TabNavEntry.Web
            if (curEntry?.url != text) {
                navStack.add(TabNavEntry.Web(text))
                navCursor = navStack.lastIndex
            }
            navigatingViaStack = true
            pageUrl = text
            cachedPageUrl = text
            pageTitle = deriveImageDisplayTitle(text, null)
            syncNavFlags()
            w.loadUrl(text, buildBrowserHeaders(referer = referer))
        }
    }

    fun toggleDesktop(profile: UserAgentProfile) {
        desktopMode = !desktopMode
        applyUserAgent(profile)
        if (!isStartPage) web.reload()
    }

    fun toggleForceDark() {
        forceDarkPages = !forceDarkPages
        if (!isStartPage) web.evaluateJavascript(darkWebPagesJs(forceDarkPages), null)
    }

    fun applyReaderMode() {
        readerApplied = !readerApplied
        if (readerApplied) web.evaluateJavascript(AdBlock.readerModeJs(), null)
        else web.reload()
    }

    fun resetCleanToGoogle(profile: UserAgentProfile) {
        cancelActiveScan()
        exitFullscreen()
        val w = ensureWebView()
        w.stopLoading()
        w.clearHistory()
        resetPageDetectionState()
        previewSnapshot = null
        loadErrorMessage = null
        blockedRedirectUrl = null
        popupWindowWebView = null
        translatedLang = null
        translateBarVisible = false
        navStack.clear()
        navStack.add(TabNavEntry.Web("https://www.google.com"))
        navCursor = 0
        navigatingViaStack = true
        isStartPage = false
        pageUrl = "https://www.google.com"
        cachedPageUrl = "https://www.google.com"
        pageTitle = "Google"
        refreshDownloadRestrictionForUrl(pageUrl)
        syncNavFlags()
        applyUserAgent(profile)
        w.loadUrl("https://www.google.com", buildBrowserHeaders())
    }

    // FIX: Restore saved normal tab URL/title lazily on app startup without eagerly creating background WebViews
    fun restorePersistedMetadata(savedUrl: String, savedTitle: String, savedIsStartPage: Boolean) {
        if (savedIsStartPage || savedUrl.isBlank() || !(savedUrl.startsWith("http://", true) || savedUrl.startsWith("https://", true))) {
            isStartPage = true
            pageUrl = ""
            cachedPageUrl = ""
            pageTitle = if (incognito) "Private Tab" else "New Tab"
            navStack.clear()
            navStack.add(TabNavEntry.Home)
            navCursor = 0
            isDownloadBlockedOnPage = false
            hasDrmOnlyOnPage = false
        } else {
            isStartPage = false
            pageUrl = savedUrl
            cachedPageUrl = savedUrl
            pageTitle = savedTitle.ifBlank { savedUrl }
            navStack.clear()
            navStack.add(TabNavEntry.Home)
            navStack.add(TabNavEntry.Web(savedUrl))
            navCursor = 1
            refreshDownloadRestrictionForUrl(savedUrl)
        }
        syncNavFlags()
    }

    fun destroy() {
        cancelActiveScan()
        cancelPendingFileChooser()
        resolveGeolocationPrompt(allow = false, remember = false)
        resolveWebPermissionPrompt(allow = false, remember = false)
        translateJob?.cancel()
        exitFullscreen()
        longPressedLink = null
        longPressedImage = null
        pendingBlobRequests.values.forEach { it.complete(null) }
        pendingBlobRequests.clear()
        activeBlobDownloads.values.forEach { staged ->
            runCatching { staged.output?.close() }
            runCatching { staged.file.delete() }
        }
        activeBlobDownloads.clear()
        recentPostForms.clear()
        savedWebState = null
        val w = _web ?: return
        _web = null
        w.stopLoading()
        if (incognito) {
            runCatching {
                w.clearCache(true)
                w.clearHistory()
                w.clearFormData()
            }
        }
        runCatching { (w.parent as? ViewGroup)?.removeView(w) }
        w.destroy()
    }
}

class MultiTabBrowserController(private val context: Context) {
    val tabs = mutableStateListOf<BrowserTabState>()
    var activeTabId by mutableStateOf("")
    val historyLog = mutableStateListOf<HistoryVisit>()

    // FIX: Persist normal (non-incognito) tabs and their custom drag-reordered order permanently across app restarts
    private val tabsPrefs = context.applicationContext.getSharedPreferences(PREF_TABS_ORDER, Context.MODE_PRIVATE)

    init {
        restoreSavedTabs()
        if (tabs.isEmpty()) {
            val initial = createTab(incognito = false)
            tabs.add(initial)
            activeTabId = initial.id
            persistTabOrder()
        }
    }

    val activeTab: BrowserTabState?
        get() = tabs.find { it.id == activeTabId } ?: tabs.firstOrNull()

    companion object {
        // [FIX-TAB-HIBERNATION] Hard cap of 3 live WebViews in RAM (active tab + 2 most recently used) so 35+ tabs stay buttery smooth
        const val MAX_LIVE_WEBVIEWS = 3
        private const val PREF_TABS_ORDER = "snagly_tabs_order_v1"
        private const val KEY_TABS_JSON = "normal_tabs_json"
        private const val KEY_ACTIVE_TAB_ID = "active_tab_id"
    }

    private var preferredTextZoom: Int = 100

    fun createTab(incognito: Boolean = false, forcedId: String? = null): BrowserTabState {
        return BrowserTabState(
            context = context,
            id = forcedId ?: "tab-${System.currentTimeMillis()}-${UUID.randomUUID().toString().take(6)}",
            incognito = incognito
        ) { url, title, blocked ->
            historyLog.removeAll { it.url == url }
            historyLog.add(0, HistoryVisit(url, sanitizeMediaTitle(title), blocked, System.currentTimeMillis()))
            if (historyLog.size > 60) historyLog.removeAt(historyLog.lastIndex)
            persistTabOrder()
        }.apply {
            applyTextZoom(preferredTextZoom)
        }
    }

    // FIX: Save normal (non-private) tab order, URLs, titles, and active tab ID permanently; private tabs are never persisted
    fun persistTabOrder() {
        runCatching {
            val arr = JSONArray()
            tabs.filter { !it.incognito }.forEach { tab ->
                arr.put(
                    JSONObject().apply {
                        put("id", tab.id)
                        put("url", if (tab.pageUrl.startsWith("http://", true) || tab.pageUrl.startsWith("https://", true)) tab.pageUrl else "")
                        put("title", tab.pageTitle)
                        put("isStartPage", tab.isStartPage)
                    }
                )
            }
            val persistedActive = tabs.firstOrNull { it.id == activeTabId && !it.incognito }?.id
                ?: tabs.firstOrNull { !it.incognito }?.id
                ?: ""
            tabsPrefs.edit()
                .putString(KEY_TABS_JSON, arr.toString())
                .putString(KEY_ACTIVE_TAB_ID, persistedActive)
                .apply()
        }
    }

    private fun restoreSavedTabs() {
        runCatching {
            val raw = tabsPrefs.getString(KEY_TABS_JSON, null) ?: return
            val arr = JSONArray(raw)
            if (arr.length() == 0) return
            val seenIds = HashSet<String>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim().ifBlank { continue }
                if (!seenIds.add(id)) continue
                val url = obj.optString("url", "")
                val title = obj.optString("title", "New Tab")
                val isStart = obj.optBoolean("isStartPage", url.isBlank())
                val tab = createTab(incognito = false, forcedId = id)
                tab.restorePersistedMetadata(savedUrl = url, savedTitle = title, savedIsStartPage = isStart)
                tabs.add(tab)
            }
            if (tabs.isNotEmpty()) {
                val savedActive = tabsPrefs.getString(KEY_ACTIVE_TAB_ID, null)
                activeTabId = tabs.firstOrNull { it.id == savedActive }?.id ?: tabs.first().id
            }
        }
    }

    // FIX: Reorder a dragged tab card forward or backward and save the new tab order permanently
    fun moveTab(fromId: String, toId: String): Boolean {
        val fromIdx = tabs.indexOfFirst { it.id == fromId }
        val toIdx = tabs.indexOfFirst { it.id == toId }
        if (fromIdx < 0 || toIdx < 0 || fromIdx == toIdx) return false
        val item = tabs.removeAt(fromIdx)
        tabs.add(toIdx, item)
        persistTabOrder()
        return true
    }

    // [FIX-TAB-HIBERNATION] Enforces the max-3 live WebView budget using LRU timestamps; older background tabs save state & hibernate
    fun enforceTabMemoryBudget() {
        val current = activeTab ?: return
        current.lastActiveAt = System.currentTimeMillis()
        current.ensureWebView()
        val liveBackgroundTabs = tabs
            .filter { it.id != current.id && it.isWebViewAlive }
            .sortedByDescending { it.lastActiveAt }
        val maxBackgroundLive = (MAX_LIVE_WEBVIEWS - 1).coerceAtLeast(0)
        if (liveBackgroundTabs.size > maxBackgroundLive) {
            liveBackgroundTabs.drop(maxBackgroundLive).forEach { staleTab ->
                staleTab.hibernate()
            }
        }
    }

    // [FIX-FONT-SIZE] Apply chosen webpage font size immediately across all open and future tabs
    fun applyTextZoomToAll(percent: Int) {
        preferredTextZoom = percent.coerceIn(75, 150)
        tabs.forEach { it.applyTextZoom(preferredTextZoom) }
    }

    // [FIX-VIDEO-GPU] Pause all background WebViews during Media3 fullscreen playback so 100% GPU/CPU priority goes to video decoding
    fun pauseAllWebViews() {
        tabs.forEach { it.pauseForVideoPlayback() }
    }

    fun resumeActiveWebView() {
        activeTab?.resumeAfterVideoPlayback()
    }

    fun openNewTab(
        incognito: Boolean = false,
        url: String? = null,
        profile: UserAgentProfile = UserAgentProfile.MOBILE_CHROME,
        searchEngine: SearchEngine = SearchEngine.GOOGLE
    ) {
        activeTab?.captureSnapshot()
        val t = createTab(incognito)
        tabs.add(t)
        activeTabId = t.id
        if (!url.isNullOrBlank()) t.open(url, profile, searchEngine)
        enforceTabMemoryBudget()
        persistTabOrder()
    }

    /**
     * [FIX-LINK-CTX-MENU] Opens a link silently in a background tab without leaving the current page.
     * Respects the max-3 live WebView memory cap so opening many background links stays lean.
     */
    fun openInBackgroundTab(
        url: String,
        profile: UserAgentProfile = UserAgentProfile.MOBILE_CHROME,
        searchEngine: SearchEngine = SearchEngine.GOOGLE
    ) {
        val t = createTab(incognito = false)
        t.lastActiveAt = System.currentTimeMillis() - 1L
        tabs.add(t)
        t.open(url, profile, searchEngine)
        enforceTabMemoryBudget()
        persistTabOrder()
    }

    // FIX: Open a webpage image (http/https or resolved data:) in a new tab and immediately switch to it
    fun openImageInNewTab(
        imageUrl: String,
        referer: String?,
        incognito: Boolean = false,
        profile: UserAgentProfile = UserAgentProfile.MOBILE_CHROME
    ) {
        activeTab?.captureSnapshot()
        val t = createTab(incognito)
        tabs.add(t)
        activeTabId = t.id
        t.openImageUrl(imageUrl = imageUrl, referer = referer, profile = profile)
        enforceTabMemoryBudget()
        persistTabOrder()
    }

    // FIX: Open a webpage image (http/https or resolved data:) silently in a background tab while staying on the current page
    fun openImageInBackgroundTab(
        imageUrl: String,
        referer: String?,
        incognito: Boolean = false,
        profile: UserAgentProfile = UserAgentProfile.MOBILE_CHROME
    ) {
        val t = createTab(incognito)
        t.lastActiveAt = System.currentTimeMillis() - 1L
        tabs.add(t)
        t.openImageUrl(imageUrl = imageUrl, referer = referer, profile = profile)
        enforceTabMemoryBudget()
        persistTabOrder()
    }

    private fun purgeIncognitoSessionIfEmpty() {
        if (tabs.any { it.incognito }) return
        runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                val store = ProfileStore.getInstance()
                val profile = store.getProfile(INCOGNITO_PROFILE_NAME)
                if (profile != null) {
                    profile.cookieManager.removeAllCookies(null)
                    profile.webStorage.deleteAllData()
                    store.deleteProfile(INCOGNITO_PROFILE_NAME)
                }
            }
        }
    }

    fun switchTab(id: String) {
        activeTab?.captureSnapshot()
        activeTabId = id
        enforceTabMemoryBudget()
        persistTabOrder()
    }

    fun toggleIncognitoOneTap() {
        val current = activeTab
        if (current != null && current.incognito) {
            val normal = tabs.lastOrNull { !it.incognito }
            if (normal != null) {
                switchTab(normal.id)
                if (tabs.size > 1 && current.isStartPage) closeTab(current.id)
            } else {
                openNewTab(incognito = false)
            }
        } else {
            val existingIncognito = tabs.lastOrNull { it.incognito && it.isStartPage }
            if (existingIncognito != null) {
                switchTab(existingIncognito.id)
            } else {
                openNewTab(incognito = true)
            }
        }
    }

    fun closeTab(id: String) {
        if (tabs.size <= 1) return
        val idx = tabs.indexOfFirst { it.id == id }
        val removed = tabs.find { it.id == id }
        tabs.removeAll { it.id == id }
        removed?.destroy()
        if (removed?.incognito == true) {
            purgeIncognitoSessionIfEmpty()
        }
        if (activeTabId == id && tabs.isNotEmpty()) {
            activeTabId = tabs[(idx - 1).coerceAtLeast(0)].id
            enforceTabMemoryBudget()
        }
        persistTabOrder()
    }

    fun closeAllTabs() {
        val previous = tabs.toList()
        val fresh = createTab(incognito = false)
        tabs.clear()
        tabs.add(fresh)
        activeTabId = fresh.id
        previous.forEach { it.destroy() }
        purgeIncognitoSessionIfEmpty()
        persistTabOrder()
    }

    fun privateReset(profile: UserAgentProfile = UserAgentProfile.MOBILE_CHROME) {
        val privTabs = tabs.filter { it.incognito }
        if (tabs.none { !it.incognito }) {
            val fresh = createTab(incognito = false)
            tabs.add(fresh)
        }
        privTabs.forEach { t ->
            tabs.remove(t)
            t.destroy()
        }
        purgeIncognitoSessionIfEmpty()
        val target = tabs.firstOrNull { !it.incognito } ?: tabs.first()
        activeTabId = target.id
        target.resetCleanToGoogle(profile)
        historyLog.clear()
        persistTabOrder()
    }
}

enum class DownloadIndicatorState {
    IDLE,
    DOWNLOADING_YELLOW,
    PAUSED_YELLOW,
    DOWNLOADING_ERROR_RED,
    ALL_FAILED_RED,
    COMPLETED_GREEN
}

@Composable
fun SnaglyBottomToolbar(
    canGoBack: Boolean,
    canGoForward: Boolean,
    isHomeActive: Boolean,
    tabCount: Int,
    downloadState: DownloadIndicatorState,
    hasDetectedStreams: Boolean,
    accentTheme: AccentTheme,
    darkTheme: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onTabs: () -> Unit,
    onDownloads: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val containerColor = if (darkTheme) Color(0xFF0F172A) else Color(0xFFFFFFFF)
    val activeContainer = if (darkTheme) accentTheme.containerDark else accentTheme.containerLight
    val activeTint = if (darkTheme) accentTheme.darkPrimary else accentTheme.lightPrimary
    val inactiveTint = MaterialTheme.colorScheme.onSurfaceVariant

    val sweepTransition = rememberInfiniteTransition(label = "download_sweep")
    val sweepProgress by sweepTransition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_progress"
    )

    val isDynamicLighting = downloadState == DownloadIndicatorState.DOWNLOADING_YELLOW ||
        downloadState == DownloadIndicatorState.DOWNLOADING_ERROR_RED

    val downloadBaseColor = when (downloadState) {
        DownloadIndicatorState.DOWNLOADING_YELLOW,
        DownloadIndicatorState.PAUSED_YELLOW -> Color(0xFFF59E0B)
        DownloadIndicatorState.DOWNLOADING_ERROR_RED,
        DownloadIndicatorState.ALL_FAILED_RED -> Color(0xFFEF4444)
        DownloadIndicatorState.COMPLETED_GREEN -> Color(0xFF22C55E)
        DownloadIndicatorState.IDLE -> if (hasDetectedStreams) activeTint else MaterialTheme.colorScheme.onSurface
    }
    val downloadHighlightColor = when (downloadState) {
        DownloadIndicatorState.DOWNLOADING_YELLOW -> Color(0xFFFEF08A)
        DownloadIndicatorState.DOWNLOADING_ERROR_RED -> Color(0xFFFCA5A5)
        else -> downloadBaseColor
    }

    Surface(
        color = containerColor,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), thickness = 0.5.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 1. Back (exact 1/5 column)
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBack()
                        },
                        enabled = canGoBack
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = if (canGoBack) MaterialTheme.colorScheme.onSurface else inactiveTint.copy(alpha = 0.38f)
                        )
                    }
                }

                // 2. Forward (exact 1/5 column)
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onForward()
                        },
                        enabled = canGoForward
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Forward",
                            tint = if (canGoForward) MaterialTheme.colorScheme.onSurface else inactiveTint.copy(alpha = 0.38f)
                        )
                    }
                }

                // 3. Home (EXACT horizontal 50% center aligned with system home bar)
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 44.dp, height = 30.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(if (isHomeActive) activeContainer else Color.Transparent)
                            .snaglyClickable(pressedScale = 0.94f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onHome()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Home,
                            contentDescription = "Home",
                            tint = if (isHomeActive) activeTint else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                // 4. Tabs (exact 1/5 column)
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .snaglyClickable(pressedScale = 0.94f, guardDoubleTap = true) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onTabs()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(23.dp)
                                .border(
                                    width = 1.6.dp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(7.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "$tabCount",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // 5. Downloads (Clean standalone arrow icon only — no circular background/border)
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .snaglyClickable(pressedScale = 0.94f, guardDoubleTap = true) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onDownloads()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Downloads",
                            tint = downloadBaseColor,
                            modifier = Modifier
                                .size(24.dp)
                                .then(
                                    if (isDynamicLighting) {
                                        Modifier
                                            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                                            .drawWithContent {
                                                drawContent()
                                                val h = size.height
                                                val centerY = sweepProgress * h
                                                val bandHalf = h * 0.48f
                                                drawRect(
                                                    brush = Brush.verticalGradient(
                                                        colors = listOf(
                                                            downloadBaseColor,
                                                            downloadHighlightColor,
                                                            Color.White.copy(alpha = 0.92f),
                                                            downloadHighlightColor,
                                                            downloadBaseColor
                                                        ),
                                                        startY = centerY - bandHalf,
                                                        endY = centerY + bandHalf
                                                    ),
                                                    blendMode = BlendMode.SrcAtop
                                                )
                                            }
                                    } else {
                                        Modifier
                                    }
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun QuickAccessTile(
    name: String,
    site: String,
    elevatedSurface: Color,
    cardSurface: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val domain = remember(site) {
        val clean = if (site.startsWith("http")) site else "https://$site"
        runCatching { Uri.parse(clean).host ?: site }.getOrDefault(site).removePrefix("www.")
    }
    val faviconUrl = remember(domain) {
        "https://www.google.com/s2/favicons?domain=$domain&sz=128"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cardSurface,
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(elevatedSurface),
                contentAlignment = Alignment.Center
            ) {
                SubcomposeAsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(faviconUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(22.dp).clip(RoundedCornerShape(5.dp)),
                    error = {
                        Text(
                            text = name.take(1).uppercase(),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    },
                    loading = {
                        Text(
                            text = name.take(1).uppercase(),
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        )
                    }
                )
            }
            Text(
                text = name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun FullScreenTabsManager(
    controller: MultiTabBrowserController,
    accentTheme: AccentTheme,
    darkTheme: Boolean,
    userAgentProfile: UserAgentProfile,
    onDismiss: () -> Unit
) {
    var privateGroupSelected by remember { mutableStateOf(controller.activeTab?.incognito == true) }
    val primaryAccent = if (privateGroupSelected) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.primary
    val filteredTabs = remember(controller.tabs.toList(), privateGroupSelected) {
        val subset = controller.tabs.filter { it.incognito == privateGroupSelected }
        subset.ifEmpty { controller.tabs.toList() }
    }

    // FIX: Smooth long-press drag-to-reorder + animated individual tab open/close state (respects Remove animations, zero bounce)
    val gridState = rememberLazyGridState()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val gridScope = rememberCoroutineScope()
    val animEnabled = rememberSnaglyAnimationsEnabled()
    val fabTapGuard = rememberSnaglyTapGuard()
    val closingTabIds = remember { mutableStateListOf<String>() }
    val currentFilteredTabs by rememberUpdatedState(filteredTabs)
    var draggingTabId by remember { mutableStateOf<String?>(null) }
    var dragDelta by remember { mutableStateOf(Offset.Zero) }
    var autoScrollVelocity by remember { mutableStateOf(0f) }
    val startPaddingPx = with(density) { 16.dp.toPx() }
    val edgeZonePx = with(density) { 72.dp.toPx() }
    val maxAutoScrollPx = with(density) { 14.dp.toPx() }

    LaunchedEffect(draggingTabId) {
        if (draggingTabId == null) {
            autoScrollVelocity = 0f
            return@LaunchedEffect
        }
        while (draggingTabId != null) {
            val velocity = autoScrollVelocity
            if (velocity != 0f) {
                val consumed = gridState.scrollBy(velocity)
                if (consumed != 0f) {
                    dragDelta = Offset(dragDelta.x, dragDelta.y + consumed)
                }
            }
            delay(16L)
        }
    }

    BackHandler(onBack = onDismiss)

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        // DO NOT CHANGE: Outer Box keeps the bottom-right "+" FAB layered above the tab grid so taps on the FAB always win even when a tab card is underneath
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header (top-right "New +" button intentionally removed in favor of the bottom-right floating "+" FAB)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        Text(
                            text = "${controller.tabs.size} Tabs",
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = {
                                controller.closeAllTabs()
                                onDismiss()
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text("Close All", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (privateGroupSelected) Color(0xFF8B5CF6).copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (privateGroupSelected) BorderStroke(1.dp, Color(0xFF8B5CF6)) else null,
                            modifier = Modifier
                                .height(36.dp)
                                .clickable { privateGroupSelected = !privateGroupSelected }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    Icons.Default.VisibilityOff,
                                    null,
                                    tint = if (privateGroupSelected) Color(0xFFA78BFA) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Private",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (privateGroupSelected) Color(0xFFA78BFA) else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                if (privateGroupSelected) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF2E1065).copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.VisibilityOff, null, tint = Color(0xFFA78BFA), modifier = Modifier.size(16.dp))
                            Text(
                                text = "Private tabs don't save history or cookies",
                                fontSize = 13.sp,
                                color = Color(0xFFE9D5FF)
                            )
                        }
                    }
                }

                // FIX: Bottom padding (108dp) keeps the last tab card clear of the 56dp floating "+" button + 24dp margin,
                // and parent long-press drag gesture reorders cards smoothly without blocking normal tap or close taps
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 108.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .pointerInput(Unit) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { downOffset ->
                                    val info = gridState.layoutInfo
                                    val contentX = downOffset.x - startPaddingPx
                                    val contentY = downOffset.y + info.viewportStartOffset
                                    val hit = info.visibleItemsInfo.firstOrNull { item ->
                                        contentX in item.offset.x.toFloat()..(item.offset.x + item.size.width).toFloat() &&
                                            contentY in item.offset.y.toFloat()..(item.offset.y + item.size.height).toFloat()
                                    }
                                    val hitId = hit?.key as? String
                                    if (hitId != null) {
                                        draggingTabId = hitId
                                        dragDelta = Offset.Zero
                                        autoScrollVelocity = 0f
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    val activeDragId = draggingTabId ?: return@detectDragGesturesAfterLongPress
                                    change.consume()
                                    dragDelta += dragAmount

                                    val info = gridState.layoutInfo
                                    val draggedItem = info.visibleItemsInfo.firstOrNull { it.key == activeDragId }
                                        ?: return@detectDragGesturesAfterLongPress

                                    // Wait for LazyVerticalGrid to place the previous swap before evaluating the next target
                                    val expectedIndex = currentFilteredTabs.indexOfFirst { it.id == activeDragId }
                                    if (expectedIndex != -1 && draggedItem.index != expectedIndex) {
                                        return@detectDragGesturesAfterLongPress
                                    }

                                    val centerX = draggedItem.offset.x + draggedItem.size.width / 2f + dragDelta.x
                                    val centerY = draggedItem.offset.y + draggedItem.size.height / 2f + dragDelta.y

                                    val visualCenterY = centerY - info.viewportStartOffset
                                    val viewportHeight = info.viewportSize.height.toFloat()
                                    autoScrollVelocity = when {
                                        visualCenterY < edgeZonePx -> {
                                            val factor = ((edgeZonePx - visualCenterY) / edgeZonePx).coerceIn(0f, 1f)
                                            -maxAutoScrollPx * factor
                                        }
                                        visualCenterY > viewportHeight - edgeZonePx -> {
                                            val factor = ((visualCenterY - (viewportHeight - edgeZonePx)) / edgeZonePx).coerceIn(0f, 1f)
                                            maxAutoScrollPx * factor
                                        }
                                        else -> 0f
                                    }

                                    val targetItem = info.visibleItemsInfo.firstOrNull { item ->
                                        item.key != activeDragId &&
                                            centerX in item.offset.x.toFloat()..(item.offset.x + item.size.width).toFloat() &&
                                            centerY in item.offset.y.toFloat()..(item.offset.y + item.size.height).toFloat()
                                    }

                                    if (targetItem != null) {
                                        val targetId = targetItem.key as? String
                                        if (targetId != null && controller.moveTab(activeDragId, targetId)) {
                                            dragDelta = Offset(
                                                x = dragDelta.x - (targetItem.offset.x - draggedItem.offset.x),
                                                y = dragDelta.y - (targetItem.offset.y - draggedItem.offset.y)
                                            )
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (draggedItem.index == 0 || targetItem.index == 0) {
                                                val keepIndex = gridState.firstVisibleItemIndex
                                                val keepOffset = gridState.firstVisibleItemScrollOffset
                                                gridScope.launch {
                                                    gridState.scrollToItem(keepIndex, keepOffset)
                                                }
                                            }
                                        }
                                    }
                                },
                                onDragEnd = {
                                    if (draggingTabId != null) {
                                        controller.persistTabOrder()
                                    }
                                    draggingTabId = null
                                    dragDelta = Offset.Zero
                                    autoScrollVelocity = 0f
                                },
                                onDragCancel = {
                                    if (draggingTabId != null) {
                                        controller.persistTabOrder()
                                    }
                                    draggingTabId = null
                                    dragDelta = Offset.Zero
                                    autoScrollVelocity = 0f
                                }
                            )
                        }
                ) {
                    items(filteredTabs, key = { it.id }) { t ->
                        val active = t.id == controller.activeTabId
                        val isDragging = draggingTabId == t.id
                        val isClosing = t.id in closingTabIds
                        val cardAccent = if (t.incognito) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.primary
                        val domain = if (t.isStartPage) "snagly.home" else runCatching { Uri.parse(t.pageUrl).host ?: "Web" }.getOrDefault("Web")
                        val favUrl = if (t.isStartPage) null else "https://www.google.com/s2/favicons?domain=${domain.removePrefix("www.")}&sz=64"
                        // FIX: Smooth open/close scale+fade for individual tabs plus non-bouncy 1.04x drag scale (respects Remove animations)
                        val appearProgress = remember(t.id) { Animatable(if (animEnabled) 0.90f else 1f) }
                        LaunchedEffect(t.id, animEnabled) {
                            if (!animEnabled) {
                                appearProgress.snapTo(1f)
                            } else {
                                appearProgress.animateTo(1f, tween(SnaglyMotion.MENU_OPEN_MS, easing = SnaglyMotion.EASE_OUT))
                            }
                        }
                        val closeFactor by animateFloatAsState(
                            targetValue = if (isClosing) 0f else 1f,
                            animationSpec = if (!animEnabled) snap()
                            else tween(SnaglyMotion.FAST_MS, easing = SnaglyMotion.EASE_IN),
                            label = "tabCardClose"
                        )
                        val cardScale by animateFloatAsState(
                            targetValue = if (isDragging) 1.04f else 1f,
                            animationSpec = if (!animEnabled) snap()
                            else tween(SnaglyMotion.FAST_MS, easing = SnaglyMotion.EASE_OUT),
                            label = "tabCardDragScale"
                        )
                        val cardElevation by animateDpAsState(
                            targetValue = if (isDragging) 10.dp else 0.dp,
                            animationSpec = if (!animEnabled) snap()
                            else tween(SnaglyMotion.FAST_MS, easing = SnaglyMotion.EASE_OUT),
                            label = "tabCardDragElevation"
                        )

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (t.incognito) Color(0xFF1A1626) else MaterialTheme.colorScheme.surface,
                            border = if (isDragging) BorderStroke(2.dp, cardAccent) else if (active) BorderStroke(1.5.dp, cardAccent) else null,
                            shadowElevation = cardElevation,
                            modifier = Modifier
                                .then(
                                    if (isDragging) {
                                        Modifier.zIndex(5f)
                                    } else {
                                        Modifier.animateItemPlacement(
                                            if (!animEnabled) snap()
                                            else tween(SnaglyMotion.MENU_OPEN_MS, easing = SnaglyMotion.EASE_OUT)
                                        )
                                    }
                                )
                                .graphicsLayer {
                                    val combinedScale = cardScale * appearProgress.value * (0.86f + 0.14f * closeFactor)
                                    scaleX = combinedScale
                                    scaleY = combinedScale
                                    alpha = ((appearProgress.value - 0.90f) / 0.10f).coerceIn(0f, 1f) * closeFactor
                                    if (isDragging) {
                                        translationX = dragDelta.x
                                        translationY = dragDelta.y
                                    }
                                }
                                .snaglyClickable(pressedScale = 0.97f) {
                                    if (draggingTabId == null && !isClosing) {
                                        controller.switchTab(t.id)
                                        onDismiss()
                                    }
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Header with favicon + title + 36dp touch target close button
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (favUrl != null) {
                                        SubcomposeAsyncImage(
                                            model = favUrl,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)),
                                            error = {
                                                Icon(Icons.Default.Public, null, tint = cardAccent, modifier = Modifier.size(16.dp))
                                            }
                                        )
                                    } else {
                                        Icon(
                                            if (t.incognito) Icons.Default.VisibilityOff else Icons.Default.Home,
                                            null,
                                            tint = cardAccent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = if (t.isStartPage) (if (t.incognito) "Private Tab" else "New Tab") else t.pageTitle,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (t.incognito) Color.White else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (controller.tabs.size > 1) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .snaglyClickable(pressedScale = 0.92f) {
                                                    if (draggingTabId == null && t.id !in closingTabIds) {
                                                        if (!animEnabled) {
                                                            controller.closeTab(t.id)
                                                        } else {
                                                            closingTabIds.add(t.id)
                                                            gridScope.launch {
                                                                delay(SnaglyMotion.FAST_MS.toLong())
                                                                controller.closeTab(t.id)
                                                                closingTabIds.remove(t.id)
                                                            }
                                                        }
                                                    }
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Close tab",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Live 16:10 Webpage Preview or Mini Start Page Preview
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 10f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (t.incognito) Color(0xFF130F1F) else MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val snap = t.previewSnapshot
                                    if (!t.isStartPage && snap != null) {
                                        Image(
                                            bitmap = snap.asImageBitmap(),
                                            contentDescription = t.pageTitle,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else if (t.isStartPage) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            SnaglyLogoMark(size = 28.dp, glowAlpha = 0.22f)
                                            Text(
                                                text = if (t.incognito) "Private" else "Snagly",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    } else {
                                        Icon(
                                            Icons.Default.Public,
                                            null,
                                            tint = cardAccent.copy(alpha = 0.6f),
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }

                                // Footer
                                Column {
                                    Text(
                                        text = if (t.isStartPage) "Snagly Start Page" else t.pageTitle,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (t.incognito) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = domain,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // FIX: Floating rounded-square "+" button at bottom right (56dp, 16dp corners, 16dp right & 24dp bottom margin, 8dp elevation) above tab cards with double-tap guard
            FloatingActionButton(
                onClick = {
                    fabTapGuard.run {
                        controller.openNewTab(incognito = privateGroupSelected, profile = userAgentProfile)
                        onDismiss()
                    }
                },
                shape = RoundedCornerShape(16.dp),
                containerColor = primaryAccent,
                contentColor = Color.White,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 8.dp,
                    pressedElevation = 10.dp,
                    hoveredElevation = 9.dp,
                    focusedElevation = 9.dp
                ),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = 24.dp)
                    .size(56.dp)
                    .zIndex(10f)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "New tab",
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

/**
 * [FIX-SEARCH-BRANDS] Crisp vector Canvas brand logos for the 5 built-in search engines:
 * Google (4-color G), DuckDuckGo (orange circle + duck emblem), Bing (teal geometric ribbon b),
 * Brave Search (fiery orange angular lion shield), and Yandex (red circular Ya/Y badge).
 */
@Composable
fun SearchEngineBadge(
    engine: SearchEngine,
    size: Dp = 26.dp,
    onClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape((size.value * 0.34f).dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)),
        shadowElevation = 1.dp,
        modifier = Modifier
            .size(size)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding((size.value * 0.14f).dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = this.size.width
                val h = this.size.height
                val minDim = minOf(w, h)
                val cx = w / 2f
                val cy = h / 2f

                when (engine) {
                    SearchEngine.GOOGLE -> {
                        // Official 4-color Google 'G' ring segments + horizontal crossbar
                        val strokeW = minDim * 0.22f
                        val pad = strokeW * 0.55f
                        val arcSize = Size(w - pad * 2f, h - pad * 2f)
                        val tl = Offset(pad, pad)
                        // Red top-left arc
                        drawArc(
                            color = Color(0xFFEA4335),
                            startAngle = -145f,
                            sweepAngle = 105f,
                            useCenter = false,
                            topLeft = tl,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                        )
                        // Yellow left arc
                        drawArc(
                            color = Color(0xFFFBBC05),
                            startAngle = 145f,
                            sweepAngle = 70f,
                            useCenter = false,
                            topLeft = tl,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                        )
                        // Green bottom arc
                        drawArc(
                            color = Color(0xFF34A853),
                            startAngle = 35f,
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = tl,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                        )
                        // Blue right arc + crossbar
                        drawArc(
                            color = Color(0xFF4285F4),
                            startAngle = -8f,
                            sweepAngle = 52f,
                            useCenter = false,
                            topLeft = tl,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Butt)
                        )
                        drawLine(
                            color = Color(0xFF4285F4),
                            start = Offset(cx, cy),
                            end = Offset(w - pad * 0.55f, cy),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Butt
                        )
                    }

                    SearchEngine.DUCKDUCKGO -> {
                        // DuckDuckGo orange circular emblem with white duck head & yellow bill + green bowtie
                        drawCircle(color = Color(0xFFDE5833), radius = minDim * 0.50f, center = Offset(cx, cy))
                        drawCircle(color = Color.White, radius = minDim * 0.26f, center = Offset(cx * 0.94f, cy * 0.90f))
                        // Duck neck
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(cx - minDim * 0.18f, cy + minDim * 0.04f),
                            size = Size(minDim * 0.34f, minDim * 0.34f),
                            cornerRadius = CornerRadius(minDim * 0.12f, minDim * 0.12f)
                        )
                        // Signature yellow duck bill
                        val bill = Path().apply {
                            moveTo(cx + minDim * 0.12f, cy - minDim * 0.06f)
                            lineTo(cx + minDim * 0.42f, cy + minDim * 0.02f)
                            lineTo(cx + minDim * 0.12f, cy + minDim * 0.12f)
                            close()
                        }
                        drawPath(bill, color = Color(0xFFFBBF24))
                        // Eye dot
                        drawCircle(color = Color(0xFF1E293B), radius = minDim * 0.05f, center = Offset(cx + minDim * 0.02f, cy - minDim * 0.11f))
                        // Green bowtie accent
                        drawCircle(color = Color(0xFF22C55E), radius = minDim * 0.09f, center = Offset(cx, cy + minDim * 0.30f))
                    }

                    SearchEngine.BING -> {
                        // Microsoft Bing teal geometric ribbon 'b'
                        val stem = Path().apply {
                            moveTo(w * 0.24f, h * 0.10f)
                            lineTo(w * 0.44f, h * 0.20f)
                            lineTo(w * 0.44f, h * 0.72f)
                            lineTo(w * 0.24f, h * 0.86f)
                            close()
                        }
                        val loop = Path().apply {
                            moveTo(w * 0.46f, h * 0.40f)
                            lineTo(w * 0.80f, h * 0.54f)
                            lineTo(w * 0.80f, h * 0.72f)
                            lineTo(w * 0.24f, h * 0.88f)
                            lineTo(w * 0.44f, h * 0.68f)
                            lineTo(w * 0.62f, h * 0.60f)
                            lineTo(w * 0.46f, h * 0.53f)
                            close()
                        }
                        drawPath(stem, color = Color(0xFF008373))
                        drawPath(loop, color = Color(0xFF0EA5A4))
                    }

                    SearchEngine.BRAVE -> {
                        // Brave Search angular fiery orange lion shield silhouette
                        val shield = Path().apply {
                            moveTo(cx, h * 0.08f)
                            lineTo(w * 0.84f, h * 0.24f)
                            lineTo(w * 0.76f, h * 0.72f)
                            lineTo(cx, h * 0.94f)
                            lineTo(w * 0.24f, h * 0.72f)
                            lineTo(w * 0.16f, h * 0.24f)
                            close()
                        }
                        drawPath(
                            path = shield,
                            brush = Brush.verticalGradient(
                                colors = listOf(Color(0xFFFB542B), Color(0xFFF59E0B))
                            )
                        )
                        // White inner lion brow & snout facets
                        val face = Path().apply {
                            moveTo(cx, h * 0.26f)
                            lineTo(w * 0.68f, h * 0.40f)
                            lineTo(w * 0.58f, h * 0.68f)
                            lineTo(cx, h * 0.78f)
                            lineTo(w * 0.42f, h * 0.68f)
                            lineTo(w * 0.32f, h * 0.40f)
                            close()
                        }
                        drawPath(face, color = Color.White.copy(alpha = 0.92f))
                        drawCircle(color = Color(0xFFFB542B), radius = minDim * 0.07f, center = Offset(cx, h * 0.56f))
                    }

                    SearchEngine.YANDEX -> {
                        // Yandex crimson red circular emblem with bold white Y-fork glyph
                        drawCircle(color = Color(0xFFFC3F1D), radius = minDim * 0.50f, center = Offset(cx, cy))
                        val sw = minDim * 0.15f
                        drawLine(
                            color = Color.White,
                            start = Offset(w * 0.32f, h * 0.26f),
                            end = Offset(cx, h * 0.54f),
                            strokeWidth = sw,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color.White,
                            start = Offset(w * 0.68f, h * 0.26f),
                            end = Offset(cx, h * 0.54f),
                            strokeWidth = sw,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = Color.White,
                            start = Offset(cx, h * 0.52f),
                            end = Offset(cx, h * 0.78f),
                            strokeWidth = sw,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

/**
 * Popup selector window displaying the 5 built-in search engines when user taps the engine icon.
 */
@Composable
fun SearchEnginePickerDialog(
    currentEngine: SearchEngine,
    accentColor: Color,
    onSelect: (SearchEngine) -> Unit,
    onDismiss: () -> Unit
) {
    SnaglyAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Choose Search Engine", fontWeight = FontWeight.Bold, fontSize = 19.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SearchEngine.entries.forEach { engine ->
                    val selected = engine == currentEngine
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) accentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (selected) BorderStroke(1.2.dp, accentColor) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(engine) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SearchEngineBadge(engine = engine, size = 32.dp)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = engine.displayName,
                                    fontSize = 15.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = engine.homeUrl.removePrefix("https://"),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (selected) {
                                Icon(Icons.Default.Check, null, tint = accentColor, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    controller: MultiTabBrowserController,
    settingsManager: SettingsManager,
    fastAria: Boolean,
    audioFormat: String = "m4a",
    userAgentProfile: UserAgentProfile,
    searchEngine: SearchEngine,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    accentTheme: AccentTheme,
    darkTheme: Boolean,
    maxResolution: MaxResolution,
    sortBiggestFirst: Boolean,
    textZoom: Int = 100,
    onChangeTextZoom: (Int) -> Unit = {},
    defaultTranslateLang: String = "en",
    onChangeTranslateLang: (String) -> Unit = {},
    vaultPinLength: Int = 4,
    biometricEnabled: Boolean = false,
    recoveryQuestion: String = "",
    downloadState: DownloadIndicatorState,
    tabSwitcherOpen: Boolean,
    onSetTabSwitcherOpen: (Boolean) -> Unit,
    onToggleDarkTheme: () -> Unit,
    onPlayStream: (List<PlayerLaunchRequest>, Int) -> Unit,
    onNavigateDownloads: () -> Unit,
    onNavigateSettings: (TransformOrigin) -> Unit
) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val haptic = LocalHapticFeedback.current
    val clipboard = LocalClipboardManager.current
    val animationsEnabled = rememberSnaglyAnimationsEnabled()
    val popupTapGuard = rememberSnaglyTapGuard()
    // FIX: Capture exact normalized screen anchors of Settings triggers so Settings grows from the tapped button and shrinks back into it
    var menuSettingsAnchor by remember { mutableStateOf(TransformOrigin(0.92f, 0.08f)) }
    var shieldSettingsAnchor by remember { mutableStateOf(TransformOrigin(0.18f, 0.14f)) }
    var bookmarkTick by remember { mutableIntStateOf(0) }

    val state = controller.activeTab ?: return
    var address by remember(state.id, state.pageUrl, state.isStartPage) {
        mutableStateOf(if (state.isStartPage) "" else state.pageUrl)
    }
    var homeQuery by remember(state.id, state.isStartPage) { mutableStateOf("") }
    var searchEnginePickerOpen by remember { mutableStateOf(false) }
    var omniboxFocused by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var historyScreenOpen by remember { mutableStateOf(false) }
    var bookmarksScreenOpen by remember { mutableStateOf(false) }
    var chooseQualityOpen by remember { mutableStateOf(false) }
    var pendingDownloadRequest by remember { mutableStateOf<PendingDownloadRequest?>(null) }
    var findMode by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var adBlockSheetOpen by remember { mutableStateOf(false) }
    // FIX: Per-site permission dialog state (per-site Allow/Block ALWAYS appears BEFORE Android runtime permission)
    var geolocationRememberChoice by remember { mutableStateOf(true) }
    var pendingGeoRememberAfterOs by remember { mutableStateOf(true) }
    var webPermRememberChoice by remember { mutableStateOf(true) }
    var pendingWebPermRememberAfterOs by remember { mutableStateOf(true) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCaptureAction by remember { mutableStateOf<String?>(null) }
    var sitePermissionTick by remember { mutableIntStateOf(0) }

    // [FIX-FONT-SIZE] Keep all open and newly created WebViews synchronized with persisted webpage text zoom
    LaunchedEffect(textZoom) {
        controller.applyTextZoomToAll(textZoom)
    }

    // FIX: Foreground-only Android runtime location launcher invoked ONLY after user taps Allow on the per-site dialog
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            state.resolveGeolocationPrompt(allow = true, remember = pendingGeoRememberAfterOs)
            sitePermissionTick++
        } else {
            state.resolveGeolocationPrompt(allow = false, remember = false)
            toast(context, "Location permission denied")
        }
    }

    // FIX: Android runtime camera/microphone launcher invoked ONLY after user taps Allow on the per-site media dialog
    val webMediaPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val prompt = state.pendingWebPermissionPrompt
        if (prompt == null) return@rememberLauncherForActivityResult
        val camOk = !prompt.asksCamera ||
            results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val micOk = !prompt.asksMic ||
            results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (camOk && micOk) {
            state.resolveWebPermissionPrompt(allow = true, remember = pendingWebPermRememberAfterOs)
            sitePermissionTick++
        } else {
            state.resolveWebPermissionPrompt(allow = false, remember = false)
            toast(context, "Camera or microphone permission denied")
        }
    }

    // FIX: Play-compliant file upload launchers (system Photo Picker + Document Picker require ZERO READ_MEDIA_* / storage permissions)
    val openMultipleDocumentsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        state.resolveFileChooser(if (uris.isNotEmpty()) uris.toTypedArray() else null)
    }

    val openSingleDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        state.resolveFileChooser(uri?.let { arrayOf(it) })
    }

    val pickSingleVisualMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        state.resolveFileChooser(uri?.let { arrayOf(it) })
    }

    val pickMultipleVisualMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        state.resolveFileChooser(if (uris.isNotEmpty()) uris.toTypedArray() else null)
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCaptureUri
        pendingCaptureUri = null
        state.resolveFileChooser(if (success && uri != null) arrayOf(uri) else null)
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        val uri = pendingCaptureUri
        pendingCaptureUri = null
        state.resolveFileChooser(if (success && uri != null) arrayOf(uri) else null)
    }

    val recordAudioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = if (result.resultCode == Activity.RESULT_OK) result.data?.data else null
        state.resolveFileChooser(uri?.let { arrayOf(it) })
    }

    fun createCaptureTempUri(prefix: String, ext: String): Uri? = runCatching {
        val dir = File(context.cacheDir, "chooser_capture").apply { mkdirs() }
        val outFile = File(dir, "${prefix}_${System.currentTimeMillis()}.$ext")
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }.getOrNull()

    fun launchChooserCapture(action: String) {
        when (action) {
            "PHOTO" -> {
                val uri = createCaptureTempUri("photo", "jpg")
                if (uri == null) {
                    toast(context, "Unable to prepare camera capture")
                    state.resolveFileChooser(null)
                    return
                }
                pendingCaptureUri = uri
                runCatching { takePictureLauncher.launch(uri) }.onFailure {
                    pendingCaptureUri = null
                    toast(context, "No camera app available")
                    state.resolveFileChooser(null)
                }
            }
            "VIDEO" -> {
                val uri = createCaptureTempUri("video", "mp4")
                if (uri == null) {
                    toast(context, "Unable to prepare video capture")
                    state.resolveFileChooser(null)
                    return
                }
                pendingCaptureUri = uri
                runCatching { captureVideoLauncher.launch(uri) }.onFailure {
                    pendingCaptureUri = null
                    toast(context, "No video camera app available")
                    state.resolveFileChooser(null)
                }
            }
            "AUDIO" -> {
                val intent = Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION)
                runCatching { recordAudioLauncher.launch(intent) }.onFailure {
                    toast(context, "No audio recorder app found — try Browse Files instead")
                    state.resolveFileChooser(null)
                }
            }
        }
    }

    // FIX: Request CAMERA or RECORD_AUDIO ONLY when the user picks a capture option from the file chooser sheet
    val chooserCapturePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingCaptureAction
        pendingCaptureAction = null
        if (granted && action != null) {
            launchChooserCapture(action)
        } else {
            toast(context, "Permission denied")
            state.resolveFileChooser(null)
        }
    }

    fun launchVisualMediaPicker(req: FileChooserRequest) {
        val acceptsImages = req.acceptTypes.any { it.startsWith("image/", true) || it == "*/*" }
        val acceptsVideos = req.acceptTypes.any { it.startsWith("video/", true) || it == "*/*" }
        val mediaType = when {
            acceptsImages && acceptsVideos -> ActivityResultContracts.PickVisualMedia.ImageAndVideo
            acceptsVideos -> ActivityResultContracts.PickVisualMedia.VideoOnly
            else -> ActivityResultContracts.PickVisualMedia.ImageOnly
        }
        val launched = runCatching {
            if (req.allowMultiple) {
                pickMultipleVisualMediaLauncher.launch(PickVisualMediaRequest(mediaType))
            } else {
                pickSingleVisualMediaLauncher.launch(PickVisualMediaRequest(mediaType))
            }
            true
        }.getOrDefault(false)
        if (!launched) {
            runCatching {
                if (req.allowMultiple) openMultipleDocumentsLauncher.launch(req.acceptTypes)
                else openSingleDocumentLauncher.launch(req.acceptTypes)
            }.onFailure {
                state.resolveFileChooser(null)
                toast(context, "No media picker found")
            }
        }
    }

    fun launchDocumentPicker(req: FileChooserRequest) {
        val launched = runCatching {
            if (req.allowMultiple) {
                openMultipleDocumentsLauncher.launch(req.acceptTypes)
            } else {
                openSingleDocumentLauncher.launch(req.acceptTypes)
            }
            true
        }.getOrElse {
            runCatching {
                openSingleDocumentLauncher.launch(arrayOf("*/*"))
                true
            }.getOrDefault(false)
        }
        if (!launched) {
            state.resolveFileChooser(null)
            toast(context, "No file manager found")
        }
    }

    val copiedUrl = remember(omniboxFocused, state.isStartPage) {
        findUrl(clipboard.getText()?.text)
    }

    BackHandler(state.customView != null) { state.exitFullscreen() }
    BackHandler(
        state.customView == null &&
            !tabSwitcherOpen &&
            !historyScreenOpen &&
            !bookmarksScreenOpen &&
            state.canNavigateBack
    ) {
        state.goBack()
    }
    BackHandler(omniboxFocused && state.customView == null) {
        omniboxFocused = false
        focus.clearFocus()
    }

    val allBookmarks = remember(bookmarkTick) {
        BookmarksStorageManager.getAllBookmarks(context)
    }

    val isBookmarked = remember(state.pageUrl, state.isStartPage, bookmarkTick) {
        !state.isStartPage && state.pageUrl.isNotBlank() && BookmarksStorageManager.isBookmarked(context, state.pageUrl)
    }

    // [FIX-BOOKMARKS-FOLDERS] Exclude PIN-protected Private Vault bookmarks from public Home Quick Access & Omnibox autocomplete
    val bookmarkPairs = remember(allBookmarks) {
        allBookmarks
            .filter { !it.isPrivate }
            .map { sanitizeMediaTitle(it.title) to it.url }
    }

    if (state.customView != null) {
        DisposableEffect(state.customView) {
            val activity = context.findFragmentActivity() ?: (context as? Activity)
            val win = activity?.window
            val previousOrientation = activity?.requestedOrientation
            if (win != null) {
                WindowCompat.setDecorFitsSystemWindows(win, false)
                win.statusBarColor = android.graphics.Color.TRANSPARENT
                win.navigationBarColor = android.graphics.Color.TRANSPARENT
                win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val lp = win.attributes
                    lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    win.attributes = lp
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val lp = win.attributes
                    lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    win.attributes = lp
                }
                val ctrl = WindowCompat.getInsetsController(win, win.decorView)
                ctrl.isAppearanceLightStatusBars = false
                ctrl.isAppearanceLightNavigationBars = false
                // True fullscreen for in-page videos: hide notification bar + nav bar, play in landscape
                ctrl.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                ctrl.hide(WindowInsetsCompat.Type.systemBars())
                activity?.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
            onDispose {
                if (win != null) {
                    val ctrl = WindowCompat.getInsetsController(win, win.decorView)
                    ctrl.show(WindowInsetsCompat.Type.systemBars())
                    ctrl.isAppearanceLightStatusBars = !darkTheme
                    ctrl.isAppearanceLightNavigationBars = !darkTheme
                    win.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        val lp = win.attributes
                        lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                        win.attributes = lp
                    }
                    activity?.requestedOrientation = previousOrientation
                        ?: android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { state.customView!! }
            )
            IconButton(
                onClick = { state.exitFullscreen() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.6f), CircleShape)
            ) {
                Icon(Icons.Default.Close, "Exit Fullscreen", tint = Color.White)
            }
        }
        return
    }

    val activeAccent = if (darkTheme) accentTheme.darkPrimary else accentTheme.lightPrimary
    val activeContainer = if (darkTheme) accentTheme.containerDark else accentTheme.containerLight

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // FIX: Immediately hide top-right download icon, glow, "Find Videos", and video download buttons on YouTube, paid streaming, Amazon Prime Video, and DRM-only pages — updates instantly on tab switch & navigation
            val hideVideoDownloadUi = remember(
                state.id,
                state.isStartPage,
                state.pageUrl,
                state.isDownloadBlockedOnPage,
                state.hasDrmOnlyOnPage,
                state.streams.size
            ) {
                state.isStartPage ||
                    state.isDownloadBlockedOnPage ||
                    RestrictedMediaPolicy.isBlockedPageUrl(state.pageUrl) ||
                    (state.hasDrmOnlyOnPage && state.streams.isEmpty())
            }
            LaunchedEffect(hideVideoDownloadUi, state.id) {
                if (hideVideoDownloadUi) {
                    chooseQualityOpen = false
                }
            }
            val hasLargeVideo = remember(state.streams.toList(), hideVideoDownloadUi) {
                !hideVideoDownloadUi && StreamDetector.isLargeVideoDetected(state.streams.toList())
            }

            // Top Bar: on Home shows compact Shield + Menu controls.
            // When a webpage is open, displays ONLY: [Ad-Blocker Shield] [URL Bar] [Fixed Download Icon] [3-dot Menu].
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .statusBarsPadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (state.isStartPage) Arrangement.End else Arrangement.spacedBy(8.dp)
                ) {
                    // [FIX-SHIELD-TRANSITION] Far-left Ad-Blocker Shield button toggles an animated top-left popover (rendered in root Box with TransformOrigin(0f, 0f))
                    val adBlockEnabled = AdBlock.masterEnabled
                    val activePageHost = remember(state.pageUrl, state.isStartPage) {
                        if (state.isStartPage) null else runCatching { Uri.parse(state.pageUrl).host }.getOrNull()
                    }
                    val activeSiteWhitelisted = remember(activePageHost, adBlockSheetOpen) {
                        AdBlock.isWhitelisted(activePageHost)
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (adBlockEnabled && !activeSiteWhitelisted) activeContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (adBlockEnabled && !activeSiteWhitelisted) activeAccent.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .size(34.dp)
                            .clickable { adBlockSheetOpen = !adBlockSheetOpen }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Shield,
                                contentDescription = "Ad Blocker",
                                tint = if (adBlockEnabled && !activeSiteWhitelisted) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Top URL Omnibox is ONLY shown when a webpage is open (hidden on Home start page)
                    if (!state.isStartPage) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = if (state.incognito) Color(0xFF1F1D2C) else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (omniboxFocused) BorderStroke(1.5.dp, activeAccent) else null,
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 13.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val isHttp = state.pageUrl.startsWith("http://")
                                val isHttps = state.pageUrl.startsWith("https://")
                                Icon(
                                    when {
                                        state.incognito -> Icons.Default.VisibilityOff
                                        isHttps -> Icons.Default.Lock
                                        isHttp -> Icons.Default.Warning
                                        else -> Icons.Default.Search
                                    },
                                    contentDescription = null,
                                    tint = when {
                                        state.incognito -> Color(0xFFA78BFA)
                                        isHttps -> activeAccent
                                        isHttp -> Color(0xFFEF4444)
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(17.dp)
                                )

                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                    if (address.isEmpty()) {
                                        Text(
                                            text = if (state.incognito) "Search privately or enter URL" else "Search ${searchEngine.displayName} or enter URL",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                            fontSize = 15.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = address,
                                        onValueChange = { address = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            color = if (state.incognito) Color.White else MaterialTheme.colorScheme.onSurface,
                                            fontSize = 15.sp
                                        ),
                                        cursorBrush = SolidColor(activeAccent),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                        keyboardActions = KeyboardActions(onGo = {
                                            state.open(address, userAgentProfile, searchEngine)
                                            omniboxFocused = false
                                            focus.clearFocus()
                                        }),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .onFocusChanged { omniboxFocused = it.isFocused }
                                    )
                                }

                                if (address.isNotEmpty() && omniboxFocused) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Clear",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { address = "" }
                                    )
                                } else {
                                    Icon(
                                        if (state.progress < 100) Icons.Default.Close else Icons.Default.Refresh,
                                        contentDescription = "Reload",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable {
                                                if (state.progress < 100) state.web.stopLoading() else state.web.reload()
                                            }
                                    )
                                }
                            }
                        }
                    }

                    if (hideVideoDownloadUi) {
                        Spacer(Modifier.width(6.dp))
                    } else {
                        // Fixed top-right Download icon directly next to the URL bar.
                        // Idle by default; triggers smooth vertical top-to-bottom LED glow when a >50MB video is detected.
                        ToolbarDownloadLedButton(
                            hasLargeVideo = hasLargeVideo,
                            isRescanning = state.isRescanning,
                            accentColor = activeAccent,
                            activeContainer = activeContainer,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                chooseQualityOpen = true
                            }
                        )
                    }

                    // 3-dot Overflow Menu Trigger (renders as SnaglyAnimatedTopMenu sliding smoothly from top in root Box)
                    IconButton(
                        onClick = { popupTapGuard.run { menuOpen = !menuOpen } },
                        modifier = Modifier
                            .size(34.dp)
                            .captureNormalizedAnchor { menuSettingsAnchor = it }
                    ) {
                        Icon(Icons.Default.MoreVert, "Menu", tint = MaterialTheme.colorScheme.onSurface)
                    }
                }

                // Flush 2dp top loading progress line
                if (!state.isStartPage && state.progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { state.progress / 100f },
                        modifier = Modifier.fillMaxWidth().height(2.dp),
                        color = activeAccent,
                        trackColor = Color.Transparent
                    )
                }
            }

            // Live Omnibox Suggestions + Quick Clipboard Paste (210ms ease-out open, 180ms ease-in close, respects Remove animations)
            AnimatedVisibility(
                visible = !state.isStartPage && omniboxFocused,
                enter = expandVertically(SnaglyMotion.openTween(animationsEnabled, 210)) +
                    fadeIn(SnaglyMotion.openTween(animationsEnabled, 200)),
                exit = shrinkVertically(SnaglyMotion.closeTween(animationsEnabled, 180)) +
                    fadeOut(SnaglyMotion.closeTween(animationsEnabled, 170))
            ) {
                val q = address.trim()
                val matches = (bookmarkPairs + controller.historyLog.map { it.title to it.url })
                    .distinctBy { it.second }
                    .filter { q.isEmpty() || it.first.contains(q, ignoreCase = true) || it.second.contains(q, ignoreCase = true) }
                    .take(4)

                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        if (copiedUrl != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = activeContainer,
                                border = BorderStroke(1.dp, activeAccent.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .clickable {
                                        address = copiedUrl
                                        state.open(copiedUrl, userAgentProfile, searchEngine)
                                        omniboxFocused = false
                                        focus.clearFocus()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.ContentPaste, null, tint = activeAccent, modifier = Modifier.size(18.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = "Paste & Go",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = activeAccent
                                        )
                                        Text(
                                            text = copiedUrl,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = activeAccent, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        if (q.isNotBlank()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        state.open(q, userAgentProfile, searchEngine)
                                        omniboxFocused = false
                                        focus.clearFocus()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    if ("." in q && " " !in q) Icons.Default.Public else Icons.Default.Search,
                                    null,
                                    tint = activeAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if ("." in q && " " !in q) "Open $q" else "Search ${searchEngine.displayName} for \"$q\"",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        matches.forEach { (title, url) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        state.open(url, userAgentProfile, searchEngine)
                                        omniboxFocused = false
                                        focus.clearFocus()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    Text(url, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }

            if (findMode && !state.isStartPage) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = findQuery,
                        onValueChange = {
                            findQuery = it
                            state.web.findAllAsync(it)
                        },
                        singleLine = true,
                        placeholder = { Text("Find in page...") },
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { state.web.findNext(true) }) { Text("Next") }
                    IconButton(onClick = {
                        findMode = false
                        findQuery = ""
                        state.web.clearMatches()
                    }) { Icon(Icons.Default.Close, "Close find") }
                }
            }

            // [FIX-TRANSLATE-PAGE] Floating Translate Bar allowing instant language switching or reverting to Original
            AnimatedVisibility(
                visible = state.translateBarVisible && !state.isStartPage,
                enter = fadeIn(tween(200, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(180, easing = FastOutSlowInEasing))
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.GTranslate, null, tint = activeAccent, modifier = Modifier.size(18.dp))
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Original revert chip
                                val isOriginal = state.translatedLang == null && !state.isTranslating
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isOriginal) activeContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    border = if (isOriginal) BorderStroke(1.dp, activeAccent) else null,
                                    modifier = Modifier.clickable { state.restoreOriginalPage() }
                                ) {
                                    Text(
                                        text = "Original",
                                        fontSize = 12.sp,
                                        fontWeight = if (isOriginal) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isOriginal) activeAccent else MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                SUPPORTED_TRANSLATE_LANGUAGES.forEach { lang ->
                                    val selected = state.translatedLang == lang.code
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) activeContainer else MaterialTheme.colorScheme.surfaceVariant,
                                        border = if (selected) BorderStroke(1.dp, activeAccent) else null,
                                        modifier = Modifier.clickable {
                                            onChangeTranslateLang(lang.code)
                                            state.translatePage(lang.code)
                                        }
                                    ) {
                                        Text(
                                            text = lang.label,
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) activeAccent else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            if (state.isTranslating) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = activeAccent)
                            }
                            IconButton(
                                onClick = { state.translateBarVisible = false },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(Icons.Default.Close, "Close translate bar", modifier = Modifier.size(15.dp))
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), thickness = 0.5.dp)
                    }
                }
            }

            // Blocked Off-Site Redirect Banner
            val blockedRedir = state.blockedRedirectUrl
            AnimatedVisibility(visible = blockedRedir != null && !state.isStartPage) {
                if (blockedRedir != null) {
                    val redirHost = runCatching { Uri.parse(blockedRedir).host ?: blockedRedir }.getOrDefault(blockedRedir)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(activeContainer)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Shield, null, tint = activeAccent, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Blocked redirect to $redirHost",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { state.allowRedirectOnce(blockedRedir, userAgentProfile) }) {
                            Text("Open", fontSize = 12.sp)
                        }
                        IconButton(onClick = { state.blockedRedirectUrl = null }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, "Dismiss", modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }

            // Main Viewport
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // [FIX-WEBVIEW-SCROLL] & [FIX-HOME-NAV]:
                // 1. Keep the WebView mounted inside native SwipeRefreshLayout (zero Compose drag interceptors blocking vertical scroll).
                // 2. Configure setOnChildScrollUpCallback strictly checking web.canScrollVertically(-1) so pull-to-refresh ONLY triggers at scrollY == 0.
                // 3. Render Home screen as an overlay above the preserved WebView so tapping Home never destroys the page or scroll position.
                key(state.id) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            SwipeRefreshLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                setColorSchemeColors(activeAccent.toArgb())
                                // [FIX-WEBVIEW-SCROLL] Only allow pull-to-refresh when WebView is at exact top (cannot scroll up further)
                                setOnChildScrollUpCallback { _, _ ->
                                    state.web.canScrollVertically(-1) || state.web.scrollY > 0
                                }
                                setOnRefreshListener {
                                    state.web.reload()
                                    postDelayed({ isRefreshing = false }, 700L)
                                }
                                (state.web.parent as? ViewGroup)?.removeView(state.web)
                                addView(
                                    state.web,
                                    ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        },
                        update = { swipeLayout ->
                            swipeLayout.isEnabled = !state.isStartPage
                            if (state.progress >= 100 && swipeLayout.isRefreshing) {
                                swipeLayout.isRefreshing = false
                            }
                            if (state.web.parent !== swipeLayout) {
                                (state.web.parent as? ViewGroup)?.removeView(state.web)
                                swipeLayout.removeAllViews()
                                swipeLayout.addView(
                                    state.web,
                                    ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        }
                    )
                }

                // Smooth transition shield while navigating Home -> New Webpage so no prior webpage flashes
                if (!state.isStartPage && state.awaitingFreshPageLoad) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = activeAccent,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                if (state.isStartPage) {
                    // [FIX-HOME-NAV] Home screen renders as an opaque overlay while the active WebView stays alive underneath
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        // Positions Snagly brand + Home search bar cleanly slightly above vertical center
                        Spacer(Modifier.height(64.dp))

                        // Snagly Icon + Brand Header directly above the Home URL Bar
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SnaglyLogoMark(size = 64.dp, glowAlpha = 0.28f)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (state.incognito) "Snagly Private" else "Snagly",
                                fontSize = 27.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = if (state.incognito) {
                                    "Private tab · History is not saved"
                                } else {
                                    "Fast browser with built-in ad blocker & video saver"
                                },
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }

                        // Centered-Upper Home URL / Search Bar:
                        // [Incognito Eye Toggle] | [Search Engine Picker Icon] | [Search or URL Input] | [Go]
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = if (state.incognito) Color(0xFF1F1D2C) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.2.dp,
                                if (state.incognito) Color(0xFFA78BFA).copy(alpha = 0.72f) else activeAccent.copy(alpha = 0.45f)
                            ),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Left Start: Eye Icon to toggle Incognito directly from Home bar
                                Surface(
                                    shape = CircleShape,
                                    color = if (state.incognito) Color(0xFF3B1F6E) else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            controller.toggleIncognitoOneTap()
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (state.incognito) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (state.incognito) "Exit Incognito" else "Incognito Mode",
                                            tint = if (state.incognito) Color(0xFFD8B4FE) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }

                                // Subtle vertical separator between Incognito toggle and Search Engine icon
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(22.dp)
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                                )

                                // Built-in Search Engine Icon (tap opens popup selector: Google, Bing, DuckDuckGo, Baidu, Yahoo)
                                SearchEngineBadge(
                                    engine = searchEngine,
                                    size = 30.dp,
                                    onClick = { searchEnginePickerOpen = true }
                                )

                                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                    if (homeQuery.isEmpty()) {
                                        Text(
                                            text = if (state.incognito) "Search privately (${searchEngine.displayName})" else "Search ${searchEngine.displayName} or enter URL",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                            fontSize = 15.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = homeQuery,
                                        onValueChange = { homeQuery = it },
                                        singleLine = true,
                                        textStyle = TextStyle(
                                            color = if (state.incognito) Color.White else MaterialTheme.colorScheme.onSurface,
                                            fontSize = 15.sp
                                        ),
                                        cursorBrush = SolidColor(activeAccent),
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                        keyboardActions = KeyboardActions(onGo = {
                                            if (homeQuery.isNotBlank()) {
                                                state.open(homeQuery, userAgentProfile, searchEngine)
                                                focus.clearFocus()
                                            }
                                        }),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                if (homeQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { homeQuery = "" },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Clear",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }

                                Surface(
                                    shape = CircleShape,
                                    color = activeAccent,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clickable {
                                            val target = homeQuery.trim().ifBlank { searchEngine.homeUrl }
                                            state.open(target, userAgentProfile, searchEngine)
                                            focus.clearFocus()
                                        }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.AutoMirrored.Filled.ArrowForward,
                                            contentDescription = "Go",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Quick Access Grid Only
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Quick Access",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                (portalSites.filterNot { Policy.isBlocked(it.second) } + bookmarkPairs).chunked(4).forEach { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        row.forEach { (name, site) ->
                                            QuickAccessTile(
                                                name = name,
                                                site = site,
                                                elevatedSurface = MaterialTheme.colorScheme.surfaceVariant,
                                                cardSurface = MaterialTheme.colorScheme.surface,
                                                onClick = { state.open(site, userAgentProfile, searchEngine) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                    }
                } else {

                    val errText = state.loadErrorMessage
                    if (errText != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(22.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Warning,
                                        null,
                                        tint = Color(0xFFF59E0B),
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Text(
                                        text = "Unable to load page",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = errText,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                state.goHome()
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("Home")
                                        }
                                        Button(
                                            onClick = {
                                                state.loadErrorMessage = null
                                                state.web.reload()
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Try Again")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Floating download overlay removed: video downloads are now triggered cleanly
                    // from the fixed top-right Download button next to the URL bar.
                }
            }

            // Unified 5-Slot Bottom Toolbar (Exact horizontal center Home button + in-tab navigation stack)
            SnaglyBottomToolbar(
                canGoBack = state.canNavigateBack,
                canGoForward = state.canNavigateForward,
                isHomeActive = state.isStartPage,
                tabCount = controller.tabs.size,
                downloadState = downloadState,
                hasDetectedStreams = !hideVideoDownloadUi && state.streams.isNotEmpty(),
                accentTheme = accentTheme,
                darkTheme = darkTheme,
                onBack = { state.goBack() },
                onForward = { state.goForward() },
                onHome = { state.goHome() },
                onTabs = {
                    state.captureSnapshot()
                    onSetTabSwitcherOpen(true)
                },
                onDownloads = onNavigateDownloads
            )
        }

        // [FIX-SHIELD-TRANSITION] Smooth animated Ad-Blocker popover expanding from top-left anchor (ease-out open, ease-in close, respects Remove animations)
        val activePageHostOverlay = remember(state.pageUrl, state.isStartPage) {
            if (state.isStartPage) null else runCatching { Uri.parse(state.pageUrl).host }.getOrNull()
        }
        val activeSiteWhitelistedOverlay = remember(activePageHostOverlay, adBlockSheetOpen) {
            AdBlock.isWhitelisted(activePageHostOverlay)
        }
        if (adBlockSheetOpen) {
            BackHandler(onBack = { adBlockSheetOpen = false })
        }
        AnimatedVisibility(
            visible = adBlockSheetOpen,
            enter = fadeIn(SnaglyMotion.openTween(animationsEnabled, SnaglyMotion.MENU_OPEN_MS)),
            exit = fadeOut(SnaglyMotion.closeTween(animationsEnabled, SnaglyMotion.MENU_CLOSE_MS))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable { adBlockSheetOpen = false }
            )
        }
        AnimatedVisibility(
            visible = adBlockSheetOpen,
            enter = scaleIn(
                initialScale = 0.86f,
                transformOrigin = TransformOrigin(0f, 0f),
                animationSpec = SnaglyMotion.openTween(animationsEnabled, SnaglyMotion.MENU_OPEN_MS)
            ) + fadeIn(SnaglyMotion.openTween(animationsEnabled, SnaglyMotion.MENU_OPEN_MS)),
            exit = scaleOut(
                targetScale = 0.86f,
                transformOrigin = TransformOrigin(0f, 0f),
                animationSpec = SnaglyMotion.closeTween(animationsEnabled, SnaglyMotion.MENU_CLOSE_MS)
            ) + fadeOut(SnaglyMotion.closeTween(animationsEnabled, SnaglyMotion.MENU_CLOSE_MS)),
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(top = 50.dp, start = 12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                modifier = Modifier.width(278.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(activeContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Shield, null, tint = activeAccent, modifier = Modifier.size(18.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Snagly Shield", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(
                                text = "${state.blockedOnPage} blocked · ${AdBlock.totalCompiledRuleCount()} EasyList rules",
                                fontSize = 11.sp,
                                color = activeAccent,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        SnaglySwitch(
                            checked = AdBlock.masterEnabled,
                            onCheckedChange = { enabled ->
                                AdBlock.masterEnabled = enabled
                                AdBlock.savePreferences(context)
                                if (!state.isStartPage) state.web.reload()
                            }
                        )
                    }

                    // FIX: Explicit per-site Ad Blocker ON/OFF switch + quick per-site permission reset
                    if (activePageHostOverlay != null) {
                        var siteShieldOn by remember(activePageHostOverlay, adBlockSheetOpen) {
                            mutableStateOf(!AdBlock.isWhitelisted(activePageHostOverlay))
                        }
                        val hasSitePerms = remember(activePageHostOverlay, adBlockSheetOpen, sitePermissionTick) {
                            SitePermissionStore.hasSavedPermissions(context, activePageHostOverlay)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "Ad Blocker on this site",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activePageHostOverlay.removePrefix("www."),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            SnaglySwitch(
                                checked = siteShieldOn && AdBlock.masterEnabled,
                                enabled = AdBlock.masterEnabled,
                                onCheckedChange = { wantBlocked ->
                                    val currentlyWhitelisted = AdBlock.isWhitelisted(activePageHostOverlay)
                                    val shouldWhitelist = !wantBlocked
                                    if (currentlyWhitelisted != shouldWhitelist) {
                                        AdBlock.toggleWhitelist(context, activePageHostOverlay)
                                    }
                                    siteShieldOn = wantBlocked
                                    toast(
                                        context,
                                        if (wantBlocked) "Ad Blocker ON for $activePageHostOverlay" else "Ad Blocker OFF for $activePageHostOverlay"
                                    )
                                    state.web.reload()
                                }
                            )
                        }

                        if (hasSitePerms) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                                    .snaglyClickable {
                                        SitePermissionStore.resetSite(context, activePageHostOverlay)
                                        sitePermissionTick++
                                        toast(context, "Reset permissions for ${activePageHostOverlay.removePrefix("www.")}")
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.RestartAlt, null, tint = activeAccent, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Reset permissions for this site",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = {
                            adBlockSheetOpen = false
                            onNavigateSettings(shieldSettingsAnchor)
                        },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                        modifier = Modifier
                            .align(Alignment.End)
                            .captureNormalizedAnchor { shieldSettingsAnchor = it }
                    ) {
                        Text("Full Shield Settings", fontSize = 12.sp, color = activeAccent)
                    }
                }
            }
        }

        // FIX: Top 3-dot Overflow Menu slides smoothly down from the top with a dimmed background and reverses smoothly on Back/dismiss
        val hideVideoDownloadUiMenu = state.isStartPage ||
            state.isDownloadBlockedOnPage ||
            RestrictedMediaPolicy.isBlockedPageUrl(state.pageUrl) ||
            (state.hasDrmOnlyOnPage && state.streams.isEmpty())
        SnaglyAnimatedTopMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false }
        ) {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                DropdownMenuItem(
                    text = { Text("New Tab") },
                    leadingIcon = { Icon(Icons.Default.Add, null) },
                    onClick = {
                        menuOpen = false
                        controller.openNewTab(incognito = false, profile = userAgentProfile)
                    }
                )
                DropdownMenuItem(
                    text = { Text("New Private Tab") },
                    leadingIcon = { Icon(Icons.Default.VisibilityOff, null, tint = Color(0xFFA78BFA)) },
                    onClick = {
                        menuOpen = false
                        controller.openNewTab(incognito = true, profile = userAgentProfile)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Bookmarks") },
                    leadingIcon = { Icon(Icons.Default.Star, null) },
                    onClick = {
                        menuOpen = false
                        popupTapGuard.run { bookmarksScreenOpen = true }
                    }
                )
                DropdownMenuItem(
                    text = { Text("History") },
                    leadingIcon = { Icon(Icons.Default.History, null) },
                    onClick = {
                        menuOpen = false
                        popupTapGuard.run { historyScreenOpen = true }
                    }
                )
                DropdownMenuItem(
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Dark Mode")
                            Spacer(Modifier.width(12.dp))
                            SnaglySwitch(
                                checked = darkTheme,
                                onCheckedChange = {
                                    onToggleDarkTheme()
                                }
                            )
                        }
                    },
                    leadingIcon = { Icon(Icons.Default.DarkMode, null) },
                    onClick = {
                        onToggleDarkTheme()
                    }
                )
                if (!state.isStartPage) {
                    HorizontalDivider()
                    // FIX: Hide "Find Videos" menu action on YouTube, paid streaming, Amazon Prime Video, and DRM-only pages
                    if (!hideVideoDownloadUiMenu) {
                        DropdownMenuItem(
                            text = { Text("Find Videos") },
                            leadingIcon = { Icon(Icons.Default.Movie, null, tint = activeAccent) },
                            onClick = {
                                menuOpen = false
                                state.rescanStreams(maxResolution, userAgentProfile)
                                popupTapGuard.run { chooseQualityOpen = true }
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(if (isBookmarked) "Remove Bookmark" else "Bookmark Page") },
                        leadingIcon = { Icon(if (isBookmarked) Icons.Default.Star else Icons.Default.StarBorder, null) },
                        onClick = {
                            menuOpen = false
                            val added = BookmarksStorageManager.addOrToggleBookmark(
                                context = context,
                                title = state.pageTitle,
                                url = state.pageUrl
                            )
                            bookmarkTick++
                            toast(context, if (added) "Saved to Bookmarks" else "Bookmark removed")
                        }
                    )
                    // [FIX-TRANSLATE-PAGE] Built-in Translate Page trigger inside browser menu
                    DropdownMenuItem(
                        text = { Text(if (state.translatedLang != null) "Translate Options" else "Translate Page") },
                        leadingIcon = { Icon(Icons.Default.GTranslate, null, tint = activeAccent) },
                        onClick = {
                            menuOpen = false
                            state.translatePage(defaultTranslateLang)
                        }
                    )
                    // [FIX-FONT-SIZE] Instant webpage text scaling stepper (75%..150%) right inside browser menu
                    DropdownMenuItem(
                        text = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Font Size", fontSize = 14.sp)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .snaglyClickable(pressedScale = 0.92f) {
                                                val prev = SUPPORTED_TEXT_ZOOM_STEPS.lastOrNull { it < textZoom } ?: SUPPORTED_TEXT_ZOOM_STEPS.first()
                                                onChangeTextZoom(prev)
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("−", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        }
                                    }
                                    Text(
                                        text = "${textZoom}%",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = activeAccent,
                                        modifier = Modifier.width(38.dp),
                                        textAlign = TextAlign.Center
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .snaglyClickable(pressedScale = 0.92f) {
                                                val next = SUPPORTED_TEXT_ZOOM_STEPS.firstOrNull { it > textZoom } ?: SUPPORTED_TEXT_ZOOM_STEPS.last()
                                                onChangeTextZoom(next)
                                            }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("+", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        }
                                    }
                                }
                            }
                        },
                        leadingIcon = { Icon(Icons.Default.FormatSize, null) },
                        onClick = { onChangeTextZoom(100) }
                    )
                    DropdownMenuItem(
                        text = { Text(if (state.desktopMode) "Mobile Site" else "Desktop Site") },
                        leadingIcon = { Icon(Icons.Default.DesktopWindows, null) },
                        onClick = { menuOpen = false; state.toggleDesktop(userAgentProfile) }
                    )
                    DropdownMenuItem(
                        text = { Text(if (state.forceDarkPages) "Light Web Pages" else "Dark Web Pages") },
                        leadingIcon = { Icon(Icons.Default.DarkMode, null) },
                        onClick = { menuOpen = false; state.toggleForceDark() }
                    )
                    DropdownMenuItem(
                        text = { Text(if (state.readerApplied) "Exit Reader View" else "Reader View") },
                        leadingIcon = { Icon(Icons.Default.ChromeReaderMode, null) },
                        onClick = { menuOpen = false; state.applyReaderMode() }
                    )
                    DropdownMenuItem(
                        text = { Text("Find in Page") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        onClick = { menuOpen = false; findMode = !findMode }
                    )
                    DropdownMenuItem(
                        text = { Text("Share Link") },
                        leadingIcon = { Icon(Icons.Default.Share, null) },
                        onClick = {
                            menuOpen = false
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, state.pageUrl)
                            }
                            context.startActivity(Intent.createChooser(send, "Share link"))
                        }
                    )
                }
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Search Engine (${searchEngine.displayName})") },
                    leadingIcon = { Icon(Icons.Default.Search, null) },
                    onClick = {
                        menuOpen = false
                        popupTapGuard.run { searchEnginePickerOpen = true }
                    }
                )
                DropdownMenuItem(
                    text = { Text("Settings") },
                    leadingIcon = { Icon(Icons.Default.Settings, null) },
                    modifier = Modifier.captureNormalizedAnchor { menuSettingsAnchor = it },
                    onClick = {
                        menuOpen = false
                        onNavigateSettings(menuSettingsAnchor)
                    }
                )
            }
        }

        // [FIX-UI-TRANSITIONS] Full-Screen Open Tabs Manager Overlay with dimmed backdrop, 260ms ease-out open, 220ms ease-in close, Back/swipe reverse animation
        SnaglyAnimatedSidePanel(
            visible = tabSwitcherOpen,
            onDismiss = { onSetTabSwitcherOpen(false) }
        ) {
            FullScreenTabsManager(
                controller = controller,
                accentTheme = accentTheme,
                darkTheme = darkTheme,
                userAgentProfile = userAgentProfile,
                onDismiss = { onSetTabSwitcherOpen(false) }
            )
        }

        // [FIX-UI-TRANSITIONS] & [FIX-BOOKMARKS-FOLDERS] Full-Screen Bookmarks Manager with dimmed backdrop, ease-out open, ease-in close, Back/swipe reverse animation
        SnaglyAnimatedSidePanel(
            visible = bookmarksScreenOpen,
            onDismiss = { bookmarksScreenOpen = false }
        ) {
            FullScreenBookmarksScreen(
                settingsManager = settingsManager,
                bookmarks = allBookmarks,
                folders = remember(bookmarkTick) { BookmarksStorageManager.getFolders(context) },
                currentPageUrl = if (!state.isStartPage) state.pageUrl else null,
                currentPageTitle = state.pageTitle,
                isCurrentBookmarked = isBookmarked,
                vaultPinLength = vaultPinLength,
                biometricEnabled = biometricEnabled,
                recoveryQuestion = recoveryQuestion,
                accentColor = activeAccent,
                onAddCurrentBookmark = { targetFolder, isPriv ->
                    if (!state.isStartPage && state.pageUrl.isNotBlank()) {
                        BookmarksStorageManager.addOrToggleBookmark(
                            context = context,
                            title = state.pageTitle,
                            url = state.pageUrl,
                            folder = targetFolder,
                            isPrivate = isPriv
                        )
                        bookmarkTick++
                    }
                },
                onCreateFolder = { folderName ->
                    if (BookmarksStorageManager.createFolder(context, folderName)) {
                        bookmarkTick++
                        toast(context, "Folder \"$folderName\" created")
                    } else {
                        toast(context, "Folder already exists or name is invalid")
                    }
                },
                onEditBookmark = { id, newTitle, newUrl ->
                    BookmarksStorageManager.updateBookmark(context, id, newTitle, newUrl)
                    bookmarkTick++
                },
                onMoveBookmarks = { ids, targetFolder, toPrivateVault ->
                    BookmarksStorageManager.moveBookmarks(context, ids, targetFolder, toPrivateVault)
                    bookmarkTick++
                    toast(context, if (toPrivateVault) "Moved to Private Vault" else "Moved to $targetFolder")
                },
                onDeleteBookmarks = { ids ->
                    BookmarksStorageManager.deleteBookmarks(context, ids)
                    bookmarkTick++
                },
                onClearAllBookmarks = {
                    BookmarksStorageManager.clearAllBookmarks(context, includePrivateVault = true)
                    bookmarkTick++
                    toast(context, "All bookmarks deleted")
                },
                onOpenUrl = { url ->
                    bookmarksScreenOpen = false
                    state.open(url, userAgentProfile, searchEngine)
                },
                onDismiss = { bookmarksScreenOpen = false }
            )
        }

        // [FIX-UI-TRANSITIONS] Full-Screen History View with dimmed backdrop, ease-out open, ease-in close, Back/swipe reverse animation
        SnaglyAnimatedSidePanel(
            visible = historyScreenOpen,
            onDismiss = { historyScreenOpen = false }
        ) {
            FullScreenHistoryScreen(
                history = controller.historyLog,
                accentColor = activeAccent,
                onOpenUrl = { url ->
                    historyScreenOpen = false
                    state.open(url, userAgentProfile, searchEngine)
                },
                onRemoveEntry = { visit ->
                    controller.historyLog.remove(visit)
                },
                onClearAll = {
                    controller.historyLog.clear()
                },
                onDismiss = { historyScreenOpen = false }
            )
        }
    }

    // Search Engine Popup Selector Dialog (Google, Bing, DuckDuckGo, Baidu, Yahoo)
    if (searchEnginePickerOpen) {
        SearchEnginePickerDialog(
            currentEngine = searchEngine,
            accentColor = activeAccent,
            onSelect = { selected ->
                searchEnginePickerOpen = false
                onSelectSearchEngine(selected)
                toast(context, "Search engine set to ${selected.displayName}")
            },
            onDismiss = { searchEnginePickerOpen = false }
        )
    }

    // OAuth / Payment Auth Modal Window (only shown for genuine auth/SSO dialogs; smooth scale+fade open & reverse close)
    state.popupWindowWebView?.let { popupWeb ->
        val modalHost = remember(popupWeb.url) {
            runCatching { Uri.parse(popupWeb.url.orEmpty()).host?.removePrefix("www.") }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: "Sign in"
        }
        SnaglyAnimatedDialog(
            onDismissRequest = {
                state.popupWindowWebView = null
                runCatching { popupWeb.destroy() }
            },
            fullScreen = true
        ) { dismissPopup ->
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Lock, null, tint = activeAccent, modifier = Modifier.size(16.dp))
                            Text(modalHost, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = dismissPopup) {
                            Icon(Icons.Default.Close, "Close window")
                        }
                    }
                    AndroidView(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        factory = {
                            (popupWeb.parent as? ViewGroup)?.removeView(popupWeb)
                            popupWeb
                        }
                    )
                }
            }
        }
    }



    // Video Chooser Bottom Sheet (never shown on YouTube, paid streaming, Amazon Prime Video, or DRM-only pages)
    if (chooseQualityOpen && !state.isStartPage && !state.isDownloadBlockedOnPage && !RestrictedMediaPolicy.isBlockedPageUrl(state.pageUrl)) {
        SnaglyAnimatedBottomSheetDialog(
            onDismissRequest = {
                chooseQualityOpen = false
                state.cancelActiveScan()
            },
            containerColor = MaterialTheme.colorScheme.surface
        ) { _ ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 26.dp)
                    .animateContentSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Videos on this page", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            text = "Choose a video to watch or save",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            state.rescanStreams(maxResolution, userAgentProfile)
                        },
                        enabled = !state.isRescanning && !state.isStartPage,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        if (state.isRescanning) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Find Videos", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                if (state.isRescanning) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.size(12.dp))
                        Text("Checking for videos...", fontSize = 15.sp)
                    }
                } else if (state.streams.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "No videos found yet. Play the video first or check again.",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { state.rescanStreams(maxResolution, userAgentProfile) },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Find Videos", fontSize = 14.sp)
                        }
                    }
                } else {
                    // FIX: Partition detected streams into Main videos vs collapsed "Other videos" (trailers/previews/loops/secondary) and never fabricate fake 17.2 MB sizes
                    val partitioned = remember(state.streams.toList(), state.pageUrl, sortBiggestFirst) {
                        StreamDetector.partitionMainAndOther(
                            items = state.streams.toList(),
                            pageUrl = state.pageUrl,
                            sortBiggestFirst = sortBiggestFirst
                        )
                    }
                    val mainVideos = partitioned.first
                    val otherVideos = partitioned.second
                    val allPlayable = remember(mainVideos, otherVideos) { mainVideos + otherVideos }
                    var otherVideosExpanded by remember(state.pageUrl, chooseQualityOpen) { mutableStateOf(false) }

                    @Composable
                    fun StreamOptionRow(st: DetectedStream) {
                        val knownSize = StreamDetector.estimatedKnownSizeBytes(st)
                        val sizeTxt = if (knownSize > 0L) formatHumanBytes(knownSize) else ""
                        val durTxt = st.durationSec?.takeIf { it > 0.0 }?.let { sec ->
                            val totalSec = sec.toLong()
                            val m = totalSec / 60L
                            val s = totalSec % 60L
                            String.format(Locale.US, "%d:%02d", m, s)
                        }.orEmpty()
                        val subtitle = buildString {
                            if (sizeTxt.isNotEmpty()) {
                                append(sizeTxt)
                                append(" · ")
                            }
                            if (durTxt.isNotEmpty()) {
                                append(durTxt)
                                append(" · ")
                            }
                            append(if (st.isAudio) "Audio · ${audioFormat.uppercase()}" else st.format)
                            if (st.isMainPlayer) {
                                append(" · Main player")
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    if (st.isAudio) Icons.Default.MusicNote else Icons.Default.Movie,
                                    null,
                                    tint = activeAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(st.label, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(
                                    onClick = {
                                        chooseQualityOpen = false
                                        val playlist = allPlayable.map { item ->
                                            PlayerLaunchRequest(
                                                title = sanitizeMediaTitle(state.pageTitle),
                                                uriString = item.url,
                                                webSubtitles = state.subtitles.toList(),
                                                referer = state.pageUrl,
                                                userAgent = state.currentUa()
                                            )
                                        }
                                        val clickedIdx = allPlayable.indexOf(st).coerceAtLeast(0)
                                        onPlayStream(playlist, clickedIdx)
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, "Play", tint = MaterialTheme.colorScheme.onSurface)
                                }
                                Button(
                                    onClick = {
                                        chooseQualityOpen = false
                                        pendingDownloadRequest = PendingDownloadRequest(
                                            streamUrl = st.url,
                                            height = st.downloadHeight,
                                            title = state.web.title,
                                            agent = state.currentUa(),
                                            referer = state.pageUrl,
                                            knownSize = st.sizeBytes ?: 0L,
                                            audioUrl = st.audioUrl,
                                            mediaList = allPlayable.joinToString("\n") { it.url },
                                            defaultPrivate = state.incognito
                                        )
                                    },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Save", fontSize = 13.sp)
                                }
                            }
                        }
                    }

                    if (mainVideos.isEmpty() && otherVideos.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "No videos found yet. Play the video first or check again.",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { state.rescanStreams(maxResolution, userAgentProfile) },
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Find Videos", fontSize = 14.sp)
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.height(310.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (mainVideos.isEmpty()) {
                                item(key = "no_main_hint") {
                                    Text(
                                        text = "No main player video detected yet. Check Other videos below or play the video first.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                }
                            } else {
                                items(mainVideos, key = { "main_${it.url}_${it.height}" }) { st ->
                                    StreamOptionRow(st)
                                }
                            }

                            if (otherVideos.isNotEmpty()) {
                                item(key = "other_videos_toggle") {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 4.dp)
                                            .clickable { otherVideosExpanded = !otherVideosExpanded }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    text = "Other videos (${otherVideos.size})",
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "Previews, background loops, or secondary players",
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Icon(
                                                imageVector = if (otherVideosExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                                contentDescription = if (otherVideosExpanded) "Collapse" else "Expand",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                if (otherVideosExpanded) {
                                    items(otherVideos, key = { "other_${it.url}_${it.height}" }) { st ->
                                        StreamOptionRow(st)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDownloadRequest?.let { pendingReq ->
        DownloadSaveLocationSheet(
            request = pendingReq,
            accentColor = activeAccent,
            activeContainer = activeContainer,
            onDismiss = { pendingDownloadRequest = null },
            onConfirmDownload = { isPriv, chosenFolder ->
                pendingDownloadRequest = null
                enqueue(
                    context = context,
                    url = pendingReq.streamUrl,
                    height = pendingReq.height,
                    fastAria = fastAria,
                    media = pendingReq.mediaList,
                    title = pendingReq.title,
                    agent = pendingReq.agent,
                    referer = pendingReq.referer,
                    knownSize = pendingReq.knownSize,
                    audioUrl = pendingReq.audioUrl,
                    folder = chosenFolder,
                    audioFormat = audioFormat,
                    isPrivate = isPriv
                )
                onNavigateDownloads()
            }
        )
    }

    // [FIX-LINK-CTX-MENU] Link Long-Press Context Menu Popup (exact 5 options in required order)
    state.longPressedLink?.let { link ->
        LaunchedEffect(link.url) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        LinkLongPressContextMenuDialog(
            link = link,
            accentColor = activeAccent,
            onDismiss = { state.longPressedLink = null },
            onOpenInNewTab = {
                // [FIX-LINK-CTX-MENU] Option 1: Creates new tab AND immediately switches active view to it
                state.longPressedLink = null
                controller.openNewTab(incognito = false, url = link.url, profile = userAgentProfile, searchEngine = searchEngine)
            },
            onOpenInBackground = {
                // [FIX-LINK-CTX-MENU] Option 2: Opens silently in background tab without leaving current page
                state.longPressedLink = null
                controller.openInBackgroundTab(link.url, userAgentProfile, searchEngine)
                toast(context, "Opened in background")
            },
            onOpenInIncognitoTab = {
                // [FIX-LINK-CTX-MENU] Option 3: Opens isolated incognito tab and switches to it
                state.longPressedLink = null
                controller.openNewTab(incognito = true, url = link.url, profile = userAgentProfile, searchEngine = searchEngine)
            },
            onCopyLinkAddress = {
                state.longPressedLink = null
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Link", link.url))
                toast(context, "Link copied")
            },
            onShareLink = {
                state.longPressedLink = null
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, link.url)
                    if (!link.title.isNullOrBlank()) {
                        putExtra(Intent.EXTRA_SUBJECT, link.title)
                    }
                }
                runCatching {
                    context.startActivity(Intent.createChooser(sendIntent, "Share link"))
                }.onFailure {
                    toast(context, "Unable to open share sheet")
                }
            }
        )
    }

    // FIX: Unconditional coroutine scope so image Save/Share/blob-open tasks finish cleanly after the bottom sheet dismisses
    val imageActionScope = rememberCoroutineScope()

    // FIX: Webpage image long-press bottom sheet (IMAGE_TYPE and SRC_IMAGE_ANCHOR_TYPE, including data: and blob: images)
    state.longPressedImage?.let { image ->
        LaunchedEffect(image.imageUrl, image.linkUrl) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        ImageLongPressBottomSheet(
            image = image,
            accentColor = activeAccent,
            onDismiss = { state.longPressedImage = null },
            onOpenImageInNewTab = {
                // Option 1: Open image in new tab and switch to it (resolves blob: inside originating tab first)
                val target = image
                val sourceTab = state
                state.longPressedImage = null
                if (target.imageUrl.startsWith("blob:", ignoreCase = true)) {
                    imageActionScope.launch {
                        val dataUrl = sourceTab.resolveBlobToDataUrl(target.imageUrl)
                        if (!dataUrl.isNullOrBlank()) {
                            controller.openImageInNewTab(
                                imageUrl = dataUrl,
                                referer = target.pageReferer,
                                incognito = sourceTab.incognito,
                                profile = userAgentProfile
                            )
                        } else {
                            toast(context, "Unable to open blob image")
                        }
                    }
                } else {
                    controller.openImageInNewTab(
                        imageUrl = target.imageUrl,
                        referer = target.pageReferer,
                        incognito = sourceTab.incognito,
                        profile = userAgentProfile
                    )
                }
            },
            onOpenImageInBackgroundTab = {
                // Option 2: Open image silently in background tab while staying on current page
                val target = image
                val sourceTab = state
                state.longPressedImage = null
                if (target.imageUrl.startsWith("blob:", ignoreCase = true)) {
                    imageActionScope.launch {
                        val dataUrl = sourceTab.resolveBlobToDataUrl(target.imageUrl)
                        if (!dataUrl.isNullOrBlank()) {
                            controller.openImageInBackgroundTab(
                                imageUrl = dataUrl,
                                referer = target.pageReferer,
                                incognito = sourceTab.incognito,
                                profile = userAgentProfile
                            )
                            toast(context, "Opened in background")
                        } else {
                            toast(context, "Unable to open blob image")
                        }
                    }
                } else {
                    controller.openImageInBackgroundTab(
                        imageUrl = target.imageUrl,
                        referer = target.pageReferer,
                        incognito = sourceTab.incognito,
                        profile = userAgentProfile
                    )
                    toast(context, "Opened in background")
                }
            },
            onSaveImage = {
                // Option 3: Download/decode image with cookies & referer, save to Pictures/Snagly, show "Image saved" toast
                val target = image
                val sourceTab = state
                state.longPressedImage = null
                imageActionScope.launch {
                    val payload = WebImageHelper.resolvePayload(sourceTab, target)
                    val saved = if (payload != null) {
                        WebImageHelper.saveImageToPicturesSnagly(context, payload)
                    } else {
                        false
                    }
                    toast(context, if (saved) "Image saved" else "Failed to save image")
                }
            },
            onShareImage = {
                // Option 4: Download/decode image and share the actual file through FileProvider (never the URL)
                val target = image
                val sourceTab = state
                state.longPressedImage = null
                imageActionScope.launch {
                    val payload = WebImageHelper.resolvePayload(sourceTab, target)
                    val shareUri = if (payload != null) {
                        WebImageHelper.prepareShareFileUri(context, payload)
                    } else {
                        null
                    }
                    if (payload != null && shareUri != null) {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = payload.mimeType
                            putExtra(Intent.EXTRA_STREAM, shareUri)
                            clipData = ClipData.newRawUri(payload.fileName, shareUri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        val chooser = Intent.createChooser(sendIntent, "Share image").apply {
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching {
                            context.startActivity(chooser)
                        }.onFailure {
                            toast(context, "Unable to open share sheet")
                        }
                    } else {
                        toast(context, "Failed to prepare image for sharing")
                    }
                }
            },
            onOpenLinkInNewTab = { linkUrl ->
                state.longPressedImage = null
                controller.openNewTab(incognito = false, url = linkUrl, profile = userAgentProfile, searchEngine = searchEngine)
            },
            onOpenLinkInBackground = { linkUrl ->
                state.longPressedImage = null
                controller.openInBackgroundTab(linkUrl, userAgentProfile, searchEngine)
                toast(context, "Opened in background")
            },
            onOpenLinkInIncognitoTab = { linkUrl ->
                state.longPressedImage = null
                controller.openNewTab(incognito = true, url = linkUrl, profile = userAgentProfile, searchEngine = searchEngine)
            },
            onCopyLinkAddress = { linkUrl ->
                state.longPressedImage = null
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Link", linkUrl))
                toast(context, "Link copied")
            },
            onShareLink = { linkUrl ->
                val linkTitle = image.title
                state.longPressedImage = null
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, linkUrl)
                    if (!linkTitle.isNullOrBlank()) {
                        putExtra(Intent.EXTRA_SUBJECT, linkTitle)
                    }
                }
                runCatching {
                    context.startActivity(Intent.createChooser(sendIntent, "Share link"))
                }.onFailure {
                    toast(context, "Unable to open share sheet")
                }
            }
        )
    }

    // FIX: Show per-site Location Allow/Block popup FIRST; request foreground Android runtime location permission ONLY if user taps Allow
    val geoPrompt = state.pendingGeolocationPrompt
    if (geoPrompt != null) {
        val displayOrigin = remember(geoPrompt.origin) {
            SitePermissionStore.normalizeOrigin(geoPrompt.origin).ifBlank { geoPrompt.origin }
        }
        SnaglyAlertDialog(
            onDismissRequest = { state.resolveGeolocationPrompt(allow = false, remember = false) },
            icon = { Icon(Icons.Default.LocationOn, null, tint = activeAccent) },
            title = { Text("Location Access", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Allow $displayOrigin to access your location while using Snagly?",
                        fontSize = 14.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { geolocationRememberChoice = !geolocationRememberChoice }
                    ) {
                        Checkbox(
                            checked = geolocationRememberChoice,
                            onCheckedChange = { geolocationRememberChoice = it }
                        )
                        Text("Remember this decision", fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val fineGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        val coarseGranted = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                        if (fineGranted || coarseGranted) {
                            state.resolveGeolocationPrompt(allow = true, remember = geolocationRememberChoice)
                            sitePermissionTick++
                        } else {
                            pendingGeoRememberAfterOs = geolocationRememberChoice
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        }
                    }
                ) {
                    Text("Allow")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        state.resolveGeolocationPrompt(allow = false, remember = geolocationRememberChoice)
                        sitePermissionTick++
                    }
                ) {
                    Text("Block")
                }
            }
        )
    }

    // FIX: Show per-site Camera / Microphone Allow/Block popup FIRST; request Android runtime permissions ONLY if user taps Allow
    val webPermPrompt = state.pendingWebPermissionPrompt
    if (webPermPrompt != null) {
        val displayOrigin = remember(webPermPrompt.origin) {
            SitePermissionStore.normalizeOrigin(webPermPrompt.origin).ifBlank { webPermPrompt.origin }
        }
        val requestedLabel = when {
            webPermPrompt.asksCamera && webPermPrompt.asksMic -> "camera and microphone"
            webPermPrompt.asksCamera -> "camera"
            else -> "microphone"
        }
        SnaglyAlertDialog(
            onDismissRequest = { state.resolveWebPermissionPrompt(allow = false, remember = false) },
            icon = {
                Icon(
                    if (webPermPrompt.asksCamera) Icons.Default.Videocam else Icons.Default.Mic,
                    null,
                    tint = activeAccent
                )
            },
            title = {
                Text(
                    text = when {
                        webPermPrompt.asksCamera && webPermPrompt.asksMic -> "Camera & Microphone"
                        webPermPrompt.asksCamera -> "Camera Access"
                        else -> "Microphone Access"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Allow $displayOrigin to use your $requestedLabel?",
                        fontSize = 14.sp
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { webPermRememberChoice = !webPermRememberChoice }
                    ) {
                        Checkbox(
                            checked = webPermRememberChoice,
                            onCheckedChange = { webPermRememberChoice = it }
                        )
                        Text("Remember this decision", fontSize = 13.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val missing = mutableListOf<String>()
                        if (webPermPrompt.asksCamera &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED
                        ) {
                            missing.add(Manifest.permission.CAMERA)
                        }
                        if (webPermPrompt.asksMic &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED
                        ) {
                            missing.add(Manifest.permission.RECORD_AUDIO)
                        }
                        if (missing.isEmpty()) {
                            state.resolveWebPermissionPrompt(allow = true, remember = webPermRememberChoice)
                            sitePermissionTick++
                        } else {
                            pendingWebPermRememberAfterOs = webPermRememberChoice
                            webMediaPermissionLauncher.launch(missing.toTypedArray())
                        }
                    }
                ) {
                    Text("Allow")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        state.resolveWebPermissionPrompt(allow = false, remember = webPermRememberChoice)
                        sitePermissionTick++
                    }
                ) {
                    Text("Block")
                }
            }
        )
    }

    // FIX: Play-compliant <input type="file"> upload chooser offering camera, video, audio, Photo Picker, or Document Picker based on page acceptTypes (ZERO READ_MEDIA_* permissions)
    val fileReq = state.pendingFileChooserRequest
    if (fileReq != null) {
        val acceptsAll = fileReq.acceptTypes.any { it == "*/*" }
        val acceptsImages = acceptsAll || fileReq.acceptTypes.any { it.startsWith("image/", ignoreCase = true) }
        val acceptsVideo = acceptsAll || fileReq.acceptTypes.any { it.startsWith("video/", ignoreCase = true) }
        val acceptsAudio = acceptsAll || fileReq.acceptTypes.any { it.startsWith("audio/", ignoreCase = true) }

        SnaglyAnimatedBottomSheetDialog(
            onDismissRequest = { state.cancelPendingFileChooser() },
            containerColor = MaterialTheme.colorScheme.surface
        ) { _ ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (fileReq.captureEnabled) "Capture or choose file" else "Choose file to upload",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
                Text(
                    text = "Uses Android system pickers — no full storage access needed",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))

                @Composable
                fun ChooserOption(
                    icon: androidx.compose.ui.graphics.vector.ImageVector,
                    title: String,
                    subtitle: String,
                    onClick: () -> Unit
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onClick)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(icon, null, tint = activeAccent, modifier = Modifier.size(22.dp))
                            Column(Modifier.weight(1f)) {
                                Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                if (acceptsImages) {
                    ChooserOption(
                        icon = Icons.Default.CameraAlt,
                        title = "Take Photo",
                        subtitle = "Capture a new image with Camera"
                    ) {
                        val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (hasCam) {
                            launchChooserCapture("PHOTO")
                        } else {
                            pendingCaptureAction = "PHOTO"
                            chooserCapturePermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }
                }

                if (acceptsVideo) {
                    ChooserOption(
                        icon = Icons.Default.Videocam,
                        title = "Record Video",
                        subtitle = "Capture a new video with Camera"
                    ) {
                        val hasCam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                        if (hasCam) {
                            launchChooserCapture("VIDEO")
                        } else {
                            pendingCaptureAction = "VIDEO"
                            chooserCapturePermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    }
                }

                if (acceptsAudio) {
                    ChooserOption(
                        icon = Icons.Default.Mic,
                        title = "Record Audio",
                        subtitle = "Record sound clip using device recorder"
                    ) {
                        val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (hasMic) {
                            launchChooserCapture("AUDIO")
                        } else {
                            pendingCaptureAction = "AUDIO"
                            chooserCapturePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                }

                if (acceptsImages || acceptsVideo) {
                    ChooserOption(
                        icon = Icons.Default.PhotoLibrary,
                        title = when {
                            acceptsImages && acceptsVideo -> "Choose Photos or Videos"
                            acceptsVideo -> "Choose Videos"
                            else -> "Choose Photos"
                        },
                        subtitle = "Open Android Photo Picker"
                    ) {
                        launchVisualMediaPicker(fileReq)
                    }
                }

                ChooserOption(
                    icon = Icons.Default.AttachFile,
                    title = "Browse Files",
                    subtitle = "Open Android Document Picker"
                ) {
                    launchDocumentPicker(fileReq)
                }
            }
        }
    }
}

/**
 * Fixed top-right Download icon button directly next to the URL bar.
 * Remains calm/idle by default and triggers a smooth vertical top-to-bottom LED-style glowing pulse
 * whenever a video larger than 50 MB is detected on the current webpage.
 */
@Composable
fun ToolbarDownloadLedButton(
    hasLargeVideo: Boolean,
    isRescanning: Boolean,
    accentColor: Color,
    activeContainer: Color,
    onClick: () -> Unit
) {
    val ledTransition = rememberInfiniteTransition(label = "toolbarDownloadLed")
    val verticalSweep by ledTransition.animateFloat(
        initialValue = -0.45f,
        targetValue = 1.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1550, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ledVerticalSweep"
    )
    val glowPulse by ledTransition.animateFloat(
        initialValue = 0.42f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ledGlowPulse"
    )

    // Unified Snagly.video Royal Blue LED accent (#2563EB / #3B82F6 / #93C5FD)
    val ledPrimary = Color(0xFF3B82F6)
    val ledHighlight = Color(0xFFDBEAFE)

    Box(
        modifier = Modifier.size(36.dp),
        contentAlignment = Alignment.Center
    ) {
        // Soft ambient LED halo only when a >50MB video is detected
        if (hasLargeVideo) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val h = size.height
                val sweepCenterY = h * verticalSweep.coerceIn(0f, 1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            ledPrimary.copy(alpha = 0.44f * glowPulse),
                            accentColor.copy(alpha = 0.22f * glowPulse),
                            Color.Transparent
                        ),
                        center = Offset(size.width / 2f, sweepCenterY),
                        radius = size.minDimension * 0.68f
                    )
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (hasLargeVideo) activeContainer else MaterialTheme.colorScheme.surfaceVariant,
            border = if (hasLargeVideo) {
                BorderStroke(
                    width = 1.3.dp,
                    brush = Brush.verticalGradient(
                        (verticalSweep - 0.35f).coerceIn(0f, 1f) to accentColor.copy(alpha = 0.35f),
                        verticalSweep.coerceIn(0f, 1f) to ledHighlight.copy(alpha = 0.95f * glowPulse),
                        (verticalSweep + 0.35f).coerceIn(0f, 1f) to ledPrimary.copy(alpha = 0.45f)
                    )
                )
            } else {
                null
            },
            modifier = Modifier
                .size(34.dp)
                .snaglyClickable(pressedScale = 0.94f, guardDoubleTap = true, onClick = onClick)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isRescanning && !hasLargeVideo) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = accentColor
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Download,
                        contentDescription = if (hasLargeVideo) "Large Video Ready to Download" else "Download Videos",
                        tint = if (hasLargeVideo) ledPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(19.dp)
                            .then(
                                if (hasLargeVideo) {
                                    Modifier
                                        .graphicsLayer {
                                            compositingStrategy = CompositingStrategy.Offscreen
                                        }
                                        .drawWithContent {
                                            drawContent()
                                            val h = size.height
                                            val bandHalf = h * 0.48f
                                            val centerY = h * verticalSweep
                                            drawRect(
                                                brush = Brush.verticalGradient(
                                                    colors = listOf(
                                                        accentColor.copy(alpha = 0.85f),
                                                        ledPrimary,
                                                        ledHighlight,
                                                        ledPrimary,
                                                        accentColor.copy(alpha = 0.85f)
                                                    ),
                                                    startY = centerY - bandHalf,
                                                    endY = centerY + bandHalf
                                                ),
                                                blendMode = BlendMode.SrcAtop
                                            )
                                        }
                                } else {
                                    Modifier
                                }
                            )
                    )
                }
            }
        }
    }
}

// [FIX-LINK-CTX-MENU] Exact 5-option Link Long-Press Context Menu with smooth scale + fade entrance
@Composable
fun LinkLongPressContextMenuDialog(
    link: LongPressLinkState,
    accentColor: Color,
    onDismiss: () -> Unit,
    onOpenInNewTab: () -> Unit,
    onOpenInBackground: () -> Unit,
    onOpenInIncognitoTab: () -> Unit,
    onCopyLinkAddress: () -> Unit,
    onShareLink: () -> Unit
) {
    SnaglyAlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (!link.title.isNullOrBlank()) {
                    Text(
                        text = link.title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = link.url,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // 1. Open in new tab (switches immediately)
                LinkContextOptionRow(
                    icon = Icons.Default.OpenInNew,
                    label = "Open in new tab",
                    tint = accentColor,
                    onClick = onOpenInNewTab
                )
                // 2. Open in background (stays on current page + toast)
                LinkContextOptionRow(
                    icon = Icons.Default.Tab,
                    label = "Open in background",
                    tint = accentColor,
                    onClick = onOpenInBackground
                )
                // 3. Open in incognito tab
                LinkContextOptionRow(
                    icon = Icons.Default.VisibilityOff,
                    label = "Open in incognito tab",
                    tint = Color(0xFFA78BFA),
                    onClick = onOpenInIncognitoTab
                )
                // 4. Copy link address
                LinkContextOptionRow(
                    icon = Icons.Default.ContentCopy,
                    label = "Copy link address",
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = onCopyLinkAddress
                )
                // 5. Share link
                LinkContextOptionRow(
                    icon = Icons.Default.Share,
                    label = "Share link",
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = onShareLink
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun LinkContextOptionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .snaglyClickable(pressedScale = 0.97f, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

// FIX: Material 3 ModalBottomSheet for long-pressed webpage images (IMAGE_TYPE and SRC_IMAGE_ANCHOR_TYPE)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageLongPressBottomSheet(
    image: LongPressImageState,
    accentColor: Color,
    onDismiss: () -> Unit,
    onOpenImageInNewTab: () -> Unit,
    onOpenImageInBackgroundTab: () -> Unit,
    onSaveImage: () -> Unit,
    onShareImage: () -> Unit,
    onOpenLinkInNewTab: (String) -> Unit,
    onOpenLinkInBackground: (String) -> Unit,
    onOpenLinkInIncognitoTab: (String) -> Unit,
    onCopyLinkAddress: (String) -> Unit,
    onShareLink: (String) -> Unit
) {
    val context = LocalContext.current
    val isHttpPreview = remember(image.imageUrl) {
        image.imageUrl.startsWith("http://", ignoreCase = true) ||
            image.imageUrl.startsWith("https://", ignoreCase = true)
    }
    val headerTitle = remember(image.imageUrl, image.title) {
        deriveImageDisplayTitle(image.imageUrl, image.title)
    }
    val headerSubtitle = remember(image.imageUrl) {
        displayImageSubtitle(image.imageUrl)
    }

    SnaglyAnimatedBottomSheetDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // Preview header (thumbnail + title + source URL)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (isHttpPreview) {
                        SubcomposeAsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(image.imageUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = headerTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            error = {
                                Icon(
                                    imageVector = Icons.Default.Photo,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Photo,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = headerTitle,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = headerSubtitle,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            // 1. Open image in new tab (switch to it)
            LinkContextOptionRow(
                icon = Icons.Default.OpenInNew,
                label = "Open image in new tab",
                tint = accentColor,
                onClick = onOpenImageInNewTab
            )
            // 2. Open image in background tab (stay on current page)
            LinkContextOptionRow(
                icon = Icons.Default.Tab,
                label = "Open image in background tab",
                tint = accentColor,
                onClick = onOpenImageInBackgroundTab
            )
            // 3. Save image (Pictures/Snagly)
            LinkContextOptionRow(
                icon = Icons.Default.Download,
                label = "Save image",
                tint = accentColor,
                onClick = onSaveImage
            )
            // 4. Share image (actual file via FileProvider)
            LinkContextOptionRow(
                icon = Icons.Default.Share,
                label = "Share image",
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = onShareImage
            )

            // Linked image actions (shown when SRC_IMAGE_ANCHOR_TYPE also has an anchor href)
            val linkUrl = image.linkUrl
            if (!linkUrl.isNullOrBlank()) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "LINK",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = linkUrl,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                LinkContextOptionRow(
                    icon = Icons.Default.OpenInNew,
                    label = "Open link in new tab",
                    tint = accentColor,
                    onClick = { onOpenLinkInNewTab(linkUrl) }
                )
                LinkContextOptionRow(
                    icon = Icons.Default.Tab,
                    label = "Open link in background",
                    tint = accentColor,
                    onClick = { onOpenLinkInBackground(linkUrl) }
                )
                LinkContextOptionRow(
                    icon = Icons.Default.VisibilityOff,
                    label = "Open link in incognito tab",
                    tint = Color(0xFFA78BFA),
                    onClick = { onOpenLinkInIncognitoTab(linkUrl) }
                )
                LinkContextOptionRow(
                    icon = Icons.Default.ContentCopy,
                    label = "Copy link address",
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = { onCopyLinkAddress(linkUrl) }
                )
                LinkContextOptionRow(
                    icon = Icons.Default.Share,
                    label = "Share link",
                    tint = MaterialTheme.colorScheme.onSurface,
                    onClick = { onShareLink(linkUrl) }
                )
            }
        }
    }
}

// [FIX-BOOKMARKS-FOLDERS] Full-Featured Bookmarks Manager with Custom Folders, Biometric/PIN-locked Private Vault,
// Long-Press Multi-Select (Select All / Move / Delete), Individual Edit/Move/Delete, and Clear All Confirmation Warning.
@Composable
fun FullScreenBookmarksScreen(
    settingsManager: SettingsManager,
    bookmarks: List<BookmarkEntry>,
    folders: List<String>,
    currentPageUrl: String?,
    currentPageTitle: String,
    isCurrentBookmarked: Boolean,
    vaultPinLength: Int,
    biometricEnabled: Boolean,
    recoveryQuestion: String,
    accentColor: Color,
    onAddCurrentBookmark: (folder: String, isPrivate: Boolean) -> Unit,
    onCreateFolder: (String) -> Unit,
    onEditBookmark: (id: String, newTitle: String, newUrl: String) -> Unit,
    onMoveBookmarks: (ids: Set<String>, targetFolder: String, toPrivateVault: Boolean) -> Unit,
    onDeleteBookmarks: (ids: Set<String>) -> Unit,
    onClearAllBookmarks: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf(BookmarksStorageManager.FOLDER_ALL) }
    var privateVaultUnlocked by remember { mutableStateOf(false) }
    var showVaultPinSheet by remember { mutableStateOf(false) }

    // Multi-select state
    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    // Dialog states
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var editingBookmark by remember { mutableStateOf<BookmarkEntry?>(null) }
    var editTitle by remember { mutableStateOf("") }
    var editUrl by remember { mutableStateOf("") }
    var moveTargetIds by remember { mutableStateOf<Set<String>?>(null) }
    var confirmDeleteIds by remember { mutableStateOf<Set<String>?>(null) }
    var confirmClearAllOpen by remember { mutableStateOf(false) }

    BackHandler {
        if (selectionMode) {
            selectionMode = false
            selectedIds = emptySet()
        } else {
            onDismiss()
        }
    }

    val isViewingVault = selectedFolder == BookmarksStorageManager.FOLDER_PRIVATE_VAULT
    val filtered = remember(bookmarks, search, selectedFolder, privateVaultUnlocked) {
        bookmarks.filter { item ->
            val folderMatch = when (selectedFolder) {
                BookmarksStorageManager.FOLDER_ALL -> !item.isPrivate
                BookmarksStorageManager.FOLDER_PRIVATE_VAULT -> item.isPrivate && privateVaultUnlocked
                else -> !item.isPrivate && item.folder == selectedFolder
            }
            val queryMatch = search.isBlank() ||
                item.title.contains(search, ignoreCase = true) ||
                item.url.contains(search, ignoreCase = true)
            folderMatch && queryMatch
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Bar (normal or multi-select action bar)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (selectionMode) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = {
                            selectionMode = false
                            selectedIds = emptySet()
                        }) {
                            Icon(Icons.Default.Close, "Exit selection")
                        }
                        Text("${selectedIds.size} selected", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        IconButton(onClick = {
                            selectedIds = if (selectedIds.size == filtered.size && filtered.isNotEmpty()) {
                                emptySet()
                            } else {
                                filtered.map { it.id }.toSet()
                            }
                        }) {
                            Icon(Icons.Default.SelectAll, "Select All", tint = accentColor)
                        }
                        IconButton(
                            enabled = selectedIds.isNotEmpty(),
                            onClick = { moveTargetIds = selectedIds }
                        ) {
                            Icon(Icons.Default.DriveFileMove, "Move", tint = accentColor)
                        }
                        IconButton(
                            enabled = selectedIds.isNotEmpty(),
                            onClick = { confirmDeleteIds = selectedIds }
                        ) {
                            Icon(Icons.Default.Delete, "Delete Selected", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                        }
                        Text("Bookmarks", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (!currentPageUrl.isNullOrBlank() && !isCurrentBookmarked) {
                            TextButton(
                                onClick = {
                                    val targetF = if (selectedFolder == BookmarksStorageManager.FOLDER_ALL || isViewingVault) {
                                        BookmarksStorageManager.FOLDER_DEFAULT
                                    } else {
                                        selectedFolder
                                    }
                                    onAddCurrentBookmark(targetF, isViewingVault && privateVaultUnlocked)
                                }
                            ) {
                                Icon(Icons.Default.StarBorder, null, tint = accentColor, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Save", color = accentColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                        }
                        if (bookmarks.isNotEmpty()) {
                            TextButton(onClick = { confirmClearAllOpen = true }) {
                                Text("Clear All", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            // Horizontal Folder Chips + "+ New Folder" + "Private Vault"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val chipList = listOf(BookmarksStorageManager.FOLDER_ALL) + folders
                chipList.forEach { folder ->
                    val active = selectedFolder == folder
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (active) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = if (active) BorderStroke(1.dp, accentColor) else null,
                        modifier = Modifier.clickable {
                            selectedFolder = folder
                            selectionMode = false
                            selectedIds = emptySet()
                        }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                if (folder == BookmarksStorageManager.FOLDER_ALL) Icons.Default.Star else Icons.Default.Folder,
                                null,
                                tint = if (active) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = folder,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active) accentColor else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Private Vault folder chip (PIN / Biometric protected)
                val vaultActive = selectedFolder == BookmarksStorageManager.FOLDER_PRIVATE_VAULT
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (vaultActive) Color(0xFF7C3AED).copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = if (vaultActive) BorderStroke(1.dp, Color(0xFF7C3AED)) else null,
                    modifier = Modifier.clickable {
                        if (privateVaultUnlocked) {
                            selectedFolder = BookmarksStorageManager.FOLDER_PRIVATE_VAULT
                        } else {
                            showVaultPinSheet = true
                        }
                        selectionMode = false
                        selectedIds = emptySet()
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Lock,
                            null,
                            tint = Color(0xFF8B5CF6),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Private Vault",
                            fontSize = 12.sp,
                            fontWeight = if (vaultActive) FontWeight.Bold else FontWeight.Medium,
                            color = if (vaultActive) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // + New Folder button
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.clickable {
                        newFolderName = ""
                        showNewFolderDialog = true
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Default.CreateNewFolder, null, tint = accentColor, modifier = Modifier.size(15.dp))
                        Text("New Folder", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = accentColor)
                    }
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                singleLine = true,
                placeholder = { Text("Search bookmarks...") },
                leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp)) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 10.dp)
            )

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        Icon(
                            if (isViewingVault) Icons.Default.Lock else Icons.Default.StarBorder,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (isViewingVault) "Private Vault is empty" else "No bookmarks in this folder",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        Text(
                            text = "Long-press any bookmark to select multiple, move into folders, or lock in Private Vault.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val isSelected = item.id in selectedIds
                        val domain = remember(item.url) { runCatching { Uri.parse(item.url).host.orEmpty().removePrefix("www.") }.getOrDefault("") }
                        var rowMenuOpen by remember { mutableStateOf(false) }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) accentColor.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                            border = if (isSelected) BorderStroke(1.2.dp, accentColor) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        if (selectionMode) {
                                            selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                            if (selectedIds.isEmpty()) selectionMode = false
                                        } else {
                                            onOpenUrl(item.url)
                                        }
                                    },
                                    onLongClick = {
                                        selectionMode = true
                                        selectedIds = selectedIds + item.id
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (selectionMode) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            selectedIds = if (checked) selectedIds + item.id else selectedIds - item.id
                                            if (selectedIds.isEmpty()) selectionMode = false
                                        }
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            if (item.isPrivate) Icons.Default.Lock else Icons.Default.Star,
                                            null,
                                            tint = if (item.isPrivate) Color(0xFF8B5CF6) else accentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(
                                        text = "${item.folder} · ${if (domain.isNotEmpty()) domain else item.url}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!selectionMode) {
                                    Box {
                                        IconButton(onClick = { rowMenuOpen = true }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Default.MoreVert, "Bookmark actions", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                        }
                                        DropdownMenu(
                                            expanded = rowMenuOpen,
                                            onDismissRequest = { rowMenuOpen = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Edit") },
                                                leadingIcon = { Icon(Icons.Default.Edit, null) },
                                                onClick = {
                                                    rowMenuOpen = false
                                                    editingBookmark = item
                                                    editTitle = item.title
                                                    editUrl = item.url
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Move to Folder") },
                                                leadingIcon = { Icon(Icons.Default.DriveFileMove, null) },
                                                onClick = {
                                                    rowMenuOpen = false
                                                    moveTargetIds = setOf(item.id)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                                leadingIcon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                                onClick = {
                                                    rowMenuOpen = false
                                                    confirmDeleteIds = setOf(item.id)
                                                }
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

    // Create New Folder dialog
    if (showNewFolderDialog) {
        SnaglyAlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("New Bookmark Folder", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    singleLine = true,
                    placeholder = { Text("e.g. News, Watch Later, Work") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = newFolderName.isNotBlank(),
                    onClick = {
                        onCreateFolder(newFolderName.trim())
                        showNewFolderDialog = false
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Edit Bookmark dialog
    editingBookmark?.let { target ->
        SnaglyAlertDialog(
            onDismissRequest = { editingBookmark = null },
            title = { Text("Edit Bookmark", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        singleLine = true,
                        label = { Text("Title") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editUrl,
                        onValueChange = { editUrl = it },
                        singleLine = true,
                        label = { Text("URL") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = editUrl.isNotBlank(),
                    onClick = {
                        onEditBookmark(target.id, editTitle, editUrl)
                        editingBookmark = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingBookmark = null }) { Text("Cancel") }
            }
        )
    }

    // Move Bookmarks to Folder / Private Vault dialog
    moveTargetIds?.let { ids ->
        SnaglyAlertDialog(
            onDismissRequest = { moveTargetIds = null },
            title = { Text("Move ${ids.size} Bookmark(s)", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    folders.forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onMoveBookmarks(ids, folder, false)
                                    moveTargetIds = null
                                    selectionMode = false
                                    selectedIds = emptySet()
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Default.Folder, null, tint = accentColor, modifier = Modifier.size(18.dp))
                            Text(folder, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                onMoveBookmarks(ids, BookmarksStorageManager.FOLDER_PRIVATE_VAULT, true)
                                moveTargetIds = null
                                selectionMode = false
                                selectedIds = emptySet()
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Default.Lock, null, tint = Color(0xFF8B5CF6), modifier = Modifier.size(18.dp))
                        Text("Private Vault (PIN / Biometric)", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF8B5CF6))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveTargetIds = null }) { Text("Cancel") }
            }
        )
    }

    // Confirm Delete Selected Bookmarks dialog
    confirmDeleteIds?.let { ids ->
        SnaglyAlertDialog(
            onDismissRequest = { confirmDeleteIds = null },
            title = { Text("Delete Bookmarks?", fontWeight = FontWeight.Bold) },
            text = { Text("Delete ${ids.size} selected bookmark(s)? This action cannot be undone.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteBookmarks(ids)
                        confirmDeleteIds = null
                        selectionMode = false
                        selectedIds = emptySet()
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteIds = null }) { Text("Cancel") }
            }
        )
    }

    // [FIX-BOOKMARKS-CLEAR-ALL] Mandatory Confirmation Warning before Clear All Bookmarks
    if (confirmClearAllOpen) {
        SnaglyAlertDialog(
            onDismissRequest = { confirmClearAllOpen = false },
            icon = { Icon(Icons.Default.Warning, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("Clear All Bookmarks?", fontWeight = FontWeight.Bold) },
            text = { Text("Delete all bookmarks permanently? This action cannot be undone.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        confirmClearAllOpen = false
                        onClearAllBookmarks()
                    }
                ) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAllOpen = false }) { Text("Cancel") }
            }
        )
    }

    // Biometric / PIN unlock sheet for Private Vault bookmarks folder
    if (showVaultPinSheet) {
        MaskedPinKeypadBottomSheet(
            title = "Unlock Private Bookmarks",
            subtitle = "Enter your Vault PIN or use Biometrics to view private bookmarks",
            settings = settingsManager,
            mode = PinSheetMode.UNLOCK,
            pinLengthHint = vaultPinLength,
            recoveryQuestion = recoveryQuestion,
            biometricEnabled = biometricEnabled,
            accentColor = Color(0xFF8B5CF6),
            onDismiss = { showVaultPinSheet = false },
            onPinVerified = {
                showVaultPinSheet = false
                privateVaultUnlocked = true
                selectedFolder = BookmarksStorageManager.FOLDER_PRIVATE_VAULT
            }
        )
    }
}

@Composable
fun FullScreenHistoryScreen(
    history: List<HistoryVisit>,
    accentColor: Color,
    onOpenUrl: (String) -> Unit,
    onRemoveEntry: (HistoryVisit) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    BackHandler(onBack = onDismiss)

    val filtered = remember(history.toList(), search) {
        if (search.isBlank()) history.toList()
        else history.filter { it.title.contains(search, true) || it.url.contains(search, true) }
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                    Text("History", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                if (history.isNotEmpty()) {
                    TextButton(onClick = onClearAll) {
                        Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear All", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                singleLine = true,
                placeholder = { Text("Search history...") },
                leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(18.dp)) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 10.dp)
            )

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(36.dp))
                        Text("No browsing history yet", fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text("Websites you visit outside Private tabs appear here.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { "${it.url}-${it.timestampMs}" }) { visit ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenUrl(visit.url) }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.History, null, tint = accentColor, modifier = Modifier.size(18.dp))
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(visit.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text("${formatRelativeTime(visit.timestampMs)} · ${visit.url}", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = { onRemoveEntry(visit) }, modifier = Modifier.size(32.dp)) {
                                    Icon(Icons.Default.Close, "Remove", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
