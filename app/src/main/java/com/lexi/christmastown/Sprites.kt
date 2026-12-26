package com.lexi.christmastown

import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.sin
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.clipPath
import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

/** What an elf's face is doing. */
enum class Mood { Happy, Open, Chew }

/** Loads the pixel art from assets/sprites.txt and turns it into crisp little bitmaps. */
object Sprites {
    private val palette = HashMap<Char, Int>()
    private val sprites = HashMap<String, List<String>>()

    fun load(context: Context) {
        if (sprites.isNotEmpty()) return
        Art.load(context.assets)
        var current: String? = null
        context.assets.open("sprites.txt").bufferedReader().forEachLine { line ->
            when {
                line.startsWith("#") -> {}
                line.startsWith("=") -> palette[line[1]] = (0xFF000000 or line.substring(3, 9).toLong(16)).toInt()
                line.startsWith("@") -> { current = line.drop(1).trim(); sprites[current!!] = mutableListOf() }
                line.isBlank() -> current = null
                current != null -> (sprites[current!!] as MutableList).add(line)
            }
        }
    }

    fun rows(name: String): List<String> = sprites[name] ?: emptyList()

    /** The old pixel art, one square per letter (only used when there's no painted picture yet). */
    fun bitmap(key: String, rows: List<String>, recolor: Map<Char, Color> = emptyMap()): ImageBitmap =
        paint(key, (rows.maxOfOrNull { it.length } ?: 1) * 8, rows.size.coerceAtLeast(1) * 8) {
            rows.forEachIndexed { y, row ->
                row.forEachIndexed { x, ch -> (recolor[ch] ?: palette[ch]?.let { Color(it) })?.let { drawRect(it, Offset(x * 8f, y * 8f), Size(8f, 8f)) } }
            }
        }

    /** A picture by name: the painted art if there is one, else the old pixel sprite. */
    fun named(name: String): ImageBitmap = cached("art|$name") { Art.image(name) } ?: bitmap("px|$name", rows(name))

