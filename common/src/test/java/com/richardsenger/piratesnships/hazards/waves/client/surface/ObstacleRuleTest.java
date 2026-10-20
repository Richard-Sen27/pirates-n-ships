package com.richardsenger.piratesnships.hazards.waves.client.surface;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** WAV8: obstacle columns, their corner fade and the run-up distance, on synthetic grids. */
class ObstacleRuleTest {

    /**
     * A grid from rows (row 0 is z = 0, column 0 is x = 0): {@code '~'} a sea cell of {@code deep} blocks, a digit a sea
     * cell that deep, {@code '?'} unknown, anything else not a sea cell.
     */
    static ColumnGrid picture(int deep, String... rows) {
        int size = Math.max(rows.length, rows[0].length());
        ColumnGrid g = new ColumnGrid(0, 0, size, null);
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                char ch = rows[r].charAt(c);
                g.set(c, r, ch == '~' ? deep : ch >= '1' && ch <= '9' ? ch - '0' : ch == '?' ? SurfaceRules.UNKNOWN : 0);
            }
        }
        return g;
    }

    static final String[] POST = {
            "~~~~~~~",
            "~~~~~~~",
            "~~~~~~~",
            "~~~#~~~",
            "~~~~~~~",
            "~~~~~~~",
            "~~~~~~~"};

    @Test
    void aPostInDeepWaterIsAnObstacleWithTheSeasDepth() {
        ColumnGrid g = picture(12, POST);
        assertEquals(12, new ObstacleRule().find(g, 3, 3, 2));
        assertTrue(SurfaceRules.isObstacle(g, 3, 3, 2));
        assertFalse(SurfaceRules.isObstacle(g, 2, 3, 2), "a sea cell is no obstacle");
        assertEquals(0, new ObstacleRule().find(g, 3, 3, 0), "obstacle_ring 0: the old rule, every block is shore");
    }

    @Test
    void theObstacleTakesTheDeepestSeaRoundIt() {
        ColumnGrid g = picture(12,
                "~~~~~",
                "~3333",
                "~3#33",
                "~3333",
                "~~~~~");
        assertEquals(3, new ObstacleRule().find(g, 2, 2, 2), "only the shallow ring touches the post");
        g.set(3, 3, 9);
        assertEquals(9, new ObstacleRule().find(g, 2, 2, 2), "a diagonal neighbour counts");
    }

    @Test
    void aPierOfPilesIsObstaclesNotLand() {
        ColumnGrid g = picture(8,
                "~~~~~~~~~~~",
                "~#~#~#~#~#~",
                "~~~~~~~~~~~",
                "~#~#~#~#~#~",
                "~~~~~~~~~~~");
        for (int x = 1; x < 10; x += 2) {
            assertTrue(SurfaceRules.isObstacle(g, x, 1, 2), "pile at " + x);
            assertTrue(SurfaceRules.isObstacle(g, x, 3, 2), "pile at " + x);
        }
    }

    @Test
    void aTwoBlockWreckIsOneObstacle() {
        ColumnGrid g = picture(10,
                "~~~~~~~",
                "~~~~~~~",
                "~~##~~~",
                "~~##~~~",
                "~~~~~~~",
                "~~~~~~~",
                "~~~~~~~");
        ObstacleRule rule = new ObstacleRule();
        assertEquals(10, rule.find(g, 2, 2, 2));
        assertEquals(4, rule.count(), "the whole wreck at once");
        assertEquals(10, rule.find(g, 3, 3, 2));
        // a five-wide hull still fits obstacle_ring 2, a six-wide one does not
        ColumnGrid five = picture(10,
                "~~~~~~~~",
                "~#####~~",
                "~#####~~",
                "~~~~~~~~",
                "~~~~~~~~",
                "~~~~~~~~",
                "~~~~~~~~",
                "~~~~~~~~");
        assertTrue(SurfaceRules.isObstacle(five, 1, 1, 2));
        five.set(6, 1, 0);
        assertFalse(SurfaceRules.isObstacle(five, 1, 1, 2), "six wide: land");
        assertFalse(SurfaceRules.isObstacle(five, 6, 1, 2), "from its other end too");
        assertTrue(SurfaceRules.isObstacle(five, 1, 1, 3), "a wider obstacle_ring takes it");
    }

    @Test
    void aBeachIsLand() {
        ColumnGrid g = picture(1,
                "##########",
                "##########",
                "####1111~~",
                "##111111~~",
                "#1111111~~",
                "1111111~~~",
                "11111~~~~~",
                "11111~~~~~",
                "11~~~~~~~~",
                "1~~~~~~~~~");
        for (int z = 0; z < 5; z++) {
            for (int x = 0; x < 2; x++) {
                assertFalse(SurfaceRules.isObstacle(g, x, z, 2), x + "," + z);
            }
        }
        assertFalse(SurfaceRules.isObstacle(g, 3, 2, 2), "the waterline column of the beach");
    }

    @Test
    void aLilyPadOverDeepWaterIsAnObstacle() {
        // the lily pad's column is not a sea cell (no air above the water), the water round it is
        ColumnGrid g = picture(6, POST);
        assertTrue(SurfaceRules.isObstacle(g, 3, 3, 1));
        assertEquals(6, new ObstacleRule().find(g, 3, 3, 1));
    }

    @Test
    void anIsletInAOneDeepLagoonStaysFlat() {
        ColumnGrid g = picture(1,
                "~~~~~",
                "~~~~~",
                "~~#~~",
                "~~~~~",
                "~~~~~");
        assertEquals(1, new ObstacleRule().find(g, 2, 2, 2), "an obstacle, but in one-deep water");
        assertEquals(0.0, SurfaceRules.cellFade(-1, 6), "so it does not move");
    }

    @Test
    void anUnloadedNeighbourMakesItLand() {
        ColumnGrid g = picture(12,
                "~~~~~",
                "~~~~~",
                "~~#?~",
                "~~~~~",
                "~~~~~");
        assertFalse(SurfaceRules.isObstacle(g, 2, 2, 2));
        g.set(0, 0, 0);
        assertFalse(SurfaceRules.isObstacle(g, 0, 0, 2), "the edge of the grid is unknown too");
    }

    @Test
    void anObstacleDoesNotPinItsCorners() {
        assertEquals(1.0, SurfaceRules.cornerFade(12, -12, 12, 12, 6), "a post in deep water: full waves at its corners");
        assertEquals(0.0, SurfaceRules.cornerFade(12, 0, 12, 12, 6), "the old land rule: pinned");
        assertEquals(SurfaceRules.depthFade(3, 6), SurfaceRules.cellFade(-3, 6), 0.0);
    }

    @Test
    void runupDistanceCountsBlocksFromTheSea() {
        ColumnGrid g = picture(4,
                "~~~#####",
                "~~~#####",
                "~~~#####",
                "~~~#####",
                "~~~#####",
                "~~~#####",
                "~~~#####",
                "~~~#####");
        assertEquals(1, SurfaceRules.runupDistance(g, 3, 4, 3));
        assertEquals(2, SurfaceRules.runupDistance(g, 4, 4, 3));
        assertEquals(3, SurfaceRules.runupDistance(g, 5, 4, 3));
        assertEquals(0, SurfaceRules.runupDistance(g, 6, 4, 3), "beyond shore_runup_blocks");
        assertEquals(0, SurfaceRules.runupDistance(g, 2, 4, 3), "a sea cell is no run-up column");
        assertEquals(0, SurfaceRules.runupDistance(g, 4, 4, 0), "off");
        assertEquals(1, SurfaceRules.runupDistance(g, 3, 0, 3), "along the grid edge too");
    }

    @Test
    void runupGroundLiesWithinTheRise() {
        assertTrue(SurfaceRules.isRunupGround(0.11, 1.5), "sand at sea level");
        assertTrue(SurfaceRules.isRunupGround(1.11, 1.5), "one block higher");
        assertFalse(SurfaceRules.isRunupGround(2.11, 1.5), "two blocks: too steep");
        assertFalse(SurfaceRules.isRunupGround(Double.NaN, 1.5), "a wall");
        assertFalse(SurfaceRules.isRunupGround(-1.5, 1.5), "a hole");
        assertEquals(63.0 - SurfaceRules.stillTop(63), SurfaceRules.groundRise(63.0, 63), 1e-12);
    }
}
