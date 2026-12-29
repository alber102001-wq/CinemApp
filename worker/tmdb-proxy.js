/**
 * Cloudflare Worker: Proxy seguro de TMDB para CinemApp
 * - Guarda TMDB_API_KEY como Secret en Cloudflare (npx wrangler secret put TMDB_API_KEY)
 * - La app Android solo llama a este Worker por HTTPS, sin llevar la clave en el APK.
 */
const TMDB_BASE = "https://api.themoviedb.org/3";
const GITHUB_RELEASES_URL = "https://github.com/alber102001-wq/CinemApp/releases/latest";
const WEB_APP_BASE = "https://alber102001-wq.github.io/CinemApp/app/";
const CREATOR_EMAILS = new Set(["alber102001@gmail.com"]);

async function sha256Hex(text) {
  const buf = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return Array.from(new Uint8Array(buf))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

function constantTimeEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

const ALLOWED_ORIGINS = [
  "https://alber102001-wq.github.io",
  "https://gen-lang-client-0838605339.web.app",
  "https://gen-lang-client-0838605339.firebaseapp.com",
  "http://tauri.localhost",
  "https://tauri.localhost",
  "tauri://localhost",
];

function getCorsHeaders(request) {
  const origin = request.headers.get("Origin") || "";
  const isAllowed =
    ALLOWED_ORIGINS.includes(origin) ||
    /^http:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/.test(origin);
  if (!isAllowed) return {};
  return {
    "Access-Control-Allow-Origin": origin,
    "Access-Control-Allow-Methods": "GET, OPTIONS",
    "Access-Control-Allow-Headers": "Accept",
    "Vary": "Origin",
  };
}

const ALLOWED_PATH_RE = /^\/(search\/(multi|movie|tv)|movie\/\d+|tv\/\d+)$/;
const SHARE_REVIEW_RE = /^\/r\/([a-zA-Z0-9_-]{1,128})\/([a-zA-Z0-9_-]{1,128})$/;
const RATE_WINDOW_MS = 60_000;
const RATE_LIMIT_MAX = 60;
const ipHits = new Map();

function escapeHtml(str) {
  return String(str || "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function renderShareRedirectPage(userId, filmId, searchParams) {
  const title = escapeHtml((searchParams.get("t") || "Reseña en CinemApp").slice(0, 120));
  const handle = escapeHtml((searchParams.get("u") || "un cinéfilo").slice(0, 60));
  const ratingRaw = (searchParams.get("r") || "").slice(0, 10);
  const rating = /^[0-5](\.[05])?$/.test(ratingRaw) ? ratingRaw : "";
  const deepLink = `cinemapp://review/${encodeURIComponent(userId)}/${encodeURIComponent(filmId)}`;
  const webLink = `${WEB_APP_BASE}#/review/${encodeURIComponent(userId)}/${encodeURIComponent(filmId)}`;
  const intentUrl = `intent://review/${encodeURIComponent(userId)}/${encodeURIComponent(filmId)}#Intent;scheme=cinemapp;package=com.aistudio.cinemapp.vhslib;S.browser_fallback_url=${encodeURIComponent(webLink)};end`;

  const html = `<!doctype html>
<html lang="es">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>${title} · CinemApp</title>
  <meta property="og:title" content="${title}${rating ? ` (★ ${rating})` : ""} — CinemApp" />
  <meta property="og:description" content="Ver la reseña de ${handle} en CinemApp, tu videoteca VHS." />
  <style>
    * { box-sizing: border-box; }
    body { margin: 0; min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 24px;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif; color: #f5f3ee;
      background: radial-gradient(circle at 20% 20%, #3d0d1d, #0c0a12 60%); }
    .card { max-width: 400px; width: 100%; background: rgba(255,255,255,0.07); border: 1px solid rgba(255,255,255,0.16);
      border-radius: 26px; padding: 28px 24px; text-align: center; backdrop-filter: blur(18px); }
    .brand { font-size: 13px; letter-spacing: 2.5px; color: #ffd60a; font-weight: 700; margin-bottom: 10px; }
    h1 { margin: 0 0 8px; font-size: 26px; line-height: 1.2; }
    .meta { color: rgba(255,255,255,0.75); font-size: 15px; margin-bottom: 22px; }
    .btn { display: block; width: 100%; padding: 14px 18px; border-radius: 999px; text-decoration: none; font-weight: 700;
      font-size: 15px; margin-bottom: 10px; }
    .primary { background: linear-gradient(90deg, #e5372a, #f5a30a); color: #fff; }
    .secondary { background: rgba(255,255,255,0.12); color: #fff; border: 1px solid rgba(255,255,255,0.2); }
    .hint { font-size: 12px; color: rgba(255,255,255,0.55); margin-top: 12px; }
  </style>
</head>
<body>
  <div class="card">
    <div class="brand">CINEMAPP · VIDEOCLUB VHS</div>
    <h1>${title}</h1>
    <div class="meta">Reseña de <strong>${handle}</strong>${rating ? ` · ★ ${rating} / 5.0` : ""}</div>
    <a class="btn primary" href="${intentUrl}">Abrir reseña en CinemApp</a>
    <a class="btn secondary" href="${webLink}">Abrir en CinemApp Web / Escritorio</a>
    <a class="btn secondary" href="${GITHUB_RELEASES_URL}">Descargar CinemApp en GitHub</a>
    <div class="hint">Si tienes CinemApp instalada, se abrirá directamente en la ficha de la película.</div>
  </div>
  <script>
    setTimeout(function() { window.location.href = ${JSON.stringify(deepLink)}; }, 120);
  </script>
</body>
</html>`;

  return new Response(html, {
    status: 200,
    headers: {
      "Content-Type": "text/html; charset=utf-8",
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      "X-Frame-Options": "DENY",
      "Referrer-Policy": "no-referrer",
      "Content-Security-Policy": "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline';",
      "Strict-Transport-Security": "max-age=31536000; includeSubDomains; preload",
    },
  });
}

function isRateLimited(ip) {
  const now = Date.now();
  const entry = ipHits.get(ip);
  if (!entry || now - entry.start > RATE_WINDOW_MS) {
    if (ipHits.size > 2000) ipHits.clear();
    ipHits.set(ip, { start: now, count: 1 });
    return false;
  }
  entry.count += 1;
  return entry.count > RATE_LIMIT_MAX;
}

export default {
  async fetch(request, env) {
    const cors = getCorsHeaders(request);

    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: cors });
    }

    const clientIp = request.headers.get("CF-Connecting-IP") || "unknown";
    if (isRateLimited(clientIp)) {
      return new Response(JSON.stringify({ error: "Too many requests" }), {
        status: 429,
        headers: {
          "Content-Type": "application/json",
          "Retry-After": "60",
          "X-Content-Type-Options": "nosniff",
          ...cors,
        },
      });
    }

    const url = new URL(request.url);

    // 1) Ko-fi Webhook (POST /kofi-webhook) — verifies KOFI_VERIFICATION_TOKEN and unlocks email hash in SUPPORTERS_KV
    if (url.pathname === "/kofi-webhook") {
      if (request.method !== "POST") {
        return new Response(JSON.stringify({ error: "Method not allowed" }), {
          status: 405,
          headers: { "Content-Type": "application/json" },
        });
      }
      if (!env.KOFI_VERIFICATION_TOKEN || !env.SUPPORTERS_KV) {
        return new Response(JSON.stringify({ error: "Webhook not configured" }), {
          status: 500,
          headers: { "Content-Type": "application/json" },
        });
      }
      let payload = null;
      try {
        const ct = request.headers.get("Content-Type") || "";
        if (ct.includes("application/x-www-form-urlencoded")) {
          const form = await request.formData();
          payload = JSON.parse(String(form.get("data") || "{}"));
        } else {
          const text = await request.text();
          if (text.startsWith("data=")) {
            payload = JSON.parse(decodeURIComponent(text.slice(5).replace(/\+/g, " ")));
          } else {
            payload = JSON.parse(text);
          }
        }
      } catch {
        return new Response(JSON.stringify({ error: "Invalid payload" }), {
          status: 400,
          headers: { "Content-Type": "application/json" },
        });
      }

      if (!constantTimeEqual(String(payload?.verification_token || ""), String(env.KOFI_VERIFICATION_TOKEN))) {
        return new Response(JSON.stringify({ error: "Unauthorized" }), {
          status: 401,
          headers: { "Content-Type": "application/json" },
        });
      }

      const email = String(payload?.email || "").trim().toLowerCase();
      const amount = parseFloat(String(payload?.amount || "0"));
      if (email && email.includes("@") && amount >= 0.5) {
        const hash = await sha256Hex(email);
        await env.SUPPORTERS_KV.put(
          `supporter:${hash}`,
          JSON.stringify({
            unlockedAt: Date.now(),
            type: String(payload?.type || "Donation"),
            currency: String(payload?.currency || "EUR"),
          })
        );
      }
      return new Response(JSON.stringify({ ok: true }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      });
    }

    // 2) Supporter status check (GET /supporter-status?email=...)
    if (url.pathname === "/supporter-status") {
      if (request.method !== "GET") {
        return new Response(JSON.stringify({ error: "Method not allowed" }), {
          status: 405,
          headers: { "Content-Type": "application/json", ...cors },
        });
      }
      const email = (url.searchParams.get("email") || "").trim().toLowerCase();
      let supporter = false;
      if (email && CREATOR_EMAILS.has(email)) {
        supporter = true;
      } else if (email && email.includes("@") && env.SUPPORTERS_KV) {
        const hash = await sha256Hex(email);
        const val = await env.SUPPORTERS_KV.get(`supporter:${hash}`);
        supporter = val !== null;
      }
      return new Response(JSON.stringify({ supporter }), {
        status: 200,
        headers: {
          "Content-Type": "application/json; charset=utf-8",
          "Cache-Control": "no-store",
          "X-Content-Type-Options": "nosniff",
          ...cors,
        },
      });
    }

    if (request.method !== "GET") {
      return new Response(JSON.stringify({ error: "Method not allowed" }), {
        status: 405,
        headers: { "Content-Type": "application/json", ...cors },
      });
    }

    const shareMatch = SHARE_REVIEW_RE.exec(url.pathname);
    if (shareMatch) {
      return renderShareRedirectPage(shareMatch[1], shareMatch[2], url.searchParams);
    }
    if (!ALLOWED_PATH_RE.test(url.pathname)) {
      return new Response(JSON.stringify({ error: "Forbidden path" }), {
        status: 403,
        headers: { "Content-Type": "application/json" },
      });
    }

    if (!env.TMDB_API_KEY) {
      return new Response(JSON.stringify({ error: "Server misconfigured" }), {
        status: 500,
        headers: { "Content-Type": "application/json" },
      });
    }

    const upstream = new URL(`${TMDB_BASE}${url.pathname}`);
    const ALLOWED_PARAMS = new Set([
      "query",
      "language",
      "page",
      "include_adult",
      "append_to_response",
      "include_image_language",
    ]);
    for (const [k, v] of url.searchParams.entries()) {
      if (!ALLOWED_PARAMS.has(k)) continue;
      if (k === "query" && v.length > 200) {
        return new Response(JSON.stringify({ error: "Query too long" }), {
          status: 400,
          headers: { "Content-Type": "application/json" },
        });
      }
      upstream.searchParams.set(k, v);
    }
    upstream.searchParams.set("api_key", env.TMDB_API_KEY);

    const resp = await fetch(upstream.toString(), {
      headers: { Accept: "application/json" },
      cf: { cacheTtl: 300, cacheEverything: true },
    });

    const body = await resp.text();
    return new Response(body, {
      status: resp.status,
      headers: {
        "Content-Type": "application/json; charset=utf-8",
        "Cache-Control": resp.ok ? "public, max-age=300" : "no-store",
        "X-Content-Type-Options": "nosniff",
        "X-Frame-Options": "DENY",
        "Referrer-Policy": "no-referrer",
        "Strict-Transport-Security": "max-age=31536000; includeSubDomains; preload",
        ...cors,
      },
    });
  },
};
