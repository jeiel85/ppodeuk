package com.jeiel85.ppodeuk.ui

import android.graphics.Bitmap
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.jeiel85.ppodeuk.core.SIDE
import com.jeiel85.ppodeuk.core.Scrub
import com.jeiel85.ppodeuk.core.Thing
import kotlin.math.max
import kotlin.math.sqrt

/** The colours of a thing's screen, all taken from the wall behind it in its picture, so that the picture has no edge on the screen. */
class Look(wall: Int) {
    val ground = Color(0xFF000000.toInt() or wall)
    /** A dark colour of the wall's own hue, for words and lines. */
    val ink: Color
    /** The wall a little deeper, for what lies on it. */
    val deep: Color
    init {
        val hsv = FloatArray(3); android.graphics.Color.colorToHSV(0xFF000000.toInt() or wall, hsv)
        ink = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], (hsv[1] * 2.4f + .18f).coerceAtMost(.6f), .25f)))
        deep = Color(android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], (hsv[1] * 1.5f + .04f).coerceAtMost(.4f), hsv[2] * .9f)))
    }
}

/** How many dots of the dirt's picture a cell has each way. */
private const val FINE = 3

/**
 * The dirt as a picture laid over the thing: dust, the stains under it and the wet on top, a few dots to a cell.
 * It lies on the thing and ends where the thing ends: the cells say how much dirt there is, the thing's own picture says where its edge runs.
 * Whatever is left on a cell shows, however little: nothing has to be hunted for that cannot be seen.
 */
class Dirt(picture: ImageBitmap, thing: Thing) {
    private val side = SIDE * FINE
    private val bitmap = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
    private val dots = IntArray(side * side)
    /** Dust is not even: each dot is a little lighter or heavier than the next, always the same. */
    private val grain = FloatArray(side * side) { var h = it * 374761393 + (it / side) * 668265263; h = (h xor (h ushr 13)) * 1274126177; .84f + ((h xor (h ushr 16)) and 255) / 255f * .3f }
    /** For each dot along one side, the three cells it lies between and how much it takes of each: a soft curve from cell to cell, with no corners where cells meet. */
    private val cells = IntArray(side * 3)
    private val shares = FloatArray(side * 3)
    /** How much of each dot is the thing and not the wall behind it. */
    private val shape = FloatArray(side * side)
    val image: ImageBitmap = bitmap.asImageBitmap()

    init {
        for (p in 0 until side) {
            val g = (p + .5f) / FINE - .5f; val middle = Math.round(g).coerceIn(0, SIDE - 1); val t = g - middle
            for (k in 0..2) cells[p * 3 + k] = (middle + k - 1).coerceIn(0, SIDE - 1)
            shares[p * 3] = (.5f - t) * (.5f - t) / 2; shares[p * 3 + 1] = .75f - t * t; shares[p * 3 + 2] = (.5f + t) * (.5f + t) / 2
        }
        val seen = IntArray(side * side)
        Bitmap.createScaledBitmap(picture.asAndroidBitmap(), side, side, true).getPixels(seen, 0, side, 0, 0, side, side)
        val wall = thing.picture.ground; val own = IntArray(SIDE * SIDE); for (i in thing.own) own[i] = 255
        for (py in 0 until side) for (px in 0 until side) {
            val c = seen[py * side + px]
            val r = (c shr 16 and 255) - (wall shr 16 and 255); val g = (c shr 8 and 255) - (wall shr 8 and 255); val b = (c and 255) - (wall and 255)
            // By its colour where it differs from the wall; and well inside the thing whatever its colour, for a white cup before a pale wall.
            val coloured = ((sqrt((r * r + g * g + b * b).toFloat()) - 12f) / 20f).coerceIn(0f, 1f)
            val inside = ((soft(own, px, py) / 255f - .55f) / .3f).coerceIn(0f, 1f)
            shape[py * side + px] = if (soft(own, px, py) < 20f) 0f else max(coloured, inside)
        }
        // A cell of the thing that would show nothing of its dirt (pale, and at the edge) shows it in its middle.
        for (i in thing.own) {
            val x = i % SIDE * FINE; val y = i / SIDE * FINE; var most = 0f
            for (dy in 0 until FINE) for (dx in 0 until FINE) most = max(most, shape[(y + dy) * side + x + dx])
            if (most < .6f) shape[(y + FINE / 2) * side + x + FINE / 2] = 1f
        }
    }

    /** What the cells hold at a dot, smoothed over the cells around it. */
    private fun soft(of: IntArray, px: Int, py: Int): Float {
        var sum = 0f
        for (j in 0..2) { val row = cells[py * 3 + j] * SIDE; val wy = shares[py * 3 + j]; for (k in 0..2) sum += of[row + cells[px * 3 + k]] * wy * shares[px * 3 + k] }
        return sum
    }

