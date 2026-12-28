package com.jeiel85.ppodeuk.core

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** The outline of a guest, cell by cell (rows from the top). */
class Shape(val cells: BooleanArray) {
    val area = cells.count { it }
    operator fun get(c: Int, r: Int) = c in 0 until Rules.COLS && r in 0 until Rules.ROWS && cells[r * Rules.COLS + c]
    companion object {
        /** One line of 0 and 1 for every row. */
        fun read(lines: List<String>): Shape { require(lines.size == Rules.ROWS && lines.all { it.length == Rules.COLS }) { "a shape has ${Rules.ROWS} rows of ${Rules.COLS}" }; return Shape(BooleanArray(Rules.COLS * Rules.ROWS) { lines[it / Rules.COLS][it % Rules.COLS] == '1' }) }
        /** A plain round body with a head, where there is no picture to go by. */
        fun plain() = Shape(BooleanArray(Rules.COLS * Rules.ROWS) { val x = (it % Rules.COLS + .5f) * Rules.CELL - 4; val y = (it / Rules.COLS + .5f) * Rules.CELL; hypot(x / 2f, (y - 2.6f) / 1.9f) < 1 || hypot(x / 3f, (y - 6.6f) / 3f) < 1 })
    }
}

class Flea(var x: Float, var y: Float, var vx: Float, var vy: Float) { var gone = false }
class Tickle(val x: Float, val y: Float, val r: Float) { var filled = 0f }

/** What lies on a guest: dirt that is rubbed off, stains that need suds first, old crust that cracks and falls in pieces; and the suds. Places are in units from the top left. */
class Body(val guest: Guest, val shape: Shape, seed: Int, thick: Float) {
    private val n = Rules.COLS * Rules.ROWS
    val dirt = FloatArray(n); val stain = FloatArray(n); val suds = FloatArray(n)
    /** Which piece of crust lies on a cell (-1: none), and how much each can still take. */
    val piece = IntArray(n) { -1 }; val holds = ArrayList<Float>(); val whole = ArrayList<Float>()
    val fleas = ArrayList<Flea>(); val tickles = ArrayList<Tickle>()
    private val start: Int
    /** Changes whenever what lies on the guest does. */
    var turn = 0; private set
    private val dice = Random(seed)

    init {
        val waves = FloatArray(12) { dice.nextFloat() * 6.28f }
        // (Patches: a few slow waves over one another, the same everywhere for the same seed.)
        fun patch(x: Float, y: Float, k: Int) = (sin(x * 1.15f + waves[k]) + sin(y * .95f + waves[k + 1]) + sin((x + y) * .8f + waves[k + 2]) + sin((x - y) * 1.35f + waves[k + 3])) / 4f
        val edge = quantile(1 - guest.stain) { x, y -> patch(x, y, 0) }; val hard = quantile(1 - guest.crust) { x, y -> patch(x, y, 4) }
        val seeds = ArrayList<FloatArray>()
        each { i, x, y -> dirt[i] = (.80f + .28f * patch(x, y, 8)) * min(1.25f, thick); if (guest.stain > 0f && patch(x, y, 0) >= edge) stain[i] = .75f * thick }
        if (guest.crust > 0f) {
            repeat(46) { seeds += floatArrayOf(dice.nextFloat() * Rules.WIDE, dice.nextFloat() * Rules.TALL) }
            // Pieces: whoever is nearest. A piece lies there wholly or not at all.
            val on = BooleanArray(seeds.size) { patch(seeds[it][0], seeds[it][1], 4) >= hard }; val name = IntArray(seeds.size) { -1 }
            each { i, x, y -> val k = seeds.indices.minBy { hypot(x - seeds[it][0], y - seeds[it][1]) }; if (on[k]) { if (name[k] < 0) { name[k] = holds.size; val h = (1.0f + .5f * dice.nextFloat()) * thick; holds += h; whole += h }; piece[i] = name[k] } }
        }
        repeat(guest.fleas) { val (x, y) = inside(); fleas += Flea(x, y, 0f, 0f) }
        repeat(guest.tickle) { val (x, y) = inside(); tickles += Tickle(x, y, .95f) }
        start = shape.area
    }
    private inline fun each(what: (Int, Float, Float) -> Unit) { for (i in 0 until n) if (shape.cells[i]) what(i, (i % Rules.COLS + .5f) * Rules.CELL, (i / Rules.COLS + .5f) * Rules.CELL) }
    private fun quantile(q: Float, f: (Float, Float) -> Float): Float { val all = ArrayList<Float>(shape.area); each { _, x, y -> all += f(x, y) }; all.sort(); return if (all.isEmpty()) 0f else all[(q * (all.size - 1)).toInt().coerceIn(0, all.size - 1)] }
    private fun inside(): Pair<Float, Float> { repeat(200) { val c = dice.nextInt(Rules.COLS); val r = dice.nextInt(Rules.ROWS); if (shape[c, r] && shape[c - 4, r] && shape[c + 4, r] && shape[c, r - 4] && shape[c, r + 4]) return (c + .5f) * Rules.CELL to (r + .5f) * Rules.CELL }; return Rules.WIDE / 2 to Rules.TALL * .6f }

