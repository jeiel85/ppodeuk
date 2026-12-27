package com.jeiel85.ppodeuk.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.jeiel85.ppodeuk.R
import com.jeiel85.ppodeuk.core.CLOTH
import com.jeiel85.ppodeuk.core.PICTURES
import com.jeiel85.ppodeuk.core.SIDE
import com.jeiel85.ppodeuk.core.SPRAY
import com.jeiel85.ppodeuk.core.STAINS_FROM
import com.jeiel85.ppodeuk.core.Scrub
import com.jeiel85.ppodeuk.core.Thing
import com.jeiel85.ppodeuk.shop.Offer
import com.jeiel85.ppodeuk.shop.Shop
import com.jeiel85.ppodeuk.shop.Why
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val POLICY = "https://jeiel85.github.io/ppodeuk/privacy.html"
private val FAINT = Color(0xFF4F7680)
private val LINE = Color(0xFFD9E9E8)
val SHEET = Color(0xFFFBFEFF)
private val HOT = Color(0xFFB3362B)

/**
 * A page over the title: the same tiled wall, paler, under an edge of foam that carries the page's name. What it holds stands on white plates, and scrolls, if `scrolls`; if not, it is given all the room there is.
 * `note` is a word or two at the end of the edge; `most` is how wide the plates grow.
 */
@Composable
private fun Page(name: String, close: () -> Unit, note: String = "", scrolls: Boolean = true, most: Dp = 500.dp, content: @Composable ColumnScope.() -> Unit) {
    val tiles = ImageBitmap.imageResource(R.drawable.title_wall); val brush = rememberFoam()
    Box(
        // (A touch on the page goes no further: the title is under it.)
        Modifier.fillMaxSize().drawBehind { drawRect(wall(tiles, 54.dp.toPx(), Offset(size.width / 2, 0f))); drawRect(Color.White.copy(alpha = .45f)) }.pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = name },
    ) {
        val sides = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)
        val top = WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding() + 58.dp
        if (scrolls) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).windowInsetsPadding(sides).padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(top + 24.dp)); Column(Modifier.widthIn(max = most).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
            Spacer(Modifier.height(16.dp)); Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.safeDrawing))
        } else Column(Modifier.fillMaxSize().windowInsetsPadding(sides).padding(top = top), content = content)
        Box(
            Modifier.fillMaxWidth().drawBehind { foamEdge(size.height, brush) }.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)).height(58.dp).padding(horizontal = 4.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(Modifier.clip(CircleShape).background(SHEET.copy(alpha = .9f)).padding(end = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(close, Modifier.size(48.dp)) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "돌아가기", tint = INK) }
                Text(name, Modifier.semantics { heading() }, fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.Black, color = INK, maxLines = 1)
            }
            if (note != "") Text(note, Modifier.align(Alignment.CenterEnd).padding(end = 12.dp).clip(CircleShape).background(SHEET.copy(alpha = .9f)).padding(horizontal = 14.dp, vertical = 8.dp), fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold, color = INK, maxLines = 1)
        }
    }
}
/** A white plate on the wall, with what it is about at its head. */
@Composable
private fun Plate(name: String = "", content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().drawBehind { drawRoundRect(Color(0xFF1C6B4A).copy(alpha = .10f), Offset(0f, 3.dp.toPx()), size, CornerRadius(20.dp.toPx())) }.clip(RoundedCornerShape(20.dp)).background(SHEET).padding(horizontal = 18.dp, vertical = 8.dp),
) {
    if (name != "") Text(name, Modifier.padding(top = 8.dp, bottom = 2.dp).semantics { heading() }, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Black, color = Color(0xFF1D6E7D))
    content()
}

// ---------------------------------------------------------------- the shelf

