package com.jeiel85.ppodeuk

import com.jeiel85.ppodeuk.view.commas
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

/** What is written for a number is what String.format writes for it. */
class NumbersTest {
    @Test fun commasAsFormatPutsThem() {
        val some = (-1200..1200).map { it.toLong() } + (3..18).flatMap { k -> val t = (1..k).fold(1L) { a, _ -> a * 10 }; listOf(t - 1, t, t + 1, -t, t * 7 + 305) } + listOf(Int.MAX_VALUE.toLong(), Int.MIN_VALUE.toLong(), Long.MAX_VALUE, Long.MIN_VALUE)
        for (n in some) assertEquals("%,d".format(Locale.ROOT, n), commas(n))
        assertEquals("1,234,567", commas(1234567))
    }
}
