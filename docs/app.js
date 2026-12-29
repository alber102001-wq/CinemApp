const REPO_OWNER = "alber102001-wq";
const REPO_NAME = "CinemApp";
const RELEASES_API = `https://api.github.com/repos/${REPO_OWNER}/${REPO_NAME}/releases?per_page=8`;
const LATEST_FALLBACK = `https://github.com/${REPO_OWNER}/${REPO_NAME}/releases/latest`;

const I18N = {
  es: {
    nav_features: "Funciones",
    nav_gallery: "Capturas",
    nav_releases: "Novedades",
    nav_install: "Instalar",
    nav_download: "Descargar APK",
    hero_eyebrow: "ANDROID · WINDOWS · WEB · GRATIS",
    hero_headline: "Tu videoclub VHS personal en el bolsillo.",
    hero_desc:
      "Cada película o serie que ves se convierte en una cinta VHS única sobre una estantería iluminada de madera envejecida. Valora, escribe reseñas, sigue a tus amigos y revive tu año con CinemApp Wrapped.",
    hero_download: "Descargar última versión (APK)",
    hero_web: "Abrir en Escritorio / Web",
    hero_github: "Ver en GitHub",
    pill_sync: "☁️ Sincronización con Google",
    pill_langs: "🌍 6 idiomas",
    pill_updates: "✨ Auto-actualizable",
    feat_tag: "DISEÑADA PARA CINÉFILOS",
    feat_title: "Todo el encanto del videoclub con interfaz moderna",
    f1_title: "Lomos y carátulas VHS únicas",
    f1_desc:
      "Cada título genera su propia cinta con tipografía, colores, desgaste orgánico de cartón, pegatinas de videoclub y caja 3D interactiva al abrirla.",
    f2_title: "CinemApp Wrapped anual",
    f2_desc:
      "Revive tu año en cine y series con diapositivas animadas tipo Spotify Wrapped: volumen mensual, perfil cinéfilo, géneros top y tarjetas 9:16 descargables.",
    f3_title: "Perfiles sociales y amigos",
    f3_desc:
      "Crea tu @alias, elige si tu videoteca es pública o privada, busca amigos y visita sus estanterías para comparar notas y descubrir nuevas películas.",
    f4_title: "Trofeos y Vitrina de Logros",
    f4_desc:
      "Desbloquea 20 miniaturas realistas (Óscar, Snitch Dorada, Anillo Único, Guantelete del Infinito, DeLorean, Walter White…) que se colocan entre tus VHS en la estantería.",
    f5_title: "Escenarios 3D + Liquid Glass",
    f5_desc:
      "Estantería de madera envejecida en tu videoclub clásico o inmersa en escenarios 3D hiperrealistas como Arrakis (Dune), con neón adaptable e interfaz Liquid Glass.",
    f6_title: "Nube segura y 6 idiomas",
    f6_desc:
      "Tu colección se guarda automáticamente en tu cuenta de Google con reglas de seguridad blindadas y soporte en ES, EN, FR, DE, IT y PT.",
    gal_tag: "CAPTURAS REALES",
    gal_title: "Así se ve CinemApp en tu móvil",
    cap_shelf: "Estantería de videoclub con zoom fluido",
    cap_detail: "Caja VHS 3D, valoración y reseña personal",
    cap_share: "Tarjetas 9:16 listas para Stories",
    cap_stats: "Estadísticas por año y CinemApp Wrapped",
    cap_profile: "Perfil, @alias, privacidad y amigos",
    rel_tag: "ACTUALIZADO EN TIEMPO REAL",
    rel_title: "Últimas novedades y versiones",
    rel_sub:
      "Cada vez que publicamos una nueva versión en GitHub aparece aquí automáticamente lista para descargar.",
    rel_loading: "Cargando versiones desde GitHub…",
    rel_empty: "Aún no hay versiones publicadas. Consulta el repositorio de GitHub.",
    rel_latest: "ÚLTIMA VERSIÓN",
    rel_download_apk: "Descargar APK (Android)",
    rel_download_exe: "Descargar Windows (.exe)",
    rel_view_notes: "Ver en GitHub",
    rel_no_notes: "Mejoras de rendimiento, diseño y correcciones generales.",
    ins_tag: "GUÍA RÁPIDA ANDROID",
    ins_title: "Instálala en 30 segundos",
    s1_title: "Descarga el archivo APK",
    s1_desc: "Pulsa en el botón «Descargar última versión (APK)» desde tu teléfono Android.",
    s2_title: "Permite instalar la app",
    s2_desc:
      "Abre el archivo descargado. Si Android te lo pide la primera vez, activa «Permitir desde esta fuente».",
    s3_title: "Inicia sesión y disfruta",
    s3_desc:
      "Entra con tu cuenta de Google para guardar tu videoteca en la nube. Las futuras actualizaciones te avisarán dentro de la app.",
    footer_note:
      "Hecho con pasión por el cine clásico y el formato VHS. Datos de películas provistos por TMDB.",
    footer_releases: "Todas las versiones",
    footer_feedback: "Reportar fallo / Idea",
  },
  en: {
    nav_features: "Features",
    nav_gallery: "Screenshots",
    nav_releases: "Changelog",
    nav_install: "Install",
    nav_download: "Download APK",
    hero_eyebrow: "ANDROID · WINDOWS · WEB · FREE",
    hero_headline: "Your personal VHS video store in your pocket.",
    hero_desc:
      "Every movie or TV show you watch becomes a unique VHS tape on a warmly lit aged-wood shelf. Rate titles, write reviews, follow friends, and relive your year with CinemApp Wrapped.",
    hero_download: "Download latest release (APK)",
    hero_web: "Open Desktop / Web App",
    hero_github: "View on GitHub",
    pill_sync: "☁️ Google Cloud Sync",
    pill_langs: "🌍 6 languages",
    pill_updates: "✨ In-app updates",
    feat_tag: "CRAFTED FOR FILM LOVERS",
    feat_title: "Vintage video-store charm meets modern design",
    f1_title: "Unique VHS spines & 3D slipcases",
    f1_desc:
      "Every title generates its own cardboard sleeve with custom typography, colors, organic wear, rental stickers, and an interactive 3D case.",
    f2_title: "Unified CinemApp Wrapped",
    f2_desc:
      "Relive your movies & TV year with Spotify-Wrapped-inspired animated slides: monthly volume, cinephile persona, top genres, and downloadable 9:16 cards.",
    f3_title: "Social profiles & friends",
    f3_desc:
      "Pick your @handle, choose public or private visibility, search friends, and browse their VHS shelves to compare ratings and reviews.",
    f4_title: "Shelf Trophies & Achievements",
    f4_desc:
      "Unlock 20 photorealistic miniature trophies (Oscar, Golden Snitch, One Ring, Infinity Gauntlet, DeLorean, Heisenberg…) displayed right between your VHS tapes.",
    f5_title: "3D Scenes + Liquid Glass",
    f5_desc:
      "Aged solid-wood shelves in your classic video store or immersed in hyper-realistic 3D environments like Arrakis (Dune) with adaptive neon lighting.",
    f6_title: "Secure cloud & 6 languages",
    f6_desc:
      "Your library syncs automatically with your Google account behind hardened security rules, with full support for EN, ES, FR, DE, IT & PT.",
    gal_tag: "REAL SCREENSHOTS",
    gal_title: "Inside CinemApp on Android",
    cap_shelf: "Tactile VHS shelf with smooth pinch-zoom",
    cap_detail: "Interactive 3D VHS slipcase & personal review",
    cap_share: "9:16 review cards ready for Stories",
    cap_stats: "Yearly stats & CinemApp Wrapped",
    cap_profile: "Profile, @handle, privacy & friends",
    rel_tag: "LIVE FROM GITHUB",
    rel_title: "Latest updates & releases",
    rel_sub:
      "Every time a new version is published on GitHub, it shows up here automatically ready to download.",
    rel_loading: "Loading releases from GitHub…",
    rel_empty: "No releases published yet. Check the GitHub repository.",
    rel_latest: "LATEST",
    rel_download_apk: "Download APK (Android)",
    rel_download_exe: "Download Windows (.exe)",
    rel_view_notes: "View on GitHub",
    rel_no_notes: "Visual polish, performance improvements, and bug fixes.",
    ins_tag: "ANDROID QUICK GUIDE",
    ins_title: "Install in 30 seconds",
    s1_title: "Download the APK file",
    s1_desc: "Tap the «Download latest release (APK)» button right from your Android phone.",
    s2_title: "Allow installation",
    s2_desc:
      "Open the downloaded file. If Android asks the first time, enable «Allow from this source».",
    s3_title: "Sign in & build your shelf",
    s3_desc:
      "Sign in with Google to sync your collection to the cloud. Future updates notify you directly inside the app.",
    footer_note:
      "Built with love for cinema and classic VHS aesthetics. Movie metadata powered by TMDB.",
    footer_releases: "All releases",
    footer_feedback: "Report issue / Idea",
  },
};

