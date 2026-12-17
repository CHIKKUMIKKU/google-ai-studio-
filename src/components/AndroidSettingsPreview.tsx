import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  Activity,
  AppWindow,
  ArrowLeft,
  Bell,
  Camera,
  ChevronRight,
  Clock,
  Compass,
  Cookie,
  Database,
  Download,
  ExternalLink,
  EyeOff,
  FileText,
  Film,
  Fingerprint,
  Folder,
  Gauge,
  Globe,
  Headphones,
  Home,
  Info,
  KeyRound,
  Languages,
  Layers,
  LayoutGrid,
  Link2,
  Lock,
  MapPin,
  Mic,
  Monitor,
  Moon,
  Palette,
  PlayCircle,
  RefreshCw,
  RotateCcw,
  ScanEye,
  Search,
  Share2,
  Shield,
  ShieldAlert,
  ShieldCheck,
  Sliders,
  Smartphone,
  Sparkles,
  Star,
  Sun,
  Trash2,
  Type,
  Wifi,
  X,
  Code2,
  PanelTop,
  FormInput,
} from 'lucide-react';
import {
  formatHomePageValue,
  formatVideoQualityValue,
  ROUTE_TITLES,
  SEARCHABLE_SETTINGS,
  TRANSLATION_LANGUAGES,
} from '../data/settingsCatalog';
import {
  ActiveModal,
  AddressBarPosition,
  AutoPlayOption,
  CookiesOption,
  DarkModeOption,
  PopupsOption,
  SearchableSetting,
  SearchEngineOption,
  SettingsRoute,
  SimultaneousDownloads,
  SitePermissionOption,
  SnaglySettingsState,
  UserAgentOption,
  VideoQualityOption,
} from '../types/settings';
import { SettingsModals } from './SettingsModals';
import { InsetSettingsCard, M3Switch, SettingsRow } from './SettingsPrimitives';

interface AndroidSettingsPreviewProps {
  settings: SnaglySettingsState;
  activeRoute: SettingsRoute;
  isDark: boolean;
  onNavigate: (route: SettingsRoute) => void;
  onUpdate: <K extends keyof SnaglySettingsState>(
    key: K,
    value: SnaglySettingsState[K]
  ) => void;
  onResetAll: () => void;
}

