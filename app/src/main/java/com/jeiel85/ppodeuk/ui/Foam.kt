package com.jeiel85.ppodeuk.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RadialGradientShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/** The foam as something to paint with: a patch of bubbles lying close together, which goes on in every direction. */
@Composable
internal fun rememberFoam(): Brush = remember { ShaderBrush(ImageShader(foamPatch(), TileMode.Repeated, TileMode.Repeated)) }

private fun foamPatch(): ImageBitmap {
    val side = 512; val picture = ImageBitmap(side, side); val canvas = Canvas(picture); val random = Random(3)
    canvas.drawRect(Rect(0f, 0f, side.toFloat(), side.toFloat()), Paint().apply { color = Color(0xFFE6F2FA) })
    val soft = Paint(); val light = Paint().apply { color = Color.White.copy(alpha = .9f) }
    // The large ones first, the small ones over them; what reaches over one side comes in at the other.
    for (k in 0 until 135) {
        val r = 86f * (1 - k / 165f) * (.6f + random.nextFloat() * .4f); val x = random.nextFloat() * side; val y = random.nextFloat() * side
        for (dx in -1..1) for (dy in -1..1) {
            val at = Offset(x + dx * side, y + dy * side); if (at.x < -r || at.y < -r || at.x > side + r || at.y > side + r) continue
            soft.shader = RadialGradientShader(at - Offset(r * .22f, r * .3f), r * 1.25f, SOFT, STEPS); canvas.drawCircle(at, r, soft); canvas.drawCircle(at - Offset(r * .38f, r * .44f), r * .12f, light)
        }
    }
    return picture
}
private val SOFT = listOf(Color(0xFFFFFFFF), Color(0xFFF7FBFF), Color(0xFFE3F0FA), Color(0xFFC9DFF0)); private val STEPS = listOf(0f, .55f, .84f, 1f)
/** A bubble of the foam by itself, as they lie at its edge. */
private fun DrawScope.lump(at: Offset, r: Float) {
    drawCircle(Brush.radialGradient(0f to SOFT[0], .55f to SOFT[1], .84f to SOFT[2], 1f to SOFT[3], center = at - Offset(r * .22f, r * .3f), radius = r * 1.25f), r, at); drawCircle(Color.White.copy(alpha = .9f), r * .11f, at - Offset(r * .38f, r * .44f))
}

/**
 * The foam between two screens. From 0 to 1 it swells from `from` (where a bubble of `first` in radius was touched) until it covers everything; from 1 to 2 a cloth wipes it off again, from the top down.
 */
