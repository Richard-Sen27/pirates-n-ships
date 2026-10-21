package com.richardsenger.piratesnships.world.structure;

import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.List;

/**
 * Lava near a port (STR20; the human, 2026-10-20: a village's houses burned down beside a lava lake). Pure: the boxes
 * of a port's pieces and a lava map in, the columns to fill and the site's penalty out ({@link SurfaceLava} reads and
 * writes the world, {@link SiteScore} scores with it).
 *
 * <ul>
 *     <li><b>The margin</b> ({@link #near}): a column lies within {@code margin} blocks (the larger of the x and z
 *     distances) of a piece's box; surface lava there is filled with the land's ground.</li>
 *     <li><b>The site</b> ({@link #factor}): a site's score is multiplied by {@code 1 − }{@value #PENALTY}{@code ·share},
 *     {@code share} the lava's share of the samples over its footprint and margin (at least 0), so one lava lake beside
 *     a village costs it about a third of its score and a site with much lava is passed over.</li>
 * </ul>
 */
public final class LavaRules {

    /** How hard the lava's share of a site's footprint weighs on its score. */
    public static final double PENALTY = 5.0;
    /** How near (blocks) a flammable block of a port may stand to lava that is left (the margin's floor, for the tests). */
    public static final int FIRE_REACH = 4;

    /** Whether a column holds surface lava (the plan's guess in the site score, the world's in the fill). */
    @FunctionalInterface
    public interface Lava {
        boolean at(int x, int z);

        Lava NONE = (x, z) -> false;
    }

    private LavaRules() {
    }

    /** Whether column ({@code x}, {@code z}) lies within {@code margin} of any of {@code boxes} (0: none does). */
    public static boolean near(int x, int z, List<BoundingBox> boxes, int margin) {
        if (margin <= 0) return false;
        for (BoundingBox b : boxes) {
            if (x >= b.minX() - margin && x <= b.maxX() + margin && z >= b.minZ() - margin && z <= b.maxZ() + margin) return true;
        }
        return false;
    }

    /** The score factor of a site whose footprint and margin has {@code lava} lava samples of {@code samples}. */
    public static double factor(int lava, int samples) {
        if (samples <= 0 || lava <= 0) return 1.0;
        return Math.max(0.0, 1.0 - PENALTY * lava / samples);
    }

    /** The larger of the x and z distances from column ({@code x}, {@code z}) to {@code box} (0 inside it). */
    public static int distance(int x, int z, BoundingBox box) {
        int dx = Math.max(0, Math.max(box.minX() - x, x - box.maxX()));
        int dz = Math.max(0, Math.max(box.minZ() - z, z - box.maxZ()));
        return Math.max(dx, dz);
    }
}
