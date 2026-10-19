package com.richardsenger.piratesnships.world.structure;

import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** STR12a: which lighthouse a port keeps ({@link ShoreBuildings#nearest}): the one nearest the shore anchor's column. */
class ShoreBuildingsTest {

    private static BoundingBox box(int x, int z) {
        return new BoundingBox(x, 60, z, x + 6, 80, z + 6);
    }

    @Test
    void theNearestBoxWins() {
        // the anchor at (0, 0): the tower beside the quay (one block east) against two inland
        List<BoundingBox> towers = List.of(box(20, 30), box(1, -3), box(-40, 5));
        assertEquals(1, ShoreBuildings.nearest(towers, 0, 0));
    }

    @Test
    void insideCountsAsZeroAndTheFirstOfEqualsWins() {
        assertEquals(1, ShoreBuildings.nearest(List.of(box(10, 0), box(-3, -3)), 0, 0), "the anchor inside a box");
        assertEquals(0, ShoreBuildings.nearest(List.of(box(5, 0), box(-11, 0)), 0, 0), "equal distances: the first");
        assertEquals(-1, ShoreBuildings.nearest(List.of(), 0, 0), "none");
    }

    @Test
    void distanceIsToTheBoxNotItsCorner() {
        // a long box whose near edge is 3 away beats a small one 4 away
        BoundingBox far = new BoundingBox(3, 0, -50, 9, 10, 50);
        assertEquals(0, ShoreBuildings.nearest(List.of(far, box(4, 4)), 0, 0));
    }
}
