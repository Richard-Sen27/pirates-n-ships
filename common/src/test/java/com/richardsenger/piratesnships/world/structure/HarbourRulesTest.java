package com.richardsenger.piratesnships.world.structure;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STR15: the harbour front's ground and spacing rules ({@link HarbourRules}) and the straight shore ({@link SiteScore#shoreRun}). */
class HarbourRulesTest {

    private static final int SEA = 62;
    private static final int DECK = SEA + 1;

    /** A straight beach: water north of z 0 ({@code depth} deep), sand {@code rise} rows over the sea surface south of it. */
    private static LighthouseSites.Heights beach(int depth, int rise) {
        return (x, z) -> z < 0 ? SEA - depth + 1 : SEA + 1 + rise;
    }

    @Test
    void aRunOnTheBeachFits() {
        // the run's sea edge on the first water row (z -1), the rest on the sand at the sea surface
        assertTrue(HarbourRules.runFits(beach(3, 0), SEA, DECK, 6, 0, -1, 6, 4, 0, -1));
        // a bank one row above the quay is cut back by its cave air
        assertTrue(HarbourRules.runFits(beach(3, 2), SEA, DECK, 6, 0, -1, 6, 4, 0, -1));
    }

    @Test
    void aHighBankOrDeepWaterEndsTheRun() {
        assertFalse(HarbourRules.runFits(beach(3, 3), SEA, DECK, 6, 0, -1, 6, 4, 0, -1), "two rows over the quay");
        assertFalse(HarbourRules.runFits(beach(7, 0), SEA, DECK, 6, 0, -1, 6, 4, 0, -1), "seven deep");
        assertTrue(HarbourRules.runFits(beach(6, 0), SEA, DECK, 6, 0, -1, 6, 4, 0, -1), "six deep");
    }

    @Test
    void aRunAwayFromTheSeaDoesNotFit() {
        // the sea edge at z 10, the water starts at z 0: more than three blocks off
        assertFalse(HarbourRules.runFits(beach(3, 0), SEA, DECK, 6, 0, 10, 6, 15, 0, -1));
        assertTrue(HarbourRules.runFits(beach(3, 0), SEA, DECK, 6, 0, 2, 6, 7, 0, -1), "the water three blocks off");
    }

    @Test
    void columns() {
        assertTrue(HarbourRules.columnFits(SEA + 1, SEA, DECK, 6), "sand at the sea surface");
        assertTrue(HarbourRules.columnFits(SEA + 3, SEA, DECK, 6), "a bank a row over the quay");
        assertFalse(HarbourRules.columnFits(SEA + 4, SEA, DECK, 6));
        assertTrue(HarbourRules.columnFits(SEA - 5, SEA, DECK, 6), "six rows of water");
        assertFalse(HarbourRules.columnFits(SEA - 6, SEA, DECK, 6));
    }

    @Test
    void gapBetweenDecks() {
        assertEquals(12, HarbourRules.gap(3, 7, -12, -10));
        assertEquals(12, HarbourRules.gap(-12, -10, 3, 7));
        assertEquals(0, HarbourRules.gap(0, 2, 3, 5));
        assertTrue(HarbourRules.gap(0, 4, 3, 8) < 0, "overlapping decks");
    }

    @Test
    void aStraightShoreRunsFarACurvedOneNot() {
        PortStructure.Terrain straight = (x, z) -> z < 0 ? SEA - 3 : SEA + 2;
        assertEquals(97, SiteScore.shoreRun(straight, SEA, 0, 0, Direction.NORTH, 48));
        // the coast falls back 4 blocks a side 10 blocks from the dock head (a cove): the run stops there
        PortStructure.Terrain cove = (x, z) -> z < (Math.abs(x) > 10 ? 5 : 0) ? SEA - 3 : SEA + 2;
        assertEquals(21, SiteScore.shoreRun(cove, SEA, 0, 0, Direction.NORTH, 48));
        // a headland: the shore within the jog follows
        PortStructure.Terrain jog = (x, z) -> z < (x > 10 ? -2 : 0) ? SEA - 3 : SEA + 2;
        assertEquals(97, SiteScore.shoreRun(jog, SEA, 0, 0, Direction.NORTH, 48));
    }
}
