import React from "react";
import { X, Crown, Sparkles, Lock, Check, ExternalLink, Eye } from "lucide-react";
import { KOFI_SUPPORT_URL, SCENES, SUPPORT_PRICE_LABEL } from "../model/sceneCatalog";

export default function SceneModal({
  activeSceneId,
  isCreator,
  hasProAccess,
  checkingSupporter = false,
  onCheckSupporter,
  onSelectScene,
  onPreviewScene,
  onClose,
}) {
  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="glass-modal medium-modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <div>
            <h2 style={{ margin: 0 }}>🌍 Escenarios 3D</h2>
            <p className="modal-subtitle">
              Cambia el entorno, la iluminación y el neón alrededor de tu estantería.
            </p>
          </div>
          <button type="button" className="modal-close-btn inline" onClick={onClose}>
            <X size={20} />
          </button>
        </div>

        {isCreator ? (
          <div className="creator-banner">
            <Crown size={18} />
            <span>
              <strong>Acceso de Creador</strong> — Tienes todos los escenarios 3D desbloqueados gratis.
            </span>
          </div>
        ) : hasProAccess ? (
          <div className="creator-banner supporter">
            <Sparkles size={18} />
            <span>
              <strong>¡Gracias por apoyar CinemApp!</strong> Todos los escenarios 3D están desbloqueados.
            </span>
          </div>
        ) : (
          <div className="support-banner">
            <div className="support-banner-copy">
              <strong>Apoya CinemApp ({SUPPORT_PRICE_LABEL} pago único)</strong>
              <p>
                CinemApp es 100% gratis y sin anuncios. Apoya el proyecto en Ko-fi con tu mismo correo de Google y desbloquea todos los escenarios 3D para siempre en Android, Windows y Web.
              </p>
            </div>
            <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
              <a
                href={KOFI_SUPPORT_URL}
                target="_blank"
                rel="noopener noreferrer"
                className="primary-pill-btn support-kofi-btn"
              >
                <span>Apoyar ({SUPPORT_PRICE_LABEL})</span>
                <ExternalLink size={15} />
              </a>
              {onCheckSupporter && (
                <button
                  type="button"
                  className="ghost-pill-btn"
                  disabled={checkingSupporter}
                  onClick={onCheckSupporter}
                >
                  {checkingSupporter ? "Comprobando…" : "Ya he apoyado"}
                </button>
              )}
            </div>
          </div>
        )}

        <div className="scene-grid">
          {SCENES.map((scene) => {
            const unlocked = scene.free || hasProAccess;
            const isActive = activeSceneId === scene.id;
            return (
              <div
                key={scene.id}
                className={`scene-card ${isActive ? "active" : ""} ${!unlocked ? "locked" : ""}`}
              >
                <div
                  className={`scene-thumb ${scene.id === "videoclub" ? "thumb-videoclub" : ""}`}
                  style={
                    scene.image
                      ? { backgroundImage: `url(${scene.image})` }
                      : undefined
                  }
                >
                  {scene.id === "videoclub" && (
                    <span className="scene-thumb-neon">CINEMAPP</span>
                  )}
                  <span className={`scene-badge ${scene.free ? "free" : "pro"}`}>
                    {scene.free ? "Gratis" : unlocked ? "Desbloqueado" : scene.priceLabel}
                  </span>
                  {isActive && (
                    <span className="scene-active-chip">
                      <Check size={13} /> Activo
                    </span>
                  )}
                </div>

                <div className="scene-card-body">
                  <strong>{scene.name}</strong>
                  <p>{scene.subtitle}</p>
                  <div className="scene-card-actions">
                    {unlocked ? (
                      <button
                        type="button"
                        className={isActive ? "ghost-pill-btn" : "primary-pill-btn"}
                        disabled={isActive}
                        onClick={() => onSelectScene(scene.id)}
                      >
                        {isActive ? "Escenario actual" : "Activar escenario"}
                      </button>
                    ) : (
                      <>
                        <button
                          type="button"
                          className="ghost-pill-btn"
                          onClick={() => onPreviewScene(scene.id)}
                        >
                          <Eye size={14} /> Probar 15s
                        </button>
                        <a
                          href={KOFI_SUPPORT_URL}
                          target="_blank"
                          rel="noopener noreferrer"
                          className="primary-pill-btn"
                        >
                          <Lock size={14} /> Desbloquear ({scene.priceLabel})
                        </a>
                      </>
                    )}
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
}