    private val artCache = object : LinkedHashMap<String, ImageBitmap?>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap?>?) = size > 110   // keeps memory small on phones
    }
    private fun cached(key: String, make: () -> ImageBitmap?): ImageBitmap? {
        if (artCache.containsKey(key)) return artCache[key]
        return make().also { artCache[key] = it }
    }

    /** Paints a new picture in code (and remembers it). */
    fun paint(key: String, w: Int, h: Int, draw: DrawScope.() -> Unit): ImageBitmap = cached(key) {
        ImageBitmap(w, h).also { CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(it), Size(w.toFloat(), h.toFloat()), draw) }
    }!!

    /** How big a thing is on the old pixel grid; rooms use this to size furniture. */
    fun grid(name: String): IntSize = when (name) {
        "garland" -> IntSize(32, 8); "rug" -> IntSize(30, 9); "table" -> IntSize(24, 15)
        "couch" -> IntSize(30, 19); "bed" -> IntSize(30, 22); "fireplace" -> IntSize(28, 23); "armchair" -> IntSize(18, 17)
        "sled" -> IntSize(20, 12); "presents" -> IntSize(20, 17); "candles" -> IntSize(15, 13); "sleigh" -> IntSize(26, 20); "lamp" -> IntSize(11, 23)
        else -> rows(name).let { r -> IntSize(r.maxOfOrNull { it.length } ?: 16, r.size.coerceAtLeast(1)) }
    }

    /** A toy painted in the colour you picked. */
    fun painted(name: String, c: Color): ImageBitmap {
        val img = named(name)
        return paint("painted|$name|$c", img.width, img.height) { drawImage(img); drawRect(c.copy(alpha = 0.42f), blendMode = BlendMode.SrcAtop) }
    }

    /** The birthday cake with the candle flame gone. */
    fun cakeBlownOut(): ImageBitmap {
        val img = named("cake")
        return paint("cake|out", img.width, img.height) { clipRect(top = size.height * 0.165f) { drawImage(img) } }
    }

    // MARK: Elves

    /** Each friend is one whole painting; [friendArt] finds it from their look. */
    private fun friendArt(look: ElfLook): String? =
        npcs.firstOrNull { it.look == look }?.let { "elf_" + it.name.removePrefix("Mr. ").lowercase() }?.takeIf { Art.has(it) }

    /** Your elf's look in your colours: the hat, clothes, hair, skin and eyes are repainted one by one, and the brush strokes stay. */
    private fun hero(pose: String, look: ElfLook): ImageBitmap {
        val x = look.wearing
        val file = "${x.art}_$pose"
        val hat = if (look.style == null && look.hat == Hat.Santa) 1 else look.hatColor % ElfColors.clothes.size
        val skin = look.skin % ElfColors.skins.size; val hair = look.hairColor % ElfColors.hairs.size
        val outfit = look.outfitColor % ElfColors.clothes.size; val eye = look.eye % ElfColors.eyes.size
        return cached("$file|$skin|$hair|$outfit|$hat|$eye") {
            val img = Art.image(file) ?: return@cached null
            ImageBitmap(img.width, img.height).also { out ->
                CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(out), Size(img.width.toFloat(), img.height.toFloat())) {
                    drawImage(img)
                    // the layers aren't kept in memory, only the finished elf is
                    fun part(name: String, c: Color) { Art.image("${file}_$name")?.let { drawImage(it, colorFilter = ColorFilter.tint(c, BlendMode.Modulate)) } }
                    fun soft(c: Color) = androidx.compose.ui.graphics.lerp(c, Color.White, 0.1f)
                    // the first skin, hair and eye colours and red clothes are how it was painted
                    if (skin != 0) part("skin", ElfColors.skins[skin])
                    if (eye != 0) part("eyes", ElfColors.eyes[eye])
                    if (hair != 0) part("hair", if (hair == 1) Color(0xFF4A4258) else soft(ElfColors.hairs[hair]))
                    if (outfit != 1) part("dress", soft(ElfColors.clothes[outfit]))
                    if (hat != 1) part("hat", soft(ElfColors.clothes[hat]))
                }
            }
        } ?: named(file)
    }

    fun elf(look: ElfLook, mood: Mood = Mood.Happy): ImageBitmap {
        val pose = mood.name.lowercase()
        friendArt(look)?.let { a -> return named(if (Art.has("${a}_$pose")) "${a}_$pose" else a) }
        return hero(pose, look)
    }

    /** The same elf seen from behind. */
    fun elfBack(look: ElfLook): ImageBitmap = friendArt(look)?.let { named("${it}_back") } ?: hero("back", look)

    /** Santa sitting inside his sleigh: the near side of the sleigh is painted again in front of him. */
    fun santaSleigh(): ImageBitmap {
        val sleigh = named("sleigh"); val santa = named("santa")
        val top = 34f
        return paint("santa_sleigh", sleigh.width, sleigh.height + top.toInt()) {
            drawImage(sleigh, topLeft = Offset(0f, top))
            picture(santa, Offset(52f, 0f), Size(210f * santa.width / santa.height, 210f))
            val near = Path().apply {
                moveTo(0f, 41f + top)
                for ((x, y) in listOf(31f to 26f, 49f to 38f, 67f to 64f, 90f to 79f, 105f to 100f, 115f to 126f, 133f to 141f, 151f to 141f, 164f to 131f, 169f to 110f, 182f to 97f, 197f to 97f, 261f to 76f, 287f to 77f, 320f to 246f, 0f to 246f)) lineTo(x, y + top)
                close()
            }
            clipPath(near) { drawImage(sleigh, topLeft = Offset(0f, top)) }
        }
    }

    // MARK: Reindeer (with their decorations)

    fun reindeer(name: String, decos: Set<Deco>): ImageBitmap {
        val img = named("reindeer")
        return paint("rd|${name == "Rudolph"}|${decos.sorted()}", img.width, img.height) { drawImage(img); reindeerExtras(decos, name == "Rudolph") }
    }
}

/** Where the nose is on the reindeer picture (parts of its width and height). */
val REINDEER_NOSE = Offset(0.281f, 0.455f)

// Outlines for dressing up: the head on the 320×240 reindeer picture, and the visible side of each piece (parts of its width and height).
private val REINDEER_HEAD = listOf(60f to 0f, 60f to 100f, 78f to 113f, 86f to 126f, 97f to 132f, 110f to 135.5f, 122f to 136f, 131f to 134.5f, 139f to 132f, 148f to 126f, 155f to 122f, 158f to 121.5f, 165f to 113f, 173f to 95f, 215f to 60f, 215f to 0f)
private val BLANKET_SIDE = listOf(0.25f to 0f, 1f to 0f, 1f to 1f, 0.48f to 1f, 0.41f to 0.9f, 0.36f to 0.8f, 0.33f to 0.7f, 0.31f to 0.6f, 0.3f to 0.5f, 0.295f to 0.4f, 0.285f to 0.3f, 0.27f to 0.2f, 0.265f to 0.1f)
private val SCARF_FRONT = listOf(0f to 0.16f, 0.07f to 0.14f, 0.16f to 0.18f, 0.22f to 0.235f, 0.32f to 0.262f, 0.46f to 0.27f, 0.55f to 0.26f, 0.7f to 0.235f, 0.8f to 0.225f, 0.86f to 0.17f, 0.93f to 0.08f, 1f to 0.1f, 1f to 1f, 0f to 1f)
private val COLLAR_FRONT = listOf(0f to 0.2f, 0.09f to 0.2f, 0.14f to 0.27f, 0.22f to 0.38f, 0.35f to 0.47f, 0.5f to 0.5f, 0.65f to 0.47f, 0.78f to 0.38f, 0.86f to 0.27f, 0.91f to 0.2f, 1f to 0.2f, 1f to 1f, 0f to 1f)

