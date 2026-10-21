package com.richardsenger.piratesnships.combat.cannon;

import com.richardsenger.piratesnships.combat.CombatConfig;
import com.richardsenger.piratesnships.core.config.ConfigSection;
import com.richardsenger.piratesnships.core.config.ConfigValue;
import com.richardsenger.piratesnships.core.config.ModConfigs;

/**
 * Server config section {@code cannons} (docs/design.md §8.2, §17 "Combat"). The block damage toggle and the two
 * cannon damage multipliers already exist in the {@code combat} section ({@link CombatConfig#CANNON_BLOCK_DAMAGE},
 * {@code damage_multipliers.cannon_entity} and {@code cannon_block}) and are used from there, so there is one value per
 * setting (as the firearms do).
 */
public final class CannonConfig {

    private static final ConfigSection S = ModConfigs.server("cannons", "Cannons: loading, aiming, firing, cannonballs");

    public static final ConfigValue<Boolean> ENABLED = S.bool("enabled", true,
            "Cannons can be loaded, aimed and fired. Off = they are inert blocks");
    public static final ConfigValue<Double> DAMAGE = S.doubleRange("damage", 20.0, 0.0, 1000.0,
            "Damage of a cannonball hitting an entity (times combat.damage_multipliers.cannon_entity)");
    public static final ConfigValue<Double> MUZZLE_VELOCITY = S.doubleRange("muzzle_velocity", 3.0, 0.1, 10.0,
            "Start speed of a cannonball in blocks per tick, relative to the cannon");
    public static final ConfigValue<Double> GRAVITY = S.doubleRange("gravity", 0.03, 0.0, 1.0,
            "Downward acceleration of a cannonball in blocks per tick squared (arrows: 0.05)");
    public static final ConfigValue<Integer> RELOAD_TICKS = S.intRange("reload_ticks", 100, 0, 6000,
            "Ticks after a shot before powder can go into the cannon again");
    public static final ConfigValue<Integer> ELEVATION_STEPS = S.intRange("elevation_steps", 9, 1, 32,
            "Number of elevation steps from min_elevation_degrees to max_elevation_degrees");
    public static final ConfigValue<Double> MIN_ELEVATION = S.doubleRange("min_elevation_degrees", -20.0, -45.0, 45.0,
            "Lowest barrel elevation in degrees (negative = pointing down)");
    public static final ConfigValue<Double> MAX_ELEVATION = S.doubleRange("max_elevation_degrees", 20.0, -45.0, 60.0,
            "Highest barrel elevation in degrees");
    public static final ConfigValue<Integer> BLOCKS_PER_HIT = S.intRange("blocks_per_hit", 1, 0, 16,
            "Blocks one cannonball destroys: the hit block and the next ones along its path "
                    + "(times combat.damage_multipliers.cannon_block; combat.cannon_block_damage turns it off)");
    public static final ConfigValue<Double> RECOIL_IMPULSE = S.doubleRange("recoil_impulse", 8.0, 0.0, 1000.0,
            "Impulse a shot gives the firing ship against the barrel at the gun, in kpg*m/s (0 = no recoil)");
    public static final ConfigValue<Double> IMPACT_IMPULSE = S.doubleRange("impact_impulse", 8.0, 0.0, 1000.0,
            "Impulse a cannonball gives the ship it hits, along its flight, in kpg*m/s (0 = none)");
    public static final ConfigValue<Integer> BALL_LIFETIME_TICKS = S.intRange("ball_lifetime_ticks", 200, 1, 2400,
            "Ticks a cannonball flies before it vanishes");
    public static final ConfigValue<Double> WATER_SLOWDOWN = S.doubleRange("water_slowdown", 0.5, 0.0, 1.0,
            "Share of its speed a cannonball keeps per tick in water, on top of vanilla's water drag");
    public static final ConfigValue<Double> SINK_SPEED = S.doubleRange("sink_speed", 0.3, 0.0, 10.0,
            "A cannonball in water slower than this (blocks per tick) has sunk and is removed");
    /** RAIL4: a carriage cannon behind a bulwark fires into it ({@link CannonService#barrelBlocked}). */
    public static final ConfigValue<Boolean> WALLS_BLOCK_BARREL = S.bool("walls_block_barrel", true,
            "A carriage cannon whose barrel runs into a bulwark (#pirates_n_ships:barrel_blocking) fires into it: the ball "
                    + "hits the wall at once. Off = the ball leaves the muzzle beyond the wall as before");

