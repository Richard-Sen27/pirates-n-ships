package com.richardsenger.piratesnships.worldsim.lane;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;

/**
 * A {@link SeaGrid} read from the terrain's height (LANE2, design.md §13 "Height-aware lanes", pure: no world access):
 * a cell is classified by the {@link DepthProbe} at five points, its centre and its four corners (the grid's corner
 * points, shared with the neighbouring cells), whatever the biome map says.
 *
 * <ul>
 *   <li>{@link Rule#ALL} (the fine lane cells): sea only when all five points are deep, so a dry sandbar or a reef
 *       anywhere at a cell's corner makes it land and a lane never runs over a column above the sea.</li>
 *   <li>{@link Rule#ANY} (the coarse connectivity cells): sea when any of the five points is deep, so a strait narrower
 *       than a coarse cell still connects; the coarse pass only decides connectivity and gives the fine search a
 *       corridor, the fine cells decide the lane.</li>
 * </ul>
 *
 * There are no shore cells: the coast is land or water by its depth. Cell answers are cached (bounded like the probe's).
 */
public final class TerrainSeaGrid implements SeaGrid {

    public enum Rule { ALL, ANY, CENTRE }

    private static final byte LAND = 0, SEA = 1;

    private final int cellBlocks;
    private final DepthProbe probe;
    private final Rule rule;
    private final int maxEntries;
    private final Long2ByteOpenHashMap cache = new Long2ByteOpenHashMap();

    public TerrainSeaGrid(int cellBlocks, DepthProbe probe, Rule rule, int maxEntries) {
        if (cellBlocks < 2) throw new IllegalArgumentException("cellBlocks < 2");
        this.cellBlocks = cellBlocks;
        this.probe = probe;
        this.rule = rule;
        this.maxEntries = Math.max(1, maxEntries);
        cache.defaultReturnValue((byte) -1);
    }

    @Override
    public int cellBlocks() {
        return cellBlocks;
    }

    public DepthProbe probe() {
        return probe;
    }

    public Rule rule() {
        return rule;
    }

    @Override
    public boolean isSea(int cx, int cz) {
        long key = ((long) cx << 32) | (cz & 0xFFFFFFFFL);
        byte k = cache.get(key);
        if (k >= 0) return k == SEA;
        boolean sea = classify(cx, cz);
        if (cache.size() >= maxEntries) cache.clear();
        cache.put(key, sea ? SEA : LAND);
        return sea;
    }

    private boolean classify(int cx, int cz) {
        int x0 = cx * cellBlocks, z0 = cz * cellBlocks;
        int x1 = x0 + cellBlocks, z1 = z0 + cellBlocks;
        int mx = centreOf(cx), mz = centreOf(cz);
        if (rule == Rule.CENTRE) return probe.deep(mx, mz);
        if (rule == Rule.ALL) {
            return probe.deep(mx, mz) && probe.deep(x0, z0) && probe.deep(x1, z0) && probe.deep(x0, z1) && probe.deep(x1, z1);
        }
        return probe.deep(mx, mz) || probe.deep(x0, z0) || probe.deep(x1, z0) || probe.deep(x0, z1) || probe.deep(x1, z1);
    }
}
