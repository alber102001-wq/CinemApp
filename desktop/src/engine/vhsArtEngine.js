import { tmdbPosterUrl } from "../services/tmdb";

/* ============================================================================
 * 1:1 Port of Android VhsCatalog + VhsArtEngine.kt (ART_VERSION = 8)
 * Exact fonts, archetypes, schemes, poster palette extraction, TMDB logo tint,
 * 4 publisher layouts, videoclub props, and per-pixel fractal cardboard wear.
 * ============================================================================ */

export const VHS_FONTS = [
  { name: "Bebas Neue", weight: 400 },
  { name: "Anton", weight: 400 },
  { name: "Alfa Slab One", weight: 400 },
  { name: "Abril Fatface", weight: 400 },
  { name: "Playfair Display", weight: 900 },
  { name: "Cinzel", weight: 900 },
  { name: "Special Elite", weight: 400 },
  { name: "Permanent Marker", weight: 400 },
  { name: "Creepster", weight: 400 },
  { name: "Rye", weight: 400 },
  { name: "Bungee", weight: 400 },
  { name: "Staatliches", weight: 400 },
  { name: "Black Ops One", weight: 400 },
  { name: "Righteous", weight: 400 },
  { name: "Oswald", weight: 700 },
  { name: "Archivo Black", weight: 400 },
  { name: "Pirata One", weight: 400 },
  { name: "Rubik Mono One", weight: 400 },
  { name: "Orbitron", weight: 700 },
  { name: "Michroma", weight: 400 },
  { name: "Syncopate", weight: 700 },
  { name: "Josefin Sans", weight: 700 },
  { name: "Cormorant Garamond", weight: 700 },
  { name: "Limelight", weight: 400 },
  { name: "Bangers", weight: 400 },
  { name: "Lilita One", weight: 400 },
  { name: "Faster One", weight: 400 },
  { name: "Stardos Stencil", weight: 700 },
  { name: "UnifrakturMaguntia", weight: 400 },
  { name: "Great Vibes", weight: 400 },
  { name: "Nosifer", weight: 400 },
  { name: "Fascinate", weight: 400 },
  { name: "Shrikhand", weight: 400 },
  { name: "Bowlby One", weight: 400 },
  { name: "Gloria Hallelujah", weight: 400 },
  { name: "Vast Shadow", weight: 400 },
  { name: "Fredericka the Great", weight: 400 },
  { name: "Teko", weight: 700 },
  { name: "Barlow Condensed", weight: 800 },
  { name: "Big Shoulders Display", weight: 900 },
  { name: "Monoton", weight: 400 },
];

export const VHS_SCHEMES = [
  "Negro / del estilo",
  "Color de la peli",
  "Crema",
  "Con imagen",
];

export const VHS_ARCH = {
  horror: {
    key: "horror",
    label: "Terror",
    fonts: [8, 16, 30, 1, 2, 28, 6],
    track: 0.04,
    pairs: [["#111111", "#cf3027"], ["#0d0d0d", "#f1e2bd"], ["#7a1410", "#f1e2bd"], ["#14110d", "#f2c230"]],
    eff: ["cracked", "shadow", "plain"],
  },
  scifi: {
    key: "scifi",
    label: "Ciencia ficción",
    fonts: [19, 20, 21, 18],
    track: 0.2,
    pairs: [["#0b1018", "#dfe8f2"], ["#0f1b2e", "#9fd0ff"], ["#050505", "#f1f1f1"], ["#1a1f28", "#ffcf8a"]],
    eff: ["plain", "shadow"],
  },
  retro80: {
    key: "retro80",
    label: "Años 80 / neón",
    fonts: [26, 17, 40, 18],
    track: 0.06,
    pairs: [["#1a0b2e", "#ff4fd8"], ["#0a1030", "#3de2ff"], ["#2a0a3a", "#ffd23f"]],
    eff: ["chromatic", "shadow"],
  },
  drama: {
    key: "drama",
    label: "Drama",
    fonts: [4, 5, 22, 3, 11],
    track: 0.05,
    pairs: [["#e4d5ac", "#2a1a10"], ["#15130f", "#e9dcc0"], ["#14202f", "#e9dcc0"], ["#3a1018", "#e9dcc0"]],
    eff: ["plain", "shadow"],
  },
  action: {
    key: "action",
    label: "Acción",
    fonts: [1, 12, 27, 38, 39, 37],
    track: 0.03,
    pairs: [["#17110c", "#ff6a1a"], ["#17110c", "#f1e2bd"], ["#8a1a12", "#f1e2bd"], ["#0e1a2a", "#f2c230"]],
    eff: ["shadow", "chromatic", "cracked"],
  },
  comedy: {
    key: "comedy",
    label: "Comedia",
    fonts: [24, 25, 13, 10, 32, 33, 34],
    track: 0.02,
    pairs: [["#f2c230", "#1b1410"], ["#ff7a3d", "#fff3d0"], ["#3bb3b0", "#fff3d0"], ["#e84a7a", "#fff3d0"]],
    eff: ["shadow", "plain"],
  },
  anim: {
    key: "anim",
    label: "Animación",
    fonts: [25, 10, 24, 33, 13],
    track: 0.02,
    pairs: [["#3a8fe0", "#fff6c8"], ["#f2c230", "#c0261e"], ["#59b85a", "#fff6c8"], ["#e84a7a", "#fff6c8"]],
    eff: ["shadow", "plain"],
  },
  western: {
    key: "western",
    label: "Western",
    fonts: [9, 2, 6, 35],
    track: 0.04,
    pairs: [["#c9a468", "#3b2210"], ["#2b1a0e", "#e9cf9a"], ["#8a3a1a", "#f1dfb0"]],
    eff: ["cracked", "shadow"],
  },
  fantasy: {
    key: "fantasy",
    label: "Fantasía / aventura",
    fonts: [5, 16, 28, 36, 22],
    track: 0.08,
    pairs: [["#12261c", "#e5c76b"], ["#26142f", "#e5c76b"], ["#14110d", "#e5c76b"]],
    eff: ["shadow", "plain"],
  },
  romance: {
    key: "romance",
    label: "Romance",
    fonts: [29, 3, 4, 22, 32],
    track: 0.04,
    pairs: [["#e9c4c0", "#7a1f35"], ["#4a1020", "#f4d6cf"], ["#efe0c8", "#a8223c"]],
    eff: ["plain", "shadow"],
  },
  thriller: {
    key: "thriller",
    label: "Suspense / crimen",
    fonts: [6, 0, 1, 15, 11],
    track: 0.06,
    pairs: [["#0d0d0d", "#eeeeee"], ["#0d0d0d", "#d9332a"], ["#2a2d30", "#eeeeee"], ["#e4d5ac", "#111111"]],
    eff: ["cracked", "plain"],
  },
  war: {
    key: "war",
    label: "Bélica / histórica",
    fonts: [27, 12, 4, 5],
    track: 0.05,
    pairs: [["#2b2f1d", "#d8cf9c"], ["#b9a97a", "#1e1c12"], ["#17140f", "#d8cf9c"]],
    eff: ["cracked", "shadow"],
  },
  classic: {
    key: "classic",
    label: "Clásico",
    fonts: [23, 4, 5, 36],
    track: 0.07,
    pairs: [["#101010", "#e8e0c8"], ["#e4d5ac", "#7a1a14"]],
    eff: ["shadow", "plain"],
  },
  doc: {
    key: "doc",
    label: "Documental / música",
    fonts: [11, 14, 0, 22],
    track: 0.05,
    pairs: [["#15130f", "#f1e2bd"], ["#e4d5ac", "#1b1410"], ["#1f3a63", "#f1e2bd"]],
    eff: ["plain"],
  },
};

export const VHS_ARCHETYPES = Object.keys(VHS_ARCH);

export function hashStr(s) {
  let h = 2166136261 >>> 0;
  const str = String(s || "");
  for (let i = 0; i < str.length; i++) {
    h ^= str.charCodeAt(i);
    h = Math.imul(h, 16777619) >>> 0;
  }
  return h >>> 0;
}

