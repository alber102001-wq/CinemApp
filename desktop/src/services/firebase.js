import { initializeApp } from "firebase/app";
import {
  getAuth,
  GoogleAuthProvider,
  browserLocalPersistence,
  setPersistence,
  signInWithPopup,
  signInWithRedirect,
  getRedirectResult,
  signOut,
  onAuthStateChanged,
} from "firebase/auth";
import { initializeFirestore, persistentLocalCache, persistentMultipleTabManager } from "firebase/firestore";

const FIREBASE_CONFIG = {
  projectId: "gen-lang-client-0838605339",
  appId: "1:563752688006:web:943f80183c03ff84b83407",
  storageBucket: "gen-lang-client-0838605339.firebasestorage.app",
  apiKey: "AIzaSyBhTrO-ca3yAa27q3WvxGmlXQ0LlYy2NIk",
  authDomain:
    typeof window !== "undefined" && window.location.hostname === "gen-lang-client-0838605339.web.app"
      ? "gen-lang-client-0838605339.web.app"
      : "gen-lang-client-0838605339.firebaseapp.com",
  messagingSenderId: "563752688006",
};

export const FIRESTORE_DATABASE_ID =
  "ai-studio-android-cinemapp-ccf208ce-ad02-4be1-837d-27b03bd92731";

const app = initializeApp(FIREBASE_CONFIG);
export const auth = getAuth(app);

let dbInstance;
try {
  dbInstance = initializeFirestore(
    app,
    {
      localCache: persistentLocalCache({
        tabManager: persistentMultipleTabManager(),
      }),
    },
    FIRESTORE_DATABASE_ID
  );
} catch {
  dbInstance = initializeFirestore(app, {}, FIRESTORE_DATABASE_ID);
}
export const db = dbInstance;

const googleProvider = new GoogleAuthProvider();
googleProvider.setCustomParameters({ prompt: "select_account" });

// Ensure session persists across restarts in WebView2 (Windows .exe) and browsers
const persistenceReady = setPersistence(auth, browserLocalPersistence).catch(() => {});

// Complete any pending redirect sign-in on startup
export const redirectResultReady = persistenceReady
  .then(() => getRedirectResult(auth))
  .catch(() => null);

export async function signInWithGoogle() {
  await persistenceReady;
  try {
    return await signInWithPopup(auth, googleProvider);
  } catch (err) {
    if (
      err?.code === "auth/popup-blocked" ||
      err?.code === "auth/operation-not-supported-in-this-environment"
    ) {
      await signInWithRedirect(auth, googleProvider);
      return null;
    }
    throw err;
  }
}

export function logoutUser() {
  return signOut(auth);
}

export function subscribeAuth(cb) {
  return onAuthStateChanged(auth, cb);
}
