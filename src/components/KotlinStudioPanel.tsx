import React, { useEffect, useMemo, useState } from 'react';
import { Check, Copy, Download, FileCode2, FolderArchive, Loader2 } from 'lucide-react';
import { KOTLIN_ARTIFACTS, KotlinArtifactId } from '../data/kotlinCodeGenerator';

interface KotlinStudioPanelProps {
  isDark: boolean;
}

type ApkExportId =
  | 'apk_snagly_motion'
  | 'apk_snagly_sheets'
  | 'apk_auto_download_worker'
  | 'apk_browser_screen'
  | 'apk_stream_detector'
  | 'apk_ad_block'
  | 'apk_main_activity'
  | 'apk_downloader_app'
  | 'apk_android_manifest'
  | 'apk_play_manifest'
  | 'apk_settings_manager'
  | 'apk_vault_storage_manager'
  | 'apk_playback_service'
  | 'apk_project_notes';

type StudioTabId = KotlinArtifactId | ApkExportId;

interface ApkExportEntry {
  id: ApkExportId;
  label: string;
  fileName: string;
  targetPath: string;
  summary: string;
  publicUrl: string;
}

// FIX: Expose all complete untruncated TASK 1–13 APK files (including SnaglyMotion.kt and SnaglySheets.kt), manifests, PROJECT_NOTES.md, and GitHub repo ZIP alongside the Settings UI export tabs.
const APK_EXPORT_FILES: ApkExportEntry[] = [
  {
    id: 'apk_snagly_motion',
    label: 'SnaglyMotion.kt',
    fileName: 'SnaglyMotion.kt',
    targetPath: 'app/src/main/java/com/example/fastdownloader/SnaglyMotion.kt',
    summary:
      'Complete new file (TASK 13): centralized 200–260ms non-bouncy motion system (ease-out open, ease-in close), live Settings.Global.ANIMATOR_DURATION_SCALE observer ("Remove animations"), SnaglyTapGuard double-tap blocker, SnaglyAnchorGrowOverlay (Settings grow/shrink from tapped button), SnaglyAnimatedSidePanel, SnaglyAnimatedTopMenu, SnaglyAnimatedDialog / SnaglyAlertDialog, SnaglyAnimatedBottomSheetDialog, SnaglySwitch, and snaglyClickable press feedback.',
    publicUrl: '/apk-exports/SnaglyMotion.kt',
  },
  {
    id: 'apk_snagly_sheets',
    label: 'SnaglySheets.kt',
    fileName: 'SnaglySheets.kt',
    targetPath: 'app/src/main/java/com/example/fastdownloader/SnaglySheets.kt',
    summary:
      'Complete updated file (TASK 13): upgrades DownloadSaveLocationSheet and QrShareBottomSheet to SnaglyAnimatedBottomSheetDialog with smooth slide-up/down, Back & swipe reverse animations, and subtle press feedback.',
    publicUrl: '/apk-exports/SnaglySheets.kt',
  },
  {
    id: 'apk_auto_download_worker',
    label: 'AutoDownloadWorker.kt',
    fileName: 'AutoDownloadWorker.kt',
    targetPath: 'app/src/main/java/com/example/fastdownloader/AutoDownloadWorker.kt',
    summary:
      'Complete updated file (TASK 1 + 3 + 7 + 8 + 12): seekable MP4/HLS remux + faststart (TASK 1), ZERO notifications & no foreground service when "Show in notification bar" is OFF with automatic OS-kill resume via Result.retry() (TASK 7), full general website file downloads to Downloads/Snagly (TASK 8), and RestrictedMediaPolicy / DRM guard inside doWork() (TASK 12).',
    publicUrl: '/apk-exports/AutoDownloadWorker.kt',
  },
  {
    id: 'apk_browser_screen',
    label: 'BrowserScreen.kt',
    fileName: 'BrowserScreen.kt',
    targetPath: 'app/src/main/java/com/example/fastdownloader/BrowserScreen.kt',
    summary:
      'Complete updated file (TASK 5 + 6 + 8 + 9 + 10 + 11 + 12 + 13): image long-press sheet (TASK 5), multi-tab FAB + drag-to-reorder + animated tab open/close (TASK 6 + 13), full WebView downloads (TASK 8), smart video detection (TASK 9), per-site AdBlock switch (TASK 10), per-site permissions + Photo/Document Picker (TASK 11), YouTube/paid-streaming/Prime-Video/DRM download UI hiding with immediate tab-switch & SPA updates (TASK 12), and animated top menu, side panels, sheets, dialogs, and Settings button anchor capture (TASK 13).',
    publicUrl: '/apk-exports/BrowserScreen.kt',
  },
  {
    id: 'apk_stream_detector',
    label: 'StreamDetector.kt',
    fileName: 'StreamDetector.kt',
    targetPath: 'app/src/main/java/com/example/fastdownloader/StreamDetector.kt',
    summary:
      'Complete updated file (TASK 9 + 12): removes synthetic fallback MP4, validates Content-Type & excludes ads (TASK 9), and adds RestrictedMediaPolicy blocking YouTube, paid streaming domains + subdomains, Amazon Prime Video paths (preserving Amazon shopping), embedded streaming CDNs/frames, and HLS/DASH DRM manifests (TASK 12).',
    publicUrl: '/apk-exports/StreamDetector.kt',
  },
  {
    id: 'apk_ad_block',
    label: 'AdBlock.kt',
    fileName: 'AdBlock.kt',
    targetPath: 'app/src/main/java/com/example/fastdownloader/AdBlock.kt',
    summary:
      'Complete updated file (TASK 9 + 10 + 12): EasyList & EasyPrivacy compiler with O(1) domain hash sets, cosmetic CSS hiding, $popup blocking, 3-day periodic updates (TASK 10), plus passive Widevine/EME drmMonitorJs() and iframe/DRM-aware streamSnifferJs() (TASK 12).',
    publicUrl: '/apk-exports/AdBlock.kt',
  },
  {
    id: 'apk_main_activity',
    label: 'MainActivity.kt',
    fileName: 'MainActivity.kt',
    targetPath: 'app/src/main/java/com/example/fastdownloader/MainActivity.kt',
    summary:
      'Complete updated file (TASK 1 + 2 + 3 + 7 + 8 + 10 + 11 + 12 + 13): seek bar fixes, Movies/Snagly Save & stop-before-delete, notification toggle, general downloads, EasyList updater, Site Permissions, RestrictedMediaPolicy enqueue/share-intent guard (TASK 12), and zero-WebView-reload overlay architecture with Settings anchor grow/shrink, Downloads slide-in panel, and animated sheets/dialogs/switches/top-menu (TASK 13).',
    publicUrl: '/apk-exports/MainActivity.kt',
  },
  {
    id: 'apk_downloader_app',
    label: 'DownloaderApp.kt',
    fileName: 'DownloaderApp.kt',
    targetPath: 'app/src/main/java/com/example/fastdownloader/DownloaderApp.kt',
    summary:
      'Complete updated file (TASK 3 + 10): initializes notification channels and schedules periodic 3-day EasyList/EasyPrivacy filter list updates via WorkManager.',
    publicUrl: '/apk-exports/DownloaderApp.kt',
  },
  {
    id: 'apk_android_manifest',
    label: 'AndroidManifest.xml',
    fileName: 'AndroidManifest.xml',
    targetPath: 'app/src/main/AndroidManifest.xml',
    summary:
      'Complete updated file (TASK 11): Play-policy compliant permissions — removes READ_MEDIA_* / READ_EXTERNAL_STORAGE, keeps foreground-only location, adds CAMERA & RECORD_AUDIO with optional hardware features, and never declares background location or All Files Access.',
    publicUrl: '/apk-exports/AndroidManifest.xml',
  },
  {
    id: 'apk_play_manifest',
    label: 'play/AndroidManifest.xml',
    fileName: 'play_AndroidManifest.xml',
    targetPath: 'app/src/play/AndroidManifest.xml',
    summary:
      'Complete updated file (TASK 11): Play flavor manifest enforcing tools:node="remove" for READ_MEDIA_*, READ_EXTERNAL_STORAGE, ACCESS_BACKGROUND_LOCATION, and MANAGE_EXTERNAL_STORAGE.',
    publicUrl: '/apk-exports/play_AndroidManifest.xml',
  },
  {
    id: 'apk_settings_manager',
    label: 'SettingsManager.kt',
    fileName: 'SettingsManager.kt',
    targetPath: 'app/src/main/java/com/example/fastdownloader/SettingsManager.kt',
    summary:
      'Complete updated file (TASK 3): persists "Show in notification bar" toggle permanently in DataStore (default ON) with a synchronous SharedPreferences mirror for instant worker reads.',
    publicUrl: '/apk-exports/SettingsManager.kt',
  },
  {
    id: 'apk_vault_storage_manager',
    label: 'VaultStorageManager.kt',
    fileName: 'VaultStorageManager.kt',
    targetPath: 'app/src/main/java/com/example/fastdownloader/VaultStorageManager.kt',
    summary:
      'Complete updated file (TASK 2): MediaStore copy to Movies/Snagly with exact byte-size verification & cancel safety, zero retained public link, app-private-only deletes, and playback stop before deletion.',
    publicUrl: '/apk-exports/VaultStorageManager.kt',
  },
  {
    id: 'apk_playback_service',
    label: 'PlaybackService.kt',
    fileName: 'PlaybackService.kt',
    targetPath: 'app/src/main/java/com/example/fastdownloader/PlaybackService.kt',
    summary:
      'Complete updated file (TASK 1 + 2): Media3 CBR seeking fallback flags, clean local URI reset at 0ms, and synchronous stopIfPlayingMatching() to clear media item, release audio focus, and remove notification.',
    publicUrl: '/apk-exports/PlaybackService.kt',
  },
  {
    id: 'apk_project_notes',
    label: 'PROJECT_NOTES.md',
    fileName: 'PROJECT_NOTES.md',
    targetPath: 'PROJECT_NOTES.md',
    summary:
      'Complete project notes: all working features, TASK 1–13 fixes (including full TASK 12 media/DRM policy and TASK 13 unanimated-screens audit & motion system), DO NOT CHANGE checklist, and device test checklist.',
    publicUrl: '/apk-exports/PROJECT_NOTES.md',
  },
];

