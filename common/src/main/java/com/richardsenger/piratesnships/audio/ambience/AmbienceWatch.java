package com.richardsenger.piratesnships.audio.ambience;

import com.richardsenger.piratesnships.mob.village.VillageResident;
import com.richardsenger.piratesnships.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Server side of the tavern ambience (AUD2): every {@link #INTERVAL_TICKS} ticks it looks for the village tavern or inn
 * piece within reach of each player and the villagers in it, and sends an {@link AmbiencePayload} when that changed.
 * Only loaded chunks are read. (MOB8 removed the sea, port and wreck probes of the old gull loop: the gulls are
 * {@code mob.seagull.Seagull}s now.)
 */
public final class AmbienceWatch {

    public static final int INTERVAL_TICKS = 40;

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
        return new AmbiencePayload(room, residents);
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
