export type KotlinArtifactId = 'settings_screen' | 'settings_manager' | 'main_activity_patch';

export interface KotlinArtifact {
  id: KotlinArtifactId;
  fileName: string;
  label: string;
  targetPath: string;
  summary: string;
  code: string;
}

const SETTINGS_SCREEN_KT = `package com.example.fastdownloader

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.webkit.CookieManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

enum class SnaglySettingsRoute(val title: String) {
    ROOT("Settings"),
    TABS_NAV("Tabs & Navigation"),
    PRIVACY_VAULT("Privacy & Vault"),
    MEDIA_DOWNLOADER("Media & Downloader"),
    DISPLAY_LAYOUT("Display & Layout"),
    SITE_PERMISSIONS("Site Permissions"),
    ADVANCED("Advanced Settings"),
    ABOUT("About Snagly")
}

private data class SearchIndexItem(
    val title: String,
    val breadcrumb: String,
    val route: SnaglySettingsRoute,
    val keywords: String
)

private val SnaglySearchCatalog = listOf(
    // Tier 1: Root
    SearchIndexItem("Search Engine", "General", SnaglySettingsRoute.ROOT, "google duckduckgo bing brave yahoo"),
    SearchIndexItem("Home Page", "General", SnaglySettingsRoute.ROOT, "start page blank custom url"),
    SearchIndexItem("Default Browser", "General", SnaglySettingsRoute.ROOT, "default intent apps"),
    SearchIndexItem("Tabs & Navigation", "General", SnaglySettingsRoute.TABS_NAV, "tabs toolbar address bar"),
    SearchIndexItem("Built-in Ad Blocker", "Privacy & Security", SnaglySettingsRoute.ROOT, "adblock adshield ads"),
    SearchIndexItem("Tracking Protection", "Privacy & Security", SnaglySettingsRoute.ROOT, "trackers analytics privacy"),
    SearchIndexItem("Privacy & Vault Settings", "Privacy & Security", SnaglySettingsRoute.PRIVACY_VAULT, "vault pin biometric https"),
    SearchIndexItem("Clear Browsing Data", "Privacy & Security", SnaglySettingsRoute.ROOT, "history cookies cache passwords"),
    SearchIndexItem("Download Location", "Downloads & Media", SnaglySettingsRoute.ROOT, "folder storage path"),
    SearchIndexItem("Download over Wi-Fi Only", "Downloads & Media", SnaglySettingsRoute.ROOT, "wifi mobile data"),
    SearchIndexItem("Video Download Quality", "Downloads & Media", SnaglySettingsRoute.ROOT, "1080p 720p 480p hd"),
    SearchIndexItem("Media & Downloader Controls", "Downloads & Media", SnaglySettingsRoute.MEDIA_DOWNLOADER, "sniffer engine audio"),
    SearchIndexItem("Dark Mode", "Appearance & Display", SnaglySettingsRoute.ROOT, "theme light dark system"),
    SearchIndexItem("Font Size", "Appearance & Display", SnaglySettingsRoute.ROOT, "text zoom slider 75 150"),
    SearchIndexItem("Display & Layout", "Appearance & Display", SnaglySettingsRoute.DISPLAY_LAYOUT, "force dark desktop translate"),
    SearchIndexItem("Site Permissions", "Web & System", SnaglySettingsRoute.SITE_PERMISSIONS, "gps camera mic javascript cookies"),
    SearchIndexItem("Advanced Settings", "Web & System", SnaglySettingsRoute.ADVANCED, "data saver lite user agent reset"),
    SearchIndexItem("About Snagly", "Web & System", SnaglySettingsRoute.ABOUT, "version updates play store legal"),
    // Tier 2: Sub-Menus A-G
    SearchIndexItem("Open Links in External Apps", "Tabs & Navigation", SnaglySettingsRoute.TABS_NAV, "external deep link"),
    SearchIndexItem("Open New Tabs in Background", "Tabs & Navigation", SnaglySettingsRoute.TABS_NAV, "background tabs"),
    SearchIndexItem("Auto-Hibernate Inactive Tabs", "Tabs & Navigation", SnaglySettingsRoute.TABS_NAV, "memory ram sleep"),
    SearchIndexItem("Address Bar Position", "Tabs & Navigation", SnaglySettingsRoute.TABS_NAV, "top bottom url bar"),
    SearchIndexItem("Auto-Hide Toolbar on Scroll", "Tabs & Navigation", SnaglySettingsRoute.TABS_NAV, "toolbar scroll fullscreen"),
    SearchIndexItem("HTTPS-Only Mode", "Privacy & Vault", SnaglySettingsRoute.PRIVACY_VAULT, "ssl tls encryption"),
    SearchIndexItem("Do Not Track Header", "Privacy & Vault", SnaglySettingsRoute.PRIVACY_VAULT, "dnt header"),
    SearchIndexItem("Safe Browsing Warning", "Privacy & Vault", SnaglySettingsRoute.PRIVACY_VAULT, "malware phishing"),
    SearchIndexItem("App Lock / Biometric Vault", "Privacy & Vault", SnaglySettingsRoute.PRIVACY_VAULT, "fingerprint pin lock"),
    SearchIndexItem("Block Screenshots in Incognito", "Privacy & Vault", SnaglySettingsRoute.PRIVACY_VAULT, "recents secure"),
    SearchIndexItem("Clear Data on Exit", "Privacy & Vault", SnaglySettingsRoute.PRIVACY_VAULT, "auto clear quit"),
    SearchIndexItem("Save Passwords", "Privacy & Vault", SnaglySettingsRoute.PRIVACY_VAULT, "credentials autofill"),
    SearchIndexItem("Autofill Forms & Addresses", "Privacy & Vault", SnaglySettingsRoute.PRIVACY_VAULT, "forms address"),
    SearchIndexItem("Smart Video Detection", "Media & Downloader", SnaglySettingsRoute.MEDIA_DOWNLOADER, "sniffer 50mb floating badge"),
    SearchIndexItem("Auto-Detect on All Sites", "Media & Downloader", SnaglySettingsRoute.MEDIA_DOWNLOADER, "hls dash mp4"),
    SearchIndexItem("Simultaneous Downloads", "Media & Downloader", SnaglySettingsRoute.MEDIA_DOWNLOADER, "concurrent 1 2 3 5 files"),
    SearchIndexItem("Smart Resume on Network Drop", "Media & Downloader", SnaglySettingsRoute.MEDIA_DOWNLOADER, "retry resume"),
    SearchIndexItem("Background Audio Play", "Media & Downloader", SnaglySettingsRoute.MEDIA_DOWNLOADER, "screen lock audio"),
    SearchIndexItem("Auto-Play Webpage Videos", "Media & Downloader", SnaglySettingsRoute.MEDIA_DOWNLOADER, "always wifi never"),
    SearchIndexItem("Force Dark Mode on Webpages", "Display & Layout", SnaglySettingsRoute.DISPLAY_LAYOUT, "invert dark web"),
    SearchIndexItem("Desktop Site by Default", "Display & Layout", SnaglySettingsRoute.DISPLAY_LAYOUT, "pc desktop"),
    SearchIndexItem("Show Page Load Progress Bar", "Display & Layout", SnaglySettingsRoute.DISPLAY_LAYOUT, "loading bar"),
    SearchIndexItem("Offer Page Translation", "Display & Layout", SnaglySettingsRoute.DISPLAY_LAYOUT, "translate"),
    SearchIndexItem("Default Translation Language", "Display & Layout", SnaglySettingsRoute.DISPLAY_LAYOUT, "language"),
    SearchIndexItem("Location (GPS)", "Site Permissions", SnaglySettingsRoute.SITE_PERMISSIONS, "gps permission"),
    SearchIndexItem("Camera", "Site Permissions", SnaglySettingsRoute.SITE_PERMISSIONS, "camera permission"),
    SearchIndexItem("Microphone", "Site Permissions", SnaglySettingsRoute.SITE_PERMISSIONS, "mic audio permission"),
    SearchIndexItem("Notifications", "Site Permissions", SnaglySettingsRoute.SITE_PERMISSIONS, "push alerts"),
    SearchIndexItem("JavaScript", "Site Permissions", SnaglySettingsRoute.SITE_PERMISSIONS, "js scripts"),
    SearchIndexItem("Pop-ups & Redirects", "Site Permissions", SnaglySettingsRoute.SITE_PERMISSIONS, "popup block"),
    SearchIndexItem("Third-Party Cookies", "Site Permissions", SnaglySettingsRoute.SITE_PERMISSIONS, "cookies incognito"),
    SearchIndexItem("Data Saver / Lite Mode", "Advanced Settings", SnaglySettingsRoute.ADVANCED, "bandwidth lite"),
    SearchIndexItem("User-Agent String", "Advanced Settings", SnaglySettingsRoute.ADVANCED, "android desktop ios safari"),
    SearchIndexItem("Reset All Settings to Default", "Advanced Settings", SnaglySettingsRoute.ADVANCED, "factory reset")
)

/**
 * Modular 2-Tier Snagly Settings Screen (Material 3)
 * - Grouped inset cards with 16dp corner radius
 * - 56dp minimum row height, 22dp outline icons + 16dp spacing
 * - 0.5dp hairline dividers indented 54dp from left (omitted after last row)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnaglySettingsScreen(
    settings: SettingsManager,
    darkTheme: Boolean,
    onExitSettings: () -> Unit,
    onClearBrowsingData: (history: Boolean, cookies: Boolean, cache: Boolean, passwords: Boolean) -> Unit,
    onOpenVaultPinSetup: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentRoute by remember { mutableStateOf(SnaglySettingsRoute.ROOT) }
    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    // Collected DataStore State
    val searchEngine by settings.searchEngineFlow.collectAsState(initial = SearchEngine.GOOGLE)
    val homePageMode by settings.homePageModeFlow.collectAsState(initial = HomePageMode.SNAGLY_START)
    val customHomeUrl by settings.customHomeUrlFlow.collectAsState(initial = "")
    val downloadLocation by settings.downloadLocationLabelFlow.collectAsState(initial = "Internal/Downloads")
    val wifiOnlyDownloads by settings.wifiOnlyDownloadsFlow.collectAsState(initial = false)
    val videoQuality by settings.videoDownloadQualityFlow.collectAsState(initial = VideoDownloadQuality.HD_1080P)
    val themeMode by settings.themeModeFlow.collectAsState(initial = AppThemeMode.LIGHT)
    val textZoom by settings.textZoomFlow.collectAsState(initial = 100)

    // AdBlock live state
    var adBlocker by remember { mutableStateOf(AdBlock.masterEnabled) }
    var trackingProtection by remember { mutableStateOf(AdBlock.trackersEnabled) }

    // Sub-Menu A: Tabs & Navigation
    val openLinksExternal by settings.openLinksExternalFlow.collectAsState(initial = true)
    val openTabsBackground by settings.openTabsInBackgroundFlow.collectAsState(initial = false)
    val autoHibernateTabs by settings.autoHibernateTabsFlow.collectAsState(initial = true)
    val addressBarPosition by settings.addressBarPositionFlow.collectAsState(initial = AddressBarPosition.TOP)
    val autoHideToolbar by settings.autoHideToolbarFlow.collectAsState(initial = true)

    // Sub-Menu B: Privacy & Vault
    val httpsOnly by settings.httpsOnlyModeFlow.collectAsState(initial = true)
    val doNotTrack by settings.doNotTrackHeaderFlow.collectAsState(initial = true)
    val safeBrowsing by settings.safeBrowsingWarningFlow.collectAsState(initial = true)
    val biometricLock by settings.biometricLockFlow.collectAsState(initial = false)
    val blockScreenshots by settings.hideInRecentsFlow.collectAsState(initial = true)
    val clearOnExit by settings.clearDataOnExitFlow.collectAsState(initial = false)
    val savePasswords by settings.savePasswordsFlow.collectAsState(initial = true)
    val autofillForms by settings.autofillFormsFlow.collectAsState(initial = true)

    // Sub-Menu C: Media & Downloader
    val smartVideoDetect by settings.smartVideoDetectionFlow.collectAsState(initial = true)
    val autoDetectAllSites by settings.autoDetectAllSitesFlow.collectAsState(initial = false)
    val simultaneousDownloads by settings.simultaneousDownloadsFlow.collectAsState(initial = 3)
    val smartResume by settings.smartResumeFlow.collectAsState(initial = true)
    val backgroundAudio by settings.backgroundPlayFlow.collectAsState(initial = true)
    val autoPlayVideos by settings.autoPlayVideosFlow.collectAsState(initial = AutoPlayPolicy.WIFI_ONLY)

    // Sub-Menu D: Display & Layout
    val forceDarkWeb by settings.forceDarkWebpagesFlow.collectAsState(initial = false)
    val desktopDefault by settings.desktopSiteDefaultFlow.collectAsState(initial = false)
    val showProgressBar by settings.showProgressBarFlow.collectAsState(initial = true)
    val offerTranslation by settings.offerTranslationFlow.collectAsState(initial = true)
    val translateLang by settings.translateLangFlow.collectAsState(initial = "en")

    // Sub-Menu E: Site Permissions
    val permLocation by settings.permLocationFlow.collectAsState(initial = SitePermissionPolicy.ASK_FIRST)
    val permCamera by settings.permCameraFlow.collectAsState(initial = SitePermissionPolicy.ASK_FIRST)
    val permMic by settings.permMicrophoneFlow.collectAsState(initial = SitePermissionPolicy.ASK_FIRST)
    val permNotif by settings.permNotificationsFlow.collectAsState(initial = SitePermissionPolicy.ASK_FIRST)
    val jsEnabled by settings.javascriptEnabledFlow.collectAsState(initial = true)
    var popupsBlocked by remember { mutableStateOf(AdBlock.popupsEnabled) }
    val thirdPartyCookies by settings.thirdPartyCookiesFlow.collectAsState(initial = ThirdPartyCookiesPolicy.BLOCK_INCOGNITO)

    // Sub-Menu F: Advanced
    val dataSaver by settings.dataSaverFlow.collectAsState(initial = false)
    val userAgent by settings.userAgentProfileFlow.collectAsState(initial = UserAgentProfile.MOBILE_CHROME)

    // Active Dialogs / Bottom Sheets
    var showSearchEngineDialog by remember { mutableStateOf(false) }
    var showHomePageDialog by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }
    var showVideoQualityDialog by remember { mutableStateOf(false) }
    var showDarkModeDialog by remember { mutableStateOf(false) }
    var showFontSizeSheet by remember { mutableStateOf(false) }
    var showAddressBarDialog by remember { mutableStateOf(false) }
    var showSimultaneousDialog by remember { mutableStateOf(false) }
    var showAutoPlayDialog by remember { mutableStateOf(false) }
    var showTranslateLangDialog by remember { mutableStateOf(false) }
    var activePermissionKey by remember { mutableStateOf<String?>(null) }
    var showCookiesDialog by remember { mutableStateOf(false) }
    var showUserAgentDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    // Android Storage Access Framework Folder Picker
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val label = uri.lastPathSegment?.substringAfter(":")?.ifBlank { "Internal/Downloads" }
                ?: "Internal/Downloads"
            scope.launch { settings.setDownloadLocation(uri.toString(), "Internal/$label") }
            Toast.makeText(context, "Download folder updated", Toast.LENGTH_SHORT).show()
        }
    }

    BackHandler {
        when {
            searchExpanded -> {
                searchExpanded = false
                searchQuery = ""
            }
            currentRoute != SnaglySettingsRoute.ROOT -> currentRoute = SnaglySettingsRoute.ROOT
            else -> onExitSettings()
        }
    }

    val canvasBg = if (darkTheme) Color(0xFF0B1120) else Color(0xFFF8FAFC)
    val cardBg = if (darkTheme) Color(0xFF0F172A) else Color(0xFFFFFFFF)
    val cardBorder = if (darkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0)
    val dividerColor = if (darkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0)
    val titleColor = if (darkTheme) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val mutedColor = if (darkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)
    val accentColor = if (darkTheme) Color(0xFF3B82F6) else Color(0xFF2563EB)

    Scaffold(
        containerColor = canvasBg,
        topBar = {
            Surface(
                color = canvasBg,
                shadowElevation = 0.dp
            ) {
                Column(modifier = Modifier.statusBarsPadding()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                when {
                                    searchExpanded -> {
                                        searchExpanded = false
                                        searchQuery = ""
                                    }
                                    currentRoute != SnaglySettingsRoute.ROOT -> currentRoute = SnaglySettingsRoute.ROOT
                                    else -> onExitSettings()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Back",
                                tint = titleColor
                            )
                        }

                        if (searchExpanded) {
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                cursorBrush = SolidColor(accentColor),
                                textStyle = TextStyle(
                                    color = titleColor,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp),
                                decorationBox = { inner ->
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search settings & sub-menus...",
                                            color = mutedColor,
                                            fontSize = 15.sp
                                        )
                                    }
                                    inner()
                                }
                            )
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Clear", tint = mutedColor)
                                }
                            }
                        } else {
                            Text(
                                text = currentRoute.title,
                                color = titleColor,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp)
                            )
                            if (currentRoute == SnaglySettingsRoute.ROOT) {
                                IconButton(onClick = { searchExpanded = true }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = "Search settings",
                                        tint = titleColor
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                }
            }
        }
    ) { innerPadding ->
        if (searchExpanded) {
            val matches = remember(searchQuery) {
                val q = searchQuery.trim().lowercase()
                if (q.isEmpty()) SnaglySearchCatalog.take(12)
                else SnaglySearchCatalog.filter {
                    it.title.lowercase().contains(q) ||
                        it.breadcrumb.lowercase().contains(q) ||
                        it.keywords.contains(q)
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                item {
                    InsetSettingsCard(
                        title = "Search Results (\${matches.size})",
                        cardBg = cardBg,
                        borderColor = cardBorder,
                        accentColor = accentColor,
                        dividerColor = dividerColor,
                        rows = matches.map { item ->
                            {
                                SettingsRow(
                                    icon = Icons.Outlined.Search,
                                    title = item.title,
                                    subtitle = item.breadcrumb,
                                    showChevron = true,
                                    titleColor = titleColor,
                                    mutedColor = mutedColor,
                                    onClick = {
                                        searchExpanded = false
                                        searchQuery = ""
                                        currentRoute = item.route
                                    }
                                )
                            }
                        }
                    )
                }
            }
        } else {
            AnimatedContent(
                targetState = currentRoute,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                transitionSpec = {
                    if (targetState != SnaglySettingsRoute.ROOT) {
                        (slideInHorizontally { it / 4 } + fadeIn()) togetherWith
                            (slideOutHorizontally { -it / 6 } + fadeOut())
                    } else {
                        (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith
                            (slideOutHorizontally { it / 6 } + fadeOut())
                    }
                },
                label = "snagly_settings_tier_nav"
            ) { route ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (route) {
                        // TIER 1: ROOT SCREEN (EXACTLY 5 GROUPED INSET CARDS)
                        SnaglySettingsRoute.ROOT -> {
                            item {
                                InsetSettingsCard(
                                    title = "General",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Search,
                                                title = "Search Engine",
                                                value = searchEngine.displayName,
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { showSearchEngineDialog = true }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Home,
                                                title = "Home Page",
                                                value = when (homePageMode) {
                                                    HomePageMode.SNAGLY_START -> "Snagly Start"
                                                    HomePageMode.BLANK -> "Blank Page"
                                                    HomePageMode.CUSTOM -> customHomeUrl.ifBlank { "Custom URL" }
                                                },
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { showHomePageDialog = true }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Public,
                                                title = "Default Browser",
                                                value = "Set Default",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = {
                                                    runCatching {
                                                        context.startActivity(
                                                            Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                                                        )
                                                    }
                                                }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Tab,
                                                title = "Tabs & Navigation",
                                                subtitle = "Toolbar position, background tabs",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { currentRoute = SnaglySettingsRoute.TABS_NAV }
                                            )
                                        }
                                    )
                                )
                            }

                            item {
                                InsetSettingsCard(
                                    title = "Privacy & Security",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.Shield,
                                                title = "Built-in Ad Blocker",
                                                subtitle = "Block ads and pop-up networks",
                                                checked = adBlocker,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = {
                                                    adBlocker = it
                                                    AdBlock.masterEnabled = it
                                                    AdBlock.savePreferences(context)
                                                }
                                            )
                                        },
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.VisibilityOff,
                                                title = "Tracking Protection",
                                                subtitle = "Strip analytics & cross-site trackers",
                                                checked = trackingProtection,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = {
                                                    trackingProtection = it
                                                    AdBlock.trackersEnabled = it
                                                    AdBlock.savePreferences(context)
                                                }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Lock,
                                                title = "Privacy & Vault Settings",
                                                subtitle = "HTTPS-Only, biometric lock, autofill",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { currentRoute = SnaglySettingsRoute.PRIVACY_VAULT }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.DeleteSweep,
                                                title = "Clear Browsing Data",
                                                subtitle = "History, cookies, cache, passwords",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { showClearDataDialog = true }
                                            )
                                        }
                                    )
                                )
                            }

                            item {
                                InsetSettingsCard(
                                    title = "Downloads & Media",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Folder,
                                                title = "Download Location",
                                                value = downloadLocation,
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { folderPicker.launch(null) }
                                            )
                                        },
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.Wifi,
                                                title = "Download over Wi-Fi Only",
                                                checked = wifiOnlyDownloads,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setWifiOnlyDownloads(it) } }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.HighQuality,
                                                title = "Video Download Quality",
                                                value = videoQuality.shortLabel,
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { showVideoQualityDialog = true }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Download,
                                                title = "Media & Downloader Controls",
                                                subtitle = "Video sniffer, engine & playback",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { currentRoute = SnaglySettingsRoute.MEDIA_DOWNLOADER }
                                            )
                                        }
                                    )
                                )
                            }

                            item {
                                InsetSettingsCard(
                                    title = "Appearance & Display",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.DarkMode,
                                                title = "Dark Mode",
                                                value = themeMode.label,
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { showDarkModeDialog = true }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.FormatSize,
                                                title = "Font Size",
                                                value = "$textZoom%",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { showFontSizeSheet = true }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Palette,
                                                title = "Display & Layout",
                                                subtitle = "Force dark pages, desktop mode, language",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { currentRoute = SnaglySettingsRoute.DISPLAY_LAYOUT }
                                            )
                                        }
                                    )
                                )
                            }

                            item {
                                InsetSettingsCard(
                                    title = "Web & System",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Tune,
                                                title = "Site Permissions",
                                                subtitle = "Location, camera, mic, JavaScript",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { currentRoute = SnaglySettingsRoute.SITE_PERMISSIONS }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.SettingsSuggest,
                                                title = "Advanced Settings",
                                                subtitle = "Data saver, user-agent, reset",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { currentRoute = SnaglySettingsRoute.ADVANCED }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Info,
                                                title = "About Snagly",
                                                value = "v\${BuildConfig.VERSION_NAME}",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { currentRoute = SnaglySettingsRoute.ABOUT }
                                            )
                                        }
                                    )
                                )
                            }
                        }

                        // SUB-MENU A: TABS & NAVIGATION
                        SnaglySettingsRoute.TABS_NAV -> {
                            item {
                                InsetSettingsCard(
                                    title = "Behavior",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.OpenInNew,
                                                title = "Open Links in External Apps",
                                                checked = openLinksExternal,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setOpenLinksExternal(it) } }
                                            )
                                        },
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.AddToQueue,
                                                title = "Open New Tabs in Background",
                                                checked = openTabsBackground,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setOpenTabsInBackground(it) } }
                                            )
                                        },
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.Bedtime,
                                                title = "Auto-Hibernate Inactive Tabs",
                                                checked = autoHibernateTabs,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setAutoHibernateTabs(it) } }
                                            )
                                        }
                                    )
                                )
                            }
                            item {
                                InsetSettingsCard(
                                    title = "Toolbar",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.ViewStream,
                                                title = "Address Bar Position",
                                                value = addressBarPosition.label,
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { showAddressBarDialog = true }
                                            )
                                        },
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.Fullscreen,
                                                title = "Auto-Hide Toolbar on Scroll",
                                                checked = autoHideToolbar,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setAutoHideToolbar(it) } }
                                            )
                                        }
                                    )
                                )
                            }
                        }

                        // SUB-MENU B: PRIVACY & VAULT SETTINGS
                        SnaglySettingsRoute.PRIVACY_VAULT -> {
                            item {
                                InsetSettingsCard(
                                    title = "Protection",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.Https,
                                                title = "HTTPS-Only Mode",
                                                checked = httpsOnly,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setHttpsOnlyMode(it) } }
                                            )
                                        },
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.Security,
                                                title = "Do Not Track Header",
                                                checked = doNotTrack,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setDoNotTrackHeader(it) } }
                                            )
                                        },
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.GppGood,
                                                title = "Safe Browsing Warning",
                                                checked = safeBrowsing,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setSafeBrowsingWarning(it) } }
                                            )
                                        }
                                    )
                                )
                            }
                            item {
                                InsetSettingsCard(
                                    title = "Incognito & Lock",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Fingerprint,
                                                title = "App Lock / Biometric Vault",
                                                subtitle = if (biometricLock) "PIN + Biometric enabled" else "Configure Vault PIN",
                                                value = if (biometricLock) "On" else "Set PIN",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = onOpenVaultPinSetup
                                            )
                                        },
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.NoPhotography,
                                                title = "Block Screenshots in Incognito",
                                                checked = blockScreenshots,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setHideInRecents(it) } }
                                            )
                                        },
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.DeleteOutline,
                                                title = "Clear Data on Exit",
                                                checked = clearOnExit,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setClearDataOnExit(it) } }
                                            )
                                        }
                                    )
                                )
                            }
                            item {
                                InsetSettingsCard(
                                    title = "Autofill",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.Password,
                                                title = "Save Passwords",
                                                checked = savePasswords,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setSavePasswords(it) } }
                                            )
                                        },
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.ContactMail,
                                                title = "Autofill Forms & Addresses",
                                                checked = autofillForms,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setAutofillForms(it) } }
                                            )
                                        }
                                    )
                                )
                            }
                        }

                        // SUB-MENU C: MEDIA & DOWNLOADER CONTROLS
                        SnaglySettingsRoute.MEDIA_DOWNLOADER -> {
                            item {
                                InsetSettingsCard(
                                    title = "Video Sniffer",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.AutoAwesome,
                                                title = "Smart Video Detection",
                                                subtitle = "Show floating download badge on videos >50MB",
                                                checked = smartVideoDetect,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setSmartVideoDetection(it) } }
                                            )
                                        },
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.Radar,
                                                title = "Auto-Detect on All Sites",
                                                checked = autoDetectAllSites,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setAutoDetectAllSites(it) } }
                                            )
                                        }
                                    )
                                )
                            }
                            item {
                                InsetSettingsCard(
                                    title = "Engine",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Downloading,
                                                title = "Simultaneous Downloads",
                                                value = "$simultaneousDownloads files",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { showSimultaneousDialog = true }
                                            )
                                        },
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.Sync,
                                                title = "Smart Resume on Network Drop",
                                                checked = smartResume,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setSmartResume(it) } }
                                            )
                                        }
                                    )
                                )
                            }
                            item {
                                InsetSettingsCard(
                                    title = "Playback",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.Headphones,
                                                title = "Background Audio Play",
                                                subtitle = "Plays audio when screen locks",
                                                checked = backgroundAudio,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setBackgroundPlay(it) } }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.PlayCircle,
                                                title = "Auto-Play Webpage Videos",
                                                value = autoPlayVideos.label,
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { showAutoPlayDialog = true }
                                            )
                                        }
                                    )
                                )
                            }
                        }

                        // SUB-MENU D: DISPLAY & LAYOUT
                        SnaglySettingsRoute.DISPLAY_LAYOUT -> {
                            item {
                                InsetSettingsCard(
                                    title = "Web Rendering",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.Contrast,
                                                title = "Force Dark Mode on Webpages",
                                                checked = forceDarkWeb,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setForceDarkWebpages(it) } }
                                            )
                                        },
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.DesktopWindows,
                                                title = "Desktop Site by Default",
                                                checked = desktopDefault,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setDesktopSiteDefault(it) } }
                                            )
                                        },
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.LinearScale,
                                                title = "Show Page Load Progress Bar",
                                                checked = showProgressBar,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setShowProgressBar(it) } }
                                            )
                                        }
                                    )
                                )
                            }
                            item {
                                InsetSettingsCard(
                                    title = "Language",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.Translate,
                                                title = "Offer Page Translation",
                                                checked = offerTranslation,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setOfferTranslation(it) } }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Language,
                                                title = "Default Translation Language",
                                                value = translateLang.uppercase(),
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { showTranslateLangDialog = true }
                                            )
                                        }
                                    )
                                )
                            }
                        }

                        // SUB-MENU E: SITE PERMISSIONS
                        SnaglySettingsRoute.SITE_PERMISSIONS -> {
                            item {
                                InsetSettingsCard(
                                    title = "Hardware & System",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.LocationOn,
                                                title = "Location (GPS)",
                                                value = permLocation.label,
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { activePermissionKey = "location" }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.PhotoCamera,
                                                title = "Camera",
                                                value = permCamera.label,
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { activePermissionKey = "camera" }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Mic,
                                                title = "Microphone",
                                                value = permMic.label,
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { activePermissionKey = "mic" }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Notifications,
                                                title = "Notifications",
                                                value = permNotif.label,
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { activePermissionKey = "notif" }
                                            )
                                        }
                                    )
                                )
                            }
                            item {
                                InsetSettingsCard(
                                    title = "Content",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.Code,
                                                title = "JavaScript",
                                                checked = jsEnabled,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setJavascriptEnabled(it) } }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Block,
                                                title = "Pop-ups & Redirects",
                                                value = if (popupsBlocked) "Blocked" else "Allowed",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = {
                                                    val next = !popupsBlocked
                                                    popupsBlocked = next
                                                    AdBlock.popupsEnabled = next
                                                    AdBlock.savePreferences(context)
                                                }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Cookie,
                                                title = "Third-Party Cookies",
                                                value = thirdPartyCookies.label,
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { showCookiesDialog = true }
                                            )
                                        }
                                    )
                                )
                            }
                        }

                        // SUB-MENU F: ADVANCED SETTINGS
                        SnaglySettingsRoute.ADVANCED -> {
                            item {
                                InsetSettingsCard(
                                    title = "Network & Compatibility",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsToggleItem(
                                                icon = Icons.Outlined.DataSaverOn,
                                                title = "Data Saver / Lite Mode",
                                                checked = dataSaver,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onCheckedChange = { scope.launch { settings.setDataSaver(it) } }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Devices,
                                                title = "User-Agent String",
                                                value = userAgent.label,
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { showUserAgentDialog = true }
                                            )
                                        }
                                    )
                                )
                            }
                            item {
                                InsetSettingsCard(
                                    title = "Maintenance",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.RestartAlt,
                                                title = "Reset All Settings to Default",
                                                subtitle = "Keeps bookmarks and downloads",
                                                showChevron = true,
                                                destructive = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = { showResetDialog = true }
                                            )
                                        }
                                    )
                                )
                            }
                        }

                        // SUB-MENU G: ABOUT SNAGLY
                        SnaglySettingsRoute.ABOUT -> {
                            item {
                                InsetSettingsCard(
                                    title = "App Info",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Info,
                                                title = "App Version",
                                                value = "v\${BuildConfig.VERSION_NAME}",
                                                showChevron = false,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = {}
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.SystemUpdate,
                                                title = "Check for Updates",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = {
                                                    Toast.makeText(context, "Snagly is up to date", Toast.LENGTH_SHORT).show()
                                                }
                                            )
                                        }
                                    )
                                )
                            }
                            item {
                                InsetSettingsCard(
                                    title = "Community & Legal",
                                    cardBg = cardBg,
                                    borderColor = cardBorder,
                                    accentColor = accentColor,
                                    dividerColor = dividerColor,
                                    rows = listOf(
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.StarOutline,
                                                title = "Rate on Play Store",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = {
                                                    val uri = Uri.parse("market://details?id=\${context.packageName}")
                                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                                }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Share,
                                                title = "Share Snagly App",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = {
                                                    val share = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(Intent.EXTRA_TEXT, "Try Snagly Browser: https://play.google.com/store/apps/details?id=\${context.packageName}")
                                                    }
                                                    context.startActivity(Intent.createChooser(share, "Share Snagly"))
                                                }
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.VerifiedUser,
                                                title = "Privacy Policy",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = {}
                                            )
                                        },
                                        {
                                            SettingsRow(
                                                icon = Icons.Outlined.Description,
                                                title = "Terms of Service",
                                                showChevron = true,
                                                titleColor = titleColor,
                                                mutedColor = mutedColor,
                                                onClick = {}
                                            )
                                        }
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // --- DIALOGS & BOTTOM SHEETS ---

    if (showSearchEngineDialog) {
        RadioOptionDialog(
            title = "Search Engine",
            options = listOf(
                SearchEngine.GOOGLE,
                SearchEngine.DUCKDUCKGO,
                SearchEngine.BING,
                SearchEngine.BRAVE,
                SearchEngine.YAHOO
            ).map { it.displayName },
            selected = searchEngine.displayName,
            onDismiss = { showSearchEngineDialog = false },
            onSelect = { label ->
                val match = SearchEngine.entries.firstOrNull { it.displayName == label } ?: SearchEngine.GOOGLE
                scope.launch { settings.setSearchEngine(match) }
                showSearchEngineDialog = false
            }
        )
    }

    if (showHomePageDialog) {
        var modeDraft by remember { mutableStateOf(homePageMode) }
        var urlDraft by remember { mutableStateOf(customHomeUrl) }
        AlertDialog(
            onDismissRequest = { showHomePageDialog = false },
            title = { Text("Home Page") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HomePageMode.entries.forEach { mode ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { modeDraft = mode }
                                .padding(vertical = 6.dp)
                        ) {
                            RadioButton(selected = modeDraft == mode, onClick = { modeDraft = mode })
                            Spacer(Modifier.width(8.dp))
                            Text(mode.label, fontSize = 14.sp)
                        }
                    }
                    if (modeDraft == HomePageMode.CUSTOM) {
                        OutlinedTextField(
                            value = urlDraft,
                            onValueChange = { urlDraft = it },
                            label = { Text("Custom URL") },
                            placeholder = { Text("https://example.com") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { settings.setHomePage(modeDraft, urlDraft.trim()) }
                    showHomePageDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showHomePageDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showClearDataDialog) {
        var clearHistory by remember { mutableStateOf(true) }
        var clearCookies by remember { mutableStateOf(true) }
        var clearCache by remember { mutableStateOf(true) }
        var clearPasswords by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text("Clear Browsing Data") },
            text = {
                Column {
                    CheckOptionRow("History", clearHistory) { clearHistory = it }
                    CheckOptionRow("Cookies", clearCookies) { clearCookies = it }
                    CheckOptionRow("Cache", clearCache) { clearCache = it }
                    CheckOptionRow("Passwords", clearPasswords) { clearPasswords = it }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onClearBrowsingData(clearHistory, clearCookies, clearCache, clearPasswords)
                    if (clearCookies) CookieManager.getInstance().removeAllCookies(null)
                    showClearDataDialog = false
                }) { Text("Clear", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showVideoQualityDialog) {
        RadioOptionDialog(
            title = "Video Download Quality",
            options = VideoDownloadQuality.entries.map { it.label },
            selected = videoQuality.label,
            onDismiss = { showVideoQualityDialog = false },
            onSelect = { label ->
                val picked = VideoDownloadQuality.entries.first { it.label == label }
                scope.launch { settings.setVideoDownloadQuality(picked) }
                showVideoQualityDialog = false
            }
        )
    }

    if (showDarkModeDialog) {
        RadioOptionDialog(
            title = "Dark Mode",
            options = listOf("System", "Dark", "Light"),
            selected = when (themeMode) {
                AppThemeMode.SYSTEM -> "System"
                AppThemeMode.DARK -> "Dark"
                AppThemeMode.LIGHT -> "Light"
            },
            onDismiss = { showDarkModeDialog = false },
            onSelect = { label ->
                val mode = when (label) {
                    "System" -> AppThemeMode.SYSTEM
                    "Dark" -> AppThemeMode.DARK
                    else -> AppThemeMode.LIGHT
                }
                scope.launch { settings.setThemeMode(mode) }
                showDarkModeDialog = false
            }
        )
    }

    if (showFontSizeSheet) {
        var sliderVal by remember(textZoom) { mutableFloatStateOf(textZoom.toFloat()) }
        ModalBottomSheet(onDismissRequest = { showFontSizeSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .navigationBarsPadding()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Font Size", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text("\${sliderVal.toInt()}%", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = accentColor)
                }
                Spacer(Modifier.height(12.dp))
                Slider(
                    value = sliderVal,
                    onValueChange = { sliderVal = (it / 5f).toInt() * 5f },
                    valueRange = 75f..150f,
                    steps = 14,
                    onValueChangeFinished = {
                        scope.launch { settings.setTextZoom(sliderVal.toInt()) }
                    }
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("75%", fontSize = 12.sp, color = mutedColor)
                    Text("100%", fontSize = 12.sp, color = mutedColor)
                    Text("150%", fontSize = 12.sp, color = mutedColor)
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showAddressBarDialog) {
        RadioOptionDialog(
            title = "Address Bar Position",
            options = AddressBarPosition.entries.map { it.label },
            selected = addressBarPosition.label,
            onDismiss = { showAddressBarDialog = false },
            onSelect = { label ->
                val pos = AddressBarPosition.entries.first { it.label == label }
                scope.launch { settings.setAddressBarPosition(pos) }
                showAddressBarDialog = false
            }
        )
    }

    if (showSimultaneousDialog) {
        RadioOptionDialog(
            title = "Simultaneous Downloads",
            options = listOf("1", "2", "3", "5").map { "$it files" },
            selected = "$simultaneousDownloads files",
            onDismiss = { showSimultaneousDialog = false },
            onSelect = { label ->
                val count = label.substringBefore(" ").toIntOrNull() ?: 3
                scope.launch { settings.setSimultaneousDownloads(count) }
                showSimultaneousDialog = false
            }
        )
    }

    if (showAutoPlayDialog) {
        RadioOptionDialog(
            title = "Auto-Play Webpage Videos",
            options = AutoPlayPolicy.entries.map { it.label },
            selected = autoPlayVideos.label,
            onDismiss = { showAutoPlayDialog = false },
            onSelect = { label ->
                val policy = AutoPlayPolicy.entries.first { it.label == label }
                scope.launch { settings.setAutoPlayVideos(policy) }
                showAutoPlayDialog = false
            }
        )
    }

    if (showTranslateLangDialog) {
        val langs = listOf("en" to "English", "hi" to "Hindi", "es" to "Spanish", "fr" to "French", "ar" to "Arabic")
        RadioOptionDialog(
            title = "Default Translation Language",
            options = langs.map { it.second },
            selected = langs.firstOrNull { it.first == translateLang }?.second ?: "English",
            onDismiss = { showTranslateLangDialog = false },
            onSelect = { label ->
                val code = langs.firstOrNull { it.second == label }?.first ?: "en"
                scope.launch { settings.setTranslateLang(code) }
                showTranslateLangDialog = false
            }
        )
    }

    activePermissionKey?.let { key ->
        val current = when (key) {
            "location" -> permLocation
            "camera" -> permCamera
            "mic" -> permMic
            else -> permNotif
        }
        RadioOptionDialog(
            title = "Site Permission",
            options = SitePermissionPolicy.entries.map { it.label },
            selected = current.label,
            onDismiss = { activePermissionKey = null },
            onSelect = { label ->
                val policy = SitePermissionPolicy.entries.first { it.label == label }
                scope.launch { settings.setSitePermission(key, policy) }
                activePermissionKey = null
            }
        )
    }

    if (showCookiesDialog) {
        RadioOptionDialog(
            title = "Third-Party Cookies",
            options = ThirdPartyCookiesPolicy.entries.map { it.label },
            selected = thirdPartyCookies.label,
            onDismiss = { showCookiesDialog = false },
            onSelect = { label ->
                val policy = ThirdPartyCookiesPolicy.entries.first { it.label == label }
                scope.launch { settings.setThirdPartyCookies(policy) }
                showCookiesDialog = false
            }
        )
    }

    if (showUserAgentDialog) {
        RadioOptionDialog(
            title = "User-Agent String",
            options = listOf(
                UserAgentProfile.MOBILE_CHROME,
                UserAgentProfile.DESKTOP_CHROME,
                UserAgentProfile.IOS_SAFARI
            ).map { it.label },
            selected = userAgent.label,
            onDismiss = { showUserAgentDialog = false },
            onSelect = { label ->
                val profile = UserAgentProfile.entries.firstOrNull { it.label == label } ?: UserAgentProfile.MOBILE_CHROME
                scope.launch { settings.setUserAgentProfile(profile) }
                showUserAgentDialog = false
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset All Settings?") },
            text = { Text("Restores all Snagly settings to default values. Your bookmarks and downloads will not be deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { settings.resetAllSettings() }
                    showResetDialog = false
                    Toast.makeText(context, "Settings reset to defaults", Toast.LENGTH_SHORT).show()
                }) { Text("Reset", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

// --- REUSABLE INSET CARD & 56dp ROW BUILDING BLOCKS ---

@Composable
private fun InsetSettingsCard(
    title: String,
    cardBg: Color,
    borderColor: Color,
    accentColor: Color,
    dividerColor: Color,
    rows: List<@Composable () -> Unit>
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(
            text = title,
            color = accentColor,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 8.dp, bottom = 6.dp)
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = cardBg,
            border = BorderStroke(0.5.dp, borderColor),
            tonalElevation = 0.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                rows.forEachIndexed { index, rowContent ->
                    rowContent()
                    if (index < rows.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 54.dp),
                            thickness = 0.5.dp,
                            color = dividerColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    showChevron: Boolean = false,
    destructive: Boolean = false,
    titleColor: Color,
    mutedColor: Color,
    onClick: () -> Unit
) {
    val contentTint = if (destructive) MaterialTheme.colorScheme.error else titleColor
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (destructive) MaterialTheme.colorScheme.error else mutedColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = contentTint,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = mutedColor,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (!value.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = value,
                color = mutedColor,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showChevron) {
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = mutedColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun SettingsToggleItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    titleColor: Color,
    mutedColor: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = mutedColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = titleColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = mutedColor,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun RadioOptionDialog(
    title: String,
    options: List<String>,
    selected: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                options.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(option) }
                            .padding(vertical = 8.dp)
                    ) {
                        RadioButton(selected = option == selected, onClick = { onSelect(option) })
                        Spacer(Modifier.width(8.dp))
                        Text(option, fontSize = 14.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun CheckOptionRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(vertical = 4.dp)
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 14.sp)
    }
}
`;

