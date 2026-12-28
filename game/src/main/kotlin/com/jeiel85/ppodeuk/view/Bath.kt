package com.jeiel85.ppodeuk.view

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Interpolation
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.Disposable
import com.jeiel85.ppodeuk.core.Body
import com.jeiel85.ppodeuk.core.Event
import com.jeiel85.ppodeuk.core.Guest
import com.jeiel85.ppodeuk.core.Mark
import com.jeiel85.ppodeuk.core.Phase
import com.jeiel85.ppodeuk.core.Rules
import com.jeiel85.ppodeuk.core.Run
import com.jeiel85.ppodeuk.core.Shape
import com.jeiel85.ppodeuk.core.Towel
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** How guests are drawn: their picture, and on it the dirt, the crust and the suds as the rules know them, made fine by a shader. */
class Skin : Disposable {
    val shapes: List<Shape>
    private val shader = ShaderProgram(Gdx.files.internal("shader/body.vert"), Gdx.files.internal("shader/body.frag")).also { check(it.isCompiled) { it.log } }
    private val grit = Texture(Gdx.files.internal("gfx/grit.png"), true).also { it.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear); it.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat) }
    private val lather = Texture(Gdx.files.internal("gfx/foam.png"), true).also { it.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear); it.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat) }
    private val map = Pixmap(Rules.COLS, Rules.ROWS, Pixmap.Format.RGBA8888); private val lay = Texture(map).also { it.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) }
    private var of: Body? = null; private var seen = -1; private val near = IntArray(Rules.COLS * Rules.ROWS)
    /** Suds on their way down after the rinse. */
    private val ghost = FloatArray(Rules.COLS * Rules.ROWS); private var running = 0f

    init { val lines = Gdx.files.internal("gfx/guest.txt").readString().lines().filter { it.isNotBlank() }; shapes = List(Guest.entries.size) { Shape.read(lines.subList(it * Rules.ROWS, (it + 1) * Rules.ROWS)) } }
    fun rinse(b: Body) { for (i in ghost.indices) ghost[i] = max(b.suds[i], if (b.shape.cells[i]) .55f else 0f); running = 1f }
    fun step(dt: Float) { if (running > 0f) { running = max(0f, running - dt * 2.4f); seen = -1 } }
    private fun fill(b: Body) {
        if (of !== b) { of = b; seen = -1; for (i in near.indices) { near[i] = if (b.shape.cells[i]) i else { var best = -1; var d = 11; val c = i % Rules.COLS; val r = i / Rules.COLS; for (y in -3..3) for (x in -3..3) if (x * x + y * y < d && b.shape[c + x, r + y]) { d = x * x + y * y; best = (r + y) * Rules.COLS + c + x }; best } } }
        if (seen == b.turn) return; seen = b.turn; val p = map.pixels; p.clear()
        fun put(v: Float) { p.put((v.coerceIn(0f, 1f) * 255).toInt().toByte()) }
        for (i in near.indices) { val k = near[i]; if (k < 0) { p.putInt(0); continue }; val q = b.piece[k]; put(b.dirt[k] / 1.25f); put(b.stain[k] / 1.4f); put(if (q < 0) 0f else .5f + .5f * b.holds[q] / b.whole[q]); val above = k - Rules.COLS * ((1 - running) * 26).toInt(); put(max(b.suds[k] * (if (b.clean(k)) .42f else .8f), if (running > 0f && above >= 0) ghost[above] * min(1f, running * 1.6f) else 0f)) }
        p.flip(); lay.draw(map, 0, 0)
    }
    fun draw(kit: Kit, b: Body, x: Float, y: Float, w: Float, h: Float, turn: Float, flash: Float, hint: Float = 0f) {
        if (kit.grain >= 1f) { paint(kit, b, x, y, w, h, turn, flash, hint); return }
        val s = kit.batch; s.flush(); s.setBlendFunctionSeparate(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA); kit.over(kit.aside { paint(kit, b, x, y, w, h, turn, flash, hint) })
    }
    private fun paint(kit: Kit, b: Body, x: Float, y: Float, w: Float, h: Float, turn: Float, flash: Float, hint: Float) {
        fill(b); val s = kit.batch; s.flush(); s.shader = shader; lather.bind(3); grit.bind(2); lay.bind(1); Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0)
        shader.setUniformi("u_lay", 1); shader.setUniformi("u_grit", 2); shader.setUniformi("u_foam", 3); shader.setUniformf("u_flash", flash); shader.setUniformf("u_slide", (1 - running) * if (running > 0f) .5f else 0f); shader.setUniformf("u_hint", hint); shader.setUniformf("u_moss", if (b.guest in MOSSY) 1f else .12f)
        val c = STAINS[b.guest] ?: SOOT; shader.setUniformf("u_stain", c.r, c.g, c.b); kit.draw(kit.picture("guest${b.guest.ordinal}"), x, y, w, h, turn); s.flush(); s.shader = null
    }
    override fun dispose() { shader.dispose(); grit.dispose(); lather.dispose(); lay.dispose(); map.dispose() }
    private companion object { val MOSSY = listOf(Guest.TORTOISE, Guest.STONE, Guest.TIGER, Guest.DRAGON); val SOOT = Color.valueOf("26201D"); val STAINS = mapOf(Guest.PIG to Color.valueOf("4A2A17"), Guest.CAT to Color.valueOf("8E3A16"), Guest.DOG to Color.valueOf("4A3A20"), Guest.HIPPO to Color.valueOf("2F3B1C"), Guest.WHALE to Color.valueOf("1E3A2C"), Guest.DRAGON to Color.valueOf("4B1E12")) }
}

