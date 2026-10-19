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
    static final class Memo extends ChunkGenerator {

        private final NoiseBasedChunkGenerator noise;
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
         * Every column of the noise cell holding {@code (x, z)} (4 by 4 columns in the overworld), every heightmap
         * type, in one pass. {@code NoiseBasedChunkGenerator#getBaseHeight} builds a whole {@link NoiseChunk} (the
         * noise router wrapped for it) for each column it answers, which is most of its cost; this builds one for the
         * cell and walks its columns as the generator's chunk fill does (per row: {@code updateForY}, then per x
         * {@code updateForX}, per z {@code updateForZ}), reading each column top-down for the first block each type's
         * predicate takes, as {@code iterateNoiseColumn} does: the same interpolated states, so the same heights
         * ({@code RealCoastGameTests#seedTerrainMatchesTheNoise} checks it against the generator).
         */
        private void sampleCell(int x, int z, LevelHeightAccessor level, RandomState random) {
            NoiseGeneratorSettings settings = noise.generatorSettings().value();
            NoiseSettings ns = settings.noiseSettings().clampToHeightAccessor(level);
            int cellHeight = ns.getCellHeight();
            int cellWidth = ns.getCellWidth();
            int firstCellY = Mth.floorDiv(ns.minY(), cellHeight);
            int cellsY = Mth.floorDiv(ns.height(), cellHeight);
            int cellX = Math.floorDiv(x, cellWidth);
            int cellZ = Math.floorDiv(z, cellWidth);
            Heightmap.Types[] types = Heightmap.Types.values();
            int[][] found = new int[types.length][cellWidth * cellWidth];
            for (int[] f : found) java.util.Arrays.fill(f, level.getMinBuildHeight());
            boolean[][] done = new boolean[types.length][cellWidth * cellWidth];
            if (cellsY > 0) {
                Cell cell = new Cell(random, cellX * cellWidth, cellZ * cellWidth, ns, settings);
                cell.initializeForFirstCellX();
                cell.advanceCellX(0);
                int open = types.length * cellWidth * cellWidth;
                for (int cy = cellsY - 1; cy >= 0 && open > 0; cy--) {
                    cell.selectCellYZ(cy, 0);
                    for (int iy = cellHeight - 1; iy >= 0 && open > 0; iy--) {
                        int y = (firstCellY + cy) * cellHeight + iy;
                        cell.updateForY(y, (double) iy / cellHeight);
                        for (int ix = 0; ix < cellWidth; ix++) {
                            cell.updateForX(cellX * cellWidth + ix, (double) ix / cellWidth);
                            for (int iz = 0; iz < cellWidth; iz++) {
                                cell.updateForZ(cellZ * cellWidth + iz, (double) iz / cellWidth);
                                BlockState state = cell.state();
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
                cell.stopInterpolation();
            }
            for (Heightmap.Types type : types) {
                for (int ix = 0; ix < cellWidth; ix++) {
                    for (int iz = 0; iz < cellWidth; iz++) {
                        heights[type.ordinal()].put(ChunkPos.asLong(cellX * cellWidth + ix, cellZ * cellWidth + iz),
                                found[type.ordinal()][ix * cellWidth + iz]);
                    }
                }
            }
            samples += (long) cellWidth * cellWidth;
            cells++;
        }

        /** One noise cell's {@link NoiseChunk}, as {@code iterateNoiseColumn} builds it, with its block state readable. */
        private static final class Cell extends NoiseChunk {
            Cell(RandomState random, int firstX, int firstZ, NoiseSettings ns, NoiseGeneratorSettings settings) {
                super(1, random, firstX, firstZ, ns, NO_BEARD, settings, fluids(settings), Blender.empty());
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
