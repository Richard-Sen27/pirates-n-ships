package com.richardsenger.piratesnships.world.structure;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STR10: the pad rules of {@link TerraformRules}. Foundation row 70 throughout. */
class TerraformRulesTest {

    static final int F = 70;
    static final TerraformRules.Rules RULES = new TerraformRules.Rules(2, 6, 4, 4);

    private static boolean none(int[] rows) {
        return rows[0] > rows[1];
    }

    @Test
    void theFootprintIsFilledToUnderItsFoundation() {
        assertArrayEquals(new int[] {67, 69}, TerraformRules.fillRows(0, F, 66, RULES));
        assertTrue(none(TerraformRules.fillRows(0, F, 69, RULES)), "ground right under the floor");
    }

    @Test
    void theFootprintFillIsBoundedFromTheTopDown() {
        // ten rows of air under the floor: the six right under it are filled
        assertArrayEquals(new int[] {64, 69}, TerraformRules.fillRows(0, F, 59, RULES));
    }

    @Test
    void theApronIsLevelWithTheFoundationAndTheStepsGoDownARingEach() {
        assertEquals(F, TerraformRules.fillTarget(1, F));
        assertEquals(F - 1, TerraformRules.fillTarget(2, F));
        assertEquals(F - 2, TerraformRules.fillTarget(3, F));
        assertArrayEquals(new int[] {67, 70}, TerraformRules.fillRows(1, F, 66, RULES));
        assertArrayEquals(new int[] {67, 69}, TerraformRules.fillRows(2, F, 66, RULES));
        assertArrayEquals(new int[] {67, 68}, TerraformRules.fillRows(3, F, 66, RULES));
        assertTrue(none(TerraformRules.fillRows(4, F, 60, RULES)), "beyond the steps the terrain is left");
    }

    @Test
    void aRingColumnNeedingMoreThanTheFillLimitIsLeft() {
        assertTrue(none(TerraformRules.fillRows(1, F, 63, RULES)), "seven rows under the apron");
        assertArrayEquals(new int[] {65, 70}, TerraformRules.fillRows(1, F, 64, RULES));
    }

    @Test
    void theApronIsCutDownToTheFoundationUpToThePiecesTop() {
        assertArrayEquals(new int[] {71, 73}, TerraformRules.cutRows(1, F, 73, 78, RULES));
        assertArrayEquals(new int[] {71, 74}, TerraformRules.cutRows(0, F, 80, 74, RULES), "never above the piece");
        assertArrayEquals(new int[] {72, 73}, TerraformRules.cutRows(2, F, 73, 78, RULES), "the second ring keeps one row");
        assertTrue(none(TerraformRules.cutRows(3, F, 72, 78, RULES)));
    }

    @Test
    void aHillsideBeyondTheCutLimitIsLeftButNeverInsideTheWalls() {
        assertTrue(none(TerraformRules.cutRows(1, F, 75, 80, RULES)), "five rows above the floor");
        assertArrayEquals(new int[] {71, 75}, TerraformRules.cutRows(0, F, 75, 80, RULES));
    }

    @Test
    void shallowWaterIsReclaimedDeepWaterIsNot() {
        assertTrue(TerraformRules.reclaimable(3, RULES));
        assertTrue(TerraformRules.reclaimable(4, RULES));
        assertFalse(TerraformRules.reclaimable(6, RULES));
        assertFalse(TerraformRules.reclaimable(1, new TerraformRules.Rules(2, 6, 4, 0)));
    }

    @Test
    void aBuildingKeepsItsStreetsRowWithinThePadStep() {
        assertEquals(70, TerraformRules.padRow(70, 72, 4));
        assertEquals(70, TerraformRules.padRow(70, 66, 4));
        assertEquals(71, TerraformRules.padRow(70, 75, 4), "clamped to four under the ground");
        assertEquals(69, TerraformRules.padRow(60, 73, 4));
    }

    @Test
    void ringsAreTheChebyshevDistanceFromTheFootprint() {
        assertEquals(0, TerraformRules.ring(5, 5, 0, 0, 9, 9));
        assertEquals(1, TerraformRules.ring(-1, 5, 0, 0, 9, 9));
        assertEquals(2, TerraformRules.ring(11, 11, 0, 0, 9, 9));
        assertEquals(3, TerraformRules.ring(12, -1, 0, 0, 9, 9));
    }

    @Test
    void theLevellingClampsABuildingToItsPadStep() {
        // a trail laid at 64 over ground at 64; a house hanging from it whose door ground is 70, another at 66
        java.util.List<TrailLevels.Node> nodes = java.util.List.of(new TrailLevels.Node(TrailLevels.Kind.START, -1, 64, 64),
                new TrailLevels.Node(TrailLevels.Kind.TRAIL, 0, 64, 64), new TrailLevels.Node(TrailLevels.Kind.OTHER, 1, 70, 70),
                new TrailLevels.Node(TrailLevels.Kind.OTHER, 1, 66, 66));
        TrailLevels.Result str8 = TrailLevels.solve(nodes, 8);
        assertEquals(64, str8.levelled(nodes.get(2), 2), "STR8: the street's row");
        TrailLevels.Result str10 = TrailLevels.solve(nodes, 8, 4);
        assertEquals(66, str10.levelled(nodes.get(2), 2), "four under its door's ground");
        assertEquals(64, str10.levelled(nodes.get(3), 3), "within the step: the street's row");
    }

    @Test
    void aNeighboursEmptyCellUnderTheFoundationIsFilled() {
        // STR10b: under the foundation, where the neighbour's template has no block, over air or water
        assertTrue(TerraformRules.fillsForeign(F - 1, F, false, true));
        assertTrue(TerraformRules.fillsForeign(F - 4, F, false, true));
    }

    @Test
    void aNeighboursBlockOrInteriorIsNeverTouched() {
        assertFalse(TerraformRules.fillsForeign(F - 1, F, true, true), "the neighbour's own block stays");
        assertFalse(TerraformRules.fillsForeign(F - 1, F, false, false), "a solid block there is not replaced");
        assertFalse(TerraformRules.fillsForeign(F, F, false, true), "nothing at or above the foundation row");
        assertFalse(TerraformRules.fillsForeign(F + 2, F, false, true), "nothing inside the neighbour above the floor");
    }
}
