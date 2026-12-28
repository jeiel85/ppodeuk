package com.jeiel85.ppodeuk.view

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.utils.Align
import kotlin.math.max
import kotlin.math.min

/** Buttons and panels, drawn anew every frame. The screen is `W` wide (its height follows), y up; `low` and `high` are its safe lower and upper edge. */
class Ui(val kit: Kit, private val feel: Feel) {
    val cam = OrthographicCamera()
    var w = 10f; private set
    var h = 20f; private set
    var px = 1f; private set
    var low = 0f; private set
    var high = 20f; private set
    private class Spot(val id: String, val x: Float, val y: Float, val w: Float, val h: Float, val act: () -> Unit)
    private var spots = ArrayList<Spot>()
    private var before = ArrayList<Spot>()
    private var held = ""
    private val press = HashMap<String, Float>()
    private var dt = 0f
    /** Where the buttons are, for tools/play.py: name and middle in parts of the screen, y down. */
    val places get() = before.joinToString("|") { "${it.id}:%.3f,%.3f".format(java.util.Locale.ROOT, (it.x + it.w / 2) / w, 1 - (it.y + it.h / 2) / h) }

    fun resize(width: Int, height: Int, top: Int, bottom: Int) {
        // (Wide screens get more room at the sides instead of huge buttons.)
        w = max(10f, 17f * width / height); h = w * height / width; px = width / w; low = bottom / px; high = h - top / px; cam.setToOrtho(false, w, h)
    }
    fun begin(dt: Float) { this.dt = dt; before = spots; spots = ArrayList(); cam.update(); kit.batch.projectionMatrix = cam.combined }
    /** What was drawn under a panel cannot be pressed through it. */
    fun cover(alpha: Float = .72f) { spots.clear(); kit.box(0f, 0f, w, h, Ink.NIGHT, alpha) }

    fun down(x: Float, y: Float): Boolean { held = spots.lastOrNull { hit(it, x, y) }?.id.orEmpty(); return held.isNotEmpty() }
    fun up(x: Float, y: Float): Boolean { val s = spots.lastOrNull { it.id == held }; held = ""; if (s != null && hit(s, x, y)) { feel.sound("button", .7f); feel.knock(8, .25f); s.act(); return true }; return s != null }
    /** Presses a button by its name. */
    /** What button lies here ("" for none). */
    fun at(x: Float, y: Float) = spots.lastOrNull { hit(it, x, y) }?.id.orEmpty()
    fun tap(id: String): Boolean { val s = spots.lastOrNull { it.id == id } ?: return false; s.act(); return true }
    private fun hit(s: Spot, x: Float, y: Float) = x >= s.x - .1f && x <= s.x + s.w + .1f && y >= s.y - .1f && y <= s.y + s.h + .1f
    fun spot(id: String, x: Float, y: Float, w: Float, h: Float, act: () -> Unit): Float {
        spots += Spot(id, x, y, w, h, act); val p = press[id] ?: 0f; val q = if (held == id) min(1f, p + dt * 14f) else max(0f, p - dt * 8f); press[id] = q; return q
    }

