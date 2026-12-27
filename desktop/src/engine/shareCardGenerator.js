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

function wrapText(ctx, text, x, y, maxWidth, lineHeight, maxLines) {
  const words = String(text || "").split(/\s+/);
  let line = "";
  let lineCount = 0;
  let curY = y;
  for (let i = 0; i < words.length; i++) {
    const test = line ? `${line} ${words[i]}` : words[i];
    if (ctx.measureText(test).width > maxWidth && line) {
      lineCount++;
      if (lineCount >= maxLines) {
        ctx.fillText(`${line.slice(0, -1)}…`, x, curY);
        return curY + lineHeight;
      }
      ctx.fillText(line, x, curY);
      line = words[i];
      curY += lineHeight;
    } else {
      line = test;
    }
  }
  if (line) {
    ctx.fillText(line, x, curY);
    curY += lineHeight;
  }
  return curY;
}

export function buildReviewShareUrl(ownerId, film, handle) {
  const title = encodeURIComponent(film.title || "");
  const u = encodeURIComponent(handle || "@cinefilo");
  const r = film.rating > 0 ? film.rating.toFixed(1) : "";
  return `${TMDB_PROXY}/r/${encodeURIComponent(ownerId)}/${encodeURIComponent(film.id)}?t=${title}&u=${u}&r=${r}`;
}

export async function renderReviewShareCard(canvas, film, handle, includeReview = false) {
  const W = 1080;
  const H = 1920;
  canvas.width = W;
  canvas.height = H;
  const ctx = canvas.getContext("2d");

  // Deep cinema gradient background
  const bg = ctx.createLinearGradient(0, 0, 0, H);
  bg.addColorStop(0, "#14111b");
  bg.addColorStop(0.55, "#0d0f22");
  bg.addColorStop(1, "#070812");
  ctx.fillStyle = bg;
  ctx.fillRect(0, 0, W, H);

  // Poster top hero
  const posterUrl = film.posterPath ? tmdbPosterUrl(film.posterPath, "w500") : film.poster || null;
  const img = await loadImage(posterUrl);
  if (img) {
    const targetH = includeReview ? 1050 : 1220;
    const scale = Math.max(W / img.width, targetH / img.height);
    const dw = img.width * scale;
    const dh = img.height * scale;
    ctx.save();
    ctx.drawImage(img, (W - dw) / 2, 0, dw, dh);
    ctx.restore();

    const fade = ctx.createLinearGradient(0, targetH * 0.42, 0, targetH + 80);
    fade.addColorStop(0, "rgba(13,15,34,0)");
    fade.addColorStop(0.62, "rgba(13,15,34,0.88)");
    fade.addColorStop(1, "rgba(13,15,34,1)");
    ctx.fillStyle = fade;
    ctx.fillRect(0, 0, W, targetH + 120);
  }

  let y = includeReview ? 1020 : 1180;
  ctx.textAlign = "center";

  // Eyebrow
  ctx.fillStyle = "#e8b954";
  ctx.font = "700 34px 'Inter', sans-serif";
  ctx.fillText("RESEÑA EN CINEMAPP", W / 2, y);
  y += 84;

  // Title
  ctx.fillStyle = "#ffffff";
  ctx.font = "700 84px 'Oswald', sans-serif";
  y = wrapText(ctx, (film.title || "").toUpperCase(), W / 2, y, W - 140, 90, 2);
  y += 22;

  // Stars
  if (!film.pending && film.rating > 0) {
    const full = Math.floor(film.rating);
    const half = film.rating - full >= 0.5 ? 1 : 0;
    const empty = 5 - full - half;
    const stars = "★".repeat(full) + (half ? "⯪" : "") + "☆".repeat(Math.max(0, empty));
    ctx.fillStyle = "#ffd60a";
    ctx.font = "700 72px 'Inter', sans-serif";
    ctx.fillText(stars, W / 2, y);
    y += 72;

    ctx.fillStyle = "#ffd60a";
    ctx.font = "700 44px 'Inter', sans-serif";
    ctx.fillText(`★ ${film.rating.toFixed(1)} / 5.0`, W / 2, y);
    y += 58;
  }

  // Watch date / metadata
  const meta = [film.year, film.director, film.watched ? `Visto ${film.watched}` : null]
    .filter(Boolean)
    .join(" · ");
  if (meta) {
    ctx.fillStyle = "rgba(255,255,255,0.72)";
    ctx.font = "500 32px 'Inter', sans-serif";
    ctx.fillText(meta, W / 2, y, W - 120);
    y += 66;
  }

  // Optional review excerpt
  if (includeReview && film.review && film.review.trim()) {
    ctx.fillStyle = "rgba(255,255,255,0.9)";
    ctx.font = "italic 400 34px 'Playfair Display', Georgia, serif";
    wrapText(ctx, `“${film.review.trim()}”`, W / 2, y + 12, W - 160, 48, 7);
  }

  // Bottom bar
  ctx.strokeStyle = "rgba(255,255,255,0.18)";
  ctx.lineWidth = 2;
  ctx.beginPath();
  ctx.moveTo(80, H - 190);
  ctx.lineTo(W - 80, H - 190);
  ctx.stroke();

  ctx.textAlign = "left";
  ctx.fillStyle = "#ffffff";
  ctx.font = "700 44px 'Oswald', sans-serif";
  ctx.fillText("CINEMAPP 🎬", 84, H - 110);

  ctx.textAlign = "right";
  ctx.fillStyle = "#f4c430";
  ctx.font = "700 38px 'Inter', sans-serif";
  ctx.fillText(handle || "@cinefilo", W - 84, H - 110);
}
