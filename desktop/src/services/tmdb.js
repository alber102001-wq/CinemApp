export const TMDB_PROXY = "https://cinemapp-tmdb-proxy.alber102001.workers.dev";
export const TMDB_IMG = "https://image.tmdb.org/t/p/";

const LANG_MAP = {
  es: "es-ES",
  en: "en-US",
  fr: "fr-FR",
  de: "de-DE",
  it: "it-IT",
  pt: "pt-PT",
};

export function resolveTmdbLang(langCode) {
  if (langCode && LANG_MAP[langCode]) return LANG_MAP[langCode];
  const nav = (navigator.language || "es").slice(0, 2).toLowerCase();
  return LANG_MAP[nav] || "es-ES";
}

export function tmdbPosterUrl(path, size = "w342") {
  if (!path || path === "null") return null;
  if (path.startsWith("https://image.tmdb.org/")) return path;
  if (path.startsWith("http://") || path.startsWith("https://")) return null;
  return `${TMDB_IMG}${size}/${path.replace(/^\/+/, "")}`;
}

export async function searchTmdbMulti(query, langCode) {
  const q = String(query || "").trim();
  if (q.length < 2) return [];
  const tmdbLang = resolveTmdbLang(langCode);
  const url = `${TMDB_PROXY}/search/multi?language=${encodeURIComponent(tmdbLang)}&query=${encodeURIComponent(q)}`;
  const resp = await fetch(url, { headers: { Accept: "application/json" } });
  if (!resp.ok) throw new Error(`TMDB error (${resp.status})`);
  const data = await resp.json();
  return (data.results || [])
    .filter((r) => r.media_type === "movie" || r.media_type === "tv")
    .slice(0, 8)
    .map((r) => ({
      id: r.id,
      mediaType: r.media_type,
      title: r.title || r.name || "",
      year: (r.release_date || r.first_air_date || "").slice(0, 4) || null,
      posterPath: r.poster_path && r.poster_path !== "null" ? r.poster_path : null,
    }));
}

export async function fetchTmdbDetails(mediaType, id, langCode) {
  const mt = mediaType === "tv" ? "tv" : "movie";
  const tmdbLang = resolveTmdbLang(langCode);
  const iso2 = tmdbLang.split("-")[0];
  const url = `${TMDB_PROXY}/${mt}/${id}?language=${encodeURIComponent(tmdbLang)}&append_to_response=credits,images&include_image_language=${iso2},en,null`;
  const resp = await fetch(url, { headers: { Accept: "application/json" } });
  if (!resp.ok) return null;
  const j = await resp.json();

  const logos = (j.images?.logos || [])
    .filter((l) => l.file_path && !l.file_path.toLowerCase().endsWith(".svg"))
    .sort((a, b) => {
      const rank = (iso) => (iso === iso2 ? 0 : iso === "en" ? 1 : 2);
      const rDiff = rank(a.iso_639_1) - rank(b.iso_639_1);
      return rDiff !== 0 ? rDiff : (b.vote_average || 0) - (a.vote_average || 0);
    });

  const crewDirector = (j.credits?.crew || []).find((p) => p.job === "Director")?.name || null;
  const createdBy = j.created_by?.[0]?.name || null;
  const director = mt === "tv" ? createdBy || crewDirector : crewDirector;
  const cast = (j.credits?.cast || []).slice(0, 2).map((c) => c.name).filter(Boolean);
  const genres = (j.genres || []).map((g) => g.id).filter((n) => Number.isInteger(n) && n > 0);
  const year = (j.release_date || j.first_air_date || "").slice(0, 4) || null;

  return {
    tmdbId: id,
    mt,
    posterPath: j.poster_path && j.poster_path !== "null" ? j.poster_path : null,
    logoPath: logos[0]?.file_path || null,
    director,
    cast,
    genres,
    year,
  };
}
