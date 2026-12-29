/* 1:1 Port of Android TrophyCatalog.kt (20 trophies) */

export const JAMES_BOND_TMDB_IDS = [
  646, 657, 658, 660, 667, 668, 681, 253, 682, 691,
  698, 699, 700, 707, 708, 709, 710, 714, 36643, 36669,
  36557, 10764, 37724, 206647, 370172,
];

const JAMES_BOND_TITLE_KEYS = [
  ["dr no", "agente 007 contra el dr no"],
  ["from russia with love", "desde rusia con amor"],
  ["goldfinger", "james bond contra goldfinger"],
  ["thunderball", "operacion trueno"],
  ["you only live twice", "solo se vive dos veces"],
  ["on her majestys secret service", "al servicio secreto de su majestad"],
  ["diamonds are forever", "diamantes para la eternidad"],
  ["live and let die", "vive y deja morir"],
  ["the man with the golden gun", "el hombre de la pistola de oro"],
  ["the spy who loved me", "la espia que me amo"],
  ["moonraker"],
  ["for your eyes only", "solo para sus ojos"],
  ["octopussy"],
  ["a view to a kill", "panorama para matar"],
  ["the living daylights", "alta tension"],
  ["licence to kill", "licencia para matar"],
  ["goldeneye"],
  ["tomorrow never dies", "el manana nunca muere"],
  ["the world is not enough", "el mundo nunca es suficiente"],
  ["die another day", "muere otro dia"],
  ["casino royale"],
  ["quantum of solace"],
  ["skyfall"],
  ["spectre"],
  ["no time to die", "sin tiempo para morir"],
];

export const HARRY_POTTER_TMDB_IDS = [671, 672, 673, 674, 675, 767, 12444, 12445];
const HARRY_POTTER_TITLE_KEYS = [
  ["piedra filosofal", "philosophers stone", "sorcerers stone"],
  ["camara secreta", "chamber of secrets"],
  ["prisionero de azkaban", "prisoner of azkaban"],
  ["caliz de fuego", "goblet of fire"],
  ["orden del fenix", "order of the phoenix"],
  ["misterio del principe", "half blood prince", "half-blood prince"],
  ["reliquias de la muerte: parte 1", "reliquias de la muerte parte 1", "deathly hallows: part 1", "deathly hallows part 1"],
  ["reliquias de la muerte: parte 2", "reliquias de la muerte parte 2", "deathly hallows: part 2", "deathly hallows part 2"],
];

const LOTR_TMDB_IDS = [120, 121, 122];
const LOTR_TITLE_KEYS = [
  ["comunidad del anillo", "fellowship of the ring"],
  ["dos torres", "two towers"],
  ["retorno del rey", "return of the king"],
];

const STAR_WARS_TMDB_IDS = [11, 1891, 1892, 1893, 1894, 1895, 140607, 181808, 181812];
const STAR_WARS_TITLE_KEYS = [
  ["una nueva esperanza", "a new hope", "guerra de las galaxias"],
  ["imperio contraataca", "empire strikes back"],
  ["retorno del jedi", "return of the jedi"],
  ["amenaza fantasma", "phantom menace"],
  ["ataque de los clones", "attack of the clones"],
  ["venganza de los sith", "revenge of the sith"],
  ["despertar de la fuerza", "force awakens"],
  ["ultimos jedi", "last jedi"],
  ["ascenso de skywalker", "rise of skywalker"],
];

const BTTF_TMDB_IDS = [105, 165, 196];
const BTTF_TITLE_KEYS = [
  ["regreso al futuro", "back to the future", "volver al futuro"],
  ["regreso al futuro ii", "regreso al futuro 2", "back to the future part ii"],
  ["regreso al futuro iii", "regreso al futuro 3", "back to the future part iii"],
];

const JURASSIC_TMDB_IDS = [329, 330, 331];
const JURASSIC_TITLE_KEYS = [
  ["parque jurasico", "jurassic park"],
  ["el mundo perdido", "the lost world"],
  ["parque jurasico iii", "jurassic park iii", "jurassic park 3"],
];

const MATRIX_TMDB_IDS = [603, 604, 605];
const MATRIX_TITLE_KEYS = [
  ["the matrix", "matrix"],
  ["matrix reloaded"],
  ["matrix revolutions"],
];

