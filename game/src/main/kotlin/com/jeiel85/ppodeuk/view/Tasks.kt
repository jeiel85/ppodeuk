package com.jeiel85.ppodeuk.view

import com.badlogic.gdx.math.Interpolation
import com.badlogic.gdx.utils.Align
import com.jeiel85.ppodeuk.core.Goal
import com.jeiel85.ppodeuk.core.Goals
import kotlin.math.max
import kotlin.math.min

/** Shows what there is to try: the three goals that are open with how far each is, and a note that drops in while one plays when one is done. */
class Tasks(private val ui: Ui, private val goals: Goals) {
    private val kit = ui.kit
    private val told = ArrayDeque<Goal>()
    private var age = 0f
    /** Seconds since new goals came, and where. */
    private var turned = 9f; private var changed = emptyList<Int>()

    fun tell(g: Goal) { told += g }
    /** The next ones take the place of those that are done. */
    fun turn() { val c = goals.turn(); if (c.isNotEmpty()) { changed = c; turned = 0f } }
    fun hush() { told.clear(); age = 0f; turned = 9f }

    /** The note: it drops in below the edge, stays, and leaves; the next one follows. */
    fun note(dt: Float, busy: Boolean = false) {
        val g = told.firstOrNull() ?: return; if (busy && age == 0f) return; age += dt; val wide = min(8.6f, ui.w - .6f)
        val k = Interpolation.swingOut.apply(min(1f, age / .3f)) * (1 - Interpolation.pow2In.apply(((age - 2.1f) / .25f).coerceIn(0f, 1f))); val y = ui.high + 1f - k * 3.12f; val c = ui.w / 2
        kit.draw(kit.picture("bar"), c + .05f, y - .1f, wide, 1.35f, 0f, Ink.NIGHT, .6f); kit.draw(kit.picture("bar"), c, y, wide, 1.35f, 0f, Ink.GREEN)
        val left = c - wide / 2; tick(left + .85f, y, .42f); ui.words("과제를 끝냈어요", left + 1.55f, y + .3f, .3f, Ink.PAPER, Align.left); ui.title(Words.goal(g), left + 1.55f, y - .16f, .42f, Ink.PAPER, Align.left, within = wide - 4f)
        ui.fit("coin", c + wide / 2 - 1.75f, y, .7f, .7f); ui.title("+${g.pay}", c + wide / 2 - 1.35f, y, .46f, Ink.GOLD, Align.left, within = 1.1f)
        if (age > 2.35f) { told.removeFirst(); age = 0f }
    }
    private fun tick(x: Float, y: Float, r: Float) { kit.draw(kit.disc, x, y, r * 2, r * 2, 0f, Ink.GOLD); kit.line(x - r * .5f, y, x - r * .1f, y - r * .42f, r * .3f, Ink.DARK); kit.line(x - r * .1f, y - r * .42f, x + r * .55f, y + r * .42f, r * .3f, Ink.DARK) }

    /** The open goals, one under the other, on something light. `coins`: also what each is worth. */
    fun rows(cx: Float, top: Float, wide: Float, step: Float, dt: Float) {
        turned += dt; if (goals.all && (0 until Goals.OPEN).all { goals[it] == null }) { ui.words("과제를 모두 끝냈어요", cx, top - step, .4f, Ink.BLUE); return }
        for (i in 0 until Goals.OPEN) {
            val g = goals[i] ?: continue; val y = top - i * step; val new = i in changed; val k = if (new) Interpolation.pow3Out.apply(((turned - .08f * i) / .35f).coerceIn(0f, 1f)) else 1f; val x = cx - wide / 2 + (1 - k) * 1.2f
            val done = goals.has(g); val far = goals.far(i); val part = if (done) 1f else max(0, far).toFloat() / g.need
            ui.words(Words.goal(g), x, y, .36f, if (done) Ink.BLUE else Ink.DARK, Align.left, alpha = k, within = wide - 1.9f)
            val right = cx + wide / 2
            if (done) { ui.fit("coin", right - 1.15f, y, .5f, .5f, alpha = k); ui.title("+${g.pay}", right, y, .38f, Ink.RED, Align.right, alpha = k) } else ui.words(if (far < 0) "다음 판에" else if (g.need == 1) "" else "${commas(far)}/${commas(g.need)}", right, y, .33f, Ink.BLUE, Align.right, alpha = k)
            kit.box(cx - wide / 2, y - .36f, wide, .1f, Ink.ASH, .45f * k); if (part > 0f) kit.box(cx - wide / 2, y - .36f, wide * part, .1f, if (done) Ink.GOLD else Ink.GREEN, k)
        }
    }
}
