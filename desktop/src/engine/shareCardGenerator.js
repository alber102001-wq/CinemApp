import { tmdbPosterUrl, TMDB_PROXY } from "../services/tmdb";

function loadImage(url) {
  if (!url) return Promise.resolve(null);
  return new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = "anonymous";
    img.onload = () => resolve(img);
    img.onerror = () => resolve(null);
    img.src = url;
  });
}

function drawVectorStar(ctx, cx, cy, r, frac) {
  ctx.save();
  ctx.beginPath();
  for (let i = 0; i < 10; i++) {
    const a = -Math.PI / 2 + (i * Math.PI) / 5;
    const rr = i % 2 === 1 ? r * 0.42 : r;
    const px = cx + Math.cos(a) * rr;
    const py = cy + Math.sin(a) * rr;
    if (i === 0) ctx.moveTo(px, py);
    else ctx.lineTo(px, py);
  }
  ctx.closePath();
  ctx.fillStyle = "rgba(255,255,255,0.22)";
  ctx.fill();

  if (frac > 0) {
    ctx.save();
    ctx.clip();
    ctx.fillStyle = "#ffd84a";
    ctx.fillRect(cx - r, cy - r, 2 * r * frac, 2 * r);
    ctx.restore();
  }
  ctx.restore();
}

function formatWatchedSpanish(raw) {
  if (!raw) return null;
  const m = /^(\d{4})-(\d{2})-(\d{2})/.exec(raw);
  if (!m) return raw;
  const months = [
    "enero", "febrero", "marzo", "abril", "mayo", "junio",
    "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
  ];
  const day = parseInt(m[3], 10);
  const mon = months[parseInt(m[2], 10) - 1];
  if (!mon) return raw;
  return `${day} de ${mon} de ${m[1]}`;
}

export function buildReviewShareUrl(ownerId, film, handle) {
  const title = encodeURIComponent(film.title || "");
  const u = encodeURIComponent(handle || "@cinefilo");
  const r = film.rating > 0 ? film.rating.toFixed(1) : "";
  return `${TMDB_PROXY}/r/${encodeURIComponent(ownerId)}/${encodeURIComponent(film.id)}?t=${title}&u=${u}&r=${r}`;
}

/**
 * 1:1 Port of Android ShareImageGenerator.makeReviewCard (1080x1920 PNG)
 */
