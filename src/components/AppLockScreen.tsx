import React, {useEffect, useState} from 'react';

interface AppLockScreenProps {
  lockedUntil: number;
  failedAttempts: number;
  onUnlock: (pin: string) => Promise<boolean>;
  onEmergencyReset: () => void;
}

export const AppLockScreen: React.FC<AppLockScreenProps> = ({
  lockedUntil,
  failedAttempts,
  onUnlock,
  onEmergencyReset,
}) => {
  const [pin, setPin] = useState('');
  const [error, setError] = useState('');
  const [remainingSec, setRemainingSec] = useState(0);

  useEffect(() => {
    const tick = () => {
      const rem = Math.max(0, Math.ceil((lockedUntil - Date.now()) / 1000));
      setRemainingSec(rem);
    };
    tick();
    const id = window.setInterval(tick, 1000);
    return () => window.clearInterval(id);
  }, [lockedUntil]);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (remainingSec > 0 || !pin) return;
    const ok = await onUnlock(pin);
    if (!ok) {
      setError('Incorrect PIN. Please try again.');
      setPin('');
    }
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-[var(--rm-bg)] p-6">
      <div className="w-full max-w-sm rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-8 text-center shadow-lg">
        <img
          src="/icon.svg"
          alt="Relate-Me"
          className="mx-auto h-14 w-14 rounded-2xl shadow-md"
        />
        <h1 className="mt-4 text-2xl font-bold text-[var(--rm-ink)]">Relate-Me Locked</h1>
        <p className="mt-1.5 text-xs text-[var(--rm-ink-muted)]">
          Enter your PIN to access your family archive.
        </p>

        <form onSubmit={handleSubmit} className="mt-6 space-y-4">
          <input
            type="password"
            inputMode="numeric"
            maxLength={6}
            autoFocus
            disabled={remainingSec > 0}
            value={pin}
            onChange={(e) => {
              setError('');
              setPin(e.target.value.replace(/\D/g, ''));
            }}
            placeholder="••••"
            className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] py-3 text-center font-mono-num text-xl tracking-[0.45em] text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)] disabled:opacity-50"
          />

          {remainingSec > 0 ? (
            <p className="text-xs font-medium text-[var(--rm-error)]">
              Too many attempts. Try again in {remainingSec}s.
            </p>
          ) : error ? (
            <p className="text-xs text-[var(--rm-error)]">
              {error} {failedAttempts > 0 ? `(${failedAttempts} failed)` : ''}
            </p>
          ) : null}

          <button
            type="submit"
            disabled={remainingSec > 0 || pin.length < 4}
            className="w-full rounded-lg bg-[var(--rm-primary)] py-2.5 text-sm font-semibold text-[var(--rm-on-primary)] transition hover:opacity-90 disabled:opacity-45 cursor-pointer"
          >
            Unlock Workspace
          </button>
        </form>

        <button
          type="button"
          onClick={onEmergencyReset}
          className="mt-6 text-[11px] text-[var(--rm-ink-muted)] hover:text-[var(--rm-error)] hover:underline cursor-pointer"
        >
          Forgot PIN? Reset local vault & disable lock
        </button>
      </div>
    </div>
  );
};
