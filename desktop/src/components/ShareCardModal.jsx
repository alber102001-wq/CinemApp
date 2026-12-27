import React, { useEffect, useRef, useState } from "react";
import { X, Download, Link2 } from "lucide-react";
import { buildReviewShareUrl, renderReviewShareCard } from "../engine/shareCardGenerator";

export default function ShareCardModal({
  film,
  ownerId,
  handle,
  strings,
  onToast,
  onClose,
}) {
  const canvasRef = useRef(null);
  const [includeReview, setIncludeReview] = useState(Boolean(film?.review?.trim()));

  useEffect(() => {
    if (canvasRef.current && film) {
      renderReviewShareCard(canvasRef.current, film, handle, includeReview);
    }
  }, [film, handle, includeReview]);

  const handleDownload = () => {
    if (!canvasRef.current) return;
    const a = document.createElement("a");
    a.href = canvasRef.current.toDataURL("image/png");
    a.download = `cinemapp-${(film.title || "review").toLowerCase().replace(/[^a-z0-9]+/g, "-")}.png`;
    a.click();
  };

  const handleCopyLink = async () => {
    const url = buildReviewShareUrl(ownerId, film, handle);
    try {
      await navigator.clipboard.writeText(url);
      onToast(strings.linkCopied);
    } catch {
      window.prompt("Enlace inteligente:", url);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="glass-modal share-modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <h2>{strings.shareCardTitle}</h2>
          <button type="button" className="modal-close-btn inline" onClick={onClose}>
            <X size={20} />
          </button>
        </div>

        <div className="share-canvas-wrap">
          <canvas ref={canvasRef} className="share-preview-canvas" />
        </div>

        {film?.review?.trim() && (
          <div className="glass-row toggle-row" style={{ marginTop: 12 }}>
            <span>{strings.includeReview}</span>
            <label className="ios-switch">
              <input
                type="checkbox"
                checked={includeReview}
                onChange={(e) => setIncludeReview(e.target.checked)}
              />
              <span className="slider" />
            </label>
          </div>
        )}

        <div className="two-col" style={{ marginTop: 14 }}>
          <button type="button" className="glass-btn" onClick={handleCopyLink}>
            <Link2 size={16} />
            <span>{strings.copyLink}</span>
          </button>
          <button type="button" className="primary-btn" onClick={handleDownload}>
            <Download size={16} />
            <span>{strings.downloadPng}</span>
          </button>
        </div>
      </div>
    </div>
  );
}
