package com.richardsenger.piratesnships.sailing;

import com.richardsenger.piratesnships.core.config.ConfigSection;
import com.richardsenger.piratesnships.core.config.ConfigValue;
import com.richardsenger.piratesnships.core.config.ModConfigs;
import com.richardsenger.piratesnships.sailing.ballast.BallastRule;
import com.richardsenger.piratesnships.sailing.force.HullDampingModel;
import com.richardsenger.piratesnships.sailing.force.RightingModel;
import com.richardsenger.piratesnships.sailing.force.SailingParams;
import com.richardsenger.piratesnships.sailing.sail.BoomRules;
import com.richardsenger.piratesnships.sailing.sail.StayRules;
import com.richardsenger.piratesnships.sailing.sail.YardRules;
import com.richardsenger.piratesnships.sailing.wind.WindParams;

/**
 * Server config sections {@code wind}, {@code sailing}, {@code sailing_runtime} and {@code stability} (docs/design.md §17). Defaults come from
 * {@link WindParams#DEFAULTS} and {@link SailingParams#DEFAULTS}, so the pure model and the config can't disagree.
 * {@link #windParams()} and {@link #sailingParams()} are the only adapters from config to the pure logic.
 */
public final class SailingConfig {

    private static final WindParams W = WindParams.DEFAULTS;
    private static final SailingParams S = SailingParams.DEFAULTS;
    private static final HullDampingModel.Params D = HullDampingModel.Params.DEFAULTS;
    private static final RightingModel.Params R = RightingModel.Params.DEFAULTS;
    private static final com.richardsenger.piratesnships.sailing.ship.SailingRuntime.MomentFactors MF =
            com.richardsenger.piratesnships.sailing.ship.SailingRuntime.MomentFactors.DEFAULTS;

    private static final ConfigSection WIND = ModConfigs.server("wind", "Global wind field: direction, strength, weather and gusts");

    public static final ConfigValue<Double> VARIABILITY = WIND.doubleRange("variability", W.variability(), 0.0, 10.0,
            "How fast wind direction and strength drift. 1 = direction changes over about one in-game day, 0 = frozen");
    public static final ConfigValue<Double> MIN_STRENGTH = WIND.doubleRange("min_strength", W.minStrength(), 0.0, 50.0,
            "Lowest clear-weather wind speed in blocks per second");
    public static final ConfigValue<Double> MAX_STRENGTH = WIND.doubleRange("max_strength", W.maxStrength(), 0.0, 50.0,
            "Highest clear-weather wind speed in blocks per second (raised to min_strength if lower)");
    public static final ConfigValue<Boolean> WEATHER_AFFECTS_WIND = WIND.bool("weather_affects_wind", W.weatherAffectsWind(),
            "Rain and thunderstorms strengthen the wind and storms bring gusts");
    public static final ConfigValue<Double> RAIN_MULTIPLIER = WIND.doubleRange("rain_multiplier", W.rainMultiplier(), 0.0, 10.0,
            "Wind strength multiplier in rain");
    public static final ConfigValue<Double> THUNDER_MULTIPLIER = WIND.doubleRange("thunder_multiplier", W.thunderMultiplier(), 0.0, 10.0,
            "Wind strength multiplier in thunderstorms");
    public static final ConfigValue<Boolean> GUSTS_ENABLED = WIND.bool("gusts_enabled", W.gustsEnabled(),
            "Thunderstorms produce short gusts of extra wind");
    public static final ConfigValue<Double> GUSTS_PER_MINUTE = WIND.doubleRange("gusts_per_minute", W.gustsPerMinute(), 0.1, 30.0,
            "Average number of gusts per minute during a full thunderstorm");
    public static final ConfigValue<Double> GUST_STRENGTH = WIND.doubleRange("gust_strength", W.gustStrength(), 0.0, 5.0,
            "Extra wind strength at the peak of the strongest gust, as a fraction (0.4 = +40%)");
    public static final ConfigValue<Double> GUST_DIRECTION_SHIFT = WIND.doubleRange("gust_direction_shift", W.gustDirectionShiftDeg(), 0.0, 90.0,
            "Largest change of wind direction during a gust, in degrees");
    public static final ConfigValue<Boolean> REGIONAL_VARIATION = WIND.bool("regional_variation", W.regionalVariation(),
            "Wind direction and strength differ by region instead of being the same everywhere in a dimension");
    public static final ConfigValue<Double> REGIONAL_SCALE = WIND.doubleRange("regional_scale", W.regionalScale(), 64.0, 100000.0,
            "Distance in blocks over which the regional wind pattern changes");
    public static final ConfigValue<Double> REGIONAL_DIRECTION_VARIATION = WIND.doubleRange("regional_direction_variation", W.regionalDirectionDeg(), 0.0, 180.0,
            "Largest regional deviation of the wind direction, in degrees");
    public static final ConfigValue<Double> REGIONAL_STRENGTH_VARIATION = WIND.doubleRange("regional_strength_variation", W.regionalStrengthFraction(), 0.0, 1.0,
            "Largest regional deviation of the wind strength, as a fraction (0.3 = plus or minus 30%)");
    public static final ConfigValue<Integer> SYNC_INTERVAL = WIND.intRange("sync_interval_ticks", 20, 1, 1200,
            "How often the wind is sent to each player, in ticks");

