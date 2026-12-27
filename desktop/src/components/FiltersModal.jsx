import React from "react";
import { Search, X } from "lucide-react";
import { genreLabel, resolveLang } from "../i18n/strings";

export default function FiltersModal({
  searchQuery,
  setSearchQuery,
  sortOrder,
  setSortOrder,
  yearFilter,
  setYearFilter,
  genreFilter,
  setGenreFilter,
  pendingOnly,
  setPendingOnly,
  availableYears,
  availableGenres,
  langCode,
  strings,
  onClear,
  onClose,
}) {
  const lang = resolveLang(langCode);
  const sorts = [
    { key: "added", label: strings.sortAdded },
    { key: "rating", label: strings.sortRating },
    { key: "year", label: strings.sortYear },
    { key: "title", label: strings.sortTitle },
    { key: "custom", label: strings.sortCustom },
  ];

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="glass-modal medium-modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <h2>{strings.filters}</h2>
          <button type="button" className="modal-close-btn inline" onClick={onClose}>
            <X size={20} />
          </button>
        </div>

        <div className="form-stack">
          <div className="search-box-wrap">
            <Search size={16} className="search-ico" />
            <input
              type="text"
              className="glass-input with-ico"
              placeholder={strings.searchShelf}
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
            />
          </div>

          <div className="glass-row col">
            <label>{strings.sortBy}</label>
            <div className="chip-row">
              {sorts.map((s) => (
                <button
                  key={s.key}
                  type="button"
                  className={sortOrder === s.key ? "chip active" : "chip"}
                  onClick={() => setSortOrder(s.key)}
                >
                  {s.label}
                </button>
              ))}
            </div>
          </div>

          <div className="glass-row">
            <label>{strings.filterYear}</label>
            <select
              className="glass-select"
              value={yearFilter}
              onChange={(e) => setYearFilter(e.target.value)}
            >
              <option value="all">{strings.allYears}</option>
              {availableYears.map((y) => (
                <option key={y} value={y}>
                  {y}
                </option>
              ))}
            </select>
          </div>

          {availableGenres.length > 0 && (
            <div className="glass-row col">
              <label>{strings.filterGenre}</label>
              <div className="chip-row">
                <button
                  type="button"
                  className={genreFilter == null ? "chip active" : "chip"}
                  onClick={() => setGenreFilter(null)}
                >
                  {strings.allGenres}
                </button>
                {availableGenres.map((gid) => (
                  <button
                    key={gid}
                    type="button"
                    className={genreFilter === gid ? "chip active" : "chip"}
                    onClick={() => setGenreFilter(genreFilter === gid ? null : gid)}
                  >
                    {genreLabel(gid, lang)}
                  </button>
                ))}
              </div>
            </div>
          )}

          <div className="glass-row toggle-row">
            <span>{strings.pendingOnly}</span>
            <label className="ios-switch">
              <input
                type="checkbox"
                checked={pendingOnly}
                onChange={(e) => setPendingOnly(e.target.checked)}
              />
              <span className="slider" />
            </label>
          </div>

          <div className="modal-footer-actions">
            <button type="button" className="glass-btn" onClick={onClear}>
              {strings.clearFilters}
            </button>
            <button type="button" className="primary-btn" onClick={onClose}>
              OK
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
