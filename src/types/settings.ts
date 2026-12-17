export type SettingsRoute =
  | 'root'
  | 'tabs'
  | 'privacy_vault'
  | 'media_downloader'
  | 'display_layout'
  | 'site_permissions'
  | 'advanced'
  | 'about';

export type SearchEngineOption = 'Google' | 'DuckDuckGo' | 'Bing' | 'Brave' | 'Yahoo';
export type HomePageMode = 'snagly_start' | 'blank' | 'custom';
export type VideoQualityOption = 'Ask every time' | '1080p HD' | '720p' | '480p';
export type DarkModeOption = 'System' | 'Dark' | 'Light';
export type AddressBarPosition = 'Top' | 'Bottom';
export type SimultaneousDownloads = 1 | 2 | 3 | 5;
export type AutoPlayOption = 'Always' | 'Wi-Fi Only' | 'Never';
export type SitePermissionOption = 'Ask first' | 'Allow' | 'Block';
export type PopupsOption = 'Blocked' | 'Allowed';
export type CookiesOption = 'Blocked in Incognito' | 'Block all' | 'Allow all';
export type UserAgentOption = 'Android Mobile' | 'Desktop Chrome' | 'iOS Safari';

export interface SnaglySettingsState {
  // Card 1: General
  searchEngine: SearchEngineOption;
  homePageMode: HomePageMode;
  customHomeUrl: string;
  isDefaultBrowser: boolean;

  // Card 2: Privacy & Security
  adBlocker: boolean;
  trackingProtection: boolean;

  // Card 3: Downloads & Media
  downloadLocation: string;
  wifiOnlyDownloads: boolean;
  videoDownloadQuality: VideoQualityOption;

  // Card 4: Appearance & Display
  darkMode: DarkModeOption;
  fontSize: number; // 75 to 150

  // Sub-Menu A: Tabs & Navigation
  openLinksExternal: boolean;
  openTabsInBackground: boolean;
  autoHibernateTabs: boolean;
  addressBarPosition: AddressBarPosition;
  autoHideToolbar: boolean;

  // Sub-Menu B: Privacy & Vault Settings
  httpsOnlyMode: boolean;
  doNotTrackHeader: boolean;
  safeBrowsingWarning: boolean;
  vaultLockEnabled: boolean;
  vaultPin: string;
  blockIncognitoScreenshots: boolean;
  clearDataOnExit: boolean;
  savePasswords: boolean;
  autofillForms: boolean;

  // Sub-Menu C: Media & Downloader Controls
  smartVideoDetection: boolean;
  autoDetectAllSites: boolean;
  simultaneousDownloads: SimultaneousDownloads;
  smartResumeOnDrop: boolean;
  backgroundAudioPlay: boolean;
  autoPlayVideos: AutoPlayOption;

  // Sub-Menu D: Display & Layout
  forceDarkWebpages: boolean;
  desktopSiteDefault: boolean;
  showLoadProgressBar: boolean;
  offerPageTranslation: boolean;
  translationLanguage: string;

  // Sub-Menu E: Site Permissions
  permLocation: SitePermissionOption;
  permCamera: SitePermissionOption;
  permMicrophone: SitePermissionOption;
  permNotifications: SitePermissionOption;
  javascriptEnabled: boolean;
  popupsRedirects: PopupsOption;
  thirdPartyCookies: CookiesOption;

  // Sub-Menu F: Advanced Settings
  dataSaverLiteMode: boolean;
  userAgent: UserAgentOption;
}

export const DEFAULT_SNAGLY_SETTINGS: SnaglySettingsState = {
  searchEngine: 'Google',
  homePageMode: 'snagly_start',
  customHomeUrl: '',
  isDefaultBrowser: false,

  adBlocker: true,
  trackingProtection: true,

  downloadLocation: 'Internal/Downloads',
  wifiOnlyDownloads: false,
  videoDownloadQuality: '1080p HD',

  darkMode: 'Light',
  fontSize: 100,

  openLinksExternal: true,
  openTabsInBackground: false,
  autoHibernateTabs: true,
  addressBarPosition: 'Top',
  autoHideToolbar: true,

  httpsOnlyMode: true,
  doNotTrackHeader: true,
  safeBrowsingWarning: true,
  vaultLockEnabled: false,
  vaultPin: '',
  blockIncognitoScreenshots: true,
  clearDataOnExit: false,
  savePasswords: true,
  autofillForms: true,

  smartVideoDetection: true,
  autoDetectAllSites: false,
  simultaneousDownloads: 3,
  smartResumeOnDrop: true,
  backgroundAudioPlay: true,
  autoPlayVideos: 'Wi-Fi Only',

  forceDarkWebpages: false,
  desktopSiteDefault: false,
  showLoadProgressBar: true,
  offerPageTranslation: true,
  translationLanguage: 'English',

  permLocation: 'Ask first',
  permCamera: 'Ask first',
  permMicrophone: 'Ask first',
  permNotifications: 'Ask first',
  javascriptEnabled: true,
  popupsRedirects: 'Blocked',
  thirdPartyCookies: 'Blocked in Incognito',

  dataSaverLiteMode: false,
  userAgent: 'Android Mobile',
};

export interface RadioChoice {
  value: string;
  label: string;
  description?: string;
}

export type ActiveModal =
  | null
  | {
      type: 'radio';
      title: string;
      subtitle?: string;
      options: RadioChoice[];
      currentValue: string;
      onSelect: (value: string) => void;
    }
  | { type: 'home_page' }
  | { type: 'default_browser' }
  | { type: 'clear_data' }
  | { type: 'download_location' }
  | { type: 'font_size' }
  | { type: 'vault_pin' }
  | { type: 'reset_confirm' }
  | { type: 'info_sheet'; title: string; body: string; meta?: string };

export interface SearchableSetting {
  id: string;
  title: string;
  subtitle?: string;
  route: SettingsRoute;
  breadcrumb: string;
  keywords: string[];
  kind: 'toggle' | 'dialog' | 'submenu' | 'action';
  booleanKey?: keyof SnaglySettingsState;
  targetSubmenu?: SettingsRoute;
}
