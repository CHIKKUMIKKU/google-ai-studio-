package com.example.fastdownloader

import android.content.Intent
import android.net.Uri
import android.os.Bundle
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
import androidx.media3.extractor.ts.DefaultTsPayloadReaderFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

@UnstableApi
class PlaybackService : MediaSessionService() {
    companion object {
        const val CMD_SEEK_BACK_10 = "snagly_seek_back_10"
        const val CMD_SEEK_FWD_10 = "snagly_seek_fwd_10"
        const val CMD_SET_SOURCE = "snagly_set_source"
        const val ARG_URI = "arg_uri"
        const val ARG_TITLE = "arg_title"
        const val ARG_UA = "arg_ua"
        const val ARG_REFERER = "arg_referer"
        const val ARG_COOKIE = "arg_cookie"
    }

    private var session: MediaSession? = null

    @Volatile
    private var currentUserAgent: String = UserAgentProfile.MOBILE_CHROME.ua

    @Volatile
    private var currentHeaders: Map<String, String> = emptyMap()

    override fun onCreate() {
        super.onCreate()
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

        // [FIX-PLAYER-SEEK] Enable FLAG_ENABLE_CONSTANT_BITRATE_SEEKING and FLAG_ENABLE_CONSTANT_BITRATE_SEEKING_ALWAYS
        // so unindexed MP4, MKV, or merged HLS/TS files without seek tables can scrub smoothly to any timestamp.
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)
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
                    CMD_SET_SOURCE -> {
                        val uriStr = args.getString(ARG_URI).orEmpty()
                        val title = args.getString(ARG_TITLE).orEmpty()
                        val ua = args.getString(ARG_UA).orEmpty().ifBlank { UserAgentProfile.MOBILE_CHROME.ua }
                        val ref = args.getString(ARG_REFERER).orEmpty()
                        val explicitCookie = args.getString(ARG_COOKIE).orEmpty()
                        // [FIX-PLAYER-HEADERS] Resolve live browser cookies for HTTP/HTTPS previews so range requests stay authenticated
                        val resolvedCookie = explicitCookie.ifBlank {
                            if (uriStr.startsWith("http://", ignoreCase = true) || uriStr.startsWith("https://", ignoreCase = true)) {
                                runCatching {
                                    CookieManager.getInstance().getCookie(uriStr)?.takeIf { it.isNotBlank() }
                                        ?: ref.takeIf { it.isNotBlank() }?.let { CookieManager.getInstance().getCookie(it) }
                                }.getOrNull().orEmpty()
                            } else ""
                        }
                        currentUserAgent = ua
                        val headers = LinkedHashMap<String, String>()
                        if (ref.isNotBlank()) headers["Referer"] = ref
                        if (resolvedCookie.isNotBlank()) headers["Cookie"] = resolvedCookie
                        currentHeaders = headers
                        if (uriStr.isNotBlank()) {
                            val item = MediaItem.Builder()
                                .setUri(Uri.parse(uriStr))
                                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
                                .build()
                            session.player.setMediaItem(item)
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

    override fun onDestroy() {
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}
