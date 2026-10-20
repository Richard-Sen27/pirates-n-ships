package com.richardsenger.piratesnships.worldsim.lane;

import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;

/**
 * The biome map as the cheap first look of the {@link DepthProbe} (LANE2): a column far from any coast needs no height
 * sample. The map is read on cells of {@code cellBlocks} (one noise biome at each cell's centre, at sea level); a column
 * whose cell and every cell within {@code radius} cells round it are ocean is {@link DepthProbe.Hint#SEA}, anything else
 * is sampled. Never {@link DepthProbe.Hint#LAND}: on the smoke seed 2.6 % of the columns ringed by dry land biomes lie
 * under two or more blocks of water (the straits and river mouths the biome map closes), while no column ringed by ocean
 * was shallow ({@code TerrainLaneGameTests#prefilterAgreesWithTheTerrain}); land costs little anyway, since a search
 * only ever reads the land bordering the sea it floods. {@link #kindOf} still tells dry land apart for that measurement.
 * Never loads a chunk. Cached per cell, bounded.
 */
public final class BiomePrefilter implements DepthProbe.Prefilter {

    /** A biome cell's class. */
    @FunctionalInterface
    public interface Classifier {
        Kind kind(int cx, int cz);
    }

    public enum Kind { OCEAN, DRY, OTHER }

    private final int cellBlocks;
    private final int radius;
    private final Classifier classifier;
    private final int maxEntries;
    private final Long2ByteOpenHashMap cache = new Long2ByteOpenHashMap();
    private long biomeSamples;

    public BiomePrefilter(int cellBlocks, int radius, Classifier classifier, int maxEntries) {
        if (cellBlocks < 1) throw new IllegalArgumentException("cellBlocks < 1");
        this.cellBlocks = cellBlocks;
        this.radius = Math.max(0, radius);
        this.classifier = classifier;
        this.maxEntries = Math.max(1, maxEntries);
        cache.defaultReturnValue((byte) -1);
    }

    /** The prefilter of {@code level}'s biome source. */
    public static BiomePrefilter of(ServerLevel level, int cellBlocks, int radius, int maxEntries) {
        return of(level.getChunkSource().getGenerator().getBiomeSource(), level.getChunkSource().randomState().sampler(),
                level.getChunkSource().getGenerator().getSeaLevel(), cellBlocks, radius, maxEntries);
    }

    /** The prefilter of a biome source and climate sampler (tests build the smoke seed's). */
    public static BiomePrefilter of(BiomeSource source, Climate.Sampler sampler, int seaLevel, int cellBlocks, int radius, int maxEntries) {
        int quartY = QuartPos.fromBlock(seaLevel);
        return new BiomePrefilter(cellBlocks, radius, (cx, cz) -> kindOf(source.getNoiseBiome(
                QuartPos.fromBlock(cx * cellBlocks + cellBlocks / 2), quartY, QuartPos.fromBlock(cz * cellBlocks + cellBlocks / 2), sampler)),
                maxEntries);
    }

    /** The class of a biome: open sea, dry land, or anything that may hold water at sea level. */
    public static Kind kindOf(Holder<Biome> biome) {
        if (BiomeSeaGrid.isSeaBiome(biome)) return Kind.OCEAN;
        if (biome.is(BiomeTags.IS_BEACH) || biome.is(BiomeTags.IS_RIVER) || biome.is(Biomes.SWAMP)
                || biome.is(Biomes.MANGROVE_SWAMP) || biome.is(Biomes.STONY_SHORE) || biome.is(Biomes.MUSHROOM_FIELDS)) {
            return Kind.OTHER;
        }
        return Kind.DRY;
    }

    @Override
    public DepthProbe.Hint hint(int x, int z) {
        int cx = Math.floorDiv(x, cellBlocks), cz = Math.floorDiv(z, cellBlocks);
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (kind(cx + dx, cz + dz) != Kind.OCEAN) return DepthProbe.Hint.UNKNOWN;
            }
        }
        return DepthProbe.Hint.SEA;
    }

    private Kind kind(int cx, int cz) {
        long key = ((long) cx << 32) | (cz & 0xFFFFFFFFL);
        byte k = cache.get(key);
        if (k >= 0) return Kind.values()[k];
        biomeSamples++;
        Kind kind = classifier.kind(cx, cz);
        if (cache.size() >= maxEntries) cache.clear();
        cache.put(key, (byte) kind.ordinal());
        return kind;
    }

    /** Biome samples taken so far. */
    public long biomeSamples() {
        return biomeSamples;
    }
}
