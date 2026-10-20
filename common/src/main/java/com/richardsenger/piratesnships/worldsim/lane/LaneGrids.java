package com.richardsenger.piratesnships.worldsim.lane;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;

/**
 * The grids one dimension's lanes are searched on (LANE2): with height cells, the fine {@link TerrainSeaGrid}
 * ({@value #FINE_BLOCKS}-block cells, {@link TerrainSeaGrid.Rule#ALL}) and the coarse one ({@value #COARSE_BLOCKS}-block
 * cells, {@link TerrainSeaGrid.Rule#ANY}) over one shared {@link DepthProbe} (the noise floor, {@link NoiseFloor}, or the
 * generator's own heights for a generator without noise, behind the {@link BiomePrefilter}); without, the biome map
 * ({@link BiomeSeaGrid}) alone. Kept per dimension by {@link Lanes} and rebuilt when the seed or the settings change;
 * every cache inside is bounded ({@value #MAX_ENTRIES} entries each).
 */
public record LaneGrids(SeaGrid fine, SeaGrid coarse, DepthProbe probe, BiomePrefilter prefilter, BiomeSeaGrid biomes, Settings settings) {

    /** Side of a fine height cell in blocks: a boat's width of clearance is one cell. */
    public static final int FINE_BLOCKS = 8;
    /** Side of a coarse height cell in blocks. */
    public static final int COARSE_BLOCKS = 64;
    /** Biome cells of the prefilter, and how many of them round a column must agree. */
    public static final int PREFILTER_BLOCKS = 16;
    public static final int PREFILTER_RADIUS = 2;
    /**
     * The depth maps and comparisons read floors from this far under the sea level up to this far over it; the lanes
     * read only the rows that decide a column ({@link #laneFloor}).
     */
    static final int SCAN_BELOW = 16, SCAN_ABOVE = 64;
    /**
     * The lanes read floors up to this far over the sea level: a column solid only higher up, over open water all the
     * way down, would be an overhang more than this tall, which the overworld does not make over the sea.
     */
    static final int LANE_SCAN_ABOVE = 24;
    /** Entries per cache before it is dropped. */
    public static final int MAX_ENTRIES = 1_000_000;

    /** What the grids were built for: a change rebuilds them. */
    public record Settings(long seed, boolean heightCells, int minDepth, int biomeCellBlocks, boolean shores) {
    }

    /** Height grids for {@code level} (its seed, generator and sea level). */
    public static LaneGrids terrain(ServerLevel level, Settings settings) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        RandomState random = level.getChunkSource().randomState();
        DepthProbe.Floor floor = generator instanceof NoiseBasedChunkGenerator noise
                ? laneFloor(noise, random, settings.minDepth())
                : columnFloor(generator, level, random);
        BiomePrefilter prefilter = BiomePrefilter.of(level, PREFILTER_BLOCKS, PREFILTER_RADIUS, MAX_ENTRIES);
        return terrain(floor, prefilter, generator.getSeaLevel(), settings);
    }

    /** Height grids over a floor sampler and prefilter (tests build the smoke seed's). */
    public static LaneGrids terrain(DepthProbe.Floor floor, BiomePrefilter prefilter, int seaLevel, Settings settings) {
        DepthProbe probe = new DepthProbe(floor, prefilter, seaLevel, settings.minDepth(), MAX_ENTRIES);
        return new LaneGrids(new TerrainSeaGrid(FINE_BLOCKS, probe, TerrainSeaGrid.Rule.ALL, MAX_ENTRIES),
                new TerrainSeaGrid(COARSE_BLOCKS, probe, TerrainSeaGrid.Rule.ANY, MAX_ENTRIES), probe, prefilter, null, settings);
    }

    /** Height grids for a seed's noise generator (tests). */
    public static LaneGrids terrain(NoiseBasedChunkGenerator generator, BiomeSource source, RandomState random, Settings settings) {
        BiomePrefilter prefilter = BiomePrefilter.of(source, random.sampler(), generator.getSeaLevel(), PREFILTER_BLOCKS,
                PREFILTER_RADIUS, MAX_ENTRIES);
        return terrain(laneFloor(generator, random, settings.minDepth()), prefilter, generator.getSeaLevel(), settings);
    }

    /**
     * The floor of a generator without noise (a flat world, another mod's generator) from its base column: the first
     * free height above the highest block that blocks motion, but the sea level when the column holds no water just
     * under the sea level (a flat world without a sea is land everywhere).
     */
    static DepthProbe.Floor columnFloor(ChunkGenerator generator, LevelHeightAccessor level, RandomState random) {
        int sea = generator.getSeaLevel();
        return (x, z) -> {
            NoiseColumn column = generator.getBaseColumn(x, z, level, random);
            if (sea - 1 < level.getMinBuildHeight() || !column.getBlock(sea - 1).getFluidState().is(FluidTags.WATER)) return sea;
            int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
            return Math.max(floor, level.getMinBuildHeight());
        };
    }

    /**
     * The noise floor the lanes read: from one noise row under the depth that decides ({@code minDepth} under the sea
     * level) up to {@value #LANE_SCAN_ABOVE} over it, about five density rows a column instead of a dozen.
     */
    static NoiseFloor laneFloor(NoiseBasedChunkGenerator generator, RandomState random, int minDepth) {
        return NoiseFloor.of(generator, random, minDepth + 8, LANE_SCAN_ABOVE);
    }

    /** The biome map alone, as before height cells. */
    public static LaneGrids biomes(ServerLevel level, Settings settings) {
        BiomeSeaGrid grid = BiomeSeaGrid.of(level, settings.biomeCellBlocks(), settings.shores());
        return new LaneGrids(grid, null, null, null, grid, settings);
    }

    /** The biome map alone over a biome source (tests). */
    public static LaneGrids biomes(BiomeSource source, Climate.Sampler sampler, int seaLevel, Settings settings) {
        BiomeSeaGrid grid = new BiomeSeaGrid(settings.biomeCellBlocks(), source, sampler, seaLevel, settings.shores());
        return new LaneGrids(grid, null, null, null, grid, settings);
    }

    /** Terrain samples (height cells) or biome samples (the biome map) taken so far. */
    public long samples() {
        return probe != null ? probe.samples() : biomes.samples();
    }

    /** Whether these grids read the terrain's height. */
    public boolean heightCells() {
        return probe != null;
    }
}
