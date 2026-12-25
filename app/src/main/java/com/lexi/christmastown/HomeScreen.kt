package com.lexi.christmastown

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.horizontalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// MARK: - Main screen (your living room)

@Composable
fun HubScreen(game: GameState) {
    var confirmSleep by remember { mutableStateOf(false) }
    val s = game.s
    Column(Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Profile card + money, like the reference game
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.weight(1f).squish { game.showCreator = true }.panel().padding(6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(50.dp).clip(RoundedCornerShape(8.dp)).background(hex(0xBFE9F5)), contentAlignment = Alignment.TopCenter) {
                    ElfPx(s.look, 66.dp, Modifier.offset(y = (-2).dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Txt("${s.name} ✏️", 18, maxLines = 1)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tag("Day ${s.day}", Pal.night, 12)
                        Tag("Lv ${game.level}", Pal.green, 12)
                    }
                    val frac = if (s.paidToday) 1f else game.jobsDone / s.jobs.size.toFloat()
                    Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(3.dp)).background(hex(0xD5DBE6))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(if (s.paidToday) Pal.green else hex(0xFFCC4D)))
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MoneyChip(game)
                EnergyChip(game)
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SoundToggle(if (s.musicOn) "🎵" else "🔇", "ic_music", s.musicOn) { game.toggleMusic() }
                SoundToggle(if (s.soundOn) "🔔" else "🔕", "ic_bell", s.soundOn) { game.toggleSound() }
            }
        }

        // Living room with the activity icons down both sides
        Box(Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(12.dp))) {
            RoomScene(game, 0, hub = true)
            IconColumn(game, Side.Left, Modifier.align(Alignment.TopStart).padding(6.dp))
            IconColumn(game, Side.Right, Modifier.align(Alignment.TopEnd).padding(6.dp))
        }

        // Big buttons: jobs, advent calendar, sticker book, sleep
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Btn(
                if (s.paidToday) "📋 Jobs ✅" else "📋 Jobs ${game.jobsDone}/${s.jobs.size}",
                if (s.paidToday) Pal.green else Pal.red, 14, Modifier.weight(1f),
            ) { game.showJobs = true }
            CornerButton("📅", "ic_advent", Pal.darkRed, if (game.adventDay > 0 && !game.adventOpenedThisYear.containsAll((1..game.adventDay).toList())) "!" else null) { game.go(Place.Advent) }
            CornerButton("📒", "ic_stickers", Pal.purple, game.newStickers.takeIf { it > 0 }?.toString()) { game.go(Place.Stickers) }
            Btn(Pal.night, Modifier.weight(1f), onClick = { if (s.paidToday) game.sleep() else confirmSleep = true }) { Px("ic_sleep", 24.dp); Txt("Sleep", 15, Color.White) }
        }
    }

    if (confirmSleep) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)), contentAlignment = Alignment.Center) {
            Column(Modifier.width(360.dp).panel().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Txt("😴 Go to sleep?", 24)
                Txt("You haven't finished Santa's jobs yet, so you WON'T get paid today.", 16, Pal.red, align = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Btn("Keep working", Pal.green, 16, Modifier.weight(1f)) { confirmSleep = false }
                    Btn("Sleep anyway", Pal.night, 16, Modifier.weight(1f)) { confirmSleep = false; game.sleep() }
                }
            }
        }
    }
}

