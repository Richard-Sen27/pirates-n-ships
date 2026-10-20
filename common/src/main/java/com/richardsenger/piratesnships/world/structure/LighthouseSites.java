package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.world.port.ShipSpot;

import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;

/**
 * Where a village's lighthouse stands (STR12c, design.md §10.1 "Where the lighthouse stands"; the human, 2026-10-19:
 * "i don't want it to be LITERALLY on the same spot on every village. having it somewhere else on a stone shore also
 * sounds quite interesting"). Pure: the rolls, the headland's choice and the clearance rules, read from functions and
 * rectangles passed in; {@link LighthousePlanner} builds the pieces.
 *
 * <ul>
 *     <li>{@link Placement}: by the quay (STR12a's spot on the dock head's shore connector), at the end of a shore path
 *     along the waterline, on the tip of a stone mole, or on a headland. Rolled per village from its seed with the
 *     weights {@code world.structures.seafarer_village.lighthouse.*_weight} ({@link #roll}).</li>
 *     <li>{@link Design}: the timber beacon or the round stone tower; the stone one at {@code stone_weight} in a hundred,
 *     at {@code stone_cold_weight} on a cold shore, a mole or a headland ({@link #design}).</li>
 *     <li>{@link #headland}: the highest natural shore column near the dock head with a 7×7 pad of land.</li>
 *     <li>{@link #clear}: a mole (or any footprint) keeps off the berth basins, the ship spot and the pier's run.</li>
 *     <li>{@link #turn}: which way a shore path goes on (straight, toward the sea, away from it) to follow the coast.</li>
 * </ul>
 */
public final class LighthouseSites {

    /** The lighthouse's four placements. */
    public enum Placement {
        QUAY, SHORE, MOLE, HEADLAND;

        /** The name in the plan's log line and the config keys ({@code quay}, {@code shore}, ...). */
        public String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** The lighthouse's two designs and their templates. */
    public enum Design {
        TIMBER(ShoreBuildings.LIGHTHOUSE), STONE(ShoreBuildings.LIGHTHOUSE_STONE);

        private final String template;

        Design(String template) {
            this.template = template;
        }

        public String template() {
            return template;
        }
    }

    /** The rolls' weights ({@code world.structures.seafarer_village.lighthouse.*}); a negative weight counts as 0. */
    public record Weights(int quay, int shore, int mole, int headland, int stone, int stoneCold) {

        int of(Placement p) {
            return Math.max(0, switch (p) {
                case QUAY -> quay;
                case SHORE -> shore;
                case MOLE -> mole;
                case HEADLAND -> headland;
            });
        }
    }

    /** The defaults: by the quay 2, the shore path 3, the mole 2, the headland 3; the stone tower 30 and 75 in 100. */
    public static final Weights DEFAULTS = new Weights(2, 3, 2, 3, 30, 75);

    /** The lighthouse's footprint (both designs are 7×7) and the half of it either side of its centre. */
    public static final int TOWER = 7;
    public static final int HALF = TOWER / 2;
    /** The most shore path pieces between the dock head and the tower (or the mole). */
    public static final int MAX_PATHS = 3;
    /** How far from a headland's column the sea may lie for it to count as a shore column. */
    public static final int SHORE_REACH = 10;
    /** The most a headland pad's corner may lie below its column (the pad fills the rest). */
    public static final int HEADLAND_MAX_DROP = 4;
    /** How far beyond the side of a shore path the sea is looked for, to follow the coast. */
    public static final int COAST_REACH = 3;

    private static final long PLACEMENT_SALT = 0x11647A0E5L;
    private static final long DESIGN_SALT = 0x570E7011L;
    private static final long PATHS_SALT = 0x5A7B5L;

    private LighthouseSites() {
    }

