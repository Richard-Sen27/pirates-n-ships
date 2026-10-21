package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.world.WorldConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.HeightmapPlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * Surface lava round a port (STR20, design.md §10.1, the lava note; the human, 2026-10-20: a village's houses burned down
 * beside a lava lake). The rules are {@link LavaRules}'.
 *
 * <ul>
 *     <li><b>The fill</b> ({@link #fill}, {@code PortStructure.afterPlace}, first): every column within
 *     {@code world.structures.lava_margin} of a piece whose topmost block is lava has that lava, down to the first block
 *     that is not lava, filled with the land's ground ({@link GroundPalette} by the biome, under its snow); lava under
 *     anything else (a cave's roof) is left. Vanilla's surface lava lakes are features of the chunk they start in, placed
 *     before that chunk's structures and reaching at most 15 blocks into its neighbours, so each chunk of the port fills
 *     the lava of its own chunk and its eight neighbours (the ground features may write to): a lake placed by a chunk
 *     decorated later is filled when that chunk places its part of the port ({@link #reach}: the structure's box grows by
 *     the margin and one chunk).</li>
 *     <li><b>The site</b> ({@link #predicted}): where vanilla's surface lava lakes ({@code minecraft:lake_lava_surface})
 *     will start, from the world seed the way vanilla seeds a chunk's decoration (its rarity and its square, the biome at
 *     the spot), each counted as the 14 by 14 square it can fill; the site score weighs them ({@link LavaRules#factor}).
 *     A lake that vanilla then turns down (water beside it) is still counted.</li>
 * </ul>
 */
public final class SurfaceLava {

    /** Vanilla's surface lava lake. */
    static final ResourceKey<PlacedFeature> LAKE = ResourceKey.create(Registries.PLACED_FEATURE,
            ResourceLocation.withDefaultNamespace("lake_lava_surface"));
    /** The blocks a lake reaches from its start (its shape lies in 1..14 of a 16 by 16 square). */
    static final int LAKE_MIN = 1;
    static final int LAKE_MAX = 14;

    /** A placed feature's decoration step and its index in that step (vanilla's feature seed). */
    private record Index(PlacedFeature feature, int step, int index) {
    }

    private static final Map<ChunkGenerator, Optional<Index>> INDEX = new WeakHashMap<>();

    private SurfaceLava() {
    }

    /** The configured margin ({@code world.structures.lava_margin}; 0 = off). */
    public static int margin() {
        return WorldConfig.STRUCTURE_LAVA_MARGIN.get();
    }

    /** How far the structure's box must reach past its pieces so every chunk whose lake can reach the margin places it. */
    public static int reach() {
        int m = margin();
        return m <= 0 ? 0 : m + 16;
    }

    // --- the fill -----------------------------------------------------------------------------------------------

    /**
     * Fills the surface lava within the margin of {@code pieces} in {@code chunkBox} and its eight neighbouring chunks;
     * returns the blocks filled.
     */
    public static int fill(WorldGenLevel level, BoundingBox chunkBox, List<StructurePiece> pieces, int margin) {
        if (margin <= 0 || pieces.isEmpty()) return 0;
        List<BoundingBox> boxes = new ArrayList<>(pieces.size());
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (StructurePiece p : pieces) {
            BoundingBox b = p.getBoundingBox();
            boxes.add(b);
            minX = Math.min(minX, b.minX());
            minZ = Math.min(minZ, b.minZ());
            maxX = Math.max(maxX, b.maxX());
            maxZ = Math.max(maxZ, b.maxZ());
        }
        int x0 = Math.max(chunkBox.minX() - 16, minX - margin), x1 = Math.min(chunkBox.maxX() + 16, maxX + margin);
        int z0 = Math.max(chunkBox.minZ() - 16, minZ - margin), z1 = Math.min(chunkBox.maxZ() + 16, maxZ + margin);
        int filled = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (!level.hasChunk(x >> 4, z >> 4) || !LavaRules.near(x, z, boxes, margin)) continue;
                ChunkAccess chunk = level.getChunk(x >> 4, z >> 4);
                int top = top(chunk, x, z);
                if (!lava(level.getBlockState(at.set(x, top, z)))) continue;
                filled += fillColumn(level, at, x, z, top);
            }
        }
        return filled;
    }

    /** The topmost block row of a column (the generation heightmap while the chunk is generating, else the world's). */
    static int top(ChunkAccess chunk, int x, int z) {
        Heightmap.Types type = chunk.hasPrimedHeightmap(Heightmap.Types.WORLD_SURFACE_WG) ? Heightmap.Types.WORLD_SURFACE_WG
                : Heightmap.Types.WORLD_SURFACE;
        return chunk.getHeight(type, x & 15, z & 15);
    }

    static boolean lava(BlockState state) {
        return state.getFluidState().is(FluidTags.LAVA);
    }

    /** Fills the lava of column (x, z) from {@code top} down with the biome's ground; the blocks filled. */
    private static int fillColumn(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int z, int top) {
        BlockPos above = new BlockPos(x, top + 1, z);
        Holder<Biome> biome = level.getBiome(above);
        GroundPalette.Ground g = GroundPalette.pick(new GroundPalette.Biome(PadGround.base(biome), biome.value().coldEnoughToSnow(above)),
                null, false);
        BlockState surface = PadGround.state(g.top(), null);
        BlockState filler = PadGround.state(g.filler(), null);
        BlockState deep = PadGround.state(g.deep(), null);
        int n = 0;
        for (int y = top; y > level.getMinBuildHeight(); y--) {
            if (!lava(level.getBlockState(at.set(x, y, z)))) break;
            BlockState put = y == top ? surface : top - y <= Terraform.FILLER_ROWS ? filler : deep;
            level.setBlock(at, put, Block.UPDATE_CLIENTS);
            n++;
        }
        return n;
    }

    // --- the site -----------------------------------------------------------------------------------------------

    /**
     * Vanilla's surface lava lakes round ({@code cx}, {@code cz}) as the site score sees them: a column is lava when a
     * lake predicted to start in its chunk or the chunk west, north or north-west of it covers it (its 14 by 14 square);
     * the starts are worked out per chunk on first use. {@link LavaRules.Lava#NONE} without the lake feature or a margin.
     */
    public static LavaRules.Lava predicted(Structure.GenerationContext context, PortStructure.Terrain terrain) {
        if (margin() <= 0) return LavaRules.Lava.NONE;
        Optional<Index> index = index(context);
        if (index.isEmpty()) return LavaRules.Lava.NONE;
        Map<Long, int[]> starts = new HashMap<>();
        int[] none = new int[0];
        return (x, z) -> {
            int kx = x >> 4, kz = z >> 4;
            for (int i = kx - 1; i <= kx; i++) {
                for (int j = kz - 1; j <= kz; j++) {
                    int[] s = starts.computeIfAbsent(PondRule.column(i, j), k -> {
                        int[] o = start(context, terrain, index.get(), (int) (k >> 32), (int) (long) k);
                        return o == null ? none : o;
                    });
                    if (s.length == 2 && x >= s[0] + LAKE_MIN && x <= s[0] + LAKE_MAX && z >= s[1] + LAKE_MIN && z <= s[1] + LAKE_MAX) {
                        return true;
                    }
                }
            }
            return false;
        };
    }

    /** Where vanilla's surface lava lake of chunk ({@code chunkX}, {@code chunkZ}) starts ({x, z}), or null for none. */
    static int @Nullable [] start(Structure.GenerationContext context, PortStructure.Terrain terrain, Index index, int chunkX, int chunkZ) {
        WorldgenRandom random = new WorldgenRandom(new XoroshiroRandomSource(0L));
        long decoration = random.setDecorationSeed(context.seed(), chunkX << 4, chunkZ << 4);
        random.setFeatureSeed(decoration, index.index(), index.step());
        BlockPos pos = new BlockPos(chunkX << 4, 0, chunkZ << 4);
        for (PlacementModifier m : index.feature().placement()) {
            if (m instanceof RarityFilter || m instanceof InSquarePlacement) {
                // both read only the random (no context)
                List<BlockPos> out = m.getPositions(null, random, pos).toList();
                if (out.size() != 1) return null;
                pos = out.get(0);
            } else if (m instanceof HeightmapPlacement) {
                pos = new BlockPos(pos.getX(), terrain.firstFree(pos.getX(), pos.getZ()), pos.getZ());
            } else if (m instanceof BiomeFilter) {
                ChunkGenerator generator = context.chunkGenerator();
                Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(QuartPos.fromBlock(pos.getX()), QuartPos.fromBlock(pos.getY()),
                        QuartPos.fromBlock(pos.getZ()), context.randomState().sampler());
                if (!generator.getBiomeGenerationSettings(biome).hasFeature(index.feature())) return null;
            } else {
                // a placement this guess does not know (a datapack's): no lake counted
                return null;
            }
        }
        return new int[] {pos.getX(), pos.getZ()};
    }

    /** The lake's step and index among the generator's features (vanilla's sorting, built once per generator). */
    private static Optional<Index> index(Structure.GenerationContext context) {
        ChunkGenerator generator = context.chunkGenerator();
        synchronized (INDEX) {
            return INDEX.computeIfAbsent(generator, g -> {
                Optional<Holder.Reference<PlacedFeature>> lake = context.registryAccess().lookupOrThrow(Registries.PLACED_FEATURE).get(LAKE);
                if (lake.isEmpty()) return Optional.empty();
                PlacedFeature feature = lake.get().value();
                List<FeatureSorter.StepFeatureData> steps = FeatureSorter.buildFeaturesPerStep(List.copyOf(g.getBiomeSource().possibleBiomes()),
                        b -> g.getBiomeGenerationSettings(b).features(), true);
                for (int step = 0; step < steps.size(); step++) {
                    int i = steps.get(step).features().indexOf(feature);
                    if (i >= 0) return Optional.of(new Index(feature, step, steps.get(step).indexMapping().applyAsInt(feature)));
                }
                return Optional.empty();
            });
        }
    }
}
