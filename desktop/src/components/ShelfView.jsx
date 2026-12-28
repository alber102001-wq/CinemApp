import React, { useEffect, useMemo, useRef, useState } from "react";
import { renderVhsSpineToCanvas, spineLogicalWidth, tiltOf } from "../engine/vhsArtEngine";
import { generateLitWallDataUrl, getVideoclubTextures } from "../engine/videoclubTextures";

function VhsSpineItem({ film, showStickers, widthPx, heightPx, marginLeftPx = 0, marginRightPx = 0, onSelect }) {
  const canvasRef = useRef(null);
  const tilt = tiltOf(film);
  const origin = tilt < 0 ? "bottom right" : tilt > 0 ? "bottom left" : "bottom center";

  useEffect(() => {
    let cancelled = false;
    if (canvasRef.current && !cancelled) {
      renderVhsSpineToCanvas(canvasRef.current, film, { showStickers });
    }
    return () => {
      cancelled = true;
    };
  }, [
    film.id,
    film.title,
    film.year,
    film.director,
    film.rating,
    film.pending,
    film.posterPath,
    film.logoPath,
    film.arch,
    film.font,
    film.scheme,
    film.seed,
    film.v,
    showStickers,
  ]);

  return (
    <button
      type="button"
      className="vhs-tape-btn"
      style={{
        width: `${widthPx}px`,
        height: `${heightPx}px`,
        marginLeft: marginLeftPx ? `${marginLeftPx}px` : undefined,
        marginRight: marginRightPx ? `${marginRightPx}px` : undefined,
        transformOrigin: origin,
        transform: tilt ? `rotate(${tilt}deg)` : undefined,
      }}
      onClick={() => onSelect(film)}
      title={`${film.title}${film.year ? ` (${film.year})` : ""}${film.rating > 0 ? ` · ★ ${film.rating.toFixed(1)}` : ""}`}
    >
      <canvas ref={canvasRef} className="vhs-tape-canvas" />
    </button>
  );
}

function ShelfTrophyItem({ trophy, widthPx, heightPx, onSelect }) {
  return (
    <button
      type="button"
      className="shelf-trophy-btn"
      style={{ width: `${widthPx}px`, height: `${heightPx}px` }}
      onClick={() => onSelect(trophy.spec.id)}
      title={`🏆 ${trophy.spec.title}`}
    >
      <span className="shelf-trophy-shadow" aria-hidden="true" />
      <img
        src={trophy.spec.image}
        alt={trophy.spec.title}
        className="shelf-trophy-img"
        draggable={false}
      />
    </button>
  );
}

/**
 * Exact 1:1 SVG port of Android ShelfScreen HangingLamps() + NeonSign()
 * over a full-width physically-lit plaster wall texture (edge-to-edge, zero black bars!).
 */
