import React, { useEffect, useMemo, useRef } from "react";
import { renderVhsSpineToCanvas, spineLogicalWidth, tiltOf } from "../engine/vhsArtEngine";

function VhsSpineItem({ film, showStickers, zoom, onSelect }) {
  const canvasRef = useRef(null);
  const wPx = Math.round(spineLogicalWidth(film) * 1.16 * zoom);
  const hPx = Math.round(300 * 1.16 * zoom);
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
        width: `${wPx}px`,
        height: `${hPx}px`,
        transform: tilt ? `rotate(${tilt}deg)` : undefined,
        marginInline: tilt ? `${Math.abs(tilt) * 2}px` : undefined,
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
  const containerRef = useRef(null);

  const avgTapeWidth = Math.round(43 * 1.16 * zoom);

  const perRow = useMemo(() => {
    const avail = Math.max(480, Math.min(window.innerWidth - 110, 1460));
    return Math.max(8, Math.floor(avail / (avgTapeWidth + 2)));
  }, [avgTapeWidth]);

  const rows = useMemo(() => {
    if (!films.length) return [];
    const out = [];
    for (let i = 0; i < films.length; i += perRow) {
      out.push(films.slice(i, i + perRow));
    }
    return out;
  }, [films, perRow]);

  return (
    <div
      ref={containerRef}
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

      {/* Aged Solid-Wood Bookshelf */}
      <section className="wood-cabinet">
        <div className="wood-crown" />

        {rows.length === 0 ? (
          <div className="empty-shelf-bay">
            <p>{hasFilters ? strings.emptyFilter : strings.emptyShelf}</p>
          </div>
        ) : (
          rows.map((rowFilms, idx) => (
            <div key={idx} className="shelf-bay">
              <div className="shelf-backwall">
                <div className="tape-row">
                  {rowFilms.map((film) => (
                    <VhsSpineItem
                      key={film.id}
                      film={film}
                      showStickers={showStickers}
                      zoom={zoom}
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
