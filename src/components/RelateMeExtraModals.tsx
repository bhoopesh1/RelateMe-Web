import React, {useState} from 'react';
import {
  CheckCircle2,
  Edit3,
  Plus,
  RotateCcw,
  Trash2,
  X,
} from 'lucide-react';
import {
  BIOLOGICAL_STATUS_LABELS,
  EDGE_COLORS,
  EDGE_LINE_STYLES,
  EVENT_TYPE_LABELS,
  LENDING_DIRECTION_LABELS,
  MEMORY_EMOTION_META,
  MEMORY_TYPE_LABELS,
  PARTNERSHIP_STATUS_LABELS,
  RELATIONSHIP_TYPE_LABELS,
} from '../data/themes';
import {formatDateByPreference} from '../domain/kinshipEngine';
import {
  AppDateFormat,
  BiologicalStatus,
  CustomRelationTemplate,
  EdgeColorToken,
  EdgeLineStyle,
  EventType,
  FamilyEvent,
  FamilyMemory,
  LendingDirection,
  LendingRecord,
  MemoryEmotionColor,
  PartnershipStatus,
  Person,
  Relationship,
  RelationshipType,
} from '../types/models';

const ExtraModalFrame: React.FC<{
  title: string;
  subtitle?: string;
  onClose: () => void;
  wide?: boolean;
  children: React.ReactNode;
}> = ({title, subtitle, onClose, wide = false, children}) => (
  <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4" onClick={onClose}>
    <div
      className={`max-h-[90vh] w-full overflow-y-auto rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-6 shadow-2xl ${
        wide ? 'max-w-2xl' : 'max-w-lg'
      }`}
      onClick={(e) => e.stopPropagation()}
    >
      <div className="mb-5 flex items-start justify-between gap-4 border-b border-[var(--rm-border)] pb-3">
        <div className="min-w-0">
          <h2 className="truncate text-xl font-bold text-[var(--rm-ink)]">{title}</h2>
          {subtitle && <p className="mt-0.5 text-xs text-[var(--rm-ink-muted)]">{subtitle}</p>}
        </div>
        <button
          type="button"
          onClick={onClose}
          className="rounded-md p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer shrink-0"
          aria-label="Close dialog"
        >
          <X className="h-4 w-4" />
        </button>
      </div>
      {children}
    </div>
  </div>
);

const fieldCls =
  'w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-sm text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]';
const labelCls = 'mb-1 block text-xs font-medium text-[var(--rm-ink-muted)]';

