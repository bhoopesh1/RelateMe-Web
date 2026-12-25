import {calculateAge} from './kinshipEngine';
import {
  BiologicalStatus,
  FamilyEvent,
  FamilyMemory,
  FamilyTree,
  Gender,
  LendingRecord,
  PartnershipStatus,
  Person,
  Relationship,
  RelationshipType,
} from '../types/models';

/* -------------------------------------------------------------------------- */
/* LocationAutoFillHelper — 28 Indian States + 8 Union Territories + Aliases  */
/* -------------------------------------------------------------------------- */

const INDIAN_STATE_ALIASES = new Set<string>([
  // 28 States
  'andhra pradesh',
  'ap',
  'arunachal pradesh',
  'ar',
  'assam',
  'as',
  'bihar',
  'br',
  'chhattisgarh',
  'chattisgarh',
  'cg',
  'goa',
  'ga',
  'gujarat',
  'gj',
  'haryana',
  'hr',
  'himachal pradesh',
  'hp',
  'jharkhand',
  'jh',
  'karnataka',
  'ka',
  'bangalore',
  'bengaluru',
  'kerala',
  'kl',
  'madhya pradesh',
  'mp',
  'maharashtra',
  'mh',
  'mumbai',
  'pune',
  'manipur',
  'mn',
  'meghalaya',
  'ml',
  'mizoram',
  'mz',
  'nagaland',
  'nl',
  'odisha',
  'orissa',
  'od',
  'or',
  'punjab',
  'pb',
  'rajasthan',
  'rj',
  'sikkim',
  'sk',
  'tamil nadu',
  'tamilnadu',
  'tn',
  'chennai',
  'madurai',
  'coimbatore',
  'telangana',
  'ts',
  'tg',
  'hyderabad',
  'tripura',
  'tr',
  'uttar pradesh',
  'up',
  'uttarakhand',
  'uttaranchal',
  'uk',
  'west bengal',
  'wb',
  'kolkata',
  // 8 Union Territories
  'andaman and nicobar islands',
  'andaman & nicobar',
  'andaman and nicobar',
  'an',
  'chandigarh',
  'ch',
  'dadra and nagar haveli and daman and diu',
  'dadra and nagar haveli',
  'daman and diu',
  'dd',
  'dn',
  'delhi',
  'new delhi',
  'nct of delhi',
  'dl',
  'jammu and kashmir',
  'jammu & kashmir',
  'jk',
  'ladakh',
  'la',
  'lakshadweep',
  'ld',
  'puducherry',
  'pondicherry',
  'py',
]);

export function isIndianStateOrUt(rawState: string): boolean {
  const normalized = rawState.trim().toLowerCase().replace(/\s+/g, ' ');
  if (!normalized) return false;
  return INDIAN_STATE_ALIASES.has(normalized);
}

export function autoFillCountryFromState(stateInput: string, currentCountry: string): string {
  if (currentCountry.trim()) return currentCountry;
  return isIndianStateOrUt(stateInput) ? 'India' : currentCountry;
}

/* -------------------------------------------------------------------------- */
/* AgeCalculationHelper — Exact DOB age or manual ±1 range (e.g. 53 -> 52-54) */
/* -------------------------------------------------------------------------- */

export function formatAgeDisplay(
  birthDate: string,
  deathDate?: string,
  manualAge?: number | null,
): string {
  const exact = calculateAge(birthDate, deathDate);
  if (exact !== null) return String(exact);
  if (typeof manualAge === 'number' && Number.isFinite(manualAge) && manualAge >= 0) {
    const rounded = Math.round(manualAge);
    const low = Math.max(0, rounded - 1);
    const high = rounded + 1;
    return `${low}-${high}`;
  }
  return '';
}

/* -------------------------------------------------------------------------- */
/* PersonNameDisambiguator — unique names, (Tree), or (Wife/Husband: Name)    */
/* -------------------------------------------------------------------------- */

function getSpouseDescriptor(
  person: Person,
  allPersonsMap: Map<string, Person>,
  relationships: Relationship[],
): string | null {
  const partnerRel = relationships.find(
    (r) =>
      r.type === RelationshipType.PARTNERSHIP &&
      (r.personAId === person.id || r.personBId === person.id),
  );
  if (!partnerRel) return null;
  const spouseId = partnerRel.personAId === person.id ? partnerRel.personBId : partnerRel.personAId;
  const spouse = allPersonsMap.get(spouseId);
  if (!spouse) return null;

  const isDivorced =
    partnerRel.partnershipStatus === PartnershipStatus.DIVORCED ||
    partnerRel.partnershipStatus === PartnershipStatus.SEPARATED;
  const prefix =
    spouse.gender === Gender.FEMALE
      ? 'Wife'
      : spouse.gender === Gender.MALE
        ? 'Husband'
        : 'Spouse';
  const tags: string[] = [];
  if (!spouse.living) tags.push('Late');
  if (isDivorced) tags.push('Divorced');
  const qualifier = tags.length > 0 ? `${tags.join(' ')} ` : '';
  return `${prefix}: ${qualifier}${spouse.nickname || spouse.fullName}`;
}

