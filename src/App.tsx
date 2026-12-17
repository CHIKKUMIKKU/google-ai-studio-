import React, { useEffect, useState } from 'react';
import {
  Battery,
  ChevronRight,
  Code2,
  Monitor,
  Moon,
  RotateCcw,
  Signal,
  Smartphone,
  Sun,
  Wifi,
} from 'lucide-react';
import { AndroidSettingsPreview } from './components/AndroidSettingsPreview';
import { KotlinStudioPanel } from './components/KotlinStudioPanel';
import { ROUTE_SHORT_CODES, ROUTE_TITLES } from './data/settingsCatalog';
import {
  DarkModeOption,
  DEFAULT_SNAGLY_SETTINGS,
  SettingsRoute,
  SnaglySettingsState,
} from './types/settings';

const STORAGE_KEY = 'snagly_settings_studio_v1';

const NAV_ROUTES: SettingsRoute[] = [
  'root',
  'tabs',
  'privacy_vault',
  'media_downloader',
  'display_layout',
  'site_permissions',
  'advanced',
  'about',
];

function loadInitialSettings(): SnaglySettingsState {
  try {
    const raw = window.localStorage.getItem(STORAGE_KEY);
    if (!raw) return DEFAULT_SNAGLY_SETTINGS;
    return { ...DEFAULT_SNAGLY_SETTINGS, ...JSON.parse(raw) };
  } catch {
    return DEFAULT_SNAGLY_SETTINGS;
  }
}