/** Decorations put on the reindeer picture, and Rudolph's red nose. */
private fun DrawScope.reindeerExtras(decos: Set<Deco>, rudolph: Boolean) {
    val w = size.width; val h = size.height; val k = w / 320f
    fun p(x: Float, y: Float) = Offset(x * w, y * h)
    fun outline(q: List<Pair<Float, Float>>, sx: Float, sy: Float, at: Offset = Offset.Zero) = Path().apply { q.forEachIndexed { i, (a, b) -> if (i == 0) moveTo(at.x + a * sx, at.y + b * sy) else lineTo(at.x + a * sx, at.y + b * sy) }; close() }
    // each piece is trimmed to the side you'd see when it's worn, so its inside never shows
    fun wear(name: String, x: Float, y: Float, pw: Float, ph: Float, turn: Float, side: List<Pair<Float, Float>>) =
        rotate(turn, Offset((x + pw / 2) * k, (y + ph / 2) * k)) {
            clipPath(outline(side, pw * k, ph * k, Offset(x * k, y * k))) { picture(Sprites.named(name), Offset(x * k, y * k), Size(pw * k, ph * k)) }
        }
    if (Deco.Blanket in decos) wear("rd_blanket", 150f, 127f, 70f, 53f, 0f, BLANKET_SIDE)
    if (Deco.Bells in decos) { if (Deco.Scarf in decos) wear("rd_collar", 111f, 136f, 54f, 33f, -10f, COLLAR_FRONT) else wear("rd_collar", 111f, 117f, 50f, 31f, -10f, COLLAR_FRONT) }
    if (Deco.Scarf in decos) wear("rd_scarf", 109f, 115f, 54f, 58f, -10f, SCARF_FRONT)
    // the head goes back on top, so scarf and bells tuck in under the chin
    if (Deco.Scarf in decos || Deco.Bells in decos) clipPath(outline(REINDEER_HEAD, k, k)) { picture(Sprites.named("reindeer"), Offset.Zero, size) }
    if (Deco.Lights in decos) for ((i, q) in listOf(0.285f to 0.05f, 0.30f to 0.14f, 0.355f to 0.18f, 0.565f to 0.05f, 0.545f to 0.14f, 0.465f to 0.18f).withIndex()) {
        val c = listOf(Color(0xFFFF7A8C), Color(0xFFFFD25E), Color(0xFF8AD4FF), Color(0xFF86E0A0))[i % 4]
        drawCircle(Brush.radialGradient(listOf(c.copy(alpha = 0.6f), Color.Transparent), p(q.first, q.second), 16f * k), 16f * k, p(q.first, q.second))
        picture(Sprites.named("rd_light"), p(q.first, q.second) - Offset(6f * k, 9f * k), Size(12f * k, 21f * k), recolour(c, 1.25f))
    }
    if (rudolph) { val n = REINDEER_NOSE; drawCircle(Color(0xFFB3202F), 13f * k, p(n.x, n.y)); drawCircle(Color(0xFFFF3B4E), 11f * k, p(n.x, n.y)); drawCircle(Color.White.copy(alpha = 0.8f), 3f * k, p(n.x - 0.01f, n.y - 0.015f)) }
}

/** Repaints a picture in shades of [c], keeping its light and shadow. */
fun recolour(c: Color, gain: Float = 1.3f): ColorFilter {
    fun row(v: Float) = floatArrayOf(0.3f * v * gain, 0.59f * v * gain, 0.11f * v * gain, 0f, 0f)
    return ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(row(c.red) + row(c.green) + row(c.blue) + floatArrayOf(0f, 0f, 0f, 1f, 0f)))
}

/** A reindeer with its decorations. Rudolph's nose glows (and pulses). */
@Composable
fun ReindeerPx(name: String, decos: Set<Deco>, height: Dp, modifier: Modifier = Modifier, flip: Boolean = false) {
    val img = Sprites.reindeer(name, decos)
    val glow = if (name == "Rudolph") {
        val t = rememberInfiniteTransition(label = "nose")
        t.animateFloat(0.45f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "nose").value
    } else 0f
    val width = height * (img.width.toFloat() / img.height)
    Canvas(modifier.size(width, height).graphicsLayer { if (flip) scaleX = -1f }) {
        val px = size.height / 18f
        val nose = Offset(REINDEER_NOSE.x * size.width, REINDEER_NOSE.y * size.height)
        if (glow > 0f) drawCircle(Brush.radialGradient(listOf(hex(0xFF4050).copy(alpha = 0.7f * glow), Color.Transparent), nose, px * 6 * (0.8f + glow * 0.4f)), px * 6 * (0.8f + glow * 0.4f), nose)
        drawImage(img, srcOffset = IntOffset.Zero, srcSize = IntSize(img.width, img.height), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Medium)
        if (glow > 0f) drawCircle(Color.White.copy(alpha = 0.6f * glow), px * 0.6f, nose + Offset(-0.2f * px, -0.3f * px))
    }
}