/** One side of the main screen: five places at a time, with an arrow to see the rest. */
@Composable
private fun IconColumn(game: GameState, side: Side, modifier: Modifier) {
    val pages = remember { Place.entries.filter { it.side == side }.chunked(5) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    Column(modifier.width(76.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        androidx.compose.animation.Crossfade(page, label = "icons") { p ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { for (place in pages[p]) Icon(game, place) }
        }
        val waiting = pages.filterIndexed { i, _ -> i != page }.flatten().any { badge(game, it) !in listOf(null, "✓", "🔒") }
        Box {
            Box(Modifier.size(50.dp, 34.dp).squish { page = (page + 1) % pages.size; Audio.play(Sfx.Pop) }.panel(Pal.pink, Color.White, 17.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(20.dp, 12.dp)) {
                    val up = page == pages.size - 1
                    val a = if (up) size.height else 0f; val b = if (up) 0f else size.height
                    drawPath(Path().apply { moveTo(0f, a); lineTo(size.width / 2, b); lineTo(size.width, a) }, Color.White, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
            if (waiting) Box(Modifier.align(Alignment.TopEnd).size(12.dp).background(Pal.red, CircleShape).border(2.dp, Color.White, CircleShape))
        }
    }
}

@Composable
private fun CornerButton(icon: String, art: String, color: Color, badge: String?, onClick: () -> Unit) {
    Box {
        if (Art.has(art)) Box(Modifier.size(52.dp, 46.dp).squish { Audio.play(Sfx.Tap); onClick() }.panel(Color.White, color, 18.dp), contentAlignment = Alignment.Center) { Px(art, 36.dp) }
        else Btn(icon, color, 18, Modifier.width(50.dp), onClick = onClick)
        if (badge != null) Txt(badge, 12, Color.White, modifier = Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-6).dp).background(Pal.red, RoundedCornerShape(8.dp)).padding(horizontal = 5.dp, vertical = 1.dp))
    }
}

@Composable
private fun SoundToggle(icon: String, art: String, on: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(34.dp, 30.dp).squish(onClick = onClick).panel(if (on) Color.White else hex(0xD5DBE6)), contentAlignment = Alignment.Center) { if (Art.has(art)) Px(art, 22.dp, alpha = if (on) 1f else 0.35f) else Txt(icon, 14) }
}

/** What the little badge on each icon says: "!" = something to do, "✓" = done, "🔒" = locked. */
fun badge(game: GameState, p: Place): String? {
    val s = game.s
    fun job(k: JobKind) = s.jobs.firstOrNull { it.kind == k }
    fun jobBadge(k: JobKind, unlock: Int): String? = when {
        game.level < unlock -> "🔒"
        s.paidToday || job(k)?.finished == true -> "✓"
        else -> "!"
    }
    return when (p) {
        Place.Work -> Place.entries.count { it.side == Side.Work && badge(game, it) == "!" }.takeIf { it > 0 && !s.paidToday }?.toString() ?: if (s.paidToday) "✓" else null
        Place.Picnic -> (s.pantry.values.sum() + s.skewers.size).takeIf { it > 0 }?.toString()
        Place.Greenhouse -> if (s.plots.any { it.stage(game.now) == 3 || it.stage(game.now) == 1 }) "!" else null
        Place.Bakery -> jobBadge(JobKind.Bake, 1)
        Place.Stable -> jobBadge(JobKind.Reindeer, 1)
        Place.Workshop -> if (job(JobKind.Toys)?.finished == true && job(JobKind.Wrap)?.finished == false && !s.paidToday) "!" else jobBadge(JobKind.Toys, 1)
        Place.SantaList -> jobBadge(JobKind.SortList, 2)
        Place.Sleigh -> jobBadge(JobKind.Deliver, 3)
        Place.Park -> if (s.jobs.any { it.kind == JobKind.Tree }) jobBadge(JobKind.Tree, 7) else if (s.snowballDay != s.day) "!" else null
        Place.Pets -> if (s.pets.any { it.fullness(game.now) < 0.4f || it.cleanness(game.now) < 0.4f }) "!" else null
        Place.Decorate -> if (Item.entries.any { game.available(it) > 0 }) "New" else null
        Place.Friends -> if (npcs.any { it.name !in s.talkedToday }) "!" else null
        Place.Town -> if (s.homeGuests.isEmpty() && npcs.none { it.name in s.visitedToday }) "!" else null
        Place.Party -> if (!game.partyOpen) "🔒" else if (game.partyGuests.any { it.name !in s.talkedToday }) "!" else null
        Place.Phone -> (listOf(GROUP) + game.met).sumOf { game.unread(it) }.takeIf { it > 0 }?.toString() ?: if (game.groupHasNews) "!" else null
        else -> null
    }
}

@Composable
private fun Icon(game: GameState, p: Place) {
    val b = badge(game, p)
    Column(
        Modifier.width(76.dp).squish { if (p == Place.Closet) game.showCreator = true else game.go(p) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Box(Modifier.size(62.dp).panel(Color.White.copy(alpha = 0.92f), p.color, 14.dp), contentAlignment = Alignment.Center) {
                when (p) {
                    Place.Closet -> if (Art.has("ic_closet")) Px("ic_closet", 48.dp) else Box(Modifier.size(50.dp).clip(RoundedCornerShape(8.dp)), contentAlignment = Alignment.TopCenter) { ElfPx(game.s.look, 60.dp) }
                    Place.Friends -> Box(Modifier.size(50.dp).clip(RoundedCornerShape(8.dp)), contentAlignment = Alignment.TopCenter) { ElfPx(npcs[1].look, 60.dp) }
                    Place.Stable -> Px(p.sprite, 34.dp)
                    Place.Sleigh -> Px(p.sprite, 28.dp)
                    Place.Phone -> Px(p.sprite, 46.dp)
                    Place.SantaList -> Px(p.sprite, 50.dp)
                    else -> Px(p.sprite, 48.dp)
                }
            }
            if (b != null) {
                val color = when (b) { "✓" -> Pal.green; "🔒" -> hex(0x8D96A8); else -> Pal.red }
                Txt(b, 12, Color.White, modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp).background(color, RoundedCornerShape(8.dp)).padding(horizontal = 5.dp, vertical = 1.dp))
            }
        }
        Txt(if (p == Place.Restaurant) "Restaurant" else p.title, 12, Color.White, align = TextAlign.Center, maxLines = 1,
            modifier = Modifier.padding(top = 2.dp).background(Pal.ink.copy(alpha = 0.75f), RoundedCornerShape(5.dp)).padding(horizontal = 4.dp))
    }
}

/**
 * One room of your house, big. On the main screen ([hub]) it's the living room with your elf, your main pet,
 * a reindeer buddy and a table of goodies. Zoomed in from Decorate it shows the pets in that room and what's going on.
 */
@Composable
fun RoomScene(game: GameState, floor: Int, hub: Boolean) {
    val s = game.s
    val room = rooms[floor.coerceIn(0, rooms.size - 1)]
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val floorY = h * 0.66f
        RoomBase(room.wall, room.stripe, s.placed.filter { it.floor == floor }, game.now)

        if (hub) {
            // Your mailbox on the wall (Maple brings letters every morning)
            Box(Modifier.align(Alignment.TopCenter).offset(x = 100.dp, y = (h * 0.475f).dp).squish { game.go(Place.Mail) }) {
                Px("mailbox", 52.dp)
                if (game.unreadLetters > 0) Txt("${game.unreadLetters}", 12, Color.White, modifier = Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp).background(Pal.red, RoundedCornerShape(8.dp)).padding(horizontal = 5.dp, vertical = 1.dp))
            }
            // Your newest photo-booth photo, framed under the window
            s.photos.firstOrNull()?.let { Box(Modifier.align(Alignment.TopCenter).offset(x = (-72).dp, y = (h * 0.475f).dp)) { PhotoView(game, it, 84.dp) } }
            // Friends you invited over stand behind you (tap them to chat)
            s.homeGuests.mapNotNull { n -> npcs.firstOrNull { it.name == n } }.forEachIndexed { i, npc -> HomeGuest(game, npc, i) }
            // Your elf, your main pet and a baby reindeer buddy
            Box(Modifier.align(Alignment.BottomCenter).padding(bottom = (h - floorY - 70).coerceAtLeast(0f).dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Bob(4f, 900) { ElfPx(s.look, 226.dp) }
                    val buddy = game.sleighTeam.firstOrNull() ?: "Dasher"
                    Bob(3f, 650) { ReindeerPx(buddy, game.decosOn(buddy), 54.dp) }
                }
            }
            // Your main pet sits on the floor right in front of you
            game.mainPet?.let { pet ->
                Box(Modifier.align(Alignment.BottomCenter).padding(bottom = (h - floorY - 104).coerceAtLeast(0f).dp).offset(x = 56.dp)) { MainPet(pet) }
            }
        }

        // The other pets wander around this room (tap them!)
        val here = game.petsIn(floor)
        here.take(4).forEachIndexed { i, pet -> WanderingPet(pet, w, floorY + 40, i, game.now) }

        if (hub) {
            // Table of today's goodies
            Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (game.birthdayPartyReady) Btn(Pal.pink, Modifier.width(240.dp).padding(bottom = 6.dp), onClick = { game.go(Place.Birthday) }) {
                    Px("cake", 24.dp); Txt("It's your birthday! Party! 🎉", 14, Color.White, maxLines = 1)
                }
                val party = s.homeGuests.any { n -> npcs.any { it.name == n && game.birthdayToday(it) } }
                val goodies = (if (party) listOf("cake") else emptyList()) + Cookie.entries.flatMap { c -> List(minOf(s.cookies.n(c), 3)) { c.sprite } } +
                    Toy.entries.flatMap { t -> List(minOf(s.toys.n(t), 2)) { t.sprite } }
                Row(Modifier.height(38.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (goodies.isEmpty()) Txt("Bake cookies & make toys!", 13, Color.White, modifier = Modifier.background(Pal.ink.copy(alpha = 0.6f), RoundedCornerShape(5.dp)).padding(horizontal = 6.dp))
                    for (g in goodies.take(7)) Px(g, 34.dp)
                }
                Box(Modifier.size(250.dp, 16.dp).panel(hex(0xC98B5E), radius = 5.dp))
            }
        } else {
            // What's happening in here?
            val hour = game.now / 1_200_000
            val news = here.map { petHappenings[((it.id + hour) % petHappenings.size).toInt()].format(it.name) } +
                roomHappenings[floor.coerceIn(0, roomHappenings.size - 1)]
            Column(Modifier.align(Alignment.TopStart).padding(8.dp).width(220.dp).panel(Color.White.copy(alpha = 0.92f)).padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Txt("${room.emoji} ${room.title}", 15, Pal.red)
                for (line in news) Txt(line, 12)
                if (here.isEmpty() && s.pets.isNotEmpty()) Txt("No pets in here right now. They move around! 🐾", 12, Pal.brown)
            }
        }
    }
}

