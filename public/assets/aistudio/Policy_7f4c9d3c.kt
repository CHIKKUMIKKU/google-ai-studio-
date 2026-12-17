package com.example.fastdownloader

/** Sites whose terms do not allow downloading. Add to this list as needed. */
object Policy {
    const val STEALTH_JS = false

    private val blocked = listOf(
        "youtube.com", "youtu.be", "youtube-nocookie.com", "googlevideo.com", "youtubei.googleapis.com",
        "instagram.com", "cdninstagram.com", "facebook.com", "fb.watch", "fbcdn.net",
        "tiktok.com", "tiktokcdn.com", "tiktokv.com", "x.com", "twitter.com", "twimg.com",
        "vimeo.com", "vimeocdn.com", "dailymotion.com", "dmcdn.net", "reddit.com", "redd.it",
        "netflix.com", "nflxvideo.net", "primevideo.com", "hotstar.com", "jiocinema.com", "spotify.com"
    )

    fun isBlocked(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val full = if ("://" in url) url else "https://$url"
        val host = runCatching { android.net.Uri.parse(full).host }.getOrNull()?.lowercase()?.trimEnd('.') ?: return false
        return blocked.any { host == it || host.endsWith(".$it") }
    }
}
