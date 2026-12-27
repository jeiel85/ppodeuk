package com.jeiel85.ppodeuk.view

/** What is heard and felt. The play field knows only this. */
interface Feel {
    /** A sound by its name (assets/sound), so loud, so high (1 as it was made). */
    fun sound(name: String, volume: Float = 1f, pitch: Float = 1f)
    /** A sound that goes on for as long as it is wanted (volume 0: no more). */
    fun hold(name: String, volume: Float, pitch: Float = 1f)
    /** A shake of the hand: so many thousandths of a second, so strong (0 to 1). */
    fun knock(ms: Int, strength: Float)
}
object Still : Feel { override fun sound(name: String, volume: Float, pitch: Float) {}; override fun hold(name: String, volume: Float, pitch: Float) {}; override fun knock(ms: Int, strength: Float) {} }