export function KotlinStudioPanel({ isDark }: KotlinStudioPanelProps) {
  const [activeId, setActiveId] = useState<StudioTabId>('settings_screen');
  const [copiedId, setCopiedId] = useState<StudioTabId | null>(null);
  const [loadedExports, setLoadedExports] = useState<Partial<Record<ApkExportId, string>>>({});
  const [loadingId, setLoadingId] = useState<ApkExportId | null>(null);

  const activeApkExport = useMemo(
    () => APK_EXPORT_FILES.find((f) => f.id === activeId) ?? null,
    [activeId]
  );

  const activeInlineArtifact = useMemo(
    () => KOTLIN_ARTIFACTS.find((a) => a.id === activeId) ?? null,
    [activeId]
  );

  useEffect(() => {
    if (!activeApkExport) return;
    if (loadedExports[activeApkExport.id] !== undefined) return;
    let cancelled = false;
    setLoadingId(activeApkExport.id);
    fetch(activeApkExport.publicUrl)
      .then((res) => (res.ok ? res.text() : Promise.reject(new Error(`HTTP ${res.status}`))))
      .then((text) => {
        if (!cancelled) {
          setLoadedExports((prev) => ({ ...prev, [activeApkExport.id]: text }));
        }
      })
      .catch(() => {
        if (!cancelled) {
          setLoadedExports((prev) => ({
            ...prev,
            [activeApkExport.id]: '// Failed to load file preview. Try downloading directly.',
          }));
        }
      })
      .finally(() => {
        if (!cancelled) setLoadingId(null);
      });
    return () => {
      cancelled = true;
    };
  }, [activeApkExport, loadedExports]);

  const activeMeta = activeInlineArtifact
    ? {
        id: activeInlineArtifact.id as StudioTabId,
        fileName: activeInlineArtifact.fileName,
        targetPath: activeInlineArtifact.targetPath,
        summary: activeInlineArtifact.summary,
        code: activeInlineArtifact.code,
      }
    : {
        id: (activeApkExport ?? APK_EXPORT_FILES[0]).id as StudioTabId,
        fileName: (activeApkExport ?? APK_EXPORT_FILES[0]).fileName,
        targetPath: (activeApkExport ?? APK_EXPORT_FILES[0]).targetPath,
        summary: (activeApkExport ?? APK_EXPORT_FILES[0]).summary,
        code: loadedExports[(activeApkExport ?? APK_EXPORT_FILES[0]).id] ?? '',
      };

  const lines = useMemo(
    () => (activeMeta.code ? activeMeta.code.split('\n') : []),
    [activeMeta.code]
  );
  const isLargeFile = lines.length > 900;

  const handleCopy = async () => {
    if (!activeMeta.code) return;
    try {
      await navigator.clipboard.writeText(activeMeta.code);
      setCopiedId(activeMeta.id);
      window.setTimeout(() => setCopiedId(null), 1800);
    } catch {
      const el = document.createElement('textarea');
      el.value = activeMeta.code;
      document.body.appendChild(el);
      el.select();
      document.execCommand('copy');
      document.body.removeChild(el);
      setCopiedId(activeMeta.id);
      window.setTimeout(() => setCopiedId(null), 1800);
    }
  };

  const handleDownload = () => {
    if (!activeMeta.code) return;
    const blob = new Blob([activeMeta.code], { type: 'text/plain;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const link = document.createElement('a');
    link.href = url;
    link.download = activeMeta.fileName;
    document.body.appendChild(link);
    link.click();
    document.body.removeChild(link);
    URL.revokeObjectURL(url);
  };

  return (
    <div
      className={`flex h-full min-h-[540px] flex-col overflow-hidden rounded-2xl border transition-colors ${
        isDark
          ? 'border-slate-800 bg-[#0B1221] text-slate-100'
          : 'border-slate-200/90 bg-white text-slate-900'
      }`}
    >
      {/* Header Bar */}
      <div
        className={`flex flex-wrap items-center justify-between gap-2 border-b px-4 py-3 ${
          isDark ? 'border-slate-800 bg-[#0F172A]' : 'border-slate-200/80 bg-slate-50/70'
        }`}
      >
        <div className="flex min-w-0 items-center gap-2.5">
          <FileCode2
            className={`h-[18px] w-[18px] shrink-0 ${
              isDark ? 'text-blue-400' : 'text-blue-600'
            }`}
          />
          <div className="min-w-0">
            <h2 className="truncate text-[14px] font-semibold">
              Android Jetpack Compose & APK Export
            </h2>
            <p
              className={`truncate font-mono text-[11px] ${
                isDark ? 'text-slate-400' : 'text-slate-500'
              }`}
            >
              {activeMeta.targetPath}
            </p>
          </div>
        </div>

        <div className="flex shrink-0 items-center gap-2">
          <button
            type="button"
            onClick={handleCopy}
            disabled={!activeMeta.code}
            className={`inline-flex min-h-[34px] items-center gap-1.5 rounded-lg border px-3 text-[12px] font-semibold transition-colors disabled:opacity-50 ${
              copiedId === activeMeta.id
                ? 'border-emerald-500/40 bg-emerald-500/15 text-emerald-600 dark:text-emerald-400'
                : isDark
                  ? 'border-slate-700 bg-slate-800/80 text-slate-200 hover:bg-slate-800'
                  : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-100'
            }`}
          >
            {copiedId === activeMeta.id ? (
              <>
                <Check className="h-3.5 w-3.5" />
                Copied
              </>
            ) : (
              <>
                <Copy className="h-3.5 w-3.5" />
                Copy
              </>
            )}
          </button>

          <button
            type="button"
            onClick={handleDownload}
            disabled={!activeMeta.code}
            className="inline-flex min-h-[34px] items-center gap-1.5 rounded-lg bg-blue-600 px-3 text-[12px] font-semibold text-white transition-colors hover:bg-blue-700 disabled:opacity-50"
          >
            <Download className="h-3.5 w-3.5" />
            Download {activeMeta.fileName.endsWith('.md') ? '.md' : activeMeta.fileName.endsWith('.xml') ? '.xml' : '.kt'}
          </button>

          <a
            href="/apk-exports/Snagly-Android-Repo.zip"
            download="Snagly-Android-Repo.zip"
            className={`inline-flex min-h-[34px] items-center gap-1.5 rounded-lg border px-3 text-[12px] font-semibold transition-colors ${
              isDark
                ? 'border-emerald-500/40 bg-emerald-500/15 text-emerald-300 hover:bg-emerald-500/25'
                : 'border-emerald-600/30 bg-emerald-50 text-emerald-700 hover:bg-emerald-100'
            }`}
          >
            <FolderArchive className="h-3.5 w-3.5" />
            GitHub Repo .zip
          </a>
        </div>
      </div>

      {/* File Selector Tabs */}
      <div
        className={`flex items-center justify-between gap-2 overflow-x-auto border-b px-3 ${
          isDark ? 'border-slate-800 bg-[#0D1526]' : 'border-slate-200/80 bg-white'
        }`}
      >
        <div className="flex items-center gap-1">
          {KOTLIN_ARTIFACTS.map((artifact) => {
            const active = artifact.id === activeId;
            return (
              <button
                key={artifact.id}
                type="button"
                onClick={() => setActiveId(artifact.id)}
                className={`relative whitespace-nowrap px-3 py-2.5 text-[12.5px] font-medium transition-colors ${
                  active
                    ? isDark
                      ? 'text-blue-400'
                      : 'text-blue-600'
                    : isDark
                      ? 'text-slate-400 hover:text-slate-200'
                      : 'text-slate-500 hover:text-slate-900'
                }`}
              >
                {artifact.label}
                {active && (
                  <span className="absolute inset-x-2 bottom-0 h-[2px] rounded-full bg-blue-500" />
                )}
              </button>
            );
          })}

          <span
            className={`mx-1 h-4 w-px shrink-0 ${isDark ? 'bg-slate-800' : 'bg-slate-200'}`}
            aria-hidden="true"
          />

          {APK_EXPORT_FILES.map((file) => {
            const active = file.id === activeId;
            return (
              <button
                key={file.id}
                type="button"
                onClick={() => setActiveId(file.id)}
                className={`relative whitespace-nowrap px-3 py-2.5 text-[12.5px] font-medium transition-colors ${
                  active
                    ? isDark
                      ? 'text-blue-400'
                      : 'text-blue-600'
                    : isDark
                      ? 'text-slate-400 hover:text-slate-200'
                      : 'text-slate-500 hover:text-slate-900'
                }`}
              >
                {file.label}
                {active && (
                  <span className="absolute inset-x-2 bottom-0 h-[2px] rounded-full bg-blue-500" />
                )}
              </button>
            );
          })}
        </div>
        <span
          className={`hidden shrink-0 pr-1 font-mono text-[11px] tabular-nums sm:inline ${
            isDark ? 'text-slate-500' : 'text-slate-400'
          }`}
        >
          {lines.length} lines
        </span>
      </div>

      {/* Concise File Purpose Note */}
      <div
        className={`border-b px-4 py-2 text-[12px] ${
          isDark
            ? 'border-slate-800/80 bg-slate-900/50 text-slate-400'
            : 'border-slate-100 bg-slate-50/50 text-slate-600'
        }`}
      >
        {activeMeta.summary}
      </div>

      {/* Source Viewer */}
      <div className="snagly-scroll flex-1 overflow-auto bg-[#0B1120] p-4 font-mono text-[12px] leading-[1.65] text-slate-200">
        {loadingId === activeMeta.id && !activeMeta.code ? (
          <div className="flex h-full min-h-[240px] items-center justify-center gap-2 text-slate-400">
            <Loader2 className="h-4 w-4 animate-spin" />
            Loading full file…
          </div>
        ) : isLargeFile ? (
          <pre className="whitespace-pre text-slate-200">{activeMeta.code}</pre>
        ) : (
          <table className="w-full border-collapse">
            <tbody>
              {lines.map((line, i) => (
                <tr key={i} className="hover:bg-slate-800/40">
                  <td className="w-10 select-none pr-4 text-right align-top text-[11px] text-slate-600 tabular-nums">
                    {i + 1}
                  </td>
                  <td className="whitespace-pre text-slate-200">{line || ' '}</td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </div>
  );
}