    // ---- guns on wheels (CAN4a) ------------------------------------------------------------------------------------

    public static final ConfigValue<Double> RECOIL_BLOCKS = S.doubleRange("recoil_blocks", 0.6, 0.0, 1.5,
            "How far a carriage gun jumps back on its wheels when it fires, in blocks (at most 0.95). It stays there until "
                    + "it is run out again by hand or by its gunner");
    // CAN5: runout_ticks (the automatic run-out) is gone; an old config keeps the line, which is ignored
    public static final ConfigValue<Integer> CREW_RUNOUT_TICKS = S.intRange("crew_runout_ticks", 30, 0, 6000,
            "Ticks a gunner manning a gun takes to run it out again after a shot, before loading or firing it");
    public static final ConfigValue<Boolean> HANDLING = S.bool("handling", true,
            "A carriage gun stays where its recoil threw it until it is run out again, and a player can take hold of a gun "
                    + "and walk it across the deck. Off = guns stand ready at once after a shot and cannot be moved by hand");
    public static final ConfigValue<Double> HANDLING_SPEED = S.doubleRange("handling_speed", 0.4, 0.0, 10.0,
            "How fast one pair of hands moves a carriage gun along its barrel, in blocks per second (sideways at half that)");
    public static final ConfigValue<Double> HAND_BONUS = S.doubleRange("hand_bonus", 0.5, 0.0, 10.0,
            "Each further player or gunner on the same gun adds this share of the speed");
    public static final ConfigValue<Integer> MAX_HANDS = S.intRange("max_hands", 4, 1, 16,
            "Most hands that count on one gun");
    public static final ConfigValue<Double> RUNOUT_TOLERANCE = S.doubleRange("runout_tolerance", 0.15, 0.0, 0.5,
            "A gun fires only within this many blocks of its run-out position (against its port, or the middle of its "
                    + "block when it stands loose)");
    public static final ConfigValue<Boolean> LOOSE_GUNS = S.bool("loose_guns", true,
            "A gun that is not lashed (no rope on it and no bulwark, gun port or railing in front of its muzzle) rolls "
                    + "on its wheels aboard a ship: downhill when the deck tilts along its barrel, backwards after it fires. "
                    + "It hurts whoever stands in its way and goes overboard at an open deck edge. Off = guns never roll");
    public static final ConfigValue<Double> LOOSE_ANGLE = S.doubleRange("loose_angle", 6.0, 0.0, 90.0,
            "A loose gun rolls when the deck tilts more than this many degrees along its barrel");
    public static final ConfigValue<Integer> ROLL_INTERVAL = S.intRange("roll_interval", 10, 1, 1200,
            "Ticks between two rolls of a loose gun (one block each)");
    public static final ConfigValue<Integer> RECOIL_ROLL_TICKS = S.intRange("recoil_roll_ticks", 20, 0, 1200,
            "A loose gun keeps rolling backwards for this many ticks after it fires");
    public static final ConfigValue<Double> LOOSE_DAMAGE = S.doubleRange("loose_damage", 4.0, 0.0, 1000.0,
            "Damage a rolling gun deals to everyone in its way (they are also pushed aside)");
    public static final ConfigValue<Boolean> LOOSE_DROPS_ITEM = S.bool("loose_drops_item", true,
            "A gun that rolls overboard drops as an item into the sea. Off = it is lost");
    public static final ConfigValue<Boolean> PORTS_CLOSE_IN_STORM = S.bool("ports_close_in_storm", true,
            "The crew closes the gun ports when a storm sets in; they open again on order or when the guns engage");

