package com.richardsenger.piratesnships.hazards.waves.client.surface;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntBinaryOperator;
import org.junit.jupiter.api.Test;

/** WAV8: the mesh over an obstacle column and the run-up ring at a beach. */
class SurfaceMesherShoreTest {

    static final double BASE = SurfaceMesherTest.BASE;
    static final double RISE = 0.11;

    /** Synthetic world with run-up columns: depth (negative: an obstacle) and run-up distance per column. */
    record Shore(IntBinaryOperator depthAt, IntBinaryOperator runAt) implements SurfaceMesher.Cells {
        @Override
        public int depth(int x, int z) {
            return depthAt.applyAsInt(x, z);
        }

        @Override
        public boolean anySea(int x, int z, int size) {
            for (int dz = 0; dz < size; dz++) {
                for (int dx = 0; dx < size; dx++) {
                    if (depth(x + dx, z + dz) != 0) {
                        return true;
                    }
                }
            }
            return false;
        }

        @Override
        public int color(int x, int z) {
            return 0x3F76E4;
        }

        @Override
        public int light(int x, int z) {
            return 0xF000F0;
        }

        @Override
        public int runupDistance(int x, int z) {
            return runAt.applyAsInt(x, z);
        }

        @Override
        public float groundRise(int x, int z) {
            return runAt.applyAsInt(x, z) > 0 ? (float) RISE : Float.NaN;
        }
    }

    record Q(double minX, double maxX, double minZ, double maxZ, int alpha, double y0) {
    }

    /** Collects quads with their opacity. */
    static final class Sink implements SurfaceMesher.Sink {
        final List<Q> quads = new ArrayList<>();
        private final double[] xs = new double[4], zs = new double[4];
        private int n, alpha;
        private double y0;

        @Override
        public void vertex(double x, double y, double z, int rgb, float u, float v, int light, boolean up) {
            vertex(x, y, z, rgb, 255, u, v, light, up);
        }

        @Override
        public void vertex(double x, double y, double z, int rgb, int alpha, float u, float v, int light, boolean up) {
            if (n == 0) {
                this.alpha = alpha;
                this.y0 = y;
            }
            xs[n] = x;
            zs[n] = z;
            if (++n == 4) {
                quads.add(new Q(Math.min(Math.min(xs[0], xs[1]), Math.min(xs[2], xs[3])), Math.max(Math.max(xs[0], xs[1]), Math.max(xs[2], xs[3])),
                        Math.min(Math.min(zs[0], zs[1]), Math.min(zs[2], zs[3])), Math.max(Math.max(zs[0], zs[1]), Math.max(zs[2], zs[3])),
                        this.alpha, y0));
                n = 0;
            }
        }
    }

    @Test
    void theSurfaceRunsOverAPostInsteadOfPinningIt() {
        SurfaceLod.Layout l = SurfaceLod.layout(0.5, 0.5, 16, 64, 16, 64);
        SurfaceWaves w = new SurfaceWaves().prepare(SurfaceMesherTest.STORM, 4321.5);
        SurfaceMesher m = new SurfaceMesher();
        Sink out = new Sink();
        m.build(l, new Shore((x, z) -> x == 3 && z == 3 ? -12 : 12, (x, z) -> 0), w, SurfaceMesherTest.params(false),
                SurfaceMesher.Visibility.ALL, out);
        for (int z = 3; z <= 4; z++) {
            for (int x = 3; x <= 4; x++) {
                assertEquals(BASE + w.height(x, z), m.nearCornerHeight(x, z), 1e-9, "corner " + x + "," + z + " moves with the sea");
            }
        }
        long over = out.quads.stream().filter(q -> q.minX() == 3 && q.maxX() == 4 && q.minZ() == 3 && q.maxZ() == 4).count();
        assertEquals(1, over, "the post's column carries the surface (the block hides it inside)");

        // the old rule, a post as land, pinned its four corners: the pile in the trough and the hole in the crest
        SurfaceMesher old = new SurfaceMesher();
        old.build(l, new Shore((x, z) -> x == 3 && z == 3 ? 0 : 12, (x, z) -> 0), w, SurfaceMesherTest.params(false),
                SurfaceMesher.Visibility.ALL, new Sink());
        assertEquals(BASE, old.nearCornerHeight(3, 3), 0.0);
    }

