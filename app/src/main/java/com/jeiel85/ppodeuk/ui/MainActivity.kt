package com.jeiel85.ppodeuk.ui

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lightbulb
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import com.jeiel85.ppodeuk.core.CLOTH
import com.jeiel85.ppodeuk.core.PICTURES
import com.jeiel85.ppodeuk.core.SIDE
import com.jeiel85.ppodeuk.core.SPRAY
import com.jeiel85.ppodeuk.core.STAINS_FROM
import com.jeiel85.ppodeuk.core.Scrub
import com.jeiel85.ppodeuk.core.Thing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class MainActivity : ComponentActivity() {
    private lateinit var sound: Sound
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sound = Sound(this)
        val sp = getSharedPreferences("play", Context.MODE_PRIVATE)
        setContent {
            var number by remember { mutableIntStateOf(sp.getInt("thing", 1).coerceAtLeast(1)) }
            // What was written down belongs to one thing; Scrub takes it only if it is this one.
            val scrub = remember(number) { Scrub(Thing(number), sp.getString("log", "").orEmpty()) }
            var shelf by rememberSaveable { mutableStateOf(false) }
            // The tool in hand is kept while the shelf is looked at, and is the cloth again for the next thing.
            var tool by rememberSaveable(number) { mutableIntStateOf(0) }
            var on by remember { mutableStateOf(sp.getBoolean("sound", true)) }
            val look = remember(scrub.thing.index) { Look(scrub.thing.picture.ground) }
            sound.on = on
            LaunchedEffect(look) { (if (look.ground.luminance() < .4f) SystemBarStyle.dark(0) else SystemBarStyle.light(0, 0)).let { enableEdgeToEdge(it, it) } }
            MaterialTheme(lightColorScheme(primary = look.ink, surface = look.ground, onSurface = look.ink)) {
                Box(Modifier.fillMaxSize().background(look.ground)) {
                    if (shelf) Shelf(if (scrub.done) number else number - 1, look) { shelf = false }
                    else key(number) {
                        Play(scrub, look, sound, on, tool, { tool = it }, { on = !on; sp.edit { putBoolean("sound", on) } }, { sp.edit { putString("log", it) } }, { shelf = true }) {
                            sp.edit { putInt("thing", number + 1); putString("log", "") }; number++
                        }
                    }
                }
            }
        }
    }
    override fun onDestroy() { sound.release(); super.onDestroy() }
}

/** A glint or a drop in the air: where it is (in cells), where it drifts, how long it has left of how long it lasts, and how large it is (in cells). */
private class Speck(var at: Offset, val drift: Offset, var life: Float, val span: Float, val size: Float)

@Composable
internal fun Play(scrub: Scrub, look: Look, sound: Sounds, soundOn: Boolean, tool: Int, pick: (Int) -> Unit, setSound: () -> Unit, save: (String) -> Unit, shelf: () -> Unit, next: () -> Unit) {
    val thing = scrub.thing
    val haptic = LocalHapticFeedback.current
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
        if (cells.size >= 3 && now - state.squeaked > 140_000_000) { state.squeaked = now; sound.squeak(); haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }
    fun settle() {
        told = scrub.percent; save(scrub.log); last = if (scrub.done) null else few(scrub)
        if (scrub.done && !finished) { finished = true; state.shine = 0f; sound.bell(); haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    }
    // (The hand's gesture lives on while the tools are changed: it must ask which one is held now, not which one was held when it began.)
    val using by rememberUpdatedState(tool)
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
                        if (current.second) return@awaitEachGesture
                        val scale = SIDE / current.first; var at = down.position; var carry = 0f
                        state.held = at; touch(at.x * scale, at.y * scale, 0f)
                        try {
                            while (!scrub.done) {
                                val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) break
                                val to = change.position; val far = hypot(to.x - at.x, to.y - at.y) * scale
                                if (far > 0f) {
                                    // A touch for every half cell the cloth moves (the spray puffs less often), however fast or slow the hand.
                                    val step = if (current.third == 0) .5f else 1.6f; var along = step - carry
                                    val speed = (far / max(change.uptimeMillis - change.previousUptimeMillis, 1L).toFloat() * 4f).coerceIn(0f, 1f)
                                    while (along <= far) { val t = along / far; touch((at.x + (to.x - at.x) * t) * scale, (at.y + (to.y - at.y) * t) * scale, speed); along += step }
                                    carry = far - (along - step)
                                    state.turn = Math.toDegrees(atan2(to.y - at.y, to.x - at.x).toDouble()).toFloat(); at = to; state.held = to
                                }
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
                    else { drawCircle(WATER.copy(alpha = .16f), cell * SPRAY, at); drawCircle(WATER.copy(alpha = .7f), cell * SPRAY, at, style = Stroke(2f * px)) }
                }
            }
        }

        // Above: the thing's name and how far along it is; the sound and the shelf.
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
            Tool(if (soundOn) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff, if (soundOn) "소리 끄기" else "소리 켜기", look.ink, setSound)
            Tool(Icons.Outlined.GridView, "닦은 물건 보기", look.ink, shelf)
        }

        // Below: what to clean with, and the helping hand. A clean thing has only the way on.
        Column(
            Modifier.align(if (wide) Alignment.BottomEnd else Alignment.BottomCenter).fillMaxWidth(if (wide) 1 - side / w else 1f).heightIn(min = 104.dp).onSizeChanged { foot = it.height }.padding(horizontal = 16.dp).padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,  // as tall with the tools as with the way on, so that the picture stays where it is
        ) {
            if (finished) Button(next, Modifier.widthIn(max = 360.dp).fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.buttonColors(look.ink, look.ground)) { Text("다음", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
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

/** The things cleaned so far, each on the wall it was cleaned before. */
@Composable
internal fun Shelf(done: Int, look: Look, back: () -> Unit) {
    BackHandler(onBack = back)
    val context = LocalContext.current
    val shown = min(done, PICTURES.size)
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 8.dp, end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Tool(Icons.AutoMirrored.Filled.ArrowBack, "뒤로", look.ink, back)
            Text(if (done == 0) "아직 닦은 물건이 없어요" else "닦은 물건 ${done}개", Modifier.padding(start = 8.dp), color = look.ink, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
        }
        LazyVerticalGrid(GridCells.Adaptive(132.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(shown) { i ->
                val small by produceState<ImageBitmap?>(null, i) { value = withContext(Dispatchers.Default) { BitmapFactory.decodeResource(context.resources, ART[i], BitmapFactory.Options().apply { inSampleSize = 4 })?.asImageBitmap() } }
                Column(Modifier.clip(RoundedCornerShape(20.dp)).background(Color(0xFF000000.toInt() or PICTURES[i].ground)).semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1f)) { small?.let { Image(it, null, Modifier.fillMaxSize()) } }
                    Text(PICTURES[i].name, Modifier.padding(bottom = 10.dp), color = Look(PICTURES[i].ground).ink, fontSize = 14.sp, lineHeight = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(8.dp)) }
        }
    }
}
