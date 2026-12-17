package com.example.fastdownloader

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.extractor.ts.AdtsExtractor
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@UnstableApi
class PlaybackService : MediaSessionService() {
    companion object {
        const val CMD_SEEK_BACK_10 = "snagly_seek_back_10"
        const val CMD_SEEK_FWD_10 = "snagly_seek_fwd_10"
        const val CMD_SET_SOURCE = "snagly_set_source"
        const val CMD_STOP_AND_CLEAR = "snagly_stop_and_clear"
        const val ARG_URI = "arg_uri"
        const val ARG_TITLE = "arg_title"
        const val ARG_UA = "arg_ua"
        const val ARG_REFERER = "arg_referer"
        const val ARG_COOKIE = "arg_cookie"
        const val ARG_TARGET_URIS = "arg_target_uris"
        const val ARG_FORCE_STOP = "arg_force_stop"

        @Volatile
        private var activeInstance: PlaybackService? = null

        @Volatile
        var currentActiveUri: String? = null
            private set

        // FIX: Broadcast stopped media keys so any active foreground player, PiP window, or mini-player dismisses immediately.
        private val _playbackStoppedEvents = MutableSharedFlow<Set<String>>(extraBufferCapacity = 8)
        val playbackStoppedEvents = _playbackStoppedEvents.asSharedFlow()

        fun normalizeMediaKey(raw: String?): String? {
            if (raw.isNullOrBlank()) return null
            val trimmed = raw.trim()
            if (trimmed.startsWith("/")) {
                return runCatching { File(trimmed).canonicalPath }.getOrElse { trimmed }
            }
            val parsed = runCatching { Uri.parse(trimmed) }.getOrNull()
            if (parsed?.scheme == "file" && !parsed.path.isNullOrBlank()) {
                return runCatching { File(parsed.path!!).canonicalPath }.getOrElse { parsed.path!! }
            }
            return trimmed
        }

        // FIX: Synchronously stop PlaybackService, clear the media item, release audio focus, and remove the media notification before deleting or finalizing Save on a playing video.
        fun stopIfPlayingMatching(
            context: Context,
            targetUris: Collection<String>,
            force: Boolean = false
        ): Boolean {
            val normalizedTargets = targetUris.mapNotNull { normalizeMediaKey(it) }.toSet()
            val inst = activeInstance
            if (inst == null) {
                if (force) {
                    _playbackStoppedEvents.tryEmit(setOf("*"))
                } else if (normalizedTargets.isNotEmpty()) {
                    _playbackStoppedEvents.tryEmit(normalizedTargets)
                }
                return false
            }

            if (Looper.myLooper() == Looper.getMainLooper()) {
                return inst.stopAndClearPlaybackOnMain(normalizedTargets, force)
            }

            var stopped = false
            val latch = CountDownLatch(1)
            Handler(Looper.getMainLooper()).post {
                try {
                    stopped = inst.stopAndClearPlaybackOnMain(normalizedTargets, force)
                } finally {
                    latch.countDown()
                }
            }
            runCatching { latch.await(1_500L, TimeUnit.MILLISECONDS) }
            return stopped
        }
    }

    private var session: MediaSession? = null

    @Volatile
    private var currentUserAgent: String = UserAgentProfile.MOBILE_CHROME.ua

    @Volatile
    private var currentHeaders: Map<String, String> = emptyMap()

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
        // [FIX-PLAYER-HEADERS] Allow cross-protocol redirects and pass User-Agent, Referer & Cookie headers so online byte-range seek requests succeed
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(25_000)
        val upstreamFactory = DataSource.Factory {
            httpFactory.setUserAgent(currentUserAgent)
            httpFactory.setDefaultRequestProperties(currentHeaders)
            httpFactory.createDataSource()
        }
        val dataSourceFactory = DefaultDataSource.Factory(this, upstreamFactory)