/** The painted living room, gently tinted to the room's own colour, with its floor starting at [floorY]. */
fun DrawScope.roomPicture(wall: Color, stripe: Color, floorY: Float, now: Long) {
    if (!Art.has("bg_home")) { paintRoom(wall, stripe, floorY, now); return }
    val img = Sprites.named("bg_home")
    val k = maxOf(size.width / img.width, floorY / (img.height * ROOM_FLOOR))
    val w = img.width * k; val h = img.height * k; val top = floorY - h * ROOM_FLOOR
    val tint = if (wall == hex(rooms.first().wall)) Color.White else lerp(Color.White, wall, 0.3f)
    drawImage(img, srcSize = IntSize(img.width, img.height), dstOffset = IntOffset(((size.width - w) / 2).toInt(), top.toInt()), dstSize = IntSize(w.toInt() + 1, maxOf(h, size.height - top).toInt() + 1), colorFilter = ColorFilter.tint(tint, BlendMode.Modulate))
}
/** Where the floor starts in bg_home. */
private const val ROOM_FLOOR = 0.71f

/** Wallpaper, a big window with curtains and falling snow, and a honey-coloured wooden floor. */
fun DrawScope.paintRoom(wall: Color, stripe: Color, floorY: Float, now: Long) {
    val u = density; val w = size.width
    drawRect(Brush.verticalGradient(listOf(lerp(wall, Color.White, 0.35f), wall), 0f, floorY), size = Size(w, floorY))
    var x = 8 * u
    while (x < w) { drawRect(stripe.copy(alpha = 0.6f), Offset(x, 0f), Size(18 * u, floorY)); x += 44 * u }
    // skirting board
    drawRect(Color.White, Offset(0f, floorY - 12 * u), Size(w, 12 * u)); drawRect(lerp(stripe, Pal.ink, 0.2f), Offset(0f, floorY - 13 * u), Size(w, 2 * u))
    // window
    val ww = 132 * u; val wh = 104 * u; val wx = w / 2 - ww / 2; val wy = 30 * u; val frame = lerp(wall, Pal.pink, 0.45f)
    drawRoundRect(lerp(frame, Pal.ink, 0.35f), Offset(wx - 9 * u, wy - 9 * u), Size(ww + 18 * u, wh + 18 * u), CornerRadius(16 * u))
    drawRoundRect(frame, Offset(wx - 7 * u, wy - 7 * u), Size(ww + 14 * u, wh + 14 * u), CornerRadius(14 * u))
    clipRect(wx, wy, wx + ww, wy + wh) {
        drawRect(Brush.verticalGradient(listOf(hex(0x5B62B8), hex(0xA9B8F0)), wy, wy + wh), Offset(wx, wy), Size(ww, wh))
        drawCircle(hex(0xFFF3C4), 10 * u, Offset(wx + ww - 34 * u, wy + 24 * u))
        for ((i, tx) in listOf(18f, 52f, 96f).withIndex()) for (k in 0..2) drawPath(Path().apply { val cx = wx + tx * u; val t = wy + (44 + i * 5 + k * 13) * u; moveTo(cx, t); lineTo(cx + (9 + k * 4) * u, t + 20 * u); lineTo(cx - (9 + k * 4) * u, t + 20 * u); close() }, hex(0x7F9BD8))
        drawOval(Color.White, Offset(wx - 20 * u, wy + wh - 20 * u), Size(ww * 0.8f, 40 * u)); drawOval(hex(0xF1F6FF), Offset(wx + ww * 0.4f, wy + wh - 16 * u), Size(ww * 0.8f, 40 * u))
        for (i in 0 until 14) drawCircle(Color.White, (1.4f + i % 3 * 0.7f) * u, Offset(wx + (i * 37 % 128 + 3) * u, wy + (i * 31 + now / 40) % 104 * u))
    }
    drawRect(frame, Offset(w / 2 - 3 * u, wy), Size(6 * u, wh)); drawRect(frame, Offset(wx, wy + wh * 0.46f), Size(ww, 6 * u))
    for (side in listOf(-1f, 1f)) {
        val e = w / 2 + side * (ww / 2 + 12 * u)
        val c = Path().apply { moveTo(e, wy - 12 * u); lineTo(e - side * 42 * u, wy - 12 * u); quadraticTo(e - side * 34 * u, wy + 40 * u, e - side * 8 * u, wy + 62 * u); quadraticTo(e - side * 22 * u, wy + 90 * u, e - side * 16 * u, wy + wh + 8 * u); lineTo(e + side * 6 * u, wy + wh + 8 * u); close() }
        drawPath(c, hex(0xFFF4EC)); drawPath(c, hex(0xE8BFC4), style = Stroke(2.4f * u, join = StrokeJoin.Round))
        drawCircle(Pal.pink, 5 * u, Offset(e - side * 6 * u, wy + 62 * u))
    }
    drawRoundRect(hex(0xE8BFC4), Offset(wx - 18 * u, wy - 17 * u), Size(ww + 36 * u, 9 * u), CornerRadius(5 * u))
    // floor
    drawRect(Brush.verticalGradient(listOf(hex(0xF2C795), hex(0xE3AC78)), floorY, size.height), Offset(0f, floorY), Size(w, size.height - floorY))
    var y = floorY; var row = 0
    while (y < size.height) {
        drawRect(hex(0xD0935F).copy(alpha = 0.55f), Offset(0f, y), Size(w, 1.8f * u))
        var bx = (if (row % 2 == 0) 40 else 100) * u
        while (bx < w) { drawRect(hex(0xD0935F).copy(alpha = 0.45f), Offset(bx, y), Size(1.8f * u, 26 * u)); bx += 128 * u }
        y += 26 * u; row++
    }
}