export async function renderReviewShareCard(canvas, film, handle, includeReview = false) {
  const W = 1080;
  const H = 1920;
  canvas.width = W;
  canvas.height = H;
  const ctx = canvas.getContext("2d");

  if (document.fonts && document.fonts.load) {
    await Promise.race([
      Promise.allSettled([
        document.fonts.load('400 84px "Bebas Neue"'),
        document.fonts.load('700 44px "Inter"'),
      ]),
      new Promise((r) => setTimeout(r, 1200)),
    ]);
  }

  // Exact Android #0a0e2a deep navy canvas
  ctx.fillStyle = "#0a0e2a";
  ctx.fillRect(0, 0, W, H);

  // Poster top crop (1650px)
  const posterUrl = film.posterPath ? tmdbPosterUrl(film.posterPath, "w780") : film.poster || null;
  const img = await loadImage(posterUrl);
  if (img) {
    const ph = 1650;
    const s = Math.max(W / img.width, ph / img.height);
    const dw = img.width * s;
    const dh = img.height * s;
    ctx.save();
    ctx.beginPath();
    ctx.rect(0, 0, W, ph);
    ctx.clip();
    ctx.drawImage(img, (W - dw) / 2, 0, dw, dh);
    ctx.restore();
  }

  // Top subtle vignette
  const topGrad = ctx.createLinearGradient(0, 0, 0, 260);
  topGrad.addColorStop(0, "rgba(0,0,0,0.28)");
  topGrad.addColorStop(1, "rgba(0,0,0,0)");
  ctx.fillStyle = topGrad;
  ctx.fillRect(0, 0, W, 260);

  // Smooth bottom fade into #0a0e2a
  const botGrad = ctx.createLinearGradient(0, 700, 0, 1340);
  botGrad.addColorStop(0, "rgba(10,14,42,0)");
  botGrad.addColorStop(0.55, "rgba(10,14,42,0.85)");
  botGrad.addColorStop(1, "#0a0e2a");
  ctx.fillStyle = botGrad;
  ctx.fillRect(0, 700, W, H - 700);

  // Eyebrow
  ctx.textAlign = "center";
  ctx.textBaseline = "alphabetic";
  ctx.fillStyle = "#f5a30a";
  ctx.font = "700 31px 'Inter', monospace";
  ctx.fillText("R E S E Ñ A   E N   C I N E M A P P", W / 2, 1068);

  // Title (Bebas Neue, balanced 1-2 lines, stroke + fill)
  const title = (film.title || "").toUpperCase();
  const maxW = 900;
  let size = 88;
  ctx.font = `400 ${size}px 'Bebas Neue', 'Oswald', sans-serif`;
  let lines = [title];
  if (ctx.measureText(title).width > maxW) {
    const ws = title.split(/\s+/).filter(Boolean);
    if (ws.length > 1) {
      let bi = 1;
      let bd = Infinity;
      for (let i = 1; i < ws.length; i++) {
        const m = Math.max(
          ctx.measureText(ws.slice(0, i).join(" ")).width,
          ctx.measureText(ws.slice(i).join(" ")).width
        );
        if (m < bd) {
          bd = m;
          bi = i;
        }
      }
      lines = [ws.slice(0, bi).join(" "), ws.slice(bi).join(" ")];
    }
  }
  const wMax = Math.max(...lines.map((l) => ctx.measureText(l).width));
  if (wMax > maxW && wMax > 0) {
    size = Math.floor((size * maxW) / wMax);
    ctx.font = `400 ${size}px 'Bebas Neue', 'Oswald', sans-serif`;
  }

  const ty = 1068 + 34 + size * 0.8;
  lines.forEach((line, i) => {
    const yy = ty + i * size * 0.95;
    ctx.lineWidth = 2.5;
    ctx.strokeStyle = "#ffffff";
    ctx.strokeText(line, W / 2, yy);
    ctx.fillStyle = "#ffffff";
    ctx.fillText(line, W / 2, yy);
  });

  const lastY = ty + (lines.length - 1) * size * 0.95;
  const sy = lastY + 66;
  const rating = Number(film.rating) || 0;

  // Crisp Vector Gold Stars
  for (let i = 0; i < 5; i++) {
    drawVectorStar(ctx, W / 2 + (i - 2) * 76, sy, 30, Math.max(0, Math.min(1, rating - i)));
  }

  const ry = sy + 82;
  ctx.fillStyle = "#ffd84a";
  ctx.font = "700 44px 'Inter', monospace";
  ctx.fillText(`★ ${rating.toFixed(1)} / 5.0`, W / 2, ry);

  let dy = ry;
  const watchedFmt = formatWatchedSpanish(film.watched);
  if (watchedFmt) {
    ctx.fillStyle = "rgba(255,255,255,0.72)";
    ctx.font = "400 32px 'Inter', sans-serif";
    ctx.fillText(`Visto el ${watchedFmt}`, W / 2, ry + 54);
    dy = ry + 54;
  }

  if (includeReview && film.review && film.review.trim()) {
    ctx.fillStyle = "rgba(255,255,255,0.88)";
    ctx.font = "400 36px 'Inter', sans-serif";
    const words = film.review.trim().replace(/\s+/g, " ").split(" ");
    const ls = [];
    let cl = "";
    for (const word of words) {
      const test = cl ? `${cl} ${word}` : word;
      if (ctx.measureText(test).width > 880 && cl) {
        ls.push(cl);
        cl = word;
      } else {
        cl = test;
      }
    }
    if (cl) ls.push(cl);
    const top = dy + 78;
    const maxL = Math.max(1, Math.floor((1700 - top) / 50));
    const out = ls.slice(0, maxL);
    if (ls.length > maxL) {
      let last = out[maxL - 1];
      while (last.length > 0 && ctx.measureText(`${last}…`).width > 880) {
        last = last.slice(0, -1);
      }
      out[maxL - 1] = `${last}…`;
    }
    out.forEach((line, i) => ctx.fillText(line, W / 2, top + i * 50));
  }

  // Bottom Footer Bar (matches Android ShareImageGenerator)
  ctx.strokeStyle = "rgba(255,255,255,0.18)";
  ctx.lineWidth = 2;
  ctx.beginPath();
  ctx.moveTo(84, H - 175);
  ctx.lineTo(W - 84, H - 175);
  ctx.stroke();

  ctx.textAlign = "left";
  ctx.fillStyle = "#ffffff";
  ctx.font = "400 54px 'Bebas Neue', 'Oswald', sans-serif";
  ctx.fillText("CINEMAPP", 86, H - 96);

  ctx.textAlign = "right";
  ctx.fillStyle = "#ffd84a";
  ctx.font = "700 36px 'Inter', sans-serif";
  ctx.fillText(handle || "@cinefilo", W - 86, H - 102);
}
