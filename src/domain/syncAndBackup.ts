import {
  EventType,
  FamilyEvent,
  FamilyMemory,
  FamilySpace,
  FamilyTree,
  LendingDirection,
  LendingRecord,
  MemoryEmotionColor,
  MemoryType,
  Person,
  Relationship,
  RelationshipType,
  RelateMeSnapshot,
  RelateMeStore,
  SpaceKind,
  SyncDiffItem,
} from '../types/models';
export type {RelateMeSnapshot};
import {sanitizeMediaUri, stripControlAndBidi} from './security';

const MAX_IMPORT_BYTES = 10_485_760; // 10 MB matching DESKTOP_SYNC_PROTOCOL.md

const COLLECTION_KEYS: SyncDiffItem['collection'][] = [
  'spaces',
  'trees',
  'persons',
  'privateContacts',
  'relationships',
  'customTemplates',
  'callingNames',
  'events',
  'memories',
  'lendingRecords',
];

function getRecordId(collection: SyncDiffItem['collection'], rec: Record<string, unknown>): string {
  if (collection === 'privateContacts') {
    const pid = String(rec.personId || rec.id || '');
    const sid = String(rec.spaceId || '');
    return sid && pid ? `${sid}:${pid}` : pid;
  }
  return String(rec.id || '');
}

function getRecordLabel(collection: SyncDiffItem['collection'], rec: Record<string, unknown>): string {
  switch (collection) {
    case 'spaces':
      return String(rec.spaceName || 'Space');
    case 'trees':
      return String(rec.treeName || 'Tree');
    case 'persons':
      return String(rec.fullName || 'Person');
    case 'privateContacts':
      return `Private contact (${String(rec.email || rec.phone || rec.personId || '—')})`;
    case 'relationships':
      return `${String(rec.type || rec.relationshipType || 'REL')} (${String(rec.personAId)} ↔ ${String(rec.personBId)})`;
    case 'customTemplates':
      return String(rec.name || rec.templateName || 'Template');
    case 'callingNames':
      return `${String(rec.languageCode || 'en')}: ${String(rec.term || rec.callingName || rec.transliteration || 'Term')}`;
    case 'events':
      return String(rec.title || 'Event');
    case 'memories':
      return String(rec.title || 'Memory');
    case 'lendingRecords':
      return String(rec.title || rec.itemName || 'Lending Record');
  }
}

export function extractEmotionFromVoiceNoteUri(raw?: string): MemoryEmotionColor | null {
  if (!raw) return null;
  const m = /\|emotion:(NONE|GREEN|BLUE|RED)/i.exec(raw);
  if (!m) return null;
  const val = m[1].toUpperCase();
  return Object.values(MemoryEmotionColor).includes(val as MemoryEmotionColor)
    ? (val as MemoryEmotionColor)
    : null;
}

export function encodeEmotionInVoiceNoteUri(baseUri: string, emotion: MemoryEmotionColor): string {
  const cleaned = (baseUri || '').replace(/\|emotion:(NONE|GREEN|BLUE|RED)/gi, '');
  if (emotion === MemoryEmotionColor.NONE) return cleaned;
  return `${cleaned}|emotion:${emotion}`;
}

/**
 * Normalizes a snapshot into the canonical Relate-Me 10-collection format
 * so both Android (DESKTOP_SYNC_PROTOCOL.md) and Desktop fields stay intact.
 */