const SETTINGS_MANAGER_ADDITIONS_KT = `// =========================================================================
// Add these enums & DataStore keys to your existing SettingsManager.kt
// Package: com.example.fastdownloader
// =========================================================================

// 1. Add YAHOO to your existing SearchEngine enum:
/*
    YAHOO(
        id = "yahoo",
        displayName = "Yahoo",
        shortBadge = "Y!",
        badgeColorHex = 0xFF6001D2,
        searchUrlPrefix = "https://search.yahoo.com/search?p=",
        homeUrl = "https://search.yahoo.com"
    )
*/

// 2. Add IOS_SAFARI to your existing UserAgentProfile enum (and rename MOBILE_CHROME label to "Android Mobile"):
/*
    IOS_SAFARI(
        "iOS Safari",
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_6 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.6 Mobile/15E148 Safari/604.1"
    )
*/

// 3. New strongly-typed enums for the 2-tier Settings hierarchy:

enum class HomePageMode(val id: String, val label: String) {
    SNAGLY_START("snagly_start", "Snagly Start Page"),
    BLANK("blank", "Blank Page"),
    CUSTOM("custom", "Custom URL");
    companion object {
        fun fromId(id: String?) = entries.find { it.id == id } ?: SNAGLY_START
    }
}

enum class VideoDownloadQuality(val id: String, val label: String, val shortLabel: String) {
    ASK("ask", "Ask every time", "Ask"),
    HD_1080P("1080p", "1080p HD", "HD (1080p)"),
    P720("720p", "720p", "720p"),
    P480("480p", "480p", "480p");
    companion object {
        fun fromId(id: String?) = entries.find { it.id == id } ?: HD_1080P
    }
}

enum class AddressBarPosition(val id: String, val label: String) {
    TOP("top", "Top"),
    BOTTOM("bottom", "Bottom");
    companion object {
        fun fromId(id: String?) = entries.find { it.id == id } ?: TOP
    }
}

enum class AutoPlayPolicy(val id: String, val label: String) {
    ALWAYS("always", "Always"),
    WIFI_ONLY("wifi", "Wi-Fi Only"),
    NEVER("never", "Never");
    companion object {
        fun fromId(id: String?) = entries.find { it.id == id } ?: WIFI_ONLY
    }
}

enum class SitePermissionPolicy(val id: String, val label: String) {
    ASK_FIRST("ask", "Ask first"),
    ALLOW("allow", "Allow"),
    BLOCK("block", "Block");
    companion object {
        fun fromId(id: String?) = entries.find { it.id == id } ?: ASK_FIRST
    }
}

enum class ThirdPartyCookiesPolicy(val id: String, val label: String) {
    BLOCK_INCOGNITO("incognito", "Blocked in Incognito"),
    BLOCK_ALL("block", "Block all"),
    ALLOW_ALL("allow", "Allow all");
    companion object {
        fun fromId(id: String?) = entries.find { it.id == id } ?: BLOCK_INCOGNITO
    }
}

// 4. Add these Preference Keys, Flows & Suspend Setters inside class SettingsManager:

    private val homePageModeKey = stringPreferencesKey("home_page_mode")
    private val customHomeUrlKey = stringPreferencesKey("custom_home_url")
    private val downloadLocUriKey = stringPreferencesKey("download_location_uri")
    private val downloadLocLabelKey = stringPreferencesKey("download_location_label")
    private val wifiOnlyKey = booleanPreferencesKey("download_wifi_only")
    private val videoQualityKey = stringPreferencesKey("video_download_quality")

    private val openLinksExtKey = booleanPreferencesKey("open_links_external")
    private val openTabsBgKey = booleanPreferencesKey("open_tabs_background")
    private val autoHibernateKey = booleanPreferencesKey("auto_hibernate_tabs")
    private val addressBarPosKey = stringPreferencesKey("address_bar_position")
    private val autoHideToolbarKey = booleanPreferencesKey("auto_hide_toolbar")

    private val httpsOnlyKey = booleanPreferencesKey("https_only_mode")
    private val doNotTrackKey = booleanPreferencesKey("do_not_track_header")
    private val safeBrowsingKey = booleanPreferencesKey("safe_browsing_warning")
    private val clearOnExitKey = booleanPreferencesKey("clear_data_on_exit")
    private val savePasswordsKey = booleanPreferencesKey("save_passwords")
    private val autofillFormsKey = booleanPreferencesKey("autofill_forms")

    private val smartVideoDetectKey = booleanPreferencesKey("smart_video_detection")
    private val autoDetectAllSitesKey = booleanPreferencesKey("auto_detect_all_sites")
    private val simultaneousDownloadsKey = intPreferencesKey("simultaneous_downloads")
    private val smartResumeKey = booleanPreferencesKey("smart_resume_network_drop")
    private val autoPlayVideosKey = stringPreferencesKey("autoplay_webpage_videos")

    private val forceDarkWebKey = booleanPreferencesKey("force_dark_webpages")
    private val desktopDefaultKey = booleanPreferencesKey("desktop_site_default")
    private val showProgressBarKey = booleanPreferencesKey("show_progress_bar")
    private val offerTranslationKey = booleanPreferencesKey("offer_page_translation")

    private val permLocationKey = stringPreferencesKey("perm_location")
    private val permCameraKey = stringPreferencesKey("perm_camera")
    private val permMicKey = stringPreferencesKey("perm_microphone")
    private val permNotifKey = stringPreferencesKey("perm_notifications")
    private val jsEnabledKey = booleanPreferencesKey("javascript_enabled")
    private val thirdPartyCookiesKey = stringPreferencesKey("third_party_cookies")
    private val dataSaverKey = booleanPreferencesKey("data_saver_lite_mode")

    val homePageModeFlow: Flow<HomePageMode> = context.dataStore.data.map { HomePageMode.fromId(it[homePageModeKey]) }
    val customHomeUrlFlow: Flow<String> = context.dataStore.data.map { it[customHomeUrlKey].orEmpty() }
    val downloadLocationLabelFlow: Flow<String> = context.dataStore.data.map { it[downloadLocLabelKey] ?: "Internal/Downloads" }
    val wifiOnlyDownloadsFlow: Flow<Boolean> = context.dataStore.data.map { it[wifiOnlyKey] ?: false }
    val videoDownloadQualityFlow: Flow<VideoDownloadQuality> = context.dataStore.data.map { VideoDownloadQuality.fromId(it[videoQualityKey]) }

    val openLinksExternalFlow: Flow<Boolean> = context.dataStore.data.map { it[openLinksExtKey] ?: true }
    val openTabsInBackgroundFlow: Flow<Boolean> = context.dataStore.data.map { it[openTabsBgKey] ?: false }
    val autoHibernateTabsFlow: Flow<Boolean> = context.dataStore.data.map { it[autoHibernateKey] ?: true }
    val addressBarPositionFlow: Flow<AddressBarPosition> = context.dataStore.data.map { AddressBarPosition.fromId(it[addressBarPosKey]) }
    val autoHideToolbarFlow: Flow<Boolean> = context.dataStore.data.map { it[autoHideToolbarKey] ?: true }

    val httpsOnlyModeFlow: Flow<Boolean> = context.dataStore.data.map { it[httpsOnlyKey] ?: true }
    val doNotTrackHeaderFlow: Flow<Boolean> = context.dataStore.data.map { it[doNotTrackKey] ?: true }
    val safeBrowsingWarningFlow: Flow<Boolean> = context.dataStore.data.map { it[safeBrowsingKey] ?: true }
    val clearDataOnExitFlow: Flow<Boolean> = context.dataStore.data.map { it[clearOnExitKey] ?: false }
    val savePasswordsFlow: Flow<Boolean> = context.dataStore.data.map { it[savePasswordsKey] ?: true }
    val autofillFormsFlow: Flow<Boolean> = context.dataStore.data.map { it[autofillFormsKey] ?: true }

    val smartVideoDetectionFlow: Flow<Boolean> = context.dataStore.data.map { it[smartVideoDetectKey] ?: true }
    val autoDetectAllSitesFlow: Flow<Boolean> = context.dataStore.data.map { it[autoDetectAllSitesKey] ?: false }
    val simultaneousDownloadsFlow: Flow<Int> = context.dataStore.data.map { (it[simultaneousDownloadsKey] ?: 3).coerceIn(1, 5) }
    val smartResumeFlow: Flow<Boolean> = context.dataStore.data.map { it[smartResumeKey] ?: true }
    val autoPlayVideosFlow: Flow<AutoPlayPolicy> = context.dataStore.data.map { AutoPlayPolicy.fromId(it[autoPlayVideosKey]) }

    val forceDarkWebpagesFlow: Flow<Boolean> = context.dataStore.data.map { it[forceDarkWebKey] ?: false }
    val desktopSiteDefaultFlow: Flow<Boolean> = context.dataStore.data.map { it[desktopDefaultKey] ?: false }
    val showProgressBarFlow: Flow<Boolean> = context.dataStore.data.map { it[showProgressBarKey] ?: true }
    val offerTranslationFlow: Flow<Boolean> = context.dataStore.data.map { it[offerTranslationKey] ?: true }

    val permLocationFlow: Flow<SitePermissionPolicy> = context.dataStore.data.map { SitePermissionPolicy.fromId(it[permLocationKey]) }
    val permCameraFlow: Flow<SitePermissionPolicy> = context.dataStore.data.map { SitePermissionPolicy.fromId(it[permCameraKey]) }
    val permMicrophoneFlow: Flow<SitePermissionPolicy> = context.dataStore.data.map { SitePermissionPolicy.fromId(it[permMicKey]) }
    val permNotificationsFlow: Flow<SitePermissionPolicy> = context.dataStore.data.map { SitePermissionPolicy.fromId(it[permNotifKey]) }
    val javascriptEnabledFlow: Flow<Boolean> = context.dataStore.data.map { it[jsEnabledKey] ?: true }
    val thirdPartyCookiesFlow: Flow<ThirdPartyCookiesPolicy> = context.dataStore.data.map { ThirdPartyCookiesPolicy.fromId(it[thirdPartyCookiesKey]) }
    val dataSaverFlow: Flow<Boolean> = context.dataStore.data.map { it[dataSaverKey] ?: false }

    suspend fun setHomePage(mode: HomePageMode, url: String) = context.dataStore.edit {
        it[homePageModeKey] = mode.id
        it[customHomeUrlKey] = url
    }
    suspend fun setDownloadLocation(uri: String, label: String) = context.dataStore.edit {
        it[downloadLocUriKey] = uri
        it[downloadLocLabelKey] = label
    }
    suspend fun setWifiOnlyDownloads(v: Boolean) = context.dataStore.edit { it[wifiOnlyKey] = v }
    suspend fun setVideoDownloadQuality(q: VideoDownloadQuality) = context.dataStore.edit { it[videoQualityKey] = q.id }
    suspend fun setOpenLinksExternal(v: Boolean) = context.dataStore.edit { it[openLinksExtKey] = v }
    suspend fun setOpenTabsInBackground(v: Boolean) = context.dataStore.edit { it[openTabsBgKey] = v }
    suspend fun setAutoHibernateTabs(v: Boolean) = context.dataStore.edit { it[autoHibernateKey] = v }
    suspend fun setAddressBarPosition(p: AddressBarPosition) = context.dataStore.edit { it[addressBarPosKey] = p.id }
    suspend fun setAutoHideToolbar(v: Boolean) = context.dataStore.edit { it[autoHideToolbarKey] = v }
    suspend fun setHttpsOnlyMode(v: Boolean) = context.dataStore.edit { it[httpsOnlyKey] = v }
    suspend fun setDoNotTrackHeader(v: Boolean) = context.dataStore.edit { it[doNotTrackKey] = v }
    suspend fun setSafeBrowsingWarning(v: Boolean) = context.dataStore.edit { it[safeBrowsingKey] = v }
    suspend fun setClearDataOnExit(v: Boolean) = context.dataStore.edit { it[clearOnExitKey] = v }
    suspend fun setSavePasswords(v: Boolean) = context.dataStore.edit { it[savePasswordsKey] = v }
    suspend fun setAutofillForms(v: Boolean) = context.dataStore.edit { it[autofillFormsKey] = v }
    suspend fun setSmartVideoDetection(v: Boolean) = context.dataStore.edit { it[smartVideoDetectKey] = v }
    suspend fun setAutoDetectAllSites(v: Boolean) = context.dataStore.edit { it[autoDetectAllSitesKey] = v }
    suspend fun setSimultaneousDownloads(c: Int) = context.dataStore.edit { it[simultaneousDownloadsKey] = c.coerceIn(1, 5) }
    suspend fun setSmartResume(v: Boolean) = context.dataStore.edit { it[smartResumeKey] = v }
    suspend fun setAutoPlayVideos(p: AutoPlayPolicy) = context.dataStore.edit { it[autoPlayVideosKey] = p.id }
    suspend fun setForceDarkWebpages(v: Boolean) = context.dataStore.edit { it[forceDarkWebKey] = v }
    suspend fun setDesktopSiteDefault(v: Boolean) = context.dataStore.edit { it[desktopDefaultKey] = v }
    suspend fun setShowProgressBar(v: Boolean) = context.dataStore.edit { it[showProgressBarKey] = v }
    suspend fun setOfferTranslation(v: Boolean) = context.dataStore.edit { it[offerTranslationKey] = v }
    suspend fun setSitePermission(key: String, policy: SitePermissionPolicy) = context.dataStore.edit {
        when (key) {
            "location" -> it[permLocationKey] = policy.id
            "camera" -> it[permCameraKey] = policy.id
            "mic" -> it[permMicKey] = policy.id
            else -> it[permNotifKey] = policy.id
        }
    }
    suspend fun setJavascriptEnabled(v: Boolean) = context.dataStore.edit { it[jsEnabledKey] = v }
    suspend fun setThirdPartyCookies(p: ThirdPartyCookiesPolicy) = context.dataStore.edit { it[thirdPartyCookiesKey] = p.id }
    suspend fun setDataSaver(v: Boolean) = context.dataStore.edit { it[dataSaverKey] = v }
`;

