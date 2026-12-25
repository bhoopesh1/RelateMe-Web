import React, {useEffect, useMemo, useState} from 'react';
import {AlertTriangle, Lock, X} from 'lucide-react';
import {
  BIOLOGICAL_STATUS_LABELS,
  EDGE_COLORS,
  EDGE_LINE_STYLES,
  EVENT_TYPE_LABELS,
  MEMORY_EMOTION_META,
  MEMORY_TYPE_LABELS,
  PARTNERSHIP_STATUS_LABELS,
  RELATIONSHIP_TYPE_LABELS,
} from '../data/themes';
import {autoFillCountryFromState, formatAgeDisplay} from '../domain/androidHelpers';
import {parseRelativeSentence} from '../domain/kinshipEngine';
import {
  BiologicalStatus,
  BirthOrder,
  CustomRelationTemplate,
  EdgeColorToken,
  EdgeLineStyle,
  EventType,
  FamilyEvent,
  FamilyMemory,
  FamilyTree,
  Gender,
  LendingDirection,
  LendingRecord,
  MemoryEmotionColor,
  MemoryType,
  PartnershipStatus,
  Person,
  PersonPrivateContact,
  Relationship,
  RelationshipType,
  SyncDiffItem,
} from '../types/models';

const ModalFrame: React.FC<{title: string; subtitle?: string; onClose: () => void; wide?: boolean; children: React.ReactNode}> = ({
  title,
  subtitle,
  onClose,
  wide = false,
  children,
}) => (
  <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4" onClick={onClose}>
    <div
      className={`max-h-[90vh] w-full overflow-y-auto rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-6 shadow-2xl ${
        wide ? 'max-w-2xl' : 'max-w-lg'
      }`}
      onClick={(e) => e.stopPropagation()}
    >
      <div className="mb-5 flex items-start justify-between gap-4 border-b border-[var(--rm-border)] pb-3">
        <div>
          <h2 className="text-xl font-bold text-[var(--rm-ink)]">{title}</h2>
          {subtitle && <p className="mt-0.5 text-xs text-[var(--rm-ink-muted)]">{subtitle}</p>}
        </div>
        <button
          type="button"
          onClick={onClose}
          className="rounded-md p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] hover:text-[var(--rm-ink)] cursor-pointer"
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

/* 1. Add / Edit Person Modal */
export const AddEditPersonModal: React.FC<{
  editing: Person | null;
  existingContact?: PersonPrivateContact;
  persons: Person[];
  onClose: () => void;
  initialQuickLink?: {targetId: string; role: 'CHILD_OF' | 'PARENT_OF' | 'PARTNER' | 'SIBLING'};
  onSave: (
    personData: Omit<Person, 'id' | 'spaceId' | 'updatedAt'>,
    contactData: {phone: string; email: string; privateNotes: string},
    existingId?: string,
    quickLink?: {targetId: string; type: RelationshipType; aIsParent: boolean},
  ) => void;
}> = ({editing, existingContact, persons, initialQuickLink, onClose, onSave}) => {
  const [fullName, setFullName] = useState(editing?.fullName || '');
  const [nickname, setNickname] = useState(editing?.nickname || '');
  const [gender, setGender] = useState<Gender>(editing?.gender || Gender.UNKNOWN);
  const [birthOrder, setBirthOrder] = useState<BirthOrder>(editing?.birthOrder || BirthOrder.UNKNOWN);
  const [living, setLiving] = useState(editing?.living ?? true);
  const [birthDate, setBirthDate] = useState(editing?.birthDate || '');
  const [deathDate, setDeathDate] = useState(editing?.deathDate || '');
  const [manualAge, setManualAge] = useState(
    typeof editing?.age === 'number' && Number.isFinite(editing.age) ? String(editing.age) : '',
  );
  const [occupation, setOccupation] = useState(editing?.occupation || '');
  const [district, setDistrict] = useState(editing?.district || '');
  const [place, setPlace] = useState(editing?.place || '');
  const [city, setCity] = useState(editing?.city || '');
  const [state, setState] = useState(editing?.state || '');
  const [country, setCountry] = useState(editing?.country || '');
  const [notes, setNotes] = useState(editing?.notes || '');
  const [phone, setPhone] = useState(existingContact?.phone || '');
  const [email, setEmail] = useState(existingContact?.email || '');
  const [privateNotes, setPrivateNotes] = useState(existingContact?.privateNotes || '');
  const [linkTargetId, setLinkTargetId] = useState(initialQuickLink?.targetId || '');
  const [linkRole, setLinkRole] = useState<'CHILD_OF' | 'PARENT_OF' | 'PARTNER' | 'SIBLING'>(
    initialQuickLink?.role || 'CHILD_OF',
  );

  const parsedAge = manualAge.trim() === '' ? null : Math.max(0, Math.min(130, Math.round(Number(manualAge))));
  const agePreview = formatAgeDisplay(birthDate, living ? '' : deathDate, Number.isFinite(parsedAge) ? parsedAge : null);

  const handleStateChange = (nextState: string) => {
    setState(nextState);
    setCountry((prev) => autoFillCountryFromState(nextState, prev));
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!fullName.trim()) return;
    const quickLink =
      !editing && linkTargetId
        ? linkRole === 'CHILD_OF'
          ? {targetId: linkTargetId, type: RelationshipType.PARENT_CHILD, aIsParent: false}
          : linkRole === 'PARENT_OF'
            ? {targetId: linkTargetId, type: RelationshipType.PARENT_CHILD, aIsParent: true}
            : linkRole === 'PARTNER'
              ? {targetId: linkTargetId, type: RelationshipType.PARTNERSHIP, aIsParent: true}
              : {targetId: linkTargetId, type: RelationshipType.SIBLING_FALLBACK, aIsParent: true}
        : undefined;

    const autoCountry = autoFillCountryFromState(state, country).trim();

    onSave(
      {
        fullName: fullName.trim(),
        nickname: nickname.trim(),
        gender,
        birthDate,
        deathDate: living ? '' : deathDate,
        age: Number.isFinite(parsedAge) ? parsedAge : null,
        birthOrder,
        living,
        photoUri: editing?.photoUri || '',
        city: city.trim(),
        district: district.trim(),
        place: place.trim(),
        state: state.trim(),
        country: autoCountry,
        occupation: occupation.trim(),
        languagesSpoken: editing?.languagesSpoken || ['en'],
        notes: notes.trim(),
        isFavorite: editing?.isFavorite ?? false,
      },
      {phone: phone.trim(), email: email.trim(), privateNotes: privateNotes.trim()},
      editing?.id,
      quickLink,
    );
  };

  return (
    <ModalFrame
      title={editing ? 'Edit Person' : 'Add Person'}
      subtitle="Core profile, vital status, and optional private contact info"
      onClose={onClose}
      wide
    >
      <form onSubmit={handleSubmit} className="space-y-4">
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div>
            <label className={labelCls}>Full Name *</label>
            <input required value={fullName} onChange={(e) => setFullName(e.target.value)} className={fieldCls} placeholder="e.g., Priya Nair" />
          </div>
          <div>
            <label className={labelCls}>Nickname / Calling Name</label>
            <input value={nickname} onChange={(e) => setNickname(e.target.value)} className={fieldCls} placeholder="e.g., Priya" />
          </div>
          <div>
            <label className={labelCls}>Gender</label>
            <select value={gender} onChange={(e) => setGender(e.target.value as Gender)} className={fieldCls}>
              <option value={Gender.UNKNOWN}>Unspecified</option>
              <option value={Gender.FEMALE}>Female</option>
              <option value={Gender.MALE}>Male</option>
              <option value={Gender.NON_BINARY}>Non-binary</option>
              <option value={Gender.OTHER}>Other</option>
            </select>
          </div>
          <div>
            <label className={labelCls}>Birth Order</label>
            <select value={birthOrder} onChange={(e) => setBirthOrder(e.target.value as BirthOrder)} className={fieldCls}>
              <option value={BirthOrder.UNKNOWN}>Unspecified</option>
              <option value={BirthOrder.ELDER}>Elder</option>
              <option value={BirthOrder.MIDDLE}>Middle</option>
              <option value={BirthOrder.YOUNGER}>Younger</option>
              <option value={BirthOrder.ONLY}>Only Child</option>
            </select>
          </div>
          <div>
            <label className={labelCls}>Birth Date</label>
            <input type="date" value={birthDate} onChange={(e) => setBirthDate(e.target.value)} className={fieldCls} />
          </div>
          <div>
            <label className={labelCls}>
              Manual Age (if DOB unknown){agePreview ? ` · Shows ${agePreview}` : ''}
            </label>
            <input
              type="number"
              min="0"
              max="130"
              value={manualAge}
              onChange={(e) => setManualAge(e.target.value)}
              className={fieldCls}
              placeholder="e.g., 53 (displays 52-54)"
            />
          </div>
          <div className="flex flex-col justify-end">
            <label className="flex items-center gap-2 rounded-lg border border-[var(--rm-border)] px-3 py-2 text-xs font-medium text-[var(--rm-ink)] cursor-pointer">
              <input type="checkbox" checked={living} onChange={(e) => setLiving(e.target.checked)} className="accent-[var(--rm-primary)]" />
              Currently Living
            </label>
          </div>
          {!living && (
            <div>
              <label className={labelCls}>Remembrance / Passing Date</label>
              <input type="date" value={deathDate} onChange={(e) => setDeathDate(e.target.value)} className={fieldCls} />
            </div>
          )}
          <div>
            <label className={labelCls}>Occupation</label>
            <input value={occupation} onChange={(e) => setOccupation(e.target.value)} className={fieldCls} placeholder="e.g., Architect" />
          </div>
          <div>
            <label className={labelCls}>Native Place / Village</label>
            <input value={place} onChange={(e) => setPlace(e.target.value)} className={fieldCls} placeholder="e.g., Karaikudi" />
          </div>
          <div>
            <label className={labelCls}>City / Town</label>
            <input value={city} onChange={(e) => setCity(e.target.value)} className={fieldCls} placeholder="e.g., Chennai" />
          </div>
          <div>
            <label className={labelCls}>District</label>
            <input value={district} onChange={(e) => setDistrict(e.target.value)} className={fieldCls} placeholder="e.g., Madurai" />
          </div>
          <div>
            <label className={labelCls}>State / UT</label>
            <input
              value={state}
              onChange={(e) => handleStateChange(e.target.value)}
              onBlur={(e) => setCountry((prev) => autoFillCountryFromState(e.target.value, prev))}
              className={fieldCls}
              placeholder="e.g., Tamil Nadu (auto-fills India)"
            />
          </div>
          <div>
            <label className={labelCls}>Country</label>
            <input value={country} onChange={(e) => setCountry(e.target.value)} className={fieldCls} placeholder="e.g., India" />
          </div>
        </div>

        {!editing && persons.length > 0 && (
          <div className="grid grid-cols-1 gap-3 border-t border-[var(--rm-border)] pt-3 sm:grid-cols-2">
            <div>
              <label className={labelCls}>Quick Link to Existing Person (optional)</label>
              <select value={linkTargetId} onChange={(e) => setLinkTargetId(e.target.value)} className={fieldCls}>
                <option value="">Don’t link yet</option>
                {persons.map((p) => (
                  <option key={p.id} value={p.id}>{p.fullName}</option>
                ))}
              </select>
            </div>
            {linkTargetId && (
              <div>
                <label className={labelCls}>This new person is their...</label>
                <select value={linkRole} onChange={(e) => setLinkRole(e.target.value as typeof linkRole)} className={fieldCls}>
                  <option value="CHILD_OF">Child</option>
                  <option value="PARENT_OF">Parent</option>
                  <option value="PARTNER">Spouse / Partner</option>
                  <option value="SIBLING">Sibling</option>
                </select>
              </div>
            )}
          </div>
        )}

        <div>
          <label className={labelCls}>Notes</label>
          <textarea rows={2} value={notes} onChange={(e) => setNotes(e.target.value)} className={fieldCls} placeholder="Short bio or stories..." />
        </div>

        <div className="grid grid-cols-1 gap-3 border-t border-[var(--rm-border)] pt-3 sm:grid-cols-2">
          <div>
            <label className={labelCls}>Phone (Private Contact)</label>
            <input value={phone} onChange={(e) => setPhone(e.target.value)} className={fieldCls} placeholder="+1 555 0100" />
          </div>
          <div>
            <label className={labelCls}>Email (Private Contact)</label>
            <input type="email" value={email} onChange={(e) => setEmail(e.target.value)} className={fieldCls} placeholder="name@example.com" />
          </div>
          <div className="sm:col-span-2">
            <label className={labelCls}>Private Notes</label>
            <input value={privateNotes} onChange={(e) => setPrivateNotes(e.target.value)} className={fieldCls} />
          </div>
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <button type="button" onClick={onClose} className="rounded-lg border border-[var(--rm-border)] px-4 py-2 text-xs font-medium text-[var(--rm-ink)] cursor-pointer">Cancel</button>
          <button type="submit" className="rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer">
            {editing ? 'Save Changes' : 'Add Person'}
          </button>
        </div>
      </form>
    </ModalFrame>
  );
};

