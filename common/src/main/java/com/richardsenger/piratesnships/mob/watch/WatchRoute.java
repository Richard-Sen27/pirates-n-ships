package com.richardsenger.piratesnships.mob.watch;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.List;

/**
 * The watch's night round (MOB7), pure: the street pieces' waypoints ({@link WatchPosts#waypoints}) put in walking order
 * from the dock head's post, nearest next (the {@code LampRoute} rule), walked as a loop: after the last waypoint the
 * watch walks to the first again. The lamp posts near the way become pauses ({@link #withLamps}).
 */
public final class WatchRoute {

    /** A lamp post counts for the waypoint nearest to it when it stands within this many blocks of it. */
    public static final double LAMP_RADIUS = 8.0;

    /** A stop of the round: a waypoint on the street, or a lamp post where the watch pauses a moment. */
    public record Stop(BlockPos pos, boolean lamp) {
    }

    private WatchRoute() {
    }

    /** {@code points} in walking order from {@code start}: the nearest unvisited one next (ties: the earlier one). */
    public static List<BlockPos> order(BlockPos start, List<BlockPos> points) {
        List<BlockPos> left = new ArrayList<>(points);
        List<BlockPos> out = new ArrayList<>();
        BlockPos at = start;
        while (!left.isEmpty()) {
            int best = 0;
            double bestD = Double.MAX_VALUE;
            for (int i = 0; i < left.size(); i++) {
                double d = horizontalSqr(at, left.get(i));
                if (d < bestD) {
                    bestD = d;
                    best = i;
                }
            }
            at = left.remove(best);
            out.add(at);
        }
        return out;
    }

    /**
     * The round with its lamp posts: every waypoint of {@code route}, each followed by the lamp posts of {@code lamps}
     * that are nearer to it than to any other waypoint and within {@code radius} of it (nearest first). Lamps far from
     * the way are not visited.
     */
    public static List<Stop> withLamps(List<BlockPos> route, List<BlockPos> lamps, double radius) {
        List<List<BlockPos>> near = new ArrayList<>();
        for (int i = 0; i < route.size(); i++) near.add(new ArrayList<>());
        for (BlockPos lamp : lamps) {
            int best = -1;
            double bestD = radius * radius;
            for (int i = 0; i < route.size(); i++) {
                double d = horizontalSqr(lamp, route.get(i));
                if (d <= bestD) {
                    bestD = d;
                    best = i;
                }
            }
            if (best >= 0 && !near.get(best).contains(lamp)) near.get(best).add(lamp);
        }
        List<Stop> out = new ArrayList<>();
        for (int i = 0; i < route.size(); i++) {
            BlockPos w = route.get(i);
            out.add(new Stop(w, false));
            near.get(i).sort((a, b) -> Double.compare(horizontalSqr(a, w), horizontalSqr(b, w)));
            for (BlockPos lamp : near.get(i)) out.add(new Stop(lamp, true));
        }
        return out;
    }

    /** The stop after {@code index} on a round of {@code size} stops (a loop). */
    public static int next(int index, int size) {
        return size <= 0 ? 0 : (index + 1) % size;
    }

    /**
     * Whether the watch walks its round at {@code timeOfDay} (0..23999): from {@code from} (inclusive) until
     * {@code until} (exclusive), wrapping round midnight's sunrise when {@code until} is before {@code from}; never when
     * they are equal.
     */
    public static boolean patrolling(long timeOfDay, int from, int until) {
        long t = Math.floorMod(timeOfDay, 24000L);
        if (from == until) return false;
        return from < until ? t >= from && t < until : t >= from || t < until;
    }

    static double horizontalSqr(BlockPos a, BlockPos b) {
        double dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }
}
