package com.example.art

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.model.Film
import com.example.model.VhsCatalog
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws a deterministic, personalized golden "★ 5" (or "★ 4.5") foil sticker
 * onto a VHS spine so every high-rated tape has unique character.
 */
fun DrawScope.drawFiveStarSpineSticker(
    film: Film,
    textMeasurer: TextMeasurer,
    dimAlpha: Float = 1f,
) {
    if (!film.isFiveStarBadgeEligible) return

    val r = VhsCatalog.rng(VhsCatalog.hashStr("${film.id}:gold5"))
    val styleIdx = (r() * 6f).toInt().coerceIn(0, 5)
    val placeTop = r() < 0.55f
    val rotDeg = (r() - 0.5f) * 18f
    val jitterX = (r() - 0.5f) * size.width * 0.08f

    val w = size.width
    val h = size.height
    val cx = w * 0.5f + jitterX
    val cy = if (placeTop) {
        h * (0.14f + r() * 0.04f)
    } else {
        h * (0.81f + r() * 0.04f)
    }

    val goldBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFFFF6B3).copy(alpha = dimAlpha),
            Color(0xFFF7C932).copy(alpha = dimAlpha),
            Color(0xFFD99B0A).copy(alpha = dimAlpha),
            Color(0xFFFFE57F).copy(alpha = dimAlpha),
        ),
        start = Offset(cx - w * 0.4f, cy - w * 0.3f),
        end = Offset(cx + w * 0.4f, cy + w * 0.3f),
    )
    val shadowColor = Color.Black.copy(alpha = 0.52f * dimAlpha)
    val borderColor = Color(0xFF6B4800).copy(alpha = 0.9f * dimAlpha)
    val textColor = Color(0xFF2B1900).copy(alpha = dimAlpha)
    val badgeText = if (film.rating >= 4.75f) "★ 5" else "★ 4.5"

    val radius = min(w * 0.41f, h * 0.072f)

    withTransform({
        rotate(degrees = rotDeg, pivot = Offset(cx, cy))
    }) {
        when (styleIdx) {
            // 0: 14-point jagged gold starburst seal
            0 -> {
                val points = 14
                val outerR = radius * 1.06f
                val innerR = radius * 0.80f
                val path = starSealPath(cx, cy, outerR, innerR, points)
                withTransform({ translate(left = 0f, top = radius * 0.1f) }) {
                    drawPath(path, color = shadowColor)
                }
                drawPath(path, brush = goldBrush)
                drawPath(path, color = borderColor, style = Stroke(width = radius * 0.07f))
            }
            // 1: Classic rounded-oval video-award foil seal
            1 -> {
                val bw = w * 0.84f
                val bh = radius * 1.38f
                val topLeft = Offset(cx - bw / 2f, cy - bh / 2f)
                drawOval(shadowColor, topLeft = topLeft + Offset(0f, radius * 0.09f), size = Size(bw, bh))
                drawOval(goldBrush, topLeft = topLeft, size = Size(bw, bh))
                drawOval(borderColor, topLeft = topLeft, size = Size(bw, bh), style = Stroke(width = radius * 0.08f))
                val inset = radius * 0.16f
                drawOval(
                    borderColor.copy(alpha = 0.45f * dimAlpha),
                    topLeft = topLeft + Offset(inset, inset),
                    size = Size(bw - inset * 2f, bh - inset * 2f),
                    style = Stroke(width = radius * 0.04f),
                )
            }
            // 2: Angled corner/band foil ribbon
            2 -> {
                val bw = w * 0.96f
                val bh = radius * 1.12f
                val topLeft = Offset(cx - bw / 2f, cy - bh / 2f)
                drawRoundRect(
                    color = shadowColor,
                    topLeft = topLeft + Offset(0f, radius * 0.09f),
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(bh * 0.18f, bh * 0.18f),
                )
                drawRoundRect(
                    brush = goldBrush,
                    topLeft = topLeft,
                    size = Size(bw, bh),
                    cornerRadius = CornerRadius(bh * 0.18f, bh * 0.18f),
                )
                drawRoundRect(
                    color = Color(0xFF1B1204).copy(alpha = 0.85f * dimAlpha),
                    topLeft = topLeft + Offset(bw * 0.06f, bh * 0.14f),
                    size = Size(bw * 0.88f, bh * 0.72f),
                    cornerRadius = CornerRadius(bh * 0.1f, bh * 0.1f),
                    style = Stroke(width = radius * 0.06f),
                )
            }
            // 3: Diamond / lozenge award stamp
            3 -> {
                val dx = radius * 1.08f
                val dy = radius * 0.95f
                val path = Path().apply {
                    moveTo(cx, cy - dy)
                    lineTo(cx + dx, cy)
                    lineTo(cx, cy + dy)
                    lineTo(cx - dx, cy)
                    close()
                }
                withTransform({ translate(left = 0f, top = radius * 0.1f) }) {
                    drawPath(path, color = shadowColor)
                }
                drawPath(path, brush = goldBrush)
                drawPath(path, color = borderColor, style = Stroke(width = radius * 0.075f))
            }
            // 4: Scalloped cinema rosette
            4 -> {
                val path = scallopedCirclePath(cx, cy, radius * 1.02f, lobes = 10)
                withTransform({ translate(left = 0f, top = radius * 0.1f) }) {
                    drawPath(path, color = shadowColor)
                }
                drawPath(path, brush = goldBrush)
                drawCircle(
                    color = borderColor.copy(alpha = 0.7f * dimAlpha),
                    radius = radius * 0.78f,
                    center = Offset(cx, cy),
                    style = Stroke(width = radius * 0.055f),
                )
            }
            // 5: Notched retro gold cinema ticket label
            else -> {
                val bw = w * 0.88f
                val bh = radius * 1.24f
                val x0 = cx - bw / 2f
                val y0 = cy - bh / 2f
                val n = radius * 0.18f
                val path = Path().apply {
                    moveTo(x0 + n, y0)
                    lineTo(x0 + bw - n, y0)
                    lineTo(x0 + bw, y0 + n)
                    lineTo(x0 + bw, y0 + bh - n)
                    lineTo(x0 + bw - n, y0 + bh)
                    lineTo(x0 + n, y0 + bh)
                    lineTo(x0, y0 + bh - n)
                    lineTo(x0, y0 + n)
                    close()
                }
                withTransform({ translate(left = 0f, top = radius * 0.09f) }) {
                    drawPath(path, color = shadowColor)
                }
                drawPath(path, brush = goldBrush)
                drawPath(path, color = borderColor, style = Stroke(width = radius * 0.065f))
            }
        }

        // Crisp embossed label centered inside sticker
        val fontSizeSp = (radius * 0.62f / density).coerceIn(5.5f, 16f).sp
        val measured = textMeasurer.measure(
            text = badgeText,
            style = TextStyle(
                color = textColor,
                fontSize = fontSizeSp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.2).sp,
            ),
        )
        drawText(
            textLayoutResult = measured,
            topLeft = Offset(
                cx - measured.size.width / 2f,
                cy - measured.size.height / 2f,
            ),
        )
    }
}

private fun starSealPath(cx: Float, cy: Float, outerR: Float, innerR: Float, points: Int): Path {
    val path = Path()
    val total = points * 2
    for (i in 0 until total) {
        val angle = -PI / 2.0 + i * (2.0 * PI / total)
        val r = if (i % 2 == 0) outerR else innerR
        val x = cx + (cos(angle) * r).toFloat()
        val y = cy + (sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun scallopedCirclePath(cx: Float, cy: Float, r: Float, lobes: Int): Path {
    val path = Path()
    val steps = lobes * 8
    for (i in 0 until steps) {
        val angle = i * (2.0 * PI / steps)
        val bump = 0.88f + 0.12f * cos(angle * lobes).toFloat()
        val x = cx + (cos(angle) * r * bump).toFloat()
        val y = cy + (sin(angle) * r * bump).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}