    /** Sea (12 deep) for x &lt; 0, three run-up rows of sand at x = 0..2, land beyond. */
    static Shore beach() {
        return new Shore((x, z) -> x < 0 ? 12 : 0, (x, z) -> x >= 0 && x <= 2 ? x + 1 : 0);
    }

    static SurfaceMesher.Params runup(double time) {
        return new SurfaceMesher.Params(BASE, 4, false, 0, 0, new ShoreRules.Runup(3, 0.5, 1.5, 60, time, 0.0));
    }

    @Test
    void crestsWashUpTheSandAndLeaveItWet() {
        SurfaceLod.Layout l = SurfaceLod.layout(0.5, 0.5, 16, 64, 16, 64);
        SurfaceMesher m = new SurfaceMesher();
        int washed = 0, wet = 0;
        boolean checked = false;
        for (double t = 1000; t < 1600; t += 2) {
            SurfaceWaves w = new SurfaceWaves().prepare(SurfaceMesherTest.STORM, t);
            Sink out = new Sink();
            m.build(l, beach(), w, runup(t), SurfaceMesher.Visibility.ALL, out);
            washed += m.lastRunupCells();
            wet += m.lastWetCells();
            for (int z = -10; z <= 10; z++) {
                double share0 = ShoreRules.runupShare(0, 3, (float) RISE), share1 = ShoreRules.runupShare(1, 3, (float) RISE);
                double share3 = ShoreRules.runupShare(3, 3, (float) RISE);
                assertEquals(BASE + 0.5 * share0 * Math.max(0.0, w.height(0, z)), m.nearCornerHeight(0, z), 1e-9, "the waterline");
                assertEquals(BASE + 0.5 * share1 * Math.max(0.0, w.height(1, z)), m.nearCornerHeight(1, z), 1e-9);
                assertEquals(BASE + 0.5 * share3 * Math.max(0.0, w.height(3, z)), m.nearCornerHeight(3, z), 1e-9);
                assertEquals(BASE, m.nearCornerHeight(4, z), 0.0, "beyond the run-up the land vertex lies still");
            }
            for (Q q : out.quads) {
                if (q.alpha() < 255) { // wet sand: on the run-up rows only, just above the ground
                    assertTrue(q.minX() >= 0 && q.maxX() <= 3, "wet quad at " + q);
                    assertEquals(BASE + (float) RISE + SurfaceMesher.WET_LIFT, q.y0(), 1e-6);
                }
            }
            checked = true;
        }
        assertTrue(checked);
        assertTrue(washed > 0, "a storm's crests wash over the sand");
        assertTrue(wet > 0, "and leave it wet when they drain back");
    }

    @Test
    void withoutRunupTheBeachIsAsBefore() {
        SurfaceLod.Layout l = SurfaceLod.layout(0.5, 0.5, 16, 64, 16, 64);
        SurfaceWaves w = new SurfaceWaves().prepare(SurfaceMesherTest.STORM, 1234.0);
        SurfaceMesher m = new SurfaceMesher();
        Sink out = new Sink();
        m.build(l, beach(), w, SurfaceMesherTest.params(false), SurfaceMesher.Visibility.ALL, out);
        assertEquals(0, m.lastRunupCells());
        assertEquals(0, m.lastWetCells());
        for (int z = -10; z <= 10; z++) {
            assertEquals(BASE, m.nearCornerHeight(0, z), 0.0);
        }
        assertTrue(out.quads.stream().noneMatch(q -> q.minX() >= 0 && q.maxX() - q.minX() == 1 && Math.abs(q.minZ()) < 12),
                "no 1-block cell over the sand");
    }
}
