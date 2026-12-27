package com.jeiel85.ppodeuk

import com.jeiel85.ppodeuk.core.*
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
}
