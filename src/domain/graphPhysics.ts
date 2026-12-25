import {
  BiologicalStatus,
  BirthOrder,
  PartnershipStatus,
  Person,
  Relationship,
  RelationshipType,
} from '../types/models';

export interface UnitWorldBounds {
  unitId: string;
  centerX: number;
  centerY: number;
  relMinX: number;
  relMaxX: number;
  relMinY: number;
  relMaxY: number;
}

export type FamilyBlockKind = 'SINGLE' | 'MARRIED_UNIT' | 'SIBLING_HOUSEHOLD';

export interface FamilyDisplayUnit {
  unitId: string;
  kind: FamilyBlockKind;
  isMarriedUnit: boolean;
  headPartnerA: Person;
  headPartnerB?: Person;
  unmarriedDependents: Person[];
  members: Person[];
  title: string;
  subtitle: string;
}

export interface SplitMemberOffset {
  x: number;
  y: number;
}

export interface SplitUnitLayout {
  unitId: string;
  memberOffsets: Record<string, SplitMemberOffset>;
  minLocalX: number;
  maxLocalX: number;
  minLocalY: number;
  maxLocalY: number;
}

export const CARD_W = 198;
export const CARD_H = 98;
export const CARD_HALF_W = CARD_W / 2;
export const CARD_HALF_H = CARD_H / 2;

export const COLLAPSED_BLOCK_W = 216;
export const COLLAPSED_BLOCK_H = 90;
export const COLLAPSED_HALF_W = COLLAPSED_BLOCK_W / 2;
export const COLLAPSED_HALF_H = COLLAPSED_BLOCK_H / 2;

export const CAPSULE_W = 158;
export const CAPSULE_H = 46;
export const CAPSULE_HALF_W = CAPSULE_W / 2;
export const CAPSULE_HALF_H = CAPSULE_H / 2;

const BIRTH_ORDER_RANK: Record<BirthOrder, number> = {
  [BirthOrder.ELDER]: 0,
  [BirthOrder.MIDDLE]: 1,
  [BirthOrder.YOUNGER]: 2,
  [BirthOrder.ONLY]: 3,
  [BirthOrder.UNKNOWN]: 4,
};

export function sortSiblingsByBirthOrder(list: Person[]): Person[] {
  return [...list].sort((a, b) => {
    const rankDiff = (BIRTH_ORDER_RANK[a.birthOrder] ?? 4) - (BIRTH_ORDER_RANK[b.birthOrder] ?? 4);
    if (rankDiff !== 0) return rankDiff;
    if (a.birthDate && b.birthDate) return a.birthDate.localeCompare(b.birthDate);
    return a.fullName.localeCompare(b.fullName);
  });
}

/**
 * Exact TypeScript port of Android GraphOverlapHelper.kt.
 * Resolves AABB overlaps between graph display units by pushing colliding
 * neighbors outward while keeping `pinnedUnitId` anchored in place.
 */
