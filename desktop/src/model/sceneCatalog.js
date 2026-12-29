/* 3D Immersive Shelf Scenes Catalog + Creator/Ko-fi Supporter gating */

export const CREATOR_EMAILS = ["alber102001@gmail.com"];
export const KOFI_SUPPORT_URL = "https://ko-fi.com/albertoperezagundez";
export const SUPPORTER_STATUS_URL = "https://cinemapp-tmdb-proxy.alber102001.workers.dev/supporter-status";
export const SUPPORT_PRICE_LABEL = "1,00 €";

export const SCENES = [
  {
    id: "videoclub",
    name: "Videoclub Clásico",
    subtitle: "Pared de yeso, 3 lámparas cálidas y neón rojo clásico.",
    free: true,
    image: null,
    neon: {
      glow: "#e5281b",
      tube: "#ff4636",
      core: "#ffeae3",
      railGlintStart: "rgba(184,29,19,0)",
      railGlintMid: "rgba(255,59,43,0.85)",
      standingPosts: false,
    },
  },
  {
    id: "arrakis",
    name: "Arrakis — Dune",
    subtitle: "Arrakeen, dunas monumentales, ornitópteros y neón ámbar-especia.",
    free: false,
    priceLabel: SUPPORT_PRICE_LABEL,
    image: "./scenes/scene_arrakis.jpg?v=2",
    worldImage: "./scenes/scene_arrakis_world.jpg?v=5",
    loopImage: "./scenes/scene_arrakis_dunes_loop.jpg?v=5",
    neon: {
      glow: "#d97706",
      tube: "#ffb347",
      core: "#fff7e0",
      railGlintStart: "rgba(217,119,6,0)",
      railGlintMid: "rgba(255,196,92,0.92)",
      standingPosts: true,
    },
  },
];

export function isCreatorEmail(email) {
  const clean = String(email || "").trim().toLowerCase();
  return clean.length > 0 && CREATOR_EMAILS.includes(clean);
}

export function hasProScenesAccess(user, profile, remoteSupporter = false) {
  if (isCreatorEmail(user?.email)) return true;
  if (remoteSupporter === true) return true;
  if (profile?.supporter === true) return true;
  return false;
}

export async function fetchSupporterStatus(email) {
  const clean = String(email || "").trim().toLowerCase();
  if (!clean) return false;
  if (isCreatorEmail(clean)) return true;
  try {
    const resp = await fetch(`${SUPPORTER_STATUS_URL}?email=${encodeURIComponent(clean)}`, {
      headers: { Accept: "application/json" },
    });
    if (!resp.ok) return false;
    const data = await resp.json();
    return Boolean(data?.supporter);
  } catch {
    return false;
  }
}

export function getSceneById(id) {
  return SCENES.find((s) => s.id === id) || SCENES[0];
}

const STORAGE_KEY = "cinemapp_scene_v1";

export function loadSelectedSceneId() {
  try {
    return localStorage.getItem(STORAGE_KEY) || "videoclub";
  } catch {
    return "videoclub";
  }
}

export function saveSelectedSceneId(id) {
  try {
    localStorage.setItem(STORAGE_KEY, id || "videoclub");
  } catch {
    // ignore storage errors
  }
}
