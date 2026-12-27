package com.jeiel85.ppodeuk.core

import kotlin.math.min
import kotlin.math.pow

/** The bathhouses: each for two days. */
enum class Place { TOWN, SPRING, KILN, SEA }

/** Who comes to be washed. `crust`: how much old dirt is baked on; `stain`: how much needs suds; `fleas`; `tickle`: ticklish spots. The bosses come last on every day. */
enum class Guest(val crust: Float, val stain: Float, val fleas: Int, val tickle: Int, val boss: Boolean = false) {
    PIG(.30f, .10f, 0, 0), DOG(.05f, .15f, 3, 0), CAT(.0f, .35f, 1, 2), TORTOISE(.65f, .15f, 0, 0), RACCOON(.0f, .60f, 0, 1), HIPPO(.40f, .30f, 0, 1), GOBLIN(.20f, .45f, 1, 1), OCTOPUS(.0f, .70f, 0, 2),
    TIGER(.45f, .45f, 4, 1, true), STONE(.95f, .20f, 0, 0, true), WHALE(.55f, .55f, 0, 2, true), DRAGON(.60f, .60f, 2, 2, true)
}

/** One of these is learned at the end of every day. */
enum class Trick(val most: Int) {
    /** 때수건: wider. */ TOWEL(3), /** 비누: more suds, stains give in sooner. */ SOAP(2), /** 돌솔: crust cracks sooner. */ BRUSH(2), /** 팔 힘: dirt comes off faster. */ ARM(3), /** 큰 바가지: the rinse takes little spots along. */ BUCKET(2), /** 바나나우유: guests pay more. */ MILK(2),
    /** 구운 달걀: more warmth for a perfect shine. */ EGG(2), /** 두꺼운 타일: the water cools slower. */ TILES(2), /** 깃털 손: ticklish spots bear more. */ FEATHER(1), /** 오리: a rubber duck that washes by itself. */ DUCK(3), /** 김: the great scrub lasts longer. */ STEAM(2), /** 단골: a row of perfect guests counts for more. */ REGULARS(2)
}

/** The numbers of the game. The place of a guest is COLS x ROWS cells, each CELL wide (8 x 10 in all). */
object Rules {
    const val COLS = 48; const val ROWS = 60; const val CELL = 1f / 6
    const val WIDE = COLS * CELL; const val TALL = ROWS * CELL
    /** Every so many guests a day is over; the last of them is a boss. */
    const val DAY = 4
    const val PERFECT = .97f; const val GOOD = .90f; const val FAIR = .75f
    const val TOWEL = .72f
    /** How long the splash of the bucket takes, and the guest's leaving. */
    const val SPLASH = 1.35f
    const val GREAT = 7f

    fun day(guest: Int) = (guest - 1) / DAY + 1
    fun place(day: Int) = Place.entries[(day - 1) / 2 % Place.entries.size]
    fun boss(guest: Int) = guest % DAY == 0
    /** How much of the warmth goes in a second. */
    fun cooling(guest: Int) = .048f * min(7f, 1.08f.pow(guest - 1))
    /** How thick the dirt lies. */
    fun thick(guest: Int) = min(1.75f, 1 + .035f * (guest - 1))
    fun warmth(mark: Mark, boss: Boolean) = when (mark) { Mark.PERFECT -> .36f; Mark.GOOD -> .24f; Mark.FAIR -> .10f; Mark.BAD -> -.05f } + if (boss && mark != Mark.BAD) .20f else 0f
    fun pay(mark: Mark) = when (mark) { Mark.PERFECT -> 300; Mark.GOOD -> 180; Mark.FAIR -> 80; Mark.BAD -> 0 }
    fun coins(got: Int, guests: Int, purse: Int) = ((got + guests * 3) * (1 + .2f * purse)).toInt()
}
enum class Mark { PERFECT, GOOD, FAIR, BAD }