    /** The seed of a village's lighthouse rolls: the world seed and the chunk of the village's start. */
    public static long seed(long worldSeed, int chunkX, int chunkZ) {
        long h = worldSeed ^ (chunkX * 0x9E3779B97F4A7C15L) ^ (chunkZ * 0xC2B2AE3D27D4EB4FL);
        return new SplittableRandom(h).nextLong();
    }

    /** The placement rolled by {@code weights}; all weights 0: by the quay. */
    public static Placement roll(long seed, Weights weights) {
        int total = 0;
        for (Placement p : Placement.values()) total += weights.of(p);
        if (total <= 0) return Placement.QUAY;
        int r = new SplittableRandom(seed ^ PLACEMENT_SALT).nextInt(total);
        for (Placement p : Placement.values()) {
            r -= weights.of(p);
            if (r < 0) return p;
        }
        return Placement.QUAY;
    }

    /**
     * The design: the stone tower at {@code stoneCold} in a hundred on a cold shore, a mole or a headland, else at
     * {@code stone} in a hundred.
     */
    public static Design design(long seed, Placement placement, boolean cold, Weights weights) {
        boolean favoured = cold || placement == Placement.MOLE || placement == Placement.HEADLAND;
        int chance = Math.max(0, Math.min(100, favoured ? weights.stoneCold() : weights.stone()));
        return new SplittableRandom(seed ^ DESIGN_SALT).nextInt(100) < chance ? Design.STONE : Design.TIMBER;
    }

    /** How many shore path pieces lead to the tower (1 to {@link #MAX_PATHS}). */
    public static int paths(long seed) {
        return 1 + new SplittableRandom(seed ^ PATHS_SALT).nextInt(MAX_PATHS);
    }

    /** The first free height of a column (water there iff it is at most the sea surface), as the plan reads it. */
    @FunctionalInterface
    public interface Heights {
        int firstFree(int x, int z);
    }

    /** Whether a 7×7 tower centred on a column may stand there (no piece, basin or window in the way). */
    @FunctionalInterface
    public interface Allowed {
        boolean test(int centreX, int centreZ);
    }

    /** A headland: the tower's centre column and its ground row (the pad's foundation row). */
    public record Headland(int x, int z, int ground) {
    }

    /**
     * The headland for the tower: of the columns within {@code search} blocks (Chebyshev, on a lattice of {@code step})
     * of ({@code ox}, {@code oz}) whose ground stands at least {@code minRise} above the sea surface {@code sea}, whose
     * 7×7 pad has land on all four corners no more than {@link #HEADLAND_MAX_DROP} below it, which has the sea within
     * {@link #SHORE_REACH} blocks (a shore column) and where the tower is {@code allowed}, the highest (the nearest to
     * the origin on a tie, then the first in x, z order).
     */
    public static Optional<Headland> headland(Heights heights, int sea, int ox, int oz, int search, int step, int minRise,
                                              Allowed allowed) {
        Headland best = null;
        long bestDistance = Long.MAX_VALUE;
        int s = Math.max(1, step);
        for (int dx = -search; dx <= search; dx += s) {
            for (int dz = -search; dz <= search; dz += s) {
                int x = ox + dx, z = oz + dz;
                int ground = heights.firstFree(x, z) - 1;
                if (ground - sea < minRise) continue;
                if (best != null && ground < best.ground()) continue;
                long distance = (long) dx * dx + (long) dz * dz;
                if (best != null && ground == best.ground() && distance >= bestDistance) continue;
                if (!padOnLand(heights, sea, x, z, ground) || !nearSea(heights, sea, x, z, s) || !allowed.test(x, z)) continue;
                best = new Headland(x, z, ground);
                bestDistance = distance;
            }
        }
        return Optional.ofNullable(best);
    }

    /** Whether the four corners of the 7×7 pad round ({@code x}, {@code z}) are land at most {@link #HEADLAND_MAX_DROP} below {@code ground}. */
    static boolean padOnLand(Heights heights, int sea, int x, int z, int ground) {
        for (int cx : new int[] {x - HALF, x + HALF}) {
            for (int cz : new int[] {z - HALF, z + HALF}) {
                int free = heights.firstFree(cx, cz);
                if (free <= sea) return false;
                if (ground - (free - 1) > HEADLAND_MAX_DROP) return false;
            }
        }
        return true;
    }

