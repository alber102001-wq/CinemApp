import { tmdbPosterUrl } from "../services/tmdb";

export const VHS_PALETTES = [
  { bg: "#1c2b4a", fg: "#f3ead8", accent: "#e5a93c", sub: "#a9bfd9" }, // 0: Midnight Cobalt
  { bg: "#8f1d21", fg: "#f7efe1", accent: "#f2c94c", sub: "#f0b4b6" }, // 1: Crimson Video
  { bg: "#e6dcc8", fg: "#1b1815", accent: "#b82924", sub: "#4d453d" }, // 2: Aged Ivory
  { bg: "#1b4332", fg: "#f0ead6", accent: "#e9c46a", sub: "#9cc5b0" }, // 3: Forest Classic
  { bg: "#262329", fg: "#f5efe6", accent: "#e63946", sub: "#b2acb8" }, // 4: Charcoal Noir
  { bg: "#c9961a", fg: "#181410", accent: "#8c1d18", sub: "#3c3018" }, // 5: Mustard Gold
  { bg: "#4a1f3d", fg: "#f6e8f2", accent: "#f4a261", sub: "#d4a6c6" }, // 6: Burgundy Plum
  { bg: "#1d5c63", fg: "#f2ede4", accent: "#f2c14e", sub: "#a4d4d9" }, // 7: Retro Teal
  { bg: "#9c4a26", fg: "#faf0e4", accent: "#ffd166", sub: "#e8bea8" }, // 8: Burnt Ochre
  { bg: "#3a342e", fg: "#efe5d5", accent: "#d97742", sub: "#bfb3a2" }, // 9: Espresso Wood
];

export const VHS_FONTS = [
  { name: "Oswald", family: "'Oswald', sans-serif", weight: "700", upper: true },
  { name: "Bebas Neue", family: "'Bebas Neue', sans-serif", weight: "400", upper: true },
  { name: "Cinzel", family: "'Cinzel', serif", weight: "700", upper: true },
  { name: "Playfair", family: "'Playfair Display', serif", weight: "900", upper: false },
  { name: "Chonburi", family: "'Chonburi', serif", weight: "400", upper: true },
  { name: "Inter Bold", family: "'Inter', sans-serif", weight: "800", upper: true },
];

export const VHS_ARCHETYPES = ["classic", "editorial", "posterStrip", "cinema"];

function hashStr(str) {
  let h = 2166136261 >>> 0;
  const s = String(str || "vhs");
  for (let i = 0; i < s.length; i++) {
    h ^= s.charCodeAt(i);
    h = Math.imul(h, 16777619) >>> 0;
  }
  return h >>> 0;
}

function makeRng(seedInt) {
  let s = (seedInt || 1) >>> 0;
  return () => {
    s = (s + 0x6d2b79f5) >>> 0;
    let t = Math.imul(s ^ (s >>> 15), 1 | s);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const posterImgCache = new Map();

function loadPosterImage(url) {
  if (!url) return Promise.resolve(null);
  if (posterImgCache.has(url)) return posterImgCache.get(url);
  const p = new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = "anonymous";
    img.onload = () => resolve(img);
    img.onerror = () => resolve(null);
    img.src = url;
  });
  posterImgCache.set(url, p);
  return p;
}

function drawRoundedSlipcasePath(ctx, w, h, r, notchW, notchH) {
  const nx1 = (w - notchW) / 2;
  const nx2 = (w + notchW) / 2;
  ctx.beginPath();
  ctx.moveTo(r, 0);
  ctx.lineTo(w - r, 0);
  ctx.quadraticCurveTo(w, 0, w, r);
  ctx.lineTo(w, h - r);
  ctx.quadraticCurveTo(w, h, w - r, h);
  // Bottom die-cut thumb notch
  ctx.lineTo(nx2, h);
  ctx.quadraticCurveTo(nx2 - 4, h - notchH, w / 2, h - notchH);
  ctx.quadraticCurveTo(nx1 + 4, h - notchH, nx1, h);
  ctx.lineTo(r, h);
  ctx.quadraticCurveTo(0, h, 0, h - r);
  ctx.lineTo(0, r);
  ctx.quadraticCurveTo(0, 0, r, 0);
  ctx.closePath();
}