export function AndroidSettingsPreview({
  settings,
  activeRoute,
  isDark,
  onNavigate,
  onUpdate,
  onResetAll,
}: AndroidSettingsPreviewProps) {
  const [searchOpen, setSearchOpen] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');
  const [activeModal, setActiveModal] = useState<ActiveModal>(null);
  const [snackbar, setSnackbar] = useState<string | null>(null);
  const [highlightedId, setHighlightedId] = useState<string | null>(null);
  const [transitionDir, setTransitionDir] = useState<'forward' | 'back'>('forward');
  const [checkingUpdate, setCheckingUpdate] = useState(false);

  const scrollContainerRef = useRef<HTMLDivElement>(null);
  const searchInputRef = useRef<HTMLInputElement>(null);
  const snackbarTimerRef = useRef<number | null>(null);

  const showToast = (message: string) => {
    setSnackbar(message);
    if (snackbarTimerRef.current) {
      window.clearTimeout(snackbarTimerRef.current);
    }
    snackbarTimerRef.current = window.setTimeout(() => {
      setSnackbar(null);
    }, 2400);
  };

  useEffect(() => {
    return () => {
      if (snackbarTimerRef.current) window.clearTimeout(snackbarTimerRef.current);
    };
  }, []);

  useEffect(() => {
    if (searchOpen) {
      window.setTimeout(() => searchInputRef.current?.focus(), 60);
    }
  }, [searchOpen]);

  useEffect(() => {
    scrollContainerRef.current?.scrollTo({ top: 0, behavior: 'instant' as ScrollBehavior });
  }, [activeRoute]);

  const pushRoute = (route: SettingsRoute) => {
    setTransitionDir(route === 'root' ? 'back' : 'forward');
    setSearchOpen(false);
    setSearchQuery('');
    onNavigate(route);
  };

  const handleTopBack = () => {
    if (searchOpen) {
      setSearchOpen(false);
      setSearchQuery('');
      return;
    }
    if (activeRoute !== 'root') {
      pushRoute('root');
    } else {
      showToast('Returned to Snagly Browser tab');
    }
  };

  // Filtered cross-tier search items
  const searchResults = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return SEARCHABLE_SETTINGS.slice(0, 12);
    return SEARCHABLE_SETTINGS.filter(
      (item) =>
        item.title.toLowerCase().includes(q) ||
        (item.subtitle?.toLowerCase().includes(q) ?? false) ||
        item.breadcrumb.toLowerCase().includes(q) ||
        item.keywords.some((kw) => kw.toLowerCase().includes(q))
    );
  }, [searchQuery]);

  // Modal openers
  const openSearchEngineDialog = () =>
    setActiveModal({
      type: 'radio',
      title: 'Search Engine',
      subtitle: 'Used for address bar searches',
      currentValue: settings.searchEngine,
      options: (['Google', 'DuckDuckGo', 'Bing', 'Brave', 'Yahoo'] as SearchEngineOption[]).map(
        (eng) => ({ value: eng, label: eng })
      ),
      onSelect: (val) => {
        onUpdate('searchEngine', val as SearchEngineOption);
        showToast(`Search engine set to ${val}`);
      },
    });

  const openVideoQualityDialog = () =>
    setActiveModal({
      type: 'radio',
      title: 'Video Download Quality',
      subtitle: 'Default stream quality when downloading videos',
      currentValue: settings.videoDownloadQuality,
      options: [
        { value: 'Ask every time', label: 'Ask every time', description: 'Show quality picker per video' },
        { value: '1080p HD', label: '1080p HD', description: 'Sharp Full HD playback (Recommended)' },
        { value: '720p', label: '720p', description: 'Balanced quality and file size' },
        { value: '480p', label: '480p', description: 'Fastest downloads & lowest storage' },
      ],
      onSelect: (val) => {
        onUpdate('videoDownloadQuality', val as VideoQualityOption);
        showToast(`Download quality: ${formatVideoQualityValue(val as VideoQualityOption)}`);
      },
    });

  const openDarkModeDialog = () =>
    setActiveModal({
      type: 'radio',
      title: 'Dark Mode',
      subtitle: 'Choose Snagly theme appearance',
      currentValue: settings.darkMode,
      options: [
        { value: 'System', label: 'System', description: 'Follow Android display theme' },
        { value: 'Dark', label: 'Dark', description: 'Deep slate surface for low light' },
        { value: 'Light', label: 'Light', description: 'Crisp high-contrast daylight UI' },
      ],
      onSelect: (val) => {
        onUpdate('darkMode', val as DarkModeOption);
        showToast(`Theme changed to ${val}`);
      },
    });

  const openAddressBarDialog = () =>
    setActiveModal({
      type: 'radio',
      title: 'Address Bar Position',
      currentValue: settings.addressBarPosition,
      options: [
        { value: 'Top', label: 'Top', description: 'Classic browser header' },
        { value: 'Bottom', label: 'Bottom', description: 'One-handed thumb ergonomics' },
      ],
      onSelect: (val) => {
        onUpdate('addressBarPosition', val as AddressBarPosition);
        showToast(`Address bar moved to ${val}`);
      },
    });

  const openSimultaneousDialog = () =>
    setActiveModal({
      type: 'radio',
      title: 'Simultaneous Downloads',
      subtitle: 'Active parallel download workers',
      currentValue: String(settings.simultaneousDownloads),
      options: [
        { value: '1', label: '1 file', description: 'Conserve bandwidth & battery' },
        { value: '2', label: '2 files', description: 'Steady multitasking' },
        { value: '3', label: '3 files', description: 'Recommended balance' },
        { value: '5', label: '5 files', description: 'Maximum parallel throughput' },
      ],
      onSelect: (val) => {
        const num = Number(val) as SimultaneousDownloads;
        onUpdate('simultaneousDownloads', num);
        showToast(`Simultaneous downloads: ${num} ${num === 1 ? 'file' : 'files'}`);
      },
    });

  const openAutoPlayDialog = () =>
    setActiveModal({
      type: 'radio',
      title: 'Auto-Play Webpage Videos',
      currentValue: settings.autoPlayVideos,
      options: (['Always', 'Wi-Fi Only', 'Never'] as AutoPlayOption[]).map((opt) => ({
        value: opt,
        label: opt,
      })),
      onSelect: (val) => {
        onUpdate('autoPlayVideos', val as AutoPlayOption);
        showToast(`Video auto-play: ${val}`);
      },
    });

  const openTranslationLangDialog = () =>
    setActiveModal({
      type: 'radio',
      title: 'Default Translation Language',
      currentValue: settings.translationLanguage,
      options: TRANSLATION_LANGUAGES.map((lang) => ({ value: lang, label: lang })),
      onSelect: (val) => {
        onUpdate('translationLanguage', val);
        showToast(`Translation language: ${val}`);
      },
    });

  const openPermissionDialog = (
    title: string,
    key: 'permLocation' | 'permCamera' | 'permMicrophone' | 'permNotifications'
  ) =>
    setActiveModal({
      type: 'radio',
      title,
      subtitle: 'Default permission policy for websites',
      currentValue: settings[key],
      options: [
        { value: 'Ask first', label: 'Ask first', description: 'Prompt before granting access' },
        { value: 'Allow', label: 'Allow', description: 'Permit automatically on HTTPS sites' },
        { value: 'Block', label: 'Block', description: 'Deny all site requests silently' },
      ],
      onSelect: (val) => {
        onUpdate(key, val as SitePermissionOption);
        showToast(`${title}: ${val}`);
      },
    });

  const openPopupsDialog = () =>
    setActiveModal({
      type: 'radio',
      title: 'Pop-ups & Redirects',
      currentValue: settings.popupsRedirects,
      options: [
        { value: 'Blocked', label: 'Blocked', description: 'Stop intrusive pop-ups (Recommended)' },
        { value: 'Allowed', label: 'Allowed', description: 'Allow sites to open new windows' },
      ],
      onSelect: (val) => {
        onUpdate('popupsRedirects', val as PopupsOption);
        showToast(`Pop-ups & Redirects: ${val}`);
      },
    });

  const openCookiesDialog = () =>
    setActiveModal({
      type: 'radio',
      title: 'Third-Party Cookies',
      currentValue: settings.thirdPartyCookies,
      options: [
        { value: 'Blocked in Incognito', label: 'Blocked in Incognito', description: 'Balanced compatibility' },
        { value: 'Block all', label: 'Block all', description: 'Strictest cross-site privacy' },
        { value: 'Allow all', label: 'Allow all', description: 'Allow embedded logins everywhere' },
      ],
      onSelect: (val) => {
        onUpdate('thirdPartyCookies', val as CookiesOption);
        showToast(`Third-party cookies: ${val}`);
      },
    });

  const openUserAgentDialog = () =>
    setActiveModal({
      type: 'radio',
      title: 'User-Agent String',
      subtitle: 'Browser identity sent in HTTP headers',
      currentValue: settings.userAgent,
      options: [
        { value: 'Android Mobile', label: 'Android Mobile', description: 'Chrome 131 Mobile (OAuth safe)' },
        { value: 'Desktop Chrome', label: 'Desktop Chrome', description: 'Windows 10 Chrome Desktop' },
        { value: 'iOS Safari', label: 'iOS Safari', description: 'iPhone Safari Mobile WebKit' },
      ],
      onSelect: (val) => {
        onUpdate('userAgent', val as UserAgentOption);
        showToast(`User-Agent: ${val}`);
      },
    });

  const handleJumpFromSearch = (item: SearchableSetting) => {
    setSearchOpen(false);
    setSearchQuery('');

    if (item.kind === 'submenu' && item.targetSubmenu) {
      pushRoute(item.targetSubmenu);
      return;
    }

    if (item.route !== activeRoute) {
      setTransitionDir(item.route === 'root' ? 'back' : 'forward');
      onNavigate(item.route);
    }

    setHighlightedId(item.id);
    window.setTimeout(() => {
      const el = document.getElementById(`setting-row-${item.id}`);
      el?.scrollIntoView({ behavior: 'smooth', block: 'center' });
    }, 90);
    window.setTimeout(() => setHighlightedId(null), 1500);
  };

  const handleCheckUpdates = () => {
    if (checkingUpdate) return;
    setCheckingUpdate(true);
    window.setTimeout(() => {
      setCheckingUpdate(false);
      showToast('Snagly v4.7.0 is up to date');
    }, 900);
  };

  const iconProps = { className: 'h-[22px] w-[22px]', strokeWidth: 1.75 };

  const canvasBg = isDark ? 'bg-[#0B1120] text-slate-100' : 'bg-[#F8FAFC] text-slate-900';
  const topBarBg = isDark
    ? 'bg-[#0B1120]/95 border-slate-800/80 text-slate-100'
    : 'bg-[#F8FAFC]/95 border-slate-200/80 text-slate-900';

  return (
    <div
      className={`relative flex h-full w-full flex-col overflow-hidden transition-colors duration-200 ${canvasBg}`}
    >
      {/* Fixed 56dp Top App Bar */}
      <header
        className={`sticky top-0 z-20 flex h-[56px] shrink-0 items-center gap-2 border-b px-2 backdrop-blur-md transition-colors ${topBarBg}`}
      >
        <button
          type="button"
          onClick={handleTopBack}
          aria-label={searchOpen ? 'Close search' : 'Go back'}
          className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-full transition-colors ${
            isDark ? 'hover:bg-slate-800 active:bg-slate-700' : 'hover:bg-slate-200/70 active:bg-slate-200'
          }`}
        >
          <ArrowLeft className="h-[22px] w-[22px]" strokeWidth={2} />
        </button>

        {searchOpen ? (
          <div className="flex min-w-0 flex-1 items-center gap-1.5 pr-1">
            <input
              ref={searchInputRef}
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search all settings & sub-menus..."
              className={`w-full bg-transparent text-[15px] font-medium placeholder:font-normal focus:outline-none ${
                isDark
                  ? 'text-slate-100 placeholder:text-slate-500'
                  : 'text-slate-900 placeholder:text-slate-400'
              }`}
            />
            {searchQuery && (
              <button
                type="button"
                onClick={() => setSearchQuery('')}
                aria-label="Clear search query"
                className={`flex h-9 w-9 shrink-0 items-center justify-center rounded-full ${
                  isDark ? 'text-slate-400 hover:bg-slate-800' : 'text-slate-500 hover:bg-slate-200/70'
                }`}
              >
                <X className="h-4 w-4" />
              </button>
            )}
          </div>
        ) : (
          <>
            <h1 className="min-w-0 flex-1 truncate text-[18px] font-semibold tracking-[-0.01em]">
              {ROUTE_TITLES[activeRoute]}
            </h1>
            {activeRoute === 'root' && (
              <button
                type="button"
                onClick={() => setSearchOpen(true)}
                aria-label="Search settings"
                className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-full transition-colors ${
                  isDark
                    ? 'text-slate-200 hover:bg-slate-800 active:bg-slate-700'
                    : 'text-slate-700 hover:bg-slate-200/70 active:bg-slate-200'
                }`}
              >
                <Search className="h-[21px] w-[21px]" strokeWidth={2} />
              </button>
            )}
          </>
        )}
      </header>

      {/* Scrollable Screen Content */}
      <div
        ref={scrollContainerRef}
        className="snagly-scroll flex-1 overflow-y-auto pb-8 pt-3"
      >
        {/* Cross-Tier Global Search View */}
        {searchOpen ? (
          <div className="space-y-3 px-4">
            <div
              className={`px-1 text-[12px] font-medium ${
                isDark ? 'text-slate-400' : 'text-slate-500'
              }`}
            >
              {searchQuery.trim()
                ? `${searchResults.length} matching ${searchResults.length === 1 ? 'setting' : 'settings'} across Main & Sub-Menus`
                : 'Quick jump across Root & Sub-Menus A–G'}
            </div>

            {searchResults.length === 0 ? (
              <div
                className={`flex flex-col items-center rounded-[16px] border px-6 py-10 text-center ${
                  isDark
                    ? 'border-slate-800 bg-[#0F172A]'
                    : 'border-slate-200/80 bg-white'
                }`}
              >
                <Search
                  className={`mb-3 h-7 w-7 ${isDark ? 'text-slate-600' : 'text-slate-300'}`}
                />
                <p className="text-[14px] font-semibold">No matching settings</p>
                <p
                  className={`mt-1 text-[12px] ${
                    isDark ? 'text-slate-400' : 'text-slate-500'
                  }`}
                >
                  Try searching for &ldquo;sniffer&rdquo;, &ldquo;HTTPS&rdquo;, &ldquo;bottom&rdquo;, or &ldquo;zoom&rdquo;.
                </p>
                <button
                  type="button"
                  onClick={() => setSearchQuery('')}
                  className="mt-4 min-h-[38px] rounded-xl bg-blue-600 px-4 text-[13px] font-semibold text-white hover:bg-blue-700"
                >
                  Clear search
                </button>
              </div>
            ) : (
              <div
                className={`overflow-hidden rounded-[16px] border ${
                  isDark
                    ? 'border-slate-800/90 bg-[#0F172A]'
                    : 'border-slate-200/80 bg-white'
                }`}
              >
                {searchResults.map((item, idx) => {
                  const boolKey = item.booleanKey;
                  const isBool = item.kind === 'toggle' && boolKey;
                  const currentBool = isBool ? Boolean(settings[boolKey]) : false;

                  return (
                    <React.Fragment key={item.id}>
                      <div
                        role="button"
                        tabIndex={0}
                        onClick={() => {
                          if (isBool && boolKey) {
                            onUpdate(boolKey, (!currentBool) as never);
                          } else {
                            handleJumpFromSearch(item);
                          }
                        }}
                        onKeyDown={(e) => {
                          if (e.key === 'Enter' || e.key === ' ') {
                            e.preventDefault();
                            if (isBool && boolKey) {
                              onUpdate(boolKey, (!currentBool) as never);
                            } else {
                              handleJumpFromSearch(item);
                            }
                          }
                        }}
                        className={`flex min-h-[58px] cursor-pointer items-center justify-between gap-3 px-4 py-2.5 transition-colors ${
                          isDark ? 'hover:bg-slate-800/60' : 'hover:bg-slate-50'
                        }`}
                      >
                        <div className="min-w-0 flex-1">
                          <div className="truncate text-[14px] font-medium">{item.title}</div>
                          <div
                            className={`mt-0.5 truncate text-[11px] ${
                              isDark ? 'text-blue-400/90' : 'text-blue-600/90'
                            }`}
                          >
                            {item.breadcrumb}
                          </div>
                        </div>
                        {isBool && boolKey ? (
                          <M3Switch
                            checked={currentBool}
                            onChange={(val) => onUpdate(boolKey, val as never)}
                            isDark={isDark}
                            ariaLabel={item.title}
                          />
                        ) : (
                          <ChevronRight
                            className={`h-[18px] w-[18px] shrink-0 ${
                              isDark ? 'text-slate-500' : 'text-slate-400'
                            }`}
                          />
                        )}
                      </div>
                      {idx < searchResults.length - 1 && (
                        <div
                          className={`ml-4 h-[0.5px] ${
                            isDark ? 'bg-slate-800' : 'bg-slate-200/90'
                          }`}
                        />
                      )}
                    </React.Fragment>
                  );
                })}
              </div>
            )}
          </div>
        ) : (
          <div
            key={activeRoute}
            className={`space-y-4 ${
              transitionDir === 'forward' ? 'animate-slide-right' : 'animate-slide-left'
            }`}
          >
            {/* TIER 1: MAIN SETTINGS SCREEN (ROOT — EXACTLY 5 GROUPED INSET CARDS) */}
            {activeRoute === 'root' && (
              <>
                {/* Card 1: General */}
                <InsetSettingsCard title="General" isDark={isDark}>
                  <SettingsRow
                    id="search_engine"
                    icon={<Search {...iconProps} />}
                    title="Search Engine"
                    value={settings.searchEngine}
                    showChevron
                    onClick={openSearchEngineDialog}
                    isDark={isDark}
                    highlighted={highlightedId === 'search_engine'}
                  />
                  <SettingsRow
                    id="home_page"
                    icon={<Home {...iconProps} />}
                    title="Home Page"
                    value={formatHomePageValue(settings)}
                    showChevron
                    onClick={() => setActiveModal({ type: 'home_page' })}
                    isDark={isDark}
                    highlighted={highlightedId === 'home_page'}
                  />
                  <SettingsRow
                    id="default_browser"
                    icon={<Compass {...iconProps} />}
                    title="Default Browser"
                    value={settings.isDefaultBrowser ? 'Snagly' : 'Set Default'}
                    showChevron
                    onClick={() => setActiveModal({ type: 'default_browser' })}
                    isDark={isDark}
                    highlighted={highlightedId === 'default_browser'}
                  />
                  <SettingsRow
                    id="tabs_navigation"
                    icon={<Layers {...iconProps} />}
                    title="Tabs & Navigation"
                    subtitle="Toolbar position, background tabs"
                    showChevron
                    onClick={() => pushRoute('tabs')}
                    isDark={isDark}
                    highlighted={highlightedId === 'tabs_navigation'}
                  />
                </InsetSettingsCard>

                {/* Card 2: Privacy & Security */}
                <InsetSettingsCard title="Privacy & Security" isDark={isDark}>
                  <SettingsRow
                    id="ad_blocker"
                    icon={<ShieldCheck {...iconProps} />}
                    title="Built-in Ad Blocker"
                    subtitle="Block ads and pop-up networks"
                    checked={settings.adBlocker}
                    onCheckedChange={(v) => {
                      onUpdate('adBlocker', v);
                      showToast(v ? 'Built-in Ad Blocker ON' : 'Built-in Ad Blocker OFF');
                    }}
                    isDark={isDark}
                    highlighted={highlightedId === 'ad_blocker'}
                  />
                  <SettingsRow
                    id="tracking_protection"
                    icon={<EyeOff {...iconProps} />}
                    title="Tracking Protection"
                    subtitle="Strip analytics & cross-site trackers"
                    checked={settings.trackingProtection}
                    onCheckedChange={(v) => {
                      onUpdate('trackingProtection', v);
                      showToast(v ? 'Tracking Protection ON' : 'Tracking Protection OFF');
                    }}
                    isDark={isDark}
                    highlighted={highlightedId === 'tracking_protection'}
                  />
                  <SettingsRow
                    id="privacy_vault"
                    icon={<Lock {...iconProps} />}
                    title="Privacy & Vault Settings"
                    subtitle="HTTPS-Only, biometric lock, autofill"
                    showChevron
                    onClick={() => pushRoute('privacy_vault')}
                    isDark={isDark}
                    highlighted={highlightedId === 'privacy_vault'}
                  />
                  <SettingsRow
                    id="clear_browsing_data"
                    icon={<Trash2 {...iconProps} />}
                    title="Clear Browsing Data"
                    subtitle="History, cookies, cache, passwords"
                    showChevron
                    onClick={() => setActiveModal({ type: 'clear_data' })}
                    isDark={isDark}
                    highlighted={highlightedId === 'clear_browsing_data'}
                  />
                </InsetSettingsCard>

                {/* Card 3: Downloads & Media */}
                <InsetSettingsCard title="Downloads & Media" isDark={isDark}>
                  <SettingsRow
                    id="download_location"
                    icon={<Folder {...iconProps} />}
                    title="Download Location"
                    value={settings.downloadLocation}
                    showChevron
                    onClick={() => setActiveModal({ type: 'download_location' })}
                    isDark={isDark}
                    highlighted={highlightedId === 'download_location'}
                  />
                  <SettingsRow
                    id="wifi_only_downloads"
                    icon={<Wifi {...iconProps} />}
                    title="Download over Wi-Fi Only"
                    checked={settings.wifiOnlyDownloads}
                    onCheckedChange={(v) => onUpdate('wifiOnlyDownloads', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'wifi_only_downloads'}
                  />
                  <SettingsRow
                    id="video_download_quality"
                    icon={<Film {...iconProps} />}
                    title="Video Download Quality"
                    value={formatVideoQualityValue(settings.videoDownloadQuality)}
                    showChevron
                    onClick={openVideoQualityDialog}
                    isDark={isDark}
                    highlighted={highlightedId === 'video_download_quality'}
                  />
                  <SettingsRow
                    id="media_downloader_controls"
                    icon={<Download {...iconProps} />}
                    title="Media & Downloader Controls"
                    subtitle="Video sniffer, engine & background audio"
                    showChevron
                    onClick={() => pushRoute('media_downloader')}
                    isDark={isDark}
                    highlighted={highlightedId === 'media_downloader_controls'}
                  />
                </InsetSettingsCard>

                {/* Card 4: Appearance & Display */}
                <InsetSettingsCard title="Appearance & Display" isDark={isDark}>
                  <SettingsRow
                    id="dark_mode"
                    icon={isDark ? <Moon {...iconProps} /> : <Sun {...iconProps} />}
                    title="Dark Mode"
                    value={settings.darkMode}
                    showChevron
                    onClick={openDarkModeDialog}
                    isDark={isDark}
                    highlighted={highlightedId === 'dark_mode'}
                  />
                  <SettingsRow
                    id="font_size"
                    icon={<Type {...iconProps} />}
                    title="Font Size"
                    value={`${settings.fontSize}%`}
                    showChevron
                    onClick={() => setActiveModal({ type: 'font_size' })}
                    isDark={isDark}
                    highlighted={highlightedId === 'font_size'}
                  />
                  <SettingsRow
                    id="display_layout"
                    icon={<Palette {...iconProps} />}
                    title="Display & Layout"
                    subtitle="Force dark pages, desktop mode, translation"
                    showChevron
                    onClick={() => pushRoute('display_layout')}
                    isDark={isDark}
                    highlighted={highlightedId === 'display_layout'}
                  />
                </InsetSettingsCard>

                {/* Card 5: Web & System */}
                <InsetSettingsCard title="Web & System" isDark={isDark}>
                  <SettingsRow
                    id="site_permissions"
                    icon={<Sliders {...iconProps} />}
                    title="Site Permissions"
                    subtitle="Location, camera, mic, JavaScript"
                    showChevron
                    onClick={() => pushRoute('site_permissions')}
                    isDark={isDark}
                    highlighted={highlightedId === 'site_permissions'}
                  />
                  <SettingsRow
                    id="advanced_settings"
                    icon={<Gauge {...iconProps} />}
                    title="Advanced Settings"
                    subtitle="Data saver, user-agent, reset defaults"
                    showChevron
                    onClick={() => pushRoute('advanced')}
                    isDark={isDark}
                    highlighted={highlightedId === 'advanced_settings'}
                  />
                  <SettingsRow
                    id="about_snagly"
                    icon={<Info {...iconProps} />}
                    title="About Snagly"
                    value="v4.7.0"
                    showChevron
                    onClick={() => pushRoute('about')}
                    isDark={isDark}
                    highlighted={highlightedId === 'about_snagly'}
                  />
                </InsetSettingsCard>
              </>
            )}

            {/* TIER 2: SUB-MENU A — TABS & NAVIGATION */}
            {activeRoute === 'tabs' && (
              <>
                <InsetSettingsCard title="Behavior" isDark={isDark}>
                  <SettingsRow
                    id="open_links_external"
                    icon={<ExternalLink {...iconProps} />}
                    title="Open Links in External Apps"
                    subtitle="Launch native apps for supported links"
                    checked={settings.openLinksExternal}
                    onCheckedChange={(v) => onUpdate('openLinksExternal', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'open_links_external'}
                  />
                  <SettingsRow
                    id="open_tabs_background"
                    icon={<AppWindow {...iconProps} />}
                    title="Open New Tabs in Background"
                    subtitle="Stay on current tab while loading links"
                    checked={settings.openTabsInBackground}
                    onCheckedChange={(v) => onUpdate('openTabsInBackground', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'open_tabs_background'}
                  />
                  <SettingsRow
                    id="auto_hibernate_tabs"
                    icon={<Clock {...iconProps} />}
                    title="Auto-Hibernate Inactive Tabs"
                    subtitle="Sleep background tabs to save memory"
                    checked={settings.autoHibernateTabs}
                    onCheckedChange={(v) => onUpdate('autoHibernateTabs', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'auto_hibernate_tabs'}
                  />
                </InsetSettingsCard>

                <InsetSettingsCard title="Toolbar" isDark={isDark}>
                  <SettingsRow
                    id="address_bar_position"
                    icon={<PanelTop {...iconProps} />}
                    title="Address Bar Position"
                    value={settings.addressBarPosition}
                    showChevron
                    onClick={openAddressBarDialog}
                    isDark={isDark}
                    highlighted={highlightedId === 'address_bar_position'}
                  />
                  <SettingsRow
                    id="auto_hide_toolbar"
                    icon={<LayoutGrid {...iconProps} />}
                    title="Auto-Hide Toolbar on Scroll"
                    subtitle="Hide top bar while reading articles"
                    checked={settings.autoHideToolbar}
                    onCheckedChange={(v) => onUpdate('autoHideToolbar', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'auto_hide_toolbar'}
                  />
                </InsetSettingsCard>
              </>
            )}

            {/* TIER 2: SUB-MENU B — PRIVACY & VAULT SETTINGS */}
            {activeRoute === 'privacy_vault' && (
              <>
                <InsetSettingsCard title="Protection" isDark={isDark}>
                  <SettingsRow
                    id="https_only_mode"
                    icon={<Lock {...iconProps} />}
                    title="HTTPS-Only Mode"
                    subtitle="Prefer encrypted connections on all sites"
                    checked={settings.httpsOnlyMode}
                    onCheckedChange={(v) => onUpdate('httpsOnlyMode', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'https_only_mode'}
                  />
                  <SettingsRow
                    id="do_not_track"
                    icon={<Shield {...iconProps} />}
                    title="Do Not Track Header"
                    subtitle="Include DNT request header on navigation"
                    checked={settings.doNotTrackHeader}
                    onCheckedChange={(v) => onUpdate('doNotTrackHeader', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'do_not_track'}
                  />
                  <SettingsRow
                    id="safe_browsing"
                    icon={<ShieldAlert {...iconProps} />}
                    title="Safe Browsing Warning"
                    subtitle="Warn before deceptive or unsafe downloads"
                    checked={settings.safeBrowsingWarning}
                    onCheckedChange={(v) => onUpdate('safeBrowsingWarning', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'safe_browsing'}
                  />
                </InsetSettingsCard>

                <InsetSettingsCard title="Incognito & Lock" isDark={isDark}>
                  <SettingsRow
                    id="vault_lock"
                    icon={<Fingerprint {...iconProps} />}
                    title="App Lock / Biometric Vault"
                    subtitle={
                      settings.vaultPin
                        ? settings.vaultLockEnabled
                          ? 'Active · 4-digit PIN + Biometrics'
                          : 'Paused · Tap to resume or change PIN'
                        : 'Set up 4-digit PIN & biometric unlock'
                    }
                    value={settings.vaultLockEnabled ? 'On' : settings.vaultPin ? 'Off' : 'Set PIN'}
                    showChevron
                    onClick={() => setActiveModal({ type: 'vault_pin' })}
                    isDark={isDark}
                    highlighted={highlightedId === 'vault_lock'}
                  />
                  <SettingsRow
                    id="block_screenshots"
                    icon={<ScanEye {...iconProps} />}
                    title="Block Screenshots in Incognito"
                    subtitle="Hide private tabs in Recents switcher"
                    checked={settings.blockIncognitoScreenshots}
                    onCheckedChange={(v) => onUpdate('blockIncognitoScreenshots', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'block_screenshots'}
                  />
                  <SettingsRow
                    id="clear_on_exit"
                    icon={<Trash2 {...iconProps} />}
                    title="Clear Data on Exit"
                    subtitle="Erase session history when closing Snagly"
                    checked={settings.clearDataOnExit}
                    onCheckedChange={(v) => onUpdate('clearDataOnExit', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'clear_on_exit'}
                  />
                </InsetSettingsCard>

                <InsetSettingsCard title="Autofill" isDark={isDark}>
                  <SettingsRow
                    id="save_passwords"
                    icon={<KeyRound {...iconProps} />}
                    title="Save Passwords"
                    subtitle="Offer to save website credentials"
                    checked={settings.savePasswords}
                    onCheckedChange={(v) => onUpdate('savePasswords', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'save_passwords'}
                  />
                  <SettingsRow
                    id="autofill_forms"
                    icon={<FormInput {...iconProps} />}
                    title="Autofill Forms & Addresses"
                    subtitle="Complete contact fields automatically"
                    checked={settings.autofillForms}
                    onCheckedChange={(v) => onUpdate('autofillForms', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'autofill_forms'}
                  />
                </InsetSettingsCard>
              </>
            )}

            {/* TIER 2: SUB-MENU C — MEDIA & DOWNLOADER CONTROLS */}
            {activeRoute === 'media_downloader' && (
              <>
                <InsetSettingsCard title="Video Sniffer" isDark={isDark}>
                  <SettingsRow
                    id="smart_video_detection"
                    icon={<Sparkles {...iconProps} />}
                    title="Smart Video Detection"
                    subtitle="Show floating download badge on videos >50MB"
                    checked={settings.smartVideoDetection}
                    onCheckedChange={(v) => onUpdate('smartVideoDetection', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'smart_video_detection'}
                  />
                  <SettingsRow
                    id="auto_detect_all_sites"
                    icon={<Globe {...iconProps} />}
                    title="Auto-Detect on All Sites"
                    subtitle="Scan embedded HLS, DASH, and MP4 streams"
                    checked={settings.autoDetectAllSites}
                    onCheckedChange={(v) => onUpdate('autoDetectAllSites', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'auto_detect_all_sites'}
                  />
                </InsetSettingsCard>

                <InsetSettingsCard title="Engine" isDark={isDark}>
                  <SettingsRow
                    id="simultaneous_downloads"
                    icon={<Download {...iconProps} />}
                    title="Simultaneous Downloads"
                    value={`${settings.simultaneousDownloads} ${
                      settings.simultaneousDownloads === 1 ? 'file' : 'files'
                    }`}
                    showChevron
                    onClick={openSimultaneousDialog}
                    isDark={isDark}
                    highlighted={highlightedId === 'simultaneous_downloads'}
                  />
                  <SettingsRow
                    id="smart_resume"
                    icon={<RefreshCw {...iconProps} />}
                    title="Smart Resume on Network Drop"
                    subtitle="Auto-retry interrupted transfers when online"
                    checked={settings.smartResumeOnDrop}
                    onCheckedChange={(v) => onUpdate('smartResumeOnDrop', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'smart_resume'}
                  />
                </InsetSettingsCard>

                <InsetSettingsCard title="Playback" isDark={isDark}>
                  <SettingsRow
                    id="background_audio"
                    icon={<Headphones {...iconProps} />}
                    title="Background Audio Play"
                    subtitle="Keep playing audio when screen locks"
                    checked={settings.backgroundAudioPlay}
                    onCheckedChange={(v) => onUpdate('backgroundAudioPlay', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'background_audio'}
                  />
                  <SettingsRow
                    id="autoplay_videos"
                    icon={<PlayCircle {...iconProps} />}
                    title="Auto-Play Webpage Videos"
                    value={settings.autoPlayVideos}
                    showChevron
                    onClick={openAutoPlayDialog}
                    isDark={isDark}
                    highlighted={highlightedId === 'autoplay_videos'}
                  />
                </InsetSettingsCard>
              </>
            )}

            {/* TIER 2: SUB-MENU D — DISPLAY & LAYOUT */}
            {activeRoute === 'display_layout' && (
              <>
                <InsetSettingsCard title="Web Rendering" isDark={isDark}>
                  <SettingsRow
                    id="force_dark_webpages"
                    icon={<Moon {...iconProps} />}
                    title="Force Dark Mode on Webpages"
                    subtitle="Invert light websites for night reading"
                    checked={settings.forceDarkWebpages}
                    onCheckedChange={(v) => onUpdate('forceDarkWebpages', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'force_dark_webpages'}
                  />
                  <SettingsRow
                    id="desktop_site_default"
                    icon={<Monitor {...iconProps} />}
                    title="Desktop Site by Default"
                    subtitle="Load full desktop view for new tabs"
                    checked={settings.desktopSiteDefault}
                    onCheckedChange={(v) => onUpdate('desktopSiteDefault', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'desktop_site_default'}
                  />
                  <SettingsRow
                    id="show_progress_bar"
                    icon={<Activity {...iconProps} />}
                    title="Show Page Load Progress Bar"
                    subtitle="Display thin progress indicator under URL bar"
                    checked={settings.showLoadProgressBar}
                    onCheckedChange={(v) => onUpdate('showLoadProgressBar', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'show_progress_bar'}
                  />
                </InsetSettingsCard>

                <InsetSettingsCard title="Language" isDark={isDark}>
                  <SettingsRow
                    id="offer_translation"
                    icon={<Languages {...iconProps} />}
                    title="Offer Page Translation"
                    subtitle="Show translate prompt on foreign pages"
                    checked={settings.offerPageTranslation}
                    onCheckedChange={(v) => onUpdate('offerPageTranslation', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'offer_translation'}
                  />
                  <SettingsRow
                    id="translation_language"
                    icon={<Globe {...iconProps} />}
                    title="Default Translation Language"
                    value={settings.translationLanguage}
                    showChevron
                    onClick={openTranslationLangDialog}
                    isDark={isDark}
                    highlighted={highlightedId === 'translation_language'}
                  />
                </InsetSettingsCard>
              </>
            )}

            {/* TIER 2: SUB-MENU E — SITE PERMISSIONS */}
            {activeRoute === 'site_permissions' && (
              <>
                <InsetSettingsCard title="Hardware & System" isDark={isDark}>
                  <SettingsRow
                    id="perm_location"
                    icon={<MapPin {...iconProps} />}
                    title="Location (GPS)"
                    value={settings.permLocation}
                    showChevron
                    onClick={() => openPermissionDialog('Location (GPS)', 'permLocation')}
                    isDark={isDark}
                    highlighted={highlightedId === 'perm_location'}
                  />
                  <SettingsRow
                    id="perm_camera"
                    icon={<Camera {...iconProps} />}
                    title="Camera"
                    value={settings.permCamera}
                    showChevron
                    onClick={() => openPermissionDialog('Camera', 'permCamera')}
                    isDark={isDark}
                    highlighted={highlightedId === 'perm_camera'}
                  />
                  <SettingsRow
                    id="perm_microphone"
                    icon={<Mic {...iconProps} />}
                    title="Microphone"
                    value={settings.permMicrophone}
                    showChevron
                    onClick={() => openPermissionDialog('Microphone', 'permMicrophone')}
                    isDark={isDark}
                    highlighted={highlightedId === 'perm_microphone'}
                  />
                  <SettingsRow
                    id="perm_notifications"
                    icon={<Bell {...iconProps} />}
                    title="Notifications"
                    value={settings.permNotifications}
                    showChevron
                    onClick={() => openPermissionDialog('Notifications', 'permNotifications')}
                    isDark={isDark}
                    highlighted={highlightedId === 'perm_notifications'}
                  />
                </InsetSettingsCard>

                <InsetSettingsCard title="Content" isDark={isDark}>
                  <SettingsRow
                    id="javascript_enabled"
                    icon={<Code2 {...iconProps} />}
                    title="JavaScript"
                    subtitle="Required for most interactive websites"
                    checked={settings.javascriptEnabled}
                    onCheckedChange={(v) => onUpdate('javascriptEnabled', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'javascript_enabled'}
                  />
                  <SettingsRow
                    id="popups_redirects"
                    icon={<Link2 {...iconProps} />}
                    title="Pop-ups & Redirects"
                    value={settings.popupsRedirects}
                    showChevron
                    onClick={openPopupsDialog}
                    isDark={isDark}
                    highlighted={highlightedId === 'popups_redirects'}
                  />
                  <SettingsRow
                    id="third_party_cookies"
                    icon={<Cookie {...iconProps} />}
                    title="Third-Party Cookies"
                    value={settings.thirdPartyCookies}
                    showChevron
                    onClick={openCookiesDialog}
                    isDark={isDark}
                    highlighted={highlightedId === 'third_party_cookies'}
                  />
                </InsetSettingsCard>
              </>
            )}

            {/* TIER 2: SUB-MENU F — ADVANCED SETTINGS */}
            {activeRoute === 'advanced' && (
              <>
                <InsetSettingsCard title="Network & Compatibility" isDark={isDark}>
                  <SettingsRow
                    id="data_saver"
                    icon={<Database {...iconProps} />}
                    title="Data Saver / Lite Mode"
                    subtitle="Reduce image weight & defer background media"
                    checked={settings.dataSaverLiteMode}
                    onCheckedChange={(v) => onUpdate('dataSaverLiteMode', v)}
                    isDark={isDark}
                    highlighted={highlightedId === 'data_saver'}
                  />
                  <SettingsRow
                    id="user_agent"
                    icon={<Smartphone {...iconProps} />}
                    title="User-Agent String"
                    value={settings.userAgent}
                    showChevron
                    onClick={openUserAgentDialog}
                    isDark={isDark}
                    highlighted={highlightedId === 'user_agent'}
                  />
                </InsetSettingsCard>

                <InsetSettingsCard title="Maintenance" isDark={isDark}>
                  <SettingsRow
                    id="reset_all_settings"
                    icon={<RotateCcw {...iconProps} />}
                    title="Reset All Settings to Default"
                    subtitle="Keeps your bookmarks, downloads, and vault"
                    destructive
                    showChevron
                    onClick={() => setActiveModal({ type: 'reset_confirm' })}
                    isDark={isDark}
                    highlighted={highlightedId === 'reset_all_settings'}
                  />
                </InsetSettingsCard>
              </>
            )}

            {/* TIER 2: SUB-MENU G — ABOUT SNAGLY */}
            {activeRoute === 'about' && (
              <>
                {/* Brand Header Block */}
                <div className="flex flex-col items-center px-6 pb-1 pt-2 text-center">
                  <div
                    className={`flex h-16 w-16 items-center justify-center rounded-[20px] border shadow-xs ${
                      isDark
                        ? 'border-slate-800 bg-[#0F172A]'
                        : 'border-slate-200/80 bg-white'
                    }`}
                  >
                    <img
                      src="/assets/aistudio/snagly_logo_faebad1b.png"
                      alt="Snagly Logo"
                      className="h-11 w-11 object-contain"
                    />
                  </div>
                  <div className="mt-3 text-[17px] font-bold tracking-tight">Snagly Browser</div>
                  <div
                    className={`mt-0.5 font-mono text-[12px] tabular-nums ${
                      isDark ? 'text-slate-400' : 'text-slate-500'
                    }`}
                  >
                    v4.7.0 · com.snagly.browser
                  </div>
                </div>

                <InsetSettingsCard title="App Info" isDark={isDark}>
                  <SettingsRow
                    id="app_version"
                    icon={<Info {...iconProps} />}
                    title="App Version"
                    subtitle="BuildConfig.VERSION_NAME"
                    value="v4.7.0"
                    onClick={() => showToast('Snagly v4.7.0 (targetSdk 36)')}
                    isDark={isDark}
                    highlighted={highlightedId === 'app_version'}
                  />
                  <SettingsRow
                    id="check_updates"
                    icon={
                      <RefreshCw
                        className={`h-[22px] w-[22px] ${checkingUpdate ? 'animate-spin text-blue-500' : ''}`}
                        strokeWidth={1.75}
                      />
                    }
                    title="Check for Updates"
                    value={checkingUpdate ? 'Checking...' : 'Up to date'}
                    showChevron
                    onClick={handleCheckUpdates}
                    isDark={isDark}
                    highlighted={highlightedId === 'check_updates'}
                  />
                </InsetSettingsCard>

                <InsetSettingsCard title="Community & Legal" isDark={isDark}>
                  <SettingsRow
                    id="rate_play_store"
                    icon={<Star {...iconProps} />}
                    title="Rate on Play Store"
                    showChevron
                    onClick={() => showToast('Opening Google Play Store listing...')}
                    isDark={isDark}
                    highlighted={highlightedId === 'rate_play_store'}
                  />
                  <SettingsRow
                    id="share_snagly"
                    icon={<Share2 {...iconProps} />}
                    title="Share Snagly App"
                    showChevron
                    onClick={() => showToast('Android Share Sheet opened')}
                    isDark={isDark}
                    highlighted={highlightedId === 'share_snagly'}
                  />
                  <SettingsRow
                    id="privacy_policy"
                    icon={<ShieldCheck {...iconProps} />}
                    title="Privacy Policy"
                    showChevron
                    onClick={() =>
                      setActiveModal({
                        type: 'info_sheet',
                        title: 'Privacy Policy',
                        meta: 'Snagly Browser · On-Device First',
                        body: 'Snagly stores browsing preferences, bookmarks, vault PIN hashes (salted SHA-256), and downloads locally on your device. Built-in AdBlock & Tracking Protection operate offline without transmitting browsing history to external servers.',
                      })
                    }
                    isDark={isDark}
                    highlighted={highlightedId === 'privacy_policy'}
                  />
                  <SettingsRow
                    id="terms_of_service"
                    icon={<FileText {...iconProps} />}
                    title="Terms of Service"
                    showChevron
                    onClick={() =>
                      setActiveModal({
                        type: 'info_sheet',
                        title: 'Terms of Service',
                        meta: 'Snagly Android Browser',
                        body: 'Snagly is provided for lawful personal browsing and media management. Users are responsible for respecting website terms, copyright laws, and local regulations when downloading content.',
                      })
                    }
                    isDark={isDark}
                    highlighted={highlightedId === 'terms_of_service'}
                  />
                </InsetSettingsCard>
              </>
            )}
          </div>
        )}
      </div>

      {/* Transient Android Snackbar */}
      {snackbar && (
        <div className="pointer-events-none absolute inset-x-4 bottom-4 z-30 flex justify-center">
          <div className="animate-dialog-in rounded-xl bg-slate-900 px-4 py-2.5 text-[12.5px] font-medium text-white shadow-lg dark:bg-slate-100 dark:text-slate-900">
            {snackbar}
          </div>
        </div>
      )}

      {/* Modal & Bottom Sheet Layer */}
      <SettingsModals
        modal={activeModal}
        settings={settings}
        isDark={isDark}
        onClose={() => setActiveModal(null)}
        onUpdate={onUpdate}
        onResetAll={onResetAll}
        onShowToast={showToast}
      />
    </div>
  );
}
