package com.richardsenger.piratesnships.mob.seagull;

import com.richardsenger.piratesnships.core.config.ConfigSection;
import com.richardsenger.piratesnships.core.config.ConfigValue;
import com.richardsenger.piratesnships.mob.MobConfig;

/**
 * Server config section {@code mobs.seagulls} (MOB8, docs/design.md "Real seagulls"): the seagull's toggle (which since
 * MOB8 is also the gull sounds' toggle: the cries come from the birds), its natural spawning and its habits.
 */
public final class SeagullConfig {

    private static final ConfigSection S = MobConfig.SEAGULLS;

    public static final ConfigValue<Boolean> ENABLED = S.bool("enabled", true,
            "Seagulls exist: flocks over harbors, ships at sea and wrecks by day, perching and crying where they are. "
                    + "Off = they don't spawn, can't be spawned, and existing ones disappear (and no gulls are heard)");
    public static final ConfigValue<Double> SPAWN_CHANCE_PER_MINUTE = S.doubleRange("spawn_chance_per_minute", 0.5, 0.0, 1.0,
            "Chance each minute that a flock of 3 to 8 gulls arrives at a harbor, a ship at sea or a wreck near a player by day (0 = none)");
    public static final ConfigValue<Integer> MAX_PER_ANCHOR = S.intRange("max_per_anchor", 8, 0, 64,
            "Most gulls at one harbor, ship or wreck");
    public static final ConfigValue<Integer> MAX_NEAR_PLAYER = S.intRange("max_near_player", 16, 0, 128,
            "Most gulls within 128 blocks of a player that natural spawning adds up to");
    public static final ConfigValue<Integer> FOLLOW_SHIP_BLOCKS = S.intRange("follow_ship_blocks", 400, 0, 10000,
            "Blocks gulls follow a ship at sea before they turn back (0 = they don't follow)");
    public static final ConfigValue<Double> FEATHER_CHANCE = S.doubleRange("feather_chance", 0.3, 0.0, 1.0,
            "Chance a seagull drops a feather when killed");
    public static final ConfigValue<Integer> CALL_INTERVAL_SECONDS = S.intRange("call_interval_seconds", 40, 5, 600,
            "Average seconds between two cries of one gull (each wait is half to one and a half times this; twice as long in rain)");

    private SeagullConfig() {
    }

    /** Loads the class so the values above are declared in time. Called from {@code MobConfig.init()}. */
    public static void init() {
    }

    public static SeagullSpawnRules.Settings spawnSettings() {
        return new SeagullSpawnRules.Settings(ENABLED.get(), SPAWN_CHANCE_PER_MINUTE.get(), MAX_PER_ANCHOR.get(), MAX_NEAR_PLAYER.get());
    }
}
