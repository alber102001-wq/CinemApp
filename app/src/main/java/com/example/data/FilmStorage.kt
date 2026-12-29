package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.BuildConfig
import com.example.model.Film
import com.example.model.SortOrder
import com.example.model.TrophyPlacement
import com.example.model.VhsCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class FilmStorage(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences("cinemapp_prefs", Context.MODE_PRIVATE)
    private val filmsFile = File(appContext.filesDir, "films.json")
    private val filmsTmpFile = File(appContext.filesDir, "films.json.tmp")
    private val fileMutex = Mutex()

    val artDir = File(appContext.filesDir, "art_cache").apply { mkdirs() }
    val woodDir = File(appContext.filesDir, "wood_cache").apply { mkdirs() }
    val imgDir = File(appContext.filesDir, "img_cache").apply { mkdirs() }

    var stamp: Long
        get() = prefs.getLong("vc-stamp", 0L)
        set(value) = prefs.edit().putLong("vc-stamp", value).apply()

    var sortOrder: SortOrder
        get() = SortOrder.fromKey(prefs.getString("vc-sort", SortOrder.ADDED.key))
        set(value) = prefs.edit().putString("vc-sort", value.key).apply()

    var yearFilter: String
        get() = prefs.getString("vc-year", "all") ?: "all"
        set(value) = prefs.edit().putString("vc-year", value).apply()

    var genreFilter: Int?
        get() = if (prefs.contains("vc-genre")) prefs.getInt("vc-genre", -1).takeIf { it >= 0 } else null
        set(value) {
            if (value == null) prefs.edit().remove("vc-genre").apply()
            else prefs.edit().putInt("vc-genre", value).apply()
        }

    var pendingOnly: Boolean
        get() = prefs.getBoolean("vc-pending", false)
        set(value) = prefs.edit().putBoolean("vc-pending", value).apply()

    var showFiveStarStickers: Boolean
        get() = prefs.getBoolean("vc-five-star", true)
        set(value) = prefs.edit().putBoolean("vc-five-star", value).apply()

    var appLanguageCode: String
        get() = prefs.getString("vc-lang", "auto") ?: "auto"
        set(value) = prefs.edit().putString("vc-lang", value).apply()

    var selectedSceneId: String
        get() = prefs.getString("vc-scene", "videoclub") ?: "videoclub"
        set(value) = prefs.edit().putString("vc-scene", value).apply()

    fun loadTrophyPlacements(): Map<String, TrophyPlacement> {
        val raw = prefs.getString("vc-trophies", null) ?: return emptyMap()
        return runCatching {
            val arr = JSONArray(raw)
            val map = linkedMapOf<String, TrophyPlacement>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                map[id] = TrophyPlacement(
                    trophyId = id,
                    visible = o.optBoolean("visible", true),
                    slotIndex = o.optInt("slot", -1),
                )
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun saveTrophyPlacements(placements: Map<String, TrophyPlacement>) {
        val arr = JSONArray()
        placements.values.forEach { p ->
            arr.put(
                JSONObject().apply {
                    put("id", p.trophyId)
                    put("visible", p.visible)
                    put("slot", p.slotIndex)
                }
            )
        }
        prefs.edit().putString("vc-trophies", arr.toString()).apply()
    }

    val tmdbProxyUrl: String
        get() = BuildConfig.TMDB_PROXY_URL.trim().trimEnd('/')
            .takeIf { it.startsWith("https://", ignoreCase = true) } ?: ""

    val tmdbKey: String
        get() {
            if (tmdbProxyUrl.isNotBlank()) return "proxy"
            val built = BuildConfig.TMDB_API_KEY.trim()
            return if (built.isNotBlank() && built != "MY_TMDB_API_KEY") built else ""
        }

    val customAuthorOrNull: String?
        get() = prefs.getString("vc-author", "")?.takeIf { it.isNotBlank() }

    var authorName: String
        get() = customAuthorOrNull ?: VhsCatalog.DEFAULT_AUTHOR
        set(value) = prefs.edit().putString("vc-author", value.trim()).apply()

    fun isLocalMigrated(uid: String): Boolean = prefs.getBoolean("vc-migrated-$uid", false)

    fun markLocalMigrated(uid: String) {
        prefs.edit().putBoolean("vc-migrated-$uid", true).apply()
    }

    suspend fun loadFilms(): List<Film> = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            if (!filmsFile.exists()) return@withLock emptyList()
            runCatching {
                val raw = filmsFile.readText()
                if (raw.isBlank()) return@runCatching emptyList()
                val arr = when {
                    raw.trimStart().startsWith("[") -> JSONArray(raw)
                    else -> JSONObject(raw).optJSONArray("films") ?: JSONArray()
                }
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        add(Film.fromJson(o))
                    }
                }
            }.getOrDefault(emptyList())
        }
    }

    suspend fun saveFilms(films: List<Film>, newStamp: Long) = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            val arr = JSONArray()
            films.forEach { arr.put(it.toJson(stripPosterIfPathExists = false)) }
            val root = JSONObject().apply {
                put("stamp", newStamp)
                put("films", arr)
            }
            filmsTmpFile.writeText(root.toString())
            if (!filmsTmpFile.renameTo(filmsFile)) {
                filmsTmpFile.copyTo(filmsFile, overwrite = true)
                filmsTmpFile.delete()
            }
            stamp = newStamp
        }
    }

    fun clearLocalFilms() {
        runCatching {
            if (filmsFile.exists()) filmsFile.delete()
            if (filmsTmpFile.exists()) filmsTmpFile.delete()
            stamp = 0L
        }
    }

    fun spineKey(f: Film): String =
        "s_${safeId(f.id)}_${f.v}_${VhsCatalog.ART_VERSION}_${f.artSignature()}.png"

    fun frontKey(f: Film): String =
        "f_${safeId(f.id)}_${f.v}_${VhsCatalog.ART_VERSION}_${f.artSignature()}.png"

    fun spineCacheFile(f: Film): File = File(artDir, spineKey(f))
    fun frontCacheFile(f: Film): File = File(artDir, frontKey(f))

    fun loadCachedBitmap(file: File): Bitmap? {
        if (!file.exists() || file.length() == 0L) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun saveCachedBitmap(file: File, bmp: Bitmap, format: Bitmap.CompressFormat = Bitmap.CompressFormat.JPEG, quality: Int = 90) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        runCatching {
            FileOutputStream(tmp).use { out ->
                bmp.compress(format, quality, out)
            }
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        }.onFailure {
            tmp.delete()
        }
    }

    /** Deletes ALL old/stale cached spine & front bitmaps for a given film ID */
    fun invalidateFilmArt(filmId: String) {
        invalidateSpineArt(filmId)
        invalidateFrontArt(filmId)
    }

    fun invalidateSpineArt(filmId: String, exceptFileName: String? = null) {
        val sPrefix = "s_${safeId(filmId)}_"
        artDir.listFiles()?.forEach { file ->
            if (file.name.startsWith(sPrefix) && file.name != exceptFileName && !file.name.endsWith(".tmp")) {
                file.delete()
            }
        }
    }

    fun invalidateFrontArt(filmId: String, exceptFileName: String? = null) {
        val fPrefix = "f_${safeId(filmId)}_"
        artDir.listFiles()?.forEach { file ->
            if (file.name.startsWith(fPrefix) && file.name != exceptFileName && !file.name.endsWith(".tmp")) {
                file.delete()
            }
        }
    }

    /** Deletes orphaned spine/front bitmaps that don't match any current film version */
    fun pruneOrphanArt(activeFilms: List<Film>): Int {
        val validNames = HashSet<String>(activeFilms.size * 2)
        for (f in activeFilms) {
            validNames.add(spineKey(f))
            validNames.add(frontKey(f))
        }
        var deleted = 0
        artDir.listFiles()?.forEach { file ->
            if (file.name.endsWith(".tmp")) return@forEach
            if (file.name !in validNames) {
                if (file.delete()) deleted++
            }
        }
        // Also prune outdated wood textures
        val woodPrefix = "wood_v${VhsCatalog.WOOD_VERSION}_"
        woodDir.listFiles()?.forEach { file ->
            if (!file.name.startsWith(woodPrefix)) {
                file.delete()
            }
        }
        return deleted
    }

    fun clearAllArtCache() {
        artDir.listFiles()?.forEach { it.delete() }
    }

    fun cacheSizeBytes(): Long {
        val art = artDir.listFiles()?.sumOf { it.length() } ?: 0L
        val img = imgDir.listFiles()?.sumOf { it.length() } ?: 0L
        return art + img
    }

    private fun safeId(id: String): String = id.replace("[^a-zA-Z0-9_-]".toRegex(), "_")
}