/* 1. Edit Relationship Modal (replicates EditRelationshipDialog) */
export const EditRelationshipModal: React.FC<{
  relationship: Relationship;
  persons: Person[];
  onClose: () => void;
  onSave: (updated: Relationship) => void;
  onDelete: (relId: string) => void;
}> = ({relationship, persons, onClose, onSave, onDelete}) => {
  const [type, setType] = useState<RelationshipType>(relationship.type);
  const [bio, setBio] = useState<BiologicalStatus>(relationship.biologicalStatus);
  const [partStatus, setPartStatus] = useState<PartnershipStatus>(relationship.partnershipStatus);
  const [startDate, setStartDate] = useState(relationship.startDate || '');
  const [endDate, setEndDate] = useState(relationship.endDate || '');
  const [fwd, setFwd] = useState(relationship.customForwardLabel || '');
  const [inv, setInv] = useState(relationship.customInverseLabel || '');
  const [category, setCategory] = useState(relationship.customCategory || '');
  const [symmetric, setSymmetric] = useState(relationship.symmetric);
  const [colorToken, setColorToken] = useState<EdgeColorToken | ''>(relationship.colorToken || '');
  const [lineStyle, setLineStyle] = useState<EdgeLineStyle | ''>(relationship.lineStyle || '');
  const [notes, setNotes] = useState(relationship.notes || '');

  const personA = persons.find((p) => p.id === relationship.personAId);
  const personB = persons.find((p) => p.id === relationship.personBId);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    onSave({
      ...relationship,
      type,
      biologicalStatus: bio,
      partnershipStatus: type === RelationshipType.PARTNERSHIP ? partStatus : PartnershipStatus.NONE,
      startDate,
      endDate,
      customForwardLabel: type === RelationshipType.CUSTOM ? fwd.trim() || 'Connection' : '',
      customInverseLabel:
        type === RelationshipType.CUSTOM ? (symmetric ? fwd.trim() : inv.trim()) || 'Connection' : '',
      customCategory: type === RelationshipType.CUSTOM ? category.trim() || 'Custom' : '',
      symmetric: type === RelationshipType.PARTNERSHIP || type === RelationshipType.SIBLING_FALLBACK || symmetric,
      colorToken: colorToken || undefined,
      lineStyle: lineStyle || undefined,
      notes: notes.trim(),
      updatedAt: new Date().toISOString(),
    });
  };

  return (
    <ExtraModalFrame
      title="Edit Relationship"
      subtitle={`${personA?.fullName || 'Person A'} ↔ ${personB?.fullName || 'Person B'}`}
      onClose={onClose}
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div>
            <label className={labelCls}>Relationship Type</label>
            <select value={type} onChange={(e) => setType(e.target.value as RelationshipType)} className={fieldCls}>
              {Object.entries(RELATIONSHIP_TYPE_LABELS).map(([k, v]) => (
                <option key={k} value={k}>{v}</option>
              ))}
            </select>
          </div>
          <div>
            <label className={labelCls}>Biological / Legal Basis</label>
            <select value={bio} onChange={(e) => setBio(e.target.value as BiologicalStatus)} className={fieldCls}>
              {Object.entries(BIOLOGICAL_STATUS_LABELS).map(([k, v]) => (
                <option key={k} value={k}>{v}</option>
              ))}
            </select>
          </div>
        </div>

        {type === RelationshipType.PARTNERSHIP && (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-3">
            <div>
              <label className={labelCls}>Status</label>
              <select value={partStatus} onChange={(e) => setPartStatus(e.target.value as PartnershipStatus)} className={fieldCls}>
                {Object.entries(PARTNERSHIP_STATUS_LABELS).map(([k, v]) => (
                  <option key={k} value={k}>{v}</option>
                ))}
              </select>
            </div>
            <div>
              <label className={labelCls}>Start / Wedding Date</label>
              <input type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} className={fieldCls} />
            </div>
            <div>
              <label className={labelCls}>End Date</label>
              <input type="date" value={endDate} onChange={(e) => setEndDate(e.target.value)} className={fieldCls} />
            </div>
          </div>
        )}

        {type === RelationshipType.CUSTOM && (
          <div className="space-y-3 rounded-lg border border-[var(--rm-border)] p-3">
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className={labelCls}>Forward Label (A → B)</label>
                <input value={fwd} onChange={(e) => setFwd(e.target.value)} className={fieldCls} placeholder="e.g., Mentor" />
              </div>
              {!symmetric && (
                <div>
                  <label className={labelCls}>Inverse Label (B → A)</label>
                  <input value={inv} onChange={(e) => setInv(e.target.value)} className={fieldCls} placeholder="e.g., Mentee" />
                </div>
              )}
            </div>
            <div className="grid grid-cols-2 gap-3">
              <div>
                <label className={labelCls}>Category</label>
                <input value={category} onChange={(e) => setCategory(e.target.value)} className={fieldCls} placeholder="e.g., Family Friend" />
              </div>
              <div className="flex items-end pb-2">
                <label className="flex items-center gap-2 text-xs text-[var(--rm-ink)] cursor-pointer">
                  <input type="checkbox" checked={symmetric} onChange={(e) => setSymmetric(e.target.checked)} className="accent-[var(--rm-primary)]" />
                  Symmetric both ways
                </label>
              </div>
            </div>
          </div>
        )}

        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className={labelCls}>Override Line Color</label>
            <select value={colorToken} onChange={(e) => setColorToken(e.target.value as EdgeColorToken | '')} className={fieldCls}>
              <option value="">Default from theme</option>
              {Object.entries(EDGE_COLORS).map(([k, v]) => (
                <option key={k} value={k}>{v.label}</option>
              ))}
            </select>
          </div>
          <div>
            <label className={labelCls}>Override Line Style</label>
            <select value={lineStyle} onChange={(e) => setLineStyle(e.target.value as EdgeLineStyle | '')} className={fieldCls}>
              <option value="">Default from theme</option>
              {Object.entries(EDGE_LINE_STYLES).map(([k, v]) => (
                <option key={k} value={k}>{v.label}</option>
              ))}
            </select>
          </div>
        </div>

        <div>
          <label className={labelCls}>Notes</label>
          <textarea rows={2} value={notes} onChange={(e) => setNotes(e.target.value)} className={fieldCls} placeholder="Context or story about this link..." />
        </div>

        <div className="flex items-center justify-between gap-2 pt-2">
          <button
            type="button"
            onClick={() => onDelete(relationship.id)}
            className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-error)]/40 px-3 py-2 text-xs font-medium text-[var(--rm-error)] hover:bg-[var(--rm-error-container)] cursor-pointer"
          >
            <Trash2 className="h-3.5 w-3.5" />
            Remove
          </button>
          <div className="flex items-center gap-2">
            <button type="button" onClick={onClose} className="rounded-lg border border-[var(--rm-border)] px-4 py-2 text-xs font-medium text-[var(--rm-ink)] cursor-pointer">
              Cancel
            </button>
            <button type="submit" className="rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer">
              Save Link
            </button>
          </div>
        </div>
      </form>
    </ExtraModalFrame>
  );
};

