import {
  AppDateFormat,
  BiologicalStatus,
  BirthOrder,
  EventType,
  FamilyEvent,
  Gender,
  KinshipPathResult,
  KinshipStep,
  Person,
  Relationship,
  RelationshipType,
} from '../types/models';

// Date helpers (strictly local calendar arithmetic, no UTC shift bugs)
export function parseIsoDate(iso: string): {year: number; month: number; day: number} | null {
  const trimmed = (iso || '').trim();
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(trimmed);
  if (!m) return null;
  const year = Number(m[1]);
  const month = Number(m[2]);
  const day = Number(m[3]);
  if (month < 1 || month > 12 || day < 1 || day > 31) return null;
  return {year, month, day};
}

export function formatDateByPreference(iso: string, fmt: AppDateFormat): string {
  const p = parseIsoDate(iso);
  if (!p) return iso || '—';
  const dd = String(p.day).padStart(2, '0');
  const mm = String(p.month).padStart(2, '0');
  const yyyy = String(p.year);
  switch (fmt) {
    case AppDateFormat.DD_MM_YYYY:
      return `${dd}/${mm}/${yyyy}`;
    case AppDateFormat.MM_DD_YYYY:
      return `${mm}/${dd}/${yyyy}`;
    case AppDateFormat.YYYY_MM_DD:
      return `${yyyy}-${mm}-${dd}`;
  }
}

export function calculateAge(birthDate: string, deathDate?: string): number | null {
  const b = parseIsoDate(birthDate);
  if (!b) return null;
  const endParts = deathDate ? parseIsoDate(deathDate) : null;
  const ref = endParts
    ? endParts
    : (() => {
        const now = new Date();
        return {year: now.getFullYear(), month: now.getMonth() + 1, day: now.getDate()};
      })();
  let age = ref.year - b.year;
  if (ref.month < b.month || (ref.month === b.month && ref.day < b.day)) {
    age -= 1;
  }
  return age >= 0 ? age : null;
}

export function daysUntilNextOccurrence(isoDate: string): number | null {
  const p = parseIsoDate(isoDate);
  if (!p) return null;
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  let target = new Date(today.getFullYear(), p.month - 1, p.day);
  target.setHours(0, 0, 0, 0);
  if (target.getTime() < today.getTime()) {
    target = new Date(today.getFullYear() + 1, p.month - 1, p.day);
  }
  return Math.round((target.getTime() - today.getTime()) / (1000 * 60 * 60 * 24));
}

export interface ComputedMilestone {
  id: string;
  title: string;
  type: EventType;
  date: string;
  daysAway: number;
  yearsCount: number | null;
  personIds: string[];
  notes: string;
  source: 'EVENT' | 'DERIVED';
}

