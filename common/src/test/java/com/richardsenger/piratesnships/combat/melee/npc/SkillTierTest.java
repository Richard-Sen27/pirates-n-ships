package com.richardsenger.piratesnships.combat.melee.npc;

import com.richardsenger.piratesnships.combat.melee.MeleeConfig;
import com.richardsenger.piratesnships.combat.melee.rules.MeleeParams;
import com.richardsenger.piratesnships.core.gametest.ConfigOverrides;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SkillTierTest {

    /** The six presets before MOB4, in declaration order. */
    private static final DuelistSkill[] CORE = {DuelistSkill.CLUMSY_SAILOR, DuelistSkill.SAILOR, DuelistSkill.NAVY_SOLDIER,
            DuelistSkill.PIRATE, DuelistSkill.NAVY_OFFICER, DuelistSkill.PIRATE_CAPTAIN};

    @Test
    void presetsGetStrictlyBetter() {
        DuelistSkill[] all = CORE;
        for (int i = 0; i < all.length; i++) assertEquals(i, all[i].ordinal(), all[i] + " keeps its place");
        for (int i = 1; i < all.length; i++) {
            SkillTier lo = all[i - 1].base(), hi = all[i].base();
            assertTrue(hi.parryChance() > lo.parryChance(), all[i] + " parries more");
            assertTrue(hi.reactionTicks() < lo.reactionTicks(), all[i] + " reacts faster");
            assertTrue(hi.feintFrequency() >= lo.feintFrequency(), all[i] + " feints at least as often");
        }
        assertEquals(DuelistSkill.CLUMSY_SAILOR, all[0]);
        assertEquals(DuelistSkill.PIRATE_CAPTAIN, all[all.length - 1]);
    }

    /** MOB4: deckhand below the pirate, bosun between the pirate and the officer, on parry chance and reaction time. */
    @Test
    void pirateKindPresetsSitAroundThePirate() {
        SkillTier deckhand = DuelistSkill.PIRATE_DECKHAND.base(), pirate = DuelistSkill.PIRATE.base(),
                bosun = DuelistSkill.PIRATE_BOSUN.base(), officer = DuelistSkill.NAVY_OFFICER.base();
        assertTrue(deckhand.parryChance() < pirate.parryChance(), "the deckhand parries less than a pirate");
        assertTrue(deckhand.reactionTicks() > pirate.reactionTicks(), "the deckhand reacts slower than a pirate");
        assertTrue(deckhand.feintFrequency() < pirate.feintFrequency(), "the deckhand feints less");
        assertTrue(bosun.parryChance() > pirate.parryChance() && bosun.parryChance() < officer.parryChance(), "bosun parry between");
        assertTrue(bosun.reactionTicks() < pirate.reactionTicks() && bosun.reactionTicks() >= officer.reactionTicks(), "bosun reaction between");
        assertTrue(bosun.feintFrequency() > pirate.feintFrequency() && bosun.feintFrequency() < officer.feintFrequency(), "bosun feints between");
        assertEquals(DuelistSkill.values().length - 2, DuelistSkill.PIRATE_DECKHAND.ordinal(), "appended after the old presets");
    }

    @Test
    void multiplierScalesAndClamps() {
        SkillTier t = new SkillTier(0.6, 6, 0.3);
        assertEquals(t, t.scaled(1.0));
        SkillTier half = t.scaled(0.5);
        assertEquals(0.3, half.parryChance(), 1e-9);
        assertEquals(12, half.reactionTicks());
        assertEquals(0.15, half.feintFrequency(), 1e-9);
        SkillTier dbl = t.scaled(2.0);
        assertEquals(1.0, dbl.parryChance(), 1e-9, "clamped");
        assertEquals(3, dbl.reactionTicks());
        assertEquals(new SkillTier(0, SkillTier.MAX_REACTION_TICKS, 0), t.scaled(0));
        assertEquals(new SkillTier(0, SkillTier.MAX_REACTION_TICKS, 0), t.scaled(Double.NaN));
        assertEquals(SkillTier.MAX_REACTION_TICKS, new SkillTier(0.1, 80, 0).scaled(0.1).reactionTicks());
    }

    @Test
    void configMultiplierReachesTheTier() {
        var h = ConfigOverrides.apply(MeleeConfig.NPC_SKILL, 0.5);
        try {
            MeleeParams p = MeleeConfig.params();
            assertEquals(0.5, p.npcSkillMultiplier());
            assertEquals(DuelistSkill.PIRATE_CAPTAIN.base().scaled(0.5), DuelistSkill.PIRATE_CAPTAIN.tier(p.npcSkillMultiplier()));
        } finally {
            h.restore();
        }
        assertEquals(MeleeParams.DEFAULTS, MeleeConfig.params(), "config defaults equal the pure defaults");
    }
}
