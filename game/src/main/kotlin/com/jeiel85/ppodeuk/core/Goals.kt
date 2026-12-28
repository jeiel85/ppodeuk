package com.jeiel85.ppodeuk.core

import kotlin.math.max
import kotlin.math.min

/** How a goal is counted: over all runs, anew in every run, or as the most there was at a time. */
enum class Sort { ALL, RUN, ONCE }

/** Things to try, the easy ones first. Later ones ask for what one would not do by oneself. */
enum class Goal(val sort: Sort, val need: Int, val pay: Int) {
    /** Guests sent off clean. */ WASH_3(Sort.ALL, 3, 20), /** Guests washed to a shine. */ SHINE_1(Sort.ALL, 1, 20), /** Pieces of crust. */ CRUST_10(Sort.ALL, 10, 20),
    /** One shining guest after the other. */ ROW_2(Sort.ONCE, 2, 25), /** Days. */ DAY_1(Sort.RUN, 1, 25), FLEA_4(Sort.ALL, 4, 25),
    /** To a shine in no time. */ FAST_1(Sort.ALL, 1, 30), /** The great scrub. */ GREAT_1(Sort.ALL, 1, 30), DOG_2(Sort.ALL, 2, 30),
    ROW_4(Sort.ONCE, 4, 40), SHINE_6(Sort.RUN, 6, 40), DAY_2(Sort.RUN, 2, 40),
    /** The cat, without making it laugh. */ CALM_1(Sort.ALL, 1, 50), /** The last guest of a day, to a shine. */ BOSS_1(Sort.ALL, 1, 50), FAST_3(Sort.RUN, 3, 50),
    /** Different guests in the book. */ KINDS_7(Sort.ONCE, 7, 60), DAY_3(Sort.RUN, 3, 60), SCORE_15000(Sort.RUN, 15_000, 60),
    ROW_8(Sort.ONCE, 8, 70), GREAT_3(Sort.RUN, 3, 70), FLEA_30(Sort.ALL, 30, 70), /** A day on which every guest shone. */ WHOLE_1(Sort.ALL, 1, 80),
    DAY_4(Sort.RUN, 4, 80), CRUST_200(Sort.ALL, 200, 80), KINDS_10(Sort.ONCE, 10, 90), ROW_12(Sort.ONCE, 12, 100),
    WHOLE_3(Sort.RUN, 3, 110), DAY_5(Sort.RUN, 5, 120), SCORE_60000(Sort.RUN, 60_000, 130), DAY_7(Sort.RUN, 7, 180)
}

