package com.richardsenger.piratesnships.ship.decor.flag;

import com.richardsenger.piratesnships.law.flag.FlagKind;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.Nullable;

/**
 * The colour of the faction flag items' cloth (FLG4, pure). The hand-made item models ({@code art/models/*_flag.bbmodel})
 * map every cloth face (folds and flap, roll sides, roll ends) to one light patch, {@link #PATCH}
 * ({@code palette_5.png} at 12,0), with a {@code tintindex} per {@link Part}; the item colour hook multiplies it:
 * <ul>
 *   <li>a plain flag gets the colour its face had before FLG4 ({@link #plain}), divided by the patch, so the
 *       multiplication gives back the old palette colour (to within one step of rounding);</li>
 *   <li>a customised flag gets its field's base colour, shaded per part ({@link #customised}).</li>
 * </ul>
 * The device faces (skull and bones, the navy cross, the merchant stripe) have no tintindex and keep their colours.
 */
public final class FlagItemTint {

    /** The light cloth patch the tinted faces show: {@code palette_5.png} cell (12, 0). */
    public static final int PATCH = 0xF0ECE0;

    /** The tinted cloth faces of a flag item, by their {@code tintindex}. */
    public enum Part {
        /** The folds and the flap: the cloth's field. */
        FIELD(1.0f),
        /** The sides of the rolled cloth. */
        ROLL(0.8f),
        /** The ends of the roll. */
        ROLL_END(0.6f);

        /** How light a customised flag's field colour is drawn on this part. */
        public final float shade;

        Part(float shade) {
            this.shade = shade;
        }

        public static @Nullable Part of(int tintIndex) {
            return tintIndex >= 0 && tintIndex < values().length ? values()[tintIndex] : null;
        }
    }

    private FlagItemTint() {
    }

    /** The palette colour a plain flag's part showed before FLG4 (RGB). */
    public static int original(FlagKind kind, Part part) {
        return switch (kind) {
            case MERCHANT -> part == Part.FIELD ? 0xF0ECE0 : 0xCCC6B6;
            case NAVY -> switch (part) {
                case FIELD -> 0x5278BC;
                case ROLL -> 0x345496;
                case ROLL_END -> 0x1E3262;
            };
            case JOLLY_ROGER -> switch (part) {
                case FIELD -> 0x46444C;
                case ROLL -> 0x2A282E;
                case ROLL_END -> 0x161418;
            };
            default -> PATCH;
        };
    }

    /** The tint that turns {@link #PATCH} into {@link #original} (RGB): each channel {@code original * 255 / patch}. */
    public static int plain(FlagKind kind, Part part) {
        int o = original(kind, part);
        int r = channel(o >> 16, PATCH >> 16), g = channel(o >> 8, PATCH >> 8), b = channel(o, PATCH);
        return r << 16 | g << 8 | b;
    }

    /** A customised flag's part: the field's base colour (as the banner draws it), shaded by the part. */
    public static int customised(DyeColor base, Part part) {
        int c = base.getTextureDiffuseColor();
        int r = Math.round(((c >> 16) & 0xFF) * part.shade);
        int g = Math.round(((c >> 8) & 0xFF) * part.shade);
        int b = Math.round((c & 0xFF) * part.shade);
        return r << 16 | g << 8 | b;
    }

    /** The item colour (ARGB, {@code -1} for an untinted face) of a flag of {@code kind} with {@code field} (null: plain). */
    public static int color(FlagKind kind, @Nullable FlagField field, int tintIndex) {
        Part part = Part.of(tintIndex);
        if (part == null) return -1;
        return 0xFF000000 | (field == null ? plain(kind, part) : customised(field.base(), part));
    }

    private static int channel(int original, int patch) {
        int o = original & 0xFF, p = patch & 0xFF;
        return Math.min(255, Math.round(o * 255f / p));
    }
}