/** A room's walls, snowy window, wooden floor and furniture. Used for your house and your friends' houses. */
@Composable
fun RoomBase(wall: Long, stripe: Long, placed: List<Placed>, now: Long) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = maxWidth.value
        val h = maxHeight.value
        val floorY = h * 0.66f
        Canvas(Modifier.fillMaxSize()) { roomPicture(hex(wall), hex(stripe), floorY * density, now) }

        val pixel = 3.2f
        val items = placed.sortedBy { it.item.spot != Spot.Rug }
        for (p in items) {
            val img = Sprites.named(p.item.sprite)
            val iw = Sprites.grid(p.item.sprite).width * pixel
            val ih = Sprites.grid(p.item.sprite).height * pixel
            val cx = 14 + p.x * (w - 28)
            val top = when (p.item.spot) {
                Spot.Floor -> floorY - ih + 6
                Spot.Rug -> floorY + 8
                Spot.Wall -> 20 + p.y * (floorY - 150 - ih).coerceAtLeast(10f)
            }
            Box(Modifier.offset((cx - iw / 2).dp, top.dp)) { Px(img, ih.dp) }
        }

    }
}

/** A friend visiting your house. Tap them to chat; they say something friendly. */
@Composable
private fun androidx.compose.foundation.layout.BoxScope.HomeGuest(game: GameState, npc: Npc, i: Int) {
    var said by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(said) { if (said != null) { kotlinx.coroutines.delay(2500); said = null } }
    // friends stand around the table of goodies, in front of you
    val x = listOf(-78, 78, 0)[i % 3]
    Column(
        Modifier.align(Alignment.BottomCenter).padding(bottom = 62.dp).offset(x = x.dp)
            .squish { game.chatWith = npc.name; Audio.play(Sfx.Message) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        said?.let { Txt(it, 11, align = TextAlign.Center, modifier = Modifier.width(130.dp).panel(Color.White, radius = 6.dp).padding(3.dp)) }
        Box {
            Bob(3f, 700 + i * 150) { ElfPx(npc.look, 92.dp) }
            game.holding[npc.name]?.let { Px(it.sprite, 26.dp, Modifier.align(Alignment.BottomEnd)) }
        }
        Txt(npc.name, 11, Color.White, modifier = Modifier.background(Pal.ink.copy(alpha = 0.7f), RoundedCornerShape(5.dp)).padding(horizontal = 4.dp))
    }
}

/** Your main pet sits next to you on the main screen and reacts when you tap it. */
@Composable
private fun MainPet(pet: Pet) {
    var said by remember { mutableStateOf<String?>(null) }
    var hops by remember { mutableIntStateOf(0) }
    val jump = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(hops) { if (hops > 0) { jump.snapTo(1f); jump.animateTo(0f, androidx.compose.animation.core.tween(400)) } }
    LaunchedEffect(said) { if (said != null) { kotlinx.coroutines.delay(2000); said = null } }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        said?.let { Txt(it, 11, align = TextAlign.Center, modifier = Modifier.width(110.dp).panel(Color.White, radius = 6.dp).padding(3.dp)) }
        Box(Modifier.graphicsLayer { translationY = -jump.value * 30 * density }.squish { said = pet.kind.jokes.random(); hops++; Audio.play(Sfx.Pop) }) {
            Bob(3f, 500) { Px(pet.kind.sprite, 64.dp) }
        }
        Txt("⭐ ${pet.name}", 11, Color.White, modifier = Modifier.background(Pal.ink.copy(alpha = 0.7f), RoundedCornerShape(5.dp)).padding(horizontal = 4.dp))
    }
}

