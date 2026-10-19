package com.richardsenger.piratesnships.mob.sailor;

import com.richardsenger.piratesnships.combat.melee.npc.DuelistSkill;
import com.richardsenger.piratesnships.core.config.ConfigSection;
import com.richardsenger.piratesnships.core.config.ConfigValue;
import com.richardsenger.piratesnships.mob.MobConfig;

/**
 * Server config section {@code mobs.sailors} (MOB5, docs/design.md §9, §17): armed sailors and sailor looks. The sailor's
 * {@code enabled} toggle stays {@code mobs.sailor.enabled} ({@link MobConfig#enabled}); its flight range stays
 * {@code mobs.sailor_flee_range}.
 */
public final class SailorConfig {

    static final double DEFAULT_MUSKET_SHARE = 0.3;

    private static final ConfigSection S = MobConfig.SAILORS;

    public static final ConfigValue<Boolean> ARMS_ENABLED = S.bool("arms_enabled", true,
            "Sailors may carry a cutlass or a musket and defend themselves and the people around them (off = every sailor "
                    + "is unarmed and runs from danger, as before)");
    public static final ConfigValue<Double> ARMED_FRACTION = S.doubleRange("armed_fraction", 0.25, 0.0, 1.0,
            "Share of naturally spawned sailors (eggs, commands without an arming, structures) that carry a weapon");
    public static final ConfigValue<Double> MUSKET_SHARE = S.doubleRange("musket_share", DEFAULT_MUSKET_SHARE, 0.0, 1.0,
            "Share of the armed sailors that carry a musket instead of a cutlass");
    public static final ConfigValue<Boolean> LOOKS_ENABLED = S.bool("looks_enabled", true,
            "Sailors wear one of several painted looks (off = every new sailor wears the original look)");
    public static final ConfigValue<DuelistSkill> SKILL = S.enumValue("skill", DuelistSkill.PIRATE,
            "Sword skill of a sailor with a cutlass (parry chance, reaction time); scaled by melee.npc_skill_multiplier");
    public static final ConfigValue<Boolean> INFINITE_AMMO = S.bool("infinite_ammo", true,
            "Sailors with a musket never run out of shot (off = each carries mobs.musket_shots shots)");
    public static final ConfigValue<Double> DEFEND_RANGE = S.doubleRange("defend_range", 12.0, 1.0, 48.0,
            "Blocks within which an armed sailor takes on whoever hurt a sailor, villager, harbor master or crew member, "
                    + "and the villager-hunting monsters (#pirates_n_ships:hunts_npcs)");
    public static final ConfigValue<Boolean> DEFEND_PLAYERS = S.bool("defend_players", true,
            "Armed sailors also fight players who hurt them or the people around them (off = they only fight mobs; a "
                    + "player is never attacked unprovoked either way)");
    public static final ConfigValue<Integer> HIRE_CONFIRM_TICKS = S.intRange("hire_confirm_ticks", 200, 20, 1200,
            "Ticks within which a second sneak-use on a sailor in a port hires them after the first named the fee");

    private SailorConfig() {
    }

    /** Loads the class so the values above are declared in time. Called from {@code MobConfig.init}. */
    public static void init() {
    }
}
