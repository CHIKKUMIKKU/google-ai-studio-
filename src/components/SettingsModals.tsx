import React, { useEffect, useState } from 'react';
import {
  Check,
  Fingerprint,
  Folder,
  Globe,
  Lock,
  RotateCcw,
  ShieldAlert,
  Trash2,
  X,
} from 'lucide-react';
import { DOWNLOAD_FOLDER_PRESETS } from '../data/settingsCatalog';
import { ActiveModal, HomePageMode, SnaglySettingsState } from '../types/settings';

interface SettingsModalsProps {
  modal: ActiveModal;
  settings: SnaglySettingsState;
  isDark: boolean;
  onClose: () => void;
  onUpdate: <K extends keyof SnaglySettingsState>(
    key: K,
    value: SnaglySettingsState[K]
  ) => void;
  onResetAll: () => void;
  onShowToast: (message: string) => void;
}

export function SettingsModals({
  modal,
  settings,
  isDark,
  onClose,
  onUpdate,
  onResetAll,
  onShowToast,
}: SettingsModalsProps) {
  // Home page dialog state
  const [homeDraftMode, setHomeDraftMode] = useState<HomePageMode>(settings.homePageMode);
  const [homeDraftUrl, setHomeDraftUrl] = useState(settings.customHomeUrl);
  const [homeUrlError, setHomeUrlError] = useState('');

  // Clear browsing data multi-select state
  const [clearChoices, setClearChoices] = useState({
    history: true,
    cookies: true,
    cache: true,
    passwords: false,
  });

  // Font size bottom sheet draft
  const [fontDraft, setFontDraft] = useState(settings.fontSize);

  // Vault PIN setup draft
  const [pinStep, setPinStep] = useState<'main' | 'create'>('main');
  const [pinInput, setPinInput] = useState('');
  const [pinConfirm, setPinConfirm] = useState('');
  const [pinError, setPinError] = useState('');

  useEffect(() => {
    if (!modal) return;
    if (modal.type === 'home_page') {
      setHomeDraftMode(settings.homePageMode);
      setHomeDraftUrl(settings.customHomeUrl || 'https://');
      setHomeUrlError('');
    } else if (modal.type === 'clear_data') {
      setClearChoices({ history: true, cookies: true, cache: true, passwords: false });
    } else if (modal.type === 'font_size') {
      setFontDraft(settings.fontSize);
    } else if (modal.type === 'vault_pin') {
      setPinStep(settings.vaultPin ? 'main' : 'create');
      setPinInput('');
      setPinConfirm('');
      setPinError('');
    }
  }, [modal, settings.customHomeUrl, settings.fontSize, settings.homePageMode, settings.vaultPin]);

  if (!modal) return null;

  const dialogSurface = isDark
    ? 'bg-[#111B2E] text-slate-100 border-slate-700/80'
    : 'bg-white text-slate-900 border-slate-200';
  const mutedText = isDark ? 'text-slate-400' : 'text-slate-500';
  const dividerColor = isDark ? 'border-slate-800' : 'border-slate-100';

  // Bottom sheet modals
  if (modal.type === 'font_size') {
    return (
      <div
        className="absolute inset-0 z-40 flex items-end bg-black/50 backdrop-blur-[2px]"
        onClick={onClose}
      >
        <div
          className={`animate-sheet-up w-full rounded-t-[24px] border-t px-5 pb-6 pt-3 shadow-2xl ${dialogSurface}`}
          onClick={(e) => e.stopPropagation()}
        >
          <div
            className={`mx-auto mb-4 h-1 w-10 rounded-full ${
              isDark ? 'bg-slate-700' : 'bg-slate-300'
            }`}
          />
          <div className="flex items-center justify-between">
            <div>
              <h3 className="text-[16px] font-semibold">Font Size</h3>
              <p className={`text-[12px] ${mutedText}`}>
                Adjust webpage text zoom (75% – 150%)
              </p>
            </div>
            <span
              className={`font-mono text-[15px] font-semibold tabular-nums ${
                isDark ? 'text-blue-400' : 'text-blue-600'
              }`}
            >
              {fontDraft}%
            </span>
          </div>

          {/* Live text scale preview */}
          <div
            className={`mt-4 rounded-xl border p-3.5 ${
              isDark
                ? 'border-slate-800 bg-[#0B1120]'
                : 'border-slate-200/80 bg-slate-50'
            }`}
          >
            <div className={`mb-1 text-[11px] font-medium ${mutedText}`}>
              Webpage text preview
            </div>
            <p
              className="leading-snug transition-all duration-150"
              style={{ fontSize: `${Math.round(14 * (fontDraft / 100))}px` }}
            >
              Snagly scales article text smoothly without breaking mobile page layout.
            </p>
          </div>

          {/* Slider */}
          <div className="mt-5">
            <input
              type="range"
              min={75}
              max={150}
              step={5}
              value={fontDraft}
              onChange={(e) => {
                const next = Number(e.target.value);
                setFontDraft(next);
                onUpdate('fontSize', next);
              }}
              aria-label="Webpage font size percentage"
              className="h-2 w-full cursor-pointer appearance-none rounded-lg bg-slate-200 accent-blue-600 dark:bg-slate-700"
            />
            <div className={`mt-1.5 flex justify-between font-mono text-[11px] tabular-nums ${mutedText}`}>
              <span>75%</span>
              <span>100%</span>
              <span>125%</span>
              <span>150%</span>
            </div>
          </div>

          <div className="mt-5 flex items-center justify-between gap-3">
            <button
              type="button"
              onClick={() => {
                setFontDraft(100);
                onUpdate('fontSize', 100);
              }}
              className={`min-h-[40px] rounded-xl px-3.5 text-[13px] font-medium transition-colors ${
                isDark
                  ? 'text-slate-300 hover:bg-slate-800'
                  : 'text-slate-600 hover:bg-slate-100'
              }`}
            >
              Reset 100%
            </button>
            <button
              type="button"
              onClick={() => {
                onUpdate('fontSize', fontDraft);
                onShowToast(`Font size set to ${fontDraft}%`);
                onClose();
              }}
              className="min-h-[40px] rounded-xl bg-blue-600 px-5 text-[13px] font-semibold text-white transition-colors hover:bg-blue-700"
            >
              Done
            </button>
          </div>
        </div>
      </div>
    );
  }

  if (modal.type === 'download_location') {
    return (
      <div
        className="absolute inset-0 z-40 flex items-end bg-black/50 backdrop-blur-[2px]"
        onClick={onClose}
      >
        <div
          className={`animate-sheet-up w-full rounded-t-[24px] border-t px-5 pb-6 pt-3 shadow-2xl ${dialogSurface}`}
          onClick={(e) => e.stopPropagation()}
        >
          <div
            className={`mx-auto mb-4 h-1 w-10 rounded-full ${
              isDark ? 'bg-slate-700' : 'bg-slate-300'
            }`}
          />
          <div className="mb-3 flex items-center justify-between">
            <div>
              <h3 className="text-[16px] font-semibold">Download Location</h3>
              <p className={`text-[12px] ${mutedText}`}>
                Android Storage Access Framework folder picker
              </p>
            </div>
            <button
              type="button"
              onClick={onClose}
              aria-label="Close folder picker"
              className={`flex h-8 w-8 items-center justify-center rounded-full ${
                isDark ? 'hover:bg-slate-800' : 'hover:bg-slate-100'
              }`}
            >
              <X className="h-4 w-4" />
            </button>
          </div>

          <div className={`divide-y overflow-hidden rounded-2xl border ${dividerColor} ${isDark ? 'border-slate-800' : 'border-slate-200'}`}>
            {DOWNLOAD_FOLDER_PRESETS.map((folder) => {
              const selected = settings.downloadLocation === folder.path;
              return (
                <button
                  key={folder.path}
                  type="button"
                  onClick={() => {
                    onUpdate('downloadLocation', folder.path);
                    onShowToast(`Downloads folder: ${folder.path}`);
                    onClose();
                  }}
                  className={`flex min-h-[54px] w-full items-center gap-3 px-4 py-2.5 text-left transition-colors ${
                    selected
                      ? isDark
                        ? 'bg-blue-500/15'
                        : 'bg-blue-50'
                      : isDark
                        ? 'hover:bg-slate-800/60'
                        : 'hover:bg-slate-50'
                  }`}
                >
                  <Folder
                    className={`h-5 w-5 shrink-0 ${
                      selected ? 'text-blue-500' : mutedText
                    }`}
                  />
                  <div className="min-w-0 flex-1">
                    <div className="truncate text-[14px] font-medium">{folder.path}</div>
                    <div className={`truncate text-[11px] ${mutedText}`}>{folder.detail}</div>
                  </div>
                  {selected && <Check className="h-4 w-4 shrink-0 text-blue-500" />}
                </button>
              );
            })}
          </div>
        </div>
      </div>
    );
  }

  if (modal.type === 'default_browser') {
    const apps = [
      { id: 'snagly', name: 'Snagly Browser', detail: 'Fast downloads & built-in AdShield' },
      { id: 'chrome', name: 'Chrome', detail: 'System browser' },
      { id: 'samsung', name: 'Android WebView', detail: 'Fallback handler' },
    ];

    return (
      <div
        className="absolute inset-0 z-40 flex items-end bg-black/50 backdrop-blur-[2px]"
        onClick={onClose}
      >
        <div
          className={`animate-sheet-up w-full rounded-t-[24px] border-t px-5 pb-6 pt-3 shadow-2xl ${dialogSurface}`}
          onClick={(e) => e.stopPropagation()}
        >
          <div
            className={`mx-auto mb-4 h-1 w-10 rounded-full ${
              isDark ? 'bg-slate-700' : 'bg-slate-300'
            }`}
          />
          <h3 className="text-[16px] font-semibold">Default Browser App</h3>
          <p className={`mt-0.5 text-[12px] ${mutedText}`}>
            Android System Intent: ACTION_MANAGE_DEFAULT_APPS_SETTINGS
          </p>

          <div className="mt-4 space-y-2">
            {apps.map((app) => {
              const isSelected =
                app.id === 'snagly' ? settings.isDefaultBrowser : !settings.isDefaultBrowser && app.id === 'chrome';
              return (
                <button
                  key={app.id}
                  type="button"
                  onClick={() => {
                    const nextIsSnagly = app.id === 'snagly';
                    onUpdate('isDefaultBrowser', nextIsSnagly);
                    onShowToast(
                      nextIsSnagly
                        ? 'Snagly set as Default Browser'
                        : `${app.name} selected as default browser`
                    );
                    onClose();
                  }}
                  className={`flex min-h-[52px] w-full items-center gap-3 rounded-2xl border px-3.5 py-2 text-left transition-colors ${
                    isSelected
                      ? isDark
                        ? 'border-blue-500/60 bg-blue-500/15'
                        : 'border-blue-500 bg-blue-50'
                      : isDark
                        ? 'border-slate-800 hover:bg-slate-800/70'
                        : 'border-slate-200 hover:bg-slate-50'
                  }`}
                >
                  <span
                    className={`flex h-5 w-5 items-center justify-center rounded-full border-2 ${
                      isSelected
                        ? 'border-blue-600'
                        : isDark
                          ? 'border-slate-600'
                          : 'border-slate-400'
                    }`}
                  >
                    {isSelected && <span className="h-2.5 w-2.5 rounded-full bg-blue-600" />}
                  </span>
                  <div className="min-w-0 flex-1">
                    <div className="text-[14px] font-medium">{app.name}</div>
                    <div className={`text-[11px] ${mutedText}`}>{app.detail}</div>
                  </div>
                </button>
              );
            })}
          </div>
        </div>
      </div>
    );
  }

  // Centered M3 Dialogs
  return (
    <div
      className="absolute inset-0 z-40 flex items-center justify-center bg-black/50 p-4 backdrop-blur-[2px]"
      onClick={onClose}
    >
      <div
        className={`animate-dialog-in max-h-[82%] w-full max-w-[330px] overflow-y-auto rounded-[24px] border p-5 shadow-2xl snagly-scroll ${dialogSurface}`}
        onClick={(e) => e.stopPropagation()}
      >
        {modal.type === 'radio' && (
          <>
            <h3 className="text-[17px] font-semibold">{modal.title}</h3>
            {modal.subtitle && (
              <p className={`mt-1 text-[12px] ${mutedText}`}>{modal.subtitle}</p>
            )}
            <div className="mt-4 space-y-1">
              {modal.options.map((opt) => {
                const selected = modal.currentValue === opt.value;
                return (
                  <button
                    key={opt.value}
                    type="button"
                    onClick={() => {
                      modal.onSelect(opt.value);
                      onClose();
                    }}
                    className={`flex min-h-[46px] w-full items-center gap-3 rounded-xl px-3 py-2 text-left transition-colors ${
                      selected
                        ? isDark
                          ? 'bg-blue-500/15 text-blue-300'
                          : 'bg-blue-50 text-blue-700'
                        : isDark
                          ? 'hover:bg-slate-800/80'
                          : 'hover:bg-slate-100'
                    }`}
                  >
                    <span
                      className={`flex h-[18px] w-[18px] shrink-0 items-center justify-center rounded-full border-2 ${
                        selected
                          ? 'border-blue-500'
                          : isDark
                            ? 'border-slate-500'
                            : 'border-slate-400'
                      }`}
                    >
                      {selected && <span className="h-2.5 w-2.5 rounded-full bg-blue-500" />}
                    </span>
                    <div className="min-w-0 flex-1">
                      <div className="text-[14px] font-medium">{opt.label}</div>
                      {opt.description && (
                        <div className={`text-[11px] ${mutedText}`}>{opt.description}</div>
                      )}
                    </div>
                  </button>
                );
              })}
            </div>
            <div className="mt-4 flex justify-end">
              <button
                type="button"
                onClick={onClose}
                className="min-h-[38px] rounded-xl px-4 text-[13px] font-semibold text-blue-500 hover:bg-blue-500/10"
              >
                Cancel
              </button>
            </div>
          </>
        )}

        {modal.type === 'home_page' && (
          <>
            <h3 className="text-[17px] font-semibold">Home Page</h3>
            <p className={`mt-1 text-[12px] ${mutedText}`}>
              Select what appears when opening Home
            </p>
            <div className="mt-4 space-y-1.5">
              {(
                [
                  { id: 'snagly_start', label: 'Snagly Start Page', desc: 'Speed dial & search bar' },
                  { id: 'blank', label: 'Blank Page', desc: 'Minimal about:blank canvas' },
                  { id: 'custom', label: 'Custom URL', desc: 'Open a specific website' },
                ] as const
              ).map((item) => {
                const selected = homeDraftMode === item.id;
                return (
                  <button
                    key={item.id}
                    type="button"
                    onClick={() => {
                      setHomeDraftMode(item.id);
                      setHomeUrlError('');
                    }}
                    className={`flex min-h-[46px] w-full items-center gap-3 rounded-xl px-3 py-2 text-left transition-colors ${
                      selected
                        ? isDark
                          ? 'bg-blue-500/15'
                          : 'bg-blue-50'
                        : isDark
                          ? 'hover:bg-slate-800/70'
                          : 'hover:bg-slate-100'
                    }`}
                  >
                    <span
                      className={`flex h-[18px] w-[18px] shrink-0 items-center justify-center rounded-full border-2 ${
                        selected
                          ? 'border-blue-500'
                          : isDark
                            ? 'border-slate-500'
                            : 'border-slate-400'
                      }`}
                    >
                      {selected && <span className="h-2.5 w-2.5 rounded-full bg-blue-500" />}
                    </span>
                    <div className="min-w-0 flex-1">
                      <div className="text-[14px] font-medium">{item.label}</div>
                      <div className={`text-[11px] ${mutedText}`}>{item.desc}</div>
                    </div>
                  </button>
                );
              })}
            </div>

            {homeDraftMode === 'custom' && (
              <div className="mt-3">
                <div className="relative">
                  <Globe className={`pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 ${mutedText}`} />
                  <input
                    type="url"
                    value={homeDraftUrl}
                    onChange={(e) => {
                      setHomeDraftUrl(e.target.value);
                      setHomeUrlError('');
                    }}
                    placeholder="https://example.com"
                    className={`w-full rounded-xl border py-2.5 pl-9 pr-3 text-[13px] focus:border-blue-500 focus:outline-none ${
                      isDark
                        ? 'border-slate-700 bg-slate-900 text-slate-100'
                        : 'border-slate-300 bg-slate-50 text-slate-900'
                    }`}
                  />
                </div>
                {homeUrlError && (
                  <p className="mt-1 text-[11px] text-red-500">{homeUrlError}</p>
                )}
              </div>
            )}

            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                onClick={onClose}
                className={`min-h-[38px] rounded-xl px-4 text-[13px] font-medium ${mutedText}`}
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  if (homeDraftMode === 'custom') {
                    const trimmed = homeDraftUrl.trim();
                    if (!trimmed || trimmed === 'https://' || !trimmed.includes('.')) {
                      setHomeUrlError('Enter a valid URL (e.g. https://news.ycombinator.com)');
                      return;
                    }
                    const normalized = /^https?:\/\//i.test(trimmed)
                      ? trimmed
                      : `https://${trimmed}`;
                    onUpdate('customHomeUrl', normalized);
                  }
                  onUpdate('homePageMode', homeDraftMode);
                  onShowToast('Home page updated');
                  onClose();
                }}
                className="min-h-[38px] rounded-xl bg-blue-600 px-4 text-[13px] font-semibold text-white hover:bg-blue-700"
              >
                Save
              </button>
            </div>
          </>
        )}

        {modal.type === 'clear_data' && (
          <>
            <div className="flex items-center gap-2.5">
              <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-red-500/12 text-red-500">
                <Trash2 className="h-[18px] w-[18px]" />
              </div>
              <div>
                <h3 className="text-[16px] font-semibold">Clear Browsing Data</h3>
                <p className={`text-[11px] ${mutedText}`}>Select categories to erase</p>
              </div>
            </div>

            <div className="mt-4 space-y-1.5">
              {(
                [
                  { key: 'history', label: 'History', meta: '142 pages' },
                  { key: 'cookies', label: 'Cookies', meta: '38 sites' },
                  { key: 'cache', label: 'Cache', meta: '48.2 MB' },
                  { key: 'passwords', label: 'Passwords', meta: '12 saved logins' },
                ] as const
              ).map((item) => {
                const checked = clearChoices[item.key];
                return (
                  <button
                    key={item.key}
                    type="button"
                    onClick={() =>
                      setClearChoices((prev) => ({ ...prev, [item.key]: !prev[item.key] }))
                    }
                    className={`flex min-h-[46px] w-full items-center gap-3 rounded-xl px-3 py-2 text-left transition-colors ${
                      isDark ? 'hover:bg-slate-800/70' : 'hover:bg-slate-50'
                    }`}
                  >
                    <span
                      className={`flex h-5 w-5 shrink-0 items-center justify-center rounded-md border transition-colors ${
                        checked
                          ? 'border-blue-600 bg-blue-600 text-white'
                          : isDark
                            ? 'border-slate-600'
                            : 'border-slate-300'
                      }`}
                    >
                      {checked && <Check className="h-3.5 w-3.5 stroke-[2.5]" />}
                    </span>
                    <span className="flex-1 text-[14px] font-medium">{item.label}</span>
                    <span className={`font-mono text-[11px] tabular-nums ${mutedText}`}>
                      {item.meta}
                    </span>
                  </button>
                );
              })}
            </div>

            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                onClick={onClose}
                className={`min-h-[38px] rounded-xl px-4 text-[13px] font-medium ${mutedText}`}
              >
                Cancel
              </button>
              <button
                type="button"
                disabled={!Object.values(clearChoices).some(Boolean)}
                onClick={() => {
                  const labels = (['history', 'cookies', 'cache', 'passwords'] as const)
                    .filter((k) => clearChoices[k])
                    .map((k) => k.charAt(0).toUpperCase() + k.slice(1));
                  onShowToast(`Cleared ${labels.join(', ')}`);
                  onClose();
                }}
                className="min-h-[38px] rounded-xl bg-red-600 px-4 text-[13px] font-semibold text-white transition-colors hover:bg-red-700 disabled:cursor-not-allowed disabled:opacity-40"
              >
                Clear Data
              </button>
            </div>
          </>
        )}

        {modal.type === 'vault_pin' && (
          <>
            <div className="flex items-center gap-2.5">
              <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-blue-500/15 text-blue-500">
                <Lock className="h-[18px] w-[18px]" />
              </div>
              <div>
                <h3 className="text-[16px] font-semibold">Biometric Vault & PIN</h3>
                <p className={`text-[11px] ${mutedText}`}>
                  SHA-256 salted PIN + Android BiometricPrompt
                </p>
              </div>
            </div>

            {pinStep === 'main' && settings.vaultPin ? (
              <div className="mt-4 space-y-3">
                <div
                  className={`flex items-center justify-between rounded-xl border p-3 ${
                    isDark ? 'border-slate-800 bg-slate-900/80' : 'border-slate-200 bg-slate-50'
                  }`}
                >
                  <div className="flex items-center gap-2.5">
                    <Fingerprint className="h-5 w-5 text-blue-500" />
                    <div>
                      <div className="text-[13px] font-semibold">Vault Lock Active</div>
                      <div className={`text-[11px] ${mutedText}`}>4-digit PIN configured</div>
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={() => {
                      const next = !settings.vaultLockEnabled;
                      onUpdate('vaultLockEnabled', next);
                      onShowToast(next ? 'Biometric Vault Lock enabled' : 'Vault Lock paused');
                    }}
                    className={`rounded-lg px-2.5 py-1 text-[12px] font-semibold ${
                      settings.vaultLockEnabled
                        ? 'bg-blue-600 text-white'
                        : isDark
                          ? 'bg-slate-800 text-slate-300'
                          : 'bg-slate-200 text-slate-700'
                    }`}
                  >
                    {settings.vaultLockEnabled ? 'Enabled' : 'Paused'}
                  </button>
                </div>

                <div className="flex flex-col gap-2">
                  <button
                    type="button"
                    onClick={() => {
                      setPinStep('create');
                      setPinInput('');
                      setPinConfirm('');
                      setPinError('');
                    }}
                    className={`min-h-[40px] w-full rounded-xl border text-[13px] font-medium ${
                      isDark
                        ? 'border-slate-700 hover:bg-slate-800'
                        : 'border-slate-200 hover:bg-slate-50'
                    }`}
                  >
                    Change 4-Digit PIN
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      onUpdate('vaultPin', '');
                      onUpdate('vaultLockEnabled', false);
                      onShowToast('Vault PIN removed');
                      onClose();
                    }}
                    className="min-h-[40px] w-full rounded-xl text-[13px] font-medium text-red-500 hover:bg-red-500/10"
                  >
                    Remove Vault Lock
                  </button>
                </div>

                <div className="flex justify-end pt-1">
                  <button
                    type="button"
                    onClick={onClose}
                    className="min-h-[38px] rounded-xl bg-blue-600 px-4 text-[13px] font-semibold text-white"
                  >
                    Done
                  </button>
                </div>
              </div>
            ) : (
              <div className="mt-4 space-y-3">
                <div>
                  <label className={`mb-1 block text-[12px] font-medium ${mutedText}`}>
                    New 4-Digit PIN
                  </label>
                  <input
                    type="password"
                    inputMode="numeric"
                    maxLength={4}
                    value={pinInput}
                    onChange={(e) => {
                      setPinInput(e.target.value.replace(/\D/g, '').slice(0, 4));
                      setPinError('');
                    }}
                    placeholder="••••"
                    className={`w-full rounded-xl border px-3 py-2.5 text-center font-mono text-[16px] tracking-[0.5em] focus:border-blue-500 focus:outline-none ${
                      isDark
                        ? 'border-slate-700 bg-slate-900 text-slate-100'
                        : 'border-slate-300 bg-slate-50 text-slate-900'
                    }`}
                  />
                </div>
                <div>
                  <label className={`mb-1 block text-[12px] font-medium ${mutedText}`}>
                    Confirm PIN
                  </label>
                  <input
                    type="password"
                    inputMode="numeric"
                    maxLength={4}
                    value={pinConfirm}
                    onChange={(e) => {
                      setPinConfirm(e.target.value.replace(/\D/g, '').slice(0, 4));
                      setPinError('');
                    }}
                    placeholder="••••"
                    className={`w-full rounded-xl border px-3 py-2.5 text-center font-mono text-[16px] tracking-[0.5em] focus:border-blue-500 focus:outline-none ${
                      isDark
                        ? 'border-slate-700 bg-slate-900 text-slate-100'
                        : 'border-slate-300 bg-slate-50 text-slate-900'
                    }`}
                  />
                </div>
                {pinError && <p className="text-[11px] text-red-500">{pinError}</p>}

                <div className="flex justify-end gap-2 pt-2">
                  <button
                    type="button"
                    onClick={onClose}
                    className={`min-h-[38px] rounded-xl px-4 text-[13px] font-medium ${mutedText}`}
                  >
                    Cancel
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      if (pinInput.length !== 4) {
                        setPinError('PIN must be exactly 4 digits');
                        return;
                      }
                      if (pinInput !== pinConfirm) {
                        setPinError('PINs do not match');
                        return;
                      }
                      onUpdate('vaultPin', pinInput);
                      onUpdate('vaultLockEnabled', true);
                      onShowToast('Biometric Vault PIN saved');
                      onClose();
                    }}
                    className="min-h-[38px] rounded-xl bg-blue-600 px-4 text-[13px] font-semibold text-white hover:bg-blue-700"
                  >
                    Save PIN
                  </button>
                </div>
              </div>
            )}
          </>
        )}

        {modal.type === 'reset_confirm' && (
          <>
            <div className="flex items-center gap-2.5">
              <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-amber-500/15 text-amber-500">
                <RotateCcw className="h-[18px] w-[18px]" />
              </div>
              <h3 className="text-[16px] font-semibold">Reset All Settings?</h3>
            </div>
            <p className={`mt-3 text-[13px] leading-relaxed ${mutedText}`}>
              This restores all Snagly preferences, site permissions, and toolbar options to
              factory defaults. Your bookmarks, saved downloads, and vault files will remain
              safe.
            </p>
            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                onClick={onClose}
                className={`min-h-[38px] rounded-xl px-4 text-[13px] font-medium ${mutedText}`}
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  onResetAll();
                  onShowToast('All settings restored to defaults');
                  onClose();
                }}
                className="min-h-[38px] rounded-xl bg-red-600 px-4 text-[13px] font-semibold text-white hover:bg-red-700"
              >
                Reset Defaults
              </button>
            </div>
          </>
        )}

        {modal.type === 'info_sheet' && (
          <>
            <div className="flex items-center gap-2.5">
              <div className="flex h-9 w-9 items-center justify-center rounded-xl bg-blue-500/15 text-blue-500">
                <ShieldAlert className="h-[18px] w-[18px]" />
              </div>
              <div>
                <h3 className="text-[16px] font-semibold">{modal.title}</h3>
                {modal.meta && <p className={`text-[11px] ${mutedText}`}>{modal.meta}</p>}
              </div>
            </div>
            <p className={`mt-3 text-[13px] leading-relaxed ${mutedText}`}>{modal.body}</p>
            <div className="mt-5 flex justify-end">
              <button
                type="button"
                onClick={onClose}
                className="min-h-[38px] rounded-xl bg-blue-600 px-4 text-[13px] font-semibold text-white hover:bg-blue-700"
              >
                Close
              </button>
            </div>
          </>
        )}
      </div>
    </div>
  );
}
