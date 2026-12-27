package com.jeiel85.ppodeuk.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.jeiel85.ppodeuk.core.Scrub
import com.jeiel85.ppodeuk.core.Thing
import com.jeiel85.ppodeuk.shop.Ads
import com.jeiel85.ppodeuk.shop.Shop
import kotlin.math.hypot
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The screens of the game: the studio's mark, the title with its menu, and the thing to be cleaned. */
enum class Screen { Logo, Title, Play }

/** A little shake in the hand: a tick (a patch comes clean, a bubble bursts), and a good one (the whole thing is clean). */
enum class Shake { Tick, Good }
private fun View.shake(s: Shake) = performHapticFeedback(when (s) {
    Shake.Tick -> HapticFeedbackConstants.CLOCK_TICK
    Shake.Good -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
})

/** What the player set: sound, and the shakes in the hand. `keep` writes a setting down under its name. */
class Taste(sound: Boolean, feel: Boolean, private val keep: (String, Boolean) -> Unit) {
    var sound by mutableStateOf(sound); private set
    var feel by mutableStateOf(feel); private set
    fun sound(on: Boolean) { sound = on; keep("sound", on) }
    fun feel(on: Boolean) { feel = on; keep("feel", on) }
}

/**
 * Where the player is: the thing in hand with what is left on it, and through its number how many were cleaned before it. The title and the game share it.
 * `keep` writes both down (an empty log for a thing not touched yet). `from` is what the first thing begins with, when tools/play.py asks for it; players always begin with all of its dust.
 */
class Chores(number: Int = 1, log: String = "", private val from: String = "", private val keep: (number: Int, log: String) -> Unit = { _, _ -> }) {
    var scrub by mutableStateOf(at(number.coerceAtLeast(1), log)); private set
    val number get() = scrub.thing.number
    /** How many things were cleaned so far. */
    val cleaned get() = if (scrub.done) number else number - 1
    /** Whether anything was ever cleaned, be it a corner of the first thing: then there is something to go on with, and something to lose. */
    val begun get() = number > 1 || scrub.log != at(1, "").log
    private fun at(number: Int, log: String) = Scrub(Thing(number), log.ifEmpty { if (number == 1) from else "" })
    fun save() = keep(number, scrub.log)
    /** The thing after this one, as dusty as it was found. */
    fun next() { scrub = at(number + 1, ""); keep(number, "") }
    /** Back to the first thing, with nothing cleaned. */
    fun wipe() { scrub = at(1, ""); keep(1, "") }
}

/**
 * The whole game: the studio's mark when it is opened, then the title in the bathroom, and from there to the thing to be cleaned: foam swells out of the bubble that was touched until it covers everything, and a cloth wipes it off the next screen.
 * From the title the cleaning is begun or gone on with, or a page is opened (the shelf, how to play, the settings, the credits), which grows out of its bubble; from the game back to the title.
 * `first` is the screen to begin on (the game, when tools/play.py asks for it). `page` is for drawing the title with a page open ("shelf", "how", "settings", "credits"), `foam` for drawing it with the foam so far (see [foam]).
 * `bars` is told whether the marks of the system's bars lie on something dark. `tell`, if given, is told which screen is up: "screen title -", "screen title settings", "screen play -"; and "wiped" when the record is.
 */