    /** A button like a printed label. `cx`, `cy` is its middle. */
    fun button(id: String, label: String, cx: Float, cy: Float, wide: Float, tall: Float, color: Color = Ink.RED, ink: Color = Ink.PAPER, small: String = "", icon: String = "", on: Boolean = true, act: () -> Unit) {
        val p = if (on) spot(id, cx - wide / 2, cy - tall / 2, wide, tall, act) else 0f; val k = 1 - p * .05f; val y = cy - p * .05f; val a = if (on) 1f else .45f
        val tile = if (wide > tall * 2.6f) "bar" else "chip"; kit.draw(kit.picture(tile), cx + .05f, y - .1f * (1 - p), wide * k, tall * k, 0f, Ink.NIGHT, .45f * a); tile(tile, cx, y, wide * k, tall * k, color, a)
        val left = if (icon.isNotEmpty()) tall * .74f else 0f
        if (icon.isNotEmpty()) fit(icon, cx - wide / 2 + tall * .5f, y, tall * .68f, tall * .66f, alpha = a)
        val size = tall * if (small.isEmpty()) .46f else .38f
        kit.write(label, cx + left / 2, y + if (small.isEmpty()) 0f else tall * .15f, size, px, ink, alpha = a, within = wide - left - if (left > 0f) .42f else .5f)
        if (small.isNotEmpty()) kit.write(small, cx + left / 2, y - tall * .22f, tall * .25f, px, ink, big = false, alpha = a * .95f, within = wide - left - .4f)
    }
    /** Words that can be pressed. */
    fun link(id: String, label: String, cx: Float, cy: Float, size: Float, color: Color = Ink.PAPER, act: () -> Unit) {
        val wide = label.length * size * .85f + .5f; val p = spot(id, cx - wide / 2, cy - .45f, wide, .9f, act); kit.write(label, cx, cy, size * (1 - p * .06f), px, color, big = false, shade = if (color.r > .6f) Color(Ink.NIGHT).also { it.a = .6f } else null)
    }
    /** A round button with a sign drawn by `sign`. */
    fun round(id: String, cx: Float, cy: Float, r: Float, act: () -> Unit, sign: (Float, Float, Float) -> Unit) {
        val p = spot(id, cx - r, cy - r, 2 * r, 2 * r, act); val k = r * (1 - p * .08f); kit.draw(kit.disc, cx, cy, k * 2, k * 2, 0f, Ink.NIGHT, .55f); sign(cx, cy, k)
    }
    fun panel(cx: Float, cy: Float, wide: Float, tall: Float, color: Color = Ink.CREAM) { val p = if (wide > tall * 5f) "bar" else if (wide > tall * 2.2f) "note" else "slab"; kit.draw(kit.picture(p), cx + .08f, cy - .14f, wide, tall, 0f, Ink.NIGHT, .45f); tile(p, cx, cy, wide, tall, color) }
    /** A glazed tile in a colour; its highlights stay white. */
    fun tile(name: String, cx: Float, cy: Float, wide: Float, tall: Float, color: Color, alpha: Float = 1f, turn: Float = 0f) { kit.draw(kit.picture(name), cx, cy, wide, tall, turn, color, alpha); kit.draw(kit.picture(name + "_g"), cx, cy, wide, tall, turn, Color.WHITE, alpha) }
    fun fit(name: String, cx: Float, cy: Float, wide: Float, tall: Float, color: Color = Color.WHITE, alpha: Float = 1f, turn: Float = 0f) { val p = kit.picture(name); val k = min(wide / p.regionWidth, tall / p.regionHeight); kit.draw(p, cx, cy, p.regionWidth * k, p.regionHeight * k, turn, color, alpha) }
    fun title(s: String, x: Float, y: Float, size: Float, color: Color = Ink.PAPER, align: Int = Align.center, alpha: Float = 1f, within: Float = 0f, shade: Color? = null) = kit.write(s, x, y, size, px, color, align, true, alpha, shade, within)
    fun words(s: String, x: Float, y: Float, size: Float, color: Color = Ink.PAPER, align: Int = Align.center, alpha: Float = 1f, within: Float = 0f) = kit.write(s, x, y, size, px, color, align, false, alpha, null, within)
    /** Small marks in a row: how many of so many. */
    fun pips(cx: Float, y: Float, have: Int, of: Int, more: Int, size: Float, dark: Color = Ink.ASH) { val n = min(of, 10); for (i in 0 until n) { val x = cx + (i - (n - 1) / 2f) * size * 1.45f; kit.draw(kit.disc, x, y, size, size, 0f, if (i < have) Ink.RED else if (i < have + more) Ink.GOLD else dark, if (i < have + more) 1f else .5f) } }
}

/** A whole number with a comma before every third digit from the end. (String.format writes the same, but takes so long about it that a score written with every picture is felt on a slow phone.) */
fun commas(n: Long): String { val t = n.toString(); val first = if (n < 0) 1 else 0; if (t.length - first < 4) return t; return buildString { for (i in t.indices) { if (i > first && (t.length - i) % 3 == 0) append(','); append(t[i]) } } }
fun commas(n: Int) = commas(n.toLong())
