import React, { useState } from "react";
import { X, Share2, Trash2, Sliders, Star } from "lucide-react";
import VhsBox3D from "./VhsBox3D";
import { VHS_ARCHETYPES, VHS_FONTS, VHS_PALETTES } from "../engine/vhsArtEngine";

function StarPicker({ value, onChange, disabled }) {
  const steps = [0.5, 1, 1.5, 2, 2.5, 3, 3.5, 4, 4.5, 5];
  return (
    <div className="star-picker">
      <div className="star-visual">
        {[1, 2, 3, 4, 5].map((n) => {
          const fill = value >= n ? "full" : value >= n - 0.5 ? "half" : "empty";
          return (
            <span key={n} className={`star-icon ${fill}`}>
              {fill === "full" ? "★" : fill === "half" ? "⯪" : "☆"}
            </span>
          );
        })}
        <span className="star-num">{value > 0 ? value.toFixed(1) : "—"}</span>
      </div>
      {!disabled && (
        <div className="star-chips">
          <button type="button" className={value === 0 ? "chip active" : "chip"} onClick={() => onChange(0)}>
            0
          </button>
          {steps.map((s) => (
            <button
              key={s}
              type="button"
              className={value === s ? "chip active" : "chip"}
              onClick={() => onChange(s)}
            >
              {s}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}

export default function FilmDetailModal({
  film,
  readOnly,
  showStickers,
  strings,
  onClose,
  onSave,
  onDelete,
  onShare,
}) {
  const [draft, setDraft] = useState({ ...film });
  const [showSpineCustom, setShowSpineCustom] = useState(false);
  const [saving, setSaving] = useState(false);

  const handleSave = async () => {
    setSaving(true);
    try {
      await onSave({
        ...draft,
        rating: draft.pending ? 0 : draft.rating,
        v: (draft.v || 1) + 1,
      });
      onClose();
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="glass-modal detail-modal" onClick={(e) => e.stopPropagation()}>
        <button type="button" className="modal-close-btn" onClick={onClose} aria-label="Cerrar">
          <X size={20} />
        </button>

        <div className="detail-grid">
          {/* Left Column: Interactive 3D VHS Slipcase */}
          <div className="detail-left">
            <VhsBox3D film={draft} showStickers={showStickers} />
            <div className="detail-quick-actions">
              <button type="button" className="glass-btn" onClick={() => onShare(draft)}>
                <Share2 size={16} />
                <span>{strings.share}</span>
              </button>
              {!readOnly && (
                <button
                  type="button"
                  className={showSpineCustom ? "glass-btn active" : "glass-btn"}
                  onClick={() => setShowSpineCustom((v) => !v)}
                >
                  <Sliders size={16} />
                  <span>{strings.customizeSpine}</span>
                </button>
              )}
            </div>
          </div>

          {/* Right Column: Metadata, Rating, Review & Customization */}
          <div className="detail-right">
            <h2 className="detail-title">{draft.title}</h2>
            <p className="detail-meta">
              {[
                draft.type === "tv" ? strings.tv : strings.movie,
                draft.year,
                draft.director,
                draft.watched ? `${strings.watchedDate}: ${draft.watched}` : null,
              ]
                .filter(Boolean)
                .join(" · ")}
            </p>

            {!readOnly && (
              <div className="glass-row toggle-row">
                <span>{strings.pending}</span>
                <label className="ios-switch">
                  <input
                    type="checkbox"
                    checked={Boolean(draft.pending)}
                    onChange={(e) => setDraft((d) => ({ ...d, pending: e.target.checked }))}
                  />
                  <span className="slider" />
                </label>
              </div>
            )}

            {!draft.pending && (
              <div className="glass-row col">
                <div className="row-head">
                  <span>
                    <Star size={14} style={{ verticalAlign: "-2px", marginRight: 6 }} />
                    {strings.rating}
                  </span>
                </div>
                <StarPicker
                  value={draft.rating || 0}
                  disabled={readOnly}
                  onChange={(r) => setDraft((d) => ({ ...d, rating: r }))}
                />
              </div>
            )}

            {!draft.pending && !readOnly && (
              <div className="glass-row">
                <label htmlFor="watched-input">{strings.watchedDate}</label>
                <input
                  id="watched-input"
                  type="date"
                  className="glass-input compact"
                  value={draft.watched || ""}
                  onChange={(e) => setDraft((d) => ({ ...d, watched: e.target.value || null }))}
                />
              </div>
            )}

            <div className="glass-row col">
              <label>{strings.review}</label>
              {readOnly ? (
                <p className="review-readonly">{draft.review || "—"}</p>
              ) : (
                <textarea
                  className="glass-textarea"
                  rows={5}
                  maxLength={5000}
                  placeholder={strings.reviewPlaceholder}
                  value={draft.review || ""}
                  onChange={(e) => setDraft((d) => ({ ...d, review: e.target.value }))}
                />
              )}
            </div>

            {showSpineCustom && !readOnly && (
              <div className="glass-row col spine-custom-box">
                <label>{strings.spineColor}</label>
                <div className="palette-dots">
                  <button
                    type="button"
                    className={draft.scheme == null || draft.scheme < 0 ? "pal-dot auto active" : "pal-dot auto"}
                    onClick={() => setDraft((d) => ({ ...d, scheme: -1 }))}
                  >
                    A
                  </button>
                  {VHS_PALETTES.map((p, idx) => (
                    <button
                      key={idx}
                      type="button"
                      className={draft.scheme === idx ? "pal-dot active" : "pal-dot"}
                      style={{ background: p.bg, borderColor: p.accent }}
                      onClick={() => setDraft((d) => ({ ...d, scheme: idx }))}
                    />
                  ))}
                </div>

                <label style={{ marginTop: 10 }}>{strings.spineFont}</label>
                <div className="chip-row">
                  <button
                    type="button"
                    className={draft.font == null || draft.font < 0 ? "chip active" : "chip"}
                    onClick={() => setDraft((d) => ({ ...d, font: -1 }))}
                  >
                    {strings.auto}
                  </button>
                  {VHS_FONTS.map((f, idx) => (
                    <button
                      key={f.name}
                      type="button"
                      className={draft.font === idx ? "chip active" : "chip"}
                      onClick={() => setDraft((d) => ({ ...d, font: idx }))}
                    >
                      {f.name}
                    </button>
                  ))}
                </div>

                <label style={{ marginTop: 10 }}>{strings.spineLayout}</label>
                <div className="chip-row">
                  <button
                    type="button"
                    className={!draft.arch ? "chip active" : "chip"}
                    onClick={() => setDraft((d) => ({ ...d, arch: null }))}
                  >
                    {strings.auto}
                  </button>
                  {VHS_ARCHETYPES.map((a) => (
                    <button
                      key={a}
                      type="button"
                      className={draft.arch === a ? "chip active" : "chip"}
                      onClick={() => setDraft((d) => ({ ...d, arch: a }))}
                    >
                      {a}
                    </button>
                  ))}
                </div>
              </div>
            )}

            {!readOnly && (
              <div className="modal-footer-actions">
                <button
                  type="button"
                  className="danger-btn"
                  onClick={() => {
                    if (window.confirm(strings.confirmDelete)) {
                      onDelete(film.id);
                      onClose();
                    }
                  }}
                >
                  <Trash2 size={16} />
                  <span>{strings.delete}</span>
                </button>
                <button type="button" className="primary-btn" disabled={saving} onClick={handleSave}>
                  {saving ? "…" : strings.save}
                </button>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
