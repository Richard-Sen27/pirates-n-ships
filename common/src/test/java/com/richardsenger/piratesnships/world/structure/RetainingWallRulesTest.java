package com.richardsenger.piratesnships.world.structure;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.IntBinaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STR21: the wall rule of {@link RetainingWallRules} on synthetic ground: a straight cut, a convex corner, a wide
 * terrace and a slope never cut. A street (worked, floor 64) runs along x on z 0..2; the land rises to the south.
 */
class RetainingWallRulesTest {

    static final RetainingWallRules.Rules RULES = new RetainingWallRules.Rules(3, 2);
    static final int FLOOR = 64;

    /** A little world: natural tops, worked floors, boxes; applies the rule to every column of an area. */
    static final class Site implements RetainingWallRules.Plan {
        final Map<Long, Integer> worked = new HashMap<>();
        final Set<Long> boxed = new HashSet<>();
        final IntBinaryOperator ground;
        /** Wall blocks placed (x, y, z) and each column's top after the pass. */
        final Set<String> walls = new HashSet<>();
        final Map<Long, Integer> tops = new HashMap<>();
        final Map<Long, RetainingWallRules.Work> work = new HashMap<>();

        Site(IntBinaryOperator ground) {
            this.ground = ground;
        }

        static long key(int x, int z) {
            return TrailStairs.column(x, z);
        }

        Site work(int x0, int z0, int x1, int z1, int floor) {
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) worked.put(key(x, z), floor);
            return this;
        }

