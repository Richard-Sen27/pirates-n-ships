package com.richardsenger.piratesnships.world.structure;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STR13: the hill rules ({@link HillRules}), the stairs in the levelling ({@link TrailLevels}) and the terrace cut. */
class HillRulesTest {

    private static final int F = 70;
    private static final TerraformRules.Rules RULES = new TerraformRules.Rules(2, 6, 4, 4);

    // --- stair choice by rise ---------------------------------------------------------------------------------

    @Test
    void gentleGroundKeepsTheRamp() {
        assertEquals(0, HillRules.riseFor(0, 0));
        assertEquals(0, HillRules.riseFor(1, 2), "a row under the centre: the ramp and its slab do");
        assertEquals(0, HillRules.riseFor(2, 2), "the far end two up: the ramp's row and one slab step");
        assertEquals(0, HillRules.riseFor(1, 3), "only the far end climbs: the next piece's");
    }

    @Test
    void aSustainedClimbTakesAStairOfAllButTheLastRow() {
        assertEquals(2, HillRules.riseFor(2, 3));
        assertEquals(3, HillRules.riseFor(2, 4));
        assertEquals(4, HillRules.riseFor(3, 5));
        assertEquals(4, HillRules.riseFor(4, 6), "six up: four now, the next piece the rest");
        assertEquals(4, HillRules.riseFor(6, 12), "never more than four");
    }

    @Test
    void aFallTakesADescendingStair() {
        assertEquals(-2, HillRules.riseFor(-2, -3));
        assertEquals(-4, HillRules.riseFor(-3, -7));
    }

    @Test
    void aDeadEndClimbsTheWholeWay() {
        assertEquals(0, HillRules.riseForEnd(2), "the ramp ends a block under the ground beyond");
        assertEquals(3, HillRules.riseForEnd(3));
        assertEquals(4, HillRules.riseForEnd(4));
        assertEquals(4, HillRules.riseForEnd(7), "at most four");
        assertEquals(-3, HillRules.riseForEnd(-3));
    }

    @Test
    void anOpenWayOnGetsAStairFromTwoRows() {
        assertEquals(0, HillRules.riseForOpenEnd(1), "a block: a step");
        assertEquals(2, HillRules.riseForOpenEnd(2));
        assertEquals(4, HillRules.riseForOpenEnd(6));
        assertEquals(-2, HillRules.riseForOpenEnd(-2), "the ground falls away");
    }

    @Test
    void aBumpOrAHollowIsNoClimb() {
        assertEquals(0, HillRules.riseFor(3, -3), "up under the centre, down at the end");
        assertEquals(0, HillRules.riseFor(-2, 4));
    }

    @Test
    void stepRowsRiseOneABlockBetweenTwoLandings() {
        assertArrayEquals(new int[] {0, 0, 0, 1, 2, 2, 2}, rows(2));
        assertArrayEquals(new int[] {0, 0, 1, 2, 3, 3, 3}, rows(3));
        assertArrayEquals(new int[] {0, 0, 1, 2, 3, 4, 4}, rows(4));
        for (int rise = HillRules.MIN_RISE; rise <= HillRules.MAX_RISE; rise++) {
            int[] r = rows(rise);
            assertEquals(0, r[0], "the in end on row 0");
            assertEquals(rise, r[r.length - 1], "the out end on the rise");
            for (int z = 1; z < r.length; z++) assertTrue(r[z] - r[z - 1] <= 1, "one row a block");
        }
    }

    private static int[] rows(int rise) {
        int[] out = new int[HillRules.STAIR_LENGTH];
        for (int z = 0; z < out.length; z++) out[z] = HillRules.stepRow(z, rise, HillRules.STAIR_LENGTH);
        return out;
    }

    @Test
    void stairPiecesAreKnownByName() {
        assertEquals(3, TrailStairs.rise("street_stairs_3"));
        assertEquals(2, TrailStairs.rise("path_stairs_2"));
        assertEquals(4, TrailStairs.rise("lane_stairs_4"));
        assertEquals(0, TrailStairs.rise("street_long"));
        assertEquals(0, TrailStairs.rise("wall_stair"), "the outpost's wall stair is no stair street");
    }

    // --- the levelling with stairs --------------------------------------------------------------------------

    private static TrailLevels.Node start(int row) {
        return new TrailLevels.Node(TrailLevels.Kind.START, -1, row, row);
    }

    @Test
    void anAscendingStairLiftsWhatHangsFromItsTop() {
        // a street at 64, a stair of 4 whose ground under its centre is 66, a street on the hill at 68, a house beside it
        List<TrailLevels.Node> nodes = List.of(start(64), new TrailLevels.Node(TrailLevels.Kind.TRAIL, 0, 64, 64),
                new TrailLevels.Node(TrailLevels.Kind.TRAIL, 1, 64, 66, 4), new TrailLevels.Node(TrailLevels.Kind.TRAIL, 2, 64, 68),
                new TrailLevels.Node(TrailLevels.Kind.OTHER, 3, 68, 68));
        TrailLevels.Result r = TrailLevels.solve(nodes, 8, 4);
        assertEquals(64, r.levelled(nodes.get(2), 2), "the stair's low end on its parent's row");
        assertEquals(68, r.out()[2], "its top four up");
        assertEquals(68, r.levelled(nodes.get(3), 3), "the street on the hill on the stair's top, not one row a piece");
        assertEquals(68, r.levelled(nodes.get(4), 4));
    }