export function computeUpcomingMilestones(
  persons: Person[],
  relationships: Relationship[],
  events: FamilyEvent[],
): ComputedMilestone[] {
  const items: ComputedMilestone[] = [];
  const currentYear = new Date().getFullYear();

  for (const ev of events) {
    const p = parseIsoDate(ev.date);
    if (!p) continue;
    const days = ev.recurringYearly
      ? daysUntilNextOccurrence(ev.date)
      : (() => {
          const today = new Date();
          today.setHours(0, 0, 0, 0);
          const t = new Date(p.year, p.month - 1, p.day);
          return Math.round((t.getTime() - today.getTime()) / (1000 * 60 * 60 * 24));
        })();
    if (days === null || (days < 0 && !ev.recurringYearly)) continue;
    items.push({
      id: ev.id,
      title: ev.title,
      type: ev.type,
      date: ev.date,
      daysAway: days,
      yearsCount: ev.recurringYearly ? currentYear + (days > 0 && p.month * 100 + p.day < (new Date().getMonth() + 1) * 100 + new Date().getDate() ? 1 : 0) - p.year : null,
      personIds: ev.personIds,
      notes: ev.notes,
      source: 'EVENT',
    });
  }

  // Derive birthdays & remembrance days from Person records
  const personMap = new Map(persons.map((p) => [p.id, p]));
  for (const person of persons) {
    if (person.living && person.birthDate) {
      const days = daysUntilNextOccurrence(person.birthDate);
      const bp = parseIsoDate(person.birthDate);
      if (days !== null && bp) {
        const alreadyListed = events.some(
          (e) => e.type === EventType.BIRTHDAY && e.personIds.includes(person.id),
        );
        if (!alreadyListed) {
          const nextAge =
            new Date().getFullYear() +
            (days > 0 && new Date(new Date().getFullYear(), bp.month - 1, bp.day) < new Date() ? 1 : 0) -
            bp.year;
          items.push({
            id: `derived-bday-${person.id}`,
            title: `${person.fullName}'s Birthday`,
            type: EventType.BIRTHDAY,
            date: person.birthDate,
            daysAway: days,
            yearsCount: nextAge > 0 ? nextAge : null,
            personIds: [person.id],
            notes: person.city ? `Lives in ${person.city}` : '',
            source: 'DERIVED',
          });
        }
      }
    }
    if (!person.living && person.deathDate) {
      const days = daysUntilNextOccurrence(person.deathDate);
      const dp = parseIsoDate(person.deathDate);
      if (days !== null && dp) {
        const alreadyListed = events.some(
          (e) => e.type === EventType.DEATH_ANNIVERSARY && e.personIds.includes(person.id),
        );
        if (!alreadyListed) {
          const years = Math.max(1, currentYear - dp.year);
          items.push({
            id: `derived-mem-${person.id}`,
            title: `In Memory of ${person.fullName}`,
            type: EventType.DEATH_ANNIVERSARY,
            date: person.deathDate,
            daysAway: days,
            yearsCount: years,
            personIds: [person.id],
            notes: 'Remembrance day',
            source: 'DERIVED',
          });
        }
      }
    }
  }

  // Derive wedding anniversaries from married partnerships with startDate
  for (const rel of relationships) {
    if (rel.type === RelationshipType.PARTNERSHIP && rel.startDate) {
      const pA = personMap.get(rel.personAId);
      const pB = personMap.get(rel.personBId);
      if (!pA || !pB) continue;
      const days = daysUntilNextOccurrence(rel.startDate);
      const sp = parseIsoDate(rel.startDate);
      if (days === null || !sp) continue;
      const alreadyListed = events.some(
        (e) =>
          e.type === EventType.WEDDING_ANNIVERSARY &&
          e.personIds.includes(pA.id) &&
          e.personIds.includes(pB.id),
      );
      if (!alreadyListed) {
        items.push({
          id: `derived-anniv-${rel.id}`,
          title: `${pA.nickname || pA.fullName.split(' ')[0]} & ${pB.nickname || pB.fullName.split(' ')[0]} Anniversary`,
          type: EventType.WEDDING_ANNIVERSARY,
          date: rel.startDate,
          daysAway: days,
          yearsCount: Math.max(1, currentYear - sp.year),
          personIds: [pA.id, pB.id],
          notes: rel.notes || '',
          source: 'DERIVED',
        });
      }
    }
  }

  return items.sort((a, b) => a.daysAway - b.daysAway);
}

// Graph adjacency builder & shortest-path BFS kinship resolver
interface AdjEdge {
  toId: string;
  rel: Relationship;
  direction: KinshipStep['direction'];
  label: string;
}

