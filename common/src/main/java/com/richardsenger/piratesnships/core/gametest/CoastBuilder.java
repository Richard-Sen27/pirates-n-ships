package com.richardsenger.piratesnships.core.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.lighting.LevelLightEngine;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Builds a GameTest's terrain (a beach, a coast) fast (TST3). The layout tests built their 160 by 160 beaches with
 * {@code Level#setBlock}, about 280,000 calls, each with its neighbour shape updates, a light check task, a client
 * send and the placed block's own {@code onPlace} (a scheduled tick for every water and sand block); a batch of three
 * such tests took two to three minutes. This writes the blocks straight into the chunk sections and then does, once
 * per chunk, what those calls did per block:
 *
 * <ul>
 *     <li>the heightmaps are primed again and the chunk's sky light sources refilled;</li>
 *     <li>a section that turned from air to blocks (or back) is told to the light engine, and one light check per
 *     column at its topmost written block lets the sky light engine redo the whole column (it recomputes the column
 *     below a changed source);</li>
 *     <li>the chunk is marked unsaved and sent again to the players watching it.</li>
 * </ul>
 *
 * <p>What it leaves out, on purpose: neighbour shape updates and {@code onPlace}/{@code onRemove} (no scheduled fluid
 * or falling ticks; a test's blocks stand as written, as they did for the tests that run in a single tick), block
 * light changes away from the column's top (terrain blocks give no light), and block entities and points of interest
 * (refused: only plain terrain blocks go through here). The blocks written are exactly those the shape gives.
 */
public final class CoastBuilder {

    /** The block at a position relative to the build's origin, or null to leave it as it is. */
    @FunctionalInterface
    public interface Shape {
        @Nullable
        BlockState at(int x, int y, int z);
    }

    /**
     * Rows a terrain shape whose top varies by column may need from the arena's floor ({@code fill}'s {@code sizeY}
     * for such shapes: the shape answers null above each column's top, and the rows above the level are skipped).
     */
    public static final int TALL = 96;

    private CoastBuilder() {
    }

    /**
     * Writes {@code shape} over the box of {@code sizeX} by {@code sizeY} by {@code sizeZ} blocks whose low corner is
     * the test's relative {@code (0, minY, 0)}. The test must not be rotated. Returns the number of blocks written.
     */
    public static int fill(GameTestHelper helper, int minY, int sizeX, int sizeY, int sizeZ, Shape shape) {
        if (helper.getTestRotation() != Rotation.NONE) throw new IllegalStateException("CoastBuilder needs an unrotated test");
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        return fill(helper.getLevel(), origin.offset(0, minY, 0), sizeX, sizeY, sizeZ,
                (x, y, z) -> shape.at(x, y + minY, z));
    }

    /**
     * Writes {@code shape} (relative to {@code origin}) over {@code sizeX} by {@code sizeY} by {@code sizeZ} blocks from
     * {@code origin}, chunk by chunk, in loaded chunks. Returns the number of blocks written.
     */
    public static int fill(ServerLevel level, BlockPos origin, int sizeX, int sizeY, int sizeZ, Shape shape) {
        int minX = origin.getX();
        int minY = origin.getY();
        int minZ = origin.getZ();
        int maxX = minX + sizeX - 1;
        int maxY = minY + sizeY - 1;
        int maxZ = minZ + sizeZ - 1;
        LevelLightEngine light = level.getChunkSource().getLightEngine();
        int written = 0;
        for (int cx = SectionPos.blockToSectionCoord(minX); cx <= SectionPos.blockToSectionCoord(maxX); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(minZ); cz <= SectionPos.blockToSectionCoord(maxZ); cz++) {
                written += fillChunk(level, light, level.getChunk(cx, cz), origin, minX, minY, minZ, maxX, maxY, maxZ, shape);
            }
        }
        return written;
    }

    private static int fillChunk(ServerLevel level, LevelLightEngine light, LevelChunk chunk, BlockPos origin,
                                 int minX, int minY, int minZ, int maxX, int maxY, int maxZ, Shape shape) {
        int x0 = Math.max(minX, chunk.getPos().getMinBlockX());
        int x1 = Math.min(maxX, chunk.getPos().getMaxBlockX());
        int z0 = Math.max(minZ, chunk.getPos().getMinBlockZ());
        int z1 = Math.min(maxZ, chunk.getPos().getMaxBlockZ());
        int y0 = Math.max(minY, level.getMinBuildHeight());
        int y1 = Math.min(maxY, level.getMaxBuildHeight() - 1);
        if (x0 > x1 || z0 > z1 || y0 > y1) return 0;
        int firstSection = chunk.getSectionIndex(y0);
        int lastSection = chunk.getSectionIndex(y1);
        boolean[] wasAir = new boolean[lastSection - firstSection + 1];
        for (int i = firstSection; i <= lastSection; i++) wasAir[i - firstSection] = chunk.getSection(i).hasOnlyAir();

        int written = 0;
        int[] top = new int[16 * 16];
        java.util.Arrays.fill(top, Integer.MIN_VALUE);
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                for (int y = y0; y <= y1; y++) {
                    BlockState state = shape.at(x - origin.getX(), y - origin.getY(), z - origin.getZ());
                    if (state == null) continue;
                    if (state.hasBlockEntity()) throw new IllegalArgumentException("CoastBuilder writes terrain only, not " + state);
                    LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
                    BlockState old = section.setBlockState(x & 15, y & 15, z & 15, state, false);
                    if (old == state) continue;
                    if (old.hasBlockEntity()) chunk.removeBlockEntity(new BlockPos(x, y, z));
                    written++;
                    top[(x & 15) * 16 + (z & 15)] = y;
                }
            }
        }
        if (written == 0) return 0;

        Set<Heightmap.Types> types = EnumSet.noneOf(Heightmap.Types.class);
        for (Map.Entry<Heightmap.Types, Heightmap> e : chunk.getHeightmaps()) types.add(e.getKey());
        Heightmap.primeHeightmaps(chunk, types);
        chunk.initializeLightSources();
        for (int i = firstSection; i <= lastSection; i++) {
            boolean air = chunk.getSection(i).hasOnlyAir();
            if (air != wasAir[i - firstSection]) {
                light.updateSectionStatus(SectionPos.of(chunk.getPos(), chunk.getSectionYFromSectionIndex(i)), air);
            }
        }
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < top.length; i++) {
            if (top[i] == Integer.MIN_VALUE) continue;
            light.checkBlock(pos.set(chunk.getPos().getMinBlockX() + i / 16, top[i], chunk.getPos().getMinBlockZ() + i % 16));
        }
        chunk.setUnsaved(true);
        var players = level.getChunkSource().chunkMap.getPlayers(chunk.getPos(), false);
        if (!players.isEmpty()) {
            var packet = new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null);
            for (ServerPlayer player : players) player.connection.send(packet);
        }
        return written;
    }

    /**
     * The layout tests' straight beach on an unrotated test of {@code size} by {@code size}: stone under the sea (rows
     * 1 to 4), water up to the sea surface {@code seaY}, sand from row 1 to one above the sea surface from {@code shoreZ}
     * on (the land), and a stone rim round the sea (x 0, x {@code size - 1}, z 0) that keeps the water in. The water is
     * written with the rest: nothing flows while the blocks are written, since no block is updated.
     */
    public static int straightBeach(GameTestHelper helper, int size, int shoreZ, int seaY) {
        BlockState stone = Blocks.STONE.defaultBlockState();
        BlockState water = Blocks.WATER.defaultBlockState();
        BlockState sand = Blocks.SAND.defaultBlockState();
        return fill(helper, 1, size, seaY + 1, size, (x, y, z) -> {
            boolean sea = z < shoreZ;
            boolean rim = x == 0 || x == size - 1 || z == 0;
            return sea ? (y <= 4 || (rim && y <= seaY) ? stone : y <= seaY ? water : null) : sand;
        });
    }
}
