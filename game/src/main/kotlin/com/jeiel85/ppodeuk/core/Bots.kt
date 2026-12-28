package com.jeiel85.ppodeuk.core

import java.util.Random
import kotlin.math.hypot
import kotlin.math.min

/** Players by whom the game is measured (see RulesTest) and shown (see Desktop.kt). */
enum class Bot(/** How fast the finger goes. */ val speed: Float, /** When the bucket is taken. */ val enough: Float, /** How far a stroke misses what it was meant for. */ val miss: Float) { /** Rubs anywhere, rinses anytime. */ MASH(17f, 0f, 0f), /** Somebody who takes it easy. */ CASUAL(17f, .915f, .45f), /** Somebody who has played for a while. */ SKILLED(26f, .975f, .2f) }

class Player(private val bot: Bot, seed: Int) {
    private val dice = Random(seed.toLong() * 91 + 7); var x = 4f; private set; var y = 5f; private set
    private var tx = 4f; private var ty = 5f; private var back = 0; private var other = 4f; private var wait = 0f; private var guest = 0
    /** When this one takes the bucket: somebody who wants a guest to shine waits a little longer. */
    var enough = bot.enough
    fun step(run: Run, dt: Float) {
        if (run.phase != Phase.WASH) return; val b = run.body
        if (guest != run.number) { guest = run.number; wait = if (bot == Bot.SKILLED) .15f else .4f; back = 0 }; if (wait > 0f) { wait -= dt; return }
        if (bot == Bot.MASH) { if (dice.nextFloat() < dt * .16f) { run.rinse(); return } } else if (run.shine + .025f * run[Trick.BUCKET] >= enough && (b.fleasLeft == 0 || run.shine > .985f)) { run.rinse(); return }
        var left = bot.speed * dt
        while (left > 0f) { val d = hypot(tx - x, ty - y); if (d < .05f) { aim(run); continue }; val s = min(d, left); val nx = x + (tx - x) / d * s; val ny = y + (ty - y) / d * s; run.rub(x, y, nx, ny); x = nx; y = ny; left -= s; if (run.phase != Phase.WASH) return }
    }
    /** Goes to where dirt is nearest, and rubs there to and fro. */
    private fun aim(run: Run) {
        val b = run.body; if (bot == Bot.MASH) { tx = dice.nextFloat() * Rules.WIDE; ty = dice.nextFloat() * Rules.TALL; return }
        b.fleas.filter { !it.gone }.minByOrNull { hypot(it.x - x, it.y - y) }?.let { if (hypot(it.x - x, it.y - y) < 2.2f || run.shine > .9f) { tx = it.x + it.vx * .1f; ty = it.y + it.vy * .1f; if (hypot(tx - x, ty - y) < .06f) tx += .3f; return } }
        if (back > 0) { back--; tx = other; return }
        // Broad strokes, band by band from where the hand is, as long as there is a band worth it.
        val high = run.reach * 1.5f; var band = -1; var near = 1e9f; val bands = (Rules.TALL / high).toInt() + 1; val from = FloatArray(bands) { 99f }; val to = FloatArray(bands) { -1f }; val much = IntArray(bands)
        for (i in b.dirt.indices) if (b.shape.cells[i] && !b.clean(i)) { val cx = (i % Rules.COLS + .5f) * Rules.CELL; val k = ((i / Rules.COLS + .5f) * Rules.CELL / high).toInt(); much[k]++; from[k] = min(from[k], cx); to[k] = maxOf(to[k], cx) }
        for (k in 0 until bands) if (much[k] > 14) { val d = kotlin.math.abs((k + .5f) * high - y); if (d < near) { near = d; band = k } }
        if (band >= 0) { val l = kotlin.math.abs(from[band] - x) < kotlin.math.abs(to[band] - x); ty = (band + .5f) * high + dice.nextGaussian().toFloat() * bot.miss; tx = if (l) from[band] else to[band]; other = if (l) to[band] else from[band]; back = 1; if (hypot(tx - x, ty - y) < .06f) tx += .1f; return }
        var best = -1; near = 1e9f; for (i in b.dirt.indices) if (b.shape.cells[i] && !b.clean(i)) { val d = hypot((i % Rules.COLS + .5f) * Rules.CELL - x, (i / Rules.COLS + .5f) * Rules.CELL - y) + dice.nextFloat() * .5f; if (d < near) { near = d; best = i } }
        if (best < 0) { tx = 4f + dice.nextFloat(); ty = 5f; return }
        tx = (best % Rules.COLS + .5f) * Rules.CELL + dice.nextGaussian().toFloat() * bot.miss; ty = (best / Rules.COLS + .5f) * Rules.CELL + dice.nextGaussian().toFloat() * bot.miss; other = tx + if (tx > x) -.9f else .9f; back = 1; if (hypot(tx - x, ty - y) < .06f) tx += .4f
    }
    /** Plays to the end, learning whatever is offered first. Says how many guests were washed. */
    fun play(run: Run, most: Int = 80, see: (Event) -> Unit = {}): Int { var n = 0; while (!run.lost && run.number <= most && n++ < 200_000) { if (run.phase == Phase.REST) { run.offers().firstOrNull()?.let(run::add); run.next() }; step(run, 1f / 60); run.step(1f / 60); time += 1.0 / 60; run.events.forEach(see); run.events.clear() }; return run.washed }
    /** Seconds played so far. */
    var time = 0.0; private set
}

