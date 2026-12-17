import React from 'react';
import { Check, ChevronRight } from 'lucide-react';

interface InsetSettingsCardProps {
  title?: string;
  children: React.ReactNode;
  isDark: boolean;
}

/**
 * Grouped inset card matching the Snagly spec:
 * - 16dp (rounded-2xl) corner radius
 * - 16dp outer horizontal padding
 * - Automatic 0.5dp hairline dividers indented 54dp from the left between rows
 * - No divider on the last row
 */
export function InsetSettingsCard({ title, children, isDark }: InsetSettingsCardProps) {
  const validChildren = React.Children.toArray(children).filter(Boolean);

  return (
    <section className="px-4">
      {title && (
        <h2
          className={`px-2 pb-2 pt-1 text-[12px] font-semibold tracking-[0.02em] ${
            isDark ? 'text-blue-400' : 'text-blue-600'
          }`}
        >
          {title}
        </h2>
      )}
      <div
        className={`overflow-hidden rounded-[16px] border transition-colors ${
          isDark
            ? 'border-slate-800/90 bg-[#0F172A]'
            : 'border-slate-200/80 bg-white'
        }`}
      >
        {validChildren.map((child, idx) => (
          <React.Fragment key={idx}>
            {child}
            {idx < validChildren.length - 1 && (
              <div
                className={`ml-[54px] h-[0.5px] ${
                  isDark ? 'bg-slate-800' : 'bg-slate-200/90'
                }`}
              />
            )}
          </React.Fragment>
        ))}
      </div>
    </section>
  );
}

interface M3SwitchProps {
  checked: boolean;
  onChange: (checked: boolean) => void;
  isDark: boolean;
  ariaLabel: string;
}

export function M3Switch({ checked, onChange, isDark, ariaLabel }: M3SwitchProps) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={ariaLabel}
      onClick={(e) => {
        e.stopPropagation();
        onChange(!checked);
      }}
      className={`relative inline-flex h-[28px] w-[48px] shrink-0 cursor-pointer items-center rounded-full border-[1.5px] transition-colors duration-200 focus:outline-none focus-visible:ring-2 focus-visible:ring-blue-500/50 ${
        checked
          ? isDark
            ? 'border-blue-500 bg-blue-500'
            : 'border-blue-600 bg-blue-600'
          : isDark
            ? 'border-slate-600 bg-slate-800'
            : 'border-slate-400/80 bg-slate-200/90'
      }`}
    >
      <span
        className={`flex items-center justify-center rounded-full transition-all duration-200 ${
          checked
            ? 'h-[22px] w-[22px] translate-x-[21px] bg-white text-blue-600 shadow-xs'
            : isDark
              ? 'h-[16px] w-[16px] translate-x-[4px] bg-slate-400'
              : 'h-[16px] w-[16px] translate-x-[4px] bg-slate-500'
        }`}
      >
        {checked && <Check className="h-3 w-3 stroke-[3]" />}
      </span>
    </button>
  );
}

interface SettingsRowProps {
  id?: string;
  icon: React.ReactNode;
  title: string;
  subtitle?: string;
  value?: string;
  checked?: boolean;
  onCheckedChange?: (checked: boolean) => void;
  showChevron?: boolean;
  onClick?: () => void;
  destructive?: boolean;
  isDark: boolean;
  highlighted?: boolean;
}

/**
 * Standard Snagly Settings Row:
 * - 56dp minimum height
 * - Left: 22dp outline vector icon + 16dp spacing
 * - Middle: 15sp title + optional 1-line 12sp muted subtitle
 * - Right: Material 3 Switch, Current Value + >, or just >
 */
export function SettingsRow({
  id,
  icon,
  title,
  subtitle,
  value,
  checked,
  onCheckedChange,
  showChevron = false,
  onClick,
  destructive = false,
  isDark,
  highlighted = false,
}: SettingsRowProps) {
  const isSwitch = typeof checked === 'boolean' && !!onCheckedChange;

  const handleRowClick = () => {
    if (isSwitch && onCheckedChange) {
      onCheckedChange(!checked);
    } else if (onClick) {
      onClick();
    }
  };

  return (
    <div
      id={id ? `setting-row-${id}` : undefined}
      role="button"
      tabIndex={0}
      onClick={handleRowClick}
      onKeyDown={(e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          handleRowClick();
        }
      }}
      className={`flex min-h-[56px] w-full cursor-pointer select-none items-center px-4 py-2.5 text-left transition-colors ${
        highlighted ? 'animate-row-flash' : ''
      } ${
        isDark
          ? 'hover:bg-slate-800/60 active:bg-slate-800'
          : 'hover:bg-slate-50 active:bg-slate-100/90'
      }`}
    >
      {/* Left: 22dp outline icon + 16dp gap */}
      <div
        className={`mr-4 flex h-[22px] w-[22px] shrink-0 items-center justify-center ${
          destructive
            ? 'text-red-500'
            : isDark
              ? 'text-slate-300'
              : 'text-slate-600'
        }`}
      >
        {icon}
      </div>

      {/* Middle: 15sp Title + optional 1-line 12sp muted subtitle */}
      <div className="min-w-0 flex-1 pr-3">
        <div
          className={`truncate text-[15px] font-medium leading-[20px] ${
            destructive
              ? 'text-red-500'
              : isDark
                ? 'text-slate-100'
                : 'text-slate-900'
          }`}
        >
          {title}
        </div>
        {subtitle && (
          <div
            className={`mt-0.5 truncate text-[12px] leading-[16px] ${
              isDark ? 'text-slate-400' : 'text-slate-500'
            }`}
          >
            {subtitle}
          </div>
        )}
      </div>

      {/* Right: Switch OR Value + > OR > */}
      <div className="flex shrink-0 items-center gap-1.5">
        {isSwitch && onCheckedChange ? (
          <M3Switch
            checked={checked}
            onChange={onCheckedChange}
            isDark={isDark}
            ariaLabel={title}
          />
        ) : (
          <>
            {value && (
              <span
                className={`max-w-[126px] truncate text-[13px] font-medium tabular-nums ${
                  isDark ? 'text-slate-400' : 'text-slate-500'
                }`}
              >
                {value}
              </span>
            )}
            {showChevron && (
              <ChevronRight
                className={`h-[18px] w-[18px] shrink-0 ${
                  isDark ? 'text-slate-500' : 'text-slate-400'
                }`}
                strokeWidth={2}
              />
            )}
          </>
        )}
      </div>
    </div>
  );
}
