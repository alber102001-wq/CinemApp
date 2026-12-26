package com.example.model

import androidx.annotation.FontRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.sin

@Keep
@IgnoreExtraProperties
data class Film(
    @DocumentId
    val id: String = "",
    val type: String = "movie", // "movie" or "tv"
    val title: String = "",
    val year: String? = null,
    val rating: Float = 0f,
    val review: String = "",
    val watched: String? = null, // YYYY-MM-DD
    val addedAt: Long = 0L,
    val pos: Long = 0L,
    val tmdbId: Int? = null,
    val mt: String? = null,
    val posterPath: String? = null,
    val poster: String? = null, // base64 data URL for manual posters
    val logoPath: String? = null,
    val director: String? = null,
    val cast: List<String> = emptyList(),
    val genres: List<Int> = emptyList(),
    val arch: String? = null,
    val font: Int? = null,
    val scheme: Int? = null,
    val detail: Boolean? = null,
    val fx: Float? = null,
    val fy: Float? = null,
    val seed: Int? = null,
    val v: Int = 0,
    val enr: Int? = null,
    val pending: Boolean = false,
) {
    val isPending: Boolean
        get() = pending || (rating <= 0f && watched.isNullOrBlank())

    val isFiveStarBadgeEligible: Boolean
        get() = !isPending && rating >= 4.5f

    val watchedYear: String
        get() = watched?.take(4).orEmpty()

    /** Compact deterministic signature of all visual properties affecting spine & front cover rendering */
    fun artSignature(): String {
        val raw = buildString {
            append(title).append('|')
            append(year.orEmpty()).append('|')
            append(director.orEmpty()).append('|')
            append(cast.joinToString(",")).append('|')
            append(genres.joinToString(",")).append('|')
            append(posterPath.orEmpty()).append('|')
            append(logoPath.orEmpty()).append('|')
            append(poster?.hashCode() ?: 0).append('|')
            append(arch.orEmpty()).append('|')
            append(font ?: -1).append('|')
            append(scheme ?: -1).append('|')
            append(detail?.toString().orEmpty()).append('|')
            append(fx?.toString().orEmpty()).append('|')
            append(fy?.toString().orEmpty()).append('|')
            append(seed ?: 0).append('|')
            append(if (isPending) 1 else 0).append('|')
            append(v)
        }
        return VhsCatalog.hashStr(raw).toString(36)
    }

    fun toFirestoreCreateMap(userId: String): Map<String, Any> = buildMap {
        put("userId", userId)
        put("type", if (type == "tv") "tv" else "movie")
        put("title", title.trim().take(300).ifBlank { "Sin título" })
        put("rating", rating.coerceIn(0f, 5f).toDouble())
        put("review", review.take(5000))
        put("addedAt", addedAt.coerceAtLeast(0L))
        put("pos", pos.coerceAtLeast(0L))
        put("v", v.coerceAtLeast(0))
        put("pending", pending)
        put("cast", cast.filter { it.isNotBlank() }.take(10))
        put("genres", genres.take(20))
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())

        year?.takeIf { it.isNotBlank() }?.take(16)?.let { put("year", it) }
        watched?.takeIf { it.isNotBlank() }?.take(32)?.let { put("watched", it) }
        tmdbId?.takeIf { it > 0 }?.let { put("tmdbId", it) }
        mt?.takeIf { it == "movie" || it == "tv" }?.let { put("mt", it) }
        posterPath?.takeIf { it.isNotBlank() }?.take(500)?.let { put("posterPath", it) }
        poster?.takeIf { it.isNotBlank() && it.length <= 250_000 }?.let { put("poster", it) }
        logoPath?.takeIf { it.isNotBlank() }?.take(500)?.let { put("logoPath", it) }
        director?.takeIf { it.isNotBlank() }?.take(200)?.let { put("director", it) }
        arch?.takeIf { it.isNotBlank() }?.take(40)?.let { put("arch", it) }
        font?.takeIf { it in -1..100 }?.let { put("font", it) }
        scheme?.takeIf { it in -1..10 }?.let { put("scheme", it) }
        detail?.let { put("detail", it) }
        fx?.coerceIn(0f, 1f)?.toDouble()?.let { put("fx", it) }
        fy?.coerceIn(0f, 1f)?.toDouble()?.let { put("fy", it) }
        seed?.coerceAtLeast(0)?.let { put("seed", it) }
        enr?.coerceIn(0, 10)?.let { put("enr", it) }
    }

    fun toFirestoreUpdateMap(old: Film): Map<String, Any> = buildMap {
        val normType = if (type == "tv") "tv" else "movie"
        val oldType = if (old.type == "tv") "tv" else "movie"
        if (normType != oldType) put("type", normType)

        val normTitle = title.trim().take(300).ifBlank { "Sin título" }
        val oldTitle = old.title.trim().take(300).ifBlank { "Sin título" }
        if (normTitle != oldTitle) put("title", normTitle)

        val normRating = rating.coerceIn(0f, 5f).toDouble()
        if (normRating != old.rating.coerceIn(0f, 5f).toDouble()) put("rating", normRating)

        val normReview = review.take(5000)
        if (normReview != old.review.take(5000)) put("review", normReview)

        val normPos = pos.coerceAtLeast(0L)
        if (normPos != old.pos.coerceAtLeast(0L)) put("pos", normPos)

        val normV = v.coerceAtLeast(0)
        if (normV != old.v.coerceAtLeast(0)) put("v", normV)

        if (pending != old.pending) put("pending", pending)

        val normCast = cast.filter { it.isNotBlank() }.take(10)
        val oldCast = old.cast.filter { it.isNotBlank() }.take(10)
        if (normCast != oldCast) put("cast", normCast)

        val normGenres = genres.take(20)
        if (normGenres != old.genres.take(20)) put("genres", normGenres)

        fun <T : Any> putOptionalDiff(key: String, newVal: T?, oldVal: T?) {
            if (newVal != oldVal) {
                put(key, newVal ?: FieldValue.delete())
            }
        }

        putOptionalDiff("year", year?.takeIf { it.isNotBlank() }?.take(16), old.year?.takeIf { it.isNotBlank() }?.take(16))
        putOptionalDiff("watched", watched?.takeIf { it.isNotBlank() }?.take(32), old.watched?.takeIf { it.isNotBlank() }?.take(32))
        putOptionalDiff("tmdbId", tmdbId?.takeIf { it > 0 }, old.tmdbId?.takeIf { it > 0 })
        putOptionalDiff("mt", mt?.takeIf { it == "movie" || it == "tv" }, old.mt?.takeIf { it == "movie" || it == "tv" })
        putOptionalDiff("posterPath", posterPath?.takeIf { it.isNotBlank() }?.take(500), old.posterPath?.takeIf { it.isNotBlank() }?.take(500))
        putOptionalDiff("poster", poster?.takeIf { it.isNotBlank() && it.length <= 250_000 }, old.poster?.takeIf { it.isNotBlank() && it.length <= 250_000 })
        putOptionalDiff("logoPath", logoPath?.takeIf { it.isNotBlank() }?.take(500), old.logoPath?.takeIf { it.isNotBlank() }?.take(500))
        putOptionalDiff("director", director?.takeIf { it.isNotBlank() }?.take(200), old.director?.takeIf { it.isNotBlank() }?.take(200))
        putOptionalDiff("arch", arch?.takeIf { it.isNotBlank() }?.take(40), old.arch?.takeIf { it.isNotBlank() }?.take(40))
        putOptionalDiff("font", font?.takeIf { it in -1..100 }, old.font?.takeIf { it in -1..100 })
        putOptionalDiff("scheme", scheme?.takeIf { it in -1..10 }, old.scheme?.takeIf { it in -1..10 })
        putOptionalDiff("detail", detail, old.detail)
        putOptionalDiff("fx", fx?.coerceIn(0f, 1f)?.toDouble(), old.fx?.coerceIn(0f, 1f)?.toDouble())
        putOptionalDiff("fy", fy?.coerceIn(0f, 1f)?.toDouble(), old.fy?.coerceIn(0f, 1f)?.toDouble())
        putOptionalDiff("seed", seed?.coerceAtLeast(0), old.seed?.coerceAtLeast(0))
        putOptionalDiff("enr", enr?.coerceIn(0, 10), old.enr?.coerceIn(0, 10))

        if (isNotEmpty()) {
            put("updatedAt", FieldValue.serverTimestamp())
        }
    }

    fun toJson(stripPosterIfPathExists: Boolean = false): JSONObject = JSONObject().apply {
        put("id", id)
        put("type", type)
        put("title", title)
        if (!year.isNullOrBlank()) put("year", year)
        put("rating", rating.toDouble())
        if (review.isNotBlank()) put("review", review)
        if (!watched.isNullOrBlank()) put("watched", watched) else put("watched", JSONObject.NULL)
        put("addedAt", addedAt)
        put("pos", pos)
        if (tmdbId != null) put("tmdbId", tmdbId)
        if (!mt.isNullOrBlank()) put("mt", mt)
        if (!posterPath.isNullOrBlank()) put("posterPath", posterPath)
        if (!poster.isNullOrBlank() && (!stripPosterIfPathExists || posterPath.isNullOrBlank())) {
            put("poster", poster)
        }
        if (!logoPath.isNullOrBlank()) put("logoPath", logoPath)
        if (!director.isNullOrBlank()) put("director", director)
        if (cast.isNotEmpty()) put("cast", JSONArray(cast))
        if (genres.isNotEmpty()) put("genres", JSONArray(genres))
        if (!arch.isNullOrBlank()) put("arch", arch)
        if (font != null) put("font", font)
        if (scheme != null) put("scheme", scheme)
        if (detail != null) put("detail", detail)
        if (fx != null) put("fx", fx.toDouble())
        if (fy != null) put("fy", fy.toDouble())
        if (seed != null) put("seed", seed)
        if (v != 0) put("v", v)
        if (enr != null) put("enr", enr)
        if (pending) put("pending", true)
    }

    companion object {
        fun normalizeDocId(rawId: String): String {
            val cleaned = rawId.replace("[^a-zA-Z0-9_-]".toRegex(), "_").take(128)
            return cleaned.ifBlank { "f_" + System.currentTimeMillis().toString(36) }
        }

        fun fromFirestoreSnapshot(doc: DocumentSnapshot): Film? {
            if (!doc.exists()) return null
            val b = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            val castRaw = doc.get("cast", b) as? List<*>
            val castList = castRaw?.mapNotNull { (it as? String)?.takeIf { s -> s.isNotBlank() } }.orEmpty()
            val genresRaw = doc.get("genres", b) as? List<*>
            val genresList = genresRaw?.mapNotNull { (it as? Number)?.toInt() }.orEmpty()
            val addedVal = (doc.get("addedAt", b) as? Number)?.toLong() ?: 0L
            fun cleanStr(field: String): String? =
                doc.getString(field)?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }

            return Film(
                id = doc.id,
                type = (doc.getString("type") ?: "movie").let { if (it == "tv") "tv" else "movie" },
                title = doc.getString("title") ?: "",
                year = cleanStr("year"),
                rating = (doc.get("rating", b) as? Number)?.toFloat() ?: 0f,
                review = doc.getString("review") ?: "",
                watched = cleanStr("watched"),
                addedAt = addedVal,
                pos = (doc.get("pos", b) as? Number)?.toLong() ?: addedVal,
                tmdbId = (doc.get("tmdbId", b) as? Number)?.toInt(),
                mt = cleanStr("mt")?.takeIf { it == "movie" || it == "tv" },
                posterPath = cleanStr("posterPath"),
                poster = cleanStr("poster"),
                logoPath = cleanStr("logoPath"),
                director = cleanStr("director"),
                cast = castList,
                genres = genresList,
                arch = cleanStr("arch"),
                font = (doc.get("font", b) as? Number)?.toInt(),
                scheme = (doc.get("scheme", b) as? Number)?.toInt(),
                detail = doc.getBoolean("detail"),
                fx = (doc.get("fx", b) as? Number)?.toFloat(),
                fy = (doc.get("fy", b) as? Number)?.toFloat(),
                seed = (doc.get("seed", b) as? Number)?.toInt(),
                v = (doc.get("v", b) as? Number)?.toInt() ?: 0,
                enr = (doc.get("enr", b) as? Number)?.toInt(),
                pending = doc.getBoolean("pending") ?: false,
            )
        }

        fun fromJson(obj: JSONObject): Film {
            val rawCastArr = obj.optJSONArray("cast")
            val castList = buildList {
                if (rawCastArr != null) {
                    for (i in 0 until minOf(rawCastArr.length(), 10)) {
                        val s = rawCastArr.optString(i).trim()
                        if (s.isNotBlank()) add(s.take(120))
                    }
                }
            }
            val genresArr = obj.optJSONArray("genres")
            val genresList = buildList {
                if (genresArr != null) {
                    for (i in 0 until minOf(genresArr.length(), 20)) {
                        val gid = genresArr.optInt(i, -1)
                        if (gid > 0) add(gid)
                    }
                }
            }
            val watchedRaw = if (obj.isNull("watched")) null else obj.optString("watched").trim().takeIf { it.isNotBlank() && it != "null" }?.take(32)
            val rawRating = obj.optDouble("rating", 0.0).toFloat()
            val ratingVal = if (rawRating.isNaN()) 0f else rawRating.coerceIn(0f, 5f)
            val pendingFlag = obj.optBoolean("pending", false)
            val idVal = normalizeDocId(
                obj.optString("id").ifBlank {
                    "f" + System.currentTimeMillis().toString(36)
                }
            )
            val addedVal = obj.optLong("addedAt", System.currentTimeMillis()).coerceAtLeast(0L)
            val rawPos = obj.optLong("pos", addedVal).coerceAtLeast(0L)
            val rawType = obj.optString("type", "movie").trim()
            val normType = if (rawType == "tv") "tv" else "movie"
            val rawTitle = obj.optString("title", "").trim().take(300).ifBlank { "Sin título" }
            val rawPoster = if (obj.isNull("poster")) null else obj.optString("poster").trim()
                .takeIf { it.startsWith("data:image/", ignoreCase = true) && it.length <= 250_000 }
            val rawMt = if (obj.isNull("mt")) null else obj.optString("mt").trim().takeIf { it == "movie" || it == "tv" }
            return Film(
                id = idVal,
                type = normType,
                title = rawTitle,
                year = if (obj.isNull("year")) null else obj.optString("year").trim().takeIf { it.isNotBlank() && it != "null" }?.take(16),
                rating = ratingVal,
                review = obj.optString("review", "").take(5000),
                watched = watchedRaw,
                addedAt = addedVal,
                pos = rawPos,
                tmdbId = if (obj.has("tmdbId") && !obj.isNull("tmdbId")) obj.optInt("tmdbId").takeIf { it > 0 } else null,
                mt = rawMt,
                posterPath = if (obj.isNull("posterPath")) null else obj.optString("posterPath").trim().takeIf { it.isNotBlank() && it != "null" }?.take(500),
                poster = rawPoster,
                logoPath = if (obj.isNull("logoPath")) null else obj.optString("logoPath").trim().takeIf { it.isNotBlank() && it != "null" }?.take(500),
                director = if (obj.isNull("director")) null else obj.optString("director").trim().takeIf { it.isNotBlank() && it != "null" }?.take(200),
                cast = castList,
                genres = genresList,
                arch = if (obj.isNull("arch")) null else obj.optString("arch").trim().takeIf { it.isNotBlank() && it != "null" }?.take(40),
                font = if (obj.has("font") && !obj.isNull("font")) obj.optInt("font").takeIf { it in -1..100 } else null,
                scheme = if (obj.has("scheme") && !obj.isNull("scheme")) obj.optInt("scheme").takeIf { it in -1..10 } else null,
                detail = if (obj.has("detail") && !obj.isNull("detail")) obj.optBoolean("detail") else null,
                fx = if (obj.has("fx") && !obj.isNull("fx")) obj.optDouble("fx").toFloat().takeIf { !it.isNaN() }?.coerceIn(0f, 1f) else null,
                fy = if (obj.has("fy") && !obj.isNull("fy")) obj.optDouble("fy").toFloat().takeIf { !it.isNaN() }?.coerceIn(0f, 1f) else null,
                seed = if (obj.has("seed") && !obj.isNull("seed")) obj.optInt("seed").coerceAtLeast(0) else null,
                v = obj.optInt("v", 0).coerceAtLeast(0),
                enr = if (obj.has("enr") && !obj.isNull("enr")) obj.optInt("enr").coerceIn(0, 10) else null,
                pending = pendingFlag,
            )
        }
    }
}