/* 2. Link / Custom Relationship Builder Modal */
export const LinkRelationModal: React.FC<{
  persons: Person[];
  customTemplates?: CustomRelationTemplate[];
  initialPersonAId?: string;
  onClose: () => void;
  onCreate: (rel: Omit<Relationship, 'id' | 'spaceId' | 'updatedAt'>) => void;
}> = ({persons, customTemplates = [], initialPersonAId, onClose, onCreate}) => {
  const [personAId, setPersonAId] = useState(initialPersonAId || persons[0]?.id || '');
  const [personBId, setPersonBId] = useState(persons.find((p) => p.id !== (initialPersonAId || persons[0]?.id))?.id || '');
  const [type, setType] = useState<RelationshipType>(RelationshipType.PARENT_CHILD);
  const [bio, setBio] = useState<BiologicalStatus>(BiologicalStatus.BIOLOGICAL);
  const [partStatus, setPartStatus] = useState<PartnershipStatus>(PartnershipStatus.MARRIED);
  const [startDate, setStartDate] = useState('');
  const [fwd, setFwd] = useState('');
  const [inv, setInv] = useState('');
  const [category, setCategory] = useState('Custom');
  const [symmetric, setSymmetric] = useState(true);
  const [colorToken, setColorToken] = useState<EdgeColorToken | ''>('');
  const [lineStyle, setLineStyle] = useState<EdgeLineStyle | ''>('');
  const [notes, setNotes] = useState('');

  const applyTemplate = (tplId: string) => {
    const tpl = customTemplates.find((t) => t.id === tplId);
    if (!tpl) return;
    setType(RelationshipType.CUSTOM);
    setBio(BiologicalStatus.SOCIAL);
    setFwd(tpl.forwardLabel);
    setInv(tpl.inverseLabel);
    setCategory(tpl.category);
    setSymmetric(tpl.symmetric);
    setColorToken(tpl.colorToken);
    setLineStyle(tpl.lineStyle);
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!personAId || !personBId || personAId === personBId) return;
    onCreate({
      personAId,
      personBId,
      type,
      biologicalStatus: type === RelationshipType.CUSTOM ? BiologicalStatus.SOCIAL : bio,
      partnershipStatus: type === RelationshipType.PARTNERSHIP ? partStatus : PartnershipStatus.NONE,
      startDate,
      endDate: '',
      customForwardLabel: type === RelationshipType.CUSTOM ? fwd.trim() || 'Connection' : '',
      customInverseLabel: type === RelationshipType.CUSTOM ? (symmetric ? fwd.trim() : inv.trim()) || 'Connection' : '',
      symmetric: type === RelationshipType.PARTNERSHIP || type === RelationshipType.SIBLING_FALLBACK || symmetric,
      customCategory: type === RelationshipType.CUSTOM ? category.trim() || 'Custom' : '',
      colorToken: colorToken || undefined,
      lineStyle: lineStyle || undefined,
      notes: notes.trim(),
    });
  };

  return (
    <ModalFrame title="Link Relationship" subtitle="Standard kinship links or custom connections with custom edge styles" onClose={onClose}>
      <form onSubmit={handleSubmit} className="space-y-4">
        {customTemplates.length > 0 && (
          <div>
            <label className={labelCls}>Apply Saved Connection Form (optional)</label>
            <select defaultValue="" onChange={(e) => applyTemplate(e.target.value)} className={fieldCls}>
              <option value="">Choose a custom form template...</option>
              {customTemplates.map((tpl) => (
                <option key={tpl.id} value={tpl.id}>
                  {tpl.name} ({tpl.forwardLabel}{tpl.symmetric ? '' : ` / ${tpl.inverseLabel}`})
                </option>
              ))}
            </select>
          </div>
        )}
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div>
            <label className={labelCls}>Person A (Parent / Source)</label>
            <select value={personAId} onChange={(e) => setPersonAId(e.target.value)} className={fieldCls}>
              {persons.map((p) => <option key={p.id} value={p.id}>{p.fullName}</option>)}
            </select>
          </div>
          <div>
            <label className={labelCls}>Person B (Child / Target)</label>
            <select value={personBId} onChange={(e) => setPersonBId(e.target.value)} className={fieldCls}>
              {persons.map((p) => <option key={p.id} value={p.id}>{p.fullName}</option>)}
            </select>
          </div>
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
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className={labelCls}>Status</label>
              <select value={partStatus} onChange={(e) => setPartStatus(e.target.value as PartnershipStatus)} className={fieldCls}>
                {Object.entries(PARTNERSHIP_STATUS_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
              </select>
            </div>
            <div>
              <label className={labelCls}>Wedding / Start Date</label>
              <input type="date" value={startDate} onChange={(e) => setStartDate(e.target.value)} className={fieldCls} />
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
            <label className="flex items-center gap-2 text-xs text-[var(--rm-ink)] cursor-pointer">
              <input type="checkbox" checked={symmetric} onChange={(e) => setSymmetric(e.target.checked)} className="accent-[var(--rm-primary)]" />
              Symmetric label both ways
            </label>
          </div>
        )}

        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className={labelCls}>Override Line Color</label>
            <select value={colorToken} onChange={(e) => setColorToken(e.target.value as EdgeColorToken | '')} className={fieldCls}>
              <option value="">Default from theme</option>
              {Object.entries(EDGE_COLORS).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
            </select>
          </div>
          <div>
            <label className={labelCls}>Override Line Style</label>
            <select value={lineStyle} onChange={(e) => setLineStyle(e.target.value as EdgeLineStyle | '')} className={fieldCls}>
              <option value="">Default from theme</option>
              {Object.entries(EDGE_LINE_STYLES).map(([k, v]) => <option key={k} value={k}>{v.label}</option>)}
            </select>
          </div>
        </div>

        <div>
          <label className={labelCls}>Notes</label>
          <input value={notes} onChange={(e) => setNotes(e.target.value)} className={fieldCls} placeholder="Optional context" />
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <button type="button" onClick={onClose} className="rounded-lg border border-[var(--rm-border)] px-4 py-2 text-xs font-medium text-[var(--rm-ink)] cursor-pointer">Cancel</button>
          <button type="submit" disabled={personAId === personBId} className="rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] disabled:opacity-45 cursor-pointer">
            Create Link
          </button>
        </div>
      </form>
    </ModalFrame>
  );
};

