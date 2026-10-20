package com.richardsenger.piratesnships.hazards.waves.client.surface;

/**
 * Finds obstacle columns (WAV8, {@link SurfaceRules}, "Obstacles"): the 8-connected group of non-sea columns round a
 * column is an obstacle when it fits in a square of {@link SurfaceRules#obstacleSpan} blocks, touches no unloaded
 * column and has sea round it. Pure; one instance reuses its scratch arrays and keeps the last group it looked at, so a
 * caller can settle every column of that group at once ({@link #count}, {@link #x}, {@link #z}).
 */
public final class ObstacleRule {

    private int[] qx = new int[64], qz = new int[64];
    private boolean[] seen = new boolean[0];
    private int count;

    /**
     * The depth of the deepest sea cell round the group of the column at (x, z) when that group is an obstacle, else 0
     * (a sea cell, land, an unknown column, or the rule off with {@code ring} 0). Afterwards {@link #count} and
     * {@link #x}/{@link #z} name the columns of the group it walked (for land only the part walked before it gave up).
     */
    public int find(SurfaceRules.Columns columns, int x, int z, int ring) {
        count = 0;
        int span = SurfaceRules.obstacleSpan(ring);
        if (span == 0 || columns.depth(x, z) != 0) {
            return 0;
        }
        // a window of span blocks either way: any group that fits in a span square round (x, z) lies inside it
        int side = 2 * span + 1;
        if (seen.length < side * side) {
            seen = new boolean[side * side];
        } else {
            java.util.Arrays.fill(seen, 0, side * side, false);
        }
        int limit = span * span;
        if (qx.length < limit) {
            qx = new int[limit];
            qz = new int[limit];
        }
        int minX = x, maxX = x, minZ = z, maxZ = z;
        int deepest = 0;
        qx[0] = x;
        qz[0] = z;
        seen[span * side + span] = true;
        count = 1;
        for (int head = 0; head < count; head++) {
            int cx = qx[head], cz = qz[head];
            for (int dz = -1; dz <= 1; dz++) {
                for (int dx = -1; dx <= 1; dx++) {
                    if (dx == 0 && dz == 0) {
                        continue;
                    }
                    int nx = cx + dx, nz = cz + dz;
                    int wx = nx - x + span, wz = nz - z + span;
                    if (wx < 0 || wz < 0 || wx >= side || wz >= side) {
                        return 0; // cannot happen for a group that fits; it reaches too far: land
                    }
                    int w = wz * side + wx;
                    if (seen[w]) {
                        continue;
                    }
                    int d = columns.depth(nx, nz);
                    if (d < 0) {
                        return 0; // an unloaded column: cannot tell, treat it as land
                    }
                    if (d > 0) {
                        deepest = Math.max(deepest, d);
                        continue;
                    }
                    seen[w] = true;
                    minX = Math.min(minX, nx);
                    maxX = Math.max(maxX, nx);
                    minZ = Math.min(minZ, nz);
                    maxZ = Math.max(maxZ, nz);
                    if (maxX - minX + 1 > span || maxZ - minZ + 1 > span || count >= limit) {
                        return 0; // wider than an obstacle: land
                    }
                    qx[count] = nx;
                    qz[count] = nz;
                    count++;
                }
            }
        }
        return deepest;
    }

    /** Columns of the last group walked. */
    public int count() {
        return count;
    }

    public int x(int i) {
        return qx[i];
    }

    public int z(int i) {
        return qz[i];
    }
}
