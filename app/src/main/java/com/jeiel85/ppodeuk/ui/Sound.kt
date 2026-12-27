package com.jeiel85.ppodeuk.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.util.Log
import java.io.DataOutputStream
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/** What the game asks to hear. The screen knows only this, so that it can be drawn where nothing can sound (the previews). */
interface Sounds {
    fun rub(speed: Float)
    fun squeak()
    fun puff()
    fun tok(volume: Float = .3f)
    fun bell()
    fun pop()
}

/** A cloth over a dusty thing, the squeak of a clean one, a puff of spray, a small bell and a soap bubble that bursts, made here instead of shipped as files. */
class Sound(context: Context) : Sounds {
    var on = true
    private val pool = SoundPool.Builder().setMaxStreams(8).setAudioAttributes(
        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build(),
    ).build()
    private val dir = context.cacheDir
    @Volatile private var rubs = emptyList<Int?>()
    @Volatile private var squeaks = emptyList<Int?>()
    @Volatile private var puff: Int? = null
    @Volatile private var tok: Int? = null
    @Volatile private var bell: Int? = null
    @Volatile private var pop: Int? = null

    init {
        // Making the waves takes seconds on a slow phone, so the game starts without waiting for them.
        thread(name = "sound", priority = Thread.MIN_PRIORITY) {
            // A hiss with its sharp top taken off: each sample leans on the one before. Three of them, so that a long wipe does not repeat itself.
            rubs = (0..2).map { k -> val random = Random(k + 1); var low = 0.0; load("rub-v1-$k", .16) { t -> low += (random.nextDouble(-1.0, 1.0) - low) * (.22 + .05 * k); low * sin(PI * t / .16) * .9 } }
            // A short tone that slides up, as a thumb on clean glass.
            squeaks = (0..2).map { k -> val from = 1150.0 + 140 * k; load("squeak-v1-$k", .09) { t -> sin(2 * PI * (from * t + 2600 * t * t)) * sin(PI * t / .09).pow(2) * .35 } }
            puff = Random(9).let { random -> var low = 0.0; load("puff-v1", .28) { t -> low += (random.nextDouble(-1.0, 1.0) - low) * .6; low * exp(-9 * t) * (t / .01).coerceAtMost(1.0) * .8 } }
            tok = load("tok-v1", .25) { t -> (sin(2 * PI * 330 * t) * exp(-28 * t) + .5 * sin(2 * PI * 520 * t) * exp(-45 * t)) * (t / .002).coerceAtMost(1.0) * .6 }
            // A small round tone that jumps up and is gone.
            pop = load("pop-v1", .09) { t -> sin(2 * PI * (430 * t + 4200 * t * t)) * exp(-38 * t) * (t / .003).coerceAtMost(1.0) * .8 }
            bell = load("bell-v1", 2.2) { t -> listOf(880.0 to .45, 1318.5 to .3, 1760.0 to .16, 2637.0 to .08).withIndex().sumOf { (i, p) -> p.second * sin(2 * PI * p.first * t) * exp(-(2.2 + i * .9) * t) } * (t / .004).coerceAtMost(1.0) * .6 }
        }
    }

    /** The cloth moving: louder the faster it goes (0 to 1). */
    override fun rub(speed: Float) = play(rubs.randomOrNull(), .08f + .22f * speed.coerceIn(0f, 1f))
    /** A patch has come clean. */
    override fun squeak() = play(squeaks.randomOrNull(), .16f)
    override fun puff() = play(puff, .3f)
    override fun tok(volume: Float) = play(tok, volume)
    /** The whole thing is clean. */
    override fun bell() = play(bell, .6f)
    override fun pop() = play(pop, .32f)
    fun release() = pool.release()

    private fun play(id: Int?, volume: Float) { if (on && id != null) pool.play(id, volume, volume, 1, 0, 1f) }

    private fun load(name: String, seconds: Double, wave: (Double) -> Double): Int? = try {
        val file = File(dir, "$name.wav"); val n = (RATE * seconds).toInt()
        // Written once and kept; a half-written file from a killed app never gets the final name.
        if (!file.exists()) {
            val part = File.createTempFile(name, ".part", dir)
            DataOutputStream(part.outputStream().buffered()).use { o ->
                fun le(v: Int, bytes: Int) = repeat(bytes) { o.write(v shr (8 * it)) }
                o.writeBytes("RIFF"); le(36 + n * 2, 4); o.writeBytes("WAVEfmt "); le(16, 4); le(1, 2); le(1, 2); le(RATE, 4); le(RATE * 2, 4); le(2, 2); le(16, 2); o.writeBytes("data"); le(n * 2, 4)
                for (i in 0 until n) le((wave(i / RATE.toDouble()).coerceIn(-1.0, 1.0) * ((n - i) / 2000.0).coerceAtMost(1.0) * 32000).toInt(), 2)
            }
            if (!part.renameTo(file)) throw IOException("cannot rename $part")
        }
        pool.load(file.path, 1)
    } catch (e: IOException) { Log.w("Ppodeuk", "no sound: $name could not be written", e); null }

    private companion object { const val RATE = 22050 }
}
