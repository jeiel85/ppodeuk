package com.jeiel85.ppodeuk.core

import java.util.Base64
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.random.Random

/** How many cells a picture has each way. Dirt lies on this grid, on the cells where the thing itself is. */
const val SIDE = 48

/** How far the cloth and the spray reach from where they touch, in cells. */
const val CLOTH = 3.2f
const val SPRAY = 5.5f

/** The first thing that has stains as well as dust. */
const val STAINS_FROM = 3

/**
 * A thing to clean, as it stands before the first wipe: which picture, and how much dust and stain lies on each of its cells (0 to 255).
 * The same number always gives the same dirt. After the last picture the shelf starts again, with more stains.
 */
class Thing(val number: Int) {
    /** Which picture, counted from 0. */
    val index = (number - 1).mod(PICTURES.size)
    val picture = PICTURES[index]
    /** How many times the whole shelf has been cleaned before this thing. */
    val round = (number - 1) / PICTURES.size
    val name get() = picture.name
    /** Whether a cell is part of the thing. */
    val mask = BooleanArray(SIDE * SIDE) { picture.mask[it / 4].digitToInt(16) shr (3 - it % 4) and 1 == 1 }
    /** The cells of the thing, in order: rows from the top. */
    val own = mask.indices.filter { mask[it] }
    val cells get() = own.size
    val dust = IntArray(SIDE * SIDE)
    val grime = IntArray(SIDE * SIDE)
    val stained get() = number >= STAINS_FROM

    init {
        val random = Random(number * 7919L + 13)
        // Dust lies everywhere, thicker in drifts: chance on a coarse grid, smoothed between its points.
        val coarse = 7; val knots = FloatArray((coarse + 1) * (coarse + 1)) { random.nextFloat() }
        for (i in own) {
            val x = (i % SIDE) * coarse / SIDE.toFloat(); val y = (i / SIDE) * coarse / SIDE.toFloat(); val x0 = x.toInt(); val y0 = y.toInt(); val fx = x - x0; val fy = y - y0
            fun knot(a: Int, b: Int) = knots[b * (coarse + 1) + a]
            val drift = (knot(x0, y0) * (1 - fx) + knot(x0 + 1, y0) * fx) * (1 - fy) + (knot(x0, y0 + 1) * (1 - fx) + knot(x0 + 1, y0 + 1) * fx) * fy
            dust[i] = (110 + 120 * drift).toInt()
        }
        // Stains are blots: a few at first, more and deeper as the things go on.
        if (stained) repeat(min(2 + (number - STAINS_FROM) / 3 + round, 8)) {
            val at = own[random.nextInt(own.size)]; val reach = 2.5f + random.nextFloat() * 3f; val deep = min(255, 130 + 6 * min(number - STAINS_FROM, 12) + random.nextInt(50))
            for (i in own) {
                val d = far(i, at % SIDE + .5f, at / SIDE + .5f) / reach
                if (d < 1) grime[i] = max(grime[i], (deep * (1 - d * d * .6f)).toInt())
            }
        }
    }
}

/** How far the middle of a cell is from a place, in cells. */
private fun far(cell: Int, x: Float, y: Float): Float { val dx = cell % SIDE + .5f - x; val dy = cell / SIDE + .5f - y; return sqrt(dx * dx + dy * dy) }

/**
 * The cleaning of one thing. The cloth takes dust off wherever it passes. A stain under the dust stays while it is dry:
 * the spray wets it, the cloth then takes it off, and what is left wet is wiped dry. The thing is clean when nothing is left on any of its cells.
 *
 * A place is given in cells, from the picture's top left corner: (0, 0) to (SIDE, SIDE). Whoever holds the cloth calls [rub] for every half cell it moves,
 * so that a slow hand and a fast one take off the same.
 */
class Scrub(val thing: Thing, saved: String = "") {
    val dust = thing.dust.copyOf()
    val grime = thing.grime.copyOf()
    val wet = IntArray(SIDE * SIDE)
    /** How many cells of the thing still have something on them. */
    var left = thing.cells; private set
    /** Whether the last [rub] passed over a stain that is still dry. */
    var dry = false; private set

