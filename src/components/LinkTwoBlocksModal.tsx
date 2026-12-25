import React, {useEffect, useMemo, useState} from 'react';
import {GitBranch, Link2, Trash2, X} from 'lucide-react';
import {
  BIOLOGICAL_STATUS_LABELS,
  EDGE_COLORS,
  EDGE_LINE_STYLES,
  PARTNERSHIP_STATUS_LABELS,
  RELATIONSHIP_TYPE_LABELS,
} from '../data/themes';
import {FamilyDisplayUnit} from '../domain/graphPhysics';
import {
  BiologicalStatus,
  EdgeColorToken,
  EdgeLineStyle,
  FamilyTree,
  PartnershipStatus,
  Person,
  Relationship,
  RelationshipType,
} from '../types/models';

export interface BlockLinkSelection {
  unit: FamilyDisplayUnit;
  preferredPersonId?: string;
}

interface LinkTwoBlocksModalProps {
  sourceSelection: BlockLinkSelection;
  targetSelection: BlockLinkSelection | null;
  displayUnits: FamilyDisplayUnit[];
  allPersons: Person[];
  relationships: Relationship[];
  onClose: () => void;
  onConfirmLink: (rel: Omit<Relationship, 'id' | 'spaceId' | 'updatedAt'>) => void;
  onRemoveDirectConnection: (personAId: string, personBId: string) => void;
}

