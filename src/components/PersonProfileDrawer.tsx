import React, {useRef, useState} from 'react';
import {
  Calendar,
  Camera,
  Edit3,
  Eye,
  FolderHeart,
  GitBranch,
  Link2,
  Mail,
  MapPin,
  Phone,
  Plus,
  Search,
  Star,
  Trash2,
  X,
} from 'lucide-react';
import {
  BIOLOGICAL_STATUS_LABELS,
  BIRTH_ORDER_LABELS,
  GENDER_LABELS,
  MEMORY_EMOTION_META,
  RELATIONSHIP_TYPE_LABELS,
} from '../data/themes';
import {formatAgeDisplay, getDeletionImpact} from '../domain/androidHelpers';
import {
  findKinshipPath,
  formatDateByPreference,
} from '../domain/kinshipEngine';
import {
  AppDateFormat,
  BirthOrder,
  FamilyEvent,
  FamilyMemory,
  FamilyTree,
  LendingDirection,
  LendingRecord,
  Person,
  PersonPrivateContact,
  Relationship,
  RelationshipType,
} from '../types/models';
import {PersonAvatar} from './PersonAvatar';

interface PersonProfileDrawerProps {
  person: Person | null;
  persons: Person[];
  trees: FamilyTree[];
  events: FamilyEvent[];
  relationships: Relationship[];
  privateContact?: PersonPrivateContact;
  memories: FamilyMemory[];
  lendingRecords: LendingRecord[];
  perspectivePersonId: string;
  dateFormat: AppDateFormat;
  privacyBlur: boolean;
  onClose: () => void;
  onEdit: (person: Person) => void;
  onUpdatePhoto: (personId: string, dataUrl: string) => void;
  onUpdateBirthOrder: (personId: string, birthOrder: BirthOrder) => void;
  onSetPerspective: (personId: string) => void;
  onViewInTree: (personId: string) => void;
  onOpenTree: (treeId: string) => void;
  onNewTree: () => void;
  onToggleFavorite: (personId: string) => void;
  onDeletePerson: (personId: string) => void;
  onEditRelationship: (rel: Relationship) => void;
  onDeleteRelationship: (relId: string) => void;
  onOpenMemoryFolder: (personId: string) => void;
  onAddMemoryForPerson: (personId: string) => void;
  onAddLendingForPerson: (personId: string) => void;
  onQuickAddRelative: (targetId: string, role: 'CHILD_OF' | 'PARENT_OF' | 'PARTNER' | 'SIBLING') => void;
  onLinkFromPerson: (personId: string) => void;
  onFindPath: (fromId: string, toId: string) => void;
  onSelectPerson: (personId: string) => void;
}

