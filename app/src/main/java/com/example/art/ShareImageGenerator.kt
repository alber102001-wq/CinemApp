package com.example.art

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.TmdbClient
import com.example.model.Film
import com.example.model.VhsCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class ShareImageGenerator(
    private val context: Context,
    private val tmdb: TmdbClient,
) {
    private val bebasTypeface: Typeface by lazy {
        ResourcesCompat.getFont(context, R.font.bebas_neue) ?: Typeface.DEFAULT_BOLD
    }

    private fun drawStar(x: Canvas, cx: Float, cy: Float, r: Float, frac: Float) {
        val path = Path()
        for (i in 0 until 10) {
            val a = -PI / 2.0 + i * PI / 5.0
            val rr = if (i % 2 == 1) r * 0.42f else r
            val px = cx + (cos(a) * rr).toFloat()
            val py = cy + (sin(a) * rr).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        x.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(56, 255, 255, 255) })
        if (frac > 0f) {
            x.save()
            x.clipPath(path)
            x.drawRect(
                cx - r, cy - r, cx - r + 2f * r * frac, cy + r,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#ffd84a") },
            )
            x.restore()
        }
    }

    suspend fun makeReviewCard(film: Film, withReview: Boolean, authorName: String): Bitmap =
        withContext(Dispatchers.Default) {
            val W = 1080
            val H = 1920
            val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
            val x = Canvas(bmp)
            x.drawColor(Color.parseColor("#0a0e2a"))

            val img = tmdb.loadPosterBitmap(film, "w780")
            if (img != null) {
                val ph = 1650f
                val s = max(W / img.width.toFloat(), ph / img.height.toFloat())
                val w = img.width * s
                val h = img.height * s
                x.save()
                x.clipRect(0f, 0f, W.toFloat(), ph)
                x.drawBitmap(img, null, RectF((W - w) / 2f, 0f, (W - w) / 2f + w, h), Paint(Paint.FILTER_BITMAP_FLAG))
                x.restore()
            }

            val topGrad = Paint().apply {
                shader = LinearGradient(0f, 0f, 0f, 260f, Color.argb(71, 0, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            }
            x.drawRect(0f, 0f, W.toFloat(), 260f, topGrad)

            val botGrad = Paint().apply {
                shader = LinearGradient(
                    0f, 700f, 0f, 1340f,
                    intArrayOf(Color.TRANSPARENT, Color.argb(217, 10, 14, 42), Color.parseColor("#0a0e2a")),
                    floatArrayOf(0f, 0.55f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            x.drawRect(0f, 700f, W.toFloat(), H.toFloat(), botGrad)

            val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.MONOSPACE
                isFakeBoldText = true
                textSize = 31f
                letterSpacing = 0.1f
                color = Color.parseColor("#f5a30a")
                textAlign = Paint.Align.CENTER
            }
            x.drawText("RESEÑA EN CINEMAPP", W / 2f, 1068f, monoPaint)

            val title = film.title.uppercase()
            val maxW = 900f
            var size = 84f
            val dispPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bebasTypeface
                textSize = size
                textAlign = Paint.Align.CENTER
            }
            var lines = listOf(title)
            if (dispPaint.measureText(title) > maxW) {
                val ws = title.split(" ").filter { it.isNotBlank() }
                if (ws.size > 1) {
                    var bi = 1
                    var bd = Float.MAX_VALUE
                    for (i in 1 until ws.size) {
                        val m = max(
                            dispPaint.measureText(ws.subList(0, i).joinToString(" ")),
                            dispPaint.measureText(ws.subList(i, ws.size).joinToString(" ")),
                        )
                        if (m < bd) { bd = m; bi = i }
                    }
                    lines = listOf(ws.subList(0, bi).joinToString(" "), ws.subList(bi, ws.size).joinToString(" "))
                }
            }
            val wMax = lines.maxOf { dispPaint.measureText(it) }
            if (wMax > maxW && wMax > 0f) {
                size = floor(size * maxW / wMax)
                dispPaint.textSize = size
            }
            val ty = 1068f + 34f + size * 0.8f
            lines.forEachIndexed { i, line ->
                val yy = ty + i * size * 0.95f
                dispPaint.style = Paint.Style.STROKE
                dispPaint.strokeWidth = 2.5f
                dispPaint.color = Color.WHITE
                x.drawText(line, W / 2f, yy, dispPaint)
                dispPaint.style = Paint.Style.FILL
                x.drawText(line, W / 2f, yy, dispPaint)
            }

            val lastY = ty + (lines.size - 1) * size * 0.95f
            val sy = lastY + 62f
            val rating = film.rating
            for (i in 0 until 5) {
                drawStar(x, W / 2f + (i - 2) * 76f, sy, 30f, max(0f, min(1f, rating - i)))
            }

            val scorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.MONOSPACE
                isFakeBoldText = true
                textSize = 46f
                color = Color.parseColor("#ffd84a")
                textAlign = Paint.Align.CENTER
            }
            val ry = sy + 82f
            x.drawText(String.format(Locale.US, "★ %.1f / 5.0", rating), W / 2f, ry, scorePaint)
            var dy = ry

            if (!film.watched.isNullOrBlank()) {
                val formatted = formatWatchedSpanish(film.watched)
                if (formatted != null) {
                    val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = Typeface.SANS_SERIF
                        textSize = 32f
                        color = Color.argb(184, 255, 255, 255)
                        textAlign = Paint.Align.CENTER
                    }
                    x.drawText("Visto el $formatted", W / 2f, ry + 52f, datePaint)
                    dy = ry + 52f
                }
            }

            if (withReview && film.review.isNotBlank()) {
                val rvPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.SANS_SERIF
                    textSize = 36f
                    color = Color.argb(224, 255, 255, 255)
                    textAlign = Paint.Align.CENTER
                }
                val words = film.review.replace("\\s+".toRegex(), " ").split(" ")
                val ls = mutableListOf<String>()
                var cl = ""
                for (word in words) {
                    val t = if (cl.isEmpty()) word else "$cl $word"
                    if (rvPaint.measureText(t) > 880f && cl.isNotEmpty()) {
                        ls.add(cl)
                        cl = word
                    } else cl = t
                }
                if (cl.isNotEmpty()) ls.add(cl)
                val top = dy + 78f
                val maxL = max(1, floor((1700f - top) / 50f).toInt())
                val out = ls.take(maxL).toMutableList()
                if (ls.size > maxL) {
                    var last = out[maxL - 1]
                    while (last.isNotEmpty() && rvPaint.measureText("$last…") > 880f) {
                        last = last.dropLast(1)
                    }
                    out[maxL - 1] = "$last…"
                }
                out.forEachIndexed { i, line ->
                    x.drawText(line, W / 2f, top + i * 50f, rvPaint)
                }
            }

            drawFooter(x, W, authorName)
            bmp
        }

    /**
     * Generates a 1080x1920 social-media poster collage card:
     * "Mi 2026 en CinemApp"
     */
    suspend fun makeYearSummaryCard(
        yearLabel: String,
        mediaTab: String,
        films: List<Film>,
        authorName: String,
    ): Bitmap = withContext(Dispatchers.Default) {
        val W = 1080
        val H = 1920
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val x = Canvas(bmp)

        // Deep cinematic radial + vertical background
        val bgGrad = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, H.toFloat(),
                intArrayOf(
                    Color.parseColor("#130a18"),
                    Color.parseColor("#0a0e2a"),
                    Color.parseColor("#060918"),
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        x.drawRect(0f, 0f, W.toFloat(), H.toFloat(), bgGrad)

        // Subtle warm crimson neon glow behind header (nod to CinemApp neon sign)
        val neonGlow = Paint().apply {
            shader = RadialGradient(
                W / 2f, 210f, 560f,
                intArrayOf(Color.argb(95, 229, 55, 42), Color.argb(28, 245, 163, 10), Color.TRANSPARENT),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        x.drawRect(0f, 0f, W.toFloat(), 760f, neonGlow)

        // Header eyebrow + Display Title
        val eyebrow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            textSize = 28f
            letterSpacing = 0.14f
            color = Color.parseColor("#f5a30a")
            textAlign = Paint.Align.CENTER
        }
        val noun = if (mediaTab == "tv") "SERIES" else "PELÍCULAS"
        x.drawText("RESUMEN DEL AÑO · $noun", W / 2f, 128f, eyebrow)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bebasTypeface
            textSize = 98f
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            setShadowLayer(22f, 0f, 0f, Color.argb(160, 229, 55, 42))
        }
        val headerTitle = if (yearLabel == "Todo") "MI VIDEOTECA EN CINEMAPP" else "MI $yearLabel EN CINEMAPP"
        val tw = titlePaint.measureText(headerTitle)
        if (tw > 940f) titlePaint.textSize = 98f * 940f / tw
        x.drawText(headerTitle, W / 2f, 234f, titlePaint)

        // Stats computation
        val total = films.size
        val rated = films.filter { !it.isPending && it.rating > 0f }
        val avg = if (rated.isNotEmpty()) rated.map { it.rating }.average().toFloat() else 0f
        val monthCounts = IntArray(12)
        for (f in films) {
            val m = f.watched?.drop(5)?.take(2)?.toIntOrNull()
            if (m != null && m in 1..12) monthCounts[m - 1]++
        }
        val maxMonthVal = monthCounts.maxOrNull()?.coerceAtLeast(1) ?: 1

        // Glass stats card
        val statsRect = RectF(72f, 282f, W - 72f, 444f)
        x.drawRoundRect(
            statsRect, 30f, 30f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(26, 255, 255, 255) },
        )
        x.drawRoundRect(
            statsRect, 30f, 30f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
                color = Color.argb(56, 255, 255, 255)
            },
        )

        val statNum = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bebasTypeface
            textSize = 62f
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
        }
        val statLbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.SANS_SERIF
            textSize = 23f
            color = Color.argb(180, 235, 235, 245)
            textAlign = Paint.Align.CENTER
        }

        // Col 1: Total
        x.drawText(total.toString(), 224f, 358f, statNum)
        x.drawText(if (total == 1) "Título visto" else "Títulos vistos", 224f, 404f, statLbl)

        // Col 2: Average Rating
        statNum.color = Color.parseColor("#ffd84a")
        x.drawText(if (rated.isNotEmpty()) String.format(Locale.US, "★ %.1f", avg) else "—", W / 2f, 358f, statNum)
        x.drawText("Nota media", W / 2f, 404f, statLbl)

        // Col 3: Mini 12-month sparkline
        val barBaseY = 374f
        val barMaxH = 58f
        val barStartX = 720f
        val barGap = 22f
        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 12) {
            val c = monthCounts[i]
            val bh = max(6f, barMaxH * (c.toFloat() / maxMonthVal))
            barPaint.color = if (c == maxMonthVal && c > 0) Color.parseColor("#f5a30a") else Color.argb(185, 10, 132, 255)
            x.drawRoundRect(
                RectF(barStartX + i * barGap, barBaseY - bh, barStartX + i * barGap + 14f, barBaseY),
                5f, 5f, barPaint,
            )
        }
        x.drawText("Ritmo mensual", 844f, 404f, statLbl)

        // Poster Collage Grid (prioritize rated & having posters)
        val sortedForGrid = films
            .filter { !it.posterPath.isNullOrBlank() || !it.poster.isNullOrBlank() }
            .sortedWith(compareByDescending<Film> { it.rating }.thenByDescending { it.watched ?: "" })
            .take(12)

        val posters = coroutineScope {
            sortedForGrid.map { f -> async { f to tmdb.loadPosterBitmap(f, "w342") } }.awaitAll()
        }.filter { it.second != null }

        if (posters.isNotEmpty()) {
            val count = posters.size
            val cols = when {
                count <= 2 -> count
                count <= 6 -> 3
                count <= 9 -> 3
                else -> 4
            }
            val rows = ceil(count / cols.toFloat()).toInt()
            val gridLeft = 72f
            val gridTop = 484f
            val gridW = W - 144f
            val gridH = 1204f
            val gap = 20f

            val cellW = (gridW - gap * (cols - 1)) / cols
            val maxCellH = (gridH - gap * (rows - 1)) / rows
            val posterH = min(maxCellH, cellW * 1.48f)
            val posterW = posterH / 1.48f
            val totalGridW = cols * posterW + (cols - 1) * gap
            val totalGridH = rows * posterH + (rows - 1) * gap
            val startX = gridLeft + (gridW - totalGridW) / 2f
            val startY = gridTop + (gridH - totalGridH) / 2f

            val cardShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#141932")
                setShadowLayer(22f, 0f, 10f, Color.argb(180, 0, 0, 0))
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = Color.argb(46, 255, 255, 255)
            }

            posters.forEachIndexed { idx, (film, pBmp) ->
                val r = idx / cols
                val c = idx % cols
                val px = startX + c * (posterW + gap)
                val py = startY + r * (posterH + gap)
                val rect = RectF(px, py, px + posterW, py + posterH)
                val cr = 18f

                x.drawRoundRect(rect, cr, cr, cardShadow)
                x.save()
                val clip = Path().apply { addRoundRect(rect, cr, cr, Path.Direction.CW) }
                x.clipPath(clip)

                val pb = pBmp!!
                val scale = max(posterW / pb.width, posterH / pb.height)
                val dw = pb.width * scale
                val dh = pb.height * scale
                val dx = px + (posterW - dw) / 2f
                val dy = py + (posterH - dh) / 2f
                x.drawBitmap(pb, null, RectF(dx, dy, dx + dw, dy + dh), Paint(Paint.FILTER_BITMAP_FLAG))

                // Bottom subtle scrim + star badge if rated
                if (film.rating > 0f) {
                    val badgeW = 92f
                    val badgeH = 38f
                    val bx0 = px + posterW - badgeW - 10f
                    val by0 = py + 10f
                    x.drawRoundRect(
                        RectF(bx0, by0, bx0 + badgeW, by0 + badgeH),
                        19f, 19f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = if (film.rating >= 4.5f) Color.parseColor("#ffd84a") else Color.argb(210, 15, 18, 36)
                        },
                    )
                    val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = Typeface.MONOSPACE
                        isFakeBoldText = true
                        textSize = 21f
                        textAlign = Paint.Align.CENTER
                        color = if (film.rating >= 4.5f) Color.parseColor("#1b1410") else Color.parseColor("#ffd84a")
                    }
                    val fm = bp.fontMetrics
                    x.drawText(
                        String.format(Locale.US, "★%.1f", film.rating),
                        bx0 + badgeW / 2f,
                        by0 + badgeH / 2f - (fm.ascent + fm.descent) / 2f,
                        bp,
                    )
                }
                x.restore()
                x.drawRoundRect(rect, cr, cr, borderPaint)
            }
        } else {
            // Fallback typography list of top titles if no posters cached
            val topTitles = films.sortedByDescending { it.rating }.take(6)
            val listPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = bebasTypeface
                textSize = 54f
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
            }
            topTitles.forEachIndexed { idx, f ->
                val txt = if (f.rating > 0f) "${f.title.uppercase()}  ·  ★ ${String.format(Locale.US, "%.1f", f.rating)}" else f.title.uppercase()
                x.drawText(txt, W / 2f, 650f + idx * 110f, listPaint)
            }
        }

        drawFooter(x, W, authorName)
        bmp
    }

    /**
     * Renders a crisp 1080x1920 9:16 Spotify-Wrapped-inspired vertical share card for any slide (0..5),
     * unifying Movies + TV Series and signing the footer with the active user's @handle.
     */
    suspend fun makeWrappedSlideCard(stats: WrappedStats, slideIndex: Int): Bitmap = withContext(Dispatchers.Default) {
        val W = 1080
        val H = 1920
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val x = Canvas(bmp)

        val (topCol, midCol, botCol, blobA, blobB) = when (slideIndex) {
            0 -> arrayOf("#1A0716", "#540D22", "#0A0A12", "#FF3B30", "#FF9F0A")
            1 -> arrayOf("#091B2C", "#143C5E", "#080D16", "#0A84FF", "#64D2FF")
            2 -> arrayOf("#281606", "#6B390B", "#120A05", "#FFD60A", "#FF6B35")
            3 -> arrayOf("#12092B", "#3E166E", "#0B0718", "#BF5AF2", "#FF375F")
            4 -> arrayOf("#071F19", "#0F4C3E", "#06110E", "#30D158", "#FFD60A")
            else -> arrayOf("#12081C", "#2B0E24", "#090A14", "#FF453A", "#FF9F0A")
        }

        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, 0f, H.toFloat(),
                intArrayOf(Color.parseColor(topCol), Color.parseColor(midCol), Color.parseColor(botCol)),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        x.drawRect(0f, 0f, W.toFloat(), H.toFloat(), bgPaint)

        // Ambient glow blobs
        val bA = Color.parseColor(blobA)
        val bB = Color.parseColor(blobB)
        x.drawCircle(
            180f, 380f, 680f,
            Paint().apply {
                shader = RadialGradient(
                    180f, 380f, 680f,
                    Color.argb(95, Color.red(bA), Color.green(bA), Color.blue(bA)),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            },
        )
        x.drawCircle(
            920f, 1380f, 640f,
            Paint().apply {
                shader = RadialGradient(
                    920f, 1380f, 640f,
                    Color.argb(80, Color.red(bB), Color.green(bB), Color.blue(bB)),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            },
        )

        val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            isFakeBoldText = true
            textSize = 30f
            letterSpacing = 0.14f
            color = Color.parseColor("#FFD60A")
            textAlign = Paint.Align.CENTER
        }
        val bigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bebasTypeface
            textSize = 190f
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 44f
            color = Color.argb(225, 255, 255, 255)
            textAlign = Paint.Align.CENTER
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 36f
            color = Color.argb(185, 255, 255, 255)
            textAlign = Paint.Align.CENTER
        }

        x.drawText("CINEMAPP WRAPPED · ${stats.yearLabel.uppercase()}", W / 2f, 140f, tagPaint)

        when (slideIndex) {
            0 -> {
                tagPaint.color = Color.parseColor("#FFD60A")
                x.drawText("TU AÑO EN EL VIDEOCLUB", W / 2f, 640f, tagPaint)
                bigPaint.textSize = if (stats.yearLabel == "Todo") 150f else 260f
                x.drawText(if (stats.yearLabel == "Todo") "HISTÓRICO" else stats.yearLabel, W / 2f, 920f, bigPaint)
                x.drawText("${stats.movieCount} películas · ${stats.tvCount} series", W / 2f, 1050f, subPaint)
                x.drawText(stats.authorHandle, W / 2f, 1140f, mutedPaint)
            }
            1 -> {
                tagPaint.color = Color.parseColor("#64D2FF")
                x.drawText("NO PARASTE DE DARLE AL PLAY", W / 2f, 320f, tagPaint)
                bigPaint.textSize = 250f
                x.drawText(stats.totalCount.toString(), W / 2f, 590f, bigPaint)
                x.drawText("TÍTULOS VISTOS", W / 2f, 680f, subPaint)
                subPaint.color = Color.parseColor("#FFD60A")
                x.drawText("${stats.movieCount} películas  ·  ${stats.tvCount} series", W / 2f, 760f, subPaint)
                if (stats.peakMonthCount > 0) {
                    x.drawText("Mes récord: ${stats.peakMonthName} (${stats.peakMonthCount})", W / 2f, 880f, mutedPaint)
                }
                // Monthly bar chart
                val maxM = stats.monthCounts.maxOrNull()?.coerceAtLeast(1) ?: 1
                val chartLeft = 100f
                val chartW = W - 200f
                val barSlot = chartW / 12f
                val baseY = 1480f
                val maxBarH = 420f
                val months = listOf("E", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
                val barPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                for (i in 0 until 12) {
                    val cnt = stats.monthCounts[i]
                    val cx = chartLeft + barSlot * (i + 0.5f)
                    val bh = if (cnt > 0) max(26f, (cnt.toFloat() / maxM) * maxBarH) else 10f
                    barPaint.color = when {
                        cnt == maxM && cnt > 0 -> Color.parseColor("#FFD60A")
                        cnt > 0 -> Color.parseColor("#64D2FF")
                        else -> Color.argb(55, 255, 255, 255)
                    }
                    x.drawRoundRect(RectF(cx - 22f, baseY - bh, cx + 22f, baseY), 10f, 10f, barPaint)
                    if (cnt > 0) {
                        mutedPaint.textSize = 28f
                        x.drawText(cnt.toString(), cx, baseY - bh - 16f, mutedPaint)
                    }
                    mutedPaint.textSize = 30f
                    x.drawText(months[i], cx, baseY + 46f, mutedPaint)
                }
            }
            2 -> {
                tagPaint.color = Color.parseColor("#FFD60A")
                x.drawText("TU CRITERIO CINÉFILO", W / 2f, 360f, tagPaint)
                bigPaint.textSize = 230f
                bigPaint.color = Color.parseColor("#FFD60A")
                x.drawText(
                    if (stats.ratedCount > 0) String.format(Locale.US, "★ %.1f", stats.avgRating) else "—",
                    W / 2f,
                    660f,
                    bigPaint,
                )
                x.drawText("NOTA MEDIA (${stats.ratedCount} valorados)", W / 2f, 750f, mutedPaint)

                // Persona glass card
                val cardRect = RectF(96f, 890f, W - 96f, 1290f)
                x.drawRoundRect(cardRect, 40f, 40f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(38, 255, 255, 255) })
                x.drawRoundRect(
                    cardRect, 40f, 40f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 3f
                        color = Color.argb(120, 255, 214, 10)
                    },
                )
                bigPaint.color = Color.WHITE
                bigPaint.textSize = 78f
                x.drawText(stats.personaTitle.uppercase(), W / 2f, 1045f, bigPaint)
                mutedPaint.textSize = 36f
                drawWrappedCentered(x, stats.personaSubtitle, W / 2f, 1135f, W - 260f, 48f, mutedPaint)
                if (stats.fiveStarCount > 0) {
                    subPaint.color = Color.parseColor("#FFE58F")
                    subPaint.textSize = 38f
                    x.drawText("${stats.fiveStarCount} títulos con ★ 4.5 o más", W / 2f, 1440f, subPaint)
                }
            }
            3 -> {
                tagPaint.color = Color.parseColor("#DF8BFF")
                x.drawText("TUS GÉNEROS REYES", W / 2f, 310f, tagPaint)
                val topG = stats.topGenres
                if (topG.isNotEmpty()) {
                    bigPaint.textSize = 128f
                    x.drawText(topG.first().name.uppercase(), W / 2f, 490f, bigPaint)
                    x.drawText("fue tu género número 1", W / 2f, 565f, mutedPaint)
                    val maxCnt = topG.first().count.coerceAtLeast(1)
                    val cols = listOf("#FF375F", "#BF5AF2", "#64D2FF", "#FFD60A")
                    val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        textSize = 44f
                        color = Color.WHITE
                        textAlign = Paint.Align.LEFT
                    }
                    val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                        textSize = 38f
                        color = Color.argb(200, 255, 255, 255)
                        textAlign = Paint.Align.RIGHT
                    }
                    topG.take(4).forEachIndexed { idx, g ->
                        val yy = 750f + idx * 215f
                        x.drawText("#${idx + 1}  ${g.name}", 110f, yy, leftPaint)
                        x.drawText("${g.count} (${g.percent}%)", W - 110f, yy, rightPaint)
                        val track = RectF(110f, yy + 30f, W - 110f, yy + 74f)
                        x.drawRoundRect(track, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(42, 255, 255, 255) })
                        val frac = (g.count.toFloat() / maxCnt.toFloat()).coerceIn(0.14f, 1f)
                        val fill = RectF(110f, yy + 30f, 110f + (W - 220f) * frac, yy + 74f)
                        x.drawRoundRect(fill, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(cols[idx % cols.size]) })
                    }
                }
            }
            4 -> {
                tagPaint.color = Color.parseColor("#30D158")
                x.drawText("TUS FAVORITOS DEL AÑO", W / 2f, 260f, tagPaint)
                val top5 = stats.topFilms.take(5)
                val posters = coroutineScope {
                    top5.map { f -> async { tmdb.loadPosterBitmap(f, "w342") } }.awaitAll()
                }
                drawWrappedTopList(x, W, top5, posters, startY = 340f, rowH = 248f)
            }
            else -> {
                // Final Shareable Spotify-Wrapped Summary Card (Slide 5)
                val top5 = stats.topFilms.take(5)
                val posters = coroutineScope {
                    top5.map { f -> async { tmdb.loadPosterBitmap(f, "w500") } }.awaitAll()
                }
                val titleHeader = if (stats.yearLabel == "Todo") "MI VIDEOTECA" else "MI ${stats.yearLabel}"
                bigPaint.textSize = 136f
                x.drawText(titleHeader, W / 2f, 290f, bigPaint)
                subPaint.textSize = 36f
                subPaint.color = Color.argb(210, 255, 255, 255)
                x.drawText("PELÍCULAS & SERIES EN CINEMAPP", W / 2f, 348f, subPaint)

                // Hero #1 poster + KPI pills
                val heroPoster = posters.firstOrNull()
                val heroFilm = top5.firstOrNull()
                if (heroFilm != null) {
                    val heroCard = RectF(84f, 405f, W - 84f, 755f)
                    x.drawRoundRect(heroCard, 34f, 34f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(36, 255, 255, 255) })
                    x.drawRoundRect(
                        heroCard, 34f, 34f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = 2.5f
                            color = Color.argb(120, 255, 214, 10)
                        },
                    )
                    val pRect = RectF(116f, 437f, 304f, 723f)
                    if (heroPoster != null) {
                        x.save()
                        val clipP = Path().apply { addRoundRect(pRect, 18f, 18f, Path.Direction.CW) }
                        x.clipPath(clipP)
                        val s = max(pRect.width() / heroPoster.width, pRect.height() / heroPoster.height)
                        val dw = heroPoster.width * s
                        val dh = heroPoster.height * s
                        x.drawBitmap(heroPoster, null, RectF(pRect.centerX() - dw / 2f, pRect.centerY() - dh / 2f, pRect.centerX() + dw / 2f, pRect.centerY() + dh / 2f), Paint(Paint.FILTER_BITMAP_FLAG))
                        x.restore()
                    }
                    val lTag = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = Typeface.MONOSPACE
                        isFakeBoldText = true
                        textSize = 26f
                        color = Color.parseColor("#FFD60A")
                    }
                    x.drawText("★ #1 DEL AÑO", 342f, 488f, lTag)
                    val lTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = bebasTypeface
                        textSize = 66f
                        color = Color.WHITE
                    }
                    val hTitle = heroFilm.title.uppercase()
                    val tw = lTitle.measureText(hTitle)
                    if (tw > 620f) lTitle.textSize = (66f * 620f / tw).coerceAtLeast(38f)
                    x.drawText(hTitle, 342f, 570f, lTitle)
                    val lMeta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                        textSize = 32f
                        color = Color.argb(200, 255, 255, 255)
                    }
                    val kind = if (heroFilm.type == "tv") "Serie" else "Película"
                    x.drawText(listOfNotNull(kind, heroFilm.year, heroFilm.director).joinToString(" · ").take(34), 342f, 626f, lMeta)
                    val lStar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        textSize = 44f
                        color = Color.parseColor("#FFD60A")
                    }
                    x.drawText(String.format(Locale.US, "★ %.1f / 5.0", heroFilm.rating), 342f, 696f, lStar)
                }

                // 3 KPI Boxes: Títulos | Nota media | Género #1
                val kpiY = 800f
                val kpiH = 200f
                val kpiGap = 24f
                val kpiW = (W - 168f - kpiGap * 2f) / 3f
                val kpis = listOf(
                    Triple("${stats.totalCount}", "${stats.movieCount}P · ${stats.tvCount}S", "#64D2FF"),
                    Triple(if (stats.ratedCount > 0) String.format(Locale.US, "★ %.1f", stats.avgRating) else "—", "NOTA MEDIA", "#FFD60A"),
                    Triple(stats.topGenres.firstOrNull()?.name?.take(10)?.uppercase() ?: "CINE", "GÉNERO #1", "#FF6B9D"),
                )
                kpis.forEachIndexed { idx, (vText, lbl, colHex) ->
                    val rx = 84f + idx * (kpiW + kpiGap)
                    val rBox = RectF(rx, kpiY, rx + kpiW, kpiY + kpiH)
                    x.drawRoundRect(rBox, 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(30, 255, 255, 255) })
                    val vp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = bebasTypeface
                        textSize = if (idx == 2 && vText.length > 7) 54f else 74f
                        color = Color.parseColor(colHex)
                        textAlign = Paint.Align.CENTER
                    }
                    x.drawText(vText, rBox.centerX(), kpiY + 108f, vp)
                    val lp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        textSize = 24f
                        color = Color.argb(185, 255, 255, 255)
                        textAlign = Paint.Align.CENTER
                    }
                    x.drawText(lbl, rBox.centerX(), kpiY + 158f, lp)
                }

                // Compact Top 2..5 list + Persona badge
                val subHead = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.MONOSPACE
                    isFakeBoldText = true
                    textSize = 26f
                    color = Color.argb(190, 255, 255, 255)
                }
                x.drawText("TOP DEL AÑO · ${stats.personaTitle.uppercase()}", 90f, 1080f, subHead)
                drawWrappedTopList(x, W, top5.drop(1), posters.drop(1), startY = 1110f, rowH = 148f, startRank = 2)
            }
        }

        drawFooter(x, W, stats.authorHandle)
        bmp
    }

    private fun drawWrappedTopList(
        x: Canvas,
        W: Int,
        films: List<Film>,
        posters: List<Bitmap?>,
        startY: Float,
        rowH: Float,
        startRank: Int = 1,
    ) {
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(28, 255, 255, 255) }
        val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bebasTypeface
            textSize = if (rowH > 180f) 66f else 52f
            color = Color.parseColor("#FFD60A")
            textAlign = Paint.Align.CENTER
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = if (rowH > 180f) 42f else 34f
            color = Color.WHITE
            textAlign = Paint.Align.LEFT
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = if (rowH > 180f) 30f else 25f
            color = Color.argb(180, 255, 255, 255)
            textAlign = Paint.Align.LEFT
        }
        val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = if (rowH > 180f) 40f else 34f
            color = Color.parseColor("#FFD60A")
            textAlign = Paint.Align.RIGHT
        }
        films.forEachIndexed { idx, f ->
            val top = startY + idx * rowH
            val boxH = rowH - 22f
            val rBox = RectF(84f, top, W - 84f, top + boxH)
            x.drawRoundRect(rBox, 26f, 26f, cardPaint)
            x.drawText("#${startRank + idx}", 138f, rBox.centerY() + 18f, rankPaint)

            val pw = (boxH - 28f) * 0.67f
            val pRect = RectF(186f, top + 14f, 186f + pw, top + boxH - 14f)
            val bmp = posters.getOrNull(idx)
            if (bmp != null) {
                x.save()
                val cp = Path().apply { addRoundRect(pRect, 12f, 12f, Path.Direction.CW) }
                x.clipPath(cp)
                val s = max(pRect.width() / bmp.width, pRect.height() / bmp.height)
                val dw = bmp.width * s
                val dh = bmp.height * s
                x.drawBitmap(bmp, null, RectF(pRect.centerX() - dw / 2f, pRect.centerY() - dh / 2f, pRect.centerX() + dw / 2f, pRect.centerY() + dh / 2f), Paint(Paint.FILTER_BITMAP_FLAG))
                x.restore()
            }

            val textX = pRect.right + 28f
            val maxTitleChars = if (rowH > 180f) 22 else 25
            val tShow = if (f.title.length > maxTitleChars) f.title.take(maxTitleChars - 1) + "…" else f.title
            x.drawText(tShow, textX, rBox.centerY() - 8f, titlePaint)
            val kind = if (f.type == "tv") "Serie" else "Película"
            val mText = listOfNotNull(kind, f.year).joinToString(" · ")
            x.drawText(mText, textX, rBox.centerY() + 34f, metaPaint)
            x.drawText(String.format(Locale.US, "★ %.1f", f.rating), W - 116f, rBox.centerY() + 14f, starPaint)
        }
    }

    private fun drawWrappedCentered(x: Canvas, text: String, cx: Float, startY: Float, maxW: Float, lineH: Float, paint: Paint) {
        val words = text.split(" ").filter { it.isNotBlank() }
        val lines = mutableListOf<String>()
        var cur = ""
        for (w in words) {
            val cand = if (cur.isEmpty()) w else "$cur $w"
            if (paint.measureText(cand) > maxW && cur.isNotEmpty()) {
                lines.add(cur)
                cur = w
            } else {
                cur = cand
            }
        }
        if (cur.isNotEmpty()) lines.add(cur)
        lines.take(3).forEachIndexed { idx, line ->
            x.drawText(line, cx, startY + idx * lineH, paint)
        }
    }

    private fun drawFooter(x: Canvas, W: Int, authorName: String) {
        val linePaint = Paint().apply {
            color = Color.argb(89, 255, 255, 255)
            strokeWidth = 3f
        }
        x.drawLine(80f, 1750f, W - 80f, 1750f, linePaint)

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = bebasTypeface
            textSize = 54f
            color = Color.WHITE
            textAlign = Paint.Align.LEFT
        }
        brandPaint.style = Paint.Style.STROKE
        brandPaint.strokeWidth = 1.5f
        x.drawText("CINEMAPP", 90f, 1830f, brandPaint)
        brandPaint.style = Paint.Style.FILL
        x.drawText("CINEMAPP", 90f, 1830f, brandPaint)

        val cw = brandPaint.measureText("CINEMAPP")
        val emojiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 46f
            color = Color.WHITE
        }
        x.drawText("🎬", 90f + cw + 14f, 1828f, emojiPaint)

        val namePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 40f
            color = Color.parseColor("#ffc83a")
            textAlign = Paint.Align.RIGHT
        }
        x.drawText(authorName, 980f, 1826f, namePaint)
        val nw = namePaint.measureText(authorName)
        val userIconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 40f
            color = Color.WHITE
            textAlign = Paint.Align.RIGHT
        }
        x.drawText("👤", 980f - nw - 14f, 1826f, userIconPaint)
    }

    private fun formatWatchedSpanish(isoDate: String): String? {
        return runCatching {
            val parts = isoDate.split("-")
            if (parts.size != 3) return@runCatching null
            val cal = Calendar.getInstance().apply {
                set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
            }
            SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale("es", "ES")).format(cal.time)
        }.getOrNull()
    }
}

