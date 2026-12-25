import React, {useState} from 'react';
import {Download, Monitor, WifiOff, X} from 'lucide-react';
import {useOnlineStatus, usePWAInstall} from '../hooks/usePWAInstall';

export const PWAInstallButton: React.FC<{compact?: boolean}> = ({compact = false}) => {
  const {isInstallable, isInstalled, isIOS, install} = usePWAInstall();
  const [showGuide, setShowGuide] = useState(false);

  if (isInstalled) return null;

  const handleClick = async () => {
    if (isInstallable) {
      await install();
    } else {
      setShowGuide(true);
    }
  };

  return (
    <>
      <button
        type="button"
        onClick={handleClick}
        className={`flex items-center justify-center gap-2 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] text-[var(--rm-ink)] transition hover:bg-[var(--rm-surface-alt)] whitespace-nowrap shrink-0 cursor-pointer ${
          compact ? 'px-3 py-1.5 text-xs font-medium' : 'w-full px-3 py-2 text-xs font-semibold'
        }`}
      >
        <Download className="h-3.5 w-3.5 text-[var(--rm-primary)]" />
        <span>Install Desktop App</span>
      </button>

      {showGuide && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
          onClick={() => setShowGuide(false)}
        >
          <div
            className="w-full max-w-md rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-6 shadow-xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-start justify-between gap-4">
              <div className="flex items-center gap-2.5">
                <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]">
                  <Monitor className="h-4.5 w-4.5" />
                </div>
                <div>
                  <h3 className="text-lg font-semibold text-[var(--rm-ink)]">Install Relate-Me</h3>
                  <p className="text-xs text-[var(--rm-ink-muted)]">Run as a standalone offline desktop app</p>
                </div>
              </div>
              <button
                type="button"
                onClick={() => setShowGuide(false)}
                className="rounded-md p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer"
                aria-label="Close install instructions"
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <div className="mt-5 space-y-3 text-sm leading-relaxed text-[var(--rm-ink-muted)]">
              {isIOS ? (
                <>
                  <p>1. Tap the <strong className="text-[var(--rm-ink)]">Share</strong> button in Safari.</p>
                  <p>2. Select <strong className="text-[var(--rm-ink)]">Add to Home Screen</strong> to launch Relate-Me in standalone mode.</p>
                </>
              ) : (
                <>
                  <p>1. In Chrome, Edge, or Brave, click the <strong className="text-[var(--rm-ink)]">Install icon</strong> in the right side of the address bar.</p>
                  <p>2. Or open the browser menu (<strong className="text-[var(--rm-ink)]">⋮</strong>) → <strong className="text-[var(--rm-ink)]">Save and share</strong> → <strong className="text-[var(--rm-ink)]">Install Relate-Me</strong>.</p>
                  <p>3. On Safari (macOS), choose <strong className="text-[var(--rm-ink)]">File → Add to Dock</strong>.</p>
                </>
              )}
              <p className="pt-2 text-xs">
                Once installed, Relate-Me opens in its own desktop window with offline caching and local-first storage.
              </p>
            </div>

            <div className="mt-6 flex justify-end">
              <button
                type="button"
                onClick={() => setShowGuide(false)}
                className="rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] transition hover:opacity-90 cursor-pointer"
              >
                Got it
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  );
};

export const OfflineIndicator: React.FC = () => {
  const isOnline = useOnlineStatus();
  if (isOnline) return null;

  return (
    <div className="fixed bottom-4 left-4 z-50 flex items-center gap-2 rounded-lg border border-amber-600/30 bg-amber-600 px-3 py-2 text-xs font-medium text-white shadow-lg">
      <WifiOff className="h-3.5 w-3.5" />
      <span>Offline mode · Working from local cached data</span>
    </div>
  );
};
