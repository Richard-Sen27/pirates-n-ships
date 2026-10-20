package com.richardsenger.piratesnships.hazards.waves.client.surface;

import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The waterline round the player (WAV8): the sea cells next to a shore column (a land column that is not an obstacle,
 * {@link ObstacleRule}), where crests break or lap and where the shore sounds play. Pure: works on a
 * {@link SurfaceRules.Columns} picture of the world.
 */
public final class ShoreLine {

    /** Whether the land column at (x, z) shows a vertical face above the water (a quay wall, a cliff). */
    @FunctionalInterface
    public interface WallTest {
        boolean wall(int x, int z);
    }

    /**
     * A waterline point: the sea cell at (x, z), the unit horizontal direction toward the land next to it, and whether
     * that land is a wall.
     */
    public record Point(int x, int z, double dirX, double dirZ, boolean wall) {

        public double distanceSq(double px, double pz) {
            double dx = x + 0.5 - px, dz = z + 0.5 - pz;
            return dx * dx + dz * dz;
        }
    }

    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private ShoreLine() {
    }

    /** Every waterline point in {@code [minX, maxX) × [minZ, maxZ)}, in row order. */
    public static List<Point> find(SurfaceRules.Columns columns, int minX, int minZ, int maxX, int maxZ, int obstacleRing,
                                   WallTest walls) {
        List<Point> out = new ArrayList<>();
        ObstacleRule rule = new ObstacleRule();
        Long2BooleanOpenHashMap obstacle = new Long2BooleanOpenHashMap();
        for (int z = minZ; z < maxZ; z++) {
            for (int x = minX; x < maxX; x++) {
                if (columns.depth(x, z) <= 0) {
                    continue;
                }
                double dx = 0.0, dz = 0.0;
                boolean wall = false, shore = false;
                for (int[] s : SIDES) {
                    int nx = x + s[0], nz = z + s[1];
                    if (columns.depth(nx, nz) != 0 || isObstacle(columns, nx, nz, obstacleRing, rule, obstacle)) {
                        continue;
                    }
                    shore = true;
                    dx += s[0];
                    dz += s[1];
                    wall |= walls.wall(nx, nz);
                }
                if (!shore) {
                    continue;
                }
                double len = Math.sqrt(dx * dx + dz * dz);
                if (len < 1.0e-9) { // land on two opposite sides (a one-wide channel): toward either
                    dx = 1.0;
                    dz = 0.0;
                    for (int[] s : SIDES) {
                        if (columns.depth(x + s[0], z + s[1]) == 0) {
                            dx = s[0];
                            dz = s[1];
                            break;
                        }
                    }
                    len = 1.0;
                }
                out.add(new Point(x, z, dx / len, dz / len, wall));
            }
        }
        return out;
    }

    private static boolean isObstacle(SurfaceRules.Columns columns, int x, int z, int ring, ObstacleRule rule,
                                      Long2BooleanOpenHashMap memo) {
        long key = (long) x << 32 | (z & 0xFFFFFFFFL);
        if (memo.containsKey(key)) {
            return memo.get(key);
        }
        boolean obstacle = rule.find(columns, x, z, ring) > 0;
        for (int i = 0; i < rule.count(); i++) {
            memo.put((long) rule.x(i) << 32 | (rule.z(i) & 0xFFFFFFFFL), obstacle);
        }
        memo.put(key, obstacle);
        return obstacle;
    }

    /**
     * Up to {@code count} points nearest to (px, pz) within {@code maxDistance}, each at least {@code separation}
     * blocks from the ones picked before it (so the sound sources spread along the shore), nearest first.
     */
    public static List<Point> nearest(List<Point> points, double px, double pz, int count, double maxDistance,
                                      double separation) {
        List<Point> sorted = new ArrayList<>();
        double maxSq = maxDistance * maxDistance;
        for (Point p : points) {
            if (p.distanceSq(px, pz) <= maxSq) {
                sorted.add(p);
            }
        }
        sorted.sort(Comparator.comparingDouble(p -> p.distanceSq(px, pz)));
        List<Point> picked = new ArrayList<>();
        double sepSq = separation * separation;
        for (Point p : sorted) {
            if (picked.size() >= count) {
                break;
            }
            boolean apart = true;
            for (Point q : picked) {
                double dx = p.x() - q.x(), dz = p.z() - q.z();
                if (dx * dx + dz * dz < sepSq) {
                    apart = false;
                    break;
                }
            }
            if (apart) {
                picked.add(p);
            }
        }
        return picked;
    }
}
