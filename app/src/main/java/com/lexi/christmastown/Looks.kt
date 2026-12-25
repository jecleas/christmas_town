package com.lexi.christmastown

import kotlinx.serialization.Serializable

/**
 * A complete outfit for your elf: hair, clothes and hat, painted together as one picture (assets/art/<art>_happy, _open, _chew, _back).
 * [hair], [outfit], [hat] and [extra] are the old Closet pieces it's made of: whoever bought one of those already owns the look.
 */
@Serializable enum class Style(
    val title: String, val price: Int, val art: String, val girl: Boolean,
    val hair: HairStyle, val outfit: Outfit, val hat: Hat, val extra: Accessory = Accessory.None,
) {
    Classic("Classic Elf", 0, "look_classic", true, HairStyle.Long, Outfit.Tunic, Hat.Elf),
    ClassicBoy("Classic Elf", 0, "look_classic_boy", false, HairStyle.Short, Outfit.Tunic, Hat.Elf),
    Party("Party Dress", 600, "look_party", true, HairStyle.Pigtails, Outfit.Dress, Hat.Santa),
    Sleepy("Sleepy Time", 500, "look_sleepy", true, HairStyle.Bun, Outfit.Pajamas, Hat.None),
    Cosy("Cosy Knit", 700, "look_cosy", true, HairStyle.Long, Outfit.Sweater, Hat.Beanie, Accessory.Scarf),
    CosyBoy("Cosy Knit", 700, "look_cosy_boy", false, HairStyle.Short, Outfit.Sweater, Hat.Beanie, Accessory.Scarf),
    SnowDay("Snow Day", 800, "look_snowday", true, HairStyle.Bun, Outfit.Snowsuit, Hat.Earmuffs),
    SnowDayBoy("Snow Day", 800, "look_snowday_boy", false, HairStyle.Short, Outfit.Snowsuit, Hat.Earmuffs),
    Reindeer("Reindeer Helper", 900, "look_reindeer", true, HairStyle.Bob, Outfit.Overalls, Hat.Antlers, Accessory.Bell),
    ReindeerBoy("Reindeer Helper", 900, "look_reindeer_boy", false, HairStyle.Short, Outfit.Overalls, Hat.Antlers, Accessory.Bell),
    Showtime("Showtime", 1200, "look_showtime", true, HairStyle.Bob, Outfit.Sweater, Hat.TopHat),
    Royal("Snow Queen", 2000, "look_royal", true, HairStyle.Long, Outfit.Dress, Hat.Crown);

    /** Looks that aren't painted yet stay hidden. */
    val painted get() = Art.has(art + "_happy")
    /** Can this part ("hat", "dress", "hair", "skin", "eyes") change colour? */
    fun tints(part: String) = Art.has("${art}_happy_$part") || Art.has("${art}_open_$part")

    /** Does [s] own one of the pieces (that cost money) this look is made of? */
    fun hasPieceFrom(s: Save) = (hair.price > 0 && hair in s.hair) || (outfit.price > 0 && outfit in s.outfits) ||
        (hat.price > 0 && hat in s.hats) || (extra.price > 0 && extra in s.accessories)
}

/** The look an elf is wearing. Elves from before there were looks get the painted one closest to their old clothes. */
val ElfLook.wearing: Style
    get() = style ?: Style.entries.filter { it.painted }.ifEmpty { Style.entries }.maxBy { x ->
        (if (x.girl == girl) 6 else 0) + (if (x.outfit == outfit) 4 else 0) + (if (x.hat == hat) 3 else 0) +
            (if (x.hair == hairStyle) 2 else 0) + (if (x.extra == accessory) 1 else 0)
    }

/** The same elf in another look. The old Santa hat was always red, so it stays red. */
fun ElfLook.wear(x: Style) = copy(style = x, girl = x.girl, hatColor = if (style == null && hat == Hat.Santa) 1 else hatColor)
