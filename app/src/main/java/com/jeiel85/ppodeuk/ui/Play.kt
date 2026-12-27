package com.jeiel85.ppodeuk.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.ppodeuk.core.CLOTH
import com.jeiel85.ppodeuk.core.SIDE
import com.jeiel85.ppodeuk.core.SPRAY
import com.jeiel85.ppodeuk.core.STAINS_FROM
import com.jeiel85.ppodeuk.core.Scrub
import com.jeiel85.ppodeuk.shop.Ads
import com.jeiel85.ppodeuk.shop.NoAds
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** A glint or a drop in the air: where it is (in cells), where it drifts, how long it has left of how long it lasts, and how large it is (in cells). */
private class Speck(var at: Offset, val drift: Offset, var life: Float, val span: Float, val size: Float)

/**
 * The game: the thing in hand, large, with the cloth and the spray under it. Stopped, by its button or by back, it shows what can be done then; the shelf can be looked at from here too, and the thing in hand waits under it.
 * `awake` is whether it is in front: while it is not, nothing is wiped (a stroke under way ends, and is written down). `ads` is told when a thing is clean and asked before the next one comes.
 * `feel` gives a little shake in the hand; `leave` goes back to the title. `open` is what is up to begin with ("pause", "rules", "shelf" or nothing), `held` the tool to begin with: only the previews ask for these.
 * `tell`, if given, is told "held", "resumed", "again" and "leave".
 */
@Composable
internal fun Play(
    chores: Chores, sound: Sounds, soundOn: Boolean, setSound: () -> Unit, awake: Boolean = true, ads: Ads = NoAds, feel: (Shake) -> Unit = {}, leave: () -> Unit = {}, open: String = "", held: Int = 0, tell: ((String) -> Unit)? = null,
) {
    val scrub = chores.scrub; val look = remember(scrub.thing.index) { Look(scrub.thing.picture.ground) }
    var sheet by rememberSaveable { mutableStateOf(open) }
    // The tool in hand is kept while the game is stopped, and is the cloth again for the next thing.
    var tool by rememberSaveable(chores.number) { mutableIntStateOf(held) }
    fun hold() { sheet = "pause"; tell?.invoke("held") }
    fun resume() { sheet = ""; tell?.invoke("resumed") }
    // (A thing that is clean is left as one game is left for the next: an ad may come then.)
    fun away() { val go = { tell?.invoke("leave"); leave() }; if (scrub.done) ads.between(go) else go() }
    BackHandler { when { sheet == "rules" -> sheet = "pause"; sheet == "pause" -> resume(); sheet == "shelf" -> sheet = ""; scrub.done -> away(); else -> hold() } }

    Box(Modifier.fillMaxSize().background(look.ground)) {
        // (Under a panel or the shelf the thing is not there for a screen reader, nor to be touched.)
        Box(if (sheet != "") Modifier.fillMaxSize().clearAndSetSemantics { } else Modifier.fillMaxSize()) {
            key(scrub) {
                Bench(scrub, look, sound, tool, { tool = it }, awake && sheet == "", feel, save = { chores.save() }, clean = { ads.finished() }, stop = { hold() }, shelf = { sheet = "shelf" }, leave = { away() }) {
                    ads.between { tell?.invoke("again"); chores.next() }
                }
            }
        }
        when (sheet) {
            "pause" -> Panel("잠깐 멈춤", look.ink, { resume() }) {
                Wide("계속하기", true) { resume() }
                Spacer(Modifier.height(8.dp)); Wide("놀이 방법", false) { sheet = "rules" }
                Row(
                    Modifier.padding(top = 6.dp).width(232.dp).heightIn(min = 52.dp).clip(CircleShape).toggleable(soundOn, role = Role.Switch) { setSound() }.padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
                ) { Text("소리", fontSize = 16.sp, color = INK); Switch(soundOn, null) }
                TextButton({ away() }, Modifier.padding(top = 2.dp).heightIn(min = 48.dp)) { Text("처음 화면으로", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = INK) }
            }
            "rules" -> Panel("놀이 방법", look.ink, { sheet = "pause" }) { Rules(); TextButton({ sheet = "pause" }, Modifier.padding(top = 4.dp).heightIn(min = 48.dp)) { Text("닫기", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = INK) } }
            "shelf" -> Shelf(chores.cleaned) { sheet = "" }
        }
    }
}

