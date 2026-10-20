package com.richardsenger.piratesnships.ship.decor;

import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * The paint of a name board row (NAME4): the colour of the painted name ({@code null} ink = the plain paint), whether it
 * glows, and whether the row is waxed. Pure rules following vanilla's signs: a dye sets the colour, glow ink makes the
 * name glow, an ink sac switches the glow off and, used again, returns the plain paint, honeycomb waxes the row so no
 * dye applies any more (vanilla has no way to unwax).
 */
public record NameBoardPaint(@Nullable DyeColor ink, boolean glowing, boolean waxed) {

    public static final NameBoardPaint PLAIN = new NameBoardPaint(null, false, false);

    /** Tag names: {@code ink} (the dye's name), {@code glowing}, {@code waxed}. */
    public static final String TAG_INK = "ink";
    public static final String TAG_GLOWING = "glowing";
    public static final String TAG_WAXED = "waxed";

    /** The sound a successful use plays. */
    public enum Sound { DYE, GLOW_INK, INK, WAX }

    /** What using an item on the row did: the new paint and the sound. */
    public record Applied(NameBoardPaint paint, Sound sound) {
    }

    public boolean isPlain() {
        return ink == null && !glowing && !waxed;
    }

    /** Whether the item is one that paints (a dye, glow ink, an ink sac or honeycomb). */
    public static boolean paints(Item item) {
        return item instanceof DyeItem || item == Items.GLOW_INK_SAC || item == Items.INK_SAC || item == Items.HONEYCOMB;
    }

    /** Using {@code item} on a row painted like this, or {@code null} when nothing would change (or it is waxed). */
    public @Nullable Applied use(Item item) {
        if (waxed) return null;
        if (item == Items.HONEYCOMB) return new Applied(new NameBoardPaint(ink, glowing, true), Sound.WAX);
        if (item instanceof DyeItem dye) {
            DyeColor next = dye.getDyeColor();
            return next == ink ? null : new Applied(new NameBoardPaint(next, glowing, false), Sound.DYE);
        }
        if (item == Items.GLOW_INK_SAC) {
            return glowing ? null : new Applied(new NameBoardPaint(ink, true, false), Sound.GLOW_INK);
        }
        if (item == Items.INK_SAC) {
            if (glowing) return new Applied(new NameBoardPaint(ink, false, false), Sound.INK);
            return ink == null ? null : new Applied(PLAIN, Sound.INK);
        }
        return null;
    }

    /** The drawn colour (ARGB) of the name: the dye's text colour, or {@code plain} for the plain paint. */
    public int color(int plain) {
        return ink == null ? plain : 0xFF000000 | ink.getTextColor();
    }

    /** The darkened colour vanilla draws unlit sign text in, and the outline colour of glowing text. */
    public static int dark(int argb) {
        int r = (int) ((argb >> 16 & 255) * 0.4);
        int g = (int) ((argb >> 8 & 255) * 0.4);
        int b = (int) ((argb & 255) * 0.4);
        if (r == 0 && g == 0 && b == 0) return 0xFFF0EBCC;
        return 0xFF000000 | r << 16 | g << 8 | b;
    }
}
