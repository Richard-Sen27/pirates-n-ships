package com.richardsenger.piratesnships.world.village;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STR15: the harbour front's tier rule ({@link HarbourTier}), pure. */
class HarbourTierTest {

    private static final HarbourTier.Params P = HarbourTier.DEFAULTS;

    @Test
    void aTownOnALongShoreGetsTheTownsHarbour() {
        int jettyFree = 0;
        for (long seed = 0; seed < 400; seed++) {
            HarbourTier t = HarbourTier.of(seed, true, 60, P);
            assertTrue(t.town(), "seed " + seed);
            assertTrue(t.westRuns() >= 2 && t.westRuns() <= 4, "west runs " + t.westRuns());
            assertTrue(t.eastRuns() >= 2 && t.eastRuns() <= 4, "east runs " + t.eastRuns());
            assertTrue(t.runs() >= 4, "at least four runs in all");
            assertTrue(t.extraPiers() >= 1 && t.extraPiers() <= 2, "two or three piers in all: " + t.extraPiers());
            assertTrue(t.mole() && t.buildings());
            if (!t.jettyOnly()) jettyFree++;
        }
        assertEquals(400, jettyFree, "a town draws every pier kind");
    }

    @Test
    void aTownOnAShortShoreKeepsTheVillagesHarbour() {
        for (long seed = 0; seed < 200; seed++) {
            HarbourTier t = HarbourTier.of(seed, true, P.townMinSeaRun() - 1, P);
            assertFalse(t.town(), "seed " + seed);
            assertTrue(t.runs() <= 2 && !t.buildings() && !t.mole());
        }
    }

    @Test
    void aVillageGetsAtMostARunASideOrTwoRunsForItsJetty() {
        int withRuns = 0;
        int jetties = 0;
        for (long seed = 0; seed < 1000; seed++) {
            HarbourTier t = HarbourTier.of(seed, false, 200, P);
            assertFalse(t.town());
            assertTrue(t.jettyOnly() && !t.buildings() && !t.mole());
            assertTrue(t.runs() <= 2, "at most two runs: " + t.runs());
            if (t.extraPiers() == 1) {
                jetties++;
                assertTrue((t.westRuns() == 2 && t.eastRuns() == 0) || (t.westRuns() == 0 && t.eastRuns() == 2),
                        "the jetty's side gets two runs, the other none: " + t);
            } else {
                assertEquals(0, t.extraPiers());
                assertTrue(t.westRuns() <= 1 && t.eastRuns() <= 1);
            }
            if (t.runs() > 0) withRuns++;
        }
        // the jetty at 0.3, a run a side at 0.5 each
        assertTrue(jetties > 240 && jetties < 360, "jetties " + jetties);
        assertTrue(withRuns > 750 && withRuns < 880, "villages with a quay " + withRuns);
    }

    @Test
    void chancesOfNothingGiveNothing() {
        HarbourTier.Params none = new HarbourTier.Params(0, 0, 2, 4, 2, 3, 24, true, true);
        for (long seed = 0; seed < 100; seed++) assertEquals(0, HarbourTier.of(seed, false, 100, none).runs());
    }

    @Test
    void theSameSeedRollsTheSameHarbour() {
        assertEquals(HarbourTier.of(42, true, 60, P), HarbourTier.of(42, true, 60, P));
        assertEquals(HarbourTier.of(42, false, 60, P), HarbourTier.of(42, false, 60, P));
    }
}
