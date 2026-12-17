package com.example.fastdownloader

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class BlockedEvent(
    val domain: String,
    val category: String,
    val reason: String,
    val bytesSaved: Long,
    val timestamp: Long = System.currentTimeMillis()
)

object AdBlock {
    private const val PREFS_NAME = "ad_shield_prefs"

    private val adNetworkHosts = setOf(
        "doubleclick.net", "googlesyndication.com", "googleadservices.com", "googletagservices.com",
        "adservice.google.com", "pagead2.googlesyndication.com", "tpc.googlesyndication.com",
        "taboola.com", "outbrain.com", "mgid.com", "adnxs.com", "criteo.com", "criteo.net",
        "pubmatic.com", "rubiconproject.com", "openx.net", "casalemedia.com", "amazon-adsystem.com",
        "adroll.com", "adsrvr.org", "media.net", "bidswitch.net", "sharethrough.com",
        "triplelift.com", "indexexchange.com", "smartadserver.com", "yieldmo.com", "teads.tv",
        "zedo.com", "buysellads.com", "carbonads.net", "moatads.com", "2mdn.net", "adform.net",
        "advertising.com", "revcontent.com", "zergnet.com", "nativo.com", "gumgum.com", "sovrn.com",
        "vdo.ai", "playwire.com", "snigelweb.com", "bidgear.com", "33across.com", "adthrive.com",
        "mediavine.com", "ezoic.net", "setupad.com", "pubfuture.com", "optad360.com"
    )

    private val popupHosts = setOf(
        "popads.net", "popcash.net", "propellerads.com", "exoclick.com", "exosrv.com",
        "juicyads.com", "adsterra.com", "profitablecpmrate.com", "highperformanceformat.com",
        "effectivegatecpm.com", "trafficjunky.net", "onclickads.net", "onclickperformance.com",
        "hilltopads.net", "hilltopads.com", "clickadu.com", "adcash.com", "popmyads.com", "bidvertiser.com",
        "revenuehits.com", "ero-advertising.com", "trafficfactory.biz", "monetag.com",
        "galaksion.com", "tsyndicate.com", "realsrv.com", "magsrv.com", "alwingulla.com",
        "otieu.com", "tzegilo.com", "pushame.com", "a-ads.com", "trafficstars.com",
        "adsco.re", "adspyglass.com", "shorte.st", "adf.ly", "clk.sh", "ouo.io",
        "linkvertise.com", "work.ink", "shrtfly.com", "1xbet.com", "mostbet.com", "melbet.com",
        "betterbanners.org", "topcreativeformat.com", "acscdn.com", "bmcdn6.com", "wpadmngr.com",
        "adskeeper.com", "mnaspm.com", "4dsply.com", "doublepimp.com", "trafficforce.com",
        "dtscout.com", "bongacams.com", "livejasmin.com", "stripchat.com", "chaturbate.com"
    )

    private val trackerHosts = setOf(
        "google-analytics.com", "googletagmanager.com", "hotjar.com", "mixpanel.com",
        "amplitude.com", "segment.io", "segment.com", "quantserve.com", "scorecardresearch.com",
        "omtrdc.net", "demdex.net", "krxd.net", "bluekai.com", "clarity.ms", "mc.yandex.ru",
        "connect.facebook.net", "analytics.tiktok.com", "ads-twitter.com", "analytics.twitter.com",
        "px.ads.linkedin.com", "snap.licdn.com", "ct.pinterest.com", "tr.snapchat.com",
        "newrelic.com", "nr-data.net", "fullstory.com", "heap.io", "crazyegg.com", "branch.io",
        "adjust.com", "appsflyer.com", "onesignal.com", "pushengage.com"
    )

    private val minerHosts = setOf(
        "coinhive.com", "coin-hive.com", "jsecoin.com", "crypto-loot.com",
        "cryptoloot.pro", "webminepool.com", "minero.cc", "authedmine.com"
    )

    private val searchEngines = setOf(
        "google.com", "bing.com", "duckduckgo.com", "yahoo.com", "yandex.com", "brave.com"
    )

