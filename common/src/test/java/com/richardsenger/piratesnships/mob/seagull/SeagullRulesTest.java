package com.richardsenger.piratesnships.mob.seagull;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The seagull's pure rules (MOB8): the flock's circles, the perches, the spawner's limits, the day and the voices. */
class SeagullRulesTest {

    // --- flock ----------------------------------------------------------------------------------------------------

    @Test
    void flocksAreThreeToEightAndNeverOverTheRoom() {
        assertEquals(3, FlockRules.flockSize(0, 8));
        assertEquals(8, FlockRules.flockSize(0.999, 8));
        assertEquals(5, FlockRules.flockSize(0.999, 5));
        assertEquals(0, FlockRules.flockSize(0.5, 2), "no flock of fewer than three");
        for (double u = 0; u < 1; u += 0.01) {
            int n = FlockRules.flockSize(u, 16);
            assertTrue(n >= 3 && n <= 8, "size " + n);
        }
    }

    @Test
    void everyCirclePointStaysWithinTheFlocksRadiusAndHeight() {
        for (double u = 0; u < 1; u += 0.037) {
            for (long t = 0; t < 4000; t += 13) {
                double[] p = FlockRules.circle(u, t);
                double flat = Math.hypot(p[0], p[2]);
                assertTrue(flat <= FlockRules.MAX_DISTANCE + 1e-9, "u " + u + " t " + t + ": " + flat);
                assertTrue(flat >= FlockRules.MIN_RADIUS - FlockRules.BREATH - 1e-9);
                assertTrue(p[1] >= FlockRules.MIN_ALTITUDE - 1.5 - 1e-9 && p[1] <= FlockRules.MAX_ALTITUDE + 1.5 + 1e-9, "height " + p[1]);
            }
        }
    }

    @Test
    void aCircleMovesAtAboutGlidingSpeed() {
        double u = 0.42;
        double[] a = FlockRules.circle(u, 1000), b = FlockRules.circle(u, 1001);
        double step = Math.hypot(b[0] - a[0], b[2] - a[2]);
        assertTrue(step > 0.2 && step < 0.5, "step " + step);
    }

    @Test
    void gullsSpreadOverTheSky() {
        double[] a = FlockRules.circle(0.1, 500), b = FlockRules.circle(0.6, 500);
        assertTrue(Math.hypot(a[0] - b[0], a[2] - b[2]) > 1 || Math.abs(a[1] - b[1]) > 1, "two gulls in one place");
    }

    @Test
    void aSailingShipIsFollowedFromBehind() {
        assertEquals(0, FlockRules.trail(0.05, 0)[0], 1e-9, "a slow ship is circled");
        double[] t = FlockRules.trail(0.4, 0);
        assertEquals(-FlockRules.TRAIL_BEHIND, t[0], 1e-9);
        assertEquals(0, t[1], 1e-9);
        assertTrue(FlockRules.speed(0.4) > 0.4, "the gulls keep up");
        assertEquals(FlockRules.GLIDE_SPEED, FlockRules.speed(0), 1e-9);
    }

    @Test
    void flightKeepsClearOfRoofs() {
        assertEquals(80, FlockRules.safeHeight(70, 76), 1e-9);
        assertEquals(90, FlockRules.safeHeight(90, 76), 1e-9);
    }

    // --- perches --------------------------------------------------------------------------------------------------

    private static PerchRules.Candidate c(boolean solid, boolean air, boolean fluid, boolean leaves, double speed, double h,
                                          boolean water, boolean post) {
        return new PerchRules.Candidate(solid, air, fluid, leaves, speed, h, water, post);
    }

    @Test
    void aPerchIsASolidTopWithAirAboveThatHoldsStill() {
        assertTrue(PerchRules.valid(c(true, true, false, false, 0, 2, true, true)));
        assertFalse(PerchRules.valid(c(false, true, false, false, 0, 2, true, true)), "nothing to stand on");
        assertFalse(PerchRules.valid(c(true, false, false, false, 0, 2, true, true)), "no air above");
        assertFalse(PerchRules.valid(c(true, true, true, false, 0, 2, true, true)), "water");
        assertFalse(PerchRules.valid(c(true, true, false, true, 0, 2, true, true)), "a tree");
        assertFalse(PerchRules.valid(c(true, true, false, false, 2.5, 2, true, true)), "a ship under sail");
        assertTrue(PerchRules.valid(c(true, true, false, false, 2.0, 2, true, true)), "a ship at 2 blocks a second");
        assertFalse(PerchRules.valid(c(true, true, false, false, 0, -1, true, true)), "under the water level");
    }