    @Test
    void aDescendingStairHangsByItsHighEnd() {
        // a street at 70, the ground falls to 68 under a stair of -3 and to 65 beyond
        List<TrailLevels.Node> nodes = List.of(start(70), new TrailLevels.Node(TrailLevels.Kind.TRAIL, 0, 70, 70),
                new TrailLevels.Node(TrailLevels.Kind.TRAIL, 1, 67, 68, -3), new TrailLevels.Node(TrailLevels.Kind.TRAIL, 2, 70, 65));
        TrailLevels.Result r = TrailLevels.solve(nodes, 8, 4);
        // its high end one row under the street (a slab step), its centre on its ground, its foot three under the joint
        assertEquals(66, r.levelled(nodes.get(2), 2), "its bed row is its low end");
        assertEquals(66, r.out()[2], "its children hang from its foot");
        assertEquals(65, r.levelled(nodes.get(3), 3), "the next piece a row under the stair's foot");
    }

    @Test
    void aStairFarOffItsGroundIsDropped() {
        List<TrailLevels.Node> nodes = List.of(start(64), new TrailLevels.Node(TrailLevels.Kind.TRAIL, 0, 64, 80, 2));
        assertTrue(TrailLevels.solve(nodes, 8, 4).dropped()[1]);
        assertFalse(TrailLevels.solve(List.of(start(64), new TrailLevels.Node(TrailLevels.Kind.TRAIL, 0, 64, 66, 2)), 8, 4).dropped()[1]);
    }

    // --- terraces --------------------------------------------------------------------------------------------

    @Test
    void theTerraceDecisionReadsTheHeightAboveTheFloor() {
        assertFalse(HillRules.terraced(F + 2, F, 2, 4), "two up: the stepped apron");
        assertTrue(HillRules.terraced(F + 3, F, 2, 4), "three up: a terrace");
        assertTrue(HillRules.terraced(F + 4, F, 2, 4));
        assertFalse(HillRules.terraced(F + 5, F, 2, 4), "beyond max_cut: the hillside is left");
        assertFalse(HillRules.terraced(F - 1, F, 2, 4), "downhill");
    }

    @Test
    void anUphillRingIsCutLevelWithTheFloor() {
        // ring 2 three rows up: stepped it would keep F + 1, as a terrace it is cut to F
        assertArrayEquals(new int[] {F + 2, F + 3}, TerraformRules.cutRows(2, F, F + 3, F + 10, RULES));
        assertArrayEquals(new int[] {F + 1, F + 3}, TerraformRules.cutRows(2, F, F + 3, F + 10, RULES, 2));
        assertArrayEquals(new int[] {F + 2, F + 3}, TerraformRules.cutRows(2, F, F + 3, F + 10, RULES, -1), "terraces off");
        assertArrayEquals(TerraformRules.cutRows(3, F, F + 2, F + 10, RULES), TerraformRules.cutRows(3, F, F + 2, F + 10, RULES, 2),
                "at most terrace_cut up: the stepped apron");
        assertArrayEquals(new int[] {1, 0}, TerraformRules.cutRows(4, F, F + 3, F + 10, RULES, 2), "beyond the outer ring nothing");
    }

    // --- walls -----------------------------------------------------------------------------------------------

    @Test
    void aFaceOfOneBlockGetsNoWall() {
        int[] rows = HillRules.wallRows(64, 65, 4);
        assertTrue(rows[0] > rows[1]);
        assertTrue(HillRules.wallRows(64, 64, 4)[0] > HillRules.wallRows(64, 64, 4)[1]);
    }

    @Test
    void aTallerFaceIsWalledFromTheFloorUpToMaxCut() {
        assertArrayEquals(new int[] {65, 66}, HillRules.wallRows(64, 66, 4));
        assertArrayEquals(new int[] {65, 68}, HillRules.wallRows(64, 68, 4));
        assertArrayEquals(new int[] {65, 68}, HillRules.wallRows(64, 72, 4), "capped by max_cut");
    }

    // --- door steps ------------------------------------------------------------------------------------------

    @Test
    void doorStepsBridgeTwoToFourRows() {
        assertEquals(0, HillRules.doorSteps(64, 64), "level");
        assertEquals(0, HillRules.doorSteps(65, 64), "one row: a step");
        assertEquals(1, HillRules.doorSteps(66, 64));
        assertEquals(2, HillRules.doorSteps(67, 64));
        assertEquals(3, HillRules.doorSteps(68, 64));
        assertEquals(0, HillRules.doorSteps(69, 64), "too high for three steps");
        assertEquals(0, HillRules.doorSteps(62, 64), "below the street");
    }
}
