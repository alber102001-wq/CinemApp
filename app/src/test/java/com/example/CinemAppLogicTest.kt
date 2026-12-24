package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Base64
import com.example.art.VhsArtEngine
import com.example.data.FilmStorage
import com.example.data.TmdbClient
import com.example.model.Film
import com.example.model.VhsCatalog
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CinemAppLogicTest {
    @Test
    fun cacheCleanupRemovesOldAndOrphanedSpineFiles() {
        val ctx = RuntimeEnvironment.getApplication()
        val storage = FilmStorage(ctx)
        storage.clearAllArtCache()

        val activeFilm = Film(id = "f123", title = "Alien", rating = 5f, watched = "2026-05-01", v = 2)
        val oldKeyFile = File(storage.artDir, "s_f123_1_${VhsCatalog.ART_VERSION}_old.jpg").apply { writeText("old") }
        val orphanFile = File(storage.artDir, "s_deleted_0_${VhsCatalog.ART_VERSION}_0.jpg").apply { writeText("orphan") }
        val tmpFile = File(storage.artDir, "s_f123_in_flight.jpg.tmp").apply { writeText("tmp") }
        val currentFile = storage.spineCacheFile(activeFilm).apply { writeText("current") }

        val updatedFilm = activeFilm.copy(posterPath = "/alien.jpg")
        assertNotEquals(storage.spineKey(activeFilm), storage.spineKey(updatedFilm))
        assertNotEquals(storage.frontKey(activeFilm), storage.frontKey(updatedFilm))

        val deleted = storage.pruneOrphanArt(listOf(activeFilm))
        assertEquals(2, deleted)
        assertFalse(oldKeyFile.exists())
        assertFalse(orphanFile.exists())
        assertTrue(tmpFile.exists())
        assertTrue(currentFile.exists())

        storage.invalidateFilmArt("f123")
        assertFalse(currentFile.exists())
        tmpFile.delete()
    }

    @Test
    fun pendingAndFiveStarFlagsMatchRequirements() {
        val pendingTape = Film(id = "p1", title = "Dune", rating = 0f, watched = null, pending = true)
        assertTrue(pendingTape.isPending)
        assertFalse(pendingTape.isFiveStarBadgeEligible)

        val fiveStarTape = Film(id = "r1", title = "Blade Runner", rating = 5.0f, watched = "2026-10-12", pending = false)
        assertFalse(fiveStarTape.isPending)
        assertTrue(fiveStarTape.isFiveStarBadgeEligible)

        val regularTape = Film(id = "r2", title = "Jaws", rating = 3.5f, watched = "2026-10-12", pending = false)
        assertFalse(regularTape.isPending)
        assertFalse(regularTape.isFiveStarBadgeEligible)
    }

    @Test
    fun genreSectionMappingProducesUppercaseSpanishSections() {
        val horror = Film(id = "g1", title = "The Thing", genres = listOf(27, 878))
        val scifi = Film(id = "g2", title = "Arrival", genres = listOf(878, 18))
        assertEquals("TERROR", VhsCatalog.genreSectionName(horror))
        assertEquals("CIENCIA FICCIÓN", VhsCatalog.genreSectionName(scifi))
    }

    @Test
    fun woodSpineAndFrontCoverGenerationWorksWithManualPoster() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val storage = FilmStorage(ctx)
        storage.clearAllArtCache()
        val tmdb = TmdbClient(storage)
        val engine = VhsArtEngine(ctx, storage, tmdb)

        val wood = engine.ensureWoodTextures()
        assertEquals(1200, wood.wp.width)
        assertEquals(46, wood.wp.height)
        assertEquals(360, wood.wk.width)
        assertEquals(360, wood.wk.height)

        fun avgRgb(bmp: Bitmap, requireAllOpaque: Boolean = true): Triple<Float, Float, Float> {
            val px = IntArray(bmp.width * bmp.height)
            bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
            var sr = 0L
            var sg = 0L
            var sb = 0L
            var count = 0
            for (c in px) {
                val a = Color.alpha(c)
                if (requireAllOpaque) {
                    assertEquals(255, a)
                }
                if (a > 0) {
                    sr += Color.red(c)
                    sg += Color.green(c)
                    sb += Color.blue(c)
                    count++
                }
            }
            val n = count.coerceAtLeast(1).toFloat()
            return Triple(sr / n, sg / n, sb / n)
        }

        // Wood textures must have warm brown wood tones, never erased to black by PorterDuff.MULTIPLY
        for (woodBmp in listOf(wood.wp, wood.wt, wood.wpo)) {
            val (rAvg, gAvg, bAvg) = avgRgb(woodBmp)
            assertTrue("Wood plank avgR too dark: $rAvg", rAvg > 60f)
            assertTrue("Wood plank should be warm brown (R > G > B): ($rAvg, $gAvg, $bAvg)", rAvg > gAvg && gAvg > bAvg)
        }
        val (wkR, wkG, wkB) = avgRgb(wood.wk)
        assertTrue("Back wood avgR too dark: $wkR", wkR > 15f)
        assertTrue("Back wood should be warm dark brown: ($wkR, $wkG, $wkB)", wkR > wkG && wkG > wkB)

        // Build a synthetic colorful poster PNG data URI (blue background + bright gold center)
        val posterBmp = Bitmap.createBitmap(64, 96, Bitmap.Config.ARGB_8888).apply {
            val c = Canvas(this)
            c.drawColor(Color.rgb(20, 40, 120))
            val p = android.graphics.Paint().apply { color = Color.rgb(230, 180, 40) }
            c.drawRect(8f, 12f, 56f, 80f, p)
        }
        val out = ByteArrayOutputStream()
        posterBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        val dataUri = "data:image/png;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)

        val film = Film(
            id = "film_test_1",
            title = "Blade Runner",
            year = "1982",
            rating = 5f,
            watched = "2026-03-01",
            director = "Ridley Scott",
            cast = listOf("Harrison Ford", "Sean Young"),
            genres = listOf(878, 18),
            poster = dataUri,
            scheme = 3,
            detail = true,
            v = 1,
        )

        val spineRes = engine.getOrGenerateSpineResult(film)
        assertTrue(spineRes.isComplete)
        assertEquals(VhsCatalog.spineWidth(film) * 3, spineRes.bitmap.width)
        assertEquals(900, spineRes.bitmap.height)
        assertTrue(storage.spineCacheFile(film).exists())

        // Verify spine interior pixels are 100% opaque while outer rounded/bowed slipcase corners have real alpha shaping
        val spinePx = IntArray(spineRes.bitmap.width * spineRes.bitmap.height)
        val sw = spineRes.bitmap.width
        val sh = spineRes.bitmap.height
        spineRes.bitmap.getPixels(spinePx, 0, sw, 0, 0, sw, sh)
        var nonGrayColoredCount = 0
        var interiorTransparentCount = 0
        var cornerTransparentCount = 0
        for (idx in spinePx.indices) {
            val c = spinePx[idx]
            val a = Color.alpha(c)
            val px = idx % sw
            val py = idx / sw
            val isInterior = px in 6..(sw - 7) && py in 6..(sh - 7)
            if (isInterior && a != 255) {
                interiorTransparentCount++
            }
            if (!isInterior && a < 255) {
                cornerTransparentCount++
            }
            if (a > 200) {
                val maxCh = maxOf(Color.red(c), Color.green(c), Color.blue(c))
                val minCh = minOf(Color.red(c), Color.green(c), Color.blue(c))
                if (maxCh - minCh > 25) nonGrayColoredCount++
            }
        }
        assertEquals("Spine interior should be fully opaque", 0, interiorTransparentCount)
        assertTrue("Spine outer corners should be organically blunted with alpha", cornerTransparentCount > 0)
        assertTrue("Spine should preserve rich colors instead of gray static ($nonGrayColoredCount/${spinePx.size})", nonGrayColoredCount > spinePx.size / 10)

        // Also test light-poster MULTIPLY detail cutout (lum >= 0.42f, scheme = 2 cream)
        val brightPoster = Bitmap.createBitmap(64, 96, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(240, 220, 170))
        }
        val brightOut = ByteArrayOutputStream()
        brightPoster.compress(Bitmap.CompressFormat.PNG, 100, brightOut)
        val brightUri = "data:image/png;base64," + Base64.encodeToString(brightOut.toByteArray(), Base64.NO_WRAP)
        val brightFilm = Film(
            id = "film_test_bright",
            title = "Roma",
            year = "2018",
            rating = 4.5f,
            watched = "2026-04-02",
            poster = brightUri,
            scheme = 2,
            detail = true,
            v = 1,
        )
        val brightSpineRes = engine.getOrGenerateSpineResult(brightFilm)
        assertTrue(brightSpineRes.isComplete)
        val (bsR, bsG, bsB) = avgRgb(brightSpineRes.bitmap, requireAllOpaque = false)
        assertTrue("Light cream spine should keep warm cream brightness instead of being wiped black: ($bsR, $bsG, $bsB)", bsR > 120f && bsG > 100f && bsB > 70f)

        val frontRes = engine.getOrGenerateFrontResult(film)
        assertTrue(frontRes.isComplete)
        assertEquals(164 * 3, frontRes.bitmap.width)
        assertEquals(300 * 3, frontRes.bitmap.height)
        assertTrue(storage.frontCacheFile(film).exists())

        // Verify center of front cover actually preserves gold poster region (R > B, high brightness), NOT gray static
        val centerPx = frontRes.bitmap.getPixel(frontRes.bitmap.width / 2, frontRes.bitmap.height / 2)
        assertEquals(255, Color.alpha(centerPx))
        assertTrue("Front cover center should preserve bright gold poster color, got (${Color.red(centerPx)}, ${Color.green(centerPx)}, ${Color.blue(centerPx)})", Color.red(centerPx) > 130 && Color.red(centerPx) - Color.blue(centerPx) > 40)
    }

    @Test
    fun failedPosterDownloadDoesNotPoisonArtCache() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val storage = FilmStorage(ctx)
        storage.clearAllArtCache()
        val tmdb = TmdbClient(storage)
        val engine = VhsArtEngine(ctx, storage, tmdb)

        val filmWithUnreachablePoster = Film(
            id = "film_offline_1",
            title = "Metropolis",
            year = "1927",
            posterPath = "http://127.0.0.1:1/unreachable.jpg",
            v = 1,
        )

        val spineRes = engine.getOrGenerateSpineResult(filmWithUnreachablePoster)
        assertFalse(spineRes.isComplete)
        assertEquals(VhsCatalog.spineWidth(filmWithUnreachablePoster) * 3, spineRes.bitmap.width)
        assertEquals(900, spineRes.bitmap.height)
        assertFalse(storage.spineCacheFile(filmWithUnreachablePoster).exists())

        val frontRes = engine.getOrGenerateFrontResult(filmWithUnreachablePoster)
        assertFalse(frontRes.isComplete)
        assertEquals(164 * 3, frontRes.bitmap.width)
        assertEquals(300 * 3, frontRes.bitmap.height)
        assertFalse(storage.frontCacheFile(filmWithUnreachablePoster).exists())
    }

    @Test
    fun tmdbApiKeyIsIntegratedIntoBuildConfig() {
        val ctx = RuntimeEnvironment.getApplication()
        val storage = FilmStorage(ctx)
        assertTrue("TMDB API key should be integrated via BuildConfig", storage.tmdbKey.isNotBlank())
        assertNotEquals("MY_TMDB_API_KEY", storage.tmdbKey)
    }

    @Test
    fun cleartextHttpPosterUrlIsRejected() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val storage = FilmStorage(ctx)
        val tmdb = TmdbClient(storage)
        val cleartextFilm = Film(
            id = "http_test",
            title = "Test",
            posterPath = "http://example.com/poster.jpg",
        )
        val bmp = tmdb.loadPosterBitmap(cleartextFilm, "w342")
        assertEquals(null, bmp)
    }

    @Test
    fun untrustedHttpsPosterHostIsRejected() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        val storage = FilmStorage(ctx)
        val tmdb = TmdbClient(storage)
        val untrustedFilm = Film(
            id = "ssrf_test",
            title = "Test",
            posterPath = "https://evil.example.com/tracker.png",
        )
        val bmp = tmdb.loadPosterBitmap(untrustedFilm, "w342")
        assertEquals(null, bmp)
    }

    @Test
    fun filmFromJsonSanitizesInvalidFieldsAndBounds() {
        val obj = org.json.JSONObject().apply {
            put("id", "../bad/id?!")
            put("type", "invalid_type")
            put("title", "   ")
            put("rating", 99.0)
            put("addedAt", -500L)
            put("pos", -10L)
            put("poster", "javascript:alert(1)")
        }
        val film = Film.fromJson(obj)
        assertTrue(film.id.matches("^[a-zA-Z0-9_-]+$".toRegex()))
        assertEquals("movie", film.type)
        assertEquals("Sin título", film.title)
        assertEquals(5f, film.rating)
        assertEquals(0L, film.addedAt)
        assertEquals(0L, film.pos)
        assertEquals(null, film.poster)
    }

    @Test
    fun appUpdaterVersionComparisonAndUrlValidation() {
        assertEquals("1.2", com.example.data.AppUpdater.extractNumericVersion("v1.2-beta"))
        assertEquals("1.10.1", com.example.data.AppUpdater.extractNumericVersion("v1.10.1"))
        assertTrue(com.example.data.AppUpdater.compareVersions("1.2", "1.1") > 0)
        assertTrue(com.example.data.AppUpdater.compareVersions("1.10", "1.2") > 0)
        assertEquals(0, com.example.data.AppUpdater.compareVersions("1.2", "1.2"))
        assertTrue(com.example.data.AppUpdater.isTrustedReleaseAssetUrl("https://github.com/alber102001-wq/CinemApp/releases/download/v1.2-beta/app-release.apk"))
        assertFalse(com.example.data.AppUpdater.isTrustedReleaseAssetUrl("https://github.com/other-user/OtherRepo/releases/download/v1.0/app.apk"))
        assertTrue(com.example.data.AppUpdater.isTrustedGithubCdnOrRepoUrl("https://objects.githubusercontent.com/github-production-release-asset/123/app.apk"))
        assertFalse(com.example.data.AppUpdater.isTrustedReleaseAssetUrl("http://github.com/alber102001-wq/CinemApp/releases/download/v1.2/evil.apk"))
        assertFalse(com.example.data.AppUpdater.isTrustedGithubCdnOrRepoUrl("https://evil.example.com/app.apk"))
    }
}
