package com.richardsenger.piratesnships.world.structure;

import net.minecraft.core.Direction;

/**
 * Piers only in natural water (STR17, design.md §10.1 "Ground that matches the biome, piers only in natural water").
 * Pure: the sea as the noise made it ({@link PortStructure.Terrain}, before any carve) in, yes or no out.
 *
 * <p><b>The rule.</b> A column of the natural sea counts for a harbour ({@link #holds}) when its surface row is water and
 * its floor lies at most {@code maxCut} ({@code max_basin_cut}) rows above the floor the berths need
 * ({@link BerthBasins#depth()}): the carve then only deepens water that is already there. The dock head faces open water
 * ({@link #openRun}) when, on the line from its shore's last land column out {@code run} blocks ({@code pier_sea_run}: the
 * pier and a ship), every sample is water at the surface and every sample of the outer half (the pier's head with its
 * berths and the ship spot) {@link #holds}. The inner half only needs water: a natural beach always shelves, and the piles
 * of the pier's root stand in the shallows.
 *
 * <p>Samples are taken every second block on the 2-block lattice {@link SiteScore} uses, so a search reads the same
 * columns it already read for its scores.
 */
public final class NaturalWater {

    private NaturalWater() {
    }

    /** The rows of water over a column's floor (0 when its first free row lies above the sea surface). */
    public static int waterRows(int firstFree, int seaSurface) {
        return Math.max(0, seaSurface - firstFree + 1);
    }

    /**
     * Whether a natural column counts: water at the surface and at least {@code depth + 1 - maxCut} rows of it ({@code depth}:
     * the rows below the surface that must be water at a berth).
     */
    public static boolean holds(int firstFree, int seaSurface, int depth, int maxCut) {
        int rows = waterRows(firstFree, seaSurface);
        return rows > 0 && rows >= depth + 1 - maxCut;
    }

    /**
     * Whether the sea run from the last land column ({@code ex}, {@code ez}) toward {@code sea} is open water (see the class
     * comment); {@code run} 0: always.
     */
    public static boolean openRun(PortStructure.Terrain terrain, int seaSurface, int ex, int ez, Direction sea, int run, int depth, int maxCut) {
        int sx = sea.getStepX();
        int sz = sea.getStepZ();
        for (int k = 1; k <= run; k += 2) {
            int cx = SiteScore.snap(ex + sx * k, 2);
            int cz = SiteScore.snap(ez + sz * k, 2);
            // a sample the lattice puts back on (or behind) the shore's last land column is not out at sea
            if ((cx - ex) * sx + (cz - ez) * sz <= 0) continue;
            int free = terrain.firstFree(cx, cz);
            if (free > seaSurface) return false;
            if (k * 2 >= run && !holds(free, seaSurface, depth, maxCut)) return false;
        }
        return true;
    }
}