enum class SortOrder(val key: String, val label: String) {
    ADDED("added", "Añadidas"),
    WATCHED_DESC("wd", "Fecha de visionado"),
    RATING_DESC("rd", "Mejor nota"),
    RATING_ASC("ra", "Peor nota"),
    TITLE_AZ("az", "Título A–Z"),
    BY_GENRE("genre", "Por género"),
    MANUAL("man", "Manual");

    companion object {
        fun fromKey(key: String?): SortOrder =
            entries.firstOrNull { it.key == key } ?: ADDED
    }
}

data class FontSpec(val name: String, @FontRes val resId: Int, val weight: Int = 400)

data class ArchSpec(
    val key: String,
    val label: String,
    val fonts: List<Int>,
    val track: Float,
    val pairs: List<Pair<String, String>>,
    val eff: List<String>,
)

data class TiltInfo(val angleDeg: Float, val extraWidth: Float)

data class TmdbSearchResult(
    val id: Int,
    val mediaType: String,
    val title: String,
    val year: String?,
    val posterPath: String?,
)

data class TmdbDetailsResult(
    val tmdbId: Int,
    val mt: String,
    val posterPath: String?,
    val logoPath: String?,
    val director: String?,
    val cast: List<String>,
    val genres: List<Int>,
    val year: String?,
)

