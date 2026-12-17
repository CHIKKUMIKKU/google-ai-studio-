# Snagly Android Browser — Project Notes

## 1. All Working Features (Do Not Break)
- **Built-in Browser, Media Detection & Image/Link Context Menus (`BrowserScreen.kt`, `StreamDetector.kt`, `AdBlock.kt`)**
  - Multi-tab browsing with LRU tab hibernation (max 3 live WebViews), incognito/private mode (`PrivateController.kt`), bookmarks (`BookmarksStorageManager.kt`), custom User-Agent profiles, geolocation prompts, webpage translation, font size scaling, and AdAway hosts-based ad blocking (`assets/adaway_hosts_seed.txt`).
  - Real-time stream/video sniffer detecting direct MP4, HLS (`.m3u8`), and companion audio tracks with browser cookies/referer capture.
  - Link long-press context menu (`SRC_ANCHOR_TYPE`) with 5 options.
  - Webpage image long-press bottom sheet (`IMAGE_TYPE` and `SRC_IMAGE_ANCHOR_TYPE`) supporting `http(s):`, `data:`, and `blob:` images: Open in new tab, Open in background tab, Save to `Pictures/Snagly` (with cookies & referer), Share actual image file via `FileProvider`, plus combined link actions for linked images via `requestFocusNodeHref`.
  - Multi-tab switcher (`FullScreenTabsManager`) with floating bottom-right rounded-square `"+"` FAB (`56dp`, `16dp` corners, `8dp` elevation, `108dp` bottom scroll clearance), smooth long-press drag-to-reorder (`1.04x` scale, haptic feedback, edge auto-scroll), and permanent normal-tab order persistence (`snagly_tabs_order_v1`).
- **Resilient Background Downloader & Notification Controls (`AutoDownloadWorker.kt`, `DownloaderApp.kt`, `SettingsManager.kt`, `DownloadActionReceiver.kt`)**
  - Direct MP4/media downloads with 4-thread strict HTTP `206` Range chunking, chunk boundary validation, final size verification, and single-stream resume fallback.
  - Native HLS playlist parser (master variant selection, AES-128 decryption, byte-range segments, separate audio rendition tracks, concurrent segment downloading).
  - Pure-Android seekable MP4 remux (`MediaExtractor` + `MediaMuxer` with normalized timestamps starting at `0`, monotonic PTS, synced A/V interleaving) and pure-Kotlin ISO BMFF `moov` faststart relocator.
  - App-private Normal (`library/`) and Private Vault (`vault/`) storage with `.nomedia` isolation.
  - Permanent **"Show in notification bar"** toggle in the Downloads tab (default ON) that live-controls progress & completion notifications even mid-download while keeping background downloads running.
- **Verified Save to `Movies/Snagly`, Unlinked Public Files & Playback-Safe Delete (`VaultStorageManager.kt`, `PlaybackService.kt`, `MainActivity.kt`)**
  - Single `"Save"`, `"Move to System Files"`, and bulk `"Save All"` copy completed videos to `Movies/Snagly` via MediaStore (`MediaStore.Video.Media`), verify exact byte size before deleting the internal copy & Downloads entry, and retain zero link to the public file.
  - In-app delete (single, bulk Delete All, or auto-cleanup) deletes strictly app-private files only and never deletes saved device copies.
  - Deleting or finalizing Save on a playing video stops foreground, background, and PiP playback, clears the media item, releases audio focus, and removes the media notification and active player UI.
- **In-App Media3 Video Player (`PlaybackService.kt`, `MainActivity.kt`)**
  - Background audio playback via `MediaSessionService` with lock-screen/notification `-10s` / `+10s` controls and CBR fallback seeking.
  - Edge-to-edge fullscreen playback, isolated seek bar touches (sibling gesture layer behind HUD controls), anti-snap-back `commitSeek()`, auto-orientation matching video aspect ratio, playlist prev/next, playback speed (`0.5x–2.0x`), 2x long-press hold, double-tap `±10s`, horizontal swipe seek, optional half-screen vertical brightness/volume swipe, side rails, screen lock, loop, fit/zoom, rename, local QR Wi-Fi sharing (`LocalShareServer.kt`, `ShareService.kt`), and Subtitle Engine (`SubtitleManager.kt`).
