package com.richardsenger.piratesnships.mob.kraken;

import com.richardsenger.piratesnships.mob.kraken.KrakenRules.HitZone;
import com.richardsenger.piratesnships.mob.kraken.KrakenRules.Swimmer;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KrakenRulesTest {

    @Test
    void weakSpotMultipliers() {
        assertEquals(4.0, KrakenRules.bodyDamage(HitZone.BODY, 4, 3, 0.5), 1e-9);
        assertEquals(12.0, KrakenRules.bodyDamage(HitZone.EYE, 4, 3, 0.5), 1e-9);
        assertEquals(2.0, KrakenRules.bodyDamage(HitZone.TENTACLE, 4, 3, 0.5), 1e-9);
        assertEquals(0.0, KrakenRules.bodyDamage(HitZone.TENTACLE, 4, 3, 0.0), 1e-9);
    }

    @Test
    void gripForceIsMassCapped() {
        assertEquals(3.0 * 50, KrakenRules.gripNewtons(3, 50, 400), 1e-9);
        assertEquals(3.0 * 400, KrakenRules.gripNewtons(3, 5000, 400), 1e-9);
        assertEquals(0.0, KrakenRules.gripNewtons(3, 0, 400), 1e-9);
        assertEquals(0.0, KrakenRules.gripNewtons(0, 50, 400), 1e-9);
    }

    @Test
    void gripVectorPullsDownAndTowardTheKraken() {
        double[] v = KrakenRules.gripVector(100, 0.5, 3, 4);
        assertEquals(-100, v[1], 1e-9);
        assertEquals(30, v[0], 1e-9);
        assertEquals(40, v[2], 1e-9);
        double[] straight = KrakenRules.gripVector(100, 0.5, 0, 0);
        assertEquals(0, straight[0], 1e-9);
        assertEquals(0, straight[2], 1e-9);
    }

    @Test
    void grabsOnlyFreeSwimmers() {
        assertTrue(KrakenRules.grabs(new Swimmer(false, false, false, true, false, false)));
        assertFalse(KrakenRules.grabs(new Swimmer(false, false, false, false, false, false)), "not in the water");
        assertFalse(KrakenRules.grabs(new Swimmer(false, false, false, true, true, false)), "on a ship");
        assertFalse(KrakenRules.grabs(new Swimmer(false, false, false, true, false, true)), "in a boat");
        assertFalse(KrakenRules.grabs(new Swimmer(false, false, true, true, false, false)), "creative");
        assertFalse(KrakenRules.grabs(new Swimmer(false, true, false, true, false, false)), "a shark or fish");
        assertFalse(KrakenRules.grabs(new Swimmer(true, false, false, true, false, false)), "a kraken");
    }

    @Test
    void dayChanceModifiersStackAndCap() {
        assertEquals(0.05, KrakenRules.dayChance(0.05, false, false, 3, 3), 1e-12);
        assertEquals(0.15, KrakenRules.dayChance(0.05, true, false, 3, 3), 1e-12);
        assertEquals(0.15, KrakenRules.dayChance(0.05, false, true, 3, 3), 1e-12);
        assertEquals(0.45, KrakenRules.dayChance(0.05, true, true, 3, 3), 1e-12);
        assertEquals(1.0, KrakenRules.dayChance(0.5, true, true, 3, 3), 1e-12);
        assertEquals(0.0, KrakenRules.dayChance(-1, true, true, 3, 3), 1e-12);
    }

    @Test
    void perCheckConvertsADayChanceToTheCheckInterval() {
        double p = KrakenRules.perCheck(0.02, 200);
        // 120 checks a day add back up to the day chance
        assertEquals(0.02, 1 - Math.pow(1 - p, 120), 1e-12);
        assertEquals(0.02 / 120, p, 1e-5); // about the day chance divided by the checks
        assertEquals(0.0, KrakenRules.perCheck(0, 200), 1e-12);
        assertEquals(1.0, KrakenRules.perCheck(1, 200), 1e-12);
        assertEquals(0.0, KrakenRules.perCheck(0.5, 0), 1e-12);
        // a check a day is the day chance itself
        assertEquals(0.3, KrakenRules.perCheck(0.3, 24000), 1e-12);
    }

    @Test
    void spawnRollNeedsDeepOceanSeparationAndLuck() {
        assertTrue(KrakenRules.rollSpawn(true, true, Double.POSITIVE_INFINITY, 200, 0.5, 0.49));
        assertFalse(KrakenRules.rollSpawn(true, true, Double.POSITIVE_INFINITY, 200, 0.5, 0.5));
        assertFalse(KrakenRules.rollSpawn(false, true, Double.POSITIVE_INFINITY, 200, 1, 0));
        assertFalse(KrakenRules.rollSpawn(true, false, Double.POSITIVE_INFINITY, 200, 1, 0));
        assertFalse(KrakenRules.rollSpawn(true, true, 199.9, 200, 1, 0), "another kraken within 200 blocks");
        assertTrue(KrakenRules.rollSpawn(true, true, 200, 200, 1, 0));
    }

    // ------------------------------------------------------------------ KRK2

    private static final KrakenStats.Base BASE = new KrakenStats.Base(10, 3, 400, 4, 100, 4, 1200, 0.3, 14);

    @Test
    void theKrakensStatsAreTheConfigsAsGiven() {
        KrakenStats k = KrakenStats.of(KrakenVariant.KRAKEN, BASE, KrakenStats.Elder.DEFAULTS);
        assertEquals(new KrakenStats(1.0, 300, 8, 10, 3, 400, 4, 100, 4, 1200, 0.3, 14), k);
    }

    @Test
    void theEldersStatsComeFromTheMultipliers() {
        KrakenStats e = KrakenStats.of(KrakenVariant.ELDER, BASE, KrakenStats.Elder.DEFAULTS);
        assertEquals(2.2, e.scale(), 1e-9);
        assertEquals(900, e.maxHealth(), 1e-9);
        assertEquals(12, e.armour(), 1e-9);
        assertEquals(20, e.reach(), 1e-9, "reach ×2");
        assertEquals(6, e.gripForce(), 1e-9, "grip ×2");
        assertEquals(1000, e.massCap(), 1e-9, "mass cap ×2.5");
        assertEquals(6, e.maxGrips());
        assertEquals(50, e.mastStrikeInterval(), "mast strikes twice as often");
        assertEquals(8, e.swipeDamage(), 1e-9);
        assertEquals(2400, e.attackDuration());
        assertEquals(0.2, e.retreatFraction(), 1e-9);
        assertEquals(21, e.lurkDepth(), 1e-9, "lurk depth ×1.5");
        // a changed multiplier changes the elder only
        KrakenStats.Elder custom = new KrakenStats.Elder(3, 1200, 15, 1.5, 4, 10, 9, 0.001, 0, 0.5, 0);
        KrakenStats c = KrakenStats.of(KrakenVariant.ELDER, BASE, custom);
        assertEquals(15, c.reach(), 1e-9);
        assertEquals(12, c.gripForce(), 1e-9);
        assertEquals(4000, c.massCap(), 1e-9);
        assertEquals(KrakenTentacles.COUNT, c.maxGrips(), "never more grips than arms");
        assertEquals(1, c.mastStrikeInterval(), "at least a tick");
        assertEquals(600, c.attackDuration());
        assertEquals(KrakenStats.of(KrakenVariant.KRAKEN, BASE, KrakenStats.Elder.DEFAULTS), KrakenStats.of(KrakenVariant.KRAKEN, BASE, custom));
    }

    @Test
    void anEldersGripPullsAHeavyShipFiveTimesHarder() {
        KrakenStats k = KrakenStats.of(KrakenVariant.KRAKEN, BASE, KrakenStats.Elder.DEFAULTS);
        KrakenStats e = KrakenStats.of(KrakenVariant.ELDER, BASE, KrakenStats.Elder.DEFAULTS);
        // a brig of 2000: the kraken is capped at 400, the elder at 1000 and pulls twice as hard
        assertEquals(3 * 400, KrakenRules.gripNewtons(k.gripForce(), 2000, k.massCap()), 1e-9);
        assertEquals(6 * 1000, KrakenRules.gripNewtons(e.gripForce(), 2000, e.massCap()), 1e-9);
        // a small boat of 100 feels the doubled force only
        assertEquals(2.0, KrakenRules.gripNewtons(e.gripForce(), 100, e.massCap()) / KrakenRules.gripNewtons(k.gripForce(), 100, k.massCap()), 1e-9);
    }

    @Test
    void variantsRoundTripByIdAndOrdinal() {
        for (KrakenVariant v : KrakenVariant.values()) {
            assertEquals(v, KrakenVariant.byId(v.id()));
            assertEquals(v, KrakenVariant.byOrdinal(v.ordinal()));
        }
        assertEquals(KrakenVariant.KRAKEN, KrakenVariant.byId("nonsense"));
        assertEquals(KrakenVariant.ELDER, KrakenVariant.byOrdinal(99));
    }

    @Test
    void theElderRollsBeforeTheKraken() {
        assertEquals(KrakenVariant.ELDER, KrakenRules.pick(0.1, 0.05, 1.0, 0.0), "the elder's hit wins over the kraken's");
        assertEquals(KrakenVariant.KRAKEN, KrakenRules.pick(0.1, 0.5, 1.0, 0.0), "else the kraken rolls");
        assertEquals(null, KrakenRules.pick(0.1, 0.5, 0.2, 0.3));
        assertEquals(null, KrakenRules.pick(0.0, 0.0, 0.0, 0.0), "a chance of 0 never hits");
    }

    @Test
    void regularOceansTakeTheFactor() {
        assertEquals(1.0, KrakenRules.watersFactor(KrakenRules.Waters.DEEP_OCEAN, true, 0.3), 1e-9);
        assertEquals(1.0, KrakenRules.watersFactor(KrakenRules.Waters.DEEP_OCEAN, false, 0.3), 1e-9, "the toggle is for regular oceans");
        assertEquals(0.3, KrakenRules.watersFactor(KrakenRules.Waters.OCEAN, true, 0.3), 1e-9);
        assertEquals(0.0, KrakenRules.watersFactor(KrakenRules.Waters.OCEAN, false, 0.3), 1e-9);
        assertEquals(0.0, KrakenRules.watersFactor(KrakenRules.Waters.NONE, true, 1.0), 1e-9);
        assertEquals(1.0, KrakenRules.watersFactor(KrakenRules.Waters.OCEAN, true, 5.0), 1e-9, "never above the deep ocean");
    }

    @Test
    void separations() {
        double inf = Double.POSITIVE_INFINITY;
        assertTrue(KrakenRules.separated(KrakenVariant.KRAKEN, inf, inf, 200, 600));
        assertFalse(KrakenRules.separated(KrakenVariant.KRAKEN, 150, inf, 200, 600), "a kraken within 200");
        assertTrue(KrakenRules.separated(KrakenVariant.KRAKEN, 250, inf, 200, 600));
        assertFalse(KrakenRules.separated(KrakenVariant.KRAKEN, inf, 500, 200, 600), "an elder within 600");
        assertFalse(KrakenRules.separated(KrakenVariant.ELDER, 500, inf, 200, 600), "the elder keeps 600 from any kraken");
        assertFalse(KrakenRules.separated(KrakenVariant.ELDER, inf, 599, 200, 600));
        assertTrue(KrakenRules.separated(KrakenVariant.ELDER, 600, 700, 200, 600));
    }

    @Test
    void placeDepthNeedsTheMinimumDepth() {
        assertTrue(Double.isNaN(KrakenRules.placeDepth(19, 20, 14)));
        assertEquals(14, KrakenRules.placeDepth(20, 20, 14), 1e-9);
        assertEquals(21, KrakenRules.placeDepth(30, 30, 21), 1e-9, "the elder lurks 21 under in a 30-deep column");
        assertTrue(Double.isNaN(KrakenRules.placeDepth(20, 30, 21)), "an elder refuses 20 blocks");
        assertEquals(4, KrakenRules.placeDepth(8, 8, 14), 1e-9, "never deeper than 4 above the floor");
    }
}
