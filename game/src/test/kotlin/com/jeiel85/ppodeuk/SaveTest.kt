package com.jeiel85.ppodeuk

import com.jeiel85.ppodeuk.core.*
import com.jeiel85.ppodeuk.view.Words
import org.junit.Assert.*
import org.junit.Test

class SaveTest {
    private val full = "3;48700;17;9;314;1,0,2,1,0;1,1,0,0,0,0;1;41,12,8,0,17,3,0,22,5,0,1,2;8"
    @Test fun `what is written is read again`() { val s = Save(full); assertEquals(full, s.line); assertEquals(48700, s.best); assertEquals(17, s.guests); assertEquals(314, s.coins); assertEquals(8, s.row); assertEquals(2, s[Gear.RADIO]); assertEquals(Towel.GOURD, s.towel); assertTrue(s.has(Towel.GOURD)); assertEquals(41, s.met[Guest.PIG.ordinal]) }
    @Test fun `nonsense begins anew`() { val new = Save().line; for (l in listOf("", "3", "1;2;0,0,0,0", full.replace("3;48700", "3;-1"), full.replace("1,0,2,1,0", "9,0,2,1,0"), full.replace(";1;41", ";2;41"), full.replace("1,1,0,0,0,0", "0,1,0,0,0,0"), full.dropLast(2), "$full;1")) assertEquals(l, new, Save(l).line) }
    @Test fun `gear is bought step by step`() { val s = Save(); val g = Gear.BOILER; assertFalse(s.buy(g)); s.earn(1000); assertTrue(s.buy(g)); assertEquals(1000 - g.cost(0), s.coins); assertTrue(s.buy(g)); assertTrue(s.buy(g)); assertFalse(s.buy(g)); assertEquals(3, s[g]) }
    @Test fun `a towel is bought once and used`() { val s = Save(); s.use(Towel.MITT); assertEquals(Towel.GREEN, s.towel); s.earn(600); assertTrue(s.buy(Towel.MITT)); assertEquals(Towel.MITT, s.towel); assertEquals(0, s.coins); assertFalse(s.buy(Towel.MITT)); s.use(Towel.GREEN); assertEquals(Towel.GREEN, s.towel) }
    @Test fun `only more is a record`() { val s = Save(); assertFalse(s.note(100, 5, 3)); assertFalse(s.note(100, 4, 6)); assertTrue(s.note(101, 1, 2)); assertEquals(101, s.best); assertEquals(5, s.guests); assertEquals(6, s.row); assertEquals(3, s.runs) }
    @Test fun `wiping forgets all`() { val s = Save(full); s.wipe(); assertEquals(Save().line, s.line) }
    @Test fun `gear and towel count in a run`() { val g = IntArray(Gear.entries.size); g[Gear.START.ordinal] = 2; g[Gear.RADIO.ordinal] = 1; val r = Run(5, { Shape.plain() }, g, Towel.STONE); assertEquals(3, r.tricks.sum()); assertTrue(r[Trick.BRUSH] >= 1); assertEquals(.30f, r.glow, 0f); assertTrue(r.events.isEmpty()) }
    @Test fun `the first guest of somebody new is washed in peace`() { val r = Run(5, first = true); assertEquals(Guest.PIG, r.body.guest); repeat(6000) { r.step(1f / 60) }; assertEquals(1f, r.warmth, 0f); assertEquals(Phase.WASH, r.phase); val o = Run(5); repeat(6000) { o.step(1f / 60) }; assertTrue(o.lost) }
    @Test fun `ads leave room between them`() { val b = Breaks(2, 1000); assertFalse(b.due(5000)); b.finished(); assertFalse(b.due(5000)); b.finished(); assertTrue(b.due(5000)); b.shown(5000); b.finished(); b.finished(); assertFalse(b.due(5500)); assertTrue(b.due(6001)) }