- **2-Tier Material 3 Settings UI Studio (`src/`, `SnaglySettingsScreen.kt`)**
  - Root screen with 5 grouped inset cards (`16dp` radius) + 7 drill-down Sub-Menus (A–G), cross-tier global search, dialogs, Font Size slider bottom sheet, Vault PIN setup, Dark/Light/System themes, and complete Kotlin/ZIP export panel.

---

## 2. Today's Fixes

### TASK 1: Downloaded Video Fast-Forward & Scrubbing
- **`AutoDownloadWorker.kt`**
  - Added pure-Kotlin ISO BMFF faststart relocator (`relocateMoovAtomToFront`) inside `ensureMp4Faststart` so `moov` moves to the start of MP4s even without `libffmpeg.so` on Play builds.
  - Upgraded `muxVideoAndAudioWithMediaMuxer` with `0L`-normalized monotonic timestamps, preserved A/V sync offset, `KEY_ROTATION`, `BUFFER_FLAG_KEY_FRAME` mapping, and presentation-time sample interleaving.
  - Added pure-Android `remuxSingleToSeekableMp4WithMediaMuxer` and `remuxSegmentedHlsToSeekableMp4` so HLS TS and fMP4 playlists produce standard seekable MP4s instead of concatenated `.mp4`/`.ts` files.
  - Hardened `downloadDirectResilient` with strict HTTP `206` enforcement (fallback via `RangeIgnoredException`), `Content-Range` validation, chunk write clamping, and final `outFile.length() == totalLen` verification.
- **`PlaybackService.kt`**
  - Added explicit `AdtsExtractor` and `Mp3Extractor` constant-bitrate seeking fallback flags alongside global CBR seeking.
  - Cleared HTTP headers for local `file://`/`content://` URIs and called `setMediaItem(item, 0L)` on `CMD_SET_SOURCE`.
- **`MainActivity.kt`** (`Media3PlayerDialog`)
  - Moved the fullscreen tap/2x-hold/swipe gesture `Box` out of the controls parent into a sibling behind `AnimatedVisibility(controls)` and guarded bottom timeline touches so parent gestures never block `Slider` drags.
  - Added `resolveDurationMs()`, `commitSeek()` with an `800ms` post-seek anti-snap-back grace window, and immediate `STATE_READY` / `onTimelineChanged` duration sync.

### TASK 2: Verified Save to `Movies/Snagly`, Unlinked Public Copies & Playback Stop Before Delete/Save
- **`VaultStorageManager.kt`**
  - Added `isAppPrivateFile()` to strictly enforce that in-app deletions can ONLY remove files inside Snagly's app-private directories (`filesDir`, `cacheDir`, `getExternalFilesDir`, `externalCacheDir`) — never public `Movies/Snagly` or `Downloads/Snagly` copies.
  - Added `exportFileToPublicMovies()`, `resolveUniqueCollectionMediaStoreName()`, and `verifyMediaStoreFileSize()`: copies completed videos to `Movies/Snagly` via `MediaStore.Video.Media` (`IS_PENDING = 1` → streaming copy with cancellation checks → `IS_PENDING = 0` → exact byte-size verification; routes audio-only files safely to `Music/Snagly` via `MediaStore.Audio.Media`). Deletes incomplete public writes on failure or cancellation.
  - Updated `exportInternalJobToSystemFiles()` and `exportJobToDocumentTree()`: ONLY after copy completes and exact size is verified does it stop matching playback, delete the app-private copy, clear all local metadata without storing any `sys_uri_*`/`sys_moved_*` link to the public file, and remove the Downloads entry. On failure or cancellation (`CancellationException` rethrown), both the internal file and Downloads entry remain untouched.
  - Updated `deleteJobMedia()`: calls `PlaybackService.stopIfPlayingMatching(...)` before deleting, deletes strictly app-private files only (never calling `contentResolver.delete` on public URIs), and purges app-local metadata.
- **`PlaybackService.kt`**
  - Added `activeInstance`, `currentActiveUri`, `normalizeMediaKey()`, `playbackStoppedEvents` flow, `CMD_STOP_AND_CLEAR`, and synchronous main-thread `stopIfPlayingMatching()`: stops ExoPlayer, calls `clearMediaItems()`, abandons audio focus, removes the media foreground notification (`stopForeground(STOP_FOREGROUND_REMOVE)` + `stopSelf()`), and broadcasts stop events so any foreground player, PiP window, or mini-player closes immediately.