function buildAdjacency(
  persons: Person[],
  relationships: Relationship[],
): Map<string, AdjEdge[]> {
  const adj = new Map<string, AdjEdge[]>();
  const personMap = new Map(persons.map((p) => [p.id, p]));
  const add = (fromId: string, edge: AdjEdge) => {
    const list = adj.get(fromId) ?? [];
    list.push(edge);
    adj.set(fromId, list);
  };

  for (const rel of relationships) {
    const a = personMap.get(rel.personAId);
    const b = personMap.get(rel.personBId);
    if (!a || !b) continue;

    switch (rel.type) {
      case RelationshipType.PARENT_CHILD:
        // A is parent of B
        add(a.id, {
          toId: b.id,
          rel,
          direction: 'DOWN',
          label: b.gender === Gender.FEMALE ? 'Daughter' : b.gender === Gender.MALE ? 'Son' : 'Child',
        });
        add(b.id, {
          toId: a.id,
          rel,
          direction: 'UP',
          label: a.gender === Gender.FEMALE ? 'Mother' : a.gender === Gender.MALE ? 'Father' : 'Parent',
        });
        break;
      case RelationshipType.PARTNERSHIP:
        add(a.id, {
          toId: b.id,
          rel,
          direction: 'PARTNER',
          label: b.gender === Gender.FEMALE ? 'Wife' : b.gender === Gender.MALE ? 'Husband' : 'Partner',
        });
        add(b.id, {
          toId: a.id,
          rel,
          direction: 'PARTNER',
          label: a.gender === Gender.FEMALE ? 'Wife' : a.gender === Gender.MALE ? 'Husband' : 'Partner',
        });
        break;
      case RelationshipType.GUARDIANSHIP:
        add(a.id, {toId: b.id, rel, direction: 'WARD', label: 'Ward'});
        add(b.id, {toId: a.id, rel, direction: 'GUARDIAN', label: 'Guardian'});
        break;
      case RelationshipType.SIBLING_FALLBACK:
        add(a.id, {
          toId: b.id,
          rel,
          direction: 'SIBLING',
          label: b.gender === Gender.FEMALE ? 'Sister' : b.gender === Gender.MALE ? 'Brother' : 'Sibling',
        });
        add(b.id, {
          toId: a.id,
          rel,
          direction: 'SIBLING',
          label: a.gender === Gender.FEMALE ? 'Sister' : a.gender === Gender.MALE ? 'Brother' : 'Sibling',
        });
        break;
      case RelationshipType.CUSTOM:
        add(a.id, {
          toId: b.id,
          rel,
          direction: 'CUSTOM',
          label: rel.customForwardLabel || 'Connection',
        });
        add(b.id, {
          toId: a.id,
          rel,
          direction: 'CUSTOM',
          label: rel.symmetric ? rel.customForwardLabel || 'Connection' : rel.customInverseLabel || 'Connection',
        });
        break;
    }
  }
  return adj;
}