data class WrappedGenreStat(
    val id: Int,
    val name: String,
    val count: Int,
    val percent: Int,
)

data class WrappedStats(
    val yearLabel: String,
    val authorHandle: String,
    val totalCount: Int,
    val movieCount: Int,
    val tvCount: Int,
    val ratedCount: Int,
    val avgRating: Float,
    val fiveStarCount: Int,
    val monthCounts: IntArray,
    val peakMonthName: String,
    val peakMonthCount: Int,
    val topGenres: List<WrappedGenreStat>,
    val topFilms: List<Film>,
    val personaTitle: String,
    val personaSubtitle: String,
)

private val SPANISH_MONTH_FULL = listOf(
    "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
    "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre",
)

fun computeWrappedStats(yearLabel: String, films: List<Film>, authorHandle: String): WrappedStats {
    val movies = films.count { it.type != "tv" }
    val tvs = films.count { it.type == "tv" }
    val rated = films.filter { it.rating > 0f }
    val avg = if (rated.isEmpty()) 0f else rated.map { it.rating }.average().toFloat()
    val fiveStar = rated.count { it.rating >= 4.5f }

    val months = IntArray(12)
    for (f in films) {
        val m = f.watched?.drop(5)?.take(2)?.toIntOrNull()
        if (m != null && m in 1..12) months[m - 1]++
    }
    var peakIdx = 0
    var peakCnt = 0
    for (i in 0 until 12) {
        if (months[i] > peakCnt) {
            peakCnt = months[i]
            peakIdx = i
        }
    }

    val genreCounts = mutableMapOf<Int, Int>()
    for (f in films) {
        for (gid in f.genres) {
            genreCounts[gid] = (genreCounts[gid] ?: 0) + 1
        }
    }
    val totalGenreTags = genreCounts.values.sum().coerceAtLeast(1)
    val topGenres = genreCounts.entries
        .sortedByDescending { it.value }
        .take(5)
        .map { (gid, cnt) ->
            WrappedGenreStat(
                id = gid,
                name = VhsCatalog.genreName(gid),
                count = cnt,
                percent = ((cnt * 100f) / totalGenreTags).toInt().coerceAtLeast(1),
            )
        }

    val topFilms = rated
        .sortedWith(compareByDescending<Film> { it.rating }.thenByDescending { it.watched ?: "" })
        .take(5)

    val (personaTitle, personaSubtitle) = when {
        rated.isEmpty() -> "Coleccionista Misterioso" to "Tu estantería habla por ti, aunque guardas tus notas en secreto."
        avg < 3.1f -> "Crítico Implacable" to "No regalas estrellas fácilmente: solo las auténticas joyas pasan tu filtro."
        avg < 3.8f -> "Sibarita del Videoclub" to "Criterio afinado y buen ojo para equilibrar clásicos, estrenos y maratones."
        avg < 4.3f -> "Amante del Séptimo Arte" to "Sabes elegir muy bien qué ver y disfrutas cada historia al máximo."
        else -> "Cazador de Obras Maestras" to "Tu año ha sido un festival de cinco estrellas digno de la mejor estantería."
    }

    return WrappedStats(
        yearLabel = yearLabel,
        authorHandle = authorHandle,
        totalCount = films.size,
        movieCount = movies,
        tvCount = tvs,
        ratedCount = rated.size,
        avgRating = avg,
        fiveStarCount = fiveStar,
        monthCounts = months,
        peakMonthName = SPANISH_MONTH_FULL[peakIdx],
        peakMonthCount = peakCnt,
        topGenres = topGenres,
        topFilms = topFilms,
        personaTitle = personaTitle,
        personaSubtitle = personaSubtitle,
    )
}