    private static final ConfigSection SAILING = ModConfigs.server("sailing", "Sail, rudder, keel and hull damping forces (the anchor's chain: anchor_chain)");

    public static final ConfigValue<Double> SAIL_FORCE_SCALE = SAILING.doubleRange("sail_force_scale", S.sailForceScale(), 0.0, 100.0,
            "Sail force per block of sail area and per block/s of apparent wind");
    public static final ConfigValue<Double> HALF_TRIM_FACTOR = SAILING.doubleRange("half_trim_factor", S.halfTrimFactor(), 0.0, 1.0,
            "Fraction of the full sail force a half-set sail produces");
    public static final ConfigValue<Double> RUDDER_STRENGTH = SAILING.doubleRange("rudder_strength", S.rudderStrength(), 0.0, 20.0,
            "Rudder side force per unit of ship mass, forward speed and rudder deflection");
    public static final ConfigValue<Double> RUDDER_FORCE_FACTOR = SAILING.doubleRange("rudder_force_factor", S.rudderForceFactor(), 0.0, 20.0,
            "Turning authority: multiplier on the rudder's side force (higher = tighter turning circle). 1 = the weaker rudder of earlier versions");
    public static final ConfigValue<Double> MAX_RUDDER_ANGLE = SAILING.doubleRange("max_rudder_angle", S.maxRudderAngleDeg(), 0.0, 90.0,
            "Largest rudder deflection in degrees");
    public static final ConfigValue<Boolean> KEEL_ENABLED = SAILING.bool("keel_enabled", S.keelEnabled(),
            "Hulls resist sideways motion in water (needed to sail across or against the wind)");
    public static final ConfigValue<Double> KEEL_LONGITUDINAL_DRAG = SAILING.doubleRange("keel_longitudinal_drag", S.keelLongitudinalDrag(), 0.0, 10.0,
            "Extra water drag along the hull, per second (fraction of speed lost per second)");
    public static final ConfigValue<Double> KEEL_LATERAL_DRAG = SAILING.doubleRange("keel_lateral_drag", S.keelLateralDrag(), 0.0, 50.0,
            "Extra water drag across the hull, per second");
    public static final ConfigValue<Double> KEEL_YAW_DRAG = SAILING.doubleRange("keel_yaw_drag", S.keelYawDragFactor(), 0.0, 10.0,
            "Multiplier on the turning resistance the keel causes");
    public static final ConfigValue<Boolean> HULL_DAMPING_ENABLED = SAILING.bool("hull_damping_enabled", D.enabled(),
            "The water damps a floating ship's rolling and pitching, so it settles after a wave or a gust. Off: it rocks on without end");
    public static final ConfigValue<Double> ROLL_DAMPING = SAILING.doubleRange("roll_damping", D.roll(), 0.0, 10.0,
            "How fast the side-to-side rolling dies down, per second (higher = settles sooner, too high looks glued to the water)");
    public static final ConfigValue<Double> PITCH_DAMPING = SAILING.doubleRange("pitch_damping", D.pitch(), 0.0, 10.0,
            "How fast the bow-up, bow-down pitching dies down, per second");

