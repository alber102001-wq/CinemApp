import React, { useState } from "react";

/**
 * Clean 5-star interactive SVG rating picker (0.5 increments, no numeric chips).
 * Clicking the left half of star N sets N - 0.5; right half sets N.
 * Clicking the currently active value clears to 0.
 */
export default function StarRating({ value = 0, onChange, readOnly = false, size = 34 }) {
  const [hoverVal, setHoverVal] = useState(null);
  const display = hoverVal != null ? hoverVal : value;

  const computeFromEvent = (e, starIndex) => {
    const rect = e.currentTarget.getBoundingClientRect();
    const isLeftHalf = e.clientX - rect.left < rect.width / 2;
    return isLeftHalf ? starIndex - 0.5 : starIndex;
  };

  return (
    <div
      className={readOnly ? "star-svg-row readonly" : "star-svg-row"}
      onMouseLeave={() => setHoverVal(null)}
      role="radiogroup"
      aria-label="Valoración"
    >
      {[1, 2, 3, 4, 5].map((n) => {
        const frac = Math.max(0, Math.min(1, display - (n - 1)));
        const clipId = `star-clip-${n}-${Math.round(frac * 100)}`;
        return (
          <button
            key={n}
            type="button"
            disabled={readOnly}
            className="star-svg-btn"
            style={{ width: size, height: size }}
            onMouseMove={(e) => {
              if (!readOnly) setHoverVal(computeFromEvent(e, n));
            }}
            onClick={(e) => {
              if (readOnly || !onChange) return;
              const picked = computeFromEvent(e, n);
              onChange(picked === value ? 0 : picked);
            }}
            aria-label={`${n} estrellas`}
          >
            <svg viewBox="0 0 24 24" width={size} height={size} aria-hidden="true">
              <defs>
                <clipPath id={clipId}>
                  <rect x="0" y="0" width={24 * frac} height="24" />
                </clipPath>
              </defs>
              {/* Empty star */}
              <path
                d="M12 2.2l2.92 5.92 6.53.95-4.72 4.6 1.11 6.5L12 17.1l-5.84 3.07 1.11-6.5-4.72-4.6 6.53-.95L12 2.2z"
                fill="rgba(255,255,255,0.20)"
              />
              {/* Filled star (full or half) */}
              {frac > 0 && (
                <path
                  d="M12 2.2l2.92 5.92 6.53.95-4.72 4.6 1.11 6.5L12 17.1l-5.84 3.07 1.11-6.5-4.72-4.6 6.53-.95L12 2.2z"
                  fill="#ffd84a"
                  clipPath={`url(#${clipId})`}
                />
              )}
            </svg>
          </button>
        );
      })}
      {display > 0 && <span className="star-rating-val">{display.toFixed(1)}</span>}
    </div>
  );
}
