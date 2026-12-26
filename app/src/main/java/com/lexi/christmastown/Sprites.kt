package com.lexi.christmastown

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

/** Decorations painted onto the reindeer picture, and Rudolph's red nose. */
private fun DrawScope.reindeerExtras(decos: Set<Deco>, rudolph: Boolean) {
    val w = size.width; val h = size.height; val k = w / 320f
    fun p(x: Float, y: Float) = Offset(x * w, y * h)
    fun shape(vararg q: Pair<Float, Float>) = Path().apply { q.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * w, y * h) else lineTo(x * w, y * h) }; close() }
    fun fill(path: Path, c: Color) { drawPath(path, c); drawPath(path, androidx.compose.ui.graphics.lerp(c, Color(0xFF5A2A3A), 0.45f), style = Stroke(3.4f * k, join = StrokeJoin.Round)) }
    val red = Color(0xFFF2607A); val gold = Color(0xFFFFCB57)
    if (Deco.Blanket in decos) {
        fill(shape(0.53f to 0.545f, 0.60f to 0.535f, 0.685f to 0.55f, 0.70f to 0.74f, 0.61f to 0.765f, 0.525f to 0.745f), red)
        drawLine(gold, p(0.53f, 0.715f), p(0.698f, 0.715f), 5f * k)
        drawCircle(Color.White, 7f * k, p(0.612f, 0.63f))
    }
    if (Deco.Scarf in decos) {
        fill(shape(0.44f to 0.57f, 0.50f to 0.575f, 0.50f to 0.80f, 0.445f to 0.80f), red); drawLine(Color.White, p(0.45f, 0.75f), p(0.495f, 0.75f), 6f * k)
        fill(shape(0.365f to 0.55f, 0.51f to 0.525f, 0.515f to 0.62f, 0.37f to 0.645f), red); drawLine(Color.White, p(0.42f, 0.55f), p(0.425f, 0.625f), 6f * k)
    }
    if (Deco.Bells in decos) for ((x, y) in listOf(0.375f to 0.625f, 0.42f to 0.655f, 0.47f to 0.64f)) {
        drawCircle(Color(0xFFB07A1E), 9.5f * k, p(x, y)); drawCircle(gold, 7f * k, p(x, y)); drawCircle(Color(0xFFB07A1E), 2f * k, p(x, y + 0.012f))
    }
    if (Deco.Lights in decos) for ((i, q) in listOf(0.285f to 0.05f, 0.30f to 0.14f, 0.355f to 0.16f, 0.565f to 0.05f, 0.545f to 0.14f, 0.465f to 0.16f, 0.50f to 0.21f).withIndex()) {
        val c = listOf(red, gold, Color(0xFF7EC8F0), Color(0xFF6FD08C))[i % 4]
        drawCircle(c.copy(alpha = 0.4f), 11f * k, p(q.first, q.second)); drawCircle(c, 6.5f * k, p(q.first, q.second)); drawCircle(Color.White, 2f * k, p(q.first - 0.006f, q.second - 0.008f))
    }
    if (rudolph) { val n = REINDEER_NOSE; drawCircle(Color(0xFFB3202F), 13f * k, p(n.x, n.y)); drawCircle(Color(0xFFFF3B4E), 11f * k, p(n.x, n.y)); drawCircle(Color.White.copy(alpha = 0.8f), 3f * k, p(n.x - 0.01f, n.y - 0.015f)) }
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
