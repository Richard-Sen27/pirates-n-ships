package com.richardsenger.piratesnships.worldsim.lane;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** LANE2: height cells, the coarse pass, the corridor and string pulling with clearance, on synthetic terrain. */
class TerrainLaneTest {

    private static final int SEA = 63;
    private static final LanePathfinder.Params PULLED = new LanePathfinder.Params(4.0, 200_000, 8, 6.0, 20_000, 400, 1);
    /** A local phase of 100 cells, so the coarse pass runs. */
    private static final LanePathfinder.Params SHORT_LOCAL = new LanePathfinder.Params(4.0, 200_000, 8, 6.0, 100, 400, 1);

    /** Two seas (x < 0 and x ≥ 800) joined by a strait z in [0, 40) at floor {@code strait}; land at 70 elsewhere. */
    private static DepthProbe.Floor twoSeas(int strait) {
        return (x, z) -> {
            if (x < 0 || x >= 800) return 40;
            if (z >= 0 && z < 40) return strait;
            return 70;
        };
    }

    private static TerrainSeaGrid fine(DepthProbe.Floor floor) {
        return new TerrainSeaGrid(8, new DepthProbe(floor, null, SEA, 2, 1_000_000), TerrainSeaGrid.Rule.ALL, 1_000_000);
    }

    private static TerrainSeaGrid coarse(DepthProbe probe) {
        return new TerrainSeaGrid(64, probe, TerrainSeaGrid.Rule.ANY, 1_000_000);
    }

    @Test
    void depthIsMeasuredUnderTheSeaLevel() {
        DepthProbe probe = new DepthProbe((x, z) -> x, null, SEA, 2, 100);
        assertTrue(probe.deep(61, 0), "floor 61: two blocks of water (61, 62)");
        assertFalse(probe.deep(62, 0), "floor 62: one block");
        assertFalse(probe.deep(63, 0), "floor 63: dry");
    }

    @Test
    void theProbeCachesAndIsBounded() {
        AtomicInteger calls = new AtomicInteger();
        DepthProbe probe = new DepthProbe((x, z) -> {
            calls.incrementAndGet();
            return 40;
        }, null, SEA, 2, 3);
        probe.deep(0, 0);
        probe.deep(0, 0);
        assertEquals(1, calls.get(), "cached");
        probe.deep(1, 0);
        probe.deep(2, 0);
        probe.deep(3, 0);
        assertTrue(probe.cached() <= 3, "bounded: " + probe.cached());
        assertEquals(4, probe.samples());
    }

    @Test
    void thePrefilterSavesSamples() {
        AtomicInteger calls = new AtomicInteger();
        DepthProbe probe = new DepthProbe((x, z) -> {
            calls.incrementAndGet();
            return 70;
        }, (x, z) -> x < 100 ? DepthProbe.Hint.SEA : DepthProbe.Hint.UNKNOWN, SEA, 2, 100);
        assertTrue(probe.deep(0, 0), "the prefilter's open sea");
        assertFalse(probe.deep(200, 0), "sampled: land");
        assertEquals(1, calls.get());
        assertEquals(1, probe.prefiltered());
    }

    @Test
    void aStraitTheBiomeMapCallsLandIsWater() {
        // The biome map: only the two seas are ocean
        SeaGrid biomes = SeaGrid.of(8, (cx, cz) -> (cx < 0 || cx >= 100) && Math.abs(cx) <= 150 && Math.abs(cz) <= 150);
        LanePathfinder.Result before = LanePathfinder.find(biomes, -200, 20, 1000, 20, PULLED);
        assertEquals(LanePathfinder.Status.NO_PATH, before.status(), "the biome map: separate seas");

        TerrainSeaGrid terrain = fine(twoSeas(50));
        LanePathfinder.Result after = LanePathfinder.find(terrain, -200, 20, 1000, 20, PULLED);
        assertTrue(after.found(), after.status().name());
        for (Lane.Point p : after.waypoints()) assertTrue(terrain.isSea(terrain.cellOf(p.x()), terrain.cellOf(p.z())), "waypoint at sea " + p);
    }

    @Test
    void aSandbarAcrossTheStraitClosesIt() {
        // floor 62 (one block of water) on a band x in [400, 404) across the strait
        DepthProbe.Floor bar = (x, z) -> x >= 400 && x < 404 && z >= 0 && z < 40 ? 62 : twoSeas(50).floor(x, z);
        TerrainSeaGrid terrain = fine(bounded(bar, 1200));
        LanePathfinder.Result r = LanePathfinder.find(terrain, -200, 20, 1000, 20, PULLED.withBudget(200_000));
        assertEquals(LanePathfinder.Status.NO_PATH, r.status(), "the bar is land");
        assertFalse(terrain.isSea(terrain.cellOf(400), terrain.cellOf(20)), "the bar's cell");
        assertFalse(terrain.isSea(terrain.cellOf(396), terrain.cellOf(20)), "the cell whose corner touches the bar");
    }

