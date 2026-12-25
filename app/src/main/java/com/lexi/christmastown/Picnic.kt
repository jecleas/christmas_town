package com.lexi.christmastown

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

// ======================================================================
// MARK: - Picnic: drag food to your mouth, or feed your friends. At your house or in the Snow Park.
// ======================================================================

/** One food on the picnic blanket. */
private class Dishful(val id: Int, val snack: Snack?, val skewer: List<Candied>?) {
    val bites = skewer?.size ?: BITES
    val title = snack?.title ?: "My Tanghulu"
    val energy = if (snack != null) (snack.energy + BITES - 1) / BITES else 4
}

/** The food with [eaten] bites gone. Cups and bowls stay whole (the food inside goes down with the dots under them). */
private fun picture(d: Dishful, eaten: Int): ImageBitmap {
    if (d.skewer != null) return skewerImage(d.skewer, true, d.skewer.size - eaten)
    val s = d.snack!!
    if (eaten == 0 || s.eat != Eat.Bite) return Sprites.named(s.sprite)
    val img = Sprites.named(s.sprite)
    return Sprites.paint("bitten|${s.name}|$eaten", img.width, img.height) {
        drawImage(img)
        // nibbles along the top right corner
        val r = size.minDimension * 0.17f
        val at = if (eaten == 1) listOf(0.80f to 0.16f, 0.98f to 0.30f, 0.64f to 0.03f) else listOf(0.80f to 0.16f, 0.98f to 0.30f, 0.64f to 0.03f, 0.62f to 0.34f, 0.82f to 0.50f, 0.42f to 0.16f, 1f to 0.6f, 0.26f to 0.0f)
        for ((x, y) in at) drawCircle(Color.Black, r * 1.25f, Offset(x * size.width, y * size.height), blendMode = BlendMode.Clear)
    }
}

/** What you hold while dragging: a fork twirled with noodles for ramen and udon, else the food itself. */
private fun inHand(d: Dishful, eaten: Int) = if (d.snack?.eat == Eat.Fork) Sprites.named("fork_noodle") else picture(d, eaten)

private val yums = listOf("Yum! 😋", "Mmmm! 💖", "So tasty! ✨", "More please! 🥰", "Munch munch!", "Wow, delicious!")

@Composable
fun PicnicScreen(game: GameState) {
    val guests = remember { mutableStateListOf<Npc>().apply { addAll(npcs.filter { it.name in game.s.homeGuests }.take(MAX_PICNIC_FRIENDS)) } }
    var started by remember { mutableStateOf(false) }
    if (started) Feast(game, guests.toList()) { started = false } else PicnicPlan(game, guests) { started = true }
}

@Composable
private fun PicnicPlan(game: GameState, guests: MutableList<Npc>, onStart: () -> Unit) {
    val food = game.s.pantry.values.sum() + game.s.skewers.size
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Px("picnic", 100.dp)
            Bubble(if (food > 0) "You have $food yummy thing${if (food == 1) "" else "s"} to share!" else "Your picnic basket is empty! Go and get some food first.", 230.dp)
        }
        Column(Modifier.fillMaxWidth().panel(Color.White, Pal.pink, 24.dp).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Txt("Where?", 18, Pal.pink)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (park in listOf(false, true)) {
                    val on = game.picnicInPark == park
                    Column(Modifier.weight(1f).squish { game.picnicInPark = park; Audio.play(Sfx.Pop) }.panel(if (on) Pal.blush else Color.White, if (on) Pal.pink else hex(0xE6D3DA), 20.dp).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Px(if (park) "snowman" else "fireplace", 70.dp); Txt(if (park) "🌲 Snow Park" else "🏠 My house", 16)
                    }
                }
            }
            Txt("Who's coming? (up to $MAX_PICNIC_FRIENDS)", 18, Pal.pink)
            Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in npcs.sortedByDescending { game.hearts(it) }.chunked(4)) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (n in row) {
                        val on = n in guests
                        Column(Modifier.width(86.dp).squish {
                            if (on) guests.remove(n) else if (guests.size < MAX_PICNIC_FRIENDS) { guests.add(n); Audio.play(Sfx.Ding) } else game.say("The blanket fits $MAX_PICNIC_FRIENDS friends! 🧺")
                        }.panel(if (on) Pal.blush else Color.White, if (on) Pal.pink else hex(0xE6D3DA), 18.dp).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            ElfPx(n.look, 66.dp); Txt(n.name, 11, maxLines = 1)
                        }
                    }
                }
            }
        }
        if (food > 0) Btn("🧺 Let's eat!", Pal.pink, 22, Modifier.fillMaxWidth(), onClick = onStart)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("🛒 Snowy Mart", hex(0x3FA899), 16, Modifier.weight(1f)) { game.go(Place.Market) }
            Btn("🍡 Make tanghulu", Pal.purple, 16, Modifier.weight(1f)) { game.go(Place.Tanghulu) }
        }
    }
}