    // SAIL5: the boom of a triangular sail
    public static final ConfigValue<Boolean> BOOMS = SAILING.bool("booms", true,
            "A boom in the clew's place of a triangular sail swings with its sheet: the sail draws by the boom's angle to the "
                    + "wind, on either tack from close-hauled to a run. Off: a boom is a plain clew and its sail draws like a jib");
    public static final ConfigValue<Double> BOOM_MIN_WIND_ANGLE = SAILING.doubleRange("boom_min_wind_angle", BoomRules.DEFAULT_MIN_WIND, 20.0, 90.0,
            "Closest angle off the wind, in degrees, at which a boomed sail still draws (close-hauled); closer it luffs");
    public static final ConfigValue<Boolean> BOOM_AUTO_TRIM = SAILING.bool("boom_auto_trim", true,
            "The crew sheets every boom of an assembled ship to its best angle for the wind, one step of 15 degrees per "
                    + "crew_stations.ticks_per_trim_step. Off: booms stay where a hand sheets them (the wind still swings a boom "
                    + "that is aback across)");
    public static final ConfigValue<Integer> BOOM_HAND_HOLD_TICKS = SAILING.intRange("boom_hand_hold_ticks", 600, 0, 24000,
            "Ticks the crew leaves a boom alone after a player sheeted it by hand");
    public static final ConfigValue<Double> GYBE_FORCE = SAILING.doubleRange("gybe_force", 0.5, 0.0, 10.0,
            "Heel impulse, per unit of ship mass, when a boom gybes (slams across as the wind crosses the stern). 0 = none");

    private static final ConfigSection SAILS = SAILING.section("sails", "Square sails (two yards on one mast), triangular sails (a rope stay between cleats) and rope lines");
    public static final ConfigValue<Integer> YARD_MIN_GAP = SAILS.intRange("yard_min_gap", YardRules.DEFAULTS.minGap(), 1, 32,
            "Smallest height difference, in blocks, between the upper and the lower yard of a square sail");
    public static final ConfigValue<Integer> YARD_MAX_GAP = SAILS.intRange("yard_max_gap", YardRules.DEFAULTS.maxGap(), 1, 32,
            "Largest height difference, in blocks, between the upper and the lower yard of a square sail (raised to yard_min_gap if lower)");
    public static final ConfigValue<Integer> YARD_MAX_LENGTH = SAILS.intRange("yard_max_length", YardRules.DEFAULTS.maxLength(), 1, 31,
            "Longest yard in blocks; a longer row of yard blocks carries no sail. Odd lengths center the yard on the mast");
    public static final ConfigValue<Integer> YARD_REFRESH_TICKS = SAILS.intRange("yard_refresh_ticks", 20, 1, 1200,
            "How often, in ticks, each yard and each cleat with a stay re-checks the sail it heads for the cloth display (placing or breaking one updates at once)");
    public static final ConfigValue<Integer> STAY_MAX_LENGTH = SAILS.intRange("stay_max_length", StayRules.DEFAULTS.maxLength(), 2, 64,
            "Longest rope stay of a triangular sail: largest distance in blocks between its two cleats");
    public static final ConfigValue<Integer> STAY_MIN_DROP = SAILS.intRange("stay_min_drop", StayRules.DEFAULTS.minDrop(), 1, 32,
            "Smallest height difference in blocks between the two cleats of a rope stay");
    public static final ConfigValue<Boolean> ROPE_LINES = SAILS.bool("rope_lines", true,
            "A rope between two cleats, a cleat and a mooring ring, or two rings on one ship (or both on land) that makes no sail "
                    + "stays as a decorative rope line, up to stay_max_length long. Off = the rope only rigs stays, and existing lines are not drawn");
    public static final ConfigValue<Double> ROPE_SAG = SAILS.doubleRange("rope_sag", 0.08, 0.0, 0.5,
            "How far a rope line hangs down in the middle, as a fraction of its horizontal span (0 = taut)");
    public static final ConfigValue<Boolean> SAIL_DYEING = SAILS.bool("dyeing", true,
            "Using a dye on the upper yard of a square sail or the head cleat of a triangular sail dyes its cloth (one dye per use). "
                    + "Off: dyes do nothing on sails and dyed sails show the natural canvas");
    public static final ConfigValue<Boolean> SAIL_BANNERS = SAILS.bool("banners", true,
            "Using a banner on the upper yard of a large square sail hangs its colour and patterns on the cloth; sneak-use with an "
                    + "empty hand takes it back. Off: no new banners, and hung ones are not shown (they can still be taken back)");
    public static final ConfigValue<Integer> SAIL_BANNER_MIN_WIDTH = SAILS.intRange("banner_min_width", 3, 1, 31,
            "Narrowest square sail, in blocks (the shorter of its two yards), that can carry a banner");
    public static final ConfigValue<Integer> SAIL_BANNER_MIN_DROP = SAILS.intRange("banner_min_drop", 2, 1, 32,
            "Smallest distance, in blocks, between the two yards of a square sail that can carry a banner");

