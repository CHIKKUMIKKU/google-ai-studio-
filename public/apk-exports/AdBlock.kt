package com.example.fastdownloader

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

data class BlockedEvent(
    val domain: String,
    val category: String,
    val reason: String,
    val bytesSaved: Long,
    val timestamp: Long = System.currentTimeMillis()
)

// FIX: Periodic background updater for EasyList, EasyPrivacy, and hosts filter lists (runs every 3 days on connected network)
class FilterListUpdateWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        runCatching {
            AdBlock.forceSyncHosts(applicationContext)
            Result.success()
        }.getOrElse {
            Result.retry()
        }
    }
}

object AdBlock {
    private const val PREFS_NAME = "ad_shield_prefs"
    private const val EASYLIST_URL = "https://easylist.to/easylist/easylist.txt"
    private const val EASYPRIVACY_URL = "https://easylist.to/easylist/easyprivacy.txt"
    private const val UPDATE_INTERVAL_MS = 3L * 24L * 60L * 60L * 1000L // 72 hours

    // FIX: License attribution for EasyList & EasyPrivacy (fetched dynamically at runtime; dual-licensed GPLv3 / CC BY-SA 3.0)
    const val FILTER_LIST_LICENSE_NOTICE =
        "Filter lists: EasyList & EasyPrivacy (dual-licensed under GPLv3 and CC BY-SA 3.0 — easylist.to/pages/licence.html); AdAway / StevenBlack / Peter Lowe community hosts."

    private data class AbpNetworkRule(
        val pattern: String,
        val isException: Boolean,
        val isPrivacyList: Boolean,
        val thirdPartyOnly: Boolean,
        val firstPartyOnly: Boolean,
        val isPopupRule: Boolean,
        val resourceMask: Int, // 0 = any, bitmask: 1=script, 2=image, 4=subdoc, 8=xhr, 16=media
        val includeDomains: Set<String> = emptySet(),
        val excludeDomains: Set<String> = emptySet(),
        val anchorHost: String? = null
    )

    private class CompiledFilterSet(
        val blockDomains: HashSet<String> = HashSet(),
        val thirdPartyBlockDomains: HashSet<String> = HashSet(),
        val privacyDomains: HashSet<String> = HashSet(),
        val privacyThirdPartyDomains: HashSet<String> = HashSet(),
        val popupBlockDomains: HashSet<String> = HashSet(),
        val allowDomains: HashSet<String> = HashSet(),
        val domainBlockRules: HashMap<String, ArrayList<AbpNetworkRule>> = HashMap(),
        val domainAllowRules: HashMap<String, ArrayList<AbpNetworkRule>> = HashMap(),
        val tokenBlockRules: HashMap<String, ArrayList<AbpNetworkRule>> = HashMap(),
        val popupRules: ArrayList<AbpNetworkRule> = ArrayList(),
        val genericCosmeticSelectors: ArrayList<String> = ArrayList(),
        val domainCosmeticSelectors: HashMap<String, ArrayList<String>> = HashMap(),
        val domainCosmeticExceptions: HashMap<String, HashSet<String>> = HashMap(),
        val easyListCount: Int = 0,
        val easyPrivacyCount: Int = 0,
        val cosmeticCount: Int = 0
    ) {
        companion object {
            val EMPTY = CompiledFilterSet()
        }
    }

    @Volatile
    private var compiledFilters: CompiledFilterSet = CompiledFilterSet.EMPTY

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
    var easyListRulesCount by mutableIntStateOf(0)
    var easyPrivacyRulesCount by mutableIntStateOf(0)
    var cosmeticRulesCount by mutableIntStateOf(0)
    var isSyncingLists by mutableStateOf(false)
    var totalBlockedCount by mutableIntStateOf(0)
    var totalBytesSaved by mutableLongStateOf(0L)
    var lastSyncTimestamp by mutableLongStateOf(0L)

    val customBlock = mutableStateListOf<String>()
    val customAllow = mutableStateListOf<String>()
    val recentBlocked = mutableStateListOf<BlockedEvent>()

    fun schedulePeriodicUpdates(context: Context) {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<FilterListUpdateWorker>(3, TimeUnit.DAYS)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                "snagly_filter_lists_sync",
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }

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

        val hostsFile = File(context.filesDir, "hosts.txt")
        val easyListFile = File(context.filesDir, "easylist.txt")
        val easyPrivacyFile = File(context.filesDir, "easyprivacy.txt")