/** The bathhouse while the work goes on: the guest on the stool, the mitt under the finger, the bucket, and how warm the water still is. */
class Bath(private val kit: Kit, private val ui: Ui, private val feel: Feel, private val skin: Skin, val run: Run, private val towel: Towel) {
    /** Whether the player has played before. */
    var taught = false
    /** Without the score and the like at the top: something is being chosen there. */
    var bare = false
    /** Told of whoever leaves with a shine. */
    var shiny: (Guest) -> Unit = {}
    /** Seconds since the day was over or the water cold. */
    var done = 0f; private set
    /** How far fingers have rubbed. */
    var rubbed = 0f; private set
    private val bits = Bits(kit)
    private var time = 0f; private var seated = 0f; private var rinsed = 9f; private var last = Mark.BAD; private var gain = 0; private var fast = false
    private class Hand(var x: Float, var y: Float) { var angle = 0f; var push = 0f; var dx = 0f }
    private val hands = HashMap<Int, Hand>()
    private var speed = 0f; private var sinceSqueak = 0f; private var way = 0f; private var rolls = 0f; private var foam = 0f
    /** Rolls of dirt on the floor: where, how turned, how large, and when they came down. The bucket's water takes them along. */
    private val heap = ArrayList<FloatArray>()
    private var flash = 9f; private var shake = 0f; private var wobble = 0f; private var cold = 0f; private var warmth = run.warmth; private var shine = 0f; private var burst = 0f; private var lit = 0f
    private var shout = ""; private var shoutAgo = 9f; private var hint = ""; private var hintFor = 0f; private val toldOf = HashSet<String>()

    private val c get() = ui.w / 2
    private val z get() = min((ui.w - .9f) / Rules.WIDE, (ui.high - ui.low - 6.7f) / Rules.TALL)
    private val foot get() = ui.low + 3.25f + max(0f, ui.high - ui.low - 6.7f - Rules.TALL * z) * .34f
    private fun sx(x: Float) = c + (x - Rules.WIDE / 2) * z
    private fun sy(y: Float) = foot + (Rules.TALL - y) * z
    private fun ux(x: Float) = (x - c) / z + Rules.WIDE / 2
    private fun uy(y: Float) = Rules.TALL - (y - foot) / z

    fun fresh() { heap.clear(); done = 0f; seated = 0f; rinsed = 9f; hands.clear(); hear() }
    fun again() { done = 0f; hands.clear() }
    fun hush() { hands.clear(); feel.hold("rub", 0f); feel.hold("suds", 0f) }
    private fun caption(key: String, s: String, seconds: Float = 3.4f) { if (toldOf.add(key)) { hint = s; hintFor = seconds } }

