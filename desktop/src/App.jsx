import React, { useEffect, useMemo, useState } from "react";
import { Plus, SlidersHorizontal, BarChart3, ZoomIn, ZoomOut, Download, ArrowLeft } from "lucide-react";
import { logoutUser, redirectResultReady, signInWithGoogle, subscribeAuth } from "./services/firebase";
import {
  addFilm,
  deleteFilm,
  fetchUserFilmsOnce,
  importFilmsBatch,
  observeUserFilms,
  updateFilm,
} from "./services/firestoreRepo";
import {
  ensureOwnProfile,
  getProfileById,
  observeFollowing,
  observeIncomingRequests,
  observeOwnProfile,
  syncFilmCounts,
} from "./services/socialRepo";
import { getStrings } from "./i18n/strings";
import ShelfView from "./components/ShelfView";
import FilmDetailModal from "./components/FilmDetailModal";
import AddFilmModal from "./components/AddFilmModal";
import FiltersModal from "./components/FiltersModal";
import StatsWrappedModal from "./components/StatsWrappedModal";
import ProfileModal from "./components/ProfileModal";
import ShareCardModal from "./components/ShareCardModal";
import SceneModal from "./components/SceneModal";
import { TrophyDetailModal, TrophyShowcaseModal } from "./components/TrophyModals";
import {
  evaluateTrophies,
  loadTrophyPlacements,
  saveTrophyPlacements,
} from "./model/trophyCatalog";
import {
  fetchSupporterStatus,
  getSceneById,
  hasProScenesAccess,
  isCreatorEmail,
  KOFI_SUPPORT_URL,
  loadSelectedSceneId,
  saveSelectedSceneId,
  SUPPORT_PRICE_LABEL,
} from "./model/sceneCatalog";

