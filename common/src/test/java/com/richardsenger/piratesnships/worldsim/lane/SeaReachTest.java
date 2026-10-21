package com.richardsenger.piratesnships.worldsim.lane;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** WG8: {@link SeaReach} on synthetic terrains: 64-block cells at depth 2 (sea level 63), as the site search runs it. */
class SeaReachTest {

    static final int SEA_LEVEL = 63;
    static final int DEEP = 50, SHALLOW = 62, STRAIT = 60, LAND = 70;
    /** Open sea from this x on. */
    static final int COAST_X = 3200;

    /**
     * Open sea east of {@link #COAST_X}; three lakes of radius 400 at x 0: a closed one at z 0, one at z 2000 joined to the
     * sea by a river 80 blocks wide but one block deep, and one at z -2000 joined by a strait 80 wide and 3 deep.
     */
    static int floor(int x, int z) {
        if (x >= COAST_X) return DEEP;
        if (lake(x, z, 0) || lake(x, z, 2000) || lake(x, z, -2000)) return DEEP;
        if (x >= 0 && Math.abs(z - 2000) < 40) return SHALLOW;
        if (x >= 0 && Math.abs(z + 2000) < 40) return STRAIT;
        return LAND;
    }

    private static boolean lake(int x, int z, int cz) {
        return (double) x * x + (double) (z - cz) * (z - cz) <= 400.0 * 400.0;
    }

    private static SeaReach reach(int reach, int budget, SeaReach.Verdicts verdicts) {
        DepthProbe probe = new DepthProbe(SeaReachTest::floor, null, SEA_LEVEL, 2, 1 << 20);
        TerrainSeaGrid coarse = new TerrainSeaGrid(LaneGrids.COARSE_BLOCKS, probe, TerrainSeaGrid.Rule.ANY, 1 << 20);
        SeaGrid.CellPredicate open = (cx, cz) -> coarse.centreOf(cx) >= COAST_X;
        return new SeaReach(coarse, open, 2, reach, budget, verdicts);
    }

    @Test
    void aCoastReachesTheSea() {
        SeaReach.Result r = reach(48, 4000, null).check(COAST_X - 40, 0);
        assertEquals(SeaReach.Verdict.OPEN, r.verdict());
        assertTrue(r.connected());
    }

    @Test
    void aLakeIsClosed() {
        SeaReach.Result r = reach(48, 4000, null).check(300, 0);
        assertEquals(SeaReach.Verdict.CLOSED, r.verdict(), "a lake without an outlet");
        assertFalse(r.connected());
    }

    @Test
    void aRiverMouthUnderTwoDeepDoesNotConnect() {
        assertEquals(SeaReach.Verdict.CLOSED, reach(48, 4000, null).check(300, 2000).verdict(), "the river is one block deep");
    }

    @Test
    void aStraitConnects() {
        assertEquals(SeaReach.Verdict.OPEN, reach(48, 4000, null).check(300, -2000).verdict(), "the strait is three deep");
    }

    @Test
    void theSeaMustLieWithinReach() {
        // the strait is about 2,800 blocks long: 44 cells
        assertEquals(SeaReach.Verdict.FAR, reach(10, 4000, null).check(300, -2000).verdict());
    }

    @Test
    void aBudgetRunOutCountsAsConnected() {
        SeaGrid sea = SeaGrid.allSea(64);
        SeaReach.Result r = new SeaReach(sea, (cx, cz) -> false, 2, 1000, 500, null).check(0, 0);
        assertEquals(SeaReach.Verdict.BUDGET, r.verdict(), "a huge sea without open water in the budget");
        assertTrue(r.connected(), "never rejects a site");
        assertEquals(500, r.expanded());
    }

    @Test
    void dryLandHasNoWater() {
        assertEquals(SeaReach.Verdict.NO_WATER, reach(48, 4000, null).check(-2000, 1000).verdict());
    }

    @Test
    void verdictsAreSharedOverTheWholeWater() {
        SeaReach.Verdicts verdicts = new SeaReach.Verdicts(10_000);
        SeaReach first = reach(48, 4000, verdicts);
        SeaReach.Result lake = first.check(300, 0);
        assertFalse(lake.cached());
        // another thread's grid, another point of the same lake: answered from the cache
        SeaReach.Result again = reach(48, 4000, verdicts).check(-300, 100);
        assertEquals(SeaReach.Verdict.CLOSED, again.verdict());
        assertTrue(again.cached(), "the closed flood marked the whole lake");
        SeaReach.Result coast = first.check(COAST_X - 40, 0);
        SeaReach.Result strait = first.check(300, -2000);
        assertEquals(SeaReach.Verdict.OPEN, coast.verdict());
        assertEquals(SeaReach.Verdict.OPEN, strait.verdict());
        assertTrue(first.check(300, -2000).cached());
    }

    @Test
    void diagonalsDoNotCutALandCorner() {
        // two sea cells touching only at a corner, the open one at (1, 1)
        SeaGrid grid = SeaGrid.of(64, (cx, cz) -> (cx == 0 && cz == 0) || (cx == 1 && cz == 1));
        SeaReach.Result r = new SeaReach(grid, (cx, cz) -> cx == 1 && cz == 1, 0, 10, 100, null).check(10, 10);
        assertEquals(SeaReach.Verdict.CLOSED, r.verdict());
    }

