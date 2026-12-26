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
                storage.saveCachedBitmap(file, bmp, Bitmap.CompressFormat.PNG, 100)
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
                storage.saveCachedBitmap(file, bmp, Bitmap.CompressFormat.PNG, 100)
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

        // 1. Unique per-film bespoke background treatment (~70% of tapes get an editorial/genre background pattern; ~30% stay pure solid cardboard)
        drawSpineBackgroundFlair(x, f, st, W, H, rVals)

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

        val hasDet = img != null && (f.detail == true || (f.detail == null && rVals[7] < 0.44f))
        // Only ~12% of tapes without poster cutout get a small, tasteful film motif (or when the title matches an iconic keyword!)
        val hasIconicKeyword = matchesIconicMotifKeyword(f.title)
        val wantsEmblem = !hasDet && ((hasIconicKeyword && rVals[26] < 0.45f) || rVals[26] < 0.09f)

        if (hasDet) {
            val D = W - 6f
            val cy = 221f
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

            // Optional thin vintage print frame around the poster window on some editions (~35%)
            if (rVals[27] < 0.35f) {
                val fp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 0.65f
                    color = st.titleColor
                    alpha = 110
                }
                x.drawCircle(W / 2f, cy, D * 0.42f, fp)
            }
        }

        // 2. Bespoke film/genre vector illustration motif (knives, dunes, moons, stars, reels, crosshairs, retro emblems, etc.)
        if (wantsEmblem) {
            val emblemY = if (hasDet) 52f else 222f
            val emblemSize = if (hasDet) min(14f, W * 0.34f) else min(24f, W * 0.56f)
            drawFilmMotifIllustration(x, f, st, W / 2f, emblemY, emblemSize, rVals)
        }

        // Title layer
        val zoneTop = if (wantsEmblem && hasDet) 68f else 64f
        val zoneBot = if (hasDet || wantsEmblem) 200f else 238f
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

        val wearSeed = (rVals[18] * 9000f + 17f)
        val conditionLevel = computeConditionLevel(rVals) // 0.18 (well-kept) .. 1.0 (heavily rented videoclub classic)
        wearInkOrganic(tx, W, H, wearSeed, conditionLevel * (if (eff == "cracked") 1.35f else 0.85f))

        val tlPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        if (eff == "chromatic") {
            tlPaint.setShadowLayer(5f, 0f, 0f, Color.argb(204, 255, 200, 140))
        }
        x.drawBitmap(titleLayer, null, RectF(0f, 0f, W, H), tlPaint)
        titleLayer.recycle()

        // Credits / small print — varied vintage VHS layout styles so neighboring spines don't look like clones!
        val inkColor = Color.parseColor(if (dk) "#e9d9b3" else "#2a1a10")
        val oswaldTypeface = getTypeface(14)
        val cleanClassicLayout = rVals[31] < 0.42f // ~42% follow the clean Dune/Viernes13/LaOdisea layout (cast top, large title, VHS bottom)
        val cast = f.cast.take(if (cleanClassicLayout) 3 else 2)
        if (cleanClassicLayout && cast.isNotEmpty()) {
            // Compact uppercase surname stack at top (just like CHALAMET / ZENDAYA / FERGUSON in the reference!)
            val topY = 14f
            val lineStep = 7.4f
            cast.forEachIndexed { i, name ->
                val surname = name.trim().uppercase().split("\\s+".toRegex()).lastOrNull().orEmpty()
                if (surname.isNotBlank()) {
                    tinyText(x, surname, W / 2f, topY + i * lineStep, W - 9f, 6.2f, oswaldTypeface, inkColor, 0.86f)
                }
            }
        } else {
            cast.forEachIndexed { i, name ->
                val ls = split2(name)
                val y0 = if (cast.size == 1) 22f else 12f + i * 22f
                ls.forEachIndexed { j, line ->
                    tinyText(x, line, W / 2f, y0 + j * 7f, W - 9f, 6.2f, oswaldTypeface, inkColor, 0.8f)
                }
            }
        }
        if (cast.isEmpty() && f.director.isNullOrBlank()) {
            vhsLogo(x, W / 2f, 14f, min(26f, W - 10f), 12f, inkColor)
        }

        val yearText = f.year?.takeIf { hasRealText(it) }.orEmpty()
        if (cleanClassicLayout) {
            // Crisp VHS badge resting cleanly just above the bottom cutout (like the reference!)
            vhsLogo(x, W / 2f, 267f, min(24f, W - 12f), 12f, inkColor)
            if (yearText.isNotEmpty() && rVals[28] < 0.48f) {
                tinyText(x, yearText, W / 2f, 260f, W - 8f, 5.4f, oswaldTypeface, inkColor, 0.68f)
            }
        } else {
            var by = 247f
            if (!f.director.isNullOrBlank()) {
                tinyText(x, "A FILM BY", W / 2f, by - 2f, W - 8f, 4.2f, oswaldTypeface, inkColor, 0.65f)
                split2(f.director).forEachIndexed { j, line ->
                    tinyText(x, line, W / 2f, by + 5f + j * 7f, W - 9f, 6.2f, oswaldTypeface, inkColor, 0.85f)
                }
                by += 19.5f
            }
            if (cast.isNotEmpty() || !f.director.isNullOrBlank()) {
                vhsLogo(x, W / 2f, by + 1f, min(24f, W - 12f), 11f, inkColor)
                val subSpec = when {
                    rVals[28] < 0.25f && yearText.isNotEmpty() -> "$yearText · HI-FI"
                    rVals[28] < 0.42f && yearText.isNotEmpty() -> "$yearText · PAL"
                    yearText.isNotEmpty() -> yearText
                    else -> ""
                }
                tinyText(x, subSpec, W / 2f, min(by + 16f, 286f), W - 8f, 5.2f, oswaldTypeface, inkColor, 0.72f)
            } else {
                tinyText(x, yearText, W / 2f, 283f, W - 8f, 6.0f, oswaldTypeface, inkColor, 0.75f)
            }
        }

        // 3. Physical 3D folded cardboard spine ridges, top flap seam & deep neighbor edge shading
        drawSpineCardboardBevel(x, W, H, dk)

        // 4. Crisp organic cardboard aging: localized white-paper edge chips, stress fissures & corner wear
        applyOrganicPaperboardAging(
            x = x,
            W = W,
            H = H,
            r = r,
            seedF = wearSeed,
            condition = conditionLevel,
            isSpine = true,
            darkCover = dk,
        )

        // 5. Unique per-tape physical videoclub props (stickers, genre dots, scotch tape — varied so every tape feels individual!)
        drawUniqueVideoclubProps(x, f, st, W, H, r, rVals, conditionLevel, isSpine = true)

        // 6. Crisp pressed paperboard texture + sharp fold-edge whitening + clean die-cut bottom thumb notch!
        val hasThumbNotch = rVals[29] < 0.82f // ~82% open-bottom cardboard slipcase with crisp thumb cutout
        finalizePhysicalSlipcaseBitmap(
            bmp = bmp,
            seedF = wearSeed,
            condition = conditionLevel,
            isSpine = true,
            hasBottomThumbNotch = hasThumbNotch,
        )
        return bmp
    }

    /* ---------- Front cover drawing ---------- */

    private suspend fun drawFrontBitmap(f: Film, preloaded: PreloadedArtImages): Bitmap {
        val S = 3f
        val FW = 164f
        val FH = 300f
        val st = styleOfInternal(f, loadImages = false, preloaded = preloaded)
        val rVals = st.rVals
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
            drawSpineBackgroundFlair(x, f, st, FW, FH, rVals)
            drawFilmMotifIllustration(x, f, st, FW / 2f, FH * 0.34f, 44f, rVals)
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
            x.drawText(title, FW / 2f, FH * 0.62f - (fm.ascent + fm.descent) / 2f, tp)
        }

        val gradPaint = Paint().apply {
            shader = LinearGradient(
                0f, FH - 48f, 0f, FH,
                intArrayOf(Color.TRANSPARENT, Color.argb(205, 8, 6, 5), Color.argb(238, 6, 5, 4)),
                floatArrayOf(0f, 0.38f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        x.drawRect(0f, FH - 48f, FW, FH, gradPaint)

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

        // Left spine-to-cover fold crease bevel + subtle cover laminate sheen
        val foldBevel = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 9f, 0f,
                intArrayOf(
                    Color.argb(120, 0, 0, 0),
                    Color.argb(46, 255, 248, 232),
                    Color.argb(30, 0, 0, 0),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.28f, 0.56f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        x.drawRect(0f, 0f, 9f, FH, foldBevel)

        val sheen = Paint().apply {
            shader = LinearGradient(
                0f, 0f, FW, FH,
                intArrayOf(
                    Color.argb(24, 255, 252, 244),
                    Color.TRANSPARENT,
                    Color.argb(14, 255, 250, 240),
                    Color.argb(36, 0, 0, 0),
                ),
                floatArrayOf(0f, 0.35f, 0.62f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        x.drawRect(0f, 0f, FW, FH, sheen)

        val wearSeed = (rVals[18] * 9000f + 17f)
        val conditionLevel = computeConditionLevel(rVals)

        // Subtle cassette-shell impression ring worn into the front cardboard cover on well-rented tapes!
        if (conditionLevel > 0.38f) {
            drawCassetteImpressionRing(x, FW, FH, wearSeed, conditionLevel, st.dk)
        }

        applyOrganicPaperboardAging(
            x = x,
            W = FW,
            H = FH,
            r = st.r,
            seedF = wearSeed + 31.7f,
            condition = conditionLevel,
            isSpine = false,
            darkCover = st.dk,
        )

        drawUniqueVideoclubProps(x, f, st, FW, FH, st.r, rVals, conditionLevel, isSpine = false)

        finalizePhysicalSlipcaseBitmap(
            bmp = bmp,
            seedF = wearSeed + 31.7f,
            condition = conditionLevel,
            isSpine = false,
            hasBottomThumbNotch = false,
        )
        return bmp
    }

    private fun computeConditionLevel(rVals: FloatArray): Float {
        // Distributed so ~25% are collector-clean, ~50% authentic medium videoclub wear, ~25% heavily rented classics
        val raw = rVals[19]
        return when {
            raw < 0.25f -> 0.18f + (raw / 0.25f) * 0.18f // 0.18..0.36
            raw < 0.78f -> 0.36f + ((raw - 0.25f) / 0.53f) * 0.34f // 0.36..0.70
            else -> 0.70f + ((raw - 0.78f) / 0.22f) * 0.30f // 0.70..1.00
        }
    }

    /* ---------- Bespoke Per-Film Background Flairs & Illustrated Motifs ---------- */

    private fun drawSpineBackgroundFlair(
        x: Canvas,
        f: Film,
        st: ComputedStyle,
        W: Float,
        H: Float,
        rVals: FloatArray,
    ) {
        val sel = rVals[22]
        if (sel > 0.74f) return // ~26% stay pure minimalist solid cardboard
        val accCol = Color.rgb(
            st.acc[0].roundToInt().coerceIn(0, 255),
            st.acc[1].roundToInt().coerceIn(0, 255),
            st.acc[2].roundToInt().coerceIn(0, 255),
        )
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val ak = st.ak

        when {
            // Horror / Thriller grungy crimson splatter & dark atmospheric vignette (like Terrifier 3!)
            (ak == "horror" || ak == "thriller") && sel < 0.42f -> {
                val bloodCol = if (st.dk) Color.rgb(165, 22, 18) else Color.rgb(125, 16, 14)
                val seed = rVals[23] * 500f
                for (k in 0..5) {
                    val bx = (nh(k * 13 + 3, seed.toInt()) * W)
                    val by = if (k % 2 == 0) (15f + nh(k * 7, 19) * 85f) else (195f + nh(k * 11, 29) * 95f)
                    val rad = W * (0.35f + nh(k * 17, 41) * 0.65f)
                    p.shader = RadialGradient(
                        bx, by, rad,
                        Color.argb(if (st.dk) 92 else 56, Color.red(bloodCol), Color.green(bloodCol), Color.blue(bloodCol)),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP,
                    )
                    x.drawRect(0f, 0f, W, H, p)
                }
                p.shader = null
                // Diagonal slasher claw/blade marks subtly in background
                if (rVals[24] < 0.55f) {
                    p.style = Paint.Style.STROKE
                    p.strokeCap = Paint.Cap.ROUND
                    val cy = if (rVals[25] < 0.5f) 56f else 225f
                    for (sIdx in -1..1) {
                        p.strokeWidth = 1.1f + (1 - abs(sIdx)) * 0.5f
                        p.color = Color.argb(if (st.dk) 88 else 64, Color.red(bloodCol), Color.green(bloodCol), Color.blue(bloodCol))
                        val sy = cy + sIdx * 4.2f
                        x.drawLine(W * 0.16f, sy - 7f, W * 0.84f, sy + 7f, p)
                    }
                    p.style = Paint.Style.FILL
                }
            }

            // Classic 80s Home Video tricolor / dual-tone diagonal or horizontal distributor stripes (CBS/Fox, Warner, Paramount style)
            sel < 0.24f -> {
                val topBand = rVals[23] < 0.55f
                val yBase = if (topBand) 48f else 244f
                val c1 = st.titleColor
                val c2 = accCol
                p.style = Paint.Style.FILL
                p.color = Color.argb(if (st.dk) 150 else 125, Color.red(c1), Color.green(c1), Color.blue(c1))
                x.drawRect(0f, yBase, W, yBase + 2.4f, p)
                p.color = Color.argb(if (st.dk) 175 else 145, Color.red(c2), Color.green(c2), Color.blue(c2))
                x.drawRect(0f, yBase + 3.6f, W, yBase + 6.8f, p)
                if (rVals[24] < 0.5f) {
                    p.color = Color.argb(if (st.dk) 120 else 95, 242, 194, 48)
                    x.drawRect(0f, yBase + 8.0f, W, yBase + 9.6f, p)
                }
            }

            // Retro80 / SciFi synthwave horizon scanlines or diagonal speed stripes
            (ak == "retro80" || ak == "scifi" || ak == "action") && sel < 0.48f -> {
                p.style = Paint.Style.FILL
                val stripeCol = if (st.dk) accCol else st.titleColor
                if (rVals[24] < 0.5f) {
                    // Graduated horizontal scan-bars at bottom or top
                    var sy = 206f
                    for (i in 0..6) {
                        val hBar = 0.8f + i * 0.45f
                        p.color = Color.argb((26 + i * 12).coerceAtMost(115), Color.red(stripeCol), Color.green(stripeCol), Color.blue(stripeCol))
                        x.drawRect(3.5f, sy, W - 3.5f, sy + hBar, p)
                        sy += hBar + (3.4f - i * 0.35f).coerceAtLeast(1.1f)
                    }
                } else {
                    // Bold angled racing chevrons
                    for (i in 0..2) {
                        val yy = 46f + i * 6.5f
                        val path = Path().apply {
                            moveTo(0f, yy + 6f)
                            lineTo(W, yy - 3f)
                            lineTo(W, yy + 0.5f)
                            lineTo(0f, yy + 9.5f)
                            close()
                        }
                        p.color = Color.argb(72 - i * 16, Color.red(stripeCol), Color.green(stripeCol), Color.blue(stripeCol))
                        x.drawPath(path, p)
                    }
                }
            }

            // Collector's Edition / Criterion / Classic / Drama / Western framed pinstripe border or two-tone header block
            sel < 0.60f -> {
                if (rVals[24] < 0.52f) {
                    // Two-tone color block header at top (where cast sits)
                    p.style = Paint.Style.FILL
                    val blockH = 51f
                    p.color = if (st.dk) {
                        Color.argb(68, Color.red(accCol), Color.green(accCol), Color.blue(accCol))
                    } else {
                        Color.argb(38, 25, 16, 10)
                    }
                    x.drawRect(0f, 0f, W, blockH, p)
                    p.color = Color.argb(140, Color.red(st.titleColor), Color.green(st.titleColor), Color.blue(st.titleColor))
                    x.drawRect(0f, blockH, W, blockH + 1.1f, p)
                } else {
                    // Recessed vintage inset border frame
                    p.style = Paint.Style.STROKE
                    p.strokeWidth = 0.7f
                    p.color = Color.argb(92, Color.red(st.titleColor), Color.green(st.titleColor), Color.blue(st.titleColor))
                    x.drawRoundRect(RectF(3.2f, 5.5f, W - 3.2f, H - 6.5f), 1.5f, 1.5f, p)
                }
            }

            // Subtle vertical halftone / duotone center wash
            else -> {
                p.shader = LinearGradient(
                    0f, 0f, 0f, H,
                    intArrayOf(
                        Color.argb(58, Color.red(accCol), Color.green(accCol), Color.blue(accCol)),
                        Color.TRANSPARENT,
                        Color.argb(72, 0, 0, 0),
                    ),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP,
                )
                x.drawRect(0f, 0f, W, H, p)
                p.shader = null
            }
        }
    }

    private fun matchesIconicMotifKeyword(title: String): Boolean {
        val normTitle = VhsCatalog.normalizeText(title)
        return normTitle.contains("dune") || normTitle.contains("desert") || normTitle.contains("mad max") ||
            normTitle.contains("viernes 13") || normTitle.contains("scream") || normTitle.contains("terrifier") ||
            normTitle.contains("halloween") || normTitle.contains("matanza") || normTitle.contains("psycho") ||
            normTitle.contains("exorcista") || normTitle.contains("omen") || normTitle.contains("conjuring") ||
            normTitle.contains("alien") || normTitle.contains("star") || normTitle.contains("odisea") ||
            normTitle.contains("interstellar") || normTitle.contains("moon") || normTitle.contains("godzilla") ||
            normTitle.contains("jurassic") || normTitle.contains("bestia")
    }

    /**
     * Draws a small bespoke printed vector graphic / illustration matched to the film's title keywords or genre!
     */
    private fun drawFilmMotifIllustration(
        x: Canvas,
        f: Film,
        st: ComputedStyle,
        cx: Float,
        cy: Float,
        size: Float,
        rVals: FloatArray,
    ) {
        val normTitle = VhsCatalog.normalizeText(f.title)
        val col = st.titleColor
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = col
            alpha = if (st.dk) 205 else 185
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val r = size * 0.5f

        // Detect specific iconic movie themes from title keywords first, then fall back to genre pool
        val motif = when {
            normTitle.contains("dune") || normTitle.contains("desert") || normTitle.contains("mad max") || normTitle.contains("arena") -> "dunes_suns"
            normTitle.contains("viernes 13") || normTitle.contains("scream") || normTitle.contains("terrifier") ||
                normTitle.contains("halloween") || normTitle.contains("matanza") || normTitle.contains("psycho") -> "slasher_blade"
            normTitle.contains("exorcista") || normTitle.contains("omen") || normTitle.contains("conjuring") ||
                normTitle.contains("leviticus") || normTitle.contains("ritual") -> "occult_cross"
            normTitle.contains("alien") || normTitle.contains("star") || normTitle.contains("odisea") ||
                normTitle.contains("interstellar") || normTitle.contains("moon") || normTitle.contains("constelacion") -> "planet_orbit"
            normTitle.contains("godzilla") || normTitle.contains("jurassic") || normTitle.contains("bestia") ||
                normTitle.contains("monster") -> "claw_fangs"
            normTitle.contains("amor") || normTitle.contains("love") || normTitle.contains("la la land") ||
                normTitle.contains("christmas") -> "heart_stars"
            else -> {
                val pool = when (st.ak) {
                    "horror" -> arrayOf("slasher_blade", "crescent_bats", "skull_mark", "blood_drop")
                    "scifi" -> arrayOf("planet_orbit", "reticle_grid", "starburst_4")
                    "retro80" -> arrayOf("synth_sun", "lightning_bolt", "cassette_spool")
                    "action" -> arrayOf("crosshair_scope", "lightning_bolt", "chevron_wings")
                    "thriller" -> arrayOf("keyhole_eye", "crosshair_scope", "noir_venetian")
                    "western" -> arrayOf("sheriff_star", "dunes_suns", "mountains_sun")
                    "fantasy" -> arrayOf("sword_crest", "crescent_star", "crown_emblem")
                    "war" -> arrayOf("stencil_star", "crosshair_scope", "chevron_wings")
                    "romance" -> arrayOf("heart_stars", "crescent_star", "rose_flourish")
                    "comedy", "anim" -> arrayOf("starburst_4", "film_strip", "lightning_bolt")
                    else -> arrayOf("film_strip", "laurel_crest", "director_frame", "cassette_spool")
                }
                pool[floor(rVals[30] * pool.size).toInt().coerceIn(0, pool.lastIndex)]
            }
        }

        x.save()
        x.translate(cx, cy)
        when (motif) {
            "dunes_suns" -> {
                // Twin moons/sun over curved desert dune ridge inside a circular stamp
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.0f
                x.drawCircle(0f, 0f, r * 0.92f, paint)
                paint.style = Paint.Style.FILL
                x.drawCircle(-r * 0.22f, -r * 0.28f, r * 0.22f, paint)
                x.drawCircle(r * 0.28f, -r * 0.42f, r * 0.10f, paint)
                val dune = Path().apply {
                    moveTo(-r * 0.85f, r * 0.35f)
                    quadTo(-r * 0.25f, -r * 0.05f, r * 0.25f, r * 0.22f)
                    quadTo(r * 0.58f, r * 0.04f, r * 0.85f, r * 0.32f)
                    lineTo(r * 0.85f, r * 0.62f)
                    lineTo(-r * 0.85f, r * 0.62f)
                    close()
                }
                x.save()
                val clipCircle = Path().apply { addCircle(0f, 0f, r * 0.88f, Path.Direction.CW) }
                x.clipPath(clipCircle)
                x.drawPath(dune, paint)
                x.restore()
            }
            "slasher_blade" -> {
                // Iconic tilted slasher knife silhouette + blood droplet
                paint.style = Paint.Style.FILL
                x.rotate(-32f)
                val blade = Path().apply {
                    moveTo(-r * 0.12f, -r * 0.95f)
                    quadTo(r * 0.32f, -r * 0.55f, r * 0.24f, r * 0.22f)
                    lineTo(-r * 0.12f, r * 0.22f)
                    close()
                }
                x.drawPath(blade, paint)
                // Crossguard & handle
                x.drawRoundRect(RectF(-r * 0.24f, r * 0.20f, r * 0.30f, r * 0.30f), 0.8f, 0.8f, paint)
                x.drawRoundRect(RectF(-r * 0.11f, r * 0.28f, r * 0.09f, r * 0.88f), 1.0f, 1.0f, paint)
            }
            "occult_cross" -> {
                paint.style = Paint.Style.FILL
                x.drawRect(-r * 0.11f, -r * 0.88f, r * 0.11f, r * 0.88f, paint)
                x.drawRect(-r * 0.56f, -r * 0.34f, r * 0.56f, -r * 0.12f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.85f
                x.drawCircle(0f, -r * 0.23f, r * 0.42f, paint)
            }
            "claw_fangs" -> {
                paint.style = Paint.Style.FILL
                for (i in -1..1) {
                    val ox = i * r * 0.42f
                    val slash = Path().apply {
                        moveTo(ox - r * 0.16f, -r * 0.82f)
                        quadTo(ox + r * 0.08f, -r * 0.10f, ox + r * 0.18f, r * 0.84f)
                        quadTo(ox - r * 0.06f, r * 0.05f, ox - r * 0.28f, -r * 0.72f)
                        close()
                    }
                    x.drawPath(slash, paint)
                }
            }
            "planet_orbit" -> {
                paint.style = Paint.Style.FILL
                x.drawCircle(0f, 0f, r * 0.44f, paint)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.05f
                x.save()
                x.rotate(-24f)
                x.drawOval(RectF(-r * 0.96f, -r * 0.28f, r * 0.96f, r * 0.28f), paint)
                x.restore()
                paint.style = Paint.Style.FILL
                x.drawCircle(r * 0.62f, -r * 0.56f, r * 0.09f, paint)
            }
            "synth_sun" -> {
                x.save()
                val sunClip = Path().apply { addCircle(0f, 0f, r * 0.82f, Path.Direction.CW) }
                x.clipPath(sunClip)
                paint.style = Paint.Style.FILL
                // Striped retro sun
                var yy = -r * 0.85f
                var stripeIdx = 0
                while (yy < r * 0.85f) {
                    val bh = (r * 0.24f - stripeIdx * r * 0.018f).coerceAtLeast(r * 0.07f)
                    x.drawRect(-r, yy, r, yy + bh, paint)
                    yy += bh + r * 0.05f + stripeIdx * r * 0.018f
                    stripeIdx++
                }
                x.restore()
            }
            "crosshair_scope" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.0f
                x.drawCircle(0f, 0f, r * 0.74f, paint)
                x.drawCircle(0f, 0f, r * 0.28f, paint)
                x.drawLine(-r * 0.96f, 0f, -r * 0.42f, 0f, paint)
                x.drawLine(r * 0.42f, 0f, r * 0.96f, 0f, paint)
                x.drawLine(0f, -r * 0.96f, 0f, -r * 0.42f, paint)
                x.drawLine(0f, r * 0.42f, 0f, r * 0.96f, paint)
            }
            "lightning_bolt" -> {
                paint.style = Paint.Style.FILL
                val bolt = Path().apply {
                    moveTo(r * 0.18f, -r * 0.92f)
                    lineTo(-r * 0.46f, r * 0.06f)
                    lineTo(-r * 0.04f, r * 0.06f)
                    lineTo(-r * 0.24f, r * 0.92f)
                    lineTo(r * 0.48f, -r * 0.10f)
                    lineTo(r * 0.05f, -r * 0.10f)
                    close()
                }
                x.drawPath(bolt, paint)
            }
            "sheriff_star", "stencil_star" -> {
                paint.style = Paint.Style.FILL
                val pts = if (motif == "sheriff_star") 6 else 5
                val star = Path()
                for (i in 0 until pts * 2) {
                    val ang = -PI / 2.0 + i * PI / pts
                    val rad = if (i % 2 == 0) r * 0.84f else r * 0.38f
                    val px = (cos(ang) * rad).toFloat()
                    val py = (sin(ang) * rad).toFloat()
                    if (i == 0) star.moveTo(px, py) else star.lineTo(px, py)
                }
                star.close()
                x.drawPath(star, paint)
                if (motif == "sheriff_star") {
                    for (i in 0 until pts) {
                        val ang = -PI / 2.0 + (i * 2) * PI / pts
                        x.drawCircle((cos(ang) * r * 0.90f).toFloat(), (sin(ang) * r * 0.90f).toFloat(), r * 0.09f, paint)
                    }
                } else {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 0.9f
                    x.drawCircle(0f, 0f, r * 0.95f, paint)
                }
            }
            "keyhole_eye" -> {
                // Hitchcock / noir stylized eye + pupil
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.1f
                val eye = Path().apply {
                    moveTo(-r * 0.88f, 0f)
                    quadTo(0f, -r * 0.68f, r * 0.88f, 0f)
                    quadTo(0f, r * 0.68f, -r * 0.88f, 0f)
                    close()
                }
                x.drawPath(eye, paint)
                paint.style = Paint.Style.FILL
                x.drawCircle(0f, 0f, r * 0.28f, paint)
            }
            "crescent_bats", "crescent_star" -> {
                paint.style = Paint.Style.FILL
                val moon = Path().apply {
                    addCircle(0f, 0f, r * 0.72f, Path.Direction.CW)
                }
                val cut = Path().apply {
                    addCircle(r * 0.28f, -r * 0.16f, r * 0.62f, Path.Direction.CW)
                }
                moon.op(cut, Path.Op.DIFFERENCE)
                x.drawPath(moon, paint)
                // Small 4-point star
                val sx = r * 0.36f
                val sy = -r * 0.22f
                val sr = r * 0.26f
                val sp = Path().apply {
                    moveTo(sx, sy - sr)
                    quadTo(sx, sy, sx + sr, sy)
                    quadTo(sx, sy, sx, sy + sr)
                    quadTo(sx, sy, sx - sr, sy)
                    quadTo(sx, sy, sx, sy - sr)
                    close()
                }
                x.drawPath(sp, paint)
            }
            "sword_crest", "crown_emblem" -> {
                paint.style = Paint.Style.FILL
                if (motif == "crown_emblem") {
                    val cr = Path().apply {
                        moveTo(-r * 0.76f, r * 0.42f)
                        lineTo(-r * 0.84f, -r * 0.32f)
                        lineTo(-r * 0.36f, r * 0.06f)
                        lineTo(0f, -r * 0.56f)
                        lineTo(r * 0.36f, r * 0.06f)
                        lineTo(r * 0.84f, -r * 0.32f)
                        lineTo(r * 0.76f, r * 0.42f)
                        close()
                    }
                    x.drawPath(cr, paint)
                } else {
                    x.drawRect(-r * 0.09f, -r * 0.88f, r * 0.09f, r * 0.48f, paint)
                    x.drawRect(-r * 0.42f, r * 0.26f, r * 0.42f, r * 0.40f, paint)
                    x.drawRect(-r * 0.08f, r * 0.40f, r * 0.08f, r * 0.82f, paint)
                    x.drawCircle(0f, r * 0.86f, r * 0.13f, paint)
                }
            }
            "skull_mark", "blood_drop" -> {
                paint.style = Paint.Style.FILL
                if (motif == "blood_drop") {
                    val drop = Path().apply {
                        moveTo(0f, -r * 0.86f)
                        cubicTo(r * 0.55f, -r * 0.05f, r * 0.62f, r * 0.78f, 0f, r * 0.78f)
                        cubicTo(-r * 0.62f, r * 0.78f, -r * 0.55f, -r * 0.05f, 0f, -r * 0.86f)
                        close()
                    }
                    x.drawPath(drop, paint)
                } else {
                    // Minimalist stencil skull
                    val sk = Path().apply {
                        addCircle(0f, -r * 0.14f, r * 0.58f, Path.Direction.CW)
                        addRoundRect(RectF(-r * 0.34f, r * 0.18f, r * 0.34f, r * 0.68f), 1.5f, 1.5f, Path.Direction.CW)
                    }
                    val eyes = Path().apply {
                        addCircle(-r * 0.22f, -r * 0.12f, r * 0.16f, Path.Direction.CW)
                        addCircle(r * 0.22f, -r * 0.12f, r * 0.16f, Path.Direction.CW)
                    }
                    sk.op(eyes, Path.Op.DIFFERENCE)
                    x.drawPath(sk, paint)
                }
            }
            "heart_stars", "rose_flourish" -> {
                paint.style = Paint.Style.FILL
                val hp = Path().apply {
                    moveTo(0f, r * 0.68f)
                    cubicTo(-r * 0.92f, r * 0.06f, -r * 0.86f, -r * 0.72f, 0f, -r * 0.24f)
                    cubicTo(r * 0.86f, -r * 0.72f, r * 0.92f, r * 0.06f, 0f, r * 0.68f)
                    close()
                }
                x.drawPath(hp, paint)
            }
            "cassette_spool" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.0f
                x.drawRoundRect(RectF(-r * 0.88f, -r * 0.54f, r * 0.88f, r * 0.54f), 2.0f, 2.0f, paint)
                x.drawCircle(-r * 0.38f, 0f, r * 0.22f, paint)
                x.drawCircle(r * 0.38f, 0f, r * 0.22f, paint)
            }
            "film_strip" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.0f
                x.drawRect(-r * 0.68f, -r * 0.78f, r * 0.68f, r * 0.78f, paint)
                x.drawLine(-r * 0.68f, 0f, r * 0.68f, 0f, paint)
                paint.style = Paint.Style.FILL
                for (yy in listOf(-r * 0.54f, -r * 0.18f, r * 0.18f, r * 0.54f)) {
                    x.drawRect(-r * 0.56f, yy - r * 0.08f, -r * 0.40f, yy + r * 0.08f, paint)
                    x.drawRect(r * 0.40f, yy - r * 0.08f, r * 0.56f, yy + r * 0.08f, paint)
                }
            }
            else -> {
                // Classic cinema star / festival crest
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 0.95f
                x.drawCircle(0f, 0f, r * 0.80f, paint)
                paint.style = Paint.Style.FILL
                val sp = Path().apply {
                    moveTo(0f, -r * 0.56f)
                    quadTo(0f, 0f, r * 0.56f, 0f)
                    quadTo(0f, 0f, 0f, r * 0.56f)
                    quadTo(0f, 0f, -r * 0.56f, 0f)
                    quadTo(0f, 0f, 0f, -r * 0.56f)
                    close()
                }
                x.drawPath(sp, paint)
            }
        }
        x.restore()
    }

    /* ---------- Physical Cardboard 3D Crease Bevels, Videoclub Props & Crisp Photographic Wear ---------- */

    private fun drawSpineCardboardBevel(x: Canvas, W: Float, H: Float, darkCover: Boolean) {
        // 1. Deep contact shadow at extreme left/right borders (separates neighboring VHS tapes like real 3D boxes)
        //    + crisp left-side grazing highlight & right-side folded ridge catch-light
        val sideShade = Paint().apply {
            shader = LinearGradient(
                0f, 0f, W, 0f,
                intArrayOf(
                    Color.argb(185, 0, 0, 0),
                    Color.argb(110, 0, 0, 0),
                    Color.argb(if (darkCover) 58 else 72, 255, 250, 238),
                    Color.argb(16, 255, 248, 235),
                    Color.TRANSPARENT,
                    Color.argb(24, 0, 0, 0),
                    Color.argb(if (darkCover) 36 else 44, 255, 248, 232),
                    Color.argb(135, 0, 0, 0),
                    Color.argb(200, 0, 0, 0),
                ),
                floatArrayOf(0f, 0.025f, 0.055f, 0.14f, 0.48f, 0.86f, 0.94f, 0.975f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        x.drawRect(0f, 0f, W, H, sideShade)

        // 2. Physical folded top cardboard flap (the unmistakable 3D top lip visible on Dune/Viernes13/LaOdisea/Terrifier3!)
        val topLipH = 4.2f
        val topEdgeShade = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, topLipH,
                intArrayOf(
                    Color.argb(165, 0, 0, 0),
                    Color.argb(if (darkCover) 68 else 85, 255, 248, 232),
                    Color.argb(145, 0, 0, 0),
                    Color.TRANSPARENT,
                ),
                floatArrayOf(0f, 0.34f, 0.66f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        x.drawRect(0f, 0f, W, topLipH, topEdgeShade)
        // Crisp dark horizontal fold seam line just beneath the top flap
        val flapLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(135, 10, 7, 4)
            strokeWidth = 0.55f
        }
        x.drawLine(1.2f, 2.5f, W - 1.2f, 2.5f, flapLine)
    }

    /**
     * Adds realistic, varied physical videoclub props so every VHS tape feels individually handled and distinct:
     * - Pending tapes get the yellow/red RESERVADA sticker (sometimes with a vertical white barcode behind it like La Odisea!).
     * - Non-pending tapes each randomly get ONE distinct personality:
     *   ~22% vertical white barcode label (like La Odisea!),
     *   ~14% horizontal vintage barcode label,
     *   ~14% translucent yellowed Scotch tape strip repairing a crease/tear across the spine (never on all!),
     *   ~10% small round color-coded genre/rental dot sticker (red/yellow/green/blue) near bottom or top,
     *   ~40% clean collectors' spine with zero stickers (like Dune / Viernes 13 / Terrifier 3!).
     */
    private fun drawUniqueVideoclubProps(
        x: Canvas,
        f: Film,
        st: ComputedStyle,
        W: Float,
        H: Float,
        r: () -> Float,
        rVals: FloatArray,
        condition: Float,
        isSpine: Boolean,
    ) {
        if (isSpine) {
            if (f.isPending) {
                val sy = if (rVals[13] < 0.65f) 222f else 54f
                // Half of pending tapes also have a vertical white barcode label peeking from behind RESERVADA (like La Odisea!)
                if (rVals[32] < 0.50f) {
                    verticalBarcodeSticker(x, r, W * 0.44f, sy - 6f, min(19f, W * 0.48f), 42f, (rVals[15] - 0.5f) * 0.08f)
                }
                reservedSticker(x, W * 0.54f + (rVals[12] - 0.5f) * 2.5f, sy + 2f, W - 5f, min(16.5f, W * 0.37f), (rVals[15] - 0.5f) * 0.12f)
            } else {
                val propRoll = rVals[11]
                when {
                    // Vertical white videoclub barcode sticker (like La Odisea!)
                    propRoll < 0.22f -> {
                        val sy = if (rVals[13] < 0.70f) 224f else 56f
                        verticalBarcodeSticker(
                            x, r,
                            W * 0.50f + (rVals[12] - 0.5f) * 3.5f,
                            sy,
                            min(19.5f, W * 0.50f),
                            40f + rVals[14] * 8f,
                            (rVals[15] - 0.5f) * 0.10f,
                        )
                    }
                    // Classic horizontal rental barcode sticker
                    propRoll < 0.36f -> {
                        val sy = if (rVals[13] < 0.65f) 232f else 53f
                        rentalSticker(
                            x, r,
                            W * 0.50f + (rVals[12] - 0.5f) * 3.5f,
                            sy,
                            W - 7f,
                            min(15f, W * 0.35f),
                            (rVals[15] - 0.5f) * 0.12f,
                        )
                    }
                    // Small round colored videoclub category/price dot sticker (classic 90s rental shop dot!)
                    propRoll < 0.46f -> {
                        val sy = if (rVals[13] < 0.55f) 244f else 48f
                        colorDotSticker(x, r, st, W * 0.50f + (rVals[12] - 0.5f) * 5f, sy, 6.2f + rVals[14] * 1.6f)
                    }
                    // Remaining ~54% stay clean of stickers (like Dune, Viernes 13, Terrifier 3!)
                }
            }

            // Independent ~18% chance (mainly on medium/heavily worn tapes) of a translucent yellowed Scotch tape strip!
            if (condition > 0.34f && rVals[33] < 0.22f) {
                val tapeY = when {
                    rVals[34] < 0.35f -> 18f + rVals[35] * 26f
                    rVals[34] < 0.70f -> 150f + rVals[35] * 48f
                    else -> 240f + rVals[35] * 30f
                }
                val tapeAngle = (rVals[36] - 0.5f) * 14f
                scotchTapeStrip(x, r, W * 0.50f, tapeY, W + 4f, 11f + rVals[37] * 5f, tapeAngle)
            }
        } else {
            // Front cover props (subtle, never overcrowded)
            if (f.isPending) {
                reservedSticker(x, 46f + rVals[12] * 26f, 26f, 64f, 22f, (rVals[13] - 0.5f) * 0.20f)
            } else if (rVals[11] < 0.38f) {
                rentalSticker(x, r, 32f + rVals[12] * 20f, 22f, 38f, 16.5f, (rVals[13] - 0.5f) * 0.16f)
            }
            if (condition > 0.55f && rVals[33] < 0.16f) {
                scotchTapeStrip(x, r, 10f, 48f + rVals[35] * 180f, 28f, 12f, -4f + rVals[36] * 8f)
            }
        }
    }

    /** Tall vertical white videoclub barcode sticker (like La Odisea in the reference!) */
    private fun verticalBarcodeSticker(x: Canvas, r: () -> Float, cx: Float, cy: Float, w: Float, h: Float, rotRad: Float) {
        x.save()
        x.translate(cx, cy)
        x.rotate(Math.toDegrees(rotRad.toDouble()).toFloat())

        val rect = RectF(-w / 2f, -h / 2f, w / 2f, h / 2f)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#eae5d8")
            setShadowLayer(2.2f, 0.3f, 0.8f, Color.argb(150, 0, 0, 0))
        }
        x.drawRoundRect(rect, 2.2f, 2.2f, bg)
        bg.clearShadowLayer()

        // Slight dirty thumb smudge along edges of the white sticker
        val dirt = Paint().apply {
            shader = RadialGradient(
                -w * 0.2f, h * 0.25f, h * 0.75f,
                Color.argb(58, 125, 98, 62),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP,
            )
        }
        x.drawRoundRect(rect, 2.2f, 2.2f, dirt)

        // Horizontal barcode bars stacked vertically (classic vertical spine barcode!)
        val bar = Paint().apply { color = Color.argb(232, 20, 18, 16) }
        var py = -h / 2f + h * 0.10f
        val leftX = -w / 2f + w * 0.30f
        val rightX = w / 2f - w * 0.14f
        while (py < h / 2f - h * 0.10f) {
            val bh = 0.38f + r() * 0.95f
            if (r() < 0.65f) {
                x.drawRect(leftX, py, rightX, py + bh, bar)
            }
            py += bh + 0.32f + r() * 0.55f
        }

        // Tiny vertical serial digits down the left margin of the barcode
        x.save()
        x.translate(-w * 0.30f, 0f)
        x.rotate(90f)
        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = getTypeface(14)
            textSize = 3.2f
            color = Color.argb(215, 24, 20, 16)
            textAlign = Paint.Align.CENTER
        }
        val code = (1000000 + floor(r() * 8999999f).toInt()).toString()
        val fm = numPaint.fontMetrics
        x.drawText(code, 0f, -(fm.ascent + fm.descent) / 2f, numPaint)
        x.restore()

        // Slight crisp white paper edge highlight
        x.drawRoundRect(
            rect, 2.2f, 2.2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.35f
                color = Color.argb(150, 255, 255, 250)
            },
        )
        x.restore()
    }

    /** Realistic aged translucent Scotch tape strip with plastic sheen, air bubbles & jagged serrated torn ends */
    private fun scotchTapeStrip(x: Canvas, r: () -> Float, cx: Float, cy: Float, w: Float, h: Float, deg: Float) {
        x.save()
        x.translate(cx, cy)
        x.rotate(deg)

        val hw = w * 0.5f
        val hh = h * 0.5f
        val tapePath = Path().apply {
            moveTo(-hw, -hh)
            lineTo(hw, -hh)
            // Serrated torn right edge
            var y = -hh
            while (y < hh) {
                val nextY = min(hh, y + 1.3f)
                lineTo(hw - (0.4f + r() * 1.1f), (y + nextY) * 0.5f)
                lineTo(hw, nextY)
                y = nextY
            }
            lineTo(-hw, hh)
            // Serrated torn left edge
            y = hh
            while (y > -hh) {
                val nextY = max(-hh, y - 1.3f)
                lineTo(-hw + (0.4f + r() * 1.1f), (y + nextY) * 0.5f)
                lineTo(-hw, nextY)
                y = nextY
            }
            close()
        }

        // Translucent yellowed cellophane body
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                -hw, -hh, hw, hh,
                intArrayOf(
                    Color.argb(66, 232, 220, 182),
                    Color.argb(92, 248, 242, 218),
                    Color.argb(58, 224, 210, 168),
                    Color.argb(82, 242, 235, 210),
                ),
                floatArrayOf(0f, 0.34f, 0.68f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        x.drawPath(tapePath, bodyPaint)

        // Subtle dark dirty adhesive border along top and bottom edge of the tape
        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.42f
            color = Color.argb(72, 65, 52, 32)
        }
        x.drawPath(tapePath, edgePaint)

        // Diagonal glossy cellophane highlight line
        val gloss = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
            color = Color.argb(88, 255, 254, 246)
        }
        x.drawLine(-hw * 0.7f, -hh + 1.2f, hw * 0.7f, -hh + 1.4f, gloss)

        // Tiny trapped dust/air bubble streaks under the cellophane
        val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.35f
            color = Color.argb(75, 255, 252, 240)
        }
        for (i in 0..2) {
            val bx = -hw * 0.65f + r() * w * 0.65f
            val by = -hh * 0.65f + r() * h * 0.65f
            x.drawLine(bx, by, bx + 2.5f + r() * 4f, by + (r() - 0.5f) * 1.4f, bubblePaint)
        }
        x.restore()
    }

    /** Small round color-coded videoclub sticker dot (e.g. "12", "18", "N", "B" or solid vintage dot) */
    private fun colorDotSticker(x: Canvas, r: () -> Float, st: ComputedStyle, cx: Float, cy: Float, rad: Float) {
        val dotColors = intArrayOf(
            Color.parseColor("#d93829"), // crimson red
            Color.parseColor("#e8b923"), // mustard yellow
            Color.parseColor("#2e8b57"), // vintage green
            Color.parseColor("#2d6fb8"), // cobalt blue
            Color.parseColor("#e67e22"), // retro orange
        )
        val col = dotColors[floor(r() * dotColors.size).toInt().coerceIn(0, dotColors.lastIndex)]
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = col
            setShadowLayer(1.6f, 0.2f, 0.6f, Color.argb(145, 0, 0, 0))
        }
        x.drawCircle(cx, cy, rad, bg)
        bg.clearShadowLayer()
        // Subtle worn paper rim on dot sticker
        x.drawCircle(
            cx, cy, rad - 0.25f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.45f
                color = Color.argb(115, 255, 248, 232)
            },
        )
        // Optional stamped letter/code inside dot (~60% of dots)
        if (r() < 0.62f) {
            val code = when (st.ak) {
                "horror" -> "18"
                "action", "thriller" -> "16"
                "comedy", "anim" -> "TP"
                "scifi", "retro80" -> "SF"
                else -> arrayOf("A", "B", "C", "N", "13")[floor(r() * 5f).toInt().coerceIn(0, 4)]
            }
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = getTypeface(1)
                textSize = rad * 1.02f
                color = if (col == dotColors[1]) Color.parseColor("#1f1710") else Color.parseColor("#f7f1df")
                textAlign = Paint.Align.CENTER
            }
            val fm = tp.fontMetrics
            x.drawText(code, cx, cy - (fm.ascent + fm.descent) / 2f, tp)
        }
    }

    private fun drawCassetteImpressionRing(
        x: Canvas,
        FW: Float,
        FH: Float,
        seedF: Float,
        condition: Float,
        darkCover: Boolean,
    ) {
        // Classic subtle circular/oval rub ring pressed from the VHS tape shell & reel hubs inside the cardboard sleeve
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val cx = FW * 0.50f
        val cy = FH * 0.48f
        val rad = FW * 0.39f
        val rect = RectF(cx - rad, cy - rad * 1.06f, cx + rad, cy + rad * 1.06f)
        val segs = 28
        for (i in 0 until segs) {
            val n = fbm(i * 0.35f + seedF, seedF * 0.5f, 2)
            if (n > 0.36f) {
                val strength = ((n - 0.36f) / 0.64f) * condition
                p.strokeWidth = 0.7f + strength * 1.2f
                p.color = if (darkCover) {
                    Color.argb((strength * 46f).roundToInt().coerceIn(0, 58), 232, 220, 196)
                } else {
                    Color.argb((strength * 40f).roundToInt().coerceIn(0, 52), 95, 76, 52)
                }
                x.drawArc(rect, i * (360f / segs), (360f / segs) * 0.82f, false, p)
            }
        }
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

        val rect = RectF(-w / 2f, -h / 2f, w / 2f, h / 2f)
        // Aged adhesive shadow & yellowed glue halo slightly around the paper label
        val glueHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(46, 85, 52, 16)
        }
        x.drawRoundRect(RectF(-w / 2f - 0.5f, -h / 2f - 0.4f, w / 2f + 0.5f, h / 2f + 0.6f), 1.4f, 1.4f, glueHalo)

        // Tactile paper label stock with subtle drop shadow & rounded die-cut corners
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#ebe0be")
            setShadowLayer(2.0f, 0.2f, 0.7f, Color.argb(145, 0, 0, 0))
        }
        x.drawRoundRect(rect, 1.1f, 1.1f, bg)
        bg.clearShadowLayer()

        // Slight top-edge paper thickness highlight
        val edgeHi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.35f
            color = Color.argb(150, 255, 252, 240)
        }
        x.drawRoundRect(rect, 1.1f, 1.1f, edgeHi)

        val stain = Paint().apply {
            shader = RadialGradient(
                w * 0.22f, h * 0.12f, w * 0.85f,
                Color.argb(66, 148, 98, 32),
                Color.argb(0, 148, 98, 32),
                Shader.TileMode.CLAMP,
            )
        }
        x.drawRoundRect(rect, 1.1f, 1.1f, stain)

        // Optional thin red/blue videoclub header rule on ~55% of barcode stickers
        val hasHeader = r() < 0.55f
        if (hasHeader) {
            val hdrCol = if (r() < 0.6f) Color.argb(195, 182, 34, 26) else Color.argb(195, 26, 72, 142)
            x.drawRect(-w / 2f + 1.0f, -h / 2f + 0.9f, w / 2f - 1.0f, -h / 2f + 2.4f, Paint().apply { color = hdrCol })
        }

        val barTop = if (hasHeader) -h / 2f + 3.1f else -h / 2f + h * 0.11f
        val bh = if (hasHeader) h * 0.44f else h * 0.53f
        val bar = Paint().apply { color = Color.argb(222, 22, 17, 13) }
        var px = -w / 2f + w * 0.08f
        while (px < w / 2f - w * 0.08f) {
            val bw = 0.28f + r() * 0.85f
            if (r() < 0.64f) {
                x.drawRect(px, barTop, px + bw, barTop + bh, bar)
            }
            px += bw + 0.24f + r() * 0.48f
        }

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = getTypeface(14)
            textSize = 3.5f
            color = Color.argb(220, 24, 18, 13)
            textAlign = Paint.Align.CENTER
        }
        val prefix = arrayOf("VC-", "VHS-", "CAT-", "")[floor(r() * 4f).toInt().coerceIn(0, 3)]
        val code = prefix + (1000 + floor(r() * 8999f).toInt()).toString()
        val fm = numPaint.fontMetrics
        x.drawText(code, 0f, h * 0.34f - (fm.ascent + fm.descent) / 2f, numPaint)

        // Realistic lifted dog-ear corner with shadow underneath + bright paper underside
        if (r() < 0.72f) {
            val cw = w * 0.19f
            val ch = h * 0.28f
            val underShadow = Path().apply {
                moveTo(w / 2f, h / 2f)
                lineTo(w / 2f - cw, h / 2f)
                lineTo(w / 2f, h / 2f - ch)
                close()
            }
            x.drawPath(underShadow, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 15, 10, 6) })
            val flap = Path().apply {
                moveTo(w / 2f - cw, h / 2f)
                lineTo(w / 2f, h / 2f - ch)
                lineTo(w / 2f - cw * 0.82f, h / 2f - ch * 0.82f)
                close()
            }
            x.drawPath(flap, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(235, 250, 244, 226) })
        }
        x.restore()
    }

    /** Vintage video-club "RESERVADA" sticker for Pendientes (unrated wishlist tapes) */
    private fun reservedSticker(x: Canvas, cx: Float, cy: Float, w: Float, h: Float, rotRad: Float) {
        x.save()
        x.translate(cx, cy)
        x.rotate(Math.toDegrees(rotRad.toDouble()).toFloat())

        val rect = RectF(-w / 2f, -h / 2f, w / 2f, h / 2f)
        val glueHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(52, 70, 42, 12) }
        x.drawRoundRect(RectF(-w / 2f - 0.5f, -h / 2f - 0.4f, w / 2f + 0.5f, h / 2f + 0.6f), 1.8f, 1.8f, glueHalo)

        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#f3d76b")
            setShadowLayer(2.2f, 0.2f, 0.8f, Color.argb(155, 0, 0, 0))
        }
        x.drawRoundRect(rect, 1.5f, 1.5f, basePaint)
        basePaint.clearShadowLayer()

        // Crimson top stripe + inner frame
        val stripe = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#c4251c") }
        x.drawRect(-w / 2f + 1.2f, -h / 2f + 1.2f, w / 2f - 1.2f, -h / 2f + h * 0.26f, stripe)

        val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.65f
            color = Color.parseColor("#a21b13")
        }
        x.drawRoundRect(RectF(-w / 2f + 1.1f, -h / 2f + 1.1f, w / 2f - 1.1f, h / 2f - 1.1f), 1f, 1f, border)

        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = getTypeface(1) // Anton bold condensed
            color = Color.parseColor("#98150f")
            textAlign = Paint.Align.CENTER
            textSize = h * 0.46f
        }
        val label = "RESERVADA"
        val tw = tp.measureText(label)
        if (tw > w - 4f) tp.textSize *= (w - 4f) / tw
        val fm = tp.fontMetrics
        x.drawText(label, 0f, h * 0.14f - (fm.ascent + fm.descent) / 2f, tp)

        // Lifted corner flap
        val cw = w * 0.16f
        val ch = h * 0.26f
        val under = Path().apply {
            moveTo(w / 2f, h / 2f)
            lineTo(w / 2f - cw, h / 2f)
            lineTo(w / 2f, h / 2f - ch)
            close()
        }
        x.drawPath(under, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(95, 20, 12, 5) })
        val flap = Path().apply {
            moveTo(w / 2f - cw, h / 2f)
            lineTo(w / 2f, h / 2f - ch)
            lineTo(w / 2f - cw * 0.8f, h / 2f - ch * 0.8f)
            close()
        }
        x.drawPath(flap, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 255, 246, 205) })
        x.restore()
    }

    /**
     * Organic FBM-driven ink abrasion on the printed title layer (replaces random geometric circles!).
     * Ink rubs off naturally along the left/right spine fold ridges and where thumbs grip the middle of the cassette.
     */
    private fun wearInkOrganic(x: Canvas, W: Float, H: Float, seedF: Float, intensity: Float) {
        if (intensity <= 0.08f) return
        val erase = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            color = Color.BLACK
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        // Fine fibrous print micro-flaking concentrated near fold creases & handling zones (irregular short fiber strokes, NEVER circles)
        val count = (45 + (intensity * 130f).toInt()).coerceIn(30, 240)
        for (i in 0 until count) {
            val u = nh(i * 17 + 5, seedF.toInt())
            val v = nh(i * 31 + 11, seedF.toInt() + 7)
            // Bias X toward left/right edges or subtle horizontal crease bands
            val px = if (i % 3 == 0) {
                if (u < 0.5f) u * 2f * (W * 0.24f) else W - (u - 0.5f) * 2f * (W * 0.24f)
            } else {
                u * W
            }
            val py = 56f + v * (H - 110f)
            val n = fbm(px * 0.09f + seedF, py * 0.045f + seedF * 0.3f, 3)
            val thresh = (0.64f - intensity * 0.16f).coerceIn(0.42f, 0.72f)
            if (n > thresh) {
                val str = ((n - thresh) / (1f - thresh)).coerceIn(0f, 1f)
                erase.alpha = (str * 195f).roundToInt().coerceIn(18, 210)
                erase.strokeWidth = 0.22f + str * 0.55f
                val ang = fbm(px * 0.05f, py * 0.05f + 9f, 2) * PI.toFloat()
                val len = 0.45f + str * 2.1f
                x.drawLine(
                    px - cos(ang) * len * 0.5f,
                    py - sin(ang) * len * 0.5f,
                    px + cos(ang) * len * 0.5f,
                    py + sin(ang) * len * 0.5f,
                    erase,
                )
            }
        }
    }

    /**
     * Subtle organic paperboard aging: warm age patina pockets & fine branching fold-crease lines starting from the physical edges
     * (ZERO saw-tooth zig-zag polygons and ZERO bright straight white scratch lines!).
     */
    private fun applyOrganicPaperboardAging(
        x: Canvas,
        W: Float,
        H: Float,
        r: () -> Float,
        seedF: Float,
        condition: Float,
        isSpine: Boolean,
        darkCover: Boolean,
    ) {
        // 1. Subtle warm paper oxidation / age patina pockets (MULTIPLY)
        val stainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            xfermode = PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)
        }
        val stainCount = if (condition < 0.35f) 1 else 2
        for (i in 0 until stainCount) {
            val sx = r() * W
            val sy = r() * H
            val rad = max(W, H) * (0.14f + r() * 0.20f)
            val a = (0.04f + r() * 0.08f) * (0.45f + condition * 0.55f)
            stainPaint.shader = RadialGradient(
                sx, sy, rad,
                intArrayOf(
                    mulWhiteColor(115, 78, 34, a),
                    mulWhiteColor(115, 78, 34, a * 0.36f),
                    Color.WHITE,
                ),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP,
            )
            x.drawRect(0f, 0f, W, H, stainPaint)
        }

        // 2. Crisp dry cardboard stress fissures / paper-cracking creases (like the white cracked lines at the bottom of Dune & top of Viernes 13!)
        val creaseCount = ((if (isSpine) 1.5f else 2.5f) + condition * (if (isSpine) 4.0f else 5.0f)).roundToInt()
        val darkCrease = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        val whiteCrack = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until creaseCount) {
            val fromLeft = r() < (if (isSpine) 0.5f else 0.75f)
            val nearCorner = r() < 0.52f
            var cx = if (fromLeft) 0.6f else W - 0.6f
            var cy = if (nearCorner) {
                if (r() < 0.48f) 5f + r() * 26f else H - (6f + r() * 34f)
            } else {
                32f + r() * (H - 64f)
            }
            val reach = (if (isSpine) W * (0.16f + r() * 0.52f) else FWBranchReach(W, r)) * (0.65f + condition * 0.55f)
            val dirX = if (fromLeft) 1f else -1f
            var slopeY = (r() - 0.5f) * (if (nearCorner) 0.95f else 0.42f)
            val steps = 9
            val stepLen = reach / steps
            val path = Path().apply { moveTo(cx, cy) }
            for (s in 1..steps) {
                val jitter = (fbm(s * 0.85f + seedF + i * 7f, cy * 0.11f, 2) - 0.46f) * 1.1f
                cx += dirX * stepLen
                cy += slopeY * stepLen + jitter
                slopeY *= 0.90f
                path.lineTo(cx, cy)
            }
            val alphaScale = (0.40f + condition * 0.60f)
            // Fine dark shadow groove
            darkCrease.strokeWidth = 0.42f
            darkCrease.color = Color.argb((78f * alphaScale).roundToInt().coerceIn(22, 105), 14, 10, 6)
            x.drawPath(path, darkCrease)
            // Crisp cracked white paper fiber highlight immediately alongside the fold
            x.save()
            x.translate(0f, 0.42f)
            whiteCrack.strokeWidth = 0.36f
            val hiAlpha = if (darkCover) (140f * alphaScale) else (90f * alphaScale)
            whiteCrack.color = Color.argb(hiAlpha.roundToInt().coerceIn(28, 165), 240, 232, 214)
            x.drawPath(path, whiteCrack)
            x.restore()
        }

        // 3. Localized sharp white-paper edge nicks & torn-laminate gouges (like La Odisea's edge chips & Terrifier's bottom corners!)
        if (condition > 0.30f) {
            val chipCount = (1 + (condition * (if (isSpine) 4.2f else 5.0f)).toInt()).coerceAtMost(6)
            val chipFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val chipInner = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            for (cIdx in 0 until chipCount) {
                val onLeft = r() < 0.5f
                val chipY = 14f + r() * (H - 28f)
                val chipH = 2.6f + r() * (4.5f + condition * 5.0f)
                val chipDepth = 0.9f + r() * (1.8f + condition * 2.2f)
                val chipX = if (onLeft) 0.5f else W - 0.5f
                val dir = if (onLeft) 1f else -1f

                val outer = Path().apply {
                    moveTo(chipX, chipY - chipH * 0.5f)
                    lineTo(chipX + dir * chipDepth * (0.4f + r() * 0.4f), chipY - chipH * 0.22f)
                    lineTo(chipX + dir * chipDepth, chipY + (r() - 0.5f) * chipH * 0.22f)
                    lineTo(chipX + dir * chipDepth * (0.35f + r() * 0.45f), chipY + chipH * 0.26f)
                    lineTo(chipX, chipY + chipH * 0.5f)
                    close()
                }
                chipFill.color = Color.argb((185 + (r() * 55f).toInt()).coerceAtMost(245), 232, 224, 206)
                x.drawPath(outer, chipFill)

                // Smaller inner raw grey-kraft core exposed inside the white paper tear
                val inner = Path().apply {
                    moveTo(chipX, chipY - chipH * 0.30f)
                    lineTo(chipX + dir * chipDepth * 0.58f, chipY)
                    lineTo(chipX, chipY + chipH * 0.30f)
                    close()
                }
                chipInner.color = Color.argb(175, 165, 152, 132)
                x.drawPath(inner, chipInner)
            }
        }
    }

    private fun FWBranchReach(W: Float, r: () -> Float): Float = 7f + r() * min(26f, W * 0.18f)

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

    /**
     * Per-pixel physical paperboard finish at full 3x resolution:
     * 1. Tight, crisp, high-contrast edge whitening strictly along the sharp 1–2px fold ridges & 4 corners (NO blurry/airbrushed halo!).
     * 2. Sharp die-cut bottom thumb-notch cutout (narrow, realistic slipcase cutout showing dark ABS plastic tape shell).
     * 3. Subtle pressed paperboard pulp micro-texture + smooth satin laminate sheen (zero fuzzy airbrush or TV static).
     * 4. Realistic slightly blunted cardboard corners (tight radius ~3–5.5px so boxes look crisp & tactile, not pill-shaped).
     */
    private fun finalizePhysicalSlipcaseBitmap(
        bmp: Bitmap,
        seedF: Float,
        condition: Float,
        isSpine: Boolean,
        hasBottomThumbNotch: Boolean,
    ) {
        val w = bmp.width
        val h = bmp.height
        val wf = w.toFloat()
        val hf = h.toFloat()
        val px = IntArray(w * h)
        bmp.getPixels(px, 0, w, 0, 0, w, h)
        val table = getNoiseTable()
        val ox = (seedF * 13f).toInt() and 255
        val oy = (seedF * 29f).toInt() and 255

        // Tighter, realistic cardboard corner radii in 3x pixels (~2.8px..5.8px -> ~0.9dp..1.9dp, crisp like the reference!)
        val baseCorner = (if (isSpine) 2.8f else 3.2f) + condition * 2.6f
        val rTL = baseCorner * (0.85f + 0.30f * nh(11, seedF.toInt()))
        val rTR = baseCorner * (0.85f + 0.30f * nh(23, seedF.toInt()))
        val rBL = baseCorner * (0.90f + 0.35f * nh(37, seedF.toInt()))
        val rBR = baseCorner * (0.90f + 0.35f * nh(53, seedF.toInt()))

        // Crisp, shallower bottom thumb-notch cutout matching the reference photo (Dune / Viernes 13 / La Odisea / Terrifier 3)
        val notchCenterX = wf * 0.50f
        val notchCenterY = hf + wf * 0.14f
        val notchRadius = wf * 0.30f

        for (py in 0 until h) {
            val yf = py.toFloat()
            val yLog = yf / 3f

            // Very subtle organic side-edge micro-variation (0..0.7px) so boxes look hand-assembled, not wobbling
            val bowL = (fbm(0.7f + seedF, yLog * 0.036f + seedF, 3) - 0.38f).coerceAtLeast(0f) * (0.35f + condition * 0.75f)
            val bowR = (fbm(9.3f + seedF, yLog * 0.036f + seedF * 1.7f, 3) - 0.38f).coerceAtLeast(0f) * (0.35f + condition * 0.75f)

            val rowOffset = py * w
            val rowNoiseA = ((py + oy) and 255) shl 8
            val rowNoiseB = (((py shr 1) + oy) and 255) shl 8

            for (pxIdx in 0 until w) {
                val xf = pxIdx.toFloat()
                val xLog = xf / 3f

                // --- A. Crisp Physical Slipcase Silhouette ---
                val effLeft = bowL
                val effRight = (wf - 1f) - bowR
                val effTop = 0f
                val effBot = hf - 1f

                var edgeAlpha = 1f
                val cornerR = when {
                    xf < wf * 0.5f && yf < hf * 0.5f -> rTL
                    xf >= wf * 0.5f && yf < hf * 0.5f -> rTR
                    xf < wf * 0.5f -> rBL
                    else -> rBR
                }
                val innerLeft = effLeft + cornerR
                val innerRight = effRight - cornerR
                val innerTop = effTop + cornerR
                val innerBot = effBot - cornerR

                val dxCorner = when {
                    xf < innerLeft -> innerLeft - xf
                    xf > innerRight -> xf - innerRight
                    else -> 0f
                }
                val dyCorner = when {
                    yf < innerTop -> innerTop - yf
                    yf > innerBot -> yf - innerBot
                    else -> 0f
                }
                val signedOut = if (dxCorner > 0f && dyCorner > 0f) {
                    kotlin.math.sqrt(dxCorner * dxCorner + dyCorner * dyCorner) - cornerR
                } else {
                    maxOf(effLeft - xf, xf - effRight, effTop - yf, yf - effBot)
                }

                if (signedOut >= 0.65f) {
                    px[rowOffset + pxIdx] = 0x00000000
                    continue
                } else if (signedOut > -0.55f) {
                    edgeAlpha = (1f - (signedOut + 0.55f) / 1.20f).coerceIn(0f, 1f)
                }

                // --- B. Crisp Die-Cut Bottom Thumb-Notch Cutout (showing dark ABS plastic VHS cassette tucked inside!) ---
                if (isSpine && hasBottomThumbNotch && yf > hf - notchRadius * 0.85f) {
                    val ndx = xf - notchCenterX
                    val ndy = yf - notchCenterY
                    val nDist = kotlin.math.sqrt(ndx * ndx + ndy * ndy)
                    if (nDist < notchRadius - 1.1f) {
                        val plasticTex = (table[rowNoiseA or ((pxIdx + ox) and 255)] - 128) * 0.035f
                        val rimShadow = ((notchRadius - nDist) / 5.5f).coerceIn(0f, 1f)
                        val basePl = (10f + rimShadow * 16f + plasticTex).roundToInt().coerceIn(6, 32)
                        val seamBoost = if (abs(yf - (hf - 5.5f)) < 0.9f) 8 else 0
                        val pr = (basePl + seamBoost).coerceIn(5, 40)
                        val pg = (basePl + seamBoost).coerceIn(5, 40)
                        val pb = (basePl + 2 + seamBoost).coerceIn(7, 44)
                        val aInt = (edgeAlpha * 255f).roundToInt().coerceIn(0, 255)
                        px[rowOffset + pxIdx] = (aInt shl 24) or (pr shl 16) or (pg shl 8) or pb
                        continue
                    } else if (nDist < notchRadius + 1.35f) {
                        // Ultra-crisp thin die-cut white/kraft cardboard lip around the cutout (like the reference!)
                        val rimT = (1f - abs(nDist - notchRadius) / 1.35f).coerceIn(0f, 1f)
                        val orig = px[rowOffset + pxIdx]
                        val kr = 216f
                        val kg = 204f
                        val kb = 182f
                        val mix = (rimT * 0.88f).coerceIn(0f, 1f)
                        val rr = (Color.red(orig) * (1f - mix) + kr * mix).roundToInt().coerceIn(0, 255)
                        val rg = (Color.green(orig) * (1f - mix) + kg * mix).roundToInt().coerceIn(0, 255)
                        val rb = (Color.blue(orig) * (1f - mix) + kb * mix).roundToInt().coerceIn(0, 255)
                        val aInt = (edgeAlpha * 255f).roundToInt().coerceIn(0, 255)
                        px[rowOffset + pxIdx] = (aInt shl 24) or (rr shl 16) or (rg shl 8) or rb
                        continue
                    }
                }

                val c = px[rowOffset + pxIdx]
                var cr = ((c shr 16) and 0xFF).toFloat()
                var cg = ((c shr 8) and 0xFF).toFloat()
                var cb = (c and 0xFF).toFloat()

                // --- C. Crisp Photographic Fold-Ridge & Corner Abrasion (sharp high-contrast white paper edge, NEVER blurry fog!) ---
                val dLeft = (xf - effLeft).coerceAtLeast(0f) / 3f
                val dRight = (effRight - xf).coerceAtLeast(0f) / 3f
                val dTop = (yf - effTop).coerceAtLeast(0f) / 3f
                val dBot = (effBot - yf).coerceAtLeast(0f) / 3f
                val dSide = if (isSpine) min(dLeft, dRight) else min(dLeft * 0.78f, min(dRight * 1.15f, min(dTop, dBot)))

                // Crisp high-frequency edge chipping noise (creates authentic broken white ridge lines along folds!)
                val fRidge = fbm(xLog * 0.35f + seedF, yLog * 0.14f + seedF * 0.7f, 3)
                val fFine = vnz(xLog * 1.85f + seedF * 2.1f, yLog * 0.85f)

                // Tight physical fold ridge: concentrated in the outermost ~0.35..1.15 logical units (1..3.5 px), NOT a wide blurry fog!
                val ridgeWidth = 0.28f + condition * 0.62f
                val ridgeBand = (1f - (dSide / ridgeWidth)).coerceIn(0f, 1f)
                val topBotBand = max(
                    (1f - (dTop / (0.35f + condition * 0.65f))).coerceIn(0f, 1f),
                    (1f - (dBot / (0.45f + condition * 0.80f))).coerceIn(0f, 1f) * 1.15f,
                )
                val cornerDistLog = min(
                    min(kotlin.math.hypot(dLeft.toDouble(), dTop.toDouble()), kotlin.math.hypot(dRight.toDouble(), dTop.toDouble())),
                    min(kotlin.math.hypot(dLeft.toDouble(), dBot.toDouble()), kotlin.math.hypot(dRight.toDouble(), dBot.toDouble())),
                ).toFloat()
                val cornerBand = (1f - (cornerDistLog / (1.1f + condition * 1.9f))).coerceIn(0f, 1f)

                val edgeProx = max(ridgeBand, max(topBotBand, cornerBand * 1.25f))
                // Steep contrast curve (smoothstep-like sharpening) so chipped paper has crisp, tangible dry edges!
                val rawWear = edgeProx * (0.38f + fRidge * 0.78f + fFine * 0.32f)
                val threshold = 0.56f - condition * 0.18f
                val wearAmount = ((rawWear - threshold) * 4.6f).coerceIn(0f, 1f)

                if (wearAmount > 0.01f) {
                    // Crisp exposed off-white coated paperboard (#E6DFCE) transitioning at deepest corners to warm kraft (#A8987E)
                    val deepKraft = ((cornerBand * fRidge - 0.42f) * 2.4f).coerceIn(0f, 0.75f)
                    val fib = (fFine - 0.5f) * 24f
                    val paperR = (232f * (1f - deepKraft) + 162f * deepKraft + fib).coerceIn(132f, 246f)
                    val paperG = (225f * (1f - deepKraft) + 149f * deepKraft + fib * 0.94f).coerceIn(120f, 240f)
                    val paperB = (209f * (1f - deepKraft) + 128f * deepKraft + fib * 0.86f).coerceIn(102f, 226f)

                    val blend = (wearAmount * 0.94f).coerceIn(0f, 0.96f)
                    cr = cr * (1f - blend) + paperR * blend
                    cg = cg * (1f - blend) + paperG * blend
                    cb = cb * (1f - blend) + paperB * blend
                }

                // --- D. Fine Tactile Cardboard Pulp Micro-Texture + Subtle Satin Laminate Sheen ---
                val pulpS = table[rowNoiseB or (((pxIdx shr 1) + ox) and 255)]
                val printS = table[rowNoiseA or ((pxIdx + ox) and 255)]
                val fiberRoughness = 0.042f + wearAmount * 0.075f
                val paperDelta = ((pulpS - 128) * 0.68f + (printS - 128) * 0.32f) * fiberRoughness

                // Subtle directional satin sheen on intact laminate (zero sheen on dry scuffed paper)
                val intactMask = (1f - wearAmount * 1.8f).coerceIn(0f, 1f)
                val sheenWave = if (intactMask > 0.05f) {
                    val sw = sin((xLog * 0.11f + yLog * 0.028f + seedF * 0.2f)) * 0.5f + 0.5f
                    sw.pow(3.6f) * 6.5f * intactMask
                } else 0f

                val outR = (cr + paperDelta + sheenWave).roundToInt().coerceIn(0, 255)
                val outG = (cg + paperDelta + sheenWave * 0.97f).roundToInt().coerceIn(0, 255)
                val outB = (cb + paperDelta + sheenWave * 0.93f).roundToInt().coerceIn(0, 255)
                val aInt = (edgeAlpha * 255f).roundToInt().coerceIn(0, 255)
                px[rowOffset + pxIdx] = (aInt shl 24) or (outR shl 16) or (outG shl 8) or outB
            }
        }
        bmp.setPixels(px, 0, w, 0, 0, w, h)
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