export function buildSnapshotFromStore(
  store: RelateMeStore,
  deviceName = 'Relate-Me Desktop',
): RelateMeSnapshot {
  const personNameMap = new Map(store.persons.map((p) => [p.id, p.fullName]));

  const spaces = store.spaces.map((s) => ({
    ...s,
    ownerId: s.ownerId || 'local',
    memberUids: s.memberUids || ['local'],
  }));

  const trees = store.trees.map((t) => ({
    ...t,
    ownerId: t.ownerId || 'local',
    memberUids: t.memberUids || ['local'],
    parentTreeId: t.parentTreeId || '',
    anchorPersonId: t.anchorPersonId || '',
    rootPersonIds: t.rootPersonIds || [],
    approvalRequired: Boolean(t.approvalRequired),
    version: t.version || 1,
    updatedBy: t.updatedBy || 'desktop',
  }));

  const persons = store.persons.map((p) => ({
    ...p,
    ownerId: p.ownerId || 'local',
    memberUids: p.memberUids || ['local'],
    district: p.district || '',
    place: p.place || p.city || '',
    birthOrderRank: p.birthOrderRank ?? 0,
    hiddenFromGuests: Boolean(p.hiddenFromGuests),
    version: p.version || 1,
    updatedBy: p.updatedBy || 'desktop',
  }));

  const privateContacts = store.privateContacts.map((c) => ({
    ...c,
    ownerId: c.ownerId || 'local',
  }));

  const relationships = store.relationships.map((r) => ({
    ...r,
    ownerId: r.ownerId || 'local',
    memberUids: r.memberUids || ['local'],
    relationshipType: r.type,
    customColorToken: r.colorToken || '',
    customLineStyle: r.lineStyle || '',
    customTemplateId: r.customTemplateId || '',
    version: r.version || 1,
    updatedBy: r.updatedBy || 'desktop',
  }));

  const customTemplates = store.customTemplates.map((t) => ({
    ...t,
    ownerId: t.ownerId || 'local',
    memberUids: t.memberUids || ['local'],
    templateName: t.name,
    categoryTag: t.category,
  }));

  const callingNames = store.callingNames.map((c) => ({
    ...c,
    ownerId: c.ownerId || 'local',
    memberUids: c.memberUids || ['local'],
    callingName: c.term,
    pronunciation: c.pronunciation || c.transliteration || '',
    familyTradition: c.familyTradition || c.notes || '',
    preferred: c.preferred ?? true,
  }));

  const events = store.events.map((e) => ({
    ...e,
    ownerId: e.ownerId || 'local',
    memberUids: e.memberUids || ['local'],
    personId: e.personId || e.personIds[0] || '',
    eventType: e.type,
    eventDate: e.date,
    timezoneId: e.timezoneId || Intl.DateTimeFormat().resolvedOptions().timeZone || 'UTC',
    description: e.notes || '',
    reminderEnabled: e.reminderEnabled ?? true,
  }));

  const memories = store.memories.map((m) => ({
    ...m,
    ownerId: m.ownerId || 'local',
    memberUids: m.memberUids || ['local'],
    description: m.story || '',
    memoryType: m.type,
    eventDate: m.date,
    linkedPersonIds: m.personIds || [],
    voiceNoteUri: encodeEmotionInVoiceNoteUri(m.voiceNoteUri || '', m.emotionColor),
    createdAtMillis: m.createdAtMillis || Date.parse(m.updatedAt) || Date.now(),
  }));

  const lendingRecords = store.lendingRecords.map((l) => ({
    ...l,
    ownerId: l.ownerId || 'local',
    memberUids: l.memberUids || ['local'],
    personNameSnapshot: l.personNameSnapshot || personNameMap.get(l.personId) || '',
    itemName: l.title,
    givenOrTakenDate: l.date,
    returnDate: l.dueDate,
    returned: l.settled,
    version: l.version || 1,
    updatedBy: l.updatedBy || 'desktop',
  }));

  return {
    schemaVersion: 1,
    app: 'Relate-Me',
    deviceId: 'desk_pwa_local',
    deviceName,
    exportedAtMillis: Date.now(),
    spaces,
    trees,
    persons,
    privateContacts,
    relationships,
    customTemplates,
    callingNames,
    events,
    memories,
    lendingRecords,
  };
}

