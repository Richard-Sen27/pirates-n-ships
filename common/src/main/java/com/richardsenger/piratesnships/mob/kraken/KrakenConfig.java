package com.richardsenger.piratesnships.mob.kraken;

import com.richardsenger.piratesnships.core.config.ConfigSection;
import com.richardsenger.piratesnships.core.config.ConfigValue;
import com.richardsenger.piratesnships.hazards.HazardsConfig;
import com.richardsenger.piratesnships.mob.MobConfig;

/**
 * Server config section {@code mobs.kraken} (work package K1a, docs/design.md §12, §17): the kraken's fight. Whether it
 * exists and how often it appears are {@code hazards.kraken.enabled} and {@code hazards.kraken.chance_per_day}
 * ({@link HazardsConfig#KRAKEN_ENABLED}, {@link HazardsConfig#KRAKEN_CHANCE_PER_DAY}); the spawn checks run at
 * {@code hazards.spawn_check_interval_ticks}, and the grip's mass cap is {@code hazards.max_ship_mass_effect}.
 */
public final class KrakenConfig {

    private static final ConfigSection S = MobConfig.KRAKEN;

    public static final ConfigValue<Boolean> PEACEFUL = S.bool("peaceful", false,
            "The kraken never attacks: it stays in the deep and ignores ships and swimmers");
    public static final ConfigValue<Double> DETECTION_RANGE = S.doubleRange("detection_range", 32.0, 4.0, 128.0,
            "Blocks within which the kraken notices a ship or a swimmer and drifts toward it");
    public static final ConfigValue<Double> TENTACLE_REACH = S.doubleRange("tentacle_reach", 10.0, 3.0, 32.0,
            "Blocks from the kraken's body that a tentacle reaches");
    public static final ConfigValue<Double> GRIP_FORCE = S.doubleRange("grip_force", 3.0, 0.0, 100.0,
            "Pull of one gripping tentacle on a ship, as an acceleration in m/s² of a ship up to hazards.max_ship_mass_effect "
                    + "(heavier ships feel the force of a ship at that mass; gravity is about 11). Downward, plus grip_side_fraction "
                    + "of it toward the kraken");
    public static final ConfigValue<Integer> MAX_GRIPS = S.intRange("max_grips", 4, 0, 8,
            "Most tentacles gripping a ship's hull at once (the others beat the masts, sweep the deck and grab swimmers)");
    public static final ConfigValue<Double> GRIP_SIDE_FRACTION = S.doubleRange("grip_side_fraction", 0.35, 0.0, 2.0,
            "Sideways part of a grip's pull (toward the kraken) as a fraction of the downward part; makes a big ship list");
    public static final ConfigValue<Double> TENTACLE_HEALTH = S.doubleRange("tentacle_health", 40.0, 1.0, 1000.0,
            "Damage a tentacle takes before it is cut (it lets go and grows back)");
    public static final ConfigValue<Integer> TENTACLE_REGROW_TICKS = S.intRange("tentacle_regrow_ticks", 600, 1, 72000,
            "Ticks a cut tentacle needs to grow back; it can't be hit or used meanwhile");
    public static final ConfigValue<Double> TENTACLE_BODY_SHARE = S.doubleRange("tentacle_body_share", 0.5, 0.0, 1.0,
            "Fraction of the damage dealt to a tentacle that the kraken's body takes too");
    public static final ConfigValue<Double> EYE_DAMAGE_MULTIPLIER = S.doubleRange("eye_damage_multiplier", 3.0, 1.0, 20.0,
            "Damage multiplier of hits on the kraken's eyes (its weak spots)");
    public static final ConfigValue<Integer> MAST_STRIKE_INTERVAL_TICKS = S.intRange("mast_strike_interval_ticks", 100, 1, 72000,
            "Ticks between two mast blocks broken by a tentacle (respects the mobGriefing game rule)");
    public static final ConfigValue<Integer> SWIPE_INTERVAL_TICKS = S.intRange("swipe_interval_ticks", 60, 1, 72000,
            "Ticks between two swipes of a tentacle across a ship's deck");
    public static final ConfigValue<Double> SWIPE_KNOCKBACK = S.doubleRange("swipe_knockback", 1.5, 0.0, 10.0,
            "Sideways speed (blocks/tick) a swipe gives to everyone on deck within 3 blocks of the tentacle");
    public static final ConfigValue<Double> SWIPE_DAMAGE = S.doubleRange("swipe_damage", 4.0, 0.0, 100.0,
            "Damage of a swipe");
    public static final ConfigValue<Double> GRAB_DAMAGE = S.doubleRange("grab_damage", 2.0, 0.0, 100.0,
            "Damage per second to a swimmer held under water by a tentacle");
    public static final ConfigValue<Integer> GRAB_HOLD_TICKS = S.intRange("grab_hold_ticks", 60, 1, 1200,
            "Ticks a tentacle holds a swimmer under before letting go");
    public static final ConfigValue<Integer> ATTACK_DURATION_TICKS = S.intRange("attack_duration_ticks", 1200, 20, 72000,
            "Ticks of attacking after which the kraken gives up and sinks away");
    public static final ConfigValue<Double> RETREAT_HEALTH_FRACTION = S.doubleRange("retreat_health_fraction", 0.3, 0.0, 1.0,
            "Below this fraction of its health the kraken lets go of everything and sinks away (0 = fights to the death)");
    public static final ConfigValue<Double> NIGHT_MULTIPLIER = S.doubleRange("night_multiplier", 3.0, 0.0, 100.0,
            "Multiplier on hazards.kraken.chance_per_day at night");
    public static final ConfigValue<Double> THUNDER_MULTIPLIER = S.doubleRange("thunder_multiplier", 3.0, 0.0, 100.0,
            "Multiplier on hazards.kraken.chance_per_day during a thunderstorm (stacks with the night)");
    public static final ConfigValue<Integer> MIN_SEPARATION = S.intRange("min_separation", 200, 0, 10000,
            "No kraken appears within this many blocks of another one");
    public static final ConfigValue<Integer> MIN_WATER_DEPTH = S.intRange("min_water_depth", 20, 4, 200,
            "Blocks of water a kraken needs under the surface where it appears");

