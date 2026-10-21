package com.richardsenger.piratesnships.world.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STR20: where a fade and a road end may lie ({@link RoadEndRules}). */
class RoadEndRulesTest {

    @Test
    void flatGroundKeepsTheStreetsRow() {
        assertEquals(64, RoadEndRules.row(64, new int[] {64, 64, 64}));
    }

    @Test
    void aGentleSlopeStepsOneRow() {
        assertEquals(65, RoadEndRules.row(64, new int[] {65, 65, 66}), "ground a row up: the bed follows it");
        assertEquals(63, RoadEndRules.row(64, new int[] {62, 63, 63}), "ground a row down");
        assertEquals(64, RoadEndRules.row(64, new int[] {63, 64, 65}), "a row either way: the street's own");
    }

    @Test
    void groundTwoRowsOffWouldLeaveACutFace() {
        assertEquals(RoadEndRules.NONE, RoadEndRules.row(64, new int[] {64, 66, 67}), "a bank too steep for one row");
        assertEquals(RoadEndRules.NONE, RoadEndRules.row(64, new int[] {61, 61}), "ground falling away three rows: a cliff edge");
        assertEquals(RoadEndRules.NONE, RoadEndRules.row(64, new int[] {63, 66}), "uneven by three rows");
    }

    @Test
    void waterAnywhereUnderTheEndTurnsItDown() {
        BoundingBox box = new BoundingBox(0, 64, 0, 6, 66, 8);
        assertTrue(RoadEndRules.dry(box, (x, z) -> false));
        assertFalse(RoadEndRules.dry(box, (x, z) -> x == 6 && z == 8), "the far corner is sampled");
        assertFalse(RoadEndRules.dry(box, (x, z) -> z >= 4), "a pond across its back half");
        assertTrue(RoadEndRules.dry(box, (x, z) -> z > 8), "water just beyond it");
    }

    @Test
    void samplesTakeEverySecondColumnAndTheEdge() {
        assertArrayEquals(new int[] {0, 2, 4, 6}, RoadEndRules.samples(0, 6));
        assertArrayEquals(new int[] {0, 2, 4, 5}, RoadEndRules.samples(0, 5));
        assertArrayEquals(new int[] {3}, RoadEndRules.samples(3, 3));
    }

    @Test
    void itOverlapsNoPiece() {
        BoundingBox end = new BoundingBox(10, 64, 10, 14, 68, 14);
        assertTrue(RoadEndRules.clear(end, List.of(new BoundingBox(15, 64, 10, 20, 70, 14))), "touching is fine");
        assertFalse(RoadEndRules.clear(end, List.of(new BoundingBox(14, 80, 0, 20, 90, 10))), "a corner seen from above, whatever the rows");
    }

    @Test
    void itStaysClearOfTheDoors() {
        BoundingBox end = new BoundingBox(10, 64, 10, 14, 68, 14);
        assertFalse(RoadEndRules.awayFromDoors(end, List.of(new BlockPos(18, 64, 12))), "four blocks off: too close");
        assertTrue(RoadEndRules.awayFromDoors(end, List.of(new BlockPos(19, 64, 12))), "five blocks off");
        assertFalse(RoadEndRules.awayFromDoors(end, List.of(new BlockPos(6, 64, 6))), "four off on the diagonal");
        assertTrue(RoadEndRules.awayFromDoors(end, List.of()));
    }
}
