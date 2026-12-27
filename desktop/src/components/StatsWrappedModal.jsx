import React, { useMemo, useRef, useState } from "react";
import { X, Sparkles, ChevronLeft, ChevronRight, Download } from "lucide-react";
import { genreLabel, resolveLang } from "../i18n/strings";
import { tmdbPosterUrl } from "../services/tmdb";

const MONTHS = ["E", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D"];

function extractWatchYear(film) {
  if (film.watched && /^\d{4}/.test(film.watched)) return film.watched.slice(0, 4);
  if (film.addedAt > 0) return String(new Date(film.addedAt).getFullYear());
  return null;
}

function extractWatchMonth(film) {
  if (film.watched && /^\d{4}-\d{2}/.test(film.watched)) {
    const m = Number(film.watched.slice(5, 7)) - 1;
    if (m >= 0 && m <= 11) return m;
  }
  if (film.addedAt > 0) return new Date(film.addedAt).getMonth();
  return null;
}

export default function StatsWrappedModal({
  allFilms,
  tab,
  handle,
  langCode,
  strings,
  onSelectFilm,
  onClose,
}) {
  const lang = resolveLang(langCode);
  const currentYear = String(new Date().getFullYear());

  const years = useMemo(() => {
    const set = new Set();
    allFilms.forEach((f) => {
      if (!f.pending) {
        const y = extractWatchYear(f);
        if (y) set.add(y);
      }
    });
    return Array.from(set).sort((a, b) => b.localeCompare(a));
  }, [allFilms]);

  const [selectedYear, setSelectedYear] = useState(
    years.includes(currentYear) ? currentYear : years[0] || "all"
  );
  const [wrappedOpen, setWrappedOpen] = useState(false);
  const [slideIdx, setSlideIdx] = useState(0);
  const wrappedCanvasRef = useRef(null);

  // Tab-scoped stats for main sheet
  const scopedWatched = useMemo(() => {
    return allFilms.filter((f) => {
      if (f.pending || f.type !== tab) return false;
      if (selectedYear !== "all" && extractWatchYear(f) !== selectedYear) return false;
      return true;
    });
  }, [allFilms, tab, selectedYear]);

  // Unified Movies + TV for CinemApp Wrapped!
  const unifiedWatched = useMemo(() => {
    return allFilms.filter((f) => {
      if (f.pending) return false;
      if (selectedYear !== "all" && extractWatchYear(f) !== selectedYear) return false;
      return true;
    });
  }, [allFilms, selectedYear]);

  const stats = useMemo(() => {
    const rated = scopedWatched.filter((f) => f.rating > 0);
    const avg = rated.length ? rated.reduce((s, f) => s + f.rating, 0) / rated.length : 0;
    const months = Array(12).fill(0);
    scopedWatched.forEach((f) => {
      const m = extractWatchMonth(f);
      if (m != null) months[m]++;
    });
    const top = [...rated].sort((a, b) => b.rating - a.rating || (b.addedAt || 0) - (a.addedAt || 0)).slice(0, 6);
    return { count: scopedWatched.length, ratedCount: rated.length, avg, months, top };
  }, [scopedWatched]);

  const wrappedData = useMemo(() => {
    const movies = unifiedWatched.filter((f) => f.type === "movie");
    const tv = unifiedWatched.filter((f) => f.type === "tv");
    const rated = unifiedWatched.filter((f) => f.rating > 0);
    const avg = rated.length ? rated.reduce((s, f) => s + f.rating, 0) / rated.length : 0;
    const months = Array(12).fill(0);
    const genreCounts = new Map();
    const dirCounts = new Map();
    unifiedWatched.forEach((f) => {
      const m = extractWatchMonth(f);
      if (m != null) months[m]++;
      (f.genres || []).forEach((g) => genreCounts.set(g, (genreCounts.get(g) || 0) + 1));
      if (f.director) dirCounts.set(f.director, (dirCounts.get(f.director) || 0) + 1);
    });
    const peakMonthIdx = months.indexOf(Math.max(...months));
    const topGenres = Array.from(genreCounts.entries())
      .sort((a, b) => b[1] - a[1])
      .slice(0, 3)
      .map(([gid, cnt]) => ({ name: genreLabel(gid, lang), cnt }));
    const topDirector = Array.from(dirCounts.entries()).sort((a, b) => b[1] - a[1])[0]?.[0] || "—";
    const podium = [...rated].sort((a, b) => b.rating - a.rating).slice(0, 3);
    const persona =
      avg >= 4.2
        ? "Amante entusiasta del séptimo arte"
        : avg >= 3.4
        ? "Crítico equilibrado de videoclub"
        : "Cinéfilo exigente de paladar fino";

    return {
      total: unifiedWatched.length,
      moviesCount: movies.length,
      tvCount: tv.length,
      avg,
      peakMonth: MONTHS[peakMonthIdx] || "—",
      peakCount: months[peakMonthIdx] || 0,
      topGenres,
      topDirector,
      podium,
      persona,
    };
  }, [unifiedWatched, lang]);

  const downloadWrappedPng = () => {
    const canvas = document.createElement("canvas");
    canvas.width = 1080;
    canvas.height = 1920;
    const ctx = canvas.getContext("2d");
    const g = ctx.createLinearGradient(0, 0, 1080, 1920);
    g.addColorStop(0, "#1c0916");
    g.addColorStop(0.5, "#0d132b");
    g.addColorStop(1, "#07080f");
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, 1080, 1920);

    ctx.textAlign = "center";
    ctx.fillStyle = "#ffd60a";
    ctx.font = "700 38px 'Inter', sans-serif";
    ctx.fillText(`CINEMAPP WRAPPED · ${selectedYear === "all" ? "HISTÓRICO" : selectedYear}`, 540, 180);

    ctx.fillStyle = "#ffffff";
    ctx.font = "800 180px 'Oswald', sans-serif";
    ctx.fillText(String(wrappedData.total), 540, 420);
    ctx.font = "600 42px 'Inter', sans-serif";
    ctx.fillStyle = "rgba(255,255,255,0.8)";
    ctx.fillText(`${wrappedData.moviesCount} películas · ${wrappedData.tvCount} series`, 540, 495);

    ctx.fillStyle = "#ffd60a";
    ctx.font = "700 54px 'Inter', sans-serif";
    ctx.fillText(`★ ${wrappedData.avg.toFixed(1)} / 5.0`, 540, 620);

    ctx.fillStyle = "rgba(255,255,255,0.88)";
    ctx.font = "700 40px 'Inter', sans-serif";
    ctx.fillText("TOP TÍTULOS", 540, 790);
    wrappedData.podium.forEach((f, i) => {
      ctx.fillStyle = "#ffffff";
      ctx.font = "600 44px 'Oswald', sans-serif";
      ctx.fillText(`${i + 1}. ${f.title.slice(0, 28)}  (★ ${f.rating.toFixed(1)})`, 540, 880 + i * 86);
    });

    if (wrappedData.topGenres.length) {
      ctx.fillStyle = "#e8b954";
      ctx.font = "600 36px 'Inter', sans-serif";
      ctx.fillText(
        wrappedData.topGenres.map((x) => x.name).join("  ·  "),
        540,
        1250
      );
    }

    ctx.fillStyle = "rgba(255,255,255,0.75)";
    ctx.font = "italic 500 38px 'Playfair Display', serif";
    ctx.fillText(wrappedData.persona, 540, 1410);

    ctx.fillStyle = "#ffffff";
    ctx.textAlign = "left";
    ctx.font = "700 44px 'Oswald', sans-serif";
    ctx.fillText("CINEMAPP 🎬", 90, 1800);
    ctx.textAlign = "right";
    ctx.fillStyle = "#ffd60a";
    ctx.font = "700 40px 'Inter', sans-serif";
    ctx.fillText(handle || "@cinefilo", 990, 1800);

    const a = document.createElement("a");
    a.href = canvas.toDataURL("image/png");
    a.download = `cinemapp-wrapped-${selectedYear}.png`;
    a.click();
  };

  if (wrappedOpen) {
    const slides = [
      {
        eyebrow: `CINEMAPP WRAPPED · ${selectedYear === "all" ? "TODO" : selectedYear}`,
        big: String(wrappedData.total),
        title: "títulos vistos en total",
        sub: `${wrappedData.moviesCount} películas y ${wrappedData.tvCount} series en tu videoclub.`,
        grad: "linear-gradient(145deg, #4b0d1e, #120c1c)",
      },
      {
        eyebrow: "TU NOTA MEDIA",
        big: `★ ${wrappedData.avg.toFixed(1)}`,
        title: wrappedData.persona,
        sub: `Basado en tus valoraciones de ${selectedYear === "all" ? "toda tu historia" : selectedYear}.`,
        grad: "linear-gradient(145deg, #3c2a07, #110d16)",
      },
      {
        eyebrow: "GÉNEROS FAVORITOS",
        big: wrappedData.topGenres[0]?.name || "Cine",
        title: wrappedData.topGenres.map((g) => `${g.name} (${g.cnt})`).join(" · ") || "Variado",
        sub: `Director más repetido: ${wrappedData.topDirector}`,
        grad: "linear-gradient(145deg, #0b2d39, #0e0e18)",
      },
      {
        eyebrow: "TU PODIO",
        big: wrappedData.podium[0]?.title || "—",
        title: wrappedData.podium.map((f, i) => `#${i + 1} ${f.title} (★${f.rating.toFixed(1)})`).join("  •  "),
        sub: "Las joyas de tu estantería.",
        grad: "linear-gradient(145deg, #2d1246, #0d0c16)",
      },
      {
        eyebrow: "RESUMEN LISTO PARA COMPARTIR",
        big: handle || "@cinefilo",
        title: `${wrappedData.total} títulos · ★ ${wrappedData.avg.toFixed(1)} media`,
        sub: "Descarga tu tarjeta 9:16 en alta resolución para Stories.",
        grad: "linear-gradient(145deg, #51151c, #0c1428)",
        isFinal: true,
      },
    ];
    const cur = slides[slideIdx] || slides[0];

    return (
      <div className="modal-backdrop" onClick={() => setWrappedOpen(false)}>
        <div
          className="wrapped-stage"
          style={{ background: cur.grad }}
          onClick={(e) => e.stopPropagation()}
        >
          <div className="wrapped-progress">
            {slides.map((_, i) => (
              <div key={i} className={i <= slideIdx ? "w-bar active" : "w-bar"} />
            ))}
          </div>
          <button
            type="button"
            className="modal-close-btn"
            onClick={() => setWrappedOpen(false)}
          >
            <X size={20} />
          </button>

          <div className="wrapped-body">
            <span className="wrapped-eyebrow">{cur.eyebrow}</span>
            <div className="wrapped-big">{cur.big}</div>
            <h3>{cur.title}</h3>
            <p>{cur.sub}</p>
            {cur.isFinal && (
              <button type="button" className="primary-btn" onClick={downloadWrappedPng}>
                <Download size={16} />
                <span>{strings.downloadPng}</span>
              </button>
            )}
          </div>

          <div className="wrapped-nav">
            <button
              type="button"
              className="glass-btn"
              disabled={slideIdx === 0}
              onClick={() => setSlideIdx((i) => Math.max(0, i - 1))}
            >
              <ChevronLeft size={18} />
            </button>
            <span className="muted-hint">
              {slideIdx + 1} / {slides.length}
            </span>
            <button
              type="button"
              className="glass-btn"
              disabled={slideIdx === slides.length - 1}
              onClick={() => setSlideIdx((i) => Math.min(slides.length - 1, i + 1))}
            >
              <ChevronRight size={18} />
            </button>
          </div>
          <canvas ref={wrappedCanvasRef} style={{ display: "none" }} />
        </div>
      </div>
    );
  }

  const maxMonth = Math.max(1, ...stats.months);

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="glass-modal medium-modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <div>
            <h2>{strings.statsTitle(selectedYear)}</h2>
            <span className="muted-hint">
              {tab === "tv" ? strings.series : strings.movies}
            </span>
          </div>
          <button type="button" className="modal-close-btn inline" onClick={onClose}>
            <X size={20} />
          </button>
        </div>

        <div className="chip-row" style={{ marginBottom: 14 }}>
          <button
            type="button"
            className={selectedYear === "all" ? "chip active" : "chip"}
            onClick={() => setSelectedYear("all")}
          >
            {strings.allTime}
          </button>
          {years.map((y) => (
            <button
              key={y}
              type="button"
              className={selectedYear === y ? "chip active" : "chip"}
              onClick={() => setSelectedYear(y)}
            >
              {y}
            </button>
          ))}
        </div>

        {/* Unified CinemApp Wrapped CTA */}
        <button
          type="button"
          className="wrapped-banner-btn"
          onClick={() => {
            setSlideIdx(0);
            setWrappedOpen(true);
          }}
        >
          <Sparkles size={20} />
          <div>
            <strong>{strings.openWrapped}</strong>
            <small>{strings.wrappedSubtitle}</small>
          </div>
        </button>

        <div className="stats-kpi-grid">
          <div className="glass-kpi">
            <strong>{stats.count}</strong>
            <span>{strings.watchedTitles}</span>
          </div>
          <div className="glass-kpi">
            <strong style={{ color: "#ffd60a" }}>★ {stats.avg.toFixed(1)}</strong>
            <span>
              {strings.avgRating} ({stats.ratedCount})
            </span>
          </div>
        </div>

        <div className="glass-row col" style={{ marginTop: 12 }}>
          <label>{strings.byMonth}</label>
          <div className="month-bars">
            {stats.months.map((cnt, i) => (
              <div key={i} className="m-col">
                <span className="m-cnt">{cnt || ""}</span>
                <div
                  className={cnt === maxMonth && cnt > 0 ? "m-bar peak" : "m-bar"}
                  style={{ height: `${Math.max(4, Math.round((cnt / maxMonth) * 86))}px` }}
                />
                <span className="m-lbl">{MONTHS[i]}</span>
              </div>
            ))}
          </div>
        </div>

        {stats.top.length > 0 && (
          <div className="glass-row col" style={{ marginTop: 12 }}>
            <label>{strings.topRated}</label>
            <div className="top-list">
              {stats.top.map((f) => (
                <button
                  key={f.id}
                  type="button"
                  className="top-item"
                  onClick={() => {
                    onClose();
                    onSelectFilm(f);
                  }}
                >
                  {f.posterPath ? (
                    <img src={tmdbPosterUrl(f.posterPath, "w92")} alt={f.title} />
                  ) : (
                    <div className="tmdb-thumb-empty">VHS</div>
                  )}
                  <div className="top-item-info">
                    <strong>{f.title}</strong>
                    <span>
                      {[f.year, f.director].filter(Boolean).join(" · ")}
                    </span>
                  </div>
                  <span className="top-star">★ {f.rating.toFixed(1)}</span>
                </button>
              ))}
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
