package com.lexi.christmastown

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

// ======================================================================
// MARK: - Snowy Mart: scroll along the shelves, drag up to 5 things into your basket, scan them, pay
// ======================================================================

/** A painted background that fills the space (nothing if the picture isn't there). */
@Composable
fun Backdrop(name: String, modifier: Modifier = Modifier) {
    if (Art.has(name)) androidx.compose.foundation.Image(Sprites.named(name), null, modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}

private enum class MartStep { Shelves, Scan, Paid }
private const val SHELF_W = 352f

@Composable
fun MarketScreen(game: GameState) {
    var step by remember { mutableStateOf(MartStep.Shelves) }
    val basket = remember { mutableStateListOf<Snack>() }
    val scroll = rememberScrollState()
    when (step) {
        MartStep.Shelves -> Shelves(game, basket, scroll) { step = MartStep.Scan }
        MartStep.Scan -> Scanner(game, basket, onBack = { step = MartStep.Shelves }) { step = MartStep.Paid }
        MartStep.Paid -> Paid(game, basket) { basket.clear(); step = MartStep.Shelves }
    }
}

@Composable
private fun Shelves(game: GameState, basket: MutableList<Snack>, scroll: ScrollState, onNext: () -> Unit) {
    val board = remember { DragBoard<Snack>() }
    val scope = rememberCoroutineScope()
    val px = LocalDensity.current.density
    fun add(x: Snack) {
        if (basket.size >= BASKET_SIZE) { game.say("Your basket is full! $BASKET_SIZE things at a time 🧺"); Audio.play(Sfx.Oops) }
        else { basket.add(x); Audio.play(Sfx.Pop) }
    }
    BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(listOf(hex(0xD6F2EE), hex(0xFFEFF4)))).board(board)) {
        val h = maxHeight.value; val w = maxWidth.value
        val basketTop = h - 218f
        Backdrop("bg_market")
        // the shelves: swipe sideways to walk along the shop
        Row(Modifier.height(basketTop.dp).horizontalScroll(scroll).padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            for (a in Aisle.entries) ShelfUnit(a, basketTop - 20f, board, basketTop, ::add)
        }
        // arrows to walk to the next shelf
        val here = ((scroll.value / px + SHELF_W / 2) / (SHELF_W + 16f)).toInt().coerceIn(0, Aisle.entries.size - 1)
        fun walk(to: Int) { scope.launch { scroll.animateScrollTo(((SHELF_W + 16f) * to * px).toInt()) }; Audio.play(Sfx.Tap) }
        if (here > 0) RoundArrow("◀", Modifier.align(Alignment.TopStart).offset(2.dp, (basketTop / 2 - 22).dp)) { walk(here - 1) }
        if (here < Aisle.entries.size - 1) RoundArrow("▶", Modifier.align(Alignment.TopEnd).offset((-2).dp, (basketTop / 2 - 22).dp)) { walk(here + 1) }
        // the basket
        val over = board.held != null && board.at.y > basketTop - 24
        Box(Modifier.offset(0.dp, basketTop.dp).size(w.dp, 218.dp)) {
            Row(Modifier.align(Alignment.TopCenter).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (i in 0 until Aisle.entries.size) Box(Modifier.size(if (i == here) 22.dp else 9.dp, 9.dp).background(if (i == here) Pal.pink else Color.White, CircleShape))
            }
            Box(Modifier.align(Alignment.BottomStart).offset(x = 8.dp).size(290.dp, 200.dp).graphicsLayer { val k = if (over) 1.05f else 1f; scaleX = k; scaleY = k }) {
                BasketFull(basket) { i -> basket.removeAt(i); Audio.play(Sfx.Tap) }
            }
            Column(Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 10.dp).width(104.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Txt("${basket.size}/$BASKET_SIZE", 26, if (basket.size == BASKET_SIZE) Pal.green else Pal.ink, modifier = Modifier.panel(Color.White, Pal.pink, 18.dp).padding(horizontal = 14.dp, vertical = 4.dp))
                Txt(money(basket.sumOf { it.price }), 18, Pal.darkGreen)
                Btn("Pay ▶", Pal.pink, 18, Modifier.fillMaxWidth(), enabled = basket.isNotEmpty(), onClick = onNext)
            }
        }
        if (basket.isEmpty() && board.held == null) Txt("Drag food down into your basket! 🧺", 14, Color.White, align = TextAlign.Center, modifier = Modifier.offset(24.dp, (basketTop + 66).dp).width(258.dp).background(Pal.pink, RoundedCornerShape(12.dp)).padding(3.dp))
        board.held?.let { Px(it.sprite, 96.dp, Modifier.centredAt(board.at, 96f)) }
    }
}

@Composable
fun RoundArrow(t: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.size(44.dp).squish(onClick = onClick).panel(Pal.pink, Color.White, 22.dp), contentAlignment = Alignment.Center) { Txt(t, 18, Color.White) }
}

