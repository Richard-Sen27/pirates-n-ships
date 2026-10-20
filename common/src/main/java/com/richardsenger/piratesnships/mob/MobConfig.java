package com.richardsenger.piratesnships.mob;

import com.richardsenger.piratesnships.combat.melee.npc.DuelistSkill;
import com.richardsenger.piratesnships.core.config.ConfigSection;
import com.richardsenger.piratesnships.core.config.ConfigValue;
import com.richardsenger.piratesnships.core.config.ModConfigs;

import java.util.EnumMap;
import java.util.Map;

/**
 * Server config section {@code mobs} (docs/design.md §9, §17): the humanoid mobs' toggles, hostility, duelist skill,
 * musket and drop settings. The navy's wanted-level threshold is the law's {@code law.world.navy_hostility_threshold}.
 */
public final class MobConfig {

    private static final ConfigSection S = ModConfigs.server("mobs", "Pirates, sailors, navy soldiers and officers");

    // --- hostility ----------------------------------------------------------------------------------------------
    public static final ConfigValue<Boolean> PIRATES_HOSTILE = S.bool("pirates_hostile", true,
            "Pirates attack players on sight (off = they only fight back)");
    public static final ConfigValue<Boolean> NAVY_HOSTILE = S.bool("navy_hostile", true,
            "Navy soldiers and officers attack players and NPCs the law wants (wanted level from law.world.navy_hostility_threshold)");
    public static final ConfigValue<Boolean> FACTIONS_FIGHT = S.bool("factions_fight", true,
            "Pirates and navy attack each other on sight");
    public static final ConfigValue<Double> DETECTION_RANGE = S.doubleRange("detection_range", 16.0, 1.0, 64.0,
            "Blocks within which a mob notices a player it is hostile to (and keeps following a target)");
    public static final ConfigValue<Double> FACTION_FIGHT_RANGE = S.doubleRange("faction_fight_range", 12.0, 1.0, 64.0,
            "Blocks within which pirates and navy notice each other");
    public static final ConfigValue<Integer> GRUDGE_TICKS = S.intRange("grudge_ticks", 600, 0, 24000,
            "Ticks a mob keeps fighting someone who hit it, even if it would not attack them on sight");
    public static final ConfigValue<Double> SAILOR_FLEE_RANGE = S.doubleRange("sailor_flee_range", 8.0, 1.0, 32.0,
            "Blocks within which sailors run from pirates, monsters and anyone targeting them");

    // --- monsters and NPCs (MOB3) -------------------------------------------------------------------------------
    // MOB7 (the human, 2026-10-19): off by default, so a village does not die off night after night; the village watch
    // fights the monsters that come anyway, and the toggle brings the hunt back for a harder world
    public static final ConfigValue<Boolean> MONSTERS_ATTACK_NPCS = S.bool("monsters_attack_npcs", false,
            "Zombies, husks, drowned, zombie villagers, illagers and ravagers (#pirates_n_ships:hunts_npcs) treat crew "
                    + "members, sailors, villagers and harbor masters like vanilla villagers; a person aboard a ship only by a "
                    + "monster on the same ship. Off by default, so the villages are not emptied by every night's monsters");
    public static final ConfigValue<Boolean> CREW_FIGHT_MONSTERS = S.bool("crew_fight_monsters", true,
            "Crew members with a weapon in hand fight monsters that hunt or hit them; unarmed ones run (off = they stand)");
    public static final ConfigValue<Double> CREW_DEFENCE_RANGE = S.doubleRange("crew_defence_range", 12.0, 1.0, 32.0,
            "Blocks within which a crew member notices a monster hunting it (to fight it, or to run from it)");
    public static final ConfigValue<Boolean> SHARKS_ATTACK_NPCS = S.bool("sharks_attack_npcs", true,
            "Sharks hunt crew members, sailors, pirates, navy and villagers in the water (off = only players and animals)");
    public static final ConfigValue<Boolean> KRAKEN_TAKES_CREW = S.bool("kraken_takes_crew", true,
            "The kraken's deck swipes knock crew and other NPCs overboard and its tentacles grab them in the water like players");

