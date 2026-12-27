package com.jeiel85.ppodeuk.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.ppodeuk.R
import com.jeiel85.ppodeuk.shop.Ads
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

/** The dark blue-green the words of the title and its pages are written in. */
val INK = Color(0xFF0A4452)
/** The room for the band of ads at the foot. */
private val BAND = 58.dp
/** How many tiles the picture of the wall is across (and down). */
private const val TILES = 2
/** How much of the picture of the tub each of its rounded ends is: on a narrow screen they are out of sight at the sides. */
internal const val ENDS = 44f / 1112

/** Where a bubble of the menu floats: its middle, and how large it is across, in dp. */
internal class Spot(val x: Float, val y: Float, val size: Float)
/** How far a bubble floats up and down from its place, in dp. */
internal const val FLOATS = 4f
/**
 * Where the five bubbles of the menu float in a room of `w` by `h` dp: the large one to begin with first, then the shelf, how to play, the settings and the credits, loosely around it.
 * In a low room the four stand two and two at its sides. The squares around them never touch, floating included, so that each is a button of its own.
 */
internal fun bubbles(w: Float, h: Float): List<Spot> = if (h >= w * .86f) {
    val large = minOf(w * .4f, h * .34f).coerceIn(104f, 190f); val small = minOf(w * .25f, h * .2f).coerceIn(58f, 120f)
    listOf(Spot(w * .375f, h * .35f, large), Spot(w * .8f, h * .17f, small), Spot(w * .205f, h * .77f, small * .94f), Spot(w * .52f, h * .855f, small * .84f), Spot(w * .795f, h * .61f, small * .9f))
} else {
    val large = minOf(w * .33f, h * .62f).coerceIn(88f, 190f); val small = minOf(w * .235f, h * .38f).coerceIn(56f, 120f)
    listOf(Spot(w * .5f, h * .5f, large), Spot(w * .17f, h * .27f, small), Spot(w * .15f, h * .76f, small * .94f), Spot(w * .845f, h * .24f, small * .86f), Spot(w * .835f, h * .73f, small * .92f))
}

/** One bubble of the menu: its name, as it stands on it, and what is written small under it. */
private class Way(val name: String, val lines: String, val note: String = "", val go: (Offset) -> Unit)

/** The tiled wall as something to paint with, a tile so many points across, its joints crossing at `at`. */
internal fun wall(picture: ImageBitmap, tile: Float, at: Offset): Brush = object : ShaderBrush() {
    override fun createShader(size: Size): Shader = ImageShader(picture, TileMode.Repeated, TileMode.Repeated).also { shader ->
        val s = tile * TILES / picture.width; shader.setLocalMatrix(android.graphics.Matrix().apply { setScale(s, s); postTranslate(at.x, at.y) })
    }
}

/**
 * The title: a steamed mirror on a tiled wall, into which a cloth wipes the game's name, and a tub of foam under it. The menu is soap bubbles that float between the two; one that is touched bursts, and what it leads to comes.
 * `begun` is whether there is something to go on with, `cleaned` how many things were cleaned. `live` is whether it is in front (nothing moves while it is not, or while a page is open over it). `start` and `show` are given where the bubble was, in parts of the screen.
 */