@Composable
private fun ShelfUnit(a: Aisle, height: Float, board: DragBoard<Snack>, dropY: Float, add: (Snack) -> Unit) {
    val items = remember(a) { Snack.entries.filter { it.aisle == a }.chunked(2) }
    if (Art.has(a.shelf)) { PaintedShelf(a, items, height, board, dropY, add); return }
    val edge = lerp(a.color, Pal.ink, 0.28f)
    val rowH = (height - 62f) / items.size
    Column(Modifier.size(SHELF_W.dp, height.dp).background(edge, RoundedCornerShape(26.dp)).padding(3.dp).background(a.color, RoundedCornerShape(23.dp)).padding(horizontal = 9.dp)) {
        Box(Modifier.fillMaxWidth().height(44.dp), contentAlignment = Alignment.Center) {
            Txt("❄ ${a.title} ❄", 18, Color.White)
        }
        for (row in items) {
            Box(Modifier.fillMaxWidth().height(rowH.dp).padding(bottom = 4.dp)) {
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(lerp(a.color, Color.White, 0.82f), Color.White)), RoundedCornerShape(16.dp)))
                // the shelf board, with a price tag under each food
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(26.dp).background(lerp(a.color, Color.White, 0.35f), RoundedCornerShape(bottomStart = 16.dp, bottomEnd = 16.dp)))
                Row(Modifier.fillMaxSize()) {
                    for (x in row) Box(
                        Modifier.weight(1f).fillMaxSize(),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        // three of each on the shelf, like a real shop
                        val s = (rowH - 44f).coerceIn(50f, 122f)
                        Px(x.sprite, (s * 0.8f).dp, Modifier.padding(bottom = 32.dp).offset(x = (-26).dp), alpha = 0.92f)
                        Px(x.sprite, (s * 0.8f).dp, Modifier.padding(bottom = 32.dp).offset(x = 26.dp), alpha = 0.92f)
                        key(x) { DragFront(x, board, dropY, s, add) }
                        Txt("${x.title} ${money(x.price)}", 11, Pal.ink, maxLines = 1, modifier = Modifier.padding(bottom = 5.dp).background(Color.White, RoundedCornerShape(8.dp)).padding(horizontal = 6.dp, vertical = 1.dp))
                    }
                }
            }
        }
    }
}