    // --- duelists -----------------------------------------------------------------------------------------------
    public static final ConfigValue<DuelistSkill> PIRATE_SKILL = S.enumValue("pirate_skill", DuelistSkill.PIRATE,
            "Sword skill of pirates (the cutthroat and the pistoleer; parry chance, reaction time); scaled by melee.npc_skill_multiplier");
    public static final ConfigValue<DuelistSkill> OFFICER_SKILL = S.enumValue("officer_skill", DuelistSkill.NAVY_OFFICER,
            "Sword skill of navy officers; scaled by melee.npc_skill_multiplier");
    public static final ConfigValue<Integer> DUELIST_ATTACK_PAUSE = S.intRange("duelist_attack_pause_ticks", 15, 0, 200,
            "Least ticks a duelist waits between two attacks (a random extra of up to the same again is added)");
    public static final ConfigValue<Double> DUELIST_GUARD_STAMINA = S.doubleRange("duelist_guard_stamina", 25.0, 0.0, 10000.0,
            "Duelists only raise their guard with at least this much stamina");
    public static final ConfigValue<Double> DUELIST_CHASE_SPEED = S.doubleRange("duelist_chase_speed", 1.15, 0.5, 3.0,
            "Speed multiplier of a sword-fighting mob closing in on its target. At 1.0 a pirate is a little slower than a "
                    + "walking player; 1.15 is a little faster than walking and slower than sprinting");
    public static final ConfigValue<Double> DUELIST_APPROACH_MARGIN = S.doubleRange("duelist_approach_margin", 1.0, 0.0, 4.0,
            "A duelist walks in until its target is this many blocks inside its weapon's reach, then stands its ground");
    public static final ConfigValue<Double> DUELIST_REACH_MARGIN = S.doubleRange("duelist_reach_margin", 0.3, 0.0, 2.0,
            "A duelist starts an attack only when its target is expected to be this many blocks inside its reach at the "
                    + "first hit frame (it accounts for the target and itself moving during the wind-up)");

    // --- musketeers ---------------------------------------------------------------------------------------------
    public static final ConfigValue<Integer> MUSKET_RELOAD_TICKS = S.intRange("musket_reload_ticks", 100, 1, 1200,
            "Ticks a navy soldier needs to reload its musket");
    public static final ConfigValue<Integer> MUSKET_AIM_TICKS = S.intRange("musket_aim_ticks", 20, 0, 200,
            "Ticks of steady aim before a navy soldier fires");
    public static final ConfigValue<Boolean> NAVY_INFINITE_AMMO = S.bool("navy_infinite_ammo", true,
            "Navy soldiers never run out of shot (off = each carries musket_shots shots)");
    public static final ConfigValue<Integer> MUSKET_SHOTS = S.intRange("musket_shots", 12, 0, 1000,
            "Shots a navy soldier carries when navy_infinite_ammo is off");
    public static final ConfigValue<Double> MUSKET_RANGE = S.doubleRange("musket_range", 20.0, 2.0, 64.0,
            "Farthest distance a navy soldier shoots at");
    public static final ConfigValue<Double> MUSKET_MIN_RANGE = S.doubleRange("musket_min_range", 4.0, 0.0, 32.0,
            "A navy soldier backs off from targets closer than this");
    public static final ConfigValue<Double> SHOVE_RANGE = S.doubleRange("shove_range", 1.8, 0.0, 8.0,
            "A navy soldier shoves targets this close with the musket butt");
    public static final ConfigValue<Double> SHOVE_DAMAGE = S.doubleRange("shove_damage", 2.0, 0.0, 100.0,
            "Damage of a musket-butt shove");
    public static final ConfigValue<Double> SHOVE_KNOCKBACK = S.doubleRange("shove_knockback", 1.0, 0.0, 10.0,
            "Knockback strength of a musket-butt shove");
    public static final ConfigValue<Integer> SHOVE_COOLDOWN = S.intRange("shove_cooldown_ticks", 30, 1, 1200,
            "Ticks between two shoves");

    // --- drops --------------------------------------------------------------------------------------------------
    public static final ConfigValue<Boolean> DROPS = S.bool("drops", true,
            "Mobs drop their loot table (doubloons and cutlasses from pirates, shot and gunpowder from navy)");

    // --- per type -----------------------------------------------------------------------------------------------
    /**
     * The {@code mobs.captain} section (BOS1): the pirate captain's {@code enabled} and {@code peaceful} toggles are
     * declared here with the other types', the rest by {@code mob.captain.CaptainConfig}.
     */
    public static final ConfigSection CAPTAIN = S.section("captain",
            "The named pirate captain of each pirate island (captain's hut), his bounty and his duel");
    /**
     * The {@code mobs.harbor_master} section (PRT1a): the harbor master's {@code enabled} toggle is declared here with
     * the other types', the rest by {@code mob.harbor.HarborMasterConfig}.
     */
    public static final ConfigSection HARBOR_MASTER = S.section("harbor_master",
            "The harbor master behind every port's harbor desk: talking to him opens the desk");