// MARK: - Decorate (your house: two storeys, more with upgrades)

private const val HOUSE_W = 800f
private const val ROOF_H = 90f
private const val ROOM_H = 230f
private const val ROOM_X = 16f
private const val ROOM_W = HOUSE_W - 32f
private const val PIXEL = 5f

private fun houseH(floors: Int) = ROOF_H + ROOM_H * floors + 16
private fun roomTop(floor: Int, floors: Int) = ROOF_H + (floors - 1 - floor) * ROOM_H   // the top floor is drawn first
private fun floorLine(floor: Int, floors: Int) = roomTop(floor, floors) + ROOM_H - 14f

@Composable
fun DecorateScreen(game: GameState) {
    var selected by remember { mutableStateOf<Long?>(null) }
    var targetFloor by remember { mutableIntStateOf(0) }
    var zoom by remember { mutableStateOf<Int?>(null) }
    val floors = game.s.floors
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val inside = zoom
        if (inside != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("🏠 Whole house", Pal.brown, 14, Modifier.width(150.dp)) { zoom = null }
                Txt("${rooms[inside].emoji} ${rooms[inside].title}", 20, Color.White, modifier = Modifier.weight(1f), maxLines = 1)
            }
            Box(Modifier.fillMaxWidth().height(440.dp).clip(RoundedCornerShape(12.dp)).border(3.dp, Pal.ink, RoundedCornerShape(12.dp))) {
                RoomScene(game, inside, hub = false)
            }
            targetFloor = inside
        } else {
            val hh = houseH(floors)
            val k = minOf(406f / HOUSE_W, 400f / hh)
            Box(Modifier.size((HOUSE_W * k).dp, (hh * k).dp), contentAlignment = Alignment.Center) {
                Box(Modifier.requiredSize(HOUSE_W.dp, hh.dp).graphicsLayer { scaleX = k; scaleY = k }) {
                    House(game, selected, { selected = it }) { zoom = it }
                }
            }
            Txt("Tap a room to look inside. Drag things to move them.", 14, Color.White, align = TextAlign.Center)
        }

        Column(Modifier.fillMaxWidth().weight(1f).panel().verticalScroll(rememberScrollState()).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (inside == null) game.nextRoom?.let { room ->
                Row(Modifier.fillMaxWidth().panel(hex(0xDDE7FF)).padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Txt("🏗️ Add a ${room.title} ${room.emoji} on top!", 15, modifier = Modifier.weight(1f))
                    Btn("Build ${money(room.price)}", Pal.blue, 14, Modifier.width(150.dp)) { game.upgradeHouse() }
                }
            }
            val sel = game.s.placed.firstOrNull { it.id == selected }
            if (sel != null && inside == null) {
                Row(Modifier.fillMaxWidth().panel(hex(0xFFF1B8)).padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Txt(sel.item.title, 16, modifier = Modifier.weight(1f))
                    Btn("🔁 ${rooms[(sel.floor + 1) % floors].emoji}", Pal.blue, 14, Modifier.width(80.dp)) { game.switchFloor(sel.id) }
                    Btn("📦 Away", Pal.brown, 14, Modifier.width(100.dp)) { game.putAway(sel.id); selected = null }
                }
            }
            if (inside == null) Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Txt("Place in:", 15)
                for (f in 0 until floors) {
                    Txt("${rooms[f].emoji} ${rooms[f].title}", 13, if (targetFloor == f) Color.White else Pal.ink,
                        modifier = Modifier.squish { targetFloor = f }.panel(if (targetFloor == f) Pal.green else Color.White).padding(horizontal = 8.dp, vertical = 3.dp))
                }
            } else Txt("Put things in the ${rooms[inside].title}:", 15)
            val stored = Item.entries.filter { game.available(it) > 0 }
            if (stored.isEmpty()) Txt("Everything is out! Buy more in the Shop 🛍️", 14)
            for (i in stored) {
                Row(Modifier.fillMaxWidth().panel(Color.White).padding(6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { Px(i.sprite, 38.dp) }
                    Txt("${i.title} ×${game.available(i)}", 15, modifier = Modifier.weight(1f))
                    Btn("Place", Pal.green, 14, Modifier.width(80.dp)) { selected = game.place(i, inside ?: targetFloor) }
                }
            }
        }
    }
}