export function makeRng(seedInput) {
  let a = seedInput | 0;
  return () => {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

export function spineLogicalWidth(f) {
  return 40 + (hashStr(f.id) % 7);
}

export function tiltOf(f) {
  const h = hashStr(`${f.id}t`);
  if (h % 9 !== 0) return 0;
  const mag = 1 + ((h >>> 4) % 3);
  const sign = ((h >>> 8) % 2) === 0 ? 1 : -1;
  return mag * sign;
}

function archKey(f, rVals) {
  if (f.arch && VHS_ARCH[f.arch]) return f.arch;
  const g = new Set(Array.isArray(f.genres) ? f.genres : []);
  const y = parseInt(f.year, 10) || 2000;
  if (y > 0 && y < 1960 && !g.has(16)) return "classic";
  if (g.has(27)) return "horror";
  if (g.has(878) || g.has(10765)) return y >= 1978 && y <= 1992 && rVals[20] < 0.5 ? "retro80" : "scifi";
  if (g.has(16) || g.has(10762)) return "anim";
  if (g.has(37)) return "western";
  if (g.has(10752)) return "war";
  if (g.has(10749) && (!g.has(35) || rVals[21] < 0.5)) return "romance";
  if (g.has(35)) return g.has(18) && rVals[21] < 0.5 ? "drama" : "comedy";
  if (g.has(14) || (g.has(12) && !g.has(28))) return "fantasy";
  if (g.has(28) || g.has(10759)) return "action";
  if (g.has(80) || g.has(53) || g.has(9648)) return "thriller";
  if (g.has(99) || g.has(10402)) return "doc";
  return "drama";
}

/* ---------- Noise & Color Math (exact Kotlin match) ---------- */

function nh(x, y) {
  let h = (Math.imul(x | 0, 374761393) + Math.imul(y | 0, 668265263)) | 0;
  h = Math.imul(h ^ (h >>> 13), 1274126177) | 0;
  return ((h ^ (h >>> 16)) >>> 0) / 4294967296;
}

function vnz(x, y) {
  const xi = Math.floor(x);
  const yi = Math.floor(y);
  const xf = x - xi;
  const yf = y - yi;
  const u = xf * xf * (3 - 2 * xf);
  const v = yf * yf * (3 - 2 * yf);
  const a = nh(xi, yi);
  const b = nh(xi + 1, yi);
  const c = nh(xi, yi + 1);
  const d = nh(xi + 1, yi + 1);
  return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v;
}

function fbm(x, y, octaves) {
  let sum = 0;
  let amp = 0.5;
  let cx = x;
  let cy = y;
  for (let i = 0; i < octaves; i++) {
    sum += amp * vnz(cx, cy);
    cx *= 2;
    cy *= 2;
    amp *= 0.5;
  }
  return sum;
}

let noiseTableCache = null;
function getNoiseTable() {
  if (noiseTableCache) return noiseTableCache;
  const table = new Uint8Array(256 * 256);
  const nr = makeRng(918273);
  for (let i = 0; i < table.length; i++) table[i] = Math.min(255, Math.floor(nr() * 255));
  noiseTableCache = table;
  return table;
}

function hexToRgb(hex) {
  const s = String(hex || "#111111").replace("#", "");
  const n = parseInt(s.length === 3 ? s.split("").map((c) => c + c).join("") : s, 16) || 0;
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
}

function rgbStr(rgb, a = 1) {
  const r = Math.max(0, Math.min(255, Math.round(rgb[0])));
  const g = Math.max(0, Math.min(255, Math.round(rgb[1])));
  const b = Math.max(0, Math.min(255, Math.round(rgb[2])));
  return a >= 0.999 ? `rgb(${r},${g},${b})` : `rgba(${r},${g},${b},${a.toFixed(3)})`;
}

function lumRgb(c) {
  return (0.299 * c[0] + 0.587 * c[1] + 0.114 * c[2]) / 255;
}

function mixRgb(base, acc, k) {
  return [
    base[0] * (1 - k) + acc[0] * k,
    base[1] * (1 - k) + acc[1] * k,
    base[2] * (1 - k) + acc[2] * k,
  ];
}

function rgb2hsl(rgb) {
  const r = rgb[0] / 255;
  const g = rgb[1] / 255;
  const b = rgb[2] / 255;
  const mx = Math.max(r, g, b);
  const mn = Math.min(r, g, b);
  const l = (mx + mn) / 2;
  let h = 0;
  let s = 0;
  if (mx !== mn) {
    const d = mx - mn;
    s = l > 0.5 ? d / (2 - mx - mn) : d / (mx + mn);
    if (mx === r) h = (g - b) / d + (g < b ? 6 : 0);
    else if (mx === g) h = (b - r) / d + 2;
    else h = (r - g) / d + 4;
    h *= 60;
  }
  return [h, s, l];
}

function hslToRgb(h, s, l) {
  const c = (1 - Math.abs(2 * l - 1)) * s;
  const x = c * (1 - Math.abs(((h / 60) % 2) - 1));
  const m = l - c / 2;
  let r = 0, g = 0, b = 0;
  if (h < 60) [r, g, b] = [c, x, 0];
  else if (h < 120) [r, g, b] = [x, c, 0];
  else if (h < 180) [r, g, b] = [0, c, x];
  else if (h < 240) [r, g, b] = [0, x, c];
  else if (h < 300) [r, g, b] = [x, 0, c];
  else [r, g, b] = [c, 0, x];
  return [(r + m) * 255, (g + m) * 255, (b + m) * 255];
}

function mulWhiteCss(r, g, b, alpha) {
  const a = Math.max(0, Math.min(1, alpha));
  const mr = Math.round(255 * (1 - a + a * (r / 255)));
  const mg = Math.round(255 * (1 - a + a * (g / 255)));
  const mb = Math.round(255 * (1 - a + a * (b / 255)));
  return `rgb(${mr},${mg},${mb})`;
}

/* ---------- Image Loading & Palette Extraction ---------- */

const imgPromiseCache = new Map();

function loadCorsImage(url) {
  if (!url) return Promise.resolve(null);
  if (imgPromiseCache.has(url)) return imgPromiseCache.get(url);
  const p = new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = "anonymous";
    img.onload = () => resolve(img);
    img.onerror = () => resolve(null);
    img.src = url;
  });
  imgPromiseCache.set(url, p);
  return p;
}

function extractPalette(img) {
  try {
    const c = document.createElement("canvas");
    c.width = 24;
    c.height = 36;
    const ctx = c.getContext("2d", { willReadFrequently: true });
    ctx.drawImage(img, 0, 0, 24, 36);
    const data = ctx.getImageData(0, 0, 24, 36).data;
    let rSum = 0, gSum = 0, bSum = 0;
    const scored = [];
    const total = 24 * 36;
    for (let i = 0; i < data.length; i += 4) {
      const rr = data[i], gg = data[i + 1], bb = data[i + 2];
      rSum += rr; gSum += gg; bSum += bb;
      const mx = Math.max(rr, gg, bb);
      const mn = Math.min(rr, gg, bb);
      const s = (mx - mn) / (mx === 0 ? 1 : mx);
      const v = mx / 255;
      const sc = s * Math.min(1, v * 1.6) * (v > 0.2 ? 1 : 0.2);
      scored.push([sc, rr, gg, bb]);
    }
    scored.sort((a, b) => b[0] - a[0]);
    const top = scored.slice(0, 10);
    const avg = [rSum / total, gSum / total, bSum / total];
    const acc = [
      top.reduce((s, x) => s + x[1], 0) / top.length,
      top.reduce((s, x) => s + x[2], 0) / top.length,
      top.reduce((s, x) => s + x[3], 0) / top.length,
    ];
    return { avg, acc };
  } catch {
    return { avg: [70, 55, 45], acc: [170, 40, 30] };
  }
}

function computeConditionLevel(rVals) {
  const raw = rVals[19];
  if (raw < 0.25) return 0.18 + (raw / 0.25) * 0.18;
  if (raw < 0.78) return 0.36 + ((raw - 0.25) / 0.53) * 0.34;
  return 0.7 + ((raw - 0.78) / 0.22) * 0.3;
}

function fontCss(fontSpec, sizePx) {
  return `${fontSpec.weight} ${sizePx}px '${fontSpec.name}', 'Oswald', sans-serif`;
}

function split2(name) {
  const w = String(name || "").trim().toUpperCase().split(/\s+/).filter(Boolean);
  if (w.length < 2) return [w[0] || ""];
  return [w.slice(0, -1).join(" "), w[w.length - 1]];
}

function cropDraw(ctx, img, dx, dy, dw, dh, fx, fy, zoom) {
  if (!img || !img.width || !img.height || dw <= 0 || dh <= 0) return;
  const safeFx = Math.max(0, Math.min(1, fx));
  const safeFy = Math.max(0, Math.min(1, fy));
  const safeZoom = Math.max(1, zoom);
  const iw = img.width;
  const ih = img.height;
  const ir = iw / ih;
  const dr = dw / dh;
  let sw, sh;
  if (ir > dr) {
    sh = Math.max(1, Math.min(ih, ih / safeZoom));
    sw = Math.max(1, Math.min(iw, sh * dr));
  } else {
    sw = Math.max(1, Math.min(iw, iw / safeZoom));
    sh = Math.max(1, Math.min(ih, sw / dr));
  }
  const sx = Math.max(0, Math.min(iw - sw, safeFx * iw - sw / 2));
  const sy = Math.max(0, Math.min(ih - sh, safeFy * ih - sh / 2));
  ctx.drawImage(img, sx, sy, sw, sh, dx, dy, dw, dh);
}

function tinyText(ctx, t, cx, y, maxW, size, colRgb, alpha) {
  if (!t) return;
  ctx.save();
  ctx.font = `700 ${size}px 'Oswald', sans-serif`;
  let finalSize = size;
  const w = ctx.measureText(t).width;
  if (w > maxW && w > 0) {
    finalSize = (size * maxW) / w;
    ctx.font = `700 ${finalSize}px 'Oswald', sans-serif`;
  }
  ctx.fillStyle = rgbStr(colRgb, alpha);
  ctx.textAlign = "center";
  ctx.textBaseline = "middle";
  ctx.fillText(t, cx, y);
  ctx.restore();
}

function vhsLogo(ctx, cx, y, w, h, colRgb) {
  ctx.save();
  ctx.strokeStyle = rgbStr(colRgb, 0.9);
  ctx.lineWidth = 0.9;
  ctx.beginPath();
  ctx.roundRect(cx - w / 2, y, w, h, 1.6);
  ctx.stroke();

  ctx.fillStyle = rgbStr(colRgb, 0.9);
  ctx.font = `400 ${h * 0.78}px 'Anton', 'Oswald', sans-serif`;
  ctx.textAlign = "center";
  ctx.textBaseline = "middle";
  ctx.fillText("VHS", cx, y + h * 0.54);
  ctx.restore();
}

