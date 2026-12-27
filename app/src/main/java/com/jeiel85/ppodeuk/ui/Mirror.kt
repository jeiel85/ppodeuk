package com.jeiel85.ppodeuk.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.jeiel85.ppodeuk.R
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.random.Random

/** The picture of the mirror (tools/art.py), how high it is for its width, and where the glass lies in it. Everything on the glass is measured in the picture's own points, from the glass's top left corner. */
private const val WIDE = 904f
internal const val MIRROR = 564f / WIDE
private val GLASS = Rect(24f, 26f, 880f, 530f)
/** The steam is kept in square patches this large. */
private const val PATCH = 8f
private val ACROSS = (GLASS.width / PATCH).toInt() + 1
private val DOWN = (GLASS.height / PATCH).toInt() + 1

/** One stroke of the cloth in the name: how wide it wipes, and the bow it is drawn along (from, past, to). `before` is how far the cloth has gone when it begins. */
private class Wipe(val wide: Float, x0: Int, y0: Int, x1: Int, y1: Int, x2: Int, y2: Int) {
    private val from = Offset(x0.toFloat(), y0.toFloat()); private val past = Offset(x1.toFloat(), y1.toFloat()); private val to = Offset(x2.toFloat(), y2.toFloat())
    fun at(t: Float) = from * ((1 - t) * (1 - t)) + past * (2 * t * (1 - t)) + to * (t * t)
    val points = List(33) { at(it / 32f) }
    val length = points.zipWithNext { a, b -> hypot(b.x - a.x, b.y - a.y) }.sum()
    var before = 0f
    val whole by lazy { Path().apply { moveTo(from.x, from.y); quadraticTo(past.x, past.y, to.x, to.y) } }
}
/** The name, 뽀득, as it is wiped: stroke after stroke, in the order they are written. */
private val NAME = listOf(
    Wipe(48f, 88, 70, 82, 156, 90, 236), Wipe(48f, 190, 66, 194, 146, 188, 234), Wipe(44f, 92, 152, 140, 146, 186, 153), Wipe(48f, 90, 236, 140, 243, 188, 234),
    Wipe(48f, 274, 68, 268, 152, 275, 235), Wipe(48f, 376, 64, 381, 146, 375, 232), Wipe(44f, 278, 150, 326, 144, 372, 151), Wipe(48f, 275, 235, 326, 242, 375, 232),
    Wipe(54f, 233, 306, 231, 340, 234, 384), Wipe(58f, 58, 398, 230, 385, 408, 396),
    Wipe(52f, 772, 72, 630, 64, 496, 74), Wipe(52f, 496, 74, 486, 136, 496, 194), Wipe(52f, 496, 194, 640, 204, 784, 190),
    Wipe(54f, 452, 282, 630, 271, 812, 279), Wipe(52f, 494, 362, 640, 353, 768, 360), Wipe(52f, 768, 360, 777, 402, 768, 444),
).also { var far = 0f; for (w in it) { w.before = far; far += w.length } }
private val WHOLE = NAME.last().let { it.before + it.length }

