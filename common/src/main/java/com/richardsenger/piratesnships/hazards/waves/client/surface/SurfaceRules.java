package com.richardsenger.piratesnships.hazards.waves.client.surface;

/**
 * The rules of the visible sea surface (WAV3, docs/design.md §5.4): which water columns carry it, where its still level
 * lies and how strongly the waves move it near the shore. Pure: no world access, so the client's cell cache
 * ({@link SeaSurfaceCells}), the mixin that hides vanilla's flat top ({@code mixin.MixinLiquidBlockRenderer}) and the
 * tests share exactly one rule.
 *
 * <h2>Sea cells</h2>
 * A column is a <b>sea cell</b> when the block at sea level − 1 holds still water (the water source, also a
 * waterlogged block) and the block above it is air: the foam's rule (WD1). Vanilla draws the flat top face of exactly
 * these blocks; the mixin skips it and the mesh draws the moving surface instead. Everything else (flowing water,
 * water under a lily pad or a block, lakes above or below sea level) keeps vanilla's water.
 *
 * <h2>Depth fade</h2>
 * The wave height is scaled by {@link #depthFade}: 0 where the sea is one block deep, rising linearly to 1 at
 * {@code surface_full_depth} blocks, so the surface lies flat at the beach and never cuts into the sand. A mesh vertex
 * takes the smallest fade of the four columns around its corner ({@link #cornerFade}) in every ring, so a vertex
 * touching land does not move.
 *
 * <h2>Obstacles (WAV8)</h2>
 * A lone block standing in the sea (a wreck's post, a pier pile, a mooring post, a lily pad, a buoy) is not land: WAV3
 * gave its column fade 0, so the four vertices round it stayed at the still level, a pile of water in every trough and a
 * hole in every crest (a funnel seen from below). Now a non-sea column whose 8-connected group of non-sea columns fits in
 * a square of {@link #obstacleSpan} ({@code 2 × obstacle_ring + 1}) blocks is an <b>obstacle column</b>
 * ({@link ObstacleRule}): it takes the fade of the deepest sea cell round its group, the mesh runs over it at the wave
 * height and the block's own geometry hides the surface inside it. The cell cache codes it as a negative depth
 * ({@code −} that sea depth), so {@link #cellFade} and {@link #cornerFade} treat it like the water round it. Land stays
 * land: a group that does not fit in the square (a beach, an island, a quay) or touches an unloaded column keeps fade 0
 * and the beach fades as before.
 *
 * <h2>Run-up (WAV8)</h2>
 * A land column within {@code shore_runup_blocks} of a sea cell ({@link #runupDistance}) whose ground top lies at most
 * {@code runup_rise} above the still level ({@link #isRunupGround}) carries the wash sheet that crests push up the
 * beach ({@link ShoreRules}).
 */
public final class SurfaceRules {

    /** Height of a still water source's surface inside its block (vanilla {@code FluidState#getOwnHeight}, 8/9). */
    public static final double STILL_HEIGHT = 8.0 / 9.0;
    /** Vanilla lowers a water top face by this so it does not z-fight the block above. */
    public static final double TOP_INSET = 0.001;
    /** Deepest water a column's depth is counted to [blocks] (the largest {@code surface_full_depth}). */
    public static final int MAX_DEPTH = 16;

    /** {@link Columns#depth} of a column whose chunk is not loaded. */
    public static final int UNKNOWN = -1;
    /** Largest {@code obstacle_ring}. */
    public static final int MAX_OBSTACLE_RING = 4;
    /** Largest {@code shore_runup_blocks}. */
    public static final int MAX_RUNUP_BLOCKS = 6;
    /** Lowest ground of a run-up column below the still level [blocks] (a slab, a dip in the sand). */
    public static final double RUNUP_LOWEST = -1.0;

    /** The columns round a point, as the neighbourhood rules see them. */
    @FunctionalInterface
    public interface Columns {
        /** Water depth of the column if it is a sea cell (&gt; 0), 0 if it is not, {@link #UNKNOWN} (&lt; 0) if not loaded. */
        int depth(int x, int z);
    }

    private SurfaceRules() {
    }

    /** Side of the largest square an obstacle's group of columns may fill: {@code 2 × ring + 1} (0 with the rule off). */
    public static int obstacleSpan(int ring) {
        int r = clampObstacleRing(ring);
        return r == 0 ? 0 : 2 * r + 1;
    }

    /** {@code obstacle_ring} clamped to 0..{@link #MAX_OBSTACLE_RING}. */
    public static int clampObstacleRing(int ring) {
        return Math.max(0, Math.min(MAX_OBSTACLE_RING, ring));
    }