internal fun DrawScope.foam(t: Float, from: Offset, first: Float, brush: Brush) {
    if (t <= 0f || t >= 2f) return
    val w = size.width; val h = size.height
    if (t < 1f) {
        val far = listOf(Offset.Zero, Offset(w, 0f), Offset(0f, h), Offset(w, h)).maxOf { hypot(it.x - from.x, it.y - from.y) }
        val r = first + (far * 1.12f - first) * t * t
        // Lumps all round its edge, each swelling a little differently.
        for (k in 0 until 26) { val a = k * 6.2832f / 26; lump(from + Offset(cos(a), sin(a)) * (r * (.92f + .03f * cos(k * 1.7f))), r * (.13f + .05f * sin(k * 2.4f))) }
        drawCircle(brush, r * .93f, from)
        for (k in 0 until 18) { val a = k * 6.2832f / 18 + .2f; lump(from + Offset(cos(a), sin(a)) * (r * .84f), r * (.10f + .04f * sin(k * 3.1f))) }
        return
    }
    // Broad strokes from side to side, a little slanted, each a cloth's width under the one before.
    val rows = (h / (w * .36f)).toInt().coerceIn(3, 6); val step = h / rows; val wide = step * 1.35f
    val turns = buildList { for (k in 0 until rows) { val y = step * (k + .5f); val out = wide * .3f; if (k % 2 == 0) { add(Offset(-out, y + step * .12f)); add(Offset(w + out, y - step * .12f)) } else { add(Offset(w + out, y + step * .12f)); add(Offset(-out, y - step * .12f)) } } }
    var left = turns.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum() * (t - 1f); var tip = turns[0]
    val path = Path().apply {
        moveTo(tip.x, tip.y)
        for ((a, b) in turns.zipWithNext()) { val far = hypot(b.x - a.x, b.y - a.y); if (left <= 0f) break; tip = a + (b - a) * (left / far).coerceAtMost(1f); lineTo(tip.x, tip.y); left -= far }
    }
    drawIntoCanvas { canvas ->
        canvas.saveLayer(Rect(0f, 0f, w, h), Paint()); drawRect(brush)
        drawPath(path, Color.Black.copy(alpha = .5f), style = Stroke(wide * 1.1f, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.DstOut)
        drawPath(path, Color.Black, style = Stroke(wide, cap = StrokeCap.Round, join = StrokeJoin.Round), blendMode = BlendMode.DstOut); canvas.restore()
    }
    cloth(tip, max(wide * .8f, 96.dp.toPx()), -8f, 1f)
}

/** An edge of foam: bubbles in a row, half of each under the line `y`. */
internal fun DrawScope.foamEdge(y: Float, brush: Brush) {
    var x = -4.dp.toPx(); var k = 0
    while (x < size.width + 20.dp.toPx()) {
        val r = (9 + (k * 7 % 5) * 2.1f).dp.toPx(); val at = Offset(x + r * .8f, y - r * .25f); drawCircle(Color(0xFF1C6B4A).copy(alpha = .12f), r, at + Offset(0f, 2.dp.toPx())); lump(at, r); x += r * 1.45f; k++
    }
    drawRect(Color(0xFFF7FBFF), size = Size(size.width, y - 4.dp.toPx())); drawRect(brush, size = Size(size.width, y - 3.dp.toPx()), alpha = .75f)
}

private val FILM = listOf(Color(0xFFF7B4D6), Color(0xFFC6B2F2), Color(0xFF93D0FA), Color(0xFF9BEBD2), Color(0xFFFFF0A8), Color(0xFFF7B4D6))

/** A soap bubble: whitened inside so that words can be read on it (`full`, from 0 to 1), with a thin film of many colours for a rim and the light of a window on it. */
internal fun DrawScope.bubble(at: Offset, r: Float, full: Float = 1f) {
    drawCircle(Color(0xFF1C6B4A).copy(alpha = .09f * full), r * 1.01f, at + Offset(0f, r * .07f))
    drawCircle(Brush.radialGradient(0f to Color.White.copy(alpha = .10f + .80f * full), .6f to Color.White.copy(alpha = .08f + .72f * full), .84f to Color(0xFFEAF9FF).copy(alpha = .08f + .40f * full), .94f to Color(0xFFC4E8FF).copy(alpha = .16f + .20f * full), 1f to Color(0xFFA9D8FF).copy(alpha = .30f + .30f * full), center = at, radius = r), r, at)
    rotate(24f, at) { drawCircle(Brush.sweepGradient(FILM, at), r * .955f, at, style = Stroke(r * .075f), alpha = .82f) }
    drawCircle(Color.White.copy(alpha = .95f), r * .99f, at, style = Stroke(r * .022f)); drawCircle(Color.White.copy(alpha = .55f), r * .905f, at, style = Stroke(r * .016f))
    rotate(-40f, at) { drawOval(Color.White.copy(alpha = .96f), Offset(at.x - r * .24f, at.y - r * .85f), Size(r * .48f, r * .15f)); drawCircle(Color.White.copy(alpha = .9f), r * .045f, Offset(at.x + r * .36f, at.y - r * .72f)) }
    drawArc(Color.White.copy(alpha = .7f), 28f, 42f, false, Offset(at.x - r * .8f, at.y - r * .8f), Size(r * 1.6f, r * 1.6f), style = Stroke(r * .05f, cap = StrokeCap.Round))
}
