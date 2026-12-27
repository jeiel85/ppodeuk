package com.jeiel85.ppodeuk.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jeiel85.ppodeuk.R
import com.jeiel85.ppodeuk.core.SIDE
import com.jeiel85.ppodeuk.core.Scrub
import com.jeiel85.ppodeuk.core.Thing
import com.jeiel85.ppodeuk.shop.*

private object Mute : Sounds { override fun rub(speed: Float) {}; override fun squeak() {}; override fun puff() {}; override fun tok(volume: Float) {}; override fun bell() {}; override fun pop() {} }

/** A thing after so many rows of the cloth from the top down, as a hand would start; the left half of it sprayed first, if asked for. */
private fun wiped(number: Int, rows: Int, sprayed: Boolean = false, clean: Boolean = false) = Scrub(Thing(number)).also { scrub ->
    if (sprayed) { var y = 2f; while (y < SIDE) { var x = 2f; while (x < SIDE / 2) { scrub.spray(x, y); x += 3 }; y += 3 } }
    repeat(rows) { row -> var x = 0f; while (x <= SIDE) { scrub.rub(x, 3f + row * 4f); x += .5f } }
    if (clean) while (!scrub.done) scrub.help()
}.log

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. */
@Composable
private fun Screen(number: Int, wipes: Int, sprayed: Boolean = false, clean: Boolean = false, open: String = "") =
    MaterialTheme(COLOURS) { Play(remember { Chores(number, wiped(number, wipes, sprayed, clean)) }, Mute, true, {}, open = open, held = if (sprayed) 1 else 0) }

@Preview(widthDp = 360, heightDp = 760) @Composable fun First() = Screen(1, 0)
@Preview(widthDp = 360, heightDp = 760) @Composable fun Half() = Screen(2, 5)
@Preview(widthDp = 360, heightDp = 760) @Composable fun Stains() = Screen(3, 9, sprayed = true)
@Preview(widthDp = 360, heightDp = 760) @Composable fun Clean() = Screen(5, 0, clean = true)
@Preview(widthDp = 800, heightDp = 380) @Composable fun Wide() = Screen(7, 4, sprayed = true)
@Preview(widthDp = 800, heightDp = 380) @Composable fun WideClean() = Screen(7, 0, clean = true)
@Preview(widthDp = 320, heightDp = 480) @Composable fun Small() = Screen(11, 3)
@Preview(widthDp = 320, heightDp = 480, fontScale = 1.6f) @Composable fun SmallClean() = Screen(11, 0, clean = true)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Paused() = Screen(4, 6, open = "pause")
@Preview(widthDp = 411, heightDp = 914) @Composable fun PausedRules() = Screen(4, 6, open = "rules")
@Preview(widthDp = 800, heightDp = 380) @Composable fun PausedWide() = Screen(7, 4, open = "pause")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Shelved() = Screen(8, 3, open = "shelf")

