# Snagly Browser — Android APK Repository (v4.5.0)

Built with **Kotlin**, **Jetpack Compose**, **Media3 (ExoPlayer & MediaSession)**, **AndroidX WebKit**, **DocumentFile (SAF)**, **NanoHTTPD**, **ZXing**, **yt-dlp**, **FFmpeg**, and **aria2c**.

## What's New in v4.5.0
1. **Fix Thumbnail Click Opening Unwanted "Secure Window" Popup**: Updated `WebChromeClient.onCreateWindow` so standard video thumbnail `window.open(..., '_blank')` and `target="_blank"` navigations load directly inside the current active tab while preserving `Referer` headers and session cookies. Only genuine OAuth/SSO/captcha dialogs open as a modal labeled with the site's domain.
2. **Strict Video Stream Deduplication**: Added `StreamDetector.normalizeStreamBaseUrl` (stripping volatile `&range=`, `&sq=`, `&rn=`, `&rbuf=`, `utm_*`, and cache-buster params) plus `StreamDetector.upsertStream` / `deduplicateStreams` using composite keys of normalized base URL + resolution + exact byte size (`contentLength`). Duplicate captures silently update metadata/URLs in place instead of appending 2–4 copies.
3. **Downloads Manager UI Overhaul ("Save" Pill & Long-Press Multi-Select)**:
   - Replaced the completed download export icon button with a clean pill/text **`Save`** button (exporting via Android Scoped Storage `MediaStore` / SAF).
   - Enabled **Long-Press Multi-Select Mode** on any item regardless of status (Completed, Ongoing, Paused, or Canceled/Failed) showing checkboxes and a **Selection Action Bar** with **Select All** (with count), **Save All** (gracefully skips incomplete items with a toast), **Move** (custom folders + Android SAF `OpenDocumentTree` system storage picker), **Delete All** (confirmation dialog with optional disk file removal and automatic active download cancellation), and **Close (`✕`)** + Android Back button support exiting selection mode first.
4. **Unified `snagly.video` Default Color Theme**: Applied the exact `https://www.snagly.video/` palette (`#2563EB` / `#3B82F6` Snagly Royal Blue default accent, `#FFFFFF` / `#F8FAFC` light surfaces, `#0B1120` / `#0F172A` dark chrome, `#E2E8F0` / `#334155` borders) across the browser toolbar, URL bar, LED download glow, context menus, Ad-Blocker popover, and Downloads Manager.
5. **Download Engine & Browser Ergonomics**:
   - Combined `Referer` + target domain `Cookie`, `Origin`, and `User-Agent` header forwarding in `AutoDownloadWorker` + `MediaMuxer` split video+audio muxing fallback alongside FFmpeg/yt-dlp.
   - Foreground download service notifications with live progress and working **Pause** & **Cancel** action buttons (`DownloadActionReceiver`).
   - Auto-numbered duplicate filenames (`video.mp4` -> `video (1).mp4` -> `video (2).mp4`) across internal library, MediaStore, and SAF exports.
   - Compact top-left **Ad-Blocker Shield Popover** (blocked count + per-site toggle), one-tap **Paste & Go** + **Clear (`✕`)** URL bar controls, **Pull-to-Refresh**, and **Edge Back/Forward Swipe Gestures**.

## Previous Highlights (v4.4.0)
- Top-left toolbar displays only the Ad-Blocker shield icon (brand logo removed).
- Fixed top-right Download icon directly next to the URL bar with >50 MB vertical LED glow animation.
- Working `<input type="file">` picker via `onShowFileChooser` + `ActivityResultContracts`.
- 4-option Link Long-Press Context Menu (Open in new tab, Open in incognito tab, Copy link address, Share link).
- Persistent login cookies (`setAcceptCookie`, `setAcceptThirdPartyCookies`, `flush()`) with isolated Multi-Profile Incognito tabs.

## Build the APK

### Option 1: GitHub Actions (No Android Studio Needed)
1. Push `Snagly-Android-Repo.zip` + `.github/workflows/build-apk.yml` (or extract this repository directly) to your GitHub repo (`main` or `master`).
2. Open **Actions** -> **Build Android Debug APK** -> **Run workflow**.
3. Download the compiled `app-debug.apk` from **Artifacts** (`Snagly-APKs`) or **Releases**.

### Option 2: Android Studio
1. Open this folder in **Android Studio** (Jellyfish / Koala or newer) with JDK 17.
2. Let Gradle sync, then choose **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**.
