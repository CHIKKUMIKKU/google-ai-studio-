package com.example.fastdownloader

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.webkit.CookieManager
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL

data class DetectedStream(
    val url: String,
    val label: String,
    val height: Int,
    val format: String,
    val sizeBytes: Long? = null,
    val bandwidth: Long? = null,
    val durationSec: Double? = null,
    val isHls: Boolean = false,
    val isAudio: Boolean = false,
    val audioUrl: String? = null,
    // FIX: Track DOM player prominence and uncertain/trailer classification for smart video ranking
    val isMainPlayer: Boolean = false,
    val playerAreaPx: Long = 0L,
    val isUncertain: Boolean = false,
    val sourceKind: String = ""
) {
    // The download worker reads 0 as "audio only", so a video with unknown resolution must ask for best quality.
    val downloadHeight: Int
        get() = when {
            isAudio -> 0
            height > 0 -> height
            else -> MaxResolution.BEST.height
        }
}

fun formatHumanBytes(bytes: Long?): String {
    if (bytes == null || bytes <= 0L) return ""
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024.0) String.format("%.2f GB", mb / 1024.0)
    else if (mb >= 1.0) String.format("%.1f MB", mb)
    else String.format("%.0f KB", bytes / 1024.0)
}

fun sanitizeMediaTitle(raw: String): String {
    return raw
        .replace(Regex("""\[?(2160p|1440p|1080p|720p|480p|360p|4K|UHD|FHD|HD|MP4)\]?""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s+on\s*$""", RegexOption.IGNORE_CASE), "")
        .replace(Regex("""\s{2,}"""), " ")
        .trim()
        .ifBlank { "Video" }
}

// FIX: Universal policy blocking video detection/downloads on YouTube, paid streaming services, Amazon Prime Video pages (excluding shopping), embedded streaming frames/CDNs, and DRM-protected (Widevine/EME) videos on any site
// DO NOT CHANGE: Normal browsing and video playback must remain untouched; shopping pages on amazon.com / amazon.in must NOT be blocked
object RestrictedMediaPolicy {
    private val blockedRootDomains = setOf(
        "youtube.com",
        "youtu.be",
        "youtube-nocookie.com",
        "netflix.com",
        "primevideo.com",
        "hotstar.com",
        "jiohotstar.com",
        "disneyplus.com",
        "sonyliv.com",
        "zee5.com",
        "hulu.com",
        "max.com",
        "tv.apple.com"
    )

    // Media CDN / embed domains used by YouTube and paid streaming players even when embedded inside third-party pages
    private val blockedMediaCdnDomains = setOf(
        "googlevideo.com",
        "ytimg.com",
        "youtubei.googleapis.com",
        "nflxvideo.net",
        "nflxso.net",
        "nflximg.net",
        "nflxext.com",
        "dssott.com",
        "bamgrid.com",
        "disney-plus.net",
        "aiv-cdn.net",
        "aiv-delivery.net",
        "pv-cdn.net",
        "huluim.com",
        "hulustream.com",
        "hbomaxcdn.com",
        "warnermediacdn.com",
        "hotstarext.com",
        "hotstar-cdn.net"
    )

    private val amazonShoppingDomains = setOf(
        "amazon.com",
        "amazon.in"
    )

    private val amazonPrimePathRegex = Regex(
        "(/gp/video|/gp/aw/video|/gp/digital/video|/gp/prime/video|/gp/instant-video|/instant-video|" +
            "/primevideo|/prime-video|/salp/primevideo|/atv/|/video/detail|/video/watch|/video/offers|" +
            "/detail/0[a-z0-9]{15,}|[?&](primevideo|gti=amzn1\\.dv|ref=atv_|ref_=atv_|ref=dvm_|ref_=dvm_))",
        RegexOption.IGNORE_CASE
    )

    private val drmUrlRegex = Regex(
        "(widevine|playready|fairplay|modular_drm|acquirelicense|getlicense|drm[/_.-]?license|" +
            "license[/_.-]?server|rightsmanager|cwip-shaka-proxy|drm\\.googleapis\\.com|skd://|" +
            "[?&](drm|widevine|playready|license_url|eme)=)",
        RegexOption.IGNORE_CASE
    )

    private val drmManifestRegex = Regex(
        "(SAMPLE-AES|SAMPLE-AES-CTR|SAMPLE-AES-CENC|edef8ba9-79d6-4ace-a3c8-27dcd51d21ed|" +
            "9a04f079-9840-4286-ab92-e65be0885f95|com\\.widevine|com\\.microsoft\\.playready|" +
            "com\\.apple\\.streamingkeydelivery|com\\.apple\\.fps|skd://|<ContentProtection\\b|" +
            "cenc:pssh|cenc:default_KID|mspr:pro)",
        RegexOption.IGNORE_CASE
    )

    private fun hostMatches(host: String, domain: String): Boolean {
        return host == domain || host.endsWith(".$domain")
    }

    private fun extractHost(urlStr: String?): String {
        val trimmed = urlStr?.trim().orEmpty()
        if (trimmed.isBlank()) return ""
        return runCatching { Uri.parse(trimmed).host?.lowercase().orEmpty() }.getOrDefault("")
    }

    fun isAmazonPrimeVideoUrl(urlStr: String?): Boolean {
        val trimmed = urlStr?.trim().orEmpty()
        if (trimmed.isBlank()) return false
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) return false
        if (!amazonShoppingDomains.any { hostMatches(host, it) }) return false
        // Dedicated Prime Video subdomains on amazon.com / amazon.in
        if (host.startsWith("primevideo.") || host.startsWith("video.") || host.startsWith("atv-")) return true
        val pathAndQuery = buildString {
            append(uri.encodedPath.orEmpty())
            val q = uri.encodedQuery
            if (!q.isNullOrBlank()) {
                append('?')
                append(q)
            }
        }
        return amazonPrimePathRegex.containsMatchIn(pathAndQuery)
    }

    fun isBlockedPageUrl(pageUrl: String?): Boolean {
        val trimmed = pageUrl?.trim().orEmpty()
        if (trimmed.isBlank()) return false
        val host = extractHost(trimmed)
        if (host.isBlank()) return false
        if (blockedRootDomains.any { hostMatches(host, it) }) return true
        return isAmazonPrimeVideoUrl(trimmed)
    }

    fun isBlockedMediaOrFrameUrl(
        mediaUrl: String?,
        pageUrl: String? = null,
        frameUrl: String? = null
    ): Boolean {
        if (isBlockedPageUrl(pageUrl) || isBlockedPageUrl(frameUrl) || isBlockedPageUrl(mediaUrl)) {
            return true
        }
        val candidates = listOfNotNull(mediaUrl, frameUrl)
        for (cand in candidates) {
            val host = extractHost(cand)
            if (host.isBlank()) continue
            if (blockedMediaCdnDomains.any { hostMatches(host, it) }) return true
            if (hostMatches(host, "media-amazon.com")) {
                val lower = cand.lowercase()
                if (".m3u8" in lower || ".mpd" in lower || ".mp4" in lower || "/atv/" in lower || "/prime" in lower) {
                    return true
                }
            }
            if (hostMatches(host, "akamaized.net")) {
                val lower = cand.lowercase()
                if ("hotstar" in lower || "sonyliv" in lower || "zee5" in lower || "primevideo" in lower || "jiohotstar" in lower) {
                    return true
                }
            }
        }
        return false
    }

    fun isDrmUrl(urlStr: String?): Boolean {
        val trimmed = urlStr?.trim().orEmpty()
        if (trimmed.isBlank()) return false
        return drmUrlRegex.containsMatchIn(trimmed)
    }

    fun isDrmManifest(manifestBody: String?): Boolean {
        if (manifestBody.isNullOrBlank()) return false
        return drmManifestRegex.containsMatchIn(manifestBody)
    }
}

