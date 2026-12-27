package com.jeiel85.ppodeuk.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.math.MathUtils
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

/** Puffs of dust, splinters of stone, strips of paper and words: what flies about and is gone. */
class Bits(private val kit: Kit) {
    private class Bit(val p: TextureRegion, var x: Float, var y: Float, var vx: Float, var vy: Float, val w: Float, val h: Float, val life: Float, val color: Color, var turn: Float, val spin: Float, val pull: Float, val drag: Float, val grow: Float, val flip: Float) { var age = 0f }
    private class Word(val s: String, val x: Float, var y: Float, val high: Float, val color: Color, val life: Float) { var age = 0f }
    private val bits = ArrayList<Bit>()
    private val words = ArrayList<Word>()
    private val r = Random(1)
    private fun way(from: Float, to: Float) = from + r.nextFloat() * (to - from)
    private fun put(b: Bit) { if (bits.size < 600) bits += b }

    fun dust(x: Float, y: Float, count: Int, force: Float, color: Color, size: Float = 1f) = repeat(count) {
        val a = way(0f, 360f); val v = force * way(.2f, 1f); val s = size * way(.12f, .3f); put(Bit(kit.puff[r.nextInt(4)], x, y, MathUtils.cosDeg(a) * v, MathUtils.sinDeg(a) * v + .6f, s, s, way(.5f, 1.1f), color, way(0f, 360f), way(-90f, 90f), -1.4f, 2.6f, .4f, 0f))
    }
    fun splinters(x: Float, y: Float, count: Int, force: Float, color: Color, size: Float = 1f) = repeat(count) {
        val a = way(0f, 360f); val v = force * way(.3f, 1f); val s = size * way(.10f, .26f); put(Bit(kit.shard[r.nextInt(5)], x, y, MathUtils.cosDeg(a) * v, MathUtils.sinDeg(a) * v + force * .3f, s, s, way(.35f, .8f), color, way(0f, 360f), way(-500f, 500f), -22f, .4f, -.4f, 0f))
    }
    /** Strips of paper thrown up, turning as they come down. */
    fun strips(x: Float, y: Float, count: Int, wide: Float, force: Float) = repeat(count) { put(Bit(kit.dot, x + way(-wide, wide), y, way(-3f, 3f), force * way(.5f, 1f), .14f, .34f, way(1.4f, 2.4f), PAPERS[r.nextInt(PAPERS.size)], way(0f, 360f), way(-240f, 240f), -9f, 1.1f, 0f, way(5f, 11f))) }
    /** One thing thrown up (or let go) that falls, turning. */
    fun thing(name: String, x: Float, y: Float, vx: Float, vy: Float, size: Float, life: Float, spin: Float, pull: Float = -24f) { val p = kit.picture(name); val k = size / maxOf(p.regionWidth, p.regionHeight); put(Bit(p, x, y, vx, vy, p.regionWidth * k, p.regionHeight * k, life, Color.WHITE, way(0f, 360f), spin, pull, .2f, 0f, 0f)) }
    /** A breath of steam or smoke that rises and widens. */
    fun steam(x: Float, y: Float, color: Color, size: Float) { put(Bit(kit.soft, x, y, way(-.3f, .3f), way(.8f, 1.6f), size * 1.3f, size * 1.3f, way(.9f, 1.6f), color.cpy().also { it.a = .5f }, 0f, 0f, .2f, .5f, 1.6f, 0f)) }
    /** Coins that jump up and fall. */
    fun coins(x: Float, y: Float, count: Int) = repeat(count) { put(Bit(kit.picture("coin"), x + way(-.2f, .2f), y, way(-2.2f, 2.2f), way(4f, 8f), .38f, .38f, way(.5f, .8f), Color.WHITE, 0f, way(-200f, 200f), -20f, .3f, 0f, way(12f, 20f))) }
    /** (A word never lands on another: it goes above.) */
    fun word(s: String, x: Float, y: Float, high: Float, color: Color, life: Float = 1f) {
        var up = y; repeat(6) { val o = words.firstOrNull { abs(it.x - x) < 2.4f && abs(it.y - up) < (it.high + high) * .55f } ?: return@repeat; up = o.y + (o.high + high) * .56f }; words += Word(s, x, up, high, color, life)
    }
    fun step(dt: Float) {
        bits.removeAll { b -> b.age += dt; val k = max(0f, 1 - b.drag * dt); b.vx *= k; b.vy = b.vy * k + b.pull * dt; b.x += b.vx * dt; b.y += b.vy * dt; b.turn += b.spin * dt; b.age >= b.life }
        words.removeAll { it.age += dt; it.y += dt * 1.2f * (1 - it.age / it.life); it.age >= it.life }
    }
    fun draw() { for (b in bits) { val t = b.age / b.life; val s = 1 + b.grow * t; kit.draw(b.p, b.x, b.y, b.w * s, b.h * s * if (b.flip > 0f) MathUtils.cos(b.age * b.flip) else 1f, b.turn, b.color, ((1 - t) * 2.4f).coerceAtMost(1f)) } }
    fun words(px: Float) { for (w in words) { val t = w.age / w.life; val pop = if (t < .12f) .5f + t / .12f * .75f else if (t < .22f) 1.25f - (t - .12f) * 2.5f else 1f; kit.write(w.s, w.x, w.y, w.high * pop, px, w.color, alpha = (1 - t).coerceAtMost(.3f) / .3f, shade = Ink.NIGHT) } }
    private companion object { val PAPERS = listOf(Ink.RED, Ink.GOLD, Ink.GREEN, Ink.PAPER, Ink.BLUE) }
}
