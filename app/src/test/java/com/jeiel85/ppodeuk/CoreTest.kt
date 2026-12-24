package com.jeiel85.ppodeuk

import com.jeiel85.ppodeuk.core.CLOTH
import com.jeiel85.ppodeuk.core.PICTURES
import com.jeiel85.ppodeuk.core.SIDE
import com.jeiel85.ppodeuk.core.STAINS_FROM
import com.jeiel85.ppodeuk.core.Scrub
import com.jeiel85.ppodeuk.core.Thing
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

class CoreTest {
    /** The cloth drawn over the whole picture once, row by row, a touch every half cell as a hand would give. */
    private fun wipe(scrub: Scrub) { var y = .75f; while (y < SIDE) { var x = 0f; while (x <= SIDE) { scrub.rub(x, y); x += .5f }; y += 1.5f } }
    private fun wet(scrub: Scrub) { var y = 2f; while (y < SIDE) { var x = 2f; while (x < SIDE) { scrub.spray(x, y); x += 4f }; y += 4f } }
    private fun unclean(scrub: Scrub) = scrub.thing.own.count { !scrub.clean(it) }

    @Test fun `every picture is a thing with dirt on it and nowhere else`() {
        assertTrue(PICTURES.size >= 6); assertEquals(PICTURES.size, PICTURES.map { it.name }.toSet().size)
        for (number in 1..PICTURES.size * 2 + 3) {
            val thing = Thing(number)
            assertEquals(SIDE * SIDE / 4, thing.picture.mask.length); assertTrue("${thing.name} covers ${thing.cells} cells", thing.cells in 350..1900)
            assertTrue(thing.picture.ground in 0..0xFFFFFF)
            for (i in 0 until SIDE * SIDE) {
                if (thing.mask[i]) assertTrue("dust on every cell of ${thing.name}", thing.dust[i] in 110..230) else { assertEquals(0, thing.dust[i]); assertEquals(0, thing.grime[i]) }
                assertTrue(thing.grime[i] in 0..255)
            }
            assertEquals(number >= STAINS_FROM, thing.grime.any { it > 0 })
            // The same number is the same thing with the same dirt; the next number is not.
            val again = Thing(number); assertTrue(thing.dust.contentEquals(again.dust) && thing.grime.contentEquals(again.grime))
            assertEquals(thing.picture, Thing(number + PICTURES.size).picture); assertEquals(Thing(number).round + 1, Thing(number + PICTURES.size).round)
        }
        assertFalse(Thing(1).dust.contentEquals(Thing(PICTURES.size + 1).dust))
        // Later rounds carry more stain than the first time round.
        assertTrue(Thing(STAINS_FROM + PICTURES.size * 3).grime.count { it > 0 } > Thing(STAINS_FROM).grime.count { it > 0 })
    }

    @Test fun `the cloth takes dust off within its reach, most in the middle`() {
        val scrub = Scrub(Thing(1)); val thing = scrub.thing
        val at = thing.own.maxBy { i -> thing.own.count { hypot((it % SIDE - i % SIDE).toDouble(), (it / SIDE - i / SIDE).toDouble()) < 5 } }
        val x = at % SIDE + .5f; val y = at / SIDE + .5f
        assertEquals(0, scrub.percent); assertEquals(thing.cells, scrub.left); assertTrue(scrub.rub(x, y).isEmpty())
        for (i in 0 until SIDE * SIDE) {
            val far = hypot((i % SIDE + .5f - x).toDouble(), (i / SIDE + .5f - y).toDouble()); val off = thing.dust[i] - scrub.dust[i]
            if (!thing.mask[i] || far >= CLOTH) assertEquals(0, off) else assertTrue("a cell $far away lost $off", off in 4..26)
        }
        assertEquals(26, thing.dust[at] - scrub.dust[at])
        // Kept on one spot the cloth wears it clean, and says which cells came clean.
        val came = HashSet<Int>(); repeat(60) { came += scrub.rub(x, y) }
        assertTrue(at in came); assertTrue(came.all { scrub.clean(it) }); assertEquals(thing.cells - came.size, scrub.left); assertFalse(scrub.dry)
        // Off the thing there is nothing to rub.
        val off = (0 until SIDE * SIDE).first { i -> thing.own.none { hypot((it % SIDE - i % SIDE).toDouble(), (it / SIDE - i / SIDE).toDouble()) < CLOTH + 1.5 } }
        val before = scrub.left; assertTrue(scrub.rub(off % SIDE + .5f, off / SIDE + .5f).isEmpty()); assertEquals(before, scrub.left)
    }

    @Test fun `a dusty thing comes clean under the cloth alone`() {
        for (number in 1 until STAINS_FROM) {
            val scrub = Scrub(Thing(number)); var passes = 0; var last = 0
            while (!scrub.done) { wipe(scrub); passes++; assertTrue(scrub.percent >= last); last = scrub.percent; assertEquals(unclean(scrub), scrub.left); assertTrue("pass $passes", passes < 8) }
            assertEquals(100, scrub.percent); assertNull(scrub.hint()); assertTrue(scrub.help().isEmpty())
            assertTrue(scrub.dust.all { it == 0 } && scrub.wet.all { it == 0 })
            // One stroke clears the line it is drawn along, only thins the dust at the edge of its reach, and leaves the rest alone.
            // (The rows of wipe() lie closer than the cloth is wide, so a whole wipe may well clean a thing in one go: that is no measure of a stroke.)
            val one = Scrub(Thing(number)); val thing = one.thing; val row = thing.own[thing.cells / 2] / SIDE
            var x = -4f; while (x <= SIDE + 4) { one.rub(x, row + .5f); x += .5f }
            for (i in thing.own) when (kotlin.math.abs(i / SIDE - row)) {
                0 -> assertTrue("on the line", one.clean(i))
                3 -> assertTrue("at the edge ${one.dust[i]} of ${thing.dust[i]}", one.dust[i] in 1 until thing.dust[i])
                in 4..SIDE -> assertEquals(thing.dust[i], one.dust[i])
            }
            assertTrue(one.percent in 1..60)
        }
    }