export const PersonProfileDrawer: React.FC<PersonProfileDrawerProps> = ({
  person,
  persons,
  trees,
  events,
  relationships,
  privateContact,
  memories,
  lendingRecords,
  perspectivePersonId,
  dateFormat,
  privacyBlur,
  onClose,
  onEdit,
  onUpdatePhoto,
  onUpdateBirthOrder,
  onSetPerspective,
  onViewInTree,
  onOpenTree,
  onNewTree,
  onToggleFavorite,
  onDeletePerson,
  onEditRelationship,
  onDeleteRelationship,
  onOpenMemoryFolder,
  onAddMemoryForPerson,
  onAddLendingForPerson,
  onQuickAddRelative,
  onLinkFromPerson,
  onFindPath,
  onSelectPerson,
}) => {
  const fileRef = useRef<HTMLInputElement>(null);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const personId = person?.id;
  React.useEffect(() => {
    setConfirmDelete(false);
  }, [personId]);
  if (!person) return null;

  const handlePhotoUpload = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = () => {
      if (typeof reader.result !== 'string') return;
      const img = new Image();
      img.onload = () => {
        const size = 256;
        const canvas = document.createElement('canvas');
        canvas.width = size;
        canvas.height = size;
        const ctx = canvas.getContext('2d');
        if (!ctx) return;
        const side = Math.min(img.width, img.height);
        const sx = (img.width - side) / 2;
        const sy = (img.height - side) / 2;
        ctx.drawImage(img, sx, sy, side, side, 0, 0, size, size);
        onUpdatePhoto(person.id, canvas.toDataURL('image/jpeg', 0.82));
      };
      img.src = reader.result;
    };
    reader.readAsDataURL(file);
    e.target.value = '';
  };

  const ageLabel = formatAgeDisplay(person.birthDate, person.deathDate, person.age);
  const impact = getDeletionImpact(person.id, relationships, trees, events, memories, lendingRecords);
  const perspectivePerson = persons.find((p) => p.id === perspectivePersonId);
  const kinshipToPerspective =
    perspectivePersonId && perspectivePersonId !== person.id
      ? findKinshipPath(perspectivePersonId, person.id, persons, relationships)
      : null;

  const connectedRels = relationships.filter(
    (r) => r.personAId === person.id || r.personBId === person.id,
  );
  const personMemories = memories.filter((m) => m.personIds.includes(person.id));
  const personLending = lendingRecords.filter((l) => l.personId === person.id);
  const memberTrees = trees.filter((t) => !t.archived && t.personIds.includes(person.id));
  const linkedEvents = events.filter((e) => e.personIds.includes(person.id));

  return (
    <div className="fixed inset-0 z-40 flex justify-end bg-black/35" onClick={onClose}>
      <aside
        className="flex h-full w-full max-w-md flex-col border-l border-[var(--rm-border)] bg-[var(--rm-surface)] shadow-2xl"
        onClick={(e) => e.stopPropagation()}
      >
        {/* Header with Photo Upload */}
        <div className="flex items-start justify-between gap-4 border-b border-[var(--rm-border)] p-5">
          <div className="flex items-center gap-3.5 min-w-0">
            <div className="relative shrink-0">
              <PersonAvatar person={person} size="xl" privacyBlur={privacyBlur} />
              <button
                type="button"
                onClick={() => fileRef.current?.click()}
                className="absolute -bottom-1 -right-1 flex h-6 w-6 items-center justify-center rounded-full border border-[var(--rm-border)] bg-[var(--rm-surface)] text-[var(--rm-ink)] shadow-sm hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                title="Change Photo"
              >
                <Camera className="h-3 w-3" />
              </button>
              <input ref={fileRef} type="file" accept="image/*" onChange={handlePhotoUpload} className="hidden" />
            </div>
            <div className="min-w-0">
              <h2 className={`truncate text-xl font-bold text-[var(--rm-ink)] ${privacyBlur ? 'blur-[3px]' : ''}`}>
                {person.fullName}
              </h2>
              {person.nickname && (
                <p className="text-xs text-[var(--rm-ink-muted)]">Known as “{person.nickname}”</p>
              )}
              <p className="mt-0.5 text-xs text-[var(--rm-ink-muted)]">
                {person.id === perspectivePersonId
                  ? 'Current Perspective'
                  : kinshipToPerspective
                    ? `${kinshipToPerspective.englishLabel} of ${perspectivePerson?.nickname || 'you'}`
                    : 'Connected Person'}
                {' · '}
                <span className={person.living ? 'font-medium text-[var(--rm-living)]' : 'text-[var(--rm-deceased)]'}>
                  {person.living ? 'Living' : 'Deceased'}
                </span>
              </p>
              {person.photoUri && (
                <button
                  type="button"
                  onClick={() => onUpdatePhoto(person.id, '')}
                  className="mt-1 text-[11px] text-[var(--rm-error)] hover:underline cursor-pointer"
                >
                  Remove Photo
                </button>
              )}
            </div>
          </div>
          <button type="button" onClick={onClose} className="rounded-md p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] cursor-pointer" aria-label="Close">
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* Action Strip */}
        <div className="flex flex-wrap items-center gap-2 border-b border-[var(--rm-border)] px-5 py-3">
          <button type="button" onClick={() => onEdit(person)} className="flex items-center gap-1.5 rounded-lg bg-[var(--rm-primary)] px-3 py-1.5 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer">
            <Edit3 className="h-3.5 w-3.5" /> Edit
          </button>
          <button type="button" onClick={() => onLinkFromPerson(person.id)} className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] px-2.5 py-1.5 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer">
            <Link2 className="h-3.5 w-3.5" /> Add Relative
          </button>
          <button type="button" onClick={() => onViewInTree(person.id)} className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] px-2.5 py-1.5 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer">
            <GitBranch className="h-3.5 w-3.5" /> Tree
          </button>
          {perspectivePersonId && perspectivePersonId !== person.id && (
            <>
              <button type="button" onClick={() => onFindPath(perspectivePersonId, person.id)} className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] px-2.5 py-1.5 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer">
                <Search className="h-3.5 w-3.5" /> Path
              </button>
              <button type="button" onClick={() => onSetPerspective(person.id)} className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] px-2.5 py-1.5 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer" title="View all relationships from this person's perspective">
                <Eye className="h-3.5 w-3.5" /> View As
              </button>
            </>
          )}
          <button
            type="button"
            onClick={() => onToggleFavorite(person.id)}
            className={`rounded-lg border p-1.5 cursor-pointer ${person.isFavorite ? 'border-[var(--rm-tertiary)] bg-[var(--rm-tertiary-container)] text-[var(--rm-tertiary)]' : 'border-[var(--rm-border)] text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)]'}`}
            title={person.isFavorite ? 'Remove from Close Ones' : 'Pin to Close Ones'}
          >
            <Star className="h-3.5 w-3.5" fill={person.isFavorite ? 'currentColor' : 'none'} />
          </button>
        </div>

        <div className="flex-1 space-y-6 overflow-y-auto p-5 text-sm">
          {/* Person Details + Inline Child Order Editor */}
          <section className="space-y-2.5">
            <h3 className="font-sans text-xs font-semibold text-[var(--rm-ink-muted)]">Person Details</h3>
            <dl className="grid grid-cols-2 gap-x-4 gap-y-2.5 text-xs">
              <div>
                <dt className="text-[var(--rm-ink-muted)]">Gender</dt>
                <dd className="mt-0.5 font-medium text-[var(--rm-ink)]">{GENDER_LABELS[person.gender]}</dd>
              </div>
              <div>
                <dt className="text-[var(--rm-ink-muted)]">Child Order</dt>
                <dd className="mt-0.5">
                  <select
                    value={person.birthOrder}
                    onChange={(e) => onUpdateBirthOrder(person.id, e.target.value as BirthOrder)}
                    className="rounded border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-1.5 py-0.5 text-xs font-medium text-[var(--rm-ink)]"
                  >
                    {Object.entries(BIRTH_ORDER_LABELS).map(([k, v]) => (
                      <option key={k} value={k}>{v}</option>
                    ))}
                  </select>
                </dd>
              </div>
              <div>
                <dt className="text-[var(--rm-ink-muted)]">Birth Date / Age</dt>
                <dd className="mt-0.5 font-mono-num font-medium text-[var(--rm-ink)]">
                  {person.birthDate
                    ? `${formatDateByPreference(person.birthDate, dateFormat)}${ageLabel ? ` (${ageLabel} yrs)` : ''}`
                    : ageLabel
                      ? `~${ageLabel} yrs`
                      : '—'}
                </dd>
              </div>
              {!person.living && (
                <div>
                  <dt className="text-[var(--rm-ink-muted)]">Passed On</dt>
                  <dd className="mt-0.5 font-mono-num font-medium text-[var(--rm-ink)]">
                    {formatDateByPreference(person.deathDate, dateFormat)}
                  </dd>
                </div>
              )}
              <div>
                <dt className="text-[var(--rm-ink-muted)]">Occupation</dt>
                <dd className="mt-0.5 font-medium text-[var(--rm-ink)]">{person.occupation || '—'}</dd>
              </div>
              <div>
                <dt className="text-[var(--rm-ink-muted)]">Location</dt>
                <dd className="mt-0.5 flex items-center gap-1 font-medium text-[var(--rm-ink)]">
                  <MapPin className="h-3 w-3 shrink-0 text-[var(--rm-ink-muted)]" />
                  <span className="truncate">
                    {[person.place, person.city, person.district, person.state, person.country]
                      .filter((v, i, arr) => Boolean(v) && arr.indexOf(v) === i)
                      .join(', ') || '—'}
                  </span>
                </dd>
              </div>
            </dl>
            {person.notes && (
              <p className={`pt-1 text-xs leading-relaxed text-[var(--rm-ink-muted)] ${privacyBlur ? 'blur-[2px]' : ''}`}>{person.notes}</p>
            )}
          </section>

          {/* Direct Add Relative Card (Android: +Child, +Parent, +Spouse, +Sibling) */}
          <section className="space-y-2 border-t border-[var(--rm-border)] pt-5">
            <h3 className="font-sans text-xs font-semibold text-[var(--rm-ink-muted)]">Direct Add Relative</h3>
            <div className="grid grid-cols-2 gap-2">
              {(
                [
                  ['CHILD_OF', '+ Child'],
                  ['PARENT_OF', '+ Parent'],
                  ['PARTNER', '+ Spouse'],
                  ['SIBLING', '+ Sibling'],
                ] as const
              ).map(([role, label]) => (
                <button
                  key={role}
                  type="button"
                  onClick={() => onQuickAddRelative(person.id, role)}
                  className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/50 px-3 py-2 text-xs font-semibold text-[var(--rm-ink)] hover:border-[var(--rm-primary)] hover:bg-[var(--rm-primary-container)]/35 cursor-pointer"
                >
                  {label}
                </button>
              ))}
            </div>
          </section>

          {/* Tree Memberships Card */}
          <section className="space-y-2 border-t border-[var(--rm-border)] pt-5">
            <div className="flex items-center justify-between gap-2">
              <h3 className="font-sans text-xs font-semibold text-[var(--rm-ink-muted)]">
                Tree Memberships ({memberTrees.length})
              </h3>
              <button
                type="button"
                onClick={onNewTree}
                className="text-[11px] font-medium text-[var(--rm-primary)] hover:underline cursor-pointer"
              >
                + New Tree
              </button>
            </div>
            {memberTrees.length === 0 ? (
              <p className="text-xs text-[var(--rm-ink-muted)]">Not yet added to a named branch tree.</p>
            ) : (
              <div className="flex flex-wrap gap-1.5">
                {memberTrees.map((t) => (
                  <button
                    key={t.id}
                    type="button"
                    onClick={() => onOpenTree(t.id)}
                    className="inline-flex items-center gap-1 rounded-lg border border-[var(--rm-border)] px-2.5 py-1 text-xs font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
                  >
                    <GitBranch className="h-3 w-3 text-[var(--rm-secondary)]" />
                    {t.treeName}
                  </button>
                ))}
              </div>
            )}
          </section>

          {linkedEvents.length > 0 && (
            <section className="space-y-2 border-t border-[var(--rm-border)] pt-5">
              <h3 className="font-sans text-xs font-semibold text-[var(--rm-ink-muted)]">
                Linked Events ({linkedEvents.length})
              </h3>
              <ul className="space-y-1.5 text-xs">
                {linkedEvents.map((ev) => (
                  <li key={ev.id} className="flex items-center justify-between gap-2 rounded-lg border border-[var(--rm-border)] px-3 py-2">
                    <span className="flex items-center gap-1.5 truncate font-medium text-[var(--rm-ink)]">
                      <Calendar className="h-3 w-3 shrink-0 text-[var(--rm-tertiary)]" />
                      {ev.title}
                    </span>
                    <span className="shrink-0 font-mono-num text-[var(--rm-ink-muted)]">
                      {formatDateByPreference(ev.date, dateFormat)}
                    </span>
                  </li>
                ))}
              </ul>
            </section>
          )}

          {privateContact && (privateContact.phone || privateContact.email || privateContact.privateNotes) && (
            <section className="space-y-2 border-t border-[var(--rm-border)] pt-5">
              <h3 className="font-sans text-xs font-semibold text-[var(--rm-ink-muted)]">Private Contact (Owner-Only)</h3>
              <div className={`space-y-1.5 text-xs ${privacyBlur ? 'blur-[3px]' : ''}`}>
                {privateContact.phone && <p className="flex items-center gap-2 font-mono-num text-[var(--rm-ink)]"><Phone className="h-3.5 w-3.5 text-[var(--rm-ink-muted)]" />{privateContact.phone}</p>}
                {privateContact.email && <p className="flex items-center gap-2 text-[var(--rm-ink)]"><Mail className="h-3.5 w-3.5 text-[var(--rm-ink-muted)]" />{privateContact.email}</p>}
                {privateContact.privateNotes && <p className="pt-1 text-[var(--rm-ink-muted)]">{privateContact.privateNotes}</p>}
              </div>
            </section>
          )}

          <section className="space-y-2 border-t border-[var(--rm-border)] pt-5">
            <h3 className="font-sans text-xs font-semibold text-[var(--rm-ink-muted)]">Direct Relationships ({connectedRels.length})</h3>
            {connectedRels.length === 0 ? (
              <p className="text-xs text-[var(--rm-ink-muted)]">No direct links yet.</p>
            ) : (
              <ul className="divide-y divide-[var(--rm-border)] rounded-lg border border-[var(--rm-border)]">
                {connectedRels.map((rel) => {
                  const isA = rel.personAId === person.id;
                  const other = persons.find((p) => p.id === (isA ? rel.personBId : rel.personAId));
                  if (!other) return null;
                  let roleLabel = RELATIONSHIP_TYPE_LABELS[rel.type];
                  if (rel.type === RelationshipType.PARENT_CHILD) roleLabel = isA ? 'Child' : 'Parent';
                  else if (rel.type === RelationshipType.CUSTOM) {
                    roleLabel = isA ? rel.customForwardLabel || 'Custom' : rel.symmetric ? rel.customForwardLabel || 'Custom' : rel.customInverseLabel || 'Custom';
                  }
                  return (
                    <li key={rel.id} className="flex items-center justify-between gap-2 px-3 py-2.5 text-xs">
                      <button type="button" onClick={() => onSelectPerson(other.id)} className="min-w-0 flex-1 text-left hover:underline cursor-pointer">
                        <p className="truncate font-semibold text-[var(--rm-ink)]">{other.fullName}</p>
                        <p className="text-[var(--rm-ink-muted)]">{roleLabel} · {BIOLOGICAL_STATUS_LABELS[rel.biologicalStatus]}</p>
                      </button>
                      <div className="flex items-center gap-1 shrink-0">
                        <button type="button" onClick={() => onEditRelationship(rel)} className="rounded p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer" aria-label="Edit relationship">
                          <Edit3 className="h-3.5 w-3.5" />
                        </button>
                        <button type="button" onClick={() => onDeleteRelationship(rel.id)} className="rounded p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-error-container)] hover:text-[var(--rm-error)] cursor-pointer" aria-label="Remove relationship">
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      </div>
                    </li>
                  );
                })}
              </ul>
            )}
          </section>

          <section className="space-y-2 border-t border-[var(--rm-border)] pt-5">
            <div className="flex items-center justify-between gap-2">
              <h3 className="font-sans text-xs font-semibold text-[var(--rm-ink-muted)]">Memory Folder ({personMemories.length})</h3>
              <div className="flex items-center gap-1.5">
                <button
                  type="button"
                  onClick={() => onOpenMemoryFolder(person.id)}
                  className="flex items-center gap-1 rounded border border-[var(--rm-border)] px-2 py-1 text-[11px] font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                >
                  <FolderHeart className="h-3 w-3" /> Open Folder
                </button>
                <button
                  type="button"
                  onClick={() => onAddMemoryForPerson(person.id)}
                  className="flex items-center gap-1 rounded border border-[var(--rm-border)] px-2 py-1 text-[11px] font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                >
                  <Plus className="h-3 w-3" /> Add
                </button>
              </div>
            </div>
            {personMemories.length === 0 ? (
              <p className="text-xs text-[var(--rm-ink-muted)]">No memories tagged yet.</p>
            ) : (
              <ul className="space-y-2">
                {personMemories.slice(0, 3).map((m) => (
                  <li key={m.id}>
                    <button
                      type="button"
                      onClick={() => onOpenMemoryFolder(person.id)}
                      className="w-full rounded-lg border border-[var(--rm-border)] p-3 text-left text-xs hover:border-[var(--rm-primary)]/40 cursor-pointer"
                    >
                      <p className="font-medium" style={{color: MEMORY_EMOTION_META[m.emotionColor].hex}}>
                        {MEMORY_EMOTION_META[m.emotionColor].shortLabel} · {formatDateByPreference(m.date, dateFormat)}
                      </p>
                      <p className="mt-0.5 font-semibold text-[var(--rm-ink)]">{m.title}</p>
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </section>

          <section className="space-y-2 border-t border-[var(--rm-border)] pt-5">
            <div className="flex items-center justify-between gap-2">
              <h3 className="font-sans text-xs font-semibold text-[var(--rm-ink-muted)]">Lending History ({personLending.length})</h3>
              <button
                type="button"
                onClick={() => onAddLendingForPerson(person.id)}
                className="flex items-center gap-1 rounded border border-[var(--rm-border)] px-2 py-1 text-[11px] font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
              >
                <Plus className="h-3 w-3" /> Track Item
              </button>
            </div>
            {personLending.length === 0 ? (
              <p className="text-xs text-[var(--rm-ink-muted)]">No lent or borrowed records for this person.</p>
            ) : (
              <ul className="space-y-1.5 text-xs">
                {personLending.map((l) => (
                  <li key={l.id} className="flex items-center justify-between gap-2">
                    <span className={l.settled ? 'line-through text-[var(--rm-ink-muted)]' : 'text-[var(--rm-ink)]'}>
                      {l.direction === LendingDirection.LENT ? 'Lent' : 'Borrowed'}: {l.title}
                    </span>
                    <span className="font-mono-num text-[var(--rm-ink-muted)]">{l.itemKind === 'MONEY' ? `$${l.amount}` : 'Item'}</span>
                  </li>
                ))}
              </ul>
            )}
          </section>
        </div>

        <div className="border-t border-[var(--rm-border)] p-4">
          {confirmDelete ? (
            <div className="space-y-2.5 rounded-lg border border-[var(--rm-error)]/40 bg-[var(--rm-error-container)]/40 p-3 text-xs">
              <p className="font-semibold text-[var(--rm-error)]">
                Remove {person.fullName}?
              </p>
              <p className="text-[11px] leading-relaxed text-[var(--rm-ink)]">
                This will unlink {impact.relationships} relationship{impact.relationships === 1 ? '' : 's'}, remove membership from {impact.trees} tree{impact.trees === 1 ? '' : 's'}, and affect {impact.events} event{impact.events === 1 ? '' : 's'}, {impact.memories} memor{impact.memories === 1 ? 'y' : 'ies'}, and {impact.lendingRecords} lending record{impact.lendingRecords === 1 ? '' : 's'}.
              </p>
              <div className="flex gap-2">
                <button
                  type="button"
                  onClick={() => setConfirmDelete(false)}
                  className="flex-1 rounded-md border border-[var(--rm-border)] bg-[var(--rm-surface)] py-1.5 font-medium text-[var(--rm-ink)] cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setConfirmDelete(false);
                    onDeletePerson(person.id);
                  }}
                  className="flex-1 rounded-md bg-[var(--rm-error)] py-1.5 font-semibold text-white cursor-pointer"
                >
                  Confirm Delete
                </button>
              </div>
            </div>
          ) : (
            <button
              type="button"
              onClick={() => setConfirmDelete(true)}
              className="flex w-full items-center justify-center gap-2 rounded-lg border border-[var(--rm-error)]/40 py-2 text-xs font-semibold text-[var(--rm-error)] hover:bg-[var(--rm-error-container)] cursor-pointer"
            >
              <Trash2 className="h-3.5 w-3.5" /> Remove Person
            </button>
          )}
        </div>
      </aside>
    </div>
  );
};