/** The things cleaned so far, each a picture tile in the wall; the tiles of those still to come are plain. After the last thing the first comes again, so there can be more cleaned than there are tiles. */
@Composable
internal fun Shelf(cleaned: Int, close: () -> Unit) = Page("닦은 물건", close, if (cleaned > 0) "${cleaned}개" else "", scrolls = false) {
    // (The pictures come a moment after the page, off the main thread; a preview has no such moment.)
    val context = LocalContext.current; val still = LocalInspectionMode.current
    fun small(i: Int) = BitmapFactory.decodeResource(context.resources, ART[i], BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap()
    LazyVerticalGrid(GridCells.Adaptive(108.dp), Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 760.dp), contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 24.dp, bottom = 16.dp + WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (cleaned == 0) item(span = { GridItemSpan(maxLineSpan) }) { Text("아직 닦은 물건이 없어요", Modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(20.dp)).background(SHEET).padding(18.dp), fontSize = 16.sp, color = INK, textAlign = TextAlign.Center) }
        items(PICTURES.size) { i ->
            val there = i < cleaned; val own = Color(0xFF000000.toInt() or PICTURES[i].ground)
            Column(Modifier.clip(RoundedCornerShape(10.dp)).background(if (there) own else Color(0xFFB4ECCB)).glazed().semantics(mergeDescendants = true) { }) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                    if (there) { val picture by produceState(remember(i) { if (still) small(i) else null }, i) { if (value == null) value = withContext(Dispatchers.Default) { small(i) } }; picture?.let { Image(it, null, Modifier.fillMaxSize()) } }
                }
                if (there) Text(PICTURES[i].name, Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 9.dp), color = Look(PICTURES[i].ground).ink, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                else Text("", Modifier.padding(bottom = 9.dp), fontSize = 14.sp, lineHeight = 18.sp)
            }
        }
    }
}
/** The glaze of a tile: light along its top and left, a little shade along its foot and right. */
private fun Modifier.glazed(round: Dp = 10.dp) = drawWithContent {
    drawContent(); val r = CornerRadius(round.toPx()); val line = 2.dp.toPx()
    drawRoundRect(Brush.linearGradient(listOf(Color.White.copy(alpha = .75f), Color.White.copy(alpha = .15f), Color(0xFF2E7D5B).copy(alpha = .28f)), Offset.Zero, Offset(size.width, size.height)), Offset(line / 2, line / 2), Size(size.width - line, size.height - line), r, style = Stroke(line))
}

// ---------------------------------------------------------------- how to play

/** How the game is played: what each tool does, in the order they are needed. */
internal val RULES = listOf("천으로 문지르면 먼지가 닦여요.", "얼룩은 분무기로 적시고 닦아요.", "전구는 한 군데를 대신 닦아 줘요.", "조금 남은 자리에는 고리가 떠요.")

/** The rules, each with the sign of what it speaks of. The one that is being shown (`now`) is ringed. */
@Composable
internal fun Rules(now: Int = -1) {
    for ((k, words) in RULES.withIndex()) Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(52.dp).drawBehind { drawCircle(Color(0xFFE4F3F2)); if (k == now) drawCircle(INK, style = Stroke(3.dp.toPx()), radius = size.width / 2 - 1.5.dp.toPx()) }, contentAlignment = Alignment.Center) {
            if (k == 2) Icon(Icons.Outlined.Lightbulb, null, Modifier.size(26.dp), INK)
            else Canvas(Modifier.size(40.dp)) { when (k) { 0 -> clothSign(); 1 -> spraySign(INK); else -> { drawCircle(INK, size.width * .36f, style = Stroke(2.5.dp.toPx())); drawCircle(INK.copy(alpha = .35f), size.width * .2f, style = Stroke(2.dp.toPx())) } } }
        }
        Text(words, Modifier.padding(start = 14.dp), fontSize = 16.sp, lineHeight = 22.sp, color = INK)
    }
}

/** A thing that is cleaned by itself, over and over, to show how it goes: the cloth takes the dust, the spray wets the stains, the cloth takes them too. */
private class Lesson(frozen: Boolean) {
    var scrub = Scrub(Thing(STAINS_FROM)); private set
    /** Which rule is being shown: the cloth (0), or the spray (1). */
    var tool by mutableIntStateOf(0); private set
    var at = Offset(-9f, 0f); private set
    private val rows = scrub.thing.own.map { it / SIDE }.let { own -> (own.min() + 1..own.max() step 4).toList() }
    private var stains = emptyList<Offset>()
    private var along = 0f
    /** 0: the cloth over the dust; 1: the spray over the stains; 2: the cloth over the wet; 3: clean, for a while. */
    private var part = 0
    val clean get() = part == 3
    init { if (frozen) repeat(60) { step(1 / 30f) } }

