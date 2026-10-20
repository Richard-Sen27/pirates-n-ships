package com.richardsenger.piratesnships.mob.watch;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/** Where a standing watchman steps for someone in front of him (MOB7b). */
class StepAsideTest {

    private static final BlockPos AT = new BlockPos(0, 1, 0);
    private static final Predicate<BlockPos> ANYWHERE = c -> true;
    private static final Predicate<BlockPos> NO_WAY = c -> false;

    @Test
    void inFrontIsTheHalfHeFaces() {
        // yaw 0 faces south (+z)
        assertTrue(StepAside.inFront(0.5, 0.5, 0f, 0.5, 1.5));
        assertFalse(StepAside.inFront(0.5, 0.5, 0f, 0.5, -0.5));
        assertTrue(StepAside.inFront(0.5, 0.5, 90f, -0.5, 0.5), "yaw 90 faces west");
        assertFalse(StepAside.inFront(0.5, 0.5, 90f, 1.5, 0.5));
    }

    @Test
    void heStepsOffTheWayAwayFromThePasser() {
        // facing south, someone coming up from the south-east; the street runs north-south on x 0..2
        Predicate<BlockPos> way = c -> c.getX() >= 0 && c.getX() <= 2;
        Optional<BlockPos> to = StepAside.choose(AT, Direction.SOUTH, 1.5, 1.5, ANYWHERE, way);
        assertEquals(Optional.of(new BlockPos(-1, 1, 0)), to, "west, off the street, the nearest");
    }

    @Test
    void ofEquallyNearCellsTheOneFartherFromThePasser() {
        Optional<BlockPos> to = StepAside.choose(AT, Direction.SOUTH, 1.0, 1.5, ANYWHERE, NO_WAY);
        assertTrue(to.isPresent());
        assertEquals(1.0, Math.sqrt(AT.distSqr(to.get())), 1e-9, "one block");
        assertEquals(new BlockPos(-1, 1, 0), to.get(), "away from the passer on his east");
    }

    @Test
    void neverIntoACellHeCannotStandIn() {
        Set<BlockPos> open = Set.of(new BlockPos(0, 1, -1));
        Optional<BlockPos> to = StepAside.choose(AT, Direction.SOUTH, 0.5, 1.5, open::contains, c -> true);
        assertEquals(Optional.of(new BlockPos(0, 1, -1)), to, "everything is way: backwards along his facing");
        assertTrue(StepAside.choose(AT, Direction.SOUTH, 0.5, 1.5, c -> false, NO_WAY).isEmpty(), "nowhere to go: he stays");
    }

    @Test
    void aCellNearerThePasserIsNoWayOut() {
        // only the cell towards the passer is standable and off the way; then backwards (blocked) and the sides (blocked)
        Set<BlockPos> open = Set.of(new BlockPos(0, 1, 1));
        assertTrue(StepAside.choose(AT, Direction.SOUTH, 0.5, 2.5, open::contains, NO_WAY).isEmpty());
    }
}
