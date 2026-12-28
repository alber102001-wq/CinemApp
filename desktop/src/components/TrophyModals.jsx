import React from "react";
import { X, ChevronLeft, ChevronRight, RotateCcw, Eye, EyeOff } from "lucide-react";

export function TrophyShowcaseModal({
  trophies,
  placements,
  readOnly,
  onToggleVisible,
  onOpenDetail,
  onClose,
}) {
  const unlockedCount = trophies.filter((t) => t.unlocked).length;

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="glass-modal medium-modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <div>
            <h2>🏆 Vitrina de Logros</h2>
            <span className="muted-hint" style={{ color: "#ffd60a", fontWeight: 600 }}>
              {unlockedCount} de {trophies.length} trofeos desbloqueados
            </span>
          </div>
          <button type="button" className="modal-close-btn inline" onClick={onClose}>
            <X size={20} />
          </button>
        </div>

        <div className="form-stack">
          {trophies.map((prog) => {
            const pl = placements[prog.spec.id] || { visible: true, slotIndex: -1 };
            return (
              <div
                key={prog.spec.id}
                className={prog.unlocked ? "trophy-card unlocked" : "trophy-card locked"}
                onClick={() => prog.unlocked && onOpenDetail(prog.spec.id)}
              >
                <div className="trophy-thumb">
                  <img
                    src={prog.spec.image}
                    alt={prog.spec.title}
                    className={prog.unlocked ? "" : "locked-img"}
                  />
                </div>
                <div className="trophy-info">
                  <div className="trophy-title-row">
                    <strong>{prog.spec.title}</strong>
                    {prog.unlocked && <span className="trophy-check">✓</span>}
                  </div>
                  <p>{prog.spec.requirement}</p>
                  <div className="trophy-progress-row">
                    <div className="trophy-bar-track">
                      <div
                        className={prog.unlocked ? "trophy-bar-fill done" : "trophy-bar-fill"}
                        style={{ width: `${Math.round(prog.fraction * 100)}%` }}
                      />
                    </div>
                    <span className="trophy-frac">
                      {prog.current}/{prog.target}
                    </span>
                  </div>
                </div>
                {prog.unlocked && !readOnly && (
                  <label
                    className="ios-switch"
                    onClick={(e) => e.stopPropagation()}
                    title="Mostrar u ocultar en la estantería"
                  >
                    <input
                      type="checkbox"
                      checked={pl.visible !== false}
                      onChange={(e) => onToggleVisible(prog.spec.id, e.target.checked)}
                    />
                    <span className="slider" />
                  </label>
                )}
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}

export function TrophyDetailModal({
  trophy,
  placement,
  readOnly,
  onMove,
  onReset,
  onToggleVisible,
  onClose,
}) {
  if (!trophy) return null;
  const visible = placement?.visible !== false;

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div
        className="glass-modal"
        style={{ maxWidth: 440, textAlign: "center", padding: 28 }}
        onClick={(e) => e.stopPropagation()}
      >
        <button type="button" className="modal-close-btn" onClick={onClose}>
          <X size={18} />
        </button>

        <img
          src={trophy.spec.image}
          alt={trophy.spec.title}
          style={{ width: 150, height: 150, objectFit: "contain", margin: "8px auto 12px" }}
        />
        <h2 style={{ margin: "0 0 6px" }}>{trophy.spec.title}</h2>
        <p className="muted-hint" style={{ margin: "0 0 10px" }}>
          {trophy.spec.requirement}
        </p>
        <div style={{ color: "#ffd60a", fontWeight: 700, fontSize: 14, marginBottom: 18 }}>
          {trophy.unlocked
            ? `Desbloqueado (${trophy.current}/${trophy.target}) ✓`
            : `Progreso: ${trophy.current}/${trophy.target}`}
        </div>

        {trophy.unlocked && !readOnly && (
          <div className="form-stack">
            <span className="muted-hint" style={{ fontSize: 12 }}>
              Colocar en la estantería
            </span>
            <div className="two-col">
              <button type="button" className="glass-btn" style={{ justifyContent: "center" }} onClick={() => onMove(-1)}>
                <ChevronLeft size={16} /> Izquierda
              </button>
              <button type="button" className="glass-btn" style={{ justifyContent: "center" }} onClick={() => onMove(1)}>
                Derecha <ChevronRight size={16} />
              </button>
            </div>
            <div className="two-col">
              <button type="button" className="glass-btn" style={{ justifyContent: "center" }} onClick={onReset}>
                <RotateCcw size={15} /> Automático
              </button>
              <button
                type="button"
                className="glass-btn"
                style={{ justifyContent: "center" }}
                onClick={() => onToggleVisible(!visible)}
              >
                {visible ? <EyeOff size={15} /> : <Eye size={15} />}
                {visible ? "Ocultar" : "Mostrar"}
              </button>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
