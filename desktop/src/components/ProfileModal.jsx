import React, { useEffect, useRef, useState } from "react";
import { X, Search, LogOut, Upload, Download, Check, UserPlus, Globe, Lock } from "lucide-react";
import { LANGUAGES } from "../i18n/strings";
import {
  acceptFriendRequest,
  followPublicUser,
  rejectFriendRequest,
  searchProfiles,
  sendFriendRequest,
  unfollowUser,
  updateOwnProfile,
} from "../services/socialRepo";

const AVATAR_COLORS = ["#e5372a", "#0a84ff", "#30d158", "#ff9f0a", "#bf5af2", "#ff375f", "#64d2ff", "#ffd60a"];

function Avatar({ profile, size = 48 }) {
  if (profile?.photoBase64) {
    return (
      <img
        src={profile.photoBase64}
        alt={profile.displayName || ""}
        className="avatar-img"
        style={{ width: size, height: size }}
      />
    );
  }
  const color = AVATAR_COLORS[(profile?.avatarColor || 0) % AVATAR_COLORS.length];
  const letter = (profile?.displayName || profile?.handle || "C").slice(0, 1).toUpperCase();
  return (
    <div className="avatar-fallback" style={{ width: size, height: size, background: color }}>
      {letter}
    </div>
  );
}

function compressPhotoFile(file) {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onerror = reject;
    reader.onload = () => {
      const img = new Image();
      img.onerror = reject;
      img.onload = () => {
        const size = 180;
        const canvas = document.createElement("canvas");
        canvas.width = size;
        canvas.height = size;
        const ctx = canvas.getContext("2d");
        const minSide = Math.min(img.width, img.height);
        const sx = (img.width - minSide) / 2;
        const sy = (img.height - minSide) / 2;
        ctx.drawImage(img, sx, sy, minSide, minSide, 0, 0, size, size);
        const dataUrl = canvas.toDataURL("image/jpeg", 0.78);
        if (dataUrl.length > 98000) {
          resolve(canvas.toDataURL("image/jpeg", 0.55));
        } else {
          resolve(dataUrl);
        }
      };
      img.src = reader.result;
    };
    reader.readAsDataURL(file);
  });
}