    private static final ConfigSection SHIPS = ModConfigs.server("sailing_runtime", "How sails and the keel act on assembled ships");
    public static final ConfigValue<Boolean> FORCES_ENABLED = SHIPS.bool("forces_enabled", true,
            "Sails and the keel push assembled ships. Off: ships only float and drift");
    public static final ConfigValue<Boolean> SAILS_NEED_WATER = SHIPS.bool("sails_need_water", true,
            "Sails only push a ship that is afloat. Off: wind also pushes ships on land or in the air");
    public static final ConfigValue<Double> FULL_DRAFT = SHIPS.doubleRange("full_draft", 1.0, 0.1, 16.0,
            "Depth of the hull bottom below the sea, in blocks, at which the keel acts at full strength (less depth acts proportionally)");
    public static final ConfigValue<Double> SAIL_HEEL_FACTOR = SHIPS.doubleRange("sail_heel_factor", MF.heel(), 0.0, 1.0,
            "Fraction of the sails' heeling moment (with the keel's pull against it) that is applied (1 = physical; hollow block hulls have no ballast and capsize easily)");
    public static final ConfigValue<Double> SAIL_PITCH_FACTOR = SHIPS.doubleRange("sail_pitch_factor", MF.pitch(), 0.0, 1.0,
            "Fraction of the sails' and keel's moment that presses the bow down (or lifts it) that is applied. A real hull is far "
                    + "stiffer along its length than across, so sails trim a ship a degree or two at most (1 = physical: block hulls then dip their bow by many degrees)");
    public static final ConfigValue<Double> TURN_HEEL_FACTOR = SHIPS.doubleRange("turn_heel_factor", MF.turnHeel(), 0.0, 1.0,
            "Fraction of the heeling moment of a turn (the keel's and rudder's grip on the water as the ship swings round) that is "
                    + "applied. The rate of turn does not change with it");
    public static final ConfigValue<Integer> SCAN_INTERVAL = SHIPS.intRange("scan_interval_ticks", 5, 1, 200,
            "How often loaded ships without a sailing state are looked for, in ticks");
    public static final ConfigValue<Boolean> SAIL_BLOCK_TRIM = SHIPS.bool("sail_block_trim", true,
            "Using a yard that heads a square sail, or the head cleat of a triangular sail, cycles that sail's trim (furled, half, full) without the winch");
    public static final ConfigValue<Boolean> STEERING_ENABLED = SHIPS.bool("steering_enabled", true,
            "Using the helm of an assembled ship turns its rudder, and the rudder turns the ship. Off: the rudder has no effect");
    public static final ConfigValue<Integer> RUDDER_STEPS = SHIPS.intRange("rudder_steps", 3, 1, 5,
            "Rudder steps on each side of midships; the last step is max_rudder_angle");
    public static final ConfigValue<Boolean> ANCHOR_ENABLED = SHIPS.bool("anchor_enabled", true,
            "The capstan drops and raises an anchor whose chain holds the ship. Off: capstans do nothing and dropped anchors stop holding");
    public static final ConfigValue<Integer> ANCHOR_CHAIN_LENGTH = SHIPS.intRange("anchor_chain_length", 32, 1, 256,
            "Length of the anchor chain in blocks: how far the falling anchor can run out from the hawse. No ground this far below the hawse: the anchor can't be dropped");

