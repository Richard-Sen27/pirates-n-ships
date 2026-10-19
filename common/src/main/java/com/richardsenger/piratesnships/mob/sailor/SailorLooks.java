package com.richardsenger.piratesnships.mob.sailor;

import com.richardsenger.piratesnships.mob.village.VillagerOutfit;
import net.minecraft.util.RandomSource;

import java.util.OptionalInt;

/**
 * The painted looks of a sailor (MOB5, {@code art/README.md} "Sailor looks"): sheets on the sailor's geometry, look 0 the
 * original {@code sailor.png}, looks 1..3 {@code sailor_<n>.png} (painted by {@code SF.sailorLook} in
 * {@code art/models/entity/seafarer_skins.js}). Pure: the client draws {@link #texture}, a hired sailor carries it as its
 * crew outfit.
 */
public final class SailorLooks {

    /** Number of looks a sailor rolls from, look 0 included. */
    public static final int COUNT = 4;
    /**
     * MOB7: the village watchman's coat ({@code sailor_watch.png}), a look no sailor rolls: only the watch puts it on
     * ({@code mob.watch.Watch}), and a hired watchman keeps it aboard as its crew outfit.
     */
    public static final int WATCH = COUNT;
    /** Every look id, the watch's included (0..{@code ALL}-1). */
    public static final int ALL = COUNT + 1;
    private static final String WATCH_TEXTURE = "sailor_watch";
    /** Saved and synced before the first roll. */
    public static final byte UNSET = -1;
    private static final String BASE = "sailor";

    private SailorLooks() {
    }

    /** Clamps a look into 0..{@link #ALL}-1 (an out-of-range save or command reads as look 0). */
    public static int clamp(int look) {
        return look >= 0 && look < ALL ? look : 0;
    }

    /** The texture name of {@code look}: {@code sailor} for look 0, {@code sailor_<n>} otherwise. */
    public static String texture(int look) {
        int l = clamp(look);
        if (l == WATCH) return WATCH_TEXTURE;
        return l == 0 ? BASE : BASE + "_" + l;
    }

    /** The look whose sheet is {@code texture} ({@code sailor}, {@code sailor_2}), empty for any other texture. */
    public static OptionalInt ofTexture(String texture) {
        if (BASE.equals(texture)) return OptionalInt.of(0);
        if (WATCH_TEXTURE.equals(texture)) return OptionalInt.of(WATCH);
        if (texture == null || !texture.startsWith(BASE + "_")) return OptionalInt.empty();
        try {
            int n = Integer.parseInt(texture.substring(BASE.length() + 1));
            return n > 0 && n < COUNT ? OptionalInt.of(n) : OptionalInt.empty();
        } catch (NumberFormatException e) {
            return OptionalInt.empty();
        }
    }

    /**
     * LIFE5: the optional bones of the sailor geometry {@code look} shows: the woman (look 3) wears her kerchief as a
     * headscarf bone (and keeps her trousers aboard); the others none.
     */
    public static java.util.Set<String> bones(int look) {
        return clamp(look) == 3 ? java.util.Set.of(VillagerOutfit.Bones.HEADSCARF) : java.util.Set.of();
    }

    /** LIFE6: whether the sailor of {@code look} is painted as a woman (look 3; art/README.md). */
    public static boolean woman(int look) {
        return clamp(look) == 3;
    }

    /** A random look, or look 0 when the looks are off ({@code mobs.sailors.looks_enabled}). */
    public static int roll(RandomSource random, boolean enabled) {
        return enabled ? random.nextInt(COUNT) : 0;
    }
}