        // Load whatever is cached on disk first so browsing starts fast immediately
        val initialParsedHosts = seedHosts + parseHostsFile(hostsFile)
        dynamicHosts = initialParsedHosts
        val initialCompiled = compileAbpLists(easyListFile, easyPrivacyFile)
        compiledFilters = initialCompiled
        val initialCount = adNetworkHosts.size + popupHosts.size + trackerHosts.size + minerHosts.size +
            initialParsedHosts.size + initialCompiled.easyListCount + initialCompiled.easyPrivacyCount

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
            lastSyncTimestamp = ls
            customBlock.clear()
            customBlock.addAll(cb)
            customAllow.clear()
            customAllow.addAll(ca)
            easyListRulesCount = initialCompiled.easyListCount
            easyPrivacyRulesCount = initialCompiled.easyPrivacyCount
            cosmeticRulesCount = initialCompiled.cosmeticCount
            totalRulesCount = initialCount
        }

        // Refresh EasyList, EasyPrivacy, and hosts in background if missing or older than 72 hours
        val now = System.currentTimeMillis()
        val needsRefresh = !easyListFile.exists() ||
            !easyPrivacyFile.exists() ||
            !hostsFile.exists() ||
            (now - ls > UPDATE_INTERVAL_MS)
        if (needsRefresh) {
            runCatching { forceSyncHosts(context) }
        }
    }

    private fun downloadCachedFilterFile(
        context: Context,
        urlStr: String,
        targetFile: File,
        etagKey: String
    ): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevEtag = prefs.getString(etagKey, null)
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 12000
            readTimeout = 20000
            setRequestProperty("User-Agent", "Snagly-AdShield/5.0")
            if (targetFile.exists() && !prevEtag.isNullOrBlank()) {
                setRequestProperty("If-None-Match", prevEtag)
            }
        }
        return try {
            val code = conn.responseCode
            if (code == 304) return false
            if (code !in 200..299) return false
            val tmp = File(targetFile.parentFile, "${targetFile.name}.tmp")
            conn.inputStream.buffered().use { input ->
                tmp.outputStream().buffered().use { out ->
                    input.copyTo(out, 32 * 1024)
                }
            }
            if (tmp.exists() && tmp.length() > 4096L) {
                tmp.renameTo(targetFile)
                conn.getHeaderField("ETag")?.takeIf { it.isNotBlank() }?.let { etag ->
                    prefs.edit().putString(etagKey, etag).apply()
                }
                true
            } else {
                runCatching { tmp.delete() }
                false
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun streamUrlIntoWriter(urlStr: String, out: java.io.BufferedWriter) {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = true
            connectTimeout = 10000
            readTimeout = 15000
            setRequestProperty("User-Agent", "Snagly-AdShield/5.0")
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

    // FIX: Parse EasyList & EasyPrivacy Adblock Plus rules into O(1) domain/token/cosmetic lookup tables for sub-millisecond filtering
    private fun compileAbpLists(easyListFile: File, easyPrivacyFile: File): CompiledFilterSet {
        val blockDomains = HashSet<String>(24_000)
        val thirdPartyBlockDomains = HashSet<String>(12_000)
        val privacyDomains = HashSet<String>(16_000)
        val privacyThirdPartyDomains = HashSet<String>(12_000)
        val popupBlockDomains = HashSet<String>(2_048)
        val allowDomains = HashSet<String>(4_096)
        val domainBlockRules = HashMap<String, ArrayList<AbpNetworkRule>>(4_096)
        val domainAllowRules = HashMap<String, ArrayList<AbpNetworkRule>>(1_024)
        val tokenBlockRules = HashMap<String, ArrayList<AbpNetworkRule>>(4_096)
        val popupRules = ArrayList<AbpNetworkRule>(512)
        val genericCosmetic = ArrayList<String>(300)
        val genericCosmeticSeen = HashSet<String>(300)
        val domainCosmetic = HashMap<String, ArrayList<String>>(4_096)
        val domainCosmeticExc = HashMap<String, HashSet<String>>(512)
        var easyListCount = 0
        var easyPrivacyCount = 0
        var cosmeticCount = 0

        val simpleDomainRegex = Regex("^[a-z0-9.-]+\\.[a-z]{2,}$")
        val tokenExtractRegex = Regex("[a-z0-9_-]{4,}")

        fun isValidCssSelector(sel: String): Boolean {
            if (sel.length < 3 || sel.length > 180) return false
            if (":has(" in sel || ":-abp-" in sel || ":xpath(" in sel || "{" in sel || "}" in sel) return false
            return true
        }

        fun parseSingleFile(file: File, isPrivacy: Boolean) {
            if (!file.exists()) return
            file.bufferedReader().useLines { lines ->
                lines.forEach { rawLine ->
                    val line = rawLine.trim()
                    if (line.isEmpty() || line.startsWith('!') || line.startsWith('[')) return@forEach

                    // 1. Cosmetic element-hiding & cosmetic exception rules (## / #@#)
                    val excIdx = line.indexOf("#@#")
                    if (excIdx >= 0) {
                        val domainsPart = line.substring(0, excIdx).trim()
                        val selector = line.substring(excIdx + 3).trim()
                        if (domainsPart.isNotEmpty() && isValidCssSelector(selector)) {
                            domainsPart.split(',').forEach { rawDom ->
                                val d = rawDom.trim().lowercase().removePrefix("~")
                                if (d.contains('.')) {
                                    domainCosmeticExc.getOrPut(d) { HashSet() }.add(selector)
                                }
                            }
                        }
                        return@forEach
                    }
                    val hideIdx = line.indexOf("##")
                    if (hideIdx >= 0 && !line.contains("#?#") && !line.contains("#$#")) {
                        val domainsPart = line.substring(0, hideIdx).trim()
                        val selector = line.substring(hideIdx + 2).trim()
                        if (!isValidCssSelector(selector)) return@forEach
                        if (domainsPart.isEmpty()) {
                            if (genericCosmetic.size < 220 && genericCosmeticSeen.add(selector)) {
                                genericCosmetic.add(selector)
                                cosmeticCount++
                                if (isPrivacy) easyPrivacyCount++ else easyListCount++
                            }
                        } else {
                            domainsPart.split(',').forEach { rawDom ->
                                val d = rawDom.trim().lowercase()
                                if (d.isNotEmpty() && !d.startsWith('~') && d.contains('.')) {
                                    val bucket = domainCosmetic.getOrPut(d) { ArrayList(4) }
                                    if (bucket.size < 45) {
                                        bucket.add(selector)
                                        cosmeticCount++
                                    }
                                }
                            }
                            if (isPrivacy) easyPrivacyCount++ else easyListCount++
                        }
                        return@forEach
                    }

                    // 2. Network blocking & exception rules
                    val isException = line.startsWith("@@")
                    val ruleBody = if (isException) line.substring(2) else line
                    if (ruleBody.startsWith('/') && ruleBody.endsWith('/') && ruleBody.length > 2) return@forEach // skip heavy raw regex rules to keep page loads fast

                    val dollarIdx = ruleBody.lastIndexOf('$')
                    val patternPart = (if (dollarIdx > 0) ruleBody.substring(0, dollarIdx) else ruleBody).trim().lowercase()
                    val optionsPart = if (dollarIdx > 0) ruleBody.substring(dollarIdx + 1).trim().lowercase() else ""
                    if (patternPart.length < 4) return@forEach

                    var thirdPartyOnly = false
                    var firstPartyOnly = false
                    var isPopupRule = false
                    var resMask = 0
                    val includeDomains = HashSet<String>(2)
                    val excludeDomains = HashSet<String>(2)
                    var unsupportedOption = false

                    if (optionsPart.isNotEmpty()) {
                        optionsPart.split(',').forEach { opt ->
                            val o = opt.trim()
                            when {
                                o == "third-party" || o == "3p" -> thirdPartyOnly = true
                                o == "~third-party" || o == "1p" -> firstPartyOnly = true
                                o == "popup" -> isPopupRule = true
                                o == "script" -> resMask = resMask or 1
                                o == "image" -> resMask = resMask or 2
                                o == "subdocument" -> resMask = resMask or 4
                                o == "xmlhttprequest" || o == "xhr" || o == "fetch" -> resMask = resMask or 8
                                o == "media" -> resMask = resMask or 16
                                o == "csp" || o == "rewrite" || o == "redirect" || o == "generichide" || o == "elemhide" -> unsupportedOption = true
                                o.startsWith("domain=") -> {
                                    o.substring(7).split('|').forEach { d ->
                                        val cleanD = d.trim()
                                        if (cleanD.startsWith('~') && cleanD.length > 2) {
                                            excludeDomains.add(cleanD.substring(1))
                                        } else if (cleanD.contains('.')) {
                                            includeDomains.add(cleanD)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (unsupportedOption) return@forEach
                    if (isPrivacy) easyPrivacyCount++ else easyListCount++

                    // Fast-path: pure domain rules `||domain.com^`
                    if (patternPart.startsWith("||")) {
                        val afterPipes = patternPart.substring(2)
                        val hostOnly = afterPipes.removeSuffix("^")
                        val isPureHost = !hostOnly.contains('/') && !hostOnly.contains('*') && !hostOnly.contains('^') && simpleDomainRegex.matches(hostOnly)
                        if (isPureHost && includeDomains.isEmpty() && excludeDomains.isEmpty() && resMask == 0 && !firstPartyOnly) {
                            when {
                                isException -> allowDomains.add(hostOnly)
                                isPopupRule -> popupBlockDomains.add(hostOnly)
                                isPrivacy && thirdPartyOnly -> privacyThirdPartyDomains.add(hostOnly)
                                isPrivacy -> privacyDomains.add(hostOnly)
                                thirdPartyOnly -> thirdPartyBlockDomains.add(hostOnly)
                                else -> blockDomains.add(hostOnly)
                            }
                            return@forEach
                        }

                        // Anchored domain + path rule `||domain.com/ads/...`
                        val anchorHost = afterPipes.substringBefore('/').substringBefore('^').substringBefore('*').substringBefore('?')
                        if (simpleDomainRegex.matches(anchorHost)) {
                            val cleanNeedle = afterPipes.replace("^", "").trimEnd('*')
                            val rule = AbpNetworkRule(
                                pattern = cleanNeedle,
                                isException = isException,
                                isPrivacyList = isPrivacy,
                                thirdPartyOnly = thirdPartyOnly,
                                firstPartyOnly = firstPartyOnly,
                                isPopupRule = isPopupRule,
                                resourceMask = resMask,
                                includeDomains = includeDomains,
                                excludeDomains = excludeDomains,
                                anchorHost = anchorHost
                            )
                            if (isPopupRule && !isException) {
                                if (popupRules.size < 1200) popupRules.add(rule)
                            } else if (isException) {
                                domainAllowRules.getOrPut(anchorHost) { ArrayList(2) }.add(rule)
                            } else {
                                domainBlockRules.getOrPut(anchorHost) { ArrayList(2) }.add(rule)
                            }
                            return@forEach
                        }
                    }

                    // General path/token rules (indexed by longest literal token >= 4 chars, capped per bucket for <1ms lookup)
                    if (!isException && patternPart.length >= 6) {
                        val stripped = patternPart.trim('|').replace("^", "")
                        val tokens = tokenExtractRegex.findAll(stripped)
                            .map { it.value }
                            .filter { it !in setOf("http", "https", "www", "html", "index", "assets", "static", "media", "video", "content") }
                            .toList()
                        val bestToken = tokens.maxByOrNull { it.length } ?: return@forEach
                        val rule = AbpNetworkRule(
                            pattern = stripped,
                            isException = false,
                            isPrivacyList = isPrivacy,
                            thirdPartyOnly = thirdPartyOnly,
                            firstPartyOnly = firstPartyOnly,
                            isPopupRule = isPopupRule,
                            resourceMask = resMask,
                            includeDomains = includeDomains,
                            excludeDomains = excludeDomains,
                            anchorHost = null
                        )
                        if (isPopupRule) {
                            if (popupRules.size < 1200) popupRules.add(rule)
                        } else {
                            val bucket = tokenBlockRules.getOrPut(bestToken) { ArrayList(2) }
                            if (bucket.size < 16) bucket.add(rule)
                        }
                    }
                }
            }
        }

        runCatching { parseSingleFile(easyListFile, isPrivacy = false) }
        runCatching { parseSingleFile(easyPrivacyFile, isPrivacy = true) }

        return CompiledFilterSet(
            blockDomains = blockDomains,
            thirdPartyBlockDomains = thirdPartyBlockDomains,
            privacyDomains = privacyDomains,
            privacyThirdPartyDomains = privacyThirdPartyDomains,
            popupBlockDomains = popupBlockDomains,
            allowDomains = allowDomains,
            domainBlockRules = domainBlockRules,
            domainAllowRules = domainAllowRules,
            tokenBlockRules = tokenBlockRules,
            popupRules = popupRules,
            genericCosmeticSelectors = genericCosmetic,
            domainCosmeticSelectors = domainCosmetic,
            domainCosmeticExceptions = domainCosmeticExc,
            easyListCount = easyListCount,
            easyPrivacyCount = easyPrivacyCount,
            cosmeticCount = cosmeticCount
        )
    }

    suspend fun forceSyncHosts(context: Context): Int = withContext(Dispatchers.IO) {
        withContext(Dispatchers.Main) { isSyncingLists = true }
        try {
            val hostsFile = File(context.filesDir, "hosts.txt")
            val easyListFile = File(context.filesDir, "easylist.txt")
            val easyPrivacyFile = File(context.filesDir, "easyprivacy.txt")

            runCatching { downloadCachedFilterFile(context, EASYLIST_URL, easyListFile, "etag_easylist") }
            runCatching { downloadCachedFilterFile(context, EASYPRIVACY_URL, easyPrivacyFile, "etag_easyprivacy") }
            runCatching { downloadHostLists(hostsFile) }

            val now = System.currentTimeMillis()
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putLong("last_sync", now).apply()

            val parsedHosts = parseHostsFile(hostsFile)
            dynamicHosts = parsedHosts
            val compiled = compileAbpLists(easyListFile, easyPrivacyFile)
            compiledFilters = compiled

            val total = adNetworkHosts.size + popupHosts.size + trackerHosts.size + minerHosts.size +
                parsedHosts.size + compiled.easyListCount + compiled.easyPrivacyCount
            withContext(Dispatchers.Main) {
                lastSyncTimestamp = now
                easyListRulesCount = compiled.easyListCount
                easyPrivacyRulesCount = compiled.easyPrivacyCount
                cosmeticRulesCount = compiled.cosmeticCount
                totalRulesCount = total
            }
            total
        } finally {
            withContext(Dispatchers.Main) { isSyncingLists = false }
        }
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

    private fun hostMatchesAny(host: String, domainSet: Set<String>): Boolean {
        if (domainSet.isEmpty()) return false
        var name = host
        while ('.' in name) {
            if (name in domainSet) return true
            name = name.substringAfter('.')
        }
        return false
    }

    private fun inferResourceBit(lowerUrl: String, acceptHeader: String): Int {
        return when {
            ".js" in lowerUrl || "javascript" in acceptHeader -> 1
            ".png" in lowerUrl || ".jpg" in lowerUrl || ".jpeg" in lowerUrl || ".webp" in lowerUrl || ".gif" in lowerUrl || "image/" in acceptHeader -> 2
            ".html" in lowerUrl || "text/html" in acceptHeader -> 4
            ".mp4" in lowerUrl || ".m3u8" in lowerUrl || ".webm" in lowerUrl || "video/" in acceptHeader -> 16
            else -> 8
        }
    }

    private fun abpPatternMatches(lowerUrl: String, pattern: String): Boolean {
        if ('*' !in pattern) return lowerUrl.contains(pattern)
        var pos = 0
        for (part in pattern.split('*')) {
            if (part.isEmpty()) continue
            val idx = lowerUrl.indexOf(part, pos)
            if (idx < 0) return false
            pos = idx + part.length
        }
        return true
    }

    private fun matchesAbpRule(
        rule: AbpNetworkRule,
        pageHostLower: String,
        isThirdParty: Boolean,
        lowerUrl: String,
        resourceBit: Int
    ): Boolean {
        if (rule.thirdPartyOnly && !isThirdParty) return false
        if (rule.firstPartyOnly && isThirdParty) return false
        if (rule.resourceMask != 0 && (rule.resourceMask and resourceBit) == 0) return false
        if (rule.includeDomains.isNotEmpty() && !hostMatchesAny(pageHostLower, rule.includeDomains)) return false
        if (rule.excludeDomains.isNotEmpty() && hostMatchesAny(pageHostLower, rule.excludeDomains)) return false
        return abpPatternMatches(lowerUrl, rule.pattern)
    }

    // FIX: Evaluate EasyList & EasyPrivacy $popup rules specifically for window.open / target="_blank" / redirect attempts
    fun shouldBlockPopup(pageHost: String?, targetUrl: String): BlockedEvent? {
        if (!masterEnabled || !popupsEnabled) return null
        if (isMetaIntegrityDomain(pageHost) || isWhitelisted(pageHost)) return null
        val targetUri = runCatching { Uri.parse(targetUrl) }.getOrNull() ?: return null
        val targetHost = targetUri.host?.lowercase().orEmpty()
        if (targetHost.isBlank()) return null
        if (isMetaIntegrityDomain(targetHost) || isAuthOrCaptchaDomain(targetHost, targetUrl)) return null

        val filters = compiledFilters
        if (hostMatchesAny(targetHost, filters.allowDomains)) return null
        if (hostMatchesAny(targetHost, filters.popupBlockDomains)) {
            return BlockedEvent(targetHost, "EasyList Popup", "EasyList Popup Rule", 36_000L)
        }
        val pageLower = pageHost?.lowercase().orEmpty()
        val isThirdParty = pageLower.isNotEmpty() && rootDomain(pageLower) != rootDomain(targetHost)
        val lowerUrl = targetUrl.lowercase()
        for (rule in filters.popupRules) {
            if (matchesAbpRule(rule, pageLower, isThirdParty, lowerUrl, 4)) {
                return BlockedEvent(targetHost, "EasyList Popup", "EasyList/EasyPrivacy Popup Filter", 36_000L)
            }
        }
        return evaluateRequest(pageHost, targetHost, targetUrl)
    }

    fun evaluateRequest(
        pageHost: String?,
        requestHost: String?,
        fullUrl: String = "",
        acceptHeader: String = ""
    ): BlockedEvent? {
        if (!masterEnabled) return null
        // DO NOT CHANGE: Completely bypass ad-blocker filtering on Meta/Instagram pages and subresources to prevent "Weird Traffic / Prevent Scam" blocks
        if (isMetaIntegrityDomain(pageHost) || isMetaIntegrityDomain(requestHost)) return null
        if (isWhitelisted(pageHost)) return null
        val target = requestHost?.lowercase() ?: return null

        // Never block essential authentication, OAuth, or captcha verification domains/challenges
        if (isAuthOrCaptchaDomain(target, fullUrl)) return null

        val customSet = customBlockSnapshot
        if (customSet.isNotEmpty() && matchSet(target, customSet)) {
            return BlockedEvent(target, "Custom", "Custom Domain Blocklist", 28_000L)
        }

        val pageLower = pageHost?.lowercase().orEmpty()
        val isThirdParty = pageLower.isNotEmpty() && rootDomain(pageLower) != rootDomain(target)
        val lowerUrl = fullUrl.lowercase()
        val resBit = inferResourceBit(lowerUrl, acceptHeader.lowercase())

        // FIX: Check EasyList & EasyPrivacy exception rules (@@) first so site-compatibility overrides are always respected
        val filters = compiledFilters
        if (hostMatchesAny(target, filters.allowDomains)) return null
        run {
            var cur = target
            while ('.' in cur) {
                val allowBucket = filters.domainAllowRules[cur]
                if (allowBucket != null) {
                    for (r in allowBucket) {
                        if (matchesAbpRule(r, pageLower, isThirdParty, lowerUrl, resBit)) return null
                    }
                }
                cur = cur.substringAfter('.')
            }
        }

        if (popupsEnabled && (matchSet(target, popupHosts) || hostMatchesAny(target, filters.popupBlockDomains))) {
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

        // FIX: Fast O(1) EasyList & EasyPrivacy domain lookups
        if (adNetworksEnabled && (hostMatchesAny(target, filters.blockDomains) || (isThirdParty && hostMatchesAny(target, filters.thirdPartyBlockDomains)))) {
            return BlockedEvent(target, "EasyList", "EasyList Ad Filter", 40_000L)
        }
        if (trackersEnabled && (hostMatchesAny(target, filters.privacyDomains) || (isThirdParty && hostMatchesAny(target, filters.privacyThirdPartyDomains)))) {
            return BlockedEvent(target, "EasyPrivacy", "EasyPrivacy Tracker Filter", 22_000L)
        }

        // FIX: Domain-anchored EasyList/EasyPrivacy path rules (`||host/path`)
        if (lowerUrl.isNotEmpty()) {
            var cur = target
            while ('.' in cur) {
                val rules = filters.domainBlockRules[cur]
                if (rules != null) {
                    for (r in rules) {
                        if (r.isPrivacyList && !trackersEnabled) continue
                        if (!r.isPrivacyList && !adNetworksEnabled) continue
                        if (matchesAbpRule(r, pageLower, isThirdParty, lowerUrl, resBit)) {
                            return BlockedEvent(
                                target,
                                if (r.isPrivacyList) "EasyPrivacy" else "EasyList",
                                if (r.isPrivacyList) "EasyPrivacy Path Rule" else "EasyList Path Rule",
                                if (r.isPrivacyList) 22_000L else 38_000L
                            )
                        }
                    }
                }
                cur = cur.substringAfter('.')
            }
        }

        if (adNetworksEnabled && dynamicHosts.isNotEmpty() && matchSet(target, dynamicHosts)) {
            return BlockedEvent(target, "Hosts", "AdAway / StevenBlack / PeterLowe", 36_000L)
        }

        // Never false-positive heuristic-block first-party Search Engine URLs
        if (isSearchEngine(target)) return null

        // FIX: Token-indexed EasyList/EasyPrivacy path rules (extracts tokens from URL path/query only)
        if ((adNetworksEnabled || trackersEnabled) && lowerUrl.isNotEmpty() && filters.tokenBlockRules.isNotEmpty()) {
            val pathPart = lowerUrl.substringAfter("://", "").substringAfter('/', "")
            if (pathPart.length >= 4) {
                var i = 0
                val n = pathPart.length
                while (i < n) {
                    while (i < n && !(pathPart[i].isLetterOrDigit() || pathPart[i] == '_' || pathPart[i] == '-')) i++
                    val start = i
                    while (i < n && (pathPart[i].isLetterOrDigit() || pathPart[i] == '_' || pathPart[i] == '-')) i++
                    if (i - start >= 4) {
                        val tok = pathPart.substring(start, i)
                        val bucket = filters.tokenBlockRules[tok]
                        if (bucket != null) {
                            for (r in bucket) {
                                if (r.isPrivacyList && !trackersEnabled) continue
                                if (!r.isPrivacyList && !adNetworksEnabled) continue
                                if (matchesAbpRule(r, pageLower, isThirdParty, lowerUrl, resBit)) {
                                    return BlockedEvent(
                                        target,
                                        if (r.isPrivacyList) "EasyPrivacy" else "EasyList",
                                        if (r.isPrivacyList) "EasyPrivacy Filter" else "EasyList Filter",
                                        if (r.isPrivacyList) 20_000L else 34_000L
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if ((adNetworksEnabled || popupsEnabled) && fullUrl.isNotEmpty() && suspiciousUrlRegex.containsMatchIn(fullUrl)) {
            return BlockedEvent(target, "Heuristic", "Ad/Popup URL Pattern Blocked", 26_000L)
        }
        return null
    }

    // FIX: Build combined built-in + EasyList generic + site-specific cosmetic CSS rules for fast element hiding (respecting #@# exceptions)
    private fun buildCosmeticCssForHost(pageHost: String?): String {
        val baseSelectors = linkedSetOf(
            "ins.adsbygoogle",
            "[id^=\"google_ads\"]",
            "[id^=\"div-gpt-ad\"]",
            "[data-ad-slot]",
            "[data-ad-client]",
            "[class*=\"taboola\"]",
            "[id*=\"taboola\"]",
            "[class*=\"outbrain\"]",
            "[id*=\"outbrain\"]",
            "[class*=\"popunder\"]",
            "[id*=\"popunder\"]",
            ".ad-banner",
            ".ad-container",
            ".ad-wrapper",
            ".sponsored-banner",
            ".popup-ad-overlay",
            "iframe[src*=\"doubleclick\"]",
            "iframe[src*=\"adsterra\"]",
            "iframe[src*=\"exoclick\"]"
        )
        val filters = compiledFilters
        val hostLower = pageHost?.lowercase().orEmpty()
        val exceptions = HashSet<String>()
        if (hostLower.isNotBlank()) {
            var cur = hostLower
            while ('.' in cur) {
                filters.domainCosmeticExceptions[cur]?.let { exceptions.addAll(it) }
                filters.domainCosmeticSelectors[cur]?.let { sels ->
                    for (s in sels) {
                        if (s !in exceptions) baseSelectors.add(s)
                    }
                }
                cur = cur.substringAfter('.')
            }
        }
        for (s in filters.genericCosmeticSelectors) {
            if (s !in exceptions) baseSelectors.add(s)
        }
        if (exceptions.isNotEmpty()) {
            baseSelectors.removeAll(exceptions)
        }
        return baseSelectors.joinToString(",") +
            "{display:none!important;visibility:hidden!important;height:0!important;width:0!important;overflow:hidden!important;pointer-events:none!important;}"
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
        isTrustedPopupSite: Boolean = false,
        pageHost: String? = null
    ): String {
        val cssLiteral = JSONObject.quote(if (cosmetic) buildCosmeticCssForHost(pageHost) else "")
        return """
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
            var cssText = $cssLiteral;
            var styleEl = document.getElementById('fd-shield-css');
            if(!styleEl){
              styleEl = document.createElement('style');
              styleEl.id = 'fd-shield-css';
              (document.head||document.documentElement).appendChild(styleEl);
            }
            if(styleEl.textContent !== cssText){ styleEl.textContent = cssText; }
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
    }

    // FIX: Passive Widevine/EME observer injected at page start to flag DRM-protected playback on any site without interfering with playback
    fun drmMonitorJs(): String = """
        (function(){
          try{
            var curHref=(location && location.href || '').split('#')[0];
            if(window.__snaglyDrmHref !== curHref){
              window.__snaglyDrmHref=curHref;
              window.__snaglyDrmDetected=false;
            }
            if(window.__snaglyDrmHooked) return;
            window.__snaglyDrmHooked=true;
            function markDrm(){
              try{
                window.__snaglyDrmHref=(location && location.href || '').split('#')[0];
                window.__snaglyDrmDetected=true;
              }catch(e){}
            }
            if(navigator && typeof navigator.requestMediaKeySystemAccess === 'function'){
              var origReq = navigator.requestMediaKeySystemAccess.bind(navigator);
              navigator.requestMediaKeySystemAccess = function(keySystem, configs){
                try{
                  var ks = String(keySystem || '').toLowerCase();
                  if(ks.indexOf('widevine')>=0 || ks.indexOf('playready')>=0 || ks.indexOf('fairplay')>=0 || ks.indexOf('clearkey')>=0 || ks.indexOf('com.apple.fps')>=0){
                    markDrm();
                  }
                }catch(e){}
                return origReq(keySystem, configs);
              };
            }
            if(window.HTMLMediaElement && HTMLMediaElement.prototype && typeof HTMLMediaElement.prototype.setMediaKeys === 'function'){
              var origSet = HTMLMediaElement.prototype.setMediaKeys;
              HTMLMediaElement.prototype.setMediaKeys = function(keys){
                try{ if(keys) markDrm(); }catch(e){}
                return origSet.apply(this, arguments);
              };
            }
            document.addEventListener('encrypted', function(){ markDrm(); }, true);
          }catch(e){}
        })();
    """.trimIndent()

    // FIX: Capture structured video player area/duration/context/DRM metadata + embedded iframe origins and reset SPA fetch/XHR cache on URL changes
    fun streamSnifferJs(): String = """
        (function(){
          try{
            var curHref = (location && location.href || '').split('#')[0];
            if(window.__snaglyDrmHref !== curHref){
              window.__snaglyDrmHref = curHref;
              window.__snaglyDrmDetected = false;
            }
            if(!window.__snaglyHooked){
              window.__snaglyMedia=[];
              window.__snaglyMediaHref=curHref;
              var of=window.fetch;
              if(of){
                window.fetch=function(){
                  try{
                    var nowH=(location && location.href || '').split('#')[0];
                    if(window.__snaglyMediaHref !== nowH){ window.__snaglyMedia=[]; window.__snaglyMediaHref=nowH; }
                    var u=(arguments[0]&&arguments[0].url)||arguments[0];
                    if(typeof u==='string') window.__snaglyMedia.push(u);
                  }catch(e){}
                  return of.apply(this, arguments);
                };
              }
              var ox=XMLHttpRequest.prototype.open;
              XMLHttpRequest.prototype.open=function(m,u){
                try{
                  var nowH=(location && location.href || '').split('#')[0];
                  if(window.__snaglyMediaHref !== nowH){ window.__snaglyMedia=[]; window.__snaglyMediaHref=nowH; }
                  if(typeof u==='string') window.__snaglyMedia.push(u);
                }catch(e){}
                return ox.apply(this, arguments);
              };
              window.__snaglyHooked=true;
            } else if(window.__snaglyMediaHref !== curHref){
              window.__snaglyMedia=[];
              window.__snaglyMediaHref=curHref;
            }

            var players=[];
            var seen={};
            var maxArea=0;
            var drmDetected=!!window.__snaglyDrmDetected;
            var videoEls=document.querySelectorAll('video');
            videoEls.forEach(function(v){
              try{
                if(v.mediaKeys) drmDetected = true;
                var r=v.getBoundingClientRect ? v.getBoundingClientRect() : {width:0,height:0};
                var area=Math.max(0, Math.round((r.width||0)*(r.height||0)));
                if(area > maxArea) maxArea = area;
              }catch(e){}
            });

            function collectMeta(v, srcUrl){
              if(!srcUrl || typeof srcUrl!=='string' || srcUrl.indexOf('http')!==0) return;
              if(seen[srcUrl]) return;
              seen[srcUrl]=true;
              var r=v && v.getBoundingClientRect ? v.getBoundingClientRect() : {width:0,height:0};
              var area=Math.max(0, Math.round((r.width||0)*(r.height||0)));
              var dur=(v && isFinite(v.duration) && v.duration>0) ? v.duration : 0;
              var isMutedLoop=!!(v && v.muted && v.loop && v.autoplay && !v.controls);
              var isVideoDrm=!!(v && v.mediaKeys) || !!window.__snaglyDrmDetected;
              var ctxText='';
              try{
                var p=v;
                for(var d=0; d<4 && p; d++){
                  ctxText += ' ' + (p.id||'') + ' ' + (p.className||'') + ' ' + (p.getAttribute ? (p.getAttribute('aria-label')||p.getAttribute('title')||'') : '');
                  p=p.parentElement;
                }
              }catch(e){}
              var lowCtx=ctxText.toLowerCase();
              var isAdHint=/(\bad\b|ads|advert|sponsor|preroll|midroll|vast|vpaid|ima-|promo-ad)/.test(lowCtx);
              var isTrailerHint=/(trailer|teaser|preview|promo|hero-bg|background-video|bg-video)/.test(lowCtx) || isMutedLoop;
              var isLargest=(area >= 20000 && area >= maxArea * 0.72 && !isAdHint && !isMutedLoop);
              players.push({
                url: srcUrl,
                area: area,
                duration: dur,
                isMain: isLargest,
                isUncertain: isTrailerHint,
                isAd: isAdHint,
                isDrm: isVideoDrm
              });
            }

            videoEls.forEach(function(v){
              var cs=v.currentSrc||v.getAttribute('src');
              if(cs) collectMeta(v, cs);
              v.querySelectorAll('source').forEach(function(s){
                var ss=s.getAttribute('src')||s.src;
                if(ss) collectMeta(v, ss);
              });
            });

            document.querySelectorAll('audio,audio source').forEach(function(el){
              var src=el.currentSrc||el.getAttribute('src');
              if(src && src.indexOf('http')===0 && !seen[src]){
                seen[src]=true;
                players.push({url:src, area:0, duration:0, isMain:false, isUncertain:false, isAd:false, isDrm:!!(el.mediaKeys)});
              }
            });

            var iframeUrls=[];
            document.querySelectorAll('iframe[src]').forEach(function(fr){
              try{
                var s=fr.getAttribute('src')||'';
                if(s){
                  var abs=new URL(s, location.href).href;
                  if(abs.indexOf('http')===0) iframeUrls.push(abs);
                }
              }catch(e){}
            });

            var extraUrls=[];
            function pushExtra(u){
              if(!u||typeof u!=='string'||u.indexOf('http')!==0) return;
              if(seen[u]) return;
              seen[u]=true;
              extraUrls.push(u);
            }
            document.querySelectorAll('a[href]').forEach(function(a){
              var h=a.getAttribute('href')||'';
              if(/\.(m3u8|mpd|mp4|webm|m4a|mp3|mkv|mov)(\?|#|$)/i.test(h)){
                try{ pushExtra(new URL(h, location.href).href); }catch(e){}
              }
            });
            (window.__snaglyMedia||[]).forEach(pushExtra);

            return JSON.stringify({ players: players, extras: extraUrls, drmDetected: drmDetected, iframeUrls: iframeUrls });
          }catch(e){return '{"players":[],"extras":[],"drmDetected":false,"iframeUrls":[]}';}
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
