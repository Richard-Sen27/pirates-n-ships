package com.richardsenger.piratesnships.combat.cannon;

import com.richardsenger.piratesnships.hazards.waves.SeaState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The pure rules of the gun on wheels (CAN4a: lashing, the roll's direction and cells, the storm's edge; CAN5: run-out and handling). */
class CannonCarriageTest {

    private static final double EPS = 1e-9;

    // ---- CAN5: recoil, run-out and handling ------------------------------------------------------------------------

    private static final double TOL = 0.15;

    @Test
    void theGunIsRunOutOnlyNearItsHome() {
        assertTrue(CannonCarriage.runOut(0, 0, TOL));
        assertTrue(CannonCarriage.runOut(-0.15, 0, TOL), "at the tolerance");
        assertFalse(CannonCarriage.runOut(-0.16, 0, TOL));
        assertFalse(CannonCarriage.runOut(0.1, 0.12, TOL), "both together count");
        assertFalse(CannonCarriage.runOut(-0.6, 0, TOL), "recoiled");
    }

    @Test
    void aShotThrowsTheCarriageBackWhereItHasRoom() {
        assertEquals(-0.6, CannonCarriage.recoiled(0, 0.6, true), EPS);
        assertEquals(0.0, CannonCarriage.recoiled(0, 0.6, false), EPS, "a block behind: no room, it stands");
        assertEquals(-CannonCarriage.MAX_RECOIL, CannonCarriage.recoiled(0, 1.5, true), EPS, "never out of its cell");
        assertEquals(-0.7, CannonCarriage.recoiled(-0.1, 0.6, true), EPS, "from where it stood");
        assertEquals(-0.6, CannonCarriage.drawnAlong(0.0, true, 0.6), EPS, "behind a shut lid it is drawn run in");
        assertEquals(-0.8, CannonCarriage.drawnAlong(-0.8, true, 0.6), EPS);
        assertEquals(-0.2, CannonCarriage.drawnAlong(-0.2, false, 0.6), EPS);
    }

    @Test
    void moreHandsMoveTheGunFasterUpToTheMost() {
        assertEquals(0.4, CannonCarriage.handlingSpeed(0.4, 0.5, 1, 4), EPS);
        assertEquals(0.6, CannonCarriage.handlingSpeed(0.4, 0.5, 2, 4), EPS);
        assertEquals(1.0, CannonCarriage.handlingSpeed(0.4, 0.5, 4, 4), EPS);
        assertEquals(1.0, CannonCarriage.handlingSpeed(0.4, 0.5, 9, 4), EPS, "only max_hands count");
        assertEquals(0.4, CannonCarriage.handlingSpeed(0.4, 0.5, 0, 4), EPS, "at least one");
        double[] fwd = CannonCarriage.push(1, 0, 0.4);
        assertEquals(0.02, fwd[0], EPS, "0.4 blocks a second is 0.02 a tick");
        assertEquals(0.0, fwd[1], EPS);
        double[] side = CannonCarriage.push(0, -1, 0.4);
        assertEquals(-0.01, side[1], EPS, "sideways at half the speed");
        double[] both = CannonCarriage.push(2, 2, 0.4);
        assertEquals(0.02 / Math.sqrt(2), both[0], 1e-12, "summed input is at most 1 long");
    }

