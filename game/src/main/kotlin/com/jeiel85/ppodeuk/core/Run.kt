package com.jeiel85.ppodeuk.core

import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

enum class Phase { WASH, /** The bucket is emptied over the guest, who leaves; the next sits down. */ SPLASH, /** A day is over: something is learned. */ REST, LOST }

/** What happened, for whoever shows it. */
sealed class Event {
    class Seat(val number: Int, val guest: Guest) : Event()
    /** A piece of crust fell: its middle, and how many cells it covered. */
    class Piece(val x: Float, val y: Float, val size: Int) : Event()
    class Caught(val x: Float, val y: Float) : Event()
    class Giggle(val x: Float, val y: Float) : Event()
    class Rinsed(val mark: Mark, val shine: Float, val gain: Int, val row: Int, val fast: Boolean) : Event()
    /** Every so much shine on one guest: 1 to 3 (half, most, nearly all). */
    class Nearly(val step: Int) : Event()
    object Great : Event()
    object GreatOver : Event()
    class DayOver(val day: Int, val gain: Int) : Event()
    /** The water is nearly cold. */
    object Chilly : Event()
    object Lost : Event()
}

/** A shift at the bathhouse: guest after guest, as long as the water is warm. */
class Run(private val seed: Int, private val shapes: (Guest) -> Shape = { Shape.plain() }, private val gear: IntArray = IntArray(Gear.entries.size), towel: Towel = Towel.GREEN, val tricks: IntArray = IntArray(Trick.entries.size), /** Somebody who never played: the water stays warm for the very first guest, a pig. */ private val first: Boolean = false) {
    private var dice = Random(seed + 3)
    var phase = Phase.WASH; private set
    var number = 1; private set
    lateinit var body: Body; private set
    var warmth = 1f; private set
    var score = 0; private set
    var coins = 0; private set
    var row = 0; private set
    var bestRow = 0; private set
    var perfects = 0; private set
    var washed = 0; private set
    /** How hard the arm swings: grows with every stroke, dies when it rests. */
    var swing = 0f; private set
    /** Fills with every bit that comes clean; full, the next guest gets the great scrub. */
    var glow = 0f; private set
    var great = 0f; private set
    var shine = 0f; private set
    /** The guest laughs and wriggles: nothing comes off. */
    var giggling = 0f; private set
    var spent = 0f; private set
    private var splash = 0f; private var told = 0; private var chilly = false
    private var last: Guest? = null; private val lastBosses = ArrayList<Guest>()
    /** The ducks: x, y and where they go. */
    val ducks = ArrayList<FloatArray>()
    val events = ArrayList<Event>()

    init { towel.trick?.let { tricks[it.ordinal]++ }; repeat(gear[Gear.START.ordinal]) { offers().firstOrNull()?.let(::add) }; glow = .30f * gear[Gear.RADIO.ordinal]; seat(); events.clear() }
    operator fun get(t: Trick) = tricks[t.ordinal]
    val lost get() = phase == Phase.LOST
    val day get() = Rules.day(number)
    val place get() = Rules.place(day)
    val reach get() = (Rules.TOWEL + .11f * this[Trick.TOWEL]) * if (great > 0f) 1.7f else 1f
    val times get() = min(5 + 2 * this[Trick.REGULARS], 1 + row / 2 * (1 + this[Trick.REGULARS]))
    /** What the bucket would find now. */
    val would get() = mark(shine)
    private fun mark(s: Float): Mark { val m = s + .025f * this[Trick.BUCKET] - .04f * body.fleasLeft; return if (m >= Rules.PERFECT) Mark.PERFECT else if (m >= Rules.GOOD) Mark.GOOD else if (m >= Rules.FAIR) Mark.FAIR else Mark.BAD }

