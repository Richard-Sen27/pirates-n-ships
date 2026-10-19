package com.richardsenger.piratesnships.mob;

import org.junit.jupiter.api.Test;

import static com.richardsenger.piratesnships.mob.HostilityRules.Target;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HostilityRulesTest {

    private static final HostilityRules.Params DEFAULTS = new HostilityRules.Params(true, true, true, false);
    private static final Target INNOCENT = Target.ofPlayer(false, false);
    private static final Target WANTED = Target.ofPlayer(false, true);
    private static final Target CREATIVE = Target.ofPlayer(true, true);

    @Test
    void piratesAttackPlayersAndNavyByDefault() {
        assertTrue(HostilityRules.attacksOnSight(MobFaction.PIRATE, INNOCENT, DEFAULTS));
        assertTrue(HostilityRules.attacksOnSight(MobFaction.PIRATE, Target.ofMob(MobFaction.NAVY), DEFAULTS));
        assertFalse(HostilityRules.attacksOnSight(MobFaction.PIRATE, Target.ofMob(MobFaction.PIRATE), DEFAULTS));
        assertFalse(HostilityRules.attacksOnSight(MobFaction.PIRATE, Target.ofMob(MobFaction.CIVILIAN), DEFAULTS));
        assertFalse(HostilityRules.attacksOnSight(MobFaction.PIRATE, Target.ofMonster(), DEFAULTS));
    }

    @Test
    void piratesHostileOffSparesPlayersButNotNavy() {
        var p = new HostilityRules.Params(false, true, true, false);
        assertFalse(HostilityRules.attacksOnSight(MobFaction.PIRATE, INNOCENT, p));
        assertTrue(HostilityRules.attacksOnSight(MobFaction.PIRATE, Target.ofMob(MobFaction.NAVY), p));
    }

    @Test
    void navyAttacksWantedPlayersAndPiratesOnly() {
        assertTrue(HostilityRules.attacksOnSight(MobFaction.NAVY, WANTED, DEFAULTS));
        assertFalse(HostilityRules.attacksOnSight(MobFaction.NAVY, INNOCENT, DEFAULTS));
        assertTrue(HostilityRules.attacksOnSight(MobFaction.NAVY, Target.ofMob(MobFaction.PIRATE), DEFAULTS));
        assertFalse(HostilityRules.attacksOnSight(MobFaction.NAVY, Target.ofMob(MobFaction.NAVY), DEFAULTS));
        assertFalse(HostilityRules.attacksOnSight(MobFaction.NAVY, Target.ofMob(MobFaction.CIVILIAN), DEFAULTS));
        assertFalse(HostilityRules.attacksOnSight(MobFaction.NAVY, WANTED, new HostilityRules.Params(true, false, true, false)),
                "navy_hostile off spares wanted players");
    }

    @Test
    void factionsFightOffKeepsThemApart() {
        var p = new HostilityRules.Params(true, true, false, false);
        assertFalse(HostilityRules.attacksOnSight(MobFaction.NAVY, Target.ofMob(MobFaction.PIRATE), p));
        assertFalse(HostilityRules.attacksOnSight(MobFaction.PIRATE, Target.ofMob(MobFaction.NAVY), p));
    }

    @Test
    void creativePlayersAndPeacefulMobsNeverFight() {
        for (MobFaction f : MobFaction.values()) {
            assertFalse(HostilityRules.attacksOnSight(f, CREATIVE, DEFAULTS), f + " attacks a creative player");
            assertFalse(HostilityRules.retaliates(f, CREATIVE, DEFAULTS));
        }
        var peaceful = new HostilityRules.Params(true, true, true, true);
        assertFalse(HostilityRules.attacksOnSight(MobFaction.PIRATE, INNOCENT, peaceful));
        assertFalse(HostilityRules.attacksOnSight(MobFaction.NAVY, WANTED, peaceful));
        assertFalse(HostilityRules.retaliates(MobFaction.PIRATE, INNOCENT, peaceful));
    }

    @Test
    void sailorsNeverAttackOrRetaliate() {
        assertFalse(HostilityRules.attacksOnSight(MobFaction.CIVILIAN, WANTED, DEFAULTS));
        assertFalse(HostilityRules.attacksOnSight(MobFaction.CIVILIAN, Target.ofMonster(), DEFAULTS));
        assertFalse(HostilityRules.retaliates(MobFaction.CIVILIAN, INNOCENT, DEFAULTS));
    }

    @Test
    void grudgeKeepsATargetTheMobWouldNotPick() {
        var passivePirates = new HostilityRules.Params(false, true, true, false);
        assertFalse(HostilityRules.keepsTarget(MobFaction.PIRATE, INNOCENT, passivePirates, false));
        assertTrue(HostilityRules.keepsTarget(MobFaction.PIRATE, INNOCENT, passivePirates, true));
        assertTrue(HostilityRules.keepsTarget(MobFaction.NAVY, INNOCENT, DEFAULTS, true), "navy hits back at an innocent attacker");
        assertFalse(HostilityRules.keepsTarget(MobFaction.NAVY, Target.ofMob(MobFaction.NAVY), DEFAULTS, true), "no feuds inside a faction");
        assertTrue(HostilityRules.keepsTarget(MobFaction.NAVY, WANTED, DEFAULTS, false));
    }

    @Test
    void sailorsFleeFromThreats() {
        assertTrue(HostilityRules.flees(MobFaction.CIVILIAN, Target.ofMonster(), false, true));
        assertTrue(HostilityRules.flees(MobFaction.CIVILIAN, Target.ofMob(MobFaction.PIRATE), false, true));
        assertFalse(HostilityRules.flees(MobFaction.CIVILIAN, Target.ofMob(MobFaction.PIRATE), false, false));
        assertFalse(HostilityRules.flees(MobFaction.CIVILIAN, Target.ofMob(MobFaction.NAVY), false, true));
        assertTrue(HostilityRules.flees(MobFaction.CIVILIAN, Target.ofMob(MobFaction.NAVY), true, true), "anyone targeting it");
        assertFalse(HostilityRules.flees(MobFaction.CIVILIAN, INNOCENT, false, true));
        assertFalse(HostilityRules.flees(MobFaction.PIRATE, Target.ofMonster(), true, true), "only sailors flee");
    }

    // --- MOB5: armed civilians defend, never attack unprovoked ------------------------------------------------------

    private static HostilityRules.Provocation why(boolean me, boolean people, boolean hunter, boolean inRange) {
        return new HostilityRules.Provocation(me, people, hunter, inRange);
    }

    @Test
    void armedCiviliansNeverAttackAPlayerWhoDidNothing() {
        assertFalse(HostilityRules.defends(MobFaction.CIVILIAN, INNOCENT, HostilityRules.Provocation.NONE, true));
        assertFalse(HostilityRules.defends(MobFaction.CIVILIAN, WANTED, why(false, false, false, true), true), "a bounty is no reason");
        assertFalse(HostilityRules.defends(MobFaction.CIVILIAN, Target.ofPlayer(false, false, com.richardsenger.piratesnships.law.flag.ShipStance.JOLLY_ROGER),
                why(false, false, false, true), true), "nor a Jolly Roger");
        assertFalse(HostilityRules.defends(MobFaction.CIVILIAN, Target.ofMob(MobFaction.PIRATE), why(false, false, false, true), true),
                "nor a pirate standing by");
    }

    @Test
    void armedCiviliansFightTheirOwnAttacker() {
        assertTrue(HostilityRules.defends(MobFaction.CIVILIAN, INNOCENT, why(true, false, false, false), true), "a player who hit it");
        assertTrue(HostilityRules.defends(MobFaction.CIVILIAN, Target.ofMob(MobFaction.PIRATE), why(true, false, false, false), true));
        assertTrue(HostilityRules.defends(MobFaction.CIVILIAN, Target.ofMob(MobFaction.NAVY), why(true, false, false, false), true));
        assertFalse(HostilityRules.defends(MobFaction.CIVILIAN, CREATIVE, why(true, false, false, true), true), "creative is exempt");
        assertFalse(HostilityRules.defends(MobFaction.CIVILIAN, INNOCENT.withTruce(true), why(true, false, false, true), true), "a truce");
    }

    @Test
    void armedCiviliansFightAttackersOfTheirPeopleInRange() {
        assertTrue(HostilityRules.defends(MobFaction.CIVILIAN, Target.ofMob(MobFaction.PIRATE), why(false, true, false, true), true));
        assertTrue(HostilityRules.defends(MobFaction.CIVILIAN, INNOCENT, why(false, true, false, true), true), "a player who hit a villager");
        assertTrue(HostilityRules.defends(MobFaction.CIVILIAN, new Target(null, false, false, false, false), why(false, true, false, true), true),
                "a crew member who hit one");
        assertFalse(HostilityRules.defends(MobFaction.CIVILIAN, Target.ofMob(MobFaction.PIRATE), why(false, true, false, false), true),
                "out of range");
        assertFalse(HostilityRules.defends(MobFaction.CIVILIAN, Target.ofMob(MobFaction.CIVILIAN), why(true, true, false, true), true),
                "never its own kind");
    }

    @Test
    void armedCiviliansFightHuntingMonstersInRange() {
        assertTrue(HostilityRules.defends(MobFaction.CIVILIAN, Target.ofMonster(), why(false, false, true, true), true));
        assertFalse(HostilityRules.defends(MobFaction.CIVILIAN, Target.ofMonster(), why(false, false, true, false), true), "out of range");
        assertFalse(HostilityRules.defends(MobFaction.CIVILIAN, Target.ofMonster(), why(false, false, false, true), true),
                "a monster that hunts no people (a creeper, a skeleton) is left to the player");
    }

    @Test
    void defendPlayersOffIgnoresPlayerAttackersOnly() {
        assertFalse(HostilityRules.defends(MobFaction.CIVILIAN, INNOCENT, why(true, true, false, true), false));
        assertTrue(HostilityRules.defends(MobFaction.CIVILIAN, Target.ofMob(MobFaction.PIRATE), why(true, false, false, true), false));
        assertTrue(HostilityRules.defends(MobFaction.CIVILIAN, Target.ofMonster(), why(false, false, true, true), false));
    }

    @Test
    void onlyCiviliansDefendThisWay() {
        assertFalse(HostilityRules.defends(MobFaction.PIRATE, Target.ofMonster(), why(true, true, true, true), true));
        assertFalse(HostilityRules.defends(MobFaction.NAVY, INNOCENT, why(true, true, true, true), true));
    }
}