    @Test
    void aHandMovesTheGunWithinItsCellAndCommitsPastTheEdge() {
        CannonCarriage.Move m = CannonCarriage.move(0, 0, 0.02, 0, CannonCarriage.Room.ALL, false, TOL);
        assertEquals(0.02, m.along(), EPS);
        assertEquals(0, m.commitAlong());
        m = CannonCarriage.move(0.49, 0, 0.02, 0, CannonCarriage.Room.ALL, false, TOL);
        assertEquals(1, m.commitAlong(), "past half a block into a free cell: commits");
        assertEquals(-0.49, m.along(), 1e-9, "counted from the new cell");
        m = CannonCarriage.move(-0.49, 0, -0.02, 0, CannonCarriage.Room.ALL, false, TOL);
        assertEquals(-1, m.commitAlong());
        m = CannonCarriage.move(0, 0.495, 0, 0.01, CannonCarriage.Room.ALL, false, TOL);
        assertEquals(1, m.commitSide(), "sideways too");
        assertEquals(-0.495, m.side(), 1e-9);
        m = CannonCarriage.move(-0.6, 0, -0.02, 0, CannonCarriage.Room.ALL, false, TOL);
        assertEquals(-1, m.commitAlong(), "a recoiled gun pulled further back commits behind");
        m = CannonCarriage.move(0.49, 0.495, 0.02, 0.01, CannonCarriage.Room.ALL, false, TOL);
        assertEquals(1, m.commitAlong());
        assertEquals(0, m.commitSide(), "one cell a tick");
        assertTrue(m.side() <= CannonCarriage.CELL_EDGE);
    }

    @Test
    void aBlockedCellStopsTheGunTouchingIt() {
        CannonCarriage.Room wallBehind = new CannonCarriage.Room(true, false, true, true);
        CannonCarriage.Move m = CannonCarriage.move(0, 0, -0.02, 0, wallBehind, false, TOL);
        assertEquals(0.0, m.along(), EPS, "no room behind: it stays");
        assertEquals(0, m.commitAlong());
        m = CannonCarriage.move(-0.3, 0, -0.02, 0, wallBehind, false, TOL);
        assertEquals(-0.3, m.along(), EPS, "already back: it stays there, never jumps");
        CannonCarriage.Room edgeRight = new CannonCarriage.Room(true, true, true, false);
        m = CannonCarriage.move(0, 0, 0, 0.01, edgeRight, false, TOL);
        assertEquals(0.0, m.side(), EPS, "the deck edge or a railing to the right: it stops");
        m = CannonCarriage.move(0, 0, 0, -0.01, edgeRight, false, TOL);
        assertEquals(-0.01, m.side(), EPS, "the other way is free");
    }

    @Test
    void pushedHomeAgainstItsPortTheGunArrives() {
        CannonCarriage.Room port = new CannonCarriage.Room(false, true, true, true);
        CannonCarriage.Move m = CannonCarriage.move(-0.6, 0, 0.02, 0, port, false, TOL);
        assertFalse(m.arrived());
        assertEquals(-0.58, m.along(), 1e-9);
        m = CannonCarriage.move(-0.16, 0, 0.02, 0, port, false, TOL);
        assertTrue(m.arrived(), "within the tolerance and pushed against it");
        assertEquals(0.0, m.along(), EPS, "snapped home");
        m = CannonCarriage.move(-0.1, 0.3, 0.02, 0, port, false, TOL);
        assertFalse(m.arrived(), "still off to the side");
        m = CannonCarriage.move(-0.1, 0, -0.02, 0, port, false, TOL);
        assertFalse(m.arrived(), "pulled back, not pushed home");
        m = CannonCarriage.move(-0.1, 0, 0.02, 0, CannonCarriage.Room.ALL, false, TOL);
        assertFalse(m.arrived(), "nothing ahead: it rolls on");
    }

    @Test
    void aGunOnItsRopeRunsOnlyForwardToItsRopesCell() {
        CannonCarriage.Move m = CannonCarriage.move(-0.6, 0, -0.02, 0.01, CannonCarriage.Room.ALL, true, TOL);
        assertEquals(-0.6, m.along(), EPS, "the rope holds it back and sideways");
        assertEquals(0.0, m.side(), EPS);
        m = CannonCarriage.move(-0.6, 0, 0.02, 0, CannonCarriage.Room.ALL, true, TOL);
        assertEquals(-0.58, m.along(), 1e-9);
        assertEquals(0, m.commitAlong());
        m = CannonCarriage.move(-0.14, 0, 0.02, 0, CannonCarriage.Room.ALL, true, TOL);
        assertTrue(m.arrived(), "home at its rope's cell");
        assertEquals(0.0, m.along(), EPS);
    }