function classifyKinship(
  steps: KinshipStep[],
  personMap: Map<string, Person>,
  fromPerson: Person,
  toPerson: Person,
): {canonicalKey: string; englishLabel: string; explanation: string} {
  if (steps.length === 0) {
    return {canonicalKey: 'self', englishLabel: 'Self (You)', explanation: 'Same person'};
  }

  const dirs = steps.map((s) => s.direction);
  const pattern = dirs.join('>');
  const targetGender = toPerson.gender;
  const firstHopPerson = personMap.get(steps[0].toPersonId);
  const isElder = toPerson.birthOrder === BirthOrder.ELDER;
  const isYounger = toPerson.birthOrder === BirthOrder.YOUNGER;

  const explain = steps
    .map((s) => {
      const target = personMap.get(s.toPersonId);
      return `${s.stepLabel}${target ? ` (${target.nickname || target.fullName.split(' ')[0]})` : ''}`;
    })
    .join(' → ');

  if (pattern === 'UP') {
    if (targetGender === Gender.FEMALE) return {canonicalKey: 'mother', englishLabel: 'Mother', explanation: explain};
    if (targetGender === Gender.MALE) return {canonicalKey: 'father', englishLabel: 'Father', explanation: explain};
    return {canonicalKey: 'mother', englishLabel: 'Parent', explanation: explain};
  }
  if (pattern === 'DOWN') {
    if (targetGender === Gender.FEMALE) return {canonicalKey: 'daughter', englishLabel: 'Daughter', explanation: explain};
    if (targetGender === Gender.MALE) return {canonicalKey: 'son', englishLabel: 'Son', explanation: explain};
    return {canonicalKey: 'child', englishLabel: 'Child', explanation: explain};
  }
  if (pattern === 'PARTNER') {
    if (targetGender === Gender.FEMALE) return {canonicalKey: 'wife', englishLabel: 'Wife', explanation: explain};
    if (targetGender === Gender.MALE) return {canonicalKey: 'husband', englishLabel: 'Husband', explanation: explain};
    return {canonicalKey: 'partner', englishLabel: 'Spouse / Partner', explanation: explain};
  }
  if (pattern === 'UP>DOWN' || pattern === 'SIBLING') {
    if (targetGender === Gender.FEMALE) {
      if (isElder) return {canonicalKey: 'elder_sister', englishLabel: 'Elder Sister', explanation: explain};
      if (isYounger) return {canonicalKey: 'younger_sister', englishLabel: 'Younger Sister', explanation: explain};
      return {canonicalKey: 'elder_sister', englishLabel: 'Sister', explanation: explain};
    }
    if (targetGender === Gender.MALE) {
      if (isElder) return {canonicalKey: 'elder_brother', englishLabel: 'Elder Brother', explanation: explain};
      if (isYounger) return {canonicalKey: 'younger_brother', englishLabel: 'Younger Brother', explanation: explain};
      return {canonicalKey: 'elder_brother', englishLabel: 'Brother', explanation: explain};
    }
    return {canonicalKey: 'sibling', englishLabel: 'Sibling', explanation: explain};
  }
  if (pattern === 'UP>UP') {
    const viaMother = firstHopPerson?.gender === Gender.FEMALE;
    if (targetGender === Gender.FEMALE) {
      return {
        canonicalKey: viaMother ? 'maternal_grandmother' : 'paternal_grandmother',
        englishLabel: viaMother ? 'Maternal Grandmother' : 'Paternal Grandmother',
        explanation: explain,
      };
    }
    return {
      canonicalKey: viaMother ? 'maternal_grandfather' : 'paternal_grandfather',
      englishLabel: viaMother ? 'Maternal Grandfather' : 'Paternal Grandfather',
      explanation: explain,
    };
  }
  if (pattern === 'DOWN>DOWN') {
    return {
      canonicalKey: 'grandchild',
      englishLabel: targetGender === Gender.FEMALE ? 'Granddaughter' : targetGender === Gender.MALE ? 'Grandson' : 'Grandchild',
      explanation: explain,
    };
  }
  if (pattern === 'UP>UP>DOWN' || pattern === 'UP>SIBLING') {
    const viaMother = firstHopPerson?.gender === Gender.FEMALE;
    if (targetGender === Gender.FEMALE) {
      return {
        canonicalKey: viaMother ? 'maternal_aunt' : 'paternal_aunt',
        englishLabel: viaMother ? 'Maternal Aunt' : 'Paternal Aunt',
        explanation: explain,
      };
    }
    return {
      canonicalKey: viaMother ? 'maternal_uncle' : 'paternal_uncle',
      englishLabel: viaMother ? 'Maternal Uncle' : 'Paternal Uncle',
      explanation: explain,
    };
  }
  if (pattern === 'UP>UP>DOWN>DOWN' || pattern === 'UP>SIBLING>DOWN') {
    return {canonicalKey: 'cousin', englishLabel: 'Cousin', explanation: explain};
  }
  if (pattern === 'UP>DOWN>DOWN' || pattern === 'SIBLING>DOWN') {
    return {
      canonicalKey: 'nephew_niece',
      englishLabel: targetGender === Gender.FEMALE ? 'Niece' : targetGender === Gender.MALE ? 'Nephew' : 'Niece / Nephew',
      explanation: explain,
    };
  }
  if (pattern === 'UP>PARTNER') {
    return {
      canonicalKey: toPerson.gender === Gender.FEMALE ? 'mother' : 'father',
      englishLabel: `${toPerson.gender === Gender.FEMALE ? 'Stepmother' : 'Stepfather'} / Co-parent`,
      explanation: explain,
    };
  }
  if (pattern === 'PARTNER>UP') {
    return {
      canonicalKey: 'partner',
      englishLabel: targetGender === Gender.FEMALE ? 'Mother-in-Law' : targetGender === Gender.MALE ? 'Father-in-Law' : 'Parent-in-Law',
      explanation: explain,
    };
  }
  if (pattern === 'PARTNER>UP>DOWN' || pattern === 'PARTNER>SIBLING' || pattern === 'UP>DOWN>PARTNER' || pattern === 'SIBLING>PARTNER') {
    return {
      canonicalKey: 'sibling',
      englishLabel: targetGender === Gender.FEMALE ? 'Sister-in-Law' : targetGender === Gender.MALE ? 'Brother-in-Law' : 'Sibling-in-Law',
      explanation: explain,
    };
  }
  if (pattern === 'DOWN>PARTNER') {
    return {
      canonicalKey: 'child',
      englishLabel: targetGender === Gender.FEMALE ? 'Daughter-in-Law' : targetGender === Gender.MALE ? 'Son-in-Law' : 'Child-in-Law',
      explanation: explain,
    };
  }
  if (steps.length === 1 && steps[0].direction === 'CUSTOM') {
    return {canonicalKey: 'custom', englishLabel: steps[0].stepLabel, explanation: `${fromPerson.fullName} → ${steps[0].stepLabel} → ${toPerson.fullName}`};
  }

  return {
    canonicalKey: 'relative',
    englishLabel: `${steps.length}-hop Connection`,
    explanation: explain,
  };
}