        Site box(int x0, int z0, int x1, int z1) {
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) boxed.add(key(x, z));
            return this;
        }

        @Override
        public Integer floor(int x, int z) {
            return worked.get(key(x, z));
        }

        @Override
        public boolean boxed(int x, int z) {
            return boxed.contains(key(x, z));
        }

        int top(int x, int z) {
            Integer f = worked.get(key(x, z));
            return f != null ? f : ground.applyAsInt(x, z);
        }

        Site run(int x0, int z0, int x1, int z1) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    RetainingWallRules.Source s = RetainingWallRules.source(x, z, this, RULES);
                    int fx = x, fz = z;
                    RetainingWallRules.Work w = RetainingWallRules.work(top(x, z), s, RULES, Integer.MIN_VALUE,
                            row -> s != null && top(fx - s.dx(), fz - s.dz()) >= row);
                    work.put(key(x, z), w);
                    int top = top(x, z);
                    if (w.cuts()) top = Math.min(top, w.cutTo());
                    tops.put(key(x, z), top);
                    for (int y = w.wallFrom(); y <= w.wallTo(); y++) {
                        if (y == w.wallTo() && w.cap() != RetainingWallRules.Cap.STONE) continue;
                        walls.add(x + " " + y + " " + z);
                    }
                }
            }
            return this;
        }

        RetainingWallRules.Work at(int x, int z) {
            return work.get(key(x, z));
        }

        boolean wall(int x, int y, int z) {
            return walls.contains(x + " " + y + " " + z);
        }

        /** Whether any 3×3×3 cube of wall blocks stands anywhere. */
        boolean mass() {
            for (String w : walls) {
                String[] p = w.split(" ");
                int x = Integer.parseInt(p[0]), y = Integer.parseInt(p[1]), z = Integer.parseInt(p[2]);
                boolean full = true;
                for (int dx = 0; dx < 3 && full; dx++)
                    for (int dy = 0; dy < 3 && full; dy++)
                        for (int dz = 0; dz < 3 && full; dz++) full = wall(x + dx, y + dy, z + dz);
                if (full) return true;
            }
            return false;
        }
    }

    @Test
    void aStraightCutIsHeldByOneBlockOfWall() {
        // the street is cut three rows into flat ground at 67
        Site site = new Site((x, z) -> FLOOR + 3).work(0, 0, 20, 2, FLOOR).run(0, -6, 20, 8);
        for (int x = 0; x <= 20; x++) {
            for (int z : new int[] {-1, 3}) {
                RetainingWallRules.Work w = site.at(x, z);
                assertTrue(w.walls(), "the face beside the street at " + x + " " + z);
                assertEquals(FLOOR + 1, w.wallFrom());
                assertEquals(FLOOR + 3, w.wallTo());
                assertEquals(RetainingWallRules.Cap.SURFACE, w.cap(), "the wall's top meets the ground behind it");
                assertFalse(w.cuts());
            }
            for (int z : new int[] {-4, -3, -2, 4, 5, 6}) {
                assertFalse(site.at(x, z).walls(), "the ground behind the wall stays: " + x + " " + z);
                assertFalse(site.at(x, z).cuts(), "and is not cut: " + x + " " + z);
            }
        }
        assertFalse(site.mass());
    }

    @Test
    void aWallNeverStandsInsideTheWorkedArea() {
        // a pad's apron (worked) at 66 beside the street at 64: worked over worked is no face for a wall
        Site site = new Site((x, z) -> FLOOR + 3).work(0, 0, 20, 2, FLOOR).work(0, 3, 20, 5, FLOOR + 2).run(0, -2, 20, 8);
        for (int x = 0; x <= 20; x++) {
            for (int z = 0; z <= 5; z++) assertFalse(site.at(x, z).walls(), "worked " + x + " " + z);
            // the natural column beyond the apron holds a row over the apron's floor: no face
            assertFalse(site.at(x, 6).walls());
        }
    }

    @Test
    void aConvexCornerTouchedOnlyDiagonallyGetsNoWall() {
        // a worked square 0..4 cut into a mound at 67: the corner columns diagonal to it get nothing
        Site site = new Site((x, z) -> FLOOR + 3).work(0, 0, 4, 4, FLOOR).run(-3, -3, 7, 7);
        assertFalse(site.at(-1, -1).walls());
        assertFalse(site.at(5, 5).walls());
        assertFalse(site.at(5, -1).walls());
        assertTrue(site.at(-1, 2).walls());
        assertTrue(site.at(2, 5).walls());
        // and a wall never stands two columns out on the level
        assertFalse(site.at(-2, 2).walls());
        assertFalse(site.mass());
    }

    @Test
    void aTallFaceIsTerracedNotWalledSolid() {
        // the hill stands eight rows over the street right beside it
        Site site = new Site((x, z) -> FLOOR + 8).work(0, 0, 20, 2, FLOOR).run(0, 3, 20, 12);
        for (int x = 0; x <= 20; x++) {
            // tier 0 at z 3: rows 65..67, cut there, planted on top
            RetainingWallRules.Work w0 = site.at(x, 3);
            assertEquals(FLOOR + 1, w0.wallFrom());
            assertEquals(FLOOR + 3, w0.wallTo());
            assertEquals(FLOOR + 3, w0.cutTo());
            assertEquals(RetainingWallRules.Cap.SURFACE, w0.cap());
            // the terrace at z 4: natural ground cut to 67, no wall
            RetainingWallRules.Work t = site.at(x, 4);
            assertFalse(t.walls());
            assertEquals(FLOOR + 3, t.cutTo());
            // tier 1 at z 5: rows 68..70, cut there
            RetainingWallRules.Work w1 = site.at(x, 5);
            assertEquals(FLOOR + 4, w1.wallFrom());
            assertEquals(FLOOR + 6, w1.wallTo());
            assertEquals(FLOOR + 6, site.tops.get(Site.key(x, 6)), "the second terrace");
            // tier 2 at z 7: the last two rows, the wall's top meets the hill
            RetainingWallRules.Work w2 = site.at(x, 7);
            assertEquals(FLOOR + 7, w2.wallFrom());
            assertEquals(FLOOR + 8, w2.wallTo());
            assertFalse(w2.cuts());
            assertFalse(site.at(x, 8).walls());
            assertFalse(site.at(x, 8).cuts());
        }
        assertFalse(site.mass(), "terraces, not a block of stone");
    }

    @Test
    void theHighestTierLeavesTheHillAboveIt() {
        Site site = new Site((x, z) -> FLOOR + 14).work(0, 0, 4, 2, FLOOR).run(0, 3, 4, 10);
        RetainingWallRules.Work w2 = site.at(2, 7);
        assertEquals(FLOOR + 7, w2.wallFrom());
        assertEquals(FLOOR + 9, w2.wallTo());
        assertFalse(w2.cuts(), "no fourth tier: the hill stands on above the third wall");
        assertEquals(RetainingWallRules.Cap.STONE, w2.cap());
        assertFalse(site.at(2, 8).cuts());
    }

    @Test
    void aSlopeNeverCutGetsNothing() {
        // the ground rises a row a block south of a street laid on it: no face two rows high anywhere
        Site site = new Site((x, z) -> FLOOR + Math.max(0, z - 2)).work(0, 0, 20, 2, FLOOR).run(0, 3, 20, 12);
        for (int x = 0; x <= 20; x++) for (int z = 3; z <= 12; z++) assertFalse(site.at(x, z).walls() || site.at(x, z).cuts(), x + " " + z);
        // and a hill with no worked column near it at all
        Site bare = new Site((x, z) -> FLOOR + z).run(0, 0, 10, 10);
        assertTrue(bare.walls.isEmpty());
        assertTrue(bare.work.values().stream().noneMatch(RetainingWallRules.Work::cuts));
    }

    @Test
    void aBoxBetweenHidesTheSourceAndARidgeGetsASlab() {
        // a building's box beside the street: the column behind it is not walled from the street
        Site site = new Site((x, z) -> FLOOR + 3).work(0, 0, 20, 2, FLOOR).box(5, 3, 9, 7).run(0, 3, 20, 9);
        assertNull(RetainingWallRules.source(7, 8, site, RULES));
        assertFalse(site.at(7, 8).walls());
        // a one-column ridge three rows high between two streets: walled from the nearer (ties: the lower floor), slab on top
        Site ridge = new Site((x, z) -> z == 3 ? FLOOR + 3 : FLOOR).work(0, 0, 9, 2, FLOOR).work(0, 4, 9, 6, FLOOR + 1).run(0, 3, 9, 3);
        RetainingWallRules.Work w = ridge.at(4, 3);
        assertEquals(FLOOR + 1, w.wallFrom());
        assertEquals(RetainingWallRules.Cap.SLAB, w.cap(), "the ground behind the ridge lies lower");
    }

    @Test
    void aCutFloorKeepsAPadsTooHighColumnTooHigh() {
        RetainingWallRules.Source s = new RetainingWallRules.Source(1, FLOOR, 0, -1);
        RetainingWallRules.Work free = RetainingWallRules.work(FLOOR + 8, s, RULES, Integer.MIN_VALUE, row -> true);
        assertTrue(free.cuts());
        RetainingWallRules.Work kept = RetainingWallRules.work(FLOOR + 8, s, RULES, FLOOR + 4, row -> true);
        assertFalse(kept.cuts(), "a cut to 67 would bring the column under its pad's limit of 68");
        assertEquals(FLOOR + 3, kept.wallTo());
        assertEquals(RetainingWallRules.Cap.STONE, kept.cap());
    }
}