export const LinkTwoBlocksModal: React.FC<LinkTwoBlocksModalProps> = ({
  sourceSelection,
  targetSelection,
  displayUnits,
  allPersons,
  relationships,
  onClose,
  onConfirmLink,
  onRemoveDirectConnection,
}) => {
  const sourceMembers = sourceSelection.unit.members;
  const [personAId, setPersonAId] = useState(
    sourceSelection.preferredPersonId &&
      sourceMembers.some((m) => m.id === sourceSelection.preferredPersonId)
      ? sourceSelection.preferredPersonId
      : sourceMembers[0]?.id || '',
  );

  const defaultTargetUnit =
    targetSelection?.unit ??
    displayUnits.find((u) => u.unitId !== sourceSelection.unit.unitId);

  const [targetUnitId, setTargetUnitId] = useState(defaultTargetUnit?.unitId || '');
  const selectedTargetUnit = displayUnits.find((u) => u.unitId === targetUnitId);
  const targetCandidates = useMemo(
    () => (selectedTargetUnit?.members ?? allPersons).filter((p) => p.id !== personAId),
    [selectedTargetUnit, allPersons, personAId],
  );

  const [personBId, setPersonBId] = useState(
    targetSelection?.preferredPersonId && targetSelection.preferredPersonId !== personAId
      ? targetSelection.preferredPersonId
      : targetCandidates[0]?.id || '',
  );

  useEffect(() => {
    if (!targetCandidates.some((p) => p.id === personBId)) {
      setPersonBId(targetCandidates[0]?.id || '');
    }
  }, [targetCandidates, personBId]);

  const [relType, setRelType] = useState<RelationshipType>(RelationshipType.PARTNERSHIP);
  const [parentIsA, setParentIsA] = useState(true);
  const [bioStatus, setBioStatus] = useState<BiologicalStatus>(BiologicalStatus.BIOLOGICAL);
  const [partnershipStatus, setPartnershipStatus] = useState<PartnershipStatus>(
    PartnershipStatus.MARRIED,
  );
  const [forwardLabel, setForwardLabel] = useState('');
  const [inverseLabel, setInverseLabel] = useState('');
  const [symmetric, setSymmetric] = useState(true);
  const [colorToken, setColorToken] = useState<EdgeColorToken>(EdgeColorToken.PURPLE);
  const [lineStyle, setLineStyle] = useState<EdgeLineStyle>(EdgeLineStyle.SOLID);
  const [startDate, setStartDate] = useState('');
  const [notes, setNotes] = useState('');

  const personMap = useMemo(() => new Map(allPersons.map((p) => [p.id, p])), [allPersons]);
  const personA = personMap.get(personAId);
  const personB = personMap.get(personBId);

  const hasDirectConnection = useMemo(
    () =>
      relationships.some(
        (r) =>
          (r.personAId === personAId && r.personBId === personBId) ||
          (r.personAId === personBId && r.personBId === personAId),
      ),
    [relationships, personAId, personBId],
  );

  const previewText = useMemo(() => {
    if (!personA || !personB) return 'Pick two people to preview the connection.';
    const a = personA.nickname || personA.fullName.split(' ')[0];
    const b = personB.nickname || personB.fullName.split(' ')[0];
    if (relType === RelationshipType.PARENT_CHILD) {
      return parentIsA
        ? `${a} → parent of → ${b} (${BIOLOGICAL_STATUS_LABELS[bioStatus]})`
        : `${b} → parent of → ${a} (${BIOLOGICAL_STATUS_LABELS[bioStatus]})`;
    }
    if (relType === RelationshipType.PARTNERSHIP) {
      return `${a} ↔ ${b} (${PARTNERSHIP_STATUS_LABELS[partnershipStatus]})`;
    }
    if (relType === RelationshipType.CUSTOM) {
      const fwd = forwardLabel.trim() || 'Connected to';
      const inv = symmetric ? fwd : inverseLabel.trim() || 'Connected to';
      return `${a} → ${fwd} → ${b}  ·  ${b} → ${inv} → ${a}`;
    }
    return `${a} ↔ ${b} (${RELATIONSHIP_TYPE_LABELS[relType]})`;
  }, [personA, personB, relType, parentIsA, bioStatus, partnershipStatus, forwardLabel, inverseLabel, symmetric]);

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!personAId || !personBId || personAId === personBId) return;
    const isDirectedParent = relType === RelationshipType.PARENT_CHILD && !parentIsA;
    onConfirmLink({
      personAId: isDirectedParent ? personBId : personAId,
      personBId: isDirectedParent ? personAId : personBId,
      type: relType,
      biologicalStatus: bioStatus,
      partnershipStatus:
        relType === RelationshipType.PARTNERSHIP ? partnershipStatus : PartnershipStatus.NONE,
      startDate,
      endDate: '',
      customForwardLabel: relType === RelationshipType.CUSTOM ? forwardLabel.trim() : '',
      customInverseLabel:
        relType === RelationshipType.CUSTOM
          ? symmetric
            ? forwardLabel.trim()
            : inverseLabel.trim()
          : '',
      symmetric: relType === RelationshipType.PARTNERSHIP || relType === RelationshipType.SIBLING_FALLBACK || symmetric,
      customCategory: '',
      colorToken,
      lineStyle,
      notes: notes.trim(),
    });
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
      onClick={onClose}
    >
      <form
        onClick={(e) => e.stopPropagation()}
        onSubmit={handleSubmit}
        className="max-h-[90vh] w-full max-w-xl space-y-4 overflow-y-auto rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-5 shadow-2xl"
      >
        <div className="flex items-start justify-between gap-3 border-b border-[var(--rm-border)] pb-3">
          <div>
            <h2 className="flex items-center gap-2 text-lg font-bold text-[var(--rm-ink)]">
              <Link2 className="h-4.5 w-4.5 text-[var(--rm-primary)]" />
              Link Two Blocks
            </h2>
            <p className="mt-0.5 text-xs text-[var(--rm-ink-muted)]">
              Connect individuals directly on the graph with full relationship styling.
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="rounded-md p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
            aria-label="Close dialog"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* Source & Target Selectors */}
        <div className="grid gap-3 sm:grid-cols-2">
          <div>
            <label className="mb-1 block text-xs font-medium text-[var(--rm-ink-muted)]">
              From ({sourceSelection.unit.title})
            </label>
            <select
              value={personAId}
              onChange={(e) => setPersonAId(e.target.value)}
              className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
            >
              {sourceMembers.map((m) => (
                <option key={m.id} value={m.id}>
                  {m.fullName}
                </option>
              ))}
            </select>
          </div>

          <div className="space-y-2">
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--rm-ink-muted)]">
                Target Block
              </label>
              <select
                value={targetUnitId}
                onChange={(e) => {
                  const nextId = e.target.value;
                  setTargetUnitId(nextId);
                  const unit = displayUnits.find((u) => u.unitId === nextId);
                  const nextPerson = unit?.members.find((m) => m.id !== personAId);
                  if (nextPerson) setPersonBId(nextPerson.id);
                }}
                className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
              >
                {displayUnits
                  .filter((u) => u.unitId !== sourceSelection.unit.unitId)
                  .map((u) => (
                    <option key={u.unitId} value={u.unitId}>
                      {u.title}
                    </option>
                  ))}
              </select>
            </div>
            {targetCandidates.length > 1 && (
              <select
                value={personBId}
                onChange={(e) => setPersonBId(e.target.value)}
                className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
              >
                {targetCandidates.map((m) => (
                  <option key={m.id} value={m.id}>
                    {m.fullName}
                  </option>
                ))}
              </select>
            )}
          </div>
        </div>

        {/* Relationship Type Chips */}
        <div>
          <label className="mb-1.5 block text-xs font-medium text-[var(--rm-ink-muted)]">
            Relationship Type
          </label>
          <div className="flex flex-wrap gap-1.5">
            {Object.values(RelationshipType).map((rt) => (
              <button
                key={rt}
                type="button"
                onClick={() => setRelType(rt)}
                className={`rounded-lg border px-2.5 py-1 text-xs font-medium cursor-pointer ${
                  relType === rt
                    ? 'border-[var(--rm-primary)] bg-[var(--rm-primary)] text-[var(--rm-on-primary)]'
                    : 'border-[var(--rm-border)] bg-[var(--rm-surface-alt)] text-[var(--rm-ink)] hover:border-[var(--rm-primary)]/50'
                }`}
              >
                {RELATIONSHIP_TYPE_LABELS[rt]}
              </button>
            ))}
          </div>
        </div>

        {/* Conditional Direction / Status */}
        {relType === RelationshipType.PARENT_CHILD && (
          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--rm-ink-muted)]">
                Direction
              </label>
              <div className="flex gap-1.5">
                <button
                  type="button"
                  onClick={() => setParentIsA(true)}
                  className={`flex-1 rounded-lg border px-2 py-1.5 text-[11px] font-medium cursor-pointer ${
                    parentIsA
                      ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
                      : 'border-[var(--rm-border)] text-[var(--rm-ink-muted)]'
                  }`}
                >
                  {personA?.nickname || 'From'} is parent
                </button>
                <button
                  type="button"
                  onClick={() => setParentIsA(false)}
                  className={`flex-1 rounded-lg border px-2 py-1.5 text-[11px] font-medium cursor-pointer ${
                    !parentIsA
                      ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
                      : 'border-[var(--rm-border)] text-[var(--rm-ink-muted)]'
                  }`}
                >
                  {personB?.nickname || 'Target'} is parent
                </button>
              </div>
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--rm-ink-muted)]">
                Biological / Legal Status
              </label>
              <select
                value={bioStatus}
                onChange={(e) => setBioStatus(e.target.value as BiologicalStatus)}
                className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)]"
              >
                {Object.values(BiologicalStatus).map((bs) => (
                  <option key={bs} value={bs}>
                    {BIOLOGICAL_STATUS_LABELS[bs]}
                  </option>
                ))}
              </select>
            </div>
          </div>
        )}

        {relType === RelationshipType.PARTNERSHIP && (
          <div className="grid gap-3 sm:grid-cols-2">
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--rm-ink-muted)]">
                Partnership Status
              </label>
              <select
                value={partnershipStatus}
                onChange={(e) => setPartnershipStatus(e.target.value as PartnershipStatus)}
                className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)]"
              >
                {Object.values(PartnershipStatus)
                  .filter((s) => s !== PartnershipStatus.NONE)
                  .map((ps) => (
                    <option key={ps} value={ps}>
                      {PARTNERSHIP_STATUS_LABELS[ps]}
                    </option>
                  ))}
              </select>
            </div>
            <div>
              <label className="mb-1 block text-xs font-medium text-[var(--rm-ink-muted)]">
                Anniversary / Start Date
              </label>
              <input
                type="date"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
                className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)]"
              />
            </div>
          </div>
        )}

        {relType === RelationshipType.CUSTOM && (
          <div className="space-y-2.5 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface-alt)]/60 p-3">
            <label className="flex items-center gap-2 text-xs font-medium text-[var(--rm-ink)] cursor-pointer">
              <input
                type="checkbox"
                checked={symmetric}
                onChange={(e) => setSymmetric(e.target.checked)}
              />
              Symmetric (same label both ways)
            </label>
            <div className="grid gap-2 sm:grid-cols-2">
              <input
                value={forwardLabel}
                onChange={(e) => setForwardLabel(e.target.value)}
                placeholder="Forward label (e.g. Mentor)"
                className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-3 py-1.5 text-xs text-[var(--rm-ink)]"
              />
              {!symmetric && (
                <input
                  value={inverseLabel}
                  onChange={(e) => setInverseLabel(e.target.value)}
                  placeholder="Inverse label (e.g. Mentee)"
                  className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-3 py-1.5 text-xs text-[var(--rm-ink)]"
                />
              )}
            </div>
          </div>
        )}

        {/* Line Color & Style */}
        <div className="space-y-2">
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-xs font-medium text-[var(--rm-ink-muted)]">Color:</span>
            {Object.values(EdgeColorToken).map((tok) => (
              <button
                key={tok}
                type="button"
                onClick={() => setColorToken(tok)}
                title={EDGE_COLORS[tok].label}
                className={`h-6 w-6 rounded-full border-2 transition cursor-pointer ${
                  colorToken === tok ? 'scale-110 border-[var(--rm-ink)]' : 'border-transparent'
                }`}
                style={{backgroundColor: EDGE_COLORS[tok].hex}}
              />
            ))}
          </div>
          <div className="flex flex-wrap gap-1.5">
            {Object.values(EdgeLineStyle).map((ls) => (
              <button
                key={ls}
                type="button"
                onClick={() => setLineStyle(ls)}
                className={`rounded-md border px-2 py-1 text-[11px] font-medium cursor-pointer ${
                  lineStyle === ls
                    ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
                    : 'border-[var(--rm-border)] text-[var(--rm-ink-muted)]'
                }`}
              >
                {EDGE_LINE_STYLES[ls].label}
              </button>
            ))}
          </div>
        </div>

        {/* Notes */}
        <input
          value={notes}
          onChange={(e) => setNotes(e.target.value)}
          placeholder="Notes (optional)..."
          className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)]"
        />

        {/* Live Preview */}
        <div className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-primary-container)]/35 px-3 py-2 text-xs font-medium text-[var(--rm-ink)]">
          Preview: {previewText}
        </div>

        {/* Actions */}
        <div className="flex flex-wrap items-center justify-between gap-2 border-t border-[var(--rm-border)] pt-3">
          {hasDirectConnection ? (
            <button
              type="button"
              onClick={() => {
                onRemoveDirectConnection(personAId, personBId);
                onClose();
              }}
              className="flex items-center gap-1 rounded-lg border border-[var(--rm-error)]/40 bg-[var(--rm-error-container)] px-3 py-1.5 text-xs font-semibold text-[var(--rm-error)] cursor-pointer"
            >
              <Trash2 className="h-3.5 w-3.5" /> Remove Direct Connection
            </button>
          ) : (
            <span />
          )}
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={onClose}
              className="rounded-lg border border-[var(--rm-border)] px-3.5 py-2 text-xs font-medium text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
            >
              Cancel
            </button>
            <button
              type="submit"
              disabled={!personAId || !personBId || personAId === personBId}
              className="rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] hover:opacity-90 disabled:opacity-40 cursor-pointer"
            >
              Save Connection
            </button>
          </div>
        </div>
      </form>
    </div>
  );
};

