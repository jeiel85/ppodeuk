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
    private val dice = Random(seed + 3)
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
        body = Body(g, shapes(g), seed * 131 + number, Rules.thick(number) * if (g.boss) 1.25f else 1f); phase = Phase.WASH; shine = 0f; giggling = 0f; spent = 0f; told = 0
        ducks.clear(); repeat(this[Trick.DUCK]) { val a = dice.nextFloat() * 6.28f; ducks += floatArrayOf(Rules.WIDE / 2, Rules.TALL * .6f, kotlin.math.cos(a), kotlin.math.sin(a)) }
        events += Event.Seat(number, g); if (glow >= 1f) { glow = 0f; great = Rules.GREAT + 2.5f * this[Trick.STEAM]; events += Event.Great }
    }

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
    /** Three that could still be learned. */
    fun offers(): List<Trick> = Trick.entries.filter { this[it] < it.most }.shuffled(dice).take(3)
    fun add(t: Trick) { if (this[t] < t.most) tricks[t.ordinal]++ }
    fun next() { if (phase != Phase.REST) return; number++; warmth = min(1f, warmth + .25f); seat() }
    /** The boiler is lit again. */
    fun revive() { if (phase != Phase.LOST) return; phase = Phase.WASH; warmth = .7f; chilly = false }
    /** Begins at a later guest (for pictures and tests). */
    fun skip(to: Int) { number = to; warmth = 1f; events.clear(); seat() }
    private companion object { val EASY = listOf(Guest.PIG, Guest.DOG, Guest.CAT, Guest.RACCOON) }
}
