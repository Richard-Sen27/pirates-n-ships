package com.richardsenger.piratesnships.world.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.List;

/**
 * Where a street's fade and road end may lie (STR20, design.md §10.1 "Streets never over water, road ends that go
 * somewhere"; {@link RoadEnds} applies them). Pure: rows, boxes and the plan's water map in, yes or no out.
 *
 * <ul>
 *     <li><b>Natural ground</b> ({@link #row}): a piece is laid on a bed row at most {@value #MAX_STEP} from the row before
 *     it, and the natural ground under every sampled column lies within {@value #MAX_STEP} of that bed, so the trail bed
 *     cuts or fills at most one row and leaves no cut face for a retaining wall.</li>
 *     <li><b>Dry</b> ({@link #dry}): no sampled column holds water (the sea, a lake or a pond).</li>
 *     <li><b>Clear</b> ({@link #clear}): its box overlaps no kept piece but the one it hangs from.</li>
 *     <li><b>Away from doors</b> ({@link #awayFromDoors}): more than {@value #DOOR_DISTANCE} blocks from every building's
 *     door (its connector on its street).</li>
 * </ul>
 */
public final class RoadEndRules {

    /** The most a bed row lies from the one before it, and the natural ground from the bed. */
    public static final int MAX_STEP = 1;
    /** A road end stays more than this many blocks (the larger of the x and z distances) from a building's door. */
    public static final int DOOR_DISTANCE = 4;
    /** No row fits. */
    public static final int NONE = Integer.MIN_VALUE;

    private RoadEndRules() {
    }

    /**
     * The bed row for a piece hung from a bed on {@code from} over ground of {@code naturals} (the surface rows of its
     * sampled columns): of {@code from} and the rows one above and below it, the one whose farthest natural row lies
     * nearest (ties: {@code from}, then lower), or {@link #NONE} when even that lies more than {@value #MAX_STEP} off.
     */
    public static int row(int from, int[] naturals) {
        int best = NONE;
        int bestDev = Integer.MAX_VALUE;
        for (int d : new int[] {0, -1, 1}) {
            int r = from + d;
            int dev = 0;
            for (int n : naturals) dev = Math.max(dev, Math.abs(n - r));
            if (dev < bestDev) {
                best = r;
                bestDev = dev;
            }
        }
        return bestDev <= MAX_STEP ? best : NONE;
    }

    /** Whether every sampled column of {@code box} is dry ({@code wet}: the plan's water). Samples every second block and the edges. */
    public static boolean dry(BoundingBox box, LandFilter.Water wet) {
        for (int x : samples(box.minX(), box.maxX())) {
            for (int z : samples(box.minZ(), box.maxZ())) {
                if (wet.at(x, z)) return false;
            }
        }
        return true;
    }

    /** The sampled coordinates from {@code min} to {@code max}: every second one and {@code max}. */
    public static int[] samples(int min, int max) {
        int n = (max - min) / 2 + 1;
        boolean extra = (max - min) % 2 != 0;
        int[] out = new int[n + (extra ? 1 : 0)];
        for (int i = 0; i < n; i++) out[i] = min + 2 * i;
        if (extra) out[n] = max;
        return out;
    }

    /** Whether {@code box} overlaps (seen from above) none of {@code kept}. */
    public static boolean clear(BoundingBox box, List<BoundingBox> kept) {
        for (BoundingBox b : kept) {
            if (b.minX() <= box.maxX() && b.maxX() >= box.minX() && b.minZ() <= box.maxZ() && b.maxZ() >= box.minZ()) return false;
        }
        return true;
    }

    /** Whether {@code box} lies more than {@value #DOOR_DISTANCE} blocks (x or z) from every door in {@code doors}. */
    public static boolean awayFromDoors(BoundingBox box, List<BlockPos> doors) {
        for (BlockPos d : doors) {
            int dx = Math.max(0, Math.max(box.minX() - d.getX(), d.getX() - box.maxX()));
            int dz = Math.max(0, Math.max(box.minZ() - d.getZ(), d.getZ() - box.maxZ()));
            if (Math.max(dx, dz) <= DOOR_DISTANCE) return false;
        }
        return true;
    }
}