function normalizeIncomingRecord(
  collection: SyncDiffItem['collection'],
  raw: unknown,
): Record<string, unknown> | null {
  if (!raw || typeof raw !== 'object') return null;
  const obj = {...(raw as Record<string, unknown>)};
  const nowIso = new Date().toISOString();
  if (!obj.updatedAt) obj.updatedAt = nowIso;

  if (collection === 'spaces') {
    if (!obj.kind) obj.kind = SpaceKind.FAMILY;
    if (!obj.createdAt) obj.createdAt = nowIso;
    if (!obj.selfPersonId) obj.selfPersonId = '';
  }
  if (collection === 'trees') {
    if (!obj.treeName) obj.treeName = 'Family Tree';
    if (!obj.description) obj.description = '';
    if (!obj.branchCategory) obj.branchCategory = 'FAMILY';
    if (!obj.referencePersonId) obj.referencePersonId = '';
    if (!Array.isArray(obj.personIds)) obj.personIds = [];
    if (typeof obj.archived !== 'boolean') obj.archived = false;
  }
  if (collection === 'persons') {
    if (typeof obj.fullName === 'string') obj.fullName = stripControlAndBidi(obj.fullName, 140);
    if (typeof obj.nickname === 'string') obj.nickname = stripControlAndBidi(obj.nickname, 100);
    else obj.nickname = '';
    if (typeof obj.notes === 'string') obj.notes = stripControlAndBidi(obj.notes, 2000);
    else obj.notes = '';
    if (typeof obj.photoUri === 'string') obj.photoUri = sanitizeMediaUri(obj.photoUri);
    else obj.photoUri = '';
    if (!obj.city) obj.city = String(obj.place || '');
    if (!obj.state) obj.state = '';
    if (!obj.country) obj.country = '';
    if (!obj.occupation) obj.occupation = '';
    if (!obj.birthDate) obj.birthDate = '';
    if (!obj.deathDate) obj.deathDate = '';
    if (typeof obj.living !== 'boolean') obj.living = true;
    if (!Array.isArray(obj.languagesSpoken)) obj.languagesSpoken = ['en'];
  }
  if (collection === 'privateContacts') {
    if (typeof obj.phone === 'string') obj.phone = stripControlAndBidi(obj.phone, 60);
    else obj.phone = '';
    if (typeof obj.email === 'string') obj.email = stripControlAndBidi(obj.email, 160);
    else obj.email = '';
    if (typeof obj.privateNotes === 'string') obj.privateNotes = stripControlAndBidi(obj.privateNotes, 1000);
    else obj.privateNotes = '';
  }
  if (collection === 'relationships') {
    if (!obj.type && obj.relationshipType) obj.type = obj.relationshipType;
    if (!obj.type) obj.type = RelationshipType.CUSTOM;
    if (!obj.colorToken && obj.customColorToken) obj.colorToken = obj.customColorToken;
    if (!obj.lineStyle && obj.customLineStyle) obj.lineStyle = obj.customLineStyle;
    if (!obj.startDate) obj.startDate = '';
    if (!obj.endDate) obj.endDate = '';
    if (!obj.customForwardLabel) obj.customForwardLabel = '';
    if (!obj.customInverseLabel) obj.customInverseLabel = '';
    if (!obj.customCategory) obj.customCategory = '';
    if (!obj.notes) obj.notes = '';
  }
  if (collection === 'customTemplates') {
    if (!obj.name && obj.templateName) obj.name = obj.templateName;
    if (!obj.category && obj.categoryTag) obj.category = obj.categoryTag;
  }
  if (collection === 'callingNames') {
    if (!obj.term && obj.callingName) obj.term = obj.callingName;
    if (!obj.transliteration && obj.pronunciation) obj.transliteration = obj.pronunciation;
    if (!obj.notes && obj.familyTradition) obj.notes = obj.familyTradition;
    if (!obj.notes) obj.notes = '';
    if (!obj.transliteration) obj.transliteration = '';
  }
  if (collection === 'events') {
    if (!obj.type && obj.eventType) obj.type = obj.eventType;
    if (!obj.type) obj.type = EventType.CUSTOM;
    if (!obj.date && obj.eventDate) obj.date = obj.eventDate;
    if (!obj.notes && typeof obj.description === 'string') obj.notes = obj.description;
    if (!obj.notes) obj.notes = '';
    if (!Array.isArray(obj.personIds)) {
      obj.personIds = obj.personId ? [String(obj.personId)] : [];
    }
    if (typeof obj.recurringYearly !== 'boolean') obj.recurringYearly = true;
  }
  if (collection === 'memories') {
    if (typeof obj.title === 'string') obj.title = stripControlAndBidi(obj.title, 180);
    if (!obj.type && obj.memoryType) obj.type = obj.memoryType;
    if (!obj.type) obj.type = MemoryType.STORY;
    if (!obj.date && obj.eventDate) obj.date = obj.eventDate;
    if (!obj.story && typeof obj.description === 'string') obj.story = obj.description;
    if (typeof obj.story === 'string') obj.story = stripControlAndBidi(obj.story, 4000);
    else obj.story = '';
    if (typeof obj.mediaUri === 'string') obj.mediaUri = sanitizeMediaUri(obj.mediaUri);
    else obj.mediaUri = '';
    if (!Array.isArray(obj.personIds) && Array.isArray(obj.linkedPersonIds)) {
      obj.personIds = obj.linkedPersonIds;
    }
    if (!Array.isArray(obj.personIds)) obj.personIds = [];
    if (!obj.emotionColor) {
      obj.emotionColor =
        extractEmotionFromVoiceNoteUri(String(obj.voiceNoteUri || '')) || MemoryEmotionColor.NONE;
    }
  }
  if (collection === 'lendingRecords') {
    if (!obj.title && obj.itemName) obj.title = obj.itemName;
    if (!obj.date && obj.givenOrTakenDate) obj.date = obj.givenOrTakenDate;
    if (!obj.dueDate && obj.returnDate) obj.dueDate = obj.returnDate;
    if (!obj.dueDate) obj.dueDate = '';
    if (typeof obj.settled !== 'boolean' && typeof obj.returned === 'boolean') {
      obj.settled = obj.returned;
    }
    if (typeof obj.settled !== 'boolean') obj.settled = false;
    if (!obj.settledDate) obj.settledDate = '';
    if (!obj.direction) obj.direction = LendingDirection.LENT;
    if (!obj.itemKind) obj.itemKind = Number(obj.amount) > 0 ? 'MONEY' : 'ITEM';
    if (typeof obj.amount !== 'number') obj.amount = Number(obj.amount) || 0;
    if (!obj.currency) obj.currency = 'INR';
    if (!obj.notes) obj.notes = '';
  }

  return obj;
}