    private fun seat() {
        val pool = if (Rules.boss(number)) Guest.entries.filter { it.boss && it !in lastBosses } else Guest.entries.filter { !it.boss && it != last && (number > 3 || it in EASY) }; val g = if (first && number == 1) Guest.PIG else pool[dice.nextInt(pool.size)]
        if (g.boss) { lastBosses += g; if (lastBosses.size > 2) lastBosses.removeAt(0) } else last = g
        body = sit(g); phase = Phase.WASH; shine = 0f; giggling = 0f; spent = 0f; told = 0
        ducks.clear(); repeat(this[Trick.DUCK]) { val a = dice.nextFloat() * 6.28f; ducks += floatArrayOf(Rules.WIDE / 2, Rules.TALL * .6f, kotlin.math.cos(a), kotlin.math.sin(a)) }
        events += Event.Seat(number, g); if (glow >= 1f) { glow = 0f; great = Rules.GREAT + 2.5f * this[Trick.STEAM]; events += Event.Great }
    }

    private fun sit(g: Guest) = Body(g, shapes(g), seed * 131 + number, Rules.thick(number) * if (g.boss) 1.25f else 1f)

    fun step(dt: Float) {
        when (phase) {
            Phase.WASH -> {
                spent += dt; swing = max(0f, swing - dt * .55f); giggling = max(0f, giggling - dt); for (t in body.tickles) t.filled = max(0f, t.filled - dt * .5f)
                if (great > 0f) { great = max(0f, great - dt); if (great == 0f) events += Event.GreatOver }
                body.step(dt, 1.7f)
                for (d in ducks) { val v = 2.6f; val x = d[0] + d[2] * v * dt; val y = d[1] + d[3] * v * dt; if (body.at(x, y) >= 0) { stroke(d[0], d[1], x, y, .55f, .75f); d[0] = x; d[1] = y } else { val a = dice.nextFloat() * 6.28f; d[2] = kotlin.math.cos(a); d[3] = kotlin.math.sin(a) } }
                // (While the great scrub goes on the water does not cool.)
                if (great <= 0f && !(first && number == 1)) warmth -= Rules.cooling(number) * (1 - .13f * this[Trick.TILES]) * (1 - .07f * gear[Gear.BOILER.ordinal]) * dt
                if (warmth < .25f && !chilly) { chilly = true; events += Event.Chilly } else if (warmth > .4f) chilly = false
                if (warmth <= 0f) { warmth = 0f; phase = Phase.LOST; events += Event.Lost } else if (shine >= .9995f && body.fleasLeft == 0) rinse()
            }
            Phase.SPLASH -> { splash -= dt; if (splash <= 0f) { if (Rules.boss(number)) { phase = Phase.REST; val gain = 200 * day; score += gain; coins += 5; events += Event.DayOver(day, gain) } else { number++; seat() } } }
            Phase.REST, Phase.LOST -> Unit
        }
    }
    /** The towel goes from one place to another. */
    fun rub(x0: Float, y0: Float, x1: Float, y1: Float) {
        if (phase != Phase.WASH) return; val len = hypot(x1 - x0, y1 - y0); swing = min(1f, swing + len * .045f); val r = reach
        for (f in body.fleas) if (!f.gone && near(f.x, f.y, x0, y0, x1, y1) < r * .8f) { f.gone = true; coins += 2; score += 20 * times; events += Event.Caught(f.x, f.y) }
        if (giggling > 0f) return
        if (great <= 0f) for (t in body.tickles) if (near(t.x, t.y, x0, y0, x1, y1) < t.r) { t.filled += min(len, 2 * t.r) / (3.4f * (1 + 1.2f * this[Trick.FEATHER])); if (t.filled >= 1f) { t.filled = 0f; giggling = .8f; warmth = max(.01f, warmth - .035f); swing = 0f; events += Event.Giggle(t.x, t.y); return } }
        stroke(x0, y0, x1, y1, r, (1 + .22f * this[Trick.ARM] + .06f * gear[Gear.ARM.ordinal]) * (.85f + .6f * swing) * if (great > 0f) 2.2f else 1f)
    }
    private fun stroke(x0: Float, y0: Float, x1: Float, y1: Float, r: Float, arm: Float) {
        val done = body.rub(x0, y0, x1, y1, r, arm, 1 + .45f * this[Trick.SOAP], 1 + .5f * this[Trick.BRUSH]) { x, y, m -> score += m * times / 2; events += Event.Piece(x, y, m) }; if (done == 0) return
        score += (done * times + 3) / 4; if (great <= 0f) glow = min(1f, glow + done / (body.shape.area * 3.4f)); shine = body.shine
        val step = if (shine >= Rules.PERFECT) 3 else if (shine >= Rules.GOOD) 2 else if (shine >= .5f) 1 else 0; if (step > told) { told = step; events += Event.Nearly(step) }
    }
    private fun near(x: Float, y: Float, x0: Float, y0: Float, x1: Float, y1: Float): Float { val dx = x1 - x0; val dy = y1 - y0; val l = dx * dx + dy * dy; val u = if (l < 1e-6f) 0f else (((x - x0) * dx + (y - y0) * dy) / l).coerceIn(0f, 1f); return hypot(x - x0 - dx * u, y - y0 - dy * u) }

