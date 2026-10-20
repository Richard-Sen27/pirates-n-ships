package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.world.port.ShipSpot;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STR16: the harbour basin's bowl ({@link BasinProfile}). Sea surface row 62, depth 7 (the brig's 4 + 3). */
class BasinProfileTest {

    static final int S = 62;
    static final BasinProfile.Rules RULES = new BasinProfile.Rules(7, 6, 1, 5);
    static final int NONE = BasinProfile.NONE;
    static final int FAR = BasinProfile.FAR;

    @Test
    void theCoreIsFullDepthAndTheBowlRisesARowABlock() {
        assertEquals(S - 7, BasinProfile.coreBottom(S, 0, RULES));
        for (int d = 1; d <= 6; d++) assertEquals(S - 7 + d, BasinProfile.coreBottom(S, d, RULES), "d " + d);
        assertEquals(NONE, BasinProfile.coreBottom(S, 7, RULES), "beyond the slope");
        assertEquals(NONE, BasinProfile.coreBottom(S, FAR, RULES), "no core near");
        // a steeper step reaches the surface sooner and stops there
        BasinProfile.Rules steep = new BasinProfile.Rules(7, 6, 2, 5);
        assertEquals(S - 1, BasinProfile.coreBottom(S, 3, steep));
        assertEquals(NONE, BasinProfile.coreBottom(S, 4, steep), "above the surface");
    }

    @Test
    void theShoreSlopesIntoTheBasin() {
        assertEquals(NONE, BasinProfile.bottom(S, 0, 0, RULES), "a shore column is never carved");
        assertEquals(S, BasinProfile.bottom(S, 0, 1, RULES), "one row of water beside the shore");
        assertEquals(S - 3, BasinProfile.bottom(S, 0, 4, RULES));
        assertEquals(S - 7, BasinProfile.bottom(S, 0, 8, RULES), "full depth eight blocks out");
        assertEquals(S - 7, BasinProfile.bottom(S, 0, FAR, RULES), "no shore near");
        // the shore wins over the bowl, the bowl over a far shore
        assertEquals(S - 4, BasinProfile.bottom(S, 3, 9, RULES));
        assertEquals(S - 2, BasinProfile.bottom(S, 3, 3, RULES));
    }

    @Test
    void zeroSlopeIsTheOldStraightSidedBasin() {
        BasinProfile.Rules box = new BasinProfile.Rules(7, 0, 1, 5);
        assertEquals(S - 7, BasinProfile.bottom(S, 0, 1, box), "no shore rule");
        assertEquals(NONE, BasinProfile.bottom(S, 1, FAR, box), "no bowl");
    }

    @Test
    void aDeepColumnIsUntouched() {
        int bottom = S - 7;
        assertFalse(BasinProfile.carves(S - 9, bottom, true, RULES), "natural floor below the bottom");
        assertEquals(S - 9, BasinProfile.floor(S - 9, bottom, true, RULES));
        assertFalse(BasinProfile.carves(Integer.MIN_VALUE, bottom, true, RULES), "no ground in the rows at all");
        assertTrue(BasinProfile.carves(bottom, bottom, true, RULES), "ground on the bottom row");
        assertEquals(bottom - 1, BasinProfile.floor(S - 2, bottom, true, RULES));
        assertFalse(BasinProfile.carves(S - 2, NONE, true, RULES), "no bottom");
    }

    @Test
    void theCapLeavesBanksOutsideTheBerths() {
        int bottom = S - 7;
        // six rows of ground (S-2 .. S-7) is more than max_basin_cut 5
        assertFalse(BasinProfile.carves(S - 2, bottom, false, RULES), "a bank in front of the pier");
        assertTrue(BasinProfile.carves(S - 3, bottom, false, RULES), "five rows");
        assertTrue(BasinProfile.carves(S - 2, bottom, true, RULES), "a berth's own column is always dug");
    }