/* ---------- Bespoke Background Flairs ---------- */

function drawSpineBackgroundFlair(ctx, st, W, H, rVals) {
  const sel = rVals[22];
  if (sel > 0.74) return;
  const acc = st.acc;
  const ak = st.ak;

  if ((ak === "horror" || ak === "thriller") && sel < 0.42) {
    const blood = st.dk ? [165, 22, 18] : [125, 16, 14];
    const seed = Math.floor(rVals[23] * 500);
    for (let k = 0; k <= 5; k++) {
      const bx = nh(k * 13 + 3, seed) * W;
      const by = k % 2 === 0 ? 15 + nh(k * 7, 19) * 85 : 195 + nh(k * 11, 29) * 95;
      const rad = W * (0.35 + nh(k * 17, 41) * 0.65);
      const g = ctx.createRadialGradient(bx, by, 0, bx, by, rad);
      g.addColorStop(0, rgbStr(blood, st.dk ? 0.36 : 0.22));
      g.addColorStop(1, "rgba(0,0,0,0)");
      ctx.fillStyle = g;
      ctx.fillRect(0, 0, W, H);
    }
    if (rVals[24] < 0.55) {
      ctx.save();
      ctx.lineCap = "round";
      const cy = rVals[25] < 0.5 ? 56 : 225;
      for (let sIdx = -1; sIdx <= 1; sIdx++) {
        ctx.lineWidth = 1.1 + (1 - Math.abs(sIdx)) * 0.5;
        ctx.strokeStyle = rgbStr(blood, st.dk ? 0.35 : 0.25);
        const sy = cy + sIdx * 4.2;
        ctx.beginPath();
        ctx.moveTo(W * 0.16, sy - 7);
        ctx.lineTo(W * 0.84, sy + 7);
        ctx.stroke();
      }
      ctx.restore();
    }
  } else if (sel < 0.24) {
    const yBase = rVals[23] < 0.55 ? 48 : 244;
    ctx.fillStyle = rgbStr(st.titleRgb, st.dk ? 0.59 : 0.49);
    ctx.fillRect(0, yBase, W, 2.4);
    ctx.fillStyle = rgbStr(acc, st.dk ? 0.69 : 0.57);
    ctx.fillRect(0, yBase + 3.6, W, 3.2);
    if (rVals[24] < 0.5) {
      ctx.fillStyle = `rgba(242,194,48,${st.dk ? 0.47 : 0.37})`;
      ctx.fillRect(0, yBase + 8.0, W, 1.6);
    }
  } else if ((ak === "retro80" || ak === "scifi" || ak === "action") && sel < 0.48) {
    const stripeCol = st.dk ? acc : st.titleRgb;
    if (rVals[24] < 0.5) {
      let sy = 206;
      for (let i = 0; i <= 6; i++) {
        const hBar = 0.8 + i * 0.45;
        ctx.fillStyle = rgbStr(stripeCol, Math.min(115, 26 + i * 12) / 255);
        ctx.fillRect(3.5, sy, W - 7, hBar);
        sy += hBar + Math.max(1.1, 3.4 - i * 0.35);
      }
    } else {
      for (let i = 0; i <= 2; i++) {
        const yy = 46 + i * 6.5;
        ctx.fillStyle = rgbStr(stripeCol, (72 - i * 16) / 255);
        ctx.beginPath();
        ctx.moveTo(0, yy + 6);
        ctx.lineTo(W, yy - 3);
        ctx.lineTo(W, yy + 0.5);
        ctx.lineTo(0, yy + 9.5);
        ctx.closePath();
        ctx.fill();
      }
    }
  } else if (sel < 0.6) {
    if (rVals[24] < 0.52) {
      const blockH = 51;
      ctx.fillStyle = st.dk ? rgbStr(acc, 0.27) : "rgba(25,16,10,0.15)";
      ctx.fillRect(0, 0, W, blockH);
      ctx.fillStyle = rgbStr(st.titleRgb, 0.55);
      ctx.fillRect(0, blockH, W, 1.1);
    } else {
      ctx.strokeStyle = rgbStr(st.titleRgb, 0.36);
      ctx.lineWidth = 0.7;
      ctx.beginPath();
      ctx.roundRect(3.2, 5.5, W - 6.4, H - 12, 1.5);
      ctx.stroke();
    }
  } else {
    const g = ctx.createLinearGradient(0, 0, 0, H);
    g.addColorStop(0, rgbStr(acc, 0.23));
    g.addColorStop(0.48, "rgba(0,0,0,0)");
    g.addColorStop(1, "rgba(0,0,0,0.28)");
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, W, H);
  }
}

/* ---------- Physical Cardboard Bevels, Stickers & Organic Aging ---------- */

function drawSpineCardboardBevel(ctx, W, H, dk) {
  const g = ctx.createLinearGradient(0, 0, W, 0);
  g.addColorStop(0, "rgba(0,0,0,0.72)");
  g.addColorStop(0.025, "rgba(0,0,0,0.43)");
  g.addColorStop(0.055, dk ? "rgba(255,250,238,0.23)" : "rgba(255,250,238,0.28)");
  g.addColorStop(0.14, "rgba(255,248,235,0.06)");
  g.addColorStop(0.48, "rgba(0,0,0,0)");
  g.addColorStop(0.86, "rgba(0,0,0,0.09)");
  g.addColorStop(0.94, dk ? "rgba(255,248,232,0.14)" : "rgba(255,248,232,0.17)");
  g.addColorStop(0.975, "rgba(0,0,0,0.53)");
  g.addColorStop(1, "rgba(0,0,0,0.78)");
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, W, H);

  const topLipH = 4.2;
  const tg = ctx.createLinearGradient(0, 0, 0, topLipH);
  tg.addColorStop(0, "rgba(0,0,0,0.65)");
  tg.addColorStop(0.34, dk ? "rgba(255,248,232,0.27)" : "rgba(255,248,232,0.33)");
  tg.addColorStop(0.66, "rgba(0,0,0,0.57)");
  tg.addColorStop(1, "rgba(0,0,0,0)");
  ctx.fillStyle = tg;
  ctx.fillRect(0, 0, W, topLipH);

  ctx.strokeStyle = "rgba(10,7,4,0.53)";
  ctx.lineWidth = 0.55;
  ctx.beginPath();
  ctx.moveTo(1.2, 2.5);
  ctx.lineTo(W - 1.2, 2.5);
  ctx.stroke();
}

function verticalBarcodeSticker(ctx, r, cx, cy, w, h, rotRad) {
  ctx.save();
  ctx.translate(cx, cy);
  ctx.rotate(rotRad);

  ctx.save();
  ctx.shadowColor = "rgba(0,0,0,0.59)";
  ctx.shadowBlur = 2.2;
  ctx.shadowOffsetX = 0.3;
  ctx.shadowOffsetY = 0.8;
  ctx.fillStyle = "#eae5d8";
  ctx.beginPath();
  ctx.roundRect(-w / 2, -h / 2, w, h, 2.2);
  ctx.fill();
  ctx.restore();

  const dirt = ctx.createRadialGradient(-w * 0.2, h * 0.25, 0, -w * 0.2, h * 0.25, h * 0.75);
  dirt.addColorStop(0, "rgba(125,98,62,0.23)");
  dirt.addColorStop(1, "rgba(0,0,0,0)");
  ctx.fillStyle = dirt;
  ctx.beginPath();
  ctx.roundRect(-w / 2, -h / 2, w, h, 2.2);
  ctx.fill();

  ctx.fillStyle = "rgba(20,18,16,0.91)";
  let py = -h / 2 + h * 0.1;
  const leftX = -w / 2 + w * 0.3;
  const rightX = w / 2 - w * 0.14;
  while (py < h / 2 - h * 0.1) {
    const bh = 0.38 + r() * 0.95;
    if (r() < 0.65) ctx.fillRect(leftX, py, rightX - leftX, bh);
    py += bh + 0.32 + r() * 0.55;
  }

  ctx.save();
  ctx.translate(-w * 0.3, 0);
  ctx.rotate(Math.PI / 2);
  ctx.font = "700 3.2px 'Oswald', sans-serif";
  ctx.fillStyle = "rgba(24,20,16,0.84)";
  ctx.textAlign = "center";
  ctx.textBaseline = "middle";
  ctx.fillText(String(1000000 + Math.floor(r() * 8999999)), 0, 0);
  ctx.restore();

  ctx.strokeStyle = "rgba(255,255,250,0.59)";
  ctx.lineWidth = 0.35;
  ctx.beginPath();
  ctx.roundRect(-w / 2, -h / 2, w, h, 2.2);
  ctx.stroke();
  ctx.restore();
}