    /** Whether some column within {@link #SHORE_REACH} of ({@code x}, {@code z}) (on the lattice) is water. */
    static boolean nearSea(Heights heights, int sea, int x, int z, int step) {
        for (int dx = -SHORE_REACH; dx <= SHORE_REACH; dx += step) {
            for (int dz = -SHORE_REACH; dz <= SHORE_REACH; dz += step) {
                if (heights.firstFree(x + dx, z + dz) <= sea) return true;
            }
        }
        return false;
    }

    /**
     * Whether the water columns of the footprint {@code minX..maxX, minZ..maxZ} keep off every {@code keepOut}
     * rectangle (the berth basins, the ship spot in front of the pier, the pier's run). Land columns may lie inside one
     * (a basin's rectangle reaches back over the quay; only its water is carved). {@code water}: whether a column is
     * sea.
     */
    public static boolean clear(int minX, int minZ, int maxX, int maxZ, List<ShipSpot.Rect> keepOut, LandFilter.Water water) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!water.at(x, z)) continue;
                for (ShipSpot.Rect r : keepOut) {
                    if (r.contains(x, z)) return false;
                }
            }
        }
        return true;
    }

    /** Whether no column of the footprint is water. */
    public static boolean onLand(int minX, int minZ, int maxX, int maxZ, LandFilter.Water water) {
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (water.at(x, z)) return false;
            }
        }
        return true;
    }

    /** How many columns of the footprint are water. */
    public static int waterColumns(int minX, int minZ, int maxX, int maxZ, LandFilter.Water water) {
        int n = 0;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (water.at(x, z)) n++;
            }
        }
        return n;
    }

    /**
     * Whether the sea lies within {@link #COAST_REACH} blocks beyond the side {@code (sx, sz)} (a unit step) of the
     * footprint: the strip of that width along the footprint's face on that side holds a water column.
     */
    public static boolean coastal(int minX, int minZ, int maxX, int maxZ, int sx, int sz, LandFilter.Water water) {
        for (int d = 1; d <= COAST_REACH; d++) {
            if (sx != 0) {
                int x = sx > 0 ? maxX + d : minX - d;
                for (int z = minZ; z <= maxZ; z++) if (water.at(x, z)) return true;
            } else {
                int z = sz > 0 ? maxZ + d : minZ - d;
                for (int x = minX; x <= maxX; x++) if (water.at(x, z)) return true;
            }
        }
        return false;
    }

    /** The way a shore path goes on: straight, a bend toward the sea, a bend away from it, or nowhere. */
    public enum Turn { STRAIGHT, SEAWARD, LANDWARD, NONE }

    /**
     * The next shore path piece from the three candidates' fits: {@code onLand} (its footprint holds no water and no
     * piece) and {@code coastal} (the sea lies just beyond its sea side). The coast is followed: straight while the
     * straight stays on land by the sea, toward the sea when the coast falls back (the straight runs on land away from
     * the water), away from it when the sea comes in across the way; a straight on land when no piece keeps to the
     * coast, and none when no piece fits.
     */
    public static Turn turn(boolean straightOnLand, boolean straightCoastal, boolean seawardOnLand, boolean seawardCoastal,
                            boolean landwardOnLand, boolean landwardCoastal) {
        if (straightOnLand && straightCoastal) return Turn.STRAIGHT;
        if (straightOnLand && seawardOnLand && seawardCoastal) return Turn.SEAWARD;
        if (!straightOnLand && landwardOnLand && landwardCoastal) return Turn.LANDWARD;
        if (straightOnLand) return Turn.STRAIGHT;
        if (landwardOnLand) return Turn.LANDWARD;
        return Turn.NONE;
    }
}
