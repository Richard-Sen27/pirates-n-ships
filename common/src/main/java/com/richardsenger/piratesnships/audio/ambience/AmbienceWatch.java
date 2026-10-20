package com.richardsenger.piratesnships.audio.ambience;

import com.richardsenger.piratesnships.mob.village.VillageResident;
import com.richardsenger.piratesnships.platform.Services;
import com.richardsenger.piratesnships.world.port.Port;
import com.richardsenger.piratesnships.world.port.PortRegistry;
import com.richardsenger.piratesnships.world.wreck.WreckKeys;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Server side of the coast and tavern ambience (AUD2): every {@link #INTERVAL_TICKS} ticks it looks at each player's
 * surroundings (the nearest open sea water, a registered port within {@link #PORT_RANGE}, a wreck within
 * {@link #WRECK_CHUNKS} chunks, the village tavern or inn piece within reach and the villagers in it) and sends an
 * {@link AmbiencePayload} when that changed. Only loaded chunks are read; nothing is generated or loaded for it.
 */
public final class AmbienceWatch {

    public static final int INTERVAL_TICKS = 40;
    /** Blocks from a port's bounds within which its gulls are heard. */
    public static final int PORT_RANGE = 96;
    /** Chunks around the player searched for a wreck. */
    public static final int WRECK_CHUNKS = 3;

    private static final List<int[]> PROBES = SeagullRules.probeOffsets(SeagullRules.MAX_RANGE);
    private static final Map<UUID, AmbiencePayload> SENT = new HashMap<>();
    private static long ticks;

    private AmbienceWatch() {
    }

    public static void onServerTick(MinecraftServer server) {
        if (++ticks % INTERVAL_TICKS != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            AmbiencePayload now = observe(player);
            if (now.equals(SENT.get(player.getUUID()))) continue;
            SENT.put(player.getUUID(), now);
            Services.NETWORK.sendToPlayer(player, now);
        }
    }

    public static void onLogout(ServerPlayer player) {
        SENT.remove(player.getUUID());
    }

    public static void onServerStopped() {
        SENT.clear();
        ticks = 0;
    }

    /** What {@code player}'s surroundings are now. */
    public static AmbiencePayload observe(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        BlockPos at = player.blockPosition();
        Optional<TavernRoom> room = tavern(level, at, player.getX(), player.getY(), player.getZ());
        int residents = room.map(r -> level.getEntitiesOfClass(VillageResident.class,
                new AABB(r.minX(), r.minY(), r.minZ(), r.maxX() + 1, r.maxY() + 1, r.maxZ() + 1), VillageResident::isAlive).size()).orElse(0);
        return new AmbiencePayload((float) seaDistance(level, at), nearPort(level, player), nearWreck(level, at), room, residents);
    }

    /** Horizontal blocks to the nearest probed open sea column, -1 for none in range. */
    public static double seaDistance(ServerLevel level, BlockPos at) {
        int sea = level.getSeaLevel();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int[] o : PROBES) {
            int x = at.getX() + o[0], z = at.getZ() + o[1];
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            if (level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) != sea) continue; // open water: nothing on it
            p.set(x, sea - 1, z);
            FluidState fluid = level.getFluidState(p);
            if (!fluid.is(FluidTags.WATER) || !fluid.isSource()) continue;
            Holder<Biome> biome = level.getBiome(p);
            if (!biome.is(BiomeTags.IS_OCEAN) && !biome.is(BiomeTags.IS_DEEP_OCEAN) && !biome.is(BiomeTags.IS_BEACH)) continue;
            return Math.sqrt(o[0] * (double) o[0] + o[1] * (double) o[1]);
        }
        return -1;
    }

    static boolean nearPort(ServerLevel level, ServerPlayer player) {
        for (Port port : PortRegistry.get(level.getServer()).index().all()) {
            if (!port.dimension().equals(level.dimension())) continue;
            if (outside(port.box(), player.getX(), player.getZ()) <= PORT_RANGE) return true;
        }
        return false;
    }

    /** Horizontal blocks from (x, z) to the box (0 inside). */
    static double outside(BoundingBox box, double x, double z) {
        double dx = Math.max(Math.max(box.minX() - x, 0), x - (box.maxX() + 1));
        double dz = Math.max(Math.max(box.minZ() - z, 0), z - (box.maxZ() + 1));
        return Math.sqrt(dx * dx + dz * dz);
    }

    static boolean nearWreck(ServerLevel level, BlockPos at) {
        Structure wreck = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(WreckKeys.WRECK);
        if (wreck == null) return false;
        int cx = at.getX() >> 4, cz = at.getZ() >> 4;
        for (int dx = -WRECK_CHUNKS; dx <= WRECK_CHUNKS; dx++) {
            for (int dz = -WRECK_CHUNKS; dz <= WRECK_CHUNKS; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                if (chunk == null) continue;
                var refs = chunk.getReferencesForStructure(wreck);
                if (!refs.isEmpty()) return true;
            }
        }
        return false;
    }

    /**
     * The village tavern or inn piece the point is in or within {@link TavernRoom#MUFFLE_RANGE} of, nearest first;
     * read from the structure starts the player's chunk refers to.
     */
    static Optional<TavernRoom> tavern(ServerLevel level, BlockPos at, double x, double y, double z) {
        if (level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null) return Optional.empty();
        TavernRoom best = null;
        double bestOut = Double.MAX_VALUE;
        for (StructureStart start : level.structureManager().startsForStructure(new ChunkPos(at), s -> true)) {
            for (StructurePiece piece : start.getPieces()) {
                if (!(piece instanceof PoolElementStructurePiece p) || !TavernRoom.isTavern(p.getElement().toString())) continue;
                TavernRoom room = room(p.getBoundingBox());
                double out = room.outside(x, y, z);
                if (out <= TavernRoom.MUFFLE_RANGE && out < bestOut) {
                    best = room;
                    bestOut = out;
                }
            }
        }
        return Optional.ofNullable(best);
    }

    static TavernRoom room(BoundingBox b) {
        return new TavernRoom(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
    }

    /** The state last sent to {@code player} (tests), or null. */
    static @Nullable AmbiencePayload sent(UUID player) {
        return SENT.get(player);
    }
}