    fun paint(scrub: Scrub) {
        for (py in 0 until side) for (px in 0 until side) {
            val at = py * side + px; val here = shape[at]
            if (here <= 0f) { dots[at] = 0; continue }
            var dust = 0f; var grime = 0f; var wet = 0f; var dusty = 0f; var grimy = 0f
            for (j in 0..2) {
                val row = cells[py * 3 + j] * SIDE; val wy = shares[py * 3 + j]
                for (k in 0..2) {
                    val i = row + cells[px * 3 + k]; val w = wy * shares[px * 3 + k]
                    val d = scrub.dust[i]; val g = scrub.grime[i]
                    if (d > 0) { dust += d * w; dusty += w }
                    if (g > 0) { grime += g * w; grimy += w }
                    wet += scrub.wet[i] * w
                }
            }
            var r = 0f; var g = 0f; var b = 0f; var a = 0f
            fun over(cr: Int, cg: Int, cb: Int, ca: Float) { r = cr * ca + r * (1 - ca); g = cg * ca + g * (1 - ca); b = cb * ca + b * (1 - ca); a = ca + a * (1 - ca) }
            // The first part is there as long as anything is left at all; the second thins as it is rubbed away.
            if (grimy > 0f) over(0x5A, 0x44, 0x30, ((.34f * ease(grimy) + .54f * grime / 255) * here).coerceAtMost(.9f))
            if (dusty > 0f) over(0xC6, 0xB9, 0xA3, ((.30f * ease(dusty) + .56f * dust / 255) * grain[at] * here).coerceAtMost(.94f))
            if (wet > 0f) over(0xDF, 0xF1, 0xFA, .42f * wet / 255 * here)
            dots[at] = if (a <= 0f) 0 else ((a * 255).toInt() shl 24) or ((r / a).toInt().coerceIn(0, 255) shl 16) or ((g / a).toInt().coerceIn(0, 255) shl 8) or (b / a).toInt().coerceIn(0, 255)
        }
        bitmap.setPixels(dots, 0, side, 0, 0, side, side)
    }

    private fun ease(t: Float) = t.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
}

val CLOTH_YELLOW = Color(0xFFF4D676)
val CLOTH_SHADE = Color(0xFFD9B44E)
val WATER = Color(0xFF7CC4E8)

/** The cloth under the finger: a folded square, one corner turned over. */
fun DrawScope.cloth(at: Offset, size: Float, turn: Float, alpha: Float) = rotate(turn, at) {
    val half = size / 2; val corner = CornerRadius(size * .16f)
    drawRoundRect(Color.Black.copy(alpha = .10f * alpha), Offset(at.x - half + size * .04f, at.y - half + size * .07f), Size(size, size), corner)
    drawRoundRect(CLOTH_YELLOW.copy(alpha = alpha), Offset(at.x - half, at.y - half), Size(size, size), corner)
    drawRoundRect(CLOTH_SHADE.copy(alpha = alpha * .8f), Offset(at.x - half + size * .09f, at.y - half + size * .09f), Size(size * .82f, size * .82f), CornerRadius(size * .1f), style = Stroke(size * .025f))
    val fold = Path().apply { moveTo(at.x + half, at.y + half * .2f); lineTo(at.x + half * .2f, at.y + half); lineTo(at.x + half * .86f, at.y + half * .86f); close() }
    drawPath(fold, CLOTH_SHADE.copy(alpha = alpha))
}

/** A four-pointed glint. */
fun DrawScope.glint(at: Offset, size: Float, colour: Color) {
    val thin = size * .22f
    val star = Path().apply {
        moveTo(at.x, at.y - size); quadraticTo(at.x + thin * .3f, at.y - thin * .3f, at.x + size, at.y); quadraticTo(at.x + thin * .3f, at.y + thin * .3f, at.x, at.y + size)
        quadraticTo(at.x - thin * .3f, at.y + thin * .3f, at.x - size, at.y); quadraticTo(at.x - thin * .3f, at.y - thin * .3f, at.x, at.y - size); close()
    }
    drawPath(star, colour)
}

/** The cloth as a sign on its button. */
fun DrawScope.clothSign() = cloth(Offset(size.width / 2, size.height / 2), size.minDimension * .6f, -8f, 1f)

/** The spray bottle as a sign on its button: a bottle, its head and trigger, and three drops before it. */
fun DrawScope.spraySign(ink: Color) {
    val s = size.minDimension; val left = (size.width - s) / 2; val top = (size.height - s) / 2
    fun p(x: Float, y: Float) = Offset(left + s * x, top + s * y)
    drawRoundRect(WATER, p(.34f, .46f), Size(s * .30f, s * .40f), CornerRadius(s * .07f))
    drawRoundRect(Color.White.copy(alpha = .55f), p(.39f, .52f), Size(s * .06f, s * .26f), CornerRadius(s * .03f))
    drawRoundRect(ink, p(.42f, .36f), Size(s * .14f, s * .11f), CornerRadius(s * .02f))
    drawRoundRect(ink, p(.36f, .22f), Size(s * .30f, s * .15f), CornerRadius(s * .05f))
    drawLine(ink, p(.52f, .37f), p(.62f, .47f), s * .05f, StrokeCap.Round)
    for ((x, y, r) in listOf(Triple(.24f, .22f, .028f), Triple(.17f, .32f, .024f), Triple(.20f, .12f, .02f))) drawCircle(WATER, s * r, p(x, y))
}
