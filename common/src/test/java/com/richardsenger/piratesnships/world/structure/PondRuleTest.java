package com.richardsenger.piratesnships.world.structure;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STR20: {@link PondRule} on synthetic water maps (sea surface 62). */
class PondRuleTest {

    static final int SEA = 62;
    static final int MAX = 48;

    /** A pond of {@code w} by {@code l} columns at (10, 10) whose water stands at row 68, above the sea. */
    static PondRule.Water pond(int w, int l) {
        return (x, z) -> x >= 10 && x < 10 + w && z >= 10 && z < 10 + l ? 68 : PondRule.DRY;
    }

    @Test
    void aDryColumnIsDry() {
        assertEquals(PondRule.Kind.DRY, PondRule.classify(pond(4, 4), 0, 0, MAX, SEA).kind());
    }

    @Test
    void aSmallInlandPondIsFilledWhole() {
        PondRule.Body body = PondRule.classify(pond(6, 8), 12, 12, MAX, SEA);
        assertEquals(PondRule.Kind.POND, body.kind());
        assertEquals(48, body.columns().size(), "every column of the pond");
        assertTrue(body.contains(10, 10) && body.contains(15, 17));
        assertTrue(body.tops().stream().allMatch(t -> t == 68), "each column keeps its water top");
    }

    @Test
    void oneColumnMoreThanTheLimitIsALake() {
        assertEquals(PondRule.Kind.LARGE, PondRule.classify(pond(7, 7), 12, 12, MAX, SEA).kind(), "49 columns");
        assertEquals(PondRule.Kind.POND, PondRule.classify(pond(7, 7), 12, 12, 49, SEA).kind(), "with the limit at 49");
    }

    @Test
    void theSeaIsLargeAndStopsCountingEarly() {
        PondRule.Water sea = (x, z) -> z < 0 ? SEA : PondRule.DRY;
        PondRule.Body body = PondRule.classify(sea, 0, -1, MAX, SEA);
        assertEquals(PondRule.Kind.LARGE, body.kind());
        assertEquals(MAX + 1, body.columns().size(), "the fill stops one past the limit");
    }

    @Test
    void aRiverWiderThanACreekIsNeverFilled() {
        // a sea-level arm 5 wide and 8 long (40 columns, under the limit): a river mouth, not a pond
        PondRule.Water river = (x, z) -> x >= 0 && x < 5 && z >= 0 && z < 8 ? SEA : PondRule.DRY;
        assertEquals(PondRule.Kind.LARGE, PondRule.classify(river, 2, 2, MAX, SEA).kind());
        // the same arm 3 wide is a creek a street may close
        PondRule.Water creek = (x, z) -> x >= 0 && x < 3 && z >= 0 && z < 12 ? SEA : PondRule.DRY;
        assertEquals(PondRule.Kind.POND, PondRule.classify(creek, 1, 5, MAX, SEA).kind());
        // a long narrow river past the limit is large however narrow
        PondRule.Water stream = (x, z) -> x >= 0 && x < 2 && z >= 0 && z < 60 ? SEA : PondRule.DRY;
        assertEquals(PondRule.Kind.LARGE, PondRule.classify(stream, 0, 30, MAX, SEA).kind());
    }

    @Test
    void anInlandPondWiderThanACreekIsStillAPond() {
        assertEquals(PondRule.Kind.POND, PondRule.classify(pond(5, 8), 12, 12, MAX, SEA).kind(), "above the sea the width does not matter");
    }

    @Test
    void diagonalNeighboursAreSeparateBodies() {
        PondRule.Water two = (x, z) -> (x == 0 && z == 0) || (x == 1 && z == 1) ? 68 : PondRule.DRY;
        assertEquals(1, PondRule.classify(two, 0, 0, MAX, SEA).columns().size());
    }

    @Test
    void columnsPackBothWays() {
        long c = PondRule.column(-12345, 67890);
        assertEquals(-12345, PondRule.x(c));
        assertEquals(67890, PondRule.z(c));
        long d = PondRule.column(7, -3);
        assertEquals(7, PondRule.x(d));
        assertEquals(-3, PondRule.z(d));
    }
}