export function resolveOverlaps(
  units: UnitWorldBounds[],
  pinnedUnitId: string | null = null,
  minGapPx = 26,
  maxIterations = 40,
): Map<string, {x: number; y: number}> {
  const result = new Map<string, {x: number; y: number}>();
  if (units.length === 0) return result;
  if (units.length === 1) {
    result.set(units[0].unitId, {x: units[0].centerX, y: units[0].centerY});
    return result;
  }

  const n = units.length;
  const cx = units.map((u) => u.centerX);
  const cy = units.map((u) => u.centerY);
  const pinIdx = pinnedUnitId ? units.findIndex((u) => u.unitId === pinnedUnitId) : -1;
  const halfGap = Math.max(0, minGapPx / 2);

  for (let iter = 0; iter < maxIterations; iter++) {
    let anyMoved = false;
    for (let i = 0; i < n; i++) {
      for (let j = i + 1; j < n; j++) {
        const ui = units[i];
        const uj = units[j];

        const aLeft = cx[i] + ui.relMinX - halfGap;
        const aRight = cx[i] + ui.relMaxX + halfGap;
        const aTop = cy[i] + ui.relMinY - halfGap;
        const aBottom = cy[i] + ui.relMaxY + halfGap;

        const bLeft = cx[j] + uj.relMinX - halfGap;
        const bRight = cx[j] + uj.relMaxX + halfGap;
        const bTop = cy[j] + uj.relMinY - halfGap;
        const bBottom = cy[j] + uj.relMaxY + halfGap;

        const overlapX = Math.min(aRight, bRight) - Math.max(aLeft, bLeft);
        const overlapY = Math.min(aBottom, bBottom) - Math.max(aTop, bTop);

        if (overlapX > 0.5 && overlapY > 0.5) {
          anyMoved = true;

          const aCenterX = (aLeft + aRight) / 2;
          const aCenterY = (aTop + aBottom) / 2;
          const bCenterX = (bLeft + bRight) / 2;
          const bCenterY = (bTop + bBottom) / 2;

          let dx = bCenterX - aCenterX;
          let dy = bCenterY - aCenterY;
          if (Math.abs(dx) < 0.01 && Math.abs(dy) < 0.01) {
            const angle = (i + 1) * 2.39996;
            dx = Math.cos(angle);
            dy = Math.sin(angle);
          }

          let sepX = 0;
          let sepY = 0;
          if (overlapX <= overlapY) {
            sepX = (dx >= 0 ? 1 : -1) * (overlapX + 1);
          } else {
            sepY = (dy >= 0 ? 1 : -1) * (overlapY + 1);
          }

          let weightA: number;
          let weightB: number;
          if (i === pinIdx) {
            weightA = 0;
            weightB = 1;
          } else if (j === pinIdx) {
            weightA = 1;
            weightB = 0;
          } else if (pinIdx >= 0) {
            const pinX = cx[pinIdx];
            const pinY = cy[pinIdx];
            const distA = (aCenterX - pinX) ** 2 + (aCenterY - pinY) ** 2;
            const distB = (bCenterX - pinX) ** 2 + (bCenterY - pinY) ** 2;
            if (distA <= distB) {
              weightA = 0.15;
              weightB = 0.85;
            } else {
              weightA = 0.85;
              weightB = 0.15;
            }
          } else {
            weightA = 0.5;
            weightB = 0.5;
          }

          cx[i] -= sepX * weightA;
          cy[i] -= sepY * weightA;
          cx[j] += sepX * weightB;
          cy[j] += sepY * weightB;
        }
      }
    }
    if (!anyMoved) break;
  }

  for (let i = 0; i < n; i++) {
    result.set(units[i].unitId, {x: cx[i], y: cy[i]});
  }
  return result;
}

function shortName(p: Person): string {
  return (p.nickname || p.fullName.split(' ')[0] || p.fullName).trim();
}

/**
 * Groups married couples (and their unmarried child dependents who have no
 * spouse of their own) into collapsible FamilyBlock units — matching Android
 * CoupleGroupingHelper.
 */