const MCU_MOVIE_TMDB_IDS = [
  1726, 1724, 10138, 10195, 1771, 24428, 68721, 76338, 100402, 118340,
  99861, 102899, 271110, 284052, 283995, 315635, 284053, 284054, 299536, 363088,
  299537, 299534, 429617, 497698, 566525, 524434, 634649, 453395, 616037, 505642,
  640146, 447365, 609681, 533535, 822119, 986056, 617126,
];
const MCU_TV_TMDB_IDS = [
  85271, 88396, 84958, 91363, 88329, 92749, 92782, 92783, 114472, 122226, 138501, 202555,
];

export const TROPHIES = [
  {
    id: "letterboxd_5",
    title: "Reseñador en Letterboxd",
    requirement: "Reseña 5 películas o series (con puntuación y crítica escrita).",
    image: "./trophies/trophy_tomato.png",
    widthUnits: 76,
    heightUnits: 98,
    targetCount: 5,
  },
  {
    id: "tiktok_50",
    title: "Crítico en TikTok",
    requirement: "Reseña 50 películas o series (con puntuación y crítica escrita).",
    image: "./trophies/trophy_clapperboard.png",
    widthUnits: 88,
    heightUnits: 98,
    targetCount: 50,
  },
  {
    id: "variety_100",
    title: "Periodista de Variety",
    requirement: "Reseña 100 películas o series (con puntuación y crítica escrita).",
    image: "./trophies/trophy_oscar.png",
    widthUnits: 62,
    heightUnits: 162,
    targetCount: 100,
  },
  {
    id: "agent_007",
    title: "Agente 007",
    requirement: `Reseña las ${JAMES_BOND_TMDB_IDS.length} películas oficiales de James Bond.`,
    image: "./trophies/trophy_martini.png",
    widthUnits: 74,
    heightUnits: 126,
    targetCount: JAMES_BOND_TMDB_IDS.length,
  },
  {
    id: "boy_who_lived",
    title: "El niño que sobrevivió",
    requirement: `Reseña las ${HARRY_POTTER_TMDB_IDS.length} películas de la saga principal de Harry Potter.`,
    image: "./trophies/trophy_snitch.png",
    widthUnits: 102,
    heightUnits: 76,
    targetCount: HARRY_POTTER_TMDB_IDS.length,
  },
  {
    id: "lotr_trilogy",
    title: "Un Anillo para gobernarlos a todos",
    requirement: "Reseña la trilogía de El Señor de los Anillos.",
    image: "./trophies/trophy_one_ring.png",
    widthUnits: 80,
    heightUnits: 96,
    targetCount: LOTR_TMDB_IDS.length,
  },
  {
    id: "star_wars_9",
    title: "Que la Fuerza te acompañe",
    requirement: "Reseña las 9 películas de la saga Skywalker de Star Wars.",
    image: "./trophies/trophy_lightsaber.png",
    widthUnits: 66,
    heightUnits: 138,
    targetCount: STAR_WARS_TMDB_IDS.length,
  },
  {
    id: "bttf_trilogy",
    title: "¿Carreteras? A donde vamos no necesitamos carreteras",
    requirement: "Reseña la trilogía de Regreso al Futuro.",
    image: "./trophies/trophy_flux_capacitor.png",
    widthUnits: 78,
    heightUnits: 104,
    targetCount: BTTF_TMDB_IDS.length,
  },
  {
    id: "jurassic_saga",
    title: "Bienvenido a Jurassic Park",
    requirement: "Reseña la trilogía clásica de Jurassic Park.",
    image: "./trophies/trophy_amber_mosquito.png",
    widthUnits: 74,
    heightUnits: 108,
    targetCount: JURASSIC_TMDB_IDS.length,
  },
  {
    id: "matrix_saga",
    title: "El elegido",
    requirement: "Reseña la trilogía original de Matrix.",
    image: "./trophies/trophy_matrix_pills.png",
    widthUnits: 92,
    heightUnits: 72,
    targetCount: MATRIX_TMDB_IDS.length,
  },
  {
    id: "mcu_complete",
    title: "Vengadores, reuníos",
    requirement: `Reseña todas las películas y series del UCM (${MCU_MOVIE_TMDB_IDS.length + MCU_TV_TMDB_IDS.length} títulos).`,
    image: "./trophies/trophy_infinity_gauntlet.png",
    widthUnits: 72,
    heightUnits: 134,
    targetCount: MCU_MOVIE_TMDB_IDS.length + MCU_TV_TMDB_IDS.length,
  },
  {
    id: "scream_queen",
    title: "Scream Queen",
    requirement: "Reseña 15 películas de Terror.",
    image: "./trophies/trophy_ghostface.png",
    widthUnits: 74,
    heightUnits: 112,
    targetCount: 15,
  },
  {
    id: "scifi_15",
    title: "Un viaje por el tiempo",
    requirement: "Reseña 15 películas de Ciencia Ficción.",
    image: "./trophies/trophy_delorean.png",
    widthUnits: 112,
    heightUnits: 74,
    targetCount: 15,
  },
  {
    id: "drama_romance_15",
    title: "Nuestro amor puede hacer todo lo que nos propongamos",
    requirement: "Reseña 15 películas de Drama o Romance.",
    image: "./trophies/trophy_heart_of_ocean.png",
    widthUnits: 78,
    heightUnits: 112,
    targetCount: 15,
  },
  {
    id: "animation_15",
    title: "Alma de la Animación",
    requirement: "Reseña 15 películas de Animación.",
    image: "./trophies/trophy_pixar_lamp.png",
    widthUnits: 84,
    heightUnits: 116,
    targetCount: 15,
  },
  {
    id: "binge_watcher",
    title: "Binge-Watcher",
    requirement: "Reseña 10 series (con puntuación y crítica escrita).",
    image: "./trophies/trophy_heisenberg.png",
    widthUnits: 112,
    heightUnits: 68,
    targetCount: 10,
  },
  {
    id: "vip_videoclub",
    title: "Cliente VIP del videoclub",
    requirement: "Ve y reseña 10 títulos en un mismo mes.",
    image: "./trophies/trophy_popcorn.png",
    widthUnits: 82,
    heightUnits: 112,
    targetCount: 10,
  },
  {
    id: "five_star_10",
    title: "Exigente de paladar fino",
    requirement: "Reseña 10 títulos con una puntuación de 5.0 ★.",
    image: "./trophies/trophy_walk_of_fame.png",
    widthUnits: 84,
    heightUnits: 98,
    targetCount: 10,
  },
  {
    id: "classic_cinema_10",
    title: "Viajero del Cine Clásico",
    requirement: "Reseña 10 películas estrenadas antes de 1980.",
    image: "./trophies/trophy_projector.png",
    widthUnits: 86,
    heightUnits: 114,
    targetCount: 10,
  },
  {
    id: "watchlist_20",
    title: "Devorador de Pendientes",
    requirement: "Acumula 20 o más títulos en tu lista de Pendientes.",
    image: "./trophies/trophy_vhs_tape.png",
    widthUnits: 96,
    heightUnits: 80,
    targetCount: 20,
  },
];

