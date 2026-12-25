import React, {useCallback, useEffect, useMemo, useRef, useState} from 'react';
import {
  Archive,
  ChevronDown,
  ChevronUp,
  Compass,
  GitBranch,
  GitMerge,
  Heart,
  Link2,
  Maximize2,
  Network,
  Pencil,
  Plus,
  Search,
  Sparkles,
  Trash2,
  UserPlus,
  Users,
  X,
  ZoomIn,
  ZoomOut,
} from 'lucide-react';
import {EDGE_COLORS, EDGE_LINE_STYLES, getConnectionSpec} from '../data/themes';
import {
  buildFamilyDisplayUnits,
  CAPSULE_H,
  CAPSULE_W,
  CARD_H,
  CARD_HALF_H,
  CARD_HALF_W,
  CARD_W,
  COLLAPSED_BLOCK_H,
  COLLAPSED_BLOCK_W,
  computeFitTransform,
  computeInitialUnitPositions,
  computeSplitUnitLayout,
  computeUnitBounds,
  FamilyDisplayUnit,
  isNonBiologicalRel,
  resolveOverlaps,
  SplitUnitLayout,
} from '../domain/graphPhysics';
import {calculateAge, findKinshipPath} from '../domain/kinshipEngine';
import {
  ConnectionStyleConfig,
  EdgeLineStyle,
  FamilySpace,
  FamilyTree,
  Person,
  Relationship,
  RelationshipType,
  TreeViewMode,
  VisualMode,
} from '../types/models';
import {CosmicOrbitCanvas} from './CosmicOrbitCanvas';
import {
  BlockLinkSelection,
  InspectSubTreesModal,
  LinkTwoBlocksModal,
} from './LinkTwoBlocksModal';
import {PersonAvatar} from './PersonAvatar';
import {SpaceSelectorPill} from './SpaceSelectorPill';

interface TreesViewProps {
  spaces?: FamilySpace[];
  activeSpace?: FamilySpace;
  onSwitchSpace?: (spaceId: string) => void;
  onCreateSpace?: () => void;
  trees: FamilyTree[];
  activeTreeId: string;
  onSelectTree: (treeId: string) => void;
  persons: Person[];
  relationships: Relationship[];
  perspectivePersonId: string;
  defaultVisualMode?: VisualMode;
  connectionStyles: ConnectionStyleConfig;
  privacyBlur: boolean;
  onOpenPerson: (personId: string) => void;
  onAddPerson: () => void;
  onOpenLinkRelation: (sourcePersonId?: string) => void;
  onOpenDescribe: () => void;
  onNewTree: () => void;
  onEditTree: (tree: FamilyTree) => void;
  onToggleArchiveTree: (treeId: string) => void;
  onDeleteTree: (treeId: string) => void;
  onAddExistingToTree: (treeId: string, personId: string) => void;
  onMergeTrees: (sourceTreeId: string, targetTreeId: string) => void;
  onConnectMarriage: (partnerAId: string, partnerBId: string, notes: string) => void;
  onCreateDirectRelation?: (rel: Omit<Relationship, 'id' | 'spaceId' | 'updatedAt'>) => void;
  onRemoveDirectConnection?: (personAId: string, personBId: string) => void;
  onEditRelationship?: (rel: Relationship) => void;
}

const MIN_ZOOM = 0.35;
const MAX_ZOOM = 2.4;

const TREE_VIEW_MODE_LABELS: [TreeViewMode, string][] = [
  [TreeViewMode.SINGLE_BRANCH, 'This Branch'],
  [TreeViewMode.FULL_NETWORK, 'Full Family Network'],
  [TreeViewMode.ANCESTOR_TREE, 'Ancestors'],
  [TreeViewMode.DESCENDANT_TREE, 'Descendants'],
];

const VISUAL_MODE_META: {mode: VisualMode; label: string; description: string}[] = [
  {
    mode: VisualMode.TRADITIONAL_TREE,
    label: 'Classic Tree',
    description: 'Archival pedigree cards in generational layers',
  },
  {
    mode: VisualMode.NETWORK_GRAPH,
    label: 'Network Ring',
    description: 'Rounded hub capsules arranged in relation rings',
  },
  {
    mode: VisualMode.STAR_ORBIT,
    label: 'Star Orbit',
    description: 'Central Sun & orbiting planets — tap a planet to view its own system',
  },
];

