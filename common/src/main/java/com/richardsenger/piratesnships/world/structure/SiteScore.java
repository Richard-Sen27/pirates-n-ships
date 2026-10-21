package com.richardsenger.piratesnships.world.structure;

import net.minecraft.core.Direction;

import java.util.ArrayList;
import java.util.List;

/**
 * How well a point suits a port (STR10, design.md §10.1 "Port sites by pattern and terraforming"). Pure: the heights
 * come from a {@link PortStructure.Terrain} (the noise heightmap in world generation, a function in the tests).
 *
 * <p>For each of the four sides whose first water column lies within {@code maxDistanceFromWater} (the side
 * {@code ShoreFacing} would consider), with the last land column at most {@code maxShoreHeight} above the sea (else the
 * side scores 0: a cliff), four parts, each 0 to 1:
 * <ul>
 *     <li><b>sea</b>: the share of water columns on three parallel lines (the pier's axis and four blocks either side)
 *     from the shore out {@code seaRun} blocks (the pier, its extensions and the ship clearance);</li>
 *     <li><b>berth</b>: the share of the outer half of the centre line's columns with at least {@code berthDepth} rows
 *     of water (where the berths and the arriving ships lie);</li>
 *     <li><b>land</b>: the share of land in the footprint box behind the shore ({@code landDepth} inland,
 *     {@code halfWidth} either side), water at most {@code maxFillDepth} deep counting half (it can be reclaimed);</li>
 *     <li><b>flat</b>: {@code (1 - σ/8)·(1 - slope)} clamped, σ the standard deviation of the ground rows in the box and
 *     slope the mean height difference per block between neighbouring samples.</li>
 * </ul>
 * The side's score is {@code land · (0.45·sea + 0.2·berth + 0.35·flat) · (1 − 0.25·h/(maxShoreHeight+1))}, {@code h}
 * the shore's height above the sea (land multiplies, so an islet too small for the port scores low however good its
 * water is); the point's score is its best side's. Samples are taken on a lattice ({@link #LATTICE} blocks, the shore
 * walk on every second block) so neighbouring points share them ({@link SiteSearch#cached}).
 *
 * <p>WG8: a side whose water does not reach the open sea ({@link OpenSea}, asked after the open-run test about the point
 * {@code seaRun} blocks out from its shore, {@link #berthPoint}) scores nothing, like a cliff.
 */
public final class SiteScore {

    /** The spacing of the box and sea samples. */
    public static final int LATTICE = 4;
    /** The lateral offset of the two outer sea lines. */
    public static final int SEA_LINE_OFFSET = 4;

    /**
     * The site rules of one port kind (from its config and its structure's size). STR17: {@code openRun} the
     * {@code pier_sea_run} a side must face in natural water ({@link NaturalWater#openRun}; -1: no such rule), with the
     * berths' {@code depth} ({@link BerthBasins#depth()}) and {@code maxCut} ({@code max_basin_cut}).
     */
    public record Params(int maxDistanceFromWater, int maxShoreHeight, int seaRun, int berthDepth, int halfWidth, int landDepth,
                         int maxFillDepth, int openRun, int depth, int maxCut) {

        /** Without the natural-water rule (STR10's rules). */
        public Params(int maxDistanceFromWater, int maxShoreHeight, int seaRun, int berthDepth, int halfWidth, int landDepth,
                      int maxFillDepth) {
            this(maxDistanceFromWater, maxShoreHeight, seaRun, berthDepth, halfWidth, landDepth, maxFillDepth, -1, 0, 0);
        }
    }

    /**
     * WG8: whether the water at block ({@code x}, {@code z}) connects to the open sea ({@link PortSeaReach} in the game,
     * a function in the tests). Implementations cache their answers: neighbouring candidates ask about the same water.
     */
    @FunctionalInterface
    public interface OpenSea {
        boolean reaches(int x, int z);

        /** No rule: every water reaches the sea (the check off, or a generator without noise). */
        OpenSea ANY = (x, z) -> true;
    }