/** The thing and the tools it is cleaned with. `on` is whether it can be touched now. */
@Composable
private fun Bench(
    scrub: Scrub, look: Look, sound: Sounds, tool: Int, pick: (Int) -> Unit, on: Boolean, feel: (Shake) -> Unit, save: () -> Unit, clean: () -> Unit, stop: () -> Unit, shelf: () -> Unit, leave: () -> Unit, next: () -> Unit,
) {
    val thing = scrub.thing
    val picture = ImageBitmap.imageResource(ART[thing.index])
    val dirt = remember { Dirt(picture, thing).also { it.paint(scrub) } }
    // What the screen says of the thing changes when a stroke ends, not at every touch of the cloth.
    var told by remember { mutableIntStateOf(scrub.percent) }
    var finished by remember { mutableStateOf(scrub.done) }
    // Where most is left, shown once little is: the last specks are pointed at, not hunted for.
    var last by remember { mutableStateOf(if (scrub.done) null else few(scrub)) }
    // The picture is drawn again whenever this changes: when the dirt has been painted anew, and while anything moves.
    var frame by remember { mutableIntStateOf(0) }
    val glints = remember { ArrayList<Speck>() }
    val drops = remember { ArrayList<Speck>() }
    val state = remember { object { var stale = false; var held: Offset? = null; var turn = 0f; var rubbed = 0L; var squeaked = 0L; var puffed = 0L; var shine = if (scrub.done) 0f else -1f; var nudge = 0f; var clock = 0f } }
    var nudged by remember { mutableStateOf(false) }

    fun came(cells: List<Int>) {
        for (cell in cells) if (cell % 3 == 0) glints += Speck(Offset(cell % SIDE + .5f, cell / SIDE + .5f), Offset(0f, -.6f), .55f, .55f, .5f + Random.nextFloat() * .5f)
        val now = System.nanoTime()
        if (cells.size >= 3 && now - state.squeaked > 140_000_000) { state.squeaked = now; sound.squeak(); feel(Shake.Tick) }
    }
    fun settle() {
        told = scrub.percent; save(); last = if (scrub.done) null else few(scrub)
        if (scrub.done && !finished) { finished = true; state.shine = 0f; sound.bell(); feel(Shake.Good); clean() }
    }
    // (The hand's gesture lives on while the tools are changed: it must ask which one is held now, not which one was held when it began.)
    val using by rememberUpdatedState(tool); val ready by rememberUpdatedState(on)
    /** One touch of the tool in hand, at a place given in cells. */
    fun touch(x: Float, y: Float, speed: Float) {
        val now = System.nanoTime()
        if (using == 0) {
            came(scrub.rub(x, y))
            if (scrub.dry) { state.nudge = 1.4f; nudged = true }
            if (now - state.rubbed > 95_000_000) { state.rubbed = now; sound.rub(speed) }
        } else {
            scrub.spray(x, y)
            repeat(7) { val a = Random.nextFloat() * 6.283f; val far = Random.nextFloat() * SPRAY * .8f; drops += Speck(Offset(x, y), Offset(kotlin.math.cos(a) * far * 2.2f, sin(a) * far * 2.2f), .45f, .45f, .25f + Random.nextFloat() * .3f) }
            if (now - state.puffed > 130_000_000) { state.puffed = now; sound.puff() }
        }
        state.stale = true
    }
    fun help() {
        if (finished) return
        val cells = scrub.help(); if (cells.isEmpty()) return
        came(cells); sound.tok(.2f); state.stale = true; settle()
    }

    LaunchedEffect(Unit) {
        var before = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }; val dt = ((now - before) / 1e9f).coerceAtMost(.05f); before = now; state.clock += dt
            var moving = state.held != null || last != null
            if (state.stale) { dirt.paint(scrub); state.stale = false; moving = true }
            for (list in listOf(glints, drops)) { val each = list.iterator(); while (each.hasNext()) { val s = each.next(); s.life -= dt; s.at += s.drift * dt; if (s.life <= 0f) each.remove() }; if (list.isNotEmpty()) moving = true }
            if (state.nudge > 0f) { state.nudge -= dt; moving = true; if (state.nudge <= 0f) nudged = false }
            // A clean thing glints all over for a moment.
            if (state.shine in 0f..1.8f) {
                state.shine += dt; moving = true
                if (Random.nextFloat() < dt * 22) thing.own[Random.nextInt(thing.cells)].let { glints += Speck(Offset(it % SIDE + .5f, it / SIDE + .5f), Offset.Zero, .7f, .7f, .9f + Random.nextFloat() * .9f) }
            }
            if (moving) frame++
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val px = LocalDensity.current.density
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        val wide = w > h && w >= 500 * px
        var head by remember { mutableIntStateOf(0) }
        var foot by remember { mutableIntStateOf(0) }
        // The picture is a square: as large as fits between the bar above and the tray below, or beside them on a wide screen.
        val side = if (wide) min(h, w * .62f) else min(w, max(h - head - foot, 0f))
        val left = if (wide) 0f else (w - side) / 2
        val top = if (wide) (h - side) / 2 else head + max(h - head - foot - side, 0f) / 2
        val cell = side / SIDE
        val current by rememberUpdatedState(Triple(side, finished, tool))
        val says = "${thing.name}, ${told}% 닦음"

        if (side > 0f) Box(
            Modifier.absoluteOffset((left / px).dp, (top / px).dp).size((side / px).dp)
                .semantics { contentDescription = says; onClick("한 군데 닦아 주기") { help(); true } }
                // A stroke that starts at the screen's edge is the cloth's, not the system's way back, for as tall a band as the system allows (200 dp), around the middle.
                .systemGestureExclusion { Rect(0f, it.size.height / 2f - 100 * px, it.size.width.toFloat(), it.size.height / 2f + 100 * px) }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (current.second || !ready) return@awaitEachGesture
                        val scale = SIDE / current.first; var at = down.position; var carry = 0f
                        state.held = at; touch(at.x * scale, at.y * scale, 0f)
                        try {
                            while (!scrub.done && ready) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                val to = change.position; val far = hypot(to.x - at.x, to.y - at.y) * scale
                                if (far > 0f) {
                                    // A touch for every half cell the cloth moves (the spray puffs less often), however fast or slow the hand.
                                    val step = if (current.third == 0) .5f else 1.6f; var along = step - carry
                                    val speed = (far / max(change.uptimeMillis - change.previousUptimeMillis, 1L).toFloat() * 4f).coerceIn(0f, 1f)
                                    while (along <= far) { val t = along / far; touch((at.x + (to.x - at.x) * t) * scale, (at.y + (to.y - at.y) * t) * scale, speed); along += step }
                                    carry = far - (along - step)
                                    state.turn = Math.toDegrees(atan2(to.y - at.y, to.x - at.x).toDouble()).toFloat(); at = to; state.held = to
                                }
                                // (Where the finger is lifted counts too: a slow phone may tell of the last stretch of a quick stroke only then.)
                                if (!change.pressed) break
                                change.consume()
                            }
                        } finally { state.held = null; frame++; settle() }  // drawn once more without the cloth, also when nothing else moves
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                if (frame < 0) return@Canvas
                val whole = IntSize(size.width.toInt(), size.height.toInt())
                drawImage(picture, dstSize = whole)
                drawImage(dirt.image, dstSize = whole)
                // Soap where a cell is wet: a bubble on some of them, always the same ones.
                for (i in thing.own) if (scrub.wet[i] > 60 && (i * 7 + i / SIDE * 3) % 4 == 0) {
                    val k = (i * 2654435761L).toInt(); val jx = ((k ushr 8) and 255) / 255f - .5f; val jy = ((k ushr 16) and 255) / 255f - .5f
                    drawCircle(Color.White.copy(alpha = .5f * scrub.wet[i] / 255f), cell * (.22f + ((k ushr 24) and 3) * .06f), Offset((i % SIDE + .5f + jx * .8f) * cell, (i / SIDE + .5f + jy * .8f) * cell))
                }
                last?.let { at ->
                    val beat = (state.clock * 1.1f) % 1f; val middle = Offset((at % SIDE + .5f) * cell, (at / SIDE + .5f) * cell)
                    drawCircle(look.ink.copy(alpha = .55f * (1 - beat)), cell * (CLOTH * .6f + beat * CLOTH), middle, style = Stroke(2.5f * px))
                }
                for (s in drops) drawCircle(WATER.copy(alpha = (s.life / s.span).coerceIn(0f, 1f) * .7f), s.size * cell, s.at * cell)
                for (s in glints) { val t = (s.life / s.span).coerceIn(0f, 1f); glint(s.at * cell, s.size * cell * sin(t * 3.1416f).coerceAtLeast(.05f), Color.White.copy(alpha = .95f * t + .05f)) }
                state.held?.let { at ->
                    if (current.third == 0) cloth(at, cell * CLOTH * 1.7f, state.turn * .15f, .96f)
                    else spray(at, cell * SPRAY)
                }
            }
        }

        // Above: the thing's name and how far along it is; the shelf, and the button that stops the game.
        Row(
            Modifier.align(if (wide) Alignment.TopEnd else Alignment.TopStart).fillMaxWidth(if (wide) 1 - side / w else 1f).heightIn(min = 64.dp).onSizeChanged { head = it.height }.padding(start = 20.dp, end = 8.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(thing.name, color = look.ink, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(96.dp).height(6.dp).clip(CircleShape).background(look.ink.copy(alpha = .14f))) { Box(Modifier.fillMaxHeight().fillMaxWidth(told / 100f).background(look.ink)) }
                    Text(if (finished) "다 닦음" else "$told%", Modifier.padding(start = 10.dp), color = look.ink, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1)
                }
            }
            Tool(Icons.Outlined.GridView, "닦은 물건 보기", look.ink, shelf)
            Tool(Icons.Outlined.Pause, "잠깐 멈춤", look.ink, stop)
        }

        // Below: what to clean with, and the helping hand. A clean thing has the way on, and the way back.
        Column(
            Modifier.align(if (wide) Alignment.BottomEnd else Alignment.BottomCenter).fillMaxWidth(if (wide) 1 - side / w else 1f).heightIn(min = 104.dp).onSizeChanged { foot = it.height }.padding(horizontal = 16.dp).padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,  // as tall with the tools as with the way on, so that the picture stays where it is
        ) {
            if (finished) Row(Modifier.widthIn(max = 420.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(leave, Modifier.heightIn(min = 56.dp), contentPadding = PaddingValues(horizontal = 12.dp)) { Text("처음 화면으로", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = look.ink, maxLines = 1) }
                Button(next, Modifier.weight(1f).heightIn(min = 56.dp), shape = CircleShape, colors = ButtonDefaults.buttonColors(look.ink, look.ground)) { Text("다음", fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
            }
            else {
                val words = when (thing.number) { 1 -> "문질러서 닦아요"; STAINS_FROM -> "얼룩은 분무기로 적신 뒤에 닦아요"; else -> "" }
                if (words.isNotEmpty()) Text(words, Modifier.padding(bottom = 8.dp), color = look.ink, fontSize = 14.sp, lineHeight = 19.sp)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Chip("천", tool == 0, false, look, { pick(0) }) { clothSign() }
                    if (thing.stained) Chip("분무기", tool == 1, nudged, look, { pick(1) }) { spraySign(look.ink) }
                    Tool(Icons.Outlined.Lightbulb, "한 군데 닦아 주기", look.ink) { help() }
                }
            }
        }
    }
}

/** Where most is left, once little is: a twentieth of the thing or less. */
private fun few(scrub: Scrub) = if (scrub.left <= max(12, scrub.thing.cells / 20)) scrub.hint() else null

/** A tool to hold: a round button with its sign, ringed while it is the one in hand; it beats for a moment when it is the one that is needed. */
@Composable
private fun Chip(name: String, held: Boolean, wanted: Boolean, look: Look, take: () -> Unit, sign: DrawScope.() -> Unit) =
    Box(
        Modifier.size(64.dp).clip(CircleShape).background(if (held) Color.White.copy(alpha = .85f) else look.deep.copy(alpha = .6f))
            .border(if (held || wanted) 3.dp else 0.dp, if (wanted && !held) WATER else if (held) look.ink else Color.Transparent, CircleShape)
            .selectable(held, role = Role.RadioButton, onClick = take).semantics { contentDescription = name },
    ) { Canvas(Modifier.fillMaxSize().padding(8.dp)) { sign() } }

@Composable
private fun Tool(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) =
    Box(Modifier.size(48.dp).clip(CircleShape).clickable(onClickLabel = label, role = Role.Button, onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(26.dp), tint)
    }
