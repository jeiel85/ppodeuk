package com.jeiel85.ppodeuk

import com.badlogic.gdx.ApplicationListener
import com.badlogic.gdx.Audio
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration
import com.badlogic.gdx.files.FileHandle
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.jeiel85.ppodeuk.view.Bare
import com.jeiel85.ppodeuk.view.Game
import com.jeiel85.ppodeuk.view.Host
import com.jeiel85.ppodeuk.view.Over
import com.jeiel85.ppodeuk.view.Place
import com.jeiel85.ppodeuk.view.Trade
import kotlin.random.Random

/** A phone whose ads end only some time after they were asked for, watched to the end or not, as they do on Android. */
private class Zoo(private val rng: Random, paid: Boolean, private val bare: Bare = Bare("0")) : Host by bare {
    val due = ArrayDeque<() -> Unit>()
    override val trade = object : Trade by bare.trade {
        override val free = paid
        override val ready get() = rng.nextFloat() < .9f
        override fun watch(then: (Boolean) -> Unit) { val got = rng.nextFloat() < .8f; due += { then(got) } }
        override fun between(then: () -> Unit) { if (free) then() else due += then }
    }
}

/** Presses every button there is and drags over the screen at random for so many minutes of play. Ends with an error (and what was done last) when the game breaks, asks for a sound that is not there, or leaves nothing to press. */
internal fun monkey(seed: Int, minutes: Float, save: String, wide: Int, tall: Int, config: Lwjgl3ApplicationConfiguration) {
    val rng = Random(seed); val host = Zoo(rng, seed % 4 == 0).also { if (seed % 3 != 0) it.write("save", save) }; val game = Game(host).also { it.tick = 1f / 60; it.wide = wide; it.tall = tall; it.seed = seed }
    Lwjgl3Application(object : ApplicationListener by game {
        override fun create() {
            val real = Gdx.audio; Gdx.audio = object : Audio by real { override fun newSound(file: FileHandle): Sound { check(file.exists()) { "no sound $file" }; return real.newSound(file) } }
            game.create()
        }
        override fun render() {
            val buffer = FrameBuffer(Pixmap.Format.RGBA8888, wide, tall, false); val done = ArrayDeque<String>(); val pressed = java.util.TreeMap<String, Int>(); val seen = sortedSetOf<String>(); var t = 0f; var empty = 0f; var until = -1f
            fun frames(n: Int) = repeat(n) {
                buffer.begin(); game.render(); buffer.end(); t += game.tick; seen += if (game.over == Over.NONE) "${game.place}" else "${game.place}/${game.over}"
                empty = if (game.ui.places.isEmpty()) empty + game.tick else 0f; check(empty < 9f) { "nothing to press for 9 seconds" }
            }
            fun say(s: String) { done += "%.1f ${game.place} ${game.over}: $s".format(t); if (done.size > 25) done.removeFirst() }
            fun x(f: Float) = (f * Gdx.graphics.width).toInt()
            fun y(f: Float) = (f * Gdx.graphics.height).toInt()
            val hand = Gdx.input.inputProcessor
            fun press(fx: Float, fy: Float) { hand.touchDown(x(fx), y(fy), 0, 0); frames(rng.nextInt(1, 6)); hand.touchUp(x(fx), y(fy), 0, 0); frames(rng.nextInt(1, 30)) }
            fun drag() {
                val p = if (rng.nextFloat() < .2f) 1 else 0; var ax = rng.nextFloat(); var ay = rng.nextFloat(); say("drag %.2f,%.2f".format(ax, ay)); hand.touchDown(x(ax), y(ay), p, 0); frames(1)
                repeat(rng.nextInt(1, 4)) { val bx = rng.nextFloat(); val by = rng.nextFloat(); val n = rng.nextInt(1, 20); for (k in 1..n) { hand.touchDragged(x(ax + (bx - ax) * k / n), y(ay + (by - ay) * k / n), p); frames(1) }; ax = bx; ay = by }
                if (rng.nextFloat() < .05f) hand.touchCancelled(x(ax), y(ay), p, 0) else hand.touchUp(x(ax), y(ay), p, 0); frames(rng.nextInt(1, 40))
            }
            try {
                while (t < minutes * 60) {
                    // (While an ad is shown the game is stopped; its answer comes when it goes on.)
                    if (host.due.isNotEmpty() && until < 0f) until = t + if (rng.nextFloat() < .1f) 8f else rng.nextFloat()
                    if (host.due.isNotEmpty() && t >= until) { until = -1f; say("ad"); game.pause(); game.resume(); host.due.removeFirst()(); frames(1); continue }
                    val r = rng.nextFloat(); val spots = game.ui.places.split("|").filter { ':' in it }
                    when {
                        r < .008f -> { say("back"); hand.keyDown(Input.Keys.BACK); frames(3) }
                        r < .014f -> { say("pause"); game.pause(); game.resume(); frames(3) }
                        r < .018f -> { val (w, h) = listOf(540 to 1200, 540 to 960, 800 to 1200).random(rng); say("size $w x $h"); game.wide = w; game.tall = h; game.resize(w, h); frames(2) }
                        r < .022f -> { game.tick = if (game.tick > .02f) 1f / 60 else 1f / 20 }
                        spots.isNotEmpty() && (game.place != Place.PLAY || game.over != Over.NONE || r < .05f) -> { val s = spots.random(rng); val id = s.substringBeforeLast(":"); val (fx, fy) = s.substringAfterLast(":").split(",").map { it.toFloat() }; say("press $id"); pressed.merge(id, 1, Int::plus); press(fx, fy) }
                        r < .5f -> { val fx = rng.nextFloat(); val fy = rng.nextFloat(); say("tap %.2f,%.2f".format(fx, fy)); press(fx, fy) }
                        else -> drag()
                    }
                }
            } catch (e: Throwable) { println("BROKEN at %.1f s, seed $seed, ${game.place} ${game.over}: $e".format(t)); done.forEach { println("  $it") }; throw e }
            check(game.kit.sheets <= 12) { "the letters lie on ${game.kit.sheets} pictures" }
            println("whole after ${minutes.toInt()} minutes, seed $seed; letters on ${game.kit.sheets} pictures; seen ${seen.joinToString(" ")}; pressed ${pressed.entries.joinToString(", ") { "${it.key} ${it.value}" }}"); buffer.dispose(); Gdx.app.exit()
        }
    }, config)
}
