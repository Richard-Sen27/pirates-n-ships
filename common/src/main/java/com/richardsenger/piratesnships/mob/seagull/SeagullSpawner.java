package com.richardsenger.piratesnships.mob.seagull;

import com.richardsenger.piratesnships.mob.MobContent;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The seagulls' natural spawning (MOB8): every {@link SeagullSpawnRules#ATTEMPT_TICKS} ticks, for every player, each
 * anchor near them ({@link SeagullAnchors#near}) may get a flock by {@link SeagullSpawnRules#spawn}. The flock appears
 * over its home's water, 10 to 16 blocks up, and joins the anchor. Despawning is vanilla's (far from every player).
 */
public final class SeagullSpawner {

    /** Blocks around a home within which gulls of its anchor are counted. */
    private static final double ANCHOR_COUNT_RANGE = 160;

    private SeagullSpawner() {
    }

    public static void onServerTick(MinecraftServer server) {
        if (server.getTickCount() % SeagullSpawnRules.ATTEMPT_TICKS != 0 || !SeagullConfig.ENABLED.get()) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator()) continue;
            attempt(player.serverLevel(), player.position(), player.getRandom());
        }
    }

    /** One spawn attempt around {@code at}; returns the gulls added. */
    public static List<Seagull> attempt(ServerLevel level, Vec3 at, RandomSource random) {
        List<Seagull> added = new ArrayList<>();
        SeagullSpawnRules.Settings settings = SeagullConfig.spawnSettings();
        if (!settings.enabled()) return added;
        int nearPlayer = level.getEntitiesOfClass(Seagull.class, new AABB(at, at).inflate(SeagullSpawnRules.NEAR_PLAYER)).size();
        for (SeagullAnchor anchor : SeagullAnchors.near(level, at)) {
            int size = SeagullSpawnRules.spawn(settings, level.getDayTime(), level.getThunderLevel(1f), count(level, anchor),
                    nearPlayer + added.size(), random.nextDouble(), random.nextDouble());
            if (size > 0) added.addAll(spawnFlock(level, anchor, size, random));
        }
        return added;
    }

    /** The gulls of {@code anchor} around its home. */
    public static int count(ServerLevel level, SeagullAnchor anchor) {
        return level.getEntitiesOfClass(Seagull.class, new AABB(anchor.home(), anchor.home()).inflate(ANCHOR_COUNT_RANGE),
                g -> g.anchor() != null && g.anchor().key().equals(anchor.key())).size();
    }

    /** Spawns {@code size} gulls over {@code anchor}'s home and lets them join it. */
    public static List<Seagull> spawnFlock(ServerLevel level, SeagullAnchor anchor, int size, RandomSource random) {
        List<Seagull> out = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            Seagull gull = MobContent.SEAGULL.get().create(level);
            if (gull == null) continue;
            double a = random.nextDouble() * Math.PI * 2, r = random.nextDouble() * 8;
            Vec3 home = anchor.home();
            double x = home.x + Math.cos(a) * r, z = home.z + Math.sin(a) * r, y = home.y + 10 + random.nextDouble() * 6;
            if (!level.hasChunkAt(BlockPos.containing(x, y, z)) || !level.getBlockState(BlockPos.containing(x, y, z)).isAir()) continue;
            gull.moveTo(x, y, z, random.nextFloat() * 360f, 0);
            gull.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(x, y, z)), MobSpawnType.NATURAL, null);
            gull.setAnchor(anchor);
            if (level.addFreshEntity(gull)) out.add(gull);
        }
        return out;
    }
}
