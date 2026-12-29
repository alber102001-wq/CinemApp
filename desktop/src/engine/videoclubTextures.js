/* ============================================================================
 * 1:1 Port of Android VhsArtEngine.kt (WOOD_VERSION = 6)
 * - generateLitWallTexture: Physically-based matte plaster wall with 3 downward
 *   conical pendant lamps + red glass neon wall bounce (zero fog ovals!)
 * - generateWoodTexture: Aged solid walnut/oak with growth rings, organic knots,
 *   open pores, and baked overhead lamp + crimson neon surface reflections!
 * ============================================================================ */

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

function makeRng(seedInput) {
  let a = seedInput | 0;
  return () => {
    a = (a + 0x6d2b79f5) | 0;
    let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

function filmicTone(v) {
  if (v <= 0) return 0;
  return Math.min(255, 255 * (v / (v + 185)) * 1.38);
}

/**
 * Generates the exact Android physically-lit matte plaster wall adapted to any viewport width W x H
 * (no dark sidebars on wide desktop screens, no distortion!).
 */
export function generateLitWallDataUrl(logicalW = 700, logicalH = 420) {
  const safeW = Math.max(320, Math.round(logicalW));
  const safeH = Math.max(200, Math.round(logicalH));
  const w = Math.max(220, Math.min(540, Math.round(safeW / 3)));
  const h = Math.max(120, Math.min(240, Math.round(safeH / 2.2)));
  const scaleX = safeW / w;
  const scaleY = safeH / h;
  const s = safeH / 420;

  const canvas = document.createElement("canvas");
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext("2d");
  const img = ctx.createImageData(w, h);
  const data = img.data;

  const lampX = [safeW * 0.193, safeW * 0.5, safeW * 0.807];
  const lampRimY = [
    safeH * 0.25 + 38 * s,
    safeH * 0.18 + 42 * s,
    safeH * 0.27 + 38 * s,
  ];
  const zWall = 105 * s;
  const neonHalfW = Math.min(safeW * 0.4, 258 * s);
  const neonX0 = safeW * 0.5 - neonHalfW;
  const neonX1 = safeW * 0.5 + neonHalfW;
  const neonY = safeH * 0.80;

  for (let py = 0; py < h; py++) {
    const y = py * scaleY;
    for (let px = 0; px < w; px++) {
      const x = px * scaleX;
      // Keep plaster grain consistent regardless of aspect ratio
      const gx = x / s;
      const gy = y / s;

      const plasterMacro = fbm(gx * 0.014 + 4.1, gy * 0.014 + 1.7, 3);
      const plasterFine = vnz(gx * 0.28 + 9.3, gy * 0.28 + 3.5);
      const plasterGrain = nh(px * 3 + 17, py * 3 + 31);
      const albedo = Math.max(
        0.11,
        Math.min(0.26, 0.155 + (plasterMacro - 0.44) * 0.075 + (plasterFine - 0.5) * 0.032 + (plasterGrain - 0.5) * 0.018)
      );
      const albR = albedo * 1.04;
      const albG = albedo * 0.99;
      const albB = albedo * 0.97;

      const ceilingVert = Math.max(0, Math.min(1, y / safeH));
      let irR = 32 + ceilingVert * 14;
      let irG = 31 + ceilingVert * 13;
      let irB = 35 + ceilingVert * 14;

      // Normalize lamp light in s-scaled space so intensity matches Android 1:1
      for (let i = 0; i < 3; i++) {
        const lx = lampX[i];
        const ly = lampRimY[i];
        const dy = (y - ly) / s;
        if (dy > -10) {
          const rt = Math.max(0, Math.min(1, (dy + 10) / 28));
          const rimCutoff = rt * rt * (3 - 2 * rt);
          const dx = (x - lx) / s;
          const dist3dSq = dx * dx + dy * dy + 105 * 105;
          const dist3d = Math.sqrt(dist3dSq);
          const dyEff = Math.max(0, dy + 16);
          const cosCone = Math.max(0, Math.min(1, dyEff / dist3d));
          const radialRatio = Math.abs(dx) / (dyEff * 1.48 + 56);
          const cm = Math.max(0, Math.min(1, 1 - radialRatio));
          const coneMask = cm * cm * (3 - 2 * cm);
          const atten = (3600000 / (dist3dSq + 9500)) * Math.pow(cosCone, 1.1) * coneMask * rimCutoff;
          irR += atten * 1.08;
          irG += atten * 0.84;
          irB += atten * 0.54;
        }
      }

      const clampedNeonX = Math.max(neonX0, Math.min(neonX1, x));
      const dxNeon = (x - clampedNeonX) / s;
      const dyNeon = (y - neonY) / s;
      const letterRipple = 0.9 + 0.1 * Math.sin(((x - neonX0) / s) * 0.095);
      const dNeonSq = dxNeon * dxNeon * 0.85 + dyNeon * dyNeon * 1.35 + 1350;
      const neonIrr = (380000 / dNeonSq) * letterRipple;
      const cabinetOcc = y > safeH * 0.94 ? 1 - Math.max(0, Math.min(1, (y - safeH * 0.94) / (safeH * 0.06))) * 0.35 : 1;

      irR += neonIrr * 1.35 * cabinetOcc;
      irG += neonIrr * 0.18 * cabinetOcc;
      irB += neonIrr * 0.11 * cabinetOcc;

      const dither = (nh(px * 7 + 3, py * 13 + 5) - nh(px * 11 + 19, py * 5 + 23)) * 1.35;
      const idx = (py * w + px) * 4;
      data[idx] = Math.max(0, Math.min(255, Math.round(filmicTone(albR * irR) + dither)));
      data[idx + 1] = Math.max(0, Math.min(255, Math.round(filmicTone(albG * irG) + dither)));
      data[idx + 2] = Math.max(0, Math.min(255, Math.round(filmicTone(albB * irB) + dither)));
      data[idx + 3] = 255;
    }
  }
  ctx.putImageData(img, 0, 0);
  return canvas.toDataURL("image/jpeg", 0.92);
}

function generateWoodDataUrl(w, h, vertical, seed, dark, litMode) {
  const canvas = document.createElement("canvas");
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext("2d");
  const img = ctx.createImageData(w, h);
  const data = img.data;
  const r = makeRng(seed * 977 + 13);
  const L = vertical ? h : w;
  const T = vertical ? w : h;
  const lampLogicalX = [135, 350, 565];

  const knotCount = L >= 500 ? 2 : L >= 240 ? 1 : 0;
  const knots = [];
  for (let k = 0; k < knotCount; k++) {
    const seg = L / Math.max(1, knotCount);
    const ku = seg * (k + 0.18 + r() * 0.64);
    const kv = T * (0.18 + r() * 0.64);
    const baseR = Math.max(6, Math.min(20, T * (0.2 + r() * 0.22)));
    knots.push({ ku, kv, ru: baseR * (2.2 + r() * 1.2), rv: baseR, strength: 0.7 + r() * 0.5 });
  }

  for (let py = 0; py < h; py++) {
    for (let px = 0; px < w; px++) {
      const u = vertical ? py : px;
      const v = vertical ? px : py;

      let knotPush = 0;
      let knotDark = 0;
      for (const kn of knots) {
        const du = (u - kn.ku) / kn.ru;
        const dv = (v - kn.kv) / kn.rv;
        const d2 = du * du + dv * dv;
        if (d2 < 9) {
          const falloff = Math.exp(-d2 * 0.75);
          knotPush += (dv >= 0 ? 1 : -1) * falloff * kn.rv * 0.65 * kn.strength;
          if (d2 < 1.35) {
            const core = Math.max(0, Math.min(1, 1 - d2 / 1.35));
            const ringWave = Math.sin(Math.sqrt(d2) * 14) * 0.12;
            knotDark = Math.max(knotDark, Math.max(0, Math.min(0.78, core * core * 0.72 + ringWave * core)));
          }
        }
      }

      const vw = v + knotPush;
      const warp = fbm(u * 0.0045 + seed, vw * 0.025 + seed, 3) * 6.0;
      const rawRing = Math.sin(vw * 0.175 + warp * 2.6 + seed * 7) * 0.5 + 0.5;
      const ring = Math.pow(rawRing, 0.62);
      const latewoodVein = Math.pow(1 - rawRing, 4.2);
      const streak = fbm(u * 0.018 + seed * 3, vw * 0.92, 3);
      const fineFiber = vnz(u * 0.3, vw * 2.2);
      const poreNoise = vnz(u * 0.85 + seed * 11, vw * 1.35);
      const deepPore = poreNoise > 0.84 ? (poreNoise - 0.84) / 0.16 : 0;

      const edgeNorm = Math.abs(v / Math.max(1, T) - 0.5) * 2;
      const wornCenter = (1 - edgeNorm * edgeNorm) * 0.11;
      const ageMottle = fbm(u * 0.008 + seed * 9, v * 0.035 + seed * 2, 2);

      let t =
        0.18 + 0.42 * ring + 0.26 * streak + 0.12 * fineFiber + wornCenter - 0.26 * latewoodVein - 0.18 * deepPore;
      t = Math.max(0.02, Math.min(1.05, t * (1 - knotDark * 0.72)));

      let cr = (34 + t * 114 + (ageMottle - 0.5) * 24 - knotDark * 22) * dark;
      let cg = (20 + t * 73 + (ageMottle - 0.5) * 15 - knotDark * 15) * dark;
      let cb = (12 + t * 44 + (ageMottle - 0.5) * 9 - knotDark * 10) * dark;

      if (!vertical && litMode !== "none") {
        const xLog = (px / w) * 700;
        const yNorm = Math.max(0, Math.min(1, py / h));
        const topBevel = Math.max(0, Math.min(1, 1 - yNorm / 0.24));
        const frontFace = (1 - Math.pow(Math.max(0, yNorm - 0.18) / 0.82, 1.65)) * 0.42 + 0.58;

        let lampExposure = 0;
        for (const lx of lampLogicalX) {
          const dx = xLog - lx;
          lampExposure += 1 / (1 + (dx * dx) / 10500);
        }
        const grainReflect = (0.45 + 0.75 * t) * (1 - deepPore * 0.65);

        if (litMode === "crown") {
          const dxNeon = xLog - Math.max(95, Math.min(605, xLog));
          const neonSpan = 1 / (1 + (dxNeon * dxNeon) / 2200);
          const letterMod = 0.9 + 0.1 * Math.sin((xLog - 90) * 0.095);
          const neonHit = neonSpan * letterMod * (0.35 + 0.95 * topBevel);
          const warmHit = lampExposure * (0.22 + 0.58 * topBevel);
          cr = cr * (frontFace * (0.86 + warmHit * 0.68 + neonHit * 1.15)) + grainReflect * topBevel * (neonHit * 36 + warmHit * 18);
          cg = cg * (frontFace * (0.84 + warmHit * 0.52 + neonHit * 0.14)) + grainReflect * topBevel * (warmHit * 12 + neonHit * 4);
          cb = cb * (frontFace * (0.82 + warmHit * 0.34 + neonHit * 0.08)) + grainReflect * topBevel * (warmHit * 6 + neonHit * 2);
        } else {
          const warmHit = lampExposure * (0.18 + 0.52 * topBevel);
          cr = cr * (frontFace * (0.84 + warmHit * 0.62)) + grainReflect * topBevel * warmHit * 16;
          cg = cg * (frontFace * (0.83 + warmHit * 0.48)) + grainReflect * topBevel * warmHit * 11;
          cb = cb * (frontFace * (0.82 + warmHit * 0.32)) + grainReflect * topBevel * warmHit * 6;
        }
      }

      const idx = (py * w + px) * 4;
      data[idx] = Math.max(0, Math.min(255, Math.round(cr)));
      data[idx + 1] = Math.max(0, Math.min(255, Math.round(cg)));
      data[idx + 2] = Math.max(0, Math.min(255, Math.round(cb)));
      data[idx + 3] = 255;
    }
  }
  ctx.putImageData(img, 0, 0);
  return canvas.toDataURL("image/jpeg", 0.9);
}

let cachedTextures = null;

export function getVideoclubTextures() {
  if (cachedTextures) return cachedTextures;
  cachedTextures = {
    wall: generateLitWallDataUrl(),
    crown: generateWoodDataUrl(700, 34, false, 5, 0.9, "crown"),
    plank: generateWoodDataUrl(700, 30, false, 3, 0.88, "plank"),
    post: generateWoodDataUrl(36, 480, true, 7, 0.86, "none"),
    back: generateWoodDataUrl(220, 220, true, 9, 0.36, "none"),
  };
  return cachedTextures;
}


/**
 * Generates non-repeating procedural Arrakis wind-rippled desert sand & dunes
 * calibrated to the exact RGB palette of scene_arrakis.jpg (bright 219,162,104 / mid 196,139,85 / dark 142,90,46).
 * Every vertical pixel is unique (zero tiling/mirroring when scrolling down any shelf height!).
 */
export function renderArrakisSandToCanvas(canvas, cssW, cssH) {
  if (!canvas || cssW <= 0 || cssH <= 0) return;
  const scale = 3.2;
  const w = Math.max(140, Math.min(520, Math.round(cssW / scale)));
  const h = Math.max(180, Math.min(1800, Math.round(cssH / scale)));
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext("2d");
  const img = ctx.createImageData(w, h);
  const data = img.data;

  for (let py = 0; py < h; py++) {
    const wy = py * scale;
    for (let px = 0; px < w; px++) {
      const wx = px * scale;

      const duneMacro = fbm(wx * 0.0011 + 2.3, wy * 0.0014 + 5.7, 3);
      const duneSlope = fbm(wx * 0.0028 + 11.4, wy * 0.0022 + 1.9, 2);

      const rippleWarp = fbm(wx * 0.0045 + 7.1, wy * 0.0045 + 3.2, 2) * 14.0;
      const rippleWave = Math.sin(wy * 0.14 + wx * 0.028 + rippleWarp) * 0.5 + 0.5;
      const rippleSharp = Math.pow(rippleWave, 1.35);

      const rockField = fbm(wx * 0.012 + 19.2, wy * 0.012 + 8.4, 2);
      const rockPatch = rockField > 0.72 ? Math.min(1, (rockField - 0.72) / 0.16) : 0;

      const grain = (nh(px * 5 + 13, py * 5 + 29) - 0.5) * 10;

      const lum =
        0.52 +
        (duneMacro - 0.48) * 0.65 +
        (duneSlope - 0.5) * 0.28 +
        (rippleSharp - 0.5) * 0.18 -
        rockPatch * 0.28;

      const t = Math.max(0.05, Math.min(1.12, lum));
      let r = 136 + (222 - 136) * t - rockPatch * 22 + grain;
      let g = 84 + (165 - 84) * t - rockPatch * 18 + grain * 0.8;
      let b = 42 + (106 - 42) * t - rockPatch * 12 + grain * 0.6;

      const depthFade = 1 - Math.min(0.22, (wy / Math.max(1200, cssH)) * 0.18);
      r *= depthFade;
      g *= depthFade;
      b *= depthFade;

      const idx = (py * w + px) * 4;
      data[idx] = Math.max(0, Math.min(255, Math.round(r)));
      data[idx + 1] = Math.max(0, Math.min(255, Math.round(g)));
      data[idx + 2] = Math.max(0, Math.min(255, Math.round(b)));
      data[idx + 3] = 255;
    }
  }
  ctx.putImageData(img, 0, 0);
}