export function parseSnapshotJson(rawText: string): RelateMeSnapshot {
  if (rawText.length > MAX_IMPORT_BYTES) {
    throw new Error('Backup exceeds the 10 MB safety limit.');
  }
  const parsed = JSON.parse(rawText);
  if (!parsed || typeof parsed !== 'object') {
    throw new Error('Invalid JSON structure.');
  }

  const out: RelateMeSnapshot = {
    schemaVersion: 1,
    app: 'Relate-Me',
    deviceId: stripControlAndBidi(String(parsed.deviceId || 'imported_device'), 64),
    deviceName: stripControlAndBidi(String(parsed.deviceName || 'Imported Device'), 80),
    exportedAtMillis: Number(parsed.exportedAtMillis) || Date.now(),
    spaces: [],
    trees: [],
    persons: [],
    privateContacts: [],
    relationships: [],
    customTemplates: [],
    callingNames: [],
    events: [],
    memories: [],
    lendingRecords: [],
  };

  for (const col of COLLECTION_KEYS) {
    const arr = Array.isArray(parsed[col]) ? parsed[col].slice(0, 5000) : [];
    const cleaned = arr
      .map((item: unknown) => normalizeIncomingRecord(col, item))
      .filter(
        (item: Record<string, unknown> | null): item is Record<string, unknown> =>
          item !== null && Boolean(getRecordId(col, item)),
      );
    (out as unknown as Record<string, unknown[]>)[col] = cleaned;
  }

  return out;
}

