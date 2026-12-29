package com.example.model

import androidx.annotation.DrawableRes
import com.example.R

data class TrophySpec(
    val id: String,
    val title: String,
    val requirement: String,
    @DrawableRes val drawableRes: Int,
    val widthUnits: Float,
    val heightUnits: Float,
    val targetCount: Int,
)

data class TrophyProgress(
    val spec: TrophySpec,
    val current: Int,
    val target: Int,
) {
    val unlocked: Boolean get() = current >= target && target > 0
    val fraction: Float get() = if (target <= 0) 0f else (current.toFloat() / target.toFloat()).coerceIn(0f, 1f)
}

data class TrophyPlacement(
    val trophyId: String,
    val visible: Boolean = true,
    /** -1 means automatic placement between VHS tapes; >= 0 means explicit slot index in the shelf item sequence. */
    val slotIndex: Int = -1,
)

sealed interface ShelfItem {
    data class Tape(val film: Film) : ShelfItem
    data class Trophy(val progress: TrophyProgress, val linearIndex: Int) : ShelfItem
}

object TrophyCatalog {
    const val ID_LETTERBOXD = "letterboxd_5"
    const val ID_TIKTOK = "tiktok_50"
    const val ID_VARIETY = "variety_100"
    const val ID_BOND = "agent_007"
    const val ID_HP = "boy_who_lived"
    const val ID_LOTR = "lotr_trilogy"
    const val ID_STAR_WARS = "star_wars_9"
    const val ID_BTTF = "bttf_trilogy"
    const val ID_JURASSIC = "jurassic_saga"
    const val ID_MATRIX = "matrix_saga"
    const val ID_MCU = "mcu_complete"
    const val ID_HORROR = "scream_queen"
    const val ID_SCIFI = "scifi_15"
    const val ID_DRAMA_ROMANCE = "drama_romance_15"
    const val ID_ANIMATION = "animation_15"
    const val ID_BINGE_WATCHER = "binge_watcher"
    const val ID_VIP_VIDEOCLUB = "vip_videoclub"
    const val ID_FIVE_STAR = "five_star_10"
    const val ID_CLASSIC_CINEMA = "classic_cinema_10"
    const val ID_WATCHLIST = "watchlist_20"

    val JAMES_BOND_TMDB_IDS: List<Int> = listOf(
        646, 657, 658, 660, 667, 668, 681, 253, 682, 691,
        698, 699, 700, 707, 708, 709, 710, 714, 36643, 36669,
        36557, 10764, 37724, 206647, 370172,
    )

    private val JAMES_BOND_TITLE_KEYS: List<Set<String>> = listOf(
        setOf("dr no", "agente 007 contra el dr no", "el satanico dr no"),
        setOf("from russia with love", "desde rusia con amor"),
        setOf("goldfinger", "james bond contra goldfinger"),
        setOf("thunderball", "operacion trueno"),
        setOf("you only live twice", "solo se vive dos veces"),
        setOf("on her majestys secret service", "al servicio secreto de su majestad"),
        setOf("diamonds are forever", "diamantes para la eternidad"),
        setOf("live and let die", "vive y deja morir"),
        setOf("the man with the golden gun", "el hombre de la pistola de oro"),
        setOf("the spy who loved me", "la espia que me amo"),
        setOf("moonraker"),
        setOf("for your eyes only", "solo para sus ojos"),
        setOf("octopussy"),
        setOf("a view to a kill", "panorama para matar"),
        setOf("the living daylights", "alta tension"),
        setOf("licence to kill", "licencia para matar"),
        setOf("goldeneye"),
        setOf("tomorrow never dies", "el manana nunca muere"),
        setOf("the world is not enough", "el mundo nunca es suficiente"),
        setOf("die another day", "muere otro dia"),
        setOf("casino royale"),
        setOf("quantum of solace"),
        setOf("skyfall"),
        setOf("spectre"),
        setOf("no time to die", "sin tiempo para morir"),
    )