    // ---- traverse and the line through the port (CAN4b) -----------------------------------------------------------

    public static final ConfigValue<Double> TRAVERSE_STEP_DEGREES = S.doubleRange("traverse_step_degrees", 5.0, 0.5, 45.0,
            "How far one push with the handspike turns a carriage gun left or right, in degrees");
    public static final ConfigValue<Double> TRAVERSE_MAX_DEGREES = S.doubleRange("traverse_max_degrees", 30.0, 0.0, 90.0,
            "How far a carriage gun turns left or right of straight out at most, in degrees (0 = the guns never turn); "
                    + "a gun never turns its barrel into a block beside it");
    public static final ConfigValue<Integer> TRAVERSE_TICKS = S.intRange("traverse_ticks", 10, 0, 200,
            "Ticks a carriage gun takes to turn to a new direction on screen (0 = at once)");
    public static final ConfigValue<Integer> PORT_CLEAR_BLOCKS = S.intRange("port_clear_blocks", 3, 0, 16,
            "A carriage gun refuses an elevation whose shot would hit a block of its own ship within this many blocks of "
                    + "the muzzle (the hull above or below its gun port). 0 = every elevation may be chosen");

    // ---- world rules, drops and glancing hits (Q2) -----------------------------------------------------------------

    public static final ConfigValue<Boolean> RESPECT_MOB_GRIEFING = S.bool("respect_mob_griefing", true,
            "Cannonballs break no blocks while the mobGriefing game rule is off");
    public static final ConfigValue<Boolean> RESPECT_SPAWN_PROTECTION = S.bool("respect_spawn_protection", true,
            "Cannonballs break no blocks inside the server's spawn protection (server.properties spawn-protection)");
    public static final ConfigValue<Boolean> DESTROYED_BLOCKS_DROP = S.bool("destroyed_blocks_drop", true,
            "Blocks a cannonball destroys drop their items as if mined");
    public static final ConfigValue<Boolean> GLANCING_HITS = S.bool("glancing_hits", true,
            "A ball that hits at an angle breaks fewer blocks (blocks_per_hit times the cosine of the angle to the face, "
                    + "at least 1) and pushes less; past glancing_bounce_degrees it bounces off without breaking anything");
    public static final ConfigValue<Double> GLANCING_BOUNCE_DEGREES = S.doubleRange("glancing_bounce_degrees", 75.0, 0.0, 90.0,
            "A ball whose flight is more than this many degrees off the hit face's normal bounces off (90 = never)");
    public static final ConfigValue<Double> GLANCING_BOUNCE_FACTOR = S.doubleRange("glancing_bounce_factor", 0.3, 0.0, 1.0,
            "Share of its speed towards the face a bouncing ball keeps, turned away from the face");

    // ---- the swivel gun (P2) ---------------------------------------------------------------------------------------