    @Test fun `a run goes on just as it stood`() {
        var rests = 0; var lost = 0; var crusts = 0; var fleas = 0; var lines = 0
        for (seed in 1..9) {
            val r = Run(seed, gear = IntArray(Gear.entries.size) { minOf(seed % 3, Gear.entries[it].most) }, towel = Towel.entries[seed % Towel.entries.size], first = seed % 2 == 0); val who = Player(if (seed % 3 == 0) Bot.MASH else Bot.CASUAL, seed); var n = 0
            fun same(): Run {
                lines++; val q = Run.read(r.line)!!; val a = r.body; val b = q.body; assertEquals("written once more it is the same", r.line, q.line); assertEquals(r.shine, q.shine, 0f); assertEquals(r.would, q.would); assertEquals(r.reach, q.reach, 0f); assertEquals(r.times, q.times); for (t in Trick.entries) assertEquals(r[t], q[t])
                for (i in a.dirt.indices) if (a.shape.cells[i]) { assertEquals(a.clean(i), b.clean(i)); assertEquals(a.dirt[i], b.dirt[i], .0051f); assertEquals(a.stain[i], b.stain[i], .0051f); assertEquals(a.suds[i], b.suds[i], .0051f); assertEquals(a.piece[i], b.piece[i]) }
                assertEquals(a.holds, b.holds); assertEquals(a.whole, b.whole); assertEquals(a.fleas.map { listOf(it.x, it.y, it.gone) }, b.fleas.map { listOf(it.x, it.y, it.gone) }); assertEquals(a.tickles.map { listOf(it.x, it.y, it.r, it.filled) }, b.tickles.map { listOf(it.x, it.y, it.r, it.filled) }); assertEquals("the same dice every time", q.offers(), Run.read(r.line)!!.offers()); return Run.read(r.line)!!
            }
            while (!r.lost && r.number < 17 && n++ < 30_000) {
                if (r.phase == Phase.REST) { rests++; same(); r.offers().firstOrNull()?.let(r::add); val q = same(); r.next(); q.next(); assertEquals(r.number, q.number); assertEquals(r.warmth, q.warmth, 0f) }
                who.step(r, 1f / 60); r.step(1f / 60); r.events.clear(); if (n % 211 == 0) { if (r.body.piece.any { it >= 0 } && r.shine > .1f) crusts++; if (r.body.fleasLeft > 0) fleas++; val q = same(); if (r.phase == Phase.SPLASH) { q.step(1f / 60); assertEquals(if (Rules.boss(r.number)) Phase.REST else Phase.WASH, q.phase); assertEquals(if (Rules.boss(r.number)) r.number else r.number + 1, q.number) } }
            }
            if (r.lost) { lost++; val q = same(); q.revive(); assertEquals(Phase.WASH, q.phase); assertEquals(.7f, q.warmth, 0f) }
        }
        assertTrue("rests $rests", rests > 8); assertTrue("lost $lost", lost > 2); assertTrue("crusts $crusts", crusts > 5); assertTrue("fleas $fleas", fleas > 5); assertTrue("lines $lines", lines > 100)
    }
    @Test fun `a line of a run that makes no sense is not believed`() {
        val good = Run(7).also { r -> repeat(90) { r.rub(1f, 2f + it * .05f, 7f, 2f + it * .05f); r.step(1f / 60) } }.line; assertNotNull(Run.read(good)); val p = good.split(";"); assertTrue(p[28].length > 1000)
        fun with(i: Int, v: String) = p.toMutableList().also { it[i] = v }.joinToString(";")
        for (bad in listOf("", "x", "$good;1", with(0, "2"), with(2, "9"), with(2, "3"), with(3, "0"), with(3, "4"), with(4, "-1"), with(12, "3"), with(13, "99"), with(15, "0"), with(15, "2"), with(15, "NaN"), with(17, "1.5"), with(21, "0"), with(21, p[21].replaceFirst("0", "99")), with(22, p[22] + ",0"), with(23, "0"), with(25, p[25] + ",1,1"), with(26, "1,1,0,0,0/1,1,0,0,0"), with(28, ""), with(28, p[28].drop(1)), with(28, "|" + p[28].drop(1)))) assertNull(bad.take(200), Run.read(bad))
    }