@Composable
private fun House(game: GameState, selected: Long?, onSelect: (Long?) -> Unit, onZoom: (Int) -> Unit) {
    val floors = game.s.floors
    val hh = houseH(floors)
    Box(Modifier.size(HOUSE_W.dp, hh.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val u = density
            fun r(c: Color, x: Float, y: Float, w: Float, h: Float) = drawRect(c, Offset(x * u, y * u), Size(w * u, h * u))
            drawPath(Path().apply { moveTo(0f, ROOF_H * u); lineTo(HOUSE_W / 2 * u, 0f); lineTo(HOUSE_W * u, ROOF_H * u); close() }, hex(0xA02338))
            drawPath(Path().apply { moveTo(40 * u, (ROOF_H - 18) * u); lineTo(HOUSE_W / 2 * u, 6 * u); lineTo((HOUSE_W - 40) * u, (ROOF_H - 18) * u); lineTo((HOUSE_W - 40) * u, (ROOF_H - 8) * u); lineTo(HOUSE_W / 2 * u, 20 * u); lineTo(40 * u, (ROOF_H - 8) * u); close() }, hex(0xF4F8FF))
            r(hex(0x6B4A3A), HOUSE_W - 190, 10f, 40f, 60f)
            r(hex(0xF4F8FF), HOUSE_W - 196, 6f, 52f, 10f)
            r(Pal.ink, 0f, ROOF_H, HOUSE_W, ROOM_H * floors + 16)
            for (f in 0 until floors) {
                val top = roomTop(f, floors)
                val room = rooms[f]
                r(hex(room.wall), ROOM_X, top + 8, ROOM_W, ROOM_H - 8)
                var x = ROOM_X
                while (x < ROOM_X + ROOM_W) { r(hex(room.stripe), x, top + 8, 10f, ROOM_H - 22); x += 40f }
                val wx = if (f % 2 == 1) ROOM_X + ROOM_W * 0.42f else ROOM_X + ROOM_W * 0.58f
                r(Pal.ink, wx - 4, top + 40, 88f, 78f)
                r(hex(0x1D2B53), wx, top + 44, 80f, 70f)
                for (i in 0 until 8) r(Color.White, wx + (i * 23) % 76, top + 48 + (i * 31) % 62, 4f, 4f)
                r(hex(0xF4F8FF), wx, top + 106, 80f, 8f)
                r(Pal.ink, wx + 38, top + 44, 4f, 70f)
                r(hex(0x9A5B34), ROOM_X, top + ROOM_H - 14, ROOM_W, 14f)
                r(hex(0x7A4428), ROOM_X, top + ROOM_H - 14, ROOM_W, 3f)
            }
            r(hex(0xF4F8FF), -20f, ROOF_H + ROOM_H * floors + 8, HOUSE_W + 40, 12f)
        }
        // Tap the empty part of a room to go inside. Room name + the pets in there.
        for (f in 0 until floors) {
            Box(Modifier.offset(ROOM_X.dp, (roomTop(f, floors) + 8).dp).size(ROOM_W.dp, (ROOM_H - 8).dp).squish { onZoom(f); Audio.play(Sfx.Tap) }) {
                Row(Modifier.align(Alignment.TopStart).padding(8.dp).panel(Color.White.copy(alpha = 0.9f)).padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Txt("${rooms[f].emoji} ${rooms[f].title}  🔍", 26)
                    for (pet in game.petsIn(f).take(3)) Px(pet.kind.sprite, 34.dp)
                    if (f == 0) game.mainPet?.let { Px(it.kind.sprite, 34.dp) }
                }
            }
        }
        val placed = game.s.placed.filter { it.floor < floors }.sortedWith(compareBy({ it.item.spot != Spot.Rug }, { it.id == selected }))
        for (p in placed) PlacedItem(game, p, floors, p.id == selected, onSelect)
    }
}