object VhsCatalog {
    const val ART_VERSION = 8 // remove bottom circle & triangle chips; photorealistic fractal-fibrous wear & 6 distinct VHS spine editions
    const val WOOD_VERSION = 6 // physically lit plaster wall + per-pixel exposed aged solid wood crown & planks (zero milky fog overlays)
    const val DEFAULT_AUTHOR = "Alberto Pérez Agúndez"

    val FONTS: List<FontSpec> = listOf(
        FontSpec("Bebas Neue", R.font.bebas_neue, 400),
        FontSpec("Anton", R.font.anton, 400),
        FontSpec("Alfa Slab One", R.font.alfa_slab_one, 400),
        FontSpec("Abril Fatface", R.font.abril_fatface, 400),
        FontSpec("Playfair Display", R.font.playfair_display, 900),
        FontSpec("Cinzel", R.font.cinzel, 900),
        FontSpec("Special Elite", R.font.special_elite, 400),
        FontSpec("Permanent Marker", R.font.permanent_marker, 400),
        FontSpec("Creepster", R.font.creepster, 400),
        FontSpec("Rye", R.font.rye, 400),
        FontSpec("Bungee", R.font.bungee, 400),
        FontSpec("Staatliches", R.font.staatliches, 400),
        FontSpec("Black Ops One", R.font.black_ops_one, 400),
        FontSpec("Righteous", R.font.righteous, 400),
        FontSpec("Oswald", R.font.oswald, 700),
        FontSpec("Archivo Black", R.font.archivo_black, 400),
        FontSpec("Pirata One", R.font.pirata_one, 400),
        FontSpec("Rubik Mono One", R.font.rubik_mono_one, 400),
        FontSpec("Orbitron", R.font.orbitron, 700),
        FontSpec("Michroma", R.font.michroma, 400),
        FontSpec("Syncopate", R.font.syncopate, 700),
        FontSpec("Josefin Sans", R.font.josefin_sans, 700),
        FontSpec("Cormorant Garamond", R.font.cormorant_garamond, 700),
        FontSpec("Limelight", R.font.limelight, 400),
        FontSpec("Bangers", R.font.bangers, 400),
        FontSpec("Lilita One", R.font.lilita_one, 400),
        FontSpec("Faster One", R.font.faster_one, 400),
        FontSpec("Stardos Stencil", R.font.stardos_stencil, 700),
        FontSpec("UnifrakturCook", R.font.unifrakturmaguntia, 700),
        FontSpec("Great Vibes", R.font.great_vibes, 400),
        FontSpec("Nosifer", R.font.nosifer, 400),
        FontSpec("Fascinate", R.font.fascinate, 400),
        FontSpec("Shrikhand", R.font.shrikhand, 400),
        FontSpec("Bowlby One", R.font.bowlby_one, 400),
        FontSpec("Gloria Hallelujah", R.font.gloria_hallelujah, 400),
        FontSpec("Vast Shadow", R.font.vast_shadow, 400),
        FontSpec("Fredericka the Great", R.font.fredericka_the_great, 400),
        FontSpec("Teko", R.font.teko, 700),
        FontSpec("Barlow Condensed", R.font.barlow_condensed, 800),
        FontSpec("Big Shoulders Display", R.font.big_shoulders_display, 900),
        FontSpec("Monoton", R.font.monoton, 400),
    )