export function findKinshipPath(
  fromPersonId: string,
  toPersonId: string,
  persons: Person[],
  relationships: Relationship[],
): KinshipPathResult | null {
  if (!fromPersonId || !toPersonId) return null;
  const personMap = new Map(persons.map((p) => [p.id, p]));
  const fromPerson = personMap.get(fromPersonId);
  const toPerson = personMap.get(toPersonId);
  if (!fromPerson || !toPerson) return null;
  if (fromPersonId === toPersonId) {
    return {
      fromPersonId,
      toPersonId,
      steps: [],
      canonicalKey: 'self',
      englishLabel: 'Self (You)',
      explanation: 'Same person',
    };
  }

  const adj = buildAdjacency(persons, relationships);
  const queue: {nodeId: string; path: KinshipStep[]}[] = [{nodeId: fromPersonId, path: []}];
  const visited = new Set<string>([fromPersonId]);

  while (queue.length > 0) {
    const current = queue.shift()!;
    if (current.path.length >= 8) continue;
    const neighbors = adj.get(current.nodeId) ?? [];
    for (const edge of neighbors) {
      if (visited.has(edge.toId)) continue;
      const step: KinshipStep = {
        fromPersonId: current.nodeId,
        toPersonId: edge.toId,
        relationshipId: edge.rel.id,
        direction: edge.direction,
        stepLabel: edge.label,
        biologicalStatus: edge.rel.biologicalStatus,
      };
      const nextPath = [...current.path, step];
      if (edge.toId === toPersonId) {
        const info = classifyKinship(nextPath, personMap, fromPerson, toPerson);
        return {
          fromPersonId,
          toPersonId,
          steps: nextPath,
          ...info,
        };
      }
      visited.add(edge.toId);
      queue.push({nodeId: edge.toId, path: nextPath});
    }
  }
  return null;
}

