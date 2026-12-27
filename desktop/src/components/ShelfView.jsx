import React, { useEffect, useMemo, useRef } from "react";
import { renderVhsSpineToCanvas } from "../engine/vhsArtEngine";

function VhsSpineItem({ film, showStickers, widthPx, heightPx, onSelect }) {
  const canvasRef = useRef(null);

  useEffect(() => {
    if (canvasRef.current) {
      renderVhsSpineToCanvas(canvasRef.current, film, { showStickers });
    }
  }, [
    film.id,
    film.title,
    film.year,
    film.director,
    film.rating,
    film.pending,
    film.posterPath,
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
      style={{ width: `${widthPx}px`, height: `${heightPx}px` }}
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

  const tapeWidth = Math.round(58 * zoom);
  const tapeHeight = Math.round(296 * zoom);

  // Compute how many VHS tapes fit nicely on each wooden shelf row
  const perRow = useMemo(() => {
    const avail = Math.max(480, Math.min(window.innerWidth - 110, 1460));
    return Math.max(6, Math.floor(avail / (tapeWidth + 4)));
  }, [tapeWidth]);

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
                      widthPx={tapeWidth}
                      heightPx={tapeHeight}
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
