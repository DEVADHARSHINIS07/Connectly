import {useState} from 'react';
import {Download, Share, Smartphone, WifiOff, X} from 'lucide-react';
import {useOnlineStatus, usePWAInstall} from '../../hooks/usePWAInstall';

export function PWAInstallButton({variant = 'compact', tone = 'auto'}: {variant?: 'compact' | 'panel'; tone?: 'auto' | 'dark'}) {
  const {isInstallable, isInstalled, isIOS, install} = usePWAInstall();
  const [showGuide, setShowGuide] = useState(false);

  if (isInstalled && variant === 'compact') {
    return null;
  }

  if (variant === 'panel') {
    return (
      <div className="rounded-2xl border border-[#D7E1F1] bg-white p-5 dark:border-[#20335C] dark:bg-[#0E1936]">
        <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
          <div className="space-y-1">
            <h3 className="font-display text-base font-semibold text-[#0F172A] dark:text-slate-100">
              Install Connectly on your device
            </h3>
            <p className="text-sm text-[#52627A] dark:text-[#93A5C0]">
              {isInstalled
                ? 'Connectly is running in standalone app mode on this device.'
                : 'Launch Connectly full-screen on iOS, Android, or desktop with offline caching.'}
            </p>
          </div>
          {!isInstalled && (
            <button
              type="button"
              onClick={() => {
                if (isInstallable) {
                  void install();
                } else {
                  setShowGuide(true);
                }
              }}
              className="inline-flex min-h-[44px] items-center justify-center gap-2 rounded-xl bg-accent px-4 py-2 text-sm font-semibold text-white transition-colors hover:bg-accent-hover whitespace-nowrap shrink-0"
            >
              <Download className="h-4 w-4" />
              {isIOS ? 'iOS Install Guide' : isInstallable ? 'Install App' : 'How to Install'}
            </button>
          )}
        </div>

        <div className="mt-5 grid grid-cols-1 gap-4 border-t border-[#D7E1F1] pt-5 dark:border-[#20335C] sm:grid-cols-2">
          <div className="space-y-1.5">
            <p className="flex items-center gap-2 text-sm font-semibold text-[#0F172A] dark:text-slate-100">
              <Smartphone className="h-4 w-4 text-[#0891B2] dark:text-[#14C7FE]" />
              iPhone &amp; iPad (Safari)
            </p>
            <p className="text-sm text-[#52627A] dark:text-[#93A5C0]">
              Tap the <span className="font-medium text-[#0F172A] dark:text-slate-200">Share</span> button in Safari, then choose{' '}
              <span className="font-medium text-[#0F172A] dark:text-slate-200">Add to Home Screen</span>.
            </p>
          </div>
          <div className="space-y-1.5">
            <p className="flex items-center gap-2 text-sm font-semibold text-[#0F172A] dark:text-slate-100">
              <Download className="h-4 w-4 text-accent" />
              Android &amp; Desktop (Chrome / Edge)
            </p>
            <p className="text-sm text-[#52627A] dark:text-[#93A5C0]">
              Click <span className="font-medium text-[#0F172A] dark:text-slate-200">Install App</span> or open browser menu and select{' '}
              <span className="font-medium text-[#0F172A] dark:text-slate-200">Install Connectly</span>.
            </p>
          </div>
        </div>

        {showGuide && <InstallGuideModal isIOS={isIOS} onClose={() => setShowGuide(false)} />}
      </div>
    );
  }

  return (
    <>
      <button
        type="button"
        onClick={() => {
          if (isInstallable) {
            void install();
          } else {
            setShowGuide(true);
          }
        }}
        className={`inline-flex min-h-[36px] items-center gap-1.5 rounded-full px-3.5 py-1.5 text-xs font-semibold transition-colors whitespace-nowrap shrink-0 ${
          tone === 'dark'
            ? 'border border-white/25 bg-white/10 text-white backdrop-blur-md hover:bg-white/20'
            : 'bg-accent-soft text-accent hover:opacity-90'
        }`}
      >
        <Download className="h-3.5 w-3.5" />
        Install
      </button>
      {showGuide && <InstallGuideModal isIOS={isIOS} onClose={() => setShowGuide(false)} />}
    </>
  );
}

function InstallGuideModal({isIOS, onClose}: {isIOS: boolean; onClose: () => void}) {
  return (
    <div className="fixed inset-0 z-50 flex items-end justify-center bg-[#080E1A]/60 p-4 backdrop-blur-sm sm:items-center">
      <div className="w-full max-w-md rounded-2xl border border-[#D7E1F1] bg-white p-6 shadow-2xl dark:border-[#20335C] dark:bg-[#0E1936]">
        <div className="flex items-start justify-between gap-4">
          <div>
            <h3 className="font-display text-lg font-semibold text-[#0F172A] dark:text-slate-100">
              {isIOS ? 'Install on iPhone or iPad' : 'Install Connectly'}
            </h3>
            <p className="mt-1 text-sm text-[#52627A] dark:text-[#93A5C0]">
              Add Connectly to your home screen for a fast, full-screen experience.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Close install guide"
            className="flex h-9 w-9 items-center justify-center rounded-lg text-[#52627A] hover:bg-[#ECF0F7] dark:text-[#93A5C0] dark:hover:bg-[#152447]"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        <ol className="mt-4 space-y-3 text-sm text-[#0F172A] dark:text-slate-200">
          {isIOS ? (
            <>
              <li className="flex items-start gap-2.5">
                <Share className="mt-0.5 h-4 w-4 shrink-0 text-[#0891B2] dark:text-[#14C7FE]" />
                <span>Tap the <strong>Share</strong> icon in the Safari toolbar.</span>
              </li>
              <li className="flex items-start gap-2.5">
                <Download className="mt-0.5 h-4 w-4 shrink-0 text-accent" />
                <span>Scroll down and select <strong>Add to Home Screen</strong>.</span>
              </li>
            </>
          ) : (
            <>
              <li className="flex items-start gap-2.5">
                <Smartphone className="mt-0.5 h-4 w-4 shrink-0 text-[#0891B2] dark:text-[#14C7FE]" />
                <span>On Android Chrome, open the menu (⋮) and tap <strong>Add to Home screen</strong> or <strong>Install app</strong>.</span>
              </li>
              <li className="flex items-start gap-2.5">
                <Share className="mt-0.5 h-4 w-4 shrink-0 text-accent" />
                <span>On iPhone Safari, tap <strong>Share</strong> and choose <strong>Add to Home Screen</strong>.</span>
              </li>
            </>
          )}
        </ol>

        <button
          type="button"
          onClick={onClose}
          className="mt-6 w-full rounded-xl bg-[#0E1936] py-2.5 text-sm font-semibold text-white transition-colors hover:bg-[#17233B] dark:bg-accent dark:hover:bg-accent-hover"
        >
          Done
        </button>
      </div>
    </div>
  );
}

export function OfflineIndicator() {
  const isOnline = useOnlineStatus();
  if (isOnline) return null;

  return (
    <div className="fixed bottom-20 left-4 z-50 flex items-center gap-2 rounded-xl bg-amber-600 px-3.5 py-2 text-xs font-semibold text-white shadow-lg lg:bottom-4">
      <WifiOff className="h-3.5 w-3.5" />
      <span>Offline mode · Cached messages shown</span>
    </div>
  );
}