function rentalSticker(ctx, r, cx, cy, w, h, rotRad) {
  ctx.save();
  ctx.translate(cx, cy);
  ctx.rotate(rotRad);

  ctx.fillStyle = "rgba(85,52,16,0.18)";
  ctx.beginPath();
  ctx.roundRect(-w / 2 - 0.5, -h / 2 - 0.4, w + 1, h + 1, 1.4);
  ctx.fill();

  ctx.save();
  ctx.shadowColor = "rgba(0,0,0,0.57)";
  ctx.shadowBlur = 2.0;
  ctx.shadowOffsetX = 0.2;
  ctx.shadowOffsetY = 0.7;
  ctx.fillStyle = "#ebe0be";
  ctx.beginPath();
  ctx.roundRect(-w / 2, -h / 2, w, h, 1.1);
  ctx.fill();
  ctx.restore();

  const stain = ctx.createRadialGradient(w * 0.22, h * 0.12, 0, w * 0.22, h * 0.12, w * 0.85);
  stain.addColorStop(0, "rgba(148,98,32,0.26)");
  stain.addColorStop(1, "rgba(148,98,32,0)");
  ctx.fillStyle = stain;
  ctx.beginPath();
  ctx.roundRect(-w / 2, -h / 2, w, h, 1.1);
  ctx.fill();

  const hasHeader = r() < 0.55;
  if (hasHeader) {
    ctx.fillStyle = r() < 0.6 ? "rgba(182,34,26,0.76)" : "rgba(26,72,142,0.76)";
    ctx.fillRect(-w / 2 + 1.0, -h / 2 + 0.9, w - 2.0, 1.5);
  }

  const barTop = hasHeader ? -h / 2 + 3.1 : -h / 2 + h * 0.11;
  const bh = hasHeader ? h * 0.44 : h * 0.53;
  ctx.fillStyle = "rgba(22,17,13,0.87)";
  let px = -w / 2 + w * 0.08;
  while (px < w / 2 - w * 0.08) {
    const bw = 0.28 + r() * 0.85;
    if (r() < 0.64) ctx.fillRect(px, barTop, bw, bh);
    px += bw + 0.24 + r() * 0.48;
  }

  const prefixes = ["VC-", "VHS-", "CAT-", ""];
  const code = prefixes[Math.floor(r() * 4) % 4] + (1000 + Math.floor(r() * 8999));
  ctx.font = "700 3.5px 'Oswald', sans-serif";
  ctx.fillStyle = "rgba(24,18,13,0.86)";
  ctx.textAlign = "center";
  ctx.textBaseline = "middle";
  ctx.fillText(code, 0, h * 0.34);

  if (r() < 0.72) {
    const cw = w * 0.19;
    const ch = h * 0.28;
    ctx.fillStyle = "rgba(15,10,6,0.37)";
    ctx.beginPath();
    ctx.moveTo(w / 2, h / 2);
    ctx.lineTo(w / 2 - cw, h / 2);
    ctx.lineTo(w / 2, h / 2 - ch);
    ctx.closePath();
    ctx.fill();

    ctx.fillStyle = "rgba(250,244,226,0.92)";
    ctx.beginPath();
    ctx.moveTo(w / 2 - cw, h / 2);
    ctx.lineTo(w / 2, h / 2 - ch);
    ctx.lineTo(w / 2 - cw * 0.82, h / 2 - ch * 0.82);
    ctx.closePath();
    ctx.fill();
  }
  ctx.restore();
}

function reservedSticker(ctx, cx, cy, w, h, rotRad) {
  ctx.save();
  ctx.translate(cx, cy);
  ctx.rotate(rotRad);

  ctx.fillStyle = "rgba(70,42,12,0.20)";
  ctx.beginPath();
  ctx.roundRect(-w / 2 - 0.5, -h / 2 - 0.4, w + 1, h + 1, 1.8);
  ctx.fill();

  ctx.save();
  ctx.shadowColor = "rgba(0,0,0,0.61)";
  ctx.shadowBlur = 2.2;
  ctx.shadowOffsetX = 0.2;
  ctx.shadowOffsetY = 0.8;
  ctx.fillStyle = "#f3d76b";
  ctx.beginPath();
  ctx.roundRect(-w / 2, -h / 2, w, h, 1.5);
  ctx.fill();
  ctx.restore();

  ctx.fillStyle = "#c4251c";
  ctx.fillRect(-w / 2 + 1.2, -h / 2 + 1.2, w - 2.4, h * 0.26 - 1.2);

  ctx.strokeStyle = "#a21b13";
  ctx.lineWidth = 0.65;
  ctx.beginPath();
  ctx.roundRect(-w / 2 + 1.1, -h / 2 + 1.1, w - 2.2, h - 2.2, 1.0);
  ctx.stroke();

  let sz = h * 0.46;
  ctx.font = `400 ${sz}px 'Anton', 'Oswald', sans-serif`;
  const tw = ctx.measureText("RESERVADA").width;
  if (tw > w - 4) {
    sz *= (w - 4) / tw;
    ctx.font = `400 ${sz}px 'Anton', 'Oswald', sans-serif`;
  }
  ctx.fillStyle = "#98150f";
  ctx.textAlign = "center";
  ctx.textBaseline = "middle";
  ctx.fillText("RESERVADA", 0, h * 0.14);
  ctx.restore();
}

function scotchTapeStrip(ctx, r, cx, cy, w, h, deg) {
  ctx.save();
  ctx.translate(cx, cy);
  ctx.rotate((deg * Math.PI) / 180);
  const hw = w * 0.5;
  const hh = h * 0.5;
  ctx.beginPath();
  ctx.moveTo(-hw, -hh);
  ctx.lineTo(hw, -hh);
  let y = -hh;
  while (y < hh) {
    const ny = Math.min(hh, y + 1.3);
    ctx.lineTo(hw - (0.4 + r() * 1.1), (y + ny) * 0.5);
    ctx.lineTo(hw, ny);
    y = ny;
  }
  ctx.lineTo(-hw, hh);
  y = hh;
  while (y > -hh) {
    const ny = Math.max(-hh, y - 1.3);
    ctx.lineTo(-hw + (0.4 + r() * 1.1), (y + ny) * 0.5);
    ctx.lineTo(-hw, ny);
    y = ny;
  }
  ctx.closePath();

  const g = ctx.createLinearGradient(-hw, -hh, hw, hh);
  g.addColorStop(0, "rgba(232,220,182,0.26)");
  g.addColorStop(0.34, "rgba(248,242,218,0.36)");
  g.addColorStop(0.68, "rgba(224,210,168,0.23)");
  g.addColorStop(1, "rgba(242,235,210,0.32)");
  ctx.fillStyle = g;
  ctx.fill();

  ctx.strokeStyle = "rgba(65,52,32,0.28)";
  ctx.lineWidth = 0.42;
  ctx.stroke();

  ctx.strokeStyle = "rgba(255,254,246,0.35)";
  ctx.lineWidth = 0.8;
  ctx.beginPath();
  ctx.moveTo(-hw * 0.7, -hh + 1.2);
  ctx.lineTo(hw * 0.7, -hh + 1.4);
  ctx.stroke();
  ctx.restore();
}

function colorDotSticker(ctx, r, st, cx, cy, rad) {
  const dotColors = ["#d93829", "#e8b923", "#2e8b57", "#2d6fb8", "#e67e22"];
  const col = dotColors[Math.floor(r() * dotColors.length) % dotColors.length];
  ctx.save();
  ctx.shadowColor = "rgba(0,0,0,0.57)";
  ctx.shadowBlur = 1.6;
  ctx.shadowOffsetX = 0.2;
  ctx.shadowOffsetY = 0.6;
  ctx.fillStyle = col;
  ctx.beginPath();
  ctx.arc(cx, cy, rad, 0, Math.PI * 2);
  ctx.fill();
  ctx.restore();

  ctx.strokeStyle = "rgba(255,248,232,0.45)";
  ctx.lineWidth = 0.45;
  ctx.beginPath();
  ctx.arc(cx, cy, rad - 0.25, 0, Math.PI * 2);
  ctx.stroke();

  if (r() < 0.62) {
    const code =
      st.ak === "horror" ? "18" :
      st.ak === "action" || st.ak === "thriller" ? "16" :
      st.ak === "comedy" || st.ak === "anim" ? "TP" :
      st.ak === "scifi" || st.ak === "retro80" ? "SF" :
      ["A", "B", "C", "N", "13"][Math.floor(r() * 5) % 5];
    ctx.font = `400 ${rad * 1.02}px 'Anton', 'Oswald', sans-serif`;
    ctx.fillStyle = col === "#e8b923" ? "#1f1710" : "#f7f1df";
    ctx.textAlign = "center";
    ctx.textBaseline = "middle";
    ctx.fillText(code, cx, cy);
  }
}

function ratingSticker(ctx, rating, cx, cy, W, rVals) {
  const rad = Math.min(11.5, W * 0.27);
  ctx.save();
  ctx.translate(cx, cy);
  ctx.rotate((rVals[16] - 0.5) * 0.22);

  // Classic yellow starburst/round videoclub rating sticker (matches Android screenshots!)
  ctx.save();
  ctx.shadowColor = "rgba(0,0,0,0.65)";
  ctx.shadowBlur = 2.6;
  ctx.shadowOffsetY = 0.9;
  ctx.fillStyle = "#f2c629";
  ctx.beginPath();
  if (rating >= 4.95) {
    ctx.arc(0, 0, rad, 0, Math.PI * 2);
  } else {
    ctx.roundRect(-rad * 1.15, -rad * 0.68, rad * 2.3, rad * 1.36, 2.2);
  }
  ctx.fill();
  ctx.restore();

  ctx.strokeStyle = "rgba(35,24,6,0.75)";
  ctx.lineWidth = 0.65;
  ctx.stroke();

  ctx.fillStyle = "#1a1306";
  ctx.font = `800 ${rad * 0.74}px 'Inter', sans-serif`;
  ctx.textAlign = "center";
  ctx.textBaseline = "middle";
  ctx.fillText(rating >= 4.95 ? "★ 5" : `★ ${rating.toFixed(1)}`, 0, 0.4);
  ctx.restore();
}

