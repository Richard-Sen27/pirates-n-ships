package com.richardsenger.piratesnships.ship.decor.flag;

import java.util.List;

/**
 * Which crafting grids the {@code pirates_n_ships:flag_banner} recipe takes (FLG4; pure, no items or world). The grid's
 * non-empty slots are classified ({@link Slot}); {@link #match} says what the recipe makes of them.
 * <ul>
 *   <li>one faction flag (plain or already customised) and one banner, nothing else: {@link Result#CUSTOMISE}, the
 *       flag takes the banner as its field (a customised flag's old field is replaced), the banner is used up;</li>
 *   <li>one customised faction flag alone: {@link Result#STRIP}, it comes back plain;</li>
 *   <li>anything else, and everything while {@code flags.custom_faction_flags} is off: {@link Result#NONE}.</li>
 * </ul>
 */
public final class FlagBannerRules {

    /** What one non-empty slot holds. */
    public enum Slot { PLAIN_FLAG, CUSTOMISED_FLAG, BANNER, OTHER }

    public enum Result { NONE, CUSTOMISE, STRIP }

    private FlagBannerRules() {
    }

    /** The result for a grid's non-empty slots (in any order), with the recipe enabled or not. */
    public static Result match(List<Slot> slots, boolean enabled) {
        if (!enabled) return Result.NONE;
        int flags = 0, customised = 0, banners = 0;
        for (Slot s : slots) {
            switch (s) {
                case PLAIN_FLAG -> flags++;
                case CUSTOMISED_FLAG -> {
                    flags++;
                    customised++;
                }
                case BANNER -> banners++;
                case OTHER -> {
                    return Result.NONE;
                }
            }
        }
        if (flags == 1 && banners == 1) return Result.CUSTOMISE;
        if (flags == 1 && customised == 1 && banners == 0) return Result.STRIP;
        return Result.NONE;
    }
}