/* 3. Guided Natural-Language Relationship Parser Modal */
export const DescribeRelationModal: React.FC<{
  selfPersonName: string;
  onClose: () => void;
  onCommit: (relativeName: string, parsed: ReturnType<typeof parseRelativeSentence>) => void;
}> = ({selfPersonName, onClose, onCommit}) => {
  const [sentence, setSentence] = useState("my mother's younger sister");
  const [name, setName] = useState('');
  const parsed = parseRelativeSentence(sentence);

  return (
    <ModalFrame
      title="Describe a Relative"
      subtitle="Safely parses allowlisted kinship terms (max 8 hops) into structured links"
      onClose={onClose}
    >
      <div className="space-y-4">
        <div>
          <label className={labelCls}>Relationship Description (relative to {selfPersonName})</label>
          <input
            value={sentence}
            onChange={(e) => setSentence(e.target.value)}
            className={fieldCls}
            placeholder="e.g., my father's elder brother's daughter"
          />
        </div>

        <div className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] p-3.5 text-xs">
          <p className="font-medium text-[var(--rm-ink-muted)]">Parsed Chain Preview</p>
          <p className="mt-1 text-sm font-semibold text-[var(--rm-ink)]">{parsed.summary}</p>
          <p className="mt-1 text-[11px] text-[var(--rm-ink-muted)]">
            {parsed.steps.length} validated step{parsed.steps.length === 1 ? '' : 's'}
          </p>
        </div>

        <div>
          <label className={labelCls}>Name of the Person to Add</label>
          <input
            value={name}
            onChange={(e) => setName(e.target.value)}
            className={fieldCls}
            placeholder="e.g., Savitri Aunt"
          />
        </div>

        <div className="flex justify-end gap-2 pt-2">
          <button type="button" onClick={onClose} className="rounded-lg border border-[var(--rm-border)] px-4 py-2 text-xs font-medium text-[var(--rm-ink)] cursor-pointer">Cancel</button>
          <button
            type="button"
            disabled={!name.trim() || parsed.steps.length === 0}
            onClick={() => onCommit(name.trim(), parsed)}
            className="rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] disabled:opacity-45 cursor-pointer"
          >
            Add Person & Chain
          </button>
        </div>
      </div>
    </ModalFrame>
  );
};