function drawUniqueVideoclubProps(ctx, f, st, W, H, r, rVals, condition, isSpine, showStickers) {
  if (isSpine) {
    if (f.pending) {
      const sy = rVals[13] < 0.65 ? 222 : 54;
      if (rVals[32] < 0.5) {
        verticalBarcodeSticker(ctx, r, W * 0.44, sy - 6, Math.min(19, W * 0.48), 42, (rVals[15] - 0.5) * 0.08);
      }
      reservedSticker(ctx, W * 0.54 + (rVals[12] - 0.5) * 2.5, sy + 2, W - 5, Math.min(16.5, W * 0.37), (rVals[15] - 0.5) * 0.12);
    } else {
      const propRoll = rVals[11];
      if (propRoll < 0.22) {
        const sy = rVals[13] < 0.7 ? 224 : 56;
        verticalBarcodeSticker(ctx, r, W * 0.5 + (rVals[12] - 0.5) * 3.5, sy, Math.min(19.5, W * 0.5), 40 + rVals[14] * 8, (rVals[15] - 0.5) * 0.1);
      } else if (propRoll < 0.36) {
        const sy = rVals[13] < 0.65 ? 232 : 53;
        rentalSticker(ctx, r, W * 0.5 + (rVals[12] - 0.5) * 3.5, sy, W - 7, Math.min(15, W * 0.35), (rVals[15] - 0.5) * 0.12);
      } else if (propRoll < 0.46) {
        const sy = rVals[13] < 0.55 ? 244 : 48;
        colorDotSticker(ctx, r, st, W * 0.5 + (rVals[12] - 0.5) * 5, sy, 6.2 + rVals[14] * 1.6);
      }
    }

    if (condition > 0.34 && rVals[33] < 0.22) {
      const tapeY = rVals[34] < 0.35 ? 18 + rVals[35] * 26 : rVals[34] < 0.7 ? 150 + rVals[35] * 48 : 240 + rVals[35] * 30;
      scotchTapeStrip(ctx, r, W * 0.5, tapeY, W + 4, 11 + rVals[37] * 5, (rVals[36] - 0.5) * 14);
    }

    if (showStickers && !f.pending && f.rating >= 4.5) {
      const sy = rVals[17] < 0.5 ? 46 : 232;
      ratingSticker(ctx, f.rating, W * 0.5, sy, W, rVals);
    }
  } else {
    if (f.pending) {
      reservedSticker(ctx, 46 + rVals[12] * 26, 26, 64, 22, (rVals[13] - 0.5) * 0.2);
    } else if (rVals[11] < 0.38) {
      rentalSticker(ctx, r, 32 + rVals[12] * 20, 22, 38, 16.5, (rVals[13] - 0.5) * 0.16);
    }
    if (condition > 0.55 && rVals[33] < 0.16) {
      scotchTapeStrip(ctx, r, 10, 48 + rVals[35] * 180, 28, 12, -4 + rVals[36] * 8);
    }
  }
}

function applyOrganicPaperboardAging(ctx, W, H, r, seedF, condition, isSpine, dk) {
  ctx.save();
  ctx.globalCompositeOperation = "multiply";
  const stainCount = condition < 0.35 ? 1 : 2;
  for (let i = 0; i < stainCount; i++) {
    const sx = r() * W;
    const sy = r() * H;
    const rad = Math.max(W, H) * (0.14 + r() * 0.2);
    const a = (0.04 + r() * 0.08) * (0.45 + condition * 0.55);
    const g = ctx.createRadialGradient(sx, sy, 0, sx, sy, rad);
    g.addColorStop(0, mulWhiteCss(115, 78, 34, a));
    g.addColorStop(0.58, mulWhiteCss(115, 78, 34, a * 0.36));
    g.addColorStop(1, "#ffffff");
    ctx.fillStyle = g;
    ctx.fillRect(0, 0, W, H);
  }
  ctx.restore();

  if (condition > 0.28) {
    const creaseCount = Math.min(4, 1 + Math.floor(condition * (isSpine ? 2.8 : 3.5)));
    for (let i = 0; i < creaseCount; i++) {
      const fromLeft = r() < (isSpine ? 0.5 : 0.78);
      const nearCorner = r() < 0.58;
      let cx = fromLeft ? 0.5 : W - 0.5;
      let cy = nearCorner ? (r() < 0.45 ? 6 + r() * 24 : H - (8 + r() * 34)) : 42 + r() * (H - 84);
      const reach = (isSpine ? W * (0.14 + r() * 0.38) : 7 + r() * Math.min(26, W * 0.18)) * (0.6 + condition * 0.5);
      const dirX = fromLeft ? 1 : -1;
      let slopeY = (r() - 0.5) * (nearCorner ? 0.85 : 0.35);
      const steps = 10;
      const stepLen = reach / steps;

      const pts = [[cx, cy]];
      for (let s = 1; s <= steps; s++) {
        const jitter = (fbm(s * 0.9 + seedF + i * 7, cy * 0.12, 2) - 0.46) * 0.85;
        cx += dirX * stepLen;
        cy += slopeY * stepLen + jitter;
        slopeY *= 0.88;
        pts.push([cx, cy]);
      }

      const alphaScale = 0.35 + condition * 0.6;
      ctx.save();
      ctx.lineCap = "round";
      ctx.lineWidth = 0.34;
      ctx.strokeStyle = `rgba(14,10,6,${Math.min(0.36, 0.27 * alphaScale).toFixed(3)})`;
      ctx.beginPath();
      pts.forEach(([px, py], idx) => (idx === 0 ? ctx.moveTo(px, py) : ctx.lineTo(px, py)));
      ctx.stroke();

      ctx.translate(0, 0.36);
      ctx.lineWidth = 0.28;
      ctx.strokeStyle = `rgba(240,232,214,${Math.min(0.58, (dk ? 0.49 : 0.3) * alphaScale).toFixed(3)})`;
      ctx.stroke();
      ctx.restore();
    }
  }
}

/* ---------- Per-Pixel Physical Slipcase Finish (Exact 3x Kotlin port) ---------- */