    @Test
    void distancesAreEuclideanRoundedUp() {
        List<ShipSpot.Rect> rects = List.of(new ShipSpot.Rect(0, 0, 9, 4));
        assertEquals(0, BasinProfile.distance(5, 2, rects));
        assertEquals(1, BasinProfile.distance(10, 2, rects));
        assertEquals(3, BasinProfile.distance(11, 5, rects), "sqrt 5");
        assertEquals(3, BasinProfile.distance(-2, -2, rects), "sqrt 8");
        assertEquals(FAR, BasinProfile.distance(0, 0, List.of()));
        boolean[][] src = new boolean[9][9];
        src[4][4] = true;
        int[][] field = BasinProfile.distanceField(src, 3);
        assertEquals(0, field[4][4]);
        assertEquals(1, field[5][4], "a side neighbour");
        assertEquals(2, field[5][5], "a diagonal neighbour: sqrt 2 rounds up");
        assertEquals(3, field[7][4], "three out");
        assertEquals(FAR, field[7][7], "sqrt 18 is beyond the reach of 3");
    }

    /**
     * On a random sea floor with two cores and a shore, every two neighbouring carved columns end within {@code step}
     * rows of each other, and no carved column is deeper than the bowl or the shore allow.
     */
    @Test
    void neighbouringCarvedColumnsDifferByAtMostAStep() {
        for (int step = 1; step <= 2; step++) {
            BasinProfile.Rules rules = new BasinProfile.Rules(7, 6, step, 16);
            int n = 48;
            Random random = new Random(42 + step);
            boolean[][] shoreSrc = new boolean[n][n];
            int[][] natural = new int[n][n];
            for (int x = 0; x < n; x++) {
                for (int z = 0; z < n; z++) {
                    // a beach rising to the south (z), bumpy
                    natural[x][z] = Math.min(S - 1, S - 8 + z / 5 + random.nextInt(2));
                    shoreSrc[x][z] = z >= 40 || x < 3 && z > 30;
                }
            }
            int[][] shore = BasinProfile.distanceField(shoreSrc, rules.depth() + 1);
            List<ShipSpot.Rect> cores = List.of(new ShipSpot.Rect(10, 5, 20, 34), new ShipSpot.Rect(28, 0, 40, 12));
            int[][] floor = new int[n][n];
            boolean[][] carved = new boolean[n][n];
            for (int x = 0; x < n; x++) {
                for (int z = 0; z < n; z++) {
                    if (shoreSrc[x][z]) {
                        floor[x][z] = S + 1;
                        continue;
                    }
                    int b = BasinProfile.bottom(S, BasinProfile.distance(x, z, cores), shore[x][z], rules);
                    carved[x][z] = BasinProfile.carves(natural[x][z], b, true, rules);
                    floor[x][z] = BasinProfile.floor(natural[x][z], b, true, rules);
                    if (carved[x][z]) assertTrue(floor[x][z] >= S - 8, "never below the depth");
                }
            }
            int pairs = 0;
            for (int x = 0; x < n; x++) {
                for (int z = 0; z < n; z++) {
                    if (!carved[x][z]) continue;
                    if (x + 1 < n && carved[x + 1][z]) {
                        pairs++;
                        assertTrue(Math.abs(floor[x][z] - floor[x + 1][z]) <= step, "x " + x + " z " + z + " step " + step);
                    }
                    if (z + 1 < n && carved[x][z + 1]) {
                        pairs++;
                        assertTrue(Math.abs(floor[x][z] - floor[x][z + 1]) <= step, "x " + x + " z " + z + " step " + step);
                    }
                    // beside the shore, the bottom is at most step·e − 1 under the surface
                    int e = shore[x][z];
                    if (e != FAR) assertTrue(floor[x][z] + 1 >= S + 1 - step * e, "the shore slope at " + x + " " + z);
                }
            }
            assertTrue(pairs > 400, "a real basin: " + pairs);
        }
    }
}
