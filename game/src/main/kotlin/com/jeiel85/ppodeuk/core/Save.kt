package com.jeiel85.ppodeuk.core

/** What is bought with coins, for every shift to come. */
enum class Gear(val most: Int, private val price: Int, private val dearer: Int) {
    /** The water cools slower. */ BOILER(3, 80, 80), /** Dirt comes off faster. */ ARM(3, 70, 70), /** The great scrub is partly ready from the beginning. */ RADIO(2, 80, 90), /** Begins with something learned. */ START(2, 150, 200), /** More coins. */ PURSE(5, 60, 60);
    fun cost(level: Int) = price + dearer * level
}
/** The towels; each but the first comes with a trick. */
enum class Towel(val price: Int, val trick: Trick?) { GREEN(0, null), GOURD(200, Trick.SOAP), STONE(320, Trick.BRUSH), PINK(450, Trick.TOWEL), MITT(600, Trick.ARM), GOLD(800, Trick.DUCK) }

/** What is kept between shifts. It is written as one line: `3;best score;most guests;shifts;coins;gear,…;towels (0 or 1),…;the one in use;how often each guest was washed to a shine,…;longest row of perfect guests`. */
class Save(line: String = "") {
    var best = 0; private set
    var guests = 0; private set
    var runs = 0; private set
    var coins = 0; private set
    var row = 0; private set
    val gear = IntArray(Gear.entries.size)
    private val towels = IntArray(Towel.entries.size) { if (it == 0) 1 else 0 }
    var towel = Towel.GREEN; private set
    val met = IntArray(Guest.entries.size)

    init {
        val p = line.split(";")
        fun numbers(s: String, n: Int, most: (Int) -> Int) = s.split(",").map { it.toIntOrNull() ?: -1 }.takeIf { it.size == n && it.withIndex().all { (i, v) -> v in 0..most(i) } }
        if (p.size == 10 && p[0] == "3") {
            val whole = (p.subList(1, 5) + p[9]).map { it.toIntOrNull() ?: -1 }; val g = numbers(p[5], gear.size) { Gear.entries[it].most }; val b = numbers(p[6], towels.size) { 1 }; val u = p[7].toIntOrNull() ?: -1; val m = numbers(p[8], met.size) { Int.MAX_VALUE }
            // (All or nothing: a line that makes no sense is not half believed.)
            if (whole.all { it >= 0 } && g != null && b != null && m != null && b[0] == 1 && u in b.indices && b[u] == 1) { best = whole[0]; guests = whole[1]; runs = whole[2]; coins = whole[3]; row = whole[4]; g.forEachIndexed { i, v -> gear[i] = v }; b.forEachIndexed { i, v -> towels[i] = v }; m.forEachIndexed { i, v -> met[i] = v }; towel = Towel.entries[u] }
        }
    }
    operator fun get(g: Gear) = gear[g.ordinal]
    fun has(d: Towel) = towels[d.ordinal] == 1
    val line get() = "3;$best;$guests;$runs;$coins;${gear.joinToString(",")};${towels.joinToString(",")};${towel.ordinal};${met.joinToString(",")};$row"

    fun buy(g: Gear): Boolean { val l = this[g]; if (l >= g.most || coins < g.cost(l)) return false; coins -= g.cost(l); gear[g.ordinal]++; return true }
    fun buy(d: Towel): Boolean { if (has(d) || coins < d.price) return false; coins -= d.price; towels[d.ordinal] = 1; towel = d; return true }
    fun use(d: Towel) { if (has(d)) towel = d }
    fun earn(n: Int) { coins = (coins + n).coerceAtMost(9_999_999) }
    fun met(g: Guest) { met[g.ordinal] = (met[g.ordinal].toLong() + 1).coerceAtMost(9_999_999).toInt() }
    /** A shift is over. Says whether it brought more than any before. */
    fun note(score: Int, done: Int, longest: Int): Boolean { val more = runs > 0 && score > best; runs++; best = maxOf(best, score); guests = maxOf(guests, done); row = maxOf(row, longest); return more }
    fun wipe() { best = 0; guests = 0; runs = 0; coins = 0; row = 0; gear.fill(0); towels.fill(0); towels[0] = 1; towel = Towel.GREEN; met.fill(0) }
}