    val HARRY_POTTER_TMDB_IDS: List<Int> = listOf(671, 672, 673, 674, 675, 767, 12444, 12445)
    private val HARRY_POTTER_TITLE_KEYS: List<Set<String>> = listOf(
        setOf("piedra filosofal", "philosophers stone", "sorcerers stone"),
        setOf("camara secreta", "chamber of secrets"),
        setOf("prisionero de azkaban", "prisoner of azkaban"),
        setOf("caliz de fuego", "goblet of fire"),
        setOf("orden del fenix", "order of the phoenix"),
        setOf("misterio del principe", "half blood prince", "half-blood prince"),
        setOf("reliquias de la muerte: parte 1", "reliquias de la muerte parte 1", "deathly hallows: part 1", "deathly hallows part 1"),
        setOf("reliquias de la muerte: parte 2", "reliquias de la muerte parte 2", "deathly hallows: part 2", "deathly hallows part 2"),
    )

    val LOTR_TMDB_IDS: List<Int> = listOf(120, 121, 122)
    private val LOTR_TITLE_KEYS: List<Set<String>> = listOf(
        setOf("comunidad del anillo", "fellowship of the ring"),
        setOf("dos torres", "two towers"),
        setOf("retorno del rey", "return of the king"),
    )

    val STAR_WARS_TMDB_IDS: List<Int> = listOf(11, 1891, 1892, 1893, 1894, 1895, 140607, 181808, 181812)
    private val STAR_WARS_TITLE_KEYS: List<Set<String>> = listOf(
        setOf("una nueva esperanza", "a new hope", "guerra de las galaxias"),
        setOf("imperio contraataca", "empire strikes back"),
        setOf("retorno del jedi", "return of the jedi"),
        setOf("amenaza fantasma", "phantom menace"),
        setOf("ataque de los clones", "attack of the clones"),
        setOf("venganza de los sith", "revenge of the sith"),
        setOf("despertar de la fuerza", "force awakens"),
        setOf("ultimos jedi", "last jedi"),
        setOf("ascenso de skywalker", "rise of skywalker"),
    )

    val BTTF_TMDB_IDS: List<Int> = listOf(105, 165, 196)
    private val BTTF_TITLE_KEYS: List<Set<String>> = listOf(
        setOf("regreso al futuro", "back to the future", "volver al futuro"),
        setOf("regreso al futuro ii", "regreso al futuro 2", "back to the future part ii", "volver al futuro ii"),
        setOf("regreso al futuro iii", "regreso al futuro 3", "back to the future part iii", "volver al futuro iii"),
    )

    val JURASSIC_TMDB_IDS: List<Int> = listOf(329, 330, 331)
    private val JURASSIC_TITLE_KEYS: List<Set<String>> = listOf(
        setOf("parque jurasico", "jurassic park"),
        setOf("el mundo perdido", "the lost world"),
        setOf("parque jurasico iii", "jurassic park iii", "jurassic park 3"),
    )

    val MATRIX_TMDB_IDS: List<Int> = listOf(603, 604, 605)
    private val MATRIX_TITLE_KEYS: List<Set<String>> = listOf(
        setOf("the matrix", "matrix"),
        setOf("matrix reloaded"),
        setOf("matrix revolutions"),
    )

    /** Official MCU Movies (37) + Disney+ Marvel Studios Series (12) = 49 titles. */
    val MCU_MOVIE_TMDB_IDS: List<Int> = listOf(
        1726, 1724, 10138, 10195, 1771, 24428, 68721, 76338, 100402, 118340,
        99861, 102899, 271110, 284052, 283995, 315635, 284053, 284054, 299536, 363088,
        299537, 299534, 429617, 497698, 566525, 524434, 634649, 453395, 616037, 505642,
        640146, 447365, 609681, 533535, 822119, 986056, 617126,
    )
    val MCU_TV_TMDB_IDS: List<Int> = listOf(
        85271, 88396, 84958, 91363, 88329, 92749, 92782, 92783, 114472, 122226, 138501, 202555,
    )

