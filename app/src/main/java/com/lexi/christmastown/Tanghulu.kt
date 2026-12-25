package com.lexi.christmastown

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs

// ======================================================================
// MARK: - Tanghulu maker: drag treats onto the stick, swirl it in the syrup, then feed it to a friend
// ======================================================================

/** Your tanghulu as one picture: the pieces on a stick, shiny once it's been in the syrup. [left] = pieces not eaten yet. */
fun skewerImage(pieces: List<Candied>, shiny: Boolean, left: Int = pieces.size): ImageBitmap =
    Sprites.paint("skewer|$pieces|$shiny|$left", 130, 520) {
        val s = 92f
        drawRoundRect(Color(0xFFB9774A), Offset(60f, 6f), Size(10f, 508f), CornerRadius(5f))
        drawRoundRect(Color(0xFFF3D3A2), Offset(62f, 8f), Size(6f, 504f), CornerRadius(3f))
        // the first piece is at the bottom; the top one gets eaten first
        for (i in 0 until left.coerceAtMost(pieces.size)) {
            val img = Sprites.named(pieces[i].sprite)
            val y = 420f - (i + 1) * 78f
            val k = s / maxOf(img.width, img.height); val w = (img.width * k).toInt(); val h = (img.height * k).toInt()
            drawImage(img, srcSize = IntSize(img.width, img.height), dstOffset = IntOffset((65 - w / 2), (y + (s - h) / 2).toInt()), dstSize = IntSize(w, h))
        }
        if (shiny) {
            drawRect(Brush.horizontalGradient(listOf(Color(0x33FFB347), Color(0x00FFFFFF), Color(0x44FFC46B))), blendMode = BlendMode.SrcAtop)
            for (i in 0 until left.coerceAtMost(pieces.size)) { val y = 420f - (i + 1) * 78f; drawOval(Color.White.copy(alpha = 0.75f), Offset(36f, y + 18f), Size(10f, 26f)); drawCircle(Color.White.copy(alpha = 0.75f), 4f, Offset(43f, y + 54f)) }
        }
    }

private enum class SkewerStep { Build, Dip, Done }