@Composable
fun Title(begun: Boolean, cleaned: Int, sound: Sounds, ads: Ads, live: Boolean, frozen: Boolean = false, feel: (Shake) -> Unit = {}, start: (Offset) -> Unit, show: (String, Offset) -> Unit) {
    val ways = listOf(
        if (begun) Way("이어 하기", "이어\n하기") { start(it) } else Way("게임 시작", "게임\n시작") { start(it) },
        Way("닦은 물건", "닦은\n물건", if (cleaned > 0) "${cleaned}개" else "") { show("shelf", it) },
        Way("놀이 방법", "놀이\n방법") { show("how", it) }, Way("설정", "설정") { show("settings", it) }, Way("만든 이들", "만든\n이들") { show("credits", it) },
    )
    val tiles = ImageBitmap.imageResource(R.drawable.title_wall); val tub = ImageBitmap.imageResource(R.drawable.title_tub)
    // Seconds that went by while the title was in front: everything that floats goes by it.
    var clock by remember { mutableFloatStateOf(0f) }
    if (live && !frozen) LaunchedEffect(Unit) { var before = withFrameNanos { it }; while (true) { val now = withFrameNanos { it }; clock += ((now - before) / 1e9f).coerceAtMost(.05f); before = now } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val px = LocalDensity.current; val w = maxWidth; val h = maxHeight; val wide = w > h
        val top = with(px) { WindowInsets.safeDrawing.getTop(this).toDp() }; val foot = h - with(px) { WindowInsets.safeDrawing.getBottom(this).toDp() } - (if (ads.on) BAND else 0.dp)
        val left = with(px) { WindowInsets.safeDrawing.getLeft(this, LayoutDirection.Ltr).toDp() }; val right = w - with(px) { WindowInsets.safeDrawing.getRight(this, LayoutDirection.Ltr).toDp() }
        // The mirror hangs at the top, or at the left on a wide screen; the tub stands under it.
        val mirror = if (wide) minOf((right - left) * .47f, (foot - top - 24.dp) * .86f / MIRROR, 560.dp) else minOf(w * .93f, h * .345f / MIRROR, 520.dp)
        val mx = if (wide) left + 14.dp else (w - mirror) / 2; val my = if (wide) maxOf(top + 10.dp, (foot - mirror * MIRROR) * .3f) else top + minOf(16.dp, h * .017f)
        val bath = if (wide) mx + mirror - left else w / (1 - 2 * ENDS); val bx = if (wide) left + 2.dp else -bath * ENDS
        val rim = if (wide) minOf(maxOf(my + mirror * MIRROR - 12.dp, foot - bath * .2f), foot - 30.dp) else foot - minOf(w * .185f, h * .09f)

        val tile = if (wide) h / 6 else w / (if (w < 500.dp) 7.6f else 9f)
        Canvas(Modifier.fillMaxSize()) {
            drawRect(wall(tiles, tile.toPx(), Offset((mx + mirror / 2).toPx(), (my + mirror * MIRROR).toPx() + tile.toPx() * .4f)))
            val high = bath.toPx() * tub.height / tub.width; val y = rim.toPx(); val x = bx.toPx()
            drawImage(tub, dstOffset = IntOffset(x.toInt(), y.toInt()), dstSize = IntSize(bath.toPx().toInt(), high.toInt()), filterQuality = FilterQuality.Medium)
            // (What the tub stands on is never seen: it goes on down behind the band of ads and the system's bar.)
            if (y + high < size.height) drawRect(Color(0xFFE0E3E6), Offset(x + 2, y + high - 1), Size(bath.toPx() - 4, size.height - y - high + 1))
        }
        // Small bubbles come off the foam now and then and burst on their way up.
        Canvas(Modifier.fillMaxSize()) { rising(if (frozen) 4.6f else clock, bx.toPx(), bath.toPx(), rim.toPx(), (rim - my).toPx()) }
        Mirror(mirror, Modifier.offset(mx, my), sound, live, frozen)

        val x0 = if (wide) mx + mirror + 6.dp else maxOf(0.dp, (w - 560.dp) / 2); val x1 = if (wide) right else w - x0; val y0 = if (wide) top + 4.dp else my + mirror * MIRROR + 6.dp; val y1 = if (wide) foot - 4.dp else rim + 12.dp
        val spots = remember(x1 - x0, y1 - y0) { bubbles((x1 - x0).value, (y1 - y0).value) }
        val scope = rememberCoroutineScope(); val bursts = remember { List(ways.size) { Animatable(0f) } }; val grown = remember { List(ways.size) { Animatable(1f) } }; var busy by remember { mutableStateOf(false) }
        // Back from a page, the bubble that burst for it has grown again.
        LaunchedEffect(live) { if (live) { busy = false; for (k in ways.indices) if (bursts[k].value > 0f) launch { grown[k].snapTo(0f); bursts[k].snapTo(0f); grown[k].animateTo(1f, spring(.55f, 260f)) } } }
        for ((k, way) in ways.withIndex()) {
            val spot = spots[k]; val at = Offset((x0 + spot.x.dp) / w, (y0 + spot.y.dp) / h)
            Bubble(way, spot, k, x0, y0, { if (frozen) 1.3f + k else clock }, { bursts[k].value }, { grown[k].value }) {
                if (!busy) {
                    busy = true; feel(Shake.Tick); sound.pop()
                    scope.launch { if (k == 0) { way.go(at); bursts[k].animateTo(1f, tween(200)) } else { bursts[k].animateTo(1f, tween(240, easing = FastOutLinearInEasing)); way.go(at) } }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).safeDrawingPadding()) { ads.Banner(Modifier) }
    }
}

/** A bubble with its words. It floats around its place in its own time, and bursts into a ring of droplets (`burst`, from 0 to 1). For a screen reader it is a button with the words' name. */
@Composable
private fun Bubble(way: Way, spot: Spot, k: Int, x0: Dp, y0: Dp, clock: () -> Float, burst: () -> Float, grown: () -> Float, touched: () -> Unit) {
    val size = spot.size.dp; val touch = remember { MutableInteractionSource() }; val pressed by touch.collectIsPressedAsState(); val large = k == 0
    Box(
        Modifier.offset(x0 + spot.x.dp - size / 2, y0 + spot.y.dp - size / 2).size(size).graphicsLayer {
            val t = clock(); translationY = sin(t * (.62f + k * .09f) + k * 1.9f) * FLOATS.dp.toPx(); translationX = cos(t * (.43f + k * .07f) + k * 2.3f) * FLOATS.dp.toPx() / 2
        }.clickable(touch, null, role = Role.Button, onClick = touched).semantics { contentDescription = way.name; if (way.note != "") stateDescription = way.note },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val t = burst(); if (t <= 0f || t >= 1f) return@Canvas
            val r = this.size.width / 2
            for (n in 0 until 14) { val a = n * 6.2832f / 14 + k; val far = r * (.96f + t * (.28f + .1f * (n % 3))); drawCircle(WATER.copy(alpha = 1 - t), r * (.075f - .02f * (n % 3)) * (1 - t * .5f), center + Offset(cos(a), sin(a)) * far); drawCircle(Color.White.copy(alpha = 1 - t), r * .025f, center + Offset(cos(a), sin(a)) * far) }
        }
        Box(Modifier.fillMaxSize().graphicsLayer { val t = burst(); val g = grown(); alpha = (1 - t * 1.7f).coerceIn(0f, 1f); scaleX = (if (pressed) .96f else 1f) * g * (1 + t * .16f); scaleY = scaleX }, contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) { bubble(center, this.size.width / 2) }
            // (No larger than the bubble has room for, however large the letters of the system are set.)
            val letters = with(LocalDensity.current) { minOf((if (large) 27.sp else 17.sp).toDp() * maxOf(1f, spot.size / (if (large) 158f else 98f)), size * (if (large) .23f else if (way.note != "") .215f else .245f)).toSp() }
            Column(Modifier.clearAndSetSemantics { }, horizontalAlignment = Alignment.CenterHorizontally) {
                Text(way.lines, fontSize = letters, lineHeight = letters * 1.16f, fontWeight = if (large) FontWeight.Black else FontWeight.Bold, color = INK, textAlign = TextAlign.Center)
                if (way.note != "") Text(way.note, fontSize = letters * .82f, lineHeight = letters, fontWeight = FontWeight.SemiBold, color = Color(0xFF1D6E7D), maxLines = 1)
            }
        }
    }
}

/** Small bubbles on their way up from the foam: each comes off the tub in its own time, sways, and is gone before it reaches the mirror. */
private fun DrawScope.rising(clock: Float, left: Float, wide: Float, rim: Float, room: Float) {
    for (k in 0 until 6) {
        val round = 9f + k * 1.7f; val t = ((clock + k * 3.1f) % round) / (round * .62f); if (t >= 1f) continue
        val r = (5f + k * 37 % 8).dp.toPx(); val x = left + wide * (.24f + .52f * ((k * 5 % 6) / 5f)) + sin(clock * 1.1f + k) * 7.dp.toPx(); val y = rim + 24.dp.toPx() - t * room * (.42f + .08f * (k % 3))
        val out = ((1 - t) / .06f).coerceAtMost(1f)
        if (out >= 1f) bubble(Offset(x, y), r * (.6f + .4f * (t * 6).coerceAtMost(1f)), .3f) else drawCircle(Color.White.copy(alpha = out), r * (1.5f - .5f * out), Offset(x, y), style = Stroke(1.2.dp.toPx()))
    }
}