private val HARNESS = Color(0xFF8A5A3A)
/** Where the harness is tied to Santa's sleigh (parts of the picture's width and height). */
val SLEIGH_HOOK = Offset(0.85f, 0.56f)

/** How wide [santaAndTeam] is, in units. */
fun teamWidth(deer: Int) = 82f + 40f * deer

/** Santa in his sleigh with the reindeer harnessed in front, flying right. [u] = pixels per unit, [t] = seconds (for the trotting). */
fun DrawScope.santaAndTeam(sleigh: ImageBitmap, deer: List<ImageBitmap>, at: Offset, u: Float, t: Float) {
    val sw = 72f * u; val sh = sw * sleigh.height / sleigh.width
    fun spot(k: Int) = at + Offset((78f + k * 40f) * u, (4f + sin(t * 6 + k) * 2f) * u)
    // the harness runs from the sleigh through every reindeer; it's drawn first so it passes behind them
    var from = at + Offset(SLEIGH_HOOK.x * sw, SLEIGH_HOOK.y * sh)
    for (k in deer.indices) { val to = spot(k) + Offset(24f * u, 23f * u); drawLine(HARNESS, from, to, 2.2f * u, cap = StrokeCap.Round); from = to }
    picture(sleigh, at, Size(sw, sh))
    deer.forEachIndexed { k, img -> val p = spot(k); scale(-1f, 1f, Offset(p.x + 24f * u, p.y)) { picture(img, p, Size(48f * u, 36f * u)) } }
}

/** The same picture as a composable, sized to fit [width]. */
@Composable
fun SantaTeamPx(team: List<Pair<String, Set<Deco>>>, width: Dp, modifier: Modifier = Modifier) {
    val sleigh = Sprites.santaSleigh(); val deer = team.map { Sprites.reindeer(it.first, it.second) }
    val units = teamWidth(deer.size); val scale = minOf(1.5f, width.value / units)
    val t = rememberInfiniteTransition(label = "team").animateFloat(0f, 2f * Math.PI.toFloat(), infiniteRepeatable(tween(6000, easing = androidx.compose.animation.core.LinearEasing)), label = "team")
    Canvas(modifier.size((units * scale).dp, (68f * scale).dp)) { santaAndTeam(sleigh, deer, Offset(0f, 2f * scale * density), scale * density, t.value) }
}

/** Draws a sprite inside a Canvas (for the fast mini-games), [h] tall in pixels, top-left at [at]. */
/** Draws a picture stretched into a box. */
fun DrawScope.picture(img: ImageBitmap, at: Offset, size: Size, tint: ColorFilter? = null) =
    drawImage(img, dstOffset = IntOffset(at.x.roundToInt(), at.y.roundToInt()), dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), colorFilter = tint, filterQuality = FilterQuality.Medium)

fun androidx.compose.ui.graphics.drawscope.DrawScope.sprite(img: ImageBitmap, at: Offset, h: Float, alpha: Float = 1f) {
    val w = h * img.width / img.height
    drawImage(img, srcOffset = IntOffset.Zero, srcSize = IntSize(img.width, img.height), dstOffset = IntOffset(at.x.roundToInt(), at.y.roundToInt()), dstSize = IntSize(w.roundToInt(), h.roundToInt()), alpha = alpha, filterQuality = FilterQuality.Medium)
}

/**
 * Draws a picture [height] tall (width keeps its shape).
 * [reveal] (0..1) shows only the top part, used when building toys.
 */
@Composable
fun Px(image: ImageBitmap, height: Dp, modifier: Modifier = Modifier, reveal: Float = 1f, alpha: Float = 1f) {
    val width = height * (image.width.toFloat() / image.height)
    Canvas(modifier.size(width, height)) {
        clipRect(bottom = size.height * reveal) {
            drawImage(
                image,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(image.width, image.height),
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                alpha = alpha,
                filterQuality = FilterQuality.Medium,
            )
        }
    }
}

@Composable
fun Px(name: String, height: Dp, modifier: Modifier = Modifier, reveal: Float = 1f, alpha: Float = 1f) =
    Px(Sprites.named(name), height, modifier, reveal, alpha)

@Composable
fun ElfPx(look: ElfLook, height: Dp, modifier: Modifier = Modifier) = Px(Sprites.elf(look), height, modifier)
