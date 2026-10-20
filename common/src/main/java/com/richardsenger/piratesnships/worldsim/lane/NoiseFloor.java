package com.richardsenger.piratesnships.worldsim.lane;

import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * The ocean floor of a column read from a noise generator's final density, without building a chunk (LANE2). The
 * generator fills a chunk from the density at the corners of its noise cells (every {@code cellHeight} blocks up, every
 * 4 blocks across) and interpolates between them; a block is solid where the density is positive. This reads the
 * density at the column's corner rows from {@code maxY} down to {@code minY} and interpolates in y the same way, so on a
 * column at a noise cell corner (x and z multiples of the cell width, as every lane cell's centre and corners are) it
 * finds the generator's floor within about a block (the generator interpolates some terms before combining them; aquifer
 * barriers, ore veins and structure terrain are ignored). Nothing is generated or loaded; about a dozen density samples
 * per column, fewer on land (the scan stops at the first solid block).
 *
 * <p>{@link #floor} answers {@code maxY + 1} for a column solid at {@code maxY} and {@code minY} for one with nothing
 * solid down to {@code minY}: only the floors between matter for a lane. {@code NoiseFloorGameTests} compares it with
 * the generator's own {@code OCEAN_FLOOR_WG} heights on the smoke seed.
 */
public final class NoiseFloor implements DepthProbe.Floor {

    private final DensityFunction density;
    private final int cellHeight;
    private final int minY;
    private final int maxY;
    private long densitySamples;

    /** {@code minY} and {@code maxY} are rounded to rows of {@code cellHeight}. */
    public NoiseFloor(DensityFunction density, int cellHeight, int minY, int maxY) {
        if (cellHeight < 1) throw new IllegalArgumentException("cellHeight < 1");
        this.density = density;
        this.cellHeight = cellHeight;
        this.minY = Math.floorDiv(minY, cellHeight) * cellHeight;
        this.maxY = Math.max(this.minY + cellHeight, -Math.floorDiv(-maxY, cellHeight) * cellHeight);
    }

    /**
     * The floor of {@code generator}'s terrain on {@code random}, read between {@code below} blocks under and
     * {@code above} blocks over the sea level (clamped to the generator's noise height).
     */
    public static NoiseFloor of(NoiseBasedChunkGenerator generator, RandomState random, int below, int above) {
        NoiseSettings ns = generator.generatorSettings().value().noiseSettings();
        int sea = generator.getSeaLevel();
        int lo = Math.max(ns.minY(), sea - below);
        int hi = Math.min(ns.minY() + ns.height() - ns.getCellHeight(), sea + above);
        return new NoiseFloor(columnCached(random.router().finalDensity()), ns.getCellHeight(), lo, hi);
    }

    /**
     * {@code density} with every part the generator caches per column ({@code flat_cache} and {@code cache_2d} markers:
     * the continents, erosion and ridges and the terrain splines) kept for the last column asked, so a column's scan
     * computes them once instead of once per row. The values are the same.
     */
    static DensityFunction columnCached(DensityFunction density) {
        return density.mapAll(f -> {
            if (f instanceof DensityFunctions.MarkerOrMarked m && !(f instanceof ColumnCache)) {
                Object type = m.type();
                if (type instanceof StringRepresentable s
                        && ("flat_cache".equals(s.getSerializedName()) || "cache_2d".equals(s.getSerializedName()))) {
                    return new ColumnCache(m.wrapped());
                }
            }
            return f;
        });
    }

    /** A density function's value for the last column (x, z) it was asked about. */
    private static final class ColumnCache implements DensityFunction {
        private final DensityFunction wrapped;
        private boolean filled;
        private int lastX, lastZ;
        private double last;

        ColumnCache(DensityFunction wrapped) {
            this.wrapped = wrapped;
        }

        @Override
        public double compute(FunctionContext context) {
            int x = context.blockX(), z = context.blockZ();
            if (!filled || x != lastX || z != lastZ) {
                last = wrapped.compute(context);
                lastX = x;
                lastZ = z;
                filled = true;
            }
            return last;
        }

        @Override
        public void fillArray(double[] array, ContextProvider provider) {
            provider.fillAllDirectly(array, this);
        }

        @Override
        public DensityFunction mapAll(Visitor visitor) {
            return visitor.apply(new ColumnCache(wrapped.mapAll(visitor)));
        }

        @Override
        public double minValue() {
            return wrapped.minValue();
        }

        @Override
        public double maxValue() {
            return wrapped.maxValue();
        }

        @Override
        public KeyDispatchDataCodec<? extends DensityFunction> codec() {
            return wrapped.codec();
        }
    }

    @Override
    public int floor(int x, int z) {
        double upper = sample(x, maxY, z);
        if (upper > 0) return maxY + 1;
        for (int y = maxY - cellHeight; y >= minY; y -= cellHeight) {
            double lower = sample(x, y, z);
            if (lower > 0) {
                // the highest block of the row y .. y + cellHeight - 1 whose interpolated density is positive
                for (int i = cellHeight - 1; i >= 0; i--) {
                    if (lower + (upper - lower) * i / cellHeight > 0) return y + i + 1;
                }
            }
            upper = lower;
        }
        return minY;
    }

    private double sample(int x, int y, int z) {
        densitySamples++;
        return density.compute(new DensityFunction.SinglePointContext(x, y, z));
    }

    /** Density samples taken so far. */
    public long densitySamples() {
        return densitySamples;
    }
}