/** A bead of water at the edge of a stroke. */
private class Bead(val at: Offset, val size: Float)
private val BEADS by lazy {
    val random = Random(5)
    buildList {
        for (w in NAME) {
            val steps = (w.length / 34).toInt()
            for (k in 0..steps) for (side in listOf(-1f, 1f)) {
                val t = ((k + random.nextFloat() * .8f) / (steps + 1)).coerceIn(0f, .999f); val size = 2.4f + random.nextFloat() * random.nextFloat() * 5.5f; val out = w.wide / 2 + 2f + random.nextFloat() * 7f; val skip = random.nextFloat() < .3f
                val a = w.at(t); val b = w.at(t + .001f); val far = hypot(b.x - a.x, b.y - a.y).coerceAtLeast(1e-4f)
                val at = a + Offset(-(b.y - a.y) / far, (b.x - a.x) / far) * (out * side)
                val free = NAME.all { o -> o === w || o.points.all { hypot(it.x - at.x, it.y - at.y) > o.wide / 2 + size } }
                if (!skip && free && at.x in 16f..GLASS.width - 16 && at.y in 16f..GLASS.height - 16) add(Bead(at, size))
            }
        }
    }
}
/** A drop that runs down the glass from the edge of a letter: from where to how far, when after the name is wiped, and how long it takes. */
private class Run(val x: Float, val from: Float, val to: Float, val after: Float, val takes: Float)
private val RUNS = listOf(Run(142f, 430f, 512f, .4f, 7f), Run(768f, 472f, 512f, 2.2f, 5f), Run(588f, 392f, 512f, 4f, 9f))
/** How long until the drops run again. */
private const val AGAIN = 21f

/**
 * The steam on the mirror: how much of the name is wiped into it, and what a finger has wiped since. The name stays; everywhere else the steam comes back within a few seconds.
 * `wiped` is for a mirror that has its name from the beginning.
 */
internal class Steam(wiped: Boolean) {
    /** How far the cloth has gone along the strokes of the name. */
    var gone = if (wiped) WHOLE else 0f
    val written get() = gone >= WHOLE
    /** Seconds: before the cloth begins, and since the name is written. */
    var waited = 0f
    var since = if (wiped) 5.2f else 0f
    var finger: Offset? = null
    private val clear = FloatArray(ACROSS * DOWN)
    private val dots = IntArray(ACROSS * DOWN)
    private val bitmap = Bitmap.createBitmap(ACROSS, DOWN, Bitmap.Config.ARGB_8888)
    val image: ImageBitmap = bitmap.asImageBitmap()
    /** Whether a finger has wiped anywhere that is not steamed over again. */
    var rubbed = false; private set
    /** Counted up whenever the mirror has to be drawn again. */
    var frame by mutableIntStateOf(0)

    /** The cloth under a finger, at a place on the glass. */
    fun rub(at: Offset) {
        val reach = 74f; val cx = at.x / PATCH; val cy = at.y / PATCH; val r = reach / PATCH
        for (y in (cy - r).toInt().coerceAtLeast(0)..(cy + r).toInt().coerceAtMost(DOWN - 1)) for (x in (cx - r).toInt().coerceAtLeast(0)..(cx + r).toInt().coerceAtMost(ACROSS - 1)) {
            val far = hypot(x + .5f - cx, y + .5f - cy) / r; if (far >= 1f) continue
            val k = y * ACROSS + x; clear[k] = maxOf(clear[k], (2.2f * (1 - far)).coerceAtMost(1.1f))
        }
        rubbed = true
    }
    /** Lets time go by: the steam comes back. */
    fun step(dt: Float) {
        if (!rubbed) return
        var any = false
        for (k in clear.indices) {
            if (clear[k] > 0f) { clear[k] = (clear[k] - dt / 6.5f).coerceAtLeast(0f); any = true }
            val t = (clear[k] * 1.7f).coerceIn(0f, 1f); dots[k] = (t * t * (3 - 2 * t) * 255).toInt() shl 24
        }
        bitmap.setPixels(dots, 0, ACROSS, 0, 0, ACROSS, DOWN); rubbed = any
    }
}

/**
 * The mirror over the tub, with the game's name wiped into its steam. Opened, it is steamed all over, and a cloth wipes the name; a finger can wipe the rest, and the steam comes back.
 * `live` is whether it is in front: nothing moves or sounds on it while it is not. `still` draws it as it is (as `steam` has it), for a picture and for the credits. For a screen reader it is the name, and nothing to be touched.
 */
