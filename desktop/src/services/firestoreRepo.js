import {
  collection,
  doc,
  setDoc,
  updateDoc,
  deleteDoc,
  onSnapshot,
  writeBatch,
  serverTimestamp,
  getDocs,
} from "firebase/firestore";
import { db } from "./firebase";

export function normalizeDocId(raw) {
  const cleaned = String(raw || "").replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 128);
  return cleaned || `f_${Date.now().toString(36)}`;
}

function filmsCol(userId) {
  return collection(db, "users", userId, "films");
}

function sanitizeFilmForCreate(userId, film) {
  const type = film.type === "tv" ? "tv" : "movie";
  const rating = Math.max(0, Math.min(5, Number(film.rating) || 0));
  const data = {
    userId,
    type,
    title: String(film.title || "Sin título").trim().slice(0, 300) || "Sin título",
    rating,
    review: String(film.review || "").slice(0, 5000),
    addedAt: Math.max(0, Math.floor(Number(film.addedAt) || Date.now())),
    pos: Math.max(0, Math.floor(Number(film.pos) || 0)),
    v: Math.max(0, Math.floor(Number(film.v) || 1)),
    pending: Boolean(film.pending),
    cast: Array.isArray(film.cast) ? film.cast.filter((c) => typeof c === "string").slice(0, 10) : [],
    genres: Array.isArray(film.genres) ? film.genres.map(Number).filter((n) => Number.isInteger(n) && n > 0).slice(0, 20) : [],
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };

  if (film.year) data.year = String(film.year).slice(0, 16);
  if (film.watched) data.watched = String(film.watched).slice(0, 32);
  if (Number.isInteger(film.tmdbId) && film.tmdbId > 0) data.tmdbId = film.tmdbId;
  if (film.mt === "movie" || film.mt === "tv") data.mt = film.mt;
  if (film.posterPath) data.posterPath = String(film.posterPath).slice(0, 500);
  if (film.poster && String(film.poster).length <= 250000) data.poster = String(film.poster);
  if (film.logoPath) data.logoPath = String(film.logoPath).slice(0, 500);
  if (film.director) data.director = String(film.director).slice(0, 200);
  if (film.arch) data.arch = String(film.arch).slice(0, 40);
  if (Number.isInteger(film.font) && film.font >= -1 && film.font <= 100) data.font = film.font;
  if (Number.isInteger(film.scheme) && film.scheme >= -1 && film.scheme <= 10) data.scheme = film.scheme;
  if (typeof film.detail === "boolean") data.detail = film.detail;
  if (typeof film.fx === "number" && film.fx >= 0 && film.fx <= 1) data.fx = film.fx;
  if (typeof film.fy === "number" && film.fy >= 0 && film.fy <= 1) data.fy = film.fy;
  if (Number.isInteger(film.seed) && film.seed >= 0) data.seed = film.seed;
  if (Number.isInteger(film.enr) && film.enr >= 0 && film.enr <= 10) data.enr = film.enr;

  return data;
}

function docToFilm(snap) {
  const d = snap.data();
  if (!d) return null;
  return {
    id: snap.id,
    type: d.type === "tv" ? "tv" : "movie",
    title: d.title || "",
    year: d.year || null,
    rating: typeof d.rating === "number" ? d.rating : 0,
    review: d.review || "",
    watched: d.watched || null,
    addedAt: typeof d.addedAt === "number" ? d.addedAt : 0,
    pos: typeof d.pos === "number" ? d.pos : 0,
    tmdbId: d.tmdbId || null,
    mt: d.mt || null,
    posterPath: d.posterPath || null,
    poster: d.poster || null,
    logoPath: d.logoPath || null,
    director: d.director || null,
    cast: Array.isArray(d.cast) ? d.cast : [],
    genres: Array.isArray(d.genres) ? d.genres : [],
    arch: d.arch || null,
    font: typeof d.font === "number" ? d.font : null,
    scheme: typeof d.scheme === "number" ? d.scheme : null,
    detail: typeof d.detail === "boolean" ? d.detail : null,
    fx: typeof d.fx === "number" ? d.fx : null,
    fy: typeof d.fy === "number" ? d.fy : null,
    seed: typeof d.seed === "number" ? d.seed : null,
    v: typeof d.v === "number" ? d.v : 1,
    enr: typeof d.enr === "number" ? d.enr : null,
    pending: Boolean(d.pending),
  };
}

