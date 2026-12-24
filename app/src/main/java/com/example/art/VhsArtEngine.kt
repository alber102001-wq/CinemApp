package com.example.art

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.data.FilmStorage
import com.example.data.TmdbClient
import com.example.model.ArchSpec
import com.example.model.Film
import com.example.model.FontSpec
import com.example.model.VhsCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

data class WoodTextures(
    val wp: Bitmap,
    val wt: Bitmap,
    val wpo: Bitmap,
    val wk: Bitmap,
    val wall: Bitmap,
)

data class ArtRenderResult(
    val bitmap: Bitmap,
    val isComplete: Boolean,
)

private data class PreloadedArtImages(
    val poster: Bitmap?,
    val logo: Bitmap?,
)

class VhsArtEngine(
    private val context: Context,
    private val storage: FilmStorage,
    private val tmdb: TmdbClient,
) {
    private val typefaceCache = ConcurrentHashMap<Int, Typeface>()
    private val artSemaphore = Semaphore(4)
    @Volatile
    private var noiseBytes: IntArray? = null

    fun getTypeface(fontIndex: Int): Typeface {
        val idx = fontIndex.coerceIn(0, VhsCatalog.FONTS.lastIndex)
        typefaceCache[idx]?.let { return it }
        val loaded = runCatching { ResourcesCompat.getFont(context, VhsCatalog.FONTS[idx].resId) }.getOrNull()
            ?: Typeface.DEFAULT_BOLD
        typefaceCache.putIfAbsent(idx, loaded)
        return typefaceCache[idx] ?: loaded
    }

    private fun hasRealText(s: String?): Boolean =
        !s.isNullOrBlank() && !s.trim().equals("null", ignoreCase = true)

    suspend fun getOrGenerateSpine(film: Film): Bitmap = getOrGenerateSpineResult(film).bitmap

    suspend fun getOrGenerateSpineResult(film: Film): ArtRenderResult = withContext(Dispatchers.Default) {
        val file = storage.spineCacheFile(film)
        storage.loadCachedBitmap(file)?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }?.let {
            return@withContext ArtRenderResult(it, true)
        }
        val expectsPoster = hasRealText(film.posterPath) || hasRealText(film.poster)
        val expectsLogo = hasRealText(film.logoPath)
        val preloaded = coroutineScope {
            val posterDeferred = async { if (expectsPoster) tmdb.loadPosterBitmap(film, "w342") else null }
            val logoDeferred = async { if (expectsLogo) tmdb.loadLogoBitmap(film) else null }
            PreloadedArtImages(poster = posterDeferred.await(), logo = logoDeferred.await())
        }
        artSemaphore.withPermit {
            storage.loadCachedBitmap(file)?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }?.let {
                return@withPermit ArtRenderResult(it, true)
            }
            var drawOk = true
            val bmp = runCatching { drawSpineBitmap(film, preloaded) }.getOrElse {
                drawOk = false
                createEmergencySpineBitmap(film)
            }
            val complete = drawOk &&
                (!expectsPoster || preloaded.poster != null) &&
                (!expectsLogo || preloaded.logo != null)
            if (complete) {
                storage.invalidateSpineArt(film.id, exceptFileName = file.name)
                storage.saveCachedBitmap(file, bmp, Bitmap.CompressFormat.JPEG, 90)
            }
            ArtRenderResult(bmp, complete)
        }
    }

    suspend fun getOrGenerateFront(film: Film): Bitmap = getOrGenerateFrontResult(film).bitmap

    suspend fun getOrGenerateFrontResult(film: Film): ArtRenderResult = withContext(Dispatchers.Default) {
        val file = storage.frontCacheFile(film)
        storage.loadCachedBitmap(file)?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }?.let {
            return@withContext ArtRenderResult(it, true)
        }
        val expectsPoster = hasRealText(film.posterPath) || hasRealText(film.poster)
        val posterBmp = if (expectsPoster) tmdb.loadPosterBitmap(film, "w342") else null
        val preloaded = PreloadedArtImages(poster = posterBmp, logo = null)
        artSemaphore.withPermit {
            storage.loadCachedBitmap(file)?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }?.let {
                return@withPermit ArtRenderResult(it, true)
            }
            var drawOk = true
            val bmp = runCatching { drawFrontBitmap(film, preloaded) }.getOrElse {
                drawOk = false
                createEmergencyFrontBitmap(film)
            }
            val complete = drawOk && (!expectsPoster || preloaded.poster != null)
            if (complete) {
                storage.invalidateFrontArt(film.id, exceptFileName = file.name)
                storage.saveCachedBitmap(file, bmp, Bitmap.CompressFormat.JPEG, 90)
            }
            ArtRenderResult(bmp, complete)
        }
    }

    private fun createEmergencySpineBitmap(f: Film): Bitmap {
        val w = VhsCatalog.spineWidth(f) * 3
        val h = 900
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.parseColor("#221B15"))
        }
    }

    private fun createEmergencyFrontBitmap(f: Film): Bitmap {
        return Bitmap.createBitmap(164 * 3, 300 * 3, Bitmap.Config.ARGB_8888).apply {
            val c = Canvas(this)
            c.drawColor(Color.parseColor("#1A1512"))
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F1E2BD")
                textSize = 72f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.DEFAULT_BOLD
            }
            c.drawText(f.title.take(18).uppercase(), width / 2f, height / 2f, p)
        }
    }

    suspend fun ensureWoodTextures(): WoodTextures = withContext(Dispatchers.Default) {
        val v = VhsCatalog.WOOD_VERSION
        val fWp = File(storage.woodDir, "wood_v${v}_wp.jpg")
        val fWt = File(storage.woodDir, "wood_v${v}_wt.jpg")
        val fWpo = File(storage.woodDir, "wood_v${v}_wpo.jpg")
        val fWk = File(storage.woodDir, "wood_v${v}_wk.jpg")
        val fWall = File(storage.woodDir, "wood_v${v}_wall.jpg")

        val cachedWp = storage.loadCachedBitmap(fWp)
        val cachedWt = storage.loadCachedBitmap(fWt)
        val cachedWpo = storage.loadCachedBitmap(fWpo)
        val cachedWk = storage.loadCachedBitmap(fWk)
        val cachedWall = storage.loadCachedBitmap(fWall)
        if (cachedWp != null && cachedWt != null && cachedWpo != null && cachedWk != null && cachedWall != null) {
            return@withContext WoodTextures(cachedWp, cachedWt, cachedWpo, cachedWk, cachedWall)
        }

        val wp = cachedWp ?: generateWoodTexture(
            w = 1200,
            h = 46,
            vertical = false,
            seed = 3,
            dark = 0.88f,
            nails = false,
            litMode = WoodLitMode.SHELF_PLANK,
        ).also {
            storage.saveCachedBitmap(fWp, it, Bitmap.CompressFormat.JPEG, 93)
        }
        val wt = cachedWt ?: generateWoodTexture(
            w = 1200,
            h = 52,
            vertical = false,
            seed = 5,
            dark = 0.90f,
            nails = false,
            litMode = WoodLitMode.TOP_CROWN,
        ).also {
            storage.saveCachedBitmap(fWt, it, Bitmap.CompressFormat.JPEG, 93)
        }
        val wpo = cachedWpo ?: generateWoodTexture(
            w = 52,
            h = 900,
            vertical = true,
            seed = 7,
            dark = 0.86f,
            nails = false,
            litMode = WoodLitMode.NONE,
        ).also {
            storage.saveCachedBitmap(fWpo, it, Bitmap.CompressFormat.JPEG, 93)
        }
        val wk = cachedWk ?: generateWoodTexture(
            w = 360,
            h = 360,
            vertical = true,
            seed = 9,
            dark = 0.36f,
            nails = false,
            litMode = WoodLitMode.NONE,
        ).also {
            storage.saveCachedBitmap(fWk, it, Bitmap.CompressFormat.JPEG, 93)
        }
        val wall = cachedWall ?: generateLitWallTexture(700, 440).also {
            storage.saveCachedBitmap(fWall, it, Bitmap.CompressFormat.JPEG, 95)
        }
        WoodTextures(wp, wt, wpo, wk, wall)
    }

    private enum class WoodLitMode { NONE, TOP_CROWN, SHELF_PLANK }

    /**
     * Physically-based 2D radiosity & Spotlight renderer for the videoclub upper plaster wall (700 x 440 logical units).
     * Zero translucent fog ovals: every pixel computes real matte stucco micro-albedo * (ambient + 3 downward cone lamps + neon tube falloff),
     * plus triangular dithering so 8-bit gradients never show banding rings!
     */
    private fun generateLitWallTexture(w: Int, h: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        // Exact lamp rim positions matching ShelfScreen LAMPS (xUnits, rimY = cordUnits + shadeHeightUnits)
        val lampX = floatArrayOf(135f, 350f, 565f)
        val lampRimY = floatArrayOf(150f, 126f, 158f)
        val zWall = 105f // physical distance from hanging lamp / neon plane to back plaster wall

        for (py in 0 until h) {
            val y = py.toFloat()
            for (px in 0 until w) {
                val x = px.toFloat()

                // 1. Matte dark architectural microcement / plaster wall albedo (subtle mineral grain + fine texture)
                val plasterMacro = fbm(x * 0.014f + 4.1f, y * 0.014f + 1.7f, 3) // ~0..0.88
                val plasterFine = vnz(x * 0.28f + 9.3f, y * 0.28f + 3.5f)
                val plasterGrain = nh(px * 3 + 17, py * 3 + 31)
                // Base reflectance around ~0.16..0.24 (neutral warm charcoal plaster)
                val albedo = (0.155f + (plasterMacro - 0.44f) * 0.075f + (plasterFine - 0.5f) * 0.032f + (plasterGrain - 0.5f) * 0.018f)
                    .coerceIn(0.11f, 0.26f)
                val albR = albedo * 1.04f
                val albG = albedo * 0.99f
                val albB = albedo * 0.97f

                // 2. Low ambient ceiling/room light (darker near very top ceiling above opaque shades)
                val ceilingVert = (y / h.toFloat()).coerceIn(0f, 1f)
                var irR = 30f + ceilingVert * 14f
                var irG = 29f + ceilingVert * 13f
                var irB = 33f + ceilingVert * 14f

                // 3. Three opaque conical pendant lamps: light ONLY projects downward below each shade's rim!
                for (i in 0..2) {
                    val lx = lampX[i]
                    val ly = lampRimY[i]
                    val dy = y - ly
                    // Smooth penumbra right across the rim plane (-8u..+18u) due to recessed bulb & wall offset; zero light above shade!
                    if (dy > -10f) {
                        val rimCutoff = ((dy + 10f) / 28f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
                        val dx = x - lx
                        val dist3dSq = dx * dx + dy * dy + zWall * zWall
                        val dist3d = kotlin.math.sqrt(dist3dSq)
                        // Downward cone directionality: cos(theta) = dy_eff / dist3d, raised to spotlight exponent
                        val dyEff = max(0f, dy + 16f)
                        val cosCone = (dyEff / dist3d).coerceIn(0f, 1f)
                        // Wide conical shade beam cutoff (~58 deg half-angle) with ultra-smooth cubic feathering (NO hard arc!)
                        val radialRatio = abs(dx) / (dyEff * 1.32f + 42f)
                        val coneMask = (1f - radialRatio).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

                        // Inverse-square physical irradiance (warm 2700K incandescent/LED tungsten-warm tone)
                        val atten = (3400000f / (dist3dSq + 9500f)) * cosCone.pow(1.15f) * coneMask * rimCutoff
                        irR += atten * 1.08f
                        irG += atten * 0.84f
                        irB += atten * 0.54f
                    }
                }

                // 4. Physical glass Neon Sign ("CINEMAPP" spans x = 86..614, y = 308..362) illuminating the plaster right behind the letters!
                val clampedNeonX = x.coerceIn(92f, 608f)
                val dxNeon = x - clampedNeonX
                val dyNeon = y - 335f
                // Subtle letter-density modulation along X so the red wall illumination feels cast by actual letter tubes, not a flat oval
                val letterRipple = 0.90f + 0.10f * sin((x - 90f) * 0.095f)
                val dNeonSq = dxNeon * dxNeon * 0.85f + dyNeon * dyNeon * 1.35f + 1350f
                val neonIrr = (360000f / dNeonSq) * letterRipple
                // Subtract shadow cast on wall by top cabinet crown below y = 418
                val cabinetOcc = if (y > 410f) (1f - ((y - 410f) / 22f).coerceIn(0f, 1f) * 0.35f) else 1f

                irR += neonIrr * 1.35f * cabinetOcc
                irG += neonIrr * 0.18f * cabinetOcc
                irB += neonIrr * 0.11f * cabinetOcc

                // 5. Compute reflected radiance = Albedo * Irradiance, with gentle filmic shoulder + triangular dithering
                val dither = (nh(px * 7 + 3, py * 13 + 5) - nh(px * 11 + 19, py * 5 + 23)) * 1.35f
                val outR = (filmicTone(albR * irR) + dither).roundToInt().coerceIn(0, 255)
                val outG = (filmicTone(albG * irG) + dither).roundToInt().coerceIn(0, 255)
                val outB = (filmicTone(albB * irB) + dither).roundToInt().coerceIn(0, 255)
                pixels[py * w + px] = Color.rgb(outR, outG, outB)
            }
        }
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
        return bmp
    }

    private fun filmicTone(v: Float): Float {
        // Preserves deep blacks and rich saturated colors while preventing harsh clipping at 255
        if (v <= 0f) return 0f
        return (255f * (v / (v + 185f)) * 1.38f).coerceAtMost(255f)
    }

    /* ---------- wood procedural generator ---------- */

    private fun nh(x: Int, y: Int): Float {
        var h = x * 374761393 + y * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        val u = (h xor (h ushr 16)).toLong() and 0xFFFFFFFFL
        return u.toFloat() / 4294967296f
    }

    private fun vnz(x: Float, y: Float): Float {
        val xi = floor(x).toInt()
        val yi = floor(y).toInt()
        val xf = x - xi
        val yf = y - yi
        val u = xf * xf * (3f - 2f * xf)
        val v = yf * yf * (3f - 2f * yf)
        val a = nh(xi, yi)
        val b = nh(xi + 1, yi)
        val c = nh(xi, yi + 1)
        val d = nh(xi + 1, yi + 1)
        return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v
    }

    private fun fbm(x: Float, y: Float, octaves: Int): Float {
        var sum = 0f
        var amp = 0.5f
        var cx = x
        var cy = y
        for (i in 0 until octaves) {
            sum += amp * vnz(cx, cy)
            cx *= 2f
            cy *= 2f
            amp *= 0.5f
        }
        return sum
    }

    private fun generateWoodTexture(
        w: Int,
        h: Int,
        vertical: Boolean,
        seed: Int,
        dark: Float,
        nails: Boolean,
        litMode: WoodLitMode = WoodLitMode.NONE,
    ): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        val r = VhsCatalog.rng((seed * 977 + 13).toLong())
        val seedF = seed.toFloat()

        val L = if (vertical) h.toFloat() else w.toFloat()
        val T = if (vertical) w.toFloat() else h.toFloat()
        val lampLogicalX = floatArrayOf(135f, 350f, 565f)

        // Generate 1–3 organic knots along long planks/posts so wood grain physically bends around them
        data class Knot(val ku: Float, val kv: Float, val ru: Float, val rv: Float, val strength: Float)
        val knotCount = when {
            L >= 700f -> 2 + (r() * 2f).toInt()
            L >= 300f -> 1 + (r() * 1.6f).toInt()
            else -> 0
        }
        val knots = buildList {
            for (k in 0 until knotCount) {
                val seg = L / knotCount.coerceAtLeast(1)
                val ku = seg * (k + 0.18f + r() * 0.64f)
                val kv = T * (0.18f + r() * 0.64f)
                val baseR = (T * (0.20f + r() * 0.22f)).coerceIn(7f, 22f)
                add(Knot(ku, kv, baseR * (2.2f + r() * 1.2f), baseR, 0.7f + r() * 0.5f))
            }
        }

        for (py in 0 until h) {
            for (px in 0 until w) {
                val u = if (vertical) py.toFloat() else px.toFloat()
                val v = if (vertical) px.toFloat() else py.toFloat()

                // Displace transverse grain coordinate around physical wood knots + darken knot heartwood
                var knotPush = 0f
                var knotDark = 0f
                for (kn in knots) {
                    val du = (u - kn.ku) / kn.ru
                    val dv = (v - kn.kv) / kn.rv
                    val d2 = du * du + dv * dv
                    if (d2 < 9f) {
                        val falloff = kotlin.math.exp((-d2 * 0.75f).toDouble()).toFloat()
                        knotPush += (if (dv >= 0f) 1f else -1f) * falloff * kn.rv * 0.65f * kn.strength
                        if (d2 < 1.35f) {
                            val core = (1f - d2 / 1.35f).coerceIn(0f, 1f)
                            val ringWave = sin(kotlin.math.sqrt(d2) * 14f) * 0.12f
                            knotDark = max(knotDark, (core * core * 0.72f + ringWave * core).coerceIn(0f, 0.78f))
                        }
                    }
                }

                val vw = v + knotPush
                // Realistic aged solid walnut/oak grain: sharper asymmetric annual growth rings + deep open pores
                val warp = fbm(u * 0.0034f + seedF, vw * 0.022f + seedF, 4) * 6.4f
                val rawRing = sin(vw * 0.165f + warp * 2.7f + seedF * 7f) * 0.5f + 0.5f
                // Asymmetric ring profile: wide warm earlywood bands & crisp dark latewood lines
                val ring = rawRing.pow(0.62f)
                val latewoodVein = (1f - rawRing).pow(4.2f)
                val streak = fbm(u * 0.015f + seedF * 3f, vw * 0.92f, 4)
                val fineFiber = vnz(u * 0.30f, vw * 2.2f)
                val poreNoise = vnz(u * 0.85f + seedF * 11f, vw * 1.35f)
                val deepPore = if (poreNoise > 0.84f) ((poreNoise - 0.84f) / 0.16f) else 0f

                // Subtle aged patina: darker oil/dust accumulation toward board edges, slightly worn lighter center
                val edgeNorm = abs((v / T.coerceAtLeast(1f)) - 0.5f) * 2f
                val wornCenter = (1f - edgeNorm * edgeNorm) * 0.11f
                val ageMottle = fbm(u * 0.007f + seedF * 9f, v * 0.035f + seedF * 2f, 3)

                var t = 0.18f +
                    0.42f * ring +
                    0.26f * streak +
                    0.12f * fineFiber +
                    wornCenter -
                    0.26f * latewoodVein -
                    0.18f * deepPore
                t = (t * (1f - knotDark * 0.72f)).coerceIn(0.02f, 1.05f)

                var cr = (34f + t * 114f + (ageMottle - 0.5f) * 24f - knotDark * 22f) * dark
                var cg = (20f + t * 73f + (ageMottle - 0.5f) * 15f - knotDark * 15f) * dark
                var cb = (12f + t * 44f + (ageMottle - 0.5f) * 9f - knotDark * 10f) * dark

                // Physical surface exposure multiplication (wood grain itself brightens under overhead lamps & crimson neon!)
                if (!vertical && litMode != WoodLitMode.NONE) {
                    val xLog = (px.toFloat() / w.toFloat()) * 700f
                    val yNorm = (py.toFloat() / h.toFloat()).coerceIn(0f, 1f)
                    // 3D rounded plank front-face normal: upper bevel faces upward toward lamps/neon, underside turns away into shadow
                    val topBevel = (1f - yNorm / 0.24f).coerceIn(0f, 1f)
                    val frontFace = (1f - ((yNorm - 0.18f).coerceAtLeast(0f) / 0.82f).pow(1.65f)) * 0.42f + 0.58f

                    // Sum incident warm 2700K light from the 3 overhead pendant lamps at their exact X positions
                    var lampExposure = 0f
                    for (lx in lampLogicalX) {
                        val dx = xLog - lx
                        lampExposure += 1f / (1f + (dx * dx) / 10500f)
                    }
                    // Specular sheen responds more strongly on dense earlywood fibers than inside deep pores
                    val grainReflect = (0.45f + 0.75f * t) * (1f - deepPore * 0.65f)

                    if (litMode == WoodLitMode.TOP_CROWN) {
                        // Top crown sits directly beneath the crimson CINEMAPP neon (x = 88..612) AND the 3 warm lamps
                        val dxNeon = xLog - xLog.coerceIn(95f, 605f)
                        val neonSpan = 1f / (1f + (dxNeon * dxNeon) / 2200f)
                        val letterMod = 0.90f + 0.10f * sin((xLog - 90f) * 0.095f)
                        val neonHit = neonSpan * letterMod * (0.35f + 0.95f * topBevel)
                        val warmHit = lampExposure * (0.22f + 0.58f * topBevel)

                        // Multiply actual wood pigment (dark veins remain dark, warm wood fibers glow crimson + warm gold!)
                        cr = cr * (frontFace * (0.86f + warmHit * 0.68f + neonHit * 1.15f)) +
                            grainReflect * topBevel * (neonHit * 36f + warmHit * 18f)
                        cg = cg * (frontFace * (0.84f + warmHit * 0.52f + neonHit * 0.14f)) +
                            grainReflect * topBevel * (warmHit * 12f + neonHit * 4f)
                        cb = cb * (frontFace * (0.82f + warmHit * 0.34f + neonHit * 0.08f)) +
                            grainReflect * topBevel * (warmHit * 6f + neonHit * 2f)
                    } else if (litMode == WoodLitMode.SHELF_PLANK) {
                        val warmHit = lampExposure * (0.18f + 0.52f * topBevel)
                        cr = cr * (frontFace * (0.84f + warmHit * 0.62f)) + grainReflect * topBevel * warmHit * 16f
                        cg = cg * (frontFace * (0.83f + warmHit * 0.48f)) + grainReflect * topBevel * warmHit * 11f
                        cb = cb * (frontFace * (0.82f + warmHit * 0.32f)) + grainReflect * topBevel * warmHit * 6f
                    }
                }

                val ri = cr.roundToInt().coerceIn(0, 255)
                val gi = cg.roundToInt().coerceIn(0, 255)
                val bi = cb.roundToInt().coerceIn(0, 255)
                pixels[py * w + px] = Color.rgb(ri, gi, bi)
            }
        }
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)

        val x = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.strokeCap = Paint.Cap.ROUND

        // 1. Deep open wood grain pores & dark aged vessels along the board
        paint.style = Paint.Style.STROKE
        for (i in 0 until (L / 4.5f).toInt()) {
            val a = r() * L
            val b = r() * T
            val l = 8f + r() * 56f
            val drift = (r() - 0.5f) * 1.8f
            val x1 = if (vertical) b else a
            val y1 = if (vertical) a else b
            val x2 = if (vertical) b + drift else a + l
            val y2 = if (vertical) a + l else b + drift
            paint.color = if (r() < 0.36f) {
                // Warm worn wood fiber highlight
                Color.argb(((0.06f + r() * 0.11f) * 255).toInt(), 232, 192, 142)
            } else {
                // Dark aged pore / grain vessel
                Color.argb(((0.10f + r() * 0.18f) * 255).toInt(), 14, 7, 3)
            }
            paint.strokeWidth = 0.5f + r() * 0.85f
            x.drawLine(x1, y1, x2, y2, paint)
        }

        // 2. Subtle vintage videoclub wear marks: faint cassette slide scuffs, tiny nicks & hairline age checks
        val scuffCount = max(3, (L / 75f).toInt())
        for (i in 0 until scuffCount) {
            val posAlong = r() * L
            val posAcross = r() * T
            if (r() < 0.55f) {
                // Transverse cassette-sliding wear mark (slightly lighter worn varnish)
                val span = T * (0.25f + r() * 0.55f)
                val startT = (posAcross - span * 0.5f).coerceAtLeast(1f)
                val endT = (posAcross + span * 0.5f).coerceAtMost(T - 1f)
                val wobble = (r() - 0.5f) * 2.5f
                paint.color = Color.argb(((0.05f + r() * 0.08f) * 255).toInt(), 238, 204, 160)
                paint.strokeWidth = 0.6f + r() * 1.1f
                if (vertical) {
                    x.drawLine(startT, posAlong, endT, posAlong + wobble, paint)
                } else {
                    x.drawLine(posAlong, startT, posAlong + wobble, endT, paint)
                }
            } else {
                // Hairline aged wood check / dark scratch
                val len = 14f + r() * 38f
                paint.color = Color.argb(((0.14f + r() * 0.16f) * 255).toInt(), 10, 5, 2)
                paint.strokeWidth = 0.55f + r() * 0.65f
                if (vertical) {
                    x.drawLine(posAcross, posAlong, posAcross + (r() - 0.5f) * 1.6f, posAlong + len, paint)
                } else {
                    x.drawLine(posAlong, posAcross, posAlong + len, posAcross + (r() - 0.5f) * 1.6f, paint)
                }
            }
        }

        // 3. Aged patina & uneven oil darkening pockets (MULTIPLY)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        for (i in 0 until max(3, (L / 180f).toInt())) {
            val sx = r() * w
            val sy = r() * h
            val rad = 32f + r() * 110f
            val alpha = 0.11f + r() * 0.14f
            paint.shader = RadialGradient(
                sx, sy, rad,
                mulWhiteColor(38, 22, 12, alpha),
                Color.WHITE,
                Shader.TileMode.CLAMP,
            )
            x.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        }
        paint.shader = null
        paint.xfermode = null

        if (nails) {
            for (a in listOf(10f, L - 10f)) {
                val nb = T / 2f + (r() - 0.5f) * T * 0.3f
                val cx = if (vertical) nb else a
                val cy = if (vertical) a else nb
                paint.color = Color.parseColor("#14100c")
                x.drawCircle(cx, cy, 2.4f, paint)
            }
        }
        return bmp
    }

    /* ---------- Style computation ---------- */

    data class ComputedStyle(
        val rVals: FloatArray,
        val r: () -> Float,
        val img: Bitmap?,
        val logo: Bitmap?,
        val fontSpec: FontSpec,
        val fontIdx: Int,
        val avg: FloatArray,
        val acc: FloatArray,
        val lum: Float,
        val sch: Int,
        val baseColor: Int,
        val titleColor: Int,
        val dk: Boolean,
        val eff: String,
        val track: Float,
        val ak: String,
    )

    suspend fun styleOf(f: Film, loadImages: Boolean = true): ComputedStyle =
        styleOfInternal(f, loadImages, preloaded = null)

    private suspend fun styleOfInternal(
        f: Film,
        loadImages: Boolean,
        preloaded: PreloadedArtImages?,
    ): ComputedStyle {
        val r = VhsCatalog.rng(VhsCatalog.hashStr("${f.id}:${f.seed ?: 0}"))
        val rVals = FloatArray(48) { r() }
        val img = preloaded?.poster ?: if (loadImages) tmdb.loadPosterBitmap(f, "w342") else null
        val logo = preloaded?.logo ?: if (loadImages) tmdb.loadLogoBitmap(f) else null
        val ak = VhsCatalog.archKey(f, rVals)
        val ar: ArchSpec = VhsCatalog.ARCH[ak]!!
        val fi = if (f.font != null && f.font >= 0 && f.font < VhsCatalog.FONTS.size) {
            f.font
        } else {
            ar.fonts[floor(rVals[0] * ar.fonts.size).toInt().coerceIn(0, ar.fonts.lastIndex)]
        }
        val fontSpec = VhsCatalog.FONTS[fi]

        val (avg, acc) = if (img != null) extractPalette(img) else (floatArrayOf(70f, 55f, 45f) to floatArrayOf(170f, 40f, 30f))
        val lum = lumRgb(avg)
        val hsl = rgb2hsl(acc)

        val rawSch = if (f.scheme != null && f.scheme >= 0) {
            f.scheme
        } else if (img != null) {
            val pool = if (lum < 0.35f) intArrayOf(0, 0, 3, 3, 1) else intArrayOf(0, 1, 1, 3, 2)
            pool[floor(rVals[1] * 5f).toInt().coerceIn(0, 4)]
        } else {
            intArrayOf(0, 0, 1)[floor(rVals[1] * 3f).toInt().coerceIn(0, 2)]
        }
        val sch = if (img == null && rawSch == 3) 0 else rawSch

        val cream = Color.parseColor("#f1e2bd")
        val red = Color.parseColor("#cf3027")
        val ink = Color.parseColor("#1b1410")
        val pair = ar.pairs[floor(rVals[3] * ar.pairs.size).toInt().coerceIn(0, ar.pairs.lastIndex)]

        val baseColor: Int
        var titleColor: Int
        val dk: Boolean
        when (sch) {
            1 -> {
                val l = if (hsl[0] > 40f && hsl[0] < 70f) 52f else 28f + rVals[2] * 12f
                val s = max(38f, min(78f, hsl[1] * 100f))
                baseColor = Color.HSVToColor(hslToHsv(hsl[0], s / 100f, l / 100f))
                dk = l < 45f
                titleColor = if (dk) cream else if (rVals[5] < 0.5f) Color.parseColor("#8f1b14") else ink
            }
            2 -> {
                baseColor = Color.parseColor("#e4d5ac")
                dk = false
                val p1 = Color.parseColor(pair.second)
                titleColor = if (lumColor(p1) < 0.45f) p1 else if (rVals[5] < 0.5f) red else ink
            }
            else -> {
                var b = Color.parseColor(pair.first)
                if (sch == 3 && lumColor(b) > 0.45f) b = Color.parseColor("#16120f")
                val bl = lumColor(b)
                b = mixColor(b, acc, if (bl < 0.45f) 0.1f else 0.06f)
                baseColor = b
                dk = lumColor(b) < 0.45f
                titleColor = Color.parseColor(pair.second)
                val tl = lumColor(titleColor)
                if (dk && tl < 0.4f) titleColor = cream
                if (!dk && tl > 0.6f) titleColor = ink
            }
        }

        val effPool = if (!dk) ar.eff.filter { it != "chromatic" } else ar.eff
        val finalEffPool = effPool.ifEmpty { listOf("plain") }
        val eff = finalEffPool[floor(rVals[4] * finalEffPool.size).toInt().coerceIn(0, finalEffPool.lastIndex)]

        return ComputedStyle(
            rVals = rVals,
            r = r,
            img = img,
            logo = logo,
            fontSpec = fontSpec,
            fontIdx = fi,
            avg = avg,
            acc = acc,
            lum = lum,
            sch = sch,
            baseColor = baseColor,
            titleColor = titleColor,
            dk = dk,
            eff = eff,
            track = ar.track,
            ak = ak,
        )
    }

    /* ---------- Spine drawing ---------- */

    private suspend fun drawSpineBitmap(f: Film, preloaded: PreloadedArtImages): Bitmap {
        val S = 3f
        val W = VhsCatalog.spineWidth(f).toFloat()
        val H = 300f
        val st = styleOfInternal(f, loadImages = false, preloaded = preloaded)
        val rVals = st.rVals
        val r = st.r
        val img = st.img
        val logo = st.logo
        val dk = st.dk
        val eff = st.eff

        val bmp = Bitmap.createBitmap((W * S).toInt(), (H * S).toInt(), Bitmap.Config.ARGB_8888)
        val x = Canvas(bmp)
        x.scale(S, S)

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = st.baseColor
        x.drawRect(0f, 0f, W, H, p)

        val fx = f.fx ?: 0.5f
        val fy = f.fy ?: 0.35f

        if (img != null && st.sch == 3) {
            val zones = arrayOf(0f to 300f, 0f to 210f, 90f to 300f, 30f to 270f)
            val (ya, yb) = zones[floor(rVals[5] * 4f).toInt().coerceIn(0, 3)]
            val layerBmp = Bitmap.createBitmap((W * S).toInt(), (H * S).toInt(), Bitmap.Config.ARGB_8888)
            val tx = Canvas(layerBmp)
            tx.scale(S, S)
            cropDraw(tx, img, 0f, ya, W, yb - ya, fx, fy, 1f + rVals[6] * 0.9f)
            val gp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                shader = LinearGradient(
                    0f, ya, 0f, yb,
                    intArrayOf(
                        if (ya > 0f) Color.TRANSPARENT else Color.BLACK,
                        Color.BLACK,
                        Color.BLACK,
                        if (yb < H) Color.TRANSPARENT else Color.BLACK,
                    ),
                    floatArrayOf(0f, if (ya > 0f) 0.2f else 0f, if (yb < H) 0.8f else 1f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            tx.drawRect(0f, 0f, W, H, gp)
            val dim = Paint().apply {
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
                color = Color.argb((0.38f * 255).toInt(), 0, 0, 0)
            }
            tx.drawRect(0f, 0f, W, H, dim)
            x.drawBitmap(layerBmp, null, RectF(0f, 0f, W, H), null)
            layerBmp.recycle()
        }

        val hasDet = img != null && (f.detail == true || (f.detail == null && rVals[7] < 0.65f))
        if (hasDet) {
            val D = W - 6f
            val cy = 222f
            val layerBmp = Bitmap.createBitmap((W * S).toInt(), (H * S).toInt(), Bitmap.Config.ARGB_8888)
            val tx = Canvas(layerBmp)
            tx.scale(S, S)
            val useScreen = st.lum < 0.42f
            if (useScreen) {
                cropDraw(tx, img, W / 2f - D / 2f, cy - D / 2f, D, D, fx, fy, 2.1f + rVals[8])
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                    shader = RadialGradient(
                        W / 2f, cy, D / 2f,
                        intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT),
                        floatArrayOf(0f, 0.44f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                tx.drawRect(0f, 0f, W, H, maskPaint)
            } else {
                // PorterDuff.Mode.MULTIPLY zeroes dst where src alpha is 0, so pad outside circle with opaque WHITE
                tx.drawColor(Color.WHITE)
                cropDraw(tx, img, W / 2f - D / 2f, cy - D / 2f, D, D, fx, fy, 2.1f + rVals[8])
                val fadeToWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        W / 2f, cy, D / 2f,
                        intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.WHITE),
                        floatArrayOf(0f, 0.44f, 1f),
                        Shader.TileMode.CLAMP,
                    )
                }
                tx.drawRect(0f, 0f, W, H, fadeToWhite)
            }
            val compPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                xfermode = PorterDuffXfermode(if (useScreen) PorterDuff.Mode.SCREEN else PorterDuff.Mode.MULTIPLY)
            }
            x.drawBitmap(layerBmp, null, RectF(0f, 0f, W, H), compPaint)
            layerBmp.recycle()
        }

        // Title layer
        val zoneTop = 64f
        val zoneBot = if (hasDet) 200f else 238f
        val len = zoneBot - zoneTop
        val thick = W - 8f
        val titleLayer = Bitmap.createBitmap((W * S).toInt(), (H * S).toInt(), Bitmap.Config.ARGB_8888)
        val tx = Canvas(titleLayer)
        tx.scale(S, S)
        val titleTypeface = getTypeface(st.fontIdx)

        fun paintTitle(dx: Float, dy: Float, col: Int, lighter: Boolean = false) {
            tx.save()
            tx.translate(W / 2f + dx + (rVals[10] - 0.5f) * 1.5f, (zoneTop + zoneBot) / 2f + dy)
            tx.rotate(90f)
            if (logo != null && !logo.isRecycled && logo.width > 0 && logo.height > 0) {
                val ar = logo.width.toFloat() / logo.height.toFloat()
                var lw = len
                var lh = lw / ar
                if (lh > thick) {
                    lh = thick
                    lw = lh * ar
                }
                val lc = Bitmap.createBitmap((lw * S).toInt().coerceAtLeast(1), (lh * S).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                val lx = Canvas(lc)
                lx.drawBitmap(logo, null, RectF(0f, 0f, lc.width.toFloat(), lc.height.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
                val tintPaint = Paint().apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                    color = col
                }
                lx.drawRect(0f, 0f, lc.width.toFloat(), lc.height.toFloat(), tintPaint)
                val dp = Paint(Paint.FILTER_BITMAP_FLAG)
                if (lighter) dp.xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
                tx.drawBitmap(lc, null, RectF(-lw / 2f, -lh / 2f, lw / 2f, lh / 2f), dp)
                lc.recycle()
            } else if (f.title.isNotBlank()) {
                val txt = f.title.uppercase()
                val tr = st.track
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = titleTypeface
                    textSize = 100f
                    color = col
                    if (lighter) xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
                }

                fun measureTracked(t: String): Float {
                    if (t.isEmpty()) return 0f
                    if (tr <= 0.025f) return tp.measureText(t)
                    var sum = 0f
                    var count = 0
                    for (ch in t) {
                        sum += tp.measureText(ch.toString())
                        count++
                    }
                    return sum + tr * 100f * (count - 1)
                }

                val w1 = measureTracked(txt).coerceAtLeast(1f)
                val s1 = min(thick * 1.15f, len / w1 * 100f)
                var lines = listOf(txt)
                var sz = s1
                val words = txt.split(" ").filter { it.isNotBlank() }
                if (words.size > 1 && s1 < thick * 0.62f) {
                    var bi = 1
                    var bd = Float.MAX_VALUE
                    for (i in 1 until words.size) {
                        val a = words.subList(0, i).joinToString(" ")
                        val b = words.subList(i, words.size).joinToString(" ")
                        val m = max(measureTracked(a), measureTracked(b))
                        if (m < bd) {
                            bd = m
                            bi = i
                        }
                    }
                    val s2 = min(thick * 0.5f, len / bd.coerceAtLeast(1f) * 100f)
                    if (s2 > s1 * 1.05f) {
                        sz = s2
                        lines = listOf(words.subList(0, bi).joinToString(" "), words.subList(bi, words.size).joinToString(" "))
                    }
                }
                tp.textSize = sz
                val fm = tp.fontMetrics
                val vCenterOffset = -(fm.ascent + fm.descent) / 2f
                lines.forEachIndexed { idx, line ->
                    val yy = (idx - (lines.size - 1) / 2f) * sz * 0.98f + vCenterOffset
                    if (tr > 0.025f) {
                        val chars = line.toCharArray()
                        val widths = FloatArray(chars.size) { tp.measureText(chars[it].toString()) }
                        val tot = widths.sum() + tr * sz * (chars.size - 1).coerceAtLeast(0)
                        var px = -tot / 2f
                        tp.textAlign = Paint.Align.LEFT
                        chars.forEachIndexed { k, ch ->
                            tx.drawText(ch.toString(), px, yy, tp)
                            px += widths[k] + tr * sz
                        }
                    } else {
                        tp.textAlign = Paint.Align.CENTER
                        tx.drawText(line, 0f, yy, tp)
                    }
                }
            }
            tx.restore()
        }

        when (eff) {
            "chromatic" -> {
                paintTitle(-1.1f, 0f, Color.parseColor("#ff2a1a"))
                paintTitle(1.1f, 0f, Color.parseColor("#2a6bff"), lighter = true)
                paintTitle(0f, 0f, st.titleColor)
            }
            "shadow" -> {
                val sc = if (dk) Color.argb(191, 0, 0, 0) else Color.argb(89, 60, 30, 10)
                paintTitle(0.9f, 0.9f, sc)
                paintTitle(0f, 0f, st.titleColor)
            }
            else -> paintTitle(0f, 0f, st.titleColor)
        }

        wearInk(tx, W, H, r, if (eff == "cracked") 520 else 170, if (eff == "cracked") 16 else 3)
        val tlPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (eff == "chromatic") {
            tlPaint.setShadowLayer(5f, 0f, 0f, Color.argb(204, 255, 200, 140))
        }
        x.drawBitmap(titleLayer, null, RectF(0f, 0f, W, H), tlPaint)
        titleLayer.recycle()

        // Credits / small print
        val inkColor = Color.parseColor(if (dk) "#e9d9b3" else "#2a1a10")
        val oswaldTypeface = getTypeface(14)
        val cast = f.cast.take(2)
        cast.forEachIndexed { i, name ->
            val ls = split2(name)
            val y0 = if (cast.size == 1) 22f else 12f + i * 22f
            ls.forEachIndexed { j, line ->
                tinyText(x, line, W / 2f, y0 + j * 7f, W - 9f, 6.2f, oswaldTypeface, inkColor, 0.8f)
            }
        }
        if (cast.isEmpty() && f.director.isNullOrBlank()) {
            vhsLogo(x, W / 2f, 14f, min(26f, W - 10f), 12f, inkColor)
        }
        var by = 252f
        if (!f.director.isNullOrBlank()) {
            tinyText(x, "A FILM BY", W / 2f, by - 2f, W - 8f, 4.2f, oswaldTypeface, inkColor, 0.65f)
            split2(f.director).forEachIndexed { j, line ->
                tinyText(x, line, W / 2f, by + 5f + j * 7f, W - 9f, 6.2f, oswaldTypeface, inkColor, 0.85f)
            }
            by += 21f
        }
        val yearText = f.year?.takeIf { hasRealText(it) }.orEmpty()
        if (cast.isNotEmpty() || !f.director.isNullOrBlank()) {
            vhsLogo(x, W / 2f, by + 1f, min(24f, W - 12f), 11f, inkColor)
            tinyText(x, yearText, W / 2f, min(by + 17f, 296f), W - 8f, 6f, oswaldTypeface, inkColor, 0.75f)
        } else {
            tinyText(x, yearText, W / 2f, 288f, W - 8f, 6.5f, oswaldTypeface, inkColor, 0.75f)
        }

        // Stickers: Pendientes -> "RESERVADA" sticker; otherwise rental barcode sticker
        if (f.isPending) {
            val sy = if (rVals[13] < 0.55f) 238f else 54f
            reservedSticker(x, W / 2f + (rVals[12] - 0.5f) * 3f, sy, W - 6f, min(17f, W * 0.38f), (rVals[15] - 0.5f) * 0.16f)
        } else if (rVals[11] < 0.5f) {
            rentalSticker(
                x, r,
                W / 2f + (rVals[12] - 0.5f) * 4f,
                if (rVals[13] < 0.55f) 239f else 55f,
                W - 8f,
                min(15f, W * 0.34f),
                (rVals[15] - 0.5f) * 0.14f,
            )
        }

        // Spine cylindrical shading
        val shade = Paint().apply {
            shader = LinearGradient(
                0f, 0f, W, 0f,
                intArrayOf(
                    Color.argb(97, 0, 0, 0),
                    Color.TRANSPARENT,
                    Color.argb(13, 255, 255, 255),
                    Color.TRANSPARENT,
                    Color.argb(115, 0, 0, 0),
                ),
                floatArrayOf(0f, 0.1f, 0.22f, 0.88f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        x.drawRect(0f, 0f, W, H, shade)

        age(x, W, H, r, stains = 2, creases = 2 + floor(rVals[17] * 2f).toInt(), edge = 2.1f, long = true, scratch = 26)
        grain(bmp, r, 26f)
        return bmp
    }

    /* ---------- Front cover drawing ---------- */

    private suspend fun drawFrontBitmap(f: Film, preloaded: PreloadedArtImages): Bitmap {
        val S = 3f
        val FW = 164f
        val FH = 300f
        val st = styleOfInternal(f, loadImages = false, preloaded = preloaded)
        val bmp = Bitmap.createBitmap((FW * S).toInt(), (FH * S).toInt(), Bitmap.Config.ARGB_8888)
        val x = Canvas(bmp)
        x.scale(S, S)

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = st.baseColor
        x.drawRect(0f, 0f, FW, FH, p)

        val tf = getTypeface(st.fontIdx)
        if (st.img != null) {
            cropDraw(x, st.img, 0f, 0f, FW, FH, f.fx ?: 0.5f, 0.5f, 1f)
        } else {
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = tf
                textSize = 34f
                color = st.titleColor
                textAlign = Paint.Align.CENTER
            }
            val title = f.title.uppercase()
            val mw = tp.measureText(title)
            if (mw > FW - 16f) tp.textSize = 34f * (FW - 16f) / mw
            val fm = tp.fontMetrics
            x.drawText(title, FW / 2f, FH / 2f - (fm.ascent + fm.descent) / 2f, tp)
        }

        val gradPaint = Paint().apply {
            shader = LinearGradient(
                0f, FH - 44f, 0f, FH,
                intArrayOf(Color.TRANSPARENT, Color.argb(209, 0, 0, 0), Color.argb(235, 0, 0, 0)),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        x.drawRect(0f, FH - 44f, FW, FH, gradPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            textSize = 17f
            color = Color.parseColor("#f1e2bd")
            textAlign = Paint.Align.LEFT
        }
        val upTitle = f.title.uppercase()
        val wTitle = titlePaint.measureText(upTitle)
        if (wTitle > FW - 60f) titlePaint.textSize = 17f * (FW - 60f) / wTitle
        val fm2 = titlePaint.fontMetrics
        x.drawText(upTitle, 9f, FH - 14f - (fm2.ascent + fm2.descent) / 2f, titlePaint)

        vhsLogo(x, FW - 24f, FH - 24f, 30f, 13f, Color.parseColor("#f1e2bd"))

        val sheen = Paint().apply {
            shader = LinearGradient(
                0f, 0f, FW, FH,
                intArrayOf(
                    Color.argb(26, 255, 255, 255),
                    Color.TRANSPARENT,
                    Color.argb(13, 255, 255, 255),
                    Color.argb(31, 0, 0, 0),
                ),
                floatArrayOf(0f, 0.35f, 0.6f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        x.drawRect(0f, 0f, FW, FH, sheen)

        if (f.isPending) {
            reservedSticker(x, 42f + st.rVals[12] * 28f, 26f, 64f, 22f, (st.rVals[13] - 0.5f) * 0.22f)
        } else if (st.rVals[11] < 0.8f) {
            rentalSticker(x, st.r, 28f + st.rVals[12] * 20f, 22f, 36f, 16f, (st.rVals[13] - 0.5f) * 0.2f)
        }

        age(x, FW, FH, st.r, stains = 3, creases = 3, edge = 2.6f, long = false, scratch = 50)
        grain(bmp, st.r, 22f)
        return bmp
    }

    /* ---------- Drawing helpers ---------- */

    private fun cropDraw(x: Canvas, img: Bitmap, dx: Float, dy: Float, dw: Float, dh: Float, fx: Float, fy: Float, zoom: Float) {
        if (img.isRecycled || img.width <= 0 || img.height <= 0 || dw <= 0f || dh <= 0f) return
        val safeFx = fx.coerceIn(0f, 1f)
        val safeFy = fy.coerceIn(0f, 1f)
        val safeZoom = zoom.coerceAtLeast(1f)
        val iw = img.width.toFloat()
        val ih = img.height.toFloat()
        val ir = iw / ih.coerceAtLeast(1f)
        val dr = dw / dh.coerceAtLeast(1f)
        val sw: Float
        val sh: Float
        if (ir > dr) {
            sh = (ih / safeZoom).coerceIn(1f, ih)
            sw = (sh * dr).coerceIn(1f, iw)
        } else {
            sw = (iw / safeZoom).coerceIn(1f, iw)
            sh = (sw / dr).coerceIn(1f, ih)
        }
        val sx = max(0f, min(iw - sw, safeFx * iw - sw / 2f))
        val sy = max(0f, min(ih - sh, safeFy * ih - sh / 2f))
        val left = sx.toInt().coerceIn(0, img.width - 1)
        val top = sy.toInt().coerceIn(0, img.height - 1)
        val right = (sx + sw).roundToInt().coerceIn(left + 1, img.width)
        val bottom = (sy + sh).roundToInt().coerceIn(top + 1, img.height)
        val srcRect = android.graphics.Rect(left, top, right, bottom)
        val dstRect = RectF(dx, dy, dx + dw, dy + dh)
        x.drawBitmap(img, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
    }

    private fun rentalSticker(x: Canvas, r: () -> Float, cx: Float, cy: Float, w: Float, h: Float, rotRad: Float) {
        x.save()
        x.translate(cx, cy)
        x.rotate(Math.toDegrees(rotRad.toDouble()).toFloat())

        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#e8dbb6")
            setShadowLayer(2.5f, 0f, 0.8f, Color.argb(128, 0, 0, 0))
        }
        x.drawRect(-w / 2f, -h / 2f, w / 2f, h / 2f, bg)
        bg.clearShadowLayer()

        val stain = Paint().apply {
            shader = RadialGradient(
                w * 0.2f, h * 0.1f, w * 0.8f,
                Color.argb(71, 150, 100, 30),
                Color.argb(0, 150, 100, 30),
                Shader.TileMode.CLAMP,
            )
        }
        x.drawRect(-w / 2f, -h / 2f, w / 2f, h / 2f, stain)

        val bar = Paint().apply { color = Color.argb(224, 20, 15, 10) }
        var px = -w / 2f + w * 0.08f
        val bh = h * 0.55f
        while (px < w / 2f - w * 0.08f) {
            val bw = 0.3f + r() * 0.9f
            if (r() < 0.62f) {
                x.drawRect(px, -h / 2f + h * 0.1f, px + bw, -h / 2f + h * 0.1f + bh, bar)
            }
            px += bw + 0.25f + r() * 0.5f
        }

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = getTypeface(14)
            textSize = 3.6f
            color = Color.argb(224, 20, 15, 10)
            textAlign = Paint.Align.CENTER
        }
        val code = (10000 + floor(r() * 89999f).toInt()).toString()
        val fm = numPaint.fontMetrics
        x.drawText(code, 0f, h * 0.32f - (fm.ascent + fm.descent) / 2f, numPaint)

        val corner = Path().apply {
            moveTo(w / 2f, h / 2f)
            lineTo(w / 2f - w * 0.22f, h / 2f)
            lineTo(w / 2f, h / 2f - h * 0.3f)
            close()
        }
        x.drawPath(corner, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(140, 255, 250, 235) })
        x.restore()
    }

    /** Vintage video-club "RESERVADA" sticker for Pendientes (unrated wishlist tapes) */
    private fun reservedSticker(x: Canvas, cx: Float, cy: Float, w: Float, h: Float, rotRad: Float) {
        x.save()
        x.translate(cx, cy)
        x.rotate(Math.toDegrees(rotRad.toDouble()).toFloat())

        val rect = RectF(-w / 2f, -h / 2f, w / 2f, h / 2f)
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#f6dc74")
            setShadowLayer(2.5f, 0f, 0.9f, Color.argb(150, 0, 0, 0))
        }
        x.drawRoundRect(rect, 1.5f, 1.5f, basePaint)
        basePaint.clearShadowLayer()

        // Crimson top stripe + inner frame
        val stripe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#c8261d") }
        x.drawRect(-w / 2f + 1.2f, -h / 2f + 1.2f, w / 2f - 1.2f, -h / 2f + h * 0.26f, stripe)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.7f
            color = Color.parseColor("#a61c14")
        }
        x.drawRoundRect(RectF(-w / 2f + 1.1f, -h / 2f + 1.1f, w / 2f - 1.1f, h / 2f - 1.1f), 1f, 1f, border)

        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = getTypeface(1) // Anton bold condensed
            color = Color.parseColor("#9e1610")
            textAlign = Paint.Align.CENTER
            textSize = h * 0.48f
        }
        val label = "RESERVADA"
        val tw = tp.measureText(label)
        if (tw > w - 4f) tp.textSize *= (w - 4f) / tw
        val fm = tp.fontMetrics
        x.drawText(label, 0f, h * 0.14f - (fm.ascent + fm.descent) / 2f, tp)

        // Peeled corner highlight
        val corner = Path().apply {
            moveTo(w / 2f, h / 2f)
            lineTo(w / 2f - w * 0.18f, h / 2f)
            lineTo(w / 2f, h / 2f - h * 0.28f)
            close()
        }
        x.drawPath(corner, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(150, 255, 250, 220) })
        x.restore()
    }

    private fun age(x: Canvas, W: Float, H: Float, r: () -> Float, stains: Int, creases: Int, edge: Float, long: Boolean, scratch: Int) {
        val stainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        }
        for (i in 0 until stains) {
            val sx = r() * W
            val sy = r() * H
            val rad = max(W, H) * (0.12f + r() * 0.2f) + W * 0.3f
            val a = 0.1f + r() * 0.16f
            stainPaint.shader = RadialGradient(
                sx, sy, rad,
                intArrayOf(
                    mulWhiteColor(120, 78, 28, a),
                    mulWhiteColor(120, 78, 28, a * 0.4f),
                    Color.WHITE,
                ),
                floatArrayOf(0f, 0.6f, 1f),
                Shader.TileMode.CLAMP,
            )
            x.drawRect(0f, 0f, W, H, stainPaint)
        }

        val warmPaint = Paint().apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            color = Color.argb(15, 255, 236, 205)
        }
        x.drawRect(0f, 0f, W, H, warmPaint)

        val creasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        for (i in 0 until creases) {
            val horiz = if (long) r() < 0.85f else r() < 0.5f
            val span = if (horiz) H else W
            val p = 0.12f * span + r() * 0.76f * span
            val t0 = r() * 0.5f
            val t1 = min(1f, t0 + 0.3f + r() * 0.4f)
            val path = Path()
            var first = true
            var t = t0
            while (t <= t1) {
                val a = t * (if (horiz) W else H)
                val b = p + sin(t * 6f + r()) * 0.5f
                val px = if (horiz) a else b
                val py = if (horiz) b else a
                if (first) { path.moveTo(px, py); first = false } else path.lineTo(px, py)
                t += 0.05f
            }
            creasePaint.color = Color.argb(77, 0, 0, 0)
            creasePaint.strokeWidth = 0.55f
            x.drawPath(path, creasePaint)
            x.save()
            x.translate(if (horiz) 0f else 0.7f, if (horiz) 0.7f else 0f)
            creasePaint.color = Color.argb(82, 255, 240, 210)
            creasePaint.strokeWidth = 0.45f
            x.drawPath(path, creasePaint)
            x.restore()
        }

        edges(x, W, H, r, edge)

        val scrPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeCap = Paint.Cap.ROUND
            style = Paint.Style.STROKE
        }
        for (i in 0 until scratch) {
            val sx = r() * W
            val sy = r() * H
            val l = 2f + r() * (if (long) 14f else 30f)
            scrPaint.color = Color.argb(((0.12f + r() * 0.2f) * 255).toInt(), 255, 248, 230)
            scrPaint.strokeWidth = 0.2f + r() * 0.3f
            x.drawLine(sx, sy, sx + (r() - 0.5f) * l * 0.35f, sy + l * (if (r() < 0.5f) 1f else -1f), scrPaint)
        }
    }

    private fun edges(x: Canvas, W: Float, H: Float, r: () -> Float, k: Float) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = Color.argb(242, 206, 188, 150)
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.3f
            color = Color.argb(102, 70, 48, 25)
        }
        for (side in 0 until 4) {
            val horiz = side < 2
            val len = if (horiz) W else H
            val maxD = if (horiz) k * 1.6f else k * 0.7f
            val path = Path()
            var first = true
            var p = 0f
            while (p <= len) {
                val d = r().pow(2.4f) * maxD * (if (r() < 0.04f) 2.4f else 1f) + 0.15f
                val ptX = when (side) {
                    0, 1 -> p
                    2 -> d
                    else -> W - d
                }
                val ptY = when (side) {
                    0 -> d
                    1 -> H - d
                    else -> p
                }
                if (first) { path.moveTo(ptX, ptY); first = false } else path.lineTo(ptX, ptY)
                p += 1.2f
            }
            when (side) {
                0 -> { path.lineTo(W, 0f); path.lineTo(0f, 0f) }
                1 -> { path.lineTo(W, H); path.lineTo(0f, H) }
                2 -> { path.lineTo(0f, H); path.lineTo(0f, 0f) }
                else -> { path.lineTo(W, H); path.lineTo(W, 0f) }
            }
            path.close()
            x.drawPath(path, fillPaint)
            x.drawPath(path, strokePaint)
        }
    }

    private fun getNoiseTable(): IntArray {
        noiseBytes?.let { return it }
        return synchronized(this) {
            noiseBytes ?: run {
                val table = IntArray(256 * 256)
                val nr = VhsCatalog.rng(918273L)
                for (i in table.indices) {
                    table[i] = (nr() * 255f).toInt().coerceIn(0, 255)
                }
                noiseBytes = table
                table
            }
        }
    }

    private fun grain(bmp: Bitmap, r: () -> Float, amt: Float) {
        val table = getNoiseTable()
        val ox = floor(r() * 256f).toInt() and 255
        val oy = floor(r() * 256f).toInt() and 255
        val ga = (min(1f, amt / 42f) * 255f).roundToInt().coerceIn(0, 255)
        val invGa = 255 - ga
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        for (py in 0 until h) {
            val rowNoiseOffset = ((py + oy) and 255) shl 8
            val rowOffset = py * w
            for (pxIdx in 0 until w) {
                val c = px[rowOffset + pxIdx]
                val s = table[rowNoiseOffset or ((pxIdx + ox) and 255)]
                val dr = (c shr 16) and 0xFF
                val dg = (c shr 8) and 0xFF
                val db = c and 0xFF
                val or = if (dr < 128) (2 * dr * s) / 255 else 255 - (2 * (255 - dr) * (255 - s)) / 255
                val og = if (dg < 128) (2 * dg * s) / 255 else 255 - (2 * (255 - dg) * (255 - s)) / 255
                val ob = if (db < 128) (2 * db * s) / 255 else 255 - (2 * (255 - db) * (255 - s)) / 255
                val rr = (dr * invGa + or * ga) / 255
                val rg = (dg * invGa + og * ga) / 255
                val rb = (db * invGa + ob * ga) / 255
                px[rowOffset + pxIdx] = (c and 0xFF000000.toInt()) or (rr shl 16) or (rg shl 8) or rb
            }
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h)
    }

    private fun wearInk(x: Canvas, W: Float, H: Float, r: () -> Float, n: Int, cracks: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            color = Color.BLACK
        }
        p.style = Paint.Style.FILL
        for (i in 0 until n) {
            p.alpha = ((0.4f + r() * 0.6f) * 255).toInt()
            x.drawCircle(r() * W, r() * H, 0.15f + r() * r() * 0.9f, p)
        }
        p.style = Paint.Style.STROKE
        for (k in 0 until cracks) {
            var px = r() * W
            var py = r() * H
            p.alpha = 230
            p.strokeWidth = 0.25f + r() * 0.35f
            val path = Path().apply { moveTo(px, py) }
            val steps = 6 + floor(r() * 6f).toInt()
            for (j in 0 until steps) {
                px += (r() - 0.5f) * 7f
                py += (r() - 0.3f) * 9f
                path.lineTo(px, py)
            }
            x.drawPath(path, p)
        }
    }

    private fun tinyText(x: Canvas, t: String, cx: Float, y: Float, maxW: Float, size: Float, tf: Typeface, col: Int, al: Float) {
        if (t.isBlank()) return
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = tf
            textSize = size
            color = col
            alpha = (al * 255).toInt().coerceIn(0, 255)
            textAlign = Paint.Align.CENTER
        }
        val w = p.measureText(t)
        if (w > maxW && w > 0f) p.textSize = size * maxW / w
        val fm = p.fontMetrics
        x.drawText(t, cx, y - (fm.ascent + fm.descent) / 2f, p)
    }

    private fun split2(n: String): List<String> {
        val w = n.trim().uppercase().split("\\s+".toRegex()).filter { it.isNotBlank() }
        return if (w.size < 2) listOf(w.firstOrNull().orEmpty()) else listOf(w.dropLast(1).joinToString(" "), w.last())
    }

    private fun vhsLogo(x: Canvas, cx: Float, y: Float, w: Float, h: Float, col: Int) {
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.9f
            color = col
            alpha = 230
        }
        x.drawRoundRect(RectF(cx - w / 2f, y, cx + w / 2f, y + h), 1.6f, 1.6f, stroke)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = getTypeface(1)
            textSize = h * 0.78f
            color = col
            alpha = 230
            textAlign = Paint.Align.CENTER
        }
        val fm = fill.fontMetrics
        x.drawText("VHS", cx, y + h * 0.54f - (fm.ascent + fm.descent) / 2f, fill)
    }

    /* ---------- Color math ---------- */

    private fun extractPalette(img: Bitmap): Pair<FloatArray, FloatArray> {
        val small = Bitmap.createScaledBitmap(img, 24, 36, true)
        val px = IntArray(24 * 36)
        small.getPixels(px, 0, 24, 0, 0, 24, 36)
        if (small !== img) small.recycle()
        var rSum = 0f
        var gSum = 0f
        var bSum = 0f
        data class Sc(val score: Float, val r: Int, val g: Int, val b: Int)
        val scored = ArrayList<Sc>(px.size)
        for (c in px) {
            val rr = Color.red(c)
            val gg = Color.green(c)
            val bb = Color.blue(c)
            rSum += rr
            gSum += gg
            bSum += bb
            val mx = max(rr, max(gg, bb)).toFloat()
            val mn = min(rr, min(gg, bb)).toFloat()
            val s = (mx - mn) / (if (mx == 0f) 1f else mx)
            val v = mx / 255f
            val sc = s * min(1f, v * 1.6f) * (if (v > 0.2f) 1f else 0.2f)
            scored.add(Sc(sc, rr, gg, bb))
        }
        scored.sortByDescending { it.score }
        val top = scored.take(10)
        val n = px.size.toFloat()
        val avg = floatArrayOf(rSum / n, gSum / n, bSum / n)
        val acc = floatArrayOf(
            top.map { it.r }.average().toFloat(),
            top.map { it.g }.average().toFloat(),
            top.map { it.b }.average().toFloat(),
        )
        return avg to acc
    }

    private fun mulWhiteColor(r: Int, g: Int, b: Int, alpha: Float): Int {
        val a = alpha.coerceIn(0f, 1f)
        val mr = (255f * (1f - a + a * (r / 255f))).roundToInt().coerceIn(0, 255)
        val mg = (255f * (1f - a + a * (g / 255f))).roundToInt().coerceIn(0, 255)
        val mb = (255f * (1f - a + a * (b / 255f))).roundToInt().coerceIn(0, 255)
        return Color.rgb(mr, mg, mb)
    }

    private fun lumRgb(c: FloatArray): Float = (0.299f * c[0] + 0.587f * c[1] + 0.114f * c[2]) / 255f
    private fun lumColor(c: Int): Float = (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) / 255f
    private fun mixColor(base: Int, acc: FloatArray, k: Float): Int {
        val r = (Color.red(base) * (1f - k) + acc[0] * k).roundToInt().coerceIn(0, 255)
        val g = (Color.green(base) * (1f - k) + acc[1] * k).roundToInt().coerceIn(0, 255)
        val b = (Color.blue(base) * (1f - k) + acc[2] * k).roundToInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun rgb2hsl(rgb: FloatArray): FloatArray {
        val r = rgb[0] / 255f
        val g = rgb[1] / 255f
        val b = rgb[2] / 255f
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val l = (mx + mn) / 2f
        var h = 0f
        var s = 0f
        if (mx != mn) {
            val d = mx - mn
            s = if (l > 0.5f) d / (2f - mx - mn) else d / (mx + mn)
            h = when (mx) {
                r -> (g - b) / d + (if (g < b) 6f else 0f)
                g -> (b - r) / d + 2f
                else -> (r - g) / d + 4f
            }
            h *= 60f
        }
        return floatArrayOf(h, s, l)
    }

    private fun hslToHsv(h: Float, s: Float, l: Float): FloatArray {
        val v = l + s * min(l, 1f - l)
        val sv = if (v == 0f) 0f else 2f * (1f - l / v)
        return floatArrayOf((h % 360f + 360f) % 360f, sv.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
    }
}