    fun clean(i: Int) = dirt[i] < .14f && stain[i] < .14f && piece[i] < 0
    /** How much of the guest is clean. */
    val shine: Float get() { var k = 0; for (i in 0 until n) if (shape.cells[i] && clean(i)) k++; return k / max(1, start).toFloat() }
    fun at(x: Float, y: Float): Int { val c = (x / Rules.CELL).toInt(); val r = (y / Rules.CELL).toInt(); return if (x >= 0 && y >= 0 && shape[c, r]) r * Rules.COLS + c else -1 }

    /** A short stroke of a towel `r` wide. Tells of pieces that fell (their middle and how many cells); gives back how many cells came clean. */
    fun rub(x0: Float, y0: Float, x1: Float, y1: Float, r: Float, arm: Float, soap: Float, brush: Float, fell: (Float, Float, Int) -> Unit): Int {
        val len = hypot(x1 - x0, y1 - y0); if (len < .0001f) return 0; var done = 0; val steps = max(1, ceil(len / (r * .5f)).toInt()); val eff = len / steps / (2 * r); var broken: HashSet<Int>? = null; var touched = false
        for (s in 0 until steps) { val u = (s + .5f) / steps; val x = x0 + (x1 - x0) * u; val y = y0 + (y1 - y0) * u; val hit = HashSet<Int>()
            for (row in max(0, ((y - r) / Rules.CELL).toInt())..min(Rules.ROWS - 1, ((y + r) / Rules.CELL).toInt())) for (col in max(0, ((x - r) / Rules.CELL).toInt())..min(Rules.COLS - 1, ((x + r) / Rules.CELL).toInt())) {
                val i = row * Rules.COLS + col; if (!shape.cells[i]) continue; val d = hypot((col + .5f) * Rules.CELL - x, (row + .5f) * Rules.CELL - y); if (d > r) continue; val k = eff * min(1f, 2.4f * (1 - d / r) + .45f); val was = clean(i); touched = true
                if (piece[i] >= 0) { hit += piece[i]; continue }
                dirt[i] = max(0f, dirt[i] - k * 2.3f * arm); suds[i] = min(1f, suds[i] + k * 1.1f * soap); if (suds[i] > .34f) stain[i] = max(0f, stain[i] - k * 1.5f * soap * arm); if (!was && clean(i)) done++
            }
            for (p in hit) { holds[p] -= eff * 1.9f * brush * arm; if (holds[p] <= 0f) { if (broken == null) broken = HashSet(); broken.add(p) } }
            // (What broke is gone before the next bit of the stroke: beneath it lies some dirt.)
            broken?.takeIf { it.isNotEmpty() }?.let { b -> for (p in b) { var sx = 0f; var sy = 0f; var m = 0; for (i in 0 until n) if (piece[i] == p) { piece[i] = -1; dirt[i] = min(dirt[i], .55f); sx += (i % Rules.COLS + .5f) * Rules.CELL; sy += (i / Rules.COLS + .5f) * Rules.CELL; m++ }; if (m > 0) fell(sx / m, sy / m, m) }; b.clear() } }
        if (touched) turn++; return done
    }
    /** Fleas run about, and turn back where the guest ends. */
    fun step(dt: Float, speed: Float) {
        for (f in fleas) { if (f.gone) continue; if (abs(f.vx) + abs(f.vy) < .1f || dice.nextFloat() < dt * 1.6f) { val a = dice.nextFloat() * 6.283f; f.vx = kotlin.math.cos(a) * speed; f.vy = sin(a) * speed }
            val x = f.x + f.vx * dt; val y = f.y + f.vy * dt; if (at(x, y) >= 0) { f.x = x; f.y = y } else { f.vx = -f.vx; f.vy = -f.vy } }
    }
    /** The rinse: suds go, and whatever little is left where the bucket is large. */
    fun rinse() { suds.fill(0f); turn++ }
    /** What lies on the guest, as text: four signs for every cell. (In hundredths; what is clean stays clean, and what is not does not become so.) */
    var lay: String
        get() = buildString { for (i in 0 until n) if (shape.cells[i]) { var v = (mark(dirt[i]) * WAYS + mark(stain[i])) * WAYS + mark(suds[i]); repeat(4) { append(SIGNS[v and 63]); v = v shr 6 } } }
        set(s) { var at = 0; for (i in 0 until n) if (shape.cells[i]) { var v = 0; for (k in 3 downTo 0) v = (v shl 6) or max(0, SIGNS.indexOf(s[at + k])); at += 4; suds[i] = worth(v % WAYS); stain[i] = worth(v / WAYS % WAYS); dirt[i] = worth(v / WAYS / WAYS) }; for (i in 0 until n) if (piece[i] >= 0 && holds[piece[i]] <= 0f) piece[i] = -1; turn++ }
    private fun mark(v: Float) = if (v <= 0f) 0 else min(WAYS - 1, 1 + (v * 100).toInt())
    private fun worth(m: Int) = if (m == 0) 0f else (m - .5f) / 100
    companion object { private const val WAYS = 200; const val SIGNS = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ-_" }
    /** For pictures: `u` of the dirt gone at once. */
    val fleasLeft get() = fleas.count { !it.gone }
}
