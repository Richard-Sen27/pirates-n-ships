package com.richardsenger.piratesnships.world.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;

import java.util.List;

/**
 * STR12c: the stone mole stands on the sea floor (design.md §10.1 "Where the lighthouse stands"). The way PIER1's
 * {@link PileFootings} carries a pier's piles down, but solid: run by {@code PortStructure.afterPlace} per chunk after the
 * basins are carved, every column of a mole (and of the lighthouse on its tip, {@link ShoreBuildings#onMole}) whose
 * lowest row holds a block over water is filled from under that row down to the first solid block, stone bricks on the
 * box's faces and cobblestone (now and then mossy) inside, so the mole and the tower's plinth rise from the floor as one
 * mass. At most {@link PileFootings#MAX_DEPTH} blocks; only columns inside the chunk being placed.
 */
public final class MoleFootings {

    private MoleFootings() {
    }

    /** Whether {@code piece} is carried down: a mole, or a lighthouse on a mole's tip. */
    public static boolean applies(StructurePiece piece, List<StructurePiece> pieces) {
        return ShoreBuildings.isMole(piece) || ShoreBuildings.onMole(piece, pieces);
    }

    /** Carries the moles of {@code pieces} inside {@code chunkBox} down to the floor; returns the blocks placed. */
    public static int extend(WorldGenLevel level, BoundingBox chunkBox, List<StructurePiece> pieces) {
        int placed = 0;
        for (StructurePiece piece : pieces) {
            if (!piece.getBoundingBox().intersects(chunkBox) || !applies(piece, pieces)) continue;
            BoundingBox box = piece.getBoundingBox();
            for (int x = Math.max(box.minX(), chunkBox.minX()); x <= Math.min(box.maxX(), chunkBox.maxX()); x++) {
                for (int z = Math.max(box.minZ(), chunkBox.minZ()); z <= Math.min(box.maxZ(), chunkBox.maxZ()); z++) {
                    boolean face = x == box.minX() || x == box.maxX() || z == box.minZ() || z == box.maxZ();
                    placed += column(level, new BlockPos(x, box.minY(), z), face);
                }
            }
        }
        return placed;
    }

    /** One column under {@code foot} (the piece's lowest row); 0 when that row is empty or stands on ground. */
    static int column(WorldGenLevel level, BlockPos foot, boolean face) {
        BlockState bottom = level.getBlockState(foot);
        if (bottom.isAir() || NaturalGround.isFluid(bottom)) return 0;
        int min = Math.max(level.getMinBuildHeight(), foot.getY() - PileFootings.MAX_DEPTH);
        int n = 0;
        for (int y = foot.getY() - 1; y >= min; y--) {
            BlockPos at = new BlockPos(foot.getX(), y, foot.getZ());
            BlockState here = level.getBlockState(at);
            if (!here.isAir() && !NaturalGround.isFluid(here) && !here.canBeReplaced()) break;
            level.setBlock(at, block(foot.getX(), y, foot.getZ(), face), Block.UPDATE_CLIENTS);
            n++;
        }
        return n;
    }

    /** The fill: stone bricks (a few mossy) on the faces, cobblestone (a few mossy) inside; fixed by the position. */
    static BlockState block(int x, int y, int z, boolean face) {
        int h = Math.floorMod(x * 73856093 ^ y * 19349663 ^ z * 83492791, 100);
        if (face) return (h < 30 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS).defaultBlockState();
        return (h < 25 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState();
    }
}