    val SCHEMES = listOf("Negro / del estilo", "Color de la peli", "Crema", "Con imagen")

    val ARCH: Map<String, ArchSpec> = linkedMapOf(
        "horror" to ArchSpec("horror", "Terror", listOf(8, 16, 30, 1, 2, 28, 6), 0.04f, listOf("#111111" to "#cf3027", "#0d0d0d" to "#f1e2bd", "#7a1410" to "#f1e2bd", "#14110d" to "#f2c230"), listOf("cracked", "shadow", "plain")),
        "scifi" to ArchSpec("scifi", "Ciencia ficción", listOf(19, 20, 21, 18), 0.2f, listOf("#0b1018" to "#dfe8f2", "#0f1b2e" to "#9fd0ff", "#050505" to "#f1f1f1", "#1a1f28" to "#ffcf8a"), listOf("plain", "shadow")),
        "retro80" to ArchSpec("retro80", "Años 80 / neón", listOf(26, 17, 40, 18), 0.06f, listOf("#1a0b2e" to "#ff4fd8", "#0a1030" to "#3de2ff", "#2a0a3a" to "#ffd23f"), listOf("chromatic", "shadow")),
        "drama" to ArchSpec("drama", "Drama", listOf(4, 5, 22, 3, 11), 0.05f, listOf("#e4d5ac" to "#2a1a10", "#15130f" to "#e9dcc0", "#14202f" to "#e9dcc0", "#3a1018" to "#e9dcc0"), listOf("plain", "shadow")),
        "action" to ArchSpec("action", "Acción", listOf(1, 12, 27, 38, 39, 37), 0.03f, listOf("#17110c" to "#ff6a1a", "#17110c" to "#f1e2bd", "#8a1a12" to "#f1e2bd", "#0e1a2a" to "#f2c230"), listOf("shadow", "chromatic", "cracked")),
        "comedy" to ArchSpec("comedy", "Comedia", listOf(24, 25, 13, 10, 32, 33, 34), 0.02f, listOf("#f2c230" to "#1b1410", "#ff7a3d" to "#fff3d0", "#3bb3b0" to "#fff3d0", "#e84a7a" to "#fff3d0"), listOf("shadow", "plain")),
        "anim" to ArchSpec("anim", "Animación", listOf(25, 10, 24, 33, 13), 0.02f, listOf("#3a8fe0" to "#fff6c8", "#f2c230" to "#c0261e", "#59b85a" to "#fff6c8", "#e84a7a" to "#fff6c8"), listOf("shadow", "plain")),
        "western" to ArchSpec("western", "Western", listOf(9, 2, 6, 35), 0.04f, listOf("#c9a468" to "#3b2210", "#2b1a0e" to "#e9cf9a", "#8a3a1a" to "#f1dfb0"), listOf("cracked", "shadow")),
        "fantasy" to ArchSpec("fantasy", "Fantasía / aventura", listOf(5, 16, 28, 36, 22), 0.08f, listOf("#12261c" to "#e5c76b", "#26142f" to "#e5c76b", "#14110d" to "#e5c76b"), listOf("shadow", "plain")),
        "romance" to ArchSpec("romance", "Romance", listOf(29, 3, 4, 22, 32), 0.04f, listOf("#e9c4c0" to "#7a1f35", "#4a1020" to "#f4d6cf", "#efe0c8" to "#a8223c"), listOf("plain", "shadow")),
        "thriller" to ArchSpec("thriller", "Suspense / crimen", listOf(6, 0, 1, 15, 11), 0.06f, listOf("#0d0d0d" to "#eeeeee", "#0d0d0d" to "#d9332a", "#2a2d30" to "#eeeeee", "#e4d5ac" to "#111111"), listOf("cracked", "plain")),
        "war" to ArchSpec("war", "Bélica / histórica", listOf(27, 12, 4, 5), 0.05f, listOf("#2b2f1d" to "#d8cf9c", "#b9a97a" to "#1e1c12", "#17140f" to "#d8cf9c"), listOf("cracked", "shadow")),
        "classic" to ArchSpec("classic", "Clásico", listOf(23, 4, 5, 36), 0.07f, listOf("#101010" to "#e8e0c8", "#e4d5ac" to "#7a1a14"), listOf("shadow", "plain")),
        "doc" to ArchSpec("doc", "Documental / música", listOf(11, 14, 0, 22), 0.05f, listOf("#15130f" to "#f1e2bd", "#e4d5ac" to "#1b1410", "#1f3a63" to "#f1e2bd"), listOf("plain")),
    )