    @Test
    void aReefAtACellCornerMakesTheCellLand() {
        // one shallow column at (16, 16): the corner shared by four cells
        TerrainSeaGrid terrain = fine((x, z) -> x == 16 && z == 16 ? 63 : 40);
        assertFalse(terrain.isSea(1, 1));
        assertFalse(terrain.isSea(2, 2));
        assertFalse(terrain.isSea(1, 2));
        assertFalse(terrain.isSea(2, 1));
        assertTrue(terrain.isSea(0, 0));
        assertTrue(terrain.isSea(3, 3));
    }

    @Test
    void theCoarseRuleSeesAnyWater() {
        DepthProbe probe = new DepthProbe((x, z) -> x == 32 && z == 32 ? 40 : 70, null, SEA, 2, 100);
        assertTrue(coarse(probe).isSea(0, 0), "the centre is water");
        assertFalse(coarse(probe).isSea(1, 0));
        assertFalse(new TerrainSeaGrid(64, probe, TerrainSeaGrid.Rule.ALL, 100).isSea(0, 0), "all points: land");
    }

    @Test
    void stringPullingKeepsAClearanceFromACorner() {
        // Open sea with a land block at cells x in [10, 20), z in [0, 10): from (0, 15) to (30, -5) the straight line
        // cuts the block's corner (20, 10)
        SeaGrid grid = SeaGrid.of(8, (cx, cz) -> !(cx >= 10 && cx < 20 && cz >= 0 && cz < 10));
        LanePathfinder.Result r = LanePathfinder.find(grid, 4, 15 * 8 + 4, 30 * 8 + 4, -5 * 8 + 4, PULLED);
        assertTrue(r.found());
        assertClear(grid, r.waypoints(), 1);
        // every block of the lane keeps at least half a cell from the land block (blocks x 80..160, z 0..80)
        for (int i = 1; i < r.waypoints().size(); i++) {
            Lane.Point a = r.waypoints().get(i - 1), b = r.waypoints().get(i);
            double len = Math.max(1e-9, a.distanceTo(b));
            for (double t = 0; t <= len; t += 1.0) {
                double x = a.x() + (b.x() - a.x()) * t / len, z = a.z() + (b.z() - a.z()) * t / len;
                double dx = Math.max(0, Math.max(80 - x, x - 160)), dz = Math.max(0, Math.max(0 - z, z - 80));
                assertTrue(Math.hypot(dx, dz) >= 4.0, "within " + Math.hypot(dx, dz) + " of the land at " + x + " " + z);
            }
        }
        LanePathfinder.Result loose = LanePathfinder.find(grid, 4, 15 * 8 + 4, 30 * 8 + 4, -5 * 8 + 4, PULLED.withClearance(0));
        assertTrue(Lane.length(loose.waypoints()) <= Lane.length(r.waypoints()) + 1e-9, "no clearance is never longer");
    }

    @Test
    void stringPullingStraightensOpenWater() {
        SeaGrid sea = SeaGrid.allSea(8);
        LanePathfinder.Result r = LanePathfinder.find(sea, 4, 4, 8 * 30 + 4, 8 * 7 + 4, PULLED);
        assertEquals(2, r.waypoints().size(), "one straight leg: " + r.waypoints());
        LanePathfinder.Result turns = LanePathfinder.find(sea, 4, 4, 8 * 30 + 4, 8 * 7 + 4, PULLED.withClearance(-1));
        assertEquals(3, turns.waypoints().size(), "a diagonal and a straight run: " + turns.waypoints());
    }

    @Test
    void aLegNeverSlipsDiagonallyBetweenTwoLandCells() {
        // land at (1, 0) and (0, 1): a leg from (0, 0) to (1, 1) would pass between them
        SeaGrid grid = SeaGrid.of(8, (cx, cz) -> !((cx == 1 && cz == 0) || (cx == 0 && cz == 1)));
        assertFalse(LanePathfinder.clearLeg(grid, new long[]{0, 0}, new long[]{1, 1}, 0));
        assertFalse(LanePathfinder.clearLeg(grid, new long[]{0, 0}, new long[]{3, 3}, 0), "a long diagonal through the same corner");
        assertTrue(LanePathfinder.clearLeg(SeaGrid.allSea(8), new long[]{0, 0}, new long[]{3, 3}, 1));
    }

    @Test
    void theCoarsePassGivesACorridorAndTheFineSearchFindsTheStrait() {
        TerrainSeaGrid fine = fine(twoSeas(50));
        TerrainSeaGrid coarse = coarse(fine.probe());
        LaneSearch search = new LaneSearch(fine, coarse, -200, 20, 1000, 20, SHORT_LOCAL, 50_000, 2);
        LanePathfinder.Result r = search.run();
        assertTrue(r.found(), r.status().name());
        assertNotNull(search.coarseResult());
        assertTrue(search.coarseResult().found(), "coarse: one sea");
        assertEquals(LaneSearch.Phase.CORRIDOR, search.phase());
        assertEquals(50_000, r.budget(), "the raised budget");
        assertTrue(search.totalExpanded() > r.expanded(), "coarse cells counted");
    }