/* 2. Custom Relation Template Modal (replicates ConnectionFormTemplateEditorDialog) */
export const ConnectionTemplateModal: React.FC<{
  editing?: CustomRelationTemplate | null;
  onClose: () => void;
  onSave: (
    tpl: Omit<CustomRelationTemplate, 'id' | 'spaceId' | 'updatedAt'>,
    existingId?: string,
  ) => void;
}> = ({editing, onClose, onSave}) => {
  const [name, setName] = useState(editing?.name || '');
  const [category, setCategory] = useState(editing?.category || 'Chosen Family');
  const [forwardLabel, setForwardLabel] = useState(editing?.forwardLabel || '');
  const [inverseLabel, setInverseLabel] = useState(editing?.inverseLabel || '');
  const [symmetric, setSymmetric] = useState(editing?.symmetric ?? false);
  const [colorToken, setColorToken] = useState<EdgeColorToken>(editing?.colorToken || EdgeColorToken.PURPLE);
  const [lineStyle, setLineStyle] = useState<EdgeLineStyle>(editing?.lineStyle || EdgeLineStyle.DASHED);

  return (
    <ExtraModalFrame
      title={editing ? 'Edit Connection Form' : 'New Connection Form'}
      subtitle="Reusable custom relationship template with its own edge color and line style"
      onClose={onClose}
    >
      <form
        className="space-y-4"
        onSubmit={(e) => {
          e.preventDefault();
          if (!name.trim() || !forwardLabel.trim()) return;
          onSave(
            {
              name: name.trim(),
              category: category.trim() || 'Custom',
              forwardLabel: forwardLabel.trim(),
              inverseLabel: symmetric ? forwardLabel.trim() : inverseLabel.trim() || forwardLabel.trim(),
              symmetric,
              colorToken,
              lineStyle,
            },
            editing?.id,
          );
        }}
      >
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div>
            <label className={labelCls}>Form Name *</label>
            <input required value={name} onChange={(e) => setName(e.target.value)} className={fieldCls} placeholder="e.g., Godparent" />
          </div>
          <div>
            <label className={labelCls}>Category</label>
            <input value={category} onChange={(e) => setCategory(e.target.value)} className={fieldCls} placeholder="e.g., Mentor, Neighbor" />
          </div>
          <div>
            <label className={labelCls}>Forward Label (A → B) *</label>
            <input required value={forwardLabel} onChange={(e) => setForwardLabel(e.target.value)} className={fieldCls} placeholder="e.g., Godparent" />
          </div>
          {!symmetric && (
            <div>
              <label className={labelCls}>Inverse Label (B → A)</label>
              <input value={inverseLabel} onChange={(e) => setInverseLabel(e.target.value)} className={fieldCls} placeholder="e.g., Godchild" />
            </div>
          )}
        </div>

        <label className="flex items-center gap-2 text-xs text-[var(--rm-ink)] cursor-pointer">
          <input type="checkbox" checked={symmetric} onChange={(e) => setSymmetric(e.target.checked)} className="accent-[var(--rm-primary)]" />
          Symmetric (same label both directions)
        </label>

        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className={labelCls}>Line Color</label>
            <select value={colorToken} onChange={(e) => setColorToken(e.target.value as EdgeColorToken)} className={fieldCls}>
              {Object.entries(EDGE_COLORS).map(([k, v]) => (
                <option key={k} value={k}>{v.label}</option>
              ))}
            </select>
          </div>
          <div>
            <label className={labelCls}>Line Style</label>
            <select value={lineStyle} onChange={(e) => setLineStyle(e.target.value as EdgeLineStyle)} className={fieldCls}>
              {Object.entries(EDGE_LINE_STYLES).map(([k, v]) => (
                <option key={k} value={k}>{v.label}</option>
              ))}
            </select>
          </div>
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <button type="button" onClick={onClose} className="rounded-lg border border-[var(--rm-border)] px-4 py-2 text-xs font-medium text-[var(--rm-ink)] cursor-pointer">
            Cancel
          </button>
          <button type="submit" className="rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer">
            {editing ? 'Save Form' : 'Create Form'}
          </button>
        </div>
      </form>
    </ExtraModalFrame>
  );
};

