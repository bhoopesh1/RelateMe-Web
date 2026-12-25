import React, {useMemo, useState} from 'react';
import {
  ArrowRight,
  Calendar,
  Compass,
  Edit3,
  Eye,
  EyeOff,
  FolderHeart,
  GitBranch,
  Heart,
  Link2,
  Plus,
  Search,
  Sparkles,
  UserPlus,
  Users,
  Wallet,
} from 'lucide-react';
import {
  EVENT_TYPE_LABELS,
  MEMORY_EMOTION_META,
  MEMORY_TYPE_LABELS,
} from '../data/themes';
import {
  computeUpcomingMilestones,
  findKinshipPath,
  formatDateByPreference,
} from '../domain/kinshipEngine';
import {
  AppDateFormat,
  FamilyEvent,
  FamilyMemory,
  FamilySpace,
  FamilyTree,
  LendingDirection,
  LendingRecord,
  MainTab,
  Person,
  Relationship,
  RelationshipType,
  SpaceKind,
} from '../types/models';
import {PersonAvatar} from './PersonAvatar';

interface HomeViewProps {
  spaces: FamilySpace[];
  activeSpace: FamilySpace;
  perspectivePersonId: string;
  onChangePerspective: (personId: string) => void;
  onSwitchSpace: (spaceId: string) => void;
  onCreateFriendsSpace: () => void;
  onRenameSpace: () => void;
  onTogglePrivacy: () => void;
  trees: FamilyTree[];
  onOpenTree: (treeId: string) => void;
  onEditTree: (tree: FamilyTree) => void;
  onNewTree: () => void;
  persons: Person[];
  relationships: Relationship[];
  events: FamilyEvent[];
  memories: FamilyMemory[];
  lendingRecords: LendingRecord[];
  dateFormat: AppDateFormat;
  privacyBlur: boolean;
  onNavigate: (tab: MainTab) => void;
  onOpenPerson: (personId: string) => void;
  onAddPerson: () => void;
  onOpenDescribe: () => void;
  onOpenLinkRelation: () => void;
  onOpenAddMemory: () => void;
  onOpenAddEvent: () => void;
  onLoadSample: () => void;
}

interface CoupleBlock {
  key: string;
  members: Person[];
  isCouple: boolean;
  parentCoupleKey?: string;
}

