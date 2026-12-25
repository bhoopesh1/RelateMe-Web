import React, {useCallback, useEffect, useMemo, useRef, useState} from 'react';
import {
  ArrowLeft,
  Link2,
  Maximize2,
  Pause,
  Play,
  Sparkles,
  User,
  X,
  ZoomIn,
  ZoomOut,
} from 'lucide-react';
import {EDGE_COLORS, EDGE_LINE_STYLES, getConnectionSpec} from '../data/themes';
import {buildRadialPlacements, isNonBiologicalRel} from '../domain/graphPhysics';
import {findKinshipPath} from '../domain/kinshipEngine';
import {
  ConnectionStyleConfig,
  EdgeLineStyle,
  Person,
  Relationship,
} from '../types/models';

interface CosmicOrbitCanvasProps {
  persons: Person[];
  relationships: Relationship[];
  defaultRootId: string;
  connectionStyles: ConnectionStyleConfig;
  privacyBlur: boolean;
  onOpenPerson: (personId: string) => void;
  onRequestLink: (sourceId: string, targetId: string) => void;
}

const MIN_ZOOM = 0.35;
const MAX_ZOOM = 2.4;
const RING_1_PX = 186;
const RING_2_PX = 330;
const RING_3_PX = 472;
const ORBIT_PERIOD_MS = 52_000;
const PULSE_PERIOD_MS = 4_800;

