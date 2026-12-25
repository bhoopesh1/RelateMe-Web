import React, {useEffect, useRef, useState} from 'react';
import {Check, ChevronDown, Plus, Users} from 'lucide-react';
import {FamilySpace} from '../types/models';

interface SpaceSelectorPillProps {
  spaces: FamilySpace[];
  activeSpace: FamilySpace;
  onSwitchSpace: (spaceId: string) => void;
  onCreateSpace?: () => void;
}

export const SpaceSelectorPill: React.FC<SpaceSelectorPillProps> = ({
  spaces,
  activeSpace,
  onSwitchSpace,
  onCreateSpace,
}) => {
  const [open, setOpen] = useState(false);
  const wrapRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const onDocClick = (e: MouseEvent) => {
      if (wrapRef.current && !wrapRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    document.addEventListener('mousedown', onDocClick);
    return () => document.removeEventListener('mousedown', onDocClick);
  }, [open]);

  return (
    <div ref={wrapRef} className="relative inline-block max-w-full">
      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        className="flex max-w-full items-center gap-2 rounded-full bg-[var(--rm-primary-container)]/75 px-3.5 py-1.5 text-xs transition hover:bg-[var(--rm-primary-container)] cursor-pointer"
      >
        <Users className="h-3.5 w-3.5 shrink-0 text-[var(--rm-on-primary-container)]" />
        <span className="truncate font-semibold text-[var(--rm-on-primary-container)]">
          {activeSpace.spaceName} ({spaces.length})
        </span>
        <span className="flex shrink-0 items-center gap-0.5 font-semibold text-[var(--rm-primary)]">
          Change Space
          <ChevronDown className={`h-3.5 w-3.5 transition ${open ? 'rotate-180' : ''}`} />
        </span>
      </button>

      {open && (
        <div className="absolute left-0 top-full z-50 mt-1.5 w-64 overflow-hidden rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-1.5 shadow-xl">
          <p className="px-2.5 py-1 text-[10.5px] font-bold uppercase tracking-wider text-[var(--rm-ink-muted)]">
            Switch Family Space
          </p>
          <div className="space-y-0.5">
            {spaces.map((sp) => {
              const isActive = sp.id === activeSpace.id;
              return (
                <button
                  key={sp.id}
                  type="button"
                  onClick={() => {
                    onSwitchSpace(sp.id);
                    setOpen(false);
                  }}
                  className={`flex w-full items-center justify-between gap-2 rounded-xl px-2.5 py-2 text-left text-xs transition cursor-pointer ${
                    isActive
                      ? 'bg-[var(--rm-primary-container)]/75 font-semibold text-[var(--rm-on-primary-container)]'
                      : 'text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)]'
                  }`}
                >
                  <span className="truncate">{sp.spaceName}</span>
                  {isActive && <Check className="h-3.5 w-3.5 shrink-0 text-[var(--rm-primary)]" />}
                </button>
              );
            })}
          </div>
          {onCreateSpace && (
            <button
              type="button"
              onClick={() => {
                setOpen(false);
                onCreateSpace();
              }}
              className="mt-1 flex w-full items-center gap-1.5 border-t border-[var(--rm-border)] px-2.5 pt-2 pb-1.5 text-xs font-semibold text-[var(--rm-primary)] hover:bg-[var(--rm-surface-alt)] rounded-b-xl cursor-pointer"
            >
              <Plus className="h-3.5 w-3.5" /> Add Alternate Space
            </button>
          )}
        </div>
      )}
    </div>
  );
};
