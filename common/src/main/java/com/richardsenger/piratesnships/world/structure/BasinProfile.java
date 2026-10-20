package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.world.port.ShipSpot;

import java.util.List;

/**
 * The shape of a port's harbour basin (STR16, design.md §10.1 "Natural berth basins"; the human, 2026-10-19: "somewhere
 * it just removed the floor and made it flat"). Pure: no world access.
 *
 * <p>Before STR16 the berths' basins and the fronts in front of the pier ({@link BerthBasins}) were dug to one flat
 * depth with vertical sides. Now every column gets a <b>bottom</b>: the lowest row that must be water, or
 * {@link #NONE} when the column is left alone.
 *
 * <ul>
 *     <li><b>The bowl</b> ({@link #coreBottom}): inside a <i>core</i> (a berth's basin, the ship spot in front of the
 *     pier) the bottom is {@code surface - depth}; outside, at {@code d} blocks from the nearest core ({@link #distance},
 *     the Euclidean distance rounded up), it rises {@code step} rows a block, up to {@code slope} blocks out; beyond, or
 *     where it would reach above the surface, {@link #NONE}.</li>
 *     <li><b>The shore</b> ({@link #shoreBottom}): at {@code e} blocks from the nearest shore column (ground at the
 *     surface: the beach, a pad, the dock head, a shore building) the bottom is at most {@code step · e - 1} rows under
 *     the surface, so the beach and every pad's seaward face slope into the basin at the same rate instead of standing
 *     as a wall over a pit. It wins over the bowl. {@code BerthBasins} counts only the natural beach as shore inside a
 *     berth's own basin, so a berth beside a pad keeps its full depth, and none in a front.</li>
 *     <li><b>Untouched</b> ({@link #carves}): a column whose natural floor already lies below its bottom keeps it;
 *     outside the berths' own basins a column that would lose more than {@code maxCut} rows of ground is a bank or a
 *     reef and stays too ({@code world.structures.terraform.max_basin_cut}).</li>
 * </ul>
 *
 * Both distances change by at most one between neighbouring columns, so two neighbouring bottoms never differ by more
 * than {@code step} rows. {@code slope} 0 gives the old straight-sided basin: full depth in the cores, no shore rule.
 */
public final class BasinProfile {

    /** No bottom: the column is not carved. */
    public static final int NONE = Integer.MAX_VALUE;
    /** No distance: no core or shore column in reach. */
    public static final int FAR = Integer.MAX_VALUE;

    private BasinProfile() {
    }

    /**
     * The rules: {@code depth} rows of water under the surface in a core ({@code BerthBasins.depth()}), the bowl's reach
     * {@code slope} ({@code world.ports.basin_slope}) and rise {@code step} rows a block ({@code basin_step}), and
     * {@code maxCut} ({@code max_basin_cut}).
     */
    public record Rules(int depth, int slope, int step, int maxCut) {

        public Rules {
            if (depth < 0 || slope < 0 || step < 1 || maxCut < 0) throw new IllegalArgumentException("bad basin rules");
        }

        /** Whether the bowl and the shore rule apply (else the old straight-sided basin). */
        public boolean shaped() {
            return slope > 0;
        }
    }

    /** The Euclidean distance from column {@code (x, z)} to the nearest of {@code rects}, rounded up; 0 inside one. */
    public static int distance(int x, int z, List<ShipSpot.Rect> rects) {
        long best = Long.MAX_VALUE;
        for (ShipSpot.Rect r : rects) {
            long dx = x < r.minX() ? r.minX() - x : x > r.maxX() ? x - r.maxX() : 0;
            long dz = z < r.minZ() ? r.minZ() - z : z > r.maxZ() ? z - r.maxZ() : 0;
            best = Math.min(best, dx * dx + dz * dz);
        }
        return best == Long.MAX_VALUE ? FAR : ceilSqrt(best);
    }

    /** The Euclidean distance {@code sqrt(dx² + dz²)} rounded up. */
    public static int distance(int dx, int dz) {
        return ceilSqrt((long) dx * dx + (long) dz * dz);
    }

    private static int ceilSqrt(long v) {
        int r = (int) Math.sqrt((double) v);
        while ((long) r * r < v) r++;
        while (r > 0 && (long) (r - 1) * (r - 1) >= v) r--;
        return r;
    }

    /** The bowl's bottom {@code d} blocks from the nearest core, or {@link #NONE}. */
    public static int coreBottom(int surface, int d, Rules rules) {
        if (d == FAR) return NONE;
        if (d == 0) return surface - rules.depth();
        if (!rules.shaped() || d > rules.slope()) return NONE;
        long b = (long) surface - rules.depth() + (long) rules.step() * d;
        return b > surface ? NONE : (int) b;
    }

    /**
     * The highest a bottom may lie {@code e} blocks from the nearest shore column: {@code surface + 1 - step · e} (one
     * row of water beside the shore with step 1); {@link Integer#MIN_VALUE} (no limit) when unshaped or no shore is near.
     */
    public static int shoreBottom(int surface, int e, Rules rules) {
        if (!rules.shaped() || e == FAR) return Integer.MIN_VALUE;
        long b = (long) surface + 1 - (long) rules.step() * e;
        return (int) Math.max(Integer.MIN_VALUE + 1L, b);
    }

    /** A column's bottom: the bowl's, raised to the shore's limit; {@link #NONE} when it would leave no water to carve. */
    public static int bottom(int surface, int dCore, int eShore, Rules rules) {
        int core = coreBottom(surface, dCore, rules);
        if (core == NONE) return NONE;
        int b = Math.max(core, shoreBottom(surface, eShore, rules));
        return b > surface ? NONE : b;
    }

    /**
     * Whether a column is carved: it has a bottom, its natural top ground row {@code naturalTop} is at or above it, and
     * (outside a berth's own basin, {@code inBerth} false) it loses at most {@code maxCut} rows.
     */
    public static boolean carves(int naturalTop, int bottom, boolean inBerth, Rules rules) {
        if (bottom == NONE || naturalTop < bottom) return false;
        return inBerth || naturalTop - bottom + 1 <= rules.maxCut();
    }

    /** The new floor row of a column: one under its bottom when carved, else its natural top. */
    public static int floor(int naturalTop, int bottom, boolean inBerth, Rules rules) {
        return carves(naturalTop, bottom, inBerth, rules) ? bottom - 1 : naturalTop;
    }

    /**
     * The distances to the nearest {@code true} cell of {@code sources} (indexed {@code [x][z]}), rounded up, searched up
     * to {@code reach} blocks; {@link #FAR} beyond.
     */
    public static int[][] distanceField(boolean[][] sources, int reach) {
        int w = sources.length;
        int h = w == 0 ? 0 : sources[0].length;
        int[][] out = new int[w][h];
        for (int x = 0; x < w; x++) {
            for (int z = 0; z < h; z++) {
                int best = FAR;
                for (int dx = -reach; dx <= reach; dx++) {
                    int sx = x + dx;
                    if (sx < 0 || sx >= w) continue;
                    for (int dz = -reach; dz <= reach; dz++) {
                        int sz = z + dz;
                        if (sz < 0 || sz >= h || !sources[sx][sz]) continue;
                        int d = distance(dx, dz);
                        if (d <= reach && d < best) best = d;
                    }
                }
                out[x][z] = best;
            }
        }
        return out;
    }
}