const VOLATILE_DIFF_KEYS = new Set([
  'updatedAt',
  'version',
  'updatedBy',
  'ownerId',
  'memberUids',
  // Ignore alias duplicates so Android/Desktop mirrors don't cause false positives
  'relationshipType',
  'customColorToken',
  'customLineStyle',
  'templateName',
  'categoryTag',
  'callingName',
  'eventType',
  'eventDate',
  'description',
  'memoryType',
  'linkedPersonIds',
  'itemName',
  'givenOrTakenDate',
  'returnDate',
  'returned',
]);

function stableStringify(val: unknown): string {
  if (val === null || typeof val !== 'object') return JSON.stringify(val);
  if (Array.isArray(val)) return `[${val.map(stableStringify).join(',')}]`;
  const rec = val as Record<string, unknown>;
  const keys = Object.keys(rec)
    .filter((k) => !VOLATILE_DIFF_KEYS.has(k))
    .sort();
  return `{${keys.map((k) => `${JSON.stringify(k)}:${stableStringify(rec[k])}`).join(',')}}`;
}

function normalizeForDiff(
  collection: SyncDiffItem['collection'],
  rec: Record<string, unknown>,
): Record<string, unknown> {
  return normalizeIncomingRecord(collection, rec) || rec;
}

export function computeSnapshotDiff(desktop: RelateMeSnapshot, incoming: RelateMeSnapshot): SyncDiffItem[] {
  const diffs: SyncDiffItem[] = [];

  for (const col of COLLECTION_KEYS) {
    const dArr = (desktop[col] as unknown as Record<string, unknown>[]) ?? [];
    const iArr = (incoming[col] as unknown as Record<string, unknown>[]) ?? [];
    const dMap = new Map(dArr.map((r) => [getRecordId(col, r), normalizeForDiff(col, r)]));
    const iMap = new Map(iArr.map((r) => [getRecordId(col, r), normalizeForDiff(col, r)]));
    const allIds = new Set<string>([...dMap.keys(), ...iMap.keys()]);

    for (const id of allIds) {
      if (!id) continue;
      const dRec = dMap.get(id);
      const iRec = iMap.get(id);
      if (dRec && !iRec) {
        diffs.push({
          key: `${col}:${id}`,
          collection: col,
          id,
          label: getRecordLabel(col, dRec),
          status: 'ONLY_ON_DESKTOP',
          desktopRecord: dRec,
          importRecord: null,
          resolution: 'DESKTOP',
        });
      } else if (!dRec && iRec) {
        diffs.push({
          key: `${col}:${id}`,
          collection: col,
          id,
          label: getRecordLabel(col, iRec),
          status: 'ONLY_ON_IMPORT',
          desktopRecord: null,
          importRecord: iRec,
          resolution: 'IMPORT',
        });
      } else if (dRec && iRec) {
        if (stableStringify(dRec) !== stableStringify(iRec)) {
          diffs.push({
            key: `${col}:${id}`,
            collection: col,
            id,
            label: getRecordLabel(col, iRec),
            status: 'MODIFIED',
            desktopRecord: dRec,
            importRecord: iRec,
            resolution: 'IMPORT',
          });
        }
      }
    }
  }
  return diffs;
}