    @Test fun `goals are counted, paid once, and make room for the next`() {
        val g = Goals(); val all = Goal.entries; assertEquals(all.take(Goals.OPEN), (0 until Goals.OPEN).map { g[it] })
        fun open(s: Sort): Int { while (true) { val i = (0 until Goals.OPEN).firstOrNull { g[it]?.sort == s && g[it]!!.need > 2 }; if (i != null) return i; g.skip((0 until Goals.OPEN).first { g[it] != null }) } }
        val i = open(Sort.ALL); val a = g[i]!!; g.add(a, a.need - 1); assertEquals(a.need - 1, g.far(i)); assertTrue("skipping pays nothing", g.fresh.isEmpty()); g.add(a); assertEquals(listOf(a), g.fresh.toList()); g.add(a, 50); assertEquals("only once", 1, g.fresh.size); assertEquals("stays until the run is over", a, g[i])
        val closed = all.last(); g.top(closed, closed.need); assertFalse("one that is not open does not count", g.has(closed)); g.begin(); assertNotEquals(a, g[i]); assertEquals(0, g.far(i)); assertTrue(g.turn().isEmpty())
        val j = open(Sort.RUN); val b = g[j]!!; g.top(b, 2); g.top(b, 1); assertEquals(2, g.far(j)); g.begin(); assertEquals("anew in every run", 0, g.far(j)); g.fail(b); g.top(b, b.need); assertFalse("given away in this run", g.has(b)); assertEquals(-1, Goals(g.line).far(j)); g.begin(); g.top(b, b.need); assertTrue(g.has(b))
        val k = open(Sort.ONCE); val c = g[k]!!; g.top(c, c.need - 1); g.begin(); assertEquals("the most at a time stays", c.need - 1, g.far(k))
    }
    @Test fun `goals are kept, and a line of them that makes no sense is not believed`() {
        val g = Goals(); val a = g[0]!!; val b = g[1]!!; g.top(a, a.need - 1); g.top(b, b.need); val again = Goals(g.line); assertEquals(g.line, again.line); assertTrue(again.has(b)); assertEquals(a.need - 1, again.far(0)); assertEquals(1, again.finished)
        val none = Goals().line; val p = g.line.split(";"); for (bad in listOf("", "x", "2;" + p.drop(1).joinToString(";"), g.line + ";1", "1;1,1;${p[2]};${p[3]}", "1;${p[1]};0,0,1;${p[3]}", "1;${p[1]};0,1,99;${p[3]}", "1;${p[1]};${p[2]};0,-2,0", "1;${p[1]};${p[2]};0,0")) assertEquals("read: $bad", none, Goals(bad).line)
        val more = Goals("1;${p[1]};${p[2]};999999,${p[3].split(",").drop(1).joinToString(",")}"); assertEquals("asked for less than it was", a.need - 1, more.far(0)); assertFalse(more.has(a))
        while (!g.all) g.skip((0 until Goals.OPEN).first { g[it] != null }); val end = Goals(g.line); assertTrue(end.all); assertNull(end[0]); assertEquals(Goal.entries.size, end.finished); end.begin(); assertNull(end[0]); g.wipe(); assertEquals(none, g.line)
        assertEquals("each has words of its own", Goal.entries.size, Goal.entries.map(Words::goal).toSet().size)
    }

    @Test fun `the first goals come at once, the last ones only to who has learned to play`() {
        val new = (1..3).toList().parallelStream().map { w -> ArrayList<Int>().also { career(Bot.CASUAL, w, 4) { _, g, _ -> it += g.finished } } }.toList(); assertTrue("something in the first run: $new", new.all { it[0] >= 1 }); assertTrue("$new", new.sumOf { it.last() } >= 12); assertTrue("not all at once $new", new.all { it.last() < Goal.entries.size / 2 })
    }
}