/* 4. Add / Edit Event Modal */
export const AddEventModal: React.FC<{
  persons: Person[];
  editing?: FamilyEvent | null;
  onClose: () => void;
  onSave: (ev: Omit<FamilyEvent, 'id' | 'spaceId' | 'updatedAt'>, existingId?: string) => void;
}> = ({persons, editing, onClose, onSave}) => {
  const [title, setTitle] = useState(editing?.title || '');
  const [type, setType] = useState<EventType>(editing?.type || EventType.FAMILY_FUNCTION);
  const [date, setDate] = useState(editing?.date || new Date().toISOString().slice(0, 10));
  const [personId, setPersonId] = useState(editing?.personIds[0] || '');
  const [recurring, setRecurring] = useState(editing?.recurringYearly ?? true);
  const [notes, setNotes] = useState(editing?.notes || '');

  return (
    <ModalFrame title={editing ? 'Edit Milestone Event' : 'Add Milestone Event'} onClose={onClose}>
      <form
        className="space-y-4"
        onSubmit={(e) => {
          e.preventDefault();
          if (!title.trim()) return;
          const restIds = editing ? editing.personIds.slice(1) : [];
          onSave(
            {
              title: title.trim(),
              type,
              date,
              personIds: personId ? [personId, ...restIds.filter((id) => id !== personId)] : restIds,
              notes: notes.trim(),
              recurringYearly: recurring,
            },
            editing?.id,
          );
        }}
      >
        <div>
          <label className={labelCls}>Title *</label>
          <input required value={title} onChange={(e) => setTitle(e.target.value)} className={fieldCls} placeholder="e.g., Summer Reunion" />
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className={labelCls}>Event Type</label>
            <select value={type} onChange={(e) => setType(e.target.value as EventType)} className={fieldCls}>
              {Object.entries(EVENT_TYPE_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </select>
          </div>
          <div>
            <label className={labelCls}>Date</label>
            <input required type="date" value={date} onChange={(e) => setDate(e.target.value)} className={fieldCls} />
          </div>
        </div>
        <div>
          <label className={labelCls}>Linked Person (optional)</label>
          <select value={personId} onChange={(e) => setPersonId(e.target.value)} className={fieldCls}>
            <option value="">General event</option>
            {persons.map((p) => <option key={p.id} value={p.id}>{p.fullName}</option>)}
          </select>
        </div>
        <label className="flex items-center gap-2 text-xs text-[var(--rm-ink)] cursor-pointer">
          <input type="checkbox" checked={recurring} onChange={(e) => setRecurring(e.target.checked)} className="accent-[var(--rm-primary)]" />
          Repeats every year
        </label>
        <div>
          <label className={labelCls}>Notes</label>
          <textarea rows={2} value={notes} onChange={(e) => setNotes(e.target.value)} className={fieldCls} />
        </div>
        <div className="flex justify-end gap-2 pt-2">
          <button type="button" onClick={onClose} className="rounded-lg border border-[var(--rm-border)] px-4 py-2 text-xs font-medium text-[var(--rm-ink)] cursor-pointer">Cancel</button>
          <button type="submit" className="rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer">
            {editing ? 'Save Changes' : 'Save Event'}
          </button>
        </div>
      </form>
    </ModalFrame>
  );
};

/* 5. Add / Edit Memory Modal */
export const AddMemoryModal: React.FC<{
  persons: Person[];
  editing?: FamilyMemory | null;
  defaultPersonId?: string;
  onClose: () => void;
  onSave: (mem: Omit<FamilyMemory, 'id' | 'spaceId' | 'updatedAt'>, existingId?: string) => void;
}> = ({persons, editing, defaultPersonId, onClose, onSave}) => {
  const [title, setTitle] = useState(editing?.title || '');
  const [type, setType] = useState<MemoryType>(editing?.type || MemoryType.STORY);
  const [emotion, setEmotion] = useState<MemoryEmotionColor>(editing?.emotionColor || MemoryEmotionColor.NONE);
  const [date, setDate] = useState(editing?.date || new Date().toISOString().slice(0, 10));
  const [selectedPersonId, setSelectedPersonId] = useState(editing?.personIds[0] || defaultPersonId || '');
  const [story, setStory] = useState(editing?.story || '');

  return (
    <ModalFrame
      title={editing ? 'Edit Memory' : 'Add Memory'}
      subtitle="Tag with an emotion color to organize inside Memory Folders"
      onClose={onClose}
    >
      <form
        className="space-y-4"
        onSubmit={(e) => {
          e.preventDefault();
          if (!title.trim()) return;
          const restIds = editing ? editing.personIds.slice(1) : [];
          onSave(
            {
              title: title.trim(),
              type,
              emotionColor: emotion,
              date,
              personIds: selectedPersonId
                ? [selectedPersonId, ...restIds.filter((id) => id !== selectedPersonId)]
                : restIds,
              story: story.trim(),
              mediaUri: editing?.mediaUri || '',
            },
            editing?.id,
          );
        }}
      >
        <div>
          <label className={labelCls}>Title *</label>
          <input required value={title} onChange={(e) => setTitle(e.target.value)} className={fieldCls} placeholder="e.g., Sunday morning stories" />
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className={labelCls}>Memory Type</label>
            <select value={type} onChange={(e) => setType(e.target.value as MemoryType)} className={fieldCls}>
              {Object.entries(MEMORY_TYPE_LABELS).map(([k, v]) => <option key={k} value={k}>{v}</option>)}
            </select>
          </div>
          <div>
            <label className={labelCls}>Date</label>
            <input type="date" value={date} onChange={(e) => setDate(e.target.value)} className={fieldCls} />
          </div>
        </div>
        <div>
          <label className={labelCls}>Emotion Folder Color</label>
          <div className="grid grid-cols-2 gap-2 sm:grid-cols-4">
            {Object.values(MemoryEmotionColor).map((c) => (
              <button
                key={c}
                type="button"
                onClick={() => setEmotion(c)}
                className={`flex items-center gap-1.5 rounded-lg border px-2.5 py-2 text-xs font-medium cursor-pointer ${
                  emotion === c ? 'border-[var(--rm-primary)] bg-[var(--rm-surface-alt)]' : 'border-[var(--rm-border)]'
                }`}
              >
                <span className="h-2.5 w-2.5 rounded-full" style={{backgroundColor: MEMORY_EMOTION_META[c].hex}} />
                {MEMORY_EMOTION_META[c].shortLabel}
              </button>
            ))}
          </div>
        </div>
        <div>
          <label className={labelCls}>Linked Person</label>
          <select value={selectedPersonId} onChange={(e) => setSelectedPersonId(e.target.value)} className={fieldCls}>
            <option value="">General family memory</option>
            {persons.map((p) => <option key={p.id} value={p.id}>{p.fullName}</option>)}
          </select>
        </div>
        <div>
          <label className={labelCls}>Story / Reflection</label>
          <textarea rows={3} value={story} onChange={(e) => setStory(e.target.value)} className={fieldCls} placeholder="Preserve the details..." />
        </div>
        <div className="flex justify-end gap-2 pt-2">
          <button type="button" onClick={onClose} className="rounded-lg border border-[var(--rm-border)] px-4 py-2 text-xs font-medium text-[var(--rm-ink)] cursor-pointer">Cancel</button>
          <button type="submit" className="rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer">
            {editing ? 'Save Changes' : 'Save Memory'}
          </button>
        </div>
      </form>
    </ModalFrame>
  );
};

/* 6. Add / Edit Lending Record Modal */
export const AddLendingModal: React.FC<{
  persons: Person[];
  editing?: LendingRecord | null;
  defaultPersonId?: string;
  onClose: () => void;
  onQuickCreatePerson?: (name: string) => string;
  onSave: (rec: Omit<LendingRecord, 'id' | 'spaceId' | 'updatedAt'>, existingId?: string) => void;
}> = ({persons, editing, defaultPersonId, onClose, onQuickCreatePerson, onSave}) => {
  const [title, setTitle] = useState(editing?.title || '');
  const [personId, setPersonId] = useState(editing?.personId || defaultPersonId || persons[0]?.id || '');
  const [showQuickAdd, setShowQuickAdd] = useState(false);
  const [quickName, setQuickName] = useState('');
  const [direction, setDirection] = useState<LendingDirection>(editing?.direction || LendingDirection.LENT);
  const [itemKind, setItemKind] = useState<'MONEY' | 'ITEM'>(editing?.itemKind || 'MONEY');
  const [amount, setAmount] = useState(editing?.amount ? String(editing.amount) : '');
  const [date, setDate] = useState(editing?.date || new Date().toISOString().slice(0, 10));
  const [dueDate, setDueDate] = useState(editing?.dueDate || '');
  const [notes, setNotes] = useState(editing?.notes || '');

  const handleQuickAdd = () => {
    const trimmed = quickName.trim();
    if (!trimmed || !onQuickCreatePerson) return;
    const createdId = onQuickCreatePerson(trimmed);
    if (createdId) setPersonId(createdId);
    setQuickName('');
    setShowQuickAdd(false);
  };

  return (
    <ModalFrame title={editing ? 'Edit Lending Record' : 'Add Lending Record'} onClose={onClose}>
      <form
        className="space-y-4"
        onSubmit={(e) => {
          e.preventDefault();
          if (!title.trim() || !personId) return;
          onSave(
            {
              title: title.trim(),
              personId,
              direction,
              itemKind,
              amount: itemKind === 'MONEY' ? Math.max(0, Number(amount) || 0) : 0,
              currency: editing?.currency || 'INR',
              date,
              dueDate,
              settled: editing?.settled ?? false,
              settledDate: editing?.settledDate || '',
              notes: notes.trim(),
            },
            editing?.id,
          );
        }}
      >
        <div>
          <label className={labelCls}>Description *</label>
          <input required value={title} onChange={(e) => setTitle(e.target.value)} className={fieldCls} placeholder="e.g., Camera lens, pen, bag, or travel advance" />
        </div>
        <div className="grid grid-cols-2 gap-3">
          <div>
            <label className={labelCls}>Direction</label>
            <select value={direction} onChange={(e) => setDirection(e.target.value as LendingDirection)} className={fieldCls}>
              <option value={LendingDirection.LENT}>Lent (Given)</option>
              <option value={LendingDirection.BORROWED}>Borrowed (Taken)</option>
            </select>
          </div>
          <div>
            <div className="mb-1 flex items-center justify-between">
              <label className="text-xs font-medium text-[var(--rm-ink-muted)]">Person</label>
              {onQuickCreatePerson && (
                <button
                  type="button"
                  onClick={() => setShowQuickAdd((v) => !v)}
                  className="text-[11px] font-medium text-[var(--rm-primary)] hover:underline cursor-pointer"
                >
                  {showQuickAdd ? 'Cancel' : '+ Quick Add'}
                </button>
              )}
            </div>
            {showQuickAdd ? (
              <div className="flex gap-1.5">
                <input
                  value={quickName}
                  onChange={(e) => setQuickName(e.target.value)}
                  placeholder="New name"
                  className="min-w-0 flex-1 rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-2.5 py-2 text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
                />
                <button
                  type="button"
                  onClick={handleQuickAdd}
                  className="shrink-0 rounded-lg bg-[var(--rm-primary)] px-2.5 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer"
                >
                  Add
                </button>
              </div>
            ) : (
              <select value={personId} onChange={(e) => setPersonId(e.target.value)} className={fieldCls}>
                {persons.map((p) => <option key={p.id} value={p.id}>{p.fullName}</option>)}
              </select>
            )}
          </div>
          <div>
            <label className={labelCls}>Kind</label>
            <select value={itemKind} onChange={(e) => setItemKind(e.target.value as 'MONEY' | 'ITEM')} className={fieldCls}>
              <option value="MONEY">Money</option>
              <option value="ITEM">Physical Item</option>
            </select>
          </div>
          {itemKind === 'MONEY' && (
            <div>
              <label className={labelCls}>Amount ($)</label>
              <input type="number" min="0" step="any" value={amount} onChange={(e) => setAmount(e.target.value)} className={fieldCls} />
            </div>
          )}
          <div>
            <label className={labelCls}>Given / Taken Date</label>
            <input type="date" value={date} onChange={(e) => setDate(e.target.value)} className={fieldCls} />
          </div>
          <div>
            <label className={labelCls}>Returning Date</label>
            <input type="date" value={dueDate} onChange={(e) => setDueDate(e.target.value)} className={fieldCls} />
          </div>
        </div>
        <div>
          <label className={labelCls}>Notes</label>
          <input value={notes} onChange={(e) => setNotes(e.target.value)} className={fieldCls} />
        </div>
        <div className="flex justify-end gap-2 pt-2">
          <button type="button" onClick={onClose} className="rounded-lg border border-[var(--rm-border)] px-4 py-2 text-xs font-medium text-[var(--rm-ink)] cursor-pointer">Cancel</button>
          <button type="submit" className="rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer">
            {editing ? 'Save Changes' : 'Save Record'}
          </button>
        </div>
      </form>
    </ModalFrame>
  );
};

/* 6b. Create / Edit Family Tree Info Modal */
export const TreeInfoModal: React.FC<{
  editing?: FamilyTree | null;
  trees?: FamilyTree[];
  onClose: () => void;
  onSave: (
    data: {treeName: string; description: string; branchCategory: string; parentTreeId?: string},
    existingId?: string,
  ) => void;
}> = ({editing, trees = [], onClose, onSave}) => {
  const [treeName, setTreeName] = useState(editing?.treeName || '');
  const [description, setDescription] = useState(editing?.description || '');
  const [branchCategory, setBranchCategory] = useState(editing?.branchCategory || 'FAMILY');
  const [parentTreeId, setParentTreeId] = useState(editing?.parentTreeId || '');

  const parentCandidates = trees.filter((t) => !t.archived && t.id !== editing?.id);

  return (
    <ModalFrame
      title={editing ? 'Edit Tree Info & Description' : 'New Tree / Sub-Tree'}
      subtitle="Organize maternal, paternal, extended, or custom relationship branches"
      onClose={onClose}
    >
      <form
        className="space-y-4"
        onSubmit={(e) => {
          e.preventDefault();
          if (!treeName.trim()) return;
          onSave(
            {
              treeName: treeName.trim(),
              description: description.trim(),
              branchCategory,
              parentTreeId: parentTreeId || '',
            },
            editing?.id,
          );
        }}
      >
        <div>
          <label className={labelCls}>Tree Name *</label>
          <input
            required
            autoFocus
            value={treeName}
            onChange={(e) => setTreeName(e.target.value)}
            className={fieldCls}
            placeholder="e.g., Maternal Grandparents Branch"
          />
        </div>
        <div className="grid grid-cols-1 gap-3 sm:grid-cols-2">
          <div>
            <label className={labelCls}>Branch Category</label>
            <select value={branchCategory} onChange={(e) => setBranchCategory(e.target.value)} className={fieldCls}>
              <option value="FAMILY">Family</option>
              <option value="MATERNAL">Maternal Branch</option>
              <option value="PATERNAL">Paternal Branch</option>
              <option value="EXTENDED">Extended Family</option>
              <option value="SUB_TREE">Sub-Tree</option>
              <option value="ALTERNATE">Friends & Custom</option>
            </select>
          </div>
          {parentCandidates.length > 0 && (
            <div>
              <label className={labelCls}>Parent Tree (optional sub-tree)</label>
              <select value={parentTreeId} onChange={(e) => setParentTreeId(e.target.value)} className={fieldCls}>
                <option value="">Top-level tree</option>
                {parentCandidates.map((t) => (
                  <option key={t.id} value={t.id}>{t.treeName}</option>
                ))}
              </select>
            </div>
          )}
        </div>
        <div>
          <label className={labelCls}>Description</label>
          <textarea
            rows={2}
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className={fieldCls}
            placeholder="Notes about this branch or circle..."
          />
        </div>
        <div className="flex justify-end gap-2 pt-2">
          <button type="button" onClick={onClose} className="rounded-lg border border-[var(--rm-border)] px-4 py-2 text-xs font-medium text-[var(--rm-ink)] cursor-pointer">
            Cancel
          </button>
          <button type="submit" className="rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer">
            {editing ? 'Save Changes' : 'Create Tree'}
          </button>
        </div>
      </form>
    </ModalFrame>
  );
};

/* 7. Two-Phase Master Review Sync Diff Modal */
const COLLECTION_LABELS: Record<SyncDiffItem['collection'], string> = {
  spaces: 'Spaces',
  trees: 'Trees',
  persons: 'People',
  privateContacts: 'Private Contacts',
  relationships: 'Relationships',
  customTemplates: 'Relation Forms',
  callingNames: 'Calling Names',
  events: 'Events',
  memories: 'Memories',
  lendingRecords: 'Lending',
};

function describeDiffStatus(status: SyncDiffItem['status'], isPhoneSource: boolean): string {
  if (status === 'ONLY_ON_DESKTOP') return 'Only on Desktop';
  if (status === 'ONLY_ON_IMPORT') return isPhoneSource ? 'Only on Phone' : 'Only in Backup';
  return 'Modified on both';
}

export const MasterReviewModal: React.FC<{
  diffs: SyncDiffItem[];
  sourceLabel?: string;
  integrityWarnings?: string[];
  isCommitting?: boolean;
  onClose: () => void;
  onChangeResolution: (key: string, res: 'DESKTOP' | 'IMPORT' | 'SKIP') => void;
  onBulkResolution: (res: 'DESKTOP' | 'IMPORT' | 'SKIP') => void;
  onCommit: () => void;
}> = ({
  diffs,
  sourceLabel,
  integrityWarnings = [],
  isCommitting = false,
  onClose,
  onChangeResolution,
  onBulkResolution,
  onCommit,
}) => {
  const [activeCollection, setActiveCollection] = useState<'ALL' | SyncDiffItem['collection']>('ALL');

  const isPhoneSource = Boolean(
    sourceLabel && /android|phone|wifi|http/i.test(sourceLabel),
  );
  const importChoiceLabel = isPhoneSource ? 'Phone' : 'Imported';

  const collectionCounts = useMemo(() => {
    const map = new Map<SyncDiffItem['collection'], number>();
    for (const d of diffs) {
      map.set(d.collection, (map.get(d.collection) || 0) + 1);
    }
    return Array.from(map.entries());
  }, [diffs]);

  const filteredDiffs = useMemo(
    () =>
      activeCollection === 'ALL'
        ? diffs
        : diffs.filter((d) => d.collection === activeCollection),
    [diffs, activeCollection],
  );

  const desktopWins = useMemo(
    () => diffs.filter((d) => d.resolution === 'DESKTOP').length,
    [diffs],
  );
  const importWins = useMemo(
    () => diffs.filter((d) => d.resolution === 'IMPORT').length,
    [diffs],
  );
  const skippedCount = diffs.length - desktopWins - importWins;

  return (
    <ModalFrame
      title="Master Review · Sync Diff"
      subtitle={`${diffs.length} difference${diffs.length === 1 ? '' : 's'} detected across your 10 collections${sourceLabel ? ` · ${sourceLabel}` : ''}`}
      onClose={onClose}
      wide
    >
      <div className="space-y-4">
        {/* Decision Summary & Bulk Controls */}
        <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/55 px-3.5 py-2.5">
          <div className="flex flex-wrap items-center gap-3 text-xs tabular-nums">
            <span className="font-medium text-[var(--rm-ink)]">
              Desktop: <strong>{desktopWins}</strong>
            </span>
            <span className="font-medium text-[var(--rm-primary)]">
              {importChoiceLabel}: <strong>{importWins}</strong>
            </span>
            <span className="font-medium text-[var(--rm-ink-muted)]">
              Skipped: <strong>{skippedCount}</strong>
            </span>
          </div>
          <div className="flex flex-wrap gap-1.5">
            <button
              type="button"
              onClick={() => onBulkResolution('DESKTOP')}
              className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-2.5 py-1 text-xs font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
            >
              Keep All Desktop
            </button>
            <button
              type="button"
              onClick={() => onBulkResolution('IMPORT')}
              className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-2.5 py-1 text-xs font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
            >
              Accept All {importChoiceLabel}
            </button>
            <button
              type="button"
              onClick={() => onBulkResolution('SKIP')}
              className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-2.5 py-1 text-xs font-medium text-[var(--rm-ink-muted)] hover:border-[var(--rm-primary)] hover:text-[var(--rm-ink)] cursor-pointer"
            >
              Skip All
            </button>
          </div>
        </div>

        {/* Non-Blocking Referential Integrity Warnings */}
        {integrityWarnings.length > 0 && (
          <div className="rounded-xl border border-amber-500/40 bg-amber-50 px-3.5 py-2.5 text-xs text-amber-900 dark:bg-amber-950/35 dark:text-amber-200">
            <div className="flex items-start gap-2">
              <AlertTriangle className="mt-0.5 h-4 w-4 shrink-0 text-amber-600 dark:text-amber-400" />
              <div className="space-y-0.5">
                <p className="font-semibold">Integrity check notice (non-blocking)</p>
                <ul className="list-disc pl-4 text-[11px] opacity-90">
                  {integrityWarnings.map((w) => (
                    <li key={w}>{w}</li>
                  ))}
                </ul>
              </div>
            </div>
          </div>
        )}

        {/* Collection Filter Tabs */}
        {collectionCounts.length > 1 && (
          <div className="flex flex-wrap gap-1.5">
            <button
              type="button"
              onClick={() => setActiveCollection('ALL')}
              className={`rounded-lg border px-2.5 py-1 text-[11px] font-medium tabular-nums cursor-pointer ${
                activeCollection === 'ALL'
                  ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)] font-semibold'
                  : 'border-[var(--rm-border)] text-[var(--rm-ink-muted)] hover:text-[var(--rm-ink)]'
              }`}
            >
              All ({diffs.length})
            </button>
            {collectionCounts.map(([col, count]) => (
              <button
                key={col}
                type="button"
                onClick={() => setActiveCollection(col)}
                className={`rounded-lg border px-2.5 py-1 text-[11px] font-medium tabular-nums cursor-pointer ${
                  activeCollection === col
                    ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)] font-semibold'
                    : 'border-[var(--rm-border)] text-[var(--rm-ink-muted)] hover:text-[var(--rm-ink)]'
                }`}
              >
                {COLLECTION_LABELS[col]} ({count})
              </button>
            ))}
          </div>
        )}

        {/* Diff Rows */}
        <div className="max-h-80 divide-y divide-[var(--rm-border)] overflow-y-auto rounded-lg border border-[var(--rm-border)]">
          {filteredDiffs.map((item) => (
            <div
              key={item.key}
              className="flex items-center justify-between gap-3 px-3.5 py-2.5 text-xs"
            >
              <div className="min-w-0">
                <p className="truncate font-semibold text-[var(--rm-ink)]">{item.label}</p>
                <p className="text-[11px] text-[var(--rm-ink-muted)]">
                  {COLLECTION_LABELS[item.collection]} ·{' '}
                  {describeDiffStatus(item.status, isPhoneSource)}
                </p>
              </div>
              <div className="flex shrink-0 items-center gap-1 rounded-md bg-[var(--rm-surface-alt)] p-0.5">
                <button
                  type="button"
                  onClick={() => onChangeResolution(item.key, 'DESKTOP')}
                  className={`rounded px-2.5 py-1 text-[11px] font-medium cursor-pointer ${
                    item.resolution === 'DESKTOP'
                      ? 'bg-[var(--rm-surface)] text-[var(--rm-ink)] shadow-sm'
                      : 'text-[var(--rm-ink-muted)]'
                  }`}
                >
                  Desktop
                </button>
                <button
                  type="button"
                  onClick={() => onChangeResolution(item.key, 'IMPORT')}
                  className={`rounded px-2.5 py-1 text-[11px] font-medium cursor-pointer ${
                    item.resolution === 'IMPORT'
                      ? 'bg-[var(--rm-primary)] text-[var(--rm-on-primary)]'
                      : 'text-[var(--rm-ink-muted)]'
                  }`}
                >
                  {importChoiceLabel}
                </button>
                <button
                  type="button"
                  onClick={() => onChangeResolution(item.key, 'SKIP')}
                  className={`rounded px-2.5 py-1 text-[11px] font-medium cursor-pointer ${
                    item.resolution === 'SKIP'
                      ? 'bg-[var(--rm-surface)] text-[var(--rm-ink)] ring-1 ring-[var(--rm-border)]'
                      : 'text-[var(--rm-ink-muted)]'
                  }`}
                >
                  Skip
                </button>
              </div>
            </div>
          ))}
        </div>

        <div className="flex items-center justify-between gap-2 pt-1">
          <span className="text-[11px] text-[var(--rm-ink-muted)]">
            A safety backup is saved automatically before committing.
          </span>
          <div className="flex gap-2">
            <button
              type="button"
              disabled={isCommitting}
              onClick={onClose}
              className="rounded-lg border border-[var(--rm-border)] px-4 py-2 text-xs font-medium text-[var(--rm-ink)] disabled:opacity-50 cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="button"
              disabled={isCommitting}
              onClick={onCommit}
              className="rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] hover:opacity-90 disabled:opacity-50 cursor-pointer"
            >
              {isCommitting ? 'Committing…' : 'Commit Sync'}
            </button>
          </div>
        </div>
      </div>
    </ModalFrame>
  );
};

/* 8. Encrypted Backup Passphrase Prompt */
export const DecryptPromptModal: React.FC<{
  error: string;
  onClose: () => void;
  onUnlock: (passphrase: string) => void;
}> = ({error, onClose, onUnlock}) => {
  const [pass, setPass] = useState('');
  useEffect(() => {
    setPass('');
  }, []);

  return (
    <ModalFrame title="Decrypt Backup" subtitle="This file is sealed with AES-256-GCM" onClose={onClose}>
      <form
        className="space-y-4"
        onSubmit={(e) => {
          e.preventDefault();
          onUnlock(pass);
        }}
      >
        <div>
          <label className={labelCls}>Passphrase</label>
          <input
            type="password"
            autoFocus
            value={pass}
            onChange={(e) => setPass(e.target.value)}
            className={fieldCls}
            placeholder="Enter backup passphrase"
          />
        </div>
        {error && <p className="text-xs text-[var(--rm-error)]">{error}</p>}
        <div className="flex justify-end gap-2">
          <button type="button" onClick={onClose} className="rounded-lg border border-[var(--rm-border)] px-4 py-2 text-xs font-medium text-[var(--rm-ink)] cursor-pointer">Cancel</button>
          <button type="submit" className="flex items-center gap-1.5 rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer">
            <Lock className="h-3.5 w-3.5" />
            Unlock & Review
          </button>
        </div>
      </form>
    </ModalFrame>
  );
};