    val ALL: List<TrophySpec> = listOf(
        TrophySpec(
            id = ID_LETTERBOXD,
            title = "Reseñador en Letterboxd",
            requirement = "Reseña 5 películas o series (con puntuación y crítica escrita).",
            drawableRes = R.drawable.trophy_tomato,
            widthUnits = 76f,
            heightUnits = 98f,
            targetCount = 5,
        ),
        TrophySpec(
            id = ID_TIKTOK,
            title = "Crítico en TikTok",
            requirement = "Reseña 50 películas o series (con puntuación y crítica escrita).",
            drawableRes = R.drawable.trophy_clapperboard,
            widthUnits = 88f,
            heightUnits = 98f,
            targetCount = 50,
        ),
        TrophySpec(
            id = ID_VARIETY,
            title = "Periodista de Variety",
            requirement = "Reseña 100 películas o series (con puntuación y crítica escrita).",
            drawableRes = R.drawable.trophy_oscar,
            widthUnits = 62f,
            heightUnits = 162f,
            targetCount = 100,
        ),
        TrophySpec(
            id = ID_BOND,
            title = "Agente 007",
            requirement = "Reseña las ${JAMES_BOND_TMDB_IDS.size} películas oficiales de James Bond.",
            drawableRes = R.drawable.trophy_martini,
            widthUnits = 74f,
            heightUnits = 126f,
            targetCount = JAMES_BOND_TMDB_IDS.size,
        ),
        TrophySpec(
            id = ID_HP,
            title = "El niño que sobrevivió",
            requirement = "Reseña las ${HARRY_POTTER_TMDB_IDS.size} películas de la saga principal de Harry Potter.",
            drawableRes = R.drawable.trophy_snitch,
            widthUnits = 102f,
            heightUnits = 76f,
            targetCount = HARRY_POTTER_TMDB_IDS.size,
        ),
        TrophySpec(
            id = ID_LOTR,
            title = "Un Anillo para gobernarlos a todos",
            requirement = "Reseña la trilogía de El Señor de los Anillos.",
            drawableRes = R.drawable.trophy_one_ring,
            widthUnits = 80f,
            heightUnits = 96f,
            targetCount = LOTR_TMDB_IDS.size,
        ),
        TrophySpec(
            id = ID_STAR_WARS,
            title = "Que la Fuerza te acompañe",
            requirement = "Reseña las 9 películas de la saga Skywalker de Star Wars.",
            drawableRes = R.drawable.trophy_lightsaber,
            widthUnits = 66f,
            heightUnits = 138f,
            targetCount = STAR_WARS_TMDB_IDS.size,
        ),
        TrophySpec(
            id = ID_BTTF,
            title = "¿Carreteras? A donde vamos no necesitamos carreteras",
            requirement = "Reseña la trilogía de Regreso al Futuro.",
            drawableRes = R.drawable.trophy_flux_capacitor,
            widthUnits = 78f,
            heightUnits = 104f,
            targetCount = BTTF_TMDB_IDS.size,
        ),
        TrophySpec(
            id = ID_JURASSIC,
            title = "Bienvenido a Jurassic Park",
            requirement = "Reseña la trilogía clásica de Jurassic Park.",
            drawableRes = R.drawable.trophy_amber_mosquito,
            widthUnits = 74f,
            heightUnits = 108f,
            targetCount = JURASSIC_TMDB_IDS.size,
        ),
        TrophySpec(
            id = ID_MATRIX,
            title = "El elegido",
            requirement = "Reseña la trilogía original de Matrix.",
            drawableRes = R.drawable.trophy_matrix_pills,
            widthUnits = 92f,
            heightUnits = 72f,
            targetCount = MATRIX_TMDB_IDS.size,
        ),
        TrophySpec(
            id = ID_MCU,
            title = "Vengadores, reuníos",
            requirement = "Reseña todas las películas y series del UCM (${MCU_MOVIE_TMDB_IDS.size + MCU_TV_TMDB_IDS.size} títulos).",
            drawableRes = R.drawable.trophy_infinity_gauntlet,
            widthUnits = 72f,
            heightUnits = 134f,
            targetCount = MCU_MOVIE_TMDB_IDS.size + MCU_TV_TMDB_IDS.size,
        ),
        TrophySpec(
            id = ID_HORROR,
            title = "Scream Queen",
            requirement = "Reseña 15 películas de Terror.",
            drawableRes = R.drawable.trophy_ghostface,
            widthUnits = 74f,
            heightUnits = 112f,
            targetCount = 15,
        ),
        TrophySpec(
            id = ID_SCIFI,
            title = "Un viaje por el tiempo",
            requirement = "Reseña 15 películas de Ciencia Ficción.",
            drawableRes = R.drawable.trophy_delorean,
            widthUnits = 112f,
            heightUnits = 74f,
            targetCount = 15,
        ),
        TrophySpec(
            id = ID_DRAMA_ROMANCE,
            title = "Nuestro amor puede hacer todo lo que nos propongamos",
            requirement = "Reseña 15 películas de Drama o Romance.",
            drawableRes = R.drawable.trophy_heart_of_ocean,
            widthUnits = 78f,
            heightUnits = 112f,
            targetCount = 15,
        ),
        TrophySpec(
            id = ID_ANIMATION,
            title = "Alma de la Animación",
            requirement = "Reseña 15 películas de Animación.",
            drawableRes = R.drawable.trophy_pixar_lamp,
            widthUnits = 84f,
            heightUnits = 116f,
            targetCount = 15,
        ),
        TrophySpec(
            id = ID_BINGE_WATCHER,
            title = "Binge-Watcher",
            requirement = "Reseña 10 series (con puntuación y crítica escrita).",
            drawableRes = R.drawable.trophy_heisenberg,
            widthUnits = 112f,
            heightUnits = 68f,
            targetCount = 10,
        ),
        TrophySpec(
            id = ID_VIP_VIDEOCLUB,
            title = "Cliente VIP del videoclub",
            requirement = "Ve y reseña 10 títulos en un mismo mes.",
            drawableRes = R.drawable.trophy_popcorn,
            widthUnits = 82f,
            heightUnits = 112f,
            targetCount = 10,
        ),
        TrophySpec(
            id = ID_FIVE_STAR,
            title = "Exigente de paladar fino",
            requirement = "Reseña 10 títulos con una puntuación de 5.0 ★.",
            drawableRes = R.drawable.trophy_walk_of_fame,
            widthUnits = 84f,
            heightUnits = 98f,
            targetCount = 10,
        ),
        TrophySpec(
            id = ID_CLASSIC_CINEMA,
            title = "Viajero del Cine Clásico",
            requirement = "Reseña 10 películas estrenadas antes de 1980.",
            drawableRes = R.drawable.trophy_projector,
            widthUnits = 86f,
            heightUnits = 114f,
            targetCount = 10,
        ),
        TrophySpec(
            id = ID_WATCHLIST,
            title = "Devorador de Pendientes",
            requirement = "Acumula 20 o más títulos en tu lista de Pendientes.",
            drawableRes = R.drawable.trophy_vhs_tape,
            widthUnits = 96f,
            heightUnits = 80f,
            targetCount = 20,
        ),
    )