// Safe Natural-Language Relationship Description Parser (allowlisted kinship tokens, <= 8 hops)
const ALLOWED_TOKENS: Record<string, {label: string; gender?: Gender; type: RelationshipType; aIsParent?: boolean; bio?: BiologicalStatus}> = {
  mother: {label: 'Mother', gender: Gender.FEMALE, type: RelationshipType.PARENT_CHILD, aIsParent: false},
  mom: {label: 'Mother', gender: Gender.FEMALE, type: RelationshipType.PARENT_CHILD, aIsParent: false},
  amma: {label: 'Mother', gender: Gender.FEMALE, type: RelationshipType.PARENT_CHILD, aIsParent: false},
  father: {label: 'Father', gender: Gender.MALE, type: RelationshipType.PARENT_CHILD, aIsParent: false},
  dad: {label: 'Father', gender: Gender.MALE, type: RelationshipType.PARENT_CHILD, aIsParent: false},
  appa: {label: 'Father', gender: Gender.MALE, type: RelationshipType.PARENT_CHILD, aIsParent: false},
  parent: {label: 'Parent', type: RelationshipType.PARENT_CHILD, aIsParent: false},
  wife: {label: 'Wife', gender: Gender.FEMALE, type: RelationshipType.PARTNERSHIP},
  husband: {label: 'Husband', gender: Gender.MALE, type: RelationshipType.PARTNERSHIP},
  spouse: {label: 'Spouse', type: RelationshipType.PARTNERSHIP},
  partner: {label: 'Partner', type: RelationshipType.PARTNERSHIP},
  daughter: {label: 'Daughter', gender: Gender.FEMALE, type: RelationshipType.PARENT_CHILD, aIsParent: true},
  son: {label: 'Son', gender: Gender.MALE, type: RelationshipType.PARENT_CHILD, aIsParent: true},
  child: {label: 'Child', type: RelationshipType.PARENT_CHILD, aIsParent: true},
  sister: {label: 'Sister', gender: Gender.FEMALE, type: RelationshipType.SIBLING_FALLBACK},
  brother: {label: 'Brother', gender: Gender.MALE, type: RelationshipType.SIBLING_FALLBACK},
  sibling: {label: 'Sibling', type: RelationshipType.SIBLING_FALLBACK},
  mentor: {label: 'Mentor', type: RelationshipType.CUSTOM},
  friend: {label: 'Friend', type: RelationshipType.CUSTOM},
  colleague: {label: 'Colleague', type: RelationshipType.CUSTOM},
  guardian: {label: 'Guardian', type: RelationshipType.GUARDIANSHIP, aIsParent: false},
};

export interface ParsedChainStep {
  token: string;
  label: string;
  gender?: Gender;
  birthOrder?: BirthOrder;
  type: RelationshipType;
  aIsParent?: boolean;
}

export function parseRelativeSentence(input: string): {
  cleaned: string;
  steps: ParsedChainStep[];
  summary: string;
} {
  // Strip control characters and BiDi overrides
  const cleaned = input
    .replace(/[\u0000-\u001F\u007F\u202A-\u202E\u2066-\u2069]/g, '')
    .trim()
    .slice(0, 240);

  const lower = cleaned.toLowerCase();
  const words = lower
    .replace(/['’]s\b/g, '')
    .replace(/[^a-z\s]/g, ' ')
    .split(/\s+/)
    .filter(Boolean);

  const steps: ParsedChainStep[] = [];
  let pendingOrder: BirthOrder | undefined;

  for (const w of words) {
    if (steps.length >= 8) break;
    if (w === 'elder' || w === 'older' || w === 'big') {
      pendingOrder = BirthOrder.ELDER;
      continue;
    }
    if (w === 'younger' || w === 'little') {
      pendingOrder = BirthOrder.YOUNGER;
      continue;
    }
    const spec = ALLOWED_TOKENS[w];
    if (spec) {
      steps.push({
        token: w,
        label: pendingOrder === BirthOrder.ELDER ? `Elder ${spec.label}` : pendingOrder === BirthOrder.YOUNGER ? `Younger ${spec.label}` : spec.label,
        gender: spec.gender,
        birthOrder: pendingOrder,
        type: spec.type,
        aIsParent: spec.aIsParent,
      });
      pendingOrder = undefined;
    }
  }

  return {
    cleaned,
    steps,
    summary:
      steps.length > 0
        ? `You → ${steps.map((s) => s.label).join(' → ')}`
        : 'Try phrases like "my mother\'s younger sister" or "father\'s elder brother\'s son".',
  };
}