function normalizeText(str) {
  return String(str || "")
    .toLowerCase()
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .replace(/[^a-z0-9:\s]/g, "")
    .trim();
}

export function isFilmReviewed(f) {
  return !f.pending && Number(f.rating) > 0 && String(f.review || "").trim().length > 0;
}

function countSagaMatches(reviewedMovies, tmdbIds, titleKeys) {
  const matched = new Set();
  for (const f of reviewedMovies) {
    if (f.tmdbId) {
      const idx = tmdbIds.indexOf(Number(f.tmdbId));
      if (idx >= 0) {
        matched.add(idx);
        continue;
      }
    }
    const norm = normalizeText(f.title);
    if (!norm) continue;
    for (let i = 0; i < titleKeys.length; i++) {
      if (matched.has(i)) continue;
      if (titleKeys[i].some((kw) => norm.includes(kw))) {
        matched.add(i);
        break;
      }
    }
  }
  return matched.size;
}

export function evaluateTrophies(allFilms) {
  const reviewed = (allFilms || []).filter(isFilmReviewed);
  const reviewedCount = reviewed.length;
  const reviewedMovies = reviewed.filter((f) => f.type !== "tv");
  const reviewedTv = reviewed.filter((f) => f.type === "tv");

  const bondCount = countSagaMatches(reviewedMovies, JAMES_BOND_TMDB_IDS, JAMES_BOND_TITLE_KEYS);
  const hpCount = countSagaMatches(reviewedMovies, HARRY_POTTER_TMDB_IDS, HARRY_POTTER_TITLE_KEYS);
  const lotrCount = countSagaMatches(reviewedMovies, LOTR_TMDB_IDS, LOTR_TITLE_KEYS);
  const swCount = countSagaMatches(reviewedMovies, STAR_WARS_TMDB_IDS, STAR_WARS_TITLE_KEYS);
  const bttfCount = countSagaMatches(reviewedMovies, BTTF_TMDB_IDS, BTTF_TITLE_KEYS);
  const jurassicCount = countSagaMatches(reviewedMovies, JURASSIC_TMDB_IDS, JURASSIC_TITLE_KEYS);
  const matrixCount = countSagaMatches(reviewedMovies, MATRIX_TMDB_IDS, MATRIX_TITLE_KEYS);

  const mcuMSet = new Set(MCU_MOVIE_TMDB_IDS);
  const mcuTSet = new Set(MCU_TV_TMDB_IDS);
  const mcuM = new Set(reviewedMovies.map((f) => Number(f.tmdbId)).filter((id) => mcuMSet.has(id))).size;
  const mcuT = new Set(reviewedTv.map((f) => Number(f.tmdbId)).filter((id) => mcuTSet.has(id))).size;
  const mcuCount = mcuM + mcuT;

  const horrorCount = reviewedMovies.filter((f) => (f.genres || []).includes(27)).length;
  const scifiCount = reviewedMovies.filter((f) => (f.genres || []).includes(878) || (f.genres || []).includes(10765)).length;
  const dramaRomCount = reviewedMovies.filter((f) => (f.genres || []).includes(18) || (f.genres || []).includes(10749)).length;
  const animCount = reviewedMovies.filter((f) => (f.genres || []).includes(16)).length;

  const bingeCount = reviewedTv.length;
  const monthCounts = new Map();
  for (const f of reviewed) {
    const w = String(f.watched || "").trim();
    if (w.length >= 7 && w[4] === "-") {
      const ym = w.slice(0, 7);
      monthCounts.set(ym, (monthCounts.get(ym) || 0) + 1);
    }
  }
  const maxMonthlyCount = monthCounts.size ? Math.max(...monthCounts.values()) : 0;
  const fiveStarCount = reviewed.filter((f) => Number(f.rating) >= 5).length;
  const classicCount = reviewedMovies.filter((f) => {
    const y = parseInt(String(f.year || "").trim(), 10);
    return y >= 1888 && y <= 1979;
  }).length;
  const watchlistCount = (allFilms || []).filter((f) => Boolean(f.pending)).length;

  const counts = {
    letterboxd_5: reviewedCount,
    tiktok_50: reviewedCount,
    variety_100: reviewedCount,
    agent_007: bondCount,
    boy_who_lived: hpCount,
    lotr_trilogy: lotrCount,
    star_wars_9: swCount,
    bttf_trilogy: bttfCount,
    jurassic_saga: jurassicCount,
    matrix_saga: matrixCount,
    mcu_complete: mcuCount,
    scream_queen: horrorCount,
    scifi_15: scifiCount,
    drama_romance_15: dramaRomCount,
    animation_15: animCount,
    binge_watcher: bingeCount,
    vip_videoclub: maxMonthlyCount,
    five_star_10: fiveStarCount,
    classic_cinema_10: classicCount,
    watchlist_20: watchlistCount,
  };

  return TROPHIES.map((spec) => {
    const raw = counts[spec.id] || 0;
    const current = Math.min(raw, spec.targetCount);
    return {
      spec,
      current,
      target: spec.targetCount,
      unlocked: current >= spec.targetCount,
      fraction: spec.targetCount > 0 ? Math.min(1, current / spec.targetCount) : 0,
    };
  });
}

export function loadTrophyPlacements() {
  try {
    const raw = localStorage.getItem("cinemapp-trophies");
    if (!raw) return {};
    return JSON.parse(raw) || {};
  } catch {
    return {};
  }
}

export function saveTrophyPlacements(map) {
  try {
    localStorage.setItem("cinemapp-trophies", JSON.stringify(map || {}));
  } catch {
    // ignore
  }
}