    fun isReviewed(film: Film): Boolean =
        !film.isPending && film.rating > 0f && film.review.trim().isNotEmpty()

    private fun countSagaMatches(
        reviewedMovies: List<Film>,
        tmdbIds: List<Int>,
        titleKeys: List<Set<String>>,
    ): Int {
        val matched = HashSet<Int>()
        for (f in reviewedMovies) {
            val tid = f.tmdbId
            if (tid != null) {
                val idx = tmdbIds.indexOf(tid)
                if (idx >= 0) {
                    matched.add(idx)
                    continue
                }
            }
            val norm = VhsCatalog.normalizeText(f.title).replace("[^a-z0-9:\\s]".toRegex(), "").trim()
            if (norm.isNotEmpty()) {
                for (i in titleKeys.indices) {
                    if (i in matched) continue
                    if (titleKeys[i].any { kw -> norm.contains(kw) }) {
                        matched.add(i)
                        break
                    }
                }
            }
        }
        return matched.size
    }

    fun evaluateAll(allFilms: List<Film>): List<TrophyProgress> {
        val reviewed = allFilms.filter { isReviewed(it) }
        val reviewedCount = reviewed.size
        val reviewedMovies = reviewed.filter { it.type == "movie" }
        val reviewedTv = reviewed.filter { it.type == "tv" }

        val bondCount = countSagaMatches(reviewedMovies, JAMES_BOND_TMDB_IDS, JAMES_BOND_TITLE_KEYS)
        val hpCount = countSagaMatches(reviewedMovies, HARRY_POTTER_TMDB_IDS, HARRY_POTTER_TITLE_KEYS)
        val lotrCount = countSagaMatches(reviewedMovies, LOTR_TMDB_IDS, LOTR_TITLE_KEYS)
        val swCount = countSagaMatches(reviewedMovies, STAR_WARS_TMDB_IDS, STAR_WARS_TITLE_KEYS)
        val bttfCount = countSagaMatches(reviewedMovies, BTTF_TMDB_IDS, BTTF_TITLE_KEYS)
        val jurassicCount = countSagaMatches(reviewedMovies, JURASSIC_TMDB_IDS, JURASSIC_TITLE_KEYS)
        val matrixCount = countSagaMatches(reviewedMovies, MATRIX_TMDB_IDS, MATRIX_TITLE_KEYS)

        val mcuMovieSet = MCU_MOVIE_TMDB_IDS.toHashSet()
        val mcuTvSet = MCU_TV_TMDB_IDS.toHashSet()
        val mcuMatchedMovies = reviewedMovies.mapNotNull { it.tmdbId }.filter { it in mcuMovieSet }.toSet().size
        val mcuMatchedTv = reviewedTv.mapNotNull { it.tmdbId }.filter { it in mcuTvSet }.toSet().size
        val mcuCount = mcuMatchedMovies + mcuMatchedTv

        val horrorCount = reviewedMovies.count { it.genres.contains(27) }
        val scifiCount = reviewedMovies.count { it.genres.contains(878) || it.genres.contains(10765) }
        val dramaRomCount = reviewedMovies.count { it.genres.contains(18) || it.genres.contains(10749) }
        val animCount = reviewedMovies.count { it.genres.contains(16) }

        val bingeCount = reviewedTv.size
        val maxMonthlyCount = reviewed
            .mapNotNull { f ->
                val w = f.watched.orEmpty().trim()
                if (w.length >= 7 && w[4] == '-') w.substring(0, 7) else null
            }
            .groupingBy { it }
            .eachCount()
            .values
            .maxOrNull() ?: 0
        val fiveStarCount = reviewed.count { it.rating >= 5f }
        val classicCount = reviewedMovies.count {
            val y = it.year.orEmpty().trim().toIntOrNull() ?: 0
            y in 1888..1979
        }
        val watchlistCount = allFilms.count { it.isPending }

        return ALL.map { spec ->
            val current = when (spec.id) {
                ID_LETTERBOXD, ID_TIKTOK, ID_VARIETY -> reviewedCount
                ID_BOND -> bondCount
                ID_HP -> hpCount
                ID_LOTR -> lotrCount
                ID_STAR_WARS -> swCount
                ID_BTTF -> bttfCount
                ID_JURASSIC -> jurassicCount
                ID_MATRIX -> matrixCount
                ID_MCU -> mcuCount
                ID_HORROR -> horrorCount
                ID_SCIFI -> scifiCount
                ID_DRAMA_ROMANCE -> dramaRomCount
                ID_ANIMATION -> animCount
                ID_BINGE_WATCHER -> bingeCount
                ID_VIP_VIDEOCLUB -> maxMonthlyCount
                ID_FIVE_STAR -> fiveStarCount
                ID_CLASSIC_CINEMA -> classicCount
                ID_WATCHLIST -> watchlistCount
                else -> 0
            }
            TrophyProgress(
                spec = spec,
                current = current.coerceAtMost(spec.targetCount),
                target = spec.targetCount,
            )
        }
    }

    fun byId(id: String): TrophySpec? = ALL.firstOrNull { it.id == id }
}
