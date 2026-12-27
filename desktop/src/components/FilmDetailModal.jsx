import React, { useState } from "react";
import { X, Share2, Trash2 } from "lucide-react";
import VhsBox3D from "./VhsBox3D";
import StarRating from "./StarRating";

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
            </div>
          </div>

          {/* Right Column: Metadata, Rating & Review */}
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
              <div className="glass-row">
                <span>{strings.rating}</span>
                <StarRating
                  value={draft.rating || 0}
                  readOnly={readOnly}
                  size={34}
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
                  className="glass-textarea desktop-review-area"
                  rows={7}
                  maxLength={5000}
                  placeholder={strings.reviewPlaceholder}
                  value={draft.review || ""}
                  onChange={(e) => setDraft((d) => ({ ...d, review: e.target.value }))}
                />
              )}
            </div>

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