export const HomeView: React.FC<HomeViewProps> = ({
  spaces,
  activeSpace,
  perspectivePersonId,
  onChangePerspective,
  onSwitchSpace,
  onCreateFriendsSpace,
  onRenameSpace,
  onTogglePrivacy,
  trees,
  onOpenTree,
  onEditTree,
  onNewTree,
  persons,
  relationships,
  events,
  memories,
  lendingRecords,
  dateFormat,
  privacyBlur,
  onNavigate,
  onOpenPerson,
  onAddPerson,
  onOpenDescribe,
  onOpenLinkRelation,
  onOpenAddMemory,
  onOpenAddEvent,
  onLoadSample,
}) => {
  const [splitUnitIds, setSplitUnitIds] = useState<string[]>([]);

  const perspectivePerson =
    persons.find((p) => p.id === perspectivePersonId) ??
    persons.find((p) => p.id === activeSpace.selfPersonId) ??
    persons[0] ??
    null;

  const milestones = computeUpcomingMilestones(persons, relationships, events).slice(0, 5);
  const closeOnes = persons
    .filter((p) => p.isFavorite && p.id !== perspectivePerson?.id)
    .slice(0, 6);
  const recentMemories = [...memories]
    .sort((a, b) => (b.date || '').localeCompare(a.date || ''))
    .slice(0, 4);

  const openLending = lendingRecords.filter((l) => !l.settled);
  const lentTotal = openLending
    .filter((l) => l.direction === LendingDirection.LENT && l.itemKind === 'MONEY')
    .reduce((acc, r) => acc + r.amount, 0);
  const borrowedTotal = openLending
    .filter((l) => l.direction === LendingDirection.BORROWED && l.itemKind === 'MONEY')
    .reduce((acc, r) => acc + r.amount, 0);
  const itemCount = openLending.filter((l) => l.itemKind === 'ITEM').length;
  const livingCount = persons.filter((p) => p.living).length;
  const activeTrees = trees.filter((t) => !t.archived);

  // Build Android-parity Couple Grouping blocks (CoupleGroupingHelper -> FamilyBlockSummaryCard)
  const familyBlocks = useMemo<CoupleBlock[]>(() => {
    const personMap = new Map(persons.map((p) => [p.id, p]));
    const partnerMap = new Map<string, string>();
    for (const r of relationships) {
      if (r.type === RelationshipType.PARTNERSHIP) {
        if (!partnerMap.has(r.personAId) && !partnerMap.has(r.personBId)) {
          partnerMap.set(r.personAId, r.personBId);
          partnerMap.set(r.personBId, r.personAId);
        }
      }
    }
    const used = new Set<string>();
    const blocks: CoupleBlock[] = [];
    for (const p of persons) {
      if (used.has(p.id)) continue;
      const partnerId = partnerMap.get(p.id);
      const partner = partnerId ? personMap.get(partnerId) : undefined;
      if (partner && !used.has(partner.id)) {
        const key = [p.id, partner.id].sort().join('__');
        used.add(p.id);
        used.add(partner.id);
        if (splitUnitIds.includes(key)) {
          blocks.push({key: p.id, members: [p], isCouple: false, parentCoupleKey: key});
          blocks.push({key: partner.id, members: [partner], isCouple: false, parentCoupleKey: key});
        } else {
          blocks.push({key, members: [p, partner], isCouple: true});
        }
      } else {
        used.add(p.id);
        blocks.push({key: p.id, members: [p], isCouple: false});
      }
    }
    return blocks;
  }, [persons, relationships, splitUnitIds]);

  const toggleSplit = (key: string) => {
    setSplitUnitIds((prev) =>
      prev.includes(key) ? prev.filter((k) => k !== key) : [...prev, key],
    );
  };

  if (persons.length === 0) {
    return (
      <div className="mx-auto max-w-3xl py-16 text-center">
        <h2 className="text-3xl font-bold tracking-tight text-[var(--rm-ink)]">
          Try a Sample Family or Start Fresh
        </h2>
        <p className="mx-auto mt-3 max-w-xl text-sm leading-relaxed text-[var(--rm-ink-muted)]">
          Tap Add Relative below to start building your family blocks, or load a rich multi-generational sample archive inside {activeSpace.spaceName}.
        </p>
        <div className="mt-8 flex flex-wrap items-center justify-center gap-3">
          <button
            type="button"
            onClick={onAddPerson}
            className="flex items-center gap-2 rounded-xl bg-[var(--rm-primary)] px-5 py-2.5 text-sm font-semibold text-[var(--rm-on-primary)] transition hover:opacity-90 cursor-pointer"
          >
            <UserPlus className="h-4 w-4" />
            Add Relative
          </button>
          <button
            type="button"
            onClick={onLoadSample}
            className="flex items-center gap-2 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] px-5 py-2.5 text-sm font-semibold text-[var(--rm-ink)] transition hover:bg-[var(--rm-surface-alt)] cursor-pointer"
          >
            <Sparkles className="h-4 w-4 text-[var(--rm-tertiary)]" />
            Load Sample Family
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-4xl space-y-5 pb-12">
      {/* Android Editorial Heritage Hero Card (Rounded 24px, Gradient Primary→Secondary, Arcs, Controls) */}
      <section
        className="relative overflow-hidden rounded-3xl p-5 md:p-6 shadow-md text-[var(--rm-on-primary)]"
        style={{
          background:
            'linear-gradient(135deg, var(--rm-primary) 0%, color-mix(in srgb, var(--rm-primary) 62%, var(--rm-secondary) 38%) 100%)',
        }}
      >
        <svg
          aria-hidden="true"
          viewBox="0 0 420 220"
          className="pointer-events-none absolute -right-10 -top-10 h-60 w-80"
          fill="none"
        >
          <circle cx="340" cy="40" r="110" fill="currentColor" fillOpacity="0.08" />
          <circle cx="40" cy="210" r="85" fill="currentColor" fillOpacity="0.05" />
        </svg>

        <div className="relative space-y-4">
          <div className="flex items-start justify-between gap-3">
            <div className="min-w-0">
              <div className="flex flex-wrap items-center gap-2">
                <h1 className="truncate font-display text-2xl font-bold tracking-tight md:text-3xl">
                  {activeSpace.spaceName}
                </h1>
                <button
                  type="button"
                  onClick={onRenameSpace}
                  className="rounded-lg bg-white/15 p-1.5 hover:bg-white/25 transition cursor-pointer"
                  title="Edit Family Space"
                  aria-label="Edit Family Space"
                >
                  <Edit3 className="h-3.5 w-3.5" />
                </button>
              </div>
              <p className="mt-1 text-xs opacity-85">
                {perspectivePerson
                  ? `Viewing relative to ${perspectivePerson.fullName}`
                  : 'Editorial Heritage Relationship Vault'}
              </p>
            </div>

            <div className="flex items-center gap-2 shrink-0">
              <button
                type="button"
                onClick={onTogglePrivacy}
                className="flex items-center gap-1.5 rounded-xl bg-white/15 px-3 py-1.5 text-xs font-medium hover:bg-white/25 transition cursor-pointer"
                title={privacyBlur ? 'Disable privacy shield' : 'Enable privacy shield'}
              >
                {privacyBlur ? <EyeOff className="h-3.5 w-3.5" /> : <Eye className="h-3.5 w-3.5" />}
                <span className="hidden sm:inline">{privacyBlur ? 'Hidden' : 'Visible'}</span>
              </button>
              <button
                type="button"
                onClick={() => onNavigate(MainTab.SETTINGS)}
                className="rounded-xl bg-white/15 px-3 py-1.5 text-xs font-medium hover:bg-white/25 transition whitespace-nowrap cursor-pointer"
              >
                {spaces.length} {spaces.length === 1 ? 'Space' : 'Spaces'}
              </button>
            </div>
          </div>

          {/* Compact Live Archive Metrics Row */}
          <div className="grid grid-cols-2 gap-3 rounded-2xl bg-black/15 p-3.5 sm:grid-cols-4">
            <div>
              <p className="text-[11px] opacity-75">People</p>
              <p className="font-display text-xl font-bold tabular-nums">{persons.length}</p>
              <p className="text-[10px] opacity-75 tabular-nums">{livingCount} living</p>
            </div>
            <div>
              <p className="text-[11px] opacity-75">Connections</p>
              <p className="font-display text-xl font-bold tabular-nums">{relationships.length}</p>
              <p className="text-[10px] opacity-75 tabular-nums">{activeTrees.length} active trees</p>
            </div>
            <div>
              <p className="text-[11px] opacity-75">Memories</p>
              <p className="font-display text-xl font-bold tabular-nums">{memories.length}</p>
              <p className="text-[10px] opacity-75 tabular-nums">{milestones.length} upcoming</p>
            </div>
            <div>
              <p className="text-[11px] opacity-75">Open Lending</p>
              <p className="font-display text-xl font-bold tabular-nums">${(lentTotal - borrowedTotal).toFixed(0)}</p>
              <p className="text-[10px] opacity-75 tabular-nums">{openLending.length} open · {itemCount} items</p>
            </div>
          </div>

          {/* Reference Person Picker ("Viewing all relationships relative to:") */}
          <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl bg-white/12 px-3.5 py-2.5">
            <div className="flex items-center gap-2.5 min-w-0">
              {perspectivePerson && (
                <PersonAvatar person={perspectivePerson} size="sm" privacyBlur={privacyBlur} />
              )}
              <div className="min-w-0">
                <p className="text-[11px] opacity-80">Viewing all relationships relative to:</p>
                <select
                  value={perspectivePerson?.id || ''}
                  onChange={(e) => onChangePerspective(e.target.value)}
                  aria-label="Viewing all relationships relative to"
                  className="mt-0.5 max-w-[260px] truncate rounded bg-transparent text-xs font-semibold outline-none cursor-pointer"
                >
                  {persons.map((p) => (
                    <option key={p.id} value={p.id} className="text-slate-900">
                      {p.fullName} {p.id === activeSpace.selfPersonId ? '(You)' : ''}
                    </option>
                  ))}
                </select>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Compact Spaces Strip */}
      <div className="flex flex-wrap items-center gap-2">
        <span className="mr-1 text-xs font-medium text-[var(--rm-ink-muted)]">Spaces:</span>
        {spaces.map((sp) => (
          <button
            key={sp.id}
            type="button"
            onClick={() => onSwitchSpace(sp.id)}
            className={`rounded-xl border px-3 py-1.5 text-xs font-medium transition whitespace-nowrap shrink-0 cursor-pointer ${
              sp.id === activeSpace.id
                ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)] font-semibold'
                : 'border-[var(--rm-border)] bg-[var(--rm-surface)] text-[var(--rm-ink-muted)] hover:text-[var(--rm-ink)]'
            }`}
          >
            {sp.spaceName}
          </button>
        ))}
        {!spaces.some((s) => s.kind === SpaceKind.ALTERNATE) && (
          <button
            type="button"
            onClick={onCreateFriendsSpace}
            className="flex items-center gap-1 rounded-xl border border-dashed border-[var(--rm-border)] px-3 py-1.5 text-xs font-medium text-[var(--rm-ink-muted)] hover:border-[var(--rm-primary)] hover:text-[var(--rm-ink)] cursor-pointer"
          >
            <Plus className="h-3.5 w-3.5" />
            Space
          </button>
        )}
      </div>

      {/* Sleek 1-Row Quick Actions Strip (Android: Add Relative, Describe, Custom Link, Discover) */}
      <div className="grid grid-cols-2 gap-2.5 sm:grid-cols-4">
        <button
          type="button"
          onClick={onAddPerson}
          className="flex items-center justify-center gap-2 rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-primary)] px-3 py-3 text-xs font-semibold text-[var(--rm-on-primary)] transition hover:opacity-90 cursor-pointer"
        >
          <UserPlus className="h-4 w-4 shrink-0" />
          <span>Add Relative</span>
        </button>
        <button
          type="button"
          onClick={onOpenDescribe}
          className="flex items-center justify-center gap-2 rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] px-3 py-3 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
        >
          <Compass className="h-4 w-4 shrink-0 text-[var(--rm-secondary)]" />
          <span>Describe</span>
        </button>
        <button
          type="button"
          onClick={onOpenLinkRelation}
          className="flex items-center justify-center gap-2 rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] px-3 py-3 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
        >
          <Link2 className="h-4 w-4 shrink-0 text-[var(--rm-primary)]" />
          <span>Custom Link</span>
        </button>
        <button
          type="button"
          onClick={() => onNavigate(MainTab.DISCOVER)}
          className="flex items-center justify-center gap-2 rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] px-3 py-3 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
        >
          <Search className="h-4 w-4 shrink-0 text-[var(--rm-tertiary)]" />
          <span>Discover</span>
        </button>
      </div>

      {/* Multiple Family Trees Switcher */}
      <section className="space-y-3">
        <div className="flex items-center justify-between gap-2">
          <h2 className="text-xl font-semibold text-[var(--rm-ink)]">Family Trees</h2>
          <div className="flex items-center gap-3">
            <button
              type="button"
              onClick={onNewTree}
              className="flex items-center gap-1 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-2.5 py-1.5 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
            >
              <Plus className="h-3.5 w-3.5" /> New Tree
            </button>
            <button
              type="button"
              onClick={() => onNavigate(MainTab.TREES)}
              className="flex items-center gap-1 text-xs font-medium text-[var(--rm-primary)] hover:underline cursor-pointer"
            >
              Explore <ArrowRight className="h-3.5 w-3.5" />
            </button>
          </div>
        </div>
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
          {activeTrees.map((tree) => (
            <div
              key={tree.id}
              onClick={() => onOpenTree(tree.id)}
              className="flex flex-col justify-between rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-4 text-left transition hover:border-[var(--rm-primary)] cursor-pointer"
            >
              <div>
                <div className="flex items-center justify-between gap-2 text-xs text-[var(--rm-ink-muted)]">
                  <span className="flex items-center gap-1.5">
                    <GitBranch className="h-3.5 w-3.5 text-[var(--rm-secondary)]" />
                    {tree.branchCategory}
                  </span>
                  <div className="flex items-center gap-1.5" onClick={(e) => e.stopPropagation()}>
                    <span className="tabular-nums flex items-center gap-1">
                      <Users className="h-3 w-3" />
                      {tree.personIds.length}
                    </span>
                    <button
                      type="button"
                      onClick={() => onEditTree(tree)}
                      className="rounded p-1 hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer"
                      aria-label={`Edit ${tree.treeName}`}
                    >
                      <Edit3 className="h-3 w-3" />
                    </button>
                  </div>
                </div>
                <h3 className="mt-2 font-sans text-sm font-semibold text-[var(--rm-ink)]">
                  {tree.treeName}
                </h3>
                {tree.description && (
                  <p className="mt-1 line-clamp-2 text-xs text-[var(--rm-ink-muted)]">
                    {tree.description}
                  </p>
                )}
              </div>
              <p className="mt-3 text-[11px] font-medium text-[var(--rm-primary)]">
                Explore Tree →
              </p>
            </div>
          ))}
        </div>
      </section>

      {/* Upcoming Birthdays & Milestones */}
      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-xl font-semibold text-[var(--rm-ink)]">
            Upcoming Birthdays & Milestones
          </h2>
          <button
            type="button"
            onClick={onOpenAddEvent}
            className="flex items-center gap-1 text-xs font-medium text-[var(--rm-primary)] hover:underline whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Calendar className="h-3.5 w-3.5" /> Add
          </button>
        </div>
        {milestones.length === 0 ? (
          <p className="rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-5 text-sm text-[var(--rm-ink-muted)]">
            Add birth dates, anniversaries, or events to see countdowns.
          </p>
        ) : (
          <div className="divide-y divide-[var(--rm-border)] rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)]">
            {milestones.map((m) => (
              <div key={m.id} className="flex items-center justify-between gap-4 px-4 py-3.5">
                <div className="min-w-0">
                  <p className="truncate text-sm font-semibold text-[var(--rm-ink)]">{m.title}</p>
                  <p className="mt-0.5 text-xs text-[var(--rm-ink-muted)]">
                    {EVENT_TYPE_LABELS[m.type]} · {formatDateByPreference(m.date, dateFormat)}
                    {m.yearsCount ? ` · ${m.yearsCount} yr${m.yearsCount === 1 ? '' : 's'}` : ''}
                  </p>
                </div>
                <div className="shrink-0 text-right">
                  <p className="font-mono-num text-sm font-semibold text-[var(--rm-tertiary)]">
                    {m.daysAway === 0 ? 'Today' : `${m.daysAway}d`}
                  </p>
                  <p className="text-[11px] text-[var(--rm-ink-muted)]">
                    {m.daysAway === 0 ? 'Milestone' : 'away'}
                  </p>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Couple-Grouped Family Blocks (exact Android FamilyBlockSummaryCard parity) */}
      <section className="space-y-3">
        <div className="flex items-center justify-between">
          <h2 className="text-xl font-semibold text-[var(--rm-ink)]">
            Family Blocks & Members
          </h2>
          <span className="text-xs text-[var(--rm-ink-muted)] tabular-nums">
            {familyBlocks.length} block{familyBlocks.length === 1 ? '' : 's'}
          </span>
        </div>
        <div className="space-y-2.5">
          {familyBlocks.slice(0, 8).map((block) =>
            block.isCouple ? (
              <div
                key={block.key}
                className="rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-4"
              >
                <div className="mb-2.5 flex items-center justify-between text-xs">
                  <span className="flex items-center gap-1.5 font-medium text-[var(--rm-secondary)]">
                    <Heart className="h-3.5 w-3.5 text-rose-500" />
                    Partner / Couple Block
                  </span>
                  <button
                    type="button"
                    onClick={() => toggleSplit(block.key)}
                    className="text-[11px] font-medium text-[var(--rm-ink-muted)] hover:text-[var(--rm-ink)] cursor-pointer"
                  >
                    Split cards
                  </button>
                </div>
                <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-2">
                  {block.members.map((person) => {
                    const path = perspectivePerson && perspectivePerson.id !== person.id
                      ? findKinshipPath(perspectivePerson.id, person.id, persons, relationships)
                      : null;
                    return (
                      <button
                        key={person.id}
                        type="button"
                        onClick={() => onOpenPerson(person.id)}
                        className="flex items-center gap-3 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/40 p-3 text-left transition hover:border-[var(--rm-primary)]/40 cursor-pointer"
                      >
                        <PersonAvatar person={person} size="md" privacyBlur={privacyBlur} />
                        <div className="min-w-0 flex-1">
                          <p className={`truncate text-sm font-semibold text-[var(--rm-ink)] ${privacyBlur ? 'blur-[3px]' : ''}`}>
                            {person.fullName}
                          </p>
                          <p className="truncate text-xs text-[var(--rm-ink-muted)]">
                            {person.id === perspectivePerson?.id ? 'You (Perspective)' : path?.englishLabel || person.occupation || 'Connected'}
                          </p>
                        </div>
                      </button>
                    );
                  })}
                </div>
              </div>
            ) : (
              block.members.map((person) => {
                const path = perspectivePerson && perspectivePerson.id !== person.id
                  ? findKinshipPath(perspectivePerson.id, person.id, persons, relationships)
                  : null;
                return (
                  <div
                    key={person.id}
                    className="flex w-full items-center gap-3.5 rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-4 text-left transition hover:border-[var(--rm-primary)]/40"
                  >
                    <button
                      type="button"
                      onClick={() => onOpenPerson(person.id)}
                      className="flex min-w-0 flex-1 items-center gap-3.5 text-left cursor-pointer"
                    >
                      <PersonAvatar person={person} size="md" privacyBlur={privacyBlur} />
                      <div className="min-w-0 flex-1">
                        <p className={`truncate text-sm font-semibold text-[var(--rm-ink)] ${privacyBlur ? 'blur-[3px]' : ''}`}>
                          {person.fullName}
                        </p>
                        <p className="truncate text-xs text-[var(--rm-ink-muted)]">
                          {person.id === perspectivePerson?.id ? 'You (Perspective)' : path?.englishLabel || person.occupation || 'Connected'}
                          {person.city ? ` · ${person.city}` : ''}
                        </p>
                      </div>
                    </button>
                    {block.parentCoupleKey && (
                      <button
                        type="button"
                        onClick={() => toggleSplit(block.parentCoupleKey!)}
                        className="shrink-0 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-2.5 py-1 text-[11px] font-medium text-[var(--rm-primary)] hover:bg-[var(--rm-primary-container)] cursor-pointer"
                      >
                        Merge couple
                      </button>
                    )}
                    <button
                      type="button"
                      onClick={() => onOpenPerson(person.id)}
                      aria-label={`Open ${person.fullName}`}
                      className="shrink-0 rounded p-1 text-[var(--rm-ink-muted)] hover:text-[var(--rm-ink)] cursor-pointer"
                    >
                      <ArrowRight className="h-4 w-4" />
                    </button>
                  </div>
                );
              })
            ),
          )}
        </div>
      </section>

      {/* Bottom 2-column summary: Close Ones, Recent Memories & Lending Snapshot */}
      <div className="grid grid-cols-1 gap-6 md:grid-cols-2">
        <section className="space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="text-lg font-semibold text-[var(--rm-ink)]">Close Ones</h2>
            <button
              type="button"
              onClick={() => onNavigate(MainTab.DISCOVER)}
              className="text-xs font-medium text-[var(--rm-primary)] hover:underline cursor-pointer"
            >
              All Members →
            </button>
          </div>
          {closeOnes.length === 0 ? (
            <p className="rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-4 text-xs text-[var(--rm-ink-muted)]">
              Star people in their profile to pin them here.
            </p>
          ) : (
            <div className="space-y-2">
              {closeOnes.map((person) => (
                <button
                  key={person.id}
                  type="button"
                  onClick={() => onOpenPerson(person.id)}
                  className="flex w-full items-center gap-3 rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-3 text-left hover:border-[var(--rm-primary)]/40 cursor-pointer"
                >
                  <PersonAvatar person={person} size="sm" privacyBlur={privacyBlur} />
                  <span className={`flex-1 truncate text-xs font-semibold text-[var(--rm-ink)] ${privacyBlur ? 'blur-[3px]' : ''}`}>
                    {person.fullName}
                  </span>
                  <ArrowRight className="h-3.5 w-3.5 text-[var(--rm-ink-muted)]" />
                </button>
              ))}
            </div>
          )}
        </section>

        <section className="space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="text-lg font-semibold text-[var(--rm-ink)]">Memories & Lending</h2>
            <div className="flex items-center gap-3">
              <button type="button" onClick={onOpenAddMemory} className="flex items-center gap-1 text-xs font-medium text-[var(--rm-ink-muted)] hover:text-[var(--rm-ink)] cursor-pointer">
                <Plus className="h-3.5 w-3.5" /> Memory
              </button>
              <button type="button" onClick={() => onNavigate(MainTab.EVENTS)} className="flex items-center gap-1 text-xs font-medium text-[var(--rm-primary)] hover:underline cursor-pointer">
                <FolderHeart className="h-3.5 w-3.5" /> Open
              </button>
            </div>
          </div>
          <div className="rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-4 space-y-3">
            <div className="flex items-center justify-between border-b border-[var(--rm-border)] pb-3 text-xs">
              <span className="flex items-center gap-1.5 text-[var(--rm-ink-muted)]">
                <Wallet className="h-3.5 w-3.5" /> Net Lending
              </span>
              <span className="font-mono-num font-semibold text-[var(--rm-ink)]">
                Lent ${lentTotal.toFixed(0)} · Borrowed ${borrowedTotal.toFixed(0)}
              </span>
            </div>
            {recentMemories.length === 0 ? (
              <p className="text-xs text-[var(--rm-ink-muted)]">No memories captured yet.</p>
            ) : (
              <div className="space-y-2.5">
                {recentMemories.slice(0, 3).map((mem) => {
                  const em = MEMORY_EMOTION_META[mem.emotionColor];
                  return (
                    <div key={mem.id} className="text-xs">
                      <p className="font-medium text-[var(--rm-ink-muted)]">
                        {MEMORY_TYPE_LABELS[mem.type]} · <span style={{color: em.hex}}>{em.shortLabel}</span>
                      </p>
                      <p className="font-semibold text-[var(--rm-ink)]">{mem.title}</p>
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        </section>
      </div>
    </div>
  );
};
