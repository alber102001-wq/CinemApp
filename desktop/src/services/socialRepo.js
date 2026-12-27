import {
  collection,
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  onSnapshot,
  query,
  where,
  orderBy,
  startAt,
  endAt,
  limit,
  writeBatch,
  serverTimestamp,
} from "firebase/firestore";
import { db } from "./firebase";

export function sanitizeHandle(raw) {
  return String(raw || "")
    .trim()
    .replace(/^@+/, "")
    .replace(/[^a-zA-Z0-9_.]/g, "")
    .slice(0, 30);
}

function defaultHandle(name, uid) {
  const base = sanitizeHandle(
    String(name || "cinefilo")
      .normalize("NFD")
      .replace(/[\u0300-\u036f]/g, "")
      .replace(/\s+/g, "")
      .toLowerCase()
  ).slice(0, 18);
  const suffix = String(uid || "user").slice(0, 5).toLowerCase();
  const candidate = base.length >= 3 ? `${base}_${suffix}` : `cine_${suffix}`;
  return candidate.slice(0, 30);
}

function defaultAvatarColor(uid) {
  let h = 0;
  for (let i = 0; i < uid.length; i++) h = (h * 31 + uid.charCodeAt(i)) | 0;
  return Math.abs(h) % 8;
}

function profileFromSnap(snap) {
  if (!snap.exists()) return null;
  const d = snap.data();
  return {
    userId: d.userId || snap.id,
    handle: d.handle || "",
    displayName: d.displayName || "Cinéfilo",
    bio: d.bio || "",
    avatarColor: typeof d.avatarColor === "number" ? d.avatarColor : 0,
    photoBase64: d.photoBase64 || "",
    isPublic: d.isPublic !== false,
    movieCount: typeof d.movieCount === "number" ? d.movieCount : 0,
    tvCount: typeof d.tvCount === "number" ? d.tvCount : 0,
  };
}

export async function ensureOwnProfile(userId, displayName, movieCount, tvCount) {
  const ref = doc(db, "profiles", userId);
  const snap = await getDoc(ref);
  if (snap.exists()) return profileFromSnap(snap);

  const cleanName = String(displayName || "Cinéfilo").trim().slice(0, 60) || "Cinéfilo";
  const handle = defaultHandle(cleanName, userId);
  const payload = {
    userId,
    handle,
    handleLower: handle.toLowerCase(),
    displayName: cleanName,
    displayNameLower: cleanName.toLowerCase(),
    bio: "",
    avatarColor: defaultAvatarColor(userId),
    isPublic: true,
    movieCount: Math.max(0, movieCount),
    tvCount: Math.max(0, tvCount),
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
  await setDoc(ref, payload);
  return { ...payload, photoBase64: "" };
}

export function observeOwnProfile(userId, onData) {
  return onSnapshot(doc(db, "profiles", userId), (snap) => {
    onData(profileFromSnap(snap));
  });
}

export async function getProfileById(userId) {
  const snap = await getDoc(doc(db, "profiles", userId));
  return profileFromSnap(snap);
}

export async function updateOwnProfile(profile) {
  const cleanHandle = sanitizeHandle(profile.handle);
  if (cleanHandle.length < 3) {
    throw new Error("El @alias debe tener al menos 3 caracteres válidos.");
  }
  const cleanName = String(profile.displayName || "").trim().slice(0, 60);
  if (!cleanName) {
    throw new Error("El nombre no puede estar vacío.");
  }
  const lower = cleanHandle.toLowerCase();
  const dupQ = query(collection(db, "profiles"), where("handleLower", "==", lower), limit(2));
  const dupSnap = await getDocs(dupQ);
  if (dupSnap.docs.some((d) => d.id !== profile.userId)) {
    throw new Error("Ese @alias ya está en uso.");
  }

  const ref = doc(db, "profiles", profile.userId);
  const existing = await getDoc(ref);
  const common = {
    userId: profile.userId,
    handle: cleanHandle,
    handleLower: lower,
    displayName: cleanName,
    displayNameLower: cleanName.toLowerCase(),
    bio: String(profile.bio || "").trim().slice(0, 160),
    avatarColor: Math.max(0, Math.min(20, Number(profile.avatarColor) || 0)),
    photoBase64: profile.photoBase64 && profile.photoBase64.length <= 100000 ? profile.photoBase64 : "",
    isPublic: Boolean(profile.isPublic),
    movieCount: Math.max(0, Number(profile.movieCount) || 0),
    tvCount: Math.max(0, Number(profile.tvCount) || 0),
    updatedAt: serverTimestamp(),
  };
  if (existing.exists()) {
    await updateDoc(ref, common);
  } else {
    await setDoc(ref, { ...common, createdAt: serverTimestamp() });
  }
  return { ...profile, ...common };
}

export async function syncFilmCounts(userId, movieCount, tvCount) {
  try {
    await updateDoc(doc(db, "profiles", userId), {
      movieCount: Math.max(0, movieCount),
      tvCount: Math.max(0, tvCount),
      updatedAt: serverTimestamp(),
    });
  } catch {
    // Ignore if profile not created yet
  }
}

export async function searchProfiles(rawQuery, currentUserId) {
  const q = String(rawQuery || "").trim().replace(/^@+/, "").toLowerCase().slice(0, 40);
  if (q.length < 2) return [];
  const end = `${q}\uf8ff`;
  const [byHandle, byName] = await Promise.all([
    getDocs(query(collection(db, "profiles"), orderBy("handleLower"), startAt(q), endAt(end), limit(12))),
    getDocs(query(collection(db, "profiles"), orderBy("displayNameLower"), startAt(q), endAt(end), limit(12))),
  ]);
  const map = new Map();
  for (const d of [...byHandle.docs, ...byName.docs]) {
    const p = profileFromSnap(d);
    if (p && p.userId !== currentUserId) map.set(p.userId, p);
  }
  return Array.from(map.values()).slice(0, 15);
}

export function observeFollowing(userId, onData) {
  return onSnapshot(collection(db, "users", userId, "following"), (snap) => {
    const list = snap.docs
      .map((d) => ({ targetId: d.id, ...d.data() }))
      .sort((a, b) => (a.displayName || "").localeCompare(b.displayName || ""));
    onData(list);
  });
}

export function observeIncomingRequests(userId, onData) {
  return onSnapshot(collection(db, "users", userId, "friendRequests"), (snap) => {
    const list = snap.docs
      .map((d) => ({ requesterId: d.id, ...d.data() }))
      .sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0));
    onData(list);
  });
}

