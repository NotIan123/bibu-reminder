package com.gugu.reminder

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.math.sqrt

/** Same drawings as ios/Gugu/CalendarArt.swift, in a 0…1 box. */

private fun DrawScope.p(x: Float, y: Float) = Offset(x * size.width, y * size.height)
private fun DrawScope.poly(vararg xy: Float) = Path().apply {
    // Pairs of 0…1 coordinates.
    moveTo(xy[0] * size.width, xy[1] * size.height)
    for (i in 2 until xy.size step 2) lineTo(xy[i] * size.width, xy[i + 1] * size.height)
    close()
}

private fun polyOf(pts: List<Offset>) = Path().apply {
    moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) }; close()
}

enum class IcePart { WHOLE, BACK, FRONT }

/**
 * A small translucent ice cube for days the streak survived a skip.
 * To freeze something inside it, draw BACK, then the content, then FRONT
 * (a frosted translucent face plus glints, outline and snow).
 */
@Composable
fun IceCube(modifier: Modifier, dashed: Boolean = false, part: IcePart = IcePart.WHOLE) {
    val drawBack = part != IcePart.FRONT
    Box(modifier) {
        // Cold glow behind the cube.
        if (drawBack) Canvas(Modifier.fillMaxSize().graphicsLayer { renderEffect = BlurEffect(size.width * 0.08f, size.width * 0.08f, TileMode.Decal) }) {
            drawPath(poly(0.10f, 0.30f, 0.50f, 0.11f, 0.91f, 0.26f, 0.89f, 0.73f, 0.52f, 0.93f, 0.12f, 0.79f),
                Color(0x8C7FD8FF))
        }
        if (drawBack) Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val outline = poly(0.10f, 0.30f, 0.50f, 0.11f, 0.91f, 0.26f, 0.89f, 0.73f, 0.52f, 0.93f, 0.12f, 0.79f)
            drawPath(poly(0.10f, 0.30f, 0.52f, 0.45f, 0.52f, 0.93f, 0.12f, 0.79f),
                Brush.linearGradient(listOf(Color(0xFFD6F3FF), Color(0xFFA9E3FB)), p(0.1f, 0.3f), p(0.5f, 0.9f)))
            drawPath(poly(0.52f, 0.45f, 0.91f, 0.26f, 0.89f, 0.73f, 0.52f, 0.93f),
                Brush.linearGradient(listOf(Color(0xFFB4E6FB), Color(0xFF86D0F2)), p(0.5f, 0.4f), p(0.9f, 0.8f)))
            drawPath(poly(0.10f, 0.30f, 0.50f, 0.11f, 0.91f, 0.26f, 0.52f, 0.45f),
                Brush.linearGradient(listOf(Color(0xFFF4FCFF), Color(0xFFD9F2FF)), p(0.3f, 0.15f), p(0.7f, 0.45f)))
            // Back edges seen through the ice — what makes it read as transparent.
            val back = Color(0x595BB8E6)
            drawLine(back, p(0.50f, 0.11f), p(0.50f, 0.58f), w * 0.025f, StrokeCap.Round)
            drawLine(back, p(0.12f, 0.79f), p(0.50f, 0.58f), w * 0.025f, StrokeCap.Round)
            drawLine(back, p(0.50f, 0.58f), p(0.89f, 0.73f), w * 0.025f, StrokeCap.Round)
            // Inner shade at the bottom, like light passing through.
            drawPath(poly(0.16f, 0.66f, 0.52f, 0.80f, 0.84f, 0.64f, 0.86f, 0.71f, 0.52f, 0.90f, 0.14f, 0.77f),
                Color(0x596CC4EC))
        }
        if (part != IcePart.BACK) Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val outline = poly(0.10f, 0.30f, 0.50f, 0.11f, 0.91f, 0.26f, 0.89f, 0.73f, 0.52f, 0.93f, 0.12f, 0.79f)
            if (part == IcePart.FRONT) {
                // Frosted front faces over whatever is frozen inside: tints it icy and softens it.
                // Kept very thin so the date keeps its full size and weight, like its neighbours.
                drawPath(poly(0.10f, 0.30f, 0.52f, 0.45f, 0.52f, 0.93f, 0.12f, 0.79f),
                    Brush.linearGradient(listOf(Color.White.copy(alpha = 0.14f), Color(0x1ABFE9FC)), p(0.1f, 0.3f), p(0.5f, 0.9f)))
                drawPath(poly(0.52f, 0.45f, 0.91f, 0.26f, 0.89f, 0.73f, 0.52f, 0.93f),
                    Brush.linearGradient(listOf(Color(0x1FD6F3FF), Color(0x1A9ED8F4)), p(0.5f, 0.4f), p(0.9f, 0.8f)))
            }
            // White glints.
            drawPath(Path().apply { moveTo(p(0.17f, 0.58f).x, p(0.17f, 0.58f).y); quadraticTo(p(0.17f, 0.66f).x, p(0.17f, 0.66f).y, p(0.19f, 0.72f).x, p(0.19f, 0.72f).y) },
                Color.White.copy(alpha = 0.9f), style = Stroke(w * 0.05f, cap = StrokeCap.Round))
            drawLine(Color.White.copy(alpha = 0.7f), p(0.84f, 0.52f), p(0.83f, 0.66f), w * 0.035f, StrokeCap.Round)
            // Outline.
            drawPath(outline, Color(0xFF5BB8E6), style = Stroke(maxOf(1f, w * 0.04f), join = StrokeJoin.Round,
                pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(w * 0.09f, w * 0.07f)) else null))
            // Snow piled on top, dripping down the two front edges.
            val snow = snowPath()
            translate(top = w * 0.025f) { drawPath(snow, Color(0x596CC4EC)) } // soft blue shadow under the snow
            drawPath(snow, Brush.verticalGradient(listOf(Color.White, Color(0xFFE4F5FF)), p(0.5f, 0.08f).y, p(0.5f, 0.55f).y))
            drawPath(snow, Color(0xFF9FD8F2), style = Stroke(maxOf(0.6f, w * 0.022f), join = StrokeJoin.Round))
        }
    }
}