    init {
        // What was written down is taken only if it can be this thing a while later: nothing dirtier than it began, nothing off the thing.
        val parts = saved.split(";")
        val bytes = if (parts.size == 3 && parts[0] == "1" && parts[1] == thing.number.toString()) try { Base64.getDecoder().decode(parts[2]) } catch (_: IllegalArgumentException) { null } else null
        if (bytes != null && bytes.size == thing.cells * 3 && thing.own.withIndex().all { (k, i) -> (bytes[k * 3].toInt() and 255) <= thing.dust[i] && (bytes[k * 3 + 1].toInt() and 255) <= thing.grime[i] })
            for ((k, i) in thing.own.withIndex()) { dust[i] = bytes[k * 3].toInt() and 255; grime[i] = bytes[k * 3 + 1].toInt() and 255; wet[i] = bytes[k * 3 + 2].toInt() and 255 }
        left = thing.own.count { !clean(it) }
    }

    fun clean(cell: Int) = dust[cell] == 0 && grime[cell] == 0 && wet[cell] == 0
    val done get() = left == 0
    /** How much of the thing is clean, in hundredths; a hundred only when all of it is. */
    val percent get() = if (done) 100 else min(99, (thing.cells - left) * 100 / thing.cells)

    /** The cells of the thing within reach of a place, each with how near it is: 1 at the place itself, 0 at the edge of the reach. */
    private inline fun near(x: Float, y: Float, reach: Float, act: (cell: Int, nearness: Float) -> Unit) {
        val r = reach.toInt() + 1
        for (cy in max(0, y.toInt() - r)..min(SIDE - 1, y.toInt() + r)) for (cx in max(0, x.toInt() - r)..min(SIDE - 1, x.toInt() + r)) {
            val cell = cy * SIDE + cx
            if (thing.mask[cell]) { val d = far(cell, x, y) / reach; if (d < 1) act(cell, 1 - d * d) }
        }
    }

    /** One touch of the cloth. Gives the cells that came clean by it. */
    fun rub(x: Float, y: Float): List<Int> {
        val came = ArrayList<Int>(); dry = false
        near(x, y, CLOTH) { cell, nearness ->
            if (clean(cell)) return@near
            val power = (22 * nearness).toInt() + 4
            when {
                dust[cell] > 0 -> dust[cell] = max(0, dust[cell] - power)
                grime[cell] > 0 -> if (wet[cell] > 0) grime[cell] = max(0, grime[cell] - power / 2 - 1) else dry = true
                else -> wet[cell] = max(0, wet[cell] - power * 3)
            }
            if (clean(cell)) { came += cell; left-- }
        }
        return came
    }

    /** One puff of the spray: everything of the thing within its reach is wet. Gives how many cells it wetted that were dry. */
    fun spray(x: Float, y: Float): Int {
        var wetted = 0
        near(x, y, SPRAY) { cell, nearness ->
            val was = wet[cell]; wet[cell] = max(was, (255 * (.5f + nearness / 2)).toInt())
            if (was == 0) { wetted++; if (dust[cell] == 0 && grime[cell] == 0) left++ }
        }
        return wetted
    }

    /** Where most is left to do: the cell with the most unclean cells around it. Nothing once the thing is clean. */
    fun hint(): Int? {
        var best: Int? = null; var most = 0
        for (i in thing.own) if (!clean(i)) {
            var around = 0; near(i % SIDE + .5f, i / SIDE + .5f, CLOTH) { cell, _ -> if (!clean(cell)) around++ }
            if (around > most) { most = around; best = i }
        }
        return best
    }

    /** The helping hand cleans everything within the cloth's reach of where most is left. Gives the cells that came clean. */
    fun help(): List<Int> {
        val at = hint() ?: return emptyList(); val came = ArrayList<Int>()
        near(at % SIDE + .5f, at / SIDE + .5f, CLOTH) { cell, _ -> if (!clean(cell)) { dust[cell] = 0; grime[cell] = 0; wet[cell] = 0; came += cell; left-- } }
        return came
    }

    /** The thing as it is now, to be written down: what is on each of its cells. */
    val log: String get() {
        val bytes = ByteArray(thing.cells * 3)
        for ((k, i) in thing.own.withIndex()) { bytes[k * 3] = dust[i].toByte(); bytes[k * 3 + 1] = grime[i].toByte(); bytes[k * 3 + 2] = wet[i].toByte() }
        return "1;${thing.number};" + Base64.getEncoder().encodeToString(bytes)
    }
}