    fun down(finger: Int, x: Float, y: Float) { if (hands.size < 2) hands[finger] = Hand(x, y) }
    fun drag(finger: Int, x: Float, y: Float) { val h = hands[finger] ?: return; move(h, x, y); rubbed += hypot(x - h.x, y - h.y) / z; run.rub(ux(h.x), uy(h.y), ux(x), uy(y)); h.x = x; h.y = y }
    fun up(finger: Int) { hands.remove(finger) }
    /** Where a bot's hand is (it rubs by itself). */
    fun show(x: Float, y: Float) { val h = hands.getOrPut(-1) { Hand(sx(x), sy(y)) }; move(h, sx(x), sy(y)); h.x = sx(x); h.y = sy(y) }
    private fun move(h: Hand, x: Float, y: Float) {
        val dx = x - h.x; val dy = y - h.y; val l = hypot(dx, dy); if (l < .002f) return; speed += l; h.push = min(1f, h.push + l * .4f); h.angle += (MathUtils.clamp(-dx * 26f, -24f, 24f) - h.angle) * min(1f, l * .8f)
        if (run.phase != Phase.WASH) return; val b = run.body; val i = b.at(ux(x), uy(y)); if (i < 0) return; val clean = b.clean(i)
        // Over what is clean already it squeaks, whenever the hand turns about.
        sinceSqueak += l; if (clean && ((dx * h.dx < 0f && sinceSqueak > .8f) || sinceSqueak > 3.4f)) { sinceSqueak = 0f; way = (way + 1) % 3; feel.sound("squeak${way.toInt()}", .34f + .3f * run.shine, .92f + .22f * run.shine) }; if (abs(dx) > .01f) h.dx = dx
        if (!clean) { rolls += l; if (rolls > .9f) { rolls = 0f; val s = MathUtils.random(.6f, 1.05f); bits.thing("rolls", x, y - .3f, MathUtils.random(-2.5f, 2.5f), MathUtils.random(0f, 3f), s, .8f, MathUtils.random(-300f, 300f)); if (heap.size < 46) heap += floatArrayOf(MathUtils.clamp(x + MathUtils.random(-1.6f, 1.6f), .5f, ui.w - .5f), foot + MathUtils.random(-.75f, .35f), MathUtils.random(360f), s, time + .55f) } }
        foam += l; if (foam > .9f) { foam = 0f; bits.dust(x, y, 1, 3f, Ink.PAPER, 1.1f) }
    }

    fun step(dt: Float) {
        time += dt; seated += dt; rinsed += dt; flash += dt; shoutAgo += dt; hintFor -= dt; if (hintFor < 0f) hint = ""; shake = max(0f, shake - dt * 3f); wobble = max(0f, wobble - dt * 1.4f); burst = max(0f, burst - dt * 2f)
        lit += ((if (run.great > 0f) 1f else 0f) - lit) * min(1f, dt * 5f); warmth += (run.warmth - warmth) * min(1f, dt * 7f); shine += (run.shine - shine) * min(1f, dt * 12f); cold += ((1 - run.warmth / .3f).coerceIn(0f, 1f) - cold) * min(1f, dt * 3f)
        if (run.phase == Phase.REST || run.phase == Phase.LOST) done += dt
        val v = speed / max(.001f, dt); speed = 0f; val on = run.phase == Phase.WASH; val u = min(1f, v / 26f); val sudsy = hands.values.firstOrNull()?.let { h -> run.body.at(ux(h.x), uy(h.y)).let { if (it >= 0) run.body.suds[it] else -1f } } ?: -1f
        feel.hold("rub", if (on && sudsy >= 0f) u * .5f * (1 - .5f * max(0f, sudsy)) else 0f, .8f + .5f * u); feel.hold("suds", if (on && sudsy > 0f) u * .4f * sudsy else 0f, .85f + .4f * u)
        for (h in hands.values) h.push = max(0f, h.push - dt * 3f)
        run.step(dt); hear(); skin.step(dt); bits.step(dt)
        if (MathUtils.randomBoolean(dt * (1.2f + 3f * run.warmth))) bits.steam(MathUtils.random(0f, ui.w), MathUtils.random(ui.low, foot + 2f), STEAM, MathUtils.random(1.5f, 3f))
        if (run.great > 0f && MathUtils.randomBoolean(dt * 9f)) bits.dust(MathUtils.random(0f, ui.w), ui.h + .3f, 2, 1f, Ink.PAPER, 1.6f)
        if (on && run.number <= 3) teach()
    }
    private fun teach() {
        val b = run.body; if (!taught && run.number == 1) { if (run.shine < .3f) { hint = "손가락으로 문질러서 때를 벗겨요"; hintFor = .3f } else if (run.shine >= Rules.GOOD) { hint = "바가지로 헹구면 끝! 조금 남아도 돼요"; hintFor = .3f } }
        else if (seated > .5f && hint.isEmpty() && toldOf.size < 6) { if (b.fleas.isNotEmpty()) caption("flea", "벼룩이 뛰어다녀요. 문질러서 잡아요") else if (b.tickles.isNotEmpty()) caption("tickle", "동그라미 친 곳은 간지럼을 타요. 살살!") else if (b.guest.crust > .3f) caption("crust", "딱지는 여러 번 문지르면 깨져 떨어져요") else if (b.guest.stain > .3f) caption("stain", "찌든 때는 거품이 난 뒤에 빠져요") }
    }

