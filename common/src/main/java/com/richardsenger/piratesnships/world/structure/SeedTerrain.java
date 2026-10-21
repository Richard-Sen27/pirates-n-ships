package com.richardsenger.piratesnships.world.structure;

import com.mojang.serialization.MapCodec;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.pools.JigsawJunction;

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * GameTest support (TST3): vanilla's overworld noise on a fixed seed, as {@link RealCoastGameTests} plans ports on it,
 * with every column height the planning reads kept until {@link #forget}. Sampling the noise is what made the real
 * coast tests slow (an uncached {@code NoiseBasedChunkGenerator#iterateNoiseColumn} per terrain sample, the jigsaw's
 * terrain-matching heights and the levelling's surface rows included): one plan reads most columns many times, and the
 * tests plan every site several times (with and without a rule, the chunk's middle and the search).
 *
 * <p>The memo sits in the generator itself ({@link Memo}, a {@link ChunkGenerator} that delegates to the noise generator
 * and answers {@code getBaseHeight} from its cache), so every reader is covered: the {@link PortStructure.Terrain} given
 * to the plan, {@code JigsawPlacement}'s {@code getFirstFreeHeight} and the plan's own surface rows. The answers are the
 * noise generator's: a miss samples the whole noise cell round the column at once ({@link Memo#sampleCell}), with the
 * generator's own interpolation, and the cache holds the answers. It assumes one height accessor and one random state, which
 * {@link #context} and {@link #terrain} always pass. Not thread safe (the server thread plans).
 */
final class SeedTerrain {

    final MultiNoiseBiomeSource biomes;
    final RandomState random;
    final Memo generator;
    final int seaSurface;
    private final long seed;

    private SeedTerrain(MultiNoiseBiomeSource biomes, RandomState random, Memo generator, long seed) {
        this.biomes = biomes;
        this.random = random;
        this.generator = generator;
        this.seaSurface = generator.getSeaLevel() - 1;
        this.seed = seed;
    }

    /** The overworld's noise and biomes on {@code seed}, with an empty height cache. */
    static SeedTerrain of(ServerLevel level, long seed) {
        var registries = level.registryAccess();
        Holder<MultiNoiseBiomeSourceParameterList> preset = registries.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST)
                .getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD);
        MultiNoiseBiomeSource biomes = MultiNoiseBiomeSource.createFromPreset(preset);
        Holder<NoiseGeneratorSettings> noise = registries.lookupOrThrow(Registries.NOISE_SETTINGS).getOrThrow(NoiseGeneratorSettings.OVERWORLD);
        RandomState random = RandomState.create(noise.value(), registries.lookupOrThrow(Registries.NOISE), seed);
        return new SeedTerrain(biomes, random, new Memo(new NoiseBasedChunkGenerator(biomes, noise)), seed);
    }

    /** The generation context of the chunk holding {@code candidate}, as {@code findGenerationPoint} gets it. */
    Structure.GenerationContext context(ServerLevel level, BlockPos candidate) {
        return new Structure.GenerationContext(level.registryAccess(), generator, biomes, random, level.getStructureManager(), seed,
                new ChunkPos(candidate), level, b -> true);
    }

    /** As {@link #context(ServerLevel, BlockPos)} with the structure's own biome rule, as vanilla passes it. */
    Structure.GenerationContext context(ServerLevel level, BlockPos candidate, java.util.function.Predicate<Holder<net.minecraft.world.level.biome.Biome>> validBiome) {
        return new Structure.GenerationContext(level.registryAccess(), generator, biomes, random, level.getStructureManager(), seed,
                new ChunkPos(candidate), level, validBiome);
    }

    /** The ocean-floor heights, as {@code findGenerationPoint} reads them, through the cache. */
    PortStructure.Terrain terrain(ServerLevel level) {
        return (x, z) -> generator.getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
    }

    /** Drops the cached heights (between sites far apart, so the cache never holds more than one site's columns). */
    void forget() {
        generator.forget();
    }

    /**
     * The noise generator with a cache of its base heights per heightmap type and column. Every other call goes to the
     * noise generator; nothing here generates chunks.
     */
    static final class Memo extends ChunkGenerator implements PortSeaReach.NoiseBacked {

        private final NoiseBasedChunkGenerator noise;

        /** WG8: the noise generator behind the cache (the sea check reads its density). */
        @Override
        public NoiseBasedChunkGenerator noise() {
            return noise;
        }
        private final Long2IntOpenHashMap[] heights = new Long2IntOpenHashMap[Heightmap.Types.values().length];
        long samples;
        long reads;

        Memo(NoiseBasedChunkGenerator noise) {
            super(noise.getBiomeSource());
            this.noise = noise;
            for (int i = 0; i < heights.length; i++) heights[i] = new Long2IntOpenHashMap();
        }

        void forget() {
            for (Long2IntOpenHashMap map : heights) map.clear();
        }

        @Override
        public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
            reads++;
            Long2IntOpenHashMap map = heights[type.ordinal()];
            long key = ChunkPos.asLong(x, z);
            if (!map.containsKey(key)) {
                long t0 = System.nanoTime();
                sampleCell(x, z, level, random);
                nanos += System.nanoTime() - t0;
            }
            return map.get(key);
        }

        /** The plain noise generator's own answer, uncached (the equality test compares the two). */
        int uncachedBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
            return noise.getBaseHeight(x, z, type, level, random);
        }

        /**
         * Noise cells per side sampled at once ({@link #sampleCell}). One: the planning reads about three columns a cell,
         * scattered, and evaluating a cell costs more than building its {@link NoiseChunk}; two by two cells made the
         * smoke seed test slower (303 s against 225 s on the same machine, 2026-10-20).
         */
        static final int BLOCK = 1;

        /**
         * Every column of the {@value #BLOCK} by {@value #BLOCK} noise cells round {@code (x, z)} (a cell is 4 by 4
         * columns in the overworld), every heightmap type, in one pass. {@code NoiseBasedChunkGenerator#getBaseHeight}
         * builds and fills a whole {@link NoiseChunk} of one cell for each column it answers; this builds one for the
         * block, so the columns of a cell share it (the smoke seed test: 434 s with a column at a time, 225 s with a
         * cell, the same machine and load), and walks it as the generator's chunk fill does (per cell x:
         * {@code advanceCellX}; per cell z and cell row: {@code selectCellYZ}; per row {@code updateForY}, per x
         * {@code updateForX}, per z {@code updateForZ}; {@code swapSlices} after each cell x), reading each column
         * top-down for the first block each type's predicate takes, as {@code iterateNoiseColumn} does: the same
         * interpolated states, so the same heights ({@code RealCoastGameTests#seedTerrainMatchesTheNoise} checks it
         * against the generator). A cell stops going down once every column has every height.
         */
        private void sampleCell(int x, int z, LevelHeightAccessor level, RandomState random) {
            NoiseGeneratorSettings settings = noise.generatorSettings().value();
            NoiseSettings ns = settings.noiseSettings().clampToHeightAccessor(level);
            int cellHeight = ns.getCellHeight();
            int cellWidth = ns.getCellWidth();
            int firstCellY = Mth.floorDiv(ns.minY(), cellHeight);
            int cellsY = Mth.floorDiv(ns.height(), cellHeight);
            int n = Math.max(1, BLOCK);
            int blockX = Math.floorDiv(Math.floorDiv(x, cellWidth), n) * n;
            int blockZ = Math.floorDiv(Math.floorDiv(z, cellWidth), n) * n;
            Heightmap.Types[] types = Heightmap.Types.values();
            int columns = cellWidth * cellWidth;
            Cell chunk = cellsY > 0 ? new Cell(n, random, blockX * cellWidth, blockZ * cellWidth, ns, settings) : null;
            if (chunk != null) chunk.initializeForFirstCellX();
            for (int i = 0; i < n; i++) {
                if (chunk != null) chunk.advanceCellX(i);
                for (int j = 0; j < n; j++) {
                    int cellX = blockX + i;
                    int cellZ = blockZ + j;
                    int[][] found = new int[types.length][columns];
                    for (int[] f : found) java.util.Arrays.fill(f, level.getMinBuildHeight());
                    boolean[][] done = new boolean[types.length][columns];
                    int open = chunk == null ? 0 : types.length * columns;
                    for (int cy = cellsY - 1; cy >= 0 && open > 0; cy--) {
                        chunk.selectCellYZ(cy, j);
                        for (int iy = cellHeight - 1; iy >= 0 && open > 0; iy--) {
                            int y = (firstCellY + cy) * cellHeight + iy;
                            chunk.updateForY(y, (double) iy / cellHeight);
                            for (int ix = 0; ix < cellWidth; ix++) {
                                chunk.updateForX(cellX * cellWidth + ix, (double) ix / cellWidth);
                                for (int iz = 0; iz < cellWidth; iz++) {
                                    chunk.updateForZ(cellZ * cellWidth + iz, (double) iz / cellWidth);
                                    BlockState state = chunk.state();
                                    if (state == null) state = settings.defaultBlock();
                                    int column = ix * cellWidth + iz;
                                    for (Heightmap.Types type : types) {
                                        if (done[type.ordinal()][column] || !type.isOpaque().test(state)) continue;
                                        done[type.ordinal()][column] = true;
                                        found[type.ordinal()][column] = y + 1;
                                        open--;
                                    }
                                }
                            }
                        }
                    }
                    for (Heightmap.Types type : types) {
                        for (int ix = 0; ix < cellWidth; ix++) {
                            for (int iz = 0; iz < cellWidth; iz++) {
                                heights[type.ordinal()].put(ChunkPos.asLong(cellX * cellWidth + ix, cellZ * cellWidth + iz),
                                        found[type.ordinal()][ix * cellWidth + iz]);
                            }
                        }
                    }
                    samples += columns;
                    cells++;
                }
                if (chunk != null) chunk.swapSlices();
            }
            if (chunk != null) chunk.stopInterpolation();
        }

        /** A block of noise cells' {@link NoiseChunk}, as the generator builds one, with its block state readable. */
        private static final class Cell extends NoiseChunk {
            Cell(int cells, RandomState random, int firstX, int firstZ, NoiseSettings ns, NoiseGeneratorSettings settings) {
                super(cells, random, firstX, firstZ, ns, NO_BEARD, settings, fluids(settings), Blender.empty());
            }

            /**
             * No structure terrain: the generator passes its beardifier marker, which adds nothing; an empty
             * beardifier adds nothing either (the marker type is not public).
             */
            private static final Beardifier NO_BEARD = new Beardifier(new ObjectArrayList<Beardifier.Rigid>().iterator(),
                    new ObjectArrayList<JigsawJunction>().iterator());

            BlockState state() {
                return getInterpolatedState();
            }

            /** The noise generator's global fluid picker: lava below y -54 (or the sea level, if lower), the sea's fluid above. */
            private static Aquifer.FluidPicker fluids(NoiseGeneratorSettings settings) {
                Aquifer.FluidStatus lava = new Aquifer.FluidStatus(-54, Blocks.LAVA.defaultBlockState());
                int seaLevel = settings.seaLevel();
                Aquifer.FluidStatus sea = new Aquifer.FluidStatus(seaLevel, settings.defaultFluid());
                return (fx, fy, fz) -> fy < Math.min(-54, seaLevel) ? lava : sea;
            }
        }

        /** Nanoseconds spent sampling the noise, and the cells sampled (the log line of the tests). */
        long nanos;
        long cells;

        String stats() {
            return reads + " height reads, " + cells + " noise cells (" + samples + " columns) sampled in " + nanos / 1_000_000 + " ms";
        }

        @Override
        public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor height, RandomState random) {
            return noise.getBaseColumn(x, z, height, random);
        }

        @Override
        protected MapCodec<? extends ChunkGenerator> codec() {
            return NoiseBasedChunkGenerator.CODEC;
        }

        @Override
        public void applyCarvers(WorldGenRegion level, long seed, RandomState random, BiomeManager biomeManager,
                                 StructureManager structureManager, ChunkAccess chunk, GenerationStep.Carving step) {
            noise.applyCarvers(level, seed, random, biomeManager, structureManager, chunk, step);
        }

        @Override
        public void buildSurface(WorldGenRegion level, StructureManager structureManager, RandomState random, ChunkAccess chunk) {
            noise.buildSurface(level, structureManager, random, chunk);
        }

        @Override
        public void spawnOriginalMobs(WorldGenRegion level) {
            noise.spawnOriginalMobs(level);
        }

        @Override
        public int getGenDepth() {
            return noise.getGenDepth();
        }

        @Override
        public CompletableFuture<ChunkAccess> fillFromNoise(Blender blender, RandomState random, StructureManager structureManager,
                                                            ChunkAccess chunk) {
            return noise.fillFromNoise(blender, random, structureManager, chunk);
        }

        @Override
        public int getSeaLevel() {
            return noise.getSeaLevel();
        }

        @Override
        public int getMinY() {
            return noise.getMinY();
        }

        @Override
        public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos) {
            noise.addDebugScreenInfo(info, random, pos);
        }
    }
}