    // --- the elder kraken (KRK2) ---------------------------------------------------------------------------------------
    private static final ConfigSection ELDER = S.section("elder",
            "The elder kraken: a much larger, rarer kraken (how often it appears: hazards.kraken.elder_chance_per_day)");
    public static final ConfigValue<Double> ELDER_SCALE = ELDER.doubleRange("scale", KrakenStats.Elder.DEFAULTS.scale(), 1.0, 4.0,
            "Size of the elder kraken against the kraken (body, hit boxes and arms)");
    public static final ConfigValue<Double> ELDER_HEALTH = ELDER.doubleRange("health", KrakenStats.Elder.DEFAULTS.health(), 1.0, 10000.0,
            "Health of the elder kraken");
    public static final ConfigValue<Double> ELDER_ARMOUR = ELDER.doubleRange("armour", KrakenStats.Elder.DEFAULTS.armour(), 0.0, 30.0,
            "Armour of the elder kraken");
    public static final ConfigValue<Double> ELDER_REACH_FACTOR = ELDER.doubleRange("reach_factor", KrakenStats.Elder.DEFAULTS.reachFactor(), 0.5, 4.0,
            "Factor on tentacle_reach for the elder kraken");
    public static final ConfigValue<Double> ELDER_GRIP_FACTOR = ELDER.doubleRange("grip_factor", KrakenStats.Elder.DEFAULTS.gripFactor(), 0.0, 10.0,
            "Factor on grip_force for the elder kraken");
    public static final ConfigValue<Double> ELDER_MASS_CAP_FACTOR = ELDER.doubleRange("mass_cap_factor", KrakenStats.Elder.DEFAULTS.massCapFactor(), 0.1, 100.0,
            "Factor on hazards.max_ship_mass_effect for the elder kraken's grips: heavier ships still feel its full pull");
    public static final ConfigValue<Integer> ELDER_MAX_GRIPS = ELDER.intRange("max_grips", KrakenStats.Elder.DEFAULTS.maxGrips(), 0, 8,
            "Most tentacles of the elder kraken gripping a ship's hull at once");
    public static final ConfigValue<Double> ELDER_MAST_STRIKE_FACTOR = ELDER.doubleRange("mast_strike_factor", KrakenStats.Elder.DEFAULTS.mastStrikeFactor(), 0.05, 10.0,
            "Factor on mast_strike_interval_ticks for the elder kraken (0.5 = twice as often)");
    public static final ConfigValue<Double> ELDER_SWIPE_DAMAGE_FACTOR = ELDER.doubleRange("swipe_damage_factor", KrakenStats.Elder.DEFAULTS.swipeDamageFactor(), 0.0, 10.0,
            "Factor on swipe_damage for the elder kraken");
    public static final ConfigValue<Double> ELDER_ATTACK_DURATION_FACTOR = ELDER.doubleRange("attack_duration_factor", KrakenStats.Elder.DEFAULTS.attackDurationFactor(), 0.1, 10.0,
            "Factor on attack_duration_ticks for the elder kraken");
    public static final ConfigValue<Double> ELDER_RETREAT_HEALTH_FRACTION = ELDER.doubleRange("retreat_health_fraction", KrakenStats.Elder.DEFAULTS.retreatFraction(), 0.0, 1.0,
            "Below this fraction of its health the elder kraken sinks away (0 = fights to the death)");

    private KrakenConfig() {
    }

    /** The brain's parameters of a kraken with {@code stats}. */
    public static KrakenBrain.Params brain(KrakenStats stats) {
        return new KrakenBrain.Params(PEACEFUL.get(), stats.retreatFraction(), stats.attackDuration());
    }

    /** The brain's parameters of the kraken from the current config. */
    public static KrakenBrain.Params brain() {
        return brain(stats(KrakenVariant.KRAKEN));
    }

    /** The numbers of {@code variant} from the current config (read live). */
    public static KrakenStats stats(KrakenVariant variant) {
        KrakenStats.Base base = new KrakenStats.Base(TENTACLE_REACH.get(), GRIP_FORCE.get(), HazardsConfig.MAX_SHIP_MASS_EFFECT.get(),
                MAX_GRIPS.get(), MAST_STRIKE_INTERVAL_TICKS.get(), SWIPE_DAMAGE.get(), ATTACK_DURATION_TICKS.get(),
                RETREAT_HEALTH_FRACTION.get(), Kraken.LURK_DEPTH);
        KrakenStats.Elder elder = new KrakenStats.Elder(ELDER_SCALE.get(), ELDER_HEALTH.get(), ELDER_ARMOUR.get(),
                ELDER_REACH_FACTOR.get(), ELDER_GRIP_FACTOR.get(), ELDER_MASS_CAP_FACTOR.get(), ELDER_MAX_GRIPS.get(),
                ELDER_MAST_STRIKE_FACTOR.get(), ELDER_SWIPE_DAMAGE_FACTOR.get(), ELDER_ATTACK_DURATION_FACTOR.get(),
                ELDER_RETREAT_HEALTH_FRACTION.get());
        return KrakenStats.of(variant, base, elder);
    }

    /** Loads the class so the values above are declared in time. Called from {@code MobConfig.init()}. */
    public static void init() {
    }
}
