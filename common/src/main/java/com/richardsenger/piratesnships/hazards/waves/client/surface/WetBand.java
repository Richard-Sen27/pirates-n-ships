package com.richardsenger.piratesnships.hazards.waves.client.surface;

import it.unimi.dsi.fastutil.longs.Long2DoubleMap;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;

/**
 * When a crest's wash sheet last covered each run-up column (WAV8): the sand stays dark for {@code wet_fade_ticks}
 * after it ({@link ShoreRules#wetness}). Pure; client thread.
 */
public final class WetBand {

    private final Long2DoubleOpenHashMap last = new Long2DoubleOpenHashMap();

    public WetBand() {
        last.defaultReturnValue(Double.NaN);
    }

    private static long key(int x, int z) {
        return (long) x << 32 | (z & 0xFFFFFFFFL);
    }

    /** The sheet covers the column at (x, z) at {@code time}. */
    public void cover(int x, int z, double time) {
        last.put(key(x, z), time);
    }

    /** Ticks since the sheet last covered the column, NaN if never (or forgotten). */
    public double since(int x, int z, double time) {
        double t = last.get(key(x, z));
        return Double.isNaN(t) ? Double.NaN : time - t;
    }

    /** Forgets every column dry for longer than {@code fadeTicks} at {@code time}. */
    public void prune(double time, int fadeTicks) {
        ObjectIterator<Long2DoubleMap.Entry> it = last.long2DoubleEntrySet().fastIterator();
        while (it.hasNext()) {
            double t = it.next().getDoubleValue();
            if (time - t > fadeTicks || t > time) {
                it.remove();
            }
        }
    }

    public int size() {
        return last.size();
    }

    public void clear() {
        last.clear();
    }
}