    val GENRE_NAMES: Map<Int, String> = mapOf(
        28 to "Acción",
        12 to "Aventura",
        16 to "Animación",
        35 to "Comedia",
        80 to "Crimen",
        99 to "Documental",
        18 to "Drama",
        10751 to "Familia",
        14 to "Fantasía",
        36 to "Historia",
        27 to "Terror",
        10402 to "Música",
        9648 to "Misterio",
        10749 to "Romance",
        878 to "Ciencia ficción",
        10770 to "Película de TV",
        53 to "Suspense",
        10752 to "Bélica",
        37 to "Western",
        10759 to "Acción y aventura",
        10762 to "Infantil",
        10763 to "Noticias",
        10764 to "Reality",
        10765 to "Ciencia ficción y fantasía",
        10766 to "Telenovela",
        10767 to "Talk show",
        10768 to "Guerra y política",
    )

    fun hashStr(s: String): Long {
        var h = 2166136261L
        for (ch in s) {
            h = h xor ch.code.toLong()
            h = (h * 16777619L) and 0xFFFFFFFFL
        }
        return h and 0xFFFFFFFFL
    }

    fun rng(seedInput: Long): () -> Float {
        var a = seedInput.toInt()
        return {
            a += 0x6D2B79F5
            var t = (a xor (a ushr 15)) * (1 or a)
            t = (t + (t xor (t ushr 7)) * (61 or t)) xor t
            val u = (t xor (t ushr 14)).toLong() and 0xFFFFFFFFL
            u.toFloat() / 4294967296f
        }
    }