export const CosmicOrbitCanvas: React.FC<CosmicOrbitCanvasProps> = ({
  persons,
  relationships,
  defaultRootId,
  connectionStyles,
  privacyBlur,
  onOpenPerson,
  onRequestLink,
}) => {
  const containerRef = useRef<HTMLDivElement>(null);
  const [size, setSize] = useState({w: 960, h: 600});
  const [focusPersonId, setFocusPersonId] = useState(defaultRootId);
  const [focusBackStack, setFocusBackStack] = useState<string[]>([]);
  const [isOrbitAnimating, setIsOrbitAnimating] = useState(false);
  const [showAllInBranch, setShowAllInBranch] = useState(true);
  const [linkSourceId, setLinkSourceId] = useState<string | null>(null);

  // Orbit & pulse phases driven by requestAnimationFrame only when actively orbiting
  const [orbitPhaseRad, setOrbitPhaseRad] = useState(0);
  const [pulsePhaseRad, setPulsePhaseRad] = useState(0);
  const pausedOrbitRef = useRef(0);
  const pausedPulseRef = useRef(0);

  // Focus burst scale (0.96 -> 1.0 in 130ms, matching Android focusTransitionAnim)
  const [burst, setBurst] = useState(1);

  // Viewport transform (panOffset = screen coords of world origin (0, 0))
  const [zoom, setZoom] = useState(1);
  const [pan, setPan] = useState({x: 480, y: 318});
  const [isDragging, setIsDragging] = useState(false);
  const dragRef = useRef<{
    pointerId: number;
    startX: number;
    startY: number;
    origPanX: number;
    origPanY: number;
    captured: boolean;
  } | null>(null);

  useEffect(() => {
    if (!persons.some((p) => p.id === focusPersonId)) {
      setFocusPersonId(defaultRootId || persons[0]?.id || '');
      setFocusBackStack([]);
    }
  }, [persons, focusPersonId, defaultRootId]);

  const centerFocus = useMemo(
    () => persons.find((p) => p.id === focusPersonId) ?? persons[0] ?? null,
    [persons, focusPersonId],
  );

  // Measure container size
  useEffect(() => {
    const el = containerRef.current;
    if (!el) return;
    const update = () => {
      const rect = el.getBoundingClientRect();
      if (rect.width > 0 && rect.height > 0) {
        setSize({w: rect.width, h: rect.height});
      }
    };
    update();
    const ro = new ResizeObserver(update);
    ro.observe(el);
    return () => ro.disconnect();
  }, []);

  const placements = useMemo(() => {
    if (!centerFocus) return [];
    return buildRadialPlacements(
      centerFocus,
      persons,
      relationships,
      showAllInBranch,
      RING_1_PX,
      RING_2_PX,
      RING_3_PX,
    );
  }, [centerFocus, persons, relationships, showAllInBranch]);

  const activeRings = useMemo(() => {
    const seen = new Map<number, number>();
    for (const p of placements) {
      if (!seen.has(p.ringIndex)) seen.set(p.ringIndex, p.radiusPx);
    }
    return [...seen.entries()].sort((a, b) => a[0] - b[0]);
  }, [placements]);

  const maxWorldRadius = useMemo(() => {
    if (activeRings.length === 0) return RING_1_PX + 80;
    return Math.max(...activeRings.map(([, r]) => r)) + 96;
  }, [activeRings]);

  const resetFit = useCallback(() => {
    const availW = Math.max(120, size.w - 40);
    const availH = Math.max(120, size.h - 160);
    const neededDiameter = Math.max(1, maxWorldRadius * 2);
    const fitZoom = Math.max(
      MIN_ZOOM,
      Math.min(MAX_ZOOM, Math.min(availW / neededDiameter, availH / neededDiameter, 1.0)),
    );
    setZoom(fitZoom);
    setPan({x: size.w / 2, y: size.h / 2 + 16});
  }, [size.w, size.h, maxWorldRadius]);

  // Auto-fit when focus, branch filter, or container size changes
  useEffect(() => {
    resetFit();
  }, [centerFocus?.id, showAllInBranch, resetFit]);

  // Focus burst animation (0.96 -> 1.0 in 130ms)
  useEffect(() => {
    let raf = 0;
    const start = performance.now();
    const tick = (now: number) => {
      const t = Math.min(1, (now - start) / 130);
      setBurst(0.96 + 0.04 * (1 - Math.pow(1 - t, 3)));
      if (t < 1) raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [centerFocus?.id, showAllInBranch]);

  // Smooth infinite orbit loop when playing (preserves pausedPhaseRad on pause!)
  useEffect(() => {
    if (!isOrbitAnimating) return;
    let raf = 0;
    let last = performance.now();
    const tick = (now: number) => {
      const dt = now - last;
      last = now;
      pausedOrbitRef.current =
        (pausedOrbitRef.current + (dt / ORBIT_PERIOD_MS) * Math.PI * 2) % (Math.PI * 2);
      pausedPulseRef.current =
        (pausedPulseRef.current + (dt / PULSE_PERIOD_MS) * Math.PI * 2) % (Math.PI * 2);
      setOrbitPhaseRad(pausedOrbitRef.current);
      setPulsePhaseRad(pausedPulseRef.current);
      raf = requestAnimationFrame(tick);
    };
    raf = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(raf);
  }, [isOrbitAnimating]);

  const starDust = useMemo(() => {
    const pts: {cx: number; cy: number; r: number; o: number; phase: number}[] = [];
    for (let i = 0; i < 120; i++) {
      const s = Math.sin(i * 12.9898) * 43758.5453;
      const t = Math.sin(i * 78.233) * 19341.123;
      pts.push({
        cx: (s - Math.floor(s)) * 100,
        cy: (t - Math.floor(t)) * 100,
        r: i % 5 === 0 ? 1.65 : 0.9,
        o: 0.22 + ((i * 17) % 58) / 100,
        phase: i * 0.7,
      });
    }
    return pts;
  }, []);

  const zoomAt = (targetZoom: number, pivotX: number, pivotY: number, panDx = 0, panDy = 0) => {
    const oldZoom = Math.max(0.05, zoom);
    const newZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, targetZoom));
    const ratio = newZoom / oldZoom;
    setPan({
      x: pivotX + panDx - (pivotX - pan.x) * ratio,
      y: pivotY + panDy - (pivotY - pan.y) * ratio,
    });
    setZoom(newZoom);
  };

  const handlePointerDown = (e: React.PointerEvent<HTMLDivElement>) => {
    if (e.button !== 0 && e.pointerType === 'mouse') return;
    if ((e.target as HTMLElement).closest('button, [data-hud="true"]')) return;
    dragRef.current = {
      pointerId: e.pointerId,
      startX: e.clientX,
      startY: e.clientY,
      origPanX: pan.x,
      origPanY: pan.y,
      captured: false,
    };
  };

  const handlePointerMove = (e: React.PointerEvent<HTMLDivElement>) => {
    if (!dragRef.current) return;
    const d = dragRef.current;
    const dx = e.clientX - d.startX;
    const dy = e.clientY - d.startY;
    if (!d.captured && Math.hypot(dx, dy) > 4) {
      setIsDragging(true);
      try {
        e.currentTarget.setPointerCapture(d.pointerId);
        d.captured = true;
      } catch {
        // Ignore if pointer already released
      }
    }
    setPan({
      x: d.origPanX + dx,
      y: d.origPanY + dy,
    });
  };

  const handlePointerUp = () => {
    if (dragRef.current) {
      const d = dragRef.current;
      dragRef.current = null;
      if (d.captured && containerRef.current) {
        try {
          containerRef.current.releasePointerCapture(d.pointerId);
        } catch {
          // Already released
        }
      }
    }
    setIsDragging(false);
  };

  const handleWheel = (e: React.WheelEvent<HTMLDivElement>) => {
    e.preventDefault();
    const rect = containerRef.current?.getBoundingClientRect();
    if (!rect) return;
    const pivotX = e.clientX - rect.left;
    const pivotY = e.clientY - rect.top;
    const factor = e.deltaY < 0 ? 1.12 : 1 / 1.12;
    zoomAt(zoom * factor, pivotX, pivotY);
  };

  const navigateToStar = (target: Person) => {
    if (!centerFocus) return;
    if (linkSourceId) {
      if (linkSourceId === target.id) {
        setLinkSourceId(null);
      } else {
        onRequestLink(linkSourceId, target.id);
        setLinkSourceId(null);
      }
      return;
    }
    if (target.id === centerFocus.id) {
      onOpenPerson(target.id);
      return;
    }
    setFocusBackStack((prev) =>
      prev[prev.length - 1] === centerFocus.id ? prev : [...prev, centerFocus.id],
    );
    setFocusPersonId(target.id);
  };

  const handleBackStar = () => {
    setFocusBackStack((prev) => {
      if (prev.length === 0) return prev;
      const copy = [...prev];
      const last = copy.pop()!;
      setFocusPersonId(last);
      return copy;
    });
  };

  const resolveEdgeColorAndStyle = (rel: Relationship | undefined) => {
    if (!rel) return {color: '#94A3B8', lineStyle: EdgeLineStyle.DOTTED};
    const spec = getConnectionSpec(connectionStyles, rel.type);
    const colorToken = rel.colorToken ?? spec.colorToken;
    const lineStyle =
      rel.lineStyle ??
      (isNonBiologicalRel(rel) ? connectionStyles.nonBioOverrideStyle : spec.lineStyle);
    return {color: EDGE_COLORS[colorToken].hex, lineStyle};
  };

  const relLabelByPersonId = useMemo(() => {
    const map = new Map<string, string>();
    if (!centerFocus) return map;
    for (const pl of placements) {
      if (!pl.directEdge) {
        map.set(pl.person.id, 'Branch Member');
        continue;
      }
      const path = findKinshipPath(centerFocus.id, pl.person.id, persons, relationships);
      map.set(
        pl.person.id,
        path?.englishLabel || pl.directEdge.type.toLowerCase().replace('_', ' '),
      );
    }
    return map;
  }, [centerFocus, placements, persons, relationships]);

  if (!centerFocus) return null;

  const sunPulse = isOrbitAnimating ? 1 + 0.08 * Math.sin(pulsePhaseRad) : 1;
  const sunGlowR = 76 * zoom * sunPulse;
  const centerDisplay = centerFocus.nickname || centerFocus.fullName.split(' ')[0];

  return (
    <div
      ref={containerRef}
      onPointerDown={handlePointerDown}
      onPointerMove={handlePointerMove}
      onPointerUp={handlePointerUp}
      onPointerCancel={handlePointerUp}
      onWheel={handleWheel}
      className={`relative h-full w-full select-none overflow-hidden rounded-xl border border-[var(--rm-border)] touch-none ${
        isDragging ? 'cursor-grabbing' : 'cursor-grab'
      }`}
      style={{
        background: 'radial-gradient(circle at 50% 45%, #142146 0%, #090F24 58%, #040712 100%)',
      }}
    >
      {/* Layer 1: Cosmic Sky, Elliptical Orbital Tracks, Curved Luminous Beams, Sun Corona */}
      <svg className="pointer-events-none absolute inset-0 h-full w-full">
        <defs>
          <radialGradient id="cosmicSunGlow" cx="50%" cy="50%" r="50%">
            <stop offset="0%" stopColor="#F59E0B" stopOpacity="0.44" />
            <stop offset="55%" stopColor="#F59E0B" stopOpacity="0.14" />
            <stop offset="100%" stopColor="#F59E0B" stopOpacity="0" />
          </radialGradient>
        </defs>

        {/* Star dust backdrop with subtle twinkle while orbiting */}
        {starDust.map((s, idx) => {
          const twinkle = isOrbitAnimating
            ? 0.55 + 0.45 * Math.sin(pulsePhaseRad + s.phase)
            : 1;
          return (
            <circle
              key={idx}
              cx={`${s.cx}%`}
              cy={`${s.cy}%`}
              r={s.r}
              fill="#E2E8F0"
              opacity={s.o * twinkle}
            />
          );
        })}

        {/* Elliptical orbital tracks (Android exact ratio: ry = rx * 0.84) */}
        {activeRings.map(([ringIdx, rad]) => (
          <ellipse
            key={ringIdx}
            cx={pan.x}
            cy={pan.y}
            rx={rad * zoom * burst}
            ry={rad * 0.84 * zoom * burst}
            fill="none"
            stroke="#38BDF8"
            strokeOpacity={Math.max(0.12, 0.34 - ringIdx * 0.06)}
            strokeWidth={Math.max(1, 1.2 * zoom)}
            strokeDasharray="6 6"
          />
        ))}

        {/* Curved quadratic connection beams */}
        {placements.map((pl) => {
          const angle = pl.baseAngleRad + orbitPhaseRad * pl.orbitSpeedMultiplier;
          const wx = pl.radiusPx * Math.cos(angle) * burst;
          const wy = pl.radiusPx * 0.84 * Math.sin(angle) * burst;
          const sx = wx * zoom + pan.x;
          const sy = wy * zoom + pan.y;
          const dx = sx - pan.x;
          const dy = sy - pan.y;
          const ctrlX = (pan.x + sx) / 2 - dy * 0.14;
          const ctrlY = (pan.y + sy) / 2 + dx * 0.14;
          const d = `M ${pan.x} ${pan.y} Q ${ctrlX} ${ctrlY} ${sx} ${sy}`;
          const {color, lineStyle} = resolveEdgeColorAndStyle(pl.directEdge);
          const dash = EDGE_LINE_STYLES[lineStyle].dashArray;
          return (
            <g key={`beam_${pl.person.id}`}>
              {pl.directEdge && (
                <path
                  d={d}
                  fill="none"
                  stroke={color}
                  strokeOpacity={0.22}
                  strokeWidth={Math.max(2.6, 8 * zoom)}
                  strokeLinecap="round"
                />
              )}
              <path
                d={d}
                fill="none"
                stroke={color}
                strokeOpacity={pl.directEdge ? 0.9 : 0.45}
                strokeWidth={Math.max(1.5, (pl.directEdge ? 3.2 : 2.1) * zoom)}
                strokeDasharray={dash}
                strokeLinecap="round"
              />
            </g>
          );
        })}

        {/* Sun corona flare */}
        <circle cx={pan.x} cy={pan.y} r={sunGlowR} fill="url(#cosmicSunGlow)" />
      </svg>

      {/* Layer 2A: Orbiting Planet Nodes */}
      {placements.map((pl) => {
        const angle = pl.baseAngleRad + orbitPhaseRad * pl.orbitSpeedMultiplier;
        const wx = pl.radiusPx * Math.cos(angle) * burst;
        const wy = pl.radiusPx * 0.84 * Math.sin(angle) * burst;
        const sx = wx * zoom + pan.x;
        const sy = wy * zoom + pan.y;
        const {color} = resolveEdgeColorAndStyle(pl.directEdge);
        const label = relLabelByPersonId.get(pl.person.id) ?? 'Connected';
        const short = pl.person.nickname || pl.person.fullName.split(' ')[0];
        const isLinkCandidate = Boolean(linkSourceId && linkSourceId !== pl.person.id);

        return (
          <button
            key={pl.person.id}
            type="button"
            data-node="true"
            onClick={() => navigateToStar(pl.person)}
            style={{
              left: 0,
              top: 0,
              width: 112,
              transform: `translate(${sx}px, ${sy}px) translate(-50%, -50%) scale(${zoom})`,
              transformOrigin: 'center center',
            }}
            className="absolute flex flex-col items-center gap-1 text-center cursor-pointer group"
          >
            <div
              className={`flex h-16 w-16 items-center justify-center rounded-full border-2 transition group-hover:scale-105 ${
                isLinkCandidate ? 'ring-2 ring-amber-300' : ''
              }`}
              style={{
                borderColor: color,
                background: `radial-gradient(circle at 30% 25%, ${color}44, #0F172A 82%)`,
                boxShadow: `0 0 18px ${color}44`,
              }}
            >
              <span
                className={`max-w-[85%] truncate text-[11px] font-bold text-slate-50 ${
                  privacyBlur ? 'blur-[2px]' : ''
                }`}
              >
                {short}
              </span>
            </div>
            <span className="max-w-full truncate rounded-md bg-slate-950/75 px-1.5 py-0.5 text-[10px] font-medium text-slate-200 border border-slate-700/60">
              {label}
            </span>
          </button>
        );
      })}

      {/* Layer 2B: Central Solar Sun Block */}
      <button
        type="button"
        data-node="true"
        onClick={() => navigateToStar(centerFocus)}
        style={{
          left: 0,
          top: 0,
          width: 146,
          height: 146,
          transform: `translate(${pan.x}px, ${pan.y}px) translate(-50%, -50%) scale(${zoom})`,
          transformOrigin: 'center center',
          background: 'radial-gradient(circle at 35% 30%, #FDE68A, #F59E0B 62%, #B45309)',
          border: '2.5px solid #FEF3C7',
          boxShadow: '0 0 42px rgba(245,158,11,0.58)',
        }}
        className={`absolute flex flex-col items-center justify-center rounded-full p-3 text-center text-stone-900 transition hover:scale-105 cursor-pointer ${
          linkSourceId === centerFocus.id ? 'ring-4 ring-purple-400' : ''
        }`}
      >
        <span className={`max-w-[90%] truncate text-sm font-bold ${privacyBlur ? 'blur-[2px]' : ''}`}>
          {centerDisplay}
        </span>
        <span className="mt-0.5 text-[10px] font-semibold opacity-80">
          {placements.length} orbiting
        </span>
        <span className="mt-0.5 text-[9.5px] opacity-70">Tap for Profile</span>
      </button>

      {/* Top-Left Interactive Orbit HUD (Exact Android CosmicTreeModesCanvas HUD) */}
      <div
        data-hud="true"
        className="absolute left-3 top-3 z-20 max-w-[270px] space-y-2 rounded-2xl border border-[var(--rm-border)] bg-[var(--rm-surface)]/95 p-3 shadow-lg backdrop-blur-sm"
      >
        <div className="flex items-center gap-2">
          {focusBackStack.length > 0 ? (
            <button
              type="button"
              onClick={handleBackStar}
              title="Back to previous star"
              className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)] hover:opacity-90 cursor-pointer"
            >
              <ArrowLeft className="h-3.5 w-3.5" />
            </button>
          ) : (
            <Sparkles className="h-4 w-4 shrink-0 text-[var(--rm-primary)]" />
          )}
          <div className="min-w-0 flex-1">
            <p className={`truncate text-xs font-bold text-[var(--rm-ink)] ${privacyBlur ? 'blur-[2px]' : ''}`}>
              {centerFocus.fullName}
            </p>
            <p className="truncate text-[10.5px] text-[var(--rm-ink-muted)] tabular-nums">
              Star Orbit · {placements.length} planet{placements.length === 1 ? '' : 's'}
            </p>
          </div>
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          <button
            type="button"
            onClick={() => onOpenPerson(centerFocus.id)}
            className="flex items-center gap-1 rounded-lg bg-[var(--rm-primary)]/12 px-2 py-1 text-[11px] font-bold text-[var(--rm-primary)] hover:bg-[var(--rm-primary)]/20 cursor-pointer"
          >
            <User className="h-3 w-3" /> Profile
          </button>

          <button
            type="button"
            onClick={() => setLinkSourceId((prev) => (prev ? null : centerFocus.id))}
            className={`flex items-center gap-1 rounded-lg px-2 py-1 text-[11px] font-bold cursor-pointer ${
              linkSourceId
                ? 'bg-purple-700 text-white'
                : 'bg-[var(--rm-secondary-container)] text-[var(--rm-on-secondary-container)]'
            }`}
          >
            {linkSourceId ? <X className="h-3 w-3" /> : <Link2 className="h-3 w-3" />}
            {linkSourceId ? 'Cancel Link' : 'Link'}
          </button>

          <button
            type="button"
            onClick={() => setIsOrbitAnimating((v) => !v)}
            className="flex items-center gap-1 rounded-lg bg-[var(--rm-surface-alt)] px-2 py-1 text-[11px] font-semibold text-[var(--rm-ink)] border border-[var(--rm-border)] cursor-pointer"
          >
            {isOrbitAnimating ? <Pause className="h-3 w-3" /> : <Play className="h-3 w-3" />}
            {isOrbitAnimating ? 'Orbiting' : 'Paused'}
          </button>

          <button
            type="button"
            onClick={() => setShowAllInBranch((v) => !v)}
            className={`rounded-lg px-2 py-1 text-[11px] font-semibold cursor-pointer ${
              showAllInBranch
                ? 'bg-[var(--rm-primary-container)] text-[var(--rm-on-primary-container)]'
                : 'bg-[var(--rm-surface-alt)] text-[var(--rm-ink-muted)] border border-[var(--rm-border)]'
            }`}
          >
            {showAllInBranch ? 'All Branch' : 'Direct Only'}
          </button>
        </div>

        <p className="text-[10.5px] leading-tight text-[var(--rm-ink-muted)]">
          {linkSourceId
            ? `Tap another node to link with ${centerDisplay}`
            : 'Tap an outer planet to focus · Tap center for Profile'}
        </p>
      </div>

      {/* Top-Right Isolated Zoom & Fit Controls */}
      <div
        data-hud="true"
        className="absolute right-3 top-3 z-20 flex items-center gap-0.5 rounded-xl border border-[var(--rm-border)] bg-[var(--rm-surface)]/95 px-1 py-1 shadow-md backdrop-blur-sm"
      >
        <button
          type="button"
          disabled={zoom <= MIN_ZOOM + 0.01}
          onClick={() => zoomAt(zoom / 1.25, size.w / 2, size.h / 2)}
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
          onClick={() => zoomAt(zoom * 1.25, size.w / 2, size.h / 2)}
          className="rounded-lg p-1.5 text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] disabled:opacity-35 cursor-pointer"
          title="Zoom in"
          aria-label="Zoom in"
        >
          <ZoomIn className="h-4 w-4" />
        </button>
        <button
          type="button"
          onClick={resetFit}
          className="rounded-lg p-1.5 text-[var(--rm-ink)] hover:bg-[var(--rm-surface-alt)] cursor-pointer"
          title="Fit cosmic tree"
          aria-label="Fit cosmic tree"
        >
          <Maximize2 className="h-3.5 w-3.5" />
        </button>
      </div>
    </div>
  );
};
