package com.richardsenger.piratesnships.combat.cannon;

import com.richardsenger.piratesnships.ship.decor.railing.BulwarkRules;
import com.richardsenger.piratesnships.ship.decor.railing.PortHeight;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CAN4b: the barrel and shot lines of a carriage gun on synthetic hull sides: the lintel over a one-high gun port stops
 * a raised shot, a two-high port lets every default elevation through, the bulwark beside the port limits the traverse
 * to 15 degrees, a mast beside the muzzle stops it sooner, and a gun already blocked is never trapped.
 */
class GunClearanceTest {

    /** The default elevations: 9 steps from -20 to 20 degrees. */
    static final double[] ELEVATIONS = {-20, -15, -10, -5, 0, 5, 10, 15, 20};
    /** railing_collision_blocks at its default, in pixels. */
    static final double COLLISION_TOP = 24;
    static final BlockPos MASTER = new BlockPos(0, 0, 0);

    /** A hull side built from cells: pos -> block-local boxes. */
    static final class Hull implements GunClearance.Cells {
        final Map<BlockPos, List<AABB>> cells = new HashMap<>();

        Hull put(BlockPos pos, List<double[]> pixelBoxes) {
            List<AABB> boxes = new ArrayList<>();
            for (double[] b : pixelBoxes) boxes.add(new AABB(b[0] / 16, b[1] / 16, b[2] / 16, b[3] / 16, b[4] / 16, b[5] / 16));
            cells.put(pos, boxes);
            return this;
        }

        Hull full(BlockPos pos) {
            return put(pos, List.<double[]>of(new double[]{0, 0, 0, 16, 16, 16}));
        }

        @Override
        public List<AABB> boxes(BlockPos pos) {
            return cells.getOrDefault(pos, List.of());
        }
    }

    /** A gun facing east with a gun port ahead in the hull side at x 1 and bulwarks beside it. */
    static Hull side(boolean twoHigh) {
        Hull h = new Hull();
        h.put(new BlockPos(1, 0, 0), BulwarkRules.portBoxes(Direction.EAST, true, true, COLLISION_TOP,
                twoHigh ? PortHeight.LOWER : PortHeight.SINGLE));
        if (twoHigh) {
            h.put(new BlockPos(1, 1, 0), BulwarkRules.portBoxes(Direction.EAST, true, true, COLLISION_TOP, PortHeight.UPPER));
        } else {
            h.full(new BlockPos(1, 1, 0)); // the hull side's plank over the port: the lintel
        }
        for (int z : new int[]{-1, 1}) {
            h.full(new BlockPos(1, 1, z));
            h.put(new BlockPos(1, 0, z), BulwarkRules.boxes(EnumSet.of(Direction.EAST), EnumSet.noneOf(Direction.class),
                    COLLISION_TOP, COLLISION_TOP, false));
        }
        return h;
    }

    static boolean shot(Hull h, double e, double t) {
        return GunClearance.shotClear(MASTER, Direction.EAST, e, t, 3, h);
    }

    static boolean barrel(Hull h, double e, double t) {
        return GunClearance.barrelClear(MASTER, Direction.EAST, e, t, h, true);
    }

    @Test
    void aOneHighPortUnderAPlankStopsTheRaisedShots() {
        Hull h = side(false);
        assertTrue(shot(h, 0, 0) && shot(h, -20, 0), "a level or lowered shot leaves through the port");
        assertFalse(shot(h, 20, 0), "the lintel lets a 20 degree shot through");
    }

    @Test
    void aTwoHighPortLetsEveryElevationThrough() {
        Hull h = side(true);
        for (double e : ELEVATIONS) {
            assertTrue(shot(h, e, 0), "the shot at " + e + " degrees hits the hull");
            assertTrue(barrel(h, e, 0), "the barrel at " + e + " degrees runs into the hull");
        }
    }

    @Test
    void theBulwarkBesideThePortLimitsTheTraverseToFifteenDegrees() {
        Hull h = side(true);
        for (double t : new double[]{-15, -10, -5, 5, 10, 15}) {
            for (double e : ELEVATIONS) {
                assertTrue(barrel(h, e, t) && shot(h, e, t), "trained " + t + " at " + e + " degrees is blocked");
            }
        }
        assertFalse(barrel(h, 0, 20), "the barrel swings into the bulwark at 20 degrees right");
        assertFalse(barrel(h, 0, -20), "the barrel swings into the bulwark at 20 degrees left");
    }

    @Test
    void aMastBesideTheMuzzleStopsTheTraverse() {
        Hull h = new Hull().full(new BlockPos(1, 0, 1)); // nothing ahead, a mast ahead and to the right
        assertTrue(barrel(h, 0, 15), "15 degrees right hits the mast");
        assertFalse(barrel(h, 0, 20), "the barrel swings into the mast");
        assertTrue(barrel(h, 0, -30), "the mast is on the right only");
    }

    @Test
    void theLinesFollowVanillasClip() {
        Hull h = new Hull().full(new BlockPos(2, 0, 0));
        Vec3 hit = GunClearance.firstHit(new Vec3(0.5, 0.5, 0.5), new Vec3(4, 0.5, 0.5), h, p -> false);
        assertNotNull(hit);
        assertTrue(Math.abs(hit.x - 2.0) < 1e-6, "hit at " + hit);
        assertNull(GunClearance.firstHit(new Vec3(0.5, 0.5, 0.5), new Vec3(4, 0.5, 0.5), h, p -> p.getX() == 2), "skipped cell hit");
        // a line that starts inside a box is struck at once
        Vec3 inside = GunClearance.firstHit(new Vec3(2.5, 0.5, 0.5), new Vec3(4, 0.5, 0.5), h, p -> false);
        assertNotNull(inside);
        assertTrue(inside.x < 2.51, "the start inside a box is the hit: " + inside);
    }

    @Test
    void aBlockedGunIsNeverTrapped() {
        assertTrue(GunClearance.mayMove(true, true, true, true));
        assertFalse(GunClearance.mayMove(true, true, false, true), "clear barrel into a block");
        assertFalse(GunClearance.mayMove(true, true, true, false), "clear shot into the hull");
        assertTrue(GunClearance.mayMove(true, false, true, false), "a gun whose shot is blocked anyway may move");
        assertTrue(GunClearance.mayMove(false, false, false, false), "a gun behind a plain bulwark may move");
    }
}