    @Test
    void theCrewPushesTheGunHomeStepByStep() {
        double[] n = CannonCarriage.crewStep(-0.6, 0, 0.02);
        assertEquals(-0.58, n[0], 1e-9);
        n = CannonCarriage.crewStep(-0.01, 0, 0.02);
        assertEquals(0.0, n[0], EPS);
        n = CannonCarriage.crewStep(-0.3, 0.4, 0.1);
        assertEquals(-0.24, n[0], 1e-9, "straight toward home");
        assertEquals(0.32, n[1], 1e-9);
    }

    @Test
    void aHandGripsTheSidesOfTheFrontAndTheTrailsEnd() {
        assertTrue(CannonCarriage.grips(true, Direction.EAST, Direction.NORTH), "the front's side");
        assertTrue(CannonCarriage.grips(true, Direction.EAST, Direction.SOUTH));
        assertFalse(CannonCarriage.grips(true, Direction.EAST, Direction.UP), "the front's top fires");
        assertFalse(CannonCarriage.grips(true, Direction.EAST, Direction.EAST), "the muzzle end fires");
        assertTrue(CannonCarriage.grips(false, Direction.EAST, Direction.WEST), "the trail's end");
        assertFalse(CannonCarriage.grips(false, Direction.EAST, Direction.NORTH), "the rear's sides train");
        assertFalse(CannonCarriage.grips(false, Direction.EAST, Direction.UP), "the rear's top trains");
    }

    @Test
    void aGunIsMadeFastOnlyLashedAndHome() {
        assertTrue(CannonCarriage.madeFast(false, true, false, true), "against its port, run out");
        assertFalse(CannonCarriage.madeFast(false, true, false, false), "recoiled: may be moved");
        assertFalse(CannonCarriage.madeFast(false, true, true, true), "the breeching cast off");
        assertTrue(CannonCarriage.madeFast(true, false, true, true), "a rope holds whatever the breeching does");
        assertFalse(CannonCarriage.madeFast(false, false, false, true), "loose");
    }

    @Test
    void theHoldReachesToTheCarriage() {
        // gun facing east with the master at (10, 64, 10), rear at (9, 64, 10)
        assertEquals(0.0, CannonCarriage.distanceToCells(9.5, 64.5, 10.5, 10, 64, 10, 9, 64, 10), EPS, "inside");
        assertEquals(1.0, CannonCarriage.distanceToCells(8.0, 64.5, 10.5, 10, 64, 10, 9, 64, 10), EPS, "behind the trail");
        assertEquals(1.5, CannonCarriage.distanceToCells(10.5, 64.0, 12.5, 10, 64, 10, 9, 64, 10), EPS, "beside");
    }

    @Test
    void aRopeOrTheBreechingAheadLashesTheGun() {
        assertFalse(CannonCarriage.lashed(false, false), "neither: loose");
        assertTrue(CannonCarriage.lashed(true, false), "a rope");
        assertTrue(CannonCarriage.lashed(false, true), "the breeching to the bulwark, port or railing ahead");
        assertTrue(CannonCarriage.lashed(true, true));
    }

    /** World up seen in a plot tilted by {@code degrees} about the z axis, the +x end down for positive degrees. */
    private static Vec3 upTiltedAboutZ(double degrees) {
        double a = Math.toRadians(degrees);
        return new Vec3(-Math.sin(a), Math.cos(a), 0);
    }

