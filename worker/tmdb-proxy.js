/**
 * Cloudflare Worker: Proxy seguro de TMDB para CinemApp
 * - Guarda TMDB_API_KEY como Secret en Cloudflare (npx wrangler secret put TMDB_API_KEY)
 * - La app Android solo llama a este Worker por HTTPS, sin llevar la clave en el APK.
 */
const TMDB_BASE = "https://api.themoviedb.org/3";

const ALLOWED_PATH_RE = /^\/(search\/(multi|movie|tv)|movie\/\d+|tv\/\d+)$/;
const RATE_WINDOW_MS = 60_000;
const RATE_LIMIT_MAX = 60;
const ipHits = new Map();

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
    const clientIp = request.headers.get("CF-Connecting-IP") || "unknown";
    if (isRateLimited(clientIp)) {
      return new Response(JSON.stringify({ error: "Too many requests" }), {
        status: 429,
        headers: {
          "Content-Type": "application/json",
          "Retry-After": "60",
          "X-Content-Type-Options": "nosniff",
        },
      });
    }

    if (request.method !== "GET") {
      return new Response(JSON.stringify({ error: "Method not allowed" }), {
        status: 405,
        headers: { "Content-Type": "application/json" },
      });
    }

    const url = new URL(request.url);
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
      },
    });
  },
};
