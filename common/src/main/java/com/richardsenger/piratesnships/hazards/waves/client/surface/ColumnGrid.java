package com.richardsenger.piratesnships.hazards.waves.client.surface;

import java.util.Arrays;
import java.util.function.IntBinaryOperator;
import org.jetbrains.annotations.Nullable;

/**
 * A square of columns for the neighbourhood rules (WAV8: obstacles, run-up, the waterline): per column whether it is a
 * sea cell, not one, or unknown, and the sea cell's depth, measured only when a rule asks for it ({@link #depth}).
 * Outside the square every column is {@link SurfaceRules#UNKNOWN}. Pure: the client fills it from the world, the tests
 * from a picture.
 */
public final class ColumnGrid implements SurfaceRules.Columns {

    /** A sea cell whose depth has not been measured yet. */
    private static final int SEA_UNMEASURED = Integer.MAX_VALUE;

    private final int minX, minZ, size;
    private final int[] values;
    private final @Nullable IntBinaryOperator measure;

    /**
     * @param measure measures the depth of the sea cell at (x, z) when a rule first asks (null: every sea cell is
     *                {@link #set} with its depth)
     */
    public ColumnGrid(int minX, int minZ, int size, @Nullable IntBinaryOperator measure) {
        this.minX = minX;
        this.minZ = minZ;
        this.size = size;
        this.values = new int[size * size];
        this.measure = measure;
        Arrays.fill(values, SurfaceRules.UNKNOWN);
    }

    public int minX() {
        return minX;
    }

    public int minZ() {
        return minZ;
    }

    public int size() {
        return size;
    }

    public boolean contains(int x, int z) {
        return x >= minX && z >= minZ && x < minX + size && z < minZ + size;
    }

    /** Sets a column: {@code depth} &gt; 0 a sea cell, 0 not one, negative unknown. */
    public void set(int x, int z, int depth) {
        values[(z - minZ) * size + (x - minX)] = depth;
    }

    /** Marks a sea cell whose depth is measured on demand. */
    public void setSea(int x, int z) {
        values[(z - minZ) * size + (x - minX)] = SEA_UNMEASURED;
    }

    /** Whether the column is a sea cell, without measuring it. */
    public boolean isSea(int x, int z) {
        return contains(x, z) && values[(z - minZ) * size + (x - minX)] > 0;
    }

    @Override
    public int depth(int x, int z) {
        if (!contains(x, z)) {
            return SurfaceRules.UNKNOWN;
        }
        int i = (z - minZ) * size + (x - minX);
        int v = values[i];
        if (v == SEA_UNMEASURED) {
            v = measure == null ? 1 : Math.max(1, measure.applyAsInt(x, z));
            values[i] = v;
        }
        return v;
    }
}
