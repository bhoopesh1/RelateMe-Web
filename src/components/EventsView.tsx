import React, {useMemo, useState} from 'react';
import {
  Cake,
  CalendarDays,
  Check,
  CheckCircle2,
  Edit3,
  Flame,
  Heart,
  Plus,
  RotateCcw,
  Search,
  Trash2,
  Users,
} from 'lucide-react';
import {
  EVENT_TYPE_LABELS,
  LENDING_DIRECTION_LABELS,
  MEMORY_EMOTION_META,
  MEMORY_TYPE_LABELS,
} from '../data/themes';
import {computeUpcomingMilestones, formatDateByPreference} from '../domain/kinshipEngine';
import {
  AppDateFormat,
  EventType,
  FamilyEvent,
  FamilyMemory,
  FamilySpace,
  LendingDirection,
  LendingRecord,
  MemoryEmotionColor,
  MemoryFolderViewMode,
  MemoryGroupBy,
  Person,
  Relationship,
} from '../types/models';
import {SpaceSelectorPill} from './SpaceSelectorPill';

interface EventsViewProps {
  spaces: FamilySpace[];
  activeSpace: FamilySpace;
  onSwitchSpace: (spaceId: string) => void;
  onCreateSpace?: () => void;
  persons: Person[];
  relationships: Relationship[];
  events: FamilyEvent[];
  memories: FamilyMemory[];
  lendingRecords: LendingRecord[];
  dateFormat: AppDateFormat;
  privacyBlur: boolean;
  onOpenPerson?: (personId: string) => void;
  onAddEvent: () => void;
  onViewMilestone: (milestone: {
    id: string;
    title: string;
    type: FamilyEvent['type'];
    date: string;
    daysAway: number;
    yearsCount?: number;
    notes: string;
    source: 'EVENT' | 'DERIVED';
    rawEvent?: FamilyEvent;
  }) => void;
  onEditEvent: (ev: FamilyEvent) => void;
  onDeleteEvent: (id: string) => void;
  onAddMemory: () => void;
  onViewMemory: (mem: FamilyMemory) => void;
  onEditMemory: (mem: FamilyMemory) => void;
  onDeleteMemory: (id: string) => void;
  onAddLending: () => void;
  onViewLending: (rec: LendingRecord) => void;
  onEditLending: (rec: LendingRecord) => void;
  onToggleLendingSettled: (id: string) => void;
  onDeleteLending: (id: string) => void;
}

type MilestoneFilter = 'ALL' | EventType;

const MILESTONE_TYPE_BADGE: Record<EventType, string> = {
  [EventType.BIRTHDAY]: 'Birthday',
  [EventType.WEDDING_ANNIVERSARY]: 'Anniversary',
  [EventType.DEATH_ANNIVERSARY]: 'Death Anniversary',
  [EventType.FAMILY_FUNCTION]: 'Function',
  [EventType.CUSTOM]: 'Custom',
};

const MILESTONE_ICON_STYLES: Record<
  EventType,
  {bg: string; fg: string; Icon: React.FC<{className?: string}>}
> = {
  [EventType.BIRTHDAY]: {
    bg: 'bg-amber-100 dark:bg-amber-500/20',
    fg: 'text-amber-600 dark:text-amber-300',
    Icon: Cake,
  },
  [EventType.WEDDING_ANNIVERSARY]: {
    bg: 'bg-rose-100 dark:bg-rose-500/20',
    fg: 'text-rose-600 dark:text-rose-300',
    Icon: Heart,
  },
  [EventType.DEATH_ANNIVERSARY]: {
    bg: 'bg-violet-100 dark:bg-violet-500/20',
    fg: 'text-violet-600 dark:text-violet-300',
    Icon: Flame,
  },
  [EventType.FAMILY_FUNCTION]: {
    bg: 'bg-teal-100 dark:bg-teal-500/20',
    fg: 'text-teal-700 dark:text-teal-300',
    Icon: Users,
  },
  [EventType.CUSTOM]: {
    bg: 'bg-sky-100 dark:bg-sky-500/20',
    fg: 'text-sky-700 dark:text-sky-300',
    Icon: CalendarDays,
  },
};

