package com.richardsenger.piratesnships.combat.cannon;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** CAN4b: the traverse steps, the side of a hit, the push within the clamp, and the turn of the barrel's direction. */
class CannonTraverseTest {

    private static final double EPS = 1e-9;

    @Test
    void fiveDegreeStepsWithinThirtyAreSixEachWay() {
        assertEquals(6, CannonTraverse.maxStep(5, 30));
        assertEquals(0, CannonTraverse.maxStep(5, 0));
        assertEquals(2, CannonTraverse.maxStep(15, 30));
        assertEquals(6, CannonTraverse.clamp(9, 6));
        assertEquals(-6, CannonTraverse.clamp(-9, 6));
        assertEquals(-25.0, CannonTraverse.degrees(-5, 5), EPS);
    }

    @Test
    void theHitsSideOfTheAxisIsTheWayTheGunTrains() {
        // facing north: the gunner's right is east (+x)
        assertEquals(1, CannonTraverse.side(Direction.NORTH, 0.3, 0.1));
        assertEquals(-1, CannonTraverse.side(Direction.NORTH, -0.3, 0.1));
        // facing east: the right is south (+z)
        assertEquals(1, CannonTraverse.side(Direction.EAST, 0.2, 0.3));
        assertEquals(-1, CannonTraverse.side(Direction.EAST, 0.2, -0.3));
        assertEquals(1, CannonTraverse.side(Direction.WEST, 0.0, -0.2));
    }

    @Test
    void aPushStopsBeforeTheFirstRefusedStepOrTheEnd() {
        assertEquals(3, CannonTraverse.push(0, 1, 3, 6, s -> true));
        assertEquals(6, CannonTraverse.push(5, 1, 3, 6, s -> true));
        assertEquals(-2, CannonTraverse.push(0, -1, 3, 6, s -> s > -3));
        assertEquals(2, CannonTraverse.push(2, 1, 1, 6, s -> s < 3), "refused at once: stays");
        assertEquals(1, CannonTraverse.stepToward(0, 4));
        assertEquals(-1, CannonTraverse.stepToward(0, -4));
        assertEquals(4, CannonTraverse.stepToward(4, 4));
    }

    @Test
    void theNearestStepToABearingIsClamped() {
        assertEquals(2, CannonTraverse.nearestStep(11, 5, 6));
        assertEquals(-3, CannonTraverse.nearestStep(-13, 5, 6));
        assertEquals(6, CannonTraverse.nearestStep(80, 5, 6));
        assertEquals(0, CannonTraverse.nearestStep(2, 5, 6));
    }

    @Test
    void positiveTurnsAreClockwiseFromAbove() {
        Vec3 north = new Vec3(0, 0, -1);
        Vec3 east = CannonTraverse.turn(north, 90);
        assertEquals(1, east.x, EPS);
        assertEquals(0, east.z, EPS);
        assertEquals(90, CannonTraverse.signedDegrees(0, -1, 1, 0), EPS);
        assertEquals(-90, CannonTraverse.signedDegrees(0, -1, -1, 0), EPS);
        assertEquals(15, CannonTraverse.signedDegrees(1, 0, Math.cos(Math.toRadians(15)), Math.sin(Math.toRadians(15))), 1e-6);
        // the barrel keeps its elevation when trained
        Vec3 d = CannonRules.muzzleDirection(1, 0, 20, 30);
        assertEquals(Math.sin(Math.toRadians(20)), d.y, EPS);
        assertEquals(1.0, d.length(), EPS);
        assertEquals(30, CannonTraverse.signedDegrees(1, 0, d.x, d.z), 1e-6);
    }
}