/** Gemini's painted shelf: the food stands on its three boards, with a price on each rail. */
@Composable
private fun PaintedShelf(a: Aisle, rows: List<List<Snack>>, height: Float, board: DragBoard<Snack>, dropY: Float, add: (Snack) -> Unit) {
    Box(Modifier.size(SHELF_W.dp, height.dp)) {
        androidx.compose.foundation.Image(Sprites.named(a.shelf), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        Txt(a.title, 17, Color.White, modifier = Modifier.align(Alignment.TopCenter).offset(y = (height * 0.055f).dp).background(lerp(a.color, Pal.ink, 0.35f), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 3.dp))
        val s = (height * 0.185f).coerceAtMost(116f)
        rows.forEachIndexed { r, row ->
            val floor = height * (0.383f + r * 0.2665f)
            row.forEachIndexed { c, x ->
                val cx = SHELF_W * (if (c == 0) 0.31f else 0.69f)
                for (dx in listOf(-25f, 25f)) Px(x.sprite, (s * 0.8f).dp, Modifier.width((s * 0.8f).dp).offset((cx + dx - s * 0.4f).dp, (floor - s * 0.86f).dp), alpha = 0.94f)
                Box(Modifier.offset((cx - s / 2).dp, (floor - s).dp).size(s.dp), contentAlignment = Alignment.BottomCenter) {
                    Px(x.sprite, s.dp, Modifier.draggable(board, x, upDownOnly = true, onTap = { add(x) }, onDrop = { if (it.y > dropY - 24) add(x) }), alpha = if (board.held == x) 0.35f else 1f)
                }
                Box(Modifier.offset((cx - 70).dp, (floor + height * 0.022f).dp).width(140.dp), contentAlignment = Alignment.Center) {
                    Txt("${x.title} ${money(x.price)}", 12, Pal.ink, maxLines = 1, modifier = Modifier.background(Color.White, RoundedCornerShape(9.dp)).padding(horizontal = 7.dp, vertical = 1.dp))
                }
            }
        }
    }
}

@Composable
private fun DragFront(x: Snack, board: DragBoard<Snack>, dropY: Float, s: Float, add: (Snack) -> Unit) {
    Px(x.sprite, s.dp, Modifier.padding(bottom = 24.dp).draggable(board, x, upDownOnly = true, onTap = { add(x) }, onDrop = { if (it.y > dropY - 24) add(x) }), alpha = if (board.held == x) 0.35f else 1f)
}

/** The basket with your food peeking out over the edge. Tap something to put it back. */
@Composable
private fun BasketFull(basket: List<Snack>, onRemove: (Int) -> Unit) {
    Box(Modifier.fillMaxSize()) {
        val img = Sprites.named("basket_front")
        // the inside of the basket, then the food, then the front of the basket over the top of it
        androidx.compose.foundation.Image(img, null, Modifier.align(Alignment.BottomCenter).size(284.dp, 150.dp), contentScale = ContentScale.FillBounds)
        basket.forEachIndexed { i, x ->
            val back = i >= 3
            val cx = if (back) 101f + (i - 3) * 86f else 64f + i * 81f
            Px(x.sprite, 84.dp, Modifier.offset((cx - 42).dp, (if (back) 14 else 36).dp).graphicsLayer { rotationZ = listOf(-8f, 5f, 9f, -5f, 7f)[i] }.squish { onRemove(i) })
        }
        androidx.compose.foundation.Image(img, null, Modifier.align(Alignment.BottomCenter).size(284.dp, 150.dp).drawWithContent { clipRect(top = size.height * 0.30f) { this@drawWithContent.drawContent() } }, contentScale = ContentScale.FillBounds)
    }
}

@Composable
private fun Scanner(game: GameState, basket: List<Snack>, onBack: () -> Unit, onPaid: () -> Unit) {
    val board = remember { DragBoard<Int>() }
    val scanned = remember { mutableStateListOf<Int>() }
    val total = scanned.sumOf { basket[it].price }
    fun scan(i: Int) { if (i !in scanned) { scanned.add(i); Audio.play(Sfx.Ding) } }
    BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(listOf(hex(0xD6F2EE), hex(0xFFEFF4)))).board(board)) {
        val h = maxHeight.value
        Backdrop("bg_market")
        Column(Modifier.fillMaxWidth().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Txt(if (scanned.size < basket.size) "Drag your food onto the till. Beep! 🎶" else "All done! Time to pay 💖", 18, align = TextAlign.Center, modifier = Modifier.panel(Color.White, Pal.pink).padding(horizontal = 14.dp, vertical = 7.dp))
            Bob(if (board.held != null) 5f else 1f, 380) { Px("register", 230.dp) }
            Column(Modifier.width(300.dp).panel(Color.White, Pal.green).padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                for (i in scanned) Row(Modifier.fillMaxWidth()) { Txt(basket[i].title, 15, modifier = Modifier.weight(1f)); Txt(money(basket[i].price), 15, Pal.brown) }
                Row(Modifier.fillMaxWidth()) { Txt("Total", 19, Pal.darkGreen, modifier = Modifier.weight(1f)); Txt(money(total), 19, Pal.darkGreen) }
            }
        }
        // the counter with your shopping
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(236.dp).background(hex(0xC58A5C), RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)).padding(top = 3.dp).background(Brush.verticalGradient(listOf(hex(0xFBE3C6), hex(0xF1C99B))), RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)))
        basket.forEachIndexed { i, x ->
            if (i !in scanned) {
                val c = Offset(if (i < 3) 76f + i * 126f else 138f + (i - 3) * 126f, if (i < 3) h - 182f else h - 100f)
                Px(x.sprite, 92.dp, Modifier.centredAt(c, 92f).draggable(board, i, onTap = { scan(i) }, onDrop = { if (it.y < h - 236f) scan(i) }), alpha = if (board.held == i) 0.25f else 1f)
            }
        }
        if (scanned.size == basket.size) Column(Modifier.align(Alignment.BottomCenter).padding(24.dp).width(300.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Btn("💳 Pay ${money(total)}", Pal.green, 22, Modifier.fillMaxWidth()) { if (game.checkout(basket.toList())) onPaid() }
            Btn("◀ Back to the shelves", Pal.night, 15, Modifier.fillMaxWidth(), onClick = onBack)
        }
        board.held?.let { Px(basket[it].sprite, 104.dp, Modifier.centredAt(board.at, 104f)) }
    }
}

@Composable
private fun Paid(game: GameState, basket: List<Snack>, onMore: () -> Unit) {
    Column(Modifier.fillMaxWidth().panel(Color.White, Pal.pink, 26.dp).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Bob(5f, 600) { Px("picnic", 170.dp) }
        Txt("Yum! It's all in your picnic basket!", 21, Pal.pink, align = TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { for (x in basket) Px(x.sprite, 56.dp) }
        Btn("🏠 Eat at my house", Pal.pink, 18, Modifier.fillMaxWidth()) { game.picnicInPark = false; game.go(Place.Picnic) }
        Btn("🌲 Picnic in the park", Pal.green, 18, Modifier.fillMaxWidth()) { game.picnicInPark = true; game.go(Place.Picnic) }
        Btn("🧺 Keep shopping", Pal.blue, 16, Modifier.fillMaxWidth(), onClick = onMore)
        Txt("Your food stays in your picnic basket until you eat it.", 13, Pal.brown, align = TextAlign.Center)
    }
}