    fun step(dt: Float) {
        when (part) {
            0, 2 -> {
                tool = 0; var left = dt * 165f
                while (left > 0f) {
                    left -= .5f; along += .5f; val row = (along / WAY).toInt()
                    if (row >= rows.size) { along = 0f; if (part == 0) { stains = spots(); part = 1 } else if (scrub.done) part = 3; return }
                    val x = 4f + (along % WAY); at = Offset(if (row % 2 == 0) x else SIDE - x, rows[row] + .5f); repeat(if (part == 0) 2 else 5) { scrub.rub(at.x, at.y) }
                }
            }
            1 -> { tool = 1; val was = (along / .34f).toInt(); along += dt; val k = (along / .34f).toInt(); if (was >= stains.size) { along = 0f; part = 2 } else { at = stains[was]; if (k != was) scrub.spray(at.x, at.y) } }
            else -> { along += dt; if (along > 1.6f) { along = 0f; part = 0; scrub = Scrub(Thing(STAINS_FROM)) } }
        }
    }
    /** Where to spray so that every stain is wetted. */
    private fun spots(): List<Offset> = buildList {
        val left = scrub.thing.own.filter { scrub.grime[it] > 0 }.toMutableList()
        while (left.isNotEmpty()) { val c = left[left.size / 2]; val p = Offset(c % SIDE + .5f, c / SIDE + .5f); add(p); left.removeAll { (Offset(it % SIDE + .5f, it / SIDE + .5f) - p).getDistance() < SPRAY - 1 } }
    }
    private companion object { const val WAY = SIDE - 8f }
}

/** How to play: a kettle that is cleaned by itself, and what each tool does. */
@Composable
internal fun How(frozen: Boolean = false, close: () -> Unit) = Page("놀이 방법", close, most = 720.dp) {
    val wide = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp && it.screenWidthDp >= 560 }
    val lesson = remember { Lesson(frozen) }; val picture = ImageBitmap.imageResource(ART[STAINS_FROM - 1]); val dirt = remember { Dirt(picture, lesson.scrub.thing).also { it.paint(lesson.scrub) } }; var frame by remember { mutableIntStateOf(0) }
    if (!frozen) LaunchedEffect(Unit) { var before = withFrameNanos { it }; while (true) { val now = withFrameNanos { it }; lesson.step(((now - before) / 1e9f).coerceAtMost(.05f)); before = now; dirt.paint(lesson.scrub); frame++ } }
    @Composable fun Shown(modifier: Modifier) = Canvas(modifier.widthIn(max = 260.dp).fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(20.dp)).glazed(20.dp).semantics { contentDescription = "주전자를 닦는 모습" }) {
        if (frame < 0) return@Canvas
        val whole = IntSize(size.width.toInt(), size.height.toInt()); val cell = size.width / SIDE; drawImage(picture, dstSize = whole); drawImage(dirt.image, dstSize = whole)
        when { lesson.clean -> glint(Offset(size.width * .36f, size.height * .4f), cell * 5, Color.White); lesson.tool == 0 -> cloth(lesson.at * cell, cell * CLOTH * 2.6f, -8f, .97f); else -> spray(lesson.at * cell, cell * SPRAY) }
    }
    // The rules stand under the picture, or beside it on a wide screen.
    val now = if (lesson.clean) -1 else lesson.tool
    if (wide) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) { Shown(Modifier.weight(.42f)); Box(Modifier.weight(.58f)) { Plate { Rules(now) } } }
    else { Shown(Modifier.align(Alignment.CenterHorizontally)); Box(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 500.dp)) { Plate { Rules(now) } } }
}
/** The reach of the spray under a finger. */
internal fun DrawScope.spray(at: Offset, reach: Float) { drawCircle(WATER.copy(alpha = .16f), reach, at); drawCircle(WATER.copy(alpha = .7f), reach, at, style = Stroke(2.dp.toPx())) }

// ---------------------------------------------------------------- settings