@Composable
internal fun Mirror(wide: Dp, modifier: Modifier = Modifier, sound: Sounds? = null, live: Boolean = true, still: Boolean = false, steam: Steam = remember { Steam(still) }) {
    val picture = ImageBitmap.imageResource(R.drawable.title_mirror)
    if (!still && live) LaunchedEffect(Unit) {
        var before = withFrameNanos { it }; var heard = 0f
        while (true) {
            val now = withFrameNanos { it }; val dt = ((now - before) / 1e9f).coerceAtMost(.05f); before = now
            if (!steam.written) {
                steam.waited += dt
                if (steam.waited > .45f) {
                    val was = steam.gone; steam.gone += dt * 1750f; heard += dt
                    if (heard > .1f) { heard = 0f; sound?.rub(.12f) }
                    // (The cloth squeaks on the last stroke of each letter.)
                    if (listOf(NAME[9], NAME.last()).any { val end = it.before + it.length * .7f; was < end && steam.gone >= end }) sound?.squeak()
                }
                steam.frame++
            } else {
                steam.since += dt; val round = steam.since % AGAIN
                if (steam.rubbed || steam.finger != null || RUNS.any { round in it.after..it.after + it.takes + 3f }) { steam.step(dt); steam.frame++ }
            }
        }
    }
    Box(
        modifier.width(wide).aspectRatio(1 / MIRROR).clearAndSetSemantics { contentDescription = "뽀득"; heading() }
            .then(if (still) Modifier else Modifier.pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(); val scale = WIDE / size.width; var at = down.position * scale - GLASS.topLeft; var heard = 0L
                    steam.finger = at; steam.rub(at); steam.frame++
                    try {
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val to = change.position * scale - GLASS.topLeft; val steps = (hypot(to.x - at.x, to.y - at.y) / 20f).toInt() + 1
                            for (k in 1..steps) steam.rub(at + (to - at) * (k / steps.toFloat()))
                            if (change.uptimeMillis - heard > 100 && to != at) { heard = change.uptimeMillis; sound?.rub(.3f) }
                            at = to; steam.finger = at; steam.frame++; change.consume()
                        }
                    } finally { steam.finger = null; steam.frame++ }
                }
            }),
    ) {
        val kept = remember { Kept() }
        Canvas(Modifier.fillMaxSize()) { if (steam.frame >= 0) mirror(picture, steam, kept) }
    }
}

/**
 * What stands on the glass for good, as pictures: the clear glass, and the name wiped into the steam. Its broad strokes are drawn once and not anew for every drop that runs: that is much work, whichever part of the phone does it
 * (and it brought the emulator down after half a minute). `shown` is the name as far as the cloth has come: wherever it goes, it lays the finished picture bare.
 */