interface InspectSubTreesModalProps {
  anchors: Person[];
  subTrees: FamilyTree[];
  onClose: () => void;
  onSwitchTree: (treeId: string) => void;
}

export const InspectSubTreesModal: React.FC<InspectSubTreesModalProps> = ({
  anchors,
  subTrees,
  onClose,
  onSwitchTree,
}) => (
  <div
    className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
    onClick={onClose}
  >
    <div
      className="w-full max-w-md space-y-3 rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-5 shadow-2xl"
      onClick={(e) => e.stopPropagation()}
    >
      <div className="flex items-start justify-between gap-2 border-b border-[var(--rm-border)] pb-2.5">
        <div>
          <h3 className="flex items-center gap-1.5 text-base font-bold text-[var(--rm-ink)]">
            <GitBranch className="h-4 w-4 text-[var(--rm-primary)]" />
            Linked Trees
          </h3>
          <p className="text-xs text-[var(--rm-ink-muted)]">
            {anchors.map((a) => a.nickname || a.fullName.split(' ')[0]).join(' & ')} appear in{' '}
            {subTrees.length} other {subTrees.length === 1 ? 'tree' : 'trees'}
          </p>
        </div>
        <button
          type="button"
          onClick={onClose}
          className="rounded p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
        >
          <X className="h-4 w-4" />
        </button>
      </div>

      <div className="max-h-64 divide-y divide-[var(--rm-border)] overflow-y-auto rounded-xl border border-[var(--rm-border)]">
        {subTrees.map((tree) => (
          <button
            key={tree.id}
            type="button"
            onClick={() => {
              onSwitchTree(tree.id);
              onClose();
            }}
            className="flex w-full items-center justify-between gap-3 px-3.5 py-3 text-left hover:bg-[var(--rm-surface-alt)] cursor-pointer"
          >
            <div className="min-w-0">
              <p className="truncate text-xs font-bold text-[var(--rm-ink)]">{tree.treeName}</p>
              <p className="text-[11px] text-[var(--rm-ink-muted)] tabular-nums">
                {tree.personIds.length} member{tree.personIds.length === 1 ? '' : 's'}
                {tree.archived ? ' · Archived' : ''}
              </p>
            </div>
            <span className="shrink-0 rounded-lg bg-[var(--rm-primary-container)] px-2.5 py-1 text-[11px] font-semibold text-[var(--rm-on-primary-container)]">
              Open →
            </span>
          </button>
        ))}
      </div>

      <div className="flex justify-end">
        <button
          type="button"
          onClick={onClose}
          className="rounded-lg border border-[var(--rm-border)] px-3 py-1.5 text-xs font-medium text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
        >
          Close
        </button>
      </div>
    </div>
  </div>
);