export default function App() {
  const [user, setUser] = useState(undefined);
  const [authBusy, setAuthBusy] = useState(false);
  const [authErr, setAuthErr] = useState("");

  const [ownFilms, setOwnFilms] = useState([]);
  const [ownProfile, setOwnProfile] = useState(null);
  const [following, setFollowing] = useState([]);
  const [requests, setRequests] = useState([]);

  const [visitingProfile, setVisitingProfile] = useState(null);
  const [visitingFilms, setVisitingFilms] = useState([]);

  const [tab, setTab] = useState("movie");
  const [zoom, setZoom] = useState(1.0);
  const [searchQuery, setSearchQuery] = useState("");
  const [sortOrder, setSortOrder] = useState("added");
  const [yearFilter, setYearFilter] = useState("all");
  const [genreFilter, setGenreFilter] = useState(null);
  const [pendingOnly, setPendingOnly] = useState(false);

  const [langCode, setLangCode] = useState(() => localStorage.getItem("cinemapp-lang") || "auto");
  const [showStickers, setShowStickers] = useState(
    () => localStorage.getItem("cinemapp-stickers") !== "false"
  );

  const [activeModal, setActiveModal] = useState(null); // null | 'add' | 'filters' | 'stats' | 'profile' | 'trophies' | 'scenes'
  const [selectedFilm, setSelectedFilm] = useState(null);
  const [selectedTrophyId, setSelectedTrophyId] = useState(null);
  const [trophyPlacements, setTrophyPlacements] = useState(() => loadTrophyPlacements());
  const [selectedSceneId, setSelectedSceneId] = useState(() => loadSelectedSceneId());
  const [previewSceneId, setPreviewSceneId] = useState(null);
  const [remoteSupporter, setRemoteSupporter] = useState(false);
  const [checkingSupporter, setCheckingSupporter] = useState(false);
  const [shareFilm, setShareFilm] = useState(null);
  const [toast, setToast] = useState("");
  const [deferredInstall, setDeferredInstall] = useState(null);

  const strings = useMemo(() => getStrings(langCode), [langCode]);

  const showToast = (msg) => {
    setToast(msg);
    setTimeout(() => setToast((cur) => (cur === msg ? "" : cur)), 2800);
  };

  useEffect(() => {
    localStorage.setItem("cinemapp-lang", langCode);
  }, [langCode]);

  useEffect(() => {
    localStorage.setItem("cinemapp-stickers", String(showStickers));
  }, [showStickers]);

  // PWA beforeinstallprompt listener
  useEffect(() => {
    const handler = (e) => {
      e.preventDefault();
      setDeferredInstall(e);
    };
    window.addEventListener("beforeinstallprompt", handler);
    return () => window.removeEventListener("beforeinstallprompt", handler);
  }, []);

  // Auth subscription (also resolves any pending redirect login)
  useEffect(() => {
    redirectResultReady.catch(() => {});
    return subscribeAuth((u) => {
      setUser(u || null);
      if (!u) {
        setOwnFilms([]);
        setOwnProfile(null);
        setVisitingProfile(null);
        setVisitingFilms([]);
      }
    });
  }, []);

  // Firestore real-time listeners for signed-in user
  useEffect(() => {
    if (!user) return;
    const unsubFilms = observeUserFilms(user.uid, (list) => setOwnFilms(list));
    const unsubProfile = observeOwnProfile(user.uid, (p) => setOwnProfile(p));
    const unsubFol = observeFollowing(user.uid, (list) => setFollowing(list));
    const unsubReq = observeIncomingRequests(user.uid, (list) => setRequests(list));

    ensureOwnProfile(user.uid, user.displayName, 0, 0).catch(() => {});
    fetchSupporterStatus(user.email).then((ok) => setRemoteSupporter(ok));

    return () => {
      unsubFilms();
      unsubProfile();
      unsubFol();
      unsubReq();
    };
  }, [user]);

  // Keep profile movie/tv counts in sync
  useEffect(() => {
    if (!user || !ownProfile) return;
    const m = ownFilms.filter((f) => f.type === "movie").length;
    const t = ownFilms.filter((f) => f.type === "tv").length;
    if (m !== ownProfile.movieCount || t !== ownProfile.tvCount) {
      syncFilmCounts(user.uid, m, t);
    }
  }, [ownFilms, ownProfile, user]);

  // Deep link hash handler: #/review/{uid}/{filmId}
  useEffect(() => {
    if (!user) return;
    const parseHash = async () => {
      const m = /^#\/review\/([a-zA-Z0-9_-]{1,128})\/([a-zA-Z0-9_-]{1,128})$/.exec(window.location.hash);
      if (!m) return;
      const [, uid, fid] = m;
      if (uid === user.uid) {
        const hit = ownFilms.find((f) => f.id === fid);
        if (hit) {
          setTab(hit.type);
          setSelectedFilm(hit);
          window.location.hash = "";
        }
      } else {
        await handleVisitFriend(uid, fid);
        window.location.hash = "";
      }
    };
    parseHash();
    window.addEventListener("hashchange", parseHash);
    return () => window.removeEventListener("hashchange", parseHash);
  }, [user, ownFilms]);

  // Desktop keyboard shortcuts
  useEffect(() => {
    const onKey = (e) => {
      if (e.key === "Escape") {
        setShareFilm(null);
        setSelectedFilm(null);
        setSelectedTrophyId(null);
        setActiveModal(null);
      } else if (e.key === "/" && !activeModal && !selectedFilm && document.activeElement.tagName !== "INPUT") {
        e.preventDefault();
        setActiveModal("filters");
      } else if (e.key === "+" && !activeModal && !selectedFilm && !visitingProfile && document.activeElement.tagName !== "INPUT") {
        e.preventDefault();
        setActiveModal("add");
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [activeModal, selectedFilm, visitingProfile]);

  const handleVisitFriend = async (targetUid, openFilmId = null) => {
    try {
      const [prof, films] = await Promise.all([
        getProfileById(targetUid),
        fetchUserFilmsOnce(targetUid),
      ]);
      if (!prof) {
        showToast("Perfil no encontrado");
        return;
      }
      setVisitingProfile(prof);
      setVisitingFilms(films);
      if (openFilmId) {
        const match = films.find((f) => f.id === openFilmId);
        if (match) {
          setTab(match.type);
          setSelectedFilm(match);
        }
      }
    } catch {
      showToast("Esta estantería es privada");
    }
  };

  const activeFilms = visitingProfile ? visitingFilms : ownFilms;
  const activeProfile = visitingProfile || ownProfile;
  const activeHandle = activeProfile?.handle ? `@${activeProfile.handle}` : user?.displayName || "@cinefilo";
  const isCreator = isCreatorEmail(user?.email);
  const hasProAccess = hasProScenesAccess(user, ownProfile, remoteSupporter);
  const effectiveSceneId = previewSceneId || (hasProAccess || selectedSceneId === "videoclub" ? selectedSceneId : "videoclub");
  const activeScene = getSceneById(effectiveSceneId);

  const handleCheckSupporter = async () => {
    if (!user?.email) return;
    setCheckingSupporter(true);
    const ok = await fetchSupporterStatus(user.email);
    setRemoteSupporter(ok);
    setCheckingSupporter(false);
    showToast(ok ? "¡Gracias por tu apoyo! Escenarios desbloqueados" : "Aún no aparece tu apoyo con este correo");
  };

  const handleSelectScene = (id) => {
    setPreviewSceneId(null);
    setSelectedSceneId(id);
    saveSelectedSceneId(id);
    setActiveModal(null);
    showToast(`Escenario: ${getSceneById(id).name}`);
  };

  const handlePreviewScene = (id) => {
    setActiveModal(null);
    setPreviewSceneId(id);
    showToast("Vista previa de Arrakis (15s)");
    setTimeout(() => {
      setPreviewSceneId((cur) => (cur === id ? null : cur));
    }, 15000);
  };

  const availableYears = useMemo(() => {
    const s = new Set();
    activeFilms.filter((f) => f.type === tab).forEach((f) => f.year && s.add(f.year));
    return Array.from(s).sort((a, b) => b.localeCompare(a));
  }, [activeFilms, tab]);

  const availableGenres = useMemo(() => {
    const s = new Set();
    activeFilms.filter((f) => f.type === tab).forEach((f) => (f.genres || []).forEach((g) => s.add(g)));
    return Array.from(s).sort((a, b) => a - b);
  }, [activeFilms, tab]);

  const filteredFilms = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    const list = activeFilms.filter((f) => {
      if (f.type !== tab) return false;
      if (pendingOnly && !f.pending) return false;
      if (yearFilter !== "all" && f.year !== yearFilter) return false;
      if (genreFilter != null && !(f.genres || []).includes(genreFilter)) return false;
      if (q) {
        const hay = [f.title, f.director, ...(f.cast || []), f.year].filter(Boolean).join(" ").toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });

    const sorted = [...list];
    if (sortOrder === "rating") sorted.sort((a, b) => (b.rating || 0) - (a.rating || 0));
    else if (sortOrder === "year") sorted.sort((a, b) => (b.year || "").localeCompare(a.year || ""));
    else if (sortOrder === "title") sorted.sort((a, b) => (a.title || "").localeCompare(b.title || ""));
    else if (sortOrder === "custom") sorted.sort((a, b) => (a.pos || 0) - (b.pos || 0));
    else sorted.sort((a, b) => (b.addedAt || 0) - (a.addedAt || 0));
    return sorted;
  }, [activeFilms, tab, searchQuery, sortOrder, yearFilter, genreFilter, pendingOnly]);

  const hasFilters = Boolean(searchQuery.trim() || yearFilter !== "all" || genreFilter != null || pendingOnly);
  const tabCount = activeFilms.filter((f) => f.type === tab).length;

  const trophies = useMemo(() => evaluateTrophies(activeFilms), [activeFilms]);

  const activeTrophies = useMemo(() => {
    return trophies
      .filter((t) => t.unlocked)
      .map((progress) => {
        const pl = visitingProfile
          ? { visible: true, slotIndex: -1 }
          : trophyPlacements[progress.spec.id] || { visible: true, slotIndex: -1 };
        return { progress, visible: pl.visible !== false, slotIndex: pl.slotIndex ?? -1 };
      })
      .filter((x) => x.visible);
  }, [trophies, trophyPlacements, visitingProfile]);

  const updateTrophyPlacement = (trophyId, updater) => {
    setTrophyPlacements((prev) => {
      const cur = prev[trophyId] || { visible: true, slotIndex: -1 };
      const next = { ...prev, [trophyId]: updater(cur) };
      saveTrophyPlacements(next);
      return next;
    });
  };

  const moveTrophyBy = (trophyId, delta) => {
    const total = filteredFilms.length + activeTrophies.length;
    const curPl = trophyPlacements[trophyId] || { visible: true, slotIndex: -1 };
    const idxInActive = activeTrophies.findIndex((x) => x.progress.spec.id === trophyId);
    const autoBase =
      idxInActive >= 0 && filteredFilms.length > 0
        ? Math.floor(((idxInActive + 1) * filteredFilms.length) / (activeTrophies.length + 1)) + idxInActive
        : 0;
    const base = typeof curPl.slotIndex === "number" && curPl.slotIndex >= 0 ? curPl.slotIndex : autoBase;
    const nextSlot = Math.max(0, Math.min(total, base + delta));
    updateTrophyPlacement(trophyId, (c) => ({ ...c, visible: true, slotIndex: nextSlot }));
  };

  const handleExportJson = () => {
    const blob = new Blob([JSON.stringify({ stamp: Date.now(), films: ownFilms }, null, 2)], {
      type: "application/json",
    });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = `cinemapp-backup-${new Date().toISOString().slice(0, 10)}.json`;
    a.click();
    showToast("Copia exportada");
  };

  const handleImportJson = async (file) => {
    try {
      const text = await file.text();
      const parsed = JSON.parse(text);
      const arr = Array.isArray(parsed) ? parsed : parsed.films;
      if (!Array.isArray(arr)) throw new Error("Formato inválido");
      await importFilmsBatch(user.uid, arr);
      showToast(`Importados ${arr.length} títulos`);
    } catch {
      showToast("Archivo JSON no válido");
    }
  };

  // Loading splash
  if (user === undefined) {
    return (
      <div className="auth-screen">
        <div className="neon-sign-text">CINEMAPP</div>
      </div>
    );
  }

  // Sign-In screen
  if (!user) {
    return (
      <div className="auth-screen">
        <div className="auth-card glass-modal">
          <div className="neon-sign-text auth-neon">CINEMAPP</div>
          <p className="auth-sub">{strings.appSubtitle}</p>
          <button
            type="button"
            className="primary-btn auth-google-btn"
            disabled={authBusy}
            onClick={async () => {
              setAuthBusy(true);
              setAuthErr("");
              try {
                await signInWithGoogle();
              } catch (err) {
                setAuthErr(err?.message || "No se pudo iniciar sesión");
              } finally {
                setAuthBusy(false);
              }
            }}
          >
            {authBusy ? strings.signingIn : strings.signInGoogle}
          </button>
          {authErr && <p className="error-text">{authErr}</p>}
        </div>
      </div>
    );
  }

  return (
    <div className={`app-shell ${effectiveSceneId === "arrakis" ? "shell-arrakis" : ""}`}>
      {/* Top Floating Stats Pill + Desktop Zoom Controls */}
      <header className="top-bar">
        {visitingProfile ? (
          <div className="visiting-pill">
            <span>{strings.visitingBanner(visitingProfile.handle)}</span>
            <button
              type="button"
              className="visiting-back"
              onClick={() => {
                setVisitingProfile(null);
                setVisitingFilms([]);
              }}
            >
              <ArrowLeft size={14} /> {strings.backToMyShelf}
            </button>
          </div>
        ) : (
          <div />
        )}

        <button
          type="button"
          className="stats-pill"
          onClick={() => setActiveModal("stats")}
        >
          <span>{tab === "tv" ? strings.seriesCount(tabCount) : strings.moviesCount(tabCount)}</span>
          <BarChart3 size={16} className="stats-pill-ico" />
        </button>

        <div className="top-right-tools">
          <div className="zoom-pill">
            <button
              type="button"
              onClick={() => setZoom((z) => Math.max(0.7, +(z - 0.1).toFixed(2)))}
              aria-label="Zoom out"
            >
              <ZoomOut size={15} />
            </button>
            <span>{Math.round(zoom * 100)}%</span>
            <button
              type="button"
              onClick={() => setZoom((z) => Math.min(1.6, +(z + 0.1).toFixed(2)))}
              aria-label="Zoom in"
            >
              <ZoomIn size={15} />
            </button>
          </div>
          {deferredInstall && (
            <button
              type="button"
              className="install-pill"
              onClick={async () => {
                deferredInstall.prompt();
                await deferredInstall.userChoice;
                setDeferredInstall(null);
              }}
            >
              <Download size={14} /> {strings.installApp}
            </button>
          )}
        </div>
      </header>

      {/* Main Videoclub Shelf */}
      <ShelfView
        films={filteredFilms}
        activeTrophies={activeTrophies}
        sceneId={effectiveSceneId}
        tab={tab}
        zoom={zoom}
        showStickers={showStickers}
        strings={strings}
        hasFilters={hasFilters}
        onSelectFilm={(f) => setSelectedFilm(f)}
        onSelectTrophy={(id) => setSelectedTrophyId(id)}
        onWheelZoom={(delta) => setZoom((z) => Math.max(0.7, Math.min(1.6, +(z + delta).toFixed(2))))}
      />

      {/* Bottom Liquid Glass Dock (exact Android iOS-27 layout) */}
      <nav className="bottom-dock" aria-label="Navegación principal">
        <button
          type="button"
          className="dock-circle profile-dock-btn"
          onClick={() => setActiveModal("profile")}
          title={strings.profileAndFriends}
        >
          {ownProfile?.photoBase64 ? (
            <img src={ownProfile.photoBase64} alt="Perfil" />
          ) : (
            <span>{(ownProfile?.displayName || user.displayName || "C").slice(0, 1).toUpperCase()}</span>
          )}
          {requests.length > 0 && <i className="notif-dot" />}
        </button>

        <button
          type="button"
          className={hasFilters ? "dock-circle active-filter" : "dock-circle"}
          onClick={() => setActiveModal("filters")}
          title={strings.filters}
        >
          <SlidersHorizontal size={19} />
        </button>

        <div className="dock-tabs">
          <button
            type="button"
            className={tab === "movie" ? "dock-tab active" : "dock-tab"}
            onClick={() => setTab("movie")}
          >
            {strings.movies}
          </button>
          <button
            type="button"
            className={tab === "tv" ? "dock-tab active" : "dock-tab"}
            onClick={() => setTab("tv")}
          >
            {strings.series}
          </button>
        </div>

        {!visitingProfile && (
          <button
            type="button"
            className="dock-add-btn"
            onClick={() => setActiveModal("add")}
            title={strings.addTitle}
          >
            <Plus size={22} />
          </button>
        )}
      </nav>

      {/* Modals */}
      {selectedFilm && (
        <FilmDetailModal
          film={selectedFilm}
          readOnly={Boolean(visitingProfile)}
          showStickers={showStickers}
          strings={strings}
          onClose={() => setSelectedFilm(null)}
          onSave={async (updated) => {
            await updateFilm(user.uid, updated);
            showToast(strings.saved);
          }}
          onDelete={async (id) => {
            await deleteFilm(user.uid, id);
          }}
          onShare={(f) => setShareFilm(f)}
        />
      )}

      {activeModal === "add" && (
        <AddFilmModal
          defaultTab={tab}
          langCode={langCode}
          strings={strings}
          onClose={() => setActiveModal(null)}
          onAdd={async (film) => {
            await addFilm(user.uid, film);
            setTab(film.type);
            showToast(strings.saved);
          }}
        />
      )}

      {activeModal === "filters" && (
        <FiltersModal
          searchQuery={searchQuery}
          setSearchQuery={setSearchQuery}
          sortOrder={sortOrder}
          setSortOrder={setSortOrder}
          yearFilter={yearFilter}
          setYearFilter={setYearFilter}
          genreFilter={genreFilter}
          setGenreFilter={setGenreFilter}
          pendingOnly={pendingOnly}
          setPendingOnly={setPendingOnly}
          availableYears={availableYears}
          availableGenres={availableGenres}
          langCode={langCode}
          strings={strings}
          onClear={() => {
            setSearchQuery("");
            setYearFilter("all");
            setGenreFilter(null);
            setPendingOnly(false);
            setSortOrder("added");
          }}
          onClose={() => setActiveModal(null)}
        />
      )}

      {activeModal === "stats" && (
        <StatsWrappedModal
          allFilms={activeFilms}
          tab={tab}
          handle={activeHandle}
          langCode={langCode}
          strings={strings}
          onSelectFilm={(f) => setSelectedFilm(f)}
          onClose={() => setActiveModal(null)}
        />
      )}

      {activeModal === "profile" && (
        <ProfileModal
          userId={user.uid}
          profile={ownProfile}
          isCreator={isCreator}
          activeSceneName={activeScene.name}
          following={following}
          requests={requests}
          trophies={trophies}
          langCode={langCode}
          setLangCode={setLangCode}
          showStickers={showStickers}
          setShowStickers={setShowStickers}
          strings={strings}
          onOpenTrophies={() => setActiveModal("trophies")}
          onOpenScenes={() => setActiveModal("scenes")}
          onVisitFriend={(uid) => handleVisitFriend(uid)}
          onExportJson={handleExportJson}
          onImportJson={handleImportJson}
          onSignOut={async () => {
            setActiveModal(null);
            await logoutUser();
          }}
          onToast={showToast}
          onClose={() => setActiveModal(null)}
        />
      )}

      {activeModal === "scenes" && (
        <SceneModal
          activeSceneId={selectedSceneId}
          isCreator={isCreator}
          hasProAccess={hasProAccess}
          checkingSupporter={checkingSupporter}
          onCheckSupporter={handleCheckSupporter}
          onSelectScene={handleSelectScene}
          onPreviewScene={handlePreviewScene}
          onClose={() => setActiveModal(null)}
        />
      )}

      {activeModal === "trophies" && (
        <TrophyShowcaseModal
          trophies={trophies}
          placements={trophyPlacements}
          readOnly={Boolean(visitingProfile)}
          onToggleVisible={(id, vis) =>
            updateTrophyPlacement(id, (c) => ({ ...c, visible: vis }))
          }
          onOpenDetail={(id) => {
            setActiveModal(null);
            setSelectedTrophyId(id);
          }}
          onClose={() => setActiveModal(null)}
        />
      )}

      {selectedTrophyId && (
        <TrophyDetailModal
          trophy={trophies.find((t) => t.spec.id === selectedTrophyId)}
          placement={trophyPlacements[selectedTrophyId]}
          readOnly={Boolean(visitingProfile)}
          onMove={(delta) => moveTrophyBy(selectedTrophyId, delta)}
          onReset={() => updateTrophyPlacement(selectedTrophyId, (c) => ({ ...c, visible: true, slotIndex: -1 }))}
          onToggleVisible={(vis) => updateTrophyPlacement(selectedTrophyId, (c) => ({ ...c, visible: vis }))}
          onClose={() => setSelectedTrophyId(null)}
        />
      )}

      {shareFilm && (
        <ShareCardModal
          film={shareFilm}
          ownerId={visitingProfile?.userId || user.uid}
          handle={activeHandle}
          strings={strings}
          onToast={showToast}
          onClose={() => setShareFilm(null)}
        />
      )}

      {previewSceneId && (
        <div className="preview-floating-bar">
          <span>✨ Vista previa de {activeScene.name}</span>
          <a href={KOFI_SUPPORT_URL} target="_blank" rel="noopener noreferrer">
            Apoyar ({SUPPORT_PRICE_LABEL})
          </a>
          <button type="button" onClick={() => setPreviewSceneId(null)}>
            Salir
          </button>
        </div>
      )}

      {toast && <div className="toast-pill">{toast}</div>}
    </div>
  );
}
