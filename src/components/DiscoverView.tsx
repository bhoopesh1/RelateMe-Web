import React, {useMemo, useState} from 'react';
import {ArrowRight, Compass, Globe2, Link2, Plus, Search, Trash2, UserPlus, X} from 'lucide-react';
import {
  CATALOG_KEYS,
  getLanguageMeta,
  lookupKinshipTerm,
  SUPPORTED_LANGUAGES,
} from '../domain/kinshipCatalog';
import {formatAgeDisplay} from '../domain/androidHelpers';
import {findKinshipPath} from '../domain/kinshipEngine';
import {CallingName, Person, Relationship} from '../types/models';
import {PersonAvatar} from './PersonAvatar';

interface DiscoverViewProps {
  persons: Person[];
  relationships: Relationship[];
  callingNames: CallingName[];
  perspectivePersonId: string;
  primaryLanguage: string;
  secondaryLanguage: string;
  comparisonLanguages: string[];
  rtlPreview: boolean;
  privacyBlur: boolean;
  initialFromId?: string;
  initialToId?: string;
  onOpenPerson: (personId: string) => void;
  onAddPerson: () => void;
  onOpenDescribe: () => void;
  onLinkBetween: (personAId: string) => void;
  onSaveCallingName: (entry: Omit<CallingName, 'id' | 'spaceId' | 'updatedAt'>) => void;
  onDeleteCallingName: (id: string) => void;
}