/** Three goals at a time. What is done stays in its place until the next run begins (or `turn`). It is written as one line: `1;done (0 or 1),…;the open ones (-1: none left);how far each is (-1: no more in this run)`. */
class Goals(line: String = "") {
    private val done = IntArray(Goal.entries.size)
    private val open = IntArray(OPEN) { it }
    private val count = IntArray(OPEN)
    /** Done since this was last looked at. */
    val fresh = ArrayDeque<Goal>()

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, within: IntRange) = s.split(",").map { it.toIntOrNull() ?: -9 }.takeIf { it.size == n && it.all { v -> v in within } }
        if (p.size == 4 && p[0] == "1") {
            val d = numbers(p[1], done.size, 0..1); val o = numbers(p[2], OPEN, -1 until done.size); val c = numbers(p[3], OPEN, -1..Int.MAX_VALUE)
            // (All or nothing: a line that makes no sense is not half believed.)
            if (d != null && o != null && c != null && o.filter { it >= 0 }.let { it.toSet().size == it.size }) { d.forEachIndexed { i, v -> done[i] = v }; o.forEachIndexed { i, v -> open[i] = v }; 
                // (What is asked for may have been more when this was written: one that is still open is never further than just before its end.)
                c.forEachIndexed { i, v -> count[i] = if (o[i] >= 0 && d[o[i]] == 0) min(v, Goal.entries[o[i]].need - 1) else v }; if (o.any { it < 0 }) turn() }
        }
    }
    val line get() = "1;${done.joinToString(",")};${open.joinToString(",")};${count.joinToString(",")}"
    operator fun get(slot: Int): Goal? = open[slot].takeIf { it >= 0 }?.let { Goal.entries[it] }
    /** How far the one in this place is; -1: no more in this run. */
    fun far(slot: Int) = count[slot]
    fun has(g: Goal) = done[g.ordinal] == 1
    val finished get() = done.sum()
    val all get() = finished == done.size

    private fun set(g: Goal, to: (Int) -> Int) {
        val i = open.indexOf(g.ordinal); if (i < 0 || has(g) || count[i] < 0) return
        count[i] = to(count[i]).coerceAtMost(g.need); if (count[i] >= g.need) { done[g.ordinal] = 1; fresh += g }
    }
    fun add(g: Goal, n: Int = 1) = set(g) { it + n }
    fun top(g: Goal, n: Int) = set(g) { max(it, n) }
    /** It cannot be done in this run any more. */
    fun fail(g: Goal) { val i = open.indexOf(g.ordinal); if (i >= 0 && !has(g)) count[i] = -1 }
    /** A run begins. */
    fun begin() { turn(); for (i in open.indices) if (this[i]?.sort == Sort.RUN) count[i] = 0 }
    /** The next ones take the place of those that are done. Says which places changed. */
    fun turn(): List<Int> = open.indices.filter { i -> open[i] < 0 || done[open[i]] == 1 }.filter { i -> val was = open[i]; open[i] = done.indices.firstOrNull { done[it] == 0 && it !in open } ?: -1; count[i] = 0; open[i] != was }
    /** Lets one be, without its coins. */
    fun skip(slot: Int) { val g = this[slot] ?: return; done[g.ordinal] = 1; turn() }
    fun wipe() { done.fill(0); count.fill(0); for (i in open.indices) open[i] = i; fresh.clear() }
    companion object { const val OPEN = 3 }
}

/** Looks on while a run goes on, and counts what the goals ask for. `kinds`: how many different guests have been washed to a shine so far, in all runs. */
class Watch(private val goals: Goals, private val run: Run, private val kinds: () -> Int) {
    private var laughed = false
    /** Guests of this day who shone. */
    private var shone = 0
    fun see(e: Event) {
        when (e) {
            is Event.Seat -> laughed = false
            is Event.Piece -> { goals.add(Goal.CRUST_10); goals.add(Goal.CRUST_200) }
            is Event.Caught -> { goals.add(Goal.FLEA_4); goals.add(Goal.FLEA_30) }
            is Event.Giggle -> laughed = true
            is Event.Great -> { goals.add(Goal.GREAT_1); goals.add(Goal.GREAT_3) }
            is Event.Rinsed -> {
                if (e.mark != Mark.BAD) goals.add(Goal.WASH_3); scored()
                if (e.mark == Mark.PERFECT) {
                    shone++; goals.add(Goal.SHINE_1); goals.add(Goal.SHINE_6); for (g in listOf(Goal.ROW_2, Goal.ROW_4, Goal.ROW_8, Goal.ROW_12)) goals.top(g, e.row); if (e.fast) { goals.add(Goal.FAST_1); goals.add(Goal.FAST_3) }
                    val who = run.body.guest; if (who == Guest.DOG) goals.add(Goal.DOG_2); if (who == Guest.CAT && !laughed) goals.add(Goal.CALM_1); if (who.boss) goals.add(Goal.BOSS_1); goals.top(Goal.KINDS_7, kinds()); goals.top(Goal.KINDS_10, kinds())
                }
            }
            is Event.DayOver -> { for (g in listOf(Goal.DAY_1, Goal.DAY_2, Goal.DAY_3, Goal.DAY_4, Goal.DAY_5, Goal.DAY_7)) goals.top(g, e.day); if (shone >= Rules.DAY) { goals.add(Goal.WHOLE_1); goals.add(Goal.WHOLE_3) }; shone = 0; scored() }
            is Event.Lost -> scored()
            else -> Unit
        }
    }
    private fun scored() { goals.top(Goal.SCORE_15000, run.score); goals.top(Goal.SCORE_60000, run.score) }
}
