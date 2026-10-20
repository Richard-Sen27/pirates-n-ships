package com.richardsenger.piratesnships.audio.ambience;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** AUD2: when and how loud the gulls are. */
class SeagullRulesTest {

    private static final SeagullRules.Settings ON = new SeagullRules.Settings(true, 1.0, 48);
    private static final long NOON = 6000, MIDNIGHT = 18000;

    private static SeagullRules.Situation at(long time, float rain, float thunder, double sea, boolean gather) {
        return new SeagullRules.Situation(time, rain, thunder, false, false, sea, gather);
    }

    @Test
    void callByDayNotAtNight() {
        assertTrue(SeagullRules.day(0));
        assertTrue(SeagullRules.day(NOON));
        assertTrue(SeagullRules.day(23800), "just before sunrise");
        assertTrue(SeagullRules.day(24000L * 5 + 100), "any day");
        assertFalse(SeagullRules.day(MIDNIGHT));
        assertFalse(SeagullRules.day(13000), "dusk");
        assertTrue(SeagullRules.volume(at(NOON, 0, 0, 0, true), ON) > 0.99);
        assertEquals(0, SeagullRules.volume(at(MIDNIGHT, 0, 0, 0, true), ON));
    }

    @Test
    void quietInRainSilentInStorms() {
        double fair = SeagullRules.volume(at(NOON, 0, 0, 0, true), ON);
        double rain = SeagullRules.volume(at(NOON, 1, 0, 0, true), ON);
        assertEquals(SeagullRules.RAIN_GAIN, rain / fair, 1e-9, "full rain");
        assertTrue(SeagullRules.volume(at(NOON, 0.5f, 0, 0, true), ON) > rain, "a light rain is louder than a full one");
        assertEquals(0, SeagullRules.volume(at(NOON, 1, 1, 0, true), ON), "a thunderstorm");
        assertEquals(0, SeagullRules.weather(1, 0.5f));
        assertTrue(SeagullRules.weather(1, 0.2f) < SeagullRules.weather(1, 0), "thunder coming up quietens them");
    }

    @Test
    void louderNearTheWaterSilentBeyondTheRange() {
        double at = SeagullRules.volume(at(NOON, 0, 0, 0, true), ON);
        double mid = SeagullRules.volume(at(NOON, 0, 0, 24, true), ON);
        double edge = SeagullRules.volume(at(NOON, 0, 0, 48, true), ON);
        assertTrue(at > mid && mid > edge, at + " > " + mid + " > " + edge);
        assertEquals(0, edge, 1e-9, "the fall-off is twice as steep as the straight line to FAR_GAIN");
        assertEquals(0.3, mid, 1e-9);
        assertEquals(0, SeagullRules.volume(at(NOON, 0, 0, 49, true), ON), "beyond the range");
        assertEquals(0, SeagullRules.volume(at(NOON, 0, 0, -1, true), ON), "no sea at all");
        assertTrue(SeagullRules.volume(at(NOON, 0, 0, 40, true), new SeagullRules.Settings(true, 1, 64)) > 0, "a longer range");
    }

    @Test
    void onlyWhereGullsGather() {
        assertEquals(0, SeagullRules.volume(at(NOON, 0, 0, 0, false), ON), "open coast without a port, ship or wreck");
    }

    @Test
    void neverUnderWaterOrBelowGround() {
        assertEquals(0, SeagullRules.volume(new SeagullRules.Situation(NOON, 0, 0, true, false, 0, true), ON));
        assertEquals(0, SeagullRules.volume(new SeagullRules.Situation(NOON, 0, 0, false, true, 0, true), ON));
        assertTrue(SeagullRules.underground(40, 63, 0), "a cave");
        assertFalse(SeagullRules.underground(40, 63, 7), "a pit open to the sky");
        assertFalse(SeagullRules.underground(70, 63, 0), "a house above sea level");
    }

    @Test
    void configScalesAndSwitchesOff() {
        assertEquals(0, SeagullRules.volume(at(NOON, 0, 0, 0, true), new SeagullRules.Settings(false, 1, 48)));
        assertEquals(0.5, SeagullRules.volume(at(NOON, 0, 0, 0, true), new SeagullRules.Settings(true, 0.5, 48)), 1e-9);
    }

    @Test
    void orbitStaysInItsShell() {
        for (long t = 0; t < 5000; t += 37) {
            double[] o = SeagullRules.orbit(t, 1.3);
            double r = Math.hypot(o[0], o[2]);
            assertTrue(r >= SeagullRules.MIN_RADIUS - 1e-9 && r <= SeagullRules.MAX_RADIUS + 1e-9, "radius " + r);
            assertTrue(o[1] >= SeagullRules.MIN_HEIGHT - 1e-9 && o[1] <= SeagullRules.MAX_HEIGHT + 1e-9, "height " + o[1]);
        }
        double[] a = SeagullRules.orbit(0, 0), b = SeagullRules.orbit(SeagullRules.ORBIT_TICKS / 2, 0);
        assertTrue(a[0] * b[0] + a[2] * b[2] < 0, "half a turn later it is across the circle");
    }

    @Test
    void criesEveryTwentyToSixtySecondsNeverWithinTen() {
        assertEquals(400, SeagullRules.cryInterval(0));
        assertTrue(SeagullRules.cryInterval(0.999999) <= 1200);
        assertTrue(SeagullRules.cryInterval(0.5) > 400 && SeagullRules.cryInterval(0.5) < 1200);
        for (double u = 0; u < 1; u += 0.01) {
            assertTrue(SeagullRules.cryInterval(u) >= SeagullRules.MIN_CRY_GAP_TICKS, "10 s apart at least");
        }
    }

    @Test
    void probesNearestFirst() {
        List<int[]> probes = SeagullRules.probeOffsets(SeagullRules.MAX_RANGE);
        assertEquals(1 + SeagullRules.PROBE_DIRECTIONS * (SeagullRules.MAX_RANGE / SeagullRules.PROBE_STEP), probes.size());
        assertEquals(0, probes.get(0)[0]);
        assertEquals(0, probes.get(0)[1]);
        double last = 0;
        for (int[] p : probes) {
            double d = Math.hypot(p[0], p[1]);
            assertTrue(d >= last - 1e-9, "sorted");
            assertTrue(d <= SeagullRules.MAX_RANGE + 1);
            last = d;
        }
    }
}