    /** WG8: where a side's water is checked: {@code seaRun} blocks out from its shore's last land column. */
    static int[] berthPoint(int ex, int ez, Direction sea, int seaRun) {
        return new int[]{ex + sea.getStepX() * seaRun, ez + sea.getStepZ() * seaRun};
    }

    /** The scored parts of one side (for the candidate's record). */
    record Side(Direction sea, double score, double seaRun, double berth, double land, double flat) {
    }

    private SiteScore() {
    }

    /** The score of the point ({@code x}, {@code z}); {@code dx}, {@code dz}: its offset from the chunk's middle. */
    public static SiteCandidate score(PortStructure.Terrain terrain, int seaSurface, int x, int z, int dx, int dz, Params p) {
        return score(terrain, seaSurface, x, z, dx, dz, p, LavaRules.Lava.NONE, 0, OpenSea.ANY);
    }

    /** As {@link #score(PortStructure.Terrain, int, int, int, int, int, Params)} with WG8's sea check alone. */
    public static SiteCandidate score(PortStructure.Terrain terrain, int seaSurface, int x, int z, int dx, int dz, Params p,
                                      OpenSea openSea) {
        return score(terrain, seaSurface, x, z, dx, dz, p, LavaRules.Lava.NONE, 0, openSea);
    }

    /** As {@link #score(PortStructure.Terrain, int, int, int, int, int, Params)} with STR20's lava factor alone. */
    public static SiteCandidate score(PortStructure.Terrain terrain, int seaSurface, int x, int z, int dx, int dz, Params p,
                                      LavaRules.Lava lava, int lavaMargin) {
        return score(terrain, seaSurface, x, z, dx, dz, p, lava, lavaMargin, OpenSea.ANY);
    }