function finalizePhysicalSlipcaseCanvas(canvas, S, seedF, condition, isSpine, hasBottomThumbNotch) {
  const w = canvas.width;
  const h = canvas.height;
  const ctx = canvas.getContext("2d", { willReadFrequently: true });
  const imgData = ctx.getImageData(0, 0, w, h);
  const d = imgData.data;
  const table = getNoiseTable();
  const ox = Math.floor(seedF * 13) & 255;
  const oy = Math.floor(seedF * 29) & 255;
  const scaleRatio = S / 3;

  const baseCorner = ((isSpine ? 2.8 : 3.2) + condition * 2.6) * scaleRatio;
  const rTL = baseCorner * (0.85 + 0.3 * nh(11, seedF | 0));
  const rTR = baseCorner * (0.85 + 0.3 * nh(23, seedF | 0));
  const rBL = baseCorner * (0.9 + 0.35 * nh(37, seedF | 0));
  const rBR = baseCorner * (0.9 + 0.35 * nh(53, seedF | 0));

  const notchCenterX = w * 0.5;
  const notchCenterY = h + w * 0.14;
  const notchRadius = w * 0.3;

  for (let py = 0; py < h; py++) {
    const yLog = py / S;
    const bowL = Math.max(0, fbm(0.7 + seedF, yLog * 0.036 + seedF, 3) - 0.38) * (0.35 + condition * 0.75) * scaleRatio;
    const bowR = Math.max(0, fbm(9.3 + seedF, yLog * 0.036 + seedF * 1.7, 3) - 0.38) * (0.35 + condition * 0.75) * scaleRatio;

    const rowNoiseA = ((py + oy) & 255) << 8;
    const rowNoiseB = (((py >> 1) + oy) & 255) << 8;

    for (let pxIdx = 0; pxIdx < w; pxIdx++) {
      const idx = (py * w + pxIdx) * 4;
      const effLeft = bowL;
      const effRight = w - 1 - bowR;
      const effTop = 0;
      const effBot = h - 1;

      const cornerR =
        pxIdx < w * 0.5 && py < h * 0.5 ? rTL :
        pxIdx >= w * 0.5 && py < h * 0.5 ? rTR :
        pxIdx < w * 0.5 ? rBL : rBR;

      const innerLeft = effLeft + cornerR;
      const innerRight = effRight - cornerR;
      const innerTop = effTop + cornerR;
      const innerBot = effBot - cornerR;

      const dxCorner = pxIdx < innerLeft ? innerLeft - pxIdx : pxIdx > innerRight ? pxIdx - innerRight : 0;
      const dyCorner = py < innerTop ? innerTop - py : py > innerBot ? py - innerBot : 0;
      const signedOut =
        dxCorner > 0 && dyCorner > 0
          ? Math.hypot(dxCorner, dyCorner) - cornerR
          : Math.max(effLeft - pxIdx, pxIdx - effRight, effTop - py, py - effBot);

      if (signedOut >= 0.65) {
        d[idx + 3] = 0;
        continue;
      }
      const edgeAlpha = signedOut > -0.55 ? Math.max(0, Math.min(1, 1 - (signedOut + 0.55) / 1.2)) : 1;

      // Die-cut bottom thumb-notch revealing dark ABS cassette shell
      if (isSpine && hasBottomThumbNotch && py > h - notchRadius * 0.85) {
        const nDist = Math.hypot(pxIdx - notchCenterX, py - notchCenterY);
        if (nDist < notchRadius - 1.1) {
          const plasticTex = (table[rowNoiseA | ((pxIdx + ox) & 255)] - 128) * 0.035;
          const rimShadow = Math.max(0, Math.min(1, (notchRadius - nDist) / 5.5));
          const basePl = Math.max(6, Math.min(32, Math.round(10 + rimShadow * 16 + plasticTex)));
          const seamBoost = Math.abs(py - (h - 5.5 * scaleRatio)) < 0.9 * scaleRatio ? 8 : 0;
          d[idx] = Math.min(40, basePl + seamBoost);
          d[idx + 1] = Math.min(40, basePl + seamBoost);
          d[idx + 2] = Math.min(44, basePl + 2 + seamBoost);
          d[idx + 3] = Math.round(edgeAlpha * 255);
          continue;
        } else if (nDist < notchRadius + 1.35) {
          const rimT = Math.max(0, Math.min(1, 1 - Math.abs(nDist - notchRadius) / 1.35));
          const mix = rimT * 0.88;
          d[idx] = Math.round(d[idx] * (1 - mix) + 216 * mix);
          d[idx + 1] = Math.round(d[idx + 1] * (1 - mix) + 204 * mix);
          d[idx + 2] = Math.round(d[idx + 2] * (1 - mix) + 182 * mix);
          d[idx + 3] = Math.round(edgeAlpha * 255);
          continue;
        }
      }

      let cr = d[idx];
      let cg = d[idx + 1];
      let cb = d[idx + 2];

      // Anisotropic fractal cardboard delamination (zero geometric triangles!)
      const xLog = pxIdx / S;
      const dLeft = Math.max(0, pxIdx - effLeft) / S;
      const dRight = Math.max(0, effRight - pxIdx) / S;
      const dTop = Math.max(0, py - effTop) / S;
      const dBot = Math.max(0, effBot - py) / S;
      const dSide = isSpine ? Math.min(dLeft, dRight) : Math.min(dLeft * 0.78, dRight * 1.15, dTop, dBot);

      const fCluster = fbm(xLog * 0.08 + seedF, yLog * 0.035 + seedF * 0.7, 3);
      const fPeel = fbm(xLog * 0.38 + seedF * 1.9, yLog * 0.14 + seedF * 1.3, 4);
      const fFiber = vnz(xLog * 2.1 + seedF * 3.1, yLog * 0.95);

      const localizedSpot = Math.pow(Math.max(0, fCluster - 0.52) * 2.8, 1.4) * condition;
      const dynamicRidgeW = 0.3 + condition * 0.45 + localizedSpot * 1.45;
      const ridgeBand = Math.max(0, Math.min(1, 1 - dSide / dynamicRidgeW));
      const topBotBand = Math.max(
        Math.max(0, Math.min(1, 1 - dTop / (0.32 + condition * 0.55 + localizedSpot * 0.6))),
        Math.max(0, Math.min(1, 1 - dBot / (0.45 + condition * 0.75 + localizedSpot * 0.8))) * 1.15
      );
      const cornerDistLog = Math.min(
        Math.hypot(dLeft, dTop),
        Math.hypot(dRight, dTop),
        Math.hypot(dLeft, dBot),
        Math.hypot(dRight, dBot)
      );
      const cornerBand = Math.max(0, Math.min(1, 1 - cornerDistLog / (1.0 + condition * 1.85)));

      const edgeProx = Math.max(ridgeBand, topBotBand, cornerBand * 1.25);
      const organicSignal = edgeProx * (0.3 + fPeel * 0.82 + fFiber * 0.34);
      const threshold = 0.54 - condition * 0.16;
      const wearAmount = Math.max(0, Math.min(1, (organicSignal - threshold) * 5.2));

      if (wearAmount > 0.01) {
        const deepKraft = Math.max(0, Math.min(0.82, (wearAmount * fPeel - 0.42) * 2.6 + cornerBand * 0.35));
        const fib = (fFiber - 0.5) * 28;
        const paperR = Math.max(118, Math.min(246, 232 * (1 - deepKraft) + 154 * deepKraft + fib));
        const paperG = Math.max(108, Math.min(240, 224 * (1 - deepKraft) + 141 * deepKraft + fib * 0.94));
        const paperB = Math.max(92, Math.min(224, 206 * (1 - deepKraft) + 120 * deepKraft + fib * 0.86));
        const blend = Math.min(0.97, wearAmount * 0.95);
        cr = cr * (1 - blend) + paperR * blend;
        cg = cg * (1 - blend) + paperG * blend;
        cb = cb * (1 - blend) + paperB * blend;
      }

      // Pressed paperboard pulp micro-texture + satin laminate sheen
      const pulpS = table[rowNoiseB | (((pxIdx >> 1) + ox) & 255)];
      const printS = table[rowNoiseA | ((pxIdx + ox) & 255)];
      const fiberRoughness = 0.042 + wearAmount * 0.075;
      const paperDelta = ((pulpS - 128) * 0.68 + (printS - 128) * 0.32) * fiberRoughness;
      const intactMask = Math.max(0, Math.min(1, 1 - wearAmount * 1.8));
      let sheenWave = 0;
      if (intactMask > 0.05) {
        const sw = Math.sin(xLog * 0.11 + yLog * 0.028 + seedF * 0.2) * 0.5 + 0.5;
        sheenWave = Math.pow(sw, 3.6) * 6.5 * intactMask;
      }

      d[idx] = Math.max(0, Math.min(255, Math.round(cr + paperDelta + sheenWave)));
      d[idx + 1] = Math.max(0, Math.min(255, Math.round(cg + paperDelta + sheenWave * 0.97)));
      d[idx + 2] = Math.max(0, Math.min(255, Math.round(cb + paperDelta + sheenWave * 0.93)));
      d[idx + 3] = Math.round(edgeAlpha * 255);
    }
  }
  ctx.putImageData(imgData, 0, 0);
}

/* ---------- Style Computation (exact Android parity) ---------- */

async function computeStyle(f, loadLogo = true) {
  const r = makeRng(hashStr(`${f.id}:${f.seed ?? 0}`));
  const rVals = Array.from({ length: 48 }, () => r());

  const posterUrl = f.posterPath ? tmdbPosterUrl(f.posterPath, "w342") : f.poster || null;
  const logoUrl = loadLogo && f.logoPath ? tmdbPosterUrl(f.logoPath, "w500") : null;
  const [img, logo] = await Promise.all([loadCorsImage(posterUrl), loadCorsImage(logoUrl)]);

  const ak = archKey(f, rVals);
  const ar = VHS_ARCH[ak] || VHS_ARCH.drama;
  const fi =
    typeof f.font === "number" && f.font >= 0 && f.font < VHS_FONTS.length
      ? f.font
      : ar.fonts[Math.floor(rVals[0] * ar.fonts.length) % ar.fonts.length];
  const fontSpec = VHS_FONTS[fi];

  const { avg, acc } = img ? extractPalette(img) : { avg: [70, 55, 45], acc: [170, 40, 30] };
  const lum = lumRgb(avg);
  const hsl = rgb2hsl(acc);

  let rawSch;
  if (typeof f.scheme === "number" && f.scheme >= 0 && f.scheme <= 3) {
    rawSch = f.scheme;
  } else if (img) {
    const pool = lum < 0.35 ? [0, 0, 3, 3, 1] : [0, 1, 1, 3, 2];
    rawSch = pool[Math.floor(rVals[1] * 5) % 5];
  } else {
    const pool = [0, 0, 1];
    rawSch = pool[Math.floor(rVals[1] * 3) % 3];
  }
  const sch = !img && rawSch === 3 ? 0 : rawSch;

  const cream = hexToRgb("#f1e2bd");
  const red = hexToRgb("#cf3027");
  const ink = hexToRgb("#1b1410");
  const pair = ar.pairs[Math.floor(rVals[3] * ar.pairs.length) % ar.pairs.length];

  let baseRgb, titleRgb, dk;
  if (sch === 1) {
    const l = hsl[0] > 40 && hsl[0] < 70 ? 52 : 28 + rVals[2] * 12;
    const s = Math.max(38, Math.min(78, hsl[1] * 100));
    baseRgb = hslToRgb(hsl[0], s / 100, l / 100);
    dk = l < 45;
    titleRgb = dk ? cream : rVals[5] < 0.5 ? hexToRgb("#8f1b14") : ink;
  } else if (sch === 2) {
    baseRgb = hexToRgb("#e4d5ac");
    dk = false;
    const p1 = hexToRgb(pair[1]);
    titleRgb = lumRgb(p1) < 0.45 ? p1 : rVals[5] < 0.5 ? red : ink;
  } else {
    let b = hexToRgb(pair[0]);
    if (sch === 3 && lumRgb(b) > 0.45) b = hexToRgb("#16120f");
    const bl = lumRgb(b);
    b = mixRgb(b, acc, bl < 0.45 ? 0.1 : 0.06);
    baseRgb = b;
    dk = lumRgb(b) < 0.45;
    titleRgb = hexToRgb(pair[1]);
    const tl = lumRgb(titleRgb);
    if (dk && tl < 0.4) titleRgb = cream;
    if (!dk && tl > 0.6) titleRgb = ink;
  }

  const effPool = (!dk ? ar.eff.filter((e) => e !== "chromatic") : ar.eff);
  const finalEffPool = effPool.length ? effPool : ["plain"];
  const eff = finalEffPool[Math.floor(rVals[4] * finalEffPool.length) % finalEffPool.length];

  return { rVals, r, img, logo, fontSpec, fontIdx: fi, avg, acc, lum, sch, baseRgb, titleRgb, dk, eff, track: ar.track, ak };
}

