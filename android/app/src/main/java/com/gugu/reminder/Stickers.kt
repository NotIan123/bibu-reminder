package com.gugu.reminder

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.Drawable
import org.json.JSONObject
import java.time.LocalDate

/** Mood-tagged stickers in assets/stickers (same set and index as the iOS app). */
object Stickers {
    @Volatile private var index: Map<String, List<String>>? = null

    /** Empty when no stickers were bundled (they aren't in the git repo; see README). */
    private fun index(context: Context): Map<String, List<String>> = index ?: runCatching {
        val json = context.assets.open("stickers/stickers.json").bufferedReader().use { it.readText() }
        val o = JSONObject(json)
        o.keys().asSequence().associateWith { k ->
            val a = o.getJSONArray(k)
            (0 until a.length()).map { a.getString(it) }
        }
    }.getOrDefault(emptyMap()).also { index = it }

    /** Same seed → same sticker in the app, widget and notifications. */
    fun pick(context: Context, mood: Mood, seed: String): String? {
        val files = index(context)[mood.key].orEmpty()
        if (files.isEmpty()) return null
        return "stickers/" + files[GuiltCopy.stableHash(mood.key + seed) % files.size]
    }

    fun daySeed(day: LocalDate, shuffle: Int) = "$day#$shuffle"

    /** First frame only, downscaled: what widgets and notifications can show. */
    fun firstFrame(context: Context, path: String, maxPx: Int = 300): Bitmap? = runCatching {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.assets, path)) { decoder, info, _ ->
            val scale = maxPx.toFloat() / maxOf(info.size.width, info.size.height)
            if (scale < 1f) decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE // widgets need a software bitmap
        }
    }.getOrNull()

    /** Animated drawable for the app (AnimatedImageDrawable for animated WebP). */
    fun animated(context: Context, path: String): Drawable? = runCatching {
        ImageDecoder.decodeDrawable(ImageDecoder.createSource(context.assets, path))
    }.getOrNull()
}