- **`MainActivity.kt`**
  - Observed `PlaybackService.playbackStoppedEvents` in `SnaglyApp` to dismiss `playingQueue` (and exit PiP if active) immediately when a playing video is deleted or saved.
  - Added `stopPlaybackForUris` callback wired into `VaultDownloadsScreen`: stops foreground, background, and PiP playback **before** single Delete and bulk Delete All execute.
  - Updated single `"Save"`, `"Move to System Files"`, `"Save All"`, and SAF move handlers to refresh `deletedIds` only on verified success (keeping failed/cancelled items in Downloads) and show `Movies/Snagly` confirmation messages.

### TASK 3: Downloads Tab "Show in notification bar" Toggle
- **`SettingsManager.kt`**
  - Added permanent `show_download_notifications` preference in Jetpack DataStore (`showDownloadNotificationsFlow`, default `true`) + `setShowDownloadNotifications(enabled)` with a synchronous `SharedPreferences("snagly_notif_prefs")` mirror (`SettingsManager.isShowDownloadNotificationsEnabled(context)`) so background workers observe toggle changes instantly with zero delay. Restored default `true` in `resetAllSettings()`.
- **`DownloaderApp.kt`**
  - Kept `"download_channel"` (`IMPORTANCE_LOW`) intact and registered a dedicated `"download_silent_channel"` (`NotificationManager.IMPORTANCE_MIN`, no badge, no sound, no vibration, no lights, `VISIBILITY_SECRET`) for Android's required minimal foreground service notification when download notifications are turned OFF.
- **`AutoDownloadWorker.kt`**
  - Added active worker registry (`activeWorkers`), completion notification ID tracker (`postedCompletionIds`), and `onNotificationPreferenceChanged(context, enabled)` so toggling OFF or ON works immediately even mid-download.
  - **When OFF**: Immediately cancels all active progress & completion notifications in `"download_channel"` (never touching `CleanupActionReceiver.NOTIF_ID`), suppresses all future progress updates and completion notifications, and moves all running workers onto **one single shared silent minimal foreground notification** (`SILENT_FOREGROUND_NOTIFICATION_ID = 49099` on `"download_silent_channel"`, `PRIORITY_MIN`, no progress bar, no Pause/Cancel buttons) so background downloads keep running uninterrupted.
  - **When ON**: Dismisses the silent foreground notification, immediately restores live progress notifications for all ongoing downloads, and posts an auto-cancel completion notification when each download finishes.
  - **Android OS Limitation Note**: Android 8+ (strictly enforced on Android 12–16 / `targetSdk = 36`) requires an active foreground service notification for long-running WorkManager background downloads; Snagly satisfies this with at most one silent `IMPORTANCE_MIN` notification when OFF.
- **`MainActivity.kt`**
  - Added `"Show in notification bar"` toggle row in `VaultDownloadsScreen` (Downloads tab, default ON, persisted permanently) and wired `"Reset All Settings"` to restore active download notifications.