    private val trustedPopupHosts = setOf(
        "google.com", "accounts.google.com", "myaccount.google.com", "youtube.com", "youtu.be",
        "microsoft.com", "login.microsoftonline.com", "live.com", "office.com",
        "apple.com", "appleid.apple.com", "idmsa.apple.com", "icloud.com",
        "github.com", "gitlab.com", "bitbucket.org",
        "paypal.com", "stripe.com", "checkout.stripe.com", "razorpay.com",
        "cloudflare.com", "challenges.cloudflare.com", "hcaptcha.com", "recaptcha.net",
        "reddit.com", "instagram.com", "facebook.com", "meta.com", "x.com", "twitter.com",
        "vimeo.com", "dailymotion.com", "archive.org", "blender.org",
        "twitch.tv", "discord.com", "wikipedia.org", "amazon.com", "netflix.com", "spotify.com"
    )

    // [FIX-AUTH-WHITELIST] Essential authentication, OAuth, social login, and captcha domains that must NEVER be blocked
    // so Sign in with Google, Instagram, X/Twitter, Facebook, Apple, and anti-bot challenges always succeed.
    private val authAndCaptchaHosts = setOf(
        "google.com", "gstatic.com", "googleapis.com", "recaptcha.net", "recaptcha.google.com",
        "apis.google.com", "accounts.google.com", "myaccount.google.com", "ogs.google.com",
        "accounts.youtube.com", "googleusercontent.com", "gvt1.com", "gvt2.com",
        "instagram.com", "www.instagram.com", "i.instagram.com", "cdninstagram.com", "accountscenter.instagram.com",
        "facebook.com", "m.facebook.com", "www.facebook.com", "web.facebook.com",
        "l.facebook.com", "lm.facebook.com", "graph.facebook.com", "accountscenter.facebook.com",
        "fbsbx.com", "fbcdn.net", "meta.com", "auth.meta.com",
        "x.com", "twitter.com", "twimg.com", "abs.twimg.com", "pbs.twimg.com", "api.x.com", "api.twitter.com",
        "arkoselabs.com", "funcaptcha.com", "geetest.com",
        "hcaptcha.com", "js.hcaptcha.com", "assets.hcaptcha.com", "newassets.hcaptcha.com", "imgs.hcaptcha.com",
        "cloudflare.com", "challenges.cloudflare.com", "cf-assets.com",
        "apple.com", "appleid.apple.com", "idmsa.apple.com", "gsa.apple.com", "iforgot.apple.com", "mzstatic.com",
        "login.microsoftonline.com", "login.live.com", "account.live.com", "account.microsoft.com",
        "auth0.com", "okta.com", "firebaseapp.com", "web.app", "amazoncognito.com",
        "clerk.accounts.dev", "clerk.dev", "supabase.co", "b2clogin.com", "onelogin.com",
        "duosecurity.com", "login.yahoo.com", "passport.twitch.tv", "id.twitch.tv",
        "steamcommunity.com", "epicgames.com", "linkedin.com",
        "stripe.com", "js.stripe.com", "checkout.stripe.com", "paypal.com", "paypalobjects.com",
        "github.com", "reddit.com", "discord.com"
    )

    // [FIX-IG-META] Zero-tamper Meta/Instagram domain list: bypass ALL ad-blocker filtering, header/query stripping,
    // and JS script injection so Meta's anti-scam / integrity checks treat Snagly as a clean mobile Chrome browser.
    private val metaIntegrityHosts = setOf(
        "instagram.com",
        "cdninstagram.com",
        "facebook.com",
        "fbcdn.net",
        "fbsbx.com",
        "meta.com"
    )

    private val loginAuthUrlRegex = Regex(
        "(/oauth|/openid|/saml|/sso|/login|/signin|/sign-in|/sign_in|/auth/|/authorize|/callback|/session|" +
            "[?&](code|state|id_token|access_token|oauth_token|redirect_uri|return_to|continue)=)",
        RegexOption.IGNORE_CASE
    )

    private val loginAuthSubdomainRegex = Regex(
        "^(accounts|login|signin|auth|sso|id|oauth|identity|passport)\\.",
        RegexOption.IGNORE_CASE
    )

