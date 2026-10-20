package com.richardsenger.piratesnships.audio.ambience;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * When and how loud the coast's gulls are heard (AUD2, docs/design.md "Coast and village ambience"), pure: by day, never
 * at night, under water or below ground; only where gulls gather (near a port, on a ship at sea, near a wreck) and with
 * sea water within {@code seagull_range}; louder the nearer the water, quieter in rain, silent in a thunderstorm. Also
 * the loop's slow circle around the listener and the wait between single cries.
 */
public final class SeagullRules {

    /** Ticks of a Minecraft day. */
    public static final int DAY_TICKS = 24000;
    /** Gulls call from shortly before sunrise ({@link #DAWN}) until dusk ({@link #DUSK}), in day-time ticks. */
    public static final int DAWN = 23500, DUSK = 12500;
    /** Where the straight fall-off would end at the edge of the range, relative to right at the water (see {@link #FALL_RATE}). */
    public static final double FAR_GAIN = 0.3;
    /** Volume in full rain, relative to fair weather. */
    public static final double RAIN_GAIN = 0.25;
    /** A thunder level from which the gulls keep quiet (a storm). */
    public static final double STORM_THUNDER = 0.5;
    /** The loop's circle: radius {@code 12..24} blocks, height {@code 8..16} blocks above the listener. */
    public static final double MIN_RADIUS = 12, MAX_RADIUS = 24, MIN_HEIGHT = 8, MAX_HEIGHT = 16;
    /** Ticks for one turn of the circle. */
    public static final int ORBIT_TICKS = 1200;
    /** Wait between two single cries, 20 to 60 s (AUD3). */
    public static final int CRY_MIN_TICKS = 400, CRY_MAX_TICKS = 1200;
    /** No two cries within 10 s, whatever the interval. */
    public static final int MIN_CRY_GAP_TICKS = 200;
    /** How many times faster than the straight line from 1 to {@link #FAR_GAIN} at the range the volume falls with the distance to the water. */
    public static final double FALL_RATE = 2.0;
    /** How far the server looks for sea water (the largest {@code seagull_range}). */
    public static final int MAX_RANGE = 128;
    /** Step between the probe rings, in blocks, and the probe directions per ring. */
    public static final int PROBE_STEP = 8, PROBE_DIRECTIONS = 16;

    /** The client settings ({@code audio.ambience.*}). */
    public record Settings(boolean enabled, double volume, int range) {
    }

    /**
     * What the listener's surroundings are.
     *
     * @param dayTime      the level's day time
     * @param rain         rain level 0..1
     * @param thunder      thunder level 0..1
     * @param seaDistance  horizontal blocks to the nearest open sea water, negative: none within {@link #MAX_RANGE}
     * @param gullsGather  near a port, on a ship at sea or near a wreck
     */
    public record Situation(long dayTime, float rain, float thunder, boolean underwater, boolean underground,
                            double seaDistance, boolean gullsGather) {
    }

    private SeagullRules() {
    }

    /** Whether gulls call at {@code dayTime}: from {@link #DAWN} through the day to {@link #DUSK}. */
    public static boolean day(long dayTime) {
        long t = Math.floorMod(dayTime, (long) DAY_TICKS);
        return t >= DAWN || t < DUSK;
    }

    /** The weather's gain: 1 in fair weather, down to {@link #RAIN_GAIN} in full rain, 0 in a storm. */
    public static double weather(float rain, float thunder) {
        if (thunder >= STORM_THUNDER) return 0;
        double r = clamp01(rain);
        double wet = 1 - (1 - RAIN_GAIN) * r;
        return wet * (1 - clamp01(thunder) / STORM_THUNDER);
    }

    /**
     * The water's gain: 1 at the water, falling {@link #FALL_RATE} times as fast as the straight line to
     * {@link #FAR_GAIN} at {@code range} (so it is 0 well before the range), 0 beyond or without sea.
     */
    public static double distance(double seaDistance, int range) {
        if (seaDistance < 0 || range <= 0 || seaDistance > range) return 0;
        return clamp01(1 - FALL_RATE * (1 - FAR_GAIN) * (seaDistance / range));
    }

    /** The loop's volume (0: silent; also the cries'), before the game's ambient slider. */
    public static double volume(Situation s, Settings settings) {
        if (!settings.enabled() || settings.volume() <= 0) return 0;
        if (!s.gullsGather() || s.underwater() || s.underground() || !day(s.dayTime())) return 0;
        return clamp01(settings.volume()) * distance(s.seaDistance(), settings.range()) * weather(s.rain(), s.thunder());
    }

    /** Whether the listener is below ground: under the sea level with no sky light. */
    public static boolean underground(double y, int seaLevel, int skyLight) {
        return y < seaLevel && skyLight <= 0;
    }

    /**
     * The loop's position relative to the listener at {@code tick}: a slow circle (one turn per {@link #ORBIT_TICKS}),
     * breathing between {@link #MIN_RADIUS} and {@link #MAX_RADIUS} away and {@link #MIN_HEIGHT} to {@link #MAX_HEIGHT}
     * up; {@code phase} (radians) starts it somewhere. Returns {x, y, z}.
     */
    public static double[] orbit(long tick, double phase) {
        double a = phase + tick * (Math.PI * 2 / ORBIT_TICKS);
        double r = mid(MIN_RADIUS, MAX_RADIUS) + half(MIN_RADIUS, MAX_RADIUS) * Math.sin(tick * (Math.PI * 2 / 1700.0) + phase);
        double h = mid(MIN_HEIGHT, MAX_HEIGHT) + half(MIN_HEIGHT, MAX_HEIGHT) * Math.sin(tick * (Math.PI * 2 / 900.0) + 2 * phase);
        return new double[]{Math.cos(a) * r, h, Math.sin(a) * r};
    }

    /** The wait until the next cry for a uniform {@code u} in [0, 1). */
    public static int cryInterval(double u) {
        int min = Math.max(MIN_CRY_GAP_TICKS, CRY_MIN_TICKS);
        return min + (int) Math.floor(clamp01(u) * (CRY_MAX_TICKS - min));
    }

    /**
     * The columns the server probes for sea water, nearest first: the listener's own, then rings of
     * {@link #PROBE_DIRECTIONS} every {@link #PROBE_STEP} blocks out to {@code range}. Each is {x, z} relative.
     */
    public static List<int[]> probeOffsets(int range) {
        List<int[]> out = new ArrayList<>();
        out.add(new int[]{0, 0});
        for (int r = PROBE_STEP; r <= range; r += PROBE_STEP) {
            for (int d = 0; d < PROBE_DIRECTIONS; d++) {
                double a = d * Math.PI * 2 / PROBE_DIRECTIONS;
                out.add(new int[]{(int) Math.round(Math.cos(a) * r), (int) Math.round(Math.sin(a) * r)});
            }
        }
        out.sort(Comparator.comparingDouble(o -> o[0] * (double) o[0] + o[1] * (double) o[1]));
        return List.copyOf(out);
    }

    private static double mid(double a, double b) {
        return (a + b) / 2;
    }

    private static double half(double a, double b) {
        return (b - a) / 2;
    }

    static double clamp01(double v) {
        return v < 0 ? 0 : v > 1 ? 1 : v;
    }
}