export async function followPublicUser(myUserId, target) {
  const batch = writeBatch(db);
  batch.set(doc(db, "profiles", target.userId, "followers", myUserId), {
    followerId: myUserId,
    createdAt: serverTimestamp(),
  });
  batch.set(doc(db, "users", myUserId, "following", target.userId), {
    targetId: target.userId,
    handle: String(target.handle || "").slice(0, 30),
    displayName: String(target.displayName || "Cinéfilo").slice(0, 60),
    avatarColor: Number(target.avatarColor) || 0,
    addedAt: Date.now(),
  });
  await batch.commit();
}

export async function unfollowUser(myUserId, targetId) {
  const batch = writeBatch(db);
  batch.delete(doc(db, "profiles", targetId, "followers", myUserId));
  batch.delete(doc(db, "users", myUserId, "following", targetId));
  await batch.commit();
}

export async function sendFriendRequest(myProfile, targetId) {
  await setDoc(doc(db, "users", targetId, "friendRequests", myProfile.userId), {
    requesterId: myProfile.userId,
    handle: String(myProfile.handle || "").slice(0, 30),
    displayName: String(myProfile.displayName || "Cinéfilo").slice(0, 60),
    avatarColor: Number(myProfile.avatarColor) || 0,
    createdAt: Date.now(),
  });
}

export async function acceptFriendRequest(myProfile, req) {
  const batch = writeBatch(db);
  batch.set(doc(db, "profiles", myProfile.userId, "followers", req.requesterId), {
    followerId: req.requesterId,
    createdAt: serverTimestamp(),
  });
  batch.set(doc(db, "users", req.requesterId, "following", myProfile.userId), {
    targetId: myProfile.userId,
    handle: String(myProfile.handle || "").slice(0, 30),
    displayName: String(myProfile.displayName || "Cinéfilo").slice(0, 60),
    avatarColor: Number(myProfile.avatarColor) || 0,
    addedAt: Date.now(),
  });
  batch.delete(doc(db, "users", myProfile.userId, "friendRequests", req.requesterId));
  await batch.commit();
}

export async function rejectFriendRequest(myUserId, requesterId) {
  await deleteDoc(doc(db, "users", myUserId, "friendRequests", requesterId));
}
