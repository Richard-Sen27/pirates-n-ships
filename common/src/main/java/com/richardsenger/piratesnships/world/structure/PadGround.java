package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.world.WorldConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The world side of {@link GroundPalette} (STR17): reads the biome and the nearest untouched natural column round a pad
 * column and turns the palette's materials into blocks. One per {@link Terraform#apply} call (one chunk).
 *
 * <p><b>Untouched</b> columns lie outside every piece's box grown by the pads' outer ring, decided from the plan, never
 * from what a neighbouring chunk has placed. A sample's top is the first block from above that is a ground material,
 * past air, plants, snow layers and leaves; a column whose first solid block is water, ice, a log or anything else is no
 * sample. A sample carries snow when a snow layer lies on it or its biome snows on its top (where vanilla's freeze would
 * put one, so a neighbouring chunk decorated earlier or later gives the same answer).
 */
final class PadGround {

    private static final TagKey<Biome> C_DESERT = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_desert"));
    private static final TagKey<Biome> C_SWAMP = TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath("c", "is_swamp"));

    private final WorldGenLevel level;
    private final List<BoundingBox> touched = new ArrayList<>();
    private final int high;
    private final int low;
    /** Samples per column of the grid round the chunk (lazily; {@code null} until read). */
    private final Cell[][] grid;
    private final int x0;
    private final int z0;

    private record Cell(@Nullable GroundPalette.Sample sample, @Nullable BlockState top, @Nullable BlockState under) {
        static final Cell NONE = new Cell(null, null, null);
    }

    PadGround(WorldGenLevel level, BoundingBox chunkBox, List<StructurePiece> pieces, int reach) {
        this.level = level;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (StructurePiece p : pieces) {
            BoundingBox b = p.getBoundingBox();
            touched.add(b.inflatedBy(reach));
            minY = Math.min(minY, b.minY());
            maxY = Math.max(maxY, b.maxY());
        }
        this.high = Math.min(level.getMaxBuildHeight() - 1, maxY + 16);
        this.low = Math.max(level.getMinBuildHeight(), minY - 24);
        int r = GroundPalette.SAMPLE_REACH + reach;
        this.x0 = chunkBox.minX() - r;
        this.z0 = chunkBox.minZ() - r;
        this.grid = new Cell[chunkBox.getXSpan() + 2 * r][chunkBox.getZSpan() + 2 * r];
    }

    /** Whether the palette is on ({@code world.structures.biome_ground}). */
    static boolean enabled() {
        return WorldConfig.STRUCTURE_BIOME_GROUND.get();
    }

    /** A column's dressing: ground, filler, deep blocks, and whether a snow layer goes on it. */
    record Dress(BlockState top, BlockState filler, BlockState deep, boolean snow) {
    }

    /** The dressing of column ({@code x}, {@code z}) whose top lies at {@code topY}; {@code reclaimed}: it was water. */
    Dress dress(int x, int z, int topY, boolean reclaimed) {
        Cell nearest = nearest(x, z);
        GroundPalette.Ground g = GroundPalette.pick(biome(x, topY, z), nearest == null ? null : nearest.sample(), reclaimed);
        BlockState top = state(g.top(), nearest == null ? null : nearest.top());
        return new Dress(top, state(g.filler(), nearest == null ? null : nearest.under()), state(g.deep(), null), g.snowLayer());
    }

    private @Nullable Cell nearest(int x, int z) {
        int reach = GroundPalette.SAMPLE_REACH;
        Cell best = null;
        int bestD = Integer.MAX_VALUE;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                int d = dx * dx + dz * dz;
                if (d > reach * reach || d >= bestD) continue;
                Cell c = cell(x + dx, z + dz);
                // ties: the lower x, then the lower z (the loop's order), the same on every run
                if (c.sample() == null) continue;
                best = c;
                bestD = d;
            }
        }
        return best;
    }

    private Cell cell(int x, int z) {
        int i = x - x0, j = z - z0;
        if (i < 0 || j < 0 || i >= grid.length || j >= grid[0].length) return Cell.NONE;
        Cell c = grid[i][j];
        if (c == null) grid[i][j] = c = read(x, z);
        return c;
    }

    private Cell read(int x, int z) {
        for (BoundingBox b : touched) {
            if (x >= b.minX() && x <= b.maxX() && z >= b.minZ() && z <= b.maxZ()) return Cell.NONE;
        }
        if (!level.hasChunk(x >> 4, z >> 4)) return Cell.NONE;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        boolean layer = false;
        for (int y = high; y >= low; y--) {
            BlockState s = level.getBlockState(at.set(x, y, z));
            if (s.isAir()) continue;
            if (s.is(Blocks.SNOW)) {
                layer = true;
                continue;
            }
            if (!s.getFluidState().isEmpty()) return Cell.NONE;
            if (s.is(BlockTags.LEAVES) || s.canBeReplaced()) {
                layer = false;
                continue;
            }
            GroundPalette.Material m = material(s);
            if (m == null) return Cell.NONE;
            BlockState under = level.getBlockState(at.set(x, y - 1, z));
            GroundPalette.Material u = material(under);
            boolean snow = layer || m == GroundPalette.Material.SNOW_BLOCK || snows(x, y + 1, z);
            return new Cell(new GroundPalette.Sample(m, u, snow), s, u == null ? null : under);
        }
        return Cell.NONE;
    }

    private boolean snows(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        return level.getBiome(pos).value().coldEnoughToSnow(pos);
    }

    /** The biome's kind at a column and whether it snows on its top. */
    GroundPalette.Biome biome(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y + 1, z);
        Holder<Biome> b = level.getBiome(pos);
        return new GroundPalette.Biome(base(b), b.value().coldEnoughToSnow(pos));
    }

    static GroundPalette.Base base(Holder<Biome> b) {
        if (b.is(Biomes.STONY_SHORE)) return GroundPalette.Base.STONY_SHORE;
        if (b.is(BiomeTags.IS_BEACH)) return GroundPalette.Base.BEACH;
        if (b.is(BiomeTags.IS_BADLANDS)) return GroundPalette.Base.BADLANDS;
        if (b.is(Biomes.DESERT) || b.is(C_DESERT)) return GroundPalette.Base.DESERT;
        if (b.is(BiomeTags.IS_JUNGLE) || b.is(Biomes.SWAMP) || b.is(Biomes.MANGROVE_SWAMP) || b.is(C_SWAMP)) return GroundPalette.Base.LUSH;
        return GroundPalette.Base.TEMPERATE;
    }

    /** The palette material of a block, or null when it is no ground a pad copies. */
    static @Nullable GroundPalette.Material material(BlockState s) {
        if (s.is(Blocks.GRASS_BLOCK)) return GroundPalette.Material.GRASS;
        if (s.is(Blocks.PODZOL)) return GroundPalette.Material.PODZOL;
        if (s.is(Blocks.MYCELIUM)) return GroundPalette.Material.MYCELIUM;
        if (s.is(Blocks.MUD) || s.is(Blocks.MUDDY_MANGROVE_ROOTS)) return GroundPalette.Material.MUD;
        if (s.is(Blocks.DIRT) || s.is(Blocks.COARSE_DIRT) || s.is(Blocks.ROOTED_DIRT) || s.is(Blocks.DIRT_PATH) || s.is(Blocks.FARMLAND)) {
            return GroundPalette.Material.DIRT;
        }
        if (s.is(Blocks.RED_SAND)) return GroundPalette.Material.RED_SAND;
        if (s.is(BlockTags.SAND)) return GroundPalette.Material.SAND;
        if (s.is(Blocks.SANDSTONE)) return GroundPalette.Material.SANDSTONE;
        if (s.is(Blocks.RED_SANDSTONE)) return GroundPalette.Material.RED_SANDSTONE;
        if (s.is(Blocks.GRAVEL)) return GroundPalette.Material.GRAVEL;
        if (s.is(Blocks.CLAY)) return GroundPalette.Material.CLAY;
        if (s.is(Blocks.SNOW_BLOCK) || s.is(Blocks.POWDER_SNOW)) return GroundPalette.Material.SNOW_BLOCK;
        if (s.is(BlockTags.TERRACOTTA)) return GroundPalette.Material.TERRACOTTA;
        if (s.is(BlockTags.BASE_STONE_OVERWORLD)) return GroundPalette.Material.STONE;
        return null;
    }

    /** The block of a material: {@code sampled} when it is that material (a coloured terracotta, granite), else its default. */
    static BlockState state(GroundPalette.Material m, @Nullable BlockState sampled) {
        if (sampled != null && material(sampled) == m && !sampled.is(Blocks.POWDER_SNOW) && !sampled.is(Blocks.DIRT_PATH)
                && !sampled.is(Blocks.FARMLAND) && !sampled.is(Blocks.MUDDY_MANGROVE_ROOTS)) {
            return sampled.getBlock().defaultBlockState();
        }
        return switch (m) {
            case GRASS -> Blocks.GRASS_BLOCK.defaultBlockState();
            case DIRT -> Blocks.DIRT.defaultBlockState();
            case PODZOL -> Blocks.PODZOL.defaultBlockState();
            case MYCELIUM -> Blocks.MYCELIUM.defaultBlockState();
            case MUD -> Blocks.MUD.defaultBlockState();
            case SAND -> Blocks.SAND.defaultBlockState();
            case RED_SAND -> Blocks.RED_SAND.defaultBlockState();
            case SANDSTONE -> Blocks.SANDSTONE.defaultBlockState();
            case RED_SANDSTONE -> Blocks.RED_SANDSTONE.defaultBlockState();
            case GRAVEL -> Blocks.GRAVEL.defaultBlockState();
            case CLAY -> Blocks.CLAY.defaultBlockState();
            case STONE -> Blocks.STONE.defaultBlockState();
            case SNOW_BLOCK -> Blocks.SNOW_BLOCK.defaultBlockState();
            case TERRACOTTA -> Blocks.TERRACOTTA.defaultBlockState();
        };
    }
}
