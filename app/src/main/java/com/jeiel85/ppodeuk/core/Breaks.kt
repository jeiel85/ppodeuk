package com.jeiel85.ppodeuk.core

/**
 * When a full-screen ad may come between two games: not before so many games were played to their end since the game was opened,
 * and not sooner than so many seconds after the last one. (Whether there are ads at all is not asked here.)
 */
class Breaks(private val first: Int = 2, private val apart: Int = 150) {
    private var played = 0
    private var last = -1L

    /** A game was played to its end. */
    fun finished() { played++ }
    /** Whether an ad may be shown now, at `now` seconds on a clock that only goes forward. */
    fun due(now: Long) = played >= first && (last < 0 || now - last >= apart)
    /** One was shown. */
    fun shown(now: Long) { last = now }
}