/* 3. Person Memory Folder Dialog (replicates PersonMemoryFolderDialog) */
export const PersonMemoryFolderModal: React.FC<{
  person: Person;
  memories: FamilyMemory[];
  dateFormat: AppDateFormat;
  privacyBlur: boolean;
  onClose: () => void;
  onAddMemoryForPerson: (personId: string) => void;
  onEditMemory: (mem: FamilyMemory) => void;
  onDeleteMemory: (id: string) => void;
}> = ({person, memories, dateFormat, privacyBlur, onClose, onAddMemoryForPerson, onEditMemory, onDeleteMemory}) => {
  const [colorFilter, setColorFilter] = useState<MemoryEmotionColor | 'ALL'>('ALL');
  const scoped = memories
    .filter((m) => m.personIds.includes(person.id))
    .filter((m) => colorFilter === 'ALL' || m.emotionColor === colorFilter)
    .sort((a, b) => (b.date || '').localeCompare(a.date || ''));

  return (
    <ExtraModalFrame
      title={`${person.fullName} · Memory Folder`}
      subtitle={`${scoped.length} memory record${scoped.length === 1 ? '' : 's'} tagged to this profile`}
      onClose={onClose}
      wide
    >
      <div className="space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div className="flex flex-wrap items-center gap-1 rounded-lg bg-[var(--rm-surface-alt)] p-1">
            <button
              type="button"
              onClick={() => setColorFilter('ALL')}
              className={`rounded-md px-2.5 py-1 text-xs font-medium cursor-pointer ${
                colorFilter === 'ALL' ? 'bg-[var(--rm-surface)] text-[var(--rm-ink)] shadow-sm' : 'text-[var(--rm-ink-muted)]'
              }`}
            >
              All
            </button>
            {[MemoryEmotionColor.NONE, MemoryEmotionColor.GREEN, MemoryEmotionColor.BLUE, MemoryEmotionColor.RED].map((c) => (
              <button
                key={c}
                type="button"
                onClick={() => setColorFilter(c)}
                className={`flex items-center gap-1.5 rounded-md px-2.5 py-1 text-xs font-medium cursor-pointer ${
                  colorFilter === c ? 'bg-[var(--rm-surface)] text-[var(--rm-ink)] shadow-sm' : 'text-[var(--rm-ink-muted)]'
                }`}
              >
                <span className="h-2 w-2 rounded-full" style={{backgroundColor: MEMORY_EMOTION_META[c].hex}} />
                {MEMORY_EMOTION_META[c].shortLabel}
              </button>
            ))}
          </div>
          <button
            type="button"
            onClick={() => onAddMemoryForPerson(person.id)}
            className="flex items-center gap-1.5 rounded-lg bg-[var(--rm-primary)] px-3 py-1.5 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer"
          >
            <Plus className="h-3.5 w-3.5" />
            Add Memory
          </button>
        </div>

        {scoped.length === 0 ? (
          <div className="rounded-lg border border-dashed border-[var(--rm-border)] p-8 text-center text-xs text-[var(--rm-ink-muted)]">
            No memories saved for this filter yet.
          </div>
        ) : (
          <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
            {scoped.map((m) => (
              <div key={m.id} className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/30 p-3.5">
                <div className="flex items-center justify-between gap-2 text-[11px]">
                  <span className="font-semibold" style={{color: MEMORY_EMOTION_META[m.emotionColor].hex}}>
                    {MEMORY_EMOTION_META[m.emotionColor].shortLabel} · {MEMORY_TYPE_LABELS[m.type]}
                  </span>
                  <div className="flex items-center gap-1">
                    <button type="button" onClick={() => onEditMemory(m)} className="rounded p-1 text-[var(--rm-ink-muted)] hover:text-[var(--rm-ink)] cursor-pointer" aria-label="Edit memory">
                      <Edit3 className="h-3.5 w-3.5" />
                    </button>
                    <button type="button" onClick={() => onDeleteMemory(m.id)} className="rounded p-1 text-[var(--rm-ink-muted)] hover:text-[var(--rm-error)] cursor-pointer" aria-label="Delete memory">
                      <Trash2 className="h-3.5 w-3.5" />
                    </button>
                  </div>
                </div>
                <h4 className="mt-1 font-semibold text-sm text-[var(--rm-ink)]">{m.title}</h4>
                <p className="mt-0.5 font-mono-num text-[11px] text-[var(--rm-ink-muted)]">
                  {formatDateByPreference(m.date, dateFormat)}
                </p>
                {m.story && (
                  <p className={`mt-2 text-xs leading-relaxed text-[var(--rm-ink-muted)] ${privacyBlur ? 'blur-[2px]' : ''}`}>
                    {m.story}
                  </p>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </ExtraModalFrame>
  );
};

/* 4. Detail Dialogs for Milestones, Memories, and Lending */
export const MilestoneDetailModal: React.FC<{
  milestone: {
    id: string;
    title: string;
    type: EventType;
    date: string;
    daysAway: number;
    yearsCount?: number;
    notes: string;
    source: 'EVENT' | 'DERIVED';
    rawEvent?: FamilyEvent;
  };
  persons: Person[];
  dateFormat: AppDateFormat;
  onClose: () => void;
  onSelectPerson: (personId: string) => void;
  onEdit?: (ev: FamilyEvent) => void;
  onDelete?: (id: string) => void;
}> = ({milestone, persons, dateFormat, onClose, onSelectPerson, onEdit, onDelete}) => {
  const linked = milestone.rawEvent
    ? persons.filter((p) => milestone.rawEvent!.personIds.includes(p.id))
    : [];

  return (
    <ExtraModalFrame
      title={milestone.title}
      subtitle={`${EVENT_TYPE_LABELS[milestone.type]} · ${milestone.source === 'DERIVED' ? 'Auto-derived milestone' : 'Saved event'}`}
      onClose={onClose}
    >
      <div className="space-y-4 text-sm">
        <div className="grid grid-cols-2 gap-3 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/40 p-3.5 text-xs">
          <div>
            <p className="text-[var(--rm-ink-muted)]">Date</p>
            <p className="mt-0.5 font-mono-num font-semibold text-[var(--rm-ink)]">
              {formatDateByPreference(milestone.date, dateFormat)}
            </p>
          </div>
          <div>
            <p className="text-[var(--rm-ink-muted)]">Countdown</p>
            <p className="mt-0.5 font-mono-num font-semibold text-[var(--rm-tertiary)]">
              {milestone.daysAway === 0 ? 'Today' : `${milestone.daysAway} days away`}
              {milestone.yearsCount ? ` · ${milestone.yearsCount} yrs` : ''}
            </p>
          </div>
        </div>
        {milestone.notes && (
          <p className="text-xs leading-relaxed text-[var(--rm-ink-muted)]">{milestone.notes}</p>
        )}
        {linked.length > 0 && (
          <div>
            <p className="mb-1.5 text-xs font-medium text-[var(--rm-ink-muted)]">Linked People</p>
            <div className="flex flex-wrap gap-1.5">
              {linked.map((p) => (
                <button
                  key={p.id}
                  type="button"
                  onClick={() => onSelectPerson(p.id)}
                  className="rounded-lg border border-[var(--rm-border)] px-2.5 py-1 text-xs font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
                >
                  {p.fullName}
                </button>
              ))}
            </div>
          </div>
        )}
        <div className="flex items-center justify-between gap-2 pt-2">
          {milestone.rawEvent && onDelete ? (
            <button
              type="button"
              onClick={() => onDelete(milestone.id)}
              className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-error)]/40 px-3 py-2 text-xs font-medium text-[var(--rm-error)] cursor-pointer"
            >
              <Trash2 className="h-3.5 w-3.5" />
              Delete
            </button>
          ) : (
            <span />
          )}
          <div className="flex items-center gap-2">
            <button type="button" onClick={onClose} className="rounded-lg border border-[var(--rm-border)] px-4 py-2 text-xs font-medium text-[var(--rm-ink)] cursor-pointer">
              Close
            </button>
            {milestone.rawEvent && onEdit && (
              <button
                type="button"
                onClick={() => onEdit(milestone.rawEvent!)}
                className="flex items-center gap-1.5 rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer"
              >
                <Edit3 className="h-3.5 w-3.5" />
                Edit
              </button>
            )}
          </div>
        </div>
      </div>
    </ExtraModalFrame>
  );
};

export const MemoryDetailModal: React.FC<{
  memory: FamilyMemory;
  persons: Person[];
  dateFormat: AppDateFormat;
  privacyBlur: boolean;
  onClose: () => void;
  onSelectPerson: (personId: string) => void;
  onEdit: (mem: FamilyMemory) => void;
  onDelete: (id: string) => void;
}> = ({memory, persons, dateFormat, privacyBlur, onClose, onSelectPerson, onEdit, onDelete}) => {
  const linked = persons.filter((p) => memory.personIds.includes(p.id));
  const meta = MEMORY_EMOTION_META[memory.emotionColor];

  return (
    <ExtraModalFrame
      title={memory.title}
      subtitle={`${MEMORY_TYPE_LABELS[memory.type]} · ${formatDateByPreference(memory.date, dateFormat)}`}
      onClose={onClose}
    >
      <div className="space-y-4">
        <div
          className="inline-flex items-center gap-2 rounded-lg px-3 py-1.5 text-xs font-semibold"
          style={{backgroundColor: meta.softBg, color: meta.hex}}
        >
          <span className="h-2.5 w-2.5 rounded-full" style={{backgroundColor: meta.hex}} />
          {meta.label}
        </div>
        {memory.story && (
          <p className={`whitespace-pre-line text-sm leading-relaxed text-[var(--rm-ink)] ${privacyBlur ? 'blur-[2px]' : ''}`}>
            {memory.story}
          </p>
        )}
        {linked.length > 0 && (
          <div>
            <p className="mb-1.5 text-xs font-medium text-[var(--rm-ink-muted)]">Tagged People</p>
            <div className="flex flex-wrap gap-1.5">
              {linked.map((p) => (
                <button
                  key={p.id}
                  type="button"
                  onClick={() => onSelectPerson(p.id)}
                  className="rounded-lg border border-[var(--rm-border)] px-2.5 py-1 text-xs font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
                >
                  {p.fullName}
                </button>
              ))}
            </div>
          </div>
        )}
        <div className="flex items-center justify-between gap-2 pt-2">
          <button
            type="button"
            onClick={() => onDelete(memory.id)}
            className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-error)]/40 px-3 py-2 text-xs font-medium text-[var(--rm-error)] cursor-pointer"
          >
            <Trash2 className="h-3.5 w-3.5" />
            Delete
          </button>
          <div className="flex items-center gap-2">
            <button type="button" onClick={onClose} className="rounded-lg border border-[var(--rm-border)] px-4 py-2 text-xs font-medium text-[var(--rm-ink)] cursor-pointer">
              Close
            </button>
            <button
              type="button"
              onClick={() => onEdit(memory)}
              className="flex items-center gap-1.5 rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer"
            >
              <Edit3 className="h-3.5 w-3.5" />
              Edit
            </button>
          </div>
        </div>
      </div>
    </ExtraModalFrame>
  );
};

export const LendingDetailModal: React.FC<{
  record: LendingRecord;
  person?: Person;
  dateFormat: AppDateFormat;
  onClose: () => void;
  onSelectPerson: (personId: string) => void;
  onToggleSettled: (id: string) => void;
  onEdit: (rec: LendingRecord) => void;
  onDelete: (id: string) => void;
}> = ({record, person, dateFormat, onClose, onSelectPerson, onToggleSettled, onEdit, onDelete}) => {
  const dir = LENDING_DIRECTION_LABELS[record.direction];
  return (
    <ExtraModalFrame
      title={record.title}
      subtitle={`${dir.label} · ${record.settled ? 'Returned / Settled' : 'Open'}`}
      onClose={onClose}
    >
      <div className="space-y-4 text-xs">
        <div className="grid grid-cols-2 gap-3 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/40 p-3.5">
          <div>
            <p className="text-[var(--rm-ink-muted)]">{dir.prep}</p>
            {person ? (
              <button type="button" onClick={() => onSelectPerson(person.id)} className="mt-0.5 font-semibold text-[var(--rm-primary)] hover:underline cursor-pointer">
                {person.fullName}
              </button>
            ) : (
              <p className="mt-0.5 font-semibold text-[var(--rm-ink)]">Unknown</p>
            )}
          </div>
          <div>
            <p className="text-[var(--rm-ink-muted)]">{record.itemKind === 'MONEY' ? 'Amount' : 'Type'}</p>
            <p className="mt-0.5 font-mono-num font-semibold text-[var(--rm-ink)]">
              {record.itemKind === 'MONEY' ? `$${record.amount.toLocaleString()}` : 'Physical Item'}
            </p>
          </div>
          <div>
            <p className="text-[var(--rm-ink-muted)]">{dir.dateLabel}</p>
            <p className="mt-0.5 font-mono-num font-medium text-[var(--rm-ink)]">
              {formatDateByPreference(record.date, dateFormat)}
            </p>
          </div>
          <div>
            <p className="text-[var(--rm-ink-muted)]">Returning Date</p>
            <p className="mt-0.5 font-mono-num font-medium text-[var(--rm-ink)]">
              {record.dueDate ? formatDateByPreference(record.dueDate, dateFormat) : 'Not set'}
            </p>
          </div>
        </div>
        {record.notes && (
          <p className="text-xs leading-relaxed text-[var(--rm-ink-muted)]">{record.notes}</p>
        )}
        <div className="flex flex-wrap items-center justify-between gap-2 pt-2">
          <button
            type="button"
            onClick={() => onDelete(record.id)}
            className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-error)]/40 px-3 py-2 font-medium text-[var(--rm-error)] cursor-pointer"
          >
            <Trash2 className="h-3.5 w-3.5" />
            Delete
          </button>
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => onToggleSettled(record.id)}
              className="flex items-center gap-1.5 rounded-lg border border-[var(--rm-border)] px-3 py-2 font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
            >
              {record.settled ? <RotateCcw className="h-3.5 w-3.5" /> : <CheckCircle2 className="h-3.5 w-3.5" />}
              {record.settled ? 'Mark Open' : 'Mark Returned'}
            </button>
            <button
              type="button"
              onClick={() => onEdit(record)}
              className="flex items-center gap-1.5 rounded-lg bg-[var(--rm-primary)] px-4 py-2 font-semibold text-[var(--rm-on-primary)] cursor-pointer"
            >
              <Edit3 className="h-3.5 w-3.5" />
              Edit
            </button>
          </div>
        </div>
      </div>
    </ExtraModalFrame>
  );
};