/** Snow cap outline (same points as iOS IceCube.snowPoints), smoothed with midpoint quadratics. */
private val snowPoints = floatArrayOf(
    0.08f, 0.29f, 0.22f, 0.20f, 0.36f, 0.13f, 0.50f, 0.09f, 0.64f, 0.12f, 0.79f, 0.18f, 0.92f, 0.25f,
    0.91f, 0.31f, 0.88f, 0.33f, 0.87f, 0.42f, 0.865f, 0.49f, 0.855f, 0.42f, 0.84f, 0.35f, 0.76f, 0.38f,
    0.71f, 0.40f, 0.70f, 0.48f, 0.695f, 0.55f, 0.685f, 0.48f, 0.67f, 0.42f, 0.58f, 0.46f, 0.53f, 0.48f,
    0.47f, 0.46f, 0.425f, 0.44f, 0.415f, 0.51f, 0.41f, 0.57f, 0.40f, 0.51f, 0.385f, 0.43f, 0.29f, 0.39f,
    0.225f, 0.37f, 0.215f, 0.44f, 0.21f, 0.50f, 0.20f, 0.44f, 0.185f, 0.35f, 0.11f, 0.33f,
)

private fun DrawScope.snowPath(): Path {
    val pts = (snowPoints.indices step 2).map { Offset(snowPoints[it] * size.width, snowPoints[it + 1] * size.height) }
    fun mid(a: Offset, b: Offset) = Offset((a.x + b.x) / 2, (a.y + b.y) / 2)
    return Path().apply {
        val start = mid(pts.last(), pts[0]); moveTo(start.x, start.y)
        for (i in pts.indices) {
            val c = pts[i]; val e = mid(c, pts[(i + 1) % pts.size])
            quadraticTo(c.x, c.y, e.x, e.y)
        }
        close()
    }
}

/** A hand-painted red ×: each stroke starts thick and tapers, with a slight curve. */
@Composable
fun BrushCross(modifier: Modifier, color: Color = Color(0xFFE3262B)) {
    Canvas(modifier) {
        val w = size.width
        brushStroke(p(0.14f, 0.12f), p(0.40f, 0.46f), p(0.88f, 0.86f), w * 0.21f, w * 0.07f, color)
        brushStroke(p(0.92f, 0.12f), p(0.52f, 0.40f), p(0.12f, 0.90f), w * 0.19f, w * 0.09f, color)
    }
}

/** Fills the outline around a quadratic curve whose width shrinks from start to end, with round caps. */
private fun DrawScope.brushStroke(a: Offset, c: Offset, b: Offset, startWidth: Float, endWidth: Float, color: Color) {
    val steps = 24
    val left = ArrayList<Offset>(); val right = ArrayList<Offset>()
    for (i in 0..steps) {
        val t = i / steps.toFloat(); val u = 1 - t
        val pt = Offset(u * u * a.x + 2 * u * t * c.x + t * t * b.x, u * u * a.y + 2 * u * t * c.y + t * t * b.y)
        val d = Offset(2 * u * (c.x - a.x) + 2 * t * (b.x - c.x), 2 * u * (c.y - a.y) + 2 * t * (b.y - c.y))
        val len = maxOf(0.001f, sqrt(d.x * d.x + d.y * d.y))
        val half = (startWidth + (endWidth - startWidth) * t) / 2
        val n = Offset(-d.y / len * half, d.x / len * half)
        left += pt + n; right += pt - n
    }
    drawPath(polyOf(left + right.reversed()), color)
    drawCircle(color, startWidth / 2, a)
    drawCircle(color, endWidth / 2, b)
}