    /** Whoever else wants to know what happens (the goals). */
    var seen: (Event) -> Unit = {}
    private fun hear() {
        for (e in run.events) when (e) {
            is Event.Seat -> { seated = 0f; shine = 0f; flash = 9f; feel.sound("seat", .6f); if (e.guest.boss) { shout = "${Words.name(e.guest)}${if ((Words.name(e.guest).last() - '가') % 28 != 0) "이" else "가"} 왔어요"; shoutAgo = 0f; shake = .7f; feel.knock(60, .6f) } }
            is Event.Piece -> { val big = sqrt(e.size.toFloat()) * Rules.CELL * z; val x = sx(e.x); val y = sy(e.y); feel.sound(if (e.size > 26) "fall" else "crack", .7f, 1.25f - min(.45f, e.size * .008f)); feel.knock(18, .5f); shake = max(shake, .22f); bits.thing("crust${e.size % 2}", x, y, MathUtils.random(-2.4f, 2.4f), 3.5f, big * 1.25f, 1.2f, MathUtils.random(-260f, 260f)); bits.splinters(x, y, 5, 7f, Ink.MUD, 1.2f); bits.dust(x, y, 3, 3f, Ink.MUD, 1f) }
            is Event.Caught -> { feel.sound("flea", .8f); feel.sound("coin", .5f); bits.word("톡!", sx(e.x), sy(e.y) + .5f, .6f, Ink.PAPER, .7f); bits.thing("flea", sx(e.x), sy(e.y), MathUtils.random(-4f, 4f), 9f, .6f * z, 1f, 700f); bits.coins(sx(e.x), sy(e.y), 2) }
            is Event.Giggle -> { wobble = 1f; feel.sound("giggle", .9f); feel.knock(90, .5f); bits.word("간지러워!", sx(e.x), sy(e.y) + .8f, .62f, Ink.RED, 1f); bits.dust(sx(e.x), sy(e.y), 12, 9f, Ink.PAPER, 1.6f); caption("tickle2", "간지럼 타는 곳은 살살 닦아요") }
            is Event.Nearly -> { if (e.step == 2) feel.sound("pop", .5f, 1.2f) else if (e.step == 3) { feel.sound("full", .5f); flash = 0f } }
            is Event.Rinsed -> { if (e.mark == Mark.PERFECT) shiny(run.body.guest); rinsed = 0f; last = e.mark; gain = e.gain; fast = e.fast; hands.clear(); skin.rinse(run.body); feel.sound("splash", .9f); feel.knock(40, .6f); shake = max(shake, .4f); bits.dust(c, foot + 6f * z, 16, 12f, Ink.PAPER, 2.2f) }
            is Event.Great -> { shout = "때밀이 신공!"; shoutAgo = 0f; burst = 1f; shake = .8f; feel.sound("great", 1f); feel.knock(120, .8f) }
            is Event.GreatOver -> Unit
            is Event.DayOver -> { feel.sound("won", .9f); bits.strips(c, foot + 4f, 30, 4f, 14f) }
            is Event.Chilly -> { feel.sound("chilly", .8f); shout = "물이 식어요!"; shoutAgo = 0f }
            is Event.Lost -> { hush(); feel.sound("lost", 1f); feel.knock(300, .8f) }
        }
        run.events.forEach { seen(it) }; run.events.clear()
    }
    /** What is told a little after the water has fallen. */
    private var toldMark = 9f
    private fun verdict() {
        if (toldMark > rinsed && rinsed > .34f && rinsed < 1f) { feel.sound(when (last) { Mark.PERFECT -> "perfect"; Mark.GOOD -> "good"; Mark.FAIR -> "fair"; Mark.BAD -> "bad" }, .95f, if (last == Mark.PERFECT) 1f + min(8, run.row) * .02f else 1f); if (last == Mark.PERFECT) { flash = 0f; burst = .7f; bits.coins(c, foot + 6f * z, 5); feel.knock(30, .8f); for (k in 0 until 10) bits.splinters(c + MathUtils.random(-3f, 3f), foot + MathUtils.random(2f, 9f) * z, 1, 5f, Ink.PAPER, 1.1f) }; toldMark = 0f } else if (rinsed < .1f) toldMark = 9f
    }