        // DO NOT CHANGE: Header forwarding and cross-protocol redirects are required for authenticated HTTP byte-range seeking.
        // [FIX-PLAYER-SEEK] Enable FLAG_ENABLE_CONSTANT_BITRATE_SEEKING and FLAG_ENABLE_CONSTANT_BITRATE_SEEKING_ALWAYS
        // so unindexed MP4, MKV, or merged HLS/TS files without seek tables can scrub smoothly to any timestamp.
        // FIX: Add explicit ADTS/MP3 constant-bitrate seeking fallback flags alongside global CBR seeking in Media3.
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)
            .setAdtsExtractorFlags(
                AdtsExtractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING or
                    AdtsExtractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING_ALWAYS
            )
            .setMp3ExtractorFlags(
                Mp3Extractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING or
                    Mp3Extractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING_ALWAYS
            )
            .setTsExtractorFlags(
                DefaultTsPayloadReaderFactory.FLAG_ALLOW_NON_IDR_KEYFRAMES or
                    DefaultTsPayloadReaderFactory.FLAG_DETECT_ACCESS_UNITS
            )
            .setTsExtractorTimestampSearchBytes(1500 * 188)

        // Hardware decoder first, automatic fallback to another decoder if the first one chokes.
        val renderersFactory = DefaultRenderersFactory(this)
            .setEnableDecoderFallback(true)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)

        // Bigger buffer so high-bitrate / slow-network streams don't stall every few seconds.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(30_000, 90_000, 1_500, 3_000)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory))
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekForwardIncrementMs(10_000L)
            .setSeekBackIncrementMs(10_000L)
            .build()

        val backBtn = CommandButton.Builder()
            .setDisplayName("-10s")
            .setIconResId(android.R.drawable.ic_media_rew)
            .setSessionCommand(SessionCommand(CMD_SEEK_BACK_10, Bundle.EMPTY))
            .build()

        val fwdBtn = CommandButton.Builder()
            .setDisplayName("+10s")
            .setIconResId(android.R.drawable.ic_media_ff)
            .setSessionCommand(SessionCommand(CMD_SEEK_FWD_10, Bundle.EMPTY))
            .build()

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val baseCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                    .add(SessionCommand(CMD_SEEK_BACK_10, Bundle.EMPTY))
                    .add(SessionCommand(CMD_SEEK_FWD_10, Bundle.EMPTY))
                    .add(SessionCommand(CMD_SET_SOURCE, Bundle.EMPTY))
                    .add(SessionCommand(CMD_STOP_AND_CLEAR, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(baseCommands)
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    CMD_SEEK_BACK_10 -> session.player.seekBack()
                    CMD_SEEK_FWD_10 -> session.player.seekForward()
                    CMD_STOP_AND_CLEAR -> {
                        val targets = args.getStringArrayList(ARG_TARGET_URIS)
                            .orEmpty()
                            .mapNotNull { normalizeMediaKey(it) }
                            .toSet()
                        val force = args.getBoolean(ARG_FORCE_STOP, targets.isEmpty())
                        stopAndClearPlaybackOnMain(targets, force)
                    }
                    CMD_SET_SOURCE -> {
                        val uriStr = args.getString(ARG_URI).orEmpty()
                        val title = args.getString(ARG_TITLE).orEmpty()
                        val ua = args.getString(ARG_UA).orEmpty().ifBlank { UserAgentProfile.MOBILE_CHROME.ua }
                        val ref = args.getString(ARG_REFERER).orEmpty()
                        val explicitCookie = args.getString(ARG_COOKIE).orEmpty()
                        val isHttpSource = uriStr.startsWith("http://", ignoreCase = true) ||
                            uriStr.startsWith("https://", ignoreCase = true)
                        // [FIX-PLAYER-HEADERS] Resolve live browser cookies for HTTP/HTTPS previews so range requests stay authenticated
                        val resolvedCookie = explicitCookie.ifBlank {
                            if (isHttpSource) {
                                runCatching {
                                    CookieManager.getInstance().getCookie(uriStr)?.takeIf { it.isNotBlank() }
                                        ?: ref.takeIf { it.isNotBlank() }?.let { CookieManager.getInstance().getCookie(it) }
                                }.getOrNull().orEmpty()
                            } else ""
                        }
                        currentUserAgent = ua
                        // FIX: Clear HTTP headers for local file:// or content:// URIs and reset start position to 0ms so downloaded videos start cleanly and seek accurately.
                        val headers = LinkedHashMap<String, String>()
                        if (isHttpSource) {
                            if (ref.isNotBlank()) headers["Referer"] = ref
                            if (resolvedCookie.isNotBlank()) headers["Cookie"] = resolvedCookie
                        }
                        currentHeaders = headers
                        if (uriStr.isNotBlank()) {
                            currentActiveUri = uriStr
                            val item = MediaItem.Builder()
                                .setUri(Uri.parse(uriStr))
                                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
                                .build()
                            session.player.setMediaItem(item, 0L)
                            session.player.prepare()
                            session.player.playWhenReady = true
                        }
                    }
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
        }

        session = MediaSession.Builder(this, player)
            .setCallback(callback)
            .setCustomLayout(listOf(backBtn, fwdBtn))
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    // FIX: Stop ExoPlayer, clear media items, release audio focus, and remove the media notification when the playing video is deleted or saved.
    private fun stopAndClearPlaybackOnMain(normalizedTargets: Set<String>, force: Boolean): Boolean {
        val player = session?.player
        val playerItemUri = player?.currentMediaItem?.localConfiguration?.uri?.toString()
        val activeKeys = setOfNotNull(
            normalizeMediaKey(currentActiveUri),
            normalizeMediaKey(playerItemUri)
        )
        val matched = force || (normalizedTargets.isNotEmpty() && activeKeys.any { it in normalizedTargets })
        if (!matched) {
            if (normalizedTargets.isNotEmpty()) {
                _playbackStoppedEvents.tryEmit(normalizedTargets)
            }
            return false
        }

        runCatching {
            player?.playWhenReady = false
            player?.pause()
            player?.stop()
            player?.clearMediaItems()
        }
        currentActiveUri = null
        currentHeaders = emptyMap()

        // Explicitly abandon legacy audio focus in addition to ExoPlayer's internal AudioFocusManager release
        runCatching {
            val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            @Suppress("DEPRECATION")
            am?.abandonAudioFocus(null)
        }

        // Remove persistent media foreground notification and stop idle service
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
        runCatching { stopSelf() }

        _playbackStoppedEvents.tryEmit(if (force) setOf("*") else (normalizedTargets + activeKeys))
        return true
    }

    override fun onDestroy() {
        activeInstance = null
        currentActiveUri = null
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}