    @Test
    void theSlopeAlongTheBarrelIsPositiveWhenTheMuzzleEndIsLow() {
        assertEquals(0.0, CannonCarriage.slopeDegrees(new Vec3(0, 1, 0), Direction.EAST), EPS, "level");
        assertEquals(10.0, CannonCarriage.slopeDegrees(upTiltedAboutZ(10), Direction.EAST), 1e-6, "east end down, gun east");
        assertEquals(-10.0, CannonCarriage.slopeDegrees(upTiltedAboutZ(10), Direction.WEST), 1e-6, "same deck, gun west");
        assertEquals(0.0, CannonCarriage.slopeDegrees(upTiltedAboutZ(10), Direction.NORTH), 1e-6, "across the tilt");
        // a heel to the north: the north (-z) end is down, so world up leans toward +z in the plot
        Vec3 northDown = new Vec3(0, Math.cos(Math.toRadians(8)), Math.sin(Math.toRadians(8)));
        assertEquals(8.0, CannonCarriage.slopeDegrees(northDown, Direction.NORTH), 1e-6);
        assertEquals(-8.0, CannonCarriage.slopeDegrees(northDown, Direction.SOUTH), 1e-6);
    }

    @Test
    void aLooseGunRollsDownhillOrBackAfterAShot() {
        assertEquals(0, CannonCarriage.rollDirection(5.9, 6.0, false), "flatter than the loose angle");
        assertEquals(1, CannonCarriage.rollDirection(6.1, 6.0, false), "muzzle end low: forward");
        assertEquals(-1, CannonCarriage.rollDirection(-6.1, 6.0, false), "rear low: backward");
        assertEquals(-1, CannonCarriage.rollDirection(0.0, 6.0, true), "recoiling: backward on a flat deck");
        assertEquals(-1, CannonCarriage.rollDirection(20.0, 6.0, true), "recoiling beats the slope");
        assertTrue(CannonCarriage.recoiling(110, 100, 20));
        assertTrue(CannonCarriage.recoiling(120, 100, 20));
        assertFalse(CannonCarriage.recoiling(121, 100, 20));
        assertFalse(CannonCarriage.recoiling(100, CannonBlockEntity.NEVER, 20), "never fired");
    }

    @Test
    void theRollEntersTheCellAheadOrBehindAndMovesBothHalves() {
        BlockPos master = new BlockPos(10, 64, 10);
        // facing east: the rear is at x 9
        assertEquals(new BlockPos(11, 64, 10), CannonCarriage.entered(master, Direction.EAST, 1), "forward: ahead of the muzzle end");
        assertEquals(new BlockPos(8, 64, 10), CannonCarriage.entered(master, Direction.EAST, -1), "backward: behind the rear");
        assertEquals(new BlockPos(11, 64, 10), CannonCarriage.movedMaster(master, Direction.EAST, 1));
        assertEquals(new BlockPos(9, 64, 10), CannonCarriage.movedMaster(master, Direction.EAST, -1));
        // facing north: the rear is at z 11
        assertEquals(new BlockPos(10, 64, 9), CannonCarriage.entered(master, Direction.NORTH, 1));
        assertEquals(new BlockPos(10, 64, 12), CannonCarriage.entered(master, Direction.NORTH, -1));
        assertEquals(new Vec3(-1, 0, 0), CannonCarriage.rollVector(Direction.EAST, -1));
        assertEquals(new Vec3(0, 0, -1), CannonCarriage.rollVector(Direction.NORTH, 1));
    }

    @Test
    void theCrewShutsThePortsOnceWhenAStormSetsIn() {
        assertTrue(GunPorts.stormSetsIn(SeaState.ROUGH, SeaState.STORM));
        assertTrue(GunPorts.stormSetsIn(null, SeaState.STORM), "the first tick seen in a storm");
        assertFalse(GunPorts.stormSetsIn(SeaState.STORM, SeaState.STORM), "never again while it lasts");
        assertFalse(GunPorts.stormSetsIn(SeaState.STORM, SeaState.ROUGH));
        assertFalse(GunPorts.stormSetsIn(SeaState.CALM, SeaState.ROUGH));
    }
}