/* ---------- Public Spine & Front Renderers (with instant memory cache) ---------- */

const spineCanvasCache = new Map();
const MAX_SPINE_CACHE = 400;

function spineCacheKey(f, showStickers) {
  return [
    f.id,
    f.title,
    f.year || "",
    f.director || "",
    f.rating || 0,
    f.pending ? 1 : 0,
    f.posterPath || "",
    f.logoPath || "",
    f.arch || "",
    f.font ?? "",
    f.scheme ?? "",
    f.seed ?? "",
    f.v || 0,
    showStickers ? 1 : 0,
  ].join("|");
}

async function ensureFontsLoaded(fontSpec) {
  if (!document.fonts || !document.fonts.load) return;
  const tasks = [
    document.fonts.load(`${fontSpec.weight} 48px "${fontSpec.name}"`),
    document.fonts.load(`700 14px "Oswald"`),
    document.fonts.load(`400 18px "Anton"`),
  ];
  await Promise.race([
    Promise.allSettled(tasks),
    new Promise((res) => setTimeout(res, 1500)),
  ]);
}

export async function renderVhsSpineToCanvas(canvas, f, options = {}) {
  const { showStickers = true } = options;
  const S = 3;
  const W = spineLogicalWidth(f);
  const H = 300;
  const targetW = Math.round(W * S);
  const targetH = Math.round(H * S);

  const cacheKey = spineCacheKey(f, showStickers);
  const cached = spineCanvasCache.get(cacheKey);
  if (cached) {
    if (canvas.width !== targetW || canvas.height !== targetH) {
      canvas.width = targetW;
      canvas.height = targetH;
    }
    const dstCtx = canvas.getContext("2d");
    dstCtx.setTransform(1, 0, 0, 1, 0, 0);
    dstCtx.clearRect(0, 0, targetW, targetH);
    dstCtx.drawImage(cached, 0, 0);
    return;
  }

  const off = document.createElement("canvas");
  off.width = targetW;
  off.height = targetH;
  const ctx = off.getContext("2d", { willReadFrequently: true });
  ctx.setTransform(S, 0, 0, S, 0, 0);
  ctx.clearRect(0, 0, W, H);

  const st = await computeStyle(f, true);
  await ensureFontsLoaded(st.fontSpec);
  const { rVals, r, img, logo, dk, eff } = st;

  ctx.fillStyle = rgbStr(st.baseRgb);
  ctx.fillRect(0, 0, W, H);

  drawSpineBackgroundFlair(ctx, st, W, H, rVals);

  const fx = typeof f.fx === "number" ? f.fx : 0.5;
  const fy = typeof f.fy === "number" ? f.fy : 0.35;

  if (img && st.sch === 3) {
    const zones = [[0, 300], [0, 210], [90, 300], [30, 270]];
    const [ya, yb] = zones[Math.floor(rVals[5] * 4) % 4];
    const layer = document.createElement("canvas");
    layer.width = targetW;
    layer.height = targetH;
    const lx = layer.getContext("2d");
    lx.setTransform(S, 0, 0, S, 0, 0);
    cropDraw(lx, img, 0, ya, W, yb - ya, fx, fy, 1 + rVals[6] * 0.9);
    lx.globalCompositeOperation = "destination-in";
    const mg = lx.createLinearGradient(0, ya, 0, yb);
    mg.addColorStop(0, ya > 0 ? "rgba(0,0,0,0)" : "rgba(0,0,0,1)");
    mg.addColorStop(ya > 0 ? 0.2 : 0, "rgba(0,0,0,1)");
    mg.addColorStop(yb < H ? 0.8 : 1, "rgba(0,0,0,1)");
    mg.addColorStop(1, yb < H ? "rgba(0,0,0,0)" : "rgba(0,0,0,1)");
    lx.fillStyle = mg;
    lx.fillRect(0, 0, W, H);
    lx.globalCompositeOperation = "source-atop";
    lx.fillStyle = "rgba(0,0,0,0.38)";
    lx.fillRect(0, 0, W, H);
    ctx.drawImage(layer, 0, 0, W, H);
  }

  // Title / TMDB Logo Layer
  const zoneTop = 58;
  const zoneBot = 236;
  const len = zoneBot - zoneTop;
  const thick = W - 8;
  const titleLayer = document.createElement("canvas");
  titleLayer.width = targetW;
  titleLayer.height = targetH;
  const tx = titleLayer.getContext("2d");
  tx.setTransform(S, 0, 0, S, 0, 0);

  function paintTitle(dx, dy, colCss, lighter = false) {
    tx.save();
    tx.translate(W / 2 + dx + (rVals[10] - 0.5) * 1.5, (zoneTop + zoneBot) / 2 + dy);
    tx.rotate(Math.PI / 2);
    if (lighter) tx.globalCompositeOperation = "lighter";

    if (logo && logo.width > 0 && logo.height > 0) {
      const ar = logo.width / logo.height;
      let lw = len;
      let lh = lw / ar;
      if (lh > thick) {
        lh = thick;
        lw = lh * ar;
      }
      const lc = document.createElement("canvas");
      lc.width = Math.max(1, Math.round(lw * S));
      lc.height = Math.max(1, Math.round(lh * S));
      const lctx = lc.getContext("2d");
      lctx.drawImage(logo, 0, 0, lc.width, lc.height);
      lctx.globalCompositeOperation = "source-in";
      lctx.fillStyle = colCss;
      lctx.fillRect(0, 0, lc.width, lc.height);
      tx.drawImage(lc, -lw / 2, -lh / 2, lw, lh);
    } else if (f.title) {
      const txt = f.title.toUpperCase();
      const tr = st.track;
      tx.fillStyle = colCss;
      tx.font = fontCss(st.fontSpec, 100);
      const measureTracked = (t) => {
        if (!t) return 0;
        if (tr <= 0.025) return tx.measureText(t).width;
        let sum = 0;
        for (const ch of t) sum += tx.measureText(ch).width;
        return sum + tr * 100 * (t.length - 1);
      };
      const w1 = Math.max(1, measureTracked(txt));
      const s1 = Math.min(thick * 1.15, (len / w1) * 100);
      let lines = [txt];
      let sz = s1;
      const words = txt.split(/\s+/).filter(Boolean);
      if (words.length > 1 && s1 < thick * 0.62) {
        let bi = 1;
        let bd = Infinity;
        for (let i = 1; i < words.length; i++) {
          const a = words.slice(0, i).join(" ");
          const b = words.slice(i).join(" ");
          const m = Math.max(measureTracked(a), measureTracked(b));
          if (m < bd) {
            bd = m;
            bi = i;
          }
        }
        const s2 = Math.min(thick * 0.5, (len / Math.max(1, bd)) * 100);
        if (s2 > s1 * 1.05) {
          sz = s2;
          lines = [words.slice(0, bi).join(" "), words.slice(bi).join(" ")];
        }
      }
      tx.font = fontCss(st.fontSpec, sz);
      tx.textBaseline = "middle";
      lines.forEach((line, idx) => {
        const yy = (idx - (lines.length - 1) / 2) * sz * 0.98;
        if (tr > 0.025) {
          const chars = Array.from(line);
          const widths = chars.map((ch) => tx.measureText(ch).width);
          const tot = widths.reduce((a, b) => a + b, 0) + tr * sz * Math.max(0, chars.length - 1);
          let px = -tot / 2;
          tx.textAlign = "left";
          chars.forEach((ch, k) => {
            tx.fillText(ch, px, yy);
            px += widths[k] + tr * sz;
          });
        } else {
          tx.textAlign = "center";
          tx.fillText(line, 0, yy);
        }
      });
    }
    tx.restore();
  }

  const titleColCss = rgbStr(st.titleRgb);
  if (eff === "chromatic") {
    paintTitle(-1.1, 0, "#ff2a1a");
    paintTitle(1.1, 0, "#2a6bff", true);
    paintTitle(0, 0, titleColCss);
  } else if (eff === "shadow") {
    paintTitle(0.9, 0.9, dk ? "rgba(0,0,0,0.75)" : "rgba(60,30,10,0.35)");
    paintTitle(0, 0, titleColCss);
  } else {
    paintTitle(0, 0, titleColCss);
  }

  const wearSeed = rVals[18] * 9000 + 17;
  const conditionLevel = computeConditionLevel(rVals);

  // Organic FBM ink abrasion on title layer
  const inkIntensity = conditionLevel * (eff === "cracked" ? 1.35 : 0.85);
  if (inkIntensity > 0.08) {
    tx.save();
    tx.globalCompositeOperation = "destination-out";
    tx.lineCap = "round";
    const count = Math.max(30, Math.min(200, Math.floor(45 + inkIntensity * 120)));
    for (let i = 0; i < count; i++) {
      const u = nh(i * 17 + 5, wearSeed | 0);
      const v = nh(i * 31 + 11, (wearSeed | 0) + 7);
      const px = i % 3 === 0 ? (u < 0.5 ? u * 2 * (W * 0.24) : W - (u - 0.5) * 2 * (W * 0.24)) : u * W;
      const py = 56 + v * (H - 110);
      const n = fbm(px * 0.09 + wearSeed, py * 0.045 + wearSeed * 0.3, 3);
      const thresh = Math.max(0.42, Math.min(0.72, 0.64 - inkIntensity * 0.16));
      if (n > thresh) {
        const str = Math.min(1, (n - thresh) / (1 - thresh));
        tx.strokeStyle = `rgba(0,0,0,${(str * 0.76).toFixed(2)})`;
        tx.lineWidth = 0.22 + str * 0.55;
        const ang = fbm(px * 0.05, py * 0.05 + 9, 2) * Math.PI;
        const l = 0.45 + str * 2.1;
        tx.beginPath();
        tx.moveTo(px - Math.cos(ang) * l * 0.5, py - Math.sin(ang) * l * 0.5);
        tx.lineTo(px + Math.cos(ang) * l * 0.5, py + Math.sin(ang) * l * 0.5);
        tx.stroke();
      }
    }
    tx.restore();
  }

  ctx.save();
  if (eff === "chromatic") {
    ctx.shadowColor = "rgba(255,200,140,0.8)";
    ctx.shadowBlur = 5;
  }
  ctx.drawImage(titleLayer, 0, 0, W, H);
  ctx.restore();

  // 4 Distinct VHS Publisher Layouts (exact Kotlin match)
  const inkRgb = hexToRgb(dk ? "#e9d9b3" : "#2a1a10");
  const layoutStyle = Math.floor(rVals[31] * 4) % 4;
  const yearText = f.year ? String(f.year) : "";
  const cast = Array.isArray(f.cast) ? f.cast : [];

  if (layoutStyle === 0) {
    cast.slice(0, 3).forEach((name, i) => {
      const surname = String(name).trim().toUpperCase().split(/\s+/).pop() || "";
      tinyText(ctx, surname, W / 2, 15 + i * 7.6, W - 9, 6.2, inkRgb, 0.86);
    });
    vhsLogo(ctx, W / 2, 267, Math.min(24, W - 12), 12, inkRgb);
  } else if (layoutStyle === 1) {
    tinyText(ctx, rVals[28] < 0.5 ? "HI-FI STEREO" : "COLOR · PAL", W / 2, 13, W - 8, 4.6, inkRgb, 0.72);
    cast.slice(0, 2).forEach((name, i) => {
      const surname = String(name).trim().toUpperCase().split(/\s+/).pop() || "";
      tinyText(ctx, surname, W / 2, 24 + i * 8, W - 9, 6.0, inkRgb, 0.84);
    });
    if (f.director) {
      tinyText(ctx, "A FILM BY", W / 2, 245, W - 8, 4.0, inkRgb, 0.62);
      split2(f.director).forEach((line, j) => {
        tinyText(ctx, line, W / 2, 251.5 + j * 6.5, W - 9, 5.8, inkRgb, 0.84);
      });
    }
    vhsLogo(ctx, W / 2, 268, Math.min(23, W - 12), 11, inkRgb);
  } else if (layoutStyle === 2) {
    vhsLogo(ctx, W / 2, 14, Math.min(24, W - 12), 11.5, inkRgb);
    if (yearText) tinyText(ctx, yearText, W / 2, 32, W - 8, 5.6, inkRgb, 0.74);
    cast.slice(0, 2).forEach((name, i) => {
      const surname = String(name).trim().toUpperCase().split(/\s+/).pop() || "";
      tinyText(ctx, surname, W / 2, 252 + i * 7.5, W - 9, 5.8, inkRgb, 0.8);
    });
    tinyText(ctx, `V-${100 + (hashStr(f.id) % 899)}`, W / 2, 275, W - 8, 4.8, inkRgb, 0.58);
  } else {
    const topCast = cast.slice(0, 2);
    topCast.forEach((name, i) => {
      const y0 = topCast.length === 1 ? 21 : 12 + i * 21;
      split2(name).forEach((line, j) => tinyText(ctx, line, W / 2, y0 + j * 6.8, W - 9, 6.0, inkRgb, 0.82));
    });
    let by = 247;
    if (f.director) {
      split2(f.director).forEach((line, j) => tinyText(ctx, line, W / 2, by + j * 6.8, W - 9, 6.0, inkRgb, 0.84));
      by += 17;
    }
    vhsLogo(ctx, W / 2, by + 2, Math.min(23, W - 12), 11, inkRgb);
    if (yearText) tinyText(ctx, yearText, W / 2, Math.min(by + 18, 286), W - 8, 5.4, inkRgb, 0.72);
  }

  drawSpineCardboardBevel(ctx, W, H, dk);
  applyOrganicPaperboardAging(ctx, W, H, r, wearSeed, conditionLevel, true, dk);
  drawUniqueVideoclubProps(ctx, f, st, W, H, r, rVals, conditionLevel, true, showStickers);

  const hasThumbNotch = rVals[29] < 0.82;
  finalizePhysicalSlipcaseCanvas(off, S, wearSeed, conditionLevel, true, hasThumbNotch);

  if (spineCanvasCache.size >= MAX_SPINE_CACHE) {
    const firstKey = spineCanvasCache.keys().next().value;
    if (firstKey !== undefined) spineCanvasCache.delete(firstKey);
  }
  spineCanvasCache.set(cacheKey, off);

  if (canvas.width !== targetW || canvas.height !== targetH) {
    canvas.width = targetW;
    canvas.height = targetH;
  }
  const dstCtx = canvas.getContext("2d");
  dstCtx.setTransform(1, 0, 0, 1, 0, 0);
  dstCtx.clearRect(0, 0, targetW, targetH);
  dstCtx.drawImage(off, 0, 0);
}