    /** The bucket. */
    fun rinse() {
        if (phase != Phase.WASH) return; val m = mark(shine); val boss = body.guest.boss; val fast = m == Mark.PERFECT && spent < (if (boss) 13f else 8f)
        if (m == Mark.PERFECT) { row++; perfects++; bestRow = max(bestRow, row) } else if (m != Mark.GOOD) row = 0
        val gain = ((Rules.pay(m) + if (fast) 120 else 0) * (if (boss) 2 else 1) * times); score += gain; coins += when (m) { Mark.PERFECT -> 4; Mark.GOOD -> 2; else -> 0 } + if (m == Mark.BAD) 0 else 2 * this[Trick.MILK]
        warmth = min(1f, warmth + Rules.warmth(m, boss) + if (m == Mark.PERFECT) .07f * this[Trick.EGG] else 0f); if (warmth <= 0f) warmth = .02f; if (m != Mark.BAD) washed++
        body.rinse(); phase = Phase.SPLASH; splash = Rules.SPLASH; events += Event.Rinsed(m, shine, gain, row, fast)
    }
    /** The run as it stands, as one line: what is left of it when the system closes the game. How a guest was at first follows from the seed; what still lies on it is written cell by cell. */
    val line: String get() = (listOf(1, seed, phase.ordinal, number, score, coins, row, bestRow, perfects, washed, told, if (chilly) 1 else 0, if (first) 1 else 0, body.guest.ordinal, last?.ordinal ?: -1) + listOf(warmth, swing, glow, great, giggling, spent) + listOf(gear.joinToString(","), tricks.joinToString(","), lastBosses.joinToString(",") { "${it.ordinal}" },
        ducks.joinToString("/") { it.joinToString(",") }, body.holds.joinToString(","), body.fleas.joinToString("/") { "${it.x},${it.y},${it.vx},${it.vy},${if (it.gone) 1 else 0}" }, body.tickles.joinToString(",") { "${it.filled}" }, body.lay)).joinToString(";")