/**
 * The settings: sound and the shakes in the hand, what was cleaned, which can be wiped (`wipe`), and taking the ads away for good (`buy` opens Play's sheet).
 * What is shown about the ads is what the shop knows: a price to buy at only when Play named one.
 */
@Composable
internal fun Settings(taste: Taste, shop: Shop, chores: Chores, version: String, buy: () -> Unit, wipe: () -> Unit, close: () -> Unit) = Page("설정", close) {
    var asking by remember { mutableStateOf(false) }; val scrub = chores.scrub; val begun = remember(scrub) { chores.begun }; val cleaned = chores.cleaned
    Plate { Toggle("소리", taste.sound) { taste.sound(it) }; HorizontalDivider(color = LINE); Toggle("진동", taste.feel) { taste.feel(it) } }

    Plate("기록") {
        if (begun) Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp)) { Count("닦은 물건", "${cleaned}개"); if (!scrub.done) Count(scrub.thing.name, "${scrub.percent}%") }
        else Text("아직 기록이 없어요", Modifier.padding(top = 8.dp), fontSize = 15.sp, color = INK)
        TextButton({ asking = true }, Modifier.heightIn(min = 48.dp), enabled = begun, contentPadding = PaddingValues(0.dp)) { Text("기록 지우기", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = if (begun) HOT else FAINT.copy(alpha = .55f)) }
    }

    Plate("광고") {
        val offer = shop.offer
        Text("광고 영구 제거", Modifier.padding(top = 6.dp), fontSize = 17.sp, fontWeight = FontWeight.Bold, color = INK)
        Text("한 번 사면 이 게임의 광고가 모두 사라져요.", Modifier.padding(top = 3.dp), fontSize = 14.sp, lineHeight = 20.sp, color = FAINT)
        when (offer) {
            Offer.Owned -> Row(Modifier.padding(top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, Modifier.size(22.dp), tint = Color(0xFF1D8A6A)); Text("광고를 지웠어요", Modifier.padding(start = 6.dp), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = INK)
            }
            is Offer.Open -> Button(buy, Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 52.dp), shape = CircleShape) { Text("${offer.price}에 사기", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            else -> Text(
                when (offer) {
                    Offer.Waiting -> "결제가 끝나기를 기다리고 있어요."
                    is Offer.Closed -> when (offer.why) { Why.NoPlay -> "이 기기에서는 Play 결제를 쓸 수 없어요."; Why.NotOnSale -> "아직 판매를 시작하지 않았어요."; Why.NoAnswer -> "Play 스토어에 닿지 못했어요." }
                    else -> "Play 스토어에 물어보는 중이에요."
                },
                Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFFE4F3F2)).padding(horizontal = 14.dp, vertical = 11.dp), fontSize = 14.sp, lineHeight = 20.sp, color = INK,
            )
        }
        // (Asked again, Play also finds a purchase that was made on another device.)
        if (offer != Offer.Owned) TextButton({ shop.ask() }, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) { Text("구매 복원", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = INK) }
    }
    Plate { Policy(); Text("버전 $version", Modifier.padding(bottom = 8.dp).fillMaxWidth(), fontSize = 13.sp, color = FAINT, textAlign = TextAlign.Center) }

    if (asking) AlertDialog(
        onDismissRequest = { asking = false }, title = { Text("기록을 지울까요?") },
        text = { Text(if (cleaned > 0) "닦은 물건 ${cleaned}개가 모두 지워지고, 첫 물건부터 다시 닦아요." else "닦던 ${scrub.thing.name}에 먼지가 다시 쌓여요.") },
        confirmButton = { TextButton({ asking = false; wipe() }) { Text("지우기", color = HOT) } }, dismissButton = { TextButton({ asking = false }) { Text("닫기", color = INK) } }, containerColor = SHEET,
    )
}