    @Test
    void postsByTheWaterBeatRoofsAndTheBeach() {
        double pile = PerchRules.score(c(true, true, false, false, 0, 2, true, true));
        double roof = PerchRules.score(c(true, true, false, false, 0, 6, false, false));
        double beach = PerchRules.score(c(true, true, false, false, 0, 0, true, false));
        assertTrue(pile > roof && roof > 0 && pile > beach, pile + " " + roof + " " + beach);
        assertEquals(Double.NEGATIVE_INFINITY, PerchRules.score(c(true, true, true, false, 0, 2, true, true)));
    }

    @Test
    void aPerchLastsTenToSixtySeconds() {
        assertEquals(200, PerchRules.perchTicks(0));
        assertTrue(PerchRules.perchTicks(0.9999) <= 1200);
        assertTrue(PerchRules.perchTicks(0.9999) > 1150);
    }

    // --- spawning -------------------------------------------------------------------------------------------------

    private static final SeagullSpawnRules.Settings ON = new SeagullSpawnRules.Settings(true, 1.0, 8, 16);

    @Test
    void theMinutesAttemptsAddUpToTheChance() {
        double p = SeagullSpawnRules.attemptChance(0.5, 20);
        assertEquals(0.5, 1 - Math.pow(1 - p, 60), 1e-9);
        assertEquals(0, SeagullSpawnRules.attemptChance(0, 20));
        assertEquals(1, SeagullSpawnRules.attemptChance(1, 20));
    }

    @Test
    void capsPerAnchorAndPerPlayer() {
        assertEquals(8, SeagullSpawnRules.room(ON, 0, 0));
        assertEquals(3, SeagullSpawnRules.room(ON, 5, 0));
        assertEquals(2, SeagullSpawnRules.room(ON, 0, 14));
        assertEquals(0, SeagullSpawnRules.room(ON, 9, 0));
        assertEquals(0, SeagullSpawnRules.room(new SeagullSpawnRules.Settings(false, 1, 8, 16), 0, 0), "off");
    }

    @Test
    void flocksComeByDayOutOfStormsWithRoomForThree() {
        assertEquals(3, SeagullSpawnRules.spawn(ON, 1000, 0, 0, 0, 0.5, 0));
        assertEquals(0, SeagullSpawnRules.spawn(ON, 18000, 0, 0, 0, 0.5, 0), "night");
        assertEquals(0, SeagullSpawnRules.spawn(ON, 12500, 0, 0, 0, 0.5, 0), "dusk");
        assertEquals(0, SeagullSpawnRules.spawn(ON, 1000, 1f, 0, 0, 0.5, 0), "storm");
        assertEquals(0, SeagullSpawnRules.spawn(ON, 1000, 0, 6, 0, 0.5, 0), "two left at the anchor");
        assertEquals(0, SeagullSpawnRules.spawn(new SeagullSpawnRules.Settings(true, 0.5, 8, 16), 1000, 0, 0, 0, 0.99, 0), "the roll");
        assertEquals(8, SeagullSpawnRules.spawn(ON, 1000, 0, 0, 0, 0.5, 0.999));
    }

    // --- the day and the voices -----------------------------------------------------------------------------------

    @Test
    void theGullsDay() {
        assertEquals(SeagullTime.Phase.DAY, SeagullTime.phase(1000));
        assertEquals(SeagullTime.Phase.DAY, SeagullTime.phase(23600), "just before sunrise");
        assertEquals(SeagullTime.Phase.DUSK, SeagullTime.phase(12500));
        assertEquals(SeagullTime.Phase.NIGHT, SeagullTime.phase(18000));
        assertEquals(SeagullTime.Phase.DAY, SeagullTime.phase(24000 * 5 + 6000), "any day");
        assertTrue(SeagullTime.active(6000, 0.2f));
        assertFalse(SeagullTime.active(6000, 0.8f), "storm");
    }

    @Test
    void callsComeEveryTwentyToSixtySecondsAndLessInRain() {
        assertEquals(400, SeagullTime.callInterval(40, 0, false));
        assertEquals(1200, SeagullTime.callInterval(40, 1, false));
        assertEquals(2400, SeagullTime.callInterval(40, 1, true));
    }

    @Test
    void criesFadeWithDistanceAndTheFlockNeedsThree() {
        assertEquals(1, SeagullVoiceRules.cry(3), 1e-9);
        assertEquals(0.5, SeagullVoiceRules.cry((SeagullVoiceRules.CRY_NEAR + SeagullVoiceRules.CRY_RANGE) / 2), 1e-9);
        assertEquals(0, SeagullVoiceRules.cry(60), 1e-9);
        assertEquals(0, SeagullVoiceRules.flock(2), 1e-9);
        assertEquals(SeagullVoiceRules.FLOCK_LOW, SeagullVoiceRules.flock(3), 1e-9);
        assertEquals(1, SeagullVoiceRules.flock(12), 1e-9);
        assertTrue(SeagullVoiceRules.flock(5) > SeagullVoiceRules.flock(4));
    }
}