    /**
     * As {@link #score(PortStructure.Terrain, int, int, int, int, int, Params)}; STR20: each side's score multiplied by
     * {@link LavaRules#factor} of the {@code lava} samples over its footprint box grown by {@code lavaMargin}; WG8: a side
     * whose water fails {@code openSea} scores 0.
     */
    public static SiteCandidate score(PortStructure.Terrain terrain, int seaSurface, int x, int z, int dx, int dz, Params p,
                                      LavaRules.Lava lava, int lavaMargin, OpenSea openSea) {
        if (water(terrain, seaSurface, x, z)) return SiteCandidate.none(x, z, dx, dz);
        Side best = null;
        for (Direction d : List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST)) {
            Side side = side(terrain, seaSurface, x, z, d, p, lava, lavaMargin, openSea);
            if (side != null && (best == null || side.score() > best.score())) best = side;
        }
        if (best == null) return SiteCandidate.none(x, z, dx, dz);
        return new SiteCandidate(x, z, dx, dz, best.score(), best.sea(), best.seaRun(), best.berth(), best.land(), best.flat());
    }

    /** One side's score, or null when its shore is too far (no water within {@code maxDistanceFromWater}). */
    static Side side(PortStructure.Terrain terrain, int seaSurface, int x, int z, Direction d, Params p) {
        return side(terrain, seaSurface, x, z, d, p, LavaRules.Lava.NONE, 0, OpenSea.ANY);
    }

    /** As {@link #side(PortStructure.Terrain, int, int, int, Direction, Params)} with WG8's sea check alone. */
    static Side side(PortStructure.Terrain terrain, int seaSurface, int x, int z, Direction d, Params p, OpenSea openSea) {
        return side(terrain, seaSurface, x, z, d, p, LavaRules.Lava.NONE, 0, openSea);
    }

    /** As {@link #side(PortStructure.Terrain, int, int, int, Direction, Params)} with STR20's lava factor alone. */
    static Side side(PortStructure.Terrain terrain, int seaSurface, int x, int z, Direction d, Params p, LavaRules.Lava lava,
                     int lavaMargin) {
        return side(terrain, seaSurface, x, z, d, p, lava, lavaMargin, OpenSea.ANY);
    }

    /** As {@link #side(PortStructure.Terrain, int, int, int, Direction, Params)} with STR20's lava factor and WG8's sea check. */
    static Side side(PortStructure.Terrain terrain, int seaSurface, int x, int z, Direction d, Params p, LavaRules.Lava lava,
                     int lavaMargin, OpenSea openSea) {
        int sx = d.getStepX();
        int sz = d.getStepZ();
        int first = -1;
        for (int i = 1; i <= p.maxDistanceFromWater(); i++) {
            if (water(terrain, seaSurface, snap(x + sx * i, 2), snap(z + sz * i, 2))) {
                first = i;
                break;
            }
        }
        if (first < 0) return null;
        int ex = x + sx * (first - 1);
        int ez = z + sz * (first - 1);
        int h = terrain.firstFree(ex, ez) - 1 - seaSurface;
        if (h > p.maxShoreHeight()) return new Side(d, 0.0, 0, 0, 0, 0);
        // STR17: a side whose dock head would not face open natural water scores nothing (no harbour dug into a shelf)
        if (p.openRun() >= 0 && !NaturalWater.openRun(terrain, seaSurface, ex, ez, d, p.openRun(), p.depth(), p.maxCut())) {
            return new Side(d, 0.0, 0, 0, 0, 0);
        }
        // WG8: and that water connects to the open sea (a lake, or a bay behind a sandbar, scores nothing)
        int[] dockWater = berthPoint(ex, ez, d, p.seaRun());
        if (!openSea.reaches(dockWater[0], dockWater[1])) return new Side(d, 0.0, 0, 0, 0, 0);
        // lateral axis
        int lx = -sz;
        int lz = sx;
        int seaSamples = 0;
        int seaWater = 0;
        int berthSamples = 0;
        int berthDeep = 0;
        for (int k = 1; k <= p.seaRun(); k += 2) {
            for (int off = -SEA_LINE_OFFSET; off <= SEA_LINE_OFFSET; off += SEA_LINE_OFFSET) {
                int cx = snap(ex + sx * k + lx * off, 2);
                int cz = snap(ez + sz * k + lz * off, 2);
                int free = terrain.firstFree(cx, cz);
                seaSamples++;
                if (free <= seaSurface) seaWater++;
                if (off == 0 && k * 2 >= p.seaRun()) {
                    berthSamples++;
                    if (seaSurface - free + 1 >= p.berthDepth()) berthDeep++;
                }
            }
        }
        double sea = seaSamples == 0 ? 0 : (double) seaWater / seaSamples;
        double berth = berthSamples == 0 ? 1 : (double) berthDeep / berthSamples;
        // the footprint box behind the shore
        int rows = p.landDepth() / LATTICE + 1;
        int cols = 2 * (p.halfWidth() / LATTICE) + 1;
        int[][] height = new int[rows][cols];
        boolean[][] dry = new boolean[rows][cols];
        double landSum = 0;
        int n = 0;
        List<Integer> heights = new ArrayList<>();
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                int k = r * LATTICE;
                int off = (c - cols / 2) * LATTICE;
                int cx = snap(ex - sx * k + lx * off, LATTICE);
                int cz = snap(ez - sz * k + lz * off, LATTICE);
                int free = terrain.firstFree(cx, cz);
                n++;
                if (free > seaSurface) {
                    landSum += 1;
                    height[r][c] = free - 1;
                    dry[r][c] = true;
                } else if (seaSurface - free + 1 <= p.maxFillDepth()) {
                    landSum += 0.5;
                    height[r][c] = seaSurface;
                    dry[r][c] = true;
                }
                if (dry[r][c]) heights.add(height[r][c]);
            }
        }
        double land = n == 0 ? 0 : landSum / n;
        double flat = flatness(height, dry, heights);
        double shore = 1.0 - 0.25 * Math.max(0, h) / (p.maxShoreHeight() + 1.0);
        double score = land * (0.45 * sea + 0.2 * berth + 0.35 * flat) * shore * lavaFactor(lava, lavaMargin, ex, ez, sx, sz, p);
        return new Side(d, clamp01(score), sea, berth, land, flat);
    }

    /**
     * STR20: {@link LavaRules#factor} over the footprint box behind the shore ({@code landDepth} inland, {@code halfWidth}
     * either side) grown by {@code margin} every way, sampled on the {@link #LATTICE}; 1 without lava or margin.
     */
    static double lavaFactor(LavaRules.Lava lava, int margin, int ex, int ez, int sx, int sz, Params p) {
        if (margin <= 0 || lava == LavaRules.Lava.NONE) return 1.0;
        int lx = -sz;
        int lz = sx;
        int samples = 0;
        int hot = 0;
        for (int k = -margin; k <= p.landDepth() + margin; k += LATTICE) {
            for (int off = -p.halfWidth() - margin; off <= p.halfWidth() + margin; off += LATTICE) {
                samples++;
                if (lava.at(ex - sx * k + lx * off, ez - sz * k + lz * off)) hot++;
            }
        }
        return LavaRules.factor(hot, samples);
    }

    /** {@code (1 - σ/8)·(1 - slope)}, clamped to 0..1; 0 without land. */
    static double flatness(int[][] height, boolean[][] dry, List<Integer> heights) {
        if (heights.isEmpty()) return 0;
        double mean = 0;
        for (int v : heights) mean += v;
        mean /= heights.size();
        double var = 0;
        for (int v : heights) var += (v - mean) * (v - mean);
        double sigma = Math.sqrt(var / heights.size());
        double slopeSum = 0;
        int pairs = 0;
        for (int r = 0; r < height.length; r++) {
            for (int c = 0; c < height[r].length; c++) {
                if (!dry[r][c]) continue;
                if (r + 1 < height.length && dry[r + 1][c]) {
                    slopeSum += Math.abs(height[r + 1][c] - height[r][c]);
                    pairs++;
                }
                if (c + 1 < height[r].length && dry[r][c + 1]) {
                    slopeSum += Math.abs(height[r][c + 1] - height[r][c]);
                    pairs++;
                }
            }
        }
        double slope = pairs == 0 ? 0 : slopeSum / pairs / LATTICE;
        return clamp01(1 - sigma / 8.0) * clamp01(1 - slope);
    }

    /** STR15: how far the shoreline may stray toward or away from the sea and still count as straight. */
    public static final int SHORE_JOG = 3;

    /**
     * STR15 (the harbour front, {@code world.village.HarbourTier}): the blocks of shore running straight past the last land
     * column ({@code ex}, {@code ez}) of a side facing {@code sea}: from it along the shore both ways, every second block,
     * up to {@code reach} each way, while the shoreline (a land column with water next to it toward the sea) lies within
     * {@link #SHORE_JOG} blocks of the line through ({@code ex}, {@code ez}). Pure.
     */
    public static int shoreRun(PortStructure.Terrain terrain, int seaSurface, int ex, int ez, Direction sea, int reach) {
        int lx = -sea.getStepZ();
        int lz = sea.getStepX();
        int run = 1;
        for (int dir = -1; dir <= 1; dir += 2) {
            for (int k = 2; k <= reach; k += 2) {
                if (!shoreline(terrain, seaSurface, ex + lx * dir * k, ez + lz * dir * k, sea)) break;
                run += 2;
            }
        }
        return run;
    }

    /** Whether the shoreline crosses the line through ({@code x}, {@code z}) toward {@code sea} within {@link #SHORE_JOG}. */
    static boolean shoreline(PortStructure.Terrain terrain, int seaSurface, int x, int z, Direction sea) {
        int sx = sea.getStepX();
        int sz = sea.getStepZ();
        for (int j = -SHORE_JOG; j <= SHORE_JOG; j++) {
            boolean land = !water(terrain, seaSurface, x + sx * j, z + sz * j);
            boolean wet = water(terrain, seaSurface, x + sx * (j + 1), z + sz * (j + 1));
            if (land && wet) return true;
        }
        return false;
    }

    static boolean water(PortStructure.Terrain terrain, int seaSurface, int x, int z) {
        return terrain.firstFree(x, z) <= seaSurface;
    }

    static int snap(int v, int s) {
        return Math.floorDiv(v, s) * s;
    }

    static double clamp01(double v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }
}