@Composable
private fun PlacedItem(game: GameState, p: Placed, floors: Int, isSelected: Boolean, onSelect: (Long?) -> Unit) {
    val img = Sprites.named(p.item.sprite)
    val w = Sprites.grid(p.item.sprite).width * PIXEL
    val h = Sprites.grid(p.item.sprite).height * PIXEL
    val cx = ROOM_X + p.x * ROOM_W
    val top = when (p.item.spot) {
        Spot.Floor -> floorLine(p.floor, floors) - h
        Spot.Rug -> floorLine(p.floor, floors) - h + 10
        Spot.Wall -> roomTop(p.floor, floors) + 16 + p.y * (ROOM_H - 60 - h).coerceAtLeast(10f)
    }
    Box(
        Modifier.offset((cx - w / 2).dp, top.dp)
            .then(if (isSelected) Modifier.border(4.dp, hex(0xFFCC4D), RoundedCornerShape(4.dp)) else Modifier)
            .squish { onSelect(p.id) }
            .pointerInput(p.id) {
                detectDragGestures(onDragStart = { onSelect(p.id) }) { change, drag ->
                    change.consume()
                    val cur = game.s.placed.firstOrNull { it.id == p.id } ?: return@detectDragGestures
                    val wallRange = (ROOM_H - 60 - h).coerceAtLeast(10f)
                    game.move(p.id, cur.x + drag.x / density / ROOM_W, cur.y + drag.y / density / wallRange)
                }
            },
    ) { Px(img, h.dp) }
}