@Composable
private fun Feast(game: GameState, guests: List<Npc>, onEnd: () -> Unit) {
    val board = remember { DragBoard<Dishful>() }
    val food = remember {
        mutableStateListOf<Dishful>().apply {
            var id = 0
            for (k in game.s.skewers) add(Dishful(id++, null, k))
            for ((x, n) in game.s.pantry) repeat(n) { add(Dishful(id++, x, null)) }
        }
    }
    val eaten = remember { mutableStateMapOf<Int, Int>() }
    var chewing by remember { mutableIntStateOf(-1) }        // who's chewing (0 = you)
    var chewUntil by remember { mutableLongStateOf(0L) }
    var said by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var bites by remember { mutableIntStateOf(0) }
    LaunchedEffect(bites) { if (bites > 0) { delay(850); chewing = -1; delay(900); said = null } }

    BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).board(board)) {
        val w = maxWidth.value; val h = maxHeight.value
        // the place
        if (game.picnicInPark) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(hex(0xA9D3F5), hex(0xF4FAFF)))))
            Backdrop("bg_park"); Snow(game.now, count = 24)
        } else Canvas(Modifier.fillMaxSize()) { val r = rooms.first(); roomPicture(hex(r.wall), hex(r.stripe), h * 0.5f * density, game.now) }
        val mid = h * 0.60f
        if (Art.has("blanket")) androidx.compose.foundation.Image(Sprites.named("blanket"), null, Modifier.offset((-34).dp, (mid - 14).dp).requiredSize((w + 68).dp, (h - mid + 40).dp), contentScale = androidx.compose.ui.layout.ContentScale.FillBounds)
        else Canvas(Modifier.fillMaxSize()) { blanket(mid) }

        // everyone sitting together
        val n = guests.size + 1
        val eh = when (n) { 1 -> 230f; 2 -> 200f; 3 -> 164f; else -> 140f }
        val ew = eh * SHEET_W / SHEET_H
        val gap = (w - 16f) / n
        val feet = mid + 34f
        fun mouth(i: Int) = Offset(8f + gap * (i + 0.5f), feet - eh + eh * 0.47f)
        fun nearest(p: Offset) = (0 until n).minByOrNull { (mouth(it) - p).getDistance() }!!.takeIf { (mouth(it) - p).getDistance() < eh * 0.30f }
        val held = board.held
        val hot = if (held != null) (0 until n).firstOrNull { (mouth(it) - board.at).getDistance() < eh * 0.62f } else null
        for (i in 0 until n) {
            val look = if (i == 0) game.s.look else guests[i - 1].look
            val mood = if (chewing == i) Mood.Chew else if (hot == i) Mood.Open else Mood.Happy
            val c = Offset(8f + gap * (i + 0.5f), feet - eh / 2)
            Box(Modifier.centredAt(c, ew, eh)) { Bob(if (chewing == i) 5f else 1.5f, if (chewing == i) 140 else 900 + i * 90) { Px(Sprites.elf(look, mood), eh.dp) } }
            Txt(if (i == 0) "You" else guests[i - 1].name, 13, Color.White, maxLines = 1, modifier = Modifier.offset((c.x - 34).dp, (feet + 2).dp).background(if (i == 0) Pal.pink else Pal.purple, RoundedCornerShape(10.dp)).padding(horizontal = 9.dp, vertical = 1.dp))
            said?.takeIf { it.first == i }?.let { Txt(it.second, 13, align = TextAlign.Center, maxLines = 2, modifier = Modifier.offset((c.x - 55).coerceIn(2f, w - 112f).dp, (feet - eh - 44).coerceAtLeast(4f).dp).width(110.dp).panel(Color.White, Pal.pink, 14.dp).padding(4.dp)) }
        }

        fun feed(d: Dishful, p: Offset) {
            val i = nearest(p) ?: return
            val now = System.currentTimeMillis()
            if (now < chewUntil || d !in food) return                 // still chewing the last bite
            chewUntil = now + 800
            val done = (eaten[d.id] ?: 0) + 1
            if (done == 1) { if (d.snack != null) game.openSnack(d.snack) else game.openSkewer(food.filter { it.skewer != null && (eaten[it.id] ?: 0) == 0 }.indexOf(d)) }
            eaten[d.id] = done
            chewing = i; said = i to yums.random(); bites++
            game.bite(if (i == 0) null else guests[i - 1], d.energy)
            if (done >= d.bites) { food.remove(d); board.held = null }
        }

        // the food: swipe sideways to see it all, pull one up to eat it
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (food.isEmpty()) Column(Modifier.width(330.dp).panel(Color.White, Pal.pink, 24.dp).padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Txt("All gone! What a lovely picnic! 💖", 18, Pal.pink, align = TextAlign.Center)
                Btn("🛒 Get more food", hex(0x3FA899), 16, Modifier.fillMaxWidth()) { game.go(Place.Market) }
                Btn("👋 Finish", Pal.pink, 16, Modifier.fillMaxWidth(), onClick = onEnd)
            } else {
                Txt("Drag the food to a mouth! 😋", 15, Color.White, modifier = Modifier.background(Pal.ink.copy(alpha = 0.65f), RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 4.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (d in food) androidx.compose.runtime.key(d.id) {
                        val e = eaten[d.id] ?: 0
                        Column(
                            Modifier.width(108.dp).draggable(board, d, upDownOnly = true, onMove = { feed(d, it) }, onDrop = { feed(d, it) }).panel(Color.White.copy(alpha = 0.93f), Pal.pink, 24.dp).padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            val keep = d.snack?.eat == Eat.Fork
                            Box(Modifier.height(92.dp), contentAlignment = Alignment.Center) { Px(picture(d, e), 90.dp, alpha = if (held == d && !keep) 0.25f else 1f) }
                            Txt(d.title, 12, maxLines = 1)
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { for (k in 0 until d.bites) Box(Modifier.size(8.dp).background(if (k < d.bites - e) Pal.pink else hex(0xEBD9DF), CircleShape)) }
                        }
                    }
                }
                Btn("👋 Finish picnic", Pal.night, 14, Modifier.width(180.dp), onClick = onEnd)
            }
        }
        // in your hand: the tip of the fork (or the top of the food) is at your finger
        if (held != null) {
            val e = eaten[held.id] ?: 0
            val fork = held.snack?.eat == Eat.Fork
            val img = inHand(held, e)
            val hh = if (held.skewer != null) 210f else if (fork) 130f else 96f
            val ww = hh * img.width / img.height
            val at = when { fork -> board.at + Offset(ww * 0.28f, -hh * 0.28f); held.skewer != null -> board.at + Offset(0f, hh * 0.30f); else -> board.at }
            Px(img, hh.dp, Modifier.centredAt(at, ww, hh))
        }
    }
}

