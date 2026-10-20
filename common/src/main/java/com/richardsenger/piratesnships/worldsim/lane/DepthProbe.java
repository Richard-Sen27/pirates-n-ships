package com.richardsenger.piratesnships.worldsim.lane;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;

/**
 * Whether the water over one column is deep enough for a lane (LANE2, pure: no world access). A column is deep when
 * its ocean floor ({@link Floor}: the first free height above the highest solid block, as the generator's
 * {@code OCEAN_FLOOR_WG} heightmap reads it) lies at least {@code minDepth} blocks under the sea level:
 * {@code seaLevel - floor >= minDepth} (the sea's top water block is {@code seaLevel - 1}).
 *
 * <p>A {@link Prefilter} may answer a column without a floor sample (the biome map far from any coast); the answers are
 * cached per column, and the cache is dropped once it holds {@code maxEntries} columns, so a long search never grows it
 * without limit. Shared by the fine and the coarse {@link TerrainSeaGrid}, whose sample points coincide. Not thread-safe
 * (the server thread searches lanes).
 */
public final class DepthProbe {

    /** The ocean floor of a column: the first free height above its highest solid block. */
    @FunctionalInterface
    public interface Floor {
        int floor(int x, int z);
    }

    /** A cheap answer for a column, or {@link Hint#UNKNOWN} to sample its floor. */
    @FunctionalInterface
    public interface Prefilter {
        Hint hint(int x, int z);
    }

    public enum Hint { SEA, LAND, UNKNOWN }

    private static final byte SHALLOW = 0, DEEP = 1;

    private final Floor floor;
    private final Prefilter prefilter;
    private final int seaLevel;
    private final int minDepth;
    private final int maxEntries;
    private final Long2ByteOpenHashMap cache = new Long2ByteOpenHashMap();
    private long samples, prefiltered, floorNanos, prefilterNanos;

    /**
     * {@code prefilter} may be null (every column sampled); {@code maxEntries} ≥ 1 bounds the cache.
     */
    public DepthProbe(Floor floor, Prefilter prefilter, int seaLevel, int minDepth, int maxEntries) {
        this.floor = floor;
        this.prefilter = prefilter;
        this.seaLevel = seaLevel;
        this.minDepth = minDepth;
        this.maxEntries = Math.max(1, maxEntries);
        cache.defaultReturnValue((byte) -1);
    }

    /** Whether the column at block {@code (x, z)} has at least {@code minDepth} blocks of water over its floor. */
    public boolean deep(int x, int z) {
        long key = ((long) x << 32) | (z & 0xFFFFFFFFL);
        byte k = cache.get(key);
        if (k >= 0) return k == DEEP;
        boolean deep;
        long t0 = System.nanoTime();
        Hint hint = prefilter == null ? Hint.UNKNOWN : prefilter.hint(x, z);
        long t1 = System.nanoTime();
        prefilterNanos += t1 - t0;
        if (hint == Hint.UNKNOWN) {
            samples++;
            deep = seaLevel - floor.floor(x, z) >= minDepth;
            floorNanos += System.nanoTime() - t1;
        } else {
            prefiltered++;
            deep = hint == Hint.SEA;
        }
        if (cache.size() >= maxEntries) cache.clear();
        cache.put(key, deep ? DEEP : SHALLOW);
        return deep;
    }

    public int seaLevel() {
        return seaLevel;
    }

    public int minDepth() {
        return minDepth;
    }

    /** Floor samples taken so far (cache misses the prefilter did not answer). */
    public long samples() {
        return samples;
    }

    /** Columns the prefilter answered so far. */
    public long prefiltered() {
        return prefiltered;
    }

    /** Time spent sampling floors and asking the prefilter, in nanoseconds (the logs and the audit). */
    public long floorNanos() {
        return floorNanos;
    }

    public long prefilterNanos() {
        return prefilterNanos;
    }

    /** Columns cached now. */
    public int cached() {
        return cache.size();
    }
}