    fun spineWidth(f: Film): Int = 40 + (hashStr(f.id) % 7L).toInt()

    fun tiltOf(f: Film): TiltInfo? {
        val h = hashStr(f.id + "t")
        if ((h % 9L) != 0L) return null
        val mag = 1 + ((h shr 4) % 3L).toInt()
        val sign = if (((h shr 8) % 2L) != 0L) 1 else -1
        val a = (mag * sign).toFloat()
        val ex = 300f * sin(Math.toRadians(abs(a).toDouble())).toFloat() + 1.2f
        return TiltInfo(a, ex)
    }

    fun archKey(f: Film, r: FloatArray): String {
        val explicit = f.arch
        if (!explicit.isNullOrBlank() && ARCH.containsKey(explicit)) return explicit
        val g = f.genres.toSet()
        val y = f.year?.toIntOrNull() ?: 2000
        if (y > 0 && y < 1960 && !g.contains(16)) return "classic"
        if (g.contains(27)) return "horror"
        if (g.contains(878) || g.contains(10765)) {
            return if (y in 1978..1992 && r[20] < 0.5f) "retro80" else "scifi"
        }
        if (g.contains(16) || g.contains(10762)) return "anim"
        if (g.contains(37)) return "western"
        if (g.contains(10752)) return "war"
        if (g.contains(10749) && (!g.contains(35) || r[21] < 0.5f)) return "romance"
        if (g.contains(35)) return if (g.contains(18) && r[21] < 0.5f) "drama" else "comedy"
        if (g.contains(14) || (g.contains(12) && !g.contains(28))) return "fantasy"
        if (g.contains(28) || g.contains(10759)) return "action"
        if (g.contains(80) || g.contains(53) || g.contains(9648)) return "thriller"
        if (g.contains(99) || g.contains(10402)) return "doc"
        return "drama"
    }