/** A red and white checked blanket on the ground. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.blanket(mid: Float) {
    val u = density
    val p = Path().apply { moveTo(34 * u, (mid - 6) * u); lineTo(size.width - 34 * u, (mid - 6) * u); lineTo(size.width + 30 * u, size.height + 20 * u); lineTo(-30 * u, size.height + 20 * u); close() }
    drawPath(p, hex(0xFFF7F2))
    clipPath(p) {
        val c = Pal.pink.copy(alpha = 0.38f)
        var y = mid - 6
        var i = 0
        while (y < size.height / u) { val s = 26f + i * 5f; if (i % 2 == 0) drawRect(c, Offset(0f, y * u), Size(size.width, s * u)); y += s; i++ }
        for (k in 0..9 step 2) {
            val top = 34f + (size.width / u - 68f) * k / 9f; val top2 = 34f + (size.width / u - 68f) * (k + 1) / 9f
            val b = -30f + (size.width / u + 60f) * k / 9f; val b2 = -30f + (size.width / u + 60f) * (k + 1) / 9f
            drawPath(Path().apply { moveTo(top * u, (mid - 6) * u); lineTo(top2 * u, (mid - 6) * u); lineTo(b2 * u, size.height + 20 * u); lineTo(b * u, size.height + 20 * u); close() }, c)
        }
    }
    drawPath(p, Pal.pink, style = androidx.compose.ui.graphics.drawscope.Stroke(3 * u))
}