export function disambiguatePersonNames(
  persons: Person[],
  trees: FamilyTree[],
  relationships: Relationship[],
): Map<string, string> {
  const result = new Map<string, string>();
  const personMap = new Map(persons.map((p) => [p.id, p]));
  const byName = new Map<string, Person[]>();

  for (const p of persons) {
    const key = p.fullName.trim().toLowerCase();
    const list = byName.get(key) || [];
    list.push(p);
    byName.set(key, list);
  }

  const primaryTreeForPerson = (pid: string): FamilyTree | undefined =>
    trees.find((t) => !t.archived && t.personIds.includes(pid)) ||
    trees.find((t) => t.personIds.includes(pid));

  for (const group of byName.values()) {
    if (group.length === 1) {
      result.set(group[0].id, group[0].fullName);
      continue;
    }

    const treeIds = new Set(group.map((p) => primaryTreeForPerson(p.id)?.id || ''));
    const allSameTree = treeIds.size <= 1;

    for (const p of group) {
      if (!allSameTree) {
        const t = primaryTreeForPerson(p.id);
        result.set(p.id, t ? `${p.fullName} (${t.treeName})` : p.fullName);
      } else {
        const spouseInfo = getSpouseDescriptor(p, personMap, relationships);
        if (spouseInfo) {
          result.set(p.id, `${p.fullName} (${spouseInfo})`);
        } else if (p.city) {
          result.set(p.id, `${p.fullName} (${p.city})`);
        } else {
          result.set(p.id, p.fullName);
        }
      }
    }
  }

  return result;
}

export function formatCoupleTitle(
  personA: Person,
  personB: Person,
  partnershipStatus: PartnershipStatus,
): string {
  const aName = personA.living ? personA.nickname || personA.fullName : `Late ${personA.nickname || personA.fullName}`;
  const bName = personB.living ? personB.nickname || personB.fullName : `Late ${personB.nickname || personB.fullName}`;
  if (partnershipStatus === PartnershipStatus.DIVORCED) {
    return `${aName} & ${bName} (Divorced)`;
  }
  if (partnershipStatus === PartnershipStatus.SEPARATED) {
    return `${aName} & ${bName} (Separated)`;
  }
  return `${aName} & ${bName}`;
}

/* -------------------------------------------------------------------------- */
/* Cycle Guard — reject ancestor/descendant loops on PARENT_CHILD links       */
/* -------------------------------------------------------------------------- */

export function wouldCreateParentCycle(
  parentId: string,
  childId: string,
  relationships: Relationship[],
  ignoreRelId?: string,
): boolean {
  if (!parentId || !childId) return false;
  if (parentId === childId) return true;

  // Walk downward from childId through PARENT_CHILD edges; if parentId is reachable, adding parentId -> childId creates a cycle.
  const childrenMap = new Map<string, string[]>();
  for (const r of relationships) {
    if (r.id === ignoreRelId) continue;
    if (r.type !== RelationshipType.PARENT_CHILD) continue;
    const list = childrenMap.get(r.personAId) || [];
    list.push(r.personBId);
    childrenMap.set(r.personAId, list);
  }

  const visited = new Set<string>();
  const stack: string[] = [childId];
  while (stack.length > 0) {
    const curr = stack.pop()!;
    if (curr === parentId) return true;
    if (visited.has(curr)) continue;
    visited.add(curr);
    const nexts = childrenMap.get(curr);
    if (nexts) {
      for (const n of nexts) {
        if (!visited.has(n)) stack.push(n);
      }
    }
  }
  return false;
}

/* -------------------------------------------------------------------------- */
/* Deletion Impact Preview                                                    */
/* -------------------------------------------------------------------------- */

export interface DeletionImpact {
  relationships: number;
  trees: number;
  events: number;
  memories: number;
  lendingRecords: number;
}

export function getDeletionImpact(
  personId: string,
  relationships: Relationship[],
  trees: FamilyTree[],
  events: FamilyEvent[],
  memories: FamilyMemory[],
  lendingRecords: LendingRecord[],
): DeletionImpact {
  return {
    relationships: relationships.filter((r) => r.personAId === personId || r.personBId === personId).length,
    trees: trees.filter((t) => t.personIds.includes(personId)).length,
    events: events.filter((e) => e.personIds.includes(personId)).length,
    memories: memories.filter((m) => m.personIds.includes(personId)).length,
    lendingRecords: lendingRecords.filter((l) => l.personId === personId).length,
  };
}

/* -------------------------------------------------------------------------- */
/* SiblingAutoLinkPlanner — propagate non-STEP parents to a new sibling       */
/* -------------------------------------------------------------------------- */

export interface PlannedParentLink {
  parentId: string;
  childId: string;
  biologicalStatus: BiologicalStatus;
}

export function planSiblingAutoLinks(
  newChildId: string,
  siblingTargetId: string,
  relationships: Relationship[],
): PlannedParentLink[] {
  if (!newChildId || !siblingTargetId || newChildId === siblingTargetId) return [];

  const existingParentsOfNew = new Set(
    relationships
      .filter((r) => r.type === RelationshipType.PARENT_CHILD && r.personBId === newChildId)
      .map((r) => r.personAId),
  );

  const planned: PlannedParentLink[] = [];
  const seen = new Set<string>();

  for (const r of relationships) {
    if (r.type !== RelationshipType.PARENT_CHILD) continue;
    if (r.personBId !== siblingTargetId) continue;
    // Exclude STEP parents matching SiblingAutoLinkPlanner.kt
    if (r.biologicalStatus === BiologicalStatus.STEP) continue;
    if (r.personAId === newChildId || existingParentsOfNew.has(r.personAId) || seen.has(r.personAId)) {
      continue;
    }
    seen.add(r.personAId);
    planned.push({
      parentId: r.personAId,
      childId: newChildId,
      biologicalStatus: r.biologicalStatus,
    });
  }

  return planned;
}