export async function renderVhsFrontToCanvas(canvas, f) {
  const S = 3;
  const FW = 164;
  const FH = 300;
  canvas.width = Math.round(FW * S);
  canvas.height = Math.round(FH * S);
  const ctx = canvas.getContext("2d", { willReadFrequently: true });
  ctx.setTransform(S, 0, 0, S, 0, 0);
  ctx.clearRect(0, 0, FW, FH);

  const st = await computeStyle(f, false);
  await ensureFontsLoaded(st.fontSpec);
  const { rVals, r, img, dk } = st;

  ctx.fillStyle = rgbStr(st.baseRgb);
  ctx.fillRect(0, 0, FW, FH);

  if (img) {
    cropDraw(ctx, img, 0, 0, FW, FH, typeof f.fx === "number" ? f.fx : 0.5, 0.5, 1);
  } else {
    drawSpineBackgroundFlair(ctx, st, FW, FH, rVals);
    ctx.fillStyle = rgbStr(st.titleRgb);
    ctx.font = fontCss(st.fontSpec, 30);
    const up = (f.title || "").toUpperCase();
    const mw = ctx.measureText(up).width;
    if (mw > FW - 16) ctx.font = fontCss(st.fontSpec, (30 * (FW - 16)) / mw);
    ctx.textAlign = "center";
    ctx.textBaseline = "middle";
    ctx.fillText(up, FW / 2, FH * 0.55);
  }

  // Bottom cinema gradient + title + VHS logo (exact Android front cover!)
  const bg = ctx.createLinearGradient(0, FH - 48, 0, FH);
  bg.addColorStop(0, "rgba(8,6,5,0)");
  bg.addColorStop(0.38, "rgba(8,6,5,0.80)");
  bg.addColorStop(1, "rgba(6,5,4,0.93)");
  ctx.fillStyle = bg;
  ctx.fillRect(0, FH - 48, FW, 48);

  const upTitle = (f.title || "").toUpperCase();
  let tSize = 17;
  ctx.font = fontCss(st.fontSpec, tSize);
  const wTitle = ctx.measureText(upTitle).width;
  if (wTitle > FW - 60) {
    tSize = (17 * (FW - 60)) / wTitle;
    ctx.font = fontCss(st.fontSpec, tSize);
  }
  ctx.fillStyle = "#f1e2bd";
  ctx.textAlign = "left";
  ctx.textBaseline = "middle";
  ctx.fillText(upTitle, 9, FH - 14);

  vhsLogo(ctx, FW - 24, FH - 24, 30, 13, hexToRgb("#f1e2bd"));

  // Left fold crease bevel + satin sheen
  const fb = ctx.createLinearGradient(0, 0, 9, 0);
  fb.addColorStop(0, "rgba(0,0,0,0.47)");
  fb.addColorStop(0.28, "rgba(255,248,232,0.18)");
  fb.addColorStop(0.56, "rgba(0,0,0,0.12)");
  fb.addColorStop(1, "rgba(0,0,0,0)");
  ctx.fillStyle = fb;
  ctx.fillRect(0, 0, 9, FH);

  const sh = ctx.createLinearGradient(0, 0, FW, FH);
  sh.addColorStop(0, "rgba(255,252,244,0.09)");
  sh.addColorStop(0.35, "rgba(0,0,0,0)");
  sh.addColorStop(0.62, "rgba(255,250,240,0.05)");
  sh.addColorStop(1, "rgba(0,0,0,0.14)");
  ctx.fillStyle = sh;
  ctx.fillRect(0, 0, FW, FH);

  const wearSeed = rVals[18] * 9000 + 17;
  const conditionLevel = computeConditionLevel(rVals);

  applyOrganicPaperboardAging(ctx, FW, FH, r, wearSeed + 31.7, conditionLevel, false, dk);
  drawUniqueVideoclubProps(ctx, f, st, FW, FH, r, rVals, conditionLevel, false, false);
  finalizePhysicalSlipcaseCanvas(canvas, S, wearSeed + 31.7, conditionLevel, false, false);
}