    private static final ConfigSection STABILITY = ModConfigs.server("stability",
            "How floating ships stay upright: the hull's righting moment, the limit on how far sails heel a ship and the shipwright's ballast");
    public static final ConfigValue<Boolean> STABILITY_ENABLED = STABILITY.bool("enabled", R.enabled(),
            "Floating ships right themselves like a real hull and sails can't heel them past max_heel_degrees. "
                    + "Off: only the blocks' own buoyancy keeps ships upright (tender, they heel far and may capsize)");
    public static final ConfigValue<Double> RIGHTING_FACTOR = STABILITY.doubleRange("righting_factor", R.rightingFactor(), 0.0, 10.0,
            "Strength of the righting moment: multiplier on the estimated metacentric height beam^2 / (12 x draft). "
                    + "Higher = stiffer ships that heel less");
    public static final ConfigValue<Double> PITCH_RIGHTING_FACTOR = STABILITY.doubleRange("pitch_righting_factor", R.pitchRightingFactor(), 0.0, 10.0,
            "Righting moment along the length (bow up or down) as a fraction of righting_factor, from length^2 / (12 x draft): "
                    + "a long ship trims least under sail, a short one still trims to its cargo. 0 = only the blocks' own buoyancy sets the trim");
    public static final ConfigValue<Double> MAX_RIGHTING_DEGREES = STABILITY.doubleRange("max_righting_degrees", R.maxRightingDegrees(), 1.0, 180.0,
            "The righting moment grows with the heel up to this angle in degrees and stays the same beyond");
    public static final ConfigValue<Double> MAX_METACENTRIC_HEIGHT = STABILITY.doubleRange("max_metacentric_height", R.maxMetacentricHeight(), 0.0, 32.0,
            "Upper limit of the estimated metacentric height across the hull in blocks (keeps wide, shallow hulls from getting rigid)");
    public static final ConfigValue<Double> MAX_PITCH_METACENTRIC_HEIGHT = STABILITY.doubleRange("max_pitch_metacentric_height",
            R.maxPitchMetacentricHeight(), 0.0, 64.0,
            "Upper limit of the estimated metacentric height along the length in blocks (higher = long ships trim less under sail and in waves)");
    public static final ConfigValue<Double> RIGHTING_DAMPING = STABILITY.doubleRange("righting_damping", R.rightingDamping(), 0.0, 5.0,
            "Damping ratio of the righting motion on top of sailing.roll_damping (1 = comes back upright without swinging through, 0 = swings)");
    public static final ConfigValue<Double> MAX_HEEL_TORQUE_PER_MASS = STABILITY.doubleRange("max_heel_torque_per_mass", R.maxHeelTorquePerMass(), 0.0, 100.0,
            "Cap of the heeling moment of sails and keel per unit of ship mass, after sailing_runtime.sail_heel_factor (strong winds heel no further)");
    public static final ConfigValue<Double> MAX_HEEL_DEGREES = STABILITY.doubleRange("max_heel_degrees", R.maxHeelDegrees(), 1.0, 90.0,
            "Heel in degrees at which the sails stop heeling a ship further (they spill their wind over the last 10 degrees)");
    public static final ConfigValue<Double> MAX_PITCH_TORQUE_PER_MASS = STABILITY.doubleRange("max_pitch_torque_per_mass",
            R.maxPitchTorquePerMass(), 0.0, 100.0,
            "Cap of the moment of sails and keel that presses the bow down, per unit of ship mass, after sailing_runtime.sail_pitch_factor");
    public static final ConfigValue<Double> MAX_PITCH_DEGREES = STABILITY.doubleRange("max_pitch_degrees", R.maxPitchDegrees(), 0.5, 30.0,
            "Trim in degrees at which the sails stop pressing the bow down further (they ease off over the last degree). "
                    + "Waves, cargo and flood water still trim a ship further");
    public static final ConfigValue<Double> MAX_TURN_HEEL_DEGREES = STABILITY.doubleRange("max_turn_heel_degrees", R.maxTurnHeelDegrees(), 1.0, 45.0,
            "Heel in degrees past which a turn no longer heels a ship further (it eases off over the last 4 degrees); the sails' "
                    + "own heel comes on top, up to max_heel_degrees");
    public static final ConfigValue<Boolean> AUTO_BALLAST = STABILITY.bool("auto_ballast", BallastRule.Params.DEFAULTS.enabled(),
            "Ships float level as built: a virtual ballast, worked out from the blocks when the ship is assembled or loaded and "
                    + "again when blocks are added or removed, cancels the trim and heel of the build itself. Cargo, flood water, "
                    + "damage and crew still trim a ship. Off: a heavy stern castle sits the ship stern down");
    public static final ConfigValue<Double> AUTO_BALLAST_MAX_PER_MASS = STABILITY.doubleRange("auto_ballast_max_per_mass",
            BallastRule.Params.DEFAULTS.maxPerMass(), 0.0, 64.0,
            "Most the ballast can make good, as the distance in blocks between the build's centre of mass and its centre of "
                    + "buoyancy (the torque is capped at this x mass x gravity), so an absurd build still lists");