let currentLang = navigator.language && navigator.language.toLowerCase().startsWith("es") ? "es" : "en";
let cachedReleases = null;

function t(key) {
  return (I18N[currentLang] && I18N[currentLang][key]) || I18N.es[key] || key;
}

function applyTranslations() {
  document.documentElement.lang = currentLang;
  document.querySelectorAll("[data-i18n]").forEach((el) => {
    const key = el.getAttribute("data-i18n");
    if (key) el.textContent = t(key);
  });
  const langBtn = document.getElementById("lang-toggle");
  if (langBtn) langBtn.textContent = currentLang === "es" ? "EN" : "ES";
  if (cachedReleases) renderReleases(cachedReleases);
}

function formatSize(bytes) {
  if (!bytes || bytes <= 0) return "";
  return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
}

function formatDate(iso) {
  if (!iso) return "";
  try {
    return new Intl.DateTimeFormat(currentLang === "es" ? "es-ES" : "en-US", {
      year: "numeric",
      month: "short",
      day: "numeric",
    }).format(new Date(iso));
  } catch {
    return iso.slice(0, 10);
  }
}

function cleanMarkdown(md) {
  if (!md) return t("rel_no_notes");
  return md
    .replace(/^#{1,6}\s*/gm, "")
    .replace(/\*\*(.*?)\*\*/g, "$1")
    .replace(/`([^`]+)`/g, "$1")
    .trim();
}

function isSafeGithubUrl(url) {
  if (typeof url !== "string") return false;
  try {
    const parsed = new URL(url);
    return parsed.protocol === "https:" && parsed.hostname === "github.com";
  } catch {
    return false;
  }
}

function renderReleases(releases) {
  const listEl = document.getElementById("releases-list");
  if (!listEl) return;
  const visible = releases.filter((r) => !r.draft);
  if (!visible.length) {
    listEl.textContent = "";
    const emptyDiv = document.createElement("div");
    emptyDiv.className = "glass-card loading-card";
    emptyDiv.textContent = t("rel_empty");
    listEl.appendChild(emptyDiv);
    return;
  }

  // Update Hero & Nav download links to point straight to the latest APK asset
  const latest = visible[0];
  const latestApk = (latest.assets || []).find(
    (a) => a.name && a.name.toLowerCase().endsWith(".apk") && isSafeGithubUrl(a.browser_download_url)
  );
  const safeLatestPage = isSafeGithubUrl(latest.html_url) ? latest.html_url : LATEST_FALLBACK;
  const downloadUrl = latestApk ? latestApk.browser_download_url : safeLatestPage;

  const navBadge = document.getElementById("nav-version-badge");
  const navDl = document.getElementById("nav-download");
  const heroDl = document.getElementById("hero-download-btn");
  const heroMeta = document.getElementById("hero-download-meta");
  if (navBadge) navBadge.textContent = latest.tag_name || "v1.4";
  if (navDl) navDl.href = downloadUrl;
  if (heroDl) heroDl.href = downloadUrl;
  if (heroMeta) {
    const sizeStr = latestApk ? ` · ${formatSize(latestApk.size)}` : "";
    heroMeta.textContent = `${latest.tag_name || ""}${sizeStr} · Android 7.0+`;
  }

  listEl.innerHTML = "";
  visible.slice(0, 6).forEach((rel, idx) => {
    const apk = (rel.assets || []).find((a) => a.name && a.name.toLowerCase().endsWith(".apk"));
    const exe = (rel.assets || []).find((a) => a.name && a.name.toLowerCase().endsWith(".exe"));
    const card = document.createElement("article");
    card.className = "glass-card release-card";

    const top = document.createElement("div");
    top.className = "release-top";

    const titleGroup = document.createElement("div");
    titleGroup.className = "release-title-group";

    const tagSpan = document.createElement("span");
    tagSpan.className = idx === 0 ? "release-tag latest" : "release-tag";
    tagSpan.textContent = idx === 0 ? `${rel.tag_name} · ${t("rel_latest")}` : rel.tag_name;
    titleGroup.appendChild(tagSpan);

    const h3 = document.createElement("h3");
    h3.className = "release-name";
    h3.textContent = rel.name || rel.tag_name;
    titleGroup.appendChild(h3);

    const dateSpan = document.createElement("span");
    dateSpan.className = "release-date";
    dateSpan.textContent = formatDate(rel.published_at);

    top.appendChild(titleGroup);
    top.appendChild(dateSpan);

    const body = document.createElement("p");
    body.className = "release-body";
    body.textContent = cleanMarkdown(rel.body);

    const actions = document.createElement("div");
    actions.className = "release-actions";

    if (apk && isSafeGithubUrl(apk.browser_download_url)) {
      const apkBtn = document.createElement("a");
      apkBtn.className = "rel-apk-btn";
      apkBtn.href = apk.browser_download_url;
      apkBtn.target = "_blank";
      apkBtn.rel = "noopener noreferrer";
      apkBtn.textContent = `${t("rel_download_apk")} (${formatSize(apk.size)})`;
      actions.appendChild(apkBtn);
    }

    if (exe && isSafeGithubUrl(exe.browser_download_url)) {
      const exeBtn = document.createElement("a");
      exeBtn.className = "rel-apk-btn";
      exeBtn.href = exe.browser_download_url;
      exeBtn.target = "_blank";
      exeBtn.rel = "noopener noreferrer";
      exeBtn.textContent = `${t("rel_download_exe")} (${formatSize(exe.size)})`;
      actions.appendChild(exeBtn);
    }

    const ghLink = document.createElement("a");
    ghLink.className = "rel-gh-link";
    ghLink.href = isSafeGithubUrl(rel.html_url) ? rel.html_url : LATEST_FALLBACK;
    ghLink.target = "_blank";
    ghLink.rel = "noopener noreferrer";
    ghLink.textContent = t("rel_view_notes");
    actions.appendChild(ghLink);

    card.appendChild(top);
    card.appendChild(body);
    card.appendChild(actions);
    listEl.appendChild(card);
  });
}

async function loadReleases() {
  try {
    const resp = await fetch(RELEASES_API, {
      headers: { Accept: "application/vnd.github+json" },
    });
    if (!resp.ok) throw new Error(`HTTP ${resp.status}`);
    cachedReleases = await resp.json();
    renderReleases(cachedReleases);
  } catch {
    const listEl = document.getElementById("releases-list");
    if (listEl) {
      listEl.textContent = "";
      const card = document.createElement("div");
      card.className = "glass-card loading-card";
      const link = document.createElement("a");
      link.className = "rel-apk-btn";
      link.href = LATEST_FALLBACK;
      link.target = "_blank";
      link.rel = "noopener noreferrer";
      link.textContent = t("rel_view_notes");
      card.appendChild(link);
      listEl.appendChild(card);
    }
  }
}

document.addEventListener("DOMContentLoaded", () => {
  const langBtn = document.getElementById("lang-toggle");
  if (langBtn) {
    langBtn.addEventListener("click", () => {
      currentLang = currentLang === "es" ? "en" : "es";
      applyTranslations();
    });
  }
  applyTranslations();
  loadReleases();
});