export const TreesView: React.FC<TreesViewProps> = ({
  spaces,
  activeSpace,
  onSwitchSpace,
  onCreateSpace,
  trees,
  activeTreeId,
  onSelectTree,
  persons,
  relationships,
  perspectivePersonId,
  defaultVisualMode,
  connectionStyles,
  privacyBlur,
  onOpenPerson,
  onAddPerson,
  onOpenLinkRelation,
  onOpenDescribe,
  onNewTree,
  onEditTree,
  onToggleArchiveTree,
  onDeleteTree,
  onAddExistingToTree,
  onMergeTrees,
  onConnectMarriage,
  onCreateDirectRelation,
  onRemoveDirectConnection,
  onEditRelationship,
}) => {
  const activeTree = trees.find((t) => t.id === activeTreeId) ?? trees[0] ?? null;
  const [viewMode, setViewMode] = useState<TreeViewMode>(TreeViewMode.FULL_NETWORK);
  const [visualMode, setVisualMode] = useState<VisualMode>(
    defaultVisualMode || VisualMode.TRADITIONAL_TREE,
  );
  const [isControlsExpanded, setIsControlsExpanded] = useState(false);
  const [manageMenuOpen, setManageMenuOpen] = useState(false);
  const [othersDropdownOpen, setOthersDropdownOpen] = useState(false);
  const [showArchived, setShowArchived] = useState(false);
  const [searchQuery, setSearchQuery] = useState('');

  // Android block-to-block linking state ("Linking from: X — tap any second block, or choose from list")
  const [linkingSource, setLinkingSource] = useState<BlockLinkSelection | null>(null);
  const [linkPairPending, setLinkPairPending] = useState<{
    source: BlockLinkSelection;
    target: BlockLinkSelection | null;
  } | null>(null);
  const [inspectSubTreesTarget, setInspectSubTreesTarget] = useState<{
    anchors: Person[];
    subTrees: FamilyTree[];
  } | null>(null);
  const linkModeActive = Boolean(linkingSource);
  const linkSourceId = linkingSource?.preferredPersonId ?? linkingSource?.unit.headPartnerA.id ?? null;

  // Split/expanded Family Block unit IDs + pre-split restore snapshot
  const [splitUnitIds, setSplitUnitIds] = useState<Set<string>>(new Set());
  const preSplitPositionsRef = useRef<Map<string, {x: number; y: number}>>(new Map());
  const didManualDragWhileSplitRef = useRef(false);

  // Manage dialogs
  const [showAddExistingModal, setShowAddExistingModal] = useState(false);
  const [showMergeModal, setShowMergeModal] = useState(false);
  const [mergeTargetId, setMergeTargetId] = useState('');
  const [showMarriageModal, setShowMarriageModal] = useState(false);
  const [partnerAId, setPartnerAId] = useState('');
  const [partnerBId, setPartnerBId] = useState('');
  const [marriageNotes, setMarriageNotes] = useState('');

  // Canvas viewport state (pan = screen coords of world origin (0, 0))
  const canvasRef = useRef<HTMLDivElement>(null);
  const [canvasSize, setCanvasSize] = useState({w: 960, h: 600});
  const [zoom, setZoom] = useState(1);
  const [pan, setPan] = useState({x: 480, y: 300});
  const [isPanning, setIsPanning] = useState(false);
  const [draggingUnitId, setDraggingUnitId] = useState<string | null>(null);
  const [animateNodes, setAnimateNodes] = useState(false);
  const viewportAnimRef = useRef<number | null>(null);
  const topStripDragY = useRef<number | null>(null);

  // Live draggable world positions per unitId
  const [unitPositions, setUnitPositions] = useState<Map<string, {x: number; y: number}>>(
    () => new Map(),
  );
  const unitPositionsRef = useRef<Map<string, {x: number; y: number}>>(new Map());
  useEffect(() => {
    unitPositionsRef.current = unitPositions;
  }, [unitPositions]);

  // Ref for canvas pan/drag tracking
  const panDragRef = useRef<{
    pointerId: number;
    startX: number;
    startY: number;
    origPanX: number;
    origPanY: number;
    captured: boolean;
  } | null>(null);

  const nodeDragRef = useRef<{
    pointerId: number;
    unitId: string;
    startClientX: number;
    startClientY: number;
    origUnitX: number;
    origUnitY: number;
    moved: boolean;
    captured: boolean;
  } | null>(null);
  const lastDragEndTimeRef = useRef(0);
  const lastFittedSizeRef = useRef<{w: number; h: number}>({w: 0, h: 0});

  const effectiveFocalId = persons.some((p) => p.id === perspectivePersonId)
    ? perspectivePersonId
    : activeTree?.referencePersonId && persons.some((p) => p.id === activeTree.referencePersonId)
      ? activeTree.referencePersonId
      : persons[0]?.id || '';

  // Measure canvas container
  useEffect(() => {
    const el = canvasRef.current;
    if (!el) return;
    const update = () => {
      const rect = el.getBoundingClientRect();
      if (rect.width > 0 && rect.height > 0) {
        setCanvasSize({w: rect.width, h: rect.height});
      }
    };
    update();
    const ro = new ResizeObserver(update);
    ro.observe(el);
    return () => ro.disconnect();
  }, [visualMode]);

  // Filter visible persons & relationships by TreeViewMode
  const visibleData = useMemo(() => {
    const personMap = new Map(persons.map((p) => [p.id, p]));
    let allowedIds = new Set<string>(persons.map((p) => p.id));

    if (
      viewMode === TreeViewMode.SINGLE_BRANCH &&
      activeTree &&
      activeTree.personIds.length > 0
    ) {
      allowedIds = new Set(activeTree.personIds.filter((id) => personMap.has(id)));
    } else if (viewMode === TreeViewMode.ANCESTOR_TREE && effectiveFocalId) {
      allowedIds = new Set([effectiveFocalId]);
      const queue = [effectiveFocalId];
      while (queue.length > 0) {
        const curr = queue.shift()!;
        for (const r of relationships) {
          if (
            r.type === RelationshipType.PARENT_CHILD &&
            r.personBId === curr &&
            !allowedIds.has(r.personAId)
          ) {
            allowedIds.add(r.personAId);
            queue.push(r.personAId);
          }
          if (
            r.type === RelationshipType.PARTNERSHIP &&
            (r.personAId === curr || r.personBId === curr)
          ) {
            const spouse = r.personAId === curr ? r.personBId : r.personAId;
            if (!allowedIds.has(spouse)) allowedIds.add(spouse);
          }
        }
      }
    } else if (viewMode === TreeViewMode.DESCENDANT_TREE && effectiveFocalId) {
      allowedIds = new Set([effectiveFocalId]);
      const queue = [effectiveFocalId];
      while (queue.length > 0) {
        const curr = queue.shift()!;
        for (const r of relationships) {
          if (
            r.type === RelationshipType.PARENT_CHILD &&
            r.personAId === curr &&
            !allowedIds.has(r.personBId)
          ) {
            allowedIds.add(r.personBId);
            queue.push(r.personBId);
          }
          if (
            r.type === RelationshipType.PARTNERSHIP &&
            (r.personAId === curr || r.personBId === curr)
          ) {
            const spouse = r.personAId === curr ? r.personBId : r.personAId;
            if (curr === effectiveFocalId && !allowedIds.has(spouse)) allowedIds.add(spouse);
          }
        }
      }
    }

    const visPersons = persons.filter((p) => allowedIds.has(p.id));
    const visRels = relationships.filter(
      (r) => allowedIds.has(r.personAId) && allowedIds.has(r.personBId),
    );
    return {visPersons, visRels};
  }, [persons, relationships, viewMode, activeTree, effectiveFocalId]);

  const isNetworkRing = visualMode === VisualMode.NETWORK_GRAPH;

  // Group married couples + unmarried dependents into FamilyDisplayUnits
  const displayUnits = useMemo(
    () => buildFamilyDisplayUnits(visibleData.visPersons, visibleData.visRels),
    [visibleData.visPersons, visibleData.visRels],
  );

  const splitLayoutsByUnitId = useMemo(() => {
    const map = new Map<string, SplitUnitLayout>();
    for (const u of displayUnits) {
      if (u.members.length > 1) {
        map.set(u.unitId, computeSplitUnitLayout(u));
      }
    }
    return map;
  }, [displayUnits]);

  const unitByPersonId = useMemo(() => {
    const map = new Map<string, FamilyDisplayUnit>();
    for (const u of displayUnits) {
      for (const m of u.members) map.set(m.id, u);
    }
    return map;
  }, [displayUnits]);

  // Smooth 160ms viewport animation (matching Android animateViewportTo)
  const animateViewportTo = useCallback(
    (targetZoom: number, targetPan: {x: number; y: number}) => {
      if (viewportAnimRef.current !== null) cancelAnimationFrame(viewportAnimRef.current);
      const clampedZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, targetZoom));
      const startZoom = Math.max(0.01, zoom);
      const startPan = pan;
      const midX = canvasSize.w / 2;
      const midY = canvasSize.h / 2;
      const startWorldMidX = (midX - startPan.x) / startZoom;
      const startWorldMidY = (midY - startPan.y) / startZoom;
      const endWorldMidX = (midX - targetPan.x) / clampedZoom;
      const endWorldMidY = (midY - targetPan.y) / clampedZoom;
      const startTime = performance.now();

      const step = (now: number) => {
        const rawT = Math.min(1, (now - startTime) / 160);
        const t = 1 - Math.pow(1 - rawT, 3);
        const curZoom = startZoom + (clampedZoom - startZoom) * t;
        const curWorldMidX = startWorldMidX + (endWorldMidX - startWorldMidX) * t;
        const curWorldMidY = startWorldMidY + (endWorldMidY - startWorldMidY) * t;
        setZoom(curZoom);
        setPan({x: midX - curWorldMidX * curZoom, y: midY - curWorldMidY * curZoom});
        if (rawT < 1) {
          viewportAnimRef.current = requestAnimationFrame(step);
        } else {
          viewportAnimRef.current = null;
        }
      };
      viewportAnimRef.current = requestAnimationFrame(step);
    },
    [zoom, pan, canvasSize.w, canvasSize.h],
  );

  const buildBoundsList = useCallback(
    (posMap: Map<string, {x: number; y: number}>, splitSet: Set<string>) =>
      displayUnits.map((u) =>
        computeUnitBounds(
          u,
          posMap.get(u.unitId) ?? {x: 0, y: 0},
          splitSet.has(u.unitId),
          splitLayoutsByUnitId.get(u.unitId),
          isNetworkRing,
        ),
      ),
    [displayUnits, splitLayoutsByUnitId, isNetworkRing],
  );

  const resetToFit = useCallback(
    (animate = false, overridePos?: Map<string, {x: number; y: number}>, overrideSplit?: Set<string>) => {
      const posMap = overridePos ?? unitPositionsRef.current;
      const splitSet = overrideSplit ?? splitUnitIds;
      const bounds = buildBoundsList(posMap, splitSet);
      const fit = computeFitTransform(bounds, canvasSize.w, canvasSize.h, MIN_ZOOM, MAX_ZOOM);
      if (animate) {
        animateViewportTo(fit.zoom, fit.pan);
      } else {
        if (viewportAnimRef.current !== null) cancelAnimationFrame(viewportAnimRef.current);
        setZoom(fit.zoom);
        setPan(fit.pan);
      }
    },
    [buildBoundsList, splitUnitIds, canvasSize.w, canvasSize.h, animateViewportTo],
  );

  // Stable key so minor data edits (e.g. adding a link while a block is split)
  // don't collapse open blocks or wipe out user drag positions.
  const topologyKey = useMemo(() => {
    const ids = displayUnits
      .map((u) => `${u.unitId}:${u.members.length}`)
      .sort()
      .join('|');
    return `${activeTree?.id ?? ''}:${viewMode}:${isNetworkRing ? 'R' : 'T'}:${effectiveFocalId}:${ids}`;
  }, [displayUnits, activeTree?.id, viewMode, isNetworkRing, effectiveFocalId]);

  const splitUnitIdsRef = useRef<Set<string>>(splitUnitIds);
  useEffect(() => {
    splitUnitIdsRef.current = splitUnitIds;
  }, [splitUnitIds]);

  // Compute deterministic layout & run overlap push-out when topology/mode/scope changes
  useEffect(() => {
    const validIds = new Set(displayUnits.map((u) => u.unitId));
    const keptSplit = new Set([...splitUnitIdsRef.current].filter((id) => validIds.has(id)));
    if (keptSplit.size !== splitUnitIdsRef.current.size) {
      setSplitUnitIds(keptSplit);
      splitUnitIdsRef.current = keptSplit;
    }

    const initial = computeInitialUnitPositions(
      displayUnits,
      visibleData.visRels,
      effectiveFocalId,
      isNetworkRing,
    );
    const bounds = displayUnits.map((u) =>
      computeUnitBounds(
        u,
        initial.get(u.unitId) ?? {x: 0, y: 0},
        keptSplit.has(u.unitId),
        splitLayoutsByUnitId.get(u.unitId),
        isNetworkRing,
      ),
    );
    const anchorUnitId = unitByPersonId.get(effectiveFocalId)?.unitId ?? null;
    const resolved = resolveOverlaps(bounds, anchorUnitId, 28, 40);
    setAnimateNodes(false);
    setUnitPositions(resolved);
    unitPositionsRef.current = resolved;
    lastFittedSizeRef.current = {w: canvasSize.w, h: canvasSize.h};
    resetToFit(false, resolved, keptSplit);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [topologyKey]);

  // Re-fit smoothly if the measured canvas size changes significantly (e.g. first mount / resize)
  useEffect(() => {
    if (visualMode === VisualMode.STAR_ORBIT || draggingUnitId || isPanning) return;
    const prev = lastFittedSizeRef.current;
    if (Math.abs(canvasSize.w - prev.w) < 8 && Math.abs(canvasSize.h - prev.h) < 8) return;
    if (unitPositionsRef.current.size === 0) return;
    lastFittedSizeRef.current = {w: canvasSize.w, h: canvasSize.h};
    resetToFit(false, unitPositionsRef.current, splitUnitIdsRef.current);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [canvasSize.w, canvasSize.h, visualMode]);

  const zoomAt = (
    targetZoom: number,
    pivotX: number,
    pivotY: number,
    animate = false,
  ) => {
    const oldZoom = Math.max(0.01, zoom);
    const newZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, targetZoom));
    const ratio = newZoom / oldZoom;
    const newPan = {
      x: pivotX - (pivotX - pan.x) * ratio,
      y: pivotY - (pivotY - pan.y) * ratio,
    };
    if (animate) {
      animateViewportTo(newZoom, newPan);
    } else {
      if (viewportAnimRef.current !== null) cancelAnimationFrame(viewportAnimRef.current);
      setZoom(newZoom);
      setPan(newPan);
    }
  };

  // Smoothly frame an expanded Family Block enclosure if any edge goes out of view
  const frameExpandedUnitIfNeeded = (
    unitId: string,
    posMap: Map<string, {x: number; y: number}>,
  ) => {
    const layout = splitLayoutsByUnitId.get(unitId);
    const pos = posMap.get(unitId);
    if (!layout || !pos) return;
    const minWorldX = pos.x + layout.minLocalX;
    const maxWorldX = pos.x + layout.maxLocalX;
    const minWorldY = pos.y + layout.minLocalY;
    const maxWorldY = pos.y + layout.maxLocalY;

    const pad = 44;
    const curLeft = minWorldX * zoom + pan.x;
    const curRight = maxWorldX * zoom + pan.x;
    const curTop = minWorldY * zoom + pan.y;
    const curBottom = maxWorldY * zoom + pan.y;
    const inside =
      curLeft >= pad &&
      curRight <= canvasSize.w - pad &&
      curTop >= pad &&
      curBottom <= canvasSize.h - pad - 44;
    if (inside) return;

    const availW = Math.max(120, canvasSize.w - pad * 2);
    const availH = Math.max(120, canvasSize.h - pad * 2 - 48);
    const targetZoom = Math.max(
      MIN_ZOOM,
      Math.min(MAX_ZOOM, Math.min(zoom, availW / (maxWorldX - minWorldX), availH / (maxWorldY - minWorldY))),
    );
    const midWX = (minWorldX + maxWorldX) / 2;
    const midWY = (minWorldY + maxWorldY) / 2;
    animateViewportTo(targetZoom, {
      x: canvasSize.w / 2 - midWX * targetZoom,
      y: canvasSize.h / 2 - midWY * targetZoom - 10,
    });
  };

  // Expand a collapsed Family Block with animated push-out physics
  const expandUnit = (unitId: string) => {
    if (splitUnitIds.size === 0) {
      preSplitPositionsRef.current = new Map(unitPositionsRef.current);
      didManualDragWhileSplitRef.current = false;
    }
    const nextSplit = new Set(splitUnitIds);
    nextSplit.add(unitId);
    setSplitUnitIds(nextSplit);

    const bounds = buildBoundsList(unitPositionsRef.current, nextSplit);
    const resolved = resolveOverlaps(bounds, unitId, 28, 40);
    setAnimateNodes(true);
    setUnitPositions(resolved);
    unitPositionsRef.current = resolved;
    frameExpandedUnitIfNeeded(unitId, resolved);
  };

  // Collapse an expanded Family Block and restore pre-split positions if nothing was manually dragged
  const collapseUnit = (unitId: string) => {
    const nextSplit = new Set(splitUnitIds);
    nextSplit.delete(unitId);
    setSplitUnitIds(nextSplit);

    if (
      nextSplit.size === 0 &&
      !didManualDragWhileSplitRef.current &&
      preSplitPositionsRef.current.size > 0
    ) {
      const restored = new Map(preSplitPositionsRef.current);
      setAnimateNodes(true);
      setUnitPositions(restored);
      unitPositionsRef.current = restored;
      resetToFit(true, restored, nextSplit);
    } else {
      const bounds = buildBoundsList(unitPositionsRef.current, nextSplit);
      const resolved = resolveOverlaps(bounds, unitId, 26, 40);
      setAnimateNodes(true);
      setUnitPositions(resolved);
      unitPositionsRef.current = resolved;
    }
  };

  // Canvas background pan (lazy pointer capture so taps always reach targets cleanly)
  const handleCanvasPointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (e.button !== 0 && e.pointerType === 'mouse') return;
    if ((e.target as HTMLElement).closest('[data-node="true"], [data-hud="true"], button, [data-action="true"]')) return;
    if (viewportAnimRef.current !== null) cancelAnimationFrame(viewportAnimRef.current);
    panDragRef.current = {
      pointerId: e.pointerId,
      startX: e.clientX,
      startY: e.clientY,
      origPanX: pan.x,
      origPanY: pan.y,
      captured: false,
    };
  };

  const handleCanvasPointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    // Active node/unit drag — only capture pointer & enter drag state once past threshold
    if (nodeDragRef.current) {
      const d = nodeDragRef.current;
      const dxScreen = e.clientX - d.startClientX;
      const dyScreen = e.clientY - d.startClientY;
      if (!d.moved && Math.hypot(dxScreen, dyScreen) > 6) {
        d.moved = true;
        setDraggingUnitId(d.unitId);
        if (!d.captured && canvasRef.current) {
          try {
            canvasRef.current.setPointerCapture(d.pointerId);
            d.captured = true;
          } catch {
            // Pointer may have already ended
          }
        }
      }
      if (!d.moved) return;

      const worldX = d.origUnitX + dxScreen / zoom;
      const worldY = d.origUnitY + dyScreen / zoom;
      const draft = new Map(unitPositionsRef.current);
      draft.set(d.unitId, {x: worldX, y: worldY});
      if (splitUnitIds.size > 0) didManualDragWhileSplitRef.current = true;

      // Live Android push-out overlap physics keeping dragged block pinned
      const bounds = buildBoundsList(draft, splitUnitIds);
      const resolved = resolveOverlaps(bounds, d.unitId, 26, 18);
      setAnimateNodes(false);
      setUnitPositions(resolved);
      unitPositionsRef.current = resolved;
      return;
    }

    if (panDragRef.current) {
      const p = panDragRef.current;
      const dx = e.clientX - p.startX;
      const dy = e.clientY - p.startY;
      if (!p.captured && Math.hypot(dx, dy) > 4) {
        setIsPanning(true);
        try {
          e.currentTarget.setPointerCapture(p.pointerId);
          p.captured = true;
        } catch {
          // Ignore if pointer already released
        }
      }
      setPan({
        x: p.origPanX + dx,
        y: p.origPanY + dy,
      });
    }
  };

  const handleCanvasPointerUp = () => {
    if (nodeDragRef.current) {
      const finished = nodeDragRef.current;
      nodeDragRef.current = null;
      if (finished.captured && canvasRef.current) {
        try {
          canvasRef.current.releasePointerCapture(finished.pointerId);
        } catch {
          // Already released
        }
      }
      if (finished.moved) {
        lastDragEndTimeRef.current = performance.now();
        setDraggingUnitId(null);
        const bounds = buildBoundsList(unitPositionsRef.current, splitUnitIds);
        const resolved = resolveOverlaps(bounds, finished.unitId, 26, 40);
        setAnimateNodes(true);
        setUnitPositions(resolved);
        unitPositionsRef.current = resolved;
      }
    }
    if (panDragRef.current) {
      const finishedPan = panDragRef.current;
      panDragRef.current = null;
      if (finishedPan.captured && canvasRef.current) {
        try {
          canvasRef.current.releasePointerCapture(finishedPan.pointerId);
        } catch {
          // Already released
        }
      }
      setIsPanning(false);
    }
  };

  const handleNodePointerDown = (e: React.PointerEvent, unitId: string) => {
    if (e.button !== 0 && e.pointerType === 'mouse') return;
    // Never start a drag from inner action buttons (Link, Cancel, Merge, Sub-Tree)
    if ((e.target as HTMLElement).closest('[data-action="true"]')) return;
    e.stopPropagation();
    const orig = unitPositionsRef.current.get(unitId) ?? {x: 0, y: 0};
    nodeDragRef.current = {
      pointerId: e.pointerId,
      unitId,
      startClientX: e.clientX,
      startClientY: e.clientY,
      origUnitX: orig.x,
      origUnitY: orig.y,
      moved: false,
      captured: false,
    };
  };

  const handleWheel = (e: React.WheelEvent<HTMLDivElement>) => {
    e.preventDefault();
    const rect = canvasRef.current?.getBoundingClientRect();
    if (!rect) return;
    const factor = e.deltaY < 0 ? 1.12 : 1 / 1.12;
    zoomAt(zoom * factor, e.clientX - rect.left, e.clientY - rect.top, false);
  };

  const wasJustDragging = () => performance.now() - lastDragEndTimeRef.current < 160;

  const handlePersonTap = (person: Person) => {
    if (wasJustDragging()) return;
    const unit = unitByPersonId.get(person.id);
    if (linkingSource && unit) {
      if (linkingSource.preferredPersonId === person.id) {
        setLinkingSource(null);
      } else {
        setLinkPairPending({
          source: linkingSource,
          target: {unit, preferredPersonId: person.id},
        });
      }
      return;
    }
    onOpenPerson(person.id);
  };

  const handleCollapsedBlockTap = (unit: FamilyDisplayUnit) => {
    if (wasJustDragging()) return;
    if (linkingSource) {
      if (linkingSource.unit.unitId === unit.unitId) {
        setLinkingSource(null);
      } else {
        setLinkPairPending({
          source: linkingSource,
          target: {unit, preferredPersonId: unit.headPartnerA.id},
        });
      }
      return;
    }
    expandUnit(unit.unitId);
  };

  const toggleLinkFromUnit = (unit: FamilyDisplayUnit, preferredPersonId: string) => {
    if (linkingSource?.unit.unitId === unit.unitId && linkingSource.preferredPersonId === preferredPersonId) {
      setLinkingSource(null);
    } else {
      setLinkingSource({unit, preferredPersonId});
    }
  };

  // Precompute anniversary dates & sub-tree badges per person (matching Android FamilyTreesScreen)
  const anniversaryByPersonId = useMemo(() => {
    const map = new Map<string, string>();
    for (const rel of relationships) {
      if (rel.type === RelationshipType.PARTNERSHIP && rel.startDate) {
        if (!map.has(rel.personAId)) map.set(rel.personAId, rel.startDate);
        if (!map.has(rel.personBId)) map.set(rel.personBId, rel.startDate);
      }
    }
    return map;
  }, [relationships]);

  const subTreesByPersonId = useMemo(() => {
    const map = new Map<string, FamilyTree[]>();
    for (const tree of trees) {
      if (activeTree && tree.id === activeTree.id) continue;
      if (tree.archived && !showArchived) continue;
      for (const pid of tree.personIds) {
        const list = map.get(pid) ?? [];
        list.push(tree);
        map.set(pid, list);
      }
    }
    return map;
  }, [trees, activeTree, showArchived]);

  const formatShortDate = (iso?: string) => {
    if (!iso) return '';
    const parts = iso.split('-');
    if (parts.length === 3) return `${parts[2]}/${parts[1]}`;
    return iso;
  };

  // World position of a person (either inside split enclosure or at unit center)
  const worldPosForPerson = useCallback(
    (personId: string): {x: number; y: number} | null => {
      const unit = unitByPersonId.get(personId);
      if (!unit) return null;
      const base = unitPositions.get(unit.unitId);
      if (!base) return null;
      if (splitUnitIds.has(unit.unitId)) {
        const layout = splitLayoutsByUnitId.get(unit.unitId);
        const off = layout?.memberOffsets[personId];
        if (off) return {x: base.x + off.x, y: base.y + off.y};
      }
      return base;
    },
    [unitByPersonId, unitPositions, splitUnitIds, splitLayoutsByUnitId],
  );

  // Deduplicated inter-unit external edges (matching Android precomputedExternalEdges)
  const externalEdges = useMemo(() => {
    const drawn = new Set<string>();
    const out: {rel: Relationship; key: string}[] = [];
    for (const rel of visibleData.visRels) {
      const ua = unitByPersonId.get(rel.personAId);
      const ub = unitByPersonId.get(rel.personBId);
      if (!ua || !ub) continue;
      if (ua.unitId === ub.unitId && rel.type !== RelationshipType.CUSTOM) continue;
      const key =
        rel.type === RelationshipType.CUSTOM
          ? `custom_${rel.id}`
          : `${rel.type}_${[ua.unitId, ub.unitId].sort().join('_')}`;
      if (drawn.has(key)) continue;
      drawn.add(key);
      out.push({rel, key});
    }
    return out;
  }, [visibleData.visRels, unitByPersonId]);

  const qLower = searchQuery.trim().toLowerCase();
  const visibleTreesList = trees.filter((t) => showArchived || !t.archived);
  const matchingTrees = qLower
    ? visibleTreesList.filter((t) => t.treeName.toLowerCase().includes(qLower))
    : visibleTreesList;
  const matchingMembers = qLower
    ? persons.filter(
        (p) =>
          p.fullName.toLowerCase().includes(qLower) ||
          p.nickname.toLowerCase().includes(qLower) ||
          p.city.toLowerCase().includes(qLower),
      )
    : [];

  const unlinkedPersons = activeTree
    ? persons.filter((p) => !activeTree.personIds.includes(p.id))
    : [];
  const otherTrees = trees.filter((t) => t.id !== activeTree?.id);

  const currentModeMeta =
    VISUAL_MODE_META.find((m) => m.mode === visualMode) ?? VISUAL_MODE_META[0];
  const currentScopeLabel =
    TREE_VIEW_MODE_LABELS.find(([m]) => m === viewMode)?.[1] ?? 'Full Family Network';

  return (
    <div className="relative flex h-[calc(100vh-7.2rem)] min-h-[540px] flex-col overflow-hidden rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)]">
      {/* Compact Top Strip (Android FamilyTreesScreen exact pull-down strip) */}
      <div
        className="z-30 flex shrink-0 items-center justify-between gap-2 border-b border-[var(--rm-border)] bg-[var(--rm-surface)] px-3 py-2"
        onPointerDown={(e) => {
          topStripDragY.current = e.clientY;
        }}
        onPointerMove={(e) => {
          if (topStripDragY.current === null) return;
          const delta = e.clientY - topStripDragY.current;
          if (!isControlsExpanded && delta > 28) {
            setIsControlsExpanded(true);
            topStripDragY.current = null;
          } else if (isControlsExpanded && delta < -28) {
            setIsControlsExpanded(false);
            topStripDragY.current = null;
          }
        }}
        onPointerUp={() => {
          topStripDragY.current = null;
        }}
      >
        <button
          type="button"
          onClick={() => setIsControlsExpanded((v) => !v)}
          className="flex min-w-0 flex-1 items-center gap-2.5 text-left cursor-pointer"
        >
          <GitBranch className="h-4.5 w-4.5 shrink-0 text-[var(--rm-primary)]" />
          <div className="min-w-0 flex-1">
            <p className="truncate text-sm font-bold text-[var(--rm-ink)]">
              {activeTree
                ? activeTree.archived
                  ? `${activeTree.treeName} (Archived)`
                  : `${activeTree.treeName} (${persons.length})`
                : 'Family Trees & Network'}
            </p>
            <p className="truncate text-[11px] text-[var(--rm-ink-muted)]">
              {currentScopeLabel} · {currentModeMeta.label}
              {splitUnitIds.size > 0 ? ` · ${splitUnitIds.size} expanded` : ''}
            </p>
          </div>
        </button>

        <div className="flex shrink-0 items-center gap-1.5">
          <button
            type="button"
            onClick={onOpenDescribe}
            className="hidden items-center gap-1 rounded-lg border border-[var(--rm-border)] px-2.5 py-1.5 text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] sm:flex cursor-pointer"
          >
            <Compass className="h-3.5 w-3.5 text-[var(--rm-secondary)]" /> Describe
          </button>
          <button
            type="button"
            onClick={onAddPerson}
            className="flex items-center gap-1 rounded-lg bg-[var(--rm-primary)] px-2.5 py-1.5 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer"
          >
            <UserPlus className="h-3.5 w-3.5" /> Add
          </button>
          <button
            type="button"
            onClick={() => setIsControlsExpanded((v) => !v)}
            className={`flex items-center gap-1 rounded-full px-3 py-1.5 text-xs font-semibold transition whitespace-nowrap cursor-pointer ${
              isControlsExpanded
                ? 'bg-[var(--rm-secondary-container)] text-[var(--rm-on-secondary-container)]'
                : 'bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
            }`}
          >
            <span>{isControlsExpanded ? 'Hide Tab' : 'Trees & Options'}</span>
            {isControlsExpanded ? (
              <ChevronUp className="h-3.5 w-3.5" />
            ) : (
              <ChevronDown className="h-3.5 w-3.5" />
            )}
          </button>
        </div>
      </div>

      {/* Pull-Down Controls & Tree Switcher Overlay (exact screenshot layout) */}
      {isControlsExpanded && (
        <>
          <div
            className="fixed inset-0 z-20 bg-black/25"
            onClick={() => {
              setIsControlsExpanded(false);
              setManageMenuOpen(false);
              setOthersDropdownOpen(false);
            }}
          />
          <div className="absolute left-0 right-0 top-[53px] z-30 max-h-[82%] overflow-y-auto rounded-b-3xl border-b border-[var(--rm-border)] bg-[var(--rm-surface)] shadow-2xl">
            <div className="space-y-3 p-4">
              {/* Row 1: Space Selector Pill */}
              {spaces && activeSpace && onSwitchSpace && (
                <div>
                  <SpaceSelectorPill
                    spaces={spaces}
                    activeSpace={activeSpace}
                    onSwitchSpace={(id) => {
                      onSwitchSpace(id);
                      setManageMenuOpen(false);
                      setOthersDropdownOpen(false);
                    }}
                    onCreateSpace={onCreateSpace}
                  />
                </div>
              )}

              {/* Row 2: 3-Button Action Bar (+ New Tree | Edit Info | Manage) */}
              <div className="relative flex flex-wrap items-center gap-2">
                <button
                  type="button"
                  onClick={() => {
                    setManageMenuOpen(false);
                    setIsControlsExpanded(false);
                    onNewTree();
                  }}
                  className="flex items-center gap-1.5 rounded-full border border-[var(--rm-border)] bg-[var(--rm-surface)] px-4 py-2 text-xs font-semibold text-[var(--rm-primary)] hover:bg-[var(--rm-primary-container)]/35 cursor-pointer"
                >
                  <Plus className="h-3.5 w-3.5" /> New Tree
                </button>
                {activeTree && (
                  <button
                    type="button"
                    onClick={() => {
                      setManageMenuOpen(false);
                      setIsControlsExpanded(false);
                      onEditTree(activeTree);
                    }}
                    className="flex items-center gap-1.5 rounded-full border border-[var(--rm-border)] bg-[var(--rm-surface)] px-4 py-2 text-xs font-semibold text-[var(--rm-primary)] hover:bg-[var(--rm-primary-container)]/35 cursor-pointer"
                  >
                    <Pencil className="h-3.5 w-3.5" /> Edit Info
                  </button>
                )}
                {activeTree && (
                  <div className="relative flex-1 min-w-[100px]">
                    <button
                      type="button"
                      onClick={() => {
                        setOthersDropdownOpen(false);
                        setManageMenuOpen((v) => !v);
                      }}
                      className={`flex w-full items-center justify-center gap-1 rounded-full border px-4 py-2 text-xs font-semibold transition cursor-pointer ${
                        manageMenuOpen
                          ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
                          : 'border-[var(--rm-border)] bg-[var(--rm-surface)] text-[var(--rm-primary)] hover:bg-[var(--rm-primary-container)]/35'
                      }`}
                    >
                      Manage
                      <ChevronDown className={`h-3.5 w-3.5 transition ${manageMenuOpen ? 'rotate-180' : ''}`} />
                    </button>

                    {manageMenuOpen && (
                      <div className="absolute right-0 top-full z-40 mt-1.5 w-56 overflow-hidden rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-1.5 shadow-xl">
                        <button
                          type="button"
                          onClick={() => {
                            setManageMenuOpen(false);
                            setIsControlsExpanded(false);
                            onAddPerson();
                          }}
                          className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                        >
                          <UserPlus className="h-3.5 w-3.5 text-[var(--rm-primary)]" /> Add New Member
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            setManageMenuOpen(false);
                            setIsControlsExpanded(false);
                            onOpenDescribe();
                          }}
                          className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                        >
                          <Compass className="h-3.5 w-3.5 text-[var(--rm-secondary)]" /> Describe Relation
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            setManageMenuOpen(false);
                            setIsControlsExpanded(false);
                            setShowAddExistingModal(true);
                          }}
                          className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                        >
                          <Users className="h-3.5 w-3.5 text-[var(--rm-secondary)]" /> Add Existing
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            setManageMenuOpen(false);
                            setIsControlsExpanded(false);
                            setPartnerAId(persons[0]?.id || '');
                            setPartnerBId(persons[1]?.id || '');
                            setShowMarriageModal(true);
                          }}
                          className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                        >
                          <Heart className="h-3.5 w-3.5 text-[var(--rm-error)]" /> Connect via Marriage
                        </button>
                        {otherTrees.length > 0 && (
                          <button
                            type="button"
                            onClick={() => {
                              setManageMenuOpen(false);
                              setIsControlsExpanded(false);
                              setMergeTargetId(otherTrees[0].id);
                              setShowMergeModal(true);
                            }}
                            className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                          >
                            <GitMerge className="h-3.5 w-3.5 text-[var(--rm-tertiary)]" /> Merge Tree
                          </button>
                        )}
                        <div className="my-1 border-t border-[var(--rm-border)]" />
                        <button
                          type="button"
                          onClick={() => {
                            setManageMenuOpen(false);
                            setIsControlsExpanded(false);
                            onToggleArchiveTree(activeTree.id);
                          }}
                          className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                        >
                          <Archive className="h-3.5 w-3.5 text-[var(--rm-ink-muted)]" />
                          {activeTree.archived ? 'Restore Tree' : 'Archive Tree'}
                        </button>
                        {trees.length > 1 && (
                          <button
                            type="button"
                            onClick={() => {
                              setManageMenuOpen(false);
                              setIsControlsExpanded(false);
                              onDeleteTree(activeTree.id);
                            }}
                            className="flex w-full items-center gap-2 rounded-xl px-3 py-2 text-left text-xs font-medium text-[var(--rm-error)] hover:bg-[var(--rm-error-container)] cursor-pointer"
                          >
                            <Trash2 className="h-3.5 w-3.5" /> Delete Tree
                          </button>
                        )}
                      </div>
                    )}
                  </div>
                )}
              </div>

              {/* Row 3: Search Input + Archived Toggle Pill */}
              <div className="flex items-center gap-2">
                <div className="relative flex-1 min-w-0">
                  <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-[var(--rm-ink-muted)]" />
                  <input
                    type="text"
                    value={searchQuery}
                    onChange={(e) => setSearchQuery(e.target.value)}
                    placeholder="Search connected trees or members..."
                    className="w-full rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] py-2.5 pl-9 pr-3 text-xs text-[var(--rm-ink)] outline-none focus:border-[var(--rm-primary)]"
                  />
                </div>
                <button
                  type="button"
                  onClick={() => setShowArchived((v) => !v)}
                  className={`shrink-0 rounded-xl border px-3.5 py-2.5 text-xs font-semibold transition cursor-pointer ${
                    showArchived
                      ? 'border-transparent bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
                      : 'border-[var(--rm-border)] bg-[var(--rm-surface)] text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)]'
                  }`}
                >
                  Archived{trees.some((t) => t.archived) ? ` (${trees.filter((t) => t.archived).length})` : ''}
                </button>
              </div>

              {/* Search result chips */}
              {qLower && (
                <div className="space-y-1.5 rounded-xl bg-[var(--rm-surface-alt)] p-2.5 text-xs">
                  <p className="font-semibold text-[var(--rm-ink-muted)]">
                    Results ({matchingMembers.length} members · {matchingTrees.length} trees)
                  </p>
                  <div className="flex flex-wrap gap-1.5">
                    {matchingMembers.slice(0, 10).map((m) => (
                      <button
                        key={m.id}
                        type="button"
                        onClick={() => {
                          setIsControlsExpanded(false);
                          onOpenPerson(m.id);
                        }}
                        className="rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface)] px-2.5 py-1 text-[11px] font-medium text-[var(--rm-ink)] hover:border-[var(--rm-primary)] cursor-pointer"
                      >
                        {m.fullName}
                      </button>
                    ))}
                  </div>
                </div>
              )}

              {/* Row 4: Tree Switcher Chips (Active Tree | Others (N) v | Sub-Trees) */}
              <div className="relative flex flex-wrap items-center gap-2">
                {activeTree && (
                  <button
                    type="button"
                    onClick={() => {
                      onSelectTree(activeTree.id);
                      setOthersDropdownOpen(false);
                    }}
                    className="rounded-xl bg-[var(--rm-primary-container)] px-3.5 py-2 text-xs font-semibold text-[var(--rm-on-primary-container)] cursor-pointer"
                  >
                    {activeTree.treeName} ({activeTree.personIds.length})
                    {activeTree.archived ? ' · Archived' : ''}
                  </button>
                )}

                {(() => {
                  const othersList = matchingTrees.filter((t) => t.id !== activeTree?.id);
                  if (othersList.length === 0) return null;
                  return (
                    <>
                      <div className="relative">
                        <button
                          type="button"
                          onClick={() => {
                            setManageMenuOpen(false);
                            setOthersDropdownOpen((v) => !v);
                          }}
                          className={`flex items-center gap-1 rounded-xl border px-3 py-2 text-xs font-semibold transition cursor-pointer ${
                            othersDropdownOpen
                              ? 'border-[var(--rm-primary)] bg-[var(--rm-primary-container)]/60 text-[var(--rm-on-primary-container)]'
                              : 'border-[var(--rm-border)] bg-[var(--rm-surface)] text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)]'
                          }`}
                        >
                          Others ({othersList.length})
                          <ChevronDown
                            className={`h-3.5 w-3.5 transition ${othersDropdownOpen ? 'rotate-180' : ''}`}
                          />
                        </button>

                        {othersDropdownOpen && (
                          <div className="absolute left-0 top-full z-40 mt-1.5 w-60 overflow-hidden rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-1.5 shadow-xl">
                            {othersList.map((t) => (
                              <button
                                key={t.id}
                                type="button"
                                onClick={() => {
                                  onSelectTree(t.id);
                                  setOthersDropdownOpen(false);
                                  setIsControlsExpanded(false);
                                }}
                                className="flex w-full items-center justify-between gap-2 rounded-xl px-3 py-2 text-left text-xs font-medium text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                              >
                                <span className="truncate">
                                  {t.treeName}
                                  {t.archived ? ' (Archived)' : ''}
                                </span>
                                <span className="shrink-0 font-mono-num text-[11px] text-[var(--rm-ink-muted)]">
                                  {t.personIds.length}
                                </span>
                              </button>
                            ))}
                          </div>
                        )}
                      </div>

                      <button
                        type="button"
                        onClick={() => {
                          setManageMenuOpen(false);
                          setOthersDropdownOpen(false);
                          setInspectSubTreesTarget({
                            anchors: activeTree
                              ? persons.filter((p) => p.id === activeTree.referencePersonId).slice(0, 1)
                              : [],
                            subTrees: othersList,
                          });
                        }}
                        className="flex items-center gap-1.5 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] px-3 py-2 text-xs font-semibold text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                      >
                        <GitBranch className="h-3.5 w-3.5 text-[var(--rm-primary)]" /> Sub-Trees
                      </button>
                    </>
                  );
                })()}
              </div>

              {/* Row 5: Active Tree Description Banner */}
              {activeTree && (
                <button
                  type="button"
                  onClick={() => {
                    setIsControlsExpanded(false);
                    onEditTree(activeTree);
                  }}
                  className="flex w-full items-center justify-between gap-2 rounded-xl bg-[var(--rm-primary-container)]/50 px-3.5 py-2.5 text-left text-xs hover:bg-[var(--rm-primary-container)]/75 cursor-pointer"
                >
                  <span
                    className={
                      activeTree.description
                        ? 'text-[var(--rm-on-primary-container)] font-medium'
                        : 'text-[var(--rm-primary)] font-medium'
                    }
                  >
                    {activeTree.description ||
                      `Add a description & details for "${activeTree.treeName}"...`}
                  </span>
                  <Pencil className="h-3.5 w-3.5 shrink-0 text-[var(--rm-primary)]" />
                </button>
              )}

              {/* Row 6: View Scope Chips (This Branch | Full Family Network | Ancestors | Descendants) */}
              <div className="flex items-center gap-2 overflow-x-auto pb-0.5">
                {TREE_VIEW_MODE_LABELS.map(([mode, label]) => (
                  <button
                    key={mode}
                    type="button"
                    onClick={() => setViewMode(mode)}
                    className={`shrink-0 rounded-xl border px-3.5 py-2 text-xs font-semibold transition whitespace-nowrap cursor-pointer ${
                      viewMode === mode
                        ? 'border-transparent bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
                        : 'border-[var(--rm-border)] bg-[var(--rm-surface)] text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)]'
                    }`}
                  >
                    {label}
                  </button>
                ))}
              </div>

              {/* Row 7: Tree & Connection Style Chips */}
              <div className="space-y-2">
                <p className="text-xs font-medium text-[var(--rm-ink-muted)]">
                  Tree &amp; Connection Style:
                </p>
                <div className="flex items-center gap-2 overflow-x-auto pb-0.5">
                  {VISUAL_MODE_META.map(({mode, label}) => {
                    const Icon =
                      mode === VisualMode.TRADITIONAL_TREE
                        ? GitBranch
                        : mode === VisualMode.NETWORK_GRAPH
                          ? Network
                          : Sparkles;
                    const active = visualMode === mode;
                    return (
                      <button
                        key={mode}
                        type="button"
                        onClick={() => setVisualMode(mode)}
                        className={`flex shrink-0 items-center gap-1.5 rounded-xl border px-3.5 py-2 text-xs font-semibold transition whitespace-nowrap cursor-pointer ${
                          active
                            ? 'border-transparent bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
                            : 'border-[var(--rm-border)] bg-[var(--rm-surface)] text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)]'
                        }`}
                      >
                        <Icon className="h-3.5 w-3.5" />
                        {label}
                      </button>
                    );
                  })}
                </div>
                <p className="text-xs font-medium text-[var(--rm-primary)]">
                  {currentModeMeta.description}
                </p>
              </div>
            </div>

            {/* Row 8: Pull-up / Tap to Hide Handle Strip */}
            <button
              type="button"
              onClick={() => {
                setIsControlsExpanded(false);
                setManageMenuOpen(false);
                setOthersDropdownOpen(false);
              }}
              className="flex w-full items-center justify-center gap-2 border-t border-[var(--rm-border)] py-3 text-xs font-medium text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
            >
              <span className="h-1 w-8 rounded-full bg-[var(--rm-border)]" />
              <span>Pull up or tap to hide</span>
              <ChevronUp className="h-3.5 w-3.5" />
            </button>
          </div>
        </>
      )}

      {/* Floating Banner now lives inside the bottom bar for exact Android parity */}

      {/* Main Canvas Area */}
      <div className="relative min-h-0 flex-1 overflow-hidden">
        {visibleData.visPersons.length === 0 ? (
          <div className="flex h-full flex-col items-center justify-center p-8 text-center">
            <h3 className="text-lg font-semibold text-[var(--rm-ink)]">
              No people in this view yet
            </h3>
            <p className="mt-1 text-xs text-[var(--rm-ink-muted)]">
              Add people from Home or click Add above to start mapping connections.
            </p>
            <button
              type="button"
              onClick={onAddPerson}
              className="mt-4 flex items-center gap-2 rounded-lg bg-[var(--rm-primary)] px-4 py-2 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer"
            >
              <UserPlus className="h-3.5 w-3.5" /> Add Person
            </button>
          </div>
        ) : visualMode === VisualMode.STAR_ORBIT ? (
          <CosmicOrbitCanvas
            persons={visibleData.visPersons}
            relationships={visibleData.visRels}
            defaultRootId={effectiveFocalId}
            connectionStyles={connectionStyles}
            privacyBlur={privacyBlur}
            onOpenPerson={onOpenPerson}
            onRequestLink={(srcId, tgtId) => {
              const srcUnit = unitByPersonId.get(srcId);
              const tgtUnit = unitByPersonId.get(tgtId);
              if (srcUnit && tgtUnit && onCreateDirectRelation) {
                setLinkPairPending({
                  source: {unit: srcUnit, preferredPersonId: srcId},
                  target: {unit: tgtUnit, preferredPersonId: tgtId},
                });
              } else {
                onOpenLinkRelation(srcId);
              }
            }}
          />
        ) : (
          <div
            ref={canvasRef}
            onPointerDown={handleCanvasPointerDown}
            onPointerMove={handleCanvasPointerMove}
            onPointerUp={handleCanvasPointerUp}
            onPointerCancel={handleCanvasPointerUp}
            onWheel={handleWheel}
            className={`relative h-full w-full select-none overflow-hidden touch-none ${
              isPanning ? 'cursor-grabbing' : 'cursor-grab'
            }`}
            style={{
              backgroundColor: 'var(--rm-surface)',
              backgroundImage: 'radial-gradient(var(--rm-border) 1px, transparent 1px)',
              backgroundSize: '24px 24px',
            }}
          >
            {/* Layer 1: SVG Enclosure Boxes, Marriage Bridges, Pedigree T-Rails & External Edges */}
            <svg className="pointer-events-none absolute inset-0 h-full w-full">
              <defs>
                {Object.entries(EDGE_COLORS).map(([key, meta]) => (
                  <marker
                    key={key}
                    id={`arrow-${key}`}
                    viewBox="0 0 10 10"
                    refX="8"
                    refY="5"
                    markerWidth="6"
                    markerHeight="6"
                    orient="auto-start-reverse"
                  >
                    <path d="M 0 0 L 10 5 L 0 10 z" fill={meta.hex} />
                  </marker>
                ))}
              </defs>

              {/* Elliptical guide rings in Network Ring mode */}
              {isNetworkRing &&
                [
                  {rx: 235, ry: 165},
                  {rx: 425, ry: 295},
                  {rx: 615, ry: 420},
                ].map((r, idx) => (
                  <ellipse
                    key={idx}
                    cx={pan.x}
                    cy={pan.y}
                    rx={r.rx * zoom}
                    ry={r.ry * zoom}
                    fill="none"
                    stroke="var(--rm-border)"
                    strokeOpacity={0.7 - idx * 0.16}
                    strokeWidth={1}
                    strokeDasharray="5 5"
                  />
                ))}

              {/* External inter-unit connections */}
              {externalEdges.map(({rel, key}) => {
                const aW = worldPosForPerson(rel.personAId);
                const bW = worldPosForPerson(rel.personBId);
                if (!aW || !bW) return null;
                const ax = aW.x * zoom + pan.x;
                const ay = aW.y * zoom + pan.y;
                const bx = bW.x * zoom + pan.x;
                const by = bW.y * zoom + pan.y;
                if (ax === bx && ay === by) return null;

                const spec = getConnectionSpec(connectionStyles, rel.type);
                const colorToken = rel.colorToken ?? spec.colorToken;
                const lineStyle =
                  rel.lineStyle ??
                  (isNonBiologicalRel(rel) ? connectionStyles.nonBioOverrideStyle : spec.lineStyle);
                const stroke = EDGE_COLORS[colorToken].hex;
                const dashArray = EDGE_LINE_STYLES[lineStyle].dashArray;

                let d: string;
                if (!isNetworkRing && Math.abs(ay - by) > 20 * zoom) {
                  const midY = (ay + by) / 2;
                  d = `M ${ax} ${ay} C ${ax} ${midY}, ${bx} ${midY}, ${bx} ${by}`;
                } else if (lineStyle === EdgeLineStyle.WAVE) {
                  const mx = (ax + bx) / 2;
                  const my = (ay + by) / 2;
                  const dx = bx - ax;
                  const dy = by - ay;
                  const len = Math.hypot(dx, dy) || 1;
                  d = `M ${ax} ${ay} Q ${mx + (-dy / len) * 20} ${my + (dx / len) * 20} ${bx} ${by}`;
                } else {
                  d = `M ${ax} ${ay} L ${bx} ${by}`;
                }

                return (
                  <g
                    key={key}
                    className={onEditRelationship ? 'pointer-events-auto cursor-pointer group' : undefined}
                    onClick={
                      onEditRelationship
                        ? (e) => {
                            e.stopPropagation();
                            onEditRelationship(rel);
                          }
                        : undefined
                    }
                  >
                    {/* Wide invisible hit target for easy tapping on connection lines */}
                    {onEditRelationship && (
                      <path d={d} fill="none" stroke="transparent" strokeWidth={14} />
                    )}
                    {lineStyle === EdgeLineStyle.GLOW && (
                      <path d={d} fill="none" stroke={stroke} strokeOpacity={0.26} strokeWidth={9 * zoom} />
                    )}
                    {lineStyle === EdgeLineStyle.DOUBLE ? (
                      <>
                        <path d={d} fill="none" stroke={stroke} strokeWidth={Math.max(2.5, 5 * zoom)} />
                        <path d={d} fill="none" stroke="var(--rm-surface)" strokeWidth={Math.max(1, 2 * zoom)} />
                      </>
                    ) : (
                      <path
                        d={d}
                        fill="none"
                        stroke={stroke}
                        strokeWidth={Math.max(1.4, (lineStyle === EdgeLineStyle.GLOW ? 3.4 : 2.1) * zoom)}
                        strokeDasharray={dashArray}
                        strokeLinecap="round"
                        markerEnd={lineStyle === EdgeLineStyle.ARROW ? `url(#arrow-${colorToken})` : undefined}
                        opacity={0.86}
                        className="group-hover:opacity-100"
                      />
                    )}
                    {rel.type === RelationshipType.CUSTOM && rel.customForwardLabel && (
                      <g transform={`translate(${(ax + bx) / 2}, ${(ay + by) / 2 - 8})`}>
                        <rect
                          x={-40}
                          y={-9}
                          width={80}
                          height={16}
                          rx={4}
                          fill="var(--rm-surface)"
                          stroke="var(--rm-border)"
                          strokeWidth={1}
                        />
                        <text
                          textAnchor="middle"
                          y={3}
                          fontSize={9.5}
                          fill="var(--rm-ink-muted)"
                        >
                          {rel.customForwardLabel.slice(0, 12)}
                        </text>
                      </g>
                    )}
                  </g>
                );
              })}

              {/* Split Enclosure internal Rose-Coral marriage bridges & Pedigree T-Rails */}
              {displayUnits.map((unit) => {
                if (!splitUnitIds.has(unit.unitId) || unit.members.length <= 1) return null;
                const layout = splitLayoutsByUnitId.get(unit.unitId);
                const base = unitPositions.get(unit.unitId);
                if (!layout || !base) return null;

                const offA = layout.memberOffsets[unit.headPartnerA.id];
                const offB = unit.headPartnerB ? layout.memberOffsets[unit.headPartnerB.id] : null;
                if (!offA) return null;

                const ax = (base.x + offA.x) * zoom + pan.x;
                const ay = (base.y + offA.y) * zoom + pan.y;
                const bx = offB ? (base.x + offB.x) * zoom + pan.x : ax;
                const by = offB ? (base.y + offB.y) * zoom + pan.y : ay;

                const depPts = unit.unmarriedDependents
                  .map((d) => layout.memberOffsets[d.id])
                  .filter(Boolean)
                  .map((off) => ({
                    x: (base.x + off.x) * zoom + pan.x,
                    y: (base.y + off.y) * zoom + pan.y,
                  }));

                const firstChildY = depPts.length > 0 ? Math.min(...depPts.map((p) => p.y)) : 0;
                const stemX = offB ? (ax + bx) / 2 : ax;
                const stemStartY = offB ? (ay + by) / 2 : ay + CARD_HALF_H * zoom;
                const railY =
                  ((ay + (offB ? by : ay)) / 2 + CARD_HALF_H * zoom + (firstChildY - CARD_HALF_H * zoom)) / 2;

                return (
                  <g key={`rails_${unit.unitId}`}>
                    {/* Rose-Coral Marriage Bridge + Central Heart Hub */}
                    {unit.isMarriedUnit && offB && (
                      <>
                        <line
                          x1={Math.min(ax, bx) + CARD_HALF_W * zoom}
                          y1={ay}
                          x2={Math.max(ax, bx) - CARD_HALF_W * zoom}
                          y2={by}
                          stroke="#E11D48"
                          strokeOpacity={0.85}
                          strokeWidth={Math.max(2, 4.8 * zoom)}
                          strokeLinecap="round"
                        />
                        <circle cx={(ax + bx) / 2} cy={(ay + by) / 2} r={Math.max(4, 11 * zoom)} fill="#FFFFFF" />
                        <circle cx={(ax + bx) / 2} cy={(ay + by) / 2} r={Math.max(3, 8 * zoom)} fill="#E11D48" />
                        <circle cx={(ax + bx) / 2} cy={(ay + by) / 2} r={Math.max(1.2, 3 * zoom)} fill="#FFFFFF" />
                      </>
                    )}

                    {/* Pedigree T-Rail to unmarried dependents */}
                    {depPts.length > 0 && (
                      <g stroke="#1E3A8A" strokeOpacity={0.82} fill="none">
                        <line
                          x1={stemX}
                          y1={stemStartY}
                          x2={stemX}
                          y2={railY}
                          strokeWidth={Math.max(1.8, 3.8 * zoom)}
                          strokeLinecap="round"
                        />
                        <line
                          x1={Math.min(stemX, ...depPts.map((p) => p.x))}
                          y1={railY}
                          x2={Math.max(stemX, ...depPts.map((p) => p.x))}
                          y2={railY}
                          strokeWidth={Math.max(1.8, 3.8 * zoom)}
                          strokeLinecap="round"
                        />
                        {depPts.map((pt, i) => (
                          <g key={i}>
                            <line
                              x1={pt.x}
                              y1={railY}
                              x2={pt.x}
                              y2={pt.y - CARD_HALF_H * zoom}
                              strokeWidth={Math.max(1.8, 3.8 * zoom)}
                              strokeLinecap="round"
                            />
                            <circle cx={pt.x} cy={railY} r={Math.max(1.8, 3.8 * zoom)} fill="#1E3A8A" stroke="none" />
                            <circle
                              cx={pt.x}
                              cy={pt.y - CARD_HALF_H * zoom}
                              r={Math.max(1.6, 3.4 * zoom)}
                              fill="#1E3A8A"
                              stroke="none"
                            />
                          </g>
                        ))}
                        <circle cx={stemX} cy={railY} r={Math.max(2.2, 5.2 * zoom)} fill="#1E3A8A" stroke="none" />
                      </g>
                    )}
                  </g>
                );
              })}
            </svg>

            {/* Layer 2: Draggable Units (Expanded Enclosures, Collapsed Family Blocks, Singles / Capsules) */}
            {displayUnits.map((unit) => {
              const base = unitPositions.get(unit.unitId) ?? {x: 0, y: 0};
              const isSplit = splitUnitIds.has(unit.unitId) && unit.members.length > 1;
              const isDraggingThis = draggingUnitId === unit.unitId;
              const nodeTransition =
                animateNodes && !isDraggingThis
                  ? 'transform 160ms cubic-bezier(0.22, 1, 0.36, 1)'
                  : 'none';

              // A. Expanded Family Enclosure Box
              if (isSplit) {
                const layout = splitLayoutsByUnitId.get(unit.unitId)!;
                const boxW = layout.maxLocalX - layout.minLocalX;
                const boxH = layout.maxLocalY - layout.minLocalY;
                const sx = (base.x + layout.minLocalX) * zoom + pan.x;
                const sy = (base.y + layout.minLocalY) * zoom + pan.y;

                return (
                  <div
                    key={`enc_${unit.unitId}`}
                    data-node="true"
                    style={{
                      left: 0,
                      top: 0,
                      width: boxW,
                      height: boxH,
                      transform: `translate(${sx}px, ${sy}px) scale(${zoom})`,
                      transformOrigin: 'top left',
                      transition: nodeTransition,
                    }}
                    className={`absolute rounded-3xl border-[1.6px] border-[var(--rm-primary)]/40 bg-[var(--rm-primary-container)]/18 ${
                      isDraggingThis ? 'z-20 ring-2 ring-[var(--rm-primary)]/40' : 'z-10'
                    }`}
                    onPointerDown={(e) => handleNodePointerDown(e, unit.unitId)}
                  >
                    {/* Enclosure Header Bar with Link + Merge Pill Buttons (Android parity) */}
                    <div className="flex items-center justify-between gap-2 px-4 pt-2.5 cursor-grab active:cursor-grabbing">
                      <span className="truncate rounded-full bg-[var(--rm-surface)]/85 px-2.5 py-1 text-[11px] font-bold text-[var(--rm-primary)] border border-[var(--rm-primary)]/20">
                        {unit.unmarriedDependents.length > 0
                          ? `${unit.title} · Children (${unit.unmarriedDependents.length})`
                          : unit.title}
                      </span>
                      <div className="flex shrink-0 items-center gap-1.5">
                        <button
                          type="button"
                          data-action="true"
                          onPointerDown={(e) => e.stopPropagation()}
                          onClick={(e) => {
                            e.stopPropagation();
                            toggleLinkFromUnit(unit, unit.headPartnerA.id);
                          }}
                          className={`flex items-center gap-1 rounded-full border px-2.5 py-1 text-[10.5px] font-bold cursor-pointer ${
                            linkingSource?.unit.unitId === unit.unitId
                              ? 'border-purple-700 bg-purple-700 text-white'
                              : 'border-[var(--rm-primary)]/40 bg-[var(--rm-surface)] text-[var(--rm-primary)] hover:bg-[var(--rm-primary-container)]'
                          }`}
                        >
                          <Link2 className="h-3 w-3" />
                          {linkingSource?.unit.unitId === unit.unitId ? 'Cancel' : 'Link'}
                        </button>
                        <button
                          type="button"
                          data-action="true"
                          onPointerDown={(e) => e.stopPropagation()}
                          onClick={(e) => {
                            e.stopPropagation();
                            collapseUnit(unit.unitId);
                          }}
                          className="flex items-center gap-1 rounded-full border border-[var(--rm-primary)]/40 bg-[var(--rm-surface)] px-2.5 py-1 text-[10.5px] font-bold text-[var(--rm-primary)] hover:bg-[var(--rm-primary-container)] cursor-pointer"
                          title="Merge back into family block"
                        >
                          <GitMerge className="h-3 w-3" /> Merge
                        </button>
                      </div>
                    </div>

                    {/* Individual Cards inside Enclosure */}
                    {unit.members.map((member) => {
                      const off = layout.memberOffsets[member.id];
                      if (!off) return null;
                      const relToPersp =
                        perspectivePersonId && perspectivePersonId !== member.id
                          ? findKinshipPath(perspectivePersonId, member.id, persons, relationships)
                          : null;
                      const age = calculateAge(member.birthDate, member.deathDate);
                      const isMatch = qLower
                        ? member.fullName.toLowerCase().includes(qLower) ||
                          member.nickname.toLowerCase().includes(qLower)
                        : false;
                      const isLinkSrc = linkingSource?.preferredPersonId === member.id;
                      const isLinkTargetCandidate = Boolean(linkingSource && !isLinkSrc);
                      const memberSubTrees = subTreesByPersonId.get(member.id) ?? [];
                      const bday = formatShortDate(member.birthDate);
                      const anniv = formatShortDate(anniversaryByPersonId.get(member.id));
                      const lx = off.x - layout.minLocalX - CARD_HALF_W;
                      const ly = off.y - layout.minLocalY - CARD_HALF_H;

                      return (
                        <div
                          key={member.id}
                          role="button"
                          tabIndex={0}
                          onClick={(e) => {
                            e.stopPropagation();
                            handlePersonTap(member);
                          }}
                          onKeyDown={(e) => {
                            if (e.key === 'Enter') handlePersonTap(member);
                          }}
                          style={{left: lx, top: ly, width: CARD_W, height: CARD_H}}
                          className={`absolute flex flex-col justify-between rounded-xl border p-2 text-left transition hover:border-[var(--rm-primary)] cursor-pointer ${
                            isLinkSrc
                              ? 'border-purple-600 ring-2 ring-purple-500 bg-[var(--rm-surface)]'
                              : isLinkTargetCandidate
                                ? 'border-[var(--rm-tertiary)] bg-[var(--rm-surface)] ring-1 ring-[var(--rm-tertiary)]/50'
                                : isMatch
                                  ? 'border-[var(--rm-tertiary)] bg-[var(--rm-surface)] ring-1 ring-[var(--rm-tertiary)]'
                                  : member.living
                                    ? 'border-[var(--rm-border)] bg-[var(--rm-surface)] shadow-sm'
                                    : 'border-[var(--rm-deceased)]/50 bg-[var(--rm-deceased-bg)]'
                          }`}
                        >
                          <div className="flex items-center gap-2 min-w-0">
                            <PersonAvatar person={member} size="sm" privacyBlur={privacyBlur} />
                            <div className="min-w-0 flex-1">
                              <p className={`truncate text-xs font-semibold text-[var(--rm-ink)] ${privacyBlur ? 'blur-[2px]' : ''}`}>
                                {member.fullName}
                              </p>
                              <p className="truncate text-[10px] text-[var(--rm-ink-muted)]">
                                {member.id === perspectivePersonId
                                  ? 'You (Center)'
                                  : relToPersp?.englishLabel || member.occupation || 'Connected'}
                              </p>
                            </div>
                          </div>

                          <div className="flex items-center gap-1.5 min-w-0">
                            {(bday || anniv) && (
                              <span className="truncate rounded bg-[var(--rm-surface-alt)] px-1.5 py-0.5 text-[9px] font-medium text-[var(--rm-ink-muted)] tabular-nums">
                                {bday ? `b. ${bday}` : ''}
                                {bday && anniv ? ' · ' : ''}
                                {anniv ? `♥ ${anniv}` : ''}
                              </span>
                            )}
                            {memberSubTrees.length > 0 && (
                              <button
                                type="button"
                                data-action="true"
                                onPointerDown={(e) => e.stopPropagation()}
                                onClick={(e) => {
                                  e.stopPropagation();
                                  setInspectSubTreesTarget({anchors: [member], subTrees: memberSubTrees});
                                }}
                                className="flex shrink-0 items-center gap-0.5 rounded bg-[var(--rm-primary-container)] px-1.5 py-0.5 text-[9px] font-bold text-[var(--rm-on-primary-container)] hover:opacity-85 cursor-pointer"
                              >
                                <GitBranch className="h-2.5 w-2.5" />
                                {memberSubTrees.length === 1 ? '1 Sub-Tree' : `${memberSubTrees.length} Sub-Trees`}
                              </button>
                            )}
                          </div>

                          <div className="flex items-center justify-between gap-1 text-[9.5px]">
                            <span className={isLinkSrc || isLinkTargetCandidate ? 'font-bold text-purple-600 dark:text-purple-300' : 'text-[var(--rm-ink-muted)]'}>
                              {isLinkSrc ? 'Source' : isLinkTargetCandidate ? 'Tap link' : `${age !== null ? `${age}y · ` : ''}Profile →`}
                            </span>
                            <button
                              type="button"
                              data-action="true"
                              onPointerDown={(e) => e.stopPropagation()}
                              onClick={(e) => {
                                e.stopPropagation();
                                toggleLinkFromUnit(unit, member.id);
                              }}
                              className={`flex items-center gap-0.5 rounded-md px-1.5 py-0.5 text-[9px] font-bold cursor-pointer ${
                                isLinkSrc
                                  ? 'bg-purple-700 text-white'
                                  : 'bg-[var(--rm-primary)]/12 text-[var(--rm-primary)] hover:bg-[var(--rm-primary)]/20'
                              }`}
                            >
                              <Link2 className="h-2.5 w-2.5" />
                              {isLinkSrc ? 'Cancel' : 'Link'}
                            </button>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                );
              }

              // B. Collapsed Family Block Card (stacked avatars + Sub-Tree badge + Split/Link pills)
              if (unit.members.length > 1) {
                const sx = base.x * zoom + pan.x;
                const sy = base.y * zoom + pan.y;
                const visAvatars = unit.members.slice(0, 3);
                const extraCount = Math.max(0, unit.members.length - visAvatars.length);
                const isMatch = qLower
                  ? unit.members.some(
                      (m) =>
                        m.fullName.toLowerCase().includes(qLower) ||
                        m.nickname.toLowerCase().includes(qLower),
                    )
                  : false;
                const isLinkSrc = linkingSource?.unit.unitId === unit.unitId;
                const isLinkTargetCandidate = Boolean(linkingSource && !isLinkSrc);
                const blockSubTreesMap = new Map<string, FamilyTree>();
                for (const m of unit.members) {
                  for (const st of subTreesByPersonId.get(m.id) ?? []) {
                    blockSubTreesMap.set(st.id, st);
                  }
                }
                const blockSubTrees = [...blockSubTreesMap.values()];

                return (
                  <div
                    key={unit.unitId}
                    role="button"
                    tabIndex={0}
                    data-node="true"
                    onPointerDown={(e) => handleNodePointerDown(e, unit.unitId)}
                    onClick={() => handleCollapsedBlockTap(unit)}
                    onKeyDown={(e) => {
                      if (e.key === 'Enter') handleCollapsedBlockTap(unit);
                    }}
                    style={{
                      left: 0,
                      top: 0,
                      width: COLLAPSED_BLOCK_W,
                      height: COLLAPSED_BLOCK_H,
                      transform: `translate(${sx}px, ${sy}px) translate(-50%, -50%) scale(${zoom})`,
                      transformOrigin: 'center center',
                      transition: nodeTransition,
                    }}
                    className={`absolute flex flex-col justify-between rounded-2xl border bg-[var(--rm-surface)] px-3 py-2 text-left shadow-sm hover:border-[var(--rm-primary)] cursor-grab active:cursor-grabbing ${
                      isDraggingThis
                        ? 'z-20 border-[var(--rm-primary)] shadow-lg'
                        : isLinkSrc
                          ? 'z-10 border-purple-600 ring-2 ring-purple-500'
                          : isLinkTargetCandidate
                            ? 'z-10 border-[var(--rm-tertiary)] ring-1 ring-[var(--rm-tertiary)]/50'
                            : isMatch
                              ? 'z-10 border-[var(--rm-tertiary)] ring-1 ring-[var(--rm-tertiary)]'
                              : 'z-10 border-[var(--rm-border)]'
                    }`}
                  >
                    <div className="flex items-center gap-2.5 min-w-0">
                      <div className="flex shrink-0 -space-x-2">
                        {visAvatars.map((m) => (
                          <div key={m.id} className="rounded-full ring-2 ring-[var(--rm-surface)]">
                            <PersonAvatar person={m} size="sm" privacyBlur={privacyBlur} />
                          </div>
                        ))}
                        {extraCount > 0 && (
                          <span className="flex h-7 w-7 items-center justify-center rounded-full bg-[var(--rm-primary)] text-[10px] font-bold text-[var(--rm-on-primary)] ring-2 ring-[var(--rm-surface)]">
                            +{extraCount}
                          </span>
                        )}
                      </div>
                      <div className="min-w-0 flex-1">
                        <p className={`truncate text-xs font-bold text-[var(--rm-ink)] ${privacyBlur ? 'blur-[2px]' : ''}`}>
                          {unit.title}
                        </p>
                        <p className="truncate text-[10px] text-[var(--rm-ink-muted)]">
                          {unit.members.length} members
                        </p>
                      </div>
                    </div>

                    <div className="flex items-center justify-between gap-1.5">
                      <div className="flex min-w-0 items-center gap-1.5">
                        <span
                          className={`flex items-center gap-0.5 truncate text-[10px] ${
                            isLinkSrc || isLinkTargetCandidate
                              ? 'font-bold text-purple-600 dark:text-purple-300'
                              : 'text-[var(--rm-ink-muted)]'
                          }`}
                        >
                          {!isLinkSrc && !isLinkTargetCandidate && <Maximize2 className="h-2.5 w-2.5 shrink-0" />}
                          {isLinkSrc ? 'Source' : isLinkTargetCandidate ? 'Tap link' : `Split (${unit.members.length})`}
                        </span>
                        {blockSubTrees.length > 0 && (
                          <button
                            type="button"
                            data-action="true"
                            onPointerDown={(e) => e.stopPropagation()}
                            onClick={(e) => {
                              e.stopPropagation();
                              setInspectSubTreesTarget({anchors: unit.members.slice(0, 2), subTrees: blockSubTrees});
                            }}
                            className="flex shrink-0 items-center gap-0.5 rounded bg-[var(--rm-primary-container)] px-1.5 py-0.5 text-[9px] font-bold text-[var(--rm-on-primary-container)] cursor-pointer"
                          >
                            <GitBranch className="h-2.5 w-2.5" />
                            {blockSubTrees.length === 1 ? '1 Sub-Tree' : `${blockSubTrees.length} Sub-Trees`}
                          </button>
                        )}
                      </div>
                      <button
                        type="button"
                        data-action="true"
                        onPointerDown={(e) => e.stopPropagation()}
                        onClick={(e) => {
                          e.stopPropagation();
                          toggleLinkFromUnit(unit, unit.headPartnerA.id);
                        }}
                        className={`flex shrink-0 items-center gap-0.5 rounded-md px-1.5 py-0.5 text-[9.5px] font-bold cursor-pointer ${
                          isLinkSrc
                            ? 'bg-purple-700 text-white'
                            : 'bg-[var(--rm-primary)]/12 text-[var(--rm-primary)] hover:bg-[var(--rm-primary)]/20'
                        }`}
                      >
                        <Link2 className="h-2.5 w-2.5" />
                        {isLinkSrc ? 'Cancel' : 'Link'}
                      </button>
                    </div>
                  </div>
                );
              }

              // C. Single Person Node (Capsule in Network Ring, Card in Classic Tree)
              const person = unit.headPartnerA;
              const sx = base.x * zoom + pan.x;
              const sy = base.y * zoom + pan.y;
              const isFocal = person.id === effectiveFocalId;
              const isMatch = qLower
                ? person.fullName.toLowerCase().includes(qLower) ||
                  person.nickname.toLowerCase().includes(qLower)
                : false;
              const dimmed = Boolean(qLower) && !isMatch;
              const isLinkSrc = linkingSource?.unit.unitId === unit.unitId;
              const isLinkTargetCandidate = Boolean(linkingSource && !isLinkSrc);
              const age = calculateAge(person.birthDate, person.deathDate);
              const relToPersp =
                perspectivePersonId && perspectivePersonId !== person.id
                  ? findKinshipPath(perspectivePersonId, person.id, persons, relationships)
                  : null;
              const personSubTrees = subTreesByPersonId.get(person.id) ?? [];
              const bday = formatShortDate(person.birthDate);
              const anniv = formatShortDate(anniversaryByPersonId.get(person.id));

              if (isNetworkRing) {
                return (
                  <button
                    key={unit.unitId}
                    type="button"
                    data-node="true"
                    onPointerDown={(e) => handleNodePointerDown(e, unit.unitId)}
                    onClick={() => handlePersonTap(person)}
                    style={{
                      left: 0,
                      top: 0,
                      width: CAPSULE_W,
                      height: CAPSULE_H,
                      transform: `translate(${sx}px, ${sy}px) translate(-50%, -50%) scale(${zoom})`,
                      transformOrigin: 'center center',
                      transition: nodeTransition,
                    }}
                    className={`absolute flex items-center justify-center gap-1.5 rounded-full border px-3 text-center shadow-sm hover:border-[var(--rm-primary)] cursor-grab active:cursor-grabbing ${
                      dimmed ? 'opacity-25' : ''
                    } ${
                      isDraggingThis
                        ? 'z-20 border-[var(--rm-primary)] shadow-lg'
                        : isLinkSrc
                          ? 'z-10 border-purple-600 ring-2 ring-purple-500'
                          : isLinkTargetCandidate
                            ? 'z-10 border-[var(--rm-tertiary)] ring-1 ring-[var(--rm-tertiary)]/60'
                            : isFocal
                              ? 'z-10 border-[var(--rm-primary)] bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
                              : 'z-10 border-[var(--rm-border)] bg-[var(--rm-surface)] text-[var(--rm-ink)]'
                    }`}
                  >
                    <span className={`truncate text-xs font-semibold ${privacyBlur ? 'blur-[2px]' : ''}`}>
                      {person.nickname || person.fullName.split(' ')[0]}
                    </span>
                    <span className="shrink-0 text-[10px] opacity-70">
                      {isLinkSrc ? '•' : person.id === perspectivePersonId ? 'You' : person.living ? '' : '†'}
                    </span>
                  </button>
                );
              }

              return (
                <div
                  key={unit.unitId}
                  role="button"
                  tabIndex={0}
                  data-node="true"
                  onPointerDown={(e) => handleNodePointerDown(e, unit.unitId)}
                  onClick={() => handlePersonTap(person)}
                  onKeyDown={(e) => {
                    if (e.key === 'Enter') handlePersonTap(person);
                  }}
                  style={{
                    left: 0,
                    top: 0,
                    width: CARD_W,
                    height: CARD_H,
                    transform: `translate(${sx}px, ${sy}px) translate(-50%, -50%) scale(${zoom})`,
                    transformOrigin: 'center center',
                    transition: nodeTransition,
                  }}
                  className={`absolute flex flex-col justify-between rounded-xl border p-2 text-left shadow-sm hover:border-[var(--rm-primary)] cursor-grab active:cursor-grabbing ${
                    dimmed ? 'opacity-25' : ''
                  } ${
                    isDraggingThis
                      ? 'z-20 border-[var(--rm-primary)] shadow-lg'
                      : isLinkSrc
                        ? 'z-10 border-purple-600 ring-2 ring-purple-500 bg-[var(--rm-surface)]'
                        : isLinkTargetCandidate
                          ? 'z-10 border-[var(--rm-tertiary)] ring-1 ring-[var(--rm-tertiary)]/50 bg-[var(--rm-surface)]'
                          : isMatch
                            ? 'z-10 border-[var(--rm-tertiary)] ring-1 ring-[var(--rm-tertiary)] bg-[var(--rm-surface)]'
                            : isFocal
                              ? 'z-10 border-[var(--rm-primary)] bg-[var(--rm-surface)] ring-1 ring-[var(--rm-primary)]/35'
                              : person.living
                                ? 'z-10 border-[var(--rm-border)] bg-[var(--rm-surface)]'
                                : 'z-10 border-[var(--rm-deceased)]/50 bg-[var(--rm-deceased-bg)]'
                  }`}
                >
                  <div className="flex items-center gap-2 min-w-0">
                    <PersonAvatar person={person} size="sm" privacyBlur={privacyBlur} />
                    <div className="min-w-0 flex-1">
                      <p className={`truncate text-xs font-semibold text-[var(--rm-ink)] ${privacyBlur ? 'blur-[2px]' : ''}`}>
                        {person.fullName}
                      </p>
                      <p className="truncate text-[10px] text-[var(--rm-ink-muted)]">
                        {person.id === perspectivePersonId
                          ? 'Perspective (Center)'
                          : relToPersp?.englishLabel || person.occupation || 'Connected'}
                      </p>
                    </div>
                  </div>

                  <div className="flex items-center gap-1.5 min-w-0">
                    {(bday || anniv) && (
                      <span className="truncate rounded bg-[var(--rm-surface-alt)] px-1.5 py-0.5 text-[9px] font-medium text-[var(--rm-ink-muted)] tabular-nums">
                        {bday ? `b. ${bday}` : ''}
                        {bday && anniv ? ' · ' : ''}
                        {anniv ? `♥ ${anniv}` : ''}
                      </span>
                    )}
                    {personSubTrees.length > 0 && (
                      <button
                        type="button"
                        data-action="true"
                        onPointerDown={(e) => e.stopPropagation()}
                        onClick={(e) => {
                          e.stopPropagation();
                          setInspectSubTreesTarget({anchors: [person], subTrees: personSubTrees});
                        }}
                        className="flex shrink-0 items-center gap-0.5 rounded bg-[var(--rm-primary-container)] px-1.5 py-0.5 text-[9px] font-bold text-[var(--rm-on-primary-container)] cursor-pointer"
                      >
                        <GitBranch className="h-2.5 w-2.5" />
                        {personSubTrees.length === 1 ? '1 Sub-Tree' : `${personSubTrees.length} Sub-Trees`}
                      </button>
                    )}
                  </div>

                  <div className="flex items-center justify-between gap-1 text-[9.5px]">
                    <span className={isLinkSrc || isLinkTargetCandidate ? 'font-bold text-purple-600 dark:text-purple-300' : 'text-[var(--rm-ink-muted)]'}>
                      {isLinkSrc ? 'Source' : isLinkTargetCandidate ? 'Tap link' : `${age !== null ? `${age}y · ` : ''}Profile →`}
                    </span>
                    <button
                      type="button"
                      data-action="true"
                      onPointerDown={(e) => e.stopPropagation()}
                      onClick={(e) => {
                        e.stopPropagation();
                        toggleLinkFromUnit(unit, person.id);
                      }}
                      className={`flex items-center gap-0.5 rounded-md px-1.5 py-0.5 text-[9px] font-bold cursor-pointer ${
                        isLinkSrc
                          ? 'bg-purple-700 text-white'
                          : 'bg-[var(--rm-primary)]/12 text-[var(--rm-primary)] hover:bg-[var(--rm-primary)]/20'
                      }`}
                    >
                      <Link2 className="h-2.5 w-2.5" />
                      {isLinkSrc ? 'Cancel' : 'Link'}
                    </button>
                  </div>
                </div>
              );
            })}

            {/* Top-Right Isolated Zoom & Fit Controls (Exact Android FamilyTreesScreen bar) */}
            <div
              data-hud="true"
              className="absolute right-3 top-3 z-20 flex items-center gap-0.5 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)]/95 px-1 py-1 shadow-md backdrop-blur-sm"
            >
              <button
                type="button"
                disabled={zoom <= MIN_ZOOM + 0.01}
                onClick={() => zoomAt(zoom / 1.25, canvasSize.w / 2, canvasSize.h / 2, true)}
                className="rounded-lg p-1.5 text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] disabled:opacity-35 cursor-pointer"
                title="Zoom out"
                aria-label="Zoom out"
              >
                <ZoomOut className="h-4 w-4" />
              </button>
              <span className="min-w-[40px] text-center font-mono-num text-[11px] font-semibold text-[var(--rm-ink-muted)]">
                {Math.round(zoom * 100)}%
              </span>
              <button
                type="button"
                disabled={zoom >= MAX_ZOOM - 0.01}
                onClick={() => zoomAt(zoom * 1.25, canvasSize.w / 2, canvasSize.h / 2, true)}
                className="rounded-lg p-1.5 text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] disabled:opacity-35 cursor-pointer"
                title="Zoom in"
                aria-label="Zoom in"
              >
                <ZoomIn className="h-4 w-4" />
              </button>
              <button
                type="button"
                onClick={() => resetToFit(true)}
                className="rounded-lg p-1.5 text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                title="Fit & reset graph view"
                aria-label="Fit & reset graph view"
              >
                <Maximize2 className="h-3.5 w-3.5" />
              </button>
            </div>

            {/* Bottom Bar: Floating Link Banner when linking, else Legend + Custom Link */}
            <div
              data-hud="true"
              className="pointer-events-none absolute bottom-3 left-3 right-3 z-20 flex flex-col gap-2"
            >
              {linkingSource ? (
                <div className="pointer-events-auto flex items-center justify-between gap-2 rounded-2xl border border-purple-500/40 bg-[var(--rm-surface)]/95 px-3.5 py-2.5 shadow-lg backdrop-blur-sm">
                  <div className="flex min-w-0 items-center gap-2.5">
                    <Link2 className="h-4 w-4 shrink-0 text-purple-600" />
                    <div className="min-w-0">
                      <p className="truncate text-xs font-bold text-[var(--rm-ink)]">
                        Linking from: {linkingSource.unit.title}
                      </p>
                      <p className="truncate text-[10.5px] text-[var(--rm-ink-muted)]">
                        Tap any second block on the graph, or choose from list
                      </p>
                    </div>
                  </div>
                  <div className="flex shrink-0 items-center gap-1.5">
                    <button
                      type="button"
                      onClick={() => setLinkPairPending({source: linkingSource, target: null})}
                      className="rounded-lg border border-purple-500/50 bg-purple-500/10 px-2.5 py-1.5 text-xs font-semibold text-purple-700 dark:text-purple-300 hover:bg-purple-500/20 cursor-pointer"
                    >
                      Choose
                    </button>
                    <button
                      type="button"
                      onClick={() => setLinkingSource(null)}
                      className="rounded-lg p-1.5 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                      aria-label="Cancel block linking"
                    >
                      <X className="h-4 w-4" />
                    </button>
                  </div>
                </div>
              ) : (
                <div className="flex items-center justify-between gap-2">
                  <div className="pointer-events-auto flex min-w-0 items-center gap-3 overflow-x-auto rounded-full border border-[var(--rm-border)] bg-[var(--rm-surface)]/95 px-3.5 py-2 text-[11px] font-medium text-[var(--rm-ink-muted)] shadow-sm backdrop-blur-sm">
                    <span className="flex shrink-0 items-center gap-1 whitespace-nowrap">
                      <span className="h-2 w-2 rounded-full bg-[var(--rm-living)]" /> Alive
                    </span>
                    <span className="flex shrink-0 items-center gap-1 whitespace-nowrap">
                      <span className="h-2 w-2 rounded-full bg-[var(--rm-deceased)]" /> Deceased
                    </span>
                    <span className="flex shrink-0 items-center gap-1 whitespace-nowrap">
                      <span
                        className="h-2 w-2 rounded-full"
                        style={{backgroundColor: EDGE_COLORS[connectionStyles.parentChild.colorToken].hex}}
                      />
                      Parent–Child
                    </span>
                    <span className="flex shrink-0 items-center gap-1 whitespace-nowrap">
                      <span
                        className="h-2 w-2 rounded-full"
                        style={{backgroundColor: EDGE_COLORS[connectionStyles.partnership.colorToken].hex}}
                      />
                      Marriage
                    </span>
                    <span className="flex shrink-0 items-center gap-1 whitespace-nowrap">
                      <span
                        className="h-2 w-2 rounded-full"
                        style={{backgroundColor: EDGE_COLORS[connectionStyles.customDefault.colorToken].hex}}
                      />
                      Custom
                    </span>
                  </div>

                  <button
                    type="button"
                    onClick={() => {
                      if (displayUnits.length > 0) {
                        const focalUnit =
                          unitByPersonId.get(effectiveFocalId) ?? displayUnits[0];
                        setLinkingSource({
                          unit: focalUnit,
                          preferredPersonId: focalUnit.headPartnerA.id,
                        });
                      } else {
                        onOpenLinkRelation();
                      }
                    }}
                    className="pointer-events-auto flex shrink-0 items-center gap-1.5 rounded-full bg-[var(--rm-primary)] px-4 py-2.5 text-xs font-semibold text-[var(--rm-on-primary)] shadow-md hover:opacity-90 whitespace-nowrap cursor-pointer"
                  >
                    <Link2 className="h-3.5 w-3.5" /> Custom Link
                  </button>
                </div>
              )}
            </div>
          </div>
        )}
      </div>

      {/* Inline Add Existing Relative Modal */}
      {showAddExistingModal && activeTree && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
          onClick={() => setShowAddExistingModal(false)}
        >
          <div
            className="w-full max-w-md rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-5 shadow-xl"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between">
              <h3 className="text-lg font-bold text-[var(--rm-ink)]">Add Existing Relative</h3>
              <button
                type="button"
                onClick={() => setShowAddExistingModal(false)}
                className="rounded p-1 text-[var(--rm-ink-muted)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
              >
                <X className="h-4 w-4" />
              </button>
            </div>
            <p className="mt-0.5 text-xs text-[var(--rm-ink-muted)]">
              Attach an existing person to {activeTree.treeName} without duplicating them.
            </p>
            <div className="mt-4 max-h-60 divide-y divide-[var(--rm-border)] overflow-y-auto rounded-lg border border-[var(--rm-border)]">
              {unlinkedPersons.length === 0 ? (
                <p className="p-4 text-center text-xs text-[var(--rm-ink-muted)]">
                  All existing relatives are already linked to this tree.
                </p>
              ) : (
                unlinkedPersons.map((p) => (
                  <button
                    key={p.id}
                    type="button"
                    onClick={() => {
                      onAddExistingToTree(activeTree.id, p.id);
                      setShowAddExistingModal(false);
                    }}
                    className="flex w-full items-center justify-between px-3 py-2.5 text-left text-xs hover:bg-[var(--rm-surface-alt)] cursor-pointer"
                  >
                    <span className="font-semibold text-[var(--rm-ink)]">{p.fullName}</span>
                    <span className="text-[var(--rm-primary)]">+ Add</span>
                  </button>
                ))
              )}
            </div>
          </div>
        </div>
      )}

      {/* Inline Merge Trees Modal */}
      {showMergeModal && activeTree && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
          onClick={() => setShowMergeModal(false)}
        >
          <div
            className="w-full max-w-md rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-5 shadow-xl"
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="text-lg font-bold text-[var(--rm-ink)]">Merge With Another Tree</h3>
            <p className="mt-1 text-xs text-[var(--rm-ink-muted)]">
              Combine members of {activeTree.treeName} into another tree.
            </p>
            <select
              value={mergeTargetId}
              onChange={(e) => setMergeTargetId(e.target.value)}
              className="mt-4 w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)]"
            >
              {otherTrees.map((t) => (
                <option key={t.id} value={t.id}>
                  {t.treeName}
                </option>
              ))}
            </select>
            <div className="mt-4 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowMergeModal(false)}
                className="rounded-lg border border-[var(--rm-border)] px-3 py-1.5 text-xs cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  if (mergeTargetId) onMergeTrees(activeTree.id, mergeTargetId);
                  setShowMergeModal(false);
                }}
                className="rounded-lg bg-[var(--rm-primary)] px-3 py-1.5 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer"
              >
                Merge Trees
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Inline Connect Branches via Marriage Modal */}
      {showMarriageModal && (
        <div
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4"
          onClick={() => setShowMarriageModal(false)}
        >
          <div
            className="w-full max-w-md rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)] p-5 shadow-xl"
            onClick={(e) => e.stopPropagation()}
          >
            <h3 className="text-lg font-bold text-[var(--rm-ink)]">Connect Branches via Marriage</h3>
            <div className="mt-4 space-y-3">
              <div>
                <label className="mb-1 block text-xs text-[var(--rm-ink-muted)]">Partner 1</label>
                <select
                  value={partnerAId}
                  onChange={(e) => setPartnerAId(e.target.value)}
                  className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)]"
                >
                  {persons.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.fullName}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="mb-1 block text-xs text-[var(--rm-ink-muted)]">Partner 2</label>
                <select
                  value={partnerBId}
                  onChange={(e) => setPartnerBId(e.target.value)}
                  className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)]"
                >
                  {persons.map((p) => (
                    <option key={p.id} value={p.id}>
                      {p.fullName}
                    </option>
                  ))}
                </select>
              </div>
              <div>
                <label className="mb-1 block text-xs text-[var(--rm-ink-muted)]">Notes (optional)</label>
                <input
                  value={marriageNotes}
                  onChange={(e) => setMarriageNotes(e.target.value)}
                  className="w-full rounded-lg border border-[var(--rm-border)] bg-[var(--rm-surface-alt)] px-3 py-2 text-xs text-[var(--rm-ink)]"
                  placeholder="Wedding city or year..."
                />
              </div>
            </div>
            <div className="mt-4 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setShowMarriageModal(false)}
                className="rounded-lg border border-[var(--rm-border)] px-3 py-1.5 text-xs cursor-pointer"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  if (partnerAId && partnerBId && partnerAId !== partnerBId) {
                    onConnectMarriage(partnerAId, partnerBId, marriageNotes);
                    setMarriageNotes('');
                  }
                  setShowMarriageModal(false);
                }}
                className="rounded-lg bg-[var(--rm-primary)] px-3 py-1.5 text-xs font-semibold text-[var(--rm-on-primary)] cursor-pointer"
              >
                Connect
              </button>
            </div>
          </div>
        </div>
      )}
      {/* Inline Link Two Blocks Dialog (Android LinkTwoBlocksDialog parity) */}
      {linkPairPending && (
        <LinkTwoBlocksModal
          sourceSelection={linkPairPending.source}
          targetSelection={linkPairPending.target}
          displayUnits={displayUnits}
          allPersons={persons}
          relationships={relationships}
          onClose={() => setLinkPairPending(null)}
          onConfirmLink={(rel) => {
            if (onCreateDirectRelation) {
              onCreateDirectRelation(rel);
            } else {
              onOpenLinkRelation(rel.personAId);
            }
            setLinkPairPending(null);
            setLinkingSource(null);
          }}
          onRemoveDirectConnection={(aId, bId) => {
            onRemoveDirectConnection?.(aId, bId);
            setLinkPairPending(null);
            setLinkingSource(null);
          }}
        />
      )}

      {/* Inline Sub-Tree Inspector Dialog (Android inspectSubTreesTarget parity) */}
      {inspectSubTreesTarget && (
        <InspectSubTreesModal
          anchors={inspectSubTreesTarget.anchors}
          subTrees={inspectSubTreesTarget.subTrees}
          onClose={() => setInspectSubTreesTarget(null)}
          onSwitchTree={(treeId) => onSelectTree(treeId)}
        />
      )}
    </div>
  );
};
