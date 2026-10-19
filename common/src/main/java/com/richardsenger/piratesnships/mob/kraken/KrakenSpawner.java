package com.richardsenger.piratesnships.mob.kraken;

import com.richardsenger.piratesnships.hazards.HazardSpawner;
import com.richardsenger.piratesnships.hazards.HazardsConfig;
import com.richardsenger.piratesnships.hazards.SpawnRules;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Natural appearing of the kraken and the elder kraken (docs/design.md §12, K1a, KRK2), from the level tick, on the H1
 * hazards' schedule and site rules ({@link HazardSpawner}, {@link SpawnRules}): every
 * {@code hazards.spawn_check_interval_ticks}, one check per player at sea. The elder rolls first at
 * {@code hazards.kraken.elder_chance_per_day}, else the kraken at {@code chance_per_day}, both converted to the check
 * interval, ×{@code night_multiplier} at night and ×{@code thunder_multiplier} in a thunderstorm ({@link KrakenRules}).
 * In the deep ocean the chances are as given; in a regular ocean ({@code #minecraft:is_ocean}, not deep) they are
 * ×{@code ocean_chance_factor} when {@code ocean_spawns} is on. A hit tries a few spots
 * {@code hazards.spawn_min_distance}–{@code spawn_max_distance} blocks from the player and places the kraken under the
 * surface of the first open, loaded ocean column (deep ocean only when the player is in the deep ocean) with at least
 * {@code min_water_depth} blocks of water ({@code elder_min_water_depth} for the elder), kept apart from other krakens
 * ({@link KrakenRules#separated}). An elder that finds no spot leaves the check to the kraken's roll.
 */
public final class KrakenSpawner {

    static final int ATTEMPTS = 4;

    private KrakenSpawner() {
    }

    /** An open water column: its centre x/z, the water surface (top of the top water block) and its depth in blocks. */
    public record Column(double x, double surface, double z, int depth) { }

    /** The world as the spawner sees it (tests answer for a test area). */
    public interface Site {
        /** Where the player is: a deep ocean, a regular ocean, or neither (always under the open sky). */
        KrakenRules.Waters waters(ServerLevel level, Player player);

        /**
         * The open, loaded ocean column at x/z (a deep-ocean biome only when {@code deepOnly}), its depth counted up to
         * {@code maxDepth}; null when there is none.
         */
        @Nullable Column column(ServerLevel level, double x, double z, boolean deepOnly, int maxDepth);
    }

    /** The real world: the hazards' ocean tests for the player, a loaded ocean column of water for the spot. */
    public static final Site WORLD = new Site() {
        @Override
        public KrakenRules.Waters waters(ServerLevel level, Player player) {
            if (HazardSpawner.WORLD.inDeepOcean(level, player)) return KrakenRules.Waters.DEEP_OCEAN;
            return HazardSpawner.WORLD.atSea(level, player) ? KrakenRules.Waters.OCEAN : KrakenRules.Waters.NONE;
        }

        @Override
        public @Nullable Column column(ServerLevel level, double x, double z, boolean deepOnly, int maxDepth) {
            BlockPos column = BlockPos.containing(x, level.getSeaLevel(), z);
            if (!level.isPositionEntityTicking(column)) {
                // never load chunks for a kraken; and only where entities tick, so it moves at once and other
                // krakens' separation checks can see it: Level#getEntitiesOfClass skips entity sections that are not
                // accessible, so an entity added to a chunk that is loaded but not entity-loaded is invisible to
                // lookups (K1a: the spawner test missed such a kraken once in three runs)
                return null;
            }
            int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ());
            BlockPos surface = new BlockPos(column.getX(), top - 1, column.getZ());
            FluidState water = level.getFluidState(surface);
            if (!water.is(FluidTags.WATER) || !level.canSeeSky(surface.above())
                    || !level.getBiome(surface).is(deepOnly ? BiomeTags.IS_DEEP_OCEAN : BiomeTags.IS_OCEAN)) {
                return null;
            }
            return new Column(column.getX() + 0.5, top, column.getZ() + 0.5, depth(level, surface, maxDepth));
        }
    };

    /** Blocks of water from {@code surface} down (the surface block counts), at most {@code maxDepth}. */
    public static int depth(ServerLevel level, BlockPos surface, int maxDepth) {
        int d = 0;
        while (d < maxDepth && level.getFluidState(surface.below(d)).is(FluidTags.WATER)) d++;
        return d;
    }

    /** Level tick hook. */
    public static void onLevelTick(ServerLevel level) {
        int interval = HazardsConfig.SPAWN_CHECK_INTERVAL_TICKS.get();
        if (!SpawnRules.isCheckTick(level.getGameTime(), interval) || !HazardsConfig.KRAKEN_ENABLED.get()) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || player.isCreative()) {
                continue;
            }
            trySpawn(level, player, WORLD, level.getRandom());
        }
    }

    /** The deep-ocean chance per spawn check of the kraken, from the config and the world's time and weather. */
    public static double chancePerCheck(ServerLevel level) {
        return chancePerCheck(level, KrakenVariant.KRAKEN);
    }

    /** The deep-ocean chance per spawn check of {@code variant}, from the config and the world's time and weather. */
    public static double chancePerCheck(ServerLevel level, KrakenVariant variant) {
        double base = variant.elder() ? HazardsConfig.ELDER_KRAKEN_CHANCE_PER_DAY.get() : HazardsConfig.KRAKEN_CHANCE_PER_DAY.get();
        double day = KrakenRules.dayChance(base, level.isNight(), level.isThundering(),
                KrakenConfig.NIGHT_MULTIPLIER.get(), KrakenConfig.THUNDER_MULTIPLIER.get());
        return KrakenRules.perCheck(day, HazardsConfig.SPAWN_CHECK_INTERVAL_TICKS.get());
    }

    /** One spawn check for {@code player}; the new kraken (or elder), or null when none appeared. */
    public static @Nullable Kraken trySpawn(ServerLevel level, Player player, Site site, RandomSource random) {
        double elderRoll = random.nextDouble();
        double krakenRoll = random.nextDouble();
        if (!HazardsConfig.KRAKEN_ENABLED.get()) return null;
        double elderChance = chancePerCheck(level, KrakenVariant.ELDER);
        double krakenChance = chancePerCheck(level, KrakenVariant.KRAKEN);
        // the cheap tests first: a roll that misses even in the deep ocean never asks the world
        if (KrakenRules.pick(elderChance, elderRoll, krakenChance, krakenRoll) == null) return null;
        KrakenRules.Waters waters = site.waters(level, player);
        double factor = KrakenRules.watersFactor(waters, HazardsConfig.KRAKEN_OCEAN_SPAWNS.get(), HazardsConfig.KRAKEN_OCEAN_CHANCE_FACTOR.get());
        if (factor <= 0) return null;
        KrakenVariant picked = KrakenRules.pick(elderChance * factor, elderRoll, krakenChance * factor, krakenRoll);
        if (picked == KrakenVariant.ELDER) {
            Kraken elder = place(level, player, site, random, waters, KrakenVariant.ELDER);
            if (elder != null) return elder;
            picked = krakenRoll < krakenChance * factor ? KrakenVariant.KRAKEN : null;
        }
        return picked == null ? null : place(level, player, site, random, waters, picked);
    }

    /** Tries {@link #ATTEMPTS} spots for a kraken of {@code variant}; the new kraken or null. */
    private static @Nullable Kraken place(ServerLevel level, Player player, Site site, RandomSource random, KrakenRules.Waters waters,
                                         KrakenVariant variant) {
        double separation = KrakenConfig.MIN_SEPARATION.get();
        double elderSeparation = HazardsConfig.ELDER_KRAKEN_MIN_SEPARATION.get();
        if (!separated(level, player.position(), variant, separation, elderSeparation)) return null;
        int minDepth = variant.elder() ? HazardsConfig.ELDER_KRAKEN_MIN_WATER_DEPTH.get() : KrakenConfig.MIN_WATER_DEPTH.get();
        double lurk = KrakenConfig.stats(variant).lurkDepth();
        for (int i = 0; i < ATTEMPTS; i++) {
            double[] off = SpawnRules.offset(random.nextDouble(), random.nextDouble(),
                    HazardsConfig.SPAWN_MIN_DISTANCE.get(), HazardsConfig.SPAWN_MAX_DISTANCE.get());
            Column c = site.column(level, player.getX() + off[0], player.getZ() + off[1], waters == KrakenRules.Waters.DEEP_OCEAN, minDepth);
            if (c == null) continue;
            double depth = KrakenRules.placeDepth(c.depth(), minDepth, lurk);
            if (Double.isNaN(depth)) continue;
            Vec3 at = new Vec3(c.x(), c.surface() - depth, c.z());
            if (separated(level, at, variant, separation, elderSeparation)) {
                return spawn(level, at, MobSpawnType.EVENT, variant);
            }
        }
        return null;
    }

    /** Whether a kraken of {@code variant} may appear at {@code at} ({@link KrakenRules#separated}). */
    private static boolean separated(ServerLevel level, Vec3 at, KrakenVariant variant, double separation, double elderSeparation) {
        double range = Math.max(separation, elderSeparation);
        double kraken = Double.POSITIVE_INFINITY, elder = Double.POSITIVE_INFINITY;
        if (range > 0) {
            for (Kraken k : level.getEntitiesOfClass(Kraken.class, new AABB(at, at).inflate(range), Kraken::isAlive)) {
                double d = k.position().distanceTo(at);
                if (k.variant().elder()) elder = Math.min(elder, d);
                else kraken = Math.min(kraken, d);
            }
        }
        return KrakenRules.separated(variant, kraken, elder, separation, elderSeparation);
    }

    /** Distance from {@code at} to the nearest loaded kraken (either variant) within {@code range}, or infinity. */
    public static double nearestKraken(ServerLevel level, Vec3 at, double range) {
        if (range <= 0) return Double.POSITIVE_INFINITY;
        double best = Double.POSITIVE_INFINITY;
        for (Kraken k : level.getEntitiesOfClass(Kraken.class, new AABB(at, at).inflate(range), Kraken::isAlive)) {
            best = Math.min(best, k.position().distanceTo(at));
        }
        return best;
    }

    /** Places a kraken with its feet at {@code at}; null if the level refused it. */
    public static @Nullable Kraken spawn(ServerLevel level, Vec3 at, MobSpawnType reason) {
        return spawn(level, at, reason, KrakenVariant.KRAKEN);
    }

    /** Places a kraken of {@code variant} with its feet at {@code at}; null if the level refused it. */
    public static @Nullable Kraken spawn(ServerLevel level, Vec3 at, MobSpawnType reason, KrakenVariant variant) {
        Kraken k = KrakenContent.KRAKEN.get().create(level);
        if (k == null) return null;
        k.moveTo(at.x, at.y, at.z, level.getRandom().nextFloat() * 360f, 0f);
        k.setVariant(variant);
        k.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), reason, null);
        return level.addFreshEntity(k) ? k : null;
    }
}