    /**
     * The {@code mobs.villagers} section (LIFE1): the villager's {@code enabled} toggle is declared here with the other
     * types', the rest by {@code mob.village.VillagerConfig}.
     */
    public static final ConfigSection VILLAGERS = S.section("villagers",
            "The people of the seafarer villages: roles, outfits, daily routines, the market stalls");

    /** The {@code mobs.sailors} section (MOB5), filled by {@code mob.sailor.SailorConfig}: armed sailors and looks. */
    public static final ConfigSection SAILORS = S.section("sailors",
            "Armed sailors (a cutlass or a musket, defending the people around them) and the sailors' painted looks");

    /** The {@code mobs.squad} section (MOB2), filled by {@code mob.squad.SquadConfig}. */
    public static final ConfigSection SQUAD = S.section("squad",
            "Navy officers leading squads of their outpost's garrison on patrol");
    /** The {@code mobs.village_watch} section (MOB7), filled by {@code mob.watch.WatchConfig}. */
    public static final ConfigSection VILLAGE_WATCH = S.section("village_watch",
            "The village watch: armed watchmen who guard every seafarer village by day and walk its streets at night");
    /** The {@code mobs.seagulls} section (MOB8), filled by {@code mob.seagull.SeagullConfig}. */
    public static final ConfigSection SEAGULLS = S.section("seagulls",
            "Seagulls: flocks over harbors, ships at sea and wrecks by day, perching on masts, piles and roofs");
    private static final Map<MobKind, ConfigSection> SECTIONS = new EnumMap<>(MobKind.class);
    private static final Map<MobKind, ConfigValue<Boolean>> ENABLED = new EnumMap<>(MobKind.class);
    private static final Map<MobKind, ConfigValue<Boolean>> PEACEFUL = new EnumMap<>(MobKind.class);

    static {
        for (MobKind kind : MobKind.values()) {
            ConfigSection t = switch (kind) {
                case PIRATE_CAPTAIN -> CAPTAIN;
                case HARBOR_MASTER -> HARBOR_MASTER;
                case VILLAGER -> VILLAGERS;
                default -> S.section(kind.id(), "The " + kind.id().replace('_', ' '));
            };
            SECTIONS.put(kind, t);
            ENABLED.put(kind, t.bool("enabled", true,
                    "This mob exists: off = it can't be spawned and existing ones disappear"));
            if (kind.faction() != MobFaction.CIVILIAN) {
                PEACEFUL.put(kind, t.bool("peaceful", false, "Never attacks anyone and doesn't fight back"));
            }
        }
    }

    // --- shark (M4, docs/design.md §12) ------------------------------------------------------------------------
    private static final ConfigSection SHARK = S.section("shark", "The shark: hunts swimmers in the oceans");
    public static final ConfigValue<Boolean> SHARK_ENABLED = SHARK.bool("enabled", true,
            "Sharks exist: off = they don't spawn, can't be spawned, and existing ones disappear");
    public static final ConfigValue<Boolean> SHARK_PEACEFUL = SHARK.bool("peaceful", false,
            "Sharks never attack anyone and don't fight back");
    public static final ConfigValue<Integer> SHARK_SPAWN_WEIGHT = SHARK.intRange("spawn_weight", 8, 0, 100,
            "Natural spawn weight among the water creatures of ocean biomes (squid 1-10, dolphin 1-2; 0 = no natural spawns). Read at server start");
    public static final ConfigValue<Integer> SHARK_MIN_GROUP = SHARK.intRange("min_group", 1, 1, 8,
            "Fewest sharks in a naturally spawned group. Read at server start");
    public static final ConfigValue<Integer> SHARK_MAX_GROUP = SHARK.intRange("max_group", 2, 1, 8,
            "Most sharks in a naturally spawned group (at least min_group). Read at server start");
    public static final ConfigValue<Double> SHARK_DETECTION_RANGE = SHARK.doubleRange("detection_range", 16.0, 1.0, 64.0,
            "Blocks within which a shark notices prey in the water");
    public static final ConfigValue<Integer> SHARK_CIRCLE_TICKS = SHARK.intRange("circle_ticks", 60, 0, 1200,
            "Ticks a shark circles its prey before each charge");
    public static final ConfigValue<Integer> SHARK_BITE_COOLDOWN = SHARK.intRange("bite_cooldown_ticks", 30, 1, 1200,
            "Least ticks between two bites");
    public static final ConfigValue<Integer> SHARK_GIVE_UP_TICKS = SHARK.intRange("give_up_ticks", 200, 20, 12000,
            "A shark that hasn't bitten its prey for this many ticks loses interest (and ignores it as long again)");
    public static final ConfigValue<Double> SHARK_FRENZY_FRACTION = SHARK.doubleRange("frenzy_health_fraction", 0.4, 0.0, 1.0,
            "Blood frenzy: prey below this fraction of its health is charged without circling (0 = never)");
    public static final ConfigValue<Double> SHARK_BITE_DAMAGE = SHARK.doubleRange("bite_damage", 6.0, 0.0, 100.0,
            "Damage of a bite");
    public static final ConfigValue<Double> SHARK_KNOCKBACK = SHARK.doubleRange("knockback", 0.5, 0.0, 5.0,
            "Knockback strength of a bite");

