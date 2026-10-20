package com.richardsenger.piratesnships.combat.cannon;

import com.richardsenger.piratesnships.hazards.waves.SeaState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The pure rules of the gun on wheels (CAN4a): run-out, lashing, the roll's direction and cells, the storm's edge. */
class CannonCarriageTest {

    private static final double EPS = 1e-9;

    @Test
    void theGunRunsOutLinearlyAndFiresOnlyWhenRunOut() {
        assertEquals(0.0, CannonCarriage.runOut(false, 0, 80), EPS, "just fired: run in");
        assertEquals(0.5, CannonCarriage.runOut(false, 40, 80), EPS);
        assertEquals(1.0, CannonCarriage.runOut(false, 80, 80), EPS);
        assertEquals(1.0, CannonCarriage.runOut(false, 5000, 80), EPS, "long past");
        assertEquals(0.0, CannonCarriage.runOut(false, -3, 80), EPS, "never before the shot");
        assertEquals(1.0, CannonCarriage.runOut(false, 0, 0), EPS, "no run-out time: ready at once");
        assertEquals(0.0, CannonCarriage.runOut(true, 5000, 80), EPS, "a shut port holds it run in");
        assertFalse(CannonCarriage.ready(CannonCarriage.runOut(false, 79, 80)));
        assertTrue(CannonCarriage.ready(CannonCarriage.runOut(false, 80, 80)));
        assertFalse(CannonCarriage.ready(CannonCarriage.runOut(true, 5000, 80)));
    }

    @Test
    void ticksLeftAndTheCrewsShorterRunOut() {
        assertEquals(50, CannonCarriage.ticksLeft(false, 30, 80));
        assertEquals(0, CannonCarriage.ticksLeft(false, 90, 80));
        assertEquals(30, CannonCarriage.ticksLeft(true, 5000, 30), "behind a shut port the whole run-out is left");
        assertEquals(0, CannonCarriage.ticksLeft(false, Long.MAX_VALUE / 2, 80));
        assertEquals(30, CannonCarriage.runOutTicks(true, 80, 30), "a gunner runs it out faster");
        assertEquals(80, CannonCarriage.runOutTicks(false, 80, 30));
    }

    @Test
    void theCarriageIsDrawnBackByTheRunOutLeft() {
        assertEquals(0.6, CannonCarriage.drawnRecoil(0.0, 0.6), EPS);
        assertEquals(0.3, CannonCarriage.drawnRecoil(0.5, 0.6), EPS);
        assertEquals(0.0, CannonCarriage.drawnRecoil(1.0, 0.6), EPS);
        assertEquals(0.6, CannonCarriage.drawnRecoil(-1.0, 0.6), EPS, "clamped");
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