export default function ProfileModal({
  userId,
  profile,
  isCreator = false,
  activeSceneName = "Videoclub Clásico",
  following,
  requests,
  trophies = [],
  langCode,
  setLangCode,
  showStickers,
  setShowStickers,
  strings,
  onOpenTrophies,
  onOpenScenes,
  onVisitFriend,
  onExportJson,
  onImportJson,
  onSignOut,
  onToast,
  onClose,
}) {
  const [section, setSection] = useState("social");
  const [editing, setEditing] = useState(false);
  const [editDraft, setEditDraft] = useState(() => ({
    handle: profile?.handle || "",
    displayName: profile?.displayName || "",
    bio: profile?.bio || "",
    isPublic: profile?.isPublic !== false,
    photoBase64: profile?.photoBase64 || "",
  }));
  const [saveErr, setSaveErr] = useState("");
  const [saving, setSaving] = useState(false);

  const [userQuery, setUserQuery] = useState("");
  const [searchResults, setSearchResults] = useState([]);
  const photoInputRef = useRef(null);
  const importInputRef = useRef(null);

  useEffect(() => {
    const q = userQuery.trim();
    if (q.length < 2) {
      setSearchResults([]);
      return;
    }
    const t = setTimeout(async () => {
      try {
        const list = await searchProfiles(q, userId);
        setSearchResults(list);
      } catch {
        setSearchResults([]);
      }
    }, 300);
    return () => clearTimeout(t);
  }, [userQuery, userId]);

  const followingSet = new Set(following.map((f) => f.targetId));

  const handleSaveProfile = async (e) => {
    e.preventDefault();
    setSaveErr("");
    setSaving(true);
    try {
      await updateOwnProfile({
        ...profile,
        ...editDraft,
        userId,
      });
      setEditing(false);
      onToast(strings.saved);
    } catch (err) {
      setSaveErr(err?.message || "Error al guardar perfil");
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="glass-modal medium-modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <h2>{strings.profileAndFriends}</h2>
          <button type="button" className="modal-close-btn inline" onClick={onClose}>
            <X size={20} />
          </button>
        </div>

        <div className="segmented-pill" style={{ marginBottom: 16 }}>
          <button
            type="button"
            className={section === "social" ? "seg active" : "seg"}
            onClick={() => setSection("social")}
          >
            {strings.profileAndFriends}
          </button>
          <button
            type="button"
            className={section === "settings" ? "seg active" : "seg"}
            onClick={() => setSection("settings")}
          >
            {strings.settings}
          </button>
        </div>

        {section === "social" ? (
          <div className="form-stack">
            {/* Profile Card */}
            <div className="profile-card">
              <div className="profile-head">
                <Avatar profile={profile} size={56} />
                <div className="profile-meta">
                  <strong>
                    {profile?.displayName || "Cinéfilo"}
                    {isCreator && <span className="creator-chip">👑 Creador</span>}
                  </strong>
                  <span className="handle-line">
                    @{profile?.handle || "…"} ·{" "}
                    {profile?.isPublic !== false ? (
                      <>
                        <Globe size={12} /> Público
                      </>
                    ) : (
                      <>
                        <Lock size={12} /> Privado
                      </>
                    )}
                  </span>
                  <small>
                    {profile?.movieCount || 0} {strings.movies.toLowerCase()} · {profile?.tvCount || 0}{" "}
                    {strings.series.toLowerCase()}
                  </small>
                </div>
              </div>
              {profile?.bio && <p className="profile-bio">{profile.bio}</p>}
              <div style={{ display: "flex", gap: 16, flexWrap: "wrap", marginTop: 8 }}>
                <button
                  type="button"
                  className="link-btn"
                  style={{ color: "#ffd60a", marginTop: 0 }}
                  onClick={onOpenTrophies}
                >
                  🏆 Vitrina de Logros ({trophies.filter((t) => t.unlocked).length}/{trophies.length}) →
                </button>
                <button
                  type="button"
                  className="link-btn"
                  style={{ color: "#ffb347", marginTop: 0 }}
                  onClick={onOpenScenes}
                >
                  🌍 Escenarios 3D ({activeSceneName}) →
                </button>
                <button
                  type="button"
                  className="link-btn"
                  style={{ marginTop: 0 }}
                  onClick={() => {
                    setEditDraft({
                      handle: profile?.handle || "",
                      displayName: profile?.displayName || "",
                      bio: profile?.bio || "",
                      isPublic: profile?.isPublic !== false,
                      photoBase64: profile?.photoBase64 || "",
                    });
                    setEditing((v) => !v);
                  }}
                >
                  {strings.editProfile} →
                </button>
              </div>
            </div>

            {editing && (
              <form className="glass-row col" onSubmit={handleSaveProfile}>
                <div className="photo-edit-row">
                  <Avatar profile={{ ...profile, photoBase64: editDraft.photoBase64 }} size={48} />
                  <input
                    ref={photoInputRef}
                    type="file"
                    accept="image/png,image/jpeg,image/webp"
                    style={{ display: "none" }}
                    onChange={async (e) => {
                      const f = e.target.files?.[0];
                      if (!f) return;
                      const b64 = await compressPhotoFile(f);
                      setEditDraft((d) => ({ ...d, photoBase64: b64 }));
                    }}
                  />
                  <button
                    type="button"
                    className="glass-btn"
                    onClick={() => photoInputRef.current?.click()}
                  >
                    {strings.changePhoto}
                  </button>
                </div>

                <input
                  type="text"
                  className="glass-input"
                  placeholder={strings.displayName}
                  value={editDraft.displayName}
                  onChange={(e) => setEditDraft((d) => ({ ...d, displayName: e.target.value }))}
                  maxLength={60}
                  required
                />
                <input
                  type="text"
                  className="glass-input"
                  placeholder={strings.handle}
                  value={editDraft.handle}
                  onChange={(e) => setEditDraft((d) => ({ ...d, handle: e.target.value }))}
                  maxLength={30}
                  required
                />
                <textarea
                  className="glass-textarea"
                  rows={2}
                  placeholder={strings.bio}
                  value={editDraft.bio}
                  onChange={(e) => setEditDraft((d) => ({ ...d, bio: e.target.value }))}
                  maxLength={160}
                />

                <div className="toggle-row" style={{ width: "100%" }}>
                  <span>{editDraft.isPublic ? strings.publicProfile : strings.privateProfile}</span>
                  <label className="ios-switch">
                    <input
                      type="checkbox"
                      checked={editDraft.isPublic}
                      onChange={(e) => setEditDraft((d) => ({ ...d, isPublic: e.target.checked }))}
                    />
                    <span className="slider" />
                  </label>
                </div>

                {saveErr && <div className="error-text">{saveErr}</div>}

                <div className="modal-footer-actions">
                  <button type="button" className="glass-btn" onClick={() => setEditing(false)}>
                    {strings.cancel}
                  </button>
                  <button type="submit" className="primary-btn" disabled={saving}>
                    {saving ? "…" : strings.save}
                  </button>
                </div>
              </form>
            )}

            {/* Incoming Friend Requests */}
            {requests.length > 0 && (
              <div className="glass-row col">
                <label>
                  {strings.requests} ({requests.length})
                </label>
                {requests.map((req) => (
                  <div key={req.requesterId} className="friend-row">
                    <div>
                      <strong>{req.displayName}</strong>
                      <small>@{req.handle}</small>
                    </div>
                    <div className="friend-actions">
                      <button
                        type="button"
                        className="primary-btn sm"
                        onClick={() => acceptFriendRequest(profile, req)}
                      >
                        <Check size={14} /> {strings.accept}
                      </button>
                      <button
                        type="button"
                        className="glass-btn sm"
                        onClick={() => rejectFriendRequest(userId, req.requesterId)}
                      >
                        {strings.reject}
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}

            {/* Search Users */}
            <div className="search-box-wrap">
              <Search size={16} className="search-ico" />
              <input
                type="text"
                className="glass-input with-ico"
                placeholder={strings.searchUsersPh}
                value={userQuery}
                onChange={(e) => setUserQuery(e.target.value)}
              />
            </div>

            {searchResults.length > 0 && (
              <div className="glass-row col">
                {searchResults.map((u) => {
                  const isFol = followingSet.has(u.userId);
                  return (
                    <div key={u.userId} className="friend-row">
                      <button
                        type="button"
                        className="friend-click"
                        onClick={() => {
                          if (u.isPublic || isFol) {
                            onVisitFriend(u.userId);
                            onClose();
                          }
                        }}
                      >
                        <Avatar profile={u} size={36} />
                        <div>
                          <strong>{u.displayName}</strong>
                          <small>
                            @{u.handle} · {u.isPublic ? "Público" : "Privado"}
                          </small>
                        </div>
                      </button>
                      {isFol ? (
                        <button
                          type="button"
                          className="glass-btn sm"
                          onClick={() => unfollowUser(userId, u.userId)}
                        >
                          {strings.followingBtn}
                        </button>
                      ) : u.isPublic ? (
                        <button
                          type="button"
                          className="primary-btn sm"
                          onClick={() => followPublicUser(userId, u)}
                        >
                          <UserPlus size={14} /> {strings.follow}
                        </button>
                      ) : (
                        <button
                          type="button"
                          className="glass-btn sm"
                          onClick={async () => {
                            await sendFriendRequest(profile, u.userId);
                            onToast("Solicitud enviada");
                          }}
                        >
                          {strings.requestFollow}
                        </button>
                      )}
                    </div>
                  );
                })}
              </div>
            )}

            {/* Following List */}
            <div className="glass-row col">
              <label>
                {strings.following} ({following.length})
              </label>
              {following.length === 0 ? (
                <p className="muted-hint">Aún no sigues a nadie. Busca un usuario arriba para ver su estantería.</p>
              ) : (
                following.map((f) => (
                  <div key={f.targetId} className="friend-row">
                    <button
                      type="button"
                      className="friend-click"
                      onClick={() => {
                        onVisitFriend(f.targetId);
                        onClose();
                      }}
                    >
                      <Avatar profile={f} size={36} />
                      <div>
                        <strong>{f.displayName}</strong>
                        <small>@{f.handle}</small>
                      </div>
                    </button>
                    <button
                      type="button"
                      className="glass-btn sm"
                      onClick={() => unfollowUser(userId, f.targetId)}
                    >
                      {strings.followingBtn}
                    </button>
                  </div>
                ))
              )}
            </div>
          </div>
        ) : (
          <div className="form-stack">
            <div className="glass-row">
              <label>{strings.language}</label>
              <select
                className="glass-select"
                value={langCode}
                onChange={(e) => setLangCode(e.target.value)}
              >
                {LANGUAGES.map((l) => (
                  <option key={l.code} value={l.code}>
                    {l.label}
                  </option>
                ))}
              </select>
            </div>

            <div className="glass-row toggle-row">
              <span>{strings.fiveStarStickers}</span>
              <label className="ios-switch">
                <input
                  type="checkbox"
                  checked={showStickers}
                  onChange={(e) => setShowStickers(e.target.checked)}
                />
                <span className="slider" />
              </label>
            </div>

            <div className="two-col">
              <button type="button" className="glass-btn" onClick={onExportJson}>
                <Download size={16} />
                <span>{strings.exportJson}</span>
              </button>
              <button
                type="button"
                className="glass-btn"
                onClick={() => importInputRef.current?.click()}
              >
                <Upload size={16} />
                <span>{strings.importJson}</span>
              </button>
              <input
                ref={importInputRef}
                type="file"
                accept="application/json"
                style={{ display: "none" }}
                onChange={(e) => {
                  const file = e.target.files?.[0];
                  if (file) onImportJson(file);
                }}
              />
            </div>

            <button
              type="button"
              className="danger-btn"
              style={{ width: "100%", justifyContent: "center", marginTop: 8 }}
              onClick={onSignOut}
            >
              <LogOut size={16} />
              <span>{strings.signOut}</span>
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
