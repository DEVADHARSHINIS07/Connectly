import {Check, Moon, Sun, X} from 'lucide-react';
import {THEME_COLOR_PRESETS, resolveThemePalette} from '../../shared/themes';
import {useConnectlyStore} from '../../stores/useConnectlyStore';

export function ThemeColorPanel() {
  const {theme, setTheme, themeColor, setThemeColor, showToast} = useConnectlyStore();
  const active = resolveThemePalette(themeColor);
  const isCustomHex = !THEME_COLOR_PRESETS.some((p) => p.id === themeColor);

  const handleSelect = async (colorId: string, label: string) => {
    await setThemeColor(colorId, true);
    showToast(`Theme set to ${label}`, 'success');
  };

  return (
    <div className="space-y-5">
      {/* Mode selector */}
      <div className="rounded-2xl border border-[#D7E1F1] bg-white p-6 dark:border-[#20335C] dark:bg-[#0E1936]">
        <h2 className="font-display text-base font-bold text-[#0F172A] dark:text-white">
          Display mode
        </h2>
        <p className="mt-1 text-sm text-[#51627E] dark:text-[#93A8CA]">
          Choose light or dark surfaces across chats, stories, and settings.
        </p>

        <div className="mt-4 grid grid-cols-2 gap-3">
          <button
            type="button"
            onClick={() => setTheme('light')}
            className={`flex min-h-[56px] items-center justify-center gap-2.5 rounded-2xl border text-sm font-semibold transition-colors ${
              theme === 'light'
                ? 'border-accent bg-accent-soft text-accent'
                : 'border-[#D7E1F1] bg-[#F3F6FC] text-[#51627E] hover:text-[#0F172A] dark:border-[#20335C] dark:bg-[#152447] dark:text-[#93A8CA]'
            }`}
          >
            <Sun className="h-4 w-4" />
            Light mode
          </button>
          <button
            type="button"
            onClick={() => setTheme('dark')}
            className={`flex min-h-[56px] items-center justify-center gap-2.5 rounded-2xl border text-sm font-semibold transition-colors ${
              theme === 'dark'
                ? 'border-accent bg-accent-soft text-accent'
                : 'border-[#D7E1F1] bg-[#F3F6FC] text-[#51627E] hover:text-[#0F172A] dark:border-[#20335C] dark:bg-[#152447] dark:text-[#93A8CA]'
            }`}
          >
            <Moon className="h-4 w-4" />
            Dark mode
          </button>
        </div>
      </div>

      {/* Theme color selector */}
      <div className="rounded-2xl border border-[#D7E1F1] bg-white p-6 dark:border-[#20335C] dark:bg-[#0E1936]">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="font-display text-base font-bold text-[#0F172A] dark:text-white">
              Theme color
            </h2>
            <p className="mt-1 text-sm text-[#51627E] dark:text-[#93A8CA]">
              Pick an accent palette for outgoing bubbles, buttons, active tabs, and highlights. Saved to your account.
            </p>
          </div>
          <span className="font-mono-tech text-xs text-[#51627E] dark:text-[#93A8CA]">
            {active.label} · {active.accent}
          </span>
        </div>

        <div className="mt-5 grid grid-cols-2 gap-3 sm:grid-cols-3">
          {THEME_COLOR_PRESETS.map((preset) => {
            const selected = themeColor === preset.id;
            return (
              <button
                key={preset.id}
                type="button"
                onClick={() => void handleSelect(preset.id, preset.label)}
                className={`flex items-center gap-3 rounded-2xl border p-3 text-left transition-all ${
                  selected
                    ? 'border-accent bg-accent-soft shadow-sm'
                    : 'border-[#D7E1F1] bg-[#F8FAFD] hover:border-slate-300 dark:border-[#20335C] dark:bg-[#111F3F] dark:hover:border-[#324D85]'
                }`}
              >
                <span
                  className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl text-white shadow-sm"
                  style={{
                    backgroundImage: `linear-gradient(135deg, ${preset.secondaryCyan}, ${preset.accent} 55%, ${preset.secondaryViolet})`,
                  }}
                >
                  {selected && <Check className="h-4 w-4 stroke-[2.75]" />}
                </span>
                <div className="min-w-0">
                  <p className="truncate text-sm font-semibold text-[#0F172A] dark:text-white">
                    {preset.label}
                  </p>
                  <p className="font-mono-tech truncate text-[11px] text-[#51627E] dark:text-[#93A8CA]">
                    {preset.accent}
                  </p>
                </div>
              </button>
            );
          })}
        </div>

        {/* Custom color picker */}
        <div className="mt-5 flex flex-wrap items-center justify-between gap-4 border-t border-[#D7E1F1] pt-5 dark:border-[#20335C]">
          <div>
            <p className="text-sm font-semibold text-[#0F172A] dark:text-white">Custom accent color</p>
            <p className="text-xs text-[#51627E] dark:text-[#93A8CA]">Choose any hex color for your personal workspace.</p>
          </div>

          <div className="flex items-center gap-2.5">
            <input
              type="color"
              aria-label="Pick custom theme color"
              value={active.accent}
              onChange={(e) => {
                void setThemeColor(e.target.value, true);
              }}
              className="h-10 w-12 cursor-pointer rounded-xl border border-[#D7E1F1] bg-transparent p-0.5 dark:border-[#20335C]"
            />
            {isCustomHex && (
              <button
                type="button"
                onClick={() => void handleSelect('connectly', 'Connectly')}
                className="min-h-[38px] rounded-xl bg-[#EAF0FA] px-3 text-xs font-semibold text-[#0F172A] hover:bg-[#D7E1F1] dark:bg-[#152447] dark:text-slate-100"
              >
                Reset to logo default
              </button>
            )}
          </div>
        </div>

        {/* Live preview */}
        <div className="mt-5 rounded-2xl border border-[#D7E1F1] bg-[#F3F6FC] p-4 dark:border-[#20335C] dark:bg-[#081124]">
          <p className="mb-3 text-xs font-semibold text-[#51627E] dark:text-[#93A8CA]">Preview</p>
          <div className="space-y-2.5">
            <div className="max-w-[75%] rounded-2xl rounded-tl-md border border-[#D7E1F1] bg-white px-3.5 py-2 text-xs text-[#0F172A] dark:border-[#20335C] dark:bg-[#111F3F] dark:text-slate-100">
              How does the new Connectly theme look?
            </div>
            <div className="ml-auto max-w-[75%] rounded-2xl rounded-tr-md bg-accent px-3.5 py-2 text-xs font-medium text-white shadow-sm">
              Looks sharp and matches our brand icon!
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

export function ThemeColorPopoverModal({onClose}: {onClose: () => void}) {
  const {themeColor, setThemeColor, theme, toggleTheme} = useConnectlyStore();
  const active = resolveThemePalette(themeColor);

  return (
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-[#081124]/60 p-4 backdrop-blur-sm sm:items-center"
      onClick={onClose}
    >
      <div
        onClick={(e) => e.stopPropagation()}
        className="w-full max-w-sm rounded-3xl border border-[#D7E1F1] bg-white p-5 shadow-2xl dark:border-[#20335C] dark:bg-[#0E1936]"
      >
        <div className="flex items-center justify-between">
          <div>
            <h3 className="font-display text-base font-bold text-[#0F172A] dark:text-white">
              Theme color
            </h3>
            <p className="text-xs text-[#51627E] dark:text-[#93A8CA]">
              {active.label} · Synced to your account
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close theme picker"
            className="flex h-9 w-9 items-center justify-center rounded-xl text-[#51627E] hover:bg-[#EAF0FA] dark:text-[#93A8CA] dark:hover:bg-[#152447]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <div className="mt-4 grid grid-cols-3 gap-2.5">
          {THEME_COLOR_PRESETS.map((preset) => {
            const selected = themeColor === preset.id;
            return (
              <button
                key={preset.id}
                type="button"
                onClick={() => void setThemeColor(preset.id, true)}
                className={`flex flex-col items-center gap-1.5 rounded-2xl border p-2.5 transition-colors ${
                  selected ? 'border-accent bg-accent-soft' : 'border-[#D7E1F1] dark:border-[#20335C]'
                }`}
              >
                <span
                  className="flex h-9 w-9 items-center justify-center rounded-full text-white"
                  style={{
                    backgroundImage: `linear-gradient(135deg, ${preset.secondaryCyan}, ${preset.accent} 55%, ${preset.secondaryViolet})`,
                  }}
                >
                  {selected && <Check className="h-4 w-4 stroke-[2.75]" />}
                </span>
                <span className="truncate text-[11px] font-semibold text-[#0F172A] dark:text-slate-100">
                  {preset.label}
                </span>
              </button>
            );
          })}
        </div>

        <div className="mt-4 flex items-center justify-between gap-3 border-t border-[#D7E1F1] pt-4 dark:border-[#20335C]">
          <label className="flex items-center gap-2 text-xs font-semibold text-[#0F172A] dark:text-slate-100">
            <input
              type="color"
              value={active.accent}
              onChange={(e) => void setThemeColor(e.target.value, true)}
              className="h-8 w-10 cursor-pointer rounded-lg border border-[#D7E1F1] bg-transparent p-0.5 dark:border-[#20335C]"
            />
            Custom color
          </label>
          <button
            type="button"
            onClick={toggleTheme}
            className="inline-flex min-h-[36px] items-center gap-1.5 rounded-xl bg-[#EAF0FA] px-3 text-xs font-semibold text-[#0F172A] dark:bg-[#152447] dark:text-slate-100"
          >
            {theme === 'dark' ? <Sun className="h-3.5 w-3.5" /> : <Moon className="h-3.5 w-3.5" />}
            {theme === 'dark' ? 'Light' : 'Dark'}
          </button>
        </div>
      </div>
    </div>
  );
}