function VideoclubHeader() {
  const headerRef = useRef(null);
  const [size, setSize] = useState(() => ({
    w: Math.max(360, Math.min(1872, window.innerWidth - 48)),
    h: Math.round(Math.max(240, Math.min(360, window.innerWidth * 0.28))),
  }));

  useEffect(() => {
    const el = headerRef.current;
    if (!el) return;
    const measure = () => {
      const w = Math.max(320, Math.round(el.clientWidth));
      const h = Math.max(220, Math.round(el.clientHeight));
      setSize((prev) => (Math.abs(prev.w - w) > 24 || Math.abs(prev.h - h) > 12 ? { w, h } : prev));
    };
    measure();
    const ro = new ResizeObserver(measure);
    ro.observe(el);
    return () => ro.disconnect();
  }, []);

  const W = size.w;
  const H = size.h;
  const s = H / 420;

  const wallUrl = useMemo(() => generateLitWallDataUrl(W, H), [W, H]);

  const lamps = [
    { cx: W * 0.193, cord: H * 0.25, sw: 86 * s, sh: 38 * s },
    { cx: W * 0.5, cord: H * 0.18, sw: 94 * s, sh: 42 * s },
    { cx: W * 0.807, cord: H * 0.27, sw: 86 * s, sh: 38 * s },
  ];

  const neonRailW = Math.min(W * 0.84, 556 * s);
  const neonRailX = (W - neonRailW) / 2;
  const neonY = H * 0.80;
  const railY1 = neonY - 25 * s;
  const railY2 = neonY + 25 * s;

  return (
    <div
      ref={headerRef}
      className="vc-header-wall"
      style={{ backgroundImage: `url(${wallUrl})` }}
      aria-hidden="true"
    >
      <svg
        className="vc-header-svg"
        viewBox={`0 0 ${W} ${H}`}
        preserveAspectRatio="none"
      >
        <defs>
          {/* Matte fabric cord */}
          <linearGradient id="cordGrad" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0%" stopColor="#101114" />
            <stop offset="50%" stopColor="#26282e" />
            <stop offset="100%" stopColor="#0e0f12" />
          </linearGradient>
          {/* Machined brushed brass collar */}
          <linearGradient id="brassCollar" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0%" stopColor="#4e3a1f" />
            <stop offset="35%" stopColor="#a68250" />
            <stop offset="65%" stopColor="#70542f" />
            <stop offset="100%" stopColor="#382814" />
          </linearGradient>
          {/* Tapered matte-black aluminum conical shade */}
          <linearGradient id="shadeGrad" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0%" stopColor="#0e0f12" />
            <stop offset="24%" stopColor="#1f2126" />
            <stop offset="38%" stopColor="#2d3037" />
            <stop offset="58%" stopColor="#181a1e" />
            <stop offset="86%" stopColor="#0d0e11" />
            <stop offset="100%" stopColor="#16181c" />
          </linearGradient>
          {/* Warm brushed brass inner reflector */}
          <radialGradient id="brassReflector" cx="50%" cy="42%" r="55%">
            <stop offset="0%" stopColor="#fff6e3" />
            <stop offset="44%" stopColor="#ffdb9e" />
            <stop offset="78%" stopColor="#b8833d" />
            <stop offset="100%" stopColor="#4d3416" />
          </radialGradient>
          {/* Recessed warm opal bulb */}
          <radialGradient id="opalBulb" cx="50%" cy="45%" r="50%">
            <stop offset="0%" stopColor="#ffffff" />
            <stop offset="60%" stopColor="#ffefc8" />
            <stop offset="100%" stopColor="rgba(255,217,150,0)" />
          </radialGradient>
          {/* Mounting rail gunmetal */}
          <linearGradient id="railMetal" x1="0" y1="0" x2="0" y2="1">
            <stop offset="0%" stopColor="#28272b" />
            <stop offset="100%" stopColor="#121215" />
          </linearGradient>
          {/* Crimson specular glint along mounting rails */}
          <linearGradient id="railGlint" x1="0" y1="0" x2="1" y2="0">
            <stop offset="0%" stopColor="rgba(184,29,19,0)" />
            <stop offset="8%" stopColor="rgba(184,29,19,0.6)" />
            <stop offset="24%" stopColor="rgba(238,45,32,0.8)" />
            <stop offset="50%" stopColor="rgba(255,59,43,0.85)" />
            <stop offset="76%" stopColor="rgba(238,45,32,0.8)" />
            <stop offset="92%" stopColor="rgba(184,29,19,0.6)" />
            <stop offset="100%" stopColor="rgba(184,29,19,0)" />
          </linearGradient>
          <filter id="neonTubeGlow" x="-15%" y="-30%" width="130%" height="160%">
            <feGaussianBlur stdDeviation="4.5" result="blur" />
            <feMerge>
              <feMergeNode in="blur" />
              <feMergeNode in="SourceGraphic" />
            </feMerge>
          </filter>
        </defs>

        {/* 1. Three physical hanging conical pendant lamps */}
        {lamps.map((l, idx) => {
          const rimY = l.cord + l.sh;
          const nh = 6.2 * s;
          const rh = l.sw * 0.5;
          const d = `M ${l.cx - nh} ${l.cord + 2 * s} L ${l.cx + nh} ${l.cord + 2 * s} C ${l.cx + nh + rh * 0.25} ${l.cord + l.sh * 0.36}, ${l.cx + rh * 0.92} ${l.cord + l.sh * 0.78}, ${l.cx + rh} ${rimY} L ${l.cx - rh} ${rimY} C ${l.cx - rh * 0.92} ${l.cord + l.sh * 0.78}, ${l.cx - nh - rh * 0.25} ${l.cord + l.sh * 0.36}, ${l.cx - nh} ${l.cord + 2 * s} Z`;
          return (
            <g key={idx}>
              <rect x={l.cx + 3 * s} y={4 * s} width={2.6 * s} height={l.cord - 4 * s} fill="rgba(0,0,0,0.28)" />
              <rect x={l.cx - 9 * s} y={0} width={18 * s} height={4.5 * s} rx={1.5 * s} fill="#18191e" />
              <rect x={l.cx - 1.3 * s} y={4 * s} width={2.6 * s} height={l.cord - 4 * s} fill="url(#cordGrad)" />
              <rect x={l.cx - 5.2 * s} y={l.cord - 6 * s} width={10.4 * s} height={8.5 * s} rx={2 * s} fill="url(#brassCollar)" />
              <path d={d} fill="url(#shadeGrad)" />
              <ellipse cx={l.cx} cy={rimY} rx={rh - 1.2 * s} ry={4.8 * s} fill="url(#brassReflector)" />
              <ellipse cx={l.cx} cy={rimY - 0.5 * s} rx={rh * 0.38} ry={2.3 * s} fill="url(#opalBulb)" />
              <ellipse cx={l.cx} cy={rimY} rx={rh} ry={4.8 * s} fill="none" stroke="#141519" strokeWidth={1.2 * s} />
            </g>
          );
        })}

        {/* 2. Physical gunmetal mounting rails behind the CINEMAPP neon sign */}
        {[railY1, railY2].map((ry, i) => (
          <g key={i}>
            <rect x={neonRailX} y={ry + 3.4 * s} width={neonRailW} height={4.2 * s} rx={2 * s} fill="rgba(0,0,0,0.65)" />
            <rect x={neonRailX} y={ry} width={neonRailW} height={3.8 * s} rx={2 * s} fill="url(#railMetal)" />
            <rect x={neonRailX} y={ry + 0.3 * s} width={neonRailW} height={1.5 * s} rx={1 * s} fill="url(#railGlint)" />
          </g>
        ))}

        {/* 3. Hollow glass-tube CINEMAPP neon sign (exact 4-layer Android stroke!) */}
        <g fontFamily="'Chonburi', serif" fontSize={86 * s} letterSpacing={-1.5 * s} textAnchor="middle" dominantBaseline="central">
          {/* Wall shadow */}
          <text x={W * 0.5 + 2 * s} y={neonY + 4 * s} fill="none" stroke="rgba(6,2,2,0.45)" strokeWidth={3.8 * s}>CINEMAPP</text>
          {/* Tight crimson outer optical glow */}
          <text x={W * 0.5} y={neonY} fill="none" stroke="#e5281b" strokeWidth={3.4 * s} filter="url(#neonTubeGlow)">CINEMAPP</text>
          {/* Vivid crimson neon glass tube */}
          <text x={W * 0.5} y={neonY} fill="none" stroke="#ff4636" strokeWidth={2.2 * s}>CINEMAPP</text>
          {/* Crisp warm-white incandescent inner filament */}
          <text x={W * 0.5} y={neonY} fill="none" stroke="#ffeae3" strokeWidth={0.95 * s}>CINEMAPP</text>
        </g>
      </svg>
    </div>
  );
}

