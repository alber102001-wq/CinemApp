package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.LruCache
import com.example.model.Film
import com.example.model.TmdbDetailsResult
import com.example.model.TmdbSearchResult
import com.example.ui.i18n.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.ResponseBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class TmdbClient(private val storage: FilmStorage) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(false)
        .retryOnConnectionFailure(true)
        .build()

    private val imgMemCache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }
    private val imgLocks = Array(64) { Any() }

    companion object {
        private const val TM = "https://api.themoviedb.org/3"
        const val IMG = "https://image.tmdb.org/t/p/"
        private const val MAX_JSON_BYTES = 2L * 1024L * 1024L
        private const val MAX_IMAGE_BYTES = 5L * 1024L * 1024L
        private const val MAX_DATA_URI_LENGTH = 260_000
    }

    sealed class SearchOutcome {
        data class Results(val items: List<TmdbSearchResult>) : SearchOutcome()
        data object InvalidKey : SearchOutcome()
        data class Error(val message: String) : SearchOutcome()
    }

    private fun buildApiUrl(apiKey: String, pathAndQuery: String): String {
        val proxy = storage.tmdbProxyUrl
        return if (proxy.isNotBlank()) {
            "$proxy$pathAndQuery"
        } else {
            val sep = if ('?' in pathAndQuery) '&' else '?'
            val encKey = URLEncoder.encode(apiKey, "UTF-8")
            "$TM$pathAndQuery${sep}api_key=$encKey"
        }
    }

    private fun tmdbLanguageTag(): String =
        AppLanguage.resolve(AppLanguage.fromCode(storage.appLanguageCode)).tmdbLang

    suspend fun searchMulti(apiKey: String, query: String): SearchOutcome = withContext(Dispatchers.IO) {
        runCatching {
            val encQ = URLEncoder.encode(query, "UTF-8")
            val tmdbLang = tmdbLanguageTag()
            val req = Request.Builder()
                .url(buildApiUrl(apiKey, "/search/multi?language=$tmdbLang&query=$encQ"))
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.code == 401) {
                    return@withContext SearchOutcome.InvalidKey
                }
                val body = resp.body?.let { readLimitedBytes(it, MAX_JSON_BYTES)?.toString(Charsets.UTF_8) }.orEmpty()
                if (!resp.isSuccessful) {
                    val statusCode = runCatching { JSONObject(body).optInt("status_code", -1) }.getOrDefault(-1)
                    if (statusCode == 7) return@withContext SearchOutcome.InvalidKey
                    return@withContext SearchOutcome.Error(
                        if (resp.code == 429) "Demasiadas peticiones a TMDB. Espera unos segundos."
                        else "Error de TMDB (${resp.code})"
                    )
                }
                val json = JSONObject(body)
                if (json.optInt("status_code") == 7) {
                    return@withContext SearchOutcome.InvalidKey
                }
                val arr = json.optJSONArray("results")
                val list = buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val r = arr.optJSONObject(i) ?: continue
                            val mt = r.optString("media_type")
                            if (mt != "movie" && mt != "tv") continue
                            val title = r.optString("title").ifBlank { r.optString("name") }
                            val date = r.optString("release_date").ifBlank { r.optString("first_air_date") }
                            val year = date.take(4).takeIf { it.length == 4 }
                            val posterPath = r.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }
                            add(
                                TmdbSearchResult(
                                    id = r.optInt("id"),
                                    mediaType = mt,
                                    title = title,
                                    year = year,
                                    posterPath = posterPath,
                                )
                            )
                            if (size >= 8) break
                        }
                    }
                }
                SearchOutcome.Results(list)
            }
        }.getOrElse {
            SearchOutcome.Error("Error de conexión con TMDB")
        }
    }

    suspend fun fetchDetails(apiKey: String, mediaType: String, id: Int): TmdbDetailsResult? = withContext(Dispatchers.IO) {
        runCatching {
            val tmdbLang = tmdbLanguageTag()
            val iso2 = tmdbLang.substringBefore('-')
            val req = Request.Builder()
                .url(buildApiUrl(apiKey, "/$mediaType/$id?language=$tmdbLang&append_to_response=credits,images&include_image_language=$iso2,en,null"))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val bodyStr = resp.body?.let { readLimitedBytes(it, MAX_JSON_BYTES)?.toString(Charsets.UTF_8) }
                    ?: return@withContext null
                val j = JSONObject(bodyStr)
                if (j.optBoolean("success", true).not()) return@withContext null

                // Logos sorted by es > en > other, then vote_average desc
                val logosArr = j.optJSONObject("images")?.optJSONArray("logos")
                data class LogoCand(val path: String, val langRank: Int, val vote: Double)
                val logos = buildList {
                    if (logosArr != null) {
                        for (i in 0 until logosArr.length()) {
                            val l = logosArr.optJSONObject(i) ?: continue
                            val path = l.optString("file_path")
                            if (path.isBlank() || path.endsWith(".svg", ignoreCase = true)) continue
                            val iso = l.optString("iso_639_1")
                            val rank = when (iso) {
                                "es" -> 0
                                "en" -> 1
                                else -> 2
                            }
                            add(LogoCand(path, rank, l.optDouble("vote_average", 0.0)))
                        }
                    }
                }.sortedWith(compareBy<LogoCand> { it.langRank }.thenByDescending { it.vote })

                val crewArr = j.optJSONObject("credits")?.optJSONArray("crew")
                var crewDirector: String? = null
                if (crewArr != null) {
                    for (i in 0 until crewArr.length()) {
                        val p = crewArr.optJSONObject(i) ?: continue
                        if (p.optString("job") == "Director") {
                            crewDirector = p.optString("name").takeIf { it.isNotBlank() }
                            break
                        }
                    }
                }
                val createdBy = j.optJSONArray("created_by")?.optJSONObject(0)?.optString("name")?.takeIf { it.isNotBlank() }
                val director = if (mediaType == "tv") (createdBy ?: crewDirector) else crewDirector

                val castArr = j.optJSONObject("credits")?.optJSONArray("cast")
                val cast = buildList {
                    if (castArr != null) {
                        for (i in 0 until minOf(2, castArr.length())) {
                            val name = castArr.optJSONObject(i)?.optString("name")
                            if (!name.isNullOrBlank()) add(name)
                        }
                    }
                }

                val genresArr = j.optJSONArray("genres")
                val genres = buildList {
                    if (genresArr != null) {
                        for (i in 0 until genresArr.length()) {
                            val gid = genresArr.optJSONObject(i)?.optInt("id", -1) ?: -1
                            if (gid > 0) add(gid)
                        }
                    }
                }

                val releaseDate = j.optString("release_date").ifBlank { j.optString("first_air_date") }
                val year = releaseDate.take(4).takeIf { it.length == 4 }
                val posterPath = j.optString("poster_path").takeIf { it.isNotBlank() && it != "null" }

                TmdbDetailsResult(
                    tmdbId = id,
                    mt = mediaType,
                    posterPath = posterPath,
                    logoPath = logos.firstOrNull()?.path,
                    director = director,
                    cast = cast,
                    genres = genres,
                    year = year,
                )
            }
        }.getOrNull()
    }

    suspend fun enrichFilm(apiKey: String, film: Film): Film? = withContext(Dispatchers.IO) {
        val mt = if (film.type == "tv") "tv" else "movie"
        val encQ = URLEncoder.encode(film.title, "UTF-8")
        val tmdbLang = tmdbLanguageTag()
        val req = Request.Builder()
            .url(buildApiUrl(apiKey, "/search/$mt?language=$tmdbLang&query=$encQ"))
            .build()
        val hitId = runCatching {
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val bodyStr = resp.body?.let { readLimitedBytes(it, MAX_JSON_BYTES)?.toString(Charsets.UTF_8) }
                    ?: return@use null
                val rs = JSONObject(bodyStr).optJSONArray("results") ?: return@use null
                if (rs.length() == 0) return@use null
                var chosenId: Int? = null
                if (!film.year.isNullOrBlank()) {
                    for (i in 0 until rs.length()) {
                        val item = rs.optJSONObject(i) ?: continue
                        val d = item.optString("release_date").ifBlank { item.optString("first_air_date") }
                        if (d.take(4) == film.year) {
                            chosenId = item.optInt("id")
                            break
                        }
                    }
                }
                chosenId ?: rs.optJSONObject(0)?.optInt("id")
            }
        }.getOrNull() ?: return@withContext null

        val details = fetchDetails(apiKey, mt, hitId) ?: return@withContext null
        film.copy(
            tmdbId = details.tmdbId,
            mt = details.mt,
            posterPath = details.posterPath ?: film.posterPath,
            logoPath = details.logoPath ?: film.logoPath,
            director = details.director ?: film.director,
            cast = details.cast.ifEmpty { film.cast },
            genres = details.genres.ifEmpty { film.genres },
            year = film.year ?: details.year,
            v = film.v + 1,
            enr = 1,
        )
    }

    private fun buildTmdbImageUrl(rawPath: String?, size: String): String? {
        val cleaned = rawPath?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            ?: return null
        if (cleaned.startsWith("http://", ignoreCase = true)) {
            return null // Enforce HTTPS only
        }
        return if (cleaned.startsWith("https://", ignoreCase = true)) {
            val host = runCatching { URI(cleaned).host }.getOrNull()
            if (host != null && host.equals("image.tmdb.org", ignoreCase = true)) cleaned else null
        } else {
            "${IMG}$size/${cleaned.trimStart('/')}"
        }
    }

    suspend fun loadPosterBitmap(film: Film, size: String = "w342"): Bitmap? = withContext(Dispatchers.IO) {
        val rawPath = film.posterPath?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
        if (rawPath != null) {
            val candidates = listOf(size, "w500", "w342", "w185").distinct()
            for (candSize in candidates) {
                val url = buildTmdbImageUrl(rawPath, candSize) ?: continue
                val key = "poster_${candSize}_${rawPath.trimStart('/')}"
                val bmp = fetchCachedImage(url, key)
                if (bmp != null) return@withContext bmp
                if (rawPath.startsWith("https://", ignoreCase = true)) {
                    break
                }
            }
        }
        decodeDataUri(film.poster)
    }

    suspend fun loadLogoBitmap(film: Film): Bitmap? = withContext(Dispatchers.IO) {
        val lp = film.logoPath?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            ?: return@withContext null
        val url = buildTmdbImageUrl(lp, "w500") ?: return@withContext null
        fetchCachedImage(url, "logo_w500_${lp.trimStart('/')}")
    }

    suspend fun loadThumbnailUrl(posterPath: String?): Bitmap? = withContext(Dispatchers.IO) {
        val cleaned = posterPath?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            ?: return@withContext null
        val url = buildTmdbImageUrl(cleaned, "w92") ?: return@withContext null
        fetchCachedImage(url, "thumb_w92_${cleaned.trimStart('/')}")
    }

    private fun decodeDataUri(dataUri: String?): Bitmap? {
        if (dataUri.isNullOrBlank() || dataUri.length > MAX_DATA_URI_LENGTH) return null
        val trimmed = dataUri.trim()
        if (trimmed.equals("null", ignoreCase = true)) return null
        if (!trimmed.startsWith("data:image/", ignoreCase = true)) return null
        return runCatching {
            val comma = trimmed.indexOf(',')
            if (comma < 0) return@runCatching null
            val b64 = trimmed.substring(comma + 1)
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            if (bytes.isEmpty() || bytes.size > 200_000) return@runCatching null
            decodeBoundedBitmap(bytes)
        }.getOrNull()
    }

    private fun decodeBoundedBitmap(bytes: ByteArray, maxDim: Int = 1024): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    private fun readLimitedBytes(body: ResponseBody, maxBytes: Long): ByteArray? {
        val declared = body.contentLength()
        if (declared > maxBytes) return null
        body.byteStream().use { input ->
            val buffer = ByteArray(8192)
            val out = ByteArrayOutputStream()
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) return null
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }
    }

    private fun fetchCachedImage(url: String, cacheName: String): Bitmap? {
        val safeName = cacheName.replace("[^a-zA-Z0-9._-]".toRegex(), "_").take(180)
        imgMemCache.get(safeName)?.let { cached ->
            if (!cached.isRecycled && cached.width > 0 && cached.height > 0) return cached
        }
        val lock = imgLocks[abs(safeName.hashCode()) % imgLocks.size]
        return synchronized(lock) {
            imgMemCache.get(safeName)?.let { cached ->
                if (!cached.isRecycled && cached.width > 0 && cached.height > 0) return@synchronized cached
            }
            val file = File(storage.imgDir, safeName)
            if (file.exists() && file.length() > 0L) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()?.let { bmp ->
                    if (bmp.width > 0 && bmp.height > 0) {
                        imgMemCache.put(safeName, bmp)
                        return@synchronized bmp
                    }
                }
                file.delete()
            }
            runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "image/*")
                    .header("User-Agent", "CinemApp/1.0 (Android)")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val bytes = resp.body?.let { readLimitedBytes(it, MAX_IMAGE_BYTES) } ?: return@use null
                    if (bytes.isEmpty()) return@use null
                    val bmp = decodeBoundedBitmap(bytes, maxDim = 1200) ?: return@use null
                    if (bmp.width <= 0 || bmp.height <= 0) return@use null
                    val tmp = File(storage.imgDir, "$safeName.tmp")
                    runCatching {
                        FileOutputStream(tmp).use { it.write(bytes) }
                        if (!tmp.renameTo(file)) {
                            tmp.copyTo(file, overwrite = true)
                            tmp.delete()
                        }
                    }.onFailure { tmp.delete() }
                    imgMemCache.put(safeName, bmp)
                    bmp
                }
            }.getOrNull()
        }
    }
}