@Composable
fun App(chores: Chores, sound: Sounds, taste: Taste, shop: Shop, ads: Ads, buy: () -> Unit, version: String, awake: Boolean = true, first: Screen = Screen.Logo,
        page: String = "", foam: Float = 0f, frozen: Boolean = false, bars: (Boolean) -> Unit = {}, tell: ((String) -> Unit)? = null) {
    var screen by rememberSaveable { mutableStateOf(first) }
    var open by rememberSaveable { mutableStateOf(page) }
    val view = LocalView.current; val scope = rememberCoroutineScope(); val brush = rememberFoam()
    val feel = remember(view) { { s: Shake -> if (taste.feel) view.shake(s) } }
    // How far the foam is between two screens, and where it comes from (both as [foam] has them; the place in parts of the screen).
    val swell = remember { Animatable(foam) }; var spring by remember { mutableStateOf(Offset(.4f, .55f)) }
    fun go(to: Screen, at: Offset, meanwhile: () -> Unit = {}) {
        if (swell.isRunning) return
        spring = at
        scope.launch {
            sound.puff(); swell.snapTo(.001f); swell.animateTo(1f, tween(480, easing = LinearEasing)); meanwhile(); screen = to
            val rubbing = launch { while (true) { sound.rub(.35f); delay(110) } }
            swell.animateTo(2f, tween(820, 60, LinearEasing)); rubbing.cancel(); swell.snapTo(0f)
        }
    }

    val dark = when (screen) { Screen.Logo -> true; Screen.Title -> false; Screen.Play -> Color(0xFF000000.toInt() or chores.scrub.thing.picture.ground).luminance() < .4f }
    LaunchedEffect(dark) { bars(dark) }
    if (tell != null) LaunchedEffect(screen, open) { tell("screen ${screen.name.lowercase()} ${if (screen == Screen.Title && open != "") open else "-"}") }

    Box(Modifier.fillMaxSize()) {
        if (screen == Screen.Play) Play(chores, sound, taste.sound, setSound = { taste.sound(!taste.sound) }, awake = awake, ads = ads, feel = feel, leave = { go(Screen.Title, Offset(.5f, 1.05f)) }, tell = tell)
        if (screen == Screen.Title) {
            // (Under an open page the title is not there for a screen reader: only the page is read and touched.)
            Box(if (open != "") Modifier.fillMaxSize().clearAndSetSemantics { } else Modifier.fillMaxSize()) {
                Title(chores.begun, chores.cleaned, sound, ads, awake && open == "", frozen, feel, start = { go(Screen.Play, it) { if (chores.scrub.done) chores.next() } }, show = { key, at -> spring = at; open = key })
            }
            // (The page that is going away is still drawn while it shrinks back to where its bubble was.)
            var last by remember { mutableStateOf(open) }; if (open != "") last = open
            val wide = remember { Animatable(if (open != "") 1f else 0f) }; val there by remember { derivedStateOf { wide.value > 0f } }
            LaunchedEffect(open) { if (open != "") wide.animateTo(1f, tween(380, easing = FastOutSlowInEasing)) else wide.animateTo(0f, tween(300, easing = FastOutSlowInEasing)) }
            BackHandler(open != "") { open = "" }
            if (open != "" || there) Box(
                (if (open == "") Modifier.clearAndSetSemantics { } else Modifier).fillMaxSize().drawWithContent {
                    val t = wide.value; if (t >= 1f) { drawContent(); return@drawWithContent }
                    val from = Offset(spring.x * size.width, spring.y * size.height); val far = listOf(0f, size.width).maxOf { x -> listOf(0f, size.height).maxOf { y -> hypot(x - from.x, y - from.y) } }; val r = far * t
                    clipPath(Path().apply { addOval(Rect(from, r)) }) { this@drawWithContent.drawContent() }
                    drawCircle(Color.White.copy(alpha = .9f), r, from, style = Stroke(5.dp.toPx())); drawCircle(Color(0xFF93D0FA).copy(alpha = .7f), r + 4.dp.toPx(), from, style = Stroke(3.dp.toPx()))
                },
            ) {
                val close = { open = "" }
                when (last) {
                    "shelf" -> Shelf(chores.cleaned, close)
                    "how" -> How(frozen, close)
                    "settings" -> Settings(taste, shop, chores, version, buy, wipe = { chores.wipe(); tell?.invoke("wiped") }, close)
                    else -> Credits(version, close)
                }
            }
        }
        // (While there is foam nothing behind it can be touched.)
        val covered by remember { derivedStateOf { swell.value > 0f } }
        if (covered) Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }) { foam(swell.value, Offset(spring.x * size.width, spring.y * size.height), 60.dp.toPx(), brush) }
        AnimatedVisibility(screen == Screen.Logo, enter = fadeIn(), exit = fadeOut(tween(360))) { Logo({ if (screen == Screen.Logo) screen = Screen.Title }, frozen) }
    }
}