export function buildFamilyDisplayUnits(
  persons: Person[],
  relationships: Relationship[],
): FamilyDisplayUnit[] {
  const personById = new Map(persons.map((p) => [p.id, p]));
  const marriedPartners = new Map<string, string>();
  const childrenByParent = new Map<string, Set<string>>();
  const parentsByChild = new Map<string, Set<string>>();

  for (const rel of relationships) {
    if (!personById.has(rel.personAId) || !personById.has(rel.personBId)) continue;
    if (
      rel.type === RelationshipType.PARTNERSHIP &&
      (rel.partnershipStatus === PartnershipStatus.MARRIED ||
        rel.partnershipStatus === PartnershipStatus.WIDOWED ||
        rel.partnershipStatus === PartnershipStatus.NONE)
    ) {
      if (!marriedPartners.has(rel.personAId) && !marriedPartners.has(rel.personBId)) {
        marriedPartners.set(rel.personAId, rel.personBId);
        marriedPartners.set(rel.personBId, rel.personAId);
      }
    } else if (rel.type === RelationshipType.PARENT_CHILD) {
      const children = childrenByParent.get(rel.personAId) ?? new Set<string>();
      children.add(rel.personBId);
      childrenByParent.set(rel.personAId, children);

      const parents = parentsByChild.get(rel.personBId) ?? new Set<string>();
      parents.add(rel.personAId);
      parentsByChild.set(rel.personBId, parents);
    }
  }

  const assigned = new Set<string>();
  const units: FamilyDisplayUnit[] = [];

  // 1. Married couple units (+ unmarried dependents belonging solely to them)
  for (const p of persons) {
    if (assigned.has(p.id)) continue;
    const partnerId = marriedPartners.get(p.id);
    if (!partnerId || assigned.has(partnerId)) continue;
    const partner = personById.get(partnerId);
    if (!partner) continue;

    assigned.add(p.id);
    assigned.add(partner.id);

    const coupleIds = new Set([p.id, partner.id]);
    const depIds = new Set<string>();
    for (const cid of [
      ...(childrenByParent.get(p.id) ?? []),
      ...(childrenByParent.get(partner.id) ?? []),
    ]) {
      if (assigned.has(cid)) continue;
      if (marriedPartners.has(cid)) continue;
      const childParents = parentsByChild.get(cid);
      if (childParents && [...childParents].every((pid) => coupleIds.has(pid))) {
        depIds.add(cid);
      }
    }

    const dependents = sortSiblingsByBirthOrder(
      [...depIds].map((id) => personById.get(id)!).filter(Boolean),
    );
    dependents.forEach((d) => assigned.add(d.id));

    const members = [p, partner, ...dependents];
    const unitId = `block_${[p.id, partner.id].sort().join('_')}`;
    units.push({
      unitId,
      kind: 'MARRIED_UNIT',
      isMarriedUnit: true,
      headPartnerA: p,
      headPartnerB: partner,
      unmarriedDependents: dependents,
      members,
      title: `${shortName(p)} & ${shortName(partner)}`,
      subtitle:
        dependents.length > 0
          ? `${members.length} members · ${dependents.length} child${dependents.length === 1 ? '' : 'ren'}`
          : 'Couple · Tap to split',
    });
  }

  // 2. Remaining singles
  for (const p of persons) {
    if (assigned.has(p.id)) continue;
    assigned.add(p.id);
    units.push({
      unitId: `single_${p.id}`,
      kind: 'SINGLE',
      isMarriedUnit: false,
      headPartnerA: p,
      unmarriedDependents: [],
      members: [p],
      title: p.fullName,
      subtitle: p.occupation || p.city || (p.living ? 'Living' : 'Deceased'),
    });
  }

  return units;
}

/**
 * Computes local coordinates for an expanded (split) Family Block enclosure,
 * laying spouses side-by-side and unmarried dependents in rows beneath.
 */
