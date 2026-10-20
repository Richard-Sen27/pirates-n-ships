package com.richardsenger.piratesnships.world.structure;

import com.richardsenger.piratesnships.world.port.ShipSpot;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STR12c: where the lighthouse stands ({@link LighthouseSites}): the rolls by their weights, the headland on synthetic
 * heights, the mole's clearance from the basins and the pier, the shore path's turns; and the headland's footpath
 * ({@link HeadlandPath#route}).
 */
class LighthouseSitesTest {

    private static final int SEA = 62;

    // --- rolls --------------------------------------------------------------------------------------------------

    @Test
    void thePlacementFollowsItsWeights() {
        Map<LighthouseSites.Placement, Integer> counts = new EnumMap<>(LighthouseSites.Placement.class);
        int n = 20000;
        for (long s = 0; s < n; s++) counts.merge(LighthouseSites.roll(LighthouseSites.seed(4711L, (int) s, (int) (s * 7)), LighthouseSites.DEFAULTS), 1, Integer::sum);
        // 2 / 3 / 2 / 3 of 10
        assertShare(counts.get(LighthouseSites.Placement.QUAY), n, 0.2);
        assertShare(counts.get(LighthouseSites.Placement.SHORE), n, 0.3);
        assertShare(counts.get(LighthouseSites.Placement.MOLE), n, 0.2);
        assertShare(counts.get(LighthouseSites.Placement.HEADLAND), n, 0.3);
    }

    private static void assertShare(Integer count, int n, double expected) {
        double share = count == null ? 0 : count / (double) n;
        assertTrue(Math.abs(share - expected) < 0.02, "share " + share + ", expected " + expected);
    }

    @Test
    void aWeightOfNothingIsNeverRolledAndNoWeightsMeanTheQuay() {
        LighthouseSites.Weights onlyMole = new LighthouseSites.Weights(0, 0, 5, 0, 30, 75);
        LighthouseSites.Weights none = new LighthouseSites.Weights(0, 0, 0, 0, 30, 75);
        for (long s = 0; s < 500; s++) {
            assertEquals(LighthouseSites.Placement.MOLE, LighthouseSites.roll(s, onlyMole));
            assertEquals(LighthouseSites.Placement.QUAY, LighthouseSites.roll(s, none));
        }
    }

    @Test
    void theRollIsTheVillagesOwn() {
        long a = LighthouseSites.seed(99L, 3, -4);
        assertEquals(a, LighthouseSites.seed(99L, 3, -4), "the same village rolls the same");
        assertTrue(a != LighthouseSites.seed(99L, 4, -4) && a != LighthouseSites.seed(100L, 3, -4), "another chunk or world rolls anew");
        for (long s = 0; s < 200; s++) {
            int paths = LighthouseSites.paths(s);
            assertTrue(paths >= 1 && paths <= LighthouseSites.MAX_PATHS, "1 to 3 shore path pieces: " + paths);
        }
    }

    @Test
    void theStoneTowerIsFavouredOnColdShoresMolesAndHeadlands() {
        LighthouseSites.Weights w = new LighthouseSites.Weights(2, 3, 2, 3, 0, 100);
        for (long s = 0; s < 200; s++) {
            assertEquals(LighthouseSites.Design.TIMBER, LighthouseSites.design(s, LighthouseSites.Placement.QUAY, false, w));
            assertEquals(LighthouseSites.Design.TIMBER, LighthouseSites.design(s, LighthouseSites.Placement.SHORE, false, w));
            assertEquals(LighthouseSites.Design.STONE, LighthouseSites.design(s, LighthouseSites.Placement.QUAY, true, w), "cold");
            assertEquals(LighthouseSites.Design.STONE, LighthouseSites.design(s, LighthouseSites.Placement.MOLE, false, w), "mole");
            assertEquals(LighthouseSites.Design.STONE, LighthouseSites.design(s, LighthouseSites.Placement.HEADLAND, false, w), "headland");
        }
        int stone = 0;
        for (long s = 0; s < 10000; s++) {
            if (LighthouseSites.design(s, LighthouseSites.Placement.SHORE, false, LighthouseSites.DEFAULTS) == LighthouseSites.Design.STONE) stone++;
        }
        assertTrue(Math.abs(stone / 10000.0 - 0.30) < 0.02, "30 in 100 on a mild shore: " + stone);
        assertEquals("lighthouse_stone", LighthouseSites.Design.STONE.template());
        assertEquals("lighthouse", LighthouseSites.Design.TIMBER.template());
    }

    // --- headland -----------------------------------------------------------------------------------------------

    /** Sea for z < 0, a beach one above the sea, and round hills: (centre x, z, height above the beach, radius). */
    private static LighthouseSites.Heights coast(int[]... hills) {
        return (x, z) -> {
            if (z < 0) return SEA - 4;
            int top = SEA + 2;
            for (int[] h : hills) {
                int d = Math.max(Math.abs(x - h[0]), Math.abs(z - h[1]));
                if (d <= h[3]) top = Math.max(top, SEA + 2 + h[2] - Math.max(0, d - 4) / 2);
            }
            return top;
        };
    }

    @Test
    void theHighestShoreColumnIsTheHeadland() {
        // a low knoll and a high bluff by the water; the bluff wins
        LighthouseSites.Heights h = coast(new int[] {-20, 6, 3, 6}, new int[] {24, 6, 6, 6});
        Optional<LighthouseSites.Headland> site = LighthouseSites.headland(h, SEA, 0, 6, 48, 1, 3, (x, z) -> true);
        assertTrue(site.isPresent());
        // the bluff's flat top (the pad's corners within its slope), the column nearest the dock head of the equals
        assertTrue(Math.abs(site.get().x() - 24) <= 3 && site.get().x() == 21, "on the bluff, nearest the dock head: " + site);
        assertEquals(6, site.get().z());
        assertEquals(SEA + 1 + 6, site.get().ground(), "the bluff's top");
    }

    @Test
    void aLowCoastHasNoHeadland() {
        LighthouseSites.Heights h = coast(new int[] {20, 6, 1, 6});
        assertTrue(LighthouseSites.headland(h, SEA, 0, 6, 48, 1, 3, (x, z) -> true).isEmpty(), "two above the sea is not enough");
    }

    @Test
    void theHeadlandNeedsLandUnderItsPadAndTheSeaNearby() {
        // a spike at the water's edge: its pad's seaward corners are water
        LighthouseSites.Heights edge = coast(new int[] {0, 0, 8, 0});
        assertTrue(LighthouseSites.headland(edge, SEA, 0, 6, 10, 1, 3, (x, z) -> true).isEmpty(), "corners in the sea");
        // a hill far inland: the sea is beyond the shore reach
        LighthouseSites.Heights inland = coast(new int[] {0, 40, 8, 6});
        Optional<LighthouseSites.Headland> site = LighthouseSites.headland(inland, SEA, 0, 30, 20, 1, 3, (x, z) -> true);
        assertTrue(site.isEmpty() || site.get().z() <= LighthouseSites.SHORE_REACH, "only a shore column: " + site);
    }

    @Test
    void theHeadlandKeepsToWhereItIsAllowed() {
        LighthouseSites.Heights h = coast(new int[] {24, 6, 6, 6}, new int[] {-24, 6, 4, 6});
        Optional<LighthouseSites.Headland> site = LighthouseSites.headland(h, SEA, 0, 6, 48, 1, 3, (x, z) -> x < 0);
        assertTrue(site.isPresent());
        assertTrue(site.get().x() < 0, "the high bluff is taken (a village piece there), the other one is used: " + site);
    }

    // --- the mole's room ------------------------------------------------------------------------------------------

    @Test
    void theMoleKeepsOffTheBasinsAndThePier() {
        LandFilter.Water water = (x, z) -> z < 0;
        List<ShipSpot.Rect> basins = List.of(new ShipSpot.Rect(-10, -40, 22, 8));
        assertFalse(LighthouseSites.clear(18, -14, 22, 2, basins, water), "a mole through the east berth's basin");
        assertTrue(LighthouseSites.clear(23, -14, 27, 2, basins, water), "a mole beyond it");
        assertTrue(LighthouseSites.clear(18, 0, 22, 5, basins, water), "land inside a basin's rectangle is not its water");
        assertTrue(LighthouseSites.clear(18, -14, 22, 2, List.of(), water), "no harbour, no limit");
    }

    @Test
    void footprintsOnLandAndInTheSea() {
        LandFilter.Water water = (x, z) -> z < 0;
        assertTrue(LighthouseSites.onLand(0, 0, 4, 6, water));
        assertFalse(LighthouseSites.onLand(0, -1, 4, 6, water));
        assertEquals(10, LighthouseSites.waterColumns(0, -2, 4, 6, water));
        assertTrue(LighthouseSites.coastal(0, 1, 4, 6, 0, -1, water), "the sea two beyond the north face");
        assertFalse(LighthouseSites.coastal(0, 5, 4, 9, 0, -1, water), "the sea farther than the reach");
        assertFalse(LighthouseSites.coastal(0, 1, 4, 6, 0, 1, water), "nothing south");
    }

    // --- the shore path follows the coast -------------------------------------------------------------------------

    @Test
    void theShorePathFollowsTheCoast() {
        assertEquals(LighthouseSites.Turn.STRAIGHT, LighthouseSites.turn(true, true, true, true, true, true), "on along a straight coast");
        assertEquals(LighthouseSites.Turn.SEAWARD, LighthouseSites.turn(true, false, true, true, true, false), "the coast falls back: toward it");
        assertEquals(LighthouseSites.Turn.LANDWARD, LighthouseSites.turn(false, true, false, true, true, true), "the sea across the way: away");
        assertEquals(LighthouseSites.Turn.STRAIGHT, LighthouseSites.turn(true, false, false, false, true, false), "no coast near: straight on");
        assertEquals(LighthouseSites.Turn.NONE, LighthouseSites.turn(false, false, false, false, false, false), "nowhere to go");
    }

    // --- the headland's footpath ---------------------------------------------------------------------------------

    @Test
    void theFootpathLeavesTheDoorAndWalksToTheStreet() {
        List<int[]> cells = HeadlandPath.route(10, 10, 0, 1, 25, 30);
        assertEquals(10, cells.get(0)[0]);
        assertEquals(12, cells.get(2)[1], "two blocks straight off the doorstep");
        int[] last = cells.get(cells.size() - 1);
        assertEquals(25, last[0]);
        assertEquals(30, last[1]);
        for (int i = 1; i < cells.size(); i++) {
            int d = Math.abs(cells.get(i)[0] - cells.get(i - 1)[0]) + Math.abs(cells.get(i)[1] - cells.get(i - 1)[1]);
            assertEquals(1, d, "each step to a side neighbour, at " + i);
        }
    }

    /**
     * FIXHEAD: the lamp posts depend on the route alone: one every {@link HeadlandPath#LAMP_EVERY} cells, beside its cell
     * (a side neighbour, off the path), so the chunk that holds the post's column places it wherever the cell lies.
     */
    @Test
    void theLampPostsStandBesideThePathEveryFewCells() {
        List<int[]> cells = HeadlandPath.route(10, 10, 0, 1, 25, 40);
        int posts = 0;
        for (int i = 0; i < cells.size(); i++) {
            int[] post = HeadlandPath.lampColumn(cells, i);
            if (i == 0 || i % HeadlandPath.LAMP_EVERY != 0) {
                assertEquals(null, post, "no post at cell " + i);
                continue;
            }
            assertTrue(post != null, "a post at cell " + i);
            posts++;
            int[] cell = cells.get(i);
            assertEquals(1, Math.abs(post[0] - cell[0]) + Math.abs(post[1] - cell[1]), "the post beside its cell " + i);
            int[] next = cells.get(Math.min(cells.size() - 1, i + 1));
            assertFalse(post[0] == next[0] && post[1] == next[1], "the post off the path at " + i);
        }
        assertEquals((cells.size() - 1) / HeadlandPath.LAMP_EVERY, posts);
    }
}