/** A number of the record over what it counts. */
@Composable
private fun RowScope.Count(what: String, number: String) = Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
    // (Set by the line the letters stand on: with and without Hangul in it a line is not as high.)
    Text(number, Modifier.paddingFromBaseline(top = 28.sp, bottom = 9.sp), fontSize = 22.sp, fontWeight = FontWeight.Black, color = INK, maxLines = 1); Text(what, fontSize = 13.sp, lineHeight = 18.sp, color = FAINT, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** The way to the privacy policy, which is a page on the web. Where nothing can open it, its address is written out to be read. */
@Composable
private fun Policy() {
    val context = LocalContext.current; var bare by remember { mutableStateOf(false) }
    TextButton({ try { context.startActivity(Intent(Intent.ACTION_VIEW, POLICY.toUri())) } catch (_: ActivityNotFoundException) { bare = true } }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("개인정보처리방침", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = INK) }
    if (bare) Text(POLICY, Modifier.padding(bottom = 10.dp).fillMaxWidth(), fontSize = 14.sp, color = INK, textAlign = TextAlign.Center)
}
@Composable
private fun Toggle(name: String, on: Boolean, set: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(on, role = Role.Switch, onValueChange = set), verticalAlignment = Alignment.CenterVertically,
) { Text(name, Modifier.weight(1f), fontSize = 16.sp, color = INK); Switch(on, null) }

// ---------------------------------------------------------------- credits

/** Who made the game, and what it is made with. */
@Composable
internal fun Credits(version: String, close: () -> Unit) = Page("만든 이들", close) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Mirror(236.dp, still = true); Text("버전 $version", Modifier.padding(top = 10.dp).clip(CircleShape).background(SHEET.copy(alpha = .9f)).padding(horizontal = 12.dp, vertical = 3.dp), fontSize = 13.sp, color = INK)
    }
    Plate("만든 곳") { Line("기획 · 개발", "EL Studio"); HorizontalDivider(color = LINE); Line("그림", "이미지 생성 AI로 그렸어요"); HorizontalDivider(color = LINE); Line("소리", "게임 안에서 만들어 내는 소리예요") }
    Plate("쓰인 것들") {
        Line("Jetpack Compose · AndroidX", "Apache License 2.0"); HorizontalDivider(color = LINE); Line("Kotlin · kotlinx.coroutines", "Apache License 2.0"); HorizontalDivider(color = LINE)
        Line("Google Mobile Ads SDK", "Google"); HorizontalDivider(color = LINE); Line("Google Play Billing Library", "Google")
    }
    Text("© 2026 EL Studio", Modifier.align(Alignment.CenterHorizontally).clip(CircleShape).background(SHEET.copy(alpha = .9f)).padding(horizontal = 12.dp, vertical = 3.dp), fontSize = 13.sp, color = INK)
}

@Composable
private fun Line(what: String, who: String) = Column(Modifier.fillMaxWidth().padding(vertical = 9.dp).semantics(mergeDescendants = true) {}) {
    Text(what, fontSize = 13.sp, color = FAINT); Text(who, Modifier.padding(top = 2.dp), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = INK)
}

// ---------------------------------------------------------------- panels over the game

/** A panel over the game, on its own white plate under an edge of foam. A touch beside it closes it. */
@Composable
internal fun Panel(name: String, shade: Color, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Box(
    Modifier.fillMaxSize().background(shade.copy(alpha = .4f)).pointerInput(Unit) { detectTapGestures { close() } }.safeDrawingPadding().padding(20.dp), contentAlignment = Alignment.Center,
) {
    val brush = rememberFoam()
    Column(
        Modifier.widthIn(max = 340.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(SHEET).pointerInput(Unit) { detectTapGestures { } }.semantics { paneTitle = name }.drawBehind { foamEdge(56.dp.toPx(), brush) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) { Text(name, Modifier.clip(CircleShape).background(SHEET.copy(alpha = .9f)).padding(horizontal = 18.dp, vertical = 4.dp).semantics { heading() }, fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Black, color = INK) }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}
/** A wide button of a panel: the first of them is dark, the others pale. */
@Composable
internal fun Wide(text: String, first: Boolean, onClick: () -> Unit) = Button(
    onClick, Modifier.width(232.dp).heightIn(min = 52.dp), shape = CircleShape, colors = if (first) ButtonDefaults.buttonColors(INK, Color.White) else ButtonDefaults.buttonColors(Color(0xFFE4F3F2), INK),
) { Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