    private static final ConfigSection SWIVEL = S.section("swivel",
            "The swivel gun: a small gun on a fence or railing that turns freely; less range and damage, faster reload");
    public static final ConfigValue<Boolean> SWIVEL_ENABLED = SWIVEL.bool("enabled", true,
            "Swivel guns can be loaded, aimed and fired. Off = they are inert blocks");
    public static final ConfigValue<SwivelAmmo> SWIVEL_AMMO = SWIVEL.enumValue("ammo", SwivelAmmo.CANNONBALL,
            "What goes into a swivel gun after the gunpowder: a cannonball or lead shot");
    public static final ConfigValue<Integer> SWIVEL_AMMO_COUNT = SWIVEL.intRange("ammo_count", 1, 1, 64,
            "How many of the ammo items one load takes");
    public static final ConfigValue<Double> SWIVEL_DAMAGE = SWIVEL.doubleRange("damage", 8.0, 0.0, 1000.0,
            "Damage of a swivel shot hitting an entity (times combat.damage_multipliers.cannon_entity)");
    public static final ConfigValue<Double> SWIVEL_VELOCITY = SWIVEL.doubleRange("muzzle_velocity", 2.0, 0.1, 10.0,
            "Start speed of a swivel shot in blocks per tick, relative to the gun (gravity: cannons.gravity)");
    public static final ConfigValue<Integer> SWIVEL_RELOAD_TICKS = SWIVEL.intRange("reload_ticks", 60, 0, 6000,
            "Ticks after a shot before powder can go into the swivel gun again");
    public static final ConfigValue<Integer> SWIVEL_BLOCKS_PER_HIT = SWIVEL.intRange("blocks_per_hit", 0, 0, 16,
            "Blocks one swivel shot destroys (times combat.damage_multipliers.cannon_block; 0 = none)");
    public static final ConfigValue<Double> SWIVEL_RECOIL_IMPULSE = SWIVEL.doubleRange("recoil_impulse", 1.0, 0.0, 1000.0,
            "Impulse a swivel shot gives the firing ship against the barrel, in kpg*m/s (0 = no recoil)");
    public static final ConfigValue<Double> SWIVEL_IMPACT_IMPULSE = SWIVEL.doubleRange("impact_impulse", 1.0, 0.0, 1000.0,
            "Impulse a swivel shot gives the ship it hits, in kpg*m/s (0 = none)");
    public static final ConfigValue<Integer> SWIVEL_BALL_LIFETIME_TICKS = SWIVEL.intRange("ball_lifetime_ticks", 100, 1, 2400,
            "Ticks a swivel shot flies before it vanishes");
    public static final ConfigValue<Double> SWIVEL_MIN_ELEVATION = SWIVEL.doubleRange("min_elevation_degrees", -30.0, -90.0, 0.0,
            "Lowest barrel elevation of the swivel gun in degrees (negative = pointing down)");
    public static final ConfigValue<Double> SWIVEL_MAX_ELEVATION = SWIVEL.doubleRange("max_elevation_degrees", 45.0, 0.0, 90.0,
            "Highest barrel elevation of the swivel gun in degrees");
    public static final ConfigValue<Double> SWIVEL_AIM_REACH = SWIVEL.doubleRange("aim_reach", 4.0, 1.0, 16.0,
            "A player aiming a swivel gun lets go of it when further than this from the gun, in blocks");

    // ---- crew loading (C9) -----------------------------------------------------------------------------------------

    private static final ConfigSection CREW = S.section("crew",
            "Crew at a cannon or swivel gun loads it from powder and shot in a nearby container on the same ship");
    public static final ConfigValue<Boolean> CREW_ENABLED = CREW.bool("enabled", true,
            "Crew members load guns from a supply (the \"Load!\" order and the reload after a shot). Off = only players load");
    public static final ConfigValue<Integer> CREW_SUPPLY_RANGE = CREW.intRange("supply_range", 4, 0, 16,
            "Containers (chests, barrels, cargo crates) within this many blocks of the gun on the same ship are its supply");
    public static final ConfigValue<Integer> CREW_LOAD_TICKS = CREW.intRange("load_ticks", 80, 1, 6000,
            "Ticks a crew member needs to load a cannon (powder and ball); at least the reload time after a shot");
    public static final ConfigValue<Integer> CREW_SWIVEL_LOAD_TICKS = CREW.intRange("swivel_load_ticks", 40, 1, 6000,
            "Ticks a crew member needs to load a swivel gun; at least the reload time after a shot");
    public static final ConfigValue<Boolean> CREW_AUTO_RELOAD = CREW.bool("auto_reload", true,
            "After firing, a crew member loads the gun again by itself from the supply");
    public static final ConfigValue<ShotKind> CREW_LOAD_PREFERENCE = CREW.enumValue("load_preference", ShotKind.BALL,
            "The shot a crew loads into a cannon on \"Load!\" and after its own shot when the supply holds several kinds "
                    + "(BALL, CHAIN or GRAPE); then the ball, chain shot and grapeshot. Crews firing at will choose by "
                    + "cannons.npc instead");