export function computeSplitUnitLayout(unit: FamilyDisplayUnit): SplitUnitLayout {
  const memberOffsets: Record<string, SplitMemberOffset> = {};
  const spouseGap = 248;
  const childGapX = 216;
  const rowGapY = 128;

  if (unit.isMarriedUnit && unit.headPartnerB) {
    memberOffsets[unit.headPartnerA.id] = {x: -spouseGap / 2, y: 0};
    memberOffsets[unit.headPartnerB.id] = {x: spouseGap / 2, y: 0};
  } else {
    memberOffsets[unit.headPartnerA.id] = {x: 0, y: 0};
  }

  const deps = unit.unmarriedDependents;
  if (deps.length > 0) {
    const maxPerRow = Math.min(4, deps.length);
    const rows: Person[][] = [];
    for (let i = 0; i < deps.length; i += maxPerRow) {
      rows.push(deps.slice(i, i + maxPerRow));
    }
    const baseY = unit.isMarriedUnit ? rowGapY : 0;
    rows.forEach((row, rIdx) => {
      const rowW = (row.length - 1) * childGapX;
      row.forEach((dep, cIdx) => {
        memberOffsets[dep.id] = {
          x: -rowW / 2 + cIdx * childGapX,
          y: baseY + rIdx * (CARD_H + 34),
        };
      });
    });
  }

  const coords = Object.values(memberOffsets);
  const padX = 26;
  const padTop = 48;
  const padBottom = 26;
  const minLocalX = Math.min(...coords.map((c) => c.x)) - CARD_HALF_W - padX;
  const maxLocalX = Math.max(...coords.map((c) => c.x)) + CARD_HALF_W + padX;
  const minLocalY = Math.min(...coords.map((c) => c.y)) - CARD_HALF_H - padTop;
  const maxLocalY = Math.max(...coords.map((c) => c.y)) + CARD_HALF_H + padBottom;

  return {unitId: unit.unitId, memberOffsets, minLocalX, maxLocalX, minLocalY, maxLocalY};
}

export function computeUnitBounds(
  unit: FamilyDisplayUnit,
  pos: {x: number; y: number},
  isSplit: boolean,
  splitLayout: SplitUnitLayout | undefined,
  isNetworkCapsules: boolean,
): UnitWorldBounds {
  if (isSplit && splitLayout && unit.members.length > 1) {
    return {
      unitId: unit.unitId,
      centerX: pos.x,
      centerY: pos.y,
      relMinX: splitLayout.minLocalX,
      relMaxX: splitLayout.maxLocalX,
      relMinY: splitLayout.minLocalY,
      relMaxY: splitLayout.maxLocalY,
    };
  }
  if (unit.members.length > 1) {
    return {
      unitId: unit.unitId,
      centerX: pos.x,
      centerY: pos.y,
      relMinX: -COLLAPSED_HALF_W,
      relMaxX: COLLAPSED_HALF_W,
      relMinY: -COLLAPSED_HALF_H,
      relMaxY: COLLAPSED_HALF_H,
    };
  }
  const hw = isNetworkCapsules ? CAPSULE_HALF_W : CARD_HALF_W;
  const hh = isNetworkCapsules ? CAPSULE_HALF_H : CARD_HALF_H;
  return {
    unitId: unit.unitId,
    centerX: pos.x,
    centerY: pos.y,
    relMinX: -hw,
    relMaxX: hw,
    relMinY: -hh,
    relMaxY: hh,
  };
}

/**
 * Computes initial deterministic positions for FamilyDisplayUnits matching
 * Android FamilyTreesScreen.kt (generational rows for Classic Tree, elliptical
 * relation rings for Network Ring).
 */
