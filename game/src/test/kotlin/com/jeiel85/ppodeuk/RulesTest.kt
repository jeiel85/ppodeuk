package com.jeiel85.ppodeuk

import com.jeiel85.ppodeuk.core.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout

class RulesTest {
    /** (A guest who never stops laughing must not hang the check.) */
    @get:Rule val patience: Timeout = Timeout.seconds(120)
    private val shape = Shape.plain()
    /** Rubs everything to and fro, line by line, so many times. */
    private fun Run.scour(times: Int = 1, step: Float = .5f) = repeat(times) { var y = .2f; var k = 0; while (y < Rules.TALL && phase == Phase.WASH) { val a = if (k % 2 == 0) .2f else 7.8f; rub(a, y, 8 - a, y); y += step; k++ } }
    /** A shift whose first guest is the pig: no fleas, nowhere ticklish. */
    private val pig = (1..200).first { Run(it).body.guest == Guest.PIG }
    /** A shift played by a good hand until this comes about. */
    private fun played(seed: Int, until: (Run) -> Boolean): Run { val r = Run(seed); val p = Player(Bot.SKILLED, seed); var n = 0; while (!until(r) && !r.lost && n++ < 20_000) { p.step(r, 1f / 60); r.step(1f / 60) }; return r }
    private fun run(vararg t: Trick, seed: Int = pig) = Run(seed, tricks = IntArray(Trick.entries.size).also { a -> t.forEach { a[it.ordinal]++ } })

    @Test fun `a guest comes dirty all over, the same for the same seed`() { for (g in Guest.entries) { val a = Body(g, shape, 7, 1.2f); val b = Body(g, shape, 7, 1.2f); assertArrayEquals(a.dirt, b.dirt, 0f); assertArrayEquals(a.piece, b.piece); assertEquals(0f, a.shine, 0f); assertEquals(g.fleas, a.fleas.size); if (g.crust > .3f) assertTrue(a.piece.any { it >= 0 }); for (i in a.dirt.indices) if (!shape.cells[i]) assertTrue(a.dirt[i] == 0f && a.stain[i] == 0f && a.piece[i] == -1) } }
    @Test fun `rubbing cleans, and only where the towel goes`() { val r = run(); r.rub(1.5f, 6f, 6.5f, 6f); r.rub(6.5f, 6f, 1.5f, 6f); r.rub(1.5f, 6f, 6.5f, 6f); assertTrue(r.shine in .02f..0.35f); val b = r.body; for (i in b.dirt.indices) if (shape.cells[i] && b.clean(i)) assertEquals(6f, (i / Rules.COLS + .5f) * Rules.CELL, .75f) }
    @Test fun `a stain needs suds`() { val b = Body(Guest.OCTOPUS, shape, 3, 1f); val i = b.stain.indices.first { b.stain[it] > 0f }; val was = b.stain[i]; val x = (i % Rules.COLS + .5f) * Rules.CELL; val y = (i / Rules.COLS + .5f) * Rules.CELL; b.rub(x - .1f, y, x + .1f, y, .72f, 1f, 1f, 1f) { _, _, _ -> }; assertEquals(was, b.stain[i], 0f); repeat(12) { b.rub(x - .7f, y, x + .7f, y, .72f, 1f, 1f, 1f) { _, _, _ -> } }; assertTrue(b.clean(i)) }
    @Test fun `crust falls in whole pieces`() { val b = Body(Guest.STONE, shape, 3, 1f); val p = b.piece.first { it >= 0 }; val cells = b.piece.indices.filter { b.piece[it] == p }; val i = cells[cells.size / 2]; val x = (i % Rules.COLS + .5f) * Rules.CELL; val y = (i / Rules.COLS + .5f) * Rules.CELL; var fell = 0; var n = 0; while (b.piece[i] >= 0 && n++ < 40) b.rub(x - .5f, y, x + .5f, y, .72f, 1f, 1f, 1f) { _, _, m -> fell = maxOf(fell, m) }; assertTrue(cells.all { b.piece[it] == -1 }); assertTrue(fell > 0) }
    @Test fun `everything can be washed off everybody`() { for (g in Guest.entries) { val b = Body(g, shape, 9, 1.75f); var n = 0; while (b.shine < 1f && n++ < 60) { var y = .1f; while (y < Rules.TALL) { b.rub(0f, y, 8f, y, .72f, 1f, 1f, 1f) { _, _, _ -> }; y += .4f } }; assertEquals("$g", 1f, b.shine, 0f) } }
    @Test fun `the bucket pays by the shine`() { val a = run(); a.rinse(); assertEquals(0, a.washed); assertTrue(a.warmth < 1f); assertEquals(Phase.SPLASH, a.phase); val b = run(); while (b.shine < .97f && b.phase == Phase.WASH) { b.scour(); b.step(.05f) }; b.rinse(); assertEquals(1, b.perfects); assertEquals(1, b.row); assertTrue(b.score >= 300) }
    @Test fun `all clean, the bucket comes by itself`() { val r = run(); var n = 0; while (r.phase == Phase.WASH && n++ < 60) { r.scour(step = .4f); r.step(1f / 60) }; assertEquals(Phase.SPLASH, r.phase); assertEquals(1, r.perfects) }
    @Test fun `after four guests a day is over`() { val r = played(3) { it.phase == Phase.REST }; assertEquals(Phase.REST, r.phase); assertEquals(4, r.number); r.add(r.offers().first()); r.next(); assertEquals(5, r.number); assertEquals(2, r.day) }
    @Test fun `the water cools and the shift ends, once it can be warmed again`() { val r = run(); repeat(6000) { r.step(.01f) }; assertTrue(r.lost); assertTrue(r.events.last() is Event.Lost); r.revive(); assertEquals(Phase.WASH, r.phase); assertEquals(.7f, r.warmth, 0f) }
    @Test fun `ticklish guests laugh when rubbed too long in one place`() { val r = Run(2); while (r.body.tickles.isEmpty()) r.skip(r.number + 1); val t = r.body.tickles[0]; r.events.clear(); repeat(6) { r.rub(t.x - .5f, t.y, t.x + .5f, t.y) }; assertTrue(r.events.any { it is Event.Giggle }); assertTrue(r.giggling > 0f) }
    @Test fun `fleas are caught by the towel, and count against the shine`() { val r = Run(2); while (r.body.fleas.isEmpty()) r.skip(r.number + 1); val f = r.body.fleas[0]; r.rub(f.x - .2f, f.y, f.x + .2f, f.y); assertTrue(f.gone); assertTrue(r.coins >= 2) }
    @Test fun `ducks wash by themselves`() { val r = run(Trick.DUCK, Trick.DUCK); r.skip(2); repeat(500) { r.step(1f / 60) }; assertTrue(r.shine > .1f) }
    @Test fun `enough shine brings the great scrub`() { val r = played(3) { if (it.phase == Phase.REST) it.next(); it.great > 0f }; assertTrue(r.events.any { it is Event.Great }); assertTrue(r.reach > 1f) }

    @Test fun `better players wash more guests`() {
        fun median(b: Bot, runs: Int): Int { var time = 0; val all = (1..runs).map { Player(b, it).play(Run(it * 31), 80) }.sorted(); println("bal $b ${all.first()} ${all[runs / 4]} ${all[runs / 2]} ${all[runs * 3 / 4]} ${all.last()}"); return all[runs / 2] }
        val m = median(Bot.MASH, 20); val c = median(Bot.CASUAL, 30); val s = median(Bot.SKILLED, 20); assertTrue("$m $c $s", m in 0..3 && c in 9..18 && s in 18..40 && s > c + 4)
    }
}