export default function App() {
  const [settings, setSettings] = useState<SnaglySettingsState>(loadInitialSettings);
  const [activeRoute, setActiveRoute] = useState<SettingsRoute>('root');
  const [mobileTab, setMobileTab] = useState<'preview' | 'code'>('preview');
  const [systemPrefersDark, setSystemPrefersDark] = useState<boolean>(() =>
    typeof window !== 'undefined'
      ? window.matchMedia('(prefers-color-scheme: dark)').matches
      : false
  );

  useEffect(() => {
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    const onChange = (e: MediaQueryListEvent) => setSystemPrefersDark(e.matches);
    mq.addEventListener('change', onChange);
    return () => mq.removeEventListener('change', onChange);
  }, []);

  const isDark =
    settings.darkMode === 'Dark' ||
    (settings.darkMode === 'System' && systemPrefersDark);

  useEffect(() => {
    document.documentElement.classList.toggle('dark', isDark);
  }, [isDark]);

  useEffect(() => {
    try {
      window.localStorage.setItem(STORAGE_KEY, JSON.stringify(settings));
    } catch {
      // Ignore storage quota errors in sandboxed iframes
    }
  }, [settings]);

  const updateSetting = <K extends keyof SnaglySettingsState>(
    key: K,
    value: SnaglySettingsState[K]
  ) => {
    setSettings((prev) => ({ ...prev, [key]: value }));
  };

  const resetAllSettings = () => {
    setSettings(DEFAULT_SNAGLY_SETTINGS);
  };

  const cycleTheme = () => {
    const order: DarkModeOption[] = ['Light', 'Dark', 'System'];
    const next = order[(order.indexOf(settings.darkMode) + 1) % order.length];
    updateSetting('darkMode', next);
  };

  return (
    <div
      className={`flex min-h-screen flex-col transition-colors duration-200 ${
        isDark ? 'bg-[#060B16] text-slate-100' : 'bg-[#F1F5F9] text-slate-900'
      }`}
    >
      {/* Top 3-Zone Studio Bar */}
      <header
        className={`sticky top-0 z-30 border-b backdrop-blur-md transition-colors ${
          isDark
            ? 'border-slate-800/90 bg-[#0B1120]/90'
            : 'border-slate-200/90 bg-white/90'
        }`}
      >
        <div className="mx-auto flex h-14 max-w-[1440px] items-center justify-between gap-4 px-4 sm:px-6">
          {/* Left: Brand Logo & Title */}
          <div className="flex min-w-0 items-center gap-2.5">
            <img
              src="/assets/aistudio/snagly_logo_faebad1b.png"
              alt="Snagly"
              className="h-7 w-7 shrink-0 object-contain"
            />
            <div className="min-w-0">
              <div className="truncate text-[14.5px] font-bold tracking-tight">
                Snagly Settings UI
              </div>
              <div
                className={`hidden truncate text-[11px] sm:block ${
                  isDark ? 'text-slate-400' : 'text-slate-500'
                }`}
              >
                2-Tier Material 3 Redesign · Jetpack Compose APK
              </div>
            </div>
          </div>

          {/* Center: Mobile/Tablet Preview <-> Kotlin Code Toggle */}
          <div
            className={`flex items-center rounded-xl p-1 lg:hidden ${
              isDark ? 'bg-slate-800/90' : 'bg-slate-100'
            }`}
          >
            <button
              type="button"
              onClick={() => setMobileTab('preview')}
              className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-[12px] font-semibold transition-colors ${
                mobileTab === 'preview'
                  ? isDark
                    ? 'bg-slate-900 text-white shadow-xs'
                    : 'bg-white text-slate-900 shadow-xs'
                  : isDark
                    ? 'text-slate-400'
                    : 'text-slate-600'
              }`}
            >
              <Smartphone className="h-3.5 w-3.5" />
              Preview
            </button>
            <button
              type="button"
              onClick={() => setMobileTab('code')}
              className={`inline-flex items-center gap-1.5 rounded-lg px-3 py-1.5 text-[12px] font-semibold transition-colors ${
                mobileTab === 'code'
                  ? isDark
                    ? 'bg-slate-900 text-white shadow-xs'
                    : 'bg-white text-slate-900 shadow-xs'
                  : isDark
                    ? 'text-slate-400'
                    : 'text-slate-600'
              }`}
            >
              <Code2 className="h-3.5 w-3.5" />
              Kotlin
            </button>
          </div>

          {/* Right: Theme Switcher & Reset */}
          <div className="flex shrink-0 items-center gap-2">
            <button
              type="button"
              onClick={cycleTheme}
              title={`Theme: ${settings.darkMode} (click to cycle)`}
              className={`inline-flex h-9 items-center gap-1.5 rounded-xl border px-3 text-[12px] font-semibold whitespace-nowrap transition-colors ${
                isDark
                  ? 'border-slate-800 bg-slate-900 text-slate-200 hover:bg-slate-800'
                  : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
              }`}
            >
              {settings.darkMode === 'Dark' ? (
                <Moon className="h-3.5 w-3.5 text-blue-400" />
              ) : settings.darkMode === 'Light' ? (
                <Sun className="h-3.5 w-3.5 text-amber-500" />
              ) : (
                <Monitor className="h-3.5 w-3.5 text-blue-500" />
              )}
              <span className="hidden sm:inline">{settings.darkMode}</span>
            </button>

            <button
              type="button"
              onClick={resetAllSettings}
              title="Reset preview settings to factory defaults"
              className={`inline-flex h-9 items-center gap-1.5 rounded-xl border px-3 text-[12px] font-medium whitespace-nowrap transition-colors ${
                isDark
                  ? 'border-slate-800 bg-slate-900 text-slate-300 hover:bg-slate-800'
                  : 'border-slate-200 bg-white text-slate-600 hover:bg-slate-50'
              }`}
            >
              <RotateCcw className="h-3.5 w-3.5" />
              <span className="hidden sm:inline">Reset</span>
            </button>
          </div>
        </div>
      </header>

      {/* Responsive Workspace Grid */}
      <main className="mx-auto flex w-full max-w-[1440px] flex-1 gap-5 px-4 py-5 sm:px-6">
        {/* Left Tier Hierarchy Navigator (XL Desktop) */}
        <aside className="hidden w-[228px] shrink-0 flex-col gap-4 xl:flex">
          <div
            className={`rounded-2xl border p-3 ${
              isDark
                ? 'border-slate-800 bg-[#0B1221]'
                : 'border-slate-200/90 bg-white'
            }`}
          >
            <div
              className={`px-2 pb-2 text-[11px] font-semibold uppercase tracking-wider ${
                isDark ? 'text-slate-400' : 'text-slate-500'
              }`}
            >
              2-Tier Screens
            </div>
            <nav className="space-y-0.5">
              {NAV_ROUTES.map((route) => {
                const active = activeRoute === route;
                const isRoot = route === 'root';
                return (
                  <button
                    key={route}
                    type="button"
                    onClick={() => setActiveRoute(route)}
                    className={`flex w-full items-center justify-between gap-2 rounded-xl px-2.5 py-2 text-left text-[12.5px] font-medium transition-colors ${
                      active
                        ? isDark
                          ? 'bg-blue-500/15 text-blue-300'
                          : 'bg-blue-50 text-blue-700'
                        : isDark
                          ? 'text-slate-300 hover:bg-slate-800/70'
                          : 'text-slate-600 hover:bg-slate-100/80'
                    }`}
                  >
                    <span className="flex min-w-0 items-center gap-1.5 truncate">
                      {!isRoot && (
                        <ChevronRight className="h-3 w-3 shrink-0 opacity-50" />
                      )}
                      <span className="truncate">{ROUTE_TITLES[route]}</span>
                    </span>
                    <span
                      className={`shrink-0 font-mono text-[10px] tabular-nums ${
                        active
                          ? isDark
                            ? 'text-blue-400'
                            : 'text-blue-600'
                          : isDark
                            ? 'text-slate-500'
                            : 'text-slate-400'
                      }`}
                    >
                      {ROUTE_SHORT_CODES[route]}
                    </span>
                  </button>
                );
              })}
            </nav>
          </div>

          {/* Spec Geometry Reference */}
          <div
            className={`rounded-2xl border p-3.5 text-[12px] ${
              isDark
                ? 'border-slate-800 bg-[#0B1221] text-slate-400'
                : 'border-slate-200/90 bg-white text-slate-600'
            }`}
          >
            <div
              className={`mb-2 text-[11px] font-semibold uppercase tracking-wider ${
                isDark ? 'text-slate-300' : 'text-slate-700'
              }`}
            >
              Spec Geometry
            </div>
            <dl className="space-y-1.5 font-mono text-[11px] tabular-nums">
              <div className="flex justify-between">
                <span>Inset Card</span>
                <span className={isDark ? 'text-slate-200' : 'text-slate-900'}>16dp radius</span>
              </div>
              <div className="flex justify-between">
                <span>Row Height</span>
                <span className={isDark ? 'text-slate-200' : 'text-slate-900'}>56dp min</span>
              </div>
              <div className="flex justify-between">
                <span>Leading Icon</span>
                <span className={isDark ? 'text-slate-200' : 'text-slate-900'}>22dp + 16dp</span>
              </div>
              <div className="flex justify-between">
                <span>Hairline Div</span>
                <span className={isDark ? 'text-slate-200' : 'text-slate-900'}>0.5dp @ 54dp</span>
              </div>
              <div className="flex justify-between">
                <span>Typography</span>
                <span className={isDark ? 'text-slate-200' : 'text-slate-900'}>15sp / 12sp</span>
              </div>
            </dl>
          </div>
        </aside>

        {/* Center Interactive Android Viewport */}
        <section
          className={`flex flex-col items-center ${
            mobileTab === 'preview' ? 'flex w-full lg:w-[404px] lg:shrink-0' : 'hidden lg:flex lg:w-[404px] lg:shrink-0'
          }`}
        >
          <div
            className={`relative flex h-[calc(100vh-104px)] min-h-[640px] max-h-[820px] w-full max-w-[404px] flex-col overflow-hidden rounded-[34px] border-[6px] shadow-xl transition-colors ${
              isDark
                ? 'border-slate-800 bg-[#0B1120] shadow-black/50'
                : 'border-slate-900 bg-[#F8FAFC] shadow-slate-900/10'
            }`}
          >
            {/* Realistic Android Status Bar */}
            <div
              className={`flex h-7 shrink-0 items-center justify-between px-6 text-[11px] font-semibold tabular-nums select-none ${
                isDark
                  ? 'bg-[#0B1120] text-slate-300'
                  : 'bg-[#F8FAFC] text-slate-700'
              }`}
            >
              <span>9:41</span>
              <div className="flex items-center gap-1.5">
                <Signal className="h-3 w-3" />
                <Wifi className="h-3 w-3" />
                <Battery className="h-3.5 w-3.5" />
              </div>
            </div>

            {/* Live Snagly 2-Tier Settings Screen */}
            <div className="min-h-0 flex-1 overflow-hidden">
              <AndroidSettingsPreview
                settings={settings}
                activeRoute={activeRoute}
                isDark={isDark}
                onNavigate={setActiveRoute}
                onUpdate={updateSetting}
                onResetAll={resetAllSettings}
              />
            </div>

            {/* Subtle Android Gesture Navigation Pill */}
            <div
              className={`flex h-5 shrink-0 items-center justify-center ${
                isDark ? 'bg-[#0B1120]' : 'bg-[#F8FAFC]'
              }`}
            >
              <div
                className={`h-1 w-28 rounded-full ${
                  isDark ? 'bg-slate-700' : 'bg-slate-300'
                }`}
              />
            </div>
          </div>
        </section>

        {/* Right Kotlin Jetpack Compose Code Studio */}
        <section
          className={`min-w-0 flex-1 ${
            mobileTab === 'code' ? 'block' : 'hidden lg:block'
          }`}
        >
          <div className="h-[calc(100vh-104px)] min-h-[640px] max-h-[820px]">
            <KotlinStudioPanel isDark={isDark} />
          </div>
        </section>
      </main>
    </div>
  );
}