export function computeInitialUnitPositions(
  units: FamilyDisplayUnit[],
  relationships: Relationship[],
  focalPersonId: string,
  isNetworkRing: boolean,
): Map<string, {x: number; y: number}> {
  const pos = new Map<string, {x: number; y: number}>();
  if (units.length === 0) return pos;

  const unitByPersonId = new Map<string, FamilyDisplayUnit>();
  for (const u of units) {
    for (const m of u.members) {
      unitByPersonId.set(m.id, u);
    }
  }
  const focalUnit = unitByPersonId.get(focalPersonId) ?? units[0];

  // Build unit-level adjacency
  const adj = new Map<string, Set<string>>();
  for (const rel of relationships) {
    const ua = unitByPersonId.get(rel.personAId);
    const ub = unitByPersonId.get(rel.personBId);
    if (!ua || !ub || ua.unitId === ub.unitId) continue;
    const sa = adj.get(ua.unitId) ?? new Set<string>();
    sa.add(ub.unitId);
    adj.set(ua.unitId, sa);
    const sb = adj.get(ub.unitId) ?? new Set<string>();
    sb.add(ua.unitId);
    adj.set(ub.unitId, sb);
  }

  if (isNetworkRing) {
    // Android FamilyTreesScreen placeSurroundingRings elliptical ratios
    pos.set(focalUnit.unitId, {x: 0, y: 0});
    const dist = new Map<string, number>([[focalUnit.unitId, 0]]);
    const queue = [focalUnit.unitId];
    while (queue.length > 0) {
      const curr = queue.shift()!;
      const d = dist.get(curr) ?? 0;
      for (const nxt of adj.get(curr) ?? []) {
        if (!dist.has(nxt)) {
          dist.set(nxt, d + 1);
          queue.push(nxt);
        }
      }
    }
    const others = units
      .filter((u) => u.unitId !== focalUnit.unitId)
      .sort((a, b) => (dist.get(a.unitId) ?? 99) - (dist.get(b.unitId) ?? 99));

    const ringRadii = [
      {rx: 235, ry: 165},
      {rx: 425, ry: 295},
      {rx: 615, ry: 420},
    ];

    others.forEach((unit, idx) => {
      let countInRing: number;
      let idxInRing: number;
      let rx: number;
      let ry: number;
      if (idx < 6) {
        countInRing = Math.min(6, others.length);
        idxInRing = idx;
        rx = ringRadii[0].rx;
        ry = ringRadii[0].ry;
      } else if (idx < 18) {
        countInRing = Math.min(12, others.length - 6);
        idxInRing = idx - 6;
        rx = ringRadii[1].rx;
        ry = ringRadii[1].ry;
      } else {
        countInRing = Math.max(1, others.length - 18);
        idxInRing = idx - 18;
        rx = ringRadii[2].rx;
        ry = ringRadii[2].ry;
      }
      let angle: number;
      if (countInRing === 1) angle = 0;
      else if (countInRing === 2) angle = idxInRing === 0 ? Math.PI : 0;
      else if (countInRing === 4) angle = (-3 * Math.PI) / 4 + (idxInRing * Math.PI) / 2;
      else angle = (2 * Math.PI * idxInRing) / countInRing - Math.PI / 2;

      pos.set(unit.unitId, {x: rx * Math.cos(angle), y: ry * Math.sin(angle)});
    });
    return pos;
  }

  // Traditional Tree: generational layers centered around origin (0, 0)
  const level = new Map<string, number>([[focalUnit.unitId, 0]]);
  const queue = [focalUnit.unitId];
  while (queue.length > 0) {
    const curr = queue.shift()!;
    const lv = level.get(curr) ?? 0;
    for (const rel of relationships) {
      const ua = unitByPersonId.get(rel.personAId);
      const ub = unitByPersonId.get(rel.personBId);
      if (!ua || !ub || ua.unitId === ub.unitId) continue;
      if (rel.type === RelationshipType.PARENT_CHILD) {
        if (ua.unitId === curr && !level.has(ub.unitId)) {
          level.set(ub.unitId, lv + 1);
          queue.push(ub.unitId);
        } else if (ub.unitId === curr && !level.has(ua.unitId)) {
          level.set(ua.unitId, lv - 1);
          queue.push(ua.unitId);
        }
      } else {
        const other = ua.unitId === curr ? ub.unitId : ub.unitId === curr ? ua.unitId : null;
        if (other && !level.has(other)) {
          level.set(other, lv);
          queue.push(other);
        }
      }
    }
  }

  const connectedRows = new Map<number, FamilyDisplayUnit[]>();
  const isolated: FamilyDisplayUnit[] = [];
  for (const u of units) {
    if (level.has(u.unitId)) {
      const lv = level.get(u.unitId)!;
      const arr = connectedRows.get(lv) ?? [];
      arr.push(u);
      connectedRows.set(lv, arr);
    } else {
      isolated.push(u);
    }
  }

  const sortedLevels = [...connectedRows.keys()].sort((a, b) => a - b);
  const hGap = 246;
  const vGap = 152;
  const totalH = (sortedLevels.length - 1) * vGap;

  let minConnX = 0;
  let maxConnX = 0;
  sortedLevels.forEach((lv, rIdx) => {
    const row = connectedRows.get(lv)!;
    const rowW = (row.length - 1) * hGap;
    const y = -totalH / 2 + rIdx * vGap;
    row.forEach((unit, cIdx) => {
      const x = -rowW / 2 + cIdx * hGap;
      pos.set(unit.unitId, {x, y});
      minConnX = Math.min(minConnX, x);
      maxConnX = Math.max(maxConnX, x);
    });
  });

  // Flank isolated units neatly along left/right sides (exact Android logic)
  if (isolated.length > 0) {
    const rightX = maxConnX + hGap * 1.15;
    const leftX = minConnX - hGap * 1.15;
    isolated.forEach((unit, idx) => {
      const isRight = idx % 2 === 0;
      const colIdx = Math.floor(idx / 2);
      const y = (colIdx - Math.floor(isolated.length / 4)) * (vGap * 0.85);
      pos.set(unit.unitId, {x: isRight ? rightX : leftX, y});
    });
  }

  return pos;
}

