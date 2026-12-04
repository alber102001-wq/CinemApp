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
