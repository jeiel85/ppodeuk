package com.jeiel85.ppodeuk.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private val DUSK = Color(0xFF20263A)
private val MILK = Color(0xFFFFF6E3)
private val SUN = Color(0xFFFFC857)

/**
 * The studio's mark, shown for a moment when the game is opened: it comes up from below, stays, and gives way to the title (`done`). A touch sends it away at once.
 * The mark is the letters E and L laid out of bars on a rounded tile, with the studio's name under it. `frozen` draws it as it stands, for a picture.
 */
@Composable
fun Logo(done: () -> Unit, frozen: Boolean = false) {
    val up = remember { Animatable(if (frozen) 1f else 0f) }
    if (!frozen) LaunchedEffect(Unit) { up.animateTo(1f, tween(520, easing = FastOutSlowInEasing)); delay(900); done() }
    Box(
        Modifier.fillMaxSize().background(DUSK).clickable(remember { MutableInteractionSource() }, null, onClick = done).semantics { contentDescription = "EL Studio" },
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.graphicsLayer { alpha = up.value; translationY = (1f - up.value) * 36.dp.toPx() }, horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.size(104.dp)) {
                val u = size.width / 13f; val round = CornerRadius(u * .55f)
                drawRoundRect(MILK, cornerRadius = CornerRadius(u * 3f))
                // E: a stem and three bars; L: a stem and a foot. The middle bar of the E is the one bright thing.
                drawRoundRect(DUSK, Offset(u * 2.6f, u * 3.4f), Size(u * 1.3f, u * 6.2f), round)
                drawRoundRect(DUSK, Offset(u * 2.6f, u * 3.4f), Size(u * 3.6f, u * 1.3f), round)
                drawRoundRect(SUN, Offset(u * 2.6f, u * 5.85f), Size(u * 3f, u * 1.3f), round)
                drawRoundRect(DUSK, Offset(u * 2.6f, u * 8.3f), Size(u * 3.6f, u * 1.3f), round)
                drawRoundRect(DUSK, Offset(u * 7.4f, u * 3.4f), Size(u * 1.3f, u * 6.2f), round)
                drawRoundRect(DUSK, Offset(u * 7.4f, u * 8.3f), Size(u * 3.2f, u * 1.3f), round)
            }
            Text("EL Studio", Modifier.padding(top = 18.dp), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = MILK, letterSpacing = 3.sp)
        }
    }
}