export function computeFitTransform(
  bounds: UnitWorldBounds[],
  viewW: number,
  viewH: number,
  minZoom = 0.35,
  maxZoom = 2.4,
): {zoom: number; pan: {x: number; y: number}} {
  if (bounds.length === 0 || viewW <= 0 || viewH <= 0) {
    return {zoom: 1, pan: {x: viewW / 2, y: viewH / 2}};
  }
  const minX = Math.min(...bounds.map((b) => b.centerX + b.relMinX));
  const maxX = Math.max(...bounds.map((b) => b.centerX + b.relMaxX));
  const minY = Math.min(...bounds.map((b) => b.centerY + b.relMinY));
  const maxY = Math.max(...bounds.map((b) => b.centerY + b.relMaxY));
  const contentW = Math.max(120, maxX - minX);
  const contentH = Math.max(120, maxY - minY);
  const availW = Math.max(120, viewW - 76);
  const availH = Math.max(120, viewH - 132);
  const fitZoom = Math.min(availW / contentW, availH / contentH, 1.05);
  const zoom = Math.max(minZoom, Math.min(maxZoom, fitZoom));
  const midX = (minX + maxX) / 2;
  const midY = (minY + maxY) / 2;
  return {
    zoom,
    pan: {x: viewW / 2 - midX * zoom, y: viewH / 2 - midY * zoom - 12},
  };
}

export function isNonBiologicalRel(rel: Relationship): boolean {
  return (
    (rel.type === RelationshipType.PARENT_CHILD &&
      rel.biologicalStatus !== BiologicalStatus.BIOLOGICAL &&
      rel.biologicalStatus !== BiologicalStatus.UNKNOWN) ||
    rel.partnershipStatus === PartnershipStatus.DIVORCED
  );
}

export interface RadialPlacement {
  person: Person;
  ringIndex: number;
  radiusPx: number;
  baseAngleRad: number;
  orbitSpeedMultiplier: number;
  directEdge: Relationship | undefined;
  neighborCount: number;
}

/**
 * Exact TypeScript port of Android CosmicTreeModesCanvas buildRadialPlacements().
 */