export function applySnapshotDiff(store: RelateMeStore, diffs: SyncDiffItem[]): RelateMeStore {
  const next: RelateMeStore = {
    ...store,
    spaces: [...store.spaces],
    trees: [...store.trees],
    persons: [...store.persons],
    privateContacts: [...store.privateContacts],
    relationships: [...store.relationships],
    customTemplates: [...store.customTemplates],
    callingNames: [...store.callingNames],
    events: [...store.events],
    memories: [...store.memories],
    lendingRecords: [...store.lendingRecords],
  };

  for (const item of diffs) {
    // SKIP leaves the local record completely untouched
    if (item.resolution === 'SKIP') continue;
    const col = item.collection;
    const arr = (next as unknown as Record<string, Record<string, unknown>[]>)[col];
    const idx = arr.findIndex((r) => getRecordId(col, r) === item.id);
    const chosen = item.resolution === 'DESKTOP' ? item.desktopRecord : item.importRecord;

    if (chosen === null || chosen === undefined) {
      if (idx >= 0) arr.splice(idx, 1);
    } else if (idx >= 0) {
      arr[idx] = chosen as Record<string, unknown>;
    } else {
      arr.push(chosen as Record<string, unknown>);
    }
  }

  if (next.spaces.length > 0 && !next.spaces.some((s) => s.id === next.activeSpaceId)) {
    next.activeSpaceId = next.spaces[0].id;
  }
  const spaceTrees = next.trees.filter((t) => t.spaceId === next.activeSpaceId);
  if (spaceTrees.length > 0 && !spaceTrees.some((t) => t.id === next.activeTreeId)) {
    next.activeTreeId = spaceTrees[0].id;
  }
  return next;
}

/**
 * Non-blocking referential integrity check matching Android LanSyncDiffEngine.
 */
export function computeIntegrityWarnings(
  spaces: FamilySpace[],
  trees: FamilyTree[],
  persons: Person[],
  relationships: Relationship[],
  privateContacts: {personId: string; spaceId: string}[],
  events?: FamilyEvent[],
  memories?: FamilyMemory[],
  lendingRecords?: LendingRecord[],
): string[] {
  const warnings: string[] = [];
  const spaceIds = new Set(spaces.map((s) => s.id));
  const treeIds = new Set(trees.map((t) => t.id));
  const personIds = new Set(persons.map((p) => p.id));

  const orphanTrees = trees.filter((t) => t.spaceId && !spaceIds.has(t.spaceId)).length;
  if (orphanTrees > 0) {
    warnings.push(`${orphanTrees} tree(s) reference a missing family space.`);
  }
  const missingParentTrees = trees.filter(
    (t) => t.parentTreeId && !treeIds.has(t.parentTreeId),
  ).length;
  if (missingParentTrees > 0) {
    warnings.push(`${missingParentTrees} sub-tree(s) reference a missing parent tree.`);
  }
  const orphanPersons = persons.filter((p) => p.spaceId && !spaceIds.has(p.spaceId)).length;
  if (orphanPersons > 0) {
    warnings.push(`${orphanPersons} person profile(s) reference a missing family space.`);
  }
  const orphanRels = relationships.filter(
    (r) => !personIds.has(r.personAId) || !personIds.has(r.personBId),
  ).length;
  if (orphanRels > 0) {
    warnings.push(`${orphanRels} relationship link(s) reference a missing person.`);
  }
  const orphanContacts = privateContacts.filter((c) => !personIds.has(c.personId)).length;
  if (orphanContacts > 0) {
    warnings.push(`${orphanContacts} private contact(s) reference a missing person.`);
  }
  if (events) {
    const orphanEvents = events.filter(
      (e) => e.personIds.some((pid) => pid && !personIds.has(pid)),
    ).length;
    if (orphanEvents > 0) warnings.push(`${orphanEvents} event(s) link to a missing person.`);
  }
  if (memories) {
    const orphanMemories = memories.filter(
      (m) => m.personIds.some((pid) => pid && !personIds.has(pid)),
    ).length;
    if (orphanMemories > 0) warnings.push(`${orphanMemories} memory item(s) link to a missing person.`);
  }
  if (lendingRecords) {
    const orphanLending = lendingRecords.filter(
      (l) => l.personId && !personIds.has(l.personId),
    ).length;
    if (orphanLending > 0) warnings.push(`${orphanLending} lending record(s) link to a missing person.`);
  }

  return warnings;
}

export function downloadTextFile(filename: string, content: string) {
  const blob = new Blob([content], {type: 'application/json;charset=utf-8'});
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
  URL.revokeObjectURL(url);
}
