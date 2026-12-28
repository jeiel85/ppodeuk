package com.jeiel85.ppodeuk.view

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.PixmapPacker
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.BufferUtils
import com.badlogic.gdx.utils.Disposable
import com.badlogic.gdx.utils.TimeUtils
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** The colours of the game: see art/STYLE.md. */
object Ink {
    val NIGHT = Color.valueOf("14343F"); val DARK = Color.valueOf("23313A"); val CREAM = Color.valueOf("FFF6E0"); val PAPER = Color.valueOf("FFFFFA"); val RED = Color.valueOf("D0492F"); val GOLD = Color.valueOf("F6BC3E")
    val GREEN = Color.valueOf("23705F"); val BLUE = Color.valueOf("24589C"); val ASH = Color.valueOf("9DB3B4"); val CARD = Color.valueOf("5B6A70"); val MINT = Color.valueOf("BFE3DA"); val MUD = Color.valueOf("8A6240"); val COLD = Color.valueOf("7FB4DC")
}

private val EDGE = floatArrayOf(1f, 0f, .7f, .7f, 0f, 1f, -.7f, .7f, -1f, 0f, -.7f, -.7f, 0f, -1f, .7f, -.7f)

/** Pictures, letters and simple shapes. Lengths are in the units of the camera in use. */
class Kit : Disposable {
    val batch = SpriteBatch(4000)
    private val pictures = HashMap<String, TextureRegion>()
    private val fonts = HashMap<String, BitmapFont>()
    /** The sizes letters are made in. Each serves for what is up to a quarter smaller, so that a word growing on the screen does not ask for another one at every step. */
    private val sizes = intArrayOf(24, 32, 42, 56, 76, 102, 136, 180, 240)
    /** The letters of all sizes lie together on a few pictures. (A picture for each size came to a hundred and more megabytes in a minute of play.) */
    private val letters = PixmapPacker(1024, 512, Pixmap.Format.RGBA8888, 2, false, PixmapPacker.GuillotineStrategy())
    private var waiting: ArrayDeque<String>? = null
    /** On how many pictures the letters lie (of two megabytes each, and two more where they are drawn from). */
    val sheets get() = letters.pages.size
    private val title = FreeTypeFontGenerator(Gdx.files.internal("fonts/title.ttf")); private val words = FreeTypeFontGenerator(Gdx.files.internal("fonts/words.ttf"))
    private val layout = GlyphLayout()
    val dot: TextureRegion; val disc: TextureRegion; val rough: TextureRegion; val puff: Array<TextureRegion>; val streak: TextureRegion; val fade: TextureRegion; val shard: Array<TextureRegion>; val soft: TextureRegion; val ring: TextureRegion