export function buildRadialPlacements(
  centerPerson: Person,
  visiblePersons: Person[],
  visibleRels: Relationship[],
  showAllInBranch: boolean,
  ring1Px: number,
  ring2Px: number,
  ring3Px: number,
): RadialPlacement[] {
  const others = visiblePersons.filter((p) => p.id !== centerPerson.id);
  if (others.length === 0) return [];
  const personById = new Map(visiblePersons.map((p) => [p.id, p]));
  const directEdgeByOtherId = new Map<string, Relationship>();
  const neighborCounts = new Map<string, number>();

  for (const rel of visibleRels) {
    neighborCounts.set(rel.personAId, (neighborCounts.get(rel.personAId) ?? 0) + 1);
    neighborCounts.set(rel.personBId, (neighborCounts.get(rel.personBId) ?? 0) + 1);
    if (rel.personAId === centerPerson.id && rel.personBId !== centerPerson.id) {
      if (!directEdgeByOtherId.has(rel.personBId)) directEdgeByOtherId.set(rel.personBId, rel);
    } else if (rel.personBId === centerPerson.id && rel.personAId !== centerPerson.id) {
      if (!directEdgeByOtherId.has(rel.personAId)) directEdgeByOtherId.set(rel.personAId, rel);
    }
  }

  const edgeOrder: Record<RelationshipType, number> = {
    [RelationshipType.PARTNERSHIP]: 0,
    [RelationshipType.PARENT_CHILD]: 1,
    [RelationshipType.GUARDIANSHIP]: 2,
    [RelationshipType.SIBLING_FALLBACK]: 3,
    [RelationshipType.CUSTOM]: 4,
  };

  const directNeighbors = sortSiblingsByBirthOrder(
    [...directEdgeByOtherId.keys()].map((id) => personById.get(id)!).filter(Boolean),
  ).sort((a, b) => {
    const ea = directEdgeByOtherId.get(a.id)?.type;
    const eb = directEdgeByOtherId.get(b.id)?.type;
    return (ea ? edgeOrder[ea] : 5) - (eb ? edgeOrder[eb] : 5);
  });

  let selectedList: Person[];
  if (!showAllInBranch && directNeighbors.length > 0) {
    selectedList = directNeighbors;
  } else {
    const adj = new Map<string, string[]>();
    for (const r of visibleRels) {
      const a = adj.get(r.personAId) ?? [];
      a.push(r.personBId);
      adj.set(r.personAId, a);
      const b = adj.get(r.personBId) ?? [];
      b.push(r.personAId);
      adj.set(r.personBId, b);
    }
    const depth = new Map<string, number>([[centerPerson.id, 0]]);
    const queue = [centerPerson.id];
    while (queue.length > 0) {
      const cur = queue.shift()!;
      const d = depth.get(cur) ?? 0;
      for (const nxt of adj.get(cur) ?? []) {
        if (!depth.has(nxt)) {
          depth.set(nxt, d + 1);
          queue.push(nxt);
        }
      }
    }
    selectedList = [...others].sort((a, b) => {
      const ka = (depth.get(a.id) ?? 99) * 2 + (directEdgeByOtherId.has(a.id) ? 0 : 1);
      const kb = (depth.get(b.id) ?? 99) * 2 + (directEdgeByOtherId.has(b.id) ? 0 : 1);
      if (ka !== kb) return ka - kb;
      return a.fullName.localeCompare(b.fullName);
    });
  }

  const ring1: Person[] = [];
  const ring2: Person[] = [];
  const ring3: Person[] = [];
  selectedList.forEach((p, idx) => {
    if (idx < 6) ring1.push(p);
    else if (idx < 16) ring2.push(p);
    else ring3.push(p);
  });

  const placements: RadialPlacement[] = [];
  const appendRing = (
    list: Person[],
    ringIndex: number,
    radiusPx: number,
    angleOffsetRad: number,
    speedMult: number,
  ) => {
    const count = Math.max(1, list.length);
    list.forEach((p, idx) => {
      placements.push({
        person: p,
        ringIndex,
        radiusPx,
        baseAngleRad: angleOffsetRad + (2 * Math.PI * idx) / count,
        orbitSpeedMultiplier: speedMult,
        directEdge: directEdgeByOtherId.get(p.id),
        neighborCount: neighborCounts.get(p.id) ?? 0,
      });
    });
  };

  appendRing(ring1, 1, ring1Px, -Math.PI / 2, 1.0);
  if (ring2.length > 0) appendRing(ring2, 2, ring2Px, -Math.PI / 2 + 0.3, -0.68);
  if (ring3.length > 0) appendRing(ring3, 3, ring3Px, -Math.PI / 2 + 0.15, 0.45);
  return placements;
}