    // ---- What is seen
    fun draw() {
        verdict(); val b = kit.batch; val jolt = shake * shake * .15f; ui.cam.position.set(c + sin(time * 71f) * jolt, ui.h / 2 + sin(time * 83f + 1f) * jolt, 0f); ui.cam.update(); b.projectionMatrix = ui.cam.combined
        val p = kit.picture("scene${run.place.ordinal}"); val k = max(ui.w / p.regionWidth, ui.h / p.regionHeight) * 1.03f; kit.draw(p, c, ui.h / 2, p.regionWidth * k, p.regionHeight * k)
        kit.lit { kit.draw(kit.soft, c, foot + 5f * z, 17f, 17f, 0f, Ink.PAPER, .10f + .25f * burst); if (lit > .02f) for (i in 0 until 12) { val a = time * 30f + i * 30f; kit.draw(kit.fade, c + MathUtils.cosDeg(a) * 6f, foot + 5f * z + MathUtils.sinDeg(a) * 6f, 2.4f, 12f, a + 90f, Ink.GOLD, .22f * lit) } }
        guest(); crawlers(); for (h in hands.values) mitt(h); water(); bits.draw(); chill()
        ui.cam.position.set(c, ui.h / 2, 0f); ui.cam.update(); b.projectionMatrix = ui.cam.combined; stamp(); if (!bare) hud(); bits.words(ui.px)
    }
    private fun guest() {
        val w = Rules.WIDE * z; val h = Rules.TALL * z; val y = foot + h / 2; val g = run.body; kit.draw(kit.soft, c, foot + .1f, w * 1.1f, 1.7f, 0f, Ink.NIGHT, .5f)
        val gone = if (rinsed < .3f || rinsed > 5f) 0f else min(1f, (rinsed - .3f) / .45f); if (gone >= 1f && heap.isNotEmpty()) heap.removeAll { it[4] < time - .9f }; val pr = kit.picture("rolls"); for (q in heap) if (time > q[4]) kit.draw(pr, q[0] + (q[0] - c) * gone * 2.2f, q[1] - gone * .4f, q[3], q[3] * pr.regionHeight / pr.regionWidth * .8f, q[2] + gone * 200f, Color.WHITE, 1 - gone)
        val into = Interpolation.swingOut.apply(max(.001f, min(1f, seated / .34f))); val shiver = sin(time * 46f) * wobble * .12f + cold * sin(time * 60f) * .02f; val breath = 1 + .008f * sin(time * 2.6f)
        if (run.phase == Phase.WASH || run.phase == Phase.LOST) { val x = c - (1 - into) * (ui.w + 2f) + shiver; skin.draw(kit, g, x, y + (breath - 1) * h / 2, w * (2 - breath), h * breath, sin(time * 40f) * wobble * 2.4f, flash / .55f, if (run.shine > .84f) .45f + .40f * sin(time * 9f) else 0f); return }
        val out = if (run.phase == Phase.SPLASH) max(0f, (rinsed - 1.02f) / .30f) else 0f; val x = c + out * out * (ui.w + 2f)
        if (rinsed < .34f || last == Mark.BAD) skin.draw(kit, g, x, y, w, h, 0f, 9f) else { val t = min(1f, (rinsed - .34f) / .32f); val pop = Interpolation.swingOut.apply(max(.001f, t)); val hop = abs(sin((rinsed - .34f) * 7f)) * .35f * (if (last == Mark.PERFECT) 1f else .4f); val q = kit.picture("happy${g.guest.ordinal}"); kit.draw(q, x, y + hop - h * (1 - pop) * .10f, w * (1.10f - .10f * pop), h * (.80f + .20f * pop), sin(time * 9f) * 2f)
            if (last == Mark.PERFECT && t < 1f) kit.lit { kit.draw(q, x, y + hop, w, h, sin(time * 9f) * 2f, Color.WHITE, (1 - t) * .8f) } }
    }
    private fun crawlers() {
        if (run.phase != Phase.WASH || seated < .3f) return; val b = run.body
        for (t in b.tickles) { val r = t.r * z * 2; kit.draw(kit.ring, sx(t.x), sy(t.y), r * (1 + .04f * sin(time * 6f)), r * (1 + .04f * sin(time * 6f)), 0f, if (t.filled > .5f) Ink.RED else Ink.GOLD, .55f + .4f * t.filled) }
        for ((i, f) in b.fleas.withIndex()) if (!f.gone) ui.fit("flea", sx(f.x), sy(f.y) + abs(sin(time * 13f + i)) * .22f, .74f * z, .74f * z, turn = if (f.vx < 0f) 8f else -8f)
        for ((i, d) in run.ducks.withIndex()) { val q = kit.picture("trick9"); val s = 1.25f * z; kit.draw(q, sx(d[0]), sy(d[1]), s * (if (d[2] < 0f) -1f else 1f), s * q.regionHeight / q.regionWidth, sin(time * 8f + i) * 9f); if (MathUtils.randomBoolean(.004f)) feel.sound("quack", .4f, 1f + i * .1f) }
    }
    private fun mitt(h: Hand) {
        if (run.phase != Phase.WASH) return; val p = kit.picture("towel${towel.ordinal}"); val s = run.reach * 2.35f * z; val sh = s * p.regionHeight / p.regionWidth; val press = 1 - .05f * h.push; if (run.great > 0f) kit.lit { kit.draw(kit.soft, h.x, h.y, s * 2.2f, s * 2.2f, 0f, Ink.GOLD, .6f) }
        kit.draw(p, h.x + .12f, h.y - .16f, s * press, sh * press, h.angle, Ink.NIGHT, .35f); kit.draw(p, h.x, h.y, s * press, sh * press, h.angle)
    }
    /** The bucket's water: it falls from above, breaks over the guest and runs down. */
    private fun water() {
        if (rinsed > .75f) return; val t = rinsed / .75f; val p = kit.picture("splash"); val y = MathUtils.lerp(ui.high + 1f, foot + 4.5f * z, min(1f, t * 3.2f)); val a = min(1f, (1 - t) * 1.8f); val s = 1 + max(0f, t - .3f) * 1.1f
        val fall = 1 - max(0f, t * 2.6f - 1f).coerceAtMost(1f); val l = max(0f, (ui.h + 2f - y) * fall); if (l > .1f) for (i in 0 until 17) { val u = (i - 8) / 8f; val wide = .9f + .7f * abs(sin(i * 2.7f)); kit.draw(kit.soft, c + u * 2.9f * s, y + l / 2 + sin(i * 5.1f) * .9f, wide * s, l * 1.35f, 0f, if (i % 3 == 0) Ink.PAPER else WATER, .75f * a) }
        val w = 10.5f * s; kit.draw(p, c, y - 1f, w, w * p.regionHeight / p.regionWidth, 180f, Color.WHITE, .85f * a); kit.draw(p, c, foot + 1.3f, w * 1.05f, w * .5f * min(1f, t * 3f), 0f, Color.WHITE, .8f * a)
    }
    private fun chill() { if (cold < .01f) return; val a = cold * (.40f + .12f * sin(time * 5f)); kit.batch.setColor(Ink.COLD.r, Ink.COLD.g, Ink.COLD.b, a); kit.batch.draw(kit.fade, 0f, ui.h - 5f, ui.w, 5f); kit.batch.draw(kit.fade, 0f, 5f, ui.w, -5f); for (s in intArrayOf(0, 1)) kit.draw(kit.soft, s * ui.w, ui.h / 2, 5f, ui.h * 1.2f, 0f, Ink.COLD, a) }
    private fun stamp() {
        if (rinsed > .36f && rinsed < 1.3f && run.phase != Phase.WASH && run.phase != Phase.LOST) { val t = (rinsed - .36f) / .94f; val k = if (t < .10f) 2.2f - t * 12f else 1f; val y = foot + 3.1f * z; val (s, col) = when (last) { Mark.PERFECT -> "뽀득!" to Ink.RED; Mark.GOOD -> "깨끗!" to Ink.GREEN; Mark.FAIR -> "그럭저럭" to Ink.BLUE; Mark.BAD -> "아직 더러워요" to Ink.DARK }
            val w = (if (last == Mark.PERFECT) 7f else 6f) * k; ui.tile("tape", c, y, w, w * .30f, col, min(1f, t * 14f), -4f); ui.title(s, c, y + .04f, w * .19f, Ink.PAPER, shade = Ink.NIGHT); if (gain > 0) ui.title("+" + commas(gain), c, y - w * .22f, .62f, Ink.GOLD, shade = Ink.NIGHT); if (fast) ui.title("빨라요!", c + 2.6f, y + w * .21f, .5f, Ink.PAPER, shade = Ink.NIGHT); if (run.row > 1 && last == Mark.PERFECT) ui.title("${run.row}번 이어서 ×${run.times}", c, y - w * .22f - .72f, .5f, Ink.PAPER, shade = Ink.NIGHT) }
        if (shoutAgo < 1.15f) { val t = shoutAgo / 1.15f; val s = if (t < .12f) .4f + t * 6f else 1.12f - min(.12f, (t - .12f) * 1.5f); ui.title(shout, c, foot + 7.8f * z, 1.2f * s, Ink.PAPER, alpha = min(1f, (1 - t) * 4f), shade = Ink.RED, within = ui.w - 1f) }
        if (hint.isNotEmpty()) { val w = min(9.2f, ui.w - .5f); val y = ui.high - 3.06f; ui.panel(c, y, w, 1.06f); ui.title(hint, c, y, .46f, Ink.DARK, within = w - 1.1f) }
        // (The very first time a mitt shows how.)
        if (!taught && run.number == 1 && run.shine < .12f && hands.isEmpty() && seated > .6f) { val p = kit.picture("towel${towel.ordinal}"); val s = 1.9f * z; kit.draw(p, c + sin(time * 5f) * 1.9f, foot + 4.4f * z + sin(time * 1.3f) * .8f, s, s * p.regionHeight / p.regionWidth, -sin(time * 5f + 1.5f) * 16f, Color.WHITE, .85f) }
    }
    private fun hud() {
        val y = ui.high - .72f; val cool = run.warmth < .25f; val w = 3.3f; val x = 1.5f; val col = if (cool) Ink.COLD else if (run.great > 0f) Ink.GOLD else Ink.RED
        kit.plate(x, y - .22f, w, .44f, .22f, Ink.NIGHT); if (warmth > .02f) kit.plate(x + .06f, y - .16f, max(.32f, (w - .12f) * warmth), .32f, .16f, col, 1f); ui.fit("gear0", .82f, y, 1.05f, 1.05f, turn = if (cool) sin(time * 24f) * 7f else 0f)
        ui.title(commas(run.score), ui.w - 1.75f, y, .74f, Ink.PAPER, Align.right, shade = Ink.NIGHT, within = 3.1f)
        ui.tile("bar", c, ui.high - 1.94f, 5.6f, 1.08f, Ink.NIGHT, .72f); ui.words("${run.day}일째 · ${run.number}번째 손님, ${Words.name(run.body.guest)}", c, ui.high - 1.78f, .38f, Ink.PAPER, within = 5f); val left = Rules.DAY - (run.number - 1) % Rules.DAY; for (i in 0 until Rules.DAY) kit.draw(kit.disc, c + (i - 1.5f) * .42f, ui.high - 2.20f, .20f, .20f, 0f, if (i < Rules.DAY - left) Ink.GOLD else Ink.PAPER, if (i < Rules.DAY - left) 1f else if (i == Rules.DAY - left) .9f else .35f)
        pole()
        // How clean, and the bucket.
        val by = ui.low + 1.55f; val m = run.would; val tone = when (m) { Mark.PERFECT -> Ink.RED; Mark.GOOD -> Ink.GREEN; Mark.FAIR -> Ink.BLUE; Mark.BAD -> Ink.DARK }; ui.tile("bar", 2.75f, by, 4.6f, 1.75f, tone); ui.title("${(shine * 100).toInt()}%", 1.0f, by, .84f, Ink.PAPER, Align.left, shade = Ink.NIGHT); ui.title(when (m) { Mark.PERFECT -> "뽀득"; Mark.GOOD -> "깨끗"; Mark.FAIR -> "그럭저럭"; Mark.BAD -> "아직" }, 4.75f, by, .46f, Ink.CREAM, Align.right, within = 1.75f)
        if (run.phase == Phase.WASH) { val hot = m == Mark.PERFECT || m == Mark.GOOD; val bump = if (hot) 1 + .05f * sin(time * 9f) else 1f; ui.round("헹구기", ui.w - 1.75f, by + .12f, 1.32f * bump, { run.rinse(); hear() }) { cx, cy, r -> ui.tile("lump", cx, cy, r * 2.1f, r * 2.1f, if (hot) Ink.GOLD else Ink.MINT); ui.fit("trick4", cx, cy + r * .20f, r * 1.25f, r * 1.15f); ui.title("헹구기", cx, cy - r * .62f, r * .30f, Ink.DARK) } }
        if (run.great > 0f && run.phase == Phase.WASH) { val u = run.great / (Rules.GREAT + 2.5f * run.tricks[10]); kit.plate(c - 2.2f, foot + 10f * z + .12f, 4.4f, .3f, .15f, Ink.NIGHT); kit.plate(c - 2.14f, foot + 10f * z + .17f, max(.2f, 4.28f * u.coerceIn(0f, 1f)), .2f, .1f, Ink.GOLD) }
    }
    /** The barber's pole that stands before every bathhouse: full, the great scrub comes. */
    private fun pole() {
        val x = .40f; val y0 = foot + 1.6f * z; val h = 5.6f * z; val on = if (run.great > 0f) 1f else run.glow; kit.plate(x - .19f, y0 - .1f, .38f, h + .2f, .19f, Ink.PAPER, .92f); var y = 0f; val seg = .30f; val off = (time * .6f) % (seg * 3); var k = 0
        while (y < h * on) { val at = k * seg - off; val from = max(0f, at); val to = min(h * on, at + seg); if (to > from) kit.box(x - .13f, y0 + from, .26f, to - from, arrayOf(Ink.RED, Ink.PAPER, Ink.BLUE)[k % 3]); y = at + seg; k++ }
        for (s in intArrayOf(0, 1)) kit.draw(kit.disc, x, y0 + s * h, .56f, .56f, 0f, Ink.GOLD); if (on > .97f) kit.lit { kit.draw(kit.soft, x, y0 + h / 2, 1.8f, h * 1.2f, 0f, Ink.GOLD, .35f + .2f * sin(time * 8f)) }
    }
    private companion object { val STEAM = Color(1f, 1f, 1f, .5f); val WATER = Color.valueOf("CDEBF0") }
}