    @Test fun `a stain stays while it is dry, comes off wet, and the wet is wiped dry`() {
        val thing = Thing(STAINS_FROM + 2); val scrub = Scrub(thing); val stained = thing.own.count { thing.grime[it] > 0 }
        assertTrue(stained in 20 until thing.cells)
        repeat(10) { wipe(scrub) }
        // The cloth alone took all the dust and no stain.
        assertTrue(scrub.dust.all { it == 0 }); assertTrue(scrub.grime.contentEquals(thing.grime)); assertEquals(stained, scrub.left); assertFalse(scrub.done); assertTrue(scrub.percent in 1..99)
        val on = thing.own.first { thing.grime[it] > 0 }; scrub.rub(on % SIDE + .5f, on / SIDE + .5f); assertTrue(scrub.dry)
        // Sprayed, every cell of the thing is wet, the clean ones too: they count as not clean until wiped.
        wet(scrub); assertTrue(thing.own.all { scrub.wet[it] > 0 }); assertEquals(thing.cells, scrub.left); assertEquals(0, scrub.percent)
        var passes = 0; while (!scrub.done) { wipe(scrub); passes++; assertEquals(unclean(scrub), scrub.left); assertTrue("pass $passes", passes < 30) }
        assertFalse(scrub.dry); assertTrue(scrub.grime.all { it == 0 } && scrub.wet.all { it == 0 })
        // A puff on a clean thing wets it again, and only the thing.
        val wetted = scrub.spray(on % SIDE + .5f, on / SIDE + .5f); assertTrue(wetted > 20); assertEquals(wetted, scrub.left); assertEquals(0, scrub.spray(on % SIDE + .5f, on / SIDE + .5f))
        assertTrue((0 until SIDE * SIDE).all { thing.mask[it] || scrub.wet[it] == 0 })
    }

    @Test fun `the helping hand goes where most is left and finishes any thing`() {
        for (number in listOf(1, STAINS_FROM, PICTURES.size, PICTURES.size * 2 + 4)) {
            val scrub = Scrub(Thing(number)); val random = Random(number); var helps = 0
            repeat(300) { if (random.nextInt(4) == 0) scrub.spray(random.nextFloat() * SIDE, random.nextFloat() * SIDE) else scrub.rub(random.nextFloat() * SIDE, random.nextFloat() * SIDE) }
            assertEquals(unclean(scrub), scrub.left)
            while (!scrub.done) {
                val at = scrub.hint(); assertNotNull(at); assertFalse(scrub.clean(at!!)); val before = scrub.left
                val came = scrub.help(); assertTrue(at in came); assertTrue(came.all { scrub.clean(it) }); assertEquals(before - came.size, scrub.left); helps++
                assertTrue("help $helps", helps < 400)
            }
            assertEquals(100, scrub.percent); assertNull(scrub.hint())
        }
    }

    @Test fun `what is written down brings the thing back as it was, and nothing else is believed`() {
        val scrub = Scrub(Thing(7)); wipe(scrub); scrub.spray(20f, 24f); scrub.rub(21f, 24f); val log = scrub.log
        val back = Scrub(Thing(7), log)
        assertTrue(back.dust.contentEquals(scrub.dust) && back.grime.contentEquals(scrub.grime) && back.wet.contentEquals(scrub.wet)); assertEquals(scrub.left, back.left); assertEquals(log, back.log)
        assertTrue(back.left in 1 until back.thing.cells)
        val fresh = Scrub(Thing(7)).log
        // Another thing's record, a cut one, nonsense, and one dirtier than the thing ever was: each gives the thing as new.
        val body = log.substringAfterLast(';')
        val dirtier = "1;7;" + java.util.Base64.getEncoder().encodeToString(java.util.Base64.getDecoder().decode(Scrub(Thing(7)).log.substringAfterLast(';')).also { it[0] = 255.toByte() })
        for (bad in listOf("", "1;8;$body", "2;7;$body", "1;7;" + body.dropLast(8), "1;7;***", "1;7", "7;$body", dirtier)) assertEquals("\"${bad.take(12)}\"", fresh, Scrub(Thing(7), bad).log)
        val done = Scrub(Thing(1)); while (!done.done) done.help()
        assertTrue(Scrub(Thing(1), done.log).done)
    }

    @Test fun `every thing on the shelf can be cleaned by hand`() {
        for (number in 1..PICTURES.size + 2) {
            val scrub = Scrub(Thing(number)); var passes = 0
            while (!scrub.done) {
                // As one would: wipe, and where the cloth slides over a dry stain, spray and wipe again.
                wipe(scrub); passes++
                if (!scrub.done && scrub.thing.own.any { scrub.grime[it] > 0 && scrub.wet[it] == 0 }) wet(scrub)
                assertTrue("${scrub.thing.name}: pass $passes, ${scrub.left} left", passes < 40)
            }
        }
    }
}