const MAIN_ACTIVITY_PATCH_KT = `// =========================================================================
// MainActivity.kt Integration Patch (Line ~861 in your Snagly repo)
// Replace the existing \`else -> SettingsScreen(...)\` branch with this call:
// =========================================================================

else -> SnaglySettingsScreen(
    settings = settings,
    darkTheme = darkTheme,
    onExitSettings = { route = 0 },
    onClearBrowsingData = { clearHistory, clearCookies, clearCache, clearPasswords ->
        // Respect hibernated tabs when clearing WebView caches
        browserController.tabs
            .filter { it.isWebViewAlive }
            .forEach { tab ->
                if (clearCache) tab.web.clearCache(true)
                if (clearHistory) tab.web.clearHistory()
                if (clearPasswords) tab.web.clearFormData()
            }
        if (clearCookies) {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
        toast(context, "Selected browsing data cleared")
    },
    onOpenVaultPinSetup = {
        // Trigger your existing Vault PIN / Biometric modal sheet
        changePinSheetOpen = true
    }
)

// =========================================================================
// Optional: Verify \`material-icons-extended\` is present in app/build.gradle.kts
// (Your build.gradle.kts already includes it, so all Icons.Outlined.* work!)
// =========================================================================
`;

export const KOTLIN_ARTIFACTS: KotlinArtifact[] = [
  {
    id: 'settings_screen',
    fileName: 'SnaglySettingsScreen.kt',
    label: 'Settings UI (Compose)',
    targetPath: 'app/src/main/java/com/example/fastdownloader/SnaglySettingsScreen.kt',
    summary: 'Complete 2-tier Material 3 Compose screen (5 Root cards, Sub-Menus A–G, global search, dialogs & Font Size sheet)',
    code: SETTINGS_SCREEN_KT,
  },
  {
    id: 'settings_manager',
    fileName: 'SettingsManagerExtensions.kt',
    label: 'DataStore Keys',
    targetPath: 'app/src/main/java/com/example/fastdownloader/SettingsManager.kt',
    summary: 'Drop-in enums, DataStore Preferences keys, Flows, and suspend setters preserving your existing Vault & AdBlock keys',
    code: SETTINGS_MANAGER_ADDITIONS_KT,
  },
  {
    id: 'main_activity_patch',
    fileName: 'MainActivityWiring.kt',
    label: 'MainActivity Wiring',
    targetPath: 'app/src/main/java/com/example/fastdownloader/MainActivity.kt',
    summary: 'One-block replacement for the SettingsScreen branch at line 861 in MainActivity.kt',
    code: MAIN_ACTIVITY_PATCH_KT,
  },
];