private class Kept {
    lateinit var clear: ImageBitmap; private set
    lateinit var name: ImageBitmap; private set
    private var shown: Bitmap? = null; private var brush: android.graphics.Paint? = null; private var upTo = 0f; private var side = 0
    /** Makes them for a mirror on which a point of its picture is `s` large (not at all if they are that already). */
    fun make(s: Float) {
        val wide = (GLASS.width * s).roundToInt().coerceAtLeast(1); if (wide == side) return
        side = wide; val high = (GLASS.height * s).roundToInt().coerceAtLeast(1); val size = Size(wide.toFloat(), high.toFloat()); val scope = CanvasDrawScope(); val one = Density(1f)
        clear = ImageBitmap(wide, high).also { scope.draw(one, LayoutDirection.Ltr, Canvas(it), size) { scale(s, s, Offset.Zero) { clearGlass() } } }
        name = ImageBitmap(wide, high).also { scope.draw(one, LayoutDirection.Ltr, Canvas(it), size) { scale(s, s, Offset.Zero) { named() } } }
        // (What was shown was of another size: with the screen turned while the name is being written, it is laid bare anew.)
        shown = null; brush = null; upTo = 0f
    }
    /** The name as the cloth has wiped it, having gone so far along its strokes. */
    fun name(gone: Float): ImageBitmap {
        if (gone >= WHOLE) { shown = null; brush = null; return name }
        val s = side / GLASS.width; val to = shown ?: Bitmap.createBitmap(name.width, name.height, Bitmap.Config.ARGB_8888).also { shown = it; upTo = 0f }
        val paint = brush ?: android.graphics.Paint().apply {
            isAntiAlias = true; style = android.graphics.Paint.Style.STROKE; strokeCap = android.graphics.Paint.Cap.ROUND
            shader = android.graphics.BitmapShader(name.asAndroidBitmap(), android.graphics.Shader.TileMode.CLAMP, android.graphics.Shader.TileMode.CLAMP)
        }.also { brush = it }
        val canvas = android.graphics.Canvas(to)
        for (w in NAME) {
            val from = ((upTo - w.before) / w.length).coerceIn(0f, 1f); val end = ((gone - w.before) / w.length).coerceIn(0f, 1f); if (end <= from) continue
            // (As wide as the stroke with the water it pushes aside and the beads that stay there.)
            paint.strokeWidth = (w.wide + 34) * s; val steps = ((end - from) * 24).toInt() + 1; var a = w.at(from)
            for (k in 1..steps) { val b = w.at(from + (end - from) * k / steps); canvas.drawLine(a.x * s, a.y * s, b.x * s, b.y * s, paint); a = b }
        }
        upTo = gone; return to.asImageBitmap()
    }
}

private val DEEP = Color(0xFF0B4D60)
private val LIGHTER = Color(0xFF1E7F8D)

/** The mirror, as wide as the canvas. */
private fun DrawScope.mirror(picture: ImageBitmap, steam: Steam, kept: Kept) {
    val s = size.width / WIDE; kept.make(s)
    scale(s, s, Offset.Zero) {
        // The shadow it throws on the wall.
        for (k in 0..9) drawRoundRect(Color(0xFF1C6B4A).copy(alpha = .032f), Offset(9f - k * 2, 16f + k), Size(WIDE - 18 + k * 4, 532f + k * 2), CornerRadius(92f + k))
    }
    drawImage(picture, dstSize = IntSize(size.width.toInt(), (size.width * MIRROR).toInt()), filterQuality = FilterQuality.Medium)
    scale(s, s, Offset.Zero) {
        translate(GLASS.left, GLASS.top) {
            val glass = Path().apply { addRoundRect(RoundRect(Rect(0f, 0f, GLASS.width, GLASS.height).deflate(2f), CornerRadius(74f))) }
            clipPath(glass) {
                val whole = IntSize(GLASS.width.roundToInt(), GLASS.height.roundToInt()); val round = steam.since % AGAIN
                // Where a finger has wiped there is the clear glass.
                if (steam.rubbed) drawIntoCanvas { canvas ->
                    val all = Rect(0f, 0f, GLASS.width, GLASS.height); canvas.saveLayer(all, Paint()); drawImage(kept.clear, dstSize = whole)
                    canvas.saveLayer(all, Paint().apply { blendMode = BlendMode.DstIn })
                    drawImage(steam.image, IntOffset.Zero, IntSize(ACROSS, DOWN), IntOffset.Zero, IntSize((ACROSS * PATCH).toInt(), (DOWN * PATCH).toInt()), filterQuality = FilterQuality.Medium)
                    canvas.restore(); canvas.restore()
                }
                if (steam.written) for (r in RUNS) if (round > r.after) {
                    val y = down(r, round); val left = 1 - ((round - r.after - r.takes) / 3f).coerceIn(0f, 1f)
                    drawLine(Brush.verticalGradient(listOf(TRACK.copy(alpha = .15f * left), TRACK.copy(alpha = .7f * left)), r.from, y.coerceAtLeast(r.from + 1)), Offset(r.x, r.from - 20), Offset(r.x, y), 9f, StrokeCap.Round)
                }
                if (steam.gone > 0f) drawImage(kept.name(steam.gone), dstSize = whole)
                if (steam.written) for (r in RUNS) if (round in r.after..r.after + r.takes) bead(Offset(r.x, down(r, round)), 8f)
                if (!steam.written && steam.gone > 0f) NAME.lastOrNull { it.before <= steam.gone }?.let { cloth(it.at(((steam.gone - it.before) / it.length).coerceIn(0f, 1f)), 124f, -10f, 1f) }
                steam.finger?.let { cloth(it, 124f, 8f, .96f) }
            }
        }
    }
}
/** The whole name wiped into the steam: water pushed aside by the cloth as a pale rim round every stroke, the clear glass inside, and the beads at its edges. */
private fun DrawScope.named() {
    for (w in NAME) drawPath(w.whole, Color.White.copy(alpha = .30f), style = line(w.wide + 24))
    for (w in NAME) drawPath(w.whole, Color.White.copy(alpha = .92f), style = line(w.wide + 11))
    drawIntoCanvas { canvas ->
        val all = Rect(0f, 0f, GLASS.width, GLASS.height); canvas.saveLayer(all, Paint()); clearGlass(); canvas.saveLayer(all, Paint().apply { blendMode = BlendMode.DstIn })
        for (w in NAME) drawPath(w.whole, Color.Black.copy(alpha = .55f), style = line(w.wide + 4))
        for (w in NAME) drawPath(w.whole, Color.Black, style = line(w.wide))
        canvas.restore(); canvas.restore()
    }
    for (b in BEADS) bead(b.at, b.size)
}
/** What is seen of the clear glass where a drop has run. */
private val TRACK = Color(0xFF17697A)
private fun line(wide: Float) = Stroke(wide, cap = StrokeCap.Round, join = StrokeJoin.Round)
/** How far down a running drop is: it goes in three spurts, resting between them. */
private fun down(r: Run, round: Float): Float { val t = ((round - r.after) / r.takes).coerceIn(0f, 1f) * 3; val k = t.toInt().coerceAtMost(2); val f = ((t - k) * 1.5f).coerceAtMost(1f); return r.from + (r.to - r.from) * (k + f * f * (3 - 2 * f)) / 3 }