    private SailingConfig() {
    }

    /** Loads the class so the values above are declared in time. Called from {@code registerConfig()}. */
    public static void init() {
    }

    /** Current wind tuning from the server config. */
    public static WindParams windParams() {
        return new WindParams(VARIABILITY.get(), MIN_STRENGTH.get(), MAX_STRENGTH.get(),
                WEATHER_AFFECTS_WIND.get(), RAIN_MULTIPLIER.get(), THUNDER_MULTIPLIER.get(),
                GUSTS_ENABLED.get(), GUSTS_PER_MINUTE.get(), GUST_STRENGTH.get(), GUST_DIRECTION_SHIFT.get(),
                REGIONAL_VARIATION.get(), REGIONAL_SCALE.get(), REGIONAL_DIRECTION_VARIATION.get(),
                REGIONAL_STRENGTH_VARIATION.get());
    }

    /** Current square sail limits from the server config. */
    public static YardRules yardRules() {
        return new YardRules(YARD_MIN_GAP.get(), YARD_MAX_GAP.get(), YARD_MAX_LENGTH.get());
    }

    /** Current triangular sail limits from the server config. */
    public static StayRules stayRules() {
        return new StayRules(STAY_MAX_LENGTH.get(), STAY_MIN_DROP.get());
    }

    /** Current hull damping tuning from the server config. */
    public static HullDampingModel.Params hullDampingParams() {
        return new HullDampingModel.Params(HULL_DAMPING_ENABLED.get(), ROLL_DAMPING.get(), PITCH_DAMPING.get());
    }

    /** Current stability tuning from the server config (SH1). */
    public static RightingModel.Params stabilityParams() {
        return new RightingModel.Params(STABILITY_ENABLED.get(), RIGHTING_FACTOR.get(), PITCH_RIGHTING_FACTOR.get(), MAX_RIGHTING_DEGREES.get(),
                MAX_METACENTRIC_HEIGHT.get(), RIGHTING_DAMPING.get(), MAX_HEEL_TORQUE_PER_MASS.get(), MAX_HEEL_DEGREES.get(),
                MAX_PITCH_TORQUE_PER_MASS.get(), MAX_PITCH_DEGREES.get(), MAX_TURN_HEEL_DEGREES.get(), MAX_PITCH_METACENTRIC_HEIGHT.get());
    }

    /** Current fractions of the sails' heeling and pitching moment and of a turn's heeling moment (SH1, SH3). */
    public static com.richardsenger.piratesnships.sailing.ship.SailingRuntime.MomentFactors momentFactors() {
        return new com.richardsenger.piratesnships.sailing.ship.SailingRuntime.MomentFactors(SAIL_HEEL_FACTOR.get(), SAIL_PITCH_FACTOR.get(), TURN_HEEL_FACTOR.get());
    }

    /** Current ballast tuning from the server config (TRM1). */
    public static BallastRule.Params ballastParams() {
        return new BallastRule.Params(AUTO_BALLAST.get(), AUTO_BALLAST_MAX_PER_MASS.get());
    }

    /** Current sailing tuning from the server config. */
    public static SailingParams sailingParams() {
        return new SailingParams(SAIL_FORCE_SCALE.get(), HALF_TRIM_FACTOR.get(), RUDDER_STRENGTH.get(),
                RUDDER_FORCE_FACTOR.get(), MAX_RUDDER_ANGLE.get(), KEEL_ENABLED.get(), KEEL_LONGITUDINAL_DRAG.get(), KEEL_LATERAL_DRAG.get(),
                KEEL_YAW_DRAG.get());
    }
}