    // --- kraken (K1a, docs/design.md §12) -------------------------------------------------------------------------
    /**
     * The {@code mobs.kraken} section, filled by {@code mob.kraken.KrakenConfig}. The kraken's toggle and frequency are
     * {@code hazards.kraken.enabled} and {@code hazards.kraken.chance_per_day} (§17 "Hazards").
     */
    public static final ConfigSection KRAKEN = S.section("kraken",
            "The kraken's fight (whether and how often it appears: hazards.kraken)");

    private MobConfig() {
    }

    public static SharkRules.Params sharkRules() {
        return new SharkRules.Params(SHARK_PEACEFUL.get(), SHARK_DETECTION_RANGE.get());
    }

    public static SharkHunt.Params sharkHunt() {
        return new SharkHunt.Params(SHARK_CIRCLE_TICKS.get(), SHARK_BITE_COOLDOWN.get(), SHARK_GIVE_UP_TICKS.get());
    }

    /** Loads the class so the values above are declared in time. Called from {@code registerConfig()}. */
    public static void init() {
        com.richardsenger.piratesnships.mob.kraken.KrakenConfig.init();
        com.richardsenger.piratesnships.mob.captain.CaptainConfig.init();
        com.richardsenger.piratesnships.mob.harbor.HarborMasterConfig.init();
        com.richardsenger.piratesnships.mob.sailor.SailorConfig.init(); // MOB5
        com.richardsenger.piratesnships.mob.pirate.PirateKindConfig.init(); // MOB4
        com.richardsenger.piratesnships.mob.watch.WatchConfig.init(); // MOB7
        com.richardsenger.piratesnships.mob.seagull.SeagullConfig.init(); // MOB8
    }

    /** The section {@code mobs.<kind>} of a type (MOB4: {@code mobs.pirate.kinds} lives under the pirate's). */
    public static ConfigSection section(MobKind kind) {
        return SECTIONS.get(kind);
    }

    public static ConfigValue<Boolean> enabled(MobKind kind) {
        return ENABLED.get(kind);
    }

    /** The peaceful toggle of a fighting type ({@code null} for sailors, which never fight). */
    public static ConfigValue<Boolean> peaceful(MobKind kind) {
        return PEACEFUL.get(kind);
    }

    public static boolean isPeaceful(MobKind kind) {
        ConfigValue<Boolean> v = PEACEFUL.get(kind);
        return v == null || v.get();
    }

    /** Hostility switches as seen by a mob of {@code kind}. */
    public static HostilityRules.Params hostility(MobKind kind) {
        return new HostilityRules.Params(PIRATES_HOSTILE.get(), NAVY_HOSTILE.get(), FACTIONS_FIGHT.get(), isPeaceful(kind));
    }

    /** The configured sword skill of a duelist type ({@code null} for the others). */
    public static DuelistSkill skill(MobKind kind) {
        return switch (kind) {
            case PIRATE -> PIRATE_SKILL.get();
            case NAVY_OFFICER -> OFFICER_SKILL.get();
            case PIRATE_CAPTAIN -> com.richardsenger.piratesnships.mob.captain.CaptainConfig.SKILL.get();
            default -> kind.defaultSkill();
        };
    }

    public static MusketRules.Params musket() {
        return new MusketRules.Params(MUSKET_RANGE.get(), MUSKET_MIN_RANGE.get(), SHOVE_RANGE.get(), MUSKET_AIM_TICKS.get());
    }
}