@Composable
fun TanghuluScreen(game: GameState) {
    var step by remember { mutableStateOf(SkewerStep.Build) }
    val pieces = remember { mutableStateListOf<Candied>() }
    val board = remember { DragBoard<Any>() }
    var syrup by remember { mutableFloatStateOf(0f) }
    var last by remember { mutableStateOf<Offset?>(null) }
    fun add(t: Candied) {
        if (pieces.size >= STICK_SIZE) { game.say("The stick is full! $STICK_SIZE treats 🍡"); Audio.play(Sfx.Oops) } else { pieces.add(t); Audio.play(Sfx.Pop) }
    }

    BoxWithConstraints(Modifier.fillMaxSize().clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(listOf(hex(0xFFE1EA), hex(0xFFF6E8)))).board(board)) {
        val w = maxWidth.value; val h = maxHeight.value
        Backdrop("bg_kitchen")
        val stickH = (h - 330f).coerceIn(300f, 460f); val stickX = w / 2; val stickTop = 74f
        when (step) {
            SkewerStep.Build -> {
                val near = board.held is Candied && abs(board.at.x - stickX) < 110 && board.at.y < stickTop + stickH + 40
                Txt(if (pieces.isEmpty()) "Drag treats onto the stick! 🍡" else "${pieces.size}/$STICK_SIZE  ·  tap a treat to take it off", 17, align = TextAlign.Center, modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp).panel(Color.White, Pal.pink).padding(horizontal = 14.dp, vertical = 6.dp))
                if (near) Box(Modifier.offset((stickX - 70).dp, stickTop.dp).size(140.dp, stickH.dp).background(Color.White.copy(alpha = 0.55f), RoundedCornerShape(60.dp)))
                Px(skewerImage(pieces.toList(), false), stickH.dp, Modifier.offset((stickX - stickH / 8).dp, stickTop.dp))
                // tap a piece on the stick to remove it
                for (i in pieces.indices) Box(Modifier.offset((stickX - 44).dp, (stickTop + (420f - (i + 1) * 78f) / 520f * stickH).dp).size(88.dp, (78f / 520f * stickH).dp).squish { if (i < pieces.size) { pieces.removeAt(i); Audio.play(Sfx.Tap) } })
                Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.White.copy(alpha = 0.86f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (t in Candied.entries) Column(
                            Modifier.width(94.dp).draggable(board, t as Any, upDownOnly = true, onTap = { add(t) }, onDrop = { if (abs(it.x - stickX) < 110 && it.y < stickTop + stickH + 40) add(t) }).panel(Pal.blush, Pal.pink, 20.dp).padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) { Px(t.sprite, 70.dp, alpha = if (board.held == t) 0.3f else 1f); Txt(t.title, 11, maxLines = 1) }
                    }
                    Txt("Swipe for more treats  ▶", 12, Pal.brown)
                    Btn("🍯 Dip it in syrup! ${money(pieces.size * TOPPING_PRICE)}", Pal.pink, 18, Modifier.width(320.dp), enabled = pieces.isNotEmpty()) {
                        if (game.s.skewers.size >= MAX_SKEWERS) game.say("You have $MAX_SKEWERS tanghulu already! Have a picnic first 🍡") else { syrup = 0f; step = SkewerStep.Dip }
                    }
                }
            }
            SkewerStep.Dip -> {
                val potY = h - 190f
                val hand = board.held is String
                val c = if (hand) board.at else Offset(stickX, 230f)
                Txt("Swirl your tanghulu in the hot syrup! 🍯", 17, align = TextAlign.Center, modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp).panel(Color.White, Pal.pink).padding(horizontal = 14.dp, vertical = 6.dp))
                Px("syrup_pot", 300.dp, Modifier.centredAt(Offset(stickX, potY), 300f * Sprites.named("syrup_pot").let { it.width.toFloat() / it.height }, 300f))
                Px(skewerImage(pieces.toList(), syrup > 0.5f), 340.dp, Modifier.centredAt(c, 85f, 340f).draggable(board, "stick" as Any, onMove = { p ->
                    val before = last; last = p
                    if (before != null && p.y > potY - 230 && syrup < 1f) {
                        val old = syrup
                        syrup = (syrup + (p - before).getDistance() / 1100f).coerceAtMost(1f)
                        if ((old * 5).toInt() != (syrup * 5).toInt()) Audio.play(Sfx.Pop)
                    }
                }, onDrop = { last = null; if (syrup >= 1f) { if (game.makeSkewer(pieces.toList())) step = SkewerStep.Done } }))
                Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(260.dp, 20.dp).background(Color.White, RoundedCornerShape(10.dp)).padding(3.dp)) { Box(Modifier.fillMaxHeight().width(254.dp * syrup).background(Brush.horizontalGradient(listOf(Pal.gold, hex(0xF29A3A))), RoundedCornerShape(8.dp))) }
                    if (syrup >= 1f) Btn("✨ So shiny! Take it out", Pal.green, 18, Modifier.width(280.dp)) { if (game.makeSkewer(pieces.toList())) step = SkewerStep.Done }
                    else Btn("◀ Change my treats", Pal.night, 14, Modifier.width(200.dp)) { step = SkewerStep.Build }
                }
            }
            SkewerStep.Done -> Column(Modifier.align(Alignment.Center).width(360.dp).panel(Color.White.copy(alpha = 0.95f), Pal.pink, 26.dp).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Txt("✨ Your very own tanghulu! ✨", 21, Pal.pink, align = TextAlign.Center)
                Row(verticalAlignment = Alignment.Bottom) { Bob(6f, 500) { ElfPx(game.s.look, 150.dp) }; Bob(4f, 700) { Px(skewerImage(pieces.toList(), true), 260.dp) } }
                Btn("🏠 Share it at my house", Pal.pink, 17, Modifier.fillMaxWidth()) { game.picnicInPark = false; game.go(Place.Picnic) }
                Btn("🌲 Share it in the park", Pal.green, 17, Modifier.fillMaxWidth()) { game.picnicInPark = true; game.go(Place.Picnic) }
                Btn("🍡 Make another one", Pal.blue, 16, Modifier.fillMaxWidth()) { pieces.clear(); step = SkewerStep.Build }
            }
        }
        (board.held as? Candied)?.let { Px(it.sprite, 96.dp, Modifier.centredAt(board.at, 96f)) }
    }
}
