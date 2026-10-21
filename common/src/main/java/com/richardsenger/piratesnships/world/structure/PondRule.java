package com.richardsenger.piratesnships.world.structure;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Which water under a port's street or building is filled and which ends the street (STR20, design.md §10.1 "Streets
 * never over water, road ends that go somewhere"). Pure: the plan's water map in, the water body out.
 *
 * <p><b>The rule.</b> The water body of a wet column is the set of wet columns connected to it side by side
 * ({@link Water}: a column whose fluid stands on its floor, from the generator's noise). It is a <b>pond</b> when it has
 * at most {@code maxColumns} columns ({@code pond_fill_columns}) and is not a river: a body whose water lies at or below
 * the sea surface and is wider than {@value #CREEK_WIDTH} blocks somewhere (the sea, a river mouth or a lagoon arm). Every
 * other body is <b>large</b>: the street is cut before it and a building in it is left out. A pond is filled with the
 * land's ground ({@link GroundFillPiece}). The fill stops counting at {@code maxColumns + 1}, so the sea costs no more
 * than a pond.
 */
public final class PondRule {

    /** A dry column's water top. */
    public static final int DRY = Integer.MIN_VALUE;
    /** The widest sea-level water still counted as a creek a pond fill may close. */
    public static final int CREEK_WIDTH = 3;

    /** The plan's water map: the top fluid row of a column whose fluid stands on its floor, or {@link #DRY}. */
    @FunctionalInterface
    public interface Water {
        int top(int x, int z);
    }

    /** What a body of water is. */
    public enum Kind {
        DRY, POND, LARGE
    }

    /**
     * A water body: its kind, its columns (packed with {@link #column}; for a large body only those visited) and each
     * column's water top (same order).
     */
    public record Body(Kind kind, List<Long> columns, List<Integer> tops) {

        static final Body NONE = new Body(Kind.DRY, List.of(), List.of());

        public boolean contains(int x, int z) {
            return columns.contains(column(x, z));
        }
    }

    private PondRule() {
    }

    /** The body of water the column ({@code x}, {@code z}) belongs to (see the class comment). */
    public static Body classify(Water water, int x, int z, int maxColumns, int seaSurface) {
        if (water.top(x, z) == DRY) return Body.NONE;
        Map<Long, Integer> seen = new HashMap<>();
        List<Long> order = new ArrayList<>();
        ArrayDeque<Long> queue = new ArrayDeque<>();
        long first = column(x, z);
        seen.put(first, water.top(x, z));
        order.add(first);
        queue.add(first);
        boolean seaLevel = false;
        while (!queue.isEmpty()) {
            long c = queue.poll();
            int cx = x(c), cz = z(c);
            if (seen.get(c) <= seaSurface) seaLevel = true;
            int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] s : steps) {
                long n = column(cx + s[0], cz + s[1]);
                if (seen.containsKey(n)) continue;
                int top = water.top(cx + s[0], cz + s[1]);
                if (top == DRY) continue;
                seen.put(n, top);
                order.add(n);
                if (order.size() > maxColumns) return new Body(Kind.LARGE, order, tops(order, seen));
                queue.add(n);
            }
        }
        if (seaLevel && width(new HashSet<>(order)) > CREEK_WIDTH) return new Body(Kind.LARGE, order, tops(order, seen));
        return new Body(Kind.POND, order, tops(order, seen));
    }

    /** The widest the body is: over its columns, the shorter of its runs along x and along z through the column. */
    static int width(Set<Long> body) {
        int widest = 0;
        for (long c : body) {
            int cx = x(c), cz = z(c);
            int runX = run(body, cx, cz, 1, 0);
            int runZ = run(body, cx, cz, 0, 1);
            widest = Math.max(widest, Math.min(runX, runZ));
        }
        return widest;
    }

    private static int run(Set<Long> body, int x, int z, int dx, int dz) {
        int n = 1;
        for (int k = 1; body.contains(column(x + dx * k, z + dz * k)); k++) n++;
        for (int k = 1; body.contains(column(x - dx * k, z - dz * k)); k++) n++;
        return n;
    }

    private static List<Integer> tops(List<Long> order, Map<Long, Integer> seen) {
        List<Integer> out = new ArrayList<>(order.size());
        for (long c : order) out.add(seen.get(c));
        return out;
    }

    public static long column(int x, int z) {
        return ((long) x << 32) ^ (z & 0xFFFFFFFFL);
    }

    public static int x(long column) {
        return (int) (column >> 32);
    }

    public static int z(long column) {
        return (int) column;
    }
}