export async function renderVhsSpineToCanvas(canvas, film, options = {}) {
  const { showStickers = true } = options;
  const W = 132;
  const H = 680;
  const dpr = Math.min(window.devicePixelRatio || 1, 2);
  canvas.width = W * dpr;
  canvas.height = H * dpr;
  const ctx = canvas.getContext("2d");
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  ctx.clearRect(0, 0, W, H);

  const seed = hashStr(`${film.id}|${film.title}|${film.seed ?? 0}`);
  const rng = makeRng(seed);

  const paletteIdx =
    typeof film.scheme === "number" && film.scheme >= 0 && film.scheme < VHS_PALETTES.length
      ? film.scheme
      : Math.floor(rng() * VHS_PALETTES.length);
  const pal = VHS_PALETTES[paletteIdx];

  const fontIdx =
    typeof film.font === "number" && film.font >= 0 && film.font < VHS_FONTS.length
      ? film.font
      : Math.floor(rng() * VHS_FONTS.length);
  const fontDef = VHS_FONTS[fontIdx];

  const arch =
    film.arch && VHS_ARCHETYPES.includes(film.arch)
      ? film.arch
      : VHS_ARCHETYPES[Math.floor(rng() * VHS_ARCHETYPES.length)];

  const notchW = 54;
  const notchH = 14;

  // 1. Dark ABS cassette shell visible behind bottom notch
  ctx.fillStyle = "#121114";
  ctx.fillRect(10, H - 22, W - 20, 22);
  ctx.fillStyle = "#26242a";
  ctx.fillRect(W / 2 - 14, H - 8, 28, 3);

  // 2. Clip to cardboard slipcase silhouette
  ctx.save();
  drawRoundedSlipcasePath(ctx, W, H, 6, notchW, notchH);
  ctx.clip();

  // Base cardboard fill
  ctx.fillStyle = pal.bg;
  ctx.fillRect(0, 0, W, H);

  // Optional poster art bleed
  const posterUrl = film.posterPath ? tmdbPosterUrl(film.posterPath, "w185") : film.poster || null;
  const posterImg = await loadPosterImage(posterUrl);
  if (posterImg) {
    ctx.save();
    const bleedAlpha = arch === "posterStrip" ? 0.42 : arch === "cinema" ? 0.28 : 0.16;
    ctx.globalAlpha = bleedAlpha;
    const fx = typeof film.fx === "number" ? film.fx : 0.5;
    const scale = Math.max(W / posterImg.width, H / posterImg.height) * 1.15;
    const dw = posterImg.width * scale;
    const dh = posterImg.height * scale;
    const dx = -(dw - W) * fx;
    const dy = (H - dh) * 0.5;
    ctx.drawImage(posterImg, dx, dy, dw, dh);
    ctx.restore();

    // Tinted vignette so title stays super legible
    const grad = ctx.createLinearGradient(0, 0, 0, H);
    grad.addColorStop(0, `${pal.bg}d8`);
    grad.addColorStop(0.28, `${pal.bg}75`);
    grad.addColorStop(0.72, `${pal.bg}75`);
    grad.addColorStop(1, `${pal.bg}e8`);
    ctx.fillStyle = grad;
    ctx.fillRect(0, 0, W, H);
  }

  // Publisher layout bands
  if (arch === "classic" || arch === "cinema") {
    ctx.fillStyle = pal.accent;
    ctx.globalAlpha = 0.85;
    ctx.fillRect(0, 0, W, 8);
    ctx.fillRect(0, H - 104, W, 3);
    ctx.globalAlpha = 1;
  } else if (arch === "editorial") {
    ctx.strokeStyle = `${pal.fg}44`;
    ctx.lineWidth = 1.5;
    ctx.strokeRect(8, 12, W - 16, H - 34);
  }

  // Top cast / billing block
  const castList = Array.isArray(film.cast) ? film.cast.slice(0, 2) : [];
  if (castList.length > 0) {
    ctx.fillStyle = pal.sub;
    ctx.textAlign = "center";
    ctx.textBaseline = "top";
    ctx.font = "600 10px 'Oswald', sans-serif";
    castList.forEach((actor, idx) => {
      const words = actor.toUpperCase().split(/\s+/);
      const label = words.length > 1 ? words[words.length - 1] : words[0];
      ctx.fillText(label.slice(0, 14), W / 2, 22 + idx * 14, W - 18);
    });
  } else if (film.year) {
    ctx.fillStyle = pal.sub;
    ctx.textAlign = "center";
    ctx.textBaseline = "top";
    ctx.font = "600 11px 'Oswald', sans-serif";
    ctx.fillText(String(film.year), W / 2, 24);
  }

  // Vertical title in the middle
  const rawTitle = (film.title || "VHS").trim();
  const displayTitle = fontDef.upper ? rawTitle.toUpperCase() : rawTitle;
  const maxTitleLen = 360;
  let fontSize = displayTitle.length > 22 ? 26 : displayTitle.length > 14 ? 32 : 38;

  ctx.save();
  ctx.translate(W / 2, H * 0.48);
  ctx.rotate(Math.PI / 2);
  ctx.textAlign = "center";
  ctx.textBaseline = "middle";
  ctx.font = `${fontDef.weight} ${fontSize}px ${fontDef.family}`;

  while (ctx.measureText(displayTitle).width > maxTitleLen && fontSize > 16) {
    fontSize -= 2;
    ctx.font = `${fontDef.weight} ${fontSize}px ${fontDef.family}`;
  }

  // Subtle drop shadow for depth
  ctx.fillStyle = "rgba(0,0,0,0.45)";
  ctx.fillText(displayTitle, 1.5, 2, maxTitleLen);
  ctx.fillStyle = pal.fg;
  ctx.fillText(displayTitle, 0, 0, maxTitleLen);
  ctx.restore();

  // Director credit near bottom
  if (film.director) {
    ctx.fillStyle = pal.sub;
    ctx.textAlign = "center";
    ctx.textBaseline = "bottom";
    ctx.font = "600 9.5px 'Oswald', sans-serif";
    ctx.fillText(film.director.toUpperCase().slice(0, 18), W / 2, H - 72, W - 18);
  }

  // Iconic VHS badge box at bottom
  const bx = W / 2 - 26;
  const by = H - 62;
  ctx.strokeStyle = `${pal.fg}cc`;
  ctx.lineWidth = 1.6;
  ctx.strokeRect(bx, by, 52, 22);
  ctx.fillStyle = pal.fg;
  ctx.textAlign = "center";
  ctx.textBaseline = "middle";
  ctx.font = "700 12px 'Oswald', sans-serif";
  ctx.fillText(film.type === "tv" ? "VHS·TV" : "VHS", W / 2, by + 11.5);

  if (film.year) {
    ctx.fillStyle = `${pal.fg}aa`;
    ctx.font = "600 10px 'Inter', sans-serif";
    ctx.fillText(String(film.year), W / 2, H - 25);
  }

  // Varied videoclub props (deterministic per tape — not on every single one!)
  const propRoll = rng();
  if (propRoll < 0.24) {
    // Tilted videoclub barcode sticker
    ctx.save();
    ctx.translate(W / 2, H - 122);
    ctx.rotate((rng() - 0.5) * 0.08);
    ctx.fillStyle = "#efe8d8";
    ctx.fillRect(-34, -14, 68, 28);
    ctx.fillStyle = "#181818";
    for (let x = -28; x < 28; x += 3) {
      const bw = rng() > 0.5 ? 2 : 1;
      ctx.fillRect(x, -10, bw, 18);
    }
    ctx.restore();
  } else if (propRoll < 0.4) {
    // Translucent scotch tape strip across upper spine
    ctx.save();
    ctx.translate(W / 2, 118 + rng() * 40);
    ctx.rotate((rng() - 0.5) * 0.14);
    ctx.fillStyle = "rgba(255, 248, 220, 0.18)";
    ctx.fillRect(-W / 2 - 4, -10, W + 8, 20);
    ctx.restore();
  }

  // Pending "RESERVADA" videoclub sticker
  if (film.pending) {
    ctx.save();
    ctx.translate(W / 2, 74);
    ctx.rotate((rng() - 0.5) * 0.07);
    ctx.fillStyle = "#d93829";
    ctx.fillRect(-40, -11, 80, 22);
    ctx.strokeStyle = "#f7d354";
    ctx.lineWidth = 1.2;
    ctx.strokeRect(-38, -9, 76, 18);
    ctx.fillStyle = "#fff5d6";
    ctx.font = "700 10.5px 'Oswald', sans-serif";
    ctx.textAlign = "center";
    ctx.textBaseline = "middle";
    ctx.fillText("RESERVADA", 0, 0.5);
    ctx.restore();
  }

  // High-rating star sticker (★ 4.5 or ★ 5)
  if (showStickers && !film.pending && film.rating >= 4.5) {
    const sy = rng() > 0.5 ? 92 : H - 140;
    ctx.save();
    ctx.translate(W / 2, sy);
    ctx.rotate((rng() - 0.5) * 0.12);
    ctx.beginPath();
    ctx.arc(0, 0, 22, 0, Math.PI * 2);
    ctx.fillStyle = "#f4c430";
    ctx.fill();
    ctx.strokeStyle = "#2b1f05";
    ctx.lineWidth = 1.5;
    ctx.stroke();
    ctx.fillStyle = "#1a1304";
    ctx.font = "800 12px 'Inter', sans-serif";
    ctx.textAlign = "center";
    ctx.textBaseline = "middle";
    const rText = film.rating === 5 ? "★ 5" : `★ ${film.rating.toFixed(1)}`;
    ctx.fillText(rText, 0, 0.5);
    ctx.restore();
  }

  // Realistic organic cardboard edge scuffing & spine creases (no triangles!)
  const sideGrad = ctx.createLinearGradient(0, 0, W, 0);
  sideGrad.addColorStop(0, "rgba(0,0,0,0.42)");
  sideGrad.addColorStop(0.06, "rgba(255,255,255,0.14)");
  sideGrad.addColorStop(0.14, "rgba(0,0,0,0)");
  sideGrad.addColorStop(0.86, "rgba(0,0,0,0)");
  sideGrad.addColorStop(0.94, "rgba(255,255,255,0.08)");
  sideGrad.addColorStop(1, "rgba(0,0,0,0.48)");
  ctx.fillStyle = sideGrad;
  ctx.fillRect(0, 0, W, H);

  // Organic edge paper fiber speckles along left/right ridges
  const wearAmount = 26 + Math.floor(rng() * 34);
  for (let i = 0; i < wearAmount; i++) {
    const onLeft = rng() > 0.5;
    const wx = onLeft ? rng() * 5.5 : W - 5.5 + rng() * 5.5;
    const wy = rng() * H;
    const ww = 1 + rng() * 2.5;
    const wh = 2 + rng() * 9;
    ctx.fillStyle = `rgba(235, 222, 198, ${(0.08 + rng() * 0.18).toFixed(2)})`;
    ctx.fillRect(wx, wy, ww, wh);
  }

  // Subtle horizontal cardboard wear creases
  const creases = 2 + Math.floor(rng() * 3);
  for (let i = 0; i < creases; i++) {
    const cy = 60 + rng() * (H - 140);
    ctx.fillStyle = "rgba(255,245,225,0.07)";
    ctx.fillRect(0, cy, W, 1);
    ctx.fillStyle = "rgba(0,0,0,0.12)";
    ctx.fillRect(0, cy + 1, W, 1);
  }

  ctx.restore();
}