/** The screens around the game. A shop that says what it is told to, and no ads: neither can be had where the pictures are drawn. `number` is the thing in hand. */
@Composable
private fun Shell(first: com.jeiel85.ppodeuk.ui.Screen = com.jeiel85.ppodeuk.ui.Screen.Title, page: String = "", number: Int = 8, offer: Offer = Offer.Closed(Why.NotOnSale), ads: Ads = NoAds, foam: Float = 0f) {
    val shop = remember { object : Shop { override val offer = offer; override fun buy(activity: android.app.Activity) {}; override fun ask() {} } }
    MaterialTheme(COLOURS) { App(remember { Chores(number, if (number == 1) "" else wiped(number, 5)) }, Mute, remember { Taste(true, true) { _, _ -> } }, shop, ads, {}, "0.2.1", first = first, page = page, foam = foam, frozen = true) }
}
/** A band where the ad would be, drawn grey. */
private object Band : Ads {
    override val on = true
    @Composable override fun Banner(modifier: Modifier) = Box(modifier.fillMaxWidth().height(58.dp).background(Color(0xFF6B7780)), contentAlignment = Alignment.Center) { Text("광고 자리", color = Color.White, fontSize = 13.sp) }
    override fun finished() {}
    override fun between(then: () -> Unit) = then()
}
@Preview(widthDp = 411, heightDp = 914) @Composable fun Mark() = Shell(com.jeiel85.ppodeuk.ui.Screen.Logo)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Menu() = Shell(number = 1)
@Preview(widthDp = 411, heightDp = 914) @Composable fun MenuGoing() = Shell(ads = Band)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Foam() = Shell(foam = .72f)
@Preview(widthDp = 411, heightDp = 914) @Composable fun FoamOff() = Shell(com.jeiel85.ppodeuk.ui.Screen.Play, foam = 1.5f)
@Preview(widthDp = 411, heightDp = 914) @Composable fun HowTo() = Shell(page = "how")
@Preview(widthDp = 411, heightDp = 914) @Composable fun Setting() = Shell(page = "settings")
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingSale() = Shell(page = "settings", number = 1, offer = Offer.Open("₩2,500"))
@Preview(widthDp = 411, heightDp = 914) @Composable fun SettingOwned() = Shell(page = "settings", offer = Offer.Owned)
@Preview(widthDp = 411, heightDp = 914) @Composable fun Credit() = Shell(page = "credits")
@Preview(widthDp = 411, heightDp = 914) @Composable fun ShelfPage() = Shell(page = "shelf", number = 12)
@Preview(widthDp = 411, heightDp = 914) @Composable fun ShelfEmpty() = Shell(page = "shelf", number = 1)
@Preview(widthDp = 914, heightDp = 411) @Composable fun MenuWide() = Shell(ads = Band)
@Preview(widthDp = 320, heightDp = 480) @Composable fun MenuSmall() = Shell(ads = Band)
@Preview(widthDp = 411, heightDp = 914, fontScale = 1.6f) @Composable fun MenuLarge() = Shell(ads = Band)
@Preview(widthDp = 600, heightDp = 960) @Composable fun MenuTablet() = Shell(ads = Band)
@Preview(widthDp = 411, heightDp = 914, fontScale = 1.6f) @Composable fun SettingLarge() = Shell(page = "settings")
@Preview(widthDp = 914, heightDp = 411) @Composable fun HowWide() = Shell(page = "how")
/** The mirror by itself: while the cloth writes the name, and under a finger that has wiped across it a moment ago. */
@Preview(widthDp = 411, heightDp = 270) @Composable fun Writing() = Mirror(400.dp, still = true, steam = remember { Steam(false).apply { gone = 2350f } })
@Preview(widthDp = 411, heightDp = 270) @Composable fun Rubbed() = Mirror(400.dp, still = true, steam = remember { Steam(true).apply { for (k in 0..40) rub(Offset(60f + k * 6, 460f - k * 3)); step(4f); for (k in 0..60) rub(Offset(300f + k * 8, 440f - k * k * .09f)); step(.05f); finger = Offset(780f, 118f) } })

// ---------------------------------------------------------------- the store's pictures (tools/store.sh)
private const val PHONE = "spec:width=1080px,height=1920px,dpi=420"
private const val COVER = "spec:width=1024px,height=500px,dpi=160"
/** The wide picture at the head of the store page: the mirror with the name over the tub, and soap bubbles beside it. */
@Preview(device = COVER) @Composable fun StoreCover() = Box(Modifier.fillMaxSize()) {
    val tiles = ImageBitmap.imageResource(R.drawable.title_wall); val tub = ImageBitmap.imageResource(R.drawable.title_tub)
    Canvas(Modifier.fillMaxSize()) {
        drawRect(wall(tiles, 88f, Offset(512f, 30f))); drawImage(tub, dstOffset = IntOffset(-44, 352), dstSize = IntSize(1112, 246), filterQuality = FilterQuality.Medium)
        for ((x, y, r) in listOf(Triple(132f, 128f, 62f), Triple(78f, 268f, 38f), Triple(196f, 262f, 24f), Triple(888f, 116f, 46f), Triple(948f, 236f, 66f), Triple(838f, 252f, 28f), Triple(60f, 62f, 20f), Triple(974f, 66f, 18f))) bubble(Offset(x, y), r, .4f)
    }
    Mirror(560.dp, Modifier.align(Alignment.TopCenter).offset(y = 22.dp), still = true)
}
@Preview(device = PHONE) @Composable fun Store1() = Shell()
@Preview(device = PHONE) @Composable fun Store2() = Screen(1, 6)
@Preview(device = PHONE) @Composable fun Store3() = Screen(15, 9, sprayed = true)
@Preview(device = PHONE) @Composable fun Store4() = Screen(5, 0, clean = true)
@Preview(device = PHONE) @Composable fun Store5() = Shell(page = "shelf", number = 12)
