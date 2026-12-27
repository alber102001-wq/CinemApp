import React, { useEffect, useMemo, useRef, useState } from "react";
import { renderVhsSpineToCanvas, spineLogicalWidth, tiltOf } from "../engine/vhsArtEngine";

function VhsSpineItem({ film, showStickers, widthPx, heightPx, onSelect }) {
  const canvasRef = useRef(null);
  const tilt = tiltOf(film);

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
        transform: tilt ? `rotate(${tilt}deg)` : undefined,
      }}
      onClick={() => onSelect(film)}
      title={`${film.title}${film.year ? ` (${film.year})` : ""}${film.rating > 0 ? ` · ★ ${film.rating.toFixed(1)}` : ""}`}
    >
      <canvas ref={canvasRef} className="vhs-tape-canvas" />
    </button>
  );
}

export default function ShelfView({
  films,
  tab,
  zoom,
  showStickers,
  strings,
  hasFilters,
  onSelectFilm,
  onWheelZoom,
}) {
  const cabinetRef = useRef(null);
  const [shelfInnerWidth, setShelfInnerWidth] = useState(() => Math.max(800, window.innerWidth - 110));

  useEffect(() => {
    const el = cabinetRef.current;
    if (!el) return;
    const measure = () => {
      // Subtract side borders (32px) + backwall horizontal padding (28px)
      const w = Math.max(360, el.clientWidth - 60);
      setShelfInnerWidth(w);
    };
    measure();
    const ro = new ResizeObserver(measure);
    ro.observe(el);
    return () => ro.disconnect();
  }, []);

  // Pack rows using each film's exact Android logical width (40..46),
  // and scale each full row so the VHS tapes fill 100% of the shelf edge-to-edge!
  const rows = useMemo(() => {
    if (!films.length) return [];
    const baseScale = 1.28 * zoom;
    const gap = 1;
    const packed = [];
    let current = [];
    let currentW = 0;

    for (const film of films) {
      const lw = spineLogicalWidth(film);
      const estW = lw * baseScale + gap;
      if (current.length > 0 && currentW + estW > shelfInnerWidth + 8) {
        packed.push({ films: current, isFull: true });
        current = [];
        currentW = 0;
      }
      current.push(film);
      currentW += estW;
    }
    if (current.length > 0) {
      packed.push({ films: current, isFull: false });
    }

    return packed.map((row) => {
      const sumLogical = row.films.reduce((s, f) => s + spineLogicalWidth(f), 0);
      const availForTapes = shelfInnerWidth - (row.films.length - 1) * gap;
      // Full rows stretch cleanly to fill 100% of the wooden bay; last partial row keeps consistent scale
      const rowScale = row.isFull ? availForTapes / sumLogical : baseScale;
      const heightPx = Math.round(300 * rowScale);
      return {
        heightPx,
        items: row.films.map((film) => ({
          film,
          widthPx: Math.round(spineLogicalWidth(film) * rowScale),
        })),
      };
    });
  }, [films, shelfInnerWidth, zoom]);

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
      {/* Hanging Pendant Lamps + Volumetric Ceiling Light */}
      <div className="ceiling-stage" aria-hidden="true">
        <div className="lamp-row">
          <div className="pendant-lamp">
            <div className="lamp-cord" />
            <div className="lamp-shade" />
            <div className="lamp-bulb" />
            <div className="lamp-pool" />
          </div>
          <div className="pendant-lamp lamp-center">
            <div className="lamp-cord" />
            <div className="lamp-shade" />
            <div className="lamp-bulb" />
            <div className="lamp-pool" />
          </div>
          <div className="pendant-lamp">
            <div className="lamp-cord" />
            <div className="lamp-shade" />
            <div className="lamp-bulb" />
            <div className="lamp-pool" />
          </div>
        </div>

        {/* Realistic CINEMAPP Neon Sign */}
        <div className="neon-sign-wrap">
          <div className="neon-backglow" />
          <div className="neon-sign-text">CINEMAPP</div>
        </div>
      </div>

      {/* Full-Width Aged Solid-Wood Bookshelf */}
      <section ref={cabinetRef} className="wood-cabinet">
        <div className="wood-crown" />

        {rows.length === 0 ? (
          <div className="empty-shelf-bay">
            <p>{hasFilters ? strings.emptyFilter : strings.emptyShelf}</p>
          </div>
        ) : (
          rows.map((row, idx) => (
            <div key={idx} className="shelf-bay">
              <div className="shelf-backwall">
                <div className="tape-row">
                  {row.items.map(({ film, widthPx }) => (
                    <VhsSpineItem
                      key={film.id}
                      film={film}
                      showStickers={showStickers}
                      widthPx={widthPx}
                      heightPx={row.heightPx}
                      onSelect={onSelectFilm}
                    />
                  ))}
                </div>
              </div>
              <div className="wood-plank">
                <span className="shelf-plaque">{strings.shelfLabel(tab, idx + 1)}</span>
              </div>
            </div>
          ))
        )}

        <div className="wood-base" />
      </section>
    </div>
  );
}
