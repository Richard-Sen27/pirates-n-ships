package com.richardsenger.piratesnships.mob.pirate;

import com.richardsenger.piratesnships.combat.melee.npc.DuelistSkill;
import com.richardsenger.piratesnships.mob.MusketRules;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** MOB4: the pirate kinds' pure rules (the roll, ids, the numbers per kind) and the pistoleer's pistol decision. */
class PirateKindTest {

    private static Map<PirateKind, Integer> counts(int[] weights, int n) {
        Random r = new Random(42);
        Map<PirateKind, Integer> c = new EnumMap<>(PirateKind.class);
        for (int i = 0; i < n; i++) c.merge(PirateKind.roll(r::nextDouble, weights), 1, Integer::sum);
        return c;
    }

    @Test
    void rollFollowsTheWeights() {
        int n = 130_000;
        Map<PirateKind, Integer> c = counts(PirateKind.defaultWeights(), n); // 4 4 2 2 1 of 13
        int[] w = PirateKind.defaultWeights();
        for (PirateKind k : PirateKind.values()) {
            double expected = n * w[k.ordinal()] / 13.0;
            assertEquals(expected, c.getOrDefault(k, 0), expected * 0.05, k + " share");
        }
    }

    @Test
    void zeroWeightsNeverRoll() {
        int[] w = {0, 0, 5, 0, 1};
        Map<PirateKind, Integer> c = counts(w, 10_000);
        assertEquals(Set.of(PirateKind.PISTOLEER, PirateKind.BOSUN), c.keySet());
        assertEquals(PirateKind.MUSKETEER, PirateKind.roll(() -> 0.0, new int[]{0, 0, 0, 3}), "a short array: the rest are zero");
        assertEquals(PirateKind.MUSKETEER, PirateKind.roll(() -> 0.999999, new int[]{0, 0, 0, 3, 0}));
        assertEquals(PirateKind.CUTTHROAT, PirateKind.roll(() -> 0.5, new int[]{0, 0, 0, 0, 0}), "all zero: cutthroat");
        assertEquals(PirateKind.CUTTHROAT, PirateKind.roll(() -> 0.5, new int[]{-3, 0, 0, 0, 0}), "negative counts as zero");
        assertEquals(PirateKind.DECKHAND, PirateKind.roll(() -> 0.0, PirateKind.defaultWeights()));
        assertEquals(PirateKind.BOSUN, PirateKind.roll(() -> 0.9999, PirateKind.defaultWeights()));
    }

    @Test
    void disabledKindsAreAllCutthroats() {
        Random r = new Random(1);
        for (int i = 0; i < 1000; i++) {
            assertEquals(PirateKind.CUTTHROAT, PirateKind.roll(r::nextDouble, new int[]{9, 0, 9, 9, 9}, false));
        }
        assertEquals(PirateKind.BOSUN, PirateKind.roll(() -> 0.5, new int[]{0, 0, 0, 0, 1}, true));
    }

    @Test
    void idsTexturesAndOrdinalsRoundTrip() {
        Set<String> textures = new HashSet<>();
        for (PirateKind k : PirateKind.values()) {
            assertEquals(k, PirateKind.byId(k.id()).orElseThrow());
            assertEquals(k, PirateKind.byOrdinal(k.ordinal()));
            assertTrue(textures.add(k.textureName()), k + " has its own sheet");
        }
        assertEquals("pirate", PirateKind.CUTTHROAT.textureName(), "the cutthroat keeps today's sheet");
        assertEquals("pirate_bosun", PirateKind.BOSUN.textureName());
        assertTrue(PirateKind.byId("captain").isEmpty());
        assertNull(PirateKind.byOrdinal(-1), "-1 is 'not rolled'");
        assertNull(PirateKind.byOrdinal(PirateKind.values().length));
    }

    @Test
    void numbersPerKind() {
        assertEquals(20, PirateKind.DECKHAND.defaultHealth());
        assertEquals(24, PirateKind.CUTTHROAT.defaultHealth());
        assertEquals(24, PirateKind.PISTOLEER.defaultHealth());
        assertEquals(24, PirateKind.MUSKETEER.defaultHealth());
        assertEquals(30, PirateKind.BOSUN.defaultHealth());
        assertEquals(DuelistSkill.PIRATE_DECKHAND, PirateKind.DECKHAND.defaultSkill());
        assertEquals(DuelistSkill.PIRATE, PirateKind.CUTTHROAT.defaultSkill());
        assertEquals(DuelistSkill.PIRATE_BOSUN, PirateKind.BOSUN.defaultSkill());
        assertNull(PirateKind.MUSKETEER.defaultSkill(), "the musketeer is no duelist");
        assertFalse(PirateKind.MUSKETEER.usesBlade());
        assertTrue(PirateKind.PISTOLEER.usesBlade(), "the pistoleer closes with the cutlass");
        assertEquals(PirateKind.Weapon.SABER, PirateKind.BOSUN.weapon());
        for (PirateKind k : PirateKind.values()) {
            assertTrue(PirateKind.Bones.ALL.containsAll(k.bones()), k + " shows only known bones");
            assertFalse(k.bones().isEmpty(), k + " has a look of its own");
        }
    }

    @Test
    void pistolAimsAndFiresOnlyInItsBand() {
        MusketRules.PistolParams p = new MusketRules.PistolParams(10, 3, 20);
        assertEquals(new MusketRules.PistolDecision(true, false), MusketRules.decidePistol(8, true, true, 5, p));
        assertEquals(new MusketRules.PistolDecision(true, true), MusketRules.decidePistol(8, true, true, 20, p));
        assertEquals(new MusketRules.PistolDecision(true, true), MusketRules.decidePistol(10, true, true, 20, p), "at range");
        assertEquals(new MusketRules.PistolDecision(true, true), MusketRules.decidePistol(3, true, true, 20, p), "at min range");
        assertEquals(MusketRules.PistolDecision.CUTLASS, MusketRules.decidePistol(2.9, true, true, 20, p), "too close: the cutlass");
        assertEquals(MusketRules.PistolDecision.CUTLASS, MusketRules.decidePistol(10.1, true, true, 20, p), "too far: close in");
        assertEquals(MusketRules.PistolDecision.CUTLASS, MusketRules.decidePistol(8, false, true, 20, p), "no sight");
        assertEquals(MusketRules.PistolDecision.CUTLASS, MusketRules.decidePistol(8, true, false, 20, p), "unloaded");
    }
}