object StreamDetector {
    private const val PREVIEW_THRESHOLD_BYTES = 256L * 1024L
    // [FIX-STREAM-FILTER] Enforce strict minimum file size thresholds so tiny KB ad/tracking fragments never appear
    const val MIN_VIDEO_SIZE_BYTES: Long = 1_048_576L // 1 MB
    const val MIN_AUDIO_SIZE_BYTES: Long = 307_200L   // 300 KB
    const val LARGE_VIDEO_THRESHOLD_BYTES: Long = 50L * 1024L * 1024L

    fun estimatedKnownSizeBytes(stream: DetectedStream): Long {
        val exact = stream.sizeBytes
        if (exact != null && exact > 0L) return exact
        val bw = stream.bandwidth
        val dur = stream.durationSec
        if (bw != null && bw > 0L && dur != null && dur > 0.0) {
            return ((bw.toDouble() / 8.0) * dur).toLong()
        }
        return 0L
    }

    /**
     * [FIX-STREAM-FILTER] Drops tiny KB junk fragments:
     * - Video streams smaller than 1 MB (1,048,576 bytes) are ignored.
     * - Audio-only tracks (.mp3/.m4a) smaller than 300 KB (307,200 bytes) are ignored.
     */
    fun isBelowMinimumSize(stream: DetectedStream): Boolean {
        val exact = stream.sizeBytes ?: return false
        if (exact <= 0L) return false
        return if (stream.isAudio) {
            exact < MIN_AUDIO_SIZE_BYTES
        } else {
            exact < MIN_VIDEO_SIZE_BYTES
        }
    }

    fun isLargeVideoDetected(streams: List<DetectedStream>): Boolean {
        return streams.any { !it.isAudio && !isBelowMinimumSize(it) && estimatedKnownSizeBytes(it) > LARGE_VIDEO_THRESHOLD_BYTES }
    }

    fun formatStreamLabel(height: Int, isAudio: Boolean, format: String): String {
        if (isAudio) return "Audio Only ($format)"
        return when {
            height >= 2160 -> "4K UHD (2160p)"
            height > 0 -> "${height}p Video"
            else -> "Video ($format)"
        }
    }

    fun snapStandardHeight(rawHeight: Int): Int {
        if (rawHeight <= 0) return 0
        return when {
            rawHeight >= 2000 -> 2160
            rawHeight >= 1350 -> 1440
            rawHeight >= 1000 -> 1080
            rawHeight >= 680 -> 720
            rawHeight >= 440 -> 480
            rawHeight >= 320 -> 360
            else -> rawHeight
        }
    }

    fun fallbackBitrateForHeight(height: Int, isAudio: Boolean): Long {
        if (isAudio) return 192_000L
        return when {
            height >= 2160 -> 14_000_000L
            height >= 1440 -> 8_500_000L
            height >= 1080 -> 4_500_000L
            height >= 720 -> 2_200_000L
            height >= 480 -> 1_100_000L
            height >= 360 -> 650_000L
            else -> 1_200_000L
        }
    }

    fun effectiveStreamSizeBytes(stream: DetectedStream): Long {
        val exact = stream.sizeBytes
        if (exact != null && exact > 0L) return exact
        val bw = stream.bandwidth ?: fallbackBitrateForHeight(stream.height, stream.isAudio)
        val dur = stream.durationSec ?: 120.0
        return ((bw.toDouble() / 8.0) * dur).toLong().coerceAtLeast(1024L)
    }

    fun isPreviewOrAdStream(stream: DetectedStream): Boolean {
        val exact = stream.sizeBytes ?: return false
        return exact in 1L until PREVIEW_THRESHOLD_BYTES
    }