export function observeUserFilms(userId, onData, onError) {
  return onSnapshot(
    filmsCol(userId),
    (snapshot) => {
      const list = snapshot.docs.map(docToFilm).filter(Boolean);
      onData(list);
    },
    (err) => {
      if (onError) onError(err);
    }
  );
}

export async function fetchUserFilmsOnce(userId) {
  const snap = await getDocs(filmsCol(userId));
  return snap.docs.map(docToFilm).filter(Boolean);
}

export async function addFilm(userId, film) {
  const id = normalizeDocId(film.id);
  const ref = doc(db, "users", userId, "films", id);
  await setDoc(ref, sanitizeFilmForCreate(userId, film));
  return id;
}

export async function updateFilm(userId, film) {
  const id = normalizeDocId(film.id);
  const ref = doc(db, "users", userId, "films", id);
  const payload = {
    type: film.type === "tv" ? "tv" : "movie",
    title: String(film.title || "Sin título").trim().slice(0, 300) || "Sin título",
    year: film.year ? String(film.year).slice(0, 16) : null,
    rating: Math.max(0, Math.min(5, Number(film.rating) || 0)),
    review: String(film.review || "").slice(0, 5000),
    watched: film.watched ? String(film.watched).slice(0, 32) : null,
    pos: Math.max(0, Math.floor(Number(film.pos) || 0)),
    tmdbId: Number.isInteger(film.tmdbId) && film.tmdbId > 0 ? film.tmdbId : null,
    mt: film.mt === "movie" || film.mt === "tv" ? film.mt : null,
    posterPath: film.posterPath ? String(film.posterPath).slice(0, 500) : null,
    poster: film.poster && String(film.poster).length <= 250000 ? String(film.poster) : null,
    logoPath: film.logoPath ? String(film.logoPath).slice(0, 500) : null,
    director: film.director ? String(film.director).slice(0, 200) : null,
    cast: Array.isArray(film.cast) ? film.cast.filter((c) => typeof c === "string").slice(0, 10) : [],
    genres: Array.isArray(film.genres) ? film.genres.map(Number).filter((n) => Number.isInteger(n) && n > 0).slice(0, 20) : [],
    arch: film.arch ? String(film.arch).slice(0, 40) : null,
    font: Number.isInteger(film.font) && film.font >= -1 && film.font <= 100 ? film.font : null,
    scheme: Number.isInteger(film.scheme) && film.scheme >= -1 && film.scheme <= 10 ? film.scheme : null,
    detail: typeof film.detail === "boolean" ? film.detail : null,
    fx: typeof film.fx === "number" && film.fx >= 0 && film.fx <= 1 ? film.fx : null,
    fy: typeof film.fy === "number" && film.fy >= 0 && film.fy <= 1 ? film.fy : null,
    seed: Number.isInteger(film.seed) && film.seed >= 0 ? film.seed : null,
    v: Math.max(0, Math.floor(Number(film.v) || 1)),
    enr: Number.isInteger(film.enr) && film.enr >= 0 && film.enr <= 10 ? film.enr : null,
    pending: Boolean(film.pending),
    updatedAt: serverTimestamp(),
  };
  await updateDoc(ref, payload);
}

export async function swapFilmPositions(userId, idA, posA, idB, posB) {
  const batch = writeBatch(db);
  batch.update(doc(db, "users", userId, "films", normalizeDocId(idA)), {
    pos: Math.max(0, Math.floor(posA)),
    updatedAt: serverTimestamp(),
  });
  batch.update(doc(db, "users", userId, "films", normalizeDocId(idB)), {
    pos: Math.max(0, Math.floor(posB)),
    updatedAt: serverTimestamp(),
  });
  await batch.commit();
}

export async function deleteFilm(userId, filmId) {
  await deleteDoc(doc(db, "users", userId, "films", normalizeDocId(filmId)));
}

export async function importFilmsBatch(userId, films) {
  for (let i = 0; i < films.length; i += 350) {
    const chunk = films.slice(i, i + 350);
    const batch = writeBatch(db);
    for (const f of chunk) {
      const id = normalizeDocId(f.id || `imp_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 6)}`);
      batch.set(doc(db, "users", userId, "films", id), sanitizeFilmForCreate(userId, f));
    }
    await batch.commit();
  }
}