function mergeFilmsAndTrophies(films, activeTrophies) {
  const result = films.map((film) => ({ kind: "tape", film }));
  if (!activeTrophies || !activeTrophies.length) return result;

  const explicit = activeTrophies
    .filter((t) => typeof t.slotIndex === "number" && t.slotIndex >= 0)
    .sort((a, b) => a.slotIndex - b.slotIndex);
  const auto = activeTrophies.filter((t) => !(typeof t.slotIndex === "number" && t.slotIndex >= 0));

  if (auto.length > 0) {
    const baseCount = result.length;
    auto.forEach((entry, idx) => {
      const targetIdx =
        baseCount === 0
          ? result.length
          : Math.min(result.length, Math.max(0, Math.floor(((idx + 1) * baseCount) / (auto.length + 1)) + idx));
      result.splice(targetIdx, 0, { kind: "trophy", trophy: entry.progress });
    });
  }

  for (const entry of explicit) {
    const clamped = Math.max(0, Math.min(result.length, entry.slotIndex));
    result.splice(clamped, 0, { kind: "trophy", trophy: entry.progress });
  }

  return result;
}

export default function ShelfView({
  films,
  activeTrophies = [],
  tab,
  zoom,
  showStickers,
  strings,
  hasFilters,
  onSelectFilm,
  onSelectTrophy,
  onWheelZoom,
}) {
  const cabinetRef = useRef(null);
  const [shelfInnerWidth, setShelfInnerWidth] = useState(() => Math.max(800, window.innerWidth - 110));
  const textures = useMemo(() => getVideoclubTextures(), []);

  useEffect(() => {
    const el = cabinetRef.current;
    if (!el) return;
    const measure = () => {
      const w = Math.max(360, el.clientWidth - 74);
      setShelfInnerWidth(w);
    };
    measure();
    const ro = new ResizeObserver(measure);
    ro.observe(el);
    return () => ro.disconnect();
  }, []);

  const rows = useMemo(() => {
    const merged = mergeFilmsAndTrophies(films, activeTrophies);
    if (!merged.length) return [];

    const baseScale = 1.28 * zoom;
    const gap = 1;
    const packed = [];
    let current = [];
    let currentW = 0;

    const tiltExtraLogical = (film) => {
      const deg = Math.abs(tiltOf(film));
      return deg > 0 ? Math.ceil(300 * Math.sin((deg * Math.PI) / 180)) + 2 : 0;
    };

    const itemLogicalW = (it) =>
      it.kind === "tape"
        ? spineLogicalWidth(it.film) + tiltExtraLogical(it.film)
        : it.trophy.spec.widthUnits + 10;

    for (const item of merged) {
      const estW = itemLogicalW(item) * baseScale + gap;
      if (current.length > 0 && currentW + estW > shelfInnerWidth + 8) {
        packed.push({ items: current, isFull: true });
        current = [];
        currentW = 0;
      }
      current.push(item);
      currentW += estW;
    }
    if (current.length > 0) {
      packed.push({ items: current, isFull: false });
    }

    return packed.map((row) => {
      const sumLogical = row.items.reduce((s, it) => s + itemLogicalW(it), 0);
      const avail = shelfInnerWidth - (row.items.length - 1) * gap;
      const rowScale = row.isFull ? avail / sumLogical : baseScale;
      const tapeHeightPx = Math.round(300 * rowScale);
      return {
        items: row.items.map((it) => {
          if (it.kind === "tape") {
            const deg = tiltOf(it.film);
            const extraPx = Math.round(tiltExtraLogical(it.film) * rowScale);
            return {
              kind: "tape",
              film: it.film,
              widthPx: Math.round(spineLogicalWidth(it.film) * rowScale),
              heightPx: tapeHeightPx,
              marginLeftPx: deg < 0 ? extraPx : 0,
              marginRightPx: deg > 0 ? extraPx : 0,
            };
          }
          return {
            kind: "trophy",
            trophy: it.trophy,
            widthPx: Math.round((it.trophy.spec.widthUnits + 10) * rowScale),
            heightPx: Math.round(it.trophy.spec.heightUnits * rowScale),
          };
        }),
      };
    });
  }, [films, activeTrophies, shelfInnerWidth, zoom]);

  return (
    <div
      className="videoclub-viewport"
      onWheel={(e) => {
        if (e.ctrlKey || e.metaKey) {
          e.preventDefault();
          onWheelZoom(e.deltaY < 0 ? 0.1 : -0.1);
        }
      }}
    >
      {/* 1:1 Android Lit Plaster Wall + Conical Lamps + Hollow Glass Neon Sign */}
      <VideoclubHeader />

      {/* Full-Width Aged Solid-Walnut Bookshelf (exact Android wood textures & joinery!) */}
      <section ref={cabinetRef} className="wood-cabinet">
        <div
          className="wood-post wood-post-left"
          style={{ backgroundImage: `url(${textures.post})` }}
          aria-hidden="true"
        />
        <div
          className="wood-post wood-post-right"
          style={{ backgroundImage: `url(${textures.post})` }}
          aria-hidden="true"
        />

        <div
          className="wood-crown"
          style={{ backgroundImage: `url(${textures.crown})` }}
        />

        {rows.length === 0 ? (
          <div
            className="empty-shelf-bay"
            style={{ backgroundImage: `url(${textures.back})` }}
          >
            <p>{hasFilters ? strings.emptyFilter : strings.emptyShelf}</p>
          </div>
        ) : (
          rows.map((row, idx) => (
            <div key={idx} className="shelf-bay">
              <div
                className="shelf-backwall"
                style={{ backgroundImage: `url(${textures.back})` }}
              >
                <div className="shelf-bay-ao" aria-hidden="true" />
                <div className="tape-row">
                  {row.items.map((it) =>
                    it.kind === "tape" ? (
                      <VhsSpineItem
                        key={it.film.id}
                        film={it.film}
                        showStickers={showStickers}
                        widthPx={it.widthPx}
                        heightPx={it.heightPx}
                        marginLeftPx={it.marginLeftPx}
                        marginRightPx={it.marginRightPx}
                        onSelect={onSelectFilm}
                      />
                    ) : (
                      <ShelfTrophyItem
                        key={`trophy-${it.trophy.spec.id}`}
                        trophy={it.trophy}
                        widthPx={it.widthPx}
                        heightPx={it.heightPx}
                        onSelect={onSelectTrophy}
                      />
                    )
                  )}
                </div>
              </div>
              <div
                className="wood-plank"
                style={{ backgroundImage: `url(${textures.plank})` }}
              >
                <span className="shelf-plaque">{strings.shelfLabel(tab, idx + 1)}</span>
              </div>
            </div>
          ))
        )}

        <div
          className="wood-base"
          style={{ backgroundImage: `url(${textures.plank})` }}
        />
      </section>
    </div>
  );
}
