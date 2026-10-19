package com.richardsenger.piratesnships.mob.watch;

import com.richardsenger.piratesnships.core.config.ConfigSection;
import com.richardsenger.piratesnships.core.config.ConfigValue;
import com.richardsenger.piratesnships.mob.MobConfig;

/**
 * Server config section {@code mobs.village_watch} (MOB7, docs/design.md §10.1 "Villages protected by default, a village
 * watch", §17): the watchmen of the seafarer villages. Player-visible comments carry no package ids.
 */
public final class WatchConfig {

    private static final ConfigSection S = MobConfig.VILLAGE_WATCH;

    public static final ConfigValue<Boolean> ENABLED = S.bool("enabled", true,
            "Every new seafarer village gets a watch: armed watchmen at the dock head and the squares by day, walking the "
                    + "streets in pairs at night (off = none is placed or replaced; the ones already standing stay)");
    public static final ConfigValue<Integer> COUNT = S.intRange("count", 2, 0, 16,
            "Watchmen of a seafarer village");
    public static final ConfigValue<Integer> TOWN_COUNT = S.intRange("town_count", 4, 0, 16,
            "Watchmen of a large village (a town)");
    public static final ConfigValue<Double> MUSKET_SHARE = S.doubleRange("musket_share", 0.5, 0.0, 1.0,
            "Share of the watchmen that carry a musket instead of a cutlass");
    public static final ConfigValue<Double> DEFEND_RANGE = S.doubleRange("defend_range", 24.0, 1.0, 64.0,
            "Blocks within which a watchman takes on the villager-hunting monsters (#pirates_n_ships:hunts_npcs), hostile "
                    + "pirates and whoever hurt one of the village's people; a player only after hurting someone, as with "
                    + "armed sailors (mobs.sailors.defend_players)");
    public static final ConfigValue<Integer> PATROL_FROM = S.intRange("patrol_from", 13000, 0, 23999,
            "Time of day (ticks, 0 = sunrise) at which the watch leaves its posts to walk the streets");
    public static final ConfigValue<Integer> PATROL_UNTIL = S.intRange("patrol_until", 23000, 0, 23999,
            "Time of day (ticks) at which the watch goes back to its posts");
    public static final ConfigValue<Integer> RESPAWN_DAYS = S.intRange("respawn_days", 3, 0, 365,
            "Days after a watchman died or was hired away until a new one takes the post (once its chunk is loaded)");
    public static final ConfigValue<Boolean> LANTERN = S.bool("lantern", true,
            "Watchmen carry a lantern in the off hand while walking the streets at night");

    private WatchConfig() {
    }

    /** Loads the class so the values above are declared in time. Called from {@code MobConfig.init}. */
    public static void init() {
    }

    public static boolean enabled() {
        return ENABLED.get();
    }
}