/** What clear glass shows: the tiles of the wall across the room, deep in the glass, and the light that slants over it. */
private fun DrawScope.clearGlass() {
    val w = GLASS.width; val h = GLASS.height
    drawRect(Brush.verticalGradient(listOf(DEEP, LIGHTER), 0f, h), size = Size(w, h))
    for (k in 0..8) drawLine(Color.White.copy(alpha = .10f), Offset(k * 104f + 20, 0f), Offset(k * 104f + 20, h), 4f)
    for (k in 0..4) drawLine(Color.White.copy(alpha = .10f), Offset(0f, k * 104f + 44), Offset(w, k * 104f + 44), 4f)
    for ((at, wide, light) in GLEAMS) drawPath(Path().apply { moveTo(at, 0f); lineTo(at + wide, 0f); lineTo(at + wide - h * .62f, h); lineTo(at - h * .62f, h); close() }, Color.White.copy(alpha = light))
}
private val GLEAMS = listOf(Triple(236f, 92f, .20f), Triple(352f, 20f, .22f), Triple(640f, 116f, .18f), Triple(782f, 24f, .22f), Triple(1010f, 86f, .20f))

/** A bead of water on the glass. */
private fun DrawScope.bead(at: Offset, r: Float) {
    drawCircle(Color(0xFF3E7F92).copy(alpha = .45f), r, at + Offset(0f, r * .22f)); drawCircle(Color(0xFFE9F6FB), r, at)
    drawCircle(Color(0xFF9CC9D8).copy(alpha = .8f), r * .72f, at + Offset(r * .1f, r * .16f)); drawCircle(Color.White, r * .34f, at - Offset(r * .3f, r * .36f))
}