    // FIX: Exclude ad-network video URLs, VAST/VPAID/IMA tags, and preroll/midroll ad clips before they enter any tab's detected video list
    private val videoAdHosts = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "imasdk.googleapis.com",
        "innovid.com", "spotxchange.com", "spotx.tv", "springserve.com", "teads.tv", "vidoomy.com",
        "exoclick.com", "exosrv.com", "adsterra.com", "juicyads.com", "trafficjunky.net",
        "trafficstars.com", "popads.net", "popcash.net", "propellerads.com", "taboola.com",
        "outbrain.com", "mgid.com", "adnxs.com", "rubiconproject.com", "pubmatic.com",
        "openx.net", "connatix.com", "anyclip.com", "jwpltx.com", "moatads.com",
        "serving-sys.com", "flashtalking.com", "sizmek.com", "tremorhub.com", "freewheel.tv",
        "fwmrm.net", "aniview.com", "primis.tech", "monetag.com", "hilltopads.net",
        "tsyndicate.com", "realsrv.com", "magsrv.com", "adskeeper.com", "revcontent.com"
    )

    private val videoAdPathRegex = Regex(
        "(/vast[/?._-]|/vpaid|/vmap|/preroll|/pre-roll|/midroll|/mid-roll|/postroll|/post-roll|" +
            "/ad_break|/adbreak|/advideo|/ad_video|/video_ad|/videoad|/ads/|/pagead/|/bumper|" +
            "[?&](adtag|ad_type|adunit|correlator|gdfp_req|vpa|vpmute|vast|preroll)=)",
        RegexOption.IGNORE_CASE
    )

    private val uncertainVideoRegex = Regex(
        "(trailer|teaser|preview|promo|promotional|sample|thumb|thumbnail|hover[_-]?video|" +
            "bg[_-]?video|background[_-]?video|hero[_-]?video|loop[_-]?video|snippet|clip[_-]?preview|" +
            "intro[_-]?video|outro[_-]?video|storyboard|sprite)",
        RegexOption.IGNORE_CASE
    )

    private val shortFormPlatformRegex = Regex(
        "(youtube\\.com/shorts|instagram\\.com/reel|tiktok\\.com|x\\.com/.+/status|twitter\\.com/.+/status|facebook\\.com/reel)",
        RegexOption.IGNORE_CASE
    )

    fun isAdOrTrackerVideoUrl(urlStr: String, pageHost: String? = null): Boolean {
        val trimmed = urlStr.trim()
        if (trimmed.isBlank()) return true
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return true
        val host = uri.host?.lowercase().orEmpty()
        if (host.isNotBlank()) {
            var cur = host
            while ('.' in cur) {
                if (cur in videoAdHosts) return true
                cur = cur.substringAfter('.')
            }
            if (AdBlock.evaluateRequest(pageHost, host, trimmed) != null) return true
        }
        return videoAdPathRegex.containsMatchIn(trimmed)
    }

    // FIX: Exclude short ad clips (<15s on standard pages, or <6s tiny clips everywhere) and explicit ad/commercial clips
    fun isShortAdClip(stream: DetectedStream, pageUrl: String = ""): Boolean {
        val pageHost = runCatching { Uri.parse(pageUrl).host }.getOrNull()
        if (RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(stream.url, pageUrl)) return true
        if (RestrictedMediaPolicy.isDrmUrl(stream.url)) return true
        if (isAdOrTrackerVideoUrl(stream.url, pageHost)) return true
        val lower = stream.url.lowercase()
        if (Regex("(\\b|_|-|/)(preroll|midroll|postroll|adclip|ad_clip|commercial|bumper)(\\b|_|-|/|\\.)").containsMatchIn(lower)) {
            return true
        }
        val dur = stream.durationSec
        if (dur != null && dur > 0.0) {
            val isShortFormPage = shortFormPlatformRegex.containsMatchIn(pageUrl)
            if (!isShortFormPage && dur < 15.0 && !stream.isMainPlayer) return true
            if (dur < 6.0 && (stream.sizeBytes == null || stream.sizeBytes < 1_500_000L)) return true
        }
        return false
    }

    // FIX: Convenience overload used by BrowserTabState.discoverStream before a DetectedStream is constructed
    fun isShortAdClip(
        url: String,
        sizeBytes: Long?,
        durationSec: Double?,
        isAudio: Boolean,
        pageUrl: String = ""
    ): Boolean {
        return isShortAdClip(
            DetectedStream(
                url = url,
                label = "",
                height = 0,
                format = if (isAudio) "M4A" else "MP4",
                sizeBytes = sizeBytes,
                durationSec = durationSec,
                isAudio = isAudio
            ),
            pageUrl = pageUrl
        )
    }

    // FIX: Classify uncertain videos (trailers, previews, teasers, background loops, much smaller secondary players) for the collapsed "Other videos" section
    fun isUncertainVideo(stream: DetectedStream, allStreams: List<DetectedStream>): Boolean {
        if (stream.isAudio) return false
        if (stream.isUncertain) return true
        if (uncertainVideoRegex.containsMatchIn(stream.url)) return true

        val maxArea = allStreams.maxOfOrNull { it.playerAreaPx } ?: 0L
        if (maxArea >= 60_000L && stream.playerAreaPx in 1L until (maxArea / 3L) && !stream.isMainPlayer) {
            return true
        }

        val maxDuration = allStreams.mapNotNull { it.durationSec }.maxOrNull() ?: 0.0
        val dur = stream.durationSec
        if (maxDuration >= 180.0 && dur != null && dur in 15.0..95.0 && !stream.isMainPlayer) {
            return true
        }

        val maxKnownSize = allStreams.mapNotNull { it.sizeBytes }.maxOrNull() ?: 0L
        val sz = stream.sizeBytes
        if (maxKnownSize >= 25L * 1024L * 1024L && sz != null && sz in 1L until (maxKnownSize / 12L) && !stream.isMainPlayer) {
            return true
        }
        return false
    }

    // FIX: Deduplicate, drop blocked/DRM/ad/short-ad clips, prefer the largest visible player, and partition Main videos vs collapsed "Other videos"
    fun partitionMainAndOther(
        streams: List<DetectedStream>,
        pageUrl: String = "",
        sortBiggestFirst: Boolean = true
    ): Pair<List<DetectedStream>, List<DetectedStream>> {
        if (RestrictedMediaPolicy.isBlockedPageUrl(pageUrl)) {
            return emptyList<DetectedStream>() to emptyList()
        }
        val cleaned = deduplicateStreams(streams)
            .filterNot { RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(it.url, pageUrl) || RestrictedMediaPolicy.isDrmUrl(it.url) }
            .filterNot { isShortAdClip(it, pageUrl) }
            .filterNot { isBelowMinimumSize(it) }

        if (cleaned.isEmpty()) return emptyList<DetectedStream>() to emptyList()

        val comparator = if (sortBiggestFirst) {
            compareByDescending<DetectedStream> { it.isMainPlayer }
                .thenByDescending { it.playerAreaPx }
                .thenBy { it.isAudio }
                .thenByDescending { estimatedKnownSizeBytes(it) }
                .thenByDescending { it.height }
                .thenByDescending { it.durationSec ?: 0.0 }
                .thenByDescending { it.bandwidth ?: 0L }
        } else {
            compareByDescending<DetectedStream> { it.isMainPlayer }
                .thenByDescending { it.playerAreaPx }
                .thenBy { it.isAudio }
                .thenByDescending { it.height }
        }

        val ranked = cleaned.sortedWith(comparator)
        val mainList = mutableListOf<DetectedStream>()
        val otherList = mutableListOf<DetectedStream>()
        for (item in ranked) {
            if (isUncertainVideo(item, ranked)) {
                otherList.add(item)
            } else {
                mainList.add(item)
            }
        }
        // If every video on the page is a main-player trailer (e.g., dedicated trailer page), show the primary one in Main so Main isn't empty
        if (mainList.isEmpty() && otherList.isNotEmpty()) {
            val primaryTrailerIdx = otherList.indexOfFirst { it.isMainPlayer }
            if (primaryTrailerIdx >= 0) {
                mainList.add(otherList.removeAt(primaryTrailerIdx))
            }
        }
        return mainList to otherList
    }

    private val VOLATILE_QUERY_PARAMS = setOf(
        "range", "sq", "bytestart", "byteend", "rn", "rbuf", "ump", "srfvp",
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "fbclid", "gclid", "mc_cid", "mc_eid", "ref", "ts", "t", "timestamp",
        "_", "cb", "cachebuster", "nc", "lmt", "cver", "cpn", "alr"
    )

    /**
     * Normalizes a stream URL by stripping volatile range/chunk/tracking query parameters
     * so identical streams fetched with shifting CDN range tokens collapse into one entry.
     */
    fun normalizeStreamBaseUrl(urlStr: String): String {
        val trimmed = urlStr.trim()
        if (trimmed.isEmpty()) return ""
        return runCatching {
            val uri = Uri.parse(trimmed)
            val scheme = uri.scheme?.lowercase() ?: "https"
            val host = uri.host?.lowercase() ?: ""
            val path = uri.encodedPath ?: ""
            val keptParams = uri.queryParameterNames
                .filter { key ->
                    val k = key.lowercase()
                    k !in VOLATILE_QUERY_PARAMS && !k.startsWith("utm_") && !k.startsWith("_nc_")
                }
                .sorted()
                .mapNotNull { key ->
                    val v = uri.getQueryParameter(key) ?: return@mapNotNull null
                    "$key=$v"
                }
            if (keptParams.isEmpty()) "$scheme://$host$path"
            else "$scheme://$host$path?${keptParams.joinToString("&")}"
        }.getOrElse { trimmed.substringBefore('#') }
    }

    private fun mergeStreamEntry(existing: DetectedStream, incoming: DetectedStream): DetectedStream {
        val bestHeight = maxOf(existing.height, incoming.height)
        val bestSize = when {
            incoming.sizeBytes != null && incoming.sizeBytes > 0L -> incoming.sizeBytes
            else -> existing.sizeBytes
        }
        val bestDuration = incoming.durationSec ?: existing.durationSec
        val bestBandwidth = incoming.bandwidth ?: existing.bandwidth
        val bestAudioUrl = incoming.audioUrl?.takeIf { it.isNotBlank() } ?: existing.audioUrl
        val bestFormat = if (incoming.format.isNotBlank() && incoming.format != "MP4") incoming.format else existing.format
        val bestUrl = incoming.url.ifBlank { existing.url }
        val mergedIsMain = existing.isMainPlayer || incoming.isMainPlayer
        val mergedArea = maxOf(existing.playerAreaPx, incoming.playerAreaPx)
        val mergedUncertain = if (mergedIsMain) {
            existing.isUncertain && incoming.isUncertain
        } else {
            existing.isUncertain || incoming.isUncertain
        }
        val mergedSourceKind = when {
            incoming.sourceKind.isNotBlank() && incoming.isMainPlayer -> incoming.sourceKind
            existing.sourceKind.isNotBlank() -> existing.sourceKind
            else -> incoming.sourceKind
        }
        return existing.copy(
            url = bestUrl,
            label = formatStreamLabel(bestHeight, isAudio = existing.isAudio && incoming.isAudio, format = bestFormat),
            height = bestHeight,
            sizeBytes = bestSize,
            durationSec = bestDuration,
            bandwidth = bestBandwidth,
            format = bestFormat,
            isHls = existing.isHls || incoming.isHls,
            isAudio = existing.isAudio && incoming.isAudio,
            audioUrl = bestAudioUrl,
            isMainPlayer = mergedIsMain,
            playerAreaPx = mergedArea,
            isUncertain = mergedUncertain,
            sourceKind = mergedSourceKind
        )
    }

    /**
     * [FIX-STREAM-DEDUP] Strict byte-size + resolution deduplication & minimum-size enforcement:
     * 1. Immediately drops any video stream < 1 MB or audio stream < 300 KB.
     * 2. Blocks adding a duplicate if an item already has the exact same contentLength (byte size), even with different CDN URLs.
     * 3. Blocks adding a duplicate if an item has the same resolution and a byte size within 1% tolerance.
     * 4. Collapses matching normalized base URLs cleanly.
     */
    fun upsertStream(list: MutableList<DetectedStream>, incoming: DetectedStream): Boolean {
        if (Policy.isBlocked(incoming.url)) return false
        if (RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(incoming.url)) return false
        if (RestrictedMediaPolicy.isDrmUrl(incoming.url)) return false
        if (isBelowMinimumSize(incoming)) return false

        val normIncoming = normalizeStreamBaseUrl(incoming.url)
        val incomingSize = incoming.sizeBytes?.takeIf { it > 0L }

        val matchIdx = list.indexOfFirst { cur ->
            val normCur = normalizeStreamBaseUrl(cur.url)
            val curSize = cur.sizeBytes?.takeIf { it > 0L }
            val sameType = cur.isAudio == incoming.isAudio

            val sameBaseAndRes = sameType &&
                normCur.isNotEmpty() &&
                normCur == normIncoming &&
                (cur.height == incoming.height || cur.height == 0 || incoming.height == 0) &&
                (curSize == null || incomingSize == null || curSize == incomingSize)

            // [FIX-STREAM-DEDUP] Strict exact byte-size match across any CDN URL / query token variation
            val sameExactByteSize = sameType &&
                incomingSize != null &&
                curSize != null &&
                curSize == incomingSize

            // [FIX-STREAM-DEDUP] Same resolution + byte size within 1% tolerance -> block duplicate
            val sameResWithinOnePercent = sameType &&
                incomingSize != null &&
                curSize != null &&
                cur.height > 0 &&
                cur.height == incoming.height &&
                kotlin.math.abs(curSize - incomingSize) * 100L <= maxOf(curSize, incomingSize)

            sameBaseAndRes || sameExactByteSize || sameResWithinOnePercent
        }

        return if (matchIdx >= 0) {
            val merged = mergeStreamEntry(list[matchIdx], incoming)
            if (isBelowMinimumSize(merged)) {
                list.removeAt(matchIdx)
            } else {
                list[matchIdx] = merged
            }
            false
        } else {
            list.add(incoming)
            true
        }
    }

    /**
     * [FIX-STREAM-DEDUP] Strict deduplication + minimum-size filtering per page session.
     */
    fun deduplicateStreams(streams: List<DetectedStream>): List<DetectedStream> {
        val result = mutableListOf<DetectedStream>()
        for (stream in streams) {
            if (!isBelowMinimumSize(stream)) {
                upsertStream(result, stream)
            }
        }
        return result
    }

    /**
     * Strictly deduplicates, filters out tiny KB clips, and sorts detected streams largest-first.
     */
    fun sortStreamsBiggestFirst(streams: List<DetectedStream>): List<DetectedStream> {
        return deduplicateStreams(streams)
            .sortedWith(
                compareBy<DetectedStream> { isPreviewOrAdStream(it) }
                    .thenByDescending { it.isMainPlayer }
                    .thenByDescending { it.playerAreaPx }
                    .thenByDescending { estimatedKnownSizeBytes(it) }
                    .thenBy { it.isAudio }
                    .thenByDescending { it.height }
                    .thenByDescending { it.bandwidth ?: 0L }
            )
    }

    /**
     * Pairs split video + audio tracks from the same page so split-stream sites mux into full MP4.
     */
    fun pairSplitStreams(streams: List<DetectedStream>): List<DetectedStream> {
        val deduped = deduplicateStreams(streams)
        val bestAudio = deduped.filter { it.isAudio }
            .maxByOrNull { effectiveStreamSizeBytes(it) }
            ?.url
        val hasVideoStreams = deduped.any { !it.isAudio }
        val updated = deduped.map { s ->
            if (!s.isAudio && s.audioUrl.isNullOrBlank() && !bestAudio.isNullOrBlank()) {
                s.copy(audioUrl = bestAudio)
            } else s
        }
        // [FIX-STREAM-FILTER] Drop tiny video (<1 MB) and tiny audio (<300 KB; >512 KB when paired with video)
        val filtered = updated.filter { s ->
            if (isBelowMinimumSize(s)) return@filter false
            if (hasVideoStreams && s.isAudio) (s.sizeBytes ?: 0L) >= MIN_AUDIO_SIZE_BYTES else true
        }
        return sortStreamsBiggestFirst(filtered)
    }

    fun isChunkOrRangeUrl(urlStr: String): Boolean {
        val lower = urlStr.lowercase()
        return "bytestart=" in lower ||
            "byteend=" in lower ||
            Regex("([?&]range=\\d+-|/seg-\\d+|/chunk[-_]\\d+|/frag[-_]\\d+|\\.m4s(\\?|$)|\\.ts(\\?|$))")
                .containsMatchIn(lower)
    }

    /**
     * Strictly extracts an explicit resolution token from a URL/attribute string.
     */
    fun inferHeightFromUrlOrNull(u: String): Int? {
        val pMatch = Regex("(?:^|[^0-9])(2160|1440|1080|720|480|360)p(?![a-z0-9])", RegexOption.IGNORE_CASE).find(u)
        if (pMatch != null) return pMatch.groupValues[1].toIntOrNull()

        val sepMatch = Regex("(?:^|[_/=&.-])(2160|1440|1080|720|480|360)(?=[_/.?&-]|$)").find(u)
        if (sepMatch != null) return sepMatch.groupValues[1].toIntOrNull()

        val uhdToken = Regex("(?:^|[_/=&.-])(4k|2160p?)(?:[_/.?&-]|$)", RegexOption.IGNORE_CASE).find(u)
        if (uhdToken != null) return 2160

        return null
    }

    fun inferHeightFromUrl(u: String): Int = inferHeightFromUrlOrNull(u) ?: 0

    fun inferHeightFromBandwidth(bandwidth: Long?): Int {
        if (bandwidth == null || bandwidth <= 0L) return 0
        return when {
            bandwidth >= 10_000_000L -> 2160
            bandwidth >= 6_000_000L -> 1440
            bandwidth >= 3_000_000L -> 1080
            bandwidth >= 1_400_000L -> 720
            bandwidth >= 650_000L -> 480
            else -> 360
        }
    }

    suspend fun probeVideoDimensions(
        urlStr: String,
        referer: String,
        ua: String
    ): Pair<Int, Double?>? = withTimeoutOrNull(4500L) {
        withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                val headers = buildMap {
                    put("User-Agent", ua)
                    if (referer.isNotBlank()) put("Referer", referer)
                    val cookies = runCatching { CookieManager.getInstance().getCookie(urlStr) }.getOrNull()
                    if (!cookies.isNullOrBlank()) put("Cookie", cookies)
                }
                retriever.setDataSource(urlStr, headers)
                val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                val shortSide = when {
                    w > 0 && h > 0 -> snapStandardHeight(minOf(w, h))
                    h > 0 -> snapStandardHeight(h)
                    else -> 0
                }
                if (shortSide > 0 || (durMs != null && durMs > 0L)) {
                    shortSide to durMs?.let { it / 1000.0 }
                } else null
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
    }

    data class StreamHeadProbe(
        val contentLength: Long?,
        val contentType: String
    ) {
        val sizeBytes: Long?
            get() = contentLength

        val isNonMediaDocument: Boolean
            get() {
                val ct = contentType.lowercase()
                return ct.startsWith("text/html") ||
                    ct.startsWith("text/css") ||
                    ct.startsWith("text/javascript") ||
                    ct.startsWith("application/javascript") ||
                    ct.startsWith("application/json") ||
                    ct.startsWith("application/xml") ||
                    ct.startsWith("image/")
            }
    }

    // FIX: Probe both Content-Length and Content-Type so HTML pages, images, or JSON responses are never misclassified as video streams
    fun probeStreamMeta(urlStr: String, referer: String, ua: String): StreamHeadProbe? {
        return runCatching {
            val cookies = runCatching { CookieManager.getInstance().getCookie(urlStr) }.getOrNull()
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                requestMethod = "HEAD"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", ua)
                setRequestProperty("Accept", "*/*")
                setRequestProperty("Accept-Encoding", "identity")
                if (referer.isNotBlank()) setRequestProperty("Referer", referer)
                if (!cookies.isNullOrBlank()) setRequestProperty("Cookie", cookies)
            }
            val headCt = conn.contentType.orEmpty().substringBefore(';').trim().lowercase()
            val len = conn.contentLengthLong
            conn.disconnect()
            if (len > 1024L || headCt.startsWith("text/html") || headCt.startsWith("image/")) {
                return@runCatching StreamHeadProbe(len.takeIf { it > 1024L }, headCt)
            }

            val rConn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", ua)
                setRequestProperty("Accept", "*/*")
                setRequestProperty("Accept-Encoding", "identity")
                setRequestProperty("Range", "bytes=0-0")
                if (referer.isNotBlank()) setRequestProperty("Referer", referer)
                if (!cookies.isNullOrBlank()) setRequestProperty("Cookie", cookies)
            }
            val getCt = rConn.contentType.orEmpty().substringBefore(';').trim().lowercase()
            val cr = rConn.getHeaderField("Content-Range")
            val rLen = rConn.contentLengthLong
            rConn.disconnect()
            val total = cr?.substringAfterLast('/')?.toLongOrNull() ?: rLen.takeIf { it > 1024L }
            StreamHeadProbe(
                contentLength = total?.takeIf { it > 1024L },
                contentType = getCt.ifBlank { headCt }
            )
        }.getOrNull()
    }

    fun probeStreamSize(urlStr: String, referer: String, ua: String): Long? =
        probeStreamMeta(urlStr, referer, ua)?.contentLength

    private fun estimateHlsDuration(variantUrl: String, referer: String, ua: String): Double? {
        return runCatching {
            val cookies = runCatching { CookieManager.getInstance().getCookie(variantUrl) }.getOrNull()
            val conn = (URL(variantUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("User-Agent", ua)
                if (referer.isNotBlank()) setRequestProperty("Referer", referer)
                if (!cookies.isNullOrBlank()) setRequestProperty("Cookie", cookies)
            }
            val text = conn.inputStream.bufferedReader().readText()
            conn.disconnect()
            var totalSec = 0.0
            Regex("#EXTINF:([0-9.]+)").findAll(text).forEach { m ->
                totalSec += m.groupValues[1].toDoubleOrNull() ?: 0.0
            }
            if (totalSec > 0.5) totalSec else null
        }.getOrNull()
    }

    data class HlsParseBundle(
        val streams: List<DetectedStream>,
        val subtitles: List<WebSubtitleTrack>,
        val isDrm: Boolean = false
    )

    // FIX: Reject HLS manifests on blocked streaming domains or encrypted with Widevine/PlayReady/FairPlay DRM (SAMPLE-AES / KEYFORMAT DRM)
    fun parseHlsPlaylistWithSubtitles(masterUrl: String, referer: String, ua: String): HlsParseBundle {
        if (RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(masterUrl, referer)) {
            return HlsParseBundle(emptyList(), emptyList(), isDrm = false)
        }
        return runCatching {
            val cookies = runCatching { CookieManager.getInstance().getCookie(masterUrl) }.getOrNull()
            val conn = (URL(masterUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 8000
                readTimeout = 8000
                setRequestProperty("User-Agent", ua)
                if (referer.isNotBlank()) setRequestProperty("Referer", referer)
                if (!cookies.isNullOrBlank()) setRequestProperty("Cookie", cookies)
            }
            val body = conn.inputStream.bufferedReader().readText()
            conn.disconnect()

            if (RestrictedMediaPolicy.isDrmManifest(body)) {
                return@runCatching HlsParseBundle(emptyList(), emptyList(), isDrm = true)
            }

            if ("#EXT-X-STREAM-INF" !in body && "#EXTINF:" in body) {
                var sec = 0.0
                Regex("#EXTINF:([0-9.]+)").findAll(body).forEach { sec += it.groupValues[1].toDoubleOrNull() ?: 0.0 }
                val h = inferHeightFromUrlOrNull(masterUrl) ?: 0
                val bw = if (h > 0) fallbackBitrateForHeight(h, false) else null
                val estBytes = if (sec > 1.0 && bw != null) ((bw.toDouble() / 8.0) * sec).toLong() else null
                return@runCatching HlsParseBundle(
                    streams = listOf(
                        DetectedStream(
                            url = masterUrl,
                            label = formatStreamLabel(h, isAudio = false, format = "HLS"),
                            height = h,
                            format = "HLS",
                            sizeBytes = estBytes,
                            bandwidth = bw,
                            durationSec = if (sec > 0) sec else null,
                            isHls = true
                        )
                    ),
                    subtitles = emptyList(),
                    isDrm = false
                )
            }

            if ("#EXT-X-STREAM-INF" !in body) return@runCatching HlsParseBundle(emptyList(), emptyList())
            val lines = body.lines().map { it.trim() }
            val result = mutableListOf<DetectedStream>()
            val subtitleList = mutableListOf<WebSubtitleTrack>()
            val baseUri = URL(masterUrl)

            // Parse #EXT-X-MEDIA companion AUDIO groups and SUBTITLES tracks
            val audioGroupUris = mutableMapOf<String, String>()
            var defaultAudioUri: String? = null
            for (line in lines) {
                if (line.startsWith("#EXT-X-MEDIA:")) {
                    val type = Regex("TYPE=([A-Z-]+)", RegexOption.IGNORE_CASE).find(line)?.groupValues?.get(1)?.uppercase()
                    val uri = Regex("URI=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                    val groupId = Regex("GROUP-ID=\"([^\"]+)\"").find(line)?.groupValues?.get(1).orEmpty()
                    val lang = Regex("LANGUAGE=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                    val name = Regex("NAME=\"([^\"]+)\"").find(line)?.groupValues?.get(1)
                    val isDefault = line.contains("DEFAULT=YES", ignoreCase = true)
                    if (!uri.isNullOrBlank()) {
                        val absMedia = runCatching { URL(baseUri, uri).toString() }.getOrDefault(uri)
                        if (type == "AUDIO") {
                            if (groupId.isNotEmpty() && (isDefault || groupId !in audioGroupUris)) {
                                audioGroupUris[groupId] = absMedia
                            }
                            if (defaultAudioUri == null || isDefault) defaultAudioUri = absMedia
                        } else if (type == "SUBTITLES" || type == "CLOSED-CAPTIONS") {
                            val (code, niceName) = SubtitleManager.resolveLanguageName(lang ?: name, absMedia)
                            subtitleList.add(WebSubtitleTrack(absMedia, code, niceName, "VTT"))
                        }
                    }
                }
            }

            var sharedDuration: Double? = null

            for (i in lines.indices) {
                if (lines[i].startsWith("#EXT-X-STREAM-INF:")) {
                    val info = lines[i]
                    val next = lines.getOrNull(i + 1) ?: continue
                    if (next.startsWith("#") || next.isBlank()) continue
                    val abs = URL(baseUri, next).toString()

                    val resMatch = Regex("RESOLUTION=(\\d+)x(\\d+)", RegexOption.IGNORE_CASE).find(info)
                    val bw = Regex("(?:AVERAGE-)?BANDWIDTH=(\\d+)", RegexOption.IGNORE_CASE).find(info)?.groupValues?.get(1)?.toLongOrNull()
                    val audioGroup = Regex("AUDIO=\"([^\"]+)\"").find(info)?.groupValues?.get(1).orEmpty()
                    val companionAudio = audioGroupUris[audioGroup] ?: defaultAudioUri

                    val resH = if (resMatch != null) {
                        val rw = resMatch.groupValues[1].toIntOrNull() ?: 0
                        val rh = resMatch.groupValues[2].toIntOrNull() ?: 0
                        snapStandardHeight(if (rw > 0 && rh > 0) minOf(rw, rh) else rh)
                    } else {
                        inferHeightFromUrlOrNull(info)
                            ?: inferHeightFromUrlOrNull(next)
                            ?: inferHeightFromBandwidth(bw)
                    }

                    if (sharedDuration == null) {
                        sharedDuration = estimateHlsDuration(abs, referer, ua)
                    }
                    val dur = sharedDuration
                    val effectiveBw = bw ?: if (resH > 0) fallbackBitrateForHeight(resH, false) else 1_500_000L
                    val estBytes = if (dur != null) ((effectiveBw.toDouble() / 8.0) * dur).toLong() else null

                    result.add(
                        DetectedStream(
                            url = abs,
                            label = formatStreamLabel(resH, isAudio = false, format = "HLS"),
                            height = resH,
                            format = "HLS",
                            sizeBytes = estBytes,
                            bandwidth = bw,
                            durationSec = dur,
                            isHls = true,
                            audioUrl = companionAudio
                        )
                    )
                }
            }
            HlsParseBundle(sortStreamsBiggestFirst(result), subtitleList.distinctBy { it.url })
        }.getOrDefault(HlsParseBundle(emptyList(), emptyList()))
    }

    fun parseHlsPlaylist(masterUrl: String, referer: String, ua: String): List<DetectedStream> =
        parseHlsPlaylistWithSubtitles(masterUrl, referer, ua).streams

    suspend fun detectFromUrl(
        context: Context,
        inputUrl: String,
        preferredMaxHeight: Int = 9999
    ): Pair<String, List<DetectedStream>> = withContext(Dispatchers.IO) {
        // FIX: Never run video detection on YouTube, paid streaming services, Amazon Prime Video pages, or DRM URLs
        if (Policy.isBlocked(inputUrl) ||
            RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(inputUrl) ||
            RestrictedMediaPolicy.isDrmUrl(inputUrl)
        ) {
            return@withContext "Video" to emptyList<DetectedStream>()
        }
        withTimeoutOrNull(12_000L) {
            val ua = UserAgentProfile.MOBILE_CHROME.resolveUserAgent(context)
            val results = mutableListOf<DetectedStream>()
            var pageTitle = "Video"

            val headCheck = runCatching {
                val conn = (URL(inputUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    requestMethod = "GET"
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("User-Agent", ua)
                    setRequestProperty("Range", "bytes=0-32767")
                }
                val ct = conn.contentType.orEmpty().lowercase()
                val finalUrl = conn.url?.toString() ?: inputUrl
                val cr = conn.getHeaderField("Content-Range")
                val len = cr?.substringAfterLast('/')?.toLongOrNull() ?: conn.contentLengthLong
                val bytes = runCatching { conn.inputStream.readBytes() }.getOrDefault(ByteArray(0))
                val snippet = String(bytes, Charsets.UTF_8)
                conn.disconnect()
                Triple(ct, finalUrl, Pair(len, snippet))
            }.getOrNull()

        if (headCheck != null) {
            val (ct, finalUrl, meta) = headCheck
            val (len, snippet) = meta
            if (RestrictedMediaPolicy.isBlockedMediaOrFrameUrl(finalUrl, inputUrl) ||
                RestrictedMediaPolicy.isDrmUrl(finalUrl) ||
                RestrictedMediaPolicy.isDrmManifest(snippet)
            ) {
                return@withTimeoutOrNull "Video" to emptyList<DetectedStream>()
            }
            if ("mpegurl" in ct || snippet.trimStart().startsWith("#EXTM3U") || ".m3u8" in finalUrl.lowercase()) {
                val hls = parseHlsPlaylist(finalUrl, inputUrl, ua)
                if (hls.isNotEmpty()) {
                    val capped = if (preferredMaxHeight in 1..4000) {
                        hls.filter { it.height <= preferredMaxHeight || it.isAudio }.ifEmpty { hls }
                    } else hls
                    return@withTimeoutOrNull pageTitle to sortStreamsBiggestFirst(capped)
                }
            }
            if (ct.startsWith("video/") || ct.startsWith("audio/") || ("octet-stream" in ct && len > 64 * 1024L)) {
                val isAudio = ct.startsWith("audio/")
                val dimMeta = if (!isAudio) probeVideoDimensions(finalUrl, inputUrl, ua) else null
                val h = if (isAudio) 0 else (dimMeta?.first?.takeIf { it > 0 } ?: inferHeightFromUrl(finalUrl))
                val fmt = if ("webm" in ct) "WEBM" else if (isAudio) "M4A" else "MP4"
                return@withTimeoutOrNull pageTitle to listOf(
                    DetectedStream(
                        url = finalUrl,
                        label = formatStreamLabel(h, isAudio = isAudio, format = fmt),
                        height = h,
                        format = fmt,
                        sizeBytes = len.takeIf { it > 1024L },
                        durationSec = dimMeta?.second,
                        isAudio = isAudio
                    )
                )
            }
            if ("html" in ct) {
                val finalHost = runCatching { Uri.parse(finalUrl).host }.getOrNull()
                Regex("<title[^>]*>([^<]+)</title>", RegexOption.IGNORE_CASE).find(snippet)?.let {
                    pageTitle = sanitizeMediaTitle(it.groupValues[1].trim())
                }
                Regex("https?://[^\\s\"'<>\\\\]+\\.(?:m3u8|mpd|mp4|webm|m4a)(?:\\?[^\\s\"'<>\\\\]*)?", RegexOption.IGNORE_CASE)
                    .findAll(snippet)
                    .map { it.value.replace("\\/", "/") }
                    .distinct()
                    .filterNot { isChunkOrRangeUrl(it) }
                    .filterNot { isAdOrTrackerVideoUrl(it, finalHost) }
                    .take(8)
                    .forEach { cand ->
                        val lowerCand = cand.lowercase()
                        if (".m3u8" in lowerCand) {
                            results.addAll(parseHlsPlaylist(cand, finalUrl, ua))
                        } else if (".mpd" in lowerCand) {
                            results.add(
                                DetectedStream(
                                    url = cand,
                                    label = "Video (DASH MP4)",
                                    height = 0,
                                    format = "DASH"
                                )
                            )
                        } else {
                            val isAud = ".m4a" in lowerCand
                            val metaProbe = probeStreamMeta(cand, finalUrl, ua)
                            if (metaProbe?.isNonMediaDocument == true) return@forEach
                            val sz = metaProbe?.contentLength
                            val dimMeta = if (!isAud) probeVideoDimensions(cand, finalUrl, ua) else null
                            val h = if (isAud) 0 else (dimMeta?.first?.takeIf { it > 0 } ?: inferHeightFromUrl(cand))
                            val fmt = if (".webm" in lowerCand) "WEBM" else if (isAud) "M4A" else "MP4"
                            val stream = DetectedStream(
                                url = cand,
                                label = formatStreamLabel(h, isAudio = isAud, format = fmt),
                                height = h,
                                format = fmt,
                                sizeBytes = sz,
                                durationSec = dimMeta?.second,
                                isAudio = isAud,
                                isUncertain = uncertainVideoRegex.containsMatchIn(cand)
                            )
                            if (!isShortAdClip(stream, finalUrl) && !isBelowMinimumSize(stream)) {
                                results.add(stream)
                            }
                        }
                    }
            }
        }

        // Extractor resolution detection: pairs split DASH/HLS video+audio automatically via yt-dlp + FFmpeg
        runCatching {
            EngineManager.ensureInitialized(context)
            val req = YoutubeDLRequest(inputUrl).apply {
                addOption("--no-playlist")
                addOption("--no-warnings")
                addOption("--no-check-certificate")
                addOption("--skip-download")
                addOption("--socket-timeout", "10")
                addOption("--user-agent", ua)
            }
            val info = YoutubeDL.getInstance().getInfo(req)
            if (!info.title.isNullOrBlank()) pageTitle = sanitizeMediaTitle(info.title!!)

            val formats = info.formats.orEmpty()
            val durationSec = info.duration.takeIf { it > 0 }?.toDouble()

            val bestAudio = formats
                .filter { (it.vcodec == "none" || it.height <= 0) && it.acodec != "none" && !it.url.isNullOrBlank() }
                .maxByOrNull { it.abr }
            val bestAudioBytes: Long = bestAudio?.let { af ->
                af.fileSize.takeIf { it > 0L }
                    ?: af.fileSizeApproximate.takeIf { it > 0L }
                    ?: if (af.tbr > 0 && durationSec != null) ((af.tbr.toLong() * 1000L / 8L) * durationSec).toLong() else null
            } ?: 0L

            val videoFormats = formats.filter { it.height > 0 && it.vcodec != "none" }
            if (videoFormats.isNotEmpty()) {
                val groupedByHeight = videoFormats.groupBy { f ->
                    val shortSide = if (f.width > 0 && f.height > 0) minOf(f.width, f.height) else f.height
                    snapStandardHeight(shortSide)
                }

                groupedByHeight.entries
                    .filter { (h, _) ->
                        h > 0 && (preferredMaxHeight >= 9999 || preferredMaxHeight == 0 || h <= preferredMaxHeight)
                    }
                    .sortedByDescending { it.key }
                    .forEach { (h, list) ->
                        val chosen = list.maxWithOrNull(
                            compareBy<com.yausername.youtubedl_android.mapper.VideoFormat> { it.acodec != "none" }
                                .thenBy { it.ext == "mp4" }
                                .thenBy { it.fileSize.takeIf { s -> s > 0L } ?: it.fileSizeApproximate }
                                .thenBy { it.tbr }
                        ) ?: return@forEach

                        val videoBytes = chosen.fileSize.takeIf { it > 0L }
                            ?: chosen.fileSizeApproximate.takeIf { it > 0L }
                            ?: if (chosen.tbr > 0 && durationSec != null) ((chosen.tbr.toLong() * 1000L / 8L) * durationSec).toLong() else null

                        val totalBytes = if (videoBytes != null && videoBytes > 0L) {
                            if (chosen.acodec == "none") videoBytes + bestAudioBytes else videoBytes
                        } else null

                        val fmtExt = if (chosen.acodec == "none") "MP4" else (chosen.ext ?: "MP4").uppercase()
                        // Remove redundant raw audio-only HTML probe hits when extractor provides full muxed video
                        results.removeAll { it.isAudio && it.url != inputUrl }
                        results.add(
                            DetectedStream(
                                url = inputUrl,
                                label = formatStreamLabel(h, isAudio = false, format = fmtExt),
                                height = h,
                                format = fmtExt,
                                sizeBytes = totalBytes,
                                bandwidth = if (chosen.tbr > 0) chosen.tbr.toLong() * 1000L else null,
                                durationSec = durationSec,
                                audioUrl = if (chosen.acodec == "none") bestAudio?.url else null
                            )
                        )
                    }

                if (bestAudio != null && preferredMaxHeight == 0) {
                    results.add(
                        DetectedStream(
                            url = inputUrl,
                            label = "Audio Only (M4A)",
                            height = 0,
                            format = "M4A",
                            sizeBytes = bestAudioBytes.takeIf { it > 0L },
                            durationSec = durationSec,
                            isAudio = true
                        )
                    )
                }
            } else {
                val reqFormats = info.requestedFormats.orEmpty()
                val reqHeight = if (reqFormats.isNotEmpty()) {
                    reqFormats.maxOf { it.height }
                } else {
                    info.height
                }
                val reqSize = if (reqFormats.isNotEmpty()) {
                    reqFormats.sumOf { it.fileSize.takeIf { s -> s > 0L } ?: it.fileSizeApproximate.takeIf { s -> s > 0L } ?: 0L }
                        .takeIf { it > 0L }
                } else {
                    info.fileSize.takeIf { it > 0L } ?: info.fileSizeApproximate.takeIf { it > 0L }
                }

                val snappedH = snapStandardHeight(reqHeight)
                if (snappedH > 0 && preferredMaxHeight != 0) {
                    results.add(
                        DetectedStream(
                            url = inputUrl,
                            label = formatStreamLabel(snappedH, isAudio = false, format = "MP4"),
                            height = snappedH,
                            format = "MP4",
                            sizeBytes = reqSize,
                            durationSec = durationSec
                        )
                    )
                } else if (preferredMaxHeight == 0) {
                    results.add(
                        DetectedStream(
                            url = inputUrl,
                            label = "Audio Only (M4A)",
                            height = 0,
                            format = "M4A",
                            sizeBytes = null,
                            durationSec = durationSec,
                            isAudio = true
                        )
                    )
                }
            }
            Unit
        }

            // DO NOT CHANGE: Never fabricate a synthetic MP4 entry when results is empty — doing so previously created a phantom "17.2 MB MP4" on every webpage without a video
            val cleanResults = results.filterNot { isShortAdClip(it, inputUrl) || isBelowMinimumSize(it) }
            pageTitle to pairSplitStreams(cleanResults)
        } ?: ("Video" to emptyList())
    }
}