    private val trackingParams = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content", "utm_id",
        "fbclid", "gclid", "dclid", "msclkid", "mc_cid", "mc_eid", "yclid", "_ga", "_gl",
        "igshid", "ref_src", "spm", "si"
    )

    private val suspiciousUrlRegex = Regex(
        "(/popunder|/pop\\.js|/afu\\.php|/vast[?/]|/vpaid|/prebid|/pagead/|/ads/|" +
            "doubleclick|googlesyndication|adsterra|exoclick|popads|propellerads|monetag|tsyndicate|" +
            "subid=|zoneid=|clickid=|bannerid=)",
        RegexOption.IGNORE_CASE
    )

    private val suspiciousTlds = setOf("xyz", "top", "click", "cfd", "sbs", "icu", "buzz", "cyou", "cam")

    @Volatile
    private var dynamicHosts: Set<String> = emptySet()

    @Volatile
    private var customBlockSnapshot: Set<String> = emptySet()

    @Volatile
    private var customAllowSnapshot: Set<String> = emptySet()

    var masterEnabled by mutableStateOf(true)
    var adNetworksEnabled by mutableStateOf(true)
    var trackersEnabled by mutableStateOf(true)
    var popupsEnabled by mutableStateOf(true)
    var strictRedirectLock by mutableStateOf(true)
    var cosmeticEnabled by mutableStateOf(true)
    var paramCleanerEnabled by mutableStateOf(true)

    var totalRulesCount by mutableIntStateOf(
        adNetworkHosts.size + popupHosts.size + trackerHosts.size + minerHosts.size
    )
    var totalBlockedCount by mutableIntStateOf(0)
    var totalBytesSaved by mutableLongStateOf(0L)
    var lastSyncTimestamp by mutableLongStateOf(0L)

    val customBlock = mutableStateListOf<String>()
    val customAllow = mutableStateListOf<String>()
    val recentBlocked = mutableStateListOf<BlockedEvent>()

    suspend fun load(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val m = prefs.getBoolean("master", true)
        val an = prefs.getBoolean("ad_networks", true)
        val tr = prefs.getBoolean("trackers", true)
        val po = prefs.getBoolean("popups", true)
        val sr = prefs.getBoolean("strict_redirect", true)
        val co = prefs.getBoolean("cosmetic", true)
        val pc = prefs.getBoolean("param_cleaner", true)
        val tb = prefs.getInt("total_blocked", 0)
        val tbs = prefs.getLong("total_bytes", 0L)
        val ls = prefs.getLong("last_sync", 0L)
        val cb = prefs.getStringSet("custom_block", emptySet()).orEmpty().sorted()
        val ca = prefs.getStringSet("custom_allow", emptySet()).orEmpty().sorted()

        customBlockSnapshot = cb.toSet()
        customAllowSnapshot = ca.toSet()

        val seedHosts = runCatching {
            val loaded = HashSet<String>(128)
            context.assets.open("adaway_hosts_seed.txt").bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    val t = line.trim()
                    if (t.startsWith("0.0.0.0") || t.startsWith("127.0.0.1")) {
                        val domain = t.split(Regex("\\s+")).getOrNull(1)?.trim()?.lowercase().orEmpty()
                        if (domain.contains('.')) loaded.add(domain)
                    }
                }
            }
            loaded
        }.getOrDefault(emptySet())

        val file = File(context.filesDir, "hosts.txt")
        var syncedNow = ls
        if (!file.exists() || System.currentTimeMillis() - file.lastModified() > 604_800_000L) {
            runCatching { downloadHostLists(file) }
            syncedNow = System.currentTimeMillis()
            prefs.edit().putLong("last_sync", syncedNow).apply()
        }
        val parsed = seedHosts + parseHostsFile(file)
        dynamicHosts = parsed
        val count = adNetworkHosts.size + popupHosts.size + trackerHosts.size + minerHosts.size + parsed.size

        withContext(Dispatchers.Main) {
            masterEnabled = m
            adNetworksEnabled = an
            trackersEnabled = tr
            popupsEnabled = po
            strictRedirectLock = sr
            cosmeticEnabled = co
            paramCleanerEnabled = pc
            totalBlockedCount = tb
            totalBytesSaved = tbs
            lastSyncTimestamp = syncedNow
            customBlock.clear()
            customBlock.addAll(cb)
            customAllow.clear()
            customAllow.addAll(ca)
            totalRulesCount = count
        }
    }

    private fun streamUrlIntoWriter(urlStr: String, out: java.io.BufferedWriter) {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 10000
            readTimeout = 15000
            setRequestProperty("User-Agent", "Snagly-AdShield/4.2")
        }
        if (conn.responseCode in 200..299) {
            conn.inputStream.bufferedReader().useLines { lines ->
                lines.forEach { line ->
                    val t = line.trim()
                    if (t.startsWith("0.0.0.0") || t.startsWith("127.0.0.1")) {
                        out.write(t)
                        out.newLine()
                    }
                }
            }
        }
        conn.disconnect()
    }

    private fun downloadHostLists(file: File) {
        val temp = File(file.parentFile, "hosts.tmp")
        temp.bufferedWriter().use { writer ->
            // 1. AdAway Official Unified Hosts
            runCatching { streamUrlIntoWriter("https://adaway.org/hosts.txt", writer) }
            // 2. StevenBlack Unified Hosts
            runCatching { streamUrlIntoWriter("https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts", writer) }
            // 3. Peter Lowe Ad & Tracking Server List
            runCatching { streamUrlIntoWriter("https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext", writer) }
        }
        if (temp.exists() && temp.length() > 1000L) {
            temp.renameTo(file)
        }
    }

    suspend fun forceSyncHosts(context: Context): Int = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, "hosts.txt")
        downloadHostLists(file)
        val now = System.currentTimeMillis()
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putLong("last_sync", now).apply()
        val parsed = parseHostsFile(file)
        dynamicHosts = parsed
        val total = adNetworkHosts.size + popupHosts.size + trackerHosts.size + minerHosts.size + parsed.size
        withContext(Dispatchers.Main) {
            lastSyncTimestamp = now
            totalRulesCount = total
        }
        parsed.size
    }

    private fun parseHostsFile(file: File): Set<String> {
        if (!file.exists()) return emptySet()
        val loaded = HashSet<String>(120_000)
        val ws = Regex("\\s+")
        file.bufferedReader().useLines { lines ->
            lines.forEach { line ->
                val t = line.trim()
                if (t.startsWith("0.0.0.0") || t.startsWith("127.0.0.1")) {
                    val parts = t.split(ws, limit = 3)
                    val domain = parts.getOrNull(1)?.substringBefore('#')?.trim()?.lowercase().orEmpty()
                    if (domain.contains('.') && domain != "0.0.0.0" && domain != "localhost" && domain != "localhost.localdomain") {
                        loaded.add(domain)
                    }
                }
            }
        }
        return loaded
    }

    fun savePreferences(context: Context) {
        customBlockSnapshot = HashSet(customBlock)
        customAllowSnapshot = HashSet(customAllow)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean("master", masterEnabled)
            .putBoolean("ad_networks", adNetworksEnabled)
            .putBoolean("trackers", trackersEnabled)
            .putBoolean("popups", popupsEnabled)
            .putBoolean("strict_redirect", strictRedirectLock)
            .putBoolean("cosmetic", cosmeticEnabled)
            .putBoolean("param_cleaner", paramCleanerEnabled)
            .putInt("total_blocked", totalBlockedCount)
            .putLong("total_bytes", totalBytesSaved)
            .putStringSet("custom_block", HashSet(customBlockSnapshot))
            .putStringSet("custom_allow", HashSet(customAllowSnapshot))
            .apply()
    }

    fun addCustomBlock(context: Context, rawDomain: String) {
        val clean = rawDomain.trim().lowercase().removePrefix("https://").removePrefix("http://").substringBefore('/')
        if (clean.isNotEmpty() && clean !in customBlock) {
            customBlock.add(0, clean)
            savePreferences(context)
        }
    }

    fun removeCustomBlock(context: Context, domain: String) {
        customBlock.remove(domain)
        savePreferences(context)
    }

    fun toggleWhitelist(context: Context, rawDomain: String): Boolean {
        val clean = rawDomain.trim().lowercase().removePrefix("https://").removePrefix("http://").substringBefore('/')
        if (clean.isEmpty()) return false
        val added = if (clean in customAllow) {
            customAllow.remove(clean)
            false
        } else {
            customAllow.add(0, clean)
            true
        }
        savePreferences(context)
        return added
    }

    fun isWhitelisted(host: String?): Boolean {
        var name = host?.lowercase() ?: return false
        val allowSet = customAllowSnapshot
        while ('.' in name) {
            if (name in allowSet) return true
            name = name.substringAfter('.')
        }
        return false
    }

    fun isSearchEngine(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        if (h == "adservice.google.com" || h.endsWith(".doubleclick.net") || h == "googleadservices.com" || h.endsWith(".googlesyndication.com")) {
            return false
        }
        val r = rootDomain(h)
        if (r in searchEngines) return true
        if (h == "gstatic.com" || h.endsWith(".gstatic.com")) return true
        if (h == "googleusercontent.com" || h.endsWith(".googleusercontent.com")) return true
        if (h == "googleapis.com" || h.endsWith(".googleapis.com")) return true
        return h == "google.com" || h.contains(".google.") || h.startsWith("google.")
    }

    fun isAuthOrCaptchaDomain(host: String?, fullUrl: String = ""): Boolean {
        val h = host?.lowercase()?.trim() ?: return false
        // Keep known ad/popup domains blocked even if they mimic login paths
        if (h == "adservice.google.com" || matchSet(h, adNetworkHosts) || matchSet(h, popupHosts)) return false
        if (matchSet(h, authAndCaptchaHosts) || isSearchEngine(h)) return true
        if (loginAuthSubdomainRegex.containsMatchIn(h)) return true
        // Allow Meta login SDK script while still blocking pixel beacons
        if (h == "connect.facebook.net" && ("sdk.js" in fullUrl.lowercase() || "xfbml" in fullUrl.lowercase())) {
            return true
        }
        val lowerUrl = fullUrl.lowercase()
        if (lowerUrl.isNotEmpty() &&
            ("/cdn-cgi/challenge-platform" in lowerUrl ||
                "/cdn-cgi/turnstile" in lowerUrl ||
                "recaptcha/api" in lowerUrl ||
                "hcaptcha.com/1/api" in lowerUrl ||
                loginAuthUrlRegex.containsMatchIn(lowerUrl))
        ) {
            return true
        }
        return false
    }

    // [FIX-IG-META] True for Instagram / Facebook / Meta origins where zero request tampering and zero JS injection must apply
    fun isMetaIntegrityDomain(host: String?): Boolean {
        val h = host?.lowercase()?.trim() ?: return false
        return matchSet(h, metaIntegrityHosts)
    }

    fun isTrustedPopupSite(host: String?): Boolean {
        val h = host?.lowercase() ?: return false
        if (isMetaIntegrityDomain(h)) return true
        if (isSearchEngine(h)) return true
        if (isWhitelisted(h)) return true
        if (isAuthOrCaptchaDomain(h)) return true
        return matchSet(h, trustedPopupHosts)
    }

    fun rootDomain(host: String?): String {
        val parts = host?.lowercase()?.split('.')?.filter { it.isNotBlank() } ?: return ""
        return if (parts.size >= 2) "${parts[parts.size - 2]}.${parts.last()}" else host.orEmpty()
    }

    fun isSuspiciousRedirectDomain(host: String?): Boolean {
        val tld = host?.lowercase()?.substringAfterLast('.') ?: return false
        return tld in suspiciousTlds
    }

    private fun matchSet(host: String, set: Set<String>): Boolean {
        var name = host.lowercase()
        while ('.' in name) {
            if (name in set) return true
            name = name.substringAfter('.')
        }
        return false
    }

    fun evaluateRequest(pageHost: String?, requestHost: String?, fullUrl: String = ""): BlockedEvent? {
        if (!masterEnabled) return null
        // [FIX-IG-META] Completely bypass ad-blocker filtering on Meta/Instagram pages and subresources to prevent "Weird Traffic / Prevent Scam" blocks
        if (isMetaIntegrityDomain(pageHost) || isMetaIntegrityDomain(requestHost)) return null
        if (isWhitelisted(pageHost)) return null
        val target = requestHost?.lowercase() ?: return null

        // Never block essential authentication, OAuth, or captcha verification domains/challenges
        if (isAuthOrCaptchaDomain(target, fullUrl)) return null

        val customSet = customBlockSnapshot
        if (customSet.isNotEmpty() && matchSet(target, customSet)) {
            return BlockedEvent(target, "Custom", "Custom Domain Blocklist", 28_000L)
        }
        if (popupsEnabled && matchSet(target, popupHosts)) {
            return BlockedEvent(target, "Popup", "Popup & Redirect Shield", 34_000L)
        }
        if (trackersEnabled && matchSet(target, trackerHosts)) {
            return BlockedEvent(target, "Tracker", "Analytics & Behavioral Tracker", 18_000L)
        }
        if (matchSet(target, minerHosts)) {
            return BlockedEvent(target, "Miner", "Crypto-Miner Script Blocked", 45_000L)
        }
        if (adNetworksEnabled && matchSet(target, adNetworkHosts)) {
            return BlockedEvent(target, "Ad Network", "Built-in Ad Network Filter", 42_000L)
        }
        if (adNetworksEnabled && dynamicHosts.isNotEmpty() && matchSet(target, dynamicHosts)) {
            return BlockedEvent(target, "Hosts", "AdAway / StevenBlack / PeterLowe", 36_000L)
        }
        // Never false-positive heuristic-block first-party Search Engine URLs
        if (isSearchEngine(target)) return null
        if ((adNetworksEnabled || popupsEnabled) && fullUrl.isNotEmpty() && suspiciousUrlRegex.containsMatchIn(fullUrl)) {
            return BlockedEvent(target, "Heuristic", "Ad/Popup URL Pattern Blocked", 26_000L)
        }
        return null
    }

    fun recordBlocked(context: Context, event: BlockedEvent) {
        totalBlockedCount++
        totalBytesSaved += event.bytesSaved
        recentBlocked.add(0, event)
        if (recentBlocked.size > 150) {
            recentBlocked.removeAt(recentBlocked.lastIndex)
        }
        if (totalBlockedCount % 5 == 0) {
            savePreferences(context)
        }
    }

    fun cleanUrl(rawUrl: String): String {
        if (!masterEnabled || !paramCleanerEnabled) return rawUrl
        return runCatching {
            val uri = Uri.parse(rawUrl)
            val host = uri.host?.lowercase()
            // [FIX-IG-META] Never strip query parameters on Meta/Instagram, search engines, auth/captcha, or signed video URLs
            if (isMetaIntegrityDomain(host) || isSearchEngine(host) || isAuthOrCaptchaDomain(host, rawUrl) || host?.endsWith("youtube.com") == true || host == "youtu.be") {
                return rawUrl
            }
            if (uri.queryParameterNames.none { it.lowercase() in trackingParams }) return rawUrl
            val builder = uri.buildUpon().clearQuery()
            for (name in uri.queryParameterNames) {
                if (name.lowercase() !in trackingParams) {
                    uri.getQueryParameters(name).forEach { builder.appendQueryParameter(name, it) }
                }
            }
            builder.build().toString()
        }.getOrDefault(rawUrl)
    }

    /**
     * [FIX-IG-META] Masks embedded WebView fingerprints at document start for non-Meta sites.
     * Skips Meta/Instagram domains completely so Meta's fraud/integrity telemetry sees an untouched native Chrome Mobile environment.
     */
    fun chromeStealthJs(): String = if (!Policy.STEALTH_JS) "" else """
        (function(){
          try {
            var h = (location && location.hostname || '').toLowerCase();
            if (/(^|\.)(instagram\.com|cdninstagram\.com|facebook\.com|fbcdn\.net|fbsbx\.com|meta\.com)$/.test(h)) {
              return;
            }
          } catch(e) {}
          if(window.__snaglyChromeEnv) return;
          window.__snaglyChromeEnv = true;
          try {
            Object.defineProperty(Navigator.prototype, 'webdriver', {
              get: function(){ return false; },
              configurable: true
            });
          } catch(e) {}
          try {
            if(!window.chrome) {
              Object.defineProperty(window, 'chrome', {
                value: {
                  app: { isInstalled: false, InstallState: { DISABLED: 'disabled', INSTALLED: 'installed', NOT_INSTALLED: 'not_installed' }, RunningState: { CANNOT_RUN: 'cannot_run', READY_TO_RUN: 'ready_to_run', RUNNING: 'running' } },
                  csi: function(){ return {}; },
                  loadTimes: function(){ return {}; }
                },
                writable: true,
                enumerable: true,
                configurable: true
              });
            }
          } catch(e) {}
          try {
            if(!navigator.languages || navigator.languages.length === 0) {
              Object.defineProperty(Navigator.prototype, 'languages', {
                get: function(){ return ['en-US', 'en']; },
                configurable: true
              });
            }
          } catch(e) {}
          try {
            if(window.outerWidth === 0 && window.innerWidth > 0) {
              Object.defineProperty(window, 'outerWidth', { get: function(){ return window.innerWidth || screen.width || 390; }, configurable: true });
            }
            if(window.outerHeight === 0 && window.innerHeight > 0) {
              Object.defineProperty(window, 'outerHeight', { get: function(){ return window.innerHeight || screen.height || 844; }, configurable: true });
            }
          } catch(e) {}
          try {
            if(navigator.permissions && navigator.permissions.query) {
              var origQuery = navigator.permissions.query.bind(navigator.permissions);
              navigator.permissions.query = function(desc) {
                if(desc && desc.name === 'notifications' && typeof Notification !== 'undefined') {
                  return Promise.resolve({ state: Notification.permission === 'denied' ? 'prompt' : Notification.permission, onchange: null });
                }
                return origQuery(desc).catch(function(){ return { state: 'prompt', onchange: null }; });
              };
            }
          } catch(e) {}
        })();
    """.trimIndent()

    fun earlyHardcoreShieldJs(
        cosmetic: Boolean,
        blockPopups: Boolean,
        isSearchEnginePage: Boolean = false,
        isTrustedPopupSite: Boolean = false
    ): String = """
        (function(){
          if(${if (blockPopups && !isSearchEnginePage && !isTrustedPopupSite) "true" else "false"} && !window.__fdHardcoreGuard){
            window.__fdHardcoreGuard=true;
            var origOpen = window.open;
            var fakeWin = { focus:function(){}, blur:function(){}, close:function(){}, closed:false, location:{ href:'about:blank', replace:function(){}, assign:function(){} }, opener:null, postMessage:function(){} };
            try{
              window.open = function(u){
                var s = String(u || '');
                if(!u || /accounts\.google\.com|login\.microsoftonline\.com|appleid\.apple\.com|idmsa\.apple\.com|facebook\.com|instagram\.com|meta\.com|paypal\.com|stripe\.com|razorpay\.com|oauth|openid|authorize|login|signin|auth|captcha|challenge|cloudflare/i.test(s)){
                  return origOpen ? origOpen.apply(window, arguments) : fakeWin;
                }
                return fakeWin;
              };
            }catch(e){}
            document.addEventListener('click',function(ev){
              var el=ev.target;
              if(!el) return;
              var a=el.closest?el.closest('a[target="_blank"]'):null;
              if(a && a.href && a.hostname && a.hostname!==location.hostname){
                var href=a.href.toLowerCase();
                var isAdHref=/popads|popcash|exoclick|adsterra|propellerads|hilltopads|monetag|tsyndicate|doubleclick|googlesyndication|\/popunder|\/afu\.php|zoneid=|bannerid=/.test(href);
                var isHiddenOverlay=(a.innerText||'').trim()==='' && !a.querySelector('img,video,svg,picture');
                if(isAdHref || isHiddenOverlay){
                  ev.preventDefault();
                  ev.stopImmediatePropagation();
                  return;
                }
              }
              try{
                if(el.closest && el.closest('[id*="captcha" i],[class*="captcha" i],[id*="turnstile" i],[class*="turnstile" i],[id*="challenge" i],[class*="auth" i],[class*="login" i],iframe')) return;
                var st=window.getComputedStyle(el);
                var rect=el.getBoundingClientRect ? el.getBoundingClientRect() : null;
                var coversLarge = rect && rect.width > window.innerWidth * 0.45 && rect.height > window.innerHeight * 0.35;
                if(st && (st.position==='fixed' || st.position==='absolute') && parseInt(st.zIndex||'0',10)>999 && (parseFloat(st.opacity)<0.15 || ((el.innerText||'').trim()==='' && !el.querySelector('img,video,svg,picture,iframe') && coversLarge))){
                  ev.preventDefault();
                  ev.stopImmediatePropagation();
                  el.remove();
                }
              }catch(e){}
            },true);
          }
          if(${if (cosmetic) "true" else "false"}){
            if(!document.getElementById('fd-shield-css')){
              var s=document.createElement('style');
              s.id='fd-shield-css';
              s.textContent='ins.adsbygoogle,[id^="google_ads"],[id^="div-gpt-ad"],[data-ad-slot],[data-ad-client],[class*="taboola"],[id*="taboola"],[class*="outbrain"],[id*="outbrain"],[class*="popunder"],[id*="popunder"],.ad-banner,.ad-container,.ad-wrapper,.sponsored-banner,.popup-ad-overlay,iframe[src*="doubleclick"],iframe[src*="adsterra"],iframe[src*="exoclick"]{display:none!important;visibility:hidden!important;height:0!important;width:0!important;overflow:hidden!important;pointer-events:none!important;}';
              (document.head||document.documentElement).appendChild(s);
            }
            if(${if (!isSearchEnginePage && !isTrustedPopupSite) "true" else "false"} && !window.__fdObs && document.documentElement){
              window.__fdObs=true;
              new MutationObserver(function(){
                document.querySelectorAll('div,a,section').forEach(function(el){
                  try{
                    if(el.querySelector && el.querySelector('iframe')) return;
                    var idCls = ((el.id||'') + ' ' + (el.className||'')).toLowerCase();
                    if(/captcha|turnstile|challenge|cf-|auth|login|signin|oauth|modal|dialog/.test(idCls)) return;
                    var st=window.getComputedStyle(el);
                    if(st.position==='fixed' && parseInt(st.zIndex||'0',10)>9999 && (parseFloat(st.opacity)<0.08 || (el.innerText||'').trim()==='')){
                      el.remove();
                    }
                  }catch(e){}
                });
              }).observe(document.documentElement,{childList:true,subtree:true});
            }
          }
        })();
    """.trimIndent()

    // Ports the extension's deepest detection trick: pages hide videos behind fetch/XHR
    // requests and blob: sources, so we hook fetch/XHR once and return both static
    // <video>/<source>/<a> URLs and every media URL the page has requested since load.
    fun streamSnifferJs(): String = """
        (function(){
          try{
            var found=[];
            var seen={};
            function push(u){
              if(!u||typeof u!=='string'||u.indexOf('http')!==0) return;
              if(seen[u]) return;
              seen[u]=true; found.push(u);
            }
            document.querySelectorAll('video,audio,source').forEach(function(el){
              var src=el.currentSrc||el.getAttribute('src');
              if(src) push(src);
            });
            document.querySelectorAll('a[href]').forEach(function(a){
              var h=a.getAttribute('href')||'';
              if(/\.(m3u8|mpd|mp4|webm|m4a|mp3|mkv|mov|ts)(\?|#|$)/i.test(h)){
                try{ push(new URL(h, location.href).href); }catch(e){}
              }
            });
            if(!window.__snaglyHooked){
              window.__snaglyMedia=[];
              var of=window.fetch;
              if(of){
                window.fetch=function(){
                  try{
                    var u=(arguments[0]&&arguments[0].url)||arguments[0];
                    if(typeof u==='string') window.__snaglyMedia.push(u);
                  }catch(e){}
                  return of.apply(this, arguments);
                };
              }
              var ox=XMLHttpRequest.prototype.open;
              XMLHttpRequest.prototype.open=function(m,u){
                try{ if(typeof u==='string') window.__snaglyMedia.push(u); }catch(e){}
                return ox.apply(this, arguments);
              };
              window.__snaglyHooked=true;
            }
            (window.__snaglyMedia||[]).forEach(push);
            return found.join('\n');
          }catch(e){return '';}
        })();
    """.trimIndent()

    fun subtitleSnifferJs(): String = """
        (function(){
          try{
            var tracks=[];
            var seen={};
            function pushTrack(src, lang, label){
              if(!src) return;
              try{ src = new URL(src, location.href).href; }catch(_){}
              if(!src || src.indexOf('http')!==0 || seen[src]) return;
              seen[src]=true;
              tracks.push([src, (lang||'').replace(/\|/g,' '), (label||'').replace(/\|/g,' ')].join('|'));
            }
            document.querySelectorAll('track').forEach(function(t){
              pushTrack(t.getAttribute('src')||t.src, t.getAttribute('srclang'), t.getAttribute('label'));
            });
            document.querySelectorAll('video').forEach(function(v){
              if(v.textTracks){
                for(var i=0;i<v.textTracks.length;i++){
                  var tt=v.textTracks[i];
                  if(tt && tt.id && tt.id.indexOf('http')===0) pushTrack(tt.id, tt.language, tt.label);
                }
              }
            });
            document.querySelectorAll('a[href*=".srt"],a[href*=".vtt"]').forEach(function(a){
              pushTrack(a.href, a.getAttribute('hreflang'), a.innerText);
            });
            return tracks.join('\n');
          }catch(e){return '';}
        })();
    """.trimIndent()

    fun readerModeJs(): String = """
        (function(){
          document.querySelectorAll('nav,footer,header,aside,iframe,ins,.ad-banner').forEach(function(e){e.style.display='none';});
          document.body.style.maxWidth='720px';
          document.body.style.margin='24px auto';
          document.body.style.padding='0 16px';
          document.body.style.lineHeight='1.65';
          document.body.style.background='#07090E';
          document.body.style.color='#E2E8F0';
        })();
    """.trimIndent()
}