export const DiscoverView: React.FC<DiscoverViewProps> = ({
  persons,
  relationships,
  callingNames,
  perspectivePersonId,
  primaryLanguage,
  secondaryLanguage,
  comparisonLanguages,
  rtlPreview,
  privacyBlur,
  initialFromId,
  initialToId,
  onOpenPerson,
  onAddPerson,
  onOpenDescribe,
  onLinkBetween,
  onSaveCallingName,
  onDeleteCallingName,
}) => {
  const [subTab, setSubTab] = useState<'path' | 'directory' | 'terms'>('path');
  const [fromId, setFromId] = useState(initialFromId || perspectivePersonId || persons[0]?.id || '');
  const [toId, setToId] = useState(
    initialToId || persons.find((p) => p.id !== (perspectivePersonId || persons[0]?.id))?.id || '',
  );
  const [query, setQuery] = useState('');
  const [relationFilter, setRelationFilter] = useState<string>('ALL');
  const [vitalFilter, setVitalFilter] = useState<'all' | 'living' | 'deceased'>('all');
  const [termFilter, setTermFilter] = useState('');
  const [showCustomCalling, setShowCustomCalling] = useState(false);
  const [callLang, setCallLang] = useState(primaryLanguage);
  const [callTerm, setCallTerm] = useState('');
  const [callTranslit, setCallTranslit] = useState('');
  const [callNotes, setCallNotes] = useState('');

  const activeFromId = persons.some((p) => p.id === fromId) ? fromId : perspectivePersonId || persons[0]?.id || '';
  const activeToId = persons.some((p) => p.id === toId)
    ? toId
    : persons.find((p) => p.id !== activeFromId)?.id || activeFromId;

  const pathResult = useMemo(
    () => findKinshipPath(activeFromId, activeToId, persons, relationships),
    [activeFromId, activeToId, persons, relationships],
  );

  const displayLanguages = useMemo(() => {
    return [...new Set([primaryLanguage, secondaryLanguage, ...comparisonLanguages])];
  }, [primaryLanguage, secondaryLanguage, comparisonLanguages]);

  // Compute relation label to perspective person for every member + counts sorted highest first
  const peopleWithRelation = useMemo(() => {
    return persons.map((person) => {
      const path =
        perspectivePersonId && perspectivePersonId !== person.id
          ? findKinshipPath(perspectivePersonId, person.id, persons, relationships)
          : null;
      return {
        person,
        relLabel: person.id === perspectivePersonId ? 'Self' : path?.englishLabel || 'Unlinked',
      };
    });
  }, [persons, relationships, perspectivePersonId]);

  const relationCounts = useMemo(() => {
    const counts = new Map<string, number>();
    for (const row of peopleWithRelation) {
      counts.set(row.relLabel, (counts.get(row.relLabel) ?? 0) + 1);
    }
    return [...counts.entries()].sort((a, b) => b[1] - a[1]);
  }, [peopleWithRelation]);

  const filteredPeople = useMemo(() => {
    const q = query.trim().toLowerCase();
    return peopleWithRelation.filter(({person, relLabel}) => {
      if (vitalFilter === 'living' && !person.living) return false;
      if (vitalFilter === 'deceased' && person.living) return false;
      if (relationFilter === '__COUSINS__') {
        if (!/cousin/i.test(relLabel)) return false;
      } else if (relationFilter === '__MOTHER_SIBLINGS__') {
        if (!/maternal\s+(uncle|aunt)|mother's\s+(brother|sister)|uncle|aunt/i.test(relLabel)) return false;
      } else if (relationFilter !== 'ALL' && relLabel !== relationFilter) {
        return false;
      }
      if (!q) return true;
      return (
        person.fullName.toLowerCase().includes(q) ||
        person.nickname.toLowerCase().includes(q) ||
        person.city.toLowerCase().includes(q) ||
        (person.district || '').toLowerCase().includes(q) ||
        (person.place || '').toLowerCase().includes(q) ||
        person.state.toLowerCase().includes(q) ||
        person.occupation.toLowerCase().includes(q) ||
        relLabel.toLowerCase().includes(q)
      );
    });
  }, [peopleWithRelation, query, vitalFilter, relationFilter]);

  const filteredKeys = useMemo(() => {
    const q = termFilter.trim().toLowerCase();
    if (!q) return CATALOG_KEYS;
    return CATALOG_KEYS.filter((key) => {
      if (key.replace(/_/g, ' ').includes(q)) return true;
      return displayLanguages.some((lang) => {
        const entry = lookupKinshipTerm(key, lang);
        return (
          entry?.term.toLowerCase().includes(q) ||
          entry?.transliteration.toLowerCase().includes(q)
        );
      });
    });
  }, [termFilter, displayLanguages]);

  const personMap = useMemo(() => new Map(persons.map((p) => [p.id, p])), [persons]);
  const personAName = personMap.get(activeFromId)?.nickname || personMap.get(activeFromId)?.fullName || 'Person A';
  const personBName = personMap.get(activeToId)?.nickname || personMap.get(activeToId)?.fullName || 'Person B';

  const customCallingForTarget = callingNames.filter(
    (c) => c.targetType === 'PERSON' && c.targetId === activeToId,
  );

  return (
    <div className="mx-auto max-w-6xl space-y-6 pb-10">
      {/* Header matching DiscoverScreen.kt */}
      <div className="flex flex-col justify-between gap-4 border-b border-[var(--rm-border)] pb-5 sm:flex-row sm:items-end">
        <div>
          <h1 className="text-3xl font-bold tracking-tight text-[var(--rm-ink)]">
            Discover Relationships & Calling Names
          </h1>
          <p className="mt-1 text-sm text-[var(--rm-ink-muted)]">
            132 kinship terms across 25 languages with shortest-path discovery and cross-tree search.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <div className="flex items-center gap-1 rounded-lg bg-[var(--rm-surface-alt)] p-1">
            {(
              [
                ['path', 'Path Finder'],
                ['directory', 'All Relations'],
                ['terms', `Calling Terms (${CATALOG_KEYS.length})`],
              ] as const
            ).map(([id, label]) => (
              <button
                key={id}
                type="button"
                onClick={() => setSubTab(id)}
                className={`rounded-md px-3 py-1.5 text-xs font-medium transition whitespace-nowrap shrink-0 cursor-pointer ${
                  subTab === id
                    ? 'bg-[var(--rm-surface)] text-[var(--rm-ink)] shadow-sm'
                    : 'text-[var(--rm-ink-muted)] hover:text-[var(--rm-ink)]'
                }`}
              >
                {label}
              </button>
            ))}
          </div>
          <button
            type="button"
            onClick={onOpenDescribe}
            className="hidden items-center gap-1.5 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-3 py-2 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] md:flex whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Compass className="h-3.5 w-3.5 text-[var(--rm-secondary)]" />
            Describe
          </button>
        </div>
      </div>

      {/* Android-exact Quick Filter Presets */}
      <div className="flex flex-wrap items-center gap-2">
        <button
          type="button"
          onClick={() => {
            setRelationFilter('__COUSINS__');
            setSubTab('directory');
          }}
          className={`rounded-lg border px-3 py-1.5 text-xs font-medium cursor-pointer ${
            subTab === 'directory' && relationFilter === '__COUSINS__'
              ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)] font-semibold'
              : 'border-[var(--rm-border)] bg-[var(--rm-surface)] text-[var(--rm-ink)] hover:border-[var(--rm-primary)]'
          }`}
        >
          Show My Cousins
        </button>
        <button
          type="button"
          onClick={() => {
            setRelationFilter('__MOTHER_SIBLINGS__');
            setSubTab('directory');
          }}
          className={`rounded-lg border px-3 py-1.5 text-xs font-medium cursor-pointer ${
            subTab === 'directory' && relationFilter === '__MOTHER_SIBLINGS__'
              ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)] font-semibold'
              : 'border-[var(--rm-border)] bg-[var(--rm-surface)] text-[var(--rm-ink)] hover:border-[var(--rm-primary)]'
          }`}
        >
          Mother&apos;s Siblings
        </button>
        <label className="inline-flex items-center gap-2 text-xs text-[var(--rm-ink-muted)]">
          <span>Show My:</span>
          <select
            value={relationFilter}
            onChange={(e) => {
              setRelationFilter(e.target.value);
              setSubTab('directory');
            }}
            className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-2.5 py-1.5 text-xs font-medium text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
          >
            <option value="ALL">All Relatives ({persons.length})</option>
            <option value="__COUSINS__">Cousins</option>
            <option value="__MOTHER_SIBLINGS__">Mother&apos;s Siblings / Uncles &amp; Aunts</option>
            {relationCounts.map(([label, count]) => (
              <option key={label} value={label}>
                {label} ({count})
              </option>
            ))}
          </select>
        </label>
      </div>

      {/* PATH FINDER ("How Are Two People Related?") */}
      {subTab === 'path' && (
        <div className="space-y-6">
          <div className="rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-5">
            <h2 className="mb-4 text-lg font-semibold text-[var(--rm-ink)]">How Are Two People Related?</h2>
            <div className="grid grid-cols-1 gap-4 md:grid-cols-11 md:items-end">
              <div className="md:col-span-5">
                <label className="mb-1.5 block text-xs font-medium text-[var(--rm-ink-muted)]">From</label>
                <select
                  value={activeFromId}
                  onChange={(e) => setFromId(e.target.value)}
                  className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2.5 text-sm text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
                >
                  {persons.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.fullName} {p.id === perspectivePersonId ? '(Perspective)' : ''}
                    </option>
                  ))}
                </select>
              </div>
              <div className="flex justify-center md:col-span-1">
                <button
                  type="button"
                  onClick={() => {
                    const a = activeFromId;
                    setFromId(activeToId);
                    setToId(a);
                  }}
                  className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
                  title="Swap people"
                >
                  ⇄
                </button>
              </div>
              <div className="md:col-span-5">
                <label className="mb-1.5 block text-xs font-medium text-[var(--rm-ink-muted)]">To</label>
                <select
                  value={activeToId}
                  onChange={(e) => setToId(e.target.value)}
                  className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2.5 text-sm text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
                >
                  {persons.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.fullName} {p.id === perspectivePersonId ? '(Perspective)' : ''}
                    </option>
                  ))}
                </select>
              </div>
            </div>
          </div>

          {!pathResult ? (
            <div className="rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-8 text-center">
              <h3 className="text-lg font-semibold text-[var(--rm-ink)]">No connection path found</h3>
              <p className="mt-1 text-sm text-[var(--rm-ink-muted)]">
                These two people are not connected within 8 hops yet.
              </p>
              <button
                type="button"
                onClick={() => onLinkBetween(activeFromId)}
                className="mt-4 inline-flex items-center gap-1.5 rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer"
              >
                <Link2 className="h-3.5 w-3.5" />
                Add Custom Relation Between Them
              </button>
            </div>
          ) : (
            <div className="space-y-6">
              <div className="rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-6">
                <div className="flex flex-wrap items-start justify-between gap-4">
                  <div>
                    <p className="text-xs font-medium text-[var(--rm-ink-muted)]">
                      How {personBName} is related to {personAName} · {pathResult.steps.length} hop{pathResult.steps.length === 1 ? '' : 's'}
                    </p>
                    <h2 className="mt-1.5 text-3xl font-bold text-[var(--rm-primary)]">
                      {pathResult.englishLabel}
                    </h2>
                    <p className="mt-2 text-sm text-[var(--rm-ink-muted)]">{pathResult.explanation}</p>
                  </div>
                  <button
                    type="button"
                    onClick={() => onLinkBetween(activeFromId)}
                    className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] px-3 py-2 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                  >
                    <Link2 className="h-3.5 w-3.5" />
                    Add Another / Custom Relation Between Them
                  </button>
                </div>

                {pathResult.steps.length > 0 && (
                  <div className="mt-6 flex flex-wrap items-center gap-2 border-t border-[var(--rm-border)] pt-5">
                    {(() => {
                      const startP = personMap.get(activeFromId);
                      return startP ? (
                        <button type="button" onClick={() => onOpenPerson(startP.id)} className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-1.5 text-xs font-semibold text-[var(--rm-ink)] cursor-pointer">
                          <span className={privacyBlur ? 'blur-[2px]' : ''}>{startP.nickname || startP.fullName.split(' ')[0]}</span>
                        </button>
                      ) : null;
                    })()}
                    {pathResult.steps.map((step, idx) => {
                      const target = personMap.get(step.toPersonId);
                      return (
                        <React.Fragment key={`${step.relationshipId}-${idx}`}>
                          <span className="flex items-center gap-1 text-[11px] font-medium text-[var(--rm-ink-muted)]">
                            <ArrowRight className="h-3.5 w-3.5" /> {step.stepLabel}
                          </span>
                          {target && (
                            <button type="button" onClick={() => onOpenPerson(target.id)} className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-3 py-1.5 text-xs font-semibold text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer">
                              <span className={privacyBlur ? 'blur-[2px]' : ''}>{target.nickname || target.fullName.split(' ')[0]}</span>
                            </button>
                          )}
                        </React.Fragment>
                      );
                    })}
                  </div>
                )}
              </div>

              {/* Multilingual Calling Terms Comparison */}
              <div className="rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-6">
                <div className="mb-4 flex flex-wrap items-center justify-between gap-2">
                  <div className="flex items-center gap-2">
                    <Globe2 className="h-4 w-4 text-[var(--rm-secondary)]" />
                    <h3 className="font-sans text-sm font-semibold text-[var(--rm-ink)]">
                      How {personAName} calls {personBName} across selected languages
                    </h3>
                  </div>
                  <button
                    type="button"
                    onClick={() => {
                      setCallLang(primaryLanguage);
                      setCallTerm('');
                      setCallTranslit('');
                      setCallNotes('');
                      setShowCustomCalling(true);
                    }}
                    className="flex items-center gap-1 rounded-lg border border-[var(--rm-border)] px-3 py-1.5 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                  >
                    <Plus className="h-3.5 w-3.5" />
                    Customize Calling Name
                  </button>
                </div>

                {customCallingForTarget.length > 0 && (
                  <div className="mb-4 border-b border-[var(--rm-border)] pb-4">
                    <p className="mb-2 text-xs font-medium text-[var(--rm-ink-muted)]">Saved Household Calling Terms</p>
                    <div className="flex flex-wrap gap-2 text-xs">
                      {customCallingForTarget.map((c) => (
                        <span key={c.id} className="inline-flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/60 px-2.5 py-1.5">
                          <strong className="text-[var(--rm-ink)]">{c.term}</strong>
                          {c.transliteration ? <span className="text-[var(--rm-ink-muted)]">({c.transliteration})</span> : null}
                          <span className="text-[var(--rm-ink-muted)]">· {getLanguageMeta(c.languageCode).name}</span>
                          <button
                            type="button"
                            onClick={() => onDeleteCallingName(c.id)}
                            className="ml-0.5 text-[var(--rm-ink-muted)] hover:text-[var(--rm-error)] cursor-pointer"
                            aria-label="Delete calling name"
                          >
                            <Trash2 className="h-3 w-3" />
                          </button>
                        </span>
                      ))}
                    </div>
                  </div>
                )}

                {showCustomCalling && (
                  <form
                    onSubmit={(e) => {
                      e.preventDefault();
                      if (!callTerm.trim()) return;
                      onSaveCallingName({
                        targetType: 'PERSON',
                        targetId: activeToId,
                        languageCode: callLang,
                        term: callTerm.trim(),
                        transliteration: callTranslit.trim(),
                        notes: callNotes.trim(),
                      });
                      setShowCustomCalling(false);
                    }}
                    className="mb-4 rounded-xl border border-[var(--rm-primary)]/40 bg-[var(--rm-surface-alt)]/40 p-4 space-y-3"
                  >
                    <div className="flex items-center justify-between">
                      <p className="text-xs font-semibold text-[var(--rm-ink)]">
                        Save Household Calling Name for {personBName}
                      </p>
                      <button type="button" onClick={() => setShowCustomCalling(false)} className="text-[var(--rm-ink-muted)] hover:text-[var(--rm-ink)] cursor-pointer" aria-label="Close">
                        <X className="h-3.5 w-3.5" />
                      </button>
                    </div>
                    <div className="grid grid-cols-1 gap-2.5 sm:grid-cols-3">
                      <select
                        value={callLang}
                        onChange={(e) => setCallLang(e.target.value)}
                        className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-2.5 py-2 text-xs text-[var(--rm-ink)]"
                      >
                        {SUPPORTED_LANGUAGES.map((l) => (
                          <option key={l.code} value={l.code}>{l.name} ({l.nativeName})</option>
                        ))}
                      </select>
                      <input
                        required
                        value={callTerm}
                        onChange={(e) => setCallTerm(e.target.value)}
                        placeholder="Calling term (e.g., அத்தை / Chachu)"
                        className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-2.5 py-2 text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
                      />
                      <input
                        value={callTranslit}
                        onChange={(e) => setCallTranslit(e.target.value)}
                        placeholder="Pronunciation / Romanized"
                        className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-2.5 py-2 text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
                      />
                    </div>
                    <div className="flex items-center justify-between gap-2">
                      <input
                        value={callNotes}
                        onChange={(e) => setCallNotes(e.target.value)}
                        placeholder="Optional regional or family note..."
                        className="flex-1 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-2.5 py-1.5 text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
                      />
                      <button type="submit" className="rounded-lg bg-[var(--rm-primary)] px-3.5 py-1.5 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer shrink-0">
                        Save Term
                      </button>
                    </div>
                  </form>
                )}

                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
                  {displayLanguages.map((code) => {
                    const lang = getLanguageMeta(code);
                    const entry = lookupKinshipTerm(pathResult.canonicalKey, code);
                    return (
                      <div
                        key={code}
                        className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/50 p-3.5"
                        dir={rtlPreview && lang.rtl ? 'rtl' : 'ltr'}
                      >
                        <p className="text-[11px] font-medium text-[var(--rm-ink-muted)]">
                          {lang.name} · {lang.nativeName}
                        </p>
                        <p className="mt-1 text-base font-semibold text-[var(--rm-ink)]">
                          {entry?.term || pathResult.englishLabel}
                        </p>
                        {entry?.transliteration && entry.transliteration !== entry.term && (
                          <p className="text-xs text-[var(--rm-ink-muted)]">{entry.transliteration}</p>
                        )}
                      </div>
                    );
                  })}
                </div>
              </div>
            </div>
          )}
        </div>
      )}

      {/* ALL RELATIONS DIRECTORY (with relation count filter bar) */}
      {subTab === 'directory' && (
        <div className="space-y-4">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div className="relative flex-1 min-w-[260px]">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--rm-ink-muted)]" />
              <input
                type="text"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Search across connected trees (name, city, state, relation)"
                className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] py-2 pl-9 pr-3 text-sm text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
              />
            </div>

            <div className="flex items-center gap-1 rounded-lg bg-[var(--rm-surface-alt)] p-1">
              {(['all', 'living', 'deceased'] as const).map((f) => (
                <button
                  key={f}
                  type="button"
                  onClick={() => setVitalFilter(f)}
                  className={`rounded-md px-3 py-1.5 text-xs font-medium capitalize transition cursor-pointer ${
                    vitalFilter === f ? 'bg-[var(--rm-surface)] text-[var(--rm-ink)] shadow-sm' : 'text-[var(--rm-ink-muted)]'
                  }`}
                >
                  {f}
                </button>
              ))}
            </div>

            <button
              type="button"
              onClick={onAddPerson}
              className="flex items-center gap-1.5 rounded-lg bg-[var(--rm-primary)] px-3.5 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer"
            >
              <UserPlus className="h-3.5 w-3.5" /> Add Person
            </button>
          </div>

          {/* Interactive Relation Count Filter Bar (Highest count first) */}
          <div className="flex flex-wrap items-center gap-1.5">
            <button
              type="button"
              onClick={() => setRelationFilter('ALL')}
              className={`rounded-lg border px-2.5 py-1 text-xs font-medium cursor-pointer ${
                relationFilter === 'ALL'
                  ? 'border-[var(--rm-primary)] bg-[var(--rm-primary)] text-[var(--rm-on-primary)]'
                  : 'border-[var(--rm-border)] bg-[var(--rm-surface)] text-[var(--rm-ink-muted)] hover:text-[var(--rm-ink)]'
              }`}
            >
              All ({persons.length})
            </button>
            {relationCounts.map(([label, count]) => (
              <button
                key={label}
                type="button"
                onClick={() => setRelationFilter(label)}
                className={`rounded-lg border px-2.5 py-1 text-xs font-medium tabular-nums cursor-pointer ${
                  relationFilter === label
                    ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
                    : 'border-[var(--rm-border)] bg-[var(--rm-surface)] text-[var(--rm-ink-muted)] hover:text-[var(--rm-ink)]'
                }`}
              >
                {label} · {count}
              </button>
            ))}
          </div>

          <div className="overflow-x-auto rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)]">
            <table className="w-full text-left text-sm">
              <thead>
                <tr className="border-b border-[var(--rm-border)] text-xs font-medium text-[var(--rm-ink-muted)]">
                  <th className="px-4 py-3">Person</th>
                  <th className="px-4 py-3">Relation</th>
                  <th className="px-4 py-3">Location</th>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3 text-right">Age</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--rm-border)]">
                {filteredPeople.length === 0 ? (
                  <tr>
                    <td colSpan={5} className="px-4 py-10 text-center text-sm text-[var(--rm-ink-muted)]">
                      No profiles matched your search.
                    </td>
                  </tr>
                ) : (
                  filteredPeople.map(({person, relLabel}) => {
                    const ageLabel = formatAgeDisplay(person.birthDate, person.deathDate, person.age);
                    const locationParts = [person.place, person.city, person.district, person.state, person.country].filter(
                      (v, i, arr) => Boolean(v) && arr.indexOf(v) === i,
                    );
                    return (
                      <tr
                        key={person.id}
                        onClick={() => onOpenPerson(person.id)}
                        className="cursor-pointer transition hover:bg-[var(--rm-surface-alt)]/70"
                      >
                        <td className="px-4 py-3">
                          <div className="flex items-center gap-3">
                            <PersonAvatar person={person} size="sm" privacyBlur={privacyBlur} />
                            <div className="min-w-0">
                              <p className={`truncate font-medium text-[var(--rm-ink)] ${privacyBlur ? 'blur-[2px]' : ''}`}>
                                {person.fullName}
                              </p>
                              <p className="truncate text-xs text-[var(--rm-ink-muted)]">
                                {person.occupation || person.nickname || '—'}
                              </p>
                            </div>
                          </div>
                        </td>
                        <td className="px-4 py-3 text-xs text-[var(--rm-ink)]">{relLabel}</td>
                        <td className="px-4 py-3 text-xs text-[var(--rm-ink-muted)]">
                          {locationParts.join(', ') || '—'}
                        </td>
                        <td className="px-4 py-3 text-xs">
                          <span className={person.living ? 'font-medium text-[var(--rm-living)]' : 'text-[var(--rm-deceased)]'}>
                            {person.living ? 'Living' : 'Deceased'}
                          </span>
                        </td>
                        <td className="px-4 py-3 text-right font-mono-num text-xs text-[var(--rm-ink-muted)]">
                          {ageLabel || '—'}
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

      {/* ALL 132 CALLING TERMS ACROSS SELECTED LANGUAGES */}
      {subTab === 'terms' && (
        <div className="space-y-4">
          <div className="relative max-w-md">
            <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--rm-ink-muted)]" />
            <input
              type="text"
              value={termFilter}
              onChange={(e) => setTermFilter(e.target.value)}
              placeholder="Filter 132 kinship terms (e.g., uncle, amma, cousin, in-law)..."
              className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] py-2 pl-9 pr-3 text-sm text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
            />
          </div>

          <div className="overflow-x-auto rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)]">
            <table className="w-full text-left text-xs">
              <thead>
                <tr className="border-b border-[var(--rm-border)] font-medium text-[var(--rm-ink-muted)]">
                  <th className="px-4 py-3">Kinship Key</th>
                  {displayLanguages.slice(0, 6).map((code) => (
                    <th key={code} className="px-4 py-3 whitespace-nowrap">
                      {getLanguageMeta(code).name}
                    </th>
                  ))}
                </tr>
              </thead>
              <tbody className="divide-y divide-[var(--rm-border)]">
                {filteredKeys.slice(0, 100).map((key) => (
                  <tr key={key} className="hover:bg-[var(--rm-surface-alt)]/50">
                    <td className="px-4 py-3 font-medium capitalize text-[var(--rm-ink)] whitespace-nowrap">
                      {key.replace(/_/g, ' ')}
                    </td>
                    {displayLanguages.slice(0, 6).map((code) => {
                      const entry = lookupKinshipTerm(key, code);
                      return (
                        <td key={code} className="px-4 py-3">
                          <div className="font-medium text-[var(--rm-ink)]">{entry?.term || '—'}</div>
                          {entry?.transliteration && entry.transliteration !== entry.term && (
                            <div className="text-[11px] text-[var(--rm-ink-muted)]">{entry.transliteration}</div>
                          )}
                        </td>
                      );
                    })}
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}
    </div>
  );
};