    /** {@code shore_runup_blocks} clamped to 0..{@link #MAX_RUNUP_BLOCKS}. */
    public static int clampRunupBlocks(int blocks) {
        return Math.max(0, Math.min(MAX_RUNUP_BLOCKS, blocks));
    }

    /** Whether the column at (x, z) is an obstacle column (see the class comment; {@link ObstacleRule}). */
    public static boolean isObstacle(Columns columns, int x, int z, int ring) {
        return new ObstacleRule().find(columns, x, z, ring) > 0;
    }

    /**
     * Distance [blocks, Chebyshev] from the non-sea column at (x, z) to the nearest sea cell, 1..{@code maxBlocks}; 0
     * when the column is a sea cell, unknown, or no sea cell lies within {@code maxBlocks}.
     */
    public static int runupDistance(Columns columns, int x, int z, int maxBlocks) {
        if (columns.depth(x, z) != 0) {
            return 0;
        }
        int max = clampRunupBlocks(maxBlocks);
        for (int d = 1; d <= max; d++) {
            for (int i = -d; i <= d; i++) {
                if (columns.depth(x + i, z - d) > 0 || columns.depth(x + i, z + d) > 0
                        || columns.depth(x - d, z + i) > 0 || columns.depth(x + d, z + i) > 0) {
                    return d;
                }
            }
        }
        return 0;
    }

    /** Height of a ground top at world y {@code groundTop} above the still level of {@code seaLevel} [blocks]. */
    public static double groundRise(double groundTop, int seaLevel) {
        return groundTop - stillTop(seaLevel);
    }

    /** Whether ground {@code rise} blocks above the still level carries the wash sheet ({@code runup_rise}). */
    public static boolean isRunupGround(double rise, double runupRise) {
        return !Double.isNaN(rise) && rise >= RUNUP_LOWEST && rise <= runupRise;
    }

    /** Y of the block whose top the surface replaces: sea level − 1. */
    public static int surfaceBlockY(int seaLevel) {
        return seaLevel - 1;
    }

    /** World height of vanilla's flat still-water top at sea level [blocks]. */
    public static double stillTop(int seaLevel) {
        return surfaceBlockY(seaLevel) + STILL_HEIGHT - TOP_INSET;
    }

    /**
     * The sea-cell rule.
     *
     * @param blockY      y of the block
     * @param seaLevel    the level's sea level
     * @param stillWater  the block's fluid is the still water source (also in a waterlogged block)
     * @param airAbove    the block above is air
     */
    public static boolean isSeaCell(int blockY, int seaLevel, boolean stillWater, boolean airAbove) {
        return blockY == surfaceBlockY(seaLevel) && stillWater && airAbove;
    }

    /** {@code surface_full_depth} clamped to 2..{@link #MAX_DEPTH}. */
    public static int clampFullDepth(int fullDepth) {
        return Math.max(2, Math.min(MAX_DEPTH, fullDepth));
    }

    /**
     * Share of the wave height a column of {@code depth} water blocks (counted down from the surface block, the surface
     * block included) shows: 0 at one block or less, 1 from {@code fullDepth} on, linear between.
     */
    public static double depthFade(int depth, int fullDepth) {
        int full = clampFullDepth(fullDepth);
        if (depth <= 1) {
            return 0.0;
        }
        if (depth >= full) {
            return 1.0;
        }
        return (depth - 1) / (double) (full - 1);
    }

    /**
     * Fade of one column of {@code minDepth} water blocks, 0 when it is not a sea cell ({@code minDepth} 0). An obstacle
     * column (WAV8) comes as {@code −depth} of the deepest sea round it and takes that depth's fade.
     */
    public static double cellFade(int minDepth, int fullDepth) {
        return minDepth == 0 ? 0.0 : depthFade(Math.abs(minDepth), fullDepth);
    }

    /** Fade of a mesh vertex: the smallest fade of the (up to four) cells around it. */
    public static double vertexFade(double a, double b, double c, double d) {
        return Math.min(Math.min(a, b), Math.min(c, d));
    }

    /**
     * Fade of the block corner between four columns of the given depths (0: not a sea cell, negative: an obstacle
     * column, WAV8): the smallest of their fades, so an obstacle in deep water does not pin its corners. Every ring's vertex takes it (WAV5), so a coarse vertex lies exactly where a 1-block vertex at the same
     * point lies, and a corner touching land does not move.
     */
    public static double cornerFade(int d00, int d10, int d01, int d11, int fullDepth) {
        return vertexFade(cellFade(d00, fullDepth), cellFade(d10, fullDepth), cellFade(d01, fullDepth), cellFade(d11, fullDepth));
    }
}