// MARK: - Snacks

@Composable
fun SnacksScreen(game: GameState) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Txt("Snacks give you energy ⚡ for working.", 17, Color.White, align = TextAlign.Center)
        val snacks = Food.entries.filter { game.s.food.n(it) > 0 }
        val cookies = Cookie.entries.filter { game.s.cookies.n(it) > 0 }
        if (snacks.isEmpty() && cookies.isEmpty()) {
            Column(Modifier.fillMaxWidth().panel().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Txt("No snacks! 😮", 20)
                Txt("Bake cookies in the Bakery, or buy food in the Shop.", 15, align = TextAlign.Center)
            }
        }
        if (s0(game) > 0) Btn("🧺 You have ${s0(game)} picnic foods. Eat them!", Pal.green, 16, Modifier.fillMaxWidth()) { game.go(Place.Picnic) }
        for (f in snacks) SnackRow(f.sprite, "${f.title} ×${game.s.food.n(f)}", "+${f.energy} energy") { game.eat(f) }
        for (c in cookies) SnackRow(c.sprite, "${c.title} ×${game.s.cookies.n(c)}", "+${c.energy} energy (but Santa needs cookies too!)") { game.eat(c) }
    }
}

private fun s0(game: GameState) = game.s.pantry.values.sum() + game.s.skewers.size

@Composable
private fun SnackRow(sprite: String, title: String, energy: String, onEat: () -> Unit) {
    Row(Modifier.fillMaxWidth().panel(Color.White).padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Px(sprite, 44.dp)
        Column(Modifier.weight(1f)) { Txt(title, 17); Txt(energy, 13, Pal.darkGreen) }
        Btn("Eat", Pal.red, 16, Modifier.width(80.dp), onClick = onEat)
    }
}
