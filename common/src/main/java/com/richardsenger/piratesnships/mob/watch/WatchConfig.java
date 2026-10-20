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
            "Every new seafarer village gets a watch: armed watchmen beside the way at the dock head and the squares or "
                    + "walking the streets by day, walking the streets in pairs at night (off = none is placed or replaced; the ones already standing stay)");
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
    public static final ConfigValue<Boolean> DAY_ROUNDS = S.bool("day_rounds", true,
            "By day half the watch stands at the posts beside the way and the others walk the streets, and they take turns "
                    + "over the day (off = one watchman stands at each post all day, the ones without a post walk)");
    public static final ConfigValue<Double> DAY_ROUND_SPEED = S.doubleRange("day_round_speed", 0.5, 0.1, 1.0,
            "Walking speed of the watch's rounds by day (the night round walks at 0.7)");
    public static final ConfigValue<Integer> DAY_PAUSE_TICKS = S.intRange("day_pause_ticks", 200, 0, 2400,
            "Ticks a watchman on his day round stops at a free post of each square and the dock head");
    public static final ConfigValue<Integer> DAY_SHIFT_TICKS = S.intRange("day_shift_ticks", 6000, 200, 24000,
            "Ticks after which the standing and the walking watchmen swap by day (6000 = a quarter of a day)");
    public static final ConfigValue<Double> YIELD_DISTANCE = S.doubleRange("yield_distance", 1.5, 0.0, 4.0,
            "Blocks within which a standing watchman steps aside for a player or villager in front of him (0 = never)");
    public static final ConfigValue<Integer> YIELD_TICKS = S.intRange("yield_ticks", 60, 0, 400,
            "Ticks a watchman stays aside before he goes back to his place (longer while someone still stands there)");

    private WatchConfig() {
    }

    /** Loads the class so the values above are declared in time. Called from {@code MobConfig.init}. */
    public static void init() {
    }

    public static boolean enabled() {
        return ENABLED.get();
    }
}