    init {
        fun paint(w: Int, h: Int, f: (Float, Float) -> Float): TextureRegion {
            val p = Pixmap(w, h, Pixmap.Format.RGBA8888); p.blending = Pixmap.Blending.None
            for (y in 0 until h) for (x in 0 until w) { val a = f((x + .5f) / w * 2 - 1, (y + .5f) / h * 2 - 1).coerceIn(0f, 1f); p.drawPixel(x, y, (0xFFFFFF00L or (a * 255).toLong()).toInt()) }
            val t = Texture(p, true); t.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear); p.dispose(); return TextureRegion(t)
        }
        dot = paint(4, 4) { _, _ -> 1f }
        disc = paint(128, 128) { x, y -> (1 - kotlin.math.hypot(x, y)) * 40 }
        ring = paint(128, 128) { x, y -> val d = kotlin.math.hypot(x, y); max(0f, 1 - abs(d - .82f) * 9) + (if (d < .82f) .18f else 0f) }
        soft = paint(128, 128) { x, y -> max(0f, 1 - kotlin.math.hypot(x, y)).let { it * it } }
        val r = kotlin.random.Random(5)
        fun blob(edge: Float, dry: Float): TextureRegion {
            val bumps = FloatArray(12) { 1 - r.nextFloat() * edge }; val grain = FloatArray(64 * 64) { r.nextFloat() }
            return paint(128, 128) { x, y ->
                val a = (kotlin.math.atan2(y, x) / MathUtils.PI2 + .5f) * 12; val i = a.toInt() % 12; val f = a - a.toInt(); val e = MathUtils.lerp(bumps[i], bumps[(i + 1) % 12], f * f * (3 - 2 * f)) * .92f
                val d = kotlin.math.hypot(x, y); val g = grain[((y + 1) * 31.9f).toInt() * 64 + ((x + y * .6f + 3) * 9f).toInt() % 64]
                (e - d) * 26 - (if (d > e * .55f) g * dry * (d / e) else 0f)
            }
        }
        rough = blob(.12f, .4f)
        // A splash of juice: a few round blots run together, dry at the rim.
        puff = Array(4) {
            val dabs = List(6) { k -> val a = k * 1.05f + r.nextFloat() * .6f; val l = .3f + r.nextFloat() * .22f; floatArrayOf(MathUtils.cos(a) * l, MathUtils.sin(a) * l, .26f + r.nextFloat() * .2f) } + floatArrayOf(0f, 0f, .42f)
            val grain = FloatArray(4096) { r.nextFloat() }
            paint(128, 128) { x, y -> val e = dabs.maxOf { (dx, dy, dr) -> dr - kotlin.math.hypot(x - dx, y - dy) }; val g = grain[(((y + 1) * 31.9f).toInt() * 64 + ((x * .8f + y * .5f + 3) * 11f).toInt()) % 4096]; e * 24 - (if (e < .12f) g * 1.5f else 0f) }
        }
        // A streak: thin and faint behind (left), round in front.
        streak = run { val grain = FloatArray(64) { r.nextFloat() }; paint(128, 32) { x, y -> val f = (x + 1) / 2; (f * .95f - abs(y)) * 9 * f - grain[((y + 1) * 31).toInt()] * (1 - f) * 1.2f } }
        fade = paint(4, 64) { _, y -> (1 - (y + 1) / 2).let { it * it * (3 - 2 * it) } }
        shard = Array(5) {
            val n = 4 + it % 3; val at = List(n) { k -> (k + r.nextFloat() * .7f) / n * MathUtils.PI2 }.map { a -> val l = .6f + r.nextFloat() * .38f; MathUtils.cos(a) * l to MathUtils.sin(a) * l }
            paint(64, 64) { x, y -> var inside = 9f; for (k in 0 until n) { val (ax, ay) = at[k]; val (bx, by) = at[(k + 1) % n]; val ex = bx - ax; val ey = by - ay; inside = min(inside, (ex * (y - ay) - ey * (x - ax)) / kotlin.math.hypot(ex, ey)) }; inside * 26 }
        }
    }

    fun picture(name: String): TextureRegion = pictures.getOrPut(name) {
        TextureRegion(Texture(Gdx.files.internal("gfx/$name.webp").let { if (it.exists()) it else Gdx.files.internal("gfx/$name.png") }, true).also { it.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear) })
    }
    /**
     * Makes what will be wanted before it is: first the letters, then the pictures, the largest first, for about so many milliseconds each time it is called.
     * (Read only at the moment they come into sight, they make the game stumble just then.) True once all is there.
     */
    fun ahead(ms: Int): Boolean {
        val end = TimeUtils.millis() + ms
        val w = waiting ?: ArrayDeque(Gdx.files.internal("gfx").list().filter { it.extension() == "png" || it.extension() == "webp" }.sortedByDescending { it.length() }.map { it.nameWithoutExtension() }).also { waiting = it; for (s in sizes) { font(true, s.toFloat()); if (s < 60) font(false, s.toFloat()) } }
        while (w.isNotEmpty() && TimeUtils.millis() < end) picture(w.removeFirst())
        return w.isEmpty()
    }
    /** How finely the heaviest thing is drawn: 1 is as fine as the screen. Game lowers it on a phone that cannot keep up. */
    var grain = 1f
    private var side: FrameBuffer? = null
    private val was = BufferUtils.newIntBuffer(16); private val port = BufferUtils.newIntBuffer(16)
    /** Draws onto an empty picture `grain` times the size of the screen, and gives that picture, its colours already multiplied by how much they cover. What was being drawn on before is drawn on again afterwards. */
    fun aside(draw: () -> Unit): Texture {
        Gdx.gl.glGetIntegerv(GL20.GL_FRAMEBUFFER_BINDING, was); Gdx.gl.glGetIntegerv(GL20.GL_VIEWPORT, port)
        val w = max(16, (port[2] * grain).toInt()); val h = max(16, (port[3] * grain).toInt())
        val to = side?.takeIf { it.width == w && it.height == h } ?: run { side?.dispose(); FrameBuffer(Pixmap.Format.RGBA8888, w, h, false).also { it.colorBufferTexture.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear); side = it } }
        to.bind(); Gdx.gl.glViewport(0, 0, w, h); Gdx.gl.glClearColor(0f, 0f, 0f, 0f); Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT); draw()
        Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER, was[0]); Gdx.gl.glViewport(port[0], port[1], port[2], port[3])
        return to.colorBufferTexture
    }
    /** Lays such a picture over the whole of what the batch draws on. */
    fun over(p: Texture) {
        val m = batch.projectionMatrix.`val`; val w = 2 / m[Matrix4.M00]; val h = 2 / m[Matrix4.M11]; batch.setBlendFunction(GL20.GL_ONE, GL20.GL_ONE_MINUS_SRC_ALPHA); batch.setColor(Color.WHITE)
        batch.draw(p, (-1 - m[Matrix4.M03]) / m[Matrix4.M00], (-1 - m[Matrix4.M13]) / m[Matrix4.M11], w, h, 0f, 0f, 1f, 1f); batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
    }

    /** A font so many pixels high (made once for each size asked for, sizes rounded so that there are few). */
    private fun font(big: Boolean, pixels: Float): BitmapFont {
        val size = sizes.firstOrNull { it >= pixels * .96f } ?: sizes.last()
        return fonts.getOrPut("$big$size") {
            (if (big) title else words).generateFont(FreeTypeFontGenerator.FreeTypeFontParameter().also { it.size = size; it.incremental = true; it.characters = "0123456789 "; it.minFilter = Texture.TextureFilter.Linear; it.magFilter = Texture.TextureFilter.Linear; it.packer = letters })
                .also { it.setUseIntegerPositions(false) }
        }
    }

    /** Writes something `high` units high, its middle line at `y`; `px` is how many pixels a unit is. Gives back how wide it is. */
    fun write(s: String, x: Float, y: Float, high: Float, px: Float, color: Color, align: Int = Align.center, big: Boolean = true, alpha: Float = 1f, shade: Color? = null, within: Float = 0f): Float {
        if (high <= .001f || s.isEmpty()) return 0f; val f = font(big, high * px); val scale = high * .72f / f.capHeight
        f.data.setScale(scale); layout.setText(f, s, Color.WHITE, 0f, Align.left, false)
        if (within > 0f && layout.width > within) { f.data.setScale(scale * within / layout.width); layout.setText(f, s, Color.WHITE, 0f, Align.left, false) }
        val left = when { align and Align.right != 0 -> x - layout.width; align and Align.left != 0 -> x; else -> x - layout.width / 2 }
        val up = y + f.capHeight / 2
        // (A dark edge all round, so that words are read on whatever lies behind them, and a little depth below. The nine copies lie over one another: together they cover as much as the words themselves, also while these fade.)
        if (shade != null) { layout.setText(f, s, Color(shade.r, shade.g, shade.b, 1f - (1f - min(1f, shade.a * alpha)).toDouble().pow(1.0 / 9).toFloat()), 0f, Align.left, false); val e = high * .048f; for (k in EDGE.indices step 2) f.draw(batch, layout, left + EDGE[k] * e, up + EDGE[k + 1] * e); f.draw(batch, layout, left + high * .02f, up - high * .095f) }
        layout.setText(f, s, Color(color.r, color.g, color.b, color.a * alpha), 0f, Align.left, false); f.draw(batch, layout, left, up)
        val w = layout.width; f.data.setScale(1f); return w
    }

    fun draw(p: TextureRegion, x: Float, y: Float, w: Float, h: Float, turn: Float = 0f, color: Color = Color.WHITE, alpha: Float = 1f) {
        batch.setColor(color.r, color.g, color.b, color.a * alpha); batch.draw(p, x - w / 2, y - h / 2, w / 2, h / 2, w, h, 1f, 1f, turn)
    }
    /** What is drawn within `what` is light added to what is there. */
    inline fun lit(what: () -> Unit) { batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE); what(); batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA) }
    fun box(x: Float, y: Float, w: Float, h: Float, color: Color, alpha: Float = 1f) { batch.setColor(color.r, color.g, color.b, color.a * alpha); batch.draw(dot, x, y, w, h) }
    fun line(x0: Float, y0: Float, x1: Float, y1: Float, wide: Float, color: Color, alpha: Float = 1f) {
        val dx = x1 - x0; val dy = y1 - y0; val l = kotlin.math.hypot(dx, dy); batch.setColor(color.r, color.g, color.b, color.a * alpha)
        batch.draw(dot, x0, y0 - wide / 2, 0f, wide / 2, l, wide, 1f, 1f, MathUtils.atan2(dy, dx) * MathUtils.radiansToDegrees)
    }
    /** A plain panel with round corners. */
    fun plate(x: Float, y: Float, w: Float, h: Float, cut: Float, color: Color, alpha: Float = 1f) {
        box(x + cut, y, w - 2 * cut, h, color, alpha); box(x, y + cut, cut, h - 2 * cut, color, alpha); box(x + w - cut, y + cut, cut, h - 2 * cut, color, alpha)
        for ((cx, cy) in arrayOf(x + cut to y + cut, x + w - cut to y + cut, x + cut to y + h - cut, x + w - cut to y + h - cut)) draw(disc, cx, cy, cut * 2, cut * 2, 0f, color, alpha)
    }
    override fun dispose() { batch.dispose(); side?.dispose(); pictures.values.forEach { it.texture.dispose() }; fonts.values.forEach { it.dispose() }; letters.pages.forEach { it.texture?.dispose() }; letters.dispose(); title.dispose(); words.dispose(); (listOf(dot, disc, rough, soft, ring, streak, fade) + puff + shard).forEach { it.texture.dispose() } }
}