    // ---- chain shot and grapeshot (CAN3) ---------------------------------------------------------------------------

    private static final ConfigSection CHAIN = S.section("chain_shot",
            "Chain shot: two balls on a chain that tear sail cloth and cut rigging; no hull breach");
    public static final ConfigValue<Boolean> CHAIN_ENABLED = CHAIN.bool("enabled", true,
            "Chain shot can be loaded into cannons. Off = cannons refuse it");
    public static final ConfigValue<Double> CHAIN_RANGE_FACTOR = CHAIN.doubleRange("range_factor", 0.6, 0.1, 1.0,
            "Start speed of chain shot as a share of cannons.muzzle_velocity (a level shot's reach scales with it)");
    public static final ConfigValue<Double> CHAIN_SPREAD_DEGREES = CHAIN.doubleRange("spread_degrees", 2.0, 0.0, 30.0,
            "Chain shot leaves the barrel up to this many degrees off its line");
    public static final ConfigValue<Double> CHAIN_DAMAGE = CHAIN.doubleRange("damage", 12.0, 0.0, 1000.0,
            "Damage of chain shot hitting an entity (times combat.damage_multipliers.cannon_entity)");
    public static final ConfigValue<Boolean> CHAIN_RIGGING_DAMAGE = CHAIN.bool("rigging_damage", true,
            "Chain shot tears the cloth of square sails, cuts ropes (a cut stay drops its sail) and breaks ratlines within "
                    + "cloth_radius of its path through the rigging and of where it strikes. Off = it only hurts entities");
    public static final ConfigValue<Double> CHAIN_CLOTH_RADIUS = CHAIN.doubleRange("cloth_radius", 1.5, 0.0, 8.0,
            "Radius in blocks around where chain shot passes through a sail or strikes, in which cloth, ropes and ratlines go");
    public static final ConfigValue<Integer> CHAIN_MEND_TICKS = CHAIN.intRange("mend_ticks", 1200, 0, 1_728_000,
            "A torn sail mends one block of cloth every this many ticks (0 = never; breaking and replacing the upper yard "
                    + "always gives new cloth)");

    private static final ConfigSection GRAPE = S.section("grapeshot",
            "Grapeshot: a canvas bag of small balls that leaves the muzzle as a cone of pellets hitting the people on a deck");
    public static final ConfigValue<Boolean> GRAPE_ENABLED = GRAPE.bool("enabled", true,
            "Grapeshot can be loaded into cannons. Off = cannons refuse it");
    public static final ConfigValue<Integer> GRAPE_PELLETS = GRAPE.intRange("pellets", 9, 1, 32,
            "Pellets one grapeshot fires");
    public static final ConfigValue<Double> GRAPE_RANGE_FACTOR = GRAPE.doubleRange("range_factor", 0.4, 0.1, 1.0,
            "Start speed of the pellets as a share of cannons.muzzle_velocity (a level shot's reach scales with it)");
    public static final ConfigValue<Double> GRAPE_SPREAD_DEGREES = GRAPE.doubleRange("spread_degrees", 6.0, 0.0, 45.0,
            "Half angle of the cone the pellets fly in, in degrees");
    public static final ConfigValue<Double> GRAPE_DAMAGE = GRAPE.doubleRange("damage", 3.0, 0.0, 1000.0,
            "Damage of one pellet hitting an entity (times combat.damage_multipliers.cannon_entity). Pellets break no "
                    + "blocks and never hit the people on the firing ship");

    // CAN2: how the cannon's barrel is drawn on this client
    private static final ConfigSection VISUALS = ModConfigs.client("cannon_visuals", "How the cannon looks on this client");

