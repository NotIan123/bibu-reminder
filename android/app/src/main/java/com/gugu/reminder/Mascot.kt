package com.gugu.reminder

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader

/**
 * Bibu, the chubby pigeon from the iOS app, drawn to a Bitmap so the app, the widget
 * and notifications can all use it. Shown whenever no sticker pack is bundled.
 */
object Mascot {
    fun render(mood: Mood, px: Int): Bitmap {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        Painter(Canvas(bmp), px.toFloat(), mood).draw()
        return bmp
    }

    private class Painter(val c: Canvas, val s: Float, val mood: Mood) {
        val melt = mood == Mood.MELTDOWN
        val body = fill(if (melt) 0xFF9C9AB3 else 0xFF93A3C0)
        val wing = fill(if (melt) 0xFF7F7C9A else 0xFF7385A6)
        val belly = fill(0xFFD5DDEB)
        val beak = fill(0xFFF5A23A)
        val ink = fill(0xFF1F2433)
        val white = fill(0xFFFFFFFF)
        val tear = fill(0xFF8FD3FF)
        val inkStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1F2433.toInt(); style = Paint.Style.STROKE
            strokeWidth = s * 0.025f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        }

        fun fill(argb: Long) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = argb.toInt() }
        fun oval(cx: Float, cy: Float, w: Float, h: Float, p: Paint) =
            c.drawOval(RectF((cx - w / 2) * s, (cy - h / 2) * s, (cx + w / 2) * s, (cy + h / 2) * s), p)
        fun circle(cx: Float, cy: Float, d: Float, p: Paint) = c.drawCircle(cx * s, cy * s, d / 2 * s, p)

        /** "鸽了": Bibu has turned its back on you, under its own grey rain cloud. */
        fun backTurned() {
            val back = fill(0xFFA9AEBF)
            val darker = fill(0xFF8C91A5)
            oval(0.44f, 0.905f, 0.1f, 0.05f, beak); oval(0.56f, 0.905f, 0.1f, 0.05f, beak) // feet
            c.drawPath(Path().apply { // tail feathers poking out at the bottom
                moveTo(0.4f * s, 0.8f * s); lineTo(0.6f * s, 0.8f * s); lineTo(0.5f * s, 0.95f * s); close()
            }, darker)
            oval(0.5f, 0.53f, 0.74f, 0.74f, back)
            for ((x, deg) in listOf(0.36f to 12f, 0.64f to -12f)) { // folded wings seen from behind
                c.save(); c.rotate(deg, x * s, 0.64f * s); oval(x, 0.64f, 0.24f, 0.36f, darker); c.restore()
            }
            c.save(); c.rotate(-15f, 0.48f * s, 0.17f * s); oval(0.48f, 0.17f, 0.05f, 0.12f, back); c.restore()
            val sheen = Paint(Paint.ANTI_ALIAS_FLAG).apply { // a sliver of neck colour, the only colour left
                shader = LinearGradient(0.3f * s, 0f, 0.7f * s, 0f, 0xFF3FB8A4.toInt(), 0xFF8D6BD1.toInt(), Shader.TileMode.CLAMP)
                alpha = 115
            }
            c.drawRoundRect(RectF(0.3f * s, 0.305f * s, 0.7f * s, 0.355f * s), 0.025f * s, 0.025f * s, sheen)
            val cloud = fill(0xFFB4B8C8)
            circle(0.66f, 0.11f, 0.11f, cloud); circle(0.74f, 0.08f, 0.14f, cloud); circle(0.82f, 0.11f, 0.1f, cloud)
            c.drawRoundRect(RectF(0.62f * s, 0.1f * s, 0.86f * s, 0.16f * s), 0.03f * s, 0.03f * s, cloud)
            for (x in listOf(0.67f, 0.74f, 0.81f)) drop(x, 0.24f, 0.025f, 0.05f)
        }

        fun draw() {
            if (mood == Mood.BAILED) return backTurned()
            if (mood == Mood.HAPPY) sparkles()
            oval(0.44f, 0.905f, 0.1f, 0.05f, beak); oval(0.56f, 0.905f, 0.1f, 0.05f, beak) // feet
            wings()
            oval(0.5f, 0.53f, 0.74f, 0.74f, body)
            tuft()
            collar()
            oval(0.5f, 0.75f, 0.46f, 0.3f, belly)
            if (mood == Mood.HAPPY || mood == Mood.CHILL) {
                val cheek = fill(0x99F28AA0)
                circle(0.3f, 0.47f, 0.08f, cheek); circle(0.7f, 0.47f, 0.08f, cheek)
            }
            eye(0.37f, -1); eye(0.63f, 1)
            if (mood == Mood.NUDGE || mood == Mood.WORRIED || mood == Mood.PANIC) brows()
            beakShape()
            effects()
        }

        fun wings() {
            val flap = when { mood >= Mood.PANIC -> 35f; mood == Mood.HAPPY -> 20f; else -> 0f }
            for (side in listOf(-1, 1)) {
                c.save()
                c.rotate(-side * (20f + flap), (0.5f + side * 0.33f) * s, 0.44f * s)
                oval(0.5f + side * 0.33f, 0.6f, 0.17f, 0.32f, wing)
                c.restore()
            }
        }

        fun tuft() {
            c.save(); c.rotate(-15f, 0.48f * s, 0.17f * s); oval(0.48f, 0.17f, 0.05f, 0.12f, body); c.restore()
            c.save(); c.rotate(25f, 0.54f * s, 0.19f * s); oval(0.54f, 0.19f, 0.045f, 0.09f, body); c.restore()
        }

        /** The green-purple sheen on a pigeon's neck. */
        fun collar() {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0.22f * s, 0f, 0.78f * s, 0f,
                    intArrayOf(0xFF3FB8A4.toInt(), 0xFF8D6BD1.toInt(), 0xFF3FB8A4.toInt()), null, Shader.TileMode.CLAMP)
                alpha = if (melt) 128 else 230
            }
            c.drawRoundRect(RectF(0.22f * s, 0.535f * s, 0.78f * s, 0.625f * s), 0.045f * s, 0.045f * s, p)
        }

        fun eye(cx: Float, side: Int) {
            val cy = 0.38f
            val w = 0.13f
            when (mood) {
                Mood.BAILED -> Unit // drawn from behind; no face (see backTurned)
                Mood.HAPPY -> c.drawArc(RectF((cx - w / 2) * s, (cy - w * 0.3f) * s, (cx + w / 2) * s, (cy + w * 0.7f) * s),
                    200f, 140f, false, inkStroke)
                Mood.CHILL -> {
                    circle(cx, cy, w, white); circle(cx, cy, w * 0.55f, ink)
                    circle(cx + w * 0.1f, cy - w * 0.1f, w * 0.18f, white)
                }
                Mood.NUDGE -> { // unimpressed side-eye: half-closed lid, pupils sliding right
                    c.save()
                    c.clipPath(Path().apply { addCircle(cx * s, cy * s, w / 2 * s, Path.Direction.CW) })
                    circle(cx, cy, w, white)
                    circle(cx + w * 0.2f, cy + w * 0.08f, w * 0.5f, ink)
                    c.drawRect((cx - w) * s, (cy - w) * s, (cx + w) * s, (cy - w * 0.03f) * s, body)
                    c.drawRect((cx - w) * s, (cy - w * 0.06f) * s, (cx + w) * s, (cy + w * 0.03f) * s, ink)
                    c.restore()
                }
                Mood.WORRIED -> {
                    circle(cx, cy, w * 1.05f, white); circle(cx, cy + w * 0.08f, w * 0.5f, ink)
                    circle(cx + w * 0.08f, cy - w * 0.02f, w * 0.16f, white)
                }
                Mood.PANIC -> { circle(cx, cy, w * 1.35f, white); circle(cx, cy, w * 0.32f, ink) }
                Mood.MELTDOWN -> { // squeezed shut: > <
                    val tip = if (side < 0) cx + w * 0.4f else cx - w * 0.4f
                    val back = if (side < 0) cx - w * 0.4f else cx + w * 0.4f
                    c.drawPath(Path().apply {
                        moveTo(back * s, (cy - w * 0.35f) * s); lineTo(tip * s, cy * s); lineTo(back * s, (cy + w * 0.35f) * s)
                    }, inkStroke)
                }
            }
        }

        fun brows() {
            val tilt = if (mood == Mood.NUDGE) 0f else 18f
            val y = if (mood == Mood.PANIC) 0.25f else 0.28f
            for ((x, dir) in listOf(0.37f to -1, 0.63f to 1)) {
                c.save(); c.rotate(dir * tilt, x * s, y * s)
                c.drawRoundRect(RectF((x - 0.055f) * s, (y - 0.011f) * s, (x + 0.055f) * s, (y + 0.011f) * s),
                    0.011f * s, 0.011f * s, ink)
                c.restore()
            }
        }

        fun beakShape() {
            oval(0.5f, 0.435f, 0.07f, 0.035f, fill(0xD9FFFFFF))
            val p = Path().apply {
                moveTo(0.45f * s, 0.445f * s); lineTo(0.55f * s, 0.445f * s)
                quadTo(0.535f * s, 0.49f * s, 0.5f * s, 0.515f * s); quadTo(0.465f * s, 0.49f * s, 0.45f * s, 0.445f * s)
            }
            c.drawPath(p, beak)
            if (mood == Mood.PANIC || mood == Mood.MELTDOWN) oval(0.5f, 0.54f, 0.06f, 0.035f, fill(0xFFD9822B))
        }

        fun drop(cx: Float, cy: Float, w: Float, h: Float) {
            val p = Path().apply {
                moveTo(cx * s, (cy - h / 2) * s)
                quadTo((cx + w / 2) * s, cy * s, (cx + w / 2) * s, (cy + h / 2 - w / 2) * s)
                arcTo(RectF((cx - w / 2) * s, (cy + h / 2 - w) * s, (cx + w / 2) * s, (cy + h / 2) * s), 0f, 180f)
                quadTo((cx - w / 2) * s, cy * s, cx * s, (cy - h / 2) * s)
            }
            c.drawPath(p, tear)
        }

        fun effects() {
            when (mood) {
                Mood.WORRIED -> drop(0.78f, 0.26f, 0.06f, 0.09f)
                Mood.PANIC -> { drop(0.8f, 0.22f, 0.07f, 0.1f); drop(0.2f, 0.3f, 0.05f, 0.075f); drop(0.36f, 0.5f, 0.04f, 0.06f) }
                Mood.MELTDOWN -> {
                    for (x in listOf(0.37f, 0.63f)) {
                        c.drawRoundRect(RectF((x - 0.0225f) * s, 0.4f * s, (x + 0.0225f) * s, 0.7f * s), 0.0225f * s, 0.0225f * s, tear)
                    }
                    val cloud = fill(0xE6FFFFFF) // personal rain cloud
                    circle(0.78f, 0.1f, 0.1f, cloud); circle(0.85f, 0.08f, 0.12f, cloud); circle(0.91f, 0.11f, 0.08f, cloud)
                    for (x in listOf(0.79f, 0.85f, 0.91f)) drop(x, 0.2f, 0.025f, 0.05f)
                }
                else -> Unit
            }
        }

        fun sparkles() {
            val p = fill(0xE6FFFFFF)
            for ((x, y, r) in listOf(Triple(0.12f, 0.18f, 0.045f), Triple(0.88f, 0.24f, 0.035f), Triple(0.84f, 0.72f, 0.03f))) {
                c.drawPath(Path().apply {
                    moveTo(x * s, (y - r) * s); quadTo(x * s, y * s, (x + r) * s, y * s); quadTo(x * s, y * s, x * s, (y + r) * s)
                    quadTo(x * s, y * s, (x - r) * s, y * s); quadTo(x * s, y * s, x * s, (y - r) * s)
                }, p)
            }
        }
    }
}

/** Today's picture for a mood: a bundled sticker if there are any, otherwise Bibu. */
object Avatar {
    fun bitmap(context: Context, mood: Mood, seed: String, px: Int): Bitmap =
        Stickers.pick(context, mood, seed)?.let { Stickers.firstFrame(context, it, px) } ?: Mascot.render(mood, px)
}
