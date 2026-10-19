package com.richardsenger.piratesnships.mob.pirate;

import com.richardsenger.piratesnships.combat.melee.npc.DuelistSkill;
import com.richardsenger.piratesnships.core.config.ConfigSection;
import com.richardsenger.piratesnships.core.config.ConfigValue;
import com.richardsenger.piratesnships.mob.MobConfig;
import com.richardsenger.piratesnships.mob.MobKind;
import com.richardsenger.piratesnships.mob.MusketRules;

import java.util.EnumMap;
import java.util.Map;

/**
 * Server config section {@code mobs.pirate.kinds} (MOB4, docs/design.md §9 "Pirate kinds", §17): whether pirates come
 * in kinds, the roll weights, the deckhand's and bosun's skill, each kind's health, the pistoleer's pistol, the
 * musketeers' ammunition and the weapon drop chances. Every value is read live where it is used.
 */
public final class PirateKindConfig {

    private static final ConfigSection S = MobConfig.section(MobKind.PIRATE).section("kinds",
            "Pirate kinds (MOB4): deckhand, cutthroat, pistoleer, musketeer and bosun, each with its weapon, skill, health, look and loot");

    public static final ConfigValue<Boolean> ENABLED = S.bool("enabled", true,
            "Pirates come in kinds, rolled at spawn by the weights below (off = every new pirate is a cutthroat, today's cutlass pirate)");

    private static final Map<PirateKind, ConfigValue<Integer>> WEIGHTS = new EnumMap<>(PirateKind.class);
    private static final Map<PirateKind, ConfigValue<Integer>> HEALTH = new EnumMap<>(PirateKind.class);

    static {
        for (PirateKind k : PirateKind.values()) {
            WEIGHTS.put(k, S.intRange(k.id() + "_weight", k.defaultWeight(), 0, 1000,
                    "Roll weight of the " + k.id() + " among new pirates (0 = never; all 0 = cutthroats)"));
        }
        for (PirateKind k : PirateKind.values()) {
            HEALTH.put(k, S.intRange(k.id() + "_health", k.defaultHealth(), 1, 1024,
                    "Max health of a " + k.id() + " (set when its kind is rolled)"));
        }
    }

    public static final ConfigValue<DuelistSkill> DECKHAND_SKILL = S.enumValue("deckhand_skill", DuelistSkill.PIRATE_DECKHAND,
            "Sword skill of deckhands; scaled by melee.npc_skill_multiplier (cutthroats and pistoleers use mobs.pirate_skill)");
    public static final ConfigValue<DuelistSkill> BOSUN_SKILL = S.enumValue("bosun_skill", DuelistSkill.PIRATE_BOSUN,
            "Sword skill of bosuns; scaled by melee.npc_skill_multiplier");

    public static final ConfigValue<Double> PISTOL_RANGE = S.doubleRange("pistol_range", 10.0, 1.0, 32.0,
            "Farthest distance a pistoleer shoots its pistol at");
    public static final ConfigValue<Double> PISTOL_MIN_RANGE = S.doubleRange("pistol_min_range", 3.0, 0.0, 16.0,
            "Closer than this a pistoleer leaves the pistol and fights with the cutlass");
    public static final ConfigValue<Integer> PISTOL_RELOAD_TICKS = S.intRange("pistol_reload_ticks", 80, 1, 1200,
            "Ticks a pistoleer needs to reload its pistol (it reloads once: two shots in all, then only the cutlass)");
    public static final ConfigValue<Boolean> INFINITE_AMMO = S.bool("infinite_ammo", true,
            "Pirate musketeers never run out of shot (off = each carries mobs.musket_shots shots). Pistoleers always have two shots");

    public static final ConfigValue<Double> MUSKET_DROP_CHANCE = S.doubleRange("musket_drop_chance", 0.1, 0.0, 1.0,
            "Chance that a musketeer killed by a player drops its musket (with mobs.drops on)");
    public static final ConfigValue<Double> PISTOL_DROP_CHANCE = S.doubleRange("pistol_drop_chance", 0.1, 0.0, 1.0,
            "Chance that a pistoleer killed by a player drops its pistol (with mobs.drops on)");
    public static final ConfigValue<Double> SABER_DROP_CHANCE = S.doubleRange("saber_drop_chance", 0.15, 0.0, 1.0,
            "Chance that a bosun killed by a player drops its saber (with mobs.drops on)");

    private PirateKindConfig() {
    }

    /** Loads the class so the values above are declared in time (from {@code MobConfig.init}). */
    public static void init() {
    }

    public static ConfigValue<Integer> weight(PirateKind kind) {
        return WEIGHTS.get(kind);
    }

    public static ConfigValue<Integer> health(PirateKind kind) {
        return HEALTH.get(kind);
    }

    /** The configured weights in {@link PirateKind#values()} order. */
    public static int[] weights() {
        PirateKind[] all = PirateKind.values();
        int[] w = new int[all.length];
        for (int i = 0; i < all.length; i++) w[i] = WEIGHTS.get(all[i]).get();
        return w;
    }

    /** The sword skill of a kind ({@code null}: the musketeer). */
    public static DuelistSkill skill(PirateKind kind) {
        return switch (kind) {
            case DECKHAND -> DECKHAND_SKILL.get();
            case BOSUN -> BOSUN_SKILL.get();
            case MUSKETEER -> null;
            default -> MobConfig.PIRATE_SKILL.get();
        };
    }

    /** The drop chance of a kind's own weapon (0 for the cutlass kinds: their cutlass drops through the loot table). */
    public static double weaponDropChance(PirateKind kind) {
        return switch (kind.weapon()) {
            case MUSKET -> MUSKET_DROP_CHANCE.get();
            case PISTOL -> PISTOL_DROP_CHANCE.get();
            case SABER -> SABER_DROP_CHANCE.get();
            case CUTLASS -> 0.0;
        };
    }

    public static MusketRules.PistolParams pistol() {
        return new MusketRules.PistolParams(PISTOL_RANGE.get(), PISTOL_MIN_RANGE.get(), MobConfig.MUSKET_AIM_TICKS.get());
    }
}
