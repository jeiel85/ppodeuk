package com.jeiel85.ppodeuk.view

/** What the game asks of whatever it runs on. */
interface Host {
    val version: String
    val trade: Trade
    fun read(name: String): String
    fun write(name: String, value: String)
    fun open(url: String)
    fun knock(ms: Int, strength: Float)
    /** Leaves the game (the back key on the title). */
    fun leave()
    /** Told what happens, in a build that can be debugged (for tools/play.py). */
    fun tell(words: String) {}
    /** Whether anybody reads what `tell` is given. Where nobody does, it is not even put together (that was done with every picture). */
    val heard: Boolean get() = false
}

/** Ads, and the one thing sold: having none. */
interface Trade {
    /** Whether the ads are bought off. */
    val free: Boolean
    /** Whether an ad that gives something can be shown now. */
    val ready: Boolean
    /** Shows one; `then` is told whether it was watched to its reward. */
    fun watch(then: (Boolean) -> Unit)
    /** A run was played to its end. */
    fun finished()
    /** Between two runs: an ad if one is due, then `then`. */
    fun between(then: () -> Unit)
    /** What the button that takes the ads away says, and whether it can be pressed. */
    val offer: String
    val open: Boolean
    fun buy()
    fun restore()
}

/** Where there is no shop and there are no ads. */
class Bare(override val version: String = "", private val quiet: Boolean = true) : Host {
    private val kept = HashMap<String, String>()
    override val trade = object : Trade {
        override val free = false; override val ready = true
        override fun watch(then: (Boolean) -> Unit) = then(true)
        override fun finished() {}; override fun between(then: () -> Unit) = then()
        override val offer = "2,500원"; override val open = true; override fun buy() {}; override fun restore() {}
    }
    override fun read(name: String) = kept[name].orEmpty()
    override fun write(name: String, value: String) { kept[name] = value }
    override fun open(url: String) { if (!quiet) println(url) }
    override fun knock(ms: Int, strength: Float) {}
    override fun leave() {}
}