    /** Section label used when sort == BY_GENRE (e.g. TERROR, CIENCIA FICCIÓN...) */
    fun genreSectionName(f: Film): String {
        val firstGenre = f.genres.firstOrNull { GENRE_NAMES.containsKey(it) }
        if (firstGenre != null) {
            return when (firstGenre) {
                10765 -> "CIENCIA FICCIÓN"
                10759 -> "ACCIÓN"
                else -> GENRE_NAMES[firstGenre]!!.uppercase()
            }
        }
        val explicitArch = f.arch
        if (!explicitArch.isNullOrBlank() && ARCH.containsKey(explicitArch)) {
            return when (explicitArch) {
                "retro80" -> "CIENCIA FICCIÓN"
                "thriller" -> "SUSPENSE"
                "fantasy" -> "FANTASÍA"
                "war" -> "BÉLICA"
                "doc" -> "DOCUMENTAL"
                else -> ARCH[explicitArch]!!.label.uppercase()
            }
        }
        return "SIN GÉNERO"
    }

    fun genreName(genreId: Int): String = GENRE_NAMES[genreId] ?: "Género $genreId"

    fun normalizeText(input: String): String {
        val nfd = Normalizer.normalize(input.lowercase().trim(), Normalizer.Form.NFD)
        return nfd.replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
    }
}
