package com.richardsenger.piratesnships.world.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

import java.util.List;

/**
 * The ponds a port's plan fills (STR20, {@link StreetWater}, {@link PondRule}): a structure piece holding the pond's
 * columns and each one's water top, placed right after the start so the streets' trail bed and the buildings' pads find
 * ground there. Each column inside the chunk being placed has its water (and its water plants, a lily pad on it) from the
 * top down to the floor replaced with the land's ground ({@link GroundPalette} by the biome: grass over dirt inland, sand
 * on beaches, under a snow layer where it snows), the top row level with the water's surface, dressed like an apron.
 * Never a street block: the piece only writes where water or a water plant stands. The columns move with the piece.
 */
public final class GroundFillPiece extends StructurePiece {

    private long[] columns;
    private final int[] tops;

    public GroundFillPiece(List<Long> columns, List<Integer> tops) {
        super(PortStructures.GROUND_FILL.get(), 0, box(columns, tops));
        this.columns = columns.stream().mapToLong(Long::longValue).toArray();
        this.tops = tops.stream().mapToInt(Integer::intValue).toArray();
    }

    public GroundFillPiece(StructurePieceSerializationContext context, CompoundTag tag) {
        super(PortStructures.GROUND_FILL.get(), tag);
        this.columns = tag.getLongArray("columns");
        this.tops = tag.getIntArray("tops");
    }

    private static BoundingBox box(List<Long> columns, List<Integer> tops) {
        int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        int minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;
        for (int i = 0; i < columns.size(); i++) {
            int x = PondRule.x(columns.get(i)), z = PondRule.z(columns.get(i));
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minZ = Math.min(minZ, z);
            maxZ = Math.max(maxZ, z);
            minY = Math.min(minY, tops.get(i));
            maxY = Math.max(maxY, tops.get(i));
        }
        return new BoundingBox(minX, minY, minZ, maxX, maxY, maxZ);
    }

    /** The pond's columns (packed, {@link PondRule#column}). */
    public long[] columns() {
        return columns.clone();
    }

    /** Each column's water top. */
    public int[] tops() {
        return tops.clone();
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putLongArray("columns", columns);
        tag.putIntArray("tops", tops);
    }

    @Override
    public void move(int x, int y, int z) {
        super.move(x, y, z);
        for (int i = 0; i < columns.length; i++) {
            columns[i] = PondRule.column(PondRule.x(columns[i]) + x, PondRule.z(columns[i]) + z);
            tops[i] += y;
        }
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
                            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pivot) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < columns.length; i++) {
            int x = PondRule.x(columns[i]), z = PondRule.z(columns[i]);
            if (x < chunkBox.minX() || x > chunkBox.maxX() || z < chunkBox.minZ() || z > chunkBox.maxZ()) continue;
            fill(level, at, x, z, tops[i]);
        }
    }

    /** Fills one column's water from {@code top} down; the blocks changed. */
    static int fill(WorldGenLevel level, BlockPos.MutableBlockPos at, int x, int z, int top) {
        BlockPos above = new BlockPos(x, top + 1, z);
        Holder<Biome> biome = level.getBiome(above);
        boolean snowy = biome.value().coldEnoughToSnow(above);
        GroundPalette.Ground g = GroundPalette.pick(new GroundPalette.Biome(PadGround.base(biome), snowy), null, false);
        BlockState surface = PadGround.state(g.top(), null);
        BlockState filler = PadGround.state(g.filler(), null);
        BlockState deep = PadGround.state(g.deep(), null);
        int n = 0;
        // a lily pad or snow on the water goes
        BlockState over = level.getBlockState(at.set(x, top + 1, z));
        if (over.is(Blocks.LILY_PAD) || over.is(Blocks.SNOW)) {
            level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            over = Blocks.AIR.defaultBlockState();
        }
        for (int y = top; y > level.getMinBuildHeight(); y--) {
            BlockState s = level.getBlockState(at.set(x, y, z));
            if (!wet(s)) {
                // the pond's floor: grass buried under the fill becomes dirt
                if (y < top && s.is(Blocks.GRASS_BLOCK)) level.setBlock(at, Blocks.DIRT.defaultBlockState(), Block.UPDATE_CLIENTS);
                break;
            }
            BlockState put = y == top ? surface : top - y <= Terraform.FILLER_ROWS ? filler : deep;
            level.setBlock(at, put, Block.UPDATE_CLIENTS);
            n++;
        }
        // the snow of a snowy land on the filled top, where nothing stands
        if (n > 0 && g.snowLayer() && over.isAir()) {
            at.set(x, top + 1, z);
            BlockState layer = Blocks.SNOW.defaultBlockState();
            if (layer.canSurvive(level, at)) {
                level.setBlock(at, layer, Block.UPDATE_CLIENTS);
                BlockState under = level.getBlockState(at.below());
                if (under.hasProperty(net.minecraft.world.level.block.SnowyDirtBlock.SNOWY)) {
                    level.setBlock(at.below(), under.setValue(net.minecraft.world.level.block.SnowyDirtBlock.SNOWY, true), Block.UPDATE_CLIENTS);
                }
            }
        }
        return n;
    }

    /** Water, ice on it, or a plant standing in water (seagrass, kelp); never a waterlogged block a piece placed. */
    static boolean wet(BlockState s) {
        return s.is(Blocks.WATER) || s.is(Blocks.BUBBLE_COLUMN) || s.is(Blocks.SEAGRASS) || s.is(Blocks.TALL_SEAGRASS)
                || s.is(Blocks.KELP) || s.is(Blocks.KELP_PLANT)
                || s.is(BlockTags.ICE) && !s.is(Blocks.PACKED_ICE) && !s.is(Blocks.BLUE_ICE);
    }
}