### TASK 5: Webpage Image Long-Press Bottom Sheet (`IMAGE_TYPE` & `SRC_IMAGE_ANCHOR_TYPE`)
- **`BrowserScreen.kt`**
  - Added `LongPressImageState`, token-scoped `BlobImageBridge` (`__snaglyImageBridge`), and `WebImageHelper`:
    - Detects `WebView.HitTestResult.IMAGE_TYPE` (reads `hit.extra`) and `WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE` (calls `requestFocusNodeHref` to extract both `"src"` image URL with `hit.extra` fallback and `"url"` link URL + `"title"`).
    - Supports `http://`, `https://`, `data:` (base64 & URL-encoded SVG), and `blob:` images (resolves origin-scoped `blob:` URLs inside the originating tab's WebView via `fetch()` + `FileReader` with `<canvas>` fallback).
    - Downloads HTTP(S) images with active browser cookies (respecting incognito profile), `Referer`, and `User-Agent`, plus magic-byte MIME detection.
    - `WebImageHelper.saveImageToPicturesSnagly()` saves to `Pictures/Snagly` via `MediaStore.Images.Media` (API 29+) or `Environment.DIRECTORY_PICTURES/Snagly` + `MediaScannerConnection` (API < 29) and displays `"Image saved"` toast.
    - `WebImageHelper.prepareShareFileUri()` writes the actual image bytes to `cacheDir/shared_images` (covered by `res/xml/file_paths.xml` `share_cache`) and shares the `FileProvider` `content://` URI (`Intent.ACTION_SEND`, `EXTRA_STREAM`, `ClipData`, `FLAG_GRANT_READ_URI_PERMISSION`) — never the raw URL.
  - Added `BrowserTabState.openImageUrl()`, `BrowserTabState.resolveBlobToDataUrl()`, `MultiTabBrowserController.openImageInNewTab()`, and `MultiTabBrowserController.openImageInBackgroundTab()` (plus `data:` image tab hibernation restore in `ensureWebView()`).
  - Added Material 3 `ImageLongPressBottomSheet` (`ModalBottomSheet`) with thumbnail preview, the 4 image actions (**Open image in new tab**, **Open image in background tab**, **Save image**, **Share image**), and—for linked images—the combined **LINK** section (**Open link in new tab**, **Open link in background**, **Open link in incognito tab**, **Copy link address**, **Share link**).

### TASK 6: Multi-Tab Switcher Floating "+" Button & Drag-to-Reorder Tabs
- **`BrowserScreen.kt`**
  - Removed the top-right `"New +"` button from `FullScreenTabsManager` while keeping `"Close All"` and `"Private"` buttons intact.
  - Added a bottom-right floating rounded-square `"+"` `FloatingActionButton` (`56dp` size, `16dp` corner radius, `16dp` right & `24dp` bottom margin, `8dp` elevation, `.zIndex(10f)`) placed as a sibling after the grid inside the root `Box` so it always renders above tab cards and receives taps even when a tab card scrolls underneath it.
  - Increased `LazyVerticalGrid` bottom `contentPadding` to `108.dp` so the last tab card scrolls completely above the floating `"+"` button.
  - Added smooth long-press drag-to-reorder on the tab grid (`detectDragGesturesAfterLongPress` + `animateItemPlacement` for Compose 1.6.1 compatibility): scales the dragged card to `1.04x` (`animateFloatAsState`), triggers `HapticFeedbackType.LongPress` on pickup and `TextHandleMove` on swaps, elevates the dragged card (`10.dp` shadow, `.zIndex(5f)`), auto-scrolls smoothly near viewport edges, and preserves normal card tap and close button taps without gesture conflicts.
  - Added permanent normal-tab order persistence in `MultiTabBrowserController` via `SharedPreferences("snagly_tabs_order_v1")` (`moveTab()`, `persistTabOrder()`, `restoreSavedTabs()`, and lazy `BrowserTabState.restorePersistedMetadata()` so restored tabs keep the max-3 live WebView RAM cap; private/incognito tabs are never persisted to disk).
### TASK 7: Zero Notifications When "Show in notification bar" Is OFF + In-Process Resume
- **`AutoDownloadWorker.kt`**
  - Removed `createSilentMinimalForegroundInfo()` and `switchToSilentForeground()` completely so the `"Background download active"` notification never appears when `"Show in notification bar"` is OFF.
  - Added `stopDownloadForegroundService(context)` which stops WorkManager's `androidx.work.impl.foreground.SystemForegroundService` wrapper and cancels all download progress/completion notifications without cancelling the running `CoroutineWorker` (plus a 200ms race re-clear in `onNotificationPreferenceChanged`).
  - When OFF: `doWork()` never calls `setForeground(...)`, `safeNotifyProgress(...)` posts zero notifications, and completion notifications are skipped. When ON: keeps the full foreground service + progress/completion notification behavior.
  - When Android kills or stops an in-process download (`isStopped` while `!userPaused && !userDeleted && !cancelledByApp`), `doWork()` preserves `work_$resumeKey/` partial bytes & HLS segments and returns `Result.retry()` so WorkManager resumes from where it left off.
- **`MainActivity.kt`**
  - Updated the `"Show in notification bar"` OFF subtitle to `"Hidden · no notifications (downloads run in-app & auto-resume)"`.
- **Background Limitations (Important — Android OS Behavior)**:
  - Because Android 12–16 (`targetSdk = 36`) restricts non-foreground-service background execution, turning **"Show in notification bar" OFF** means downloads run inside the app process without a foreground service. While Snagly is open in the foreground, downloads run at full speed with zero notifications. If you switch away from Snagly or lock the screen for several minutes (or under Doze/battery optimization), Android may pause or terminate the process after ~1–10 minutes; partial data is preserved on disk and WorkManager automatically resumes from where it stopped once Android allows execution or when you reopen Snagly. Turning the toggle **ON** restores the foreground service for uninterrupted long background downloads.

### TASK 8: Full WebView File Downloads (`setDownloadListener`, `Downloads/Snagly`, All File Types)
- **`AutoDownloadWorker.kt`**
  - Added `MODE_GENERAL_FILE = "GENERAL_FILE"` and `executeGeneralFileDownload(...)` supporting all file types (`PDF`, `ZIP`, `RAR`, `7Z`, `APK`, images, audio, Office docs, EPUB, CSV, TXT, JSON, video, etc.) and saving directly into `Downloads/Snagly` (via `MediaStore.Downloads` on API 29+ or `Environment.DIRECTORY_DOWNLOADS/Snagly` with collision-free naming + `MediaScannerConnection` on API < 29).
  - Added `resolveGeneralFileName(...)` parsing RFC 5987 `filename*=UTF-8''...`, quoted `Content-Disposition` filenames, URL path names (`URLUtil.guessFileName`), and MIME-based extension repair.
  - Added `openGeneralDownloadConnection(...)` forwarding browser `Cookie`, `User-Agent`, `Referer`, and HTTP `Range` resume across up to 8 redirects (preserving POST on `307`/`308` and converting to GET on `301`/`302`/`303`), plus local staged file export for `blob:` and `data:` downloads and clear human-readable HTTP/network error reporting.
- **`BrowserScreen.kt`**
  - Added `BlobDownloadBridge` (`__snaglyDlBridge`) supporting chunked 384KB base64 staging for large `blob:` files (preventing OOM / bridge string-limit crashes) and `postFormCaptureJs()` capturing `<form method="post">` submissions (15s TTL) for POST-based download buttons.
  - Attached `WebView.setDownloadListener` + `BlobDownloadBridge` to **both** the main tab WebView and temporary popup/new-window WebViews (`transportWeb` in `onCreateWindow`), and routed direct `target="_blank"` download URLs straight into `handleWebDownloadRequest(...)`.
- **`MainActivity.kt`**
  - Added `enqueueGeneralFileDownload(...)`, updated `retry(...)` to handle `__GENERAL__` records, and upgraded `VaultDownloadsScreen` cards for general files (file-type icons, skipping `MediaMetadataRetriever` on non-videos, `"Downloads/Snagly"` badge, **Open** via `ACTION_VIEW`, **Share** with exact MIME type, **Remove** from list without deleting the public file, and clear error messages + **Retry** on failure).

### TASK 9: Fix Phantom `17.2MB MP4` & Per-Tab Smart Video Detection
- **Root Cause Found**:
  1. `StreamDetector.detectFromUrl(...)` previously contained a fallback block (`if (results.isEmpty())`) that fabricated a fake `DetectedStream(url = inputUrl, height = 0, format = "MP4", sizeBytes = null)` pointing to the HTML webpage itself whenever no video existed!
  2. `BrowserScreen.kt` then passed that fake stream to `effectiveStreamSizeBytes()`, which estimated `fallbackBitrateForHeight(0, false) = 1,200,000 bps × 120s / 8 = 18,000,000 bytes = 17.2 MB`, displaying a phantom `17.2 MB · MP4` on every page (and sometimes duplicated).
  3. Async `discoverStream()` probes had no `pageLoadGeneration` guard, allowing results from a previous page to leak into the newly loaded page, and `window.__snaglyMedia` was not reset on SPA URL changes.
- **`StreamDetector.kt`**
  - Removed the synthetic `if (results.isEmpty())` fallback MP4 completely.
  - Added `probeStreamMeta(...)` verifying `Content-Type` so HTML pages (`text/html`), JSON, JS, CSS, and images are rejected before entering the video list.
  - Added `isAdOrTrackerVideoUrl(...)` (ad-network domains + `AdBlock.evaluateRequest` + VAST/VPAID/preroll/midroll paths), `isShortAdClip(...)`, `isUncertainVideo(...)`, and `partitionMainAndOther(...)` (prefers the page's largest `<video>` player and separates trailers/previews/background loops/secondary players).
- **`AdBlock.kt`**
  - Upgraded `streamSnifferJs()` to reset `window.__snaglyMedia` on SPA `location.href` changes and return player-aware JSON `{ players: [{ url, area, duration, isMain, isUncertain, isAd }], extras: [...] }`.
- **`BrowserScreen.kt`**
  - Added per-tab `pageLoadGeneration` counter incremented on `onPageStarted`, `doUpdateVisitedHistory` URL changes, `open()`, `resetCleanToGoogle()`, and `rescanStreams()`, discarding any stale async probe before mutating `state.streams`.
  - Upgraded `"Videos on this page"` bottom sheet to display **Main videos** first (showing real `estimatedKnownSizeBytes` only — never fabricating `17.2 MB`) and group uncertain/preview/secondary clips inside a **collapsed `"Other videos (N)"`** expandable section.

### TASK 10: EasyList & EasyPrivacy Ad Blocker, Cosmetic Hiding, Popup Blocking & Per-Site Switch
- **`AdBlock.kt`** & **`DownloaderApp.kt`**
  - Implemented compiled `CompiledFilterSet` (`@Volatile` atomic swap for fast lock-free request evaluation on `shouldInterceptRequest`): parses standard ABP/EasyList & EasyPrivacy syntax into O(1) domain hash sets (`||domain^`, `$third-party`, `@@||allow^`), anchored domain path rules, token-indexed substring/path rules, `$popup` rules (`shouldBlockPopup`), and generic + domain-specific cosmetic CSS rules (`##selector`, `domain##selector`, `#@#` exceptions) injected in `earlyHardcoreShieldJs(...)`.
  - Added `FilterListUpdateWorker` scheduled via `AdBlock.schedulePeriodicUpdates(this)` in `DownloaderApp.onCreate()` to refresh `https://easylist.to/easylist/easylist.txt` and `https://easylist.to/easylist/easyprivacy.txt` every 3 days with ETag / `If-None-Match` (`304 Not Modified`) caching in `filesDir`.
  - **Filter List License Check**: **EasyList** and **EasyPrivacy** are dual-licensed under **GNU General Public License v3 (GPLv3)** and **Creative Commons Attribution-ShareAlike 3.0 Unported (CC BY-SA 3.0)** (`https://easylist.to/pages/licence.html`). To stay license-compliant without requiring the whole closed-source app to be relicensed under GPLv3, Snagly fetches the lists dynamically at runtime into app cache rather than statically compiling them into the APK, and includes explicit EasyList/EasyPrivacy attribution and license links in `AdBlock.FILTER_LIST_LICENSE_NOTICE` and Settings → Ad Blocker.
- **`BrowserScreen.kt`** & **`MainActivity.kt`**
  - Upgraded the Shield toolbar popover with an explicit **per-site ON/OFF `Switch`** (`"Ad Blocker on this site"`) that reloads the active tab immediately and shows live compiled EasyList/EasyPrivacy rule counts.
  - Added EasyList/EasyPrivacy rule count, last-updated status, **"Update Now"** button, and license attribution inside Settings → Ad Blocker.

### TASK 11: Per-Site Permissions (`onGeolocationPermissionsShowPrompt`, `onPermissionRequest`, Play-Compliant `onShowFileChooser`)
- **`BrowserScreen.kt`**
  - Added `SitePermissionStore` (`snagly_site_permissions_v1`) persisting per-site `ALLOW`/`BLOCK` decisions for `LOCATION`, `CAMERA`, and `MICROPHONE`, with `resetSite(context, origin)` and `resetAll(context)` (also clearing `GeolocationPermissions.getInstance()`).
  - Enforced **Per-Site Popup FIRST → Android Runtime Permission ONLY When Needed**:
    - `onGeolocationPermissionsShowPrompt` shows the per-site Allow/Block dialog first; only after tapping Allow does Snagly check/request foreground-only `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` (NEVER background location).
    - `onPermissionRequest` (camera & microphone) shows the per-site Allow/Block dialog first; only after tapping Allow does Snagly check/request `CAMERA` and/or `RECORD_AUDIO`.
  - Replaced legacy `READ_MEDIA_*` / `READ_EXTERNAL_STORAGE` upload permission prompts with a Play-compliant `FileUploadChooserBottomSheet` for `onShowFileChooser`: dynamically offers **Take Photo** (`TakePicture` + `FileProvider`), **Record Video** (`CaptureVideo` + `FileProvider`), **Record Audio** (`RECORD_SOUND_ACTION`), **Choose Photos / Videos** (`PickVisualMedia` / `PickMultipleVisualMedia` — zero permissions), and **Browse Files** (`OpenDocument` / `OpenMultipleDocuments` — zero permissions) based on the page's `acceptTypes` and `isCaptureEnabled`. Camera/mic runtime permission is requested ONLY if the user selects a capture option.
- **`MainActivity.kt`**
  - Added **Site Permissions** card in Settings listing all saved sites with per-site reset (`X`) and **"Reset All"** button (plus a quick `"Reset permissions for this site"` shortcut inside the toolbar Shield popover).
- **`app/src/main/AndroidManifest.xml`** & **`app/src/play/AndroidManifest.xml`**
  - Removed `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_AUDIO`, and `READ_EXTERNAL_STORAGE` completely; added `CAMERA`, `RECORD_AUDIO`, and `MODIFY_AUDIO_SETTINGS` with `android:required="false"` hardware features; kept foreground-only location; ensured NO `ACCESS_BACKGROUND_LOCATION` and NO `MANAGE_EXTERNAL_STORAGE` (All Files Access) anywhere.

### GitHub Upload Package (`Snagly-Android-Repo.zip`)
- Rebuilt complete Android Gradle repository ZIP with all TASK 1–11 updates (`AutoDownloadWorker.kt`, `BrowserScreen.kt`, `StreamDetector.kt`, `AdBlock.kt`, `MainActivity.kt`, `DownloaderApp.kt`, `AndroidManifest.xml`, `play/AndroidManifest.xml`, `SettingsManager.kt`, `VaultStorageManager.kt`, `PlaybackService.kt`, `PROJECT_NOTES.md`, plus all Gradle/workflow/resource files).

---

## 3. Ye Cheezein Mat Badalna (DO NOT CHANGE List)
- **Zero-Notification OFF Path (`AutoDownloadWorker.kt` — TASK 7)**: When `SettingsManager.isShowDownloadNotificationsEnabled(ctx)` is `false`, NEVER call `setForeground(...)`, NEVER post any progress/completion notification, and keep `stopDownloadForegroundService(ctx)` + `Result.retry()` on unexpected `isStopped` so in-process downloads resume cleanly after OS kills.
- **No Synthetic Empty-Results Fallback MP4 (`StreamDetector.kt` — TASK 9)**: NEVER re-add a fallback `DetectedStream(url = inputUrl, format = "MP4")` when `detectFromUrl` finds no videos, and NEVER call `effectiveStreamSizeBytes` to display fake sizes in the video picker sheet (always use `estimatedKnownSizeBytes`). Keep `pageLoadGeneration` checks in `BrowserTabState.discoverStream` so stale page probes never leak.
- **Per-Site Dialog BEFORE Android Runtime Permission (`BrowserScreen.kt` — TASK 11)**: Never launch `locationPermissionLauncher` or `webMediaPermissionLauncher` inside a `LaunchedEffect` before the user taps **Allow** on the per-site dialog.
- **Google Play Policy Permission Boundaries (`AndroidManifest.xml`, `play/AndroidManifest.xml`, `BrowserScreen.kt` — TASK 11)**: NEVER add `ACCESS_BACKGROUND_LOCATION`, `MANAGE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_AUDIO`, or `READ_EXTERNAL_STORAGE`. Always use Android Photo Picker (`PickVisualMedia`) and Document Picker (`OpenDocument`).
- **Meta/Instagram Zero-Tamper Integrity Bypass (`AdBlock.kt`, `BrowserScreen.kt`)**: Keep `AdBlock.isMetaIntegrityDomain(pageHost)` bypassing all JS injections (`chromeStealthJs`, `earlyHardcoreShieldJs`, `postFormCaptureJs`, `streamSnifferJs`) so Instagram/Meta anti-fraud checks never trigger.
- **EasyList & EasyPrivacy Attribution (`AdBlock.kt`, `MainActivity.kt` — TASK 10)**: Keep `AdBlock.FILTER_LIST_LICENSE_NOTICE` visible in Settings and continue fetching lists dynamically into `filesDir` with ETag/304 caching rather than bundling raw lists directly into source code.
- **Multi-Tab FAB Layering & `108.dp` Bottom Padding (`FullScreenTabsManager` in `BrowserScreen.kt`)**: Keep the `FloatingActionButton` (`56dp`, `16dp` corners, `end = 16.dp`, `bottom = 24.dp`, `defaultElevation = 8.dp`, `.zIndex(10f)`) as a sibling *after* the main `Column` inside the outer `Box`. Never reduce the grid's `bottom = 108.dp` `contentPadding`.
- **Compose 1.6.1 `animateItemPlacement` & Parent Grid Drag Gesture (`FullScreenTabsManager` in `BrowserScreen.kt`)**: Project uses Compose BOM `2024.02.00` (Compose 1.6.1), which supports `Modifier.animateItemPlacement(...)` (NOT Compose 1.7's `animateItem()`).
- **Normal-Tabs-Only Persistence (`snagly_tabs_order_v1` in `MultiTabBrowserController`)**: Never persist `incognito == true` tabs to `SharedPreferences`, and keep `restorePersistedMetadata()` lazy so the max-3 live WebView LRU RAM limit remains intact.
- **WebView `file_paths.xml` `share_cache` Entry & `FileProvider` Authority (`${applicationId}.fileprovider`)**: Used by both `WebImageHelper.prepareShareFileUri()` (`cacheDir/shared_images`) and `BrowserScreen` camera/video capture (`cacheDir/chooser_capture`); never remove `<cache-path name="share_cache" path="/" />` from `res/xml/file_paths.xml`.
- **Unconditional `imageActionScope` & `BlobImageBridge` in `BrowserScreen.kt`**: Keep `imageActionScope` outside `longPressedImage?.let` and keep origin-scoped `blob:` resolution inside the originating WebView.
- **Notification Channel ID `"download_channel"`**: Shared by `AutoDownloadWorker` and `CleanupWorker`; never cancel `CleanupActionReceiver.NOTIF_ID` (`49088`) when clearing download notifications.
- **Synchronous Notification Preference Mirror (`SettingsManager.isShowDownloadNotificationsEnabled`)**: Keep the `SharedPreferences` sync write before DataStore edit so mid-download worker callbacks never read stale state.
- **Strict App-Private Delete Guard & Verify-Before-Delete Save (`VaultStorageManager.kt`)**: Never delete public `Movies/Snagly` or `Downloads/Snagly` files inside `deleteJobMedia()`. Never delete internal video or Downloads entry until `Movies/Snagly` copy is size-verified; never store `sys_uri_*` links after Save.
- **Stop Playback Before File Delete (`PlaybackService.stopIfPlayingMatching`)**: Always stop ExoPlayer, clear media items, release audio focus, remove the notification, and close `playingQueue`/PiP *before* unlinking files.
- **HTTP Header Forwarding, CBR Seeking, Strict HTTP 206 & Gesture Sibling Order (`PlaybackService.kt`, `AutoDownloadWorker.kt`, `MainActivity.kt`)**: Preserve all TASK 1 fixes intact.
- **Play Flavor Build Constraints (`build.gradle.kts`, `YoutubeDL.kt`, `EngineManager.kt`)**: Never assume `libffmpeg.so` exists at runtime; keep pure-Android `MediaExtractor`/`MediaMuxer`/ISO BMFF faststart paths intact.

---

## 4. Pending Kaam
- Upload `Snagly-Android-Repo.zip` (or extract it) to GitHub so `.github/workflows/build-apk.yml` builds `assemblePlayDebug` and `bundlePlayRelease`.
- Verify on an Android device:
  - **TASK 1–6**: Re-confirm MP4/HLS scrubbing, verified Save to `Movies/Snagly` & stop-before-delete, image long-press bottom sheet, and multi-tab FAB + drag-to-reorder.
  - **TASK 7**: Toggle **"Show in notification bar"** OFF mid-download — verify ZERO notifications remain (including no `"Background download active"`), download completes in-app, and resuming works if OS kills the app; toggle ON to verify notifications return.
  - **TASK 8**: Tap normal download buttons for PDF, ZIP, APK, image, audio, doc, `blob:`, `data:`, redirect, POST form, and `target="_blank"` download links — verify exact filename/extension saved in `Downloads/Snagly`, entry visible in Downloads tab with **Open** / **Share**, and clear error shown on HTTP failures.
  - **TASK 9**: Open a plain page with no video (e.g. Google/Wikipedia) and tap **Find Videos** — verify NO phantom `17.2MB mp4` appears; open a page with a main video + preview/ad clips — verify main video is listed first, ad clips are excluded, and trailers/loops appear under collapsed **"Other videos"**.
  - **TASK 10**: Test EasyList/EasyPrivacy request blocking, cosmetic element hiding, popup blocking, per-site Shield **ON/OFF** switch, and Settings → **Update Now** + license notice.
  - **TASK 11**: Test Google Maps (location), WebRTC test site (camera/mic), and `<input type="file">` upload forms (image/video/audio/any) — verify per-site Allow/Block popup ALWAYS shows first, Android runtime prompt only shows if Allow is tapped, file uploads use system Photo/Document Picker with zero storage permission prompts, and **Reset All** / per-site reset clears saved decisions.

