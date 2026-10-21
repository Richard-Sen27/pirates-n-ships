package com.richardsenger.piratesnships.world.structure;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** STR10: {@link SiteScore} and {@link SiteSearch} on synthetic terrains (sea surface 62). */
class SiteSearchTest {

    static final int SEA = 62;
    static final SiteScore.Params PARAMS = new SiteScore.Params(12, 4, 47, 3, 24, 32, 4);
    static final double MIN = 0.3;

    /** Sea north of z 0 (six deep), flat land one above the sea south of it; rough land east of x 0. */
    static int straight(int x, int z) {
        if (z < 0) return SEA - 5;
        return x > 0 ? SEA + 2 + Math.floorMod(x * 7 + z * 13, 7) : SEA + 2;
    }

    @Test
    void aStraightCoastPicksTheSeawardSideAndTheFlattestOffset() {
        List<SiteCandidate> ranked = SiteSearch.rank(straight(), SEA, 0, 8, 32, 8, PARAMS);
        SiteCandidate best = ranked.get(0);
        assertEquals(Direction.NORTH, best.sea(), "the sea lies north");
        assertTrue(best.dx() <= 0, "the flat west half wins: " + best);
        assertTrue(best.score() > 0.7, "a straight flat coast scores high: " + best);
        SiteCandidate rough = ranked.stream().filter(c -> c.dx() >= 16 && c.sea() != null).findFirst().orElseThrow();
        assertTrue(rough.flat() < best.flat(), "the rough half is less flat: " + rough + " vs " + best);
    }

    private static PortStructure.Terrain straight() {
        return SiteSearchTest::straight;
    }

    @Test
    void waterThatDoesNotReachTheSeaScoresNothing() {
        // WG8: the same coast, its water asked about at the berth point, 47 blocks out from the shore
        java.util.List<int[]> asked = new java.util.ArrayList<>();
        SiteScore.OpenSea closed = (x, z) -> {
            asked.add(new int[]{x, z});
            return false;
        };
        List<SiteCandidate> ranked = SiteSearch.rank(straight(), SEA, 0, 8, 32, 8, PARAMS, closed);
        assertTrue(SiteSearch.best(ranked, MIN, 4).isEmpty(), "a lake coast has no site: " + ranked.get(0));
        assertTrue(!asked.isEmpty());
        for (int[] a : asked) assertEquals(-47, a[1], "the berth point lies seaRun (47) out from the last land row (z 0)");
        List<SiteCandidate> open = SiteSearch.rank(straight(), SEA, 0, 8, 32, 8, PARAMS, (x, z) -> true);
        assertEquals(SiteSearch.rank(straight(), SEA, 0, 8, 32, 8, PARAMS).get(0), open.get(0), "an open sea changes nothing");
    }

    @Test
    void aCoveGivesASite() {
        PortStructure.Terrain cove = (x, z) -> z < 0 || (Math.abs(x) < 10 && z < 20) ? SEA - 5 : SEA + 2;
        List<SiteCandidate> best = SiteSearch.best(SiteSearch.rank(cove, SEA, 0, 24, 32, 8, PARAMS), MIN, 4);
        assertTrue(!best.isEmpty(), "the cove has a site");
        assertTrue(best.get(0).score() >= MIN);
    }

    @Test
    void aCliffCoastScoresUnderTheMinimum() {
        PortStructure.Terrain cliff = (x, z) -> z < 0 ? SEA - 5 : SEA + 11;
        List<SiteCandidate> ranked = SiteSearch.rank(cliff, SEA, 0, 8, 32, 8, PARAMS);
        assertEquals(0.0, ranked.get(0).score(), "ten blocks above the sea is a cliff");
        assertTrue(SiteSearch.best(ranked, MIN, 4).isEmpty());
    }

    @Test
    void anIsletTooSmallIsRejected() {
        PortStructure.Terrain islet = (x, z) -> x * x + z * z <= 25 ? SEA + 2 : SEA - 8;
        List<SiteCandidate> ranked = SiteSearch.rank(islet, SEA, 0, 0, 32, 8, PARAMS);
        assertTrue(ranked.get(0).score() < MIN, "an islet of radius 5 is too small: " + ranked.get(0));
        assertTrue(SiteSearch.best(ranked, MIN, 4).isEmpty());
    }

    @Test
    void shallowWaterBehindTheShoreCountsHalf() {
        PortStructure.Terrain lagoon = (x, z) -> z < 0 ? SEA - 5 : z > 10 && z < 30 ? SEA - 1 : SEA + 2;
        PortStructure.Terrain deep = (x, z) -> z < 0 ? SEA - 5 : z > 10 && z < 30 ? SEA - 9 : SEA + 2;
        SiteCandidate shallow = SiteScore.score(lagoon, SEA, 0, 4, 0, 0, PARAMS);
        SiteCandidate open = SiteScore.score(deep, SEA, 0, 4, 0, 0, PARAMS);
        assertTrue(shallow.land() > open.land(), shallow + " vs " + open);
    }

    @Test
    void theRadiusIsCappedToTheReferenceWindow() {
        assertEquals(32, SiteSearch.radiusCap(64));
        assertEquals(0, SiteSearch.radiusCap(96));
        assertEquals(0, SiteSearch.radiusCap(128));
        List<SiteCandidate> one = SiteSearch.rank(straight(), SEA, 0, 8, 0, 8, PARAMS);
        assertEquals(1, one.size());
        assertEquals(0, one.get(0).dx());
        assertEquals(0, one.get(0).dz());
        // every point of a capped search keeps the port within the window
        for (SiteCandidate c : SiteSearch.rank(straight(), SEA, 0, 8, SiteSearch.radiusCap(64), 8, PARAMS)) {
            assertTrue(Math.sqrt(c.distanceSqr()) + 64 + SiteSearch.EXTENSION_REACH <= SiteSearch.WINDOW, c.toString());
        }
    }

    @Test
    void theSearchIsDeterministic() {
        List<SiteCandidate> a = SiteSearch.rank(straight(), SEA, 0, 8, 32, 8, PARAMS);
        List<SiteCandidate> b = SiteSearch.rank(SiteSearch.cached(straight()), SEA, 0, 8, 32, 8, PARAMS);
        assertEquals(a, b);
    }

    @Test
    void bestTakesAtMostTheCandidatesInOrder() {
        List<SiteCandidate> ranked = SiteSearch.rank(straight(), SEA, 0, 8, 32, 8, PARAMS);
        List<SiteCandidate> best = SiteSearch.best(ranked, MIN, 4);
        assertTrue(best.size() <= 4 && !best.isEmpty());
        for (int i = 1; i < best.size(); i++) assertTrue(best.get(i - 1).score() >= best.get(i).score());
    }

    @Test
    void aPointInTheWaterHasNoSite() {
        SiteCandidate wet = SiteScore.score(straight(), SEA, 0, -4, 0, 0, PARAMS);
        assertEquals(0.0, wet.score());
        assertEquals(null, wet.sea());
    }
}
