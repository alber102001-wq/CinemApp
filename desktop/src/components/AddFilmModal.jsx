import React, { useEffect, useState } from "react";
import { Search, X } from "lucide-react";
import { fetchTmdbDetails, searchTmdbMulti, tmdbPosterUrl } from "../services/tmdb";

export default function AddFilmModal({ defaultTab, langCode, strings, onClose, onAdd }) {
  const [query, setQuery] = useState("");
  const [results, setResults] = useState([]);
  const [searching, setSearching] = useState(false);
  const [selectedDetails, setSelectedDetails] = useState(null);

  const [type, setType] = useState(defaultTab === "tv" ? "tv" : "movie");
  const [title, setTitle] = useState("");
  const [year, setYear] = useState("");
  const [director, setDirector] = useState("");
  const [pending, setPending] = useState(false);
  const [rating, setRating] = useState(4.0);
  const [watched, setWatched] = useState(() => new Date().toISOString().slice(0, 10));
  const [review, setReview] = useState("");
  const [saving, setSaving] = useState(false);

  useEffect(() => {
    const q = query.trim();
    if (q.length < 2) {
      setResults([]);
      return;
    }
    const timer = setTimeout(async () => {
      setSearching(true);
      try {
        const list = await searchTmdbMulti(q, langCode);
        setResults(list);
      } catch {
        setResults([]);
      } finally {
        setSearching(false);
      }
    }, 320);
    return () => clearTimeout(timer);
  }, [query, langCode]);

  const handlePickResult = async (item) => {
    setType(item.mediaType === "tv" ? "tv" : "movie");
    setTitle(item.title);
    setYear(item.year || "");
    setResults([]);
    setQuery("");
    const details = await fetchTmdbDetails(item.mediaType, item.id, langCode);
    if (details) {
      setSelectedDetails(details);
      if (details.director) setDirector(details.director);
      if (details.year) setYear(details.year);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!title.trim()) return;
    setSaving(true);
    try {
      const now = Date.now();
      const id = `f${now.toString(36)}${Math.floor(100 + Math.random() * 900).toString(36)}`;
      await onAdd({
        id,
        type,
        title: title.trim(),
        year: year.trim() || null,
        director: director.trim() || selectedDetails?.director || null,
        rating: pending ? 0 : rating,
        review: review.trim(),
        watched: pending ? null : watched || null,
        pending,
        addedAt: now,
        pos: 0,
        v: 1,
        tmdbId: selectedDetails?.tmdbId || null,
        mt: selectedDetails?.mt || type,
        posterPath: selectedDetails?.posterPath || null,
        logoPath: selectedDetails?.logoPath || null,
        cast: selectedDetails?.cast || [],
        genres: selectedDetails?.genres || [],
        seed: Math.floor(Math.random() * 999999),
      });
      onClose();
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="glass-modal medium-modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <h2>{strings.addTitle}</h2>
          <button type="button" className="modal-close-btn inline" onClick={onClose}>
            <X size={20} />
          </button>
        </div>

        {/* Live TMDB Search */}
        <div className="search-box-wrap">
          <Search size={16} className="search-ico" />
          <input
            type="text"
            className="glass-input with-ico"
            placeholder={strings.searchTmdb}
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            autoFocus
          />
        </div>

        {searching && <div className="muted-hint">Buscando en TMDB…</div>}
        {results.length > 0 && (
          <div className="tmdb-results">
            {results.map((r) => (
              <button
                key={`${r.mediaType}-${r.id}`}
                type="button"
                className="tmdb-item"
                onClick={() => handlePickResult(r)}
              >
                {r.posterPath ? (
                  <img src={tmdbPosterUrl(r.posterPath, "w92")} alt={r.title} />
                ) : (
                  <div className="tmdb-thumb-empty">VHS</div>
                )}
                <div className="tmdb-item-info">
                  <strong>{r.title}</strong>
                  <span>
                    {r.mediaType === "tv" ? strings.tv : strings.movie}
                    {r.year ? ` · ${r.year}` : ""}
                  </span>
                </div>
              </button>
            ))}
          </div>
        )}

        <form onSubmit={handleSubmit} className="form-stack">
          <div className="segmented-pill">
            <button
              type="button"
              className={type === "movie" ? "seg active" : "seg"}
              onClick={() => setType("movie")}
            >
              {strings.movie}
            </button>
            <button
              type="button"
              className={type === "tv" ? "seg active" : "seg"}
              onClick={() => setType("tv")}
            >
              {strings.tv}
            </button>
          </div>

          <div className="two-col">
            <input
              type="text"
              className="glass-input"
              placeholder={strings.title}
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              required
            />
            <input
              type="text"
              className="glass-input"
              placeholder={strings.year}
              value={year}
              onChange={(e) => setYear(e.target.value)}
              maxLength={4}
            />
          </div>

          <input
            type="text"
            className="glass-input"
            placeholder={strings.director}
            value={director}
            onChange={(e) => setDirector(e.target.value)}
          />

          <div className="glass-row toggle-row">
            <span>{strings.pending}</span>
            <label className="ios-switch">
              <input
                type="checkbox"
                checked={pending}
                onChange={(e) => setPending(e.target.checked)}
              />
              <span className="slider" />
            </label>
          </div>

          {!pending && (
            <>
              <div className="glass-row">
                <span>
                  {strings.rating}: <strong style={{ color: "#ffd60a" }}>★ {rating.toFixed(1)}</strong>
                </span>
                <input
                  type="range"
                  min="0"
                  max="5"
                  step="0.5"
                  value={rating}
                  onChange={(e) => setRating(Number(e.target.value))}
                  style={{ width: 180 }}
                />
              </div>

              <div className="glass-row">
                <span>{strings.watchedDate}</span>
                <input
                  type="date"
                  className="glass-input compact"
                  value={watched}
                  onChange={(e) => setWatched(e.target.value)}
                />
              </div>
            </>
          )}

          <textarea
            className="glass-textarea"
            rows={4}
            placeholder={strings.reviewPlaceholder}
            value={review}
            onChange={(e) => setReview(e.target.value)}
          />

          <div className="modal-footer-actions">
            <button type="button" className="glass-btn" onClick={onClose}>
              {strings.cancel}
            </button>
            <button type="submit" className="primary-btn" disabled={saving || !title.trim()}>
              {saving ? "…" : strings.save}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
