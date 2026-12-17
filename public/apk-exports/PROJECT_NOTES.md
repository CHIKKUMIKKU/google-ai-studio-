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
- **GitHub Upload Package (`Snagly-Android-Repo.zip`)**
  - Rebuilt complete Android Gradle repository ZIP with all TASK 1, TASK 2, TASK 3, TASK 5, and TASK 6 updates (`BrowserScreen.kt`, `SettingsManager.kt`, `DownloaderApp.kt`, `AutoDownloadWorker.kt`, `PlaybackService.kt`, `VaultStorageManager.kt`, `MainActivity.kt`, `PROJECT_NOTES.md`, plus all Gradle/workflow/resource files).

---

## 3. Ye Cheezein Mat Badalna (DO NOT CHANGE List)
- **Multi-Tab FAB Layering & `108.dp` Bottom Padding (`FullScreenTabsManager` in `BrowserScreen.kt`)**: Keep the `FloatingActionButton` (`56dp`, `16dp` corners, `end = 16.dp`, `bottom = 24.dp`, `defaultElevation = 8.dp`, `.zIndex(10f)`) as a sibling *after* the main `Column` inside the outer `Box` so it stays above tab cards and receives taps even when a card is underneath it. Never reduce the grid's `bottom = 108.dp` `contentPadding` or the last tab card will sit behind the FAB.
- **Compose 1.6.1 `animateItemPlacement` & Parent Grid Drag Gesture (`FullScreenTabsManager` in `BrowserScreen.kt`)**: Project uses Compose BOM `2024.02.00` (Compose 1.6.1), which supports `Modifier.animateItemPlacement(...)` (NOT Compose 1.7's `animateItem()`). Keep `detectDragGesturesAfterLongPress` on the parent `LazyVerticalGrid` (not on individual cards) so drag state stays continuous across swaps and auto-scroll without breaking normal card tap or the `36dp` close button.
- **Normal-Tabs-Only Persistence (`snagly_tabs_order_v1` in `MultiTabBrowserController`)**: Never persist `incognito == true` tabs to `SharedPreferences`, and keep `restorePersistedMetadata()` lazy (without creating WebViews on startup) so the max-3 live WebView LRU RAM limit remains intact.
- **WebView `file_paths.xml` `share_cache` Entry & `FileProvider` Authority (`${applicationId}.fileprovider`)**: `WebImageHelper.prepareShareFileUri()` writes shared images inside `context.cacheDir/shared_images`; never remove `<cache-path name="share_cache" path="/" />` from `res/xml/file_paths.xml`.
- **Unconditional `imageActionScope` in `BrowserScreen.kt`**: Keep `val imageActionScope = rememberCoroutineScope()` outside `state.longPressedImage?.let { ... }` so Save/Share/blob-resolve coroutines are never cancelled when the bottom sheet closes.
- **Origin-Scoped `blob:` Resolution via `BlobImageBridge`**: Always resolve `blob:` URLs inside the *originating* tab's WebView before opening in another tab, saving, or sharing — `HttpURLConnection` or a new tab cannot read another tab's `blob:` URLs.
- **Single Shared Silent Foreground ID (`AutoDownloadWorker.SILENT_FOREGROUND_NOTIFICATION_ID = 49099` & `"download_silent_channel"`)**: Never give each worker a separate silent ID or remove `setForeground(createSilentMinimalForegroundInfo())` when notifications are OFF — Android 12–16 will kill background downloads or throw `ForegroundServiceDidNotStartInTimeException` without a foreground notification, and sharing one ID ensures at most one silent minimal notification appears.
- **Notification Channel ID `"download_channel"`**: Shared by `AutoDownloadWorker` and `CleanupWorker`; never cancel `CleanupActionReceiver.NOTIF_ID` (`49088`) when clearing download notifications.
- **Synchronous Notification Preference Mirror (`SettingsManager.isShowDownloadNotificationsEnabled`)**: Keep the `SharedPreferences` sync write before DataStore edit so mid-download worker callbacks never read stale state.
- **Strict App-Private Delete Guard (`VaultStorageManager.isAppPrivateFile`)**: Never call `contentResolver.delete()` on public MediaStore URIs or delete files outside app-private storage inside `deleteJobMedia()`. Saved videos in `Movies/Snagly` belong solely to the user.
- **Verify-Before-Delete Save Order (`VaultStorageManager.exportInternalJobToSystemFiles`)**: Never delete the internal file, never mark the Downloads entry removed, and never stop playback until the MediaStore copy to `Movies/Snagly` is 100% complete and exact byte size is verified. Never swallow `CancellationException`.
- **Zero Public File Link After Save**: Never store `sys_uri_$jobId` or `sys_moved_$jobId` after saving to `Movies/Snagly`.
- **Stop Playback Before File Delete (`PlaybackService.stopIfPlayingMatching`)**: Always stop ExoPlayer, clear media items, release audio focus, remove the notification, and close `playingQueue`/PiP *before* unlinking files in single Delete, bulk Delete All, `CleanupWorker`, or post-Save cleanup.
- **HTTP Header Forwarding & CBR Seeking in `PlaybackService.kt`**: Keep `setAllowCrossProtocolRedirects(true)`, live `CookieManager`/`Referer` forwarding for HTTP(S), and all Media3 constant-bitrate seeking flags enabled.
- **Strict HTTP 206 + Size Verification in `AutoDownloadWorker.kt`**: Never relax the `resp.code != 206` check or final `outFile.length() == totalLen` verification in `downloadDirectResilient`.
- **Gesture Sibling Order in `Media3PlayerDialog` (`MainActivity.kt`)**: Keep the fullscreen gesture `Box` as a sibling *behind* `AnimatedVisibility(controls)` — never move `.pointerInput(...)` onto the outer parent `Box`.
- **Play Flavor Build Constraints (`build.gradle.kts`, `YoutubeDL.kt`, `EngineManager.kt`)**: Never assume `libffmpeg.so` exists at runtime; keep pure-Android `MediaExtractor`/`MediaMuxer`/ISO BMFF faststart paths intact.

---

## 4. Pending Kaam
- Upload `Snagly-Android-Repo.zip` (or extract it) to GitHub so `.github/workflows/build-apk.yml` builds `assemblePlayDebug` and `bundlePlayRelease`.
- Verify on an Android device:
  - **TASK 1**: Direct MP4 (Range + fallback), HLS TS, and HLS fMP4 scrubbing in-app and in Gallery/Photos; seek bar dragging with `halfScreenSwipeEnabled` both ON and OFF.
  - **TASK 2A/B/C**: `"Save"` / `"Save All"` copy to `Movies/Snagly` with size verification & cancel safety, zero retained link to public files, strictly app-private deletes, and immediate playback/audio-focus/notification/PiP stop before deleting or finalizing Save.
  - **TASK 3**: Toggle **"Show in notification bar"** OFF/ON mid-download, verify single silent minimal `IMPORTANCE_MIN` service notification while background downloads complete, and confirm persistence across app restarts.
  - **TASK 5**: Long-press standalone images (`IMAGE_TYPE`), linked images (`SRC_IMAGE_ANCHOR_TYPE`), `data:` images (e.g. Google Images thumbnails), and `blob:` images — verify Open in new tab, Open in background tab, Save to `Pictures/Snagly` (`"Image saved"` toast), Share actual image file via `FileProvider`, and combined link actions on linked images.
  - **TASK 6**: Open multi-tab switcher — verify top-right `"New +"` is removed, bottom-right rounded-square `"+"` FAB receives taps even when a tab card scrolls underneath it, last tab scrolls clear of the FAB, long-press drags a tab forward/backward smoothly (`1.04x` scale + haptics), new tab order persists across app restarts, and normal tap & close still work cleanly.