    /** Three that could still be learned. */
    fun offers(): List<Trick> = Trick.entries.filter { this[it] < it.most }.shuffled(dice).take(3)
    fun add(t: Trick) { if (this[t] < t.most) tricks[t.ordinal]++ }
    fun next() { if (phase != Phase.REST) return; number++; warmth = min(1f, warmth + .25f); seat() }
    /** The boiler is lit again. */
    fun revive() { if (phase != Phase.LOST) return; phase = Phase.WASH; warmth = .7f; chilly = false }
    /** Begins at a later guest (for pictures and tests). */
    fun skip(to: Int) { number = to; warmth = 1f; events.clear(); seat() }
    companion object {
        private val EASY = listOf(Guest.PIG, Guest.DOG, Guest.CAT, Guest.RACCOON)
        /** The run that wrote this line; null where the line makes no sense. */
        fun read(line: String, shapes: (Guest) -> Shape = { Shape.plain() }): Run? {
            val p = line.split(";"); if (p.size != 29 || p[0] != "1") return null
            fun numbers(s: String): List<Int>? { return (if (s.isEmpty()) emptyList() else s.split(",")).map { it.toIntOrNull() ?: return null } }
            fun decimals(s: String): List<Float>? { return (if (s.isEmpty()) emptyList() else s.split(",")).map { it.toFloatOrNull()?.takeIf { v -> v.isFinite() } ?: return null } }
            fun rows(s: String, wide: Int): List<List<Float>>? { return (if (s.isEmpty()) emptyList() else s.split("/")).map { t -> decimals(t)?.takeIf { it.size == wide } ?: return null } }
            val n = numbers(p.subList(1, 15).joinToString(",")) ?: return null; val f = decimals(p.subList(15, 21).joinToString(",")) ?: return null; val gear = numbers(p[21]) ?: return null; val tricks = numbers(p[22]) ?: return null; val bosses = numbers(p[23]) ?: return null
            val phase = Phase.entries.getOrNull(n[1]) ?: return null; val guest = Guest.entries.getOrNull(n[12]) ?: return null
            if (n[2] !in 1..2000 || n.subList(3, 12).any { it < 0 } || n[10] > 1 || n[11] > 1 || guest.boss != Rules.boss(n[2]) || n[13] !in -1 until Guest.entries.size || bosses.size > 2 || bosses.any { Guest.entries.getOrNull(it)?.boss != true } || f.any { it < 0f } || f[0] > 1f || (f[0] == 0f) != (phase == Phase.LOST) || f[1] > 1f || f[2] > 1f || f[3] > 60f) return null
            if (gear.size != Gear.entries.size || Gear.entries.any { gear[it.ordinal] !in 0..it.most } || tricks.size != Trick.entries.size || Trick.entries.any { tricks[it.ordinal] !in 0..it.most + 1 }) return null
            val ducks = rows(p[24], 4) ?: return null; val holds = decimals(p[25]) ?: return null; val fleas = rows(p[26], 5) ?: return null; val tickles = decimals(p[27]) ?: return null
            val r = Run(n[0], shapes, gear.toIntArray(), Towel.GREEN, IntArray(Trick.entries.size), n[11] == 1); r.number = n[2]; val b = r.sit(guest)
            if (ducks.size > 9 || holds.size != b.holds.size || fleas.size != b.fleas.size || tickles.size != b.tickles.size || p[28].length != b.shape.area * 4 || p[28].any { it !in Body.SIGNS } || (fleas + ducks).any { b.at(it[0], it[1]) < 0 && it.size == 5 }) return null
            holds.forEachIndexed { i, v -> b.holds[i] = v }; fleas.forEachIndexed { i, v -> b.fleas[i].let { it.x = v[0]; it.y = v[1]; it.vx = v[2]; it.vy = v[3]; it.gone = v[4] == 1f } }; tickles.forEachIndexed { i, v -> b.tickles[i].filled = v }; b.lay = p[28]
            // (Dice of its own from here on, the same every time this line is read. A bucket that was being emptied is empty: the next guest comes at once.)
            r.body = b; r.dice = Random(line.hashCode()); tricks.forEachIndexed { i, v -> r.tricks[i] = v }; r.phase = phase; r.splash = 0f; r.score = n[3]; r.coins = n[4]; r.row = n[5]; r.bestRow = n[6]; r.perfects = n[7]; r.washed = n[8]; r.told = n[9]; r.chilly = n[10] == 1
            r.last = Guest.entries.getOrNull(n[13]); r.lastBosses.clear(); bosses.forEach { r.lastBosses += Guest.entries[it] }; r.warmth = f[0]; r.swing = f[1]; r.glow = f[2]; r.great = f[3]; r.giggling = f[4]; r.spent = f[5]; r.shine = b.shine; r.ducks.clear(); ducks.forEach { r.ducks += it.toFloatArray() }; r.events.clear(); return r
        }
    }
}