    @Test
    void separateSeasAreNamedOnlyAfterTheFineSearch() {
        TerrainSeaGrid fine = fine(bounded(twoSeas(70), 1200));
        LaneSearch search = new LaneSearch(fine, coarse(fine.probe()), -200, 20, 1000, 20, PULLED, 50_000, 2);
        LanePathfinder.Result r = search.run();
        assertEquals(LanePathfinder.Status.NO_PATH, search.coarseResult().status(), "coarse: separate");
        assertEquals(LaneSearch.Phase.FULL, search.phase(), "the fine search still ran");
        assertEquals(LanePathfinder.Status.NO_PATH, r.status());
    }

    @Test
    void aCorridorTooNarrowFallsBackToTheWholeSea() {
        // Between the seas, deep columns only at the coarse cells' corner and centre points along z 0..64 (the coarse
        // rule sees a strait, every fine cell there has a dry corner); the only fine route is a channel far north
        DepthProbe.Floor floor = (x, z) -> {
            if (x < 0 || x >= 800) return 40;
            if (z >= -1000 && z < -960) return 40;
            if (Math.floorMod(x, 64) == 0 && z == 0 || Math.floorMod(x, 64) == 32 && z == 32) return 40;
            return 70;
        };
        TerrainSeaGrid fine = fine(bounded(floor, 1200));
        LaneSearch search = new LaneSearch(fine, coarse(fine.probe()), -200, 20, 1000, 20, SHORT_LOCAL, 200_000, 0);
        LanePathfinder.Result r = search.run();
        assertTrue(r.found(), r.status() + " coarse " + search.coarseResult().status());
        assertNotNull(search.corridorResult());
        assertFalse(search.corridorResult().found(), "nothing in the corridor");
        assertEquals(LaneSearch.Phase.FULL, search.phase());
    }

    @Test
    void aSmallLakeEndsInTheLocalPhase() {
        // a pond of 200 by 200 blocks round the start, the end on a sea far away: the local phase floods the pond
        DepthProbe.Floor floor = (x, z) -> (Math.abs(x) < 100 && Math.abs(z) < 100) || x > 2000 ? 40 : 70;
        TerrainSeaGrid fine = fine(bounded(floor, 3000));
        LaneSearch search = new LaneSearch(fine, coarse(fine.probe()), 0, 0, 2500, 0, PULLED, 50_000, 2);
        LanePathfinder.Result r = search.run();
        assertEquals(LanePathfinder.Status.NO_PATH, r.status());
        assertEquals(LaneSearch.Phase.LOCAL, search.phase());
        assertNull(search.coarseResult(), "no coarse pass");
    }

    @Test
    void aShortLaneEndsInTheLocalPhase() {
        TerrainSeaGrid fine = fine(twoSeas(50));
        LaneSearch search = new LaneSearch(fine, coarse(fine.probe()), -200, 20, 1000, 20, PULLED, 50_000, 2);
        assertTrue(search.run().found());
        assertEquals(LaneSearch.Phase.LOCAL, search.phase());
    }

    @Test
    void withoutACoarseGridItIsThePlainSearch() {
        LaneSearch search = new LaneSearch(SeaGrid.allSea(8), null, 0, 0, 800, 0, PULLED, 50_000, 2);
        LanePathfinder.Result r = search.run();
        assertTrue(r.found());
        assertNull(search.coarseResult());
        assertEquals(PULLED.budget(100), r.budget(), "the distance budget");
    }

    @Test
    void theSearchResumesOverSteps() {
        TerrainSeaGrid fine = fine(twoSeas(50));
        LaneSearch once = new LaneSearch(fine, coarse(fine.probe()), -200, 20, 1000, 20, PULLED, 50_000, 2);
        LanePathfinder.Result a = once.run();
        LaneSearch stepped = new LaneSearch(fine(twoSeas(50)), coarse(fine.probe()), -200, 20, 1000, 20, PULLED, 50_000, 2);
        int steps = 0;
        while (!stepped.done() && steps < 100_000) {
            stepped.step(System.nanoTime() - 1);
            steps++;
        }
        assertTrue(steps > 1, "took several steps");
        assertEquals(a.waypoints(), stepped.result().waypoints());
    }

    /** Land beyond {@code limit} blocks in every direction, so a flood ends. */
    private static DepthProbe.Floor bounded(DepthProbe.Floor f, int limit) {
        return (x, z) -> Math.abs(x) > limit || Math.abs(z) > limit ? 70 : f.floor(x, z);
    }

    /** Every leg keeps {@code clearance} cells of sea round every cell it touches, but at its own two ends. */
    private static void assertClear(SeaGrid grid, List<Lane.Point> points, int clearance) {
        for (int i = 1; i < points.size(); i++) {
            Lane.Point a = points.get(i - 1), b = points.get(i);
            long[] ca = {grid.cellOf(a.x()), grid.cellOf(a.z())}, cb = {grid.cellOf(b.x()), grid.cellOf(b.z())};
            if (Math.abs(ca[0] - cb[0]) <= 1 && Math.abs(ca[1] - cb[1]) <= 1) continue;
            assertTrue(LanePathfinder.clearLeg(grid, ca, cb, clearance), "leg " + a + " -> " + b);
        }
    }
}
