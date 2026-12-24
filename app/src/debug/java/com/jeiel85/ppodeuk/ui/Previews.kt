package com.jeiel85.ppodeuk.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.jeiel85.ppodeuk.core.SIDE
import com.jeiel85.ppodeuk.core.Scrub
import com.jeiel85.ppodeuk.core.Thing

/** The screens as pictures, for looking at them without a device: `android preview render` draws each of these. */
@Composable
private fun Screen(number: Int, wipes: Int, sprayed: Boolean = false, clean: Boolean = false) {
    val sound = remember { object : Sounds { override fun rub(speed: Float) {}; override fun squeak() {}; override fun puff() {}; override fun tok(volume: Float) {}; override fun bell() {} } }
    val scrub = remember {
        Scrub(Thing(number)).also { scrub ->
            if (sprayed) { var y = 2f; while (y < SIDE) { var x = 2f; while (x < SIDE / 2) { scrub.spray(x, y); x += 3 }; y += 3 } }
            // Rows of the cloth from the top down, as a hand would start.
            repeat(wipes) { row -> var x = 0f; while (x <= SIDE) { scrub.rub(x, 3f + row * 4f); x += .5f } }
            if (clean) while (!scrub.done) scrub.help()
        }
    }
    val look = remember { Look(scrub.thing.picture.ground) }
    MaterialTheme(lightColorScheme(primary = look.ink, surface = look.ground, onSurface = look.ink)) {
        Box(Modifier.fillMaxSize().background(look.ground)) { Play(scrub, look, sound, true, if (sprayed) 1 else 0, {}, {}, {}, {}, {}) }
    }
}

@Preview(name = "first", widthDp = 360, heightDp = 760) @Composable private fun First() = Screen(1, 0)
@Preview(name = "half", widthDp = 360, heightDp = 760) @Composable private fun Half() = Screen(2, 5)
@Preview(name = "stains", widthDp = 360, heightDp = 760) @Composable private fun Stains() = Screen(3, 9, sprayed = true)
@Preview(name = "clean", widthDp = 360, heightDp = 760) @Composable private fun Clean() = Screen(5, 0, clean = true)
@Preview(name = "wide", widthDp = 800, heightDp = 380) @Composable private fun Wide() = Screen(7, 4, sprayed = true)
@Preview(name = "small", widthDp = 320, heightDp = 480) @Composable private fun Small() = Screen(11, 3)

@Preview(name = "shelf", widthDp = 360, heightDp = 760)
@Composable
private fun Shelved() {
    val look = remember { Look(Thing(8).picture.ground) }
    MaterialTheme(lightColorScheme(primary = look.ink, surface = look.ground, onSurface = look.ink)) {
        Box(Modifier.fillMaxSize().background(look.ground)) { Shelf(7, look) {} }
    }
}
