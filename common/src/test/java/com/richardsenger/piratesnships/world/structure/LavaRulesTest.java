package com.richardsenger.piratesnships.world.structure;

import net.minecraft.world.level.levelgen.structure.BoundingBox;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STR20: lava near a port ({@link LavaRules}) on a synthetic coast: the sea north of z 0, a village of wooden pieces
 * (every block of their boxes flammable) behind it and a lava pool half inside its margin.
 */
class LavaRulesTest {

    static final int SEA = 62;
    static final int MARGIN = 12;
    static final SiteScore.Params PARAMS = new SiteScore.Params(12, 4, 47, 3, 24, 32, 4);

    /** The village: a dock head on the shore, a street inland, two houses beside it. */
    static final List<BoundingBox> VILLAGE = List.of(
            new BoundingBox(-5, 63, 0, 5, 68, 10),
            new BoundingBox(-3, 63, 11, 3, 66, 30),
            new BoundingBox(-14, 63, 14, -4, 72, 24),
            new BoundingBox(4, 63, 14, 14, 72, 24));

    /** A lava pool 14 by 14 east of the houses, from 20 blocks out to 33 (its west half within the margin). */
    static boolean pool(int x, int z) {
        return x >= 20 && x <= 33 && z >= 12 && z <= 25;
    }

    @Test
    void noLavaRemainsWithinTheMarginAndNothingFlammableStandsNearLava() {
        Set<Long> lava = new HashSet<>();
        for (int x = -40; x <= 60; x++) {
            for (int z = 0; z <= 60; z++) {
                if (pool(x, z)) lava.add(PondRule.column(x, z));
            }
        }
        int before = lava.size();
        // the fill: every lava column within the margin of a piece
        lava.removeIf(c -> LavaRules.near(PondRule.x(c), PondRule.z(c), VILLAGE, MARGIN));
        assertTrue(lava.size() < before && !lava.isEmpty(), "part of the pool lay in the margin, part beyond it");
        for (long c : lava) {
            for (BoundingBox b : VILLAGE) {
                int d = LavaRules.distance(PondRule.x(c), PondRule.z(c), b);
                assertTrue(d > MARGIN, "lava left " + d + " blocks from " + b);
                assertTrue(d > LavaRules.FIRE_REACH, "a flammable block " + d + " blocks from lava");
            }
        }
    }

    @Test
    void aMarginOfZeroFillsNothing() {
        assertFalse(LavaRules.near(0, 0, VILLAGE, 0));
        assertTrue(LavaRules.near(17, 20, VILLAGE, MARGIN));
        assertFalse(LavaRules.near(27, 20, VILLAGE, MARGIN));
    }

    @Test
    void theFactorFallsWithTheLavasShare() {
        assertEquals(1.0, LavaRules.factor(0, 100));
        assertEquals(0.5, LavaRules.factor(10, 100), 1e-9);
        assertEquals(0.0, LavaRules.factor(30, 100), "a site under much lava scores nothing");
        assertEquals(1.0, LavaRules.factor(5, 0));
    }

    /** Sea north of z 0 (six deep), flat land one above the sea south of it. */
    static int coast(int x, int z) {
        return z < 0 ? SEA - 5 : SEA + 2;
    }

    @Test
    void aSiteWithLavaBehindItIsPassedOver() {
        PortStructure.Terrain terrain = LavaRulesTest::coast;
        SiteCandidate clean = SiteScore.score(terrain, SEA, 0, 8, 0, 0, PARAMS);
        SiteCandidate oneLake = SiteScore.score(terrain, SEA, 0, 8, 0, 0, PARAMS, (x, z) -> x >= 2 && x <= 15 && z >= 15 && z <= 28, MARGIN);
        SiteCandidate lakes = SiteScore.score(terrain, SEA, 0, 8, 0, 0, PARAMS, (x, z) -> z >= 4 && z <= 40 && Math.floorMod(x, 32) < 16, MARGIN);
        assertTrue(oneLake.score() < clean.score(), "a lake behind the site costs it: " + oneLake.score() + " vs " + clean.score());
        assertTrue(oneLake.score() > 0.3, "one lake does not rule a good site out: " + oneLake.score());
        assertTrue(lakes.score() < 0.3, "a site among lava lakes scores under the minimum: " + lakes.score());
        SiteCandidate off = SiteScore.score(terrain, SEA, 0, 8, 0, 0, PARAMS, (x, z) -> true, 0);
        assertEquals(clean.score(), off.score(), 1e-9, "a margin of 0 ignores lava");
    }

    @Test
    void aSearchPrefersTheSideAwayFromTheLava() {
        PortStructure.Terrain terrain = LavaRulesTest::coast;
        List<SiteCandidate> ranked = new ArrayList<>(SiteSearch.rank(terrain, SEA, 0, 8, 32, 8, PARAMS,
                (x, z) -> x <= -8 && z >= 0 && z <= 40, MARGIN));
        assertTrue(ranked.get(0).dx() > 0, "the best point lies east, away from the lava: " + ranked.get(0));
    }
}
