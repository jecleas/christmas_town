package com.lexi.christmastown

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp

// ======================================================================
// MARK: - The chibi elf, painted in code so every hair, outfit, hat and colour can be mixed.
// Everything is laid out on a 200 x 240 sheet.
// ======================================================================

enum class Mood { Happy, Open, Chew }

const val SHEET_W = 200f
const val SHEET_H = 240f

private val white = Color(0xFFFFFDFB)
private val gold = Color(0xFFFFCB57)
private fun Color.dark(k: Float = 0.62f): Color = lerp(this, Color(0xFF5A2A3A), 1f - k)
private fun Color.light(k: Float = 0.3f): Color = lerp(this, Color.White, k)

private fun path(block: Path.() -> Unit) = Path().apply(block)
private fun oval(cx: Float, cy: Float, rx: Float, ry: Float) = path { addOval(Rect(cx - rx, cy - ry, cx + rx, cy + ry)) }
/** The same path reflected left-to-right around the middle of the elf. */
private fun Path.mirrored() = path { addPath(this@mirrored); transform(androidx.compose.ui.graphics.Matrix().apply { translate(SHEET_W, 0f); scale(-1f, 1f) }) }

/** One sticker-like shape: soft gradient fill with a rounded outline in a darker shade of itself. */
private fun DrawScope.blob(p: Path, fill: Color, line: Color = fill.dark(), w: Float = 4.2f) {
    val b = p.getBounds()
    drawPath(p, Brush.verticalGradient(listOf(fill.light(0.22f), fill, lerp(fill, fill.dark(), 0.14f)), b.top, b.bottom))
    drawPath(p, line, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.line(p: Path, c: Color, w: Float = 4f) = drawPath(p, c, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
private fun DrawScope.shine(cx: Float, cy: Float, rx: Float, ry: Float, a: Float = 0.55f) = drawOval(Color.White.copy(alpha = a), Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2))

fun DrawScope.drawChibiElf(look: ElfLook, back: Boolean = false, mood: Mood = Mood.Happy) = scale(size.width / SHEET_W, size.height / SHEET_H, Offset.Zero) {
    val skin = ElfColors.skins[look.skin % ElfColors.skins.size]
    val hair = ElfColors.hairs[look.hairColor % ElfColors.hairs.size].let { if (it == ElfColors.hairs[1]) Color(0xFF4A4258) else it.light(0.12f) }
    val outfit = ElfColors.clothes[look.outfitColor % ElfColors.clothes.size].light(0.1f)
    val hat = ElfColors.clothes[look.hatColor % ElfColors.clothes.size].light(0.1f)
    val eye = ElfColors.eyes[look.eye % ElfColors.eyes.size]
    if (!back) hairBehind(look.hairStyle, hair)
    body(look, skin, outfit, back)
    if (look.accessory != Accessory.None) accessory(look.accessory, back)
    head(skin)
    if (back) {
        if (look.hairStyle != HairStyle.Long && look.hairStyle != HairStyle.Bob) hairBehind(look.hairStyle, hair)
        blob(path { moveTo(38f, 104f); cubicTo(30f, 36f, 170f, 36f, 162f, 104f); cubicTo(160f, 140f, 134f, 150f, 100f, 150f); cubicTo(66f, 150f, 40f, 140f, 38f, 104f); close() }, hair)
        if (look.hairStyle == HairStyle.Long || look.hairStyle == HairStyle.Bob) hairBehind(look.hairStyle, hair)
        for (x in listOf(74f, 100f, 126f)) line(path { moveTo(x, 86f); quadraticTo(x + (x - 100f) * 0.15f, 112f, x, 134f) }, hair.dark(0.8f), 3f)
        shine(76f, 66f, 16f, 6f, 0.4f)
    } else {
        face(look, eye, skin, mood)
        fringe(hair)
    }
    hat(look.hat, hat)
}

private fun DrawScope.hairBehind(style: HairStyle, c: Color) {
    when (style) {
        HairStyle.Long -> {
            blob(path { moveTo(36f, 92f); cubicTo(26f, 40f, 174f, 40f, 164f, 92f); cubicTo(172f, 130f, 176f, 160f, 166f, 188f); quadraticTo(154f, 200f, 142f, 190f); quadraticTo(120f, 202f, 100f, 194f); quadraticTo(80f, 202f, 58f, 190f); quadraticTo(46f, 200f, 34f, 188f); cubicTo(24f, 160f, 28f, 130f, 36f, 92f); close() }, c)
            for (x in listOf(48f, 152f)) line(path { moveTo(x, 130f); quadraticTo(x + (x - 100f) * 0.08f, 155f, x, 178f) }, c.dark(0.8f), 3f)
        }
        HairStyle.Bob -> blob(path { moveTo(38f, 92f); cubicTo(26f, 40f, 174f, 40f, 162f, 92f); cubicTo(176f, 120f, 174f, 146f, 160f, 156f); quadraticTo(146f, 160f, 136f, 148f); lineTo(64f, 148f); quadraticTo(54f, 160f, 40f, 156f); cubicTo(26f, 146f, 24f, 120f, 38f, 92f); close() }, c)
        HairStyle.Pigtails -> {
            val tail = path { moveTo(44f, 104f); cubicTo(18f, 96f, 4f, 122f, 12f, 144f); cubicTo(14f, 160f, 26f, 170f, 32f, 164f); cubicTo(46f, 156f, 54f, 130f, 48f, 108f); close() }
            for (p in listOf(tail, tail.mirrored())) blob(p, c)
            for (x in listOf(22f, 172f)) shine(x, 126f, 4f, 9f, 0.4f)
            for (x in listOf(42f, 158f)) blob(oval(x, 106f, 8f, 7f), Color(0xFFFF7E96))
        }
        HairStyle.Bun -> { blob(oval(100f, 30f, 25f, 22f), c); line(path { moveTo(88f, 30f); quadraticTo(100f, 18f, 113f, 28f) }, c.dark(0.8f), 3f); shine(90f, 22f, 7f, 4f, 0.45f) }
        HairStyle.Short -> {}
    }
}

private fun DrawScope.body(look: ElfLook, skin: Color, c: Color, back: Boolean) {
    val shoe = if (look.outfit == Outfit.Pajamas) Color(0xFFFFB3C6) else Color(0xFFB9774A)
    val legs = when (look.outfit) {
        Outfit.Dress -> white; Outfit.Pajamas, Outfit.Snowsuit, Outfit.Overalls -> c
        else -> Color(0xFFF3E3D3)
    }
    for (x in listOf(84f, 116f)) {
        blob(path { addRoundRect(androidx.compose.ui.geometry.RoundRect(x - 11f, 190f, x + 11f, 226f, CornerRadius(8f))) }, legs)
        if (look.outfit == Outfit.Tunic || look.outfit == Outfit.Sweater) for (y in listOf(203f, 213f)) drawLine(ElfColors.clothes[1].light(0.25f), Offset(x - 8f, y), Offset(x + 8f, y), 4f)
    }
    // little curly elf shoes
    val s = if (back) path { addRoundRect(androidx.compose.ui.geometry.RoundRect(70f, 218f, 97f, 236f, CornerRadius(9f))) }
    else path { moveTo(97f, 235f); lineTo(76f, 235f); cubicTo(62f, 236f, 56f, 226f, 62f, 219f); cubicTo(66f, 224f, 70f, 221f, 74f, 219f); lineTo(97f, 219f); close() }
    for (p in listOf(s, s.mirrored())) blob(p, shoe)
    // arms
    val sleeve = if (look.outfit == Outfit.Overalls) white else c
    val arm = path { moveTo(76f, 150f); cubicTo(60f, 152f, 48f, 168f, 44f, 184f); quadraticTo(50f, 194f, 62f, 190f); quadraticTo(68f, 178f, 80f, 172f); close() }
    for (x in listOf(51f, 149f)) blob(oval(x, 191f, 9f, 9f), skin)
    for (p in listOf(arm, arm.mirrored())) blob(p, sleeve)
    val torso = path { moveTo(74f, 144f); lineTo(126f, 144f); cubicTo(136f, 160f, 138f, 182f, 137f, 200f); quadraticTo(100f, 210f, 63f, 200f); cubicTo(62f, 182f, 64f, 160f, 74f, 144f); close() }
    when (look.outfit) {
        Outfit.Tunic -> {
            blob(path { moveTo(74f, 144f); lineTo(126f, 144f); cubicTo(136f, 160f, 142f, 180f, 145f, 200f); lineTo(130f, 210f); lineTo(115f, 201f); lineTo(100f, 211f); lineTo(85f, 201f); lineTo(70f, 210f); lineTo(55f, 200f); cubicTo(58f, 180f, 64f, 160f, 74f, 144f); close() }, c)
            clipPath(torso) { drawRect(Color(0xFF8A5638), Offset(50f, 178f), Size(100f, 10f)) }
            if (!back) { blob(path { addRoundRect(androidx.compose.ui.geometry.RoundRect(90f, 174f, 110f, 192f, CornerRadius(5f))) }, gold, w = 3.4f) }
            collar()
        }
        Outfit.Sweater -> {
            blob(torso, c)
            clipPath(torso) { drawRect(white, Offset(50f, 166f), Size(100f, 14f)); for (i in 0..8) drawCircle(c, 3f, Offset(62f + i * 10f, 173f)); drawRect(c.dark(0.85f), Offset(50f, 194f), Size(100f, 14f)) }
            line(torso, c.dark())
            blob(path { addRoundRect(androidx.compose.ui.geometry.RoundRect(76f, 140f, 124f, 154f, CornerRadius(7f))) }, c)
        }
        Outfit.Dress -> {
            blob(path { moveTo(76f, 144f); lineTo(124f, 144f); cubicTo(132f, 166f, 146f, 186f, 154f, 204f); quadraticTo(145f, 216f, 136f, 207f); quadraticTo(127f, 217f, 118f, 209f); quadraticTo(109f, 218f, 100f, 210f); quadraticTo(91f, 218f, 82f, 209f); quadraticTo(73f, 217f, 64f, 207f); quadraticTo(55f, 216f, 46f, 204f); cubicTo(54f, 186f, 68f, 166f, 76f, 144f); close() }, c)
            line(path { moveTo(54f, 196f); quadraticTo(100f, 208f, 146f, 196f) }, white, 5f)
            for ((x, y) in listOf(74f to 184f, 100f to 190f, 126f to 184f)) drawCircle(white, 3.2f, Offset(x, y))
            collar()
            if (!back) bow(100f, 158f, Color(0xFFFF6F8E))
        }
        Outfit.Overalls -> {
            blob(torso, white)
            clipPath(torso) { for (y in listOf(152f, 162f)) drawRect(Color(0xFFFF9DB0), Offset(50f, y), Size(100f, 4f)) }
            blob(path { moveTo(78f, 162f); lineTo(122f, 162f); lineTo(124f, 176f); lineTo(138f, 178f); lineTo(138f, 202f); quadraticTo(100f, 211f, 62f, 202f); lineTo(62f, 178f); lineTo(76f, 176f); close() }, c)
            for (x in listOf(82f, 118f)) { line(path { moveTo(x, 164f); lineTo(x + (x - 100f) * 0.25f, 146f) }, c.dark(0.8f), 7f); drawCircle(gold, 4f, Offset(x, 166f)) }
            if (!back) line(path { moveTo(88f, 180f); lineTo(112f, 180f); lineTo(110f, 192f); quadraticTo(100f, 197f, 90f, 192f); close() }, c.dark(0.8f), 3f)
        }
        Outfit.Pajamas -> {
            blob(torso, c)
            clipPath(torso) { for (i in 0..14) drawCircle(white.copy(alpha = 0.85f), 3.6f, Offset(66f + (i % 5) * 17f + (i / 5 % 2) * 8f, 160f + (i / 5) * 16f)) }
            collar()
            if (!back) for (y in listOf(166f, 182f)) drawCircle(gold, 3.6f, Offset(100f, y))
        }
        Outfit.Snowsuit -> {
            blob(path { moveTo(72f, 144f); lineTo(128f, 144f); cubicTo(146f, 158f, 148f, 188f, 140f, 204f); quadraticTo(100f, 214f, 60f, 204f); cubicTo(52f, 188f, 54f, 158f, 72f, 144f); close() }, c)
            for (y in listOf(168f, 188f)) line(path { moveTo(60f, y); quadraticTo(100f, y + 8f, 140f, y) }, c.dark(0.82f), 3f)
            if (!back) line(path { moveTo(100f, 150f); lineTo(100f, 206f) }, gold, 4f)
            blob(path { addRoundRect(androidx.compose.ui.geometry.RoundRect(68f, 138f, 132f, 156f, CornerRadius(9f))) }, white, Color(0xFFD9C3CB))
            for (x in listOf(53f, 147f)) blob(oval(x, 186f, 10f, 6f), white, Color(0xFFD9C3CB), 3f)
        }
    }
}

private fun DrawScope.collar() {
    blob(path { moveTo(68f, 145f); quadraticTo(100f, 138f, 132f, 145f); quadraticTo(134f, 156f, 122f, 156f); quadraticTo(114f, 163f, 106f, 156f); quadraticTo(100f, 163f, 94f, 156f); quadraticTo(86f, 163f, 78f, 156f); quadraticTo(66f, 156f, 68f, 145f); close() }, white, Color(0xFFD9C3CB), 3.4f)
}

private fun DrawScope.bow(cx: Float, cy: Float, c: Color, k: Float = 1f) {
    val l = path { moveTo(cx, cy); cubicTo(cx - 8 * k, cy - 14 * k, cx - 24 * k, cy - 12 * k, cx - 20 * k, cy); cubicTo(cx - 24 * k, cy + 12 * k, cx - 8 * k, cy + 12 * k, cx, cy); close() }
    val r = path { moveTo(cx, cy); cubicTo(cx + 8 * k, cy - 14 * k, cx + 24 * k, cy - 12 * k, cx + 20 * k, cy); cubicTo(cx + 24 * k, cy + 12 * k, cx + 8 * k, cy + 12 * k, cx, cy); close() }
    blob(l, c, w = 3.2f); blob(r, c, w = 3.2f); blob(oval(cx, cy, 5 * k, 5 * k), c, w = 3f)
}

private fun DrawScope.accessory(a: Accessory, back: Boolean) {
    when (a) {
        Accessory.Scarf -> {
            val c = Color(0xFFF2607A)
            if (!back) { blob(path { addRoundRect(androidx.compose.ui.geometry.RoundRect(110f, 150f, 128f, 192f, CornerRadius(5f))) }, c); drawLine(white, Offset(113f, 180f), Offset(125f, 180f), 5f) }
            blob(path { addRoundRect(androidx.compose.ui.geometry.RoundRect(66f, 140f, 134f, 160f, CornerRadius(10f))) }, c)
            for (x in listOf(80f, 98f, 116f)) drawLine(white, Offset(x, 144f), Offset(x + 3, 156f), 5f)
        }
        Accessory.Bell -> if (!back) {
            line(path { moveTo(76f, 148f); quadraticTo(100f, 160f, 124f, 148f) }, Color(0xFFF2607A), 6f)
            blob(oval(100f, 164f, 11f, 11f), gold); drawLine(gold.dark(), Offset(92f, 166f), Offset(108f, 166f), 3f); drawCircle(gold.dark(), 2.6f, Offset(100f, 170f)); shine(96f, 159f, 3f, 2.4f, 0.8f)
        }
        Accessory.None -> {}
    }
}

private fun DrawScope.head(skin: Color) {
    val ear = path { moveTo(48f, 96f); cubicTo(36f, 88f, 22f, 86f, 12f, 88f); cubicTo(16f, 106f, 30f, 122f, 50f, 122f); close() }
    for (p in listOf(ear, ear.mirrored())) blob(p, skin)
    for (x in listOf(33f, 167f)) drawOval(Color(0xFFFF9FA8).copy(alpha = 0.55f), Offset(x - 8f, 97f), Size(16f, 11f))
    blob(path { moveTo(42f, 98f); cubicTo(42f, 40f, 158f, 40f, 158f, 98f); cubicTo(160f, 132f, 134f, 150f, 100f, 150f); cubicTo(66f, 150f, 40f, 132f, 42f, 98f); close() }, skin)
}

private fun DrawScope.face(look: ElfLook, eye: Color, skin: Color, mood: Mood) {
    val ink = lerp(eye, Color(0xFF3A1F2B), 0.62f)
    val blush = Color(0xFFFF7F92).copy(alpha = if (look.skin >= 2) 0.5f else 0.42f)
    for (x in listOf(60f, 140f)) drawOval(blush, Offset(x - 11f, 119f), Size(22f, 13f))
    for (x in listOf(75f, 125f)) {
        if (mood == Mood.Chew) { line(path { moveTo(x - 9f, 112f); quadraticTo(x, 102f, x + 9f, 112f) }, ink, 4.4f); continue }
        drawOval(Brush.verticalGradient(listOf(ink, ink, eye.light(0.15f)), 97f, 121f), Offset(x - 8.5f, 97f), Size(17f, 24f))
        drawCircle(Color.White, 4.2f, Offset(x - 2.4f, 103.5f)); drawCircle(Color.White.copy(alpha = 0.9f), 2f, Offset(x + 3.2f, 113f))
        if (look.girl) { val d = if (x < 100) -1f else 1f; line(path { moveTo(x + d * 7f, 99f); lineTo(x + d * 13f, 95f) }, ink, 3f); line(path { moveTo(x + d * 8.5f, 104f); lineTo(x + d * 14f, 103f) }, ink, 2.6f) }
    }
    val lip = lerp(skin, Color(0xFF8A2F45), 0.72f)
    when (mood) {
        Mood.Happy -> line(path { moveTo(92f, 124f); quadraticTo(100f, 133f, 108f, 124f) }, lip, 3.6f)
        Mood.Open -> { blob(oval(100f, 130f, 12f, 13f), Color(0xFFC2455F), lip, 3.4f); drawOval(Color(0xFFFF9AA8), Offset(92f, 133f), Size(16f, 9f)) }
        Mood.Chew -> { for (x in listOf(62f, 138f)) drawOval(blush, Offset(x - 14f, 114f), Size(28f, 20f)); line(path { moveTo(90f, 126f); quadraticTo(95f, 132f, 100f, 126f); quadraticTo(105f, 132f, 110f, 126f) }, lip, 3.6f) }
    }
}

private fun DrawScope.fringe(c: Color) {
    blob(path {
        moveTo(41f, 112f); cubicTo(28f, 34f, 172f, 34f, 159f, 112f)
        cubicTo(156f, 100f, 152f, 92f, 145f, 84f); quadraticTo(134f, 94f, 122f, 80f); quadraticTo(108f, 96f, 92f, 78f); quadraticTo(78f, 94f, 60f, 82f)
        cubicTo(50f, 90f, 45f, 100f, 41f, 112f); close()
    }, c)
    line(path { moveTo(62f, 66f); quadraticTo(76f, 54f, 94f, 53f) }, Color.White.copy(alpha = 0.5f), 6f)
}

private fun DrawScope.cuff(top: Float = 56f, c: Color = white) {
    blob(path { moveTo(42f, top + 14f); cubicTo(44f, top - 12f, 156f, top - 12f, 158f, top + 14f); cubicTo(162f, top + 28f, 150f, top + 28f, 146f, top + 24f); cubicTo(120f, top + 8f, 80f, top + 8f, 54f, top + 24f); cubicTo(50f, top + 28f, 38f, top + 28f, 42f, top + 14f); close() }, c, Color(0xFFD9C3CB))
}

private fun DrawScope.hat(h: Hat, c: Color) {
    when (h) {
        Hat.None -> {}
        Hat.Elf, Hat.Santa -> {
            val col = if (h == Hat.Santa) Color(0xFFF0526B) else c
            val p = path { moveTo(48f, 62f); cubicTo(56f, 22f, 100f, 2f, 142f, 10f); cubicTo(166f, 14f, 178f, 34f, 176f, 52f); cubicTo(166f, 40f, 156f, 36f, 146f, 38f); quadraticTo(152f, 50f, 152f, 62f); quadraticTo(100f, 34f, 48f, 62f); close() }
            fun all(s: DrawScope) = with(s) {
                blob(p, col); line(path { moveTo(146f, 38f); quadraticTo(136f, 28f, 122f, 26f) }, col.dark(0.8f), 3.4f)
                line(path { moveTo(72f, 38f); quadraticTo(86f, 24f, 102f, 20f) }, Color.White.copy(alpha = 0.5f), 6f)
                blob(oval(176f, 58f, 13f, 13f), white, Color(0xFFD9C3CB))
            }
            if (h == Hat.Santa) scale(-1f, 1f, Offset(100f, 0f)) { all(this) } else all(this)
            if (h == Hat.Elf) for ((x, y) in listOf(84f to 40f, 112f to 26f)) drawCircle(white.copy(alpha = 0.8f), 3.4f, Offset(x, y))
            cuff()
            if (h == Hat.Santa) { blob(oval(132f, 62f, 6f, 6f), Color(0xFFF0526B), w = 3f); blob(oval(142f, 66f, 5.4f, 5.4f), Color(0xFFF0526B), w = 3f) }
        }
        Hat.Beanie -> {
            blob(path { moveTo(44f, 66f); cubicTo(44f, 14f, 156f, 14f, 156f, 66f); quadraticTo(100f, 40f, 44f, 66f); close() }, c)
            for (x in listOf(72f, 100f, 128f)) line(path { moveTo(x, 34f); quadraticTo(x + (x - 100f) * 0.2f, 42f, x + (x - 100f) * 0.25f, 52f) }, c.dark(0.82f), 3f)
            blob(oval(100f, 18f, 15f, 14f), white, Color(0xFFD9C3CB)); cuff(c = c.light(0.45f))
        }
        Hat.Antlers -> {
            val a = path { moveTo(68f, 52f); cubicTo(62f, 40f, 56f, 32f, 48f, 26f); moveTo(58f, 36f); quadraticTo(50f, 38f, 40f, 36f); moveTo(60f, 38f); quadraticTo(62f, 24f, 58f, 12f) }
            for (p in listOf(a, a.mirrored())) { line(p, Color(0xFF8A5638), 13f); line(p, Color(0xFFC98B5E), 7f) }
            line(path { moveTo(46f, 74f); cubicTo(56f, 40f, 144f, 40f, 154f, 74f) }, Color(0xFFC23F58), 10f); line(path { moveTo(46f, 74f); cubicTo(56f, 40f, 144f, 40f, 154f, 74f) }, Color(0xFFF2607A), 5f)
            bow(126f, 54f, Color(0xFFF2607A), 0.8f)
        }
        Hat.Crown -> {
            blob(path { moveTo(58f, 58f); lineTo(52f, 20f); lineTo(76f, 38f); lineTo(100f, 8f); lineTo(124f, 38f); lineTo(148f, 20f); lineTo(142f, 58f); quadraticTo(100f, 42f, 58f, 58f); close() }, gold)
            for ((x, y, k) in listOf(Triple(52f, 20f, Color(0xFFFF7E96)), Triple(100f, 10f, Color(0xFF7EC8F0)), Triple(148f, 20f, Color(0xFFFF7E96)))) blob(oval(x, y, 6f, 6f), k, w = 3f)
            blob(oval(100f, 38f, 7f, 7f), Color(0xFFF2607A), w = 3f)
        }
        Hat.Earmuffs -> {
            line(path { moveTo(38f, 100f); cubicTo(34f, 20f, 166f, 20f, 162f, 100f) }, c.dark(), 11f); line(path { moveTo(38f, 100f); cubicTo(34f, 20f, 166f, 20f, 162f, 100f) }, c, 5f)
            for (x in listOf(36f, 164f)) { blob(oval(x, 104f, 17f, 20f), c.light(0.35f), c.dark()); shine(x - 5f, 95f, 5f, 4f) }
        }
        Hat.TopHat -> {
            val t = Color(0xFF6A5A7E)
            blob(path { moveTo(66f, 50f); lineTo(62f, 8f); quadraticTo(100f, 0f, 138f, 8f); lineTo(134f, 50f); close() }, t)
            clipPath(path { moveTo(66f, 50f); lineTo(62f, 8f); lineTo(138f, 8f); lineTo(134f, 50f); close() }) { drawRect(c, Offset(50f, 34f), Size(100f, 12f)) }
            blob(oval(100f, 53f, 56f, 9f), t); shine(80f, 20f, 5f, 9f, 0.3f)
        }
    }
}