    public static final ConfigValue<Boolean> TILT_ENABLED = VISUALS.bool("enabled", true,
            "Draw the cannon's barrel raised or lowered to its elevation (off = always level)");
    public static final ConfigValue<Integer> TILT_TICKS = VISUALS.intRange("tilt_ticks", 6, 0, 100,
            "Ticks the barrel takes to swing to a new elevation step (0 = at once)");

    private CannonConfig() {
    }

    /** Loads the class so the values above are declared in time. Called from {@code registerConfig()}. */
    public static void init() {
    }

    /**
     * A sub-section {@code cannons.<name>} declared from another class of the cannon module (WS4a's
     * {@code cannons.npc}, {@code combat.cannon.npc.GunneryConfig}), so that class needs no edit here.
     */
    public static ConfigSection section(String name, String comment) {
        return S.section(name, comment);
    }

    public static double elevationDegrees(int index) {
        return CannonRules.elevationDegrees(index, ELEVATION_STEPS.get(), MIN_ELEVATION.get(), MAX_ELEVATION.get());
    }

    /** CAN4b: the largest traverse step either way. */
    public static int traverseMaxStep() {
        return CannonTraverse.maxStep(TRAVERSE_STEP_DEGREES.get(), TRAVERSE_MAX_DEGREES.get());
    }

    /** CAN4b: the angle of traverse step {@code step}, in degrees (positive clockwise from above). */
    public static double traverseDegrees(int step) {
        return CannonTraverse.degrees(step, TRAVERSE_STEP_DEGREES.get());
    }

    public static int levelStep() {
        return CannonRules.levelStep(ELEVATION_STEPS.get(), MIN_ELEVATION.get(), MAX_ELEVATION.get());
    }

    public static float entityDamage() {
        return CannonRules.entityDamage(DAMAGE.get(), CombatConfig.CANNON_ENTITY_DAMAGE.get());
    }

    /** Blocks a hit may destroy right now: 0 when {@code combat.cannon_block_damage} is off. */
    public static int blocksPerHit() {
        return CombatConfig.CANNON_BLOCK_DAMAGE.get()
                ? CannonRules.blocksPerHit(BLOCKS_PER_HIT.get(), CombatConfig.CANNON_BLOCK_DAMAGE_MULTIPLIER.get()) : 0;
    }

    public static float swivelDamage() {
        return CannonRules.entityDamage(SWIVEL_DAMAGE.get(), CombatConfig.CANNON_ENTITY_DAMAGE.get());
    }

    /** Whether {@code kind} may be loaded now (the chain shot and grapeshot toggles, CAN3). */
    public static boolean allowed(ShotKind kind) {
        return ShotRules.allowed(kind, CHAIN_ENABLED.get(), GRAPE_ENABLED.get());
    }

    /** Start speed of {@code kind} in blocks per tick (CAN3). */
    public static double muzzleVelocity(ShotKind kind) {
        return MUZZLE_VELOCITY.get() * ShotRules.velocityFactor(kind, CHAIN_RANGE_FACTOR.get(), GRAPE_RANGE_FACTOR.get());
    }

    /** Damage of {@code kind} hitting an entity, per pellet for grapeshot (CAN3). */
    public static float entityDamage(ShotKind kind) {
        return switch (kind) {
            case BALL -> entityDamage();
            case CHAIN -> CannonRules.entityDamage(CHAIN_DAMAGE.get(), CombatConfig.CANNON_ENTITY_DAMAGE.get());
            case GRAPE -> CannonRules.entityDamage(GRAPE_DAMAGE.get(), CombatConfig.CANNON_ENTITY_DAMAGE.get());
        };
    }

    /** Blocks a swivel shot may destroy right now: 0 when {@code combat.cannon_block_damage} is off. */
    public static int swivelBlocksPerHit() {
        return CombatConfig.CANNON_BLOCK_DAMAGE.get()
                ? CannonRules.blocksPerHit(SWIVEL_BLOCKS_PER_HIT.get(), CombatConfig.CANNON_BLOCK_DAMAGE_MULTIPLIER.get()) : 0;
    }
}
