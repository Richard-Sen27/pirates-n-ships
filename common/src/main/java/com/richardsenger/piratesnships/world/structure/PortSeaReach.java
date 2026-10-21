package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.world.WorldConfig;
import com.richardsenger.piratesnships.worldsim.lane.SeaReach;
import com.richardsenger.piratesnships.worldsim.voyage.VoyageConfig;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * WG8 (design.md §10 "Ports only on water that reaches the sea"): the site search's {@link SiteScore.OpenSea} in world
 * generation. A port's water must connect to the open sea as a lane search would see it ({@link SeaReach}): first the
 * lanes' local search on the 8-block cells with {@code lanes.min_cells} (a closed water ends there, as a lane between
 * two ports on it would), then LANE2's coarse survey (64-block height cells at {@code voyages.lane_min_depth} on the
 * generator's noise, open sea where the biome map is ocean all round) within {@code world.ports.sea_reach_cells}
 * steps; a coarse flood that expands {@code sea_check_budget} cells counts as connected. Nothing is loaded or generated.
 *
 * <p>Structure starts are searched on several worker threads at once: each thread keeps its own grids (their caches
 * are not thread-safe, bounded at {@link #MAX_ENTRIES} entries each), and the verdicts per coarse cell are shared by all
 * threads of one generator ({@link SeaReach.Verdicts}), so a water is flooded once however many sites stand on it.
 *
 * <p>With {@code sea_connected_only} off, or on a generator without noise (a flat world, another mod's generator), every
 * water reaches the sea ({@link SiteScore.OpenSea#ANY}).
 */
public final class PortSeaReach implements SiteScore.OpenSea {

    /** Entries per cache (each thread's grids, the shared verdicts) before it is dropped. */
    static final int MAX_ENTRIES = 200_000;

    /** A generator that delegates to a noise generator (the GameTests' cached one, {@link SeedTerrain}). */
    interface NoiseBacked {
        NoiseBasedChunkGenerator noise();
    }

    private record Settings(int minDepth, int endpointRadius, int localBudget, int reach, int budget) {
    }

    /** The coarse and the local phase's shared verdicts of one generator and settings. */
    private record Shared(SeaReach.Verdicts coarse, SeaReach.Verdicts local) {
    }

    /** One thread's check: the generator state and settings it was built for. */
    private record Local(RandomState random, ChunkGenerator generator, BiomeSource biomes, Settings settings, SeaReach reach) {
    }

    private static final ThreadLocal<Local> LOCAL = new ThreadLocal<>();
    private static final Map<RandomState, Map<Settings, Shared>> SHARED = Collections.synchronizedMap(new WeakHashMap<>());

    private final SeaReach reach;
    private int rejected;
    private SeaReach.Verdict lastRejection;

    private PortSeaReach(SeaReach reach) {
        this.reach = reach;
    }

    /** The check for one site search in {@code context} (not shared between threads), or {@link #ANY}. */
    public static SiteScore.OpenSea of(Structure.GenerationContext context) {
        if (!WorldConfig.PORTS_SEA_CONNECTED_ONLY.get()) return ANY;
        ChunkGenerator generator = context.chunkGenerator();
        NoiseBasedChunkGenerator noise = generator instanceof NoiseBasedChunkGenerator n ? n
                : generator instanceof NoiseBacked b ? b.noise() : null;
        if (noise == null) return ANY;
        Settings settings = new Settings(VoyageConfig.LANE_MIN_DEPTH.get(), VoyageConfig.ENDPOINT_RADIUS_CELLS.get(),
                VoyageConfig.MIN_CELLS.get(), WorldConfig.PORTS_SEA_REACH_CELLS.get(), WorldConfig.PORTS_SEA_CHECK_BUDGET.get());
        RandomState random = context.randomState();
        Local local = LOCAL.get();
        if (local == null || local.random() != random || local.generator() != generator || local.biomes() != context.biomeSource()
                || !local.settings().equals(settings)) {
            Shared shared;
            synchronized (SHARED) {
                shared = SHARED.computeIfAbsent(random, r -> new HashMap<>())
                        .computeIfAbsent(settings, s -> new Shared(new SeaReach.Verdicts(MAX_ENTRIES), new SeaReach.Verdicts(MAX_ENTRIES)));
            }
            SeaReach check = SeaReach.onNoise(noise, context.biomeSource(), random, settings.minDepth(), settings.endpointRadius(),
                    settings.localBudget(), settings.reach(), settings.budget(), shared.coarse(), shared.local(), MAX_ENTRIES);
            local = new Local(random, generator, context.biomeSource(), settings, check);
            LOCAL.set(local);
        }
        return new PortSeaReach(local.reach());
    }

    /** The check of {@code context} as {@link #of}, or null when it is {@link #ANY}. */
    static PortSeaReach orNull(SiteScore.OpenSea openSea) {
        return openSea instanceof PortSeaReach p ? p : null;
    }

    @Override
    public boolean reaches(int x, int z) {
        SeaReach.Result r = reach.check(x, z);
        if (!r.connected()) {
            rejected++;
            lastRejection = r.verdict();
        }
        return r.connected();
    }

    /** Sides this check turned down so far. */
    int rejected() {
        return rejected;
    }

    /** Why the last side was turned down (null: none was). */
    SeaReach.Verdict lastRejection() {
        return lastRejection;
    }
}