/** One who plays run after run and tries for the goals. `then` is told after each: the run, the goals and the minutes gone by. */
fun career(bot: Bot, seed: Int, runs: Int, then: (Int, Goals, Double) -> Unit) { val goals = Goals(); val save = Save(); var t = 0.0; repeat(runs) { t += one(bot, seed * 1009 + it, goals, save) / 60; goals.fresh.clear(); then(it, goals, t) } }
/** How many are done after each run, the minutes, and for how many runs each goal stood open. */
fun pace(runs: Int, who: Int = 5, bots: List<Pair<Bot, Int>> = listOf(Bot.MASH to runs, Bot.CASUAL to runs, Bot.SKILLED to runs / 4)) {
    for ((bot, many) in bots) {
        val done = Array(many) { IntArray(who) }; val min = DoubleArray(many); val open = IntArray(Goal.entries.size)
        (0 until who).toList().parallelStream().forEach { w -> val seen = IntArray(Goal.entries.size); career(bot, w + 1, many) { n, g, t -> done[n][w] = g.finished; synchronized(min) { min[n] += t / who }; for (i in 0 until Goals.OPEN) g[i]?.let { seen[it.ordinal]++ } }; synchronized(open) { seen.forEachIndexed { i, v -> open[i] += v } } }
        println("$bot, goals done after a run: " + done.indices.filter { it < 5 || it % 5 == 4 }.joinToString("  ") { "${it + 1}: ${done[it].sorted()[who / 2]} (%.0f min)".format(min[it]) }); println("   runs each stood open: " + Goal.entries.joinToString(" ") { "$it %.1f".format(open[it.ordinal].toFloat() / who) })
    }
}
/** Goals for which a guest has to shine: whoever has one of them rubs on until it does. */
private val SHINING = Goal.entries.filter { it.name.substringBefore('_') in setOf("SHINE", "ROW", "FAST", "DOG", "CALM", "BOSS", "KINDS", "WHOLE") }.toSet()
/** One run of a bot that also tries for the goals; about how many seconds a person takes for it. */
private fun one(bot: Bot, seed: Int, goals: Goals, save: Save): Double { goals.begin(); val run = Run(seed); val watch = Watch(goals, run) { Guest.entries.count { save.met[it.ordinal] > 0 } }; val p = Player(bot, seed); if (bot == Bot.CASUAL && (0 until Goals.OPEN).any { goals[it] in SHINING }) p.enough = Rules.PERFECT + .005f; var rest = 12.0; p.play(run, 32) { if (it is Event.Rinsed && it.mark == Mark.PERFECT) save.met(run.body.guest); if (it is Event.DayOver) rest += 6; watch.see(it) }; return p.time + rest }

/** ./gradlew :game:balance -Pruns=12 */
fun main(args: Array<String>) {
    val runs = args.firstOrNull()?.toInt() ?: 12
    for (b in Bot.entries) { val p = (1..24).toList().parallelStream().map { val r = Run(it * 31); Pair(Player(b, it).play(r, 60), r.score) }.toList(); println("$b: guests ${p.map { it.first }.sorted().let { "${it[6]} ${it[12]} ${it[18]}" }}, score ${p.map { it.second }.sorted()[12]}") }
    pace(runs, 3, listOf(Bot.MASH to runs, Bot.CASUAL to runs, Bot.SKILLED to runs / 4))
}