export const EventsView: React.FC<EventsViewProps> = ({
  spaces,
  activeSpace,
  onSwitchSpace,
  onCreateSpace,
  persons,
  relationships,
  events,
  memories,
  lendingRecords,
  dateFormat,
  privacyBlur,
  onOpenPerson,
  onAddEvent,
  onViewMilestone,
  onEditEvent,
  onDeleteEvent,
  onAddMemory,
  onViewMemory,
  onEditMemory,
  onDeleteMemory,
  onAddLending,
  onViewLending,
  onEditLending,
  onToggleLendingSettled,
  onDeleteLending,
}) => {
  const [primaryTab, setPrimaryTab] = useState<'milestones' | 'memories'>('milestones');
  const [milestoneFilter, setMilestoneFilter] = useState<MilestoneFilter>('ALL');
  const [memoriesSubTab, setMemoriesSubTab] = useState<'special' | 'lending'>('special');
  const [emotionFilter, setEmotionFilter] = useState<MemoryEmotionColor | 'ALL'>('ALL');
  const [folderViewMode, setFolderViewMode] = useState<MemoryFolderViewMode>(MemoryFolderViewMode.SMART_LISTS);
  const [groupBy, setGroupBy] = useState<MemoryGroupBy>(MemoryGroupBy.EMOTION);
  const [lendingFilter, setLendingFilter] = useState<'all' | 'open' | 'settled'>('all');
  const [lendingQuery, setLendingQuery] = useState('');

  const milestones = useMemo(
    () => computeUpcomingMilestones(persons, relationships, events),
    [persons, relationships, events],
  );
  const personMap = useMemo(() => new Map(persons.map((p) => [p.id, p])), [persons]);

  const milestoneCounts = useMemo(() => {
    const counts: Record<MilestoneFilter, number> = {
      ALL: milestones.length,
      [EventType.BIRTHDAY]: 0,
      [EventType.WEDDING_ANNIVERSARY]: 0,
      [EventType.DEATH_ANNIVERSARY]: 0,
      [EventType.FAMILY_FUNCTION]: 0,
      [EventType.CUSTOM]: 0,
    };
    for (const m of milestones) {
      counts[m.type] = (counts[m.type] ?? 0) + 1;
    }
    return counts;
  }, [milestones]);

  const filteredMilestones = useMemo(
    () =>
      milestoneFilter === 'ALL'
        ? milestones
        : milestones.filter((m) => m.type === milestoneFilter),
    [milestones, milestoneFilter],
  );

  const filteredMemories = useMemo(() => {
    return memories
      .filter((m) => emotionFilter === 'ALL' || m.emotionColor === emotionFilter)
      .sort((a, b) => (b.date || '').localeCompare(a.date || ''));
  }, [memories, emotionFilter]);

  const groupedMemories = useMemo(() => {
    const groups = new Map<string, FamilyMemory[]>();
    for (const m of filteredMemories) {
      let key: string;
      if (groupBy === MemoryGroupBy.EMOTION) key = MEMORY_EMOTION_META[m.emotionColor].shortLabel;
      else if (groupBy === MemoryGroupBy.TYPE) key = MEMORY_TYPE_LABELS[m.type];
      else key = m.date ? m.date.slice(0, 4) : 'Undated';
      const list = groups.get(key) ?? [];
      list.push(m);
      groups.set(key, list);
    }
    return [...groups.entries()];
  }, [filteredMemories, groupBy]);

  const filteredLending = useMemo(() => {
    const q = lendingQuery.trim().toLowerCase();
    return lendingRecords
      .filter((l) => {
        if (lendingFilter === 'open' && l.settled) return false;
        if (lendingFilter === 'settled' && !l.settled) return false;
        if (!q) return true;
        const pName = personMap.get(l.personId)?.fullName.toLowerCase() || '';
        return (
          l.title.toLowerCase().includes(q) ||
          l.notes.toLowerCase().includes(q) ||
          pName.includes(q)
        );
      })
      .sort((a, b) => {
        if (a.settled !== b.settled) return a.settled ? 1 : -1;
        return (a.dueDate || '9999-99-99').localeCompare(b.dueDate || '9999-99-99');
      });
  }, [lendingRecords, lendingFilter, lendingQuery, personMap]);

  const openLentMoney = lendingRecords
    .filter((l) => !l.settled && l.direction === LendingDirection.LENT && l.itemKind === 'MONEY')
    .reduce((acc, r) => acc + r.amount, 0);
  const openBorrowedMoney = lendingRecords
    .filter((l) => !l.settled && l.direction === LendingDirection.BORROWED && l.itemKind === 'MONEY')
    .reduce((acc, r) => acc + r.amount, 0);

  const filterChips: {id: MilestoneFilter; label: string}[] = [
    {id: 'ALL', label: `All (${milestoneCounts.ALL})`},
    {id: EventType.BIRTHDAY, label: `Birthdays (${milestoneCounts[EventType.BIRTHDAY]})`},
    {
      id: EventType.WEDDING_ANNIVERSARY,
      label: `Anniversaries (${milestoneCounts[EventType.WEDDING_ANNIVERSARY]})`,
    },
    {
      id: EventType.DEATH_ANNIVERSARY,
      label: `Death Anniversaries (${milestoneCounts[EventType.DEATH_ANNIVERSARY]})`,
    },
    {
      id: EventType.FAMILY_FUNCTION,
      label: `Functions (${milestoneCounts[EventType.FAMILY_FUNCTION]})`,
    },
    {id: EventType.CUSTOM, label: `Custom (${milestoneCounts[EventType.CUSTOM]})`},
  ];

  return (
    <div className="mx-auto max-w-4xl space-y-4 pb-12">
      {/* Header row matching mobile screenshot */}
      <div className="flex items-center justify-between gap-3">
        <h1 className="font-display text-2xl font-bold tracking-tight text-[var(--rm-ink)] sm:text-3xl">
          Milestones &amp; Memories
        </h1>
        <button
          type="button"
          onClick={
            primaryTab === 'milestones'
              ? onAddEvent
              : memoriesSubTab === 'special'
                ? onAddMemory
                : onAddLending
          }
          className="flex shrink-0 items-center gap-1.5 rounded-full bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] shadow-sm transition hover:opacity-90 whitespace-nowrap cursor-pointer"
        >
          <Plus className="h-3.5 w-3.5" />
          {primaryTab === 'milestones'
            ? 'Add Event'
            : memoriesSubTab === 'special'
              ? 'Add Memory'
              : 'Add Item'}
        </button>
      </div>

      {/* Inline Space Selector Pill */}
      <div>
        <SpaceSelectorPill
          spaces={spaces}
          activeSpace={activeSpace}
          onSwitchSpace={onSwitchSpace}
          onCreateSpace={onCreateSpace}
        />
      </div>

      {/* Segmented 2-Tab Bar (Events & Calendar | Family Memories) */}
      <div className="grid grid-cols-2 overflow-hidden rounded-full border border-[var(--rm-border)] bg-[var(--rm-surface)] shadow-xs">
        <button
          type="button"
          onClick={() => setPrimaryTab('milestones')}
          className={`flex items-center justify-center gap-1.5 py-2.5 text-xs font-semibold transition cursor-pointer ${
            primaryTab === 'milestones'
              ? 'bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
              : 'text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)]'
          }`}
        >
          {primaryTab === 'milestones' && <Check className="h-3.5 w-3.5 shrink-0" />}
          Events &amp; Calendar
        </button>
        <button
          type="button"
          onClick={() => setPrimaryTab('memories')}
          className={`flex items-center justify-center gap-1.5 border-l border-[var(--rm-border)] py-2.5 text-xs font-semibold transition cursor-pointer ${
            primaryTab === 'memories'
              ? 'bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
              : 'text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)]'
          }`}
        >
          {primaryTab === 'memories' && <Check className="h-3.5 w-3.5 shrink-0" />}
          Family Memories
        </button>
      </div>

      {/* MILESTONES */}
      {primaryTab === 'milestones' && (
        <div className="space-y-3">
          {/* Scrollable Filter Chips Row */}
          <div className="flex items-center gap-2 overflow-x-auto pb-1">
            {filterChips.map((chip) => {
              const active = milestoneFilter === chip.id;
              return (
                <button
                  key={chip.id}
                  type="button"
                  onClick={() => setMilestoneFilter(chip.id)}
                  className={`shrink-0 rounded-xl border px-3.5 py-1.5 text-xs font-semibold transition whitespace-nowrap cursor-pointer ${
                    active
                      ? 'border-transparent bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
                      : 'border-[var(--rm-border)] bg-[var(--rm-surface)] text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)]'
                  }`}
                >
                  {chip.label}
                </button>
              );
            })}
          </div>

          {/* Helper Hint */}
          <p className="text-xs text-[var(--rm-ink-muted)]">
            Double-tap any milestone for details, edit &amp; delete
          </p>

          {/* Milestone Card List */}
          {filteredMilestones.length === 0 ? (
            <div className="rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-10 text-center text-sm text-[var(--rm-ink-muted)]">
              No milestones match this category yet. Add a custom event or enter birth/marriage dates in person profiles.
            </div>
          ) : (
            <div className="space-y-3">
              {filteredMilestones.map((m) => {
                const rawEv = m.source === 'EVENT' ? events.find((e) => e.id === m.id) : undefined;
                const iconMeta = MILESTONE_ICON_STYLES[m.type] ?? MILESTONE_ICON_STYLES[EventType.CUSTOM];
                const TileIcon = iconMeta.Icon;
                const formattedDate = formatDateByPreference(m.date, dateFormat);
                const taggedPersons = m.personIds
                  .map((id) => personMap.get(id))
                  .filter((p): p is Person => Boolean(p));
                const showCountdownPill = m.daysAway >= 0 && m.daysAway <= 30;
                const subtitle =
                  m.type === EventType.BIRTHDAY
                    ? `Birthday · Born ${formattedDate}${m.yearsCount ? ` · Turns ${m.yearsCount}` : ''}`
                    : m.type === EventType.WEDDING_ANNIVERSARY
                      ? `Anniversary · Since ${formattedDate}${m.yearsCount ? ` · ${m.yearsCount} yr${m.yearsCount === 1 ? '' : 's'}` : ''}`
                      : m.type === EventType.DEATH_ANNIVERSARY
                        ? `Remembrance · ${formattedDate}${m.yearsCount ? ` · ${m.yearsCount} yr${m.yearsCount === 1 ? '' : 's'}` : ''}`
                        : `${EVENT_TYPE_LABELS[m.type]}${m.notes ? ` · ${m.notes}` : ''}`;

                return (
                  <div
                    key={m.id}
                    onClick={() =>
                      onViewMilestone({...m, yearsCount: m.yearsCount ?? undefined, rawEvent: rawEv})
                    }
                    onDoubleClick={() => {
                      if (rawEv) onEditEvent(rawEv);
                      else
                        onViewMilestone({
                          ...m,
                          yearsCount: m.yearsCount ?? undefined,
                          rawEvent: rawEv,
                        });
                    }}
                    className="group flex items-start gap-3.5 rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-4 shadow-xs transition hover:border-[var(--rm-primary)]/45 cursor-pointer"
                  >
                    {/* Tinted Left Icon Tile */}
                    <div
                      className={`mt-0.5 flex h-12 w-12 shrink-0 items-center justify-center rounded-2xl ${iconMeta.bg}`}
                    >
                      <TileIcon className={`h-6 w-6 ${iconMeta.fg}`} />
                    </div>

                    {/* Milestone Content */}
                    <div className="min-w-0 flex-1 space-y-1">
                      <div className="flex flex-wrap items-center gap-2">
                        <h3 className="truncate font-sans text-sm font-semibold text-[var(--rm-ink)]">
                          {m.title}
                        </h3>
                        <span className="shrink-0 rounded-md bg-[var(--rm-primary-container)]/80 px-2 py-0.5 text-[10.5px] font-semibold text-[var(--rm-on-primary-container)]">
                          {MILESTONE_TYPE_BADGE[m.type]}
                        </span>
                      </div>

                      <div className="flex flex-wrap items-center gap-2 text-xs">
                        <span className="font-mono-num font-semibold text-[var(--rm-primary)]">
                          {formattedDate}
                        </span>
                        {showCountdownPill && (
                          <span className="rounded-md bg-rose-100 px-1.5 py-0.5 text-[10.5px] font-semibold text-rose-700 dark:bg-rose-500/20 dark:text-rose-200 tabular-nums">
                            {m.daysAway === 0 ? 'Today' : `In ${m.daysAway}d`}
                          </span>
                        )}
                      </div>

                      <p
                        className={`text-xs text-[var(--rm-ink-muted)] ${
                          privacyBlur ? 'blur-[2px]' : ''
                        }`}
                      >
                        {subtitle}
                      </p>

                      {taggedPersons.length > 0 && (
                        <div className="flex flex-wrap items-center gap-2 pt-0.5">
                          {taggedPersons.map((p) => (
                            <button
                              key={p.id}
                              type="button"
                              onClick={(e) => {
                                e.stopPropagation();
                                onOpenPerson?.(p.id);
                              }}
                              className={`text-xs font-medium text-[var(--rm-primary)] hover:underline cursor-pointer ${
                                privacyBlur ? 'blur-[2px]' : ''
                              }`}
                            >
                              {p.nickname || p.fullName}
                            </button>
                          ))}
                        </div>
                      )}
                    </div>

                    {/* Quick Edit / Delete for custom events */}
                    {rawEv && (
                      <div
                        className="flex shrink-0 items-center gap-1"
                        onClick={(e) => e.stopPropagation()}
                      >
                        <button
                          type="button"
                          onClick={() => onEditEvent(rawEv)}
                          className="rounded-lg p-1.5 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer"
                          aria-label="Edit event"
                        >
                          <Edit3 className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          onClick={() => onDeleteEvent(m.id)}
                          className="rounded-lg p-1.5 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-error-container)] hover:text-[var(--rm-error)] cursor-pointer"
                          aria-label="Delete event"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                    )}
                  </div>
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* Memories sub-tabs: Special Memories | Lending & Borrowing */}
      {primaryTab === 'memories' && (
        <div className="grid grid-cols-2 gap-1 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] p-1 max-w-md">
          <button
            type="button"
            onClick={() => setMemoriesSubTab('special')}
            className={`rounded-lg py-2 text-xs font-semibold transition cursor-pointer ${
              memoriesSubTab === 'special'
                ? 'bg-[var(--rm-surface)] text-[var(--rm-ink)] shadow-sm'
                : 'text-[var(--rm-ink-muted)]'
            }`}
          >
            Special Memories ({memories.length})
          </button>
          <button
            type="button"
            onClick={() => setMemoriesSubTab('lending')}
            className={`rounded-lg py-2 text-xs font-semibold transition cursor-pointer ${
              memoriesSubTab === 'lending'
                ? 'bg-[var(--rm-surface)] text-[var(--rm-ink)] shadow-sm'
                : 'text-[var(--rm-ink-muted)]'
            }`}
          >
            Lending &amp; Borrowing ({lendingRecords.length})
          </button>
        </div>
      )}

      {/* MEMORY FOLDERS */}
      {primaryTab === 'memories' && memoriesSubTab === 'special' && (
        <div className="space-y-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="flex items-center gap-1 overflow-x-auto rounded-lg bg-[var(--rm-surface-alt)] p-1">
              <button
                type="button"
                onClick={() => setEmotionFilter('ALL')}
                className={`rounded-md px-3 py-1.5 text-xs font-medium whitespace-nowrap cursor-pointer ${
                  emotionFilter === 'ALL'
                    ? 'bg-[var(--rm-surface)] text-[var(--rm-ink)] shadow-sm'
                    : 'text-[var(--rm-ink-muted)]'
                }`}
              >
                All Colors
              </button>
              {[
                MemoryEmotionColor.NONE,
                MemoryEmotionColor.GREEN,
                MemoryEmotionColor.BLUE,
                MemoryEmotionColor.RED,
              ].map((color) => (
                <button
                  key={color}
                  type="button"
                  onClick={() => setEmotionFilter(color)}
                  className={`flex items-center gap-1.5 rounded-md px-2.5 py-1.5 text-xs font-medium whitespace-nowrap cursor-pointer ${
                    emotionFilter === color
                      ? 'bg-[var(--rm-surface)] text-[var(--rm-ink)] shadow-sm'
                      : 'text-[var(--rm-ink-muted)]'
                  }`}
                >
                  <span
                    className="inline-block h-2 w-2 rounded-full"
                    style={{backgroundColor: MEMORY_EMOTION_META[color].hex}}
                  />
                  {MEMORY_EMOTION_META[color].shortLabel}
                </button>
              ))}
            </div>

            <div className="flex items-center gap-2">
              <select
                value={groupBy}
                onChange={(e) => setGroupBy(e.target.value as MemoryGroupBy)}
                className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-2.5 py-1.5 text-xs text-[var(--rm-ink)]"
              >
                <option value={MemoryGroupBy.EMOTION}>By Color</option>
                <option value={MemoryGroupBy.TYPE}>By Type</option>
                <option value={MemoryGroupBy.PERIOD}>By Date</option>
              </select>
              <div className="flex items-center gap-1 rounded-lg bg-[var(--rm-surface-alt)] p-1">
                {(
                  [
                    [MemoryFolderViewMode.SMART_LISTS, 'Lists'],
                    [MemoryFolderViewMode.TIMELINE, 'Timeline'],
                    [MemoryFolderViewMode.MOSAIC, 'Board'],
                  ] as const
                ).map(([mode, label]) => (
                  <button
                    key={mode}
                    type="button"
                    onClick={() => setFolderViewMode(mode)}
                    className={`rounded-md px-2.5 py-1 text-xs font-medium cursor-pointer ${
                      folderViewMode === mode
                        ? 'bg-[var(--rm-surface)] text-[var(--rm-ink)] shadow-sm'
                        : 'text-[var(--rm-ink-muted)]'
                    }`}
                  >
                    {label}
                  </button>
                ))}
              </div>
            </div>
          </div>

          {filteredMemories.length === 0 ? (
            <div className="rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-10 text-center text-sm text-[var(--rm-ink-muted)]">
              No family memories yet.
            </div>
          ) : folderViewMode === MemoryFolderViewMode.MOSAIC ? (
            <div className="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
              {filteredMemories.map((m) => {
                const em = MEMORY_EMOTION_META[m.emotionColor];
                const taggedNames = m.personIds
                  .map((id) => personMap.get(id)?.nickname || personMap.get(id)?.fullName)
                  .filter(Boolean)
                  .join(', ');
                return (
                  <article
                    key={m.id}
                    onClick={() => onViewMemory(m)}
                    onDoubleClick={() => onEditMemory(m)}
                    className="flex flex-col justify-between rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-5 hover:border-[var(--rm-primary)]/40 cursor-pointer"
                  >
                    <div>
                      <div className="flex items-center justify-between gap-2 text-xs text-[var(--rm-ink-muted)]">
                        <span>
                          {MEMORY_TYPE_LABELS[m.type]} · {formatDateByPreference(m.date, dateFormat)}
                        </span>
                        <span className="font-medium" style={{color: em.hex}}>
                          {em.shortLabel}
                        </span>
                      </div>
                      <h3 className="mt-2 font-sans text-base font-semibold text-[var(--rm-ink)]">
                        {m.title}
                      </h3>
                      <p
                        className={`mt-2 text-xs leading-relaxed text-[var(--rm-ink-muted)] ${
                          privacyBlur ? 'blur-[2px]' : ''
                        }`}
                      >
                        {m.story || 'No story notes added.'}
                      </p>
                    </div>
                    <div className="mt-4 flex items-center justify-between border-t border-[var(--rm-border)] pt-3 text-xs text-[var(--rm-ink-muted)]">
                      <span className="truncate">{taggedNames || 'General memory'}</span>
                      <div className="flex items-center gap-1" onClick={(e) => e.stopPropagation()}>
                        <button
                          type="button"
                          onClick={() => onEditMemory(m)}
                          className="rounded p-1 hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer"
                          aria-label="Edit memory"
                        >
                          <Edit3 className="h-3.5 w-3.5" />
                        </button>
                        <button
                          type="button"
                          onClick={() => onDeleteMemory(m.id)}
                          className="rounded p-1 hover:bg-[var(--rm-error-container)] hover:text-[var(--rm-error)] cursor-pointer"
                          aria-label="Delete memory"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </div>
                  </article>
                );
              })}
            </div>
          ) : (
            <div className="space-y-6">
              {groupedMemories.map(([groupTitle, list]) => (
                <section key={groupTitle}>
                  <h3 className="mb-2.5 text-sm font-semibold text-[var(--rm-ink)]">
                    {groupTitle}{' '}
                    <span className="font-sans text-xs font-normal text-[var(--rm-ink-muted)] tabular-nums">
                      · {list.length}
                    </span>
                  </h3>
                  <div className="divide-y divide-[var(--rm-border)] rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)]">
                    {list.map((m) => {
                      const em = MEMORY_EMOTION_META[m.emotionColor];
                      const taggedNames = m.personIds
                        .map((id) => personMap.get(id)?.nickname || personMap.get(id)?.fullName)
                        .filter(Boolean)
                        .join(', ');
                      return (
                        <div
                          key={m.id}
                          onClick={() => onViewMemory(m)}
                          onDoubleClick={() => onEditMemory(m)}
                          className="flex items-start justify-between gap-4 p-4 hover:bg-[var(--rm-surface-alt)]/40 cursor-pointer"
                        >
                          <div className="min-w-0">
                            <p className="text-xs text-[var(--rm-ink-muted)]">
                              {formatDateByPreference(m.date, dateFormat)} · {MEMORY_TYPE_LABELS[m.type]} ·{' '}
                              <span style={{color: em.hex}}>{em.shortLabel}</span>
                              {taggedNames ? ` · ${taggedNames}` : ''}
                            </p>
                            <h4 className="mt-1 font-sans text-sm font-semibold text-[var(--rm-ink)]">
                              {m.title}
                            </h4>
                            {m.story && (
                              <p
                                className={`mt-1 text-xs leading-relaxed text-[var(--rm-ink-muted)] ${
                                  privacyBlur ? 'blur-[2px]' : ''
                                }`}
                              >
                                {m.story}
                              </p>
                            )}
                          </div>
                          <div
                            className="flex shrink-0 items-center gap-1"
                            onClick={(e) => e.stopPropagation()}
                          >
                            <button
                              type="button"
                              onClick={() => onEditMemory(m)}
                              className="rounded p-1.5 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer"
                              aria-label="Edit memory"
                            >
                              <Edit3 className="h-4 w-4" />
                            </button>
                            <button
                              type="button"
                              onClick={() => onDeleteMemory(m.id)}
                              className="rounded p-1.5 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-error-container)] hover:text-[var(--rm-error)] cursor-pointer"
                              aria-label="Delete memory"
                            >
                              <Trash2 className="h-4 w-4" />
                            </button>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                </section>
              ))}
            </div>
          )}
        </div>
      )}

      {/* LENDING TRACKER */}
      {primaryTab === 'memories' && memoriesSubTab === 'lending' && (
        <div className="space-y-5">
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <div className="rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-4">
              <p className="text-xs text-[var(--rm-ink-muted)]">Lent (to receive)</p>
              <p className="mt-1 font-mono-num text-2xl font-semibold text-[var(--rm-secondary)]">
                ${openLentMoney.toFixed(0)}
              </p>
            </div>
            <div className="rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-4">
              <p className="text-xs text-[var(--rm-ink-muted)]">Borrowed (to return)</p>
              <p className="mt-1 font-mono-num text-2xl font-semibold text-[var(--rm-error)]">
                ${openBorrowedMoney.toFixed(0)}
              </p>
            </div>
            <div className="rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-4">
              <p className="text-xs text-[var(--rm-ink-muted)]">Net Open Balance</p>
              <p className="mt-1 font-mono-num text-2xl font-semibold text-[var(--rm-ink)]">
                ${(openLentMoney - openBorrowedMoney).toFixed(0)}
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="relative flex-1 min-w-[240px]">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--rm-ink-muted)]" />
              <input
                type="text"
                value={lendingQuery}
                onChange={(e) => setLendingQuery(e.target.value)}
                placeholder="Search person or thing (pen, money, bag, car...)"
                className="w-full rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] py-2 pl-9 pr-3 text-sm text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
              />
            </div>
            <div className="flex items-center gap-1 rounded-lg bg-[var(--rm-surface-alt)] p-1">
              {(['all', 'open', 'settled'] as const).map((f) => (
                <button
                  key={f}
                  type="button"
                  onClick={() => setLendingFilter(f)}
                  className={`rounded-md px-3 py-1.5 text-xs font-medium capitalize cursor-pointer ${
                    lendingFilter === f
                      ? 'bg-[var(--rm-surface)] text-[var(--rm-ink)] shadow-sm'
                      : 'text-[var(--rm-ink-muted)]'
                  }`}
                >
                  {f}
                </button>
              ))}
            </div>
          </div>

          <div className="overflow-x-auto rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)]">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-[var(--rm-border)] text-xs font-medium text-[var(--rm-ink-muted)]">
                  <th className="px-4 py-3">Item / Thing</th>
                  <th className="px-4 py-3">Direction &amp; Person</th>
                  <th className="px-4 py-3">Returning Date</th>
                  <th className="px-4 py-3 text-right">Amount / Kind</th>
                  <th className="px-4 py-3 text-right">Action</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--rm-border)]">
                {filteredLending.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="px-4 py-10 text-center text-sm text-[var(--rm-ink-muted)]">
                      No lending records match this filter.
                    </td>
                  </tr>
                ) : (
                  filteredLending.map((rec) => {
                    const person = personMap.get(rec.personId);
                    const dir = LENDING_DIRECTION_LABELS[rec.direction];
                    return (
                      <tr
                        key={rec.id}
                        onClick={() => onViewLending(rec)}
                        onDoubleClick={() => onEditLending(rec)}
                        className={`${rec.settled ? 'opacity-65' : ''} hover:bg-[var(--rm-surface-alt)]/40 cursor-pointer`}
                      >
                        <td className="px-4 py-3">
                          <p className={`font-medium text-[var(--rm-ink)] ${rec.settled ? 'line-through' : ''}`}>
                            {rec.title}
                          </p>
                          {rec.notes && <p className="text-xs text-[var(--rm-ink-muted)]">{rec.notes}</p>}
                        </td>
                        <td className="px-4 py-3 text-xs">
                          <span
                            className={`font-medium ${
                              rec.direction === LendingDirection.LENT
                                ? 'text-[var(--rm-secondary)]'
                                : 'text-[var(--rm-error)]'
                            }`}
                          >
                            {dir.short}
                          </span>
                          <span className="text-[var(--rm-ink-muted)]"> · {person?.fullName || 'Unknown'}</span>
                        </td>
                        <td className="px-4 py-3 font-mono-num text-xs text-[var(--rm-ink-muted)]">
                          {rec.dueDate ? formatDateByPreference(rec.dueDate, dateFormat) : 'No due date'}
                        </td>
                        <td className="px-4 py-3 text-right font-mono-num text-xs font-medium text-[var(--rm-ink)]">
                          {rec.itemKind === 'MONEY' ? `$${rec.amount}` : 'Item'}
                        </td>
                        <td className="px-4 py-3 text-right" onClick={(e) => e.stopPropagation()}>
                          <div className="inline-flex items-center gap-1">
                            <button
                              type="button"
                              onClick={() => onEditLending(rec)}
                              className="rounded-md p-1.5 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer"
                              title="Edit item"
                            >
                              <Edit3 className="h-4 w-4" />
                            </button>
                            <button
                              type="button"
                              onClick={() => onToggleLendingSettled(rec.id)}
                              className="rounded-md p-1.5 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-secondary)] cursor-pointer"
                              title={rec.settled ? 'Reopen' : 'Mark settled'}
                            >
                              {rec.settled ? <RotateCcw className="h-4 w-4" /> : <CheckCircle2 className="h-4 w-4" />}
                            </button>
                            <button
                              type="button"
                              onClick={() => onDeleteLending(rec.id)}
                              className="rounded-md p-1.5 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-error-container)] hover:text-[var(--rm-error)] cursor-pointer"
                              title="Delete"
                            >
                              <Trash2 className="h-4 w-4" />
                            </button>
                          </div>
                        </td>
                      </tr>
                    );
                  })
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
};