    /** A lake 400 by 400 at x 0..400, a strip of land 20 wide, then the sea from x 420, open from x 1000. */
    static int strip(int x, int z) {
        if (x >= 420) return DEEP;
        return x >= 0 && x < 400 && Math.abs(z) < 200 ? DEEP : LAND;
    }

    private static SeaReach stripReach(boolean local) {
        DepthProbe probe = new DepthProbe(SeaReachTest::strip, null, SEA_LEVEL, 2, 1 << 20);
        TerrainSeaGrid coarse = new TerrainSeaGrid(64, probe, TerrainSeaGrid.Rule.ANY, 1 << 20);
        TerrainSeaGrid fine = new TerrainSeaGrid(8, probe, TerrainSeaGrid.Rule.ALL, 1 << 20);
        SeaReach.Local phase = local ? new SeaReach.Local(fine, (cx, cz) -> fine.centreOf(cx) >= 1000, 8, 20_000, null) : null;
        return new SeaReach(coarse, (cx, cz) -> coarse.centreOf(cx) >= 1000, 2, 48, 4000, null, phase);
    }

    @Test
    void theLocalSearchSettlesALakeTheCoarseCellsBridge() {
        // a 64-block cell is sea when any of its five points is: the cell over the strip has the lake on one corner and
        // the sea on the other, so the coarse survey alone joins them
        assertEquals(SeaReach.Verdict.OPEN, stripReach(false).check(200, 0).verdict(), "the coarse cells bridge the strip");
        SeaReach.Result r = stripReach(true).check(200, 0);
        assertEquals(SeaReach.Verdict.CLOSED, r.verdict(), "the fine cells see the lake closed");
        assertTrue(r.local());
        SeaReach.Result coast = stripReach(true).check(600, 0);
        assertEquals(SeaReach.Verdict.OPEN, coast.verdict(), "the sea side reaches open water");
        assertTrue(coast.local());
    }

    @Test
    void aSmallSeaOfOceanBiomeIsClosedWhenTheLocalPhaseHasNoOpenSea() {
        // the game's local phase never stops at open sea: an enclosed sea whose biome is ocean is closed, the real sea
        // (larger than the local budget) goes on to the coarse survey
        DepthProbe probe = new DepthProbe(SeaReachTest::strip, null, SEA_LEVEL, 2, 1 << 20);
        TerrainSeaGrid coarse = new TerrainSeaGrid(64, probe, TerrainSeaGrid.Rule.ANY, 1 << 20);
        TerrainSeaGrid fine = new TerrainSeaGrid(8, probe, TerrainSeaGrid.Rule.ALL, 1 << 20);
        SeaReach.Verdicts local = new SeaReach.Verdicts(1 << 20);
        SeaReach reach = new SeaReach(coarse, (cx, cz) -> true, 2, 48, 4000, null,
                new SeaReach.Local(fine, (cx, cz) -> false, 8, 5_000, local));
        assertEquals(SeaReach.Verdict.CLOSED, reach.check(200, 0).verdict(), "the lake, though every coarse cell is 'open'");
        SeaReach.Result sea = reach.check(600, 0);
        assertEquals(SeaReach.Verdict.OPEN, sea.verdict());
        assertFalse(sea.local(), "the sea outgrew the local budget");
        SeaReach.Result again = reach.check(700, 50);
        assertEquals(SeaReach.Verdict.OPEN, again.verdict());
        assertTrue(again.expanded() < 5_000, "the big water's cells were marked: " + again.expanded());
    }

    @Test
    void aLocalBudgetRunOutGoesOnToTheCoarseSurvey() {
        DepthProbe probe = new DepthProbe(SeaReachTest::floor, null, SEA_LEVEL, 2, 1 << 20);
        TerrainSeaGrid coarse = new TerrainSeaGrid(64, probe, TerrainSeaGrid.Rule.ANY, 1 << 20);
        TerrainSeaGrid fine = new TerrainSeaGrid(8, probe, TerrainSeaGrid.Rule.ALL, 1 << 20);
        SeaReach reach = new SeaReach(coarse, (cx, cz) -> coarse.centreOf(cx) >= COAST_X, 2, 48, 4000, null,
                new SeaReach.Local(fine, (cx, cz) -> fine.centreOf(cx) >= COAST_X, 8, 100, null));
        SeaReach.Result strait = reach.check(300, -2000);
        assertEquals(SeaReach.Verdict.OPEN, strait.verdict(), "the strait lake is bigger than 100 fine cells");
        assertFalse(strait.local(), "settled by the coarse survey");
        assertTrue(strait.expanded() > 100);
    }

    @Test
    void theStartRadiusFollowsTheLanes() {
        assertEquals(2, SeaReach.startRadius(8), "8 fine cells of 8 blocks: one coarse cell, plus one");
        assertEquals(1, SeaReach.startRadius(0));
    }
}
